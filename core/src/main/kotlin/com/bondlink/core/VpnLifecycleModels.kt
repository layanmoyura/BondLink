package com.bondlink.core

enum class VpnLifecycleState {
    STOPPED,
    PREPARING,
    STARTING,
    ACTIVE_TEST_TUN,
    STOPPING,
    REVOKED,
    ERROR,
}

sealed interface VpnLifecycleEvent {
    data object RequestPrepare : VpnLifecycleEvent
    data object ConsentDenied : VpnLifecycleEvent
    data object StartRequested : VpnLifecycleEvent
    data class TunEstablished(val interfaceAddress: String, val mtu: Int) : VpnLifecycleEvent
    data object StopRequested : VpnLifecycleEvent
    data object Stopped : VpnLifecycleEvent
    data object Revoked : VpnLifecycleEvent
    data class Failed(val message: String) : VpnLifecycleEvent
}

data class VpnStatus(
    val state: VpnLifecycleState = VpnLifecycleState.STOPPED,
    val interfaceAddress: String? = null,
    val mtu: Int? = null,
    val hasDefaultRoute: Boolean = false, // Always false in Stage 2–4a test TUN
    val errorMessage: String? = null,
    val lastChangedEpochMs: Long = 0L,
) {
    val isActive: Boolean get() = state == VpnLifecycleState.ACTIVE_TEST_TUN
    val isBusy: Boolean get() = state == VpnLifecycleState.STARTING || state == VpnLifecycleState.STOPPING
}

object VpnLifecycleReducer {
    fun reduce(current: VpnStatus, event: VpnLifecycleEvent, nowEpochMs: Long): VpnStatus = when (event) {
        VpnLifecycleEvent.RequestPrepare -> {
            if (current.state == VpnLifecycleState.ACTIVE_TEST_TUN ||
                current.state == VpnLifecycleState.STARTING
            ) {
                current
            } else {
                VpnStatus(
                    state = VpnLifecycleState.PREPARING,
                    hasDefaultRoute = false,
                    lastChangedEpochMs = nowEpochMs,
                )
            }
        }

        VpnLifecycleEvent.ConsentDenied -> VpnStatus(
            state = VpnLifecycleState.STOPPED,
            hasDefaultRoute = false,
            errorMessage = "VPN permission was denied by the user.",
            lastChangedEpochMs = nowEpochMs,
        )

        VpnLifecycleEvent.StartRequested -> {
            if (current.state == VpnLifecycleState.ACTIVE_TEST_TUN ||
                current.state == VpnLifecycleState.STARTING
            ) {
                current
            } else {
                VpnStatus(
                    state = VpnLifecycleState.STARTING,
                    hasDefaultRoute = false,
                    lastChangedEpochMs = nowEpochMs,
                )
            }
        }

        is VpnLifecycleEvent.TunEstablished -> VpnStatus(
            state = VpnLifecycleState.ACTIVE_TEST_TUN,
            interfaceAddress = event.interfaceAddress,
            mtu = event.mtu,
            hasDefaultRoute = false, // Strictly enforced until full bidirectional tunnel & leak tests pass
            errorMessage = null,
            lastChangedEpochMs = nowEpochMs,
        )

        VpnLifecycleEvent.StopRequested -> {
            when (current.state) {
                VpnLifecycleState.STOPPED,
                VpnLifecycleState.REVOKED,
                VpnLifecycleState.STOPPING,
                -> current
                else -> current.copy(
                    state = VpnLifecycleState.STOPPING,
                    errorMessage = null,
                    lastChangedEpochMs = nowEpochMs,
                )
            }
        }

        VpnLifecycleEvent.Stopped -> VpnStatus(
            state = VpnLifecycleState.STOPPED,
            hasDefaultRoute = false,
            errorMessage = null,
            lastChangedEpochMs = nowEpochMs,
        )

        VpnLifecycleEvent.Revoked -> VpnStatus(
            state = VpnLifecycleState.REVOKED,
            hasDefaultRoute = false,
            errorMessage = "VPN permission was revoked by Android or another VPN app.",
            lastChangedEpochMs = nowEpochMs,
        )

        is VpnLifecycleEvent.Failed -> VpnStatus(
            state = VpnLifecycleState.ERROR,
            hasDefaultRoute = false,
            errorMessage = event.message,
            lastChangedEpochMs = nowEpochMs,
        )
    }
}
