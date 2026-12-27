package com.bondlink.transport

import android.util.Log
import com.bondlink.connectivity.ConnectivityMonitor
import com.bondlink.core.BoundedEventLog
import com.bondlink.core.ConnectivitySnapshot
import com.bondlink.core.EchoPacketCodec
import com.bondlink.core.FailoverController
import com.bondlink.core.FailoverDecision
import com.bondlink.core.GatewayConfig
import com.bondlink.core.PathClassifier
import com.bondlink.core.PathHealthTracker
import com.bondlink.core.PathProbeMetrics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

data class TransportSnapshot(
    val config: GatewayConfig = GatewayConfig(),
    val metricsByNetworkId: Map<String, PathProbeMetrics> = emptyMap(),
    val failoverDecision: FailoverDecision = FailoverDecision(
        activeNetworkId = null,
        previousNetworkId = null,
        switched = false,
        reason = "Gateway not configured",
    ),
    val isProbingLoopActive: Boolean = false,
    val lastProbeError: String? = null,
)

/**
 * Manages one NetworkBoundUdpSocket per eligible Android Network and runs adaptive,
 * battery-aware echo probes ONLY when a controlled BondLink gateway is configured
 * and probing is explicitly enabled.
 *
 * Does NOT forward user internet traffic or claim VPN/bonding capability.
 */
class PathProbeManager(
    private val connectivityMonitor: ConnectivityMonitor,
    initialConfig: GatewayConfig,
    private val eventLog: BoundedEventLog,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val socketsByNetworkId = LinkedHashMap<String, NetworkBoundUdpSocket>()
    private val healthTracker = PathHealthTracker()
    private val failoverController = FailoverController()
    private val probeCounter = AtomicLong(1L)

    private var config: GatewayConfig = initialConfig
    private var probeJob: Job? = null
    private var started = false

    private val _state = MutableStateFlow(
        TransportSnapshot(
            config = initialConfig,
            isProbingLoopActive = false,
        ),
    )
    val state: StateFlow<TransportSnapshot> = _state.asStateFlow()

    fun start() {
        synchronized(lock) {
            if (started) return
            started = true
            restartLoopLocked()
        }
    }

    fun stop() {
        synchronized(lock) {
            if (!started) return
            started = false
            probeJob?.cancel()
            probeJob = null
            closeAllSocketsLocked()
            _state.value = _state.value.copy(isProbingLoopActive = false)
        }
    }

    fun updateConfig(newConfig: GatewayConfig) {
        synchronized(lock) {
            config = newConfig
            healthTracker.reset()
            failoverController.reset()
            closeAllSocketsLocked()
            eventLog.record(
                "CLOUD",
                if (newConfig.isConfigured && newConfig.probingEnabled) {
                    "Gateway configured (${newConfig.host}:${newConfig.port}); echo probing enabled"
                } else if (newConfig.isConfigured) {
                    "Gateway saved (${newConfig.host}:${newConfig.port}); echo probing paused"
                } else {
                    "Gateway configuration cleared"
                },
            )
            restartLoopLocked()
        }
    }

    fun onConnectivityChanged(snapshot: ConnectivitySnapshot) {
        synchronized(lock) {
            pruneRemovedSocketsLocked(snapshot)
            publishDecisionLocked(snapshot, lastError = _state.value.lastProbeError)
        }
    }

    private fun restartLoopLocked() {
        probeJob?.cancel()
        probeJob = null

        val activeConfig = config
        if (!started || !activeConfig.isConfigured || !activeConfig.probingEnabled) {
            publishDecisionLocked(
                connectivityMonitor.state.value,
                lastError = null,
            )
            return
        }

        probeJob = scope.launch {
            while (isActive) {
                val loopConfig = synchronized(lock) { config }
                if (!loopConfig.isConfigured || !loopConfig.probingEnabled) break

                val snapshot = connectivityMonitor.state.value
                probeEligiblePaths(snapshot, loopConfig)

                delay(loopConfig.probeInterval.intervalMs)
            }
        }
        publishDecisionLocked(connectivityMonitor.state.value, lastError = null)
    }

    private fun probeEligiblePaths(snapshot: ConnectivitySnapshot, activeConfig: GatewayConfig) {
        val eligiblePaths = snapshot.paths.filter { PathClassifier.isEligible(it, snapshot.policy) }
        var latestError: String? = null

        synchronized(lock) {
            pruneRemovedSocketsLocked(snapshot)
        }

        for (path in eligiblePaths) {
            val network = connectivityMonitor.networkForId(path.networkId) ?: continue
            val socket = synchronized(lock) {
                socketsByNetworkId.getOrPut(path.networkId) {
                    NetworkBoundUdpSocket(network)
                }
            }

            val probeId = probeCounter.getAndIncrement()
            val now = System.currentTimeMillis()
            synchronized(lock) {
                healthTracker.recordProbeSent(path.networkId, bytes = EchoPacketCodec.HEADER_SIZE, nowEpochMs = now)
            }

            val result = socket.bindAndProbe(
                host = activeConfig.host,
                port = activeConfig.port,
                probeId = probeId,
            )
            val completedAt = System.currentTimeMillis()
            synchronized(lock) {
                when (result) {
                    is EchoProbeResult.Success -> {
                        healthTracker.recordProbeSuccess(
                            networkId = path.networkId,
                            rttMs = result.rttMs,
                            bytes = result.bytesReceived,
                            nowEpochMs = completedAt,
                        )
                    }

                    is EchoProbeResult.Failure -> {
                        latestError = "${path.type}: ${result.reason}"
                        healthTracker.recordProbeFailure(
                            networkId = path.networkId,
                            nowEpochMs = completedAt,
                        )
                        Log.d(TAG, "Echo probe failed on ${path.type} (${path.networkId}): ${result.reason}")
                    }
                }
            }
        }

        synchronized(lock) {
            publishDecisionLocked(connectivityMonitor.state.value, lastError = latestError)
        }
    }

    private fun pruneRemovedSocketsLocked(snapshot: ConnectivitySnapshot) {
        val eligibleIds = snapshot.paths
            .filter { PathClassifier.isEligible(it, snapshot.policy) }
            .map { it.networkId }
            .toSet()

        val iter = socketsByNetworkId.entries.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            if (entry.key !in eligibleIds) {
                entry.value.close()
                healthTracker.removePath(entry.key)
                iter.remove()
            }
        }
    }

    private fun publishDecisionLocked(snapshot: ConnectivitySnapshot, lastError: String?) {
        val metrics = healthTracker.snapshot()
        val decision = failoverController.evaluate(
            paths = snapshot.paths,
            policy = snapshot.policy,
            probeMetrics = metrics,
            nowEpochMs = System.currentTimeMillis(),
        )
        if (decision.switched) {
            eventLog.record(
                "FAILOVER",
                "${decision.previousNetworkId ?: "none"} -> ${decision.activeNetworkId ?: "none"}: ${decision.reason}",
            )
        }
        _state.value = TransportSnapshot(
            config = config,
            metricsByNetworkId = metrics,
            failoverDecision = decision,
            isProbingLoopActive = probeJob?.isActive == true,
            lastProbeError = lastError,
        )
    }

    private fun closeAllSocketsLocked() {
        socketsByNetworkId.values.forEach { it.close() }
        socketsByNetworkId.clear()
    }

    companion object {
        private const val TAG = "BondLink"
    }
}
