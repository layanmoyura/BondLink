package com.bondlink.core

data class FailoverDecision(
    val activeNetworkId: String?,
    val previousNetworkId: String?,
    val switched: Boolean,
    val reason: String,
)

/**
 * Hysteresis-aware failover controller that selects a healthy active path
 * while avoiding rapid flapping and honoring cellular opt-in policy.
 */
class FailoverController(
    private val minSwitchCooldownMs: Long = 3_000L,
) {
    private var currentActiveId: String? = null
    private var lastSwitchEpochMs: Long = Long.MIN_VALUE

    fun evaluate(
        paths: List<NetworkPath>,
        policy: PathPolicy,
        probeMetrics: Map<String, PathProbeMetrics>,
        nowEpochMs: Long,
    ): FailoverDecision {
        val eligible = paths.filter { PathClassifier.isEligible(it, policy) }
        val modeFiltered = when (policy.preferredMode) {
            ConnectionMode.WIFI_ONLY -> eligible.filter { it.type == PathType.WIFI }
            ConnectionMode.CELLULAR_ONLY -> if (policy.allowCellular) {
                eligible.filter { it.type == PathType.CELLULAR }
            } else {
                emptyList()
            }
            ConnectionMode.SMART_FAILOVER -> eligible
        }

        if (modeFiltered.isEmpty()) {
            val prev = currentActiveId
            currentActiveId = null
            if (prev != null) lastSwitchEpochMs = nowEpochMs
            val reason = when {
                policy.preferredMode == ConnectionMode.CELLULAR_ONLY && !policy.allowCellular ->
                    PathSelector.REASON_CELLULAR_DISABLED
                policy.preferredMode == ConnectionMode.WIFI_ONLY ->
                    PathSelector.REASON_NO_WIFI
                !policy.allowCellular && paths.any { it.type == PathType.CELLULAR && it.hasInternetCapability && it.isNotVpn } ->
                    PathSelector.REASON_CELLULAR_DISABLED
                else -> PathSelector.REASON_NO_ELIGIBLE_PATH
            }
            return FailoverDecision(
                activeNetworkId = null,
                previousNetworkId = prev,
                switched = prev != null,
                reason = reason,
            )
        }

        val ranked = modeFiltered.sortedWith(
            compareBy<NetworkPath>(
                { probeRank(probeMetrics[it.networkId]?.state) },
                { if (PathClassifier.classifyHealth(it) == PathHealth.VALIDATED) 0 else 1 },
                { typePriority(it.type) },
                { probeMetrics[it.networkId]?.smoothedRttMs ?: Double.MAX_VALUE },
                { if (it.isDefault) 0 else 1 },
                { it.networkId },
            ),
        )

        val candidate = ranked.first()
        val current = currentActiveId?.let { id -> modeFiltered.firstOrNull { it.networkId == id } }

        // Immediate switch if no current valid path exists or current path disappeared / failed probes.
        val currentProbeState = current?.let { probeMetrics[it.networkId]?.state }
        if (current == null) {
            val prev = currentActiveId
            currentActiveId = candidate.networkId
            lastSwitchEpochMs = nowEpochMs
            return FailoverDecision(
                activeNetworkId = candidate.networkId,
                previousNetworkId = prev,
                switched = prev != candidate.networkId,
                reason = if (prev == null) "Selected initial path" else "Previous path unavailable; failed over",
            )
        }

        if (candidate.networkId == current.networkId) {
            return FailoverDecision(
                activeNetworkId = current.networkId,
                previousNetworkId = current.networkId,
                switched = false,
                reason = "Staying on active path",
            )
        }

        val currentFailed = currentProbeState == ProbeHealthState.FAILED
        val cooldownElapsed = lastSwitchEpochMs == Long.MIN_VALUE ||
            (nowEpochMs - lastSwitchEpochMs) >= minSwitchCooldownMs

        return if (currentFailed || cooldownElapsed) {
            val prev = current.networkId
            currentActiveId = candidate.networkId
            lastSwitchEpochMs = nowEpochMs
            val reason = if (currentFailed) {
                "Active path failed echo probes; failed over"
            } else {
                "Switched to healthier/preferred path"
            }
            FailoverDecision(
                activeNetworkId = candidate.networkId,
                previousNetworkId = prev,
                switched = true,
                reason = reason,
            )
        } else {
            FailoverDecision(
                activeNetworkId = current.networkId,
                previousNetworkId = current.networkId,
                switched = false,
                reason = "Switch deferred by failover cooldown",
            )
        }
    }

    fun reset() {
        currentActiveId = null
        lastSwitchEpochMs = Long.MIN_VALUE
    }

    private fun probeRank(state: ProbeHealthState?): Int = when (state) {
        ProbeHealthState.HEALTHY -> 0
        ProbeHealthState.UNCONFIGURED, ProbeHealthState.PROBING, null -> 1
        ProbeHealthState.DEGRADED -> 2
        ProbeHealthState.FAILED -> 3
    }

    private fun typePriority(type: PathType): Int = when (type) {
        PathType.ETHERNET -> 0
        PathType.WIFI -> 1
        PathType.CELLULAR -> 2
        PathType.OTHER -> 3
        PathType.VPN -> 4
    }
}
