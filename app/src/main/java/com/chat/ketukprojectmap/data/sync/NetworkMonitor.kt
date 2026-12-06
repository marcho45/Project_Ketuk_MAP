package com.chat.ketukprojectmap.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Memantau konektivitas internet tervalidasi secara real-time via [ConnectivityManager.NetworkCallback].
 * Saat status berubah dari offline (false) menjadi online (true), otomatis memicu
 * [SyncScheduler.enqueueImmediateSync] tanpa perlu tombol manual.
 */
class NetworkMonitor(
    context: Context,
    private val onReconnect: () -> Unit = { SyncScheduler.enqueueImmediateSync(context) }
) {
    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val started = AtomicBoolean(false)

    private val _isOnline = MutableStateFlow(checkCurrentConnectivity())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            updateConnectivity()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            updateConnectivity()
        }

        override fun onLost(network: Network) {
            updateConnectivity()
        }

        override fun onUnavailable() {
            updateConnectivity()
        }
    }

    fun start() {
        if (!started.compareAndSet(false, true)) return
        _isOnline.value = checkCurrentConnectivity()
        runCatching {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
        }.onFailure {
            started.set(false)
        }
    }

    fun stop() {
        if (!started.compareAndSet(true, false)) return
        runCatching {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        }
    }

    private fun updateConnectivity() {
        val wasOnline = _isOnline.value
        val nowOnline = checkCurrentConnectivity()
        _isOnline.value = nowOnline

        if (!wasOnline && nowOnline && !com.chat.ketukprojectmap.BuildConfig.DEMO_MODE) {
            onReconnect()
        }
    }

    private fun checkCurrentConnectivity(): Boolean {
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
