package com.bondlink.core

/**
 * Pure immutable state reducer for ConnectivityManager callback events.
 * Ensures default flags stay synchronized and policy selection is always recomputed.
 */
class ConnectivityStateReducer(
    initialPolicy: PathPolicy = PathPolicy(),
) {
    private var defaultNetworkId: String? = null
    private val pathsById = LinkedHashMap<String, NetworkPath>()
    private var policy: PathPolicy = initialPolicy

    fun onPathUpdated(path: NetworkPath): ConnectivitySnapshot {
        pathsById[path.networkId] = path.copy(isDefault = path.networkId == defaultNetworkId)
        return snapshot()
    }

    fun onPathLost(networkId: String): ConnectivitySnapshot {
        pathsById.remove(networkId)
        if (defaultNetworkId == networkId) {
            defaultNetworkId = null
        }
        return snapshot()
    }

    fun onDefaultNetworkChanged(networkId: String?): ConnectivitySnapshot {
        defaultNetworkId = networkId
        syncDefaultFlags()
        return snapshot()
    }

    fun onPolicyChanged(newPolicy: PathPolicy): ConnectivitySnapshot {
        policy = newPolicy
        return snapshot()
    }

    fun snapshot(): ConnectivitySnapshot {
        val sortedPaths = pathsById.values.sortedWith(displayComparator)
        val selection = PathSelector.select(sortedPaths, policy)
        return ConnectivitySnapshot(
            defaultNetworkId = defaultNetworkId,
            paths = sortedPaths,
            policy = policy,
            selection = selection,
        )
    }

    private fun syncDefaultFlags() {
        val keys = pathsById.keys.toList()
        for (key in keys) {
            val existing = pathsById[key] ?: continue
            val shouldBeDefault = key == defaultNetworkId
            if (existing.isDefault != shouldBeDefault) {
                pathsById[key] = existing.copy(isDefault = shouldBeDefault)
            }
        }
    }

    private val displayComparator: Comparator<NetworkPath> = compareBy<NetworkPath>(
        { if (it.isDefault) 0 else 1 },
        { it.type.ordinal },
        { it.networkId },
    )
}
