package com.bondlink.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bondlink.core.ConnectionMode
import com.bondlink.core.DiagnosticEvent
import com.bondlink.core.GatewayConfig
import com.bondlink.core.PathPolicy
import com.bondlink.core.ProbeInterval
import com.bondlink.ui.components.InfoBannerCard
import com.bondlink.ui.components.SectionHeader
import com.bondlink.ui.components.StatusPill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PolicyScreen(
    policy: PathPolicy,
    gatewayConfig: GatewayConfig,
    events: List<DiagnosticEvent>,
    onAllowCellularChanged: (Boolean) -> Unit,
    onModeSelected: (ConnectionMode) -> Unit,
    onProbeIntervalSelected: (ProbeInterval) -> Unit,
    onClearEventLog: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        InfoBannerCard(
            title = "Data Use & Limitations (FR-01)",
            body = "Cellular use defaults to OFF. When enabled, BondLink may consider mobile data for policy selection and echo probes to your configured gateway only. No traffic payloads, SSIDs, keys, or IPs are logged.",
        )

        // Cellular Opt-In Switch
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
        ) {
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
                        text = "Allow cellular data",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (policy.allowCellular) {
                            "Enabled by user. Mobile data may be selected and probed when a gateway is configured."
                        } else {
                            "Disabled (default). Cellular sockets are never opened or selected."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = policy.allowCellular,
                    onCheckedChange = onAllowCellularChanged,
                )
            }
        }

        // Mode Selection
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SectionHeader(title = "Connection Mode")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = policy.preferredMode == ConnectionMode.WIFI_ONLY,
                        onClick = { onModeSelected(ConnectionMode.WIFI_ONLY) },
                        label = { Text("Wi-Fi only") },
                    )
                    FilterChip(
                        selected = policy.preferredMode == ConnectionMode.SMART_FAILOVER,
                        onClick = { onModeSelected(ConnectionMode.SMART_FAILOVER) },
                        label = { Text("Smart failover") },
                    )
                    FilterChip(
                        selected = policy.preferredMode == ConnectionMode.CELLULAR_ONLY,
                        onClick = { onModeSelected(ConnectionMode.CELLULAR_ONLY) },
                        label = {
                            Text(if (policy.allowCellular) "Cellular only" else "Cellular only (opt-in off)")
                        },
                    )
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hybrid multipath bonding",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Locked until Stage 3b encrypted tunnel, leak tests, and Stage 5 reorder/CC pass.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusPill(text = "STAGE 5")
                }
            }
        }

        // Adaptive Probe Interval
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SectionHeader(title = "Echo Probe Interval (Battery-aware)")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ProbeInterval.entries.forEach { interval ->
                        FilterChip(
                            selected = gatewayConfig.probeInterval == interval,
                            onClick = { onProbeIntervalSelected(interval) },
                            label = { Text(interval.label) },
                        )
                    }
                }
            }
        }

        // Bounded Non-PII Diagnostic Log
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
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
                        text = "Diagnostic Events (${events.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (events.isNotEmpty()) {
                        TextButton(onClick = onClearEventLog) {
                            Text("Clear")
                        }
                    }
                }
                if (events.isEmpty()) {
                    Text(
                        text = "No events recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
                    events.take(15).forEach { event ->
                        Text(
                            text = "[${timeFmt.format(Date(event.timestampEpochMs))}] ${event.category}: ${event.message}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}
