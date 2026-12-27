package com.bondlink.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PathPolicyEngineTest {

    @Test
    fun defaultPolicyDisablesCellularAndUsesWifiOnly() {
        val policy = PathPolicy()
        assertFalse(policy.allowCellular)
        assertEquals(ConnectionMode.WIFI_ONLY, policy.preferredMode)
    }

    @Test
    fun classifyHealthCoversAllStates() {
        assertEquals(
            PathHealth.VALIDATED,
            PathClassifier.classifyHealth(path(id = "1", type = PathType.WIFI, validated = true)),
        )
        assertEquals(
            PathHealth.UNVALIDATED,
            PathClassifier.classifyHealth(path(id = "2", type = PathType.WIFI, validated = false)),
        )
        assertEquals(
            PathHealth.NO_INTERNET,
            PathClassifier.classifyHealth(
                path(id = "3", type = PathType.WIFI, hasInternet = false, validated = false),
            ),
        )
    }

    @Test
    fun vpnAndNonInternetPathsAreIneligible() {
        val policy = PathPolicy(allowCellular = true, preferredMode = ConnectionMode.SMART_FAILOVER)
        assertFalse(
            PathClassifier.isEligible(path(id = "vpn1", type = PathType.VPN, isNotVpn = false), policy),
        )
        assertFalse(
            PathClassifier.isEligible(path(id = "wifi-novpn", type = PathType.WIFI, isNotVpn = false), policy),
        )
        assertFalse(
            PathClassifier.isEligible(path(id = "wifi-noint", type = PathType.WIFI, hasInternet = false), policy),
        )
        assertTrue(
            PathClassifier.isEligible(path(id = "cell1", type = PathType.CELLULAR), policy),
        )
    }

    @Test
    fun cellularIsNeverSelectedWhenDisabledEvenIfOnlyValidatedDefault() {
        val cellular = path(id = "cell-1", type = PathType.CELLULAR, validated = true, isDefault = true)
        val selection = PathSelector.select(
            paths = listOf(cellular),
            policy = PathPolicy(allowCellular = false, preferredMode = ConnectionMode.SMART_FAILOVER),
        )
        assertNull(selection.activePath)
        assertEquals(PathSelector.REASON_CELLULAR_DISABLED, selection.blockedReason)
    }

    @Test
    fun cellularOnlyBlockedWhenOptInOffAndSelectsWhenOptInOn() {
        val cellular = path(id = "cell-1", type = PathType.CELLULAR, validated = true)
        val blocked = PathSelector.select(
            paths = listOf(cellular),
            policy = PathPolicy(allowCellular = false, preferredMode = ConnectionMode.CELLULAR_ONLY),
        )
        assertNull(blocked.activePath)
        assertEquals(PathSelector.REASON_CELLULAR_DISABLED, blocked.blockedReason)

        val allowed = PathSelector.select(
            paths = listOf(cellular),
            policy = PathPolicy(allowCellular = true, preferredMode = ConnectionMode.CELLULAR_ONLY),
        )
        assertEquals("cell-1", allowed.activePath?.networkId)
        assertNull(allowed.blockedReason)
    }

    @Test
    fun wifiOnlyIgnoresCellularEvenWhenCellularAllowed() {
        val cellular = path(id = "cell-1", type = PathType.CELLULAR, validated = true, isDefault = true)
        val selection = PathSelector.select(
            paths = listOf(cellular),
            policy = PathPolicy(allowCellular = true, preferredMode = ConnectionMode.WIFI_ONLY),
        )
        assertNull(selection.activePath)
        assertEquals(PathSelector.REASON_NO_WIFI, selection.blockedReason)
    }

    @Test
    fun smartFailoverPrefersValidatedWifiOverValidatedCellular() {
        val wifi = path(id = "wifi-1", type = PathType.WIFI, validated = true, isDefault = false)
        val cell = path(id = "cell-1", type = PathType.CELLULAR, validated = true, isDefault = true)
        val selection = PathSelector.select(
            paths = listOf(cell, wifi),
            policy = PathPolicy(allowCellular = true, preferredMode = ConnectionMode.SMART_FAILOVER),
        )
        assertEquals("wifi-1", selection.activePath?.networkId)
        assertEquals(listOf("cell-1"), selection.standbyPaths.map { it.networkId })
        assertNull(selection.blockedReason)
    }

    @Test
    fun smartFailoverPrefersValidatedCellularOverUnvalidatedWifi() {
        val wifi = path(id = "wifi-1", type = PathType.WIFI, validated = false, isDefault = true)
        val cell = path(id = "cell-1", type = PathType.CELLULAR, validated = true, isDefault = false)
        val selection = PathSelector.select(
            paths = listOf(wifi, cell),
            policy = PathPolicy(allowCellular = true, preferredMode = ConnectionMode.SMART_FAILOVER),
        )
        assertEquals("cell-1", selection.activePath?.networkId)
        assertEquals(listOf("wifi-1"), selection.standbyPaths.map { it.networkId })
    }

    @Test
    fun tieBreakPrefersDefaultThenNetworkId() {
        val wifiB = path(id = "wifi-b", type = PathType.WIFI, validated = true, isDefault = false)
        val wifiA = path(id = "wifi-a", type = PathType.WIFI, validated = true, isDefault = false)
        val wifiDefault = path(id = "wifi-z", type = PathType.WIFI, validated = true, isDefault = true)

        val withDefault = PathSelector.select(
            paths = listOf(wifiB, wifiA, wifiDefault),
            policy = PathPolicy(preferredMode = ConnectionMode.WIFI_ONLY),
        )
        assertEquals("wifi-z", withDefault.activePath?.networkId)

        val withoutDefault = PathSelector.select(
            paths = listOf(wifiB, wifiA),
            policy = PathPolicy(preferredMode = ConnectionMode.WIFI_ONLY),
        )
        assertEquals("wifi-a", withoutDefault.activePath?.networkId)
    }

    private fun path(
        id: String,
        type: PathType,
        hasInternet: Boolean = true,
        validated: Boolean = true,
        isMetered: Boolean = type == PathType.CELLULAR,
        isDefault: Boolean = false,
        isNotVpn: Boolean = true,
    ) = NetworkPath(
        networkId = id,
        type = type,
        hasInternetCapability = hasInternet,
        isValidated = validated,
        isMetered = isMetered,
        isDefault = isDefault,
        isNotVpn = isNotVpn,
    )
}
