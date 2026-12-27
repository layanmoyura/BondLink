package com.bondlink

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bondlink.connectivity.ConnectivityMonitor
import com.bondlink.connectivity.UserPolicyStore
import com.bondlink.core.ConnectionMode
import com.bondlink.core.GatewayConfig
import com.bondlink.core.ProbeInterval
import com.bondlink.core.VpnLifecycleEvent
import com.bondlink.transport.GatewayConfigStore
import com.bondlink.transport.PathProbeManager
import com.bondlink.ui.BondLinkApp
import com.bondlink.ui.BondLinkTab
import com.bondlink.ui.BondLinkUiState
import com.bondlink.ui.theme.BondLinkTheme
import com.bondlink.vpn.VpnLifecycleController
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var policyStore: UserPolicyStore
    private lateinit var gatewayConfigStore: GatewayConfigStore
    private lateinit var connectivityMonitor: ConnectivityMonitor
    private lateinit var pathProbeManager: PathProbeManager

    private var selectedTab by mutableStateOf(BondLinkTab.STATUS)
    private var notificationPermissionGranted by mutableStateOf(true)
    private var eventLogVersion by mutableIntStateOf(0)

    private val vpnPrepareLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            VpnLifecycleController.startTestTun(this)
        } else {
            VpnLifecycleController.dispatch(VpnLifecycleEvent.ConsentDenied)
        }
        eventLogVersion++
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationPermissionGranted = granted
        VpnLifecycleController.eventLog.record(
            "UI",
            if (granted) "Notification permission granted" else "Notification permission denied",
        )
        eventLogVersion++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        policyStore = UserPolicyStore(applicationContext)
        gatewayConfigStore = GatewayConfigStore(applicationContext)

        connectivityMonitor = ConnectivityMonitor(
            context = applicationContext,
            initialPolicy = policyStore.load(),
        )
        pathProbeManager = PathProbeManager(
            connectivityMonitor = connectivityMonitor,
            initialConfig = gatewayConfigStore.load(),
            eventLog = VpnLifecycleController.eventLog,
        )

        notificationPermissionGranted = checkNotificationPermission()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                connectivityMonitor.state.collect { snapshot ->
                    pathProbeManager.onConnectivityChanged(snapshot)
                    eventLogVersion++
                }
            }
        }

        setContent {
            val connectivity by connectivityMonitor.state.collectAsState()
            val vpnStatus by VpnLifecycleController.status.collectAsState()
            val transport by pathProbeManager.state.collectAsState()
            // Read eventLogVersion so log updates trigger recomposition cleanly.
            val events = eventLogVersion.let { VpnLifecycleController.eventLog.snapshotNewestFirst() }

            BondLinkTheme {
                BondLinkApp(
                    state = BondLinkUiState(
                        selectedTab = selectedTab,
                        connectivity = connectivity,
                        vpnStatus = vpnStatus,
                        transport = transport,
                        events = events,
                        notificationPermissionGranted = notificationPermissionGranted,
                    ),
                    onSelectTab = {
                        selectedTab = it
                        eventLogVersion++
                    },
                    onStartTestTun = ::onStartTestTun,
                    onStopTestTun = ::onStopTestTun,
                    onRequestNotificationPermission = ::requestNotificationPermissionIfNeeded,
                    onAllowCellularChanged = ::onAllowCellularChanged,
                    onModeSelected = ::onModeSelected,
                    onProbeIntervalSelected = ::onProbeIntervalSelected,
                    onSaveGatewayConfig = ::onSaveGatewayConfig,
                    onClearGatewayConfig = ::onClearGatewayConfig,
                    onClearEventLog = {
                        VpnLifecycleController.eventLog.clear()
                        eventLogVersion++
                    },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        connectivityMonitor.start()
        pathProbeManager.start()
    }

    override fun onResume() {
        super.onResume()
        notificationPermissionGranted = checkNotificationPermission()
        eventLogVersion++
    }

    override fun onStop() {
        pathProbeManager.stop()
        connectivityMonitor.stop()
        super.onStop()
    }

    private fun onStartTestTun() {
        val prepareIntent = VpnLifecycleController.prepare(this)
        if (prepareIntent != null) {
            VpnLifecycleController.dispatch(VpnLifecycleEvent.RequestPrepare)
            vpnPrepareLauncher.launch(prepareIntent)
        } else {
            VpnLifecycleController.startTestTun(this)
        }
        eventLogVersion++
    }

    private fun onStopTestTun() {
        VpnLifecycleController.stopTestTun(this)
        eventLogVersion++
    }

    private fun onAllowCellularChanged(allowed: Boolean) {
        val updated = connectivityMonitor.state.value.policy.copy(allowCellular = allowed)
        policyStore.save(updated)
        connectivityMonitor.updatePolicy(updated)
        VpnLifecycleController.eventLog.record(
            "POLICY",
            if (allowed) "Cellular opt-in enabled by user" else "Cellular opt-in disabled",
        )
        eventLogVersion++
    }

    private fun onModeSelected(mode: ConnectionMode) {
        val updated = connectivityMonitor.state.value.policy.copy(preferredMode = mode)
        policyStore.save(updated)
        connectivityMonitor.updatePolicy(updated)
        VpnLifecycleController.eventLog.record("POLICY", "Mode changed to ${mode.name}")
        eventLogVersion++
    }

    private fun onProbeIntervalSelected(interval: ProbeInterval) {
        val updated = pathProbeManager.state.value.config.copy(probeInterval = interval)
        gatewayConfigStore.save(updated)
        pathProbeManager.updateConfig(updated)
        eventLogVersion++
    }

    private fun onSaveGatewayConfig(config: GatewayConfig) {
        gatewayConfigStore.save(config)
        pathProbeManager.updateConfig(config)
        eventLogVersion++
    }

    private fun onClearGatewayConfig() {
        gatewayConfigStore.clear()
        pathProbeManager.updateConfig(GatewayConfig())
        eventLogVersion++
    }

    private fun checkNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !checkNotificationPermission()) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
