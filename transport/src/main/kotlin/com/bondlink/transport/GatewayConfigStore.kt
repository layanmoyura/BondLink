package com.bondlink.transport

import android.content.Context
import com.bondlink.core.GatewayConfig
import com.bondlink.core.ProbeInterval

/**
 * Persists user-entered BondLink gateway settings.
 * Defaults to unconfigured (blank host, probing disabled) so no unsolicited traffic is sent.
 */
class GatewayConfigStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): GatewayConfig {
        val host = prefs.getString(KEY_HOST, "")?.trim().orEmpty()
        val port = prefs.getInt(KEY_PORT, GatewayConfig.DEFAULT_ECHO_PORT)
            .takeIf { it in 1..65535 } ?: GatewayConfig.DEFAULT_ECHO_PORT
        val probingEnabled = prefs.getBoolean(KEY_PROBING_ENABLED, false)
        val intervalName = prefs.getString(KEY_INTERVAL, ProbeInterval.BALANCED_5S.name)
        val interval = runCatching {
            ProbeInterval.valueOf(intervalName ?: ProbeInterval.BALANCED_5S.name)
        }.getOrDefault(ProbeInterval.BALANCED_5S)

        val candidate = GatewayConfig(
            host = host,
            port = port,
            probingEnabled = probingEnabled,
            probeInterval = interval,
        )
        // Safety guard: never leave probing enabled without a valid endpoint.
        return if (!candidate.isConfigured && candidate.probingEnabled) {
            candidate.copy(probingEnabled = false)
        } else {
            candidate
        }
    }

    fun save(config: GatewayConfig) {
        val safeProbing = config.probingEnabled && config.isConfigured
        prefs.edit()
            .putString(KEY_HOST, config.host.trim())
            .putInt(KEY_PORT, config.port)
            .putBoolean(KEY_PROBING_ENABLED, safeProbing)
            .putString(KEY_INTERVAL, config.probeInterval.name)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "bondlink_gateway_config"
        private const val KEY_HOST = "host"
        private const val KEY_PORT = "port"
        private const val KEY_PROBING_ENABLED = "probing_enabled"
        private const val KEY_INTERVAL = "probe_interval"
    }
}
