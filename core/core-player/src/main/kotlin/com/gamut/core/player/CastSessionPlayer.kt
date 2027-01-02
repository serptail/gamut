package com.gamut.core.player

import android.net.Uri
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.SimpleBasePlayer.MediaItemData
import androidx.media3.common.SimpleBasePlayer.State
import com.gamut.core.cast.CastController
import com.gamut.core.cast.CastState
import com.gamut.core.model.PlaybackState
import com.gamut.core.model.QueueState
import com.gamut.core.model.RepeatMode
import com.gamut.core.model.VideoStill
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal class CastSessionPlayer(
    private val player: MusicPlayer,
    private val cast: CastController,
) : SimpleBasePlayer(Looper.getMainLooper()) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var cachedQueue: QueueState? = null
    private var cachedItems: List<MediaItemData> = emptyList()

    init {
        scope.launch {
            merge(
                player.queue.ticks(),
                player.repeatMode.ticks(),
                player.awaitingAudio.ticks(),
                player.playbackState
                    .map { it.kind() }
                    .distinctUntilChanged()
                    .ticks(),
                cast.status.ticks(),
                cast.state.ticks(),
            ).collect { invalidateState() }
        }
    }

    private fun Flow<*>.ticks(): Flow<Unit> = map { }

    private fun PlaybackState.kind(): Any =
        when (this) {
            is PlaybackState.Playing -> "playing:${track.isrc}"
            is PlaybackState.Paused -> "paused:${track.isrc}"
            else -> this
        }

    override fun getState(): State {
        val queue = player.queue.value
        val volume = (cast.state.value as? CastState.Connected)?.volume ?: 1f
        val builder =
            State
                .Builder()
                .setDeviceInfo(DEVICE_INFO)
                .setDeviceVolume((volume * MAX_VOLUME).roundToInt())
                .setRepeatMode(
                    when (player.repeatMode.value) {
                        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
                        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
                        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
                    },
                )
        val index = queue.currentIndex
        if (index !in queue.tracks.indices) {
            return builder
                .setAvailableCommands(VOLUME_COMMANDS)
                .setPlaybackState(Player.STATE_IDLE)
                .build()
        }
        val current = queue.tracks[index]
        val playbackState = player.playbackState.value
        val buffering = playbackState is PlaybackState.Loading || player.awaitingAudio.value
        val onReceiver = cast.status.value.itemId == current.isrc
        return builder
            .setAvailableCommands(ACTIVE_COMMANDS)
            .setPlaylist(playlistFor(queue))
            .setCurrentMediaItemIndex(index)
            .setPlayWhenReady(playbackState is PlaybackState.Playing, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setPlaybackState(if (buffering) Player.STATE_BUFFERING else Player.STATE_READY)
            .setIsLoading(buffering)
            .setContentPositionMs(if (onReceiver) cast.positionMs().coerceAtLeast(0L) else 0L)
            .build()
    }

    private fun playlistFor(queue: QueueState): List<MediaItemData> {
        if (queue === cachedQueue) return cachedItems
        cachedItems =
            queue.tracks.mapIndexed { index, track ->
                MediaItemData
                    .Builder("$index:${track.isrc}")
                    .setMediaItem(
                        MediaItem
                            .Builder()
                            .setMediaId(track.isrc)
                            .setMediaMetadata(
                                MediaMetadata
                                    .Builder()
                                    .setTitle(track.title)
                                    .setArtist(track.artist)
                                    .setAlbumTitle(track.album)
                                    .setArtworkUri((VideoStill.candidates(track.albumArtUrl).firstOrNull() ?: track.albumArtUrl)?.let(Uri::parse))
                                    .setIsPlayable(true)
                                    .setIsBrowsable(false)
                                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                                    .build(),
                            ).build(),
                    ).setDurationUs(if (track.durationMs > 0L) track.durationMs * 1_000L else C.TIME_UNSET)
                    .build()
            }
        cachedQueue = queue
        return cachedItems
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady) player.resume() else player.pause()
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(
        mediaItemIndex: Int,
        positionMs: Long,
        seekCommand: Int,
    ): ListenableFuture<*> {
        when (seekCommand) {
            Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> player.skipNext()
            Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> player.skipPrevious()
            Player.COMMAND_SEEK_TO_MEDIA_ITEM -> player.skipTo(mediaItemIndex)
            else -> player.seekTo(if (positionMs == C.TIME_UNSET) 0L else positionMs)
        }
        return Futures.immediateVoidFuture()
    }

    override fun handleSetDeviceVolume(
        deviceVolume: Int,
        flags: Int,
    ): ListenableFuture<*> {
        cast.setVolume(deviceVolume.coerceIn(0, MAX_VOLUME).toFloat() / MAX_VOLUME)
        return Futures.immediateVoidFuture()
    }

    override fun handleIncreaseDeviceVolume(flags: Int): ListenableFuture<*> = handleSetDeviceVolume(volumeStep() + 1, flags)

    override fun handleDecreaseDeviceVolume(flags: Int): ListenableFuture<*> = handleSetDeviceVolume(volumeStep() - 1, flags)

    private fun volumeStep(): Int = ((cast.state.value as? CastState.Connected)?.volume?.times(MAX_VOLUME))?.roundToInt() ?: MAX_VOLUME

    override fun handleRelease(): ListenableFuture<*> {
        scope.cancel()
        return Futures.immediateVoidFuture()
    }

    private companion object {
        const val MAX_VOLUME = 20

        val DEVICE_INFO: DeviceInfo = DeviceInfo.Builder(DeviceInfo.PLAYBACK_TYPE_REMOTE).setMaxVolume(MAX_VOLUME).build()

        val VOLUME_COMMANDS: Player.Commands =
            Player.Commands
                .Builder()
                .addAll(
                    Player.COMMAND_GET_DEVICE_VOLUME,
                    Player.COMMAND_SET_DEVICE_VOLUME_WITH_FLAGS,
                    Player.COMMAND_ADJUST_DEVICE_VOLUME_WITH_FLAGS,
                ).build()

        val ACTIVE_COMMANDS: Player.Commands =
            VOLUME_COMMANDS
                .buildUpon()
                .addAll(
                    Player.COMMAND_PLAY_PAUSE,
                    Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_MEDIA_ITEM,
                    Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_GET_TIMELINE,
                    Player.COMMAND_GET_METADATA,
                ).build()
    }
}
