package com.bondlink.ui

import com.bondlink.core.ConnectivitySnapshot
import com.bondlink.core.DiagnosticEvent
import com.bondlink.core.VpnStatus
import com.bondlink.transport.TransportSnapshot

enum class BondLinkTab(val label: String) {
    STATUS("Status"),
    PATHS("Paths"),
    POLICY("Policy"),
    CLOUD("Cloud"),
}

data class BondLinkUiState(
    val selectedTab: BondLinkTab = BondLinkTab.STATUS,
    val connectivity: ConnectivitySnapshot = ConnectivitySnapshot(),
    val vpnStatus: VpnStatus = VpnStatus(),
    val transport: TransportSnapshot = TransportSnapshot(),
    val events: List<DiagnosticEvent> = emptyList(),
    val notificationPermissionGranted: Boolean = true,
)
