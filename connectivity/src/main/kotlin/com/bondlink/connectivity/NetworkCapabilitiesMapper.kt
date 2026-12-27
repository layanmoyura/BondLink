package com.bondlink.connectivity

import android.net.NetworkCapabilities
import com.bondlink.core.NetworkPath
import com.bondlink.core.PathType

internal object NetworkCapabilitiesMapper {
    fun toNetworkPath(
        networkId: String,
        capabilities: NetworkCapabilities,
        isDefault: Boolean,
        updatedAtEpochMs: Long,
    ): NetworkPath {
        val type = when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> PathType.VPN
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> PathType.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> PathType.CELLULAR
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> PathType.ETHERNET
            else -> PathType.OTHER
        }

        val downstream = capabilities.linkDownstreamBandwidthKbps.takeIf { it > 0 }
        val upstream = capabilities.linkUpstreamBandwidthKbps.takeIf { it > 0 }

        return NetworkPath(
            networkId = networkId,
            type = type,
            hasInternetCapability = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            isMetered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            isDefault = isDefault,
            isNotVpn = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN),
            linkDownstreamKbps = downstream,
            linkUpstreamKbps = upstream,
            lastUpdatedEpochMs = updatedAtEpochMs,
        )
    }
}
