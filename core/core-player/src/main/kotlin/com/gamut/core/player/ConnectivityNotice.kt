package com.gamut.core.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConnectivityNotice
    @Inject
    constructor(
        private val network: NetworkMonitor,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private val lost = MutableStateFlow(false)

        val restoredPending: StateFlow<Boolean> =
            combine(lost, network.online) { wasLost, online -> wasLost && online }
                .stateIn(scope, SharingStarted.Eagerly, false)

        init {
            scope.launch {
                network.online.collectLatest { online ->
                    if (!online) {
                        delay(OFFLINE_GRACE_MS)
                        lost.value = true
                    }
                }
            }
        }

        fun consume() {
            lost.value = false
        }

        private companion object {
            const val OFFLINE_GRACE_MS = 1_500L
        }
    }
