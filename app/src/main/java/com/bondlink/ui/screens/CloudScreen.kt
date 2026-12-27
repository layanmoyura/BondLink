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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bondlink.core.GatewayConfig
import com.bondlink.core.GatewayConfigValidator
import com.bondlink.ui.components.InfoBannerCard
import com.bondlink.ui.components.SectionHeader
import com.bondlink.ui.components.StatusPill

@Composable
fun CloudScreen(
    config: GatewayConfig,
    lastProbeError: String?,
    onSaveConfig: (GatewayConfig) -> Unit,
    onClearConfig: () -> Unit,
) {
    var hostInput by remember { mutableStateOf(config.host) }
    var portInput by remember { mutableStateOf(config.port.toString()) }
    var probingEnabled by remember { mutableStateOf(config.probingEnabled) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(config.host, config.port, config.probingEnabled) {
        hostInput = config.host
        portInput = config.port.toString()
        probingEnabled = config.probingEnabled
    }

    val hostError = if (hostInput.isNotBlank()) GatewayConfigValidator.validateHost(hostInput) else null
    val portError = GatewayConfigValidator.validatePort(portInput)
    val canSave = hostInput.isNotBlank() && hostError == null && portError == null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        InfoBannerCard(
            title = "Self-Hosted Cloud Gateway (Echo Probe)",
            body = "Enter your own Linux VPS running bondlink-gateway (UDP echo responder). Generic public DNS servers (e.g. 1.1.1.1, 8.8.8.8) are rejected. No secrets or private keys are needed at this stage.",
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionHeader(
                    title = "Endpoint Settings",
                    trailing = if (config.isConfigured) "SAVED" else "UNCONFIGURED",
                )

                OutlinedTextField(
                    value = hostInput,
                    onValueChange = {
                        hostInput = it
                        feedbackMessage = null
                    },
                    label = { Text("Gateway Hostname or IP") },
                    placeholder = { Text("e.g. gw.example.com") },
                    isError = hostError != null,
                    supportingText = hostError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = portInput,
                    onValueChange = {
                        portInput = it.filter { ch -> ch.isDigit() }
                        feedbackMessage = null
                    },
                    label = { Text("UDP Echo Port") },
                    placeholder = { Text(GatewayConfig.DEFAULT_ECHO_PORT.toString()) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = portError != null,
                    supportingText = portError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                    ) {
                        Text(
                            text = "Enable echo probing",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Sends tiny BNDL PING probes over each eligible path.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = probingEnabled && canSave,
                        enabled = canSave,
                        onCheckedChange = { probingEnabled = it },
                    )
                }

                feedbackMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                lastProbeError?.let { err ->
                    Text(
                        text = "Latest probe error: $err",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = {
                            val parsedPort = portInput.trim().toIntOrNull() ?: GatewayConfig.DEFAULT_ECHO_PORT
                            onSaveConfig(
                                config.copy(
                                    host = hostInput.trim(),
                                    port = parsedPort,
                                    probingEnabled = probingEnabled,
                                ),
                            )
                            feedbackMessage = if (probingEnabled) {
                                "Saved and echo probing enabled."
                            } else {
                                "Saved (echo probing paused)."
                            }
                        },
                        enabled = canSave,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Save Config")
                    }
                    OutlinedButton(
                        onClick = {
                            onClearConfig()
                            hostInput = ""
                            portInput = GatewayConfig.DEFAULT_ECHO_PORT.toString()
                            probingEnabled = false
                            feedbackMessage = "Cleared gateway configuration."
                        },
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        // VPS Setup Checklist
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SectionHeader(title = "Cloud VPS Setup Steps")
                ChecklistRow("1. Build Rust gateway", "gateway/ (cargo build --release)")
                ChecklistRow("2. Install systemd unit", "gateway/deploy/bondlink-gateway.service")
                ChecklistRow("3. Open UDP port only", "51880/udp (see firewall-rules.md)")
                ChecklistRow("4. Enter host above", "Enable echo probing and check Paths tab")
            }
        }

        // Security & Release Gates
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SectionHeader(title = "Release Readiness Gates")
                GateRow("Connectivity monitor & cellular default OFF", "READY")
                GateRow("VpnService lifecycle (no default route)", "READY")
                GateRow("Per-Network UDP echo probes & failover", "READY")
                GateRow("Stage 3a crypto design review", "DOC DONE")
                GateRow("Encrypted TUN forwarding & NAT", "PENDING VPS")
                GateRow("DNS / IPv4 / IPv6 leak tests", "PENDING VPS")
                GateRow("Concurrent multipath bonding", "STAGE 5")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun ChecklistRow(step: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = step,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GateRow(label: String, status: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
        )
        StatusPill(text = status)
    }
}
