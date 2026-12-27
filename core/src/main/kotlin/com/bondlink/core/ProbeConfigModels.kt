package com.bondlink.core

enum class ProbeInterval(val intervalMs: Long, val label: String) {
    CONSERVATIVE_15S(15_000L, "Conservative (15s)"),
    BALANCED_5S(5_000L, "Balanced (5s)"),
    RESPONSIVE_2S(2_000L, "Responsive (2s)"),
}

data class GatewayConfig(
    val host: String = "",
    val port: Int = DEFAULT_ECHO_PORT,
    val probingEnabled: Boolean = false,
    val probeInterval: ProbeInterval = ProbeInterval.BALANCED_5S,
) {
    val isConfigured: Boolean
        get() = host.isNotBlank() && port in 1..65535 &&
            GatewayConfigValidator.validateHost(host) == null

    companion object {
        const val DEFAULT_ECHO_PORT = 51880
    }
}

object GatewayConfigValidator {
    // Reject generic public DNS servers as UDP echo endpoints (prompts/03-path-sockets-failover.md).
    private val DISALLOWED_PUBLIC_DNS = setOf(
        "1.1.1.1",
        "1.0.0.1",
        "8.8.8.8",
        "8.8.4.4",
        "9.9.9.9",
        "149.112.112.112",
        "208.67.222.222",
        "208.67.220.220",
        "2606:4700:4700::1111",
        "2606:4700:4700::1001",
        "2001:4860:4860::8888",
        "2001:4860:4860::8844",
    )

    private val HOSTNAME_REGEX = Regex(
        "^(?=.{1,253}$)(?!-)[A-Za-z0-9-]{1,63}(?<!-)(\\.[A-Za-z0-9-]{1,63}(?<!-))*$",
    )
    private val IPV4_REGEX = Regex(
        "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$",
    )
    private val IPV6_CHARS_REGEX = Regex("^[0-9A-Fa-f:]+$")

    /**
     * Returns null when valid, or an explanatory error message when invalid.
     */
    fun validateHost(rawHost: String): String? {
        val host = rawHost.trim().lowercase()
        if (host.isEmpty()) return "Enter your BondLink gateway hostname or IP address."
        if (host.contains("://") || host.contains("/")) {
            return "Enter only the hostname or IP (without http:// or paths)."
        }
        if (host in DISALLOWED_PUBLIC_DNS) {
            return "Do not use a public DNS server ($host) as a UDP echo endpoint."
        }
        val isIpv4 = IPV4_REGEX.matches(host)
        val isIpv6 = host.contains(":") && IPV6_CHARS_REGEX.matches(host) && !host.contains(":::")
        val isHostname = HOSTNAME_REGEX.matches(host)
        if (!isIpv4 && !isIpv6 && !isHostname) {
            return "Invalid hostname, IPv4, or IPv6 address."
        }
        return null
    }

    fun validatePort(rawPort: String): String? {
        val trimmed = rawPort.trim()
        val parsed = trimmed.toIntOrNull() ?: return "Port must be a number between 1 and 65535."
        return if (parsed in 1..65535) null else "Port must be between 1 and 65535."
    }
}
