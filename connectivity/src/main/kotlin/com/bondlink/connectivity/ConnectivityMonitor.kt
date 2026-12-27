package com.bondlink.connectivity

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.bondlink.core.ConnectivitySnapshot
import com.bondlink.core.ConnectivityStateReducer
import com.bondlink.core.PathPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Passive ConnectivityManager observer for Wi-Fi, cellular, and other internet-capable networks.
 *
 * API-level note (Android 8–15):
 * - Uses passive registerNetworkCallback + registerDefaultNetworkCallback only.
 * - When Wi-Fi is validated, Android may suspend idle cellular networks until explicitly
 *   requested via requestNetwork(), which carries battery and carrier implications.
 * - Uses opaque Network.networkHandle identifiers only (no SSID, IP, or device identifiers logged).
 */
class ConnectivityMonitor(
    context: Context,
    initialPolicy: PathPolicy = PathPolicy(),
) {
    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val lock = Any()
    private var isStarted = false
    private var currentPolicy = initialPolicy
    private var reducer = ConnectivityStateReducer(initialPolicy)
    private val networksById = LinkedHashMap<String, Network>()

    private val _state = MutableStateFlow(reducer.snapshot())
    val state: StateFlow<ConnectivitySnapshot> = _state.asStateFlow()

    private val defaultNetworkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            synchronized(lock) {
                if (!isStarted) return
                _state.value = reducer.onDefaultNetworkChanged(network.networkIdString())
            }
        }

        override fun onLost(network: Network) {
            synchronized(lock) {
                if (!isStarted) return
                val id = network.networkIdString()
                if (_state.value.defaultNetworkId == id) {
                    _state.value = reducer.onDefaultNetworkChanged(null)
                }
            }
        }

        override fun onUnavailable() {
            synchronized(lock) {
                if (!isStarted) return
                _state.value = reducer.onDefaultNetworkChanged(null)
            }
        }
    }

    private val allNetworksCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val id = network.networkIdString()
            val now = System.currentTimeMillis()
            synchronized(lock) {
                if (!isStarted) return
                networksById[id] = network
                val isDefault = _state.value.defaultNetworkId == id
                val path = NetworkCapabilitiesMapper.toNetworkPath(
                    networkId = id,
                    capabilities = networkCapabilities,
                    isDefault = isDefault,
                    updatedAtEpochMs = now,
                )
                _state.value = reducer.onPathUpdated(path)
            }
        }

        override fun onLost(network: Network) {
            val id = network.networkIdString()
            synchronized(lock) {
                if (!isStarted) return
                networksById.remove(id)
                _state.value = reducer.onPathLost(id)
            }
        }

        override fun onUnavailable() {
            // No matching network currently available; wait for future callbacks.
        }
    }

    fun start() {
        synchronized(lock) {
            if (isStarted) return
            reducer = ConnectivityStateReducer(currentPolicy)
            _state.value = reducer.snapshot()
            isStarted = true

            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build()

            try {
                connectivityManager.registerDefaultNetworkCallback(defaultNetworkCallback)
                connectivityManager.registerNetworkCallback(request, allNetworksCallback)
                seedCurrentDefaultNetwork()
            } catch (e: RuntimeException) {
                Log.w(TAG, "Failed to register network callbacks: ${e.javaClass.simpleName}")
                safeUnregister(defaultNetworkCallback)
                safeUnregister(allNetworksCallback)
                isStarted = false
            }
        }
    }

    fun stop() {
        synchronized(lock) {
            if (!isStarted) return
            isStarted = false
            safeUnregister(defaultNetworkCallback)
            safeUnregister(allNetworksCallback)
            networksById.clear()
            reducer = ConnectivityStateReducer(currentPolicy)
            _state.value = reducer.snapshot()
        }
    }

    fun networkForId(networkId: String): Network? = synchronized(lock) {
        networksById[networkId]
    }

    fun updatePolicy(policy: PathPolicy) {
        synchronized(lock) {
            currentPolicy = policy
            _state.value = reducer.onPolicyChanged(policy)
        }
    }

    private fun seedCurrentDefaultNetwork() {
        val activeNetwork = connectivityManager.activeNetwork ?: return
        val id = activeNetwork.networkIdString()
        networksById[id] = activeNetwork
        _state.value = reducer.onDefaultNetworkChanged(id)
        val caps = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return
        val path = NetworkCapabilitiesMapper.toNetworkPath(
            networkId = id,
            capabilities = caps,
            isDefault = true,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        _state.value = reducer.onPathUpdated(path)
    }

    private fun safeUnregister(callback: ConnectivityManager.NetworkCallback) {
        try {
            connectivityManager.unregisterNetworkCallback(callback)
        } catch (_: IllegalArgumentException) {
            // Already unregistered or registration failed partway.
        } catch (e: RuntimeException) {
            Log.w(TAG, "Unexpected error unregistering callback: ${e.javaClass.simpleName}")
        }
    }

    private fun Network.networkIdString(): String = networkHandle.toString()

    companion object {
        private const val TAG = "BondLink"
    }
}
