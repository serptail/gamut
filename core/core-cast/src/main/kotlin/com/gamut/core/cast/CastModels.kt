package com.gamut.core.cast

data class CastDevice(
    val id: String,
    val name: String,
    val description: String?,
    val selected: Boolean,
    val connecting: Boolean,
)

sealed interface CastState {
    data object Unavailable : CastState

    data object Ready : CastState

    data class Connecting(
        val deviceName: String?,
    ) : CastState

    data class Connected(
        val deviceName: String,
        val volume: Float,
    ) : CastState
}

data class CastItem(
    val id: String,
    val url: String,
    val title: String,
    val artist: String?,
    val album: String?,
    val artworkUrl: String?,
    val durationMs: Long,
)

enum class RemoteState { IDLE, BUFFERING, PLAYING, PAUSED }

data class RemoteStatus(
    val itemId: String? = null,
    val state: RemoteState = RemoteState.IDLE,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

sealed interface CastEvent {
    data class ItemFinished(
        val id: String,
    ) : CastEvent

    data class ItemFailed(
        val id: String,
    ) : CastEvent

    data class Disconnected(
        val last: RemoteStatus,
        val byUser: Boolean,
        val switching: Boolean,
    ) : CastEvent
}
