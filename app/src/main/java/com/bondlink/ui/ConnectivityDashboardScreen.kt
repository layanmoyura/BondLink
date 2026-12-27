package com.bondlink.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.bondlink.R
import com.bondlink.core.ConnectionMode
import com.bondlink.core.ConnectivitySnapshot
import com.bondlink.core.NetworkPath
import com.bondlink.core.PathClassifier
import com.bondlink.core.PathHealth
import com.bondlink.core.PathPolicy
import com.bondlink.core.PathSelection
import com.bondlink.core.PathType
import com.bondlink.ui.theme.BondLinkTheme

@Composable
fun ConnectivityDashboardScreen(
    snapshot: ConnectivitySnapshot,
    onAllowCellularChanged: (Boolean) -> Unit,
    onModeSelected: (ConnectionMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasWifi = snapshot.paths.any { it.type == PathType.WIFI }
    val hasCellular = snapshot.paths.any { it.type == PathType.CELLULAR }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HeaderSection()
        DisclosureCard()
        CellularPolicyCard(
            allowCellular = snapshot.policy.allowCellular,
            onAllowCellularChanged = onAllowCellularChanged,
        )
        ModeSelectorSection(
            selectedMode = snapshot.policy.preferredMode,
            allowCellular = snapshot.policy.allowCellular,
            onModeSelected = onModeSelected,
        )
        SelectedPathCard(selection = snapshot.selection)
        DiscoveredNetworksSection(
            paths = snapshot.paths,
            showPassiveCellularNote = hasWifi && !hasCellular,
        )
    }
}

@Composable
private fun HeaderSection() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.small,
        ) {
            Text(
                text = stringResource(R.string.stage_badge),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun DisclosureCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.disclosure_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.disclosure_body),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun CellularPolicyCard(
    allowCellular: Boolean,
    onAllowCellularChanged: (Boolean) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.cellular_policy_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(
                        if (allowCellular) R.string.cellular_policy_on else R.string.cellular_policy_off,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = allowCellular,
                onCheckedChange = onAllowCellularChanged,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModeSelectorSection(
    selectedMode: ConnectionMode,
    allowCellular: Boolean,
    onModeSelected: (ConnectionMode) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.mode_section_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FilterChip(
                selected = selectedMode == ConnectionMode.WIFI_ONLY,
                onClick = { onModeSelected(ConnectionMode.WIFI_ONLY) },
                label = { Text(stringResource(R.string.mode_wifi_only)) },
            )
            FilterChip(
                selected = selectedMode == ConnectionMode.SMART_FAILOVER,
                onClick = { onModeSelected(ConnectionMode.SMART_FAILOVER) },
                label = { Text(stringResource(R.string.mode_smart_failover)) },
            )
            FilterChip(
                selected = selectedMode == ConnectionMode.CELLULAR_ONLY,
                onClick = { onModeSelected(ConnectionMode.CELLULAR_ONLY) },
                label = {
                    val label = stringResource(R.string.mode_cellular_only)
                    Text(if (allowCellular) label else "$label (opt-in off)")
                },
            )
        }
    }
}

@Composable
private fun SelectedPathCard(selection: PathSelection) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (selection.activePath != null) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.selection_section_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            val active = selection.activePath
            if (active != null) {
                val health = PathClassifier.classifyHealth(active)
                Text(
                    text = "${active.type.displayLabel()} • Handle ${active.networkId} • ${health.displayLabel()}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (selection.standbyPaths.isNotEmpty()) {
                    val standbyText = selection.standbyPaths.joinToString(", ") {
                        "${it.type.displayLabel()} (${it.networkId})"
                    }
                    Text(
                        text = "Standby: $standbyText",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.selection_none),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                selection.blockedReason?.let { reason ->
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Text(
                text = stringResource(R.string.selection_disclaimer),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun DiscoveredNetworksSection(
    paths: List<NetworkPath>,
    showPassiveCellularNote: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "${stringResource(R.string.networks_section_title)} (${paths.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        if (paths.isEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.networks_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            paths.forEach { path ->
                NetworkPathCard(path = path)
            }
        }
        if (showPassiveCellularNote) {
            Text(
                text = stringResource(R.string.passive_cellular_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NetworkPathCard(path: NetworkPath) {
    val health = PathClassifier.classifyHealth(path)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = path.type.displayLabel(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Handle ${path.networkId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (path.isDefault) {
                    StatusChip("DEFAULT")
                }
                StatusChip(if (path.hasInternetCapability) "INTERNET" else "NO INTERNET")
                StatusChip(health.displayLabel())
                StatusChip(if (path.isMetered) "METERED" else "UNMETERED")
            }
            if (path.linkDownstreamKbps != null || path.linkUpstreamKbps != null) {
                val down = path.linkDownstreamKbps?.let { "$it kbps" } ?: "—"
                val up = path.linkUpstreamKbps?.let { "$it kbps" } ?: "—"
                Text(
                    text = "OS link estimate (not measured): ↓ $down  ↑ $up",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StatusChip(label: String) {
    AssistChip(
        onClick = {},
        enabled = false,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
    )
}

private fun PathType.displayLabel(): String = when (this) {
    PathType.WIFI -> "Wi-Fi"
    PathType.CELLULAR -> "Cellular"
    PathType.ETHERNET -> "Ethernet"
    PathType.VPN -> "VPN"
    PathType.OTHER -> "Other"
}

private fun PathHealth.displayLabel(): String = when (this) {
    PathHealth.VALIDATED -> "VALIDATED"
    PathHealth.UNVALIDATED -> "UNVALIDATED"
    PathHealth.NO_INTERNET -> "NO INTERNET"
}

@Preview(showBackground = true)
@Composable
private fun DashboardPreview() {
    val wifi = NetworkPath(
        networkId = "101",
        type = PathType.WIFI,
        hasInternetCapability = true,
        isValidated = true,
        isMetered = false,
        isDefault = true,
        isNotVpn = true,
        linkDownstreamKbps = 54000,
        linkUpstreamKbps = 12000,
    )
    BondLinkTheme {
        ConnectivityDashboardScreen(
            snapshot = ConnectivitySnapshot(
                defaultNetworkId = "101",
                paths = listOf(wifi),
                policy = PathPolicy(allowCellular = false, preferredMode = ConnectionMode.SMART_FAILOVER),
                selection = PathSelection(activePath = wifi, standbyPaths = emptyList()),
            ),
            onAllowCellularChanged = {},
            onModeSelected = {},
        )
    }
}
