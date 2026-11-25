package com.gamut.core.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NetworkMonitor
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)
        private val _online = MutableStateFlow(currentlyOnline())
        val online: StateFlow<Boolean> = _online.asStateFlow()

        private val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = refresh()

                override fun onLost(network: Network) = refresh()

                override fun onCapabilitiesChanged(
                    network: Network,
                    caps: NetworkCapabilities,
                ) = refresh()
            }

        init {
            try {
                cm?.registerDefaultNetworkCallback(callback)
            } catch (_: SecurityException) {
                _online.value = true
            } catch (_: RuntimeException) {
                _online.value = true
            }
        }

        private fun refresh() {
            _online.value = currentlyOnline()
        }

        private fun currentlyOnline(): Boolean =
            try {
                val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
                caps == null && cm == null || caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
            } catch (_: SecurityException) {
                true
            }
    }
