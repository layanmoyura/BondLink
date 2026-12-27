package com.bondlink.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.bondlink.core.VpnLifecycleEvent
import java.io.IOException

/**
 * Android VpnService lifecycle implementation (Stage 2).
 *
 * CRITICAL SAFETY INVARIANT (AGENTS.md Rule 4):
 * This service MUST NOT install a default route (0.0.0.0/0 or ::/0) or DNS override
 * until bidirectional encrypted forwarding and DNS/IPv4/IPv6 leak tests pass.
 * It establishes an isolated test TUN interface only so normal device traffic is untouched.
 */
class BondLinkVpnService : VpnService() {
    private var tunInterface: ParcelFileDescriptor? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart()
            ACTION_STOP -> handleStop()
            else -> {
                Log.w(TAG, "Ignoring unknown VPN service action")
                if (tunInterface == null) {
                    stopSelf()
                }
            }
        }
        // Do not silently restart after process death without explicit user action.
        return START_NOT_STICKY
    }

    override fun onRevoke() {
        Log.i(TAG, "VPN permission revoked")
        closeTun()
        VpnLifecycleController.dispatch(VpnLifecycleEvent.Revoked)
        stopForegroundSafely()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        val hadTun = tunInterface != null
        closeTun()
        if (hadTun) {
            VpnLifecycleController.dispatch(VpnLifecycleEvent.Stopped)
        }
        stopForegroundSafely()
        super.onDestroy()
    }

    private fun handleStart() {
        if (tunInterface != null) {
            Log.d(TAG, "Test TUN already active; ignoring duplicate start")
            return
        }

        VpnLifecycleController.dispatch(VpnLifecycleEvent.StartRequested)
        startForegroundSafely(buildNotification())

        try {
            val builder = Builder()
                .setSession("BondLink Lifecycle Test (No Default Route)")
                .addAddress(TEST_TUN_ADDRESS, TEST_TUN_PREFIX)
                .setMtu(TEST_TUN_MTU)
                .setBlocking(false)
            // Intentionally NO addRoute("0.0.0.0", 0), NO addRoute("::", 0), NO addDnsServer(...)

            val pfd = builder.establish()
            if (pfd == null) {
                VpnLifecycleController.dispatch(
                    VpnLifecycleEvent.Failed("Android returned null TUN descriptor (consent missing or revoked)."),
                )
                stopForegroundSafely()
                stopSelf()
                return
            }

            tunInterface = pfd
            VpnLifecycleController.dispatch(
                VpnLifecycleEvent.TunEstablished(
                    interfaceAddress = "$TEST_TUN_ADDRESS/$TEST_TUN_PREFIX",
                    mtu = TEST_TUN_MTU,
                ),
            )
        } catch (e: SecurityException) {
            closeTun()
            VpnLifecycleController.dispatch(
                VpnLifecycleEvent.Failed("SecurityException establishing test TUN: ${e.javaClass.simpleName}"),
            )
            stopForegroundSafely()
            stopSelf()
        } catch (e: IllegalStateException) {
            closeTun()
            VpnLifecycleController.dispatch(
                VpnLifecycleEvent.Failed("Unable to establish test TUN: ${e.message ?: "illegal state"}"),
            )
            stopForegroundSafely()
            stopSelf()
        } catch (e: IllegalArgumentException) {
            closeTun()
            VpnLifecycleController.dispatch(
                VpnLifecycleEvent.Failed("Invalid test TUN config: ${e.message ?: "bad argument"}"),
            )
            stopForegroundSafely()
            stopSelf()
        }
    }

    private fun handleStop() {
        closeTun()
        VpnLifecycleController.dispatch(VpnLifecycleEvent.Stopped)
        stopForegroundSafely()
        stopSelf()
    }

    private fun closeTun() {
        val existing = tunInterface ?: return
        tunInterface = null
        try {
            existing.close()
        } catch (e: IOException) {
            Log.w(TAG, "Error closing test TUN descriptor: ${e.javaClass.simpleName}")
        }
    }

    private fun startForegroundSafely(notification: Notification) {
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
    }

    private fun stopForegroundSafely() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "BondLink VPN Lifecycle",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Persistent notification while the BondLink test TUN lifecycle service is active."
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, BondLinkVpnService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            0,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("BondLink — Test TUN Active")
            .setContentText("No default route. Normal internet traffic is NOT tunneled.")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Stop", stopPendingIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "com.bondlink.vpn.ACTION_START"
        const val ACTION_STOP = "com.bondlink.vpn.ACTION_STOP"

        private const val TAG = "BondLink"
        private const val CHANNEL_ID = "bondlink_vpn_lifecycle"
        private const val NOTIFICATION_ID = 1001

        // Isolated link-local RFC 1918 /32 address for lifecycle testing only (no routes).
        private const val TEST_TUN_ADDRESS = "10.255.255.1"
        private const val TEST_TUN_PREFIX = 32
        private const val TEST_TUN_MTU = 1400
    }
}
