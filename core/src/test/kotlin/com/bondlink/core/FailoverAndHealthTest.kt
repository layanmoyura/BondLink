package com.bondlink.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FailoverAndHealthTest {

    @Test
    fun healthTrackerTransitionsHealthyDegradedFailedAndRecovers() {
        val tracker = PathHealthTracker(failedAfterConsecutiveTimeouts = 3, degradedRttThresholdMs = 200.0)
        val p0 = tracker.recordProbeSent("wifi-1", 24, 100L)
        assertEquals(ProbeHealthState.PROBING, p0.state)
        assertEquals(1L, p0.probesSent)
        assertEquals(24L, p0.bytesSent)

        val p1 = tracker.recordProbeSuccess("wifi-1", 40.0, 24, 140L)
        assertEquals(ProbeHealthState.HEALTHY, p1.state)
        assertEquals(40.0, p1.smoothedRttMs!!, 0.01)

        // Single failure degrades but does not mark FAILED yet
        assertEquals(ProbeHealthState.DEGRADED, tracker.recordProbeFailure("wifi-1", 200L).state)
        assertEquals(ProbeHealthState.DEGRADED, tracker.recordProbeFailure("wifi-1", 300L).state)
        assertEquals(ProbeHealthState.FAILED, tracker.recordProbeFailure("wifi-1", 400L).state)

        // Recovery clears consecutive failure count
        val recovered = tracker.recordProbeSuccess("wifi-1", 50.0, 24, 500L)
        assertEquals(ProbeHealthState.HEALTHY, recovered.state)
        assertEquals(0, recovered.consecutiveFailures)
    }

    @Test
    fun failoverHonorsCooldownAndImmediatelySwitchesOnFailedProbe() {
        val controller = FailoverController(minSwitchCooldownMs = 5_000L)
        val policy = PathPolicy(allowCellular = true, preferredMode = ConnectionMode.SMART_FAILOVER)
        val wifi = path("wifi-1", PathType.WIFI)
        val cell = path("cell-1", PathType.CELLULAR)

        val init = controller.evaluate(
            paths = listOf(wifi, cell),
            policy = policy,
            probeMetrics = mapOf(
                "wifi-1" to PathProbeMetrics("wifi-1", ProbeHealthState.HEALTHY, smoothedRttMs = 30.0),
                "cell-1" to PathProbeMetrics("cell-1", ProbeHealthState.HEALTHY, smoothedRttMs = 60.0),
            ),
            nowEpochMs = 1_000L,
        )
        assertEquals("wifi-1", init.activeNetworkId)
        assertTrue(init.switched)

        // Wi-Fi degrades within cooldown -> stays on Wi-Fi to avoid flapping
        val deferred = controller.evaluate(
            paths = listOf(wifi, cell),
            policy = policy,
            probeMetrics = mapOf(
                "wifi-1" to PathProbeMetrics("wifi-1", ProbeHealthState.DEGRADED, smoothedRttMs = 300.0),
                "cell-1" to PathProbeMetrics("cell-1", ProbeHealthState.HEALTHY, smoothedRttMs = 60.0),
            ),
            nowEpochMs = 2_000L,
        )
        assertEquals("wifi-1", deferred.activeNetworkId)
        assertFalse(deferred.switched)

        // Wi-Fi FAILS probes -> switches IMMEDIATELY despite cooldown
        val immediate = controller.evaluate(
            paths = listOf(wifi, cell),
            policy = policy,
            probeMetrics = mapOf(
                "wifi-1" to PathProbeMetrics("wifi-1", ProbeHealthState.FAILED, smoothedRttMs = 300.0),
                "cell-1" to PathProbeMetrics("cell-1", ProbeHealthState.HEALTHY, smoothedRttMs = 60.0),
            ),
            nowEpochMs = 2_500L,
        )
        assertEquals("cell-1", immediate.activeNetworkId)
        assertTrue(immediate.switched)
    }

    @Test
    fun validatorRejectsBlankUrlsAndPublicDns() {
        assertTrue(GatewayConfigValidator.validateHost("") != null)
        assertTrue(GatewayConfigValidator.validateHost("https://example.com") != null)
        assertTrue(GatewayConfigValidator.validateHost("1.1.1.1") != null)
        assertTrue(GatewayConfigValidator.validateHost("8.8.8.8") != null)
        assertTrue(GatewayConfigValidator.validateHost("9.9.9.9") != null)
        assertNull(GatewayConfigValidator.validateHost("gw.example.com"))
        assertNull(GatewayConfigValidator.validateHost("203.0.113.10"))
        assertNull(GatewayConfigValidator.validateHost("2001:db8::1"))

        assertNull(GatewayConfigValidator.validatePort("51880"))
        assertTrue(GatewayConfigValidator.validatePort("0") != null)
        assertTrue(GatewayConfigValidator.validatePort("70000") != null)
        assertTrue(GatewayConfigValidator.validatePort("abc") != null)
    }

    @Test
    fun reorderBufferReleasesInOrderDropsDuplicatesAndBoundsWindow() {
        val buf = BoundedReorderBuffer<String>(maxWindowSize = 4)
        assertEquals(emptyList<String>(), buf.insert(2, "c"))
        assertEquals(emptyList<String>(), buf.insert(1, "b"))
        assertEquals(listOf("a", "b", "c"), buf.insert(0, "a"))
        assertEquals(emptyList<String>(), buf.insert(1, "dup"))
        assertEquals(1L, buf.droppedOldCount)

        // Force overflow jump from expected=3 to seq=10
        buf.insert(10, "k")
        assertTrue(buf.bufferedCount() <= 4)
        assertEquals(1L, buf.gapSkipCount)
        assertEquals(7L, buf.expectedSequence())
    }

    @Test
    fun eventLogIsBoundedAndNewestFirst() {
        val log = BoundedEventLog(maxEntries = 3)
        log.record("A", "1", 10L)
        log.record("B", "2", 20L)
        log.record("C", "3", 30L)
        log.record("D", "4", 40L)
        val items = log.snapshotNewestFirst()
        assertEquals(listOf("D", "C", "B"), items.map { it.category })
        log.clear()
        assertTrue(log.snapshotNewestFirst().isEmpty())
    }

    private fun path(id: String, type: PathType) = NetworkPath(
        networkId = id,
        type = type,
        hasInternetCapability = true,
        isValidated = true,
        isMetered = type == PathType.CELLULAR,
        isDefault = false,
        isNotVpn = true,
    )
}
