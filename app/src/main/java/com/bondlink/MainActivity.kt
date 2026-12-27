package com.bondlink

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.bondlink.connectivity.ConnectivityMonitor
import com.bondlink.connectivity.UserPolicyStore
import com.bondlink.core.ConnectionMode
import com.bondlink.ui.ConnectivityDashboardScreen
import com.bondlink.ui.theme.BondLinkTheme

class MainActivity : ComponentActivity() {
    private lateinit var policyStore: UserPolicyStore
    private lateinit var connectivityMonitor: ConnectivityMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        policyStore = UserPolicyStore(applicationContext)
        connectivityMonitor = ConnectivityMonitor(
            context = applicationContext,
            initialPolicy = policyStore.load(),
        )

        setContent {
            val snapshot by connectivityMonitor.state.collectAsState()
            BondLinkTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    ConnectivityDashboardScreen(
                        snapshot = snapshot,
                        onAllowCellularChanged = ::onAllowCellularChanged,
                        onModeSelected = ::onModeSelected,
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        connectivityMonitor.start()
    }

    override fun onStop() {
        connectivityMonitor.stop()
        super.onStop()
    }

    private fun onAllowCellularChanged(allowed: Boolean) {
        val updated = connectivityMonitor.state.value.policy.copy(allowCellular = allowed)
        policyStore.save(updated)
        connectivityMonitor.updatePolicy(updated)
    }

    private fun onModeSelected(mode: ConnectionMode) {
        val updated = connectivityMonitor.state.value.policy.copy(preferredMode = mode)
        policyStore.save(updated)
        connectivityMonitor.updatePolicy(updated)
    }
}
