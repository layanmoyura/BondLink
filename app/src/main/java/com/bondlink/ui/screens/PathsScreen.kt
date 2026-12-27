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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bondlink.core.ConnectivitySnapshot
import com.bondlink.core.NetworkPath
import com.bondlink.core.PathClassifier
import com.bondlink.core.PathProbeMetrics
import com.bondlink.core.PathType
import com.bondlink.transport.TransportSnapshot
import com.bondlink.ui.components.InfoBannerCard
import com.bondlink.ui.components.MetricCell
import com.bondlink.ui.components.SectionHeader
import com.bondlink.ui.components.StatusPill
import com.bondlink.ui.components.displayLabel
import java.util.Locale

@Composable
fun PathsScreen(
    connectivity: ConnectivitySnapshot,
    transport: TransportSnapshot,
    onOpenCloudTab: () -> Unit,
) {
    val hasWifi = connectivity.paths.any { it.type == PathType.WIFI }
    val hasCellular = connectivity.paths.any { it.type == PathType.CELLULAR }
    val decision = transport.failoverDecision

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Failover Controller Status
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SectionHeader(
                    title = "Failover Controller",
                    trailing = if (transport.isProbingLoopActive) "PROBING" else "PASSIVE",
                )
                Text(
                    text = decision.activeNetworkId?.let { "Active Handle: $it" } ?: "No active path selected",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = decision.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                transport.lastProbeError?.let { err ->
                    Text(
                        text = "Last probe error: $err",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (!transport.config.isConfigured) {
                    TextButton(onClick = onOpenCloudTab) {
                        Text("Configure echo gateway for RTT & loss metrics")
                    }
                }
            }
        }

        SectionHeader(
            title = "Discovered Networks",
            trailing = "${connectivity.paths.size} found",
        )

        if (connectivity.paths.isEmpty()) {
            InfoBannerCard(
                title = "No internet-capable networks reported",
                body = "Turn on Wi-Fi (or enable cellular data and opt-in under Policy) to inspect live Android Network objects.",
            )
        } else {
            connectivity.paths.forEach { path ->
                PathDetailCard(
                    path = path,
                    metrics = transport.metricsByNetworkId[path.networkId],
                    isFailoverActive = decision.activeNetworkId == path.networkId,
                )
            }
        }

        if (hasWifi && !hasCellular) {
            InfoBannerCard(
                title = "Passive cellular discovery note (Android 8–15)",
                body = "When Wi-Fi is validated, Android may suspend idle mobile data until an app explicitly requests it. BondLink keeps passive monitoring here to avoid unintended battery or data drain.",
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PathDetailCard(
    path: NetworkPath,
    metrics: PathProbeMetrics?,
    isFailoverActive: Boolean,
) {
    val health = PathClassifier.classifyHealth(path)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isFailoverActive) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = path.type.displayLabel(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Handle ${path.networkId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isFailoverActive) {
                    StatusPill(
                        text = "SELECTED",
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                if (path.isDefault) StatusPill(text = "DEFAULT")
                StatusPill(text = if (path.hasInternetCapability) "INTERNET" else "NO INTERNET")
                StatusPill(text = health.displayLabel())
                StatusPill(text = if (path.isMetered) "METERED" else "UNMETERED")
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

            if (metrics != null) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    MetricCell(
                        label = "Probe State",
                        value = metrics.state.displayLabel(),
                        modifier = Modifier.weight(1f),
                    )
                    MetricCell(
                        label = "RTT (EWMA)",
                        value = metrics.smoothedRttMs?.let {
                            String.format(Locale.US, "%.1f ms", it)
                        } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                    MetricCell(
                        label = "Loss",
                        value = String.format(Locale.US, "%.0f%%", metrics.lossFraction * 100.0),
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = "Echo probe counters: ${metrics.probesReceived}/${metrics.probesSent} ok • ↑ ${metrics.bytesSent} B  ↓ ${metrics.bytesReceived} B",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
