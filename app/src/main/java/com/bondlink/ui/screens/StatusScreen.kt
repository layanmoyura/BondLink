package com.bondlink.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bondlink.core.PathClassifier
import com.bondlink.core.VpnLifecycleState
import com.bondlink.ui.BondLinkUiState
import com.bondlink.ui.components.InfoBannerCard
import com.bondlink.ui.components.MetricCell
import com.bondlink.ui.components.SectionHeader
import com.bondlink.ui.components.StatusPill
import com.bondlink.ui.components.displayLabel

@Composable
fun StatusScreen(
    state: BondLinkUiState,
    onStartTestTun: () -> Unit,
    onStopTestTun: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenCloudTab: () -> Unit,
    onOpenPathsTab: () -> Unit,
) {
    val vpn = state.vpnStatus
    val activePath = state.connectivity.selection.activePath
    val cloudConfigured = state.transport.config.isConfigured

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero VPN Lifecycle Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (vpn.isActive) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = when (vpn.state) {
                            VpnLifecycleState.ACTIVE_TEST_TUN -> "Test TUN Active"
                            VpnLifecycleState.PREPARING -> "Requesting Consent"
                            VpnLifecycleState.STARTING -> "Starting Test TUN"
                            VpnLifecycleState.STOPPING -> "Stopping Test TUN"
                            VpnLifecycleState.REVOKED -> "VPN Revoked"
                            VpnLifecycleState.ERROR -> "Lifecycle Error"
                            VpnLifecycleState.STOPPED -> "Standby (Monitor Only)"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    StatusPill(
                        text = "NO DEFAULT ROUTE",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }

                Text(
                    text = if (vpn.isActive) {
                        "Isolated test TUN is up (${vpn.interfaceAddress ?: "—"}, MTU ${vpn.mtu ?: "—"}). Normal device traffic is NOT routed or encrypted."
                    } else {
                        "Normal internet traffic is unaffected. Start the test TUN to verify Android VpnService consent, notification, and safe teardown."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                vpn.errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (vpn.isActive || vpn.state == VpnLifecycleState.STARTING) {
                        Button(
                            onClick = onStopTestTun,
                            enabled = vpn.state != VpnLifecycleState.STOPPING,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Stop Test TUN")
                        }
                    } else {
                        Button(
                            onClick = onStartTestTun,
                            enabled = !vpn.isBusy,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Start Test TUN")
                        }
                    }
                    OutlinedButton(onClick = onOpenPathsTab) {
                        Text("Paths")
                    }
                }
            }
        }

        if (!state.notificationPermissionGranted) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Notifications disabled",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Grant notification permission so Android 13+ shows the VPN lifecycle notification.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    TextButton(onClick = onRequestNotificationPermission) {
                        Text("Allow")
                    }
                }
            }
        }

        // At-a-glance Summary Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionHeader(title = "Connection Summary")
                Row(modifier = Modifier.fillMaxWidth()) {
                    MetricCell(
                        label = "Selected Path",
                        value = activePath?.let {
                            "${it.type.displayLabel()} (${PathClassifier.classifyHealth(it).displayLabel()})"
                        } ?: "None",
                        modifier = Modifier.weight(1f),
                    )
                    MetricCell(
                        label = "Cellular Policy",
                        value = if (state.connectivity.policy.allowCellular) "Allowed" else "OFF (Default)",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    MetricCell(
                        label = "Policy Mode",
                        value = state.connectivity.policy.preferredMode.name
                            .lowercase()
                            .replace('_', ' ')
                            .replaceFirstChar { it.uppercase() },
                        modifier = Modifier.weight(1f),
                    )
                    MetricCell(
                        label = "Echo Gateway",
                        value = when {
                            !cloudConfigured -> "Not Configured"
                            state.transport.config.probingEnabled -> "Probing Active"
                            else -> "Paused"
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                state.connectivity.selection.blockedReason?.let { reason ->
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Cloud Readiness Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (cloudConfigured) "Cloud Echo Gateway Configured" else "Ready for Cloud Gateway Config",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = if (cloudConfigured) {
                        "Endpoint: ${state.transport.config.host}:${state.transport.config.port} (UDP echo probes only — no user traffic forwarded yet)."
                    } else {
                        "App modules and UI are ready. When your Linux VPS is deployed, enter its host & UDP port in the Cloud tab to enable RTT/loss probing and failover testing."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                TextButton(onClick = onOpenCloudTab) {
                    Text(if (cloudConfigured) "Manage Cloud Config" else "Open Cloud Config")
                }
            }
        }

        InfoBannerCard(
            title = "Honest Prototype Notice",
            body = "BondLink does NOT encrypt, tunnel, or aggregate internet traffic yet. Android does not automatically merge Wi-Fi and cellular bandwidth. Full encrypted VPN and multipath bonding require completing the Stage 3a/3b gateway & leak-test gates.",
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}
