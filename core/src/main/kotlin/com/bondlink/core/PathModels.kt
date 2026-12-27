package com.bondlink.core

enum class PathType {
    WIFI,
    CELLULAR,
    ETHERNET,
    VPN,
    OTHER,
}

enum class PathHealth {
    VALIDATED,
    UNVALIDATED,
    NO_INTERNET,
}

enum class ConnectionMode {
    WIFI_ONLY,
    CELLULAR_ONLY,
    SMART_FAILOVER,
}

data class NetworkPath(
    val networkId: String,
    val type: PathType,
    val hasInternetCapability: Boolean,
    val isValidated: Boolean,
    val isMetered: Boolean,
    val isDefault: Boolean,
    val isNotVpn: Boolean,
    val linkDownstreamKbps: Int? = null,
    val linkUpstreamKbps: Int? = null,
    val lastUpdatedEpochMs: Long = 0L,
)

data class PathPolicy(
    // Cellular usage must default OFF until the user explicitly opts in.
    val allowCellular: Boolean = false,
    val preferredMode: ConnectionMode = ConnectionMode.WIFI_ONLY,
)

data class PathSelection(
    val activePath: NetworkPath?,
    val standbyPaths: List<NetworkPath>,
    val blockedReason: String? = null,
)

data class ConnectivitySnapshot(
    val defaultNetworkId: String? = null,
    val paths: List<NetworkPath> = emptyList(),
    val policy: PathPolicy = PathPolicy(),
    val selection: PathSelection = PathSelection(activePath = null, standbyPaths = emptyList()),
)
