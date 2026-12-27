package com.bondlink.core

enum class ProbeHealthState {
    UNCONFIGURED,
    PROBING,
    HEALTHY,
    DEGRADED,
    FAILED,
}

data class PathProbeMetrics(
    val networkId: String,
    val state: ProbeHealthState = ProbeHealthState.UNCONFIGURED,
    val probesSent: Long = 0L,
    val probesReceived: Long = 0L,
    val consecutiveFailures: Int = 0,
    val lastRttMs: Double? = null,
    val smoothedRttMs: Double? = null,
    val minRttMs: Double? = null,
    val bytesSent: Long = 0L,
    val bytesReceived: Long = 0L,
    val lastUpdatedEpochMs: Long = 0L,
) {
    val lossFraction: Double
        get() = if (probesSent <= 0L) 0.0 else ((probesSent - probesReceived).coerceAtLeast(0L)).toDouble() / probesSent.toDouble()
}

/**
 * Tracks RTT (EWMA), loss, and reachability hysteresis per Android Network path.
 */
class PathHealthTracker(
    private val failedAfterConsecutiveTimeouts: Int = 3,
    private val degradedRttThresholdMs: Double = 250.0,
    private val ewmaAlpha: Double = 0.25,
) {
    private val metricsByPath = LinkedHashMap<String, PathProbeMetrics>()

    fun recordProbeSent(networkId: String, bytes: Int, nowEpochMs: Long): PathProbeMetrics {
        val current = metricsByPath[networkId] ?: PathProbeMetrics(networkId = networkId)
        val nextState = if (current.state == ProbeHealthState.UNCONFIGURED) {
            ProbeHealthState.PROBING
        } else {
            current.state
        }
        val updated = current.copy(
            state = nextState,
            probesSent = current.probesSent + 1L,
            bytesSent = current.bytesSent + bytes.coerceAtLeast(0).toLong(),
            lastUpdatedEpochMs = nowEpochMs,
        )
        metricsByPath[networkId] = updated
        return updated
    }

    fun recordProbeSuccess(
        networkId: String,
        rttMs: Double,
        bytes: Int,
        nowEpochMs: Long,
    ): PathProbeMetrics {
        val clampedRtt = rttMs.coerceAtLeast(0.0)
        val current = metricsByPath[networkId] ?: PathProbeMetrics(networkId = networkId)
        val newSmoothed = current.smoothedRttMs?.let {
            it * (1.0 - ewmaAlpha) + clampedRtt * ewmaAlpha
        } ?: clampedRtt
        val newMin = current.minRttMs?.let { minOf(it, clampedRtt) } ?: clampedRtt
        val newState = if (newSmoothed > degradedRttThresholdMs) {
            ProbeHealthState.DEGRADED
        } else {
            ProbeHealthState.HEALTHY
        }
        val updated = current.copy(
            state = newState,
            probesReceived = current.probesReceived + 1L,
            consecutiveFailures = 0,
            lastRttMs = clampedRtt,
            smoothedRttMs = newSmoothed,
            minRttMs = newMin,
            bytesReceived = current.bytesReceived + bytes.coerceAtLeast(0).toLong(),
            lastUpdatedEpochMs = nowEpochMs,
        )
        metricsByPath[networkId] = updated
        return updated
    }

    fun recordProbeFailure(networkId: String, nowEpochMs: Long): PathProbeMetrics {
        val current = metricsByPath[networkId] ?: PathProbeMetrics(networkId = networkId)
        val failures = current.consecutiveFailures + 1
        val newState = when {
            failures >= failedAfterConsecutiveTimeouts -> ProbeHealthState.FAILED
            current.probesReceived > 0L -> ProbeHealthState.DEGRADED
            else -> ProbeHealthState.PROBING
        }
        val updated = current.copy(
            state = newState,
            consecutiveFailures = failures,
            lastUpdatedEpochMs = nowEpochMs,
        )
        metricsByPath[networkId] = updated
        return updated
    }

    fun removePath(networkId: String) {
        metricsByPath.remove(networkId)
    }

    fun snapshot(): Map<String, PathProbeMetrics> = LinkedHashMap(metricsByPath)

    fun reset() {
        metricsByPath.clear()
    }
}
