package com.bondlink.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VpnLifecycleReducerTest {

    @Test
    fun fullHappyPathStartAndStopNeverSetsDefaultRoute() {
        var status = VpnStatus()
        assertEquals(VpnLifecycleState.STOPPED, status.state)
        assertFalse(status.hasDefaultRoute)

        status = VpnLifecycleReducer.reduce(status, VpnLifecycleEvent.RequestPrepare, 10L)
        assertEquals(VpnLifecycleState.PREPARING, status.state)

        status = VpnLifecycleReducer.reduce(status, VpnLifecycleEvent.StartRequested, 20L)
        assertEquals(VpnLifecycleState.STARTING, status.state)
        assertTrue(status.isBusy)

        status = VpnLifecycleReducer.reduce(
            status,
            VpnLifecycleEvent.TunEstablished("10.255.255.1/32", 1400),
            30L,
        )
        assertEquals(VpnLifecycleState.ACTIVE_TEST_TUN, status.state)
        assertEquals("10.255.255.1/32", status.interfaceAddress)
        assertEquals(1400, status.mtu)
        assertFalse(status.hasDefaultRoute)
        assertTrue(status.isActive)

        status = VpnLifecycleReducer.reduce(status, VpnLifecycleEvent.StopRequested, 40L)
        assertEquals(VpnLifecycleState.STOPPING, status.state)

        status = VpnLifecycleReducer.reduce(status, VpnLifecycleEvent.Stopped, 50L)
        assertEquals(VpnLifecycleState.STOPPED, status.state)
        assertNull(status.interfaceAddress)
        assertFalse(status.hasDefaultRoute)
    }

    @Test
    fun revokeAndConsentDeniedAndFailureHandleCleanly() {
        val active = VpnLifecycleReducer.reduce(
            VpnStatus(),
            VpnLifecycleEvent.TunEstablished("10.255.255.1/32", 1400),
            1L,
        )
        val revoked = VpnLifecycleReducer.reduce(active, VpnLifecycleEvent.Revoked, 2L)
        assertEquals(VpnLifecycleState.REVOKED, revoked.state)
        assertFalse(revoked.hasDefaultRoute)

        val denied = VpnLifecycleReducer.reduce(
            VpnStatus(state = VpnLifecycleState.PREPARING),
            VpnLifecycleEvent.ConsentDenied,
            3L,
        )
        assertEquals(VpnLifecycleState.STOPPED, denied.state)
        assertTrue(denied.errorMessage!!.contains("denied"))

        val failed = VpnLifecycleReducer.reduce(
            VpnStatus(state = VpnLifecycleState.STARTING),
            VpnLifecycleEvent.Failed("TUN builder returned null"),
            4L,
        )
        assertEquals(VpnLifecycleState.ERROR, failed.state)
        assertEquals("TUN builder returned null", failed.errorMessage)
    }

    @Test
    fun duplicateStartAndStopAreIdempotent() {
        val active = VpnStatus(state = VpnLifecycleState.ACTIVE_TEST_TUN, interfaceAddress = "10.255.255.1/32", mtu = 1400)
        assertEquals(active, VpnLifecycleReducer.reduce(active, VpnLifecycleEvent.StartRequested, 99L))
        assertEquals(active, VpnLifecycleReducer.reduce(active, VpnLifecycleEvent.RequestPrepare, 99L))

        val stopped = VpnStatus(state = VpnLifecycleState.STOPPED)
        assertEquals(stopped, VpnLifecycleReducer.reduce(stopped, VpnLifecycleEvent.StopRequested, 99L))
    }
}
