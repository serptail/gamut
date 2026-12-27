package com.gamut.core.cast

import android.content.Context
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

@Suppress("UNUSED_PARAMETER")
class CastController private constructor() {
    val state: StateFlow<CastState> = MutableStateFlow(CastState.Unavailable)
    val devices: StateFlow<List<CastDevice>> = MutableStateFlow(emptyList())
    val status: StateFlow<RemoteStatus> = MutableStateFlow(RemoteStatus())
    val events: SharedFlow<CastEvent> = MutableSharedFlow()
    val isActive: Boolean get() = false

    fun ensureInitialized() = Unit

    fun startDiscovery() = Unit

    fun stopDiscovery() = Unit

    fun connect(deviceId: String) = Unit

    fun disconnect() = Unit

    fun setVolume(volume: Float) = Unit

    fun load(
        item: CastItem,
        positionMs: Long,
        autoplay: Boolean,
    ) = Unit

    fun play() = Unit

    fun pause() = Unit

    fun seekTo(positionMs: Long) = Unit

    fun positionMs(): Long = -1L

    companion object {
        private val instance = CastController()

        fun get(context: Context): CastController = instance
    }
}
