package com.bondlink.vpn

import android.content.Context
import android.content.Intent
import android.net.VpnService
import androidx.core.content.ContextCompat
import com.bondlink.core.BoundedEventLog
import com.bondlink.core.VpnLifecycleEvent
import com.bondlink.core.VpnLifecycleReducer
import com.bondlink.core.VpnStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared process-local controller for BondLinkVpnService lifecycle state.
 * Note: Stage 2 establishes a test TUN interface with NO default route only.
 */
object VpnLifecycleController {
    private val lock = Any()
    private val _status = MutableStateFlow(VpnStatus())
    val status: StateFlow<VpnStatus> = _status.asStateFlow()

    val eventLog = BoundedEventLog(maxEntries = 50)

    /**
     * Returns an Intent if Android requires the user to grant VPN consent,
     * or null if VPN consent is already granted.
     */
    fun prepare(context: Context): Intent? = VpnService.prepare(context)

    fun dispatch(event: VpnLifecycleEvent) {
        synchronized(lock) {
            val next = VpnLifecycleReducer.reduce(_status.value, event, System.currentTimeMillis())
            _status.value = next
            val detail = when (event) {
                VpnLifecycleEvent.RequestPrepare -> "Requesting VPN consent"
                VpnLifecycleEvent.ConsentDenied -> "VPN consent denied"
                VpnLifecycleEvent.StartRequested -> "Starting test TUN (no default route)"
                is VpnLifecycleEvent.TunEstablished ->
                    "Test TUN active (${event.interfaceAddress}, MTU ${event.mtu}, no default route)"
                VpnLifecycleEvent.StopRequested -> "Stopping test TUN"
                VpnLifecycleEvent.Stopped -> "Test TUN stopped"
                VpnLifecycleEvent.Revoked -> "VPN permission revoked"
                is VpnLifecycleEvent.Failed -> "VPN error: ${event.message}"
            }
            eventLog.record("VPN", detail)
        }
    }

    fun startTestTun(context: Context) {
        val intent = Intent(context, BondLinkVpnService::class.java).apply {
            action = BondLinkVpnService.ACTION_START
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopTestTun(context: Context) {
        dispatch(VpnLifecycleEvent.StopRequested)
        val intent = Intent(context, BondLinkVpnService::class.java).apply {
            action = BondLinkVpnService.ACTION_STOP
        }
        context.startService(intent)
    }
}
