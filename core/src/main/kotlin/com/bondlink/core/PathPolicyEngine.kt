package com.bondlink.core

object PathClassifier {
    fun classifyHealth(path: NetworkPath): PathHealth = when {
        !path.hasInternetCapability -> PathHealth.NO_INTERNET
        path.isValidated -> PathHealth.VALIDATED
        else -> PathHealth.UNVALIDATED
    }

    fun isEligible(path: NetworkPath, policy: PathPolicy): Boolean {
        if (!path.hasInternetCapability || !path.isNotVpn) return false
        if (path.type == PathType.VPN) return false
        if (path.type == PathType.CELLULAR && !policy.allowCellular) return false
        return true
    }
}

object PathSelector {
    const val REASON_CELLULAR_DISABLED =
        "Cellular use is disabled. Enable cellular opt-in to allow a mobile data path."
    const val REASON_NO_WIFI =
        "No eligible Wi-Fi network with internet capability is available."
    const val REASON_NO_CELLULAR =
        "No eligible cellular network with internet capability is available."
    const val REASON_NO_ELIGIBLE_PATH =
        "No eligible network path is currently available under the active policy."

    /**
     * Deterministically chooses a single preferred path for policy preview/failover.
     * Does NOT claim or implement multipath bandwidth aggregation.
     */
    fun select(paths: List<NetworkPath>, policy: PathPolicy): PathSelection {
        val eligible = paths.filter { PathClassifier.isEligible(it, policy) }

        return when (policy.preferredMode) {
            ConnectionMode.WIFI_ONLY -> {
                val wifiPaths = eligible
                    .filter { it.type == PathType.WIFI }
                    .sortedWith(baseComparator)
                buildSelection(
                    ranked = wifiPaths,
                    emptyReason = REASON_NO_WIFI,
                )
            }

            ConnectionMode.CELLULAR_ONLY -> {
                if (!policy.allowCellular) {
                    PathSelection(
                        activePath = null,
                        standbyPaths = emptyList(),
                        blockedReason = REASON_CELLULAR_DISABLED,
                    )
                } else {
                    val cellularPaths = eligible
                        .filter { it.type == PathType.CELLULAR }
                        .sortedWith(baseComparator)
                    buildSelection(
                        ranked = cellularPaths,
                        emptyReason = REASON_NO_CELLULAR,
                    )
                }
            }

            ConnectionMode.SMART_FAILOVER -> {
                val ranked = eligible.sortedWith(failoverComparator)
                val emptyReason = if (
                    !policy.allowCellular &&
                    paths.any { it.type == PathType.CELLULAR && it.hasInternetCapability && it.isNotVpn }
                ) {
                    REASON_CELLULAR_DISABLED
                } else {
                    REASON_NO_ELIGIBLE_PATH
                }
                buildSelection(
                    ranked = ranked,
                    emptyReason = emptyReason,
                )
            }
        }
    }

    private fun buildSelection(
        ranked: List<NetworkPath>,
        emptyReason: String,
    ): PathSelection {
        val active = ranked.firstOrNull()
        return if (active == null) {
            PathSelection(
                activePath = null,
                standbyPaths = emptyList(),
                blockedReason = emptyReason,
            )
        } else {
            PathSelection(
                activePath = active,
                standbyPaths = ranked.drop(1),
                blockedReason = null,
            )
        }
    }

    private val baseComparator: Comparator<NetworkPath> = compareBy<NetworkPath>(
        { healthRank(PathClassifier.classifyHealth(it)) },
        { if (it.isDefault) 0 else 1 },
        { it.networkId },
    )

    private val failoverComparator: Comparator<NetworkPath> = compareBy<NetworkPath>(
        { healthRank(PathClassifier.classifyHealth(it)) },
        { failoverTypeRank(it.type) },
        { if (it.isDefault) 0 else 1 },
        { it.networkId },
    )

    private fun healthRank(health: PathHealth): Int = when (health) {
        PathHealth.VALIDATED -> 0
        PathHealth.UNVALIDATED -> 1
        PathHealth.NO_INTERNET -> 2
    }

    private fun failoverTypeRank(type: PathType): Int = when (type) {
        PathType.ETHERNET -> 0
        PathType.WIFI -> 1
        PathType.CELLULAR -> 2
        PathType.OTHER -> 3
        PathType.VPN -> 4
    }
}
