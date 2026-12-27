package com.bondlink.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectivityStateReducerTest {

    @Test
    fun defaultNetworkCallbackBeforePathUpdateSynchronizesFlag() {
        val reducer = ConnectivityStateReducer()
        reducer.onDefaultNetworkChanged("wifi-100")

        val snap = reducer.onPathUpdated(
            NetworkPath(
                networkId = "wifi-100",
                type = PathType.WIFI,
                hasInternetCapability = true,
                isValidated = true,
                isMetered = false,
                isDefault = false,
                isNotVpn = true,
            ),
        )

        assertEquals("wifi-100", snap.defaultNetworkId)
        assertEquals(1, snap.paths.size)
        assertTrue(snap.paths.first().isDefault)
        assertEquals("wifi-100", snap.selection.activePath?.networkId)
    }

    @Test
    fun duplicateUpdatesReplaceExistingEntryWithoutDuplicating() {
        val reducer = ConnectivityStateReducer()
        reducer.onPathUpdated(network("wifi-1", PathType.WIFI, validated = false))
        val snap = reducer.onPathUpdated(network("wifi-1", PathType.WIFI, validated = true))

        assertEquals(1, snap.paths.size)
        assertTrue(snap.paths.first().isValidated)
    }

    @Test
    fun losingWifiTriggersFailoverOnlyWhenCellularAllowed() {
        val reducer = ConnectivityStateReducer(
            initialPolicy = PathPolicy(
                allowCellular = false,
                preferredMode = ConnectionMode.SMART_FAILOVER,
            ),
        )
        reducer.onDefaultNetworkChanged("wifi-1")
        reducer.onPathUpdated(network("wifi-1", PathType.WIFI, validated = true))
        reducer.onPathUpdated(network("cell-1", PathType.CELLULAR, validated = true))

        val afterWifiLostBlocked = reducer.onPathLost("wifi-1")
        assertNull(afterWifiLostBlocked.defaultNetworkId)
        assertNull(afterWifiLostBlocked.selection.activePath)
        assertEquals(PathSelector.REASON_CELLULAR_DISABLED, afterWifiLostBlocked.selection.blockedReason)

        val afterOptIn = reducer.onPolicyChanged(
            PathPolicy(allowCellular = true, preferredMode = ConnectionMode.SMART_FAILOVER),
        )
        assertEquals("cell-1", afterOptIn.selection.activePath?.networkId)
        assertNull(afterOptIn.selection.blockedReason)

        val afterOptOut = reducer.onPolicyChanged(
            PathPolicy(allowCellular = false, preferredMode = ConnectionMode.SMART_FAILOVER),
        )
        assertNull(afterOptOut.selection.activePath)
    }

    @Test
    fun defaultSwitchUpdatesFlagsAcrossExistingPaths() {
        val reducer = ConnectivityStateReducer(
            initialPolicy = PathPolicy(allowCellular = true, preferredMode = ConnectionMode.SMART_FAILOVER),
        )
        reducer.onPathUpdated(network("wifi-1", PathType.WIFI, validated = true))
        reducer.onPathUpdated(network("cell-1", PathType.CELLULAR, validated = true))

        val snap1 = reducer.onDefaultNetworkChanged("wifi-1")
        assertTrue(snap1.paths.first { it.networkId == "wifi-1" }.isDefault)
        assertFalse(snap1.paths.first { it.networkId == "cell-1" }.isDefault)

        val snap2 = reducer.onDefaultNetworkChanged("cell-1")
        assertFalse(snap2.paths.first { it.networkId == "wifi-1" }.isDefault)
        assertTrue(snap2.paths.first { it.networkId == "cell-1" }.isDefault)
    }

    private fun network(
        id: String,
        type: PathType,
        validated: Boolean,
    ) = NetworkPath(
        networkId = id,
        type = type,
        hasInternetCapability = true,
        isValidated = validated,
        isMetered = type == PathType.CELLULAR,
        isDefault = false,
        isNotVpn = true,
    )
}
