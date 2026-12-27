package com.bondlink.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bondlink.core.ConnectionMode
import com.bondlink.core.GatewayConfig
import com.bondlink.core.ProbeInterval
import com.bondlink.ui.components.StatusPill
import com.bondlink.ui.screens.CloudScreen
import com.bondlink.ui.screens.PathsScreen
import com.bondlink.ui.screens.PolicyScreen
import com.bondlink.ui.screens.StatusScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BondLinkApp(
    state: BondLinkUiState,
    onSelectTab: (BondLinkTab) -> Unit,
    onStartTestTun: () -> Unit,
    onStopTestTun: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onAllowCellularChanged: (Boolean) -> Unit,
    onModeSelected: (ConnectionMode) -> Unit,
    onProbeIntervalSelected: (ProbeInterval) -> Unit,
    onSaveGatewayConfig: (GatewayConfig) -> Unit,
    onClearGatewayConfig: () -> Unit,
    onClearEventLog: () -> Unit,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                title = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "BondLink",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        StatusPill(
                            text = if (state.vpnStatus.isActive) "TEST TUN • NO ROUTE" else "PRE-CLOUD BUILD",
                            containerColor = if (state.vpnStatus.isActive) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = if (state.vpnStatus.isActive) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                        )
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                BondLinkTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        BondLinkTab.STATUS -> Icons.Default.Home
                        BondLinkTab.PATHS -> Icons.Default.List
                        BondLinkTab.POLICY -> Icons.Default.Settings
                        BondLinkTab.CLOUD -> Icons.Default.Build
                    }
                    NavigationBarItem(
                        selected = state.selectedTab == tab,
                        onClick = { onSelectTab(tab) },
                        icon = { Icon(icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (state.selectedTab) {
                BondLinkTab.STATUS -> StatusScreen(
                    state = state,
                    onStartTestTun = onStartTestTun,
                    onStopTestTun = onStopTestTun,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onOpenCloudTab = { onSelectTab(BondLinkTab.CLOUD) },
                    onOpenPathsTab = { onSelectTab(BondLinkTab.PATHS) },
                )

                BondLinkTab.PATHS -> PathsScreen(
                    connectivity = state.connectivity,
                    transport = state.transport,
                    onOpenCloudTab = { onSelectTab(BondLinkTab.CLOUD) },
                )

                BondLinkTab.POLICY -> PolicyScreen(
                    policy = state.connectivity.policy,
                    gatewayConfig = state.transport.config,
                    events = state.events,
                    onAllowCellularChanged = onAllowCellularChanged,
                    onModeSelected = onModeSelected,
                    onProbeIntervalSelected = onProbeIntervalSelected,
                    onClearEventLog = onClearEventLog,
                )

                BondLinkTab.CLOUD -> CloudScreen(
                    config = state.transport.config,
                    lastProbeError = state.transport.lastProbeError,
                    onSaveConfig = onSaveGatewayConfig,
                    onClearConfig = onClearGatewayConfig,
                )
            }
        }
    }
}
