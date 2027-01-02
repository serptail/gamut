package com.gamut.core.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.gamut.core.cast.CastController
import com.gamut.core.cast.CastEvent
import com.gamut.core.cast.CastItem
import com.gamut.core.cast.CastState
import com.gamut.core.cast.RemoteState
import com.gamut.core.cast.RemoteStatus
import com.gamut.core.model.LocalCovers
import com.gamut.core.model.PlaybackState
import com.gamut.core.model.QueueState
import com.gamut.core.model.RepeatMode
import com.gamut.core.model.Track
import com.gamut.core.model.VideoStill
import com.gamut.core.player.audio.AudioConfig
import com.gamut.core.player.audio.BitPerfectMode
import com.gamut.core.player.audio.OutputPcmMode
import com.gamut.core.player.audio.bitperfect.BitPerfectAudioSink
import com.gamut.core.player.audio.bitperfect.BitPerfectOutput
import com.gamut.core.player.audio.bitperfect.BitPerfectRoutingSink
import com.gamut.core.player.audio.bitperfect.usb.UsbDirectDevices
import com.gamut.core.player.audio.spatial.SpatialAudioProcessor
import com.gamut.core.player.audio.spatial.SpatialEngine
import com.gamut.core.player.audio.spatial.SpatialEngineSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.cos
import kotlin.math.sin

@OptIn(UnstableApi::class)
@Singleton
class Media3MusicPlayer
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val settings: PlaybackSettings,
        private val network: NetworkMonitor,
        private val sessionStore: PlaybackSessionStore,
    ) : MusicPlayer {
        private val httpFactory =
            DefaultHttpDataSource
                .Factory()
                .setConnectTimeoutMs(HTTP_CONNECT_TIMEOUT_MS)
                .setReadTimeoutMs(HTTP_READ_TIMEOUT_MS)
                .setAllowCrossProtocolRedirects(true)

        private val loadPolicy: LoadErrorHandlingPolicy =
            object : DefaultLoadErrorHandlingPolicy(ONLINE_LOAD_RETRIES) {
                override fun getMinimumLoadableRetryCount(dataType: Int): Int =
                    if (network.online.value) super.getMinimumLoadableRetryCount(dataType) else OFFLINE_LOAD_RETRIES

                override fun getRetryDelayMsFor(info: LoadErrorHandlingPolicy.LoadErrorInfo): Long =
                    if (!network.online.value && info.exception is java.io.IOException &&
                        info.exception !is androidx.media3.common.ParserException
                    ) {
                        OFFLINE_RETRY_DELAY_MS
                    } else {
                        super.getRetryDelayMsFor(info)
                    }
            }

        private val cacheFactory: CacheDataSource.Factory by lazy {
            val cache =
                SimpleCache(
                    File(context.cacheDir, "audio"),
                    LeastRecentlyUsedCacheEvictor(CACHE_MAX_BYTES),
                    StandaloneDatabaseProvider(context),
                )
            CacheDataSource
                .Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(DefaultDataSource.Factory(context, httpFactory))
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        }

        private val sound = SoundSettings.get(context)
        private val spatialEngine = SpatialEngineSettings.get(context)
        private val router = AudioOutputRouter(context)
        private val cast = CastController.get(context)
        private var bitPerfect = settings.state.value.bitPerfect
        private var lastMode = settings.state.value.bitPerfectMode
        private var mixerMode = settings.state.value.bitPerfectMode == BitPerfectMode.USB_ANDROID
        private var dacId = -1

        private val musicAttributes =
            AudioAttributes
                .Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build()

        private class Slot(
            val mod: ModAudioProcessor,
            val engine: SoundEngineProcessor,
            val atmos: SpatialAudioProcessor,
            val exo: ExoPlayer,
            val pcm: IntArray = IntArray(3),
            var decoder: String = "",
        )

        private var activeSlot: Slot? = null
        private var standbySlot: Slot? = null
        private var outgoingSlot: Slot? = null

        private val active: Slot get() = activeSlot ?: createPrimary()
        private val player: ExoPlayer get() = active.exo

        private fun createPrimary(): Slot {
            val slot = newSlot(handleFocus = true)
            activeSlot = slot
            startSettingsObservers()
            startNetworkWatcher()
            startCastWatcher()
            return slot
        }

        private fun allSlots(): List<Slot> = listOfNotNull(activeSlot, standbySlot, outgoingSlot)

        private fun newSlot(handleFocus: Boolean): Slot {
            val mod = ModAudioProcessor()
            val engine = SoundEngineProcessor()
            val atmos = SpatialAudioProcessor()
            val pcm = IntArray(3)
            val renderers =
                object : DefaultRenderersFactory(context) {
                    override fun buildAudioSink(
                        context: Context,
                        enableFloatOutput: Boolean,
                        enableAudioTrackPlaybackParams: Boolean,
                    ): AudioSink {
                        val floatOutput = enableFloatOutput || AudioConfig.outputPcmMode.value == OutputPcmMode.FLOAT_32
                        val normal =
                            DefaultAudioSink
                                .Builder(context)
                                .setEnableFloatOutput(floatOutput)
                                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                                .setAudioProcessors(arrayOf<AudioProcessor>(mod, atmos, engine))
                                .build()
                        return BitPerfectRoutingSink(normal, BitPerfectAudioSink(BitPerfectOutput.forContext(context)))
                    }
                }
            val exo =
                ExoPlayer
                    .Builder(context, renderers)
                    .setMediaSourceFactory(
                        DefaultMediaSourceFactory(
                            DataSource.Factory {
                                SchemeRoutingDataSource(
                                    local = DefaultDataSource.Factory(context).createDataSource(),
                                    remote = cacheFactory.createDataSource(),
                                )
                            },
                        ).setLoadErrorHandlingPolicy(loadPolicy),
                    ).setLoadControl(
                        DefaultLoadControl
                            .Builder()
                            .setBufferDurationsMs(30_000, 90_000, BUFFER_FOR_PLAYBACK_MS, 3_000)
                            .build(),
                    ).setAudioAttributes(musicAttributes, handleFocus)
                    .setHandleAudioBecomingNoisy(true)
                    .setWakeMode(C.WAKE_MODE_NETWORK)
                    .build()
                    .apply {
                        trackSelectionParameters =
                            trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                                .build()
                    }
            engine.onFormat = { rate, channels, encoding ->
                pcm[0] = rate
                pcm[1] = channels
                pcm[2] = encoding
                if (activeSlot == null || activeSlot?.engine === engine) {
                    AudioPipelineInfo.onPcm(rate, channels, encoding)
                    router.onSinkConfigure(mixerMode, rate, channels, encoding)
                }
            }
            return Slot(mod, engine, atmos, exo, pcm).also { slot ->
                attachPlayerListener(slot)
                exo.addAnalyticsListener(
                    object : AnalyticsListener {
                        override fun onAudioInputFormatChanged(
                            eventTime: AnalyticsListener.EventTime,
                            format: Format,
                            decoderReuseEvaluation: DecoderReuseEvaluation?,
                        ) {
                            if (slot === activeSlot) {
                                AudioPipelineInfo.onSource(format)
                                publishOrigin(slot)
                            }
                        }

                        override fun onAudioDecoderInitialized(
                            eventTime: AnalyticsListener.EventTime,
                            decoderName: String,
                            initializedTimestampMs: Long,
                            initializationDurationMs: Long,
                        ) {
                            slot.decoder = decoderName
                            if (slot === activeSlot) AudioPipelineInfo.onDecoder(decoderName)
                        }

                        override fun onAudioUnderrun(
                            eventTime: AnalyticsListener.EventTime,
                            bufferSize: Int,
                            bufferSizeMs: Long,
                            elapsedSinceLastFeedMs: Long,
                        ) {
                            if (slot === activeSlot) AudioPipelineInfo.onUnderrun()
                        }

                        override fun onBandwidthEstimate(
                            eventTime: AnalyticsListener.EventTime,
                            totalLoadTimeMs: Int,
                            totalBytesLoaded: Long,
                            bitrateEstimate: Long,
                        ) {
                            AudioPipelineInfo.onBandwidth(bitrateEstimate / 1000L)
                        }
                    },
                )
                applyMod(slot, ModController.state.value.settings)
                applyPlaybackSettings(slot, settings.state.value)
                engine.params = sound.state.value.toParams(sound.hearOriginal.value)
                publishDsp()
            }
        }

        private fun publishOrigin(slot: Slot) {
            val item = slot.exo.currentMediaItem
            val scheme = item?.localConfiguration?.uri?.scheme
            val origin =
                when (scheme) {
                    null -> ""
                    "file", "content" -> AudioStatsReport.LOCAL
                    else -> AudioStatsReport.NETWORK
                }
            AudioPipelineInfo.onOrigin(origin, settings.state.value.streamQuality.label, settings.effectiveQuality().label)
        }

        private fun publishDsp() {
            val st = settings.state.value
            val snd = sound.state.value
            val mod = ModController.state.value.settings
            AudioPipelineInfo.onDsp(
                DspState(
                    bitPerfectRequested = st.bitPerfect,
                    speed = mod.speed,
                    pitchRatio = mod.pitchRatio,
                    bassDb = mod.bassDb,
                    reverbMix = mod.reverbMix,
                    reverbDecaySec = mod.reverbDecaySec,
                    reverbPreDelayMs = mod.reverbPreDelayMs,
                    reverbDamping = mod.reverbDamping,
                    lowPassHz = mod.lowPassHz,
                    wobbleCents = mod.wobbleCents,
                    vinylNoise = mod.vinylNoise,
                    mono = st.mono,
                    balance = st.balance,
                    eqEnabled = snd.eqEnabled,
                    eqPreset = snd.preset,
                    eqBandsShaped = snd.bands.count { kotlin.math.abs(it.gainDb) >= 0.05f },
                    eqBandCount = snd.bands.size,
                    autoHeadroom = snd.autoHeadroom,
                    limiter = snd.limiter,
                    dither = snd.dither,
                    crossfeed = snd.crossfeed.label,
                    widthPercent = snd.widthPercent,
                    spatial = snd.spatial.label,
                    fadeMs = st.fadeMs,
                    crossfadeMs = st.crossfadeMs,
                    skipSilence = st.skipSilence,
                ),
            )
        }

        private fun startSettingsObservers() {
            val audioManager = context.getSystemService(AudioManager::class.java)
            AudioPipelineInfo.onEnvironment(
                mixerRateHz = audioManager?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 0,
                sdk = Build.VERSION.SDK_INT,
            )
            scope.launch {
                ModController.state.collect { st ->
                    allSlots().forEach { applyMod(it, st.settings) }
                    publishDsp()
                }
            }
            scope.launch {
                while (isActive) {
                    if (AudioPipelineInfo.watching) {
                        val exo = activeSlot?.exo
                        AudioPipelineInfo.onBuffer(exo?.takeIf { it.mediaItemCount > 0 }?.totalBufferedDuration ?: -1L)
                    }
                    delay(1_000L)
                }
            }
            router.start { onOutputDevicesChanged() }
            UsbDirectDevices.init(context)
            BitPerfectOutput.watch(context)
            UsbDirectDevices.onChanged = {
                BitPerfectOutput.refreshReady(context)
                if (settings.state.value.bitPerfectMode == BitPerfectMode.USB_DIRECT) {
                    UsbDirectDevices.requestPermission(context)
                    scope.launch { reopenOutput() }
                }
            }
            scope.launch {
                settings.state.collect { st ->
                    val modeChanged = st.bitPerfectMode != lastMode
                    lastMode = st.bitPerfectMode
                    BitPerfectOutput.refreshReady(context)
                    if (st.bitPerfectMode == BitPerfectMode.USB_DIRECT) UsbDirectDevices.requestPermission(context)
                    val toggled = st.bitPerfect != bitPerfect || modeChanged
                    bitPerfect = st.bitPerfect
                    mixerMode = st.bitPerfectMode == BitPerfectMode.USB_ANDROID
                    allSlots().forEach { applyPlaybackSettings(it, st) }
                    if (toggled) {
                        allSlots().forEach { applyMod(it, ModController.state.value.settings) }
                        reopenOutput()
                    }
                    onCrossfadeChanged()
                    publishDsp()
                }
            }
            scope.launch {
                sound.state.collect { st ->
                    applySound(st)
                    publishDsp()
                }
            }
            scope.launch {
                sound.hearOriginal.drop(1).collect {
                    applySound(sound.state.value)
                    publishDsp()
                }
            }
            scope.launch {
                spatialEngine.engine.collect {
                    applySound(sound.state.value)
                    publishDsp()
                }
            }
        }

        private fun applySound(st: SoundSettings.State) {
            val original = sound.hearOriginal.value
            val base = st.toParams(original)
            val sim = spatialEngine.engine.value == SpatialEngine.ATMOS_SIM && st.spatial != SpatialMode.OFF && !original
            val params = if (sim) base.copyWithoutSpatial() else base
            allSlots().forEach {
                it.engine.params = params
                it.atmos.enabled = sim && !bitPerfect
            }
        }

        private fun onOutputDevicesChanged() {
            router.publishRoute()
            val id = router.usbDac()?.id ?: -1
            val changed = id != dacId
            dacId = id
            allSlots().forEach { router.applyDevice(it.exo, mixerMode) }
            if (changed && bitPerfect) reopenOutput()
        }

        private fun reopenOutput() {
            val exo = activeSlot?.exo ?: return
            if (exo.playbackState == Player.STATE_IDLE || exo.mediaItemCount == 0) return
            runCatching {
                exo.stop()
                exo.prepare()
            }
        }

        override fun warmUp() {
            player.playbackState
        }

        internal val sessionPlayer: ExoPlayer get() = player

        internal val mediaSessionPlayer: Player get() = currentSessionPlayer()

        internal var onSessionPlayerChanged: ((Player) -> Unit)? = null

        private var externalStartPending = false

        internal fun prepareExternalQueue(
            tracks: List<Track>,
            startIndex: Int,
        ) {
            setQueue(tracks, startIndex)
            externalStartPending = true
        }

        private fun startPreparedQueue() {
            if (!externalStartPending) return
            externalStartPending = false
            skipTo(queueFlow.value.currentIndex)
        }

        private fun queueForwardingPlayer(exo: ExoPlayer): Player =
            object : ForwardingPlayer(exo) {
                private val queueCommands =
                    intArrayOf(
                        COMMAND_SEEK_TO_NEXT,
                        COMMAND_SEEK_TO_PREVIOUS,
                        COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                        COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    )

                override fun getAvailableCommands(): Player.Commands {
                    val builder = super.getAvailableCommands().buildUpon()
                    queueCommands.forEach { builder.add(it) }
                    return builder.build()
                }

                override fun isCommandAvailable(command: Int): Boolean = command in queueCommands || super.isCommandAvailable(command)

                override fun hasNextMediaItem(): Boolean = true

                override fun hasPreviousMediaItem(): Boolean = true

                override fun seekToNext() = skipNext()

                override fun seekToNextMediaItem() = skipNext()

                override fun seekToPrevious() = skipPrevious()

                override fun seekToPreviousMediaItem() = skipPrevious()

                override fun setMediaItems(mediaItems: MutableList<MediaItem>) = startPreparedQueue()

                override fun setMediaItems(
                    mediaItems: MutableList<MediaItem>,
                    resetPosition: Boolean,
                ) = startPreparedQueue()

                override fun setMediaItems(
                    mediaItems: MutableList<MediaItem>,
                    startIndex: Int,
                    startPositionMs: Long,
                ) = startPreparedQueue()

                override fun setMediaItem(mediaItem: MediaItem) = startPreparedQueue()

                override fun setMediaItem(
                    mediaItem: MediaItem,
                    startPositionMs: Long,
                ) = startPreparedQueue()

                override fun setMediaItem(
                    mediaItem: MediaItem,
                    resetPosition: Boolean,
                ) = startPreparedQueue()

                override fun addMediaItem(mediaItem: MediaItem) {}

                override fun addMediaItem(
                    index: Int,
                    mediaItem: MediaItem,
                ) {}

                override fun addMediaItems(mediaItems: MutableList<MediaItem>) {}

                override fun addMediaItems(
                    index: Int,
                    mediaItems: MutableList<MediaItem>,
                ) {}

                override fun play() = resume()

                override fun pause() = this@Media3MusicPlayer.pause()
            }

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val powerManager = context.getSystemService(PowerManager::class.java)

        private val state = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
        override val playbackState: StateFlow<PlaybackState> = state

        private val shuffle = MutableStateFlow(false)
        override val shuffleEnabled: StateFlow<Boolean> = shuffle

        private val repeat = MutableStateFlow(RepeatMode.OFF)
        override val repeatMode: StateFlow<RepeatMode> = repeat

        private val queueFlow = MutableStateFlow(QueueState())
        override val queue: StateFlow<QueueState> = queueFlow

        private val progress = MutableStateFlow(0f)
        override val loadProgress: StateFlow<Float> = progress
        private var bufferBase = RESOLVE_END
        private var progressJob: Job? = null

        private val items = mutableListOf<Track>()
        private var order = mutableListOf<Int>()
        private var pos = -1

        private var currentTrack: Track? = null
        private var loadedIsrc: String? = null
        private var positionJob: Job? = null
        private var loadJob: Job? = null
        private var resolver: TrackSourceResolver? = null
        private var upgrader: TrackUpgradeResolver? = null
        private var upgradeJob: Job? = null
        private var upgradedIsrc: String? = null

        private var transitioning = false
            set(value) {
                field = value
                updateTransitionLock(value)
                updateAwaiting()
            }

        private val transitionLock =
            powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Gamut:transition").apply {
                setReferenceCounted(false)
            }

        private fun updateTransitionLock(on: Boolean) {
            runCatching {
                if (on) {
                    transitionLock.acquire(TRANSITION_LOCK_MS)
                } else if (transitionLock.isHeld) {
                    transitionLock.release()
                }
            }
        }

        internal val keepForeground: Boolean get() = transitioning || loadJob?.isActive == true

        private val streamDuration = MutableStateFlow(0L)
        override val streamDurationMs: StateFlow<Long> = streamDuration

        private fun publishStreamDuration() {
            val d = outputDurationMs()
            val ok = d != C.TIME_UNSET && d > 0 && outputItemId() == currentTrack?.isrc
            streamDuration.value = if (ok) d else 0L
        }

        private val awaiting = MutableStateFlow(false)
        override val awaitingAudio: StateFlow<Boolean> = awaiting

        private val loadingFlow = MutableStateFlow(false)
        override val loadingTrack: StateFlow<Boolean> = loadingFlow

        private val sourceUrls =
            object : LinkedHashMap<String, String>(8, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > 6
            }

        override fun currentPositionMs(): Long {
            val track = currentTrack ?: return -1L
            if (activeSlot == null || transitioning || state.value is PlaybackState.Loading) return -1L
            if (outputItemId() != track.isrc) return -1L
            return outputPositionMs().coerceAtLeast(0L)
        }

        override fun sourceUrlFor(isrc: String): String? = synchronized(sourceUrls) { sourceUrls[isrc] }

        private fun updateAwaiting() {
            awaiting.value = transitioning || state.value is PlaybackState.Loading || pendingResume != null ||
                outputBuffering()
            loadingFlow.value = transitioning || state.value is PlaybackState.Loading
        }

        private var prefetchJob: Job? = null
        private var prefetchedFor: String? = null
        private var recoveringIsrc: String? = null
        private var recoveries = 0
        private var healthySinceMs = 0L

        private data class PendingResume(
            val isrc: String,
            val positionMs: Long,
        )

        private var pendingResume: PendingResume? = null
        private var networkJob: Job? = null

        private var pausedSinceMs = 0L
        private var lastPositionSaveMs = 0L
        private var sessionSaveJob: Job? = null

        private fun pausedForMs(): Long = if (pausedSinceMs == 0L) 0L else SystemClock.elapsedRealtime() - pausedSinceMs

        private fun resumePositionMs(): Long =
            currentPositionMs().takeIf { it >= 0L }
                ?: when (val s = state.value) {
                    is PlaybackState.Playing -> s.positionMs
                    is PlaybackState.Paused -> s.positionMs
                    else -> 0L
                }

        private fun engineHold(track: Track): EngineHold =
            when {
                player.currentMediaItem?.mediaId != track.isrc -> EngineHold.NONE
                player.playbackState == Player.STATE_ENDED -> EngineHold.ENDED
                player.playbackState == Player.STATE_IDLE -> EngineHold.NONE
                else -> EngineHold.READY
            }

        private fun scheduleSessionSave() {
            sessionSaveJob?.cancel()
            sessionSaveJob =
                scope.launch {
                    delay(SESSION_SAVE_DEBOUNCE_MS)
                    writeQueue()
                }
        }

        private fun writeQueue() {
            val queue = queueFlow.value
            if (currentTrack == null || queue.tracks.isEmpty()) return
            if (SoundCheck.isSample(currentTrack)) return
            sessionStore.saveQueue(queue.tracks, queue.currentIndex, shuffle.value, repeat.value)
        }

        private fun persistPosition(force: Boolean = false) {
            val track = currentTrack ?: return
            if (SoundCheck.isSample(track)) return
            val now = SystemClock.elapsedRealtime()
            if (!force && now - lastPositionSaveMs < POSITION_SAVE_INTERVAL_MS) return
            lastPositionSaveMs = now
            sessionStore.savePosition(track.isrc, resumePositionMs())
        }

        internal fun saveSessionNow() {
            if (currentTrack == null) return
            sessionSaveJob?.cancel()
            writeQueue()
            persistPosition(force = true)
        }

        internal fun warmSession() = sessionStore.warm()

        internal fun resumeTarget(): ResumeTarget? {
            currentTrack?.let { return ResumeTarget(it, resumePositionMs()) }
            if (items.isNotEmpty()) return null
            val saved = sessionStore.load() ?: return null
            return saved.current?.let { ResumeTarget(it, saved.positionMs) }
        }

        internal fun prepareResume(): ResumeTarget? {
            currentTrack?.let { return ResumeTarget(it, resumePositionMs()) }
            if (items.isNotEmpty()) return null
            val saved = sessionStore.load() ?: return null
            val track = saved.current ?: return null
            items.addAll(saved.tracks)
            order = saved.tracks.indices.toMutableList()
            pos = saved.index
            shuffle.value = saved.shuffle
            repeat.value = saved.repeat
            player.repeatMode = if (saved.repeat == RepeatMode.ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            currentTrack = track
            state.value = PlaybackState.Paused(saved.positionMs, track)
            publishQueue()
            return ResumeTarget(track, saved.positionMs)
        }

        private fun waitForNetwork(
            track: Track,
            positionMs: Long,
        ) {
            pendingResume = PendingResume(track.isrc, positionMs.coerceAtLeast(0L))
            transitioning = false
            state.value = PlaybackState.Paused(positionMs.coerceAtLeast(0L), track)
            updateAwaiting()
        }

        private fun startNetworkWatcher() {
            if (networkJob?.isActive == true) return
            networkJob =
                scope.launch {
                    var wasOnline = network.online.value
                    network.online.collect { online ->
                        if (online && !wasOnline) {
                            delay(RECONNECT_SETTLE_MS)
                            resumeAfterReconnect()
                        }
                        wasOnline = online
                    }
                }
        }

        private fun resumeAfterReconnect() {
            val pending = pendingResume ?: return
            pendingResume = null
            val track = currentTrack
            if (track == null || track.isrc != pending.isrc) {
                updateAwaiting()
                return
            }
            recoveries = 0
            val p = order.indexOfFirst { items[it].isrc == track.isrc }
            if (p < 0) {
                updateAwaiting()
                return
            }
            loadAtPos(p, startPositionMs = pending.positionMs, forceRefresh = true)
        }

        private fun attachPlayerListener(slot: Slot) {
            slot.exo.addListener(
                object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (slot !== activeSlot) return
                        if (isPlaying) {
                            pausedSinceMs = 0L
                            if (healthySinceMs == 0L) healthySinceMs = SystemClock.elapsedRealtime()
                            pendingResume = null
                            startPositionUpdates()
                            startCrossfadeWatcher()
                        } else {
                            if (pausedSinceMs == 0L) pausedSinceMs = SystemClock.elapsedRealtime()
                            positionJob?.cancel()
                            crossfadeJob?.cancel()
                        }
                        val track = currentTrack ?: return
                        if (!isPlaying && (transitioning || state.value is PlaybackState.Loading)) return
                        if (isPlaying) {
                            if (prefetchedFor != track.isrc) {
                                prefetchedFor = track.isrc
                                schedulePrefetch(PREFETCH_DELAY_MS)
                            }
                        }
                        state.value =
                            if (isPlaying) {
                                PlaybackState.Playing(player.currentPosition, track)
                            } else {
                                PlaybackState.Paused(player.currentPosition, track)
                            }
                        if (isPlaying) transitioning = false
                        updateAwaiting()
                        if (!isPlaying) persistPosition(force = true)
                    }

                    override fun onPlayWhenReadyChanged(
                        playWhenReady: Boolean,
                        reason: Int,
                    ) {
                        if (slot === activeSlot) updateAwaiting()
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (slot !== activeSlot) return
                        updateAwaiting()
                        when (playbackState) {
                            Player.STATE_ENDED -> {
                                onTrackEnded()
                            }

                            Player.STATE_READY -> {
                                learnDuration()
                                publishStreamDuration()
                                val track = currentTrack
                                if (!player.playWhenReady && track != null) {
                                    val loadedThis = loadedIsrc == track.isrc && player.currentMediaItem?.mediaId == track.isrc
                                    if (state.value is PlaybackState.Loading || (transitioning && loadedThis)) {
                                        transitioning = false
                                        state.value = PlaybackState.Paused(player.currentPosition, track)
                                    }
                                }
                            }
                        }
                    }

                    override fun onMediaItemTransition(
                        mediaItem: MediaItem?,
                        reason: Int,
                    ) {
                        if (slot !== activeSlot) return
                        if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && reason != Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) {
                            publishStreamDuration()
                            return
                        }
                        val id = mediaItem?.mediaId ?: return
                        if (id != currentTrack?.isrc) {
                            val newPos = positionOfTransition(id) ?: return
                            val track = trackAt(newPos) ?: return
                            pos = newPos
                            currentTrack = track
                            loadedIsrc = track.isrc
                            upgradedIsrc = null
                            AudioPipelineInfo.onUpgraded("")
                            scheduleUpgrade(track)
                            publishQueue()
                            state.value =
                                if (player.isPlaying) {
                                    PlaybackState.Playing(player.currentPosition, track)
                                } else {
                                    PlaybackState.Paused(player.currentPosition, track)
                                }
                        }
                        streamDuration.value = 0L
                        learnDuration()
                        publishStreamDuration()
                        if (player.isPlaying) startPositionUpdates()
                        while (player.currentMediaItemIndex > 0) player.removeMediaItem(0)
                        prefetchedFor = id
                        schedulePrefetch(PREFETCH_DELAY_MS)
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        if (slot !== activeSlot) return
                        android.util.Log.w(
                            "GamutNet",
                            "playback error ${error.errorCodeName} host=${player.currentMediaItem?.localConfiguration?.uri?.host} " +
                                "cause=${error.cause?.javaClass?.simpleName}: ${error.cause?.message?.take(160)}",
                        )
                        val failing = player.currentMediaItem?.mediaId?.let { queuedTrack(it) } ?: currentTrack
                        val resumeAt = player.currentPosition
                        val networkError = error.errorCode / 1000 == 2
                        if (failing != null && networkError && !network.online.value) {
                            waitForNetwork(failing, resumeAt)
                            return
                        }
                        if (failing != null && networkError && recover(failing, resumeAt)) return
                        if (failing != null && networkError) {
                            pendingResume = PendingResume(failing.isrc, resumeAt.coerceAtLeast(0L))
                        }
                        transitioning = false
                        state.value = PlaybackState.Error("Playback could not start")
                        updateAwaiting()
                    }
                },
            )
        }

        private fun applyMod(
            slot: Slot,
            s: ModSettings,
        ) {
            val exo = slot.exo
            val exact = settings.state.value.bitPerfect
            exo.playbackParameters = if (exact) PlaybackParameters.DEFAULT else PlaybackParameters(s.speed, s.pitchRatio)
            slot.engine.pitchRatio = if (exact) 1f else s.pitchRatio
            slot.mod.apply {
                reverbMix = s.reverbMix
                reverbDecaySec = s.reverbDecaySec * s.speed
                reverbPreDelayMs = s.reverbPreDelayMs * s.speed
                reverbDamping = s.reverbDamping
                lowPassHz = if (s.lowPassHz >= 20_000f) 20_000f else s.lowPassHz / s.pitchRatio
                vinyl = s.vinylNoise
                bassDb = s.bassDb
                wobbleCents = s.wobbleCents
            }
        }

        private var fadeMs = 0
        private var fadeJob: Job? = null

        private fun applyPlaybackSettings(
            slot: Slot,
            s: PlaybackSettings.State,
        ) {
            fadeMs = if (s.bitPerfect) 0 else s.fadeMs
            crossfadeMs = if (s.bitPerfect) 0 else s.crossfadeMs
            slot.mod.bypass = s.bitPerfect
            slot.engine.bypass = s.bitPerfect
            slot.atmos.enabled = !s.bitPerfect && spatialEngine.engine.value == SpatialEngine.ATMOS_SIM && sound.state.value.spatial != SpatialMode.OFF &&
                !sound.hearOriginal.value
            router.applyDevice(slot.exo, s.bitPerfectMode == BitPerfectMode.USB_ANDROID)
            slot.exo.setSkipSilenceEnabled(s.skipSilence)
            slot.exo.setHandleAudioBecomingNoisy(s.pauseOnUnplug)
            slot.mod.mono = s.mono
            slot.mod.balance = s.balance
        }

        private fun resetVolume() {
            fadeJob?.cancel()
            abortCrossfade()
            disarm()
            player.volume = 1f
        }

        private suspend fun rampVolume(
            from: Float,
            to: Float,
            ms: Int,
        ) {
            val steps = (ms / 20).coerceAtLeast(1)
            for (i in 1..steps) {
                player.volume = from + (to - from) * i / steps
                delay(20L)
            }
        }

        private fun pausePlayer() {
            fadeJob?.cancel()
            abortCrossfade(keepVolume = true)
            if (casting) {
                cast.pause()
                (state.value as? PlaybackState.Playing)?.let { playing ->
                    state.value = PlaybackState.Paused(outputPositionMs().coerceAtLeast(0L), playing.track)
                }
                return
            }
            if (fadeMs <= 0 || !player.isPlaying) {
                player.volume = 1f
                player.pause()
                return
            }
            val from = player.volume
            fadeJob =
                scope.launch {
                    rampVolume(from, 0f, fadeMs)
                    player.pause()
                    player.volume = 1f
                }
        }

        private fun resumePlayer() {
            fadeJob?.cancel()
            if (casting) {
                cast.play()
                (state.value as? PlaybackState.Paused)?.let { state.value = PlaybackState.Playing(it.positionMs, it.track) }
                return
            }
            if (fadeMs <= 0) {
                player.volume = 1f
                player.play()
                return
            }
            val from = if (player.isPlaying) player.volume else 0f
            player.volume = from
            player.play()
            fadeJob = scope.launch { rampVolume(from, 1f, fadeMs) }
        }

        private var controllerFuture: com.google.common.util.concurrent.ListenableFuture<androidx.media3.session.MediaController>? = null

        private fun ensureSessionService() {
            if (controllerFuture != null) return
            runCatching {
                val token = androidx.media3.session.SessionToken(context, ComponentName(context, GamutMediaSessionService::class.java))
                val future =
                    androidx.media3.session.MediaController
                        .Builder(context, token)
                        .setListener(
                            object : androidx.media3.session.MediaController.Listener {
                                override fun onDisconnected(controller: androidx.media3.session.MediaController) {
                                    controllerFuture = null
                                }
                            },
                        ).buildAsync()
                controllerFuture = future
                future.addListener(
                    { if (runCatching { future.get() }.isFailure && controllerFuture === future) controllerFuture = null },
                    androidx.core.content.ContextCompat
                        .getMainExecutor(context),
                )
            }
        }

        internal fun releaseSessionController() {
            val future = controllerFuture ?: return
            controllerFuture = null
            androidx.media3.session.MediaController
                .releaseFuture(future)
        }

        override fun play(
            track: Track,
            sourceUrl: String,
        ) {
            ensureSessionService()
            loadJob?.cancel()
            positionJob?.cancel()
            syncQueuePositionTo(track)
            beginLoad(startAt = 0f, bufferFrom = 0f)
            startMedia(track, sourceUrl)
        }

        override fun pause() {
            pendingResume = null
            if (pausedSinceMs == 0L) pausedSinceMs = SystemClock.elapsedRealtime()
            val resolving = loadJob?.isActive == true
            if (resolving) loadJob?.cancel()
            if (resolving || transitioning) {
                transitioning = false
                currentTrack?.let { state.value = PlaybackState.Paused(0L, it) }
            }
            pausePlayer()
            updateAwaiting()
        }

        override fun resume() {
            ensureSessionService()
            val track =
                currentTrack ?: run {
                    if (prepareResume() != null) resume()
                    return
                }
            val pending = pendingResume?.takeIf { it.isrc == track.isrc }
            val action =
                ResumePolicy.decide(
                    ResumeInput(
                        startUnderway = transitioning && loadJob?.isActive == true && state.value is PlaybackState.Playing,
                        needsRecovery = pending != null || state.value is PlaybackState.Error,
                        loadedThisSong = loadedIsrc == track.isrc,
                        casting = casting,
                        engine = if (casting) EngineHold.READY else engineHold(track),
                        pausedForMs = pausedForMs(),
                    ),
                )
            when (action) {
                ResumeAction.KEEP_STARTING -> {
                    Unit
                }

                ResumeAction.PLAY -> {
                    resumePlayer()
                }

                ResumeAction.RECOVER -> {
                    pendingResume = null
                    recoveries = 0
                    syncQueuePositionTo(track)
                    loadAtPos(pos, startPositionMs = pending?.positionMs ?: 0L, forceRefresh = true)
                }

                ResumeAction.REFRESH_STREAM -> {
                    recoveries = 0
                    val at = resumePositionMs()
                    syncQueuePositionTo(track)
                    loadAtPos(pos, startPositionMs = at, forceRefresh = true)
                }

                ResumeAction.RESTART -> {
                    recoveries = 0
                    syncQueuePositionTo(track)
                    loadAtPos(pos, startPositionMs = 0L)
                }

                ResumeAction.LOAD -> {
                    val at = resumePositionMs()
                    syncQueuePositionTo(track)
                    loadAtPos(pos, startPositionMs = at)
                }
            }
        }

        override fun seekTo(positionMs: Long) {
            if (!transitioning) seekOutput(positionMs)
        }

        override fun skipNext() {
            val target = nextPos() ?: return
            val track = trackAt(target) ?: return
            if (crossfadeActive() && !transitioning && player.isPlaying && target == peekNextPos() &&
                armedIsrc == track.isrc && standbyReady() && beginCrossfade(minOf(crossfadeMs, MANUAL_CROSSFADE_MS))
            ) {
                return
            }
            val preloaded =
                !transitioning &&
                    target == peekNextPos() &&
                    player.currentMediaItem?.mediaId == currentTrack?.isrc &&
                    attachedNextId() == track.isrc
            if (preloaded) {
                pos = target
                currentTrack = track
                loadedIsrc = track.isrc
                streamDuration.value = 0L
                publishQueue()
                state.value = PlaybackState.Playing(0L, track)
                player.seekToNextMediaItem()
                resetVolume()
                player.play()
                publishStreamDuration()
            } else {
                loadAtPos(target)
            }
        }

        override fun skipPrevious() {
            if (!transitioning && outputPositionMs() > RESTART_THRESHOLD_MS) {
                seekOutput(0L)
                return
            }
            val previous = prevPos()
            if (previous != null) {
                loadAtPos(previous)
            } else if (!transitioning) {
                seekOutput(0L)
            }
        }

        override fun setQueue(
            tracks: List<Track>,
            startIndex: Int,
        ) {
            items.clear()
            items.addAll(tracks)
            rebuildOrder(if (tracks.isEmpty()) -1 else startIndex.coerceIn(0, tracks.lastIndex))
            publishQueue()
            queueChanged()
        }

        override fun setShuffle(enabled: Boolean) {
            if (shuffle.value == enabled) return
            shuffle.value = enabled
            rebuildOrder(order.getOrNull(pos) ?: -1)
            publishQueue()
            queueChanged()
        }

        override fun setRepeatMode(mode: RepeatMode) {
            repeat.value = mode
            player.repeatMode = if (mode == RepeatMode.ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            queueChanged()
        }

        override fun skipTo(index: Int) {
            if (index in order.indices) loadAtPos(index)
        }

        override fun addToQueue(
            track: Track,
            playNext: Boolean,
        ) {
            items.add(track)
            val at = if (playNext) (pos + 1).coerceAtMost(order.size) else order.size
            order.add(at, items.lastIndex)
            publishQueue()
            queueChanged()
        }

        override fun addAllToQueue(tracks: List<Track>) {
            if (tracks.isEmpty()) return
            for (track in tracks) {
                items.add(track)
                order.add(items.lastIndex)
            }
            publishQueue()
            queueChanged()
        }

        override fun removeFromQueue(index: Int) {
            if (index !in order.indices || index == pos) return
            val itemIndex = order.removeAt(index)
            items.removeAt(itemIndex)
            for (i in order.indices) if (order[i] > itemIndex) order[i] = order[i] - 1
            if (index < pos) pos--
            publishQueue()
            queueChanged()
        }

        override fun moveInQueue(
            from: Int,
            to: Int,
        ) {
            if (from !in order.indices || to !in order.indices || from == to) return
            order.add(to, order.removeAt(from))
            pos =
                when {
                    pos == from -> to
                    from < pos && to >= pos -> pos - 1
                    from > pos && to <= pos -> pos + 1
                    else -> pos
                }
            publishQueue()
            queueChanged()
        }

        override fun setSourceResolver(resolver: TrackSourceResolver?) {
            this.resolver = resolver
        }

        override fun setUpgradeResolver(resolver: TrackUpgradeResolver?) {
            upgrader = resolver
        }

        private fun scheduleUpgrade(
            track: Track,
            force: Boolean = false,
        ) {
            val up = upgrader ?: return
            if (casting) return
            if (!force && upgradedIsrc == track.isrc) return
            upgradeJob?.cancel()
            upgradeJob =
                scope.launch {
                    if (force) AudioPipelineInfo.onUpgradeSearch(AudioPipelineInfo.UPGRADE_SEARCHING)
                    fun nothing() {
                        if (force) AudioPipelineInfo.onUpgradeSearch(AudioPipelineInfo.UPGRADE_NONE)
                    }
                    val url =
                        try {
                            withContext(Dispatchers.Default) { up.upgrade(track, force) }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                    if (url == null) return@launch nothing()
                    val item = player.currentMediaItem ?: return@launch nothing()
                    if (currentTrack?.isrc != track.isrc || item.mediaId != track.isrc || transitioning) return@launch nothing()
                    if (item.localConfiguration?.uri?.toString() == url) return@launch nothing()
                    val duration = player.duration
                    val position = player.currentPosition
                    if (!force && duration != C.TIME_UNSET && duration > 0 && duration - position < UPGRADE_MIN_REMAINING_MS) return@launch
                    val from = AudioPipelineInfo.state.value.codec
                    val wasPlaying = player.playWhenReady
                    upgradedIsrc = track.isrc
                    player.setMediaItem(buildMediaItem(track, url), position)
                    player.prepare()
                    player.playWhenReady = wasPlaying
                    prefetchedFor = null
                    AudioPipelineInfo.onUpgraded(from.ifBlank { "stream" })
                    schedulePrefetch(PREFETCH_DELAY_MS)
                }
        }

        override fun upgradeQuality() {
            val track = currentTrack ?: return
            scheduleUpgrade(track, force = true)
        }

        private fun trackAt(p: Int): Track? = order.getOrNull(p)?.let { items.getOrNull(it) }

        private fun queuedTrack(isrc: String): Track? = items.firstOrNull { it.isrc == isrc }

        private fun peekNextPos(): Int? {
            if (order.isEmpty()) return null
            val next = pos + 1
            if (next < order.size) return next
            if (repeat.value != RepeatMode.ALL) return null
            if (shuffle.value && order.size > 1) return null
            return 0
        }

        private fun nextPos(): Int? {
            peekNextPos()?.let { return it }
            if (order.isEmpty() || repeat.value != RepeatMode.ALL) return null
            val current = order.getOrNull(pos)
            order = order.shuffled().toMutableList()
            if (order.size > 1 && order[0] == current) order.add(order.removeAt(0))
            return 0
        }

        private fun prevPos(): Int? =
            when {
                pos > 0 -> pos - 1
                repeat.value == RepeatMode.ALL && order.isNotEmpty() -> order.lastIndex
                else -> null
            }

        private fun positionOfTransition(isrc: String): Int? {
            val expected = peekNextPos()
            if (expected != null && trackAt(expected)?.isrc == isrc) return expected
            return order.indexOfFirst { items[it].isrc == isrc }.takeIf { it >= 0 }
        }

        private fun onTrackEnded() {
            if (crossfadeActive() && standbyReady() && beginCrossfade(0)) return
            val next = nextPos()
            if (next != null) {
                loadAtPos(next)
            } else {
                player.seekTo(0L)
                player.pause()
                currentTrack?.let { state.value = PlaybackState.Paused(0L, it) }
            }
        }

        private fun queueChanged() {
            val i = player.currentMediaItemIndex
            if (player.mediaItemCount > i + 1) {
                val wanted = peekNextPos()?.let { trackAt(it)?.isrc }
                if (player.getMediaItemAt(i + 1).mediaId != wanted) player.removeMediaItem(i + 1)
            }
            val nextIsrc = peekNextPos()?.let { trackAt(it)?.isrc }
            if (armedIsrc != null && (armedIsrc != nextIsrc || !crossfadeActive())) disarm()
            if (currentTrack != null) schedulePrefetch(QUEUE_EDIT_PREFETCH_DELAY_MS)
        }

        private fun attachedNextId(): String? {
            val i = player.currentMediaItemIndex
            return if (player.mediaItemCount > i + 1) player.getMediaItemAt(i + 1).mediaId else null
        }

        private fun loadAtPos(
            p: Int,
            startPositionMs: Long = 0L,
            forceRefresh: Boolean = false,
            autoplay: Boolean = true,
        ) {
            val track = trackAt(p) ?: return
            loadJob?.cancel()
            positionJob?.cancel()
            beginLoad(startAt = RESOLVE_START, bufferFrom = RESOLVE_END)
            pos = p
            currentTrack = track
            publishQueue()
            streamDuration.value = 0L
            transitioning = true
            state.value = if (autoplay) PlaybackState.Playing(startPositionMs, track) else PlaybackState.Paused(startPositionMs, track)
            resetVolume()
            remoteLoadIssued = false
            holdOutput()

            if (resolver == null) {
                transitioning = false
                state.value = PlaybackState.Paused(0L, track)
                return
            }
            loadJob =
                scope.launch {
                    val url =
                        resolveUrl(track, forceRefresh) { done ->
                            raiseProgress(RESOLVE_START + (RESOLVE_END - RESOLVE_START) * done.coerceIn(0f, 1f))
                        }
                    if (url == null) {
                        if (!network.online.value) {
                            waitForNetwork(track, startPositionMs)
                        } else {
                            transitioning = false
                            state.value = PlaybackState.Paused(startPositionMs.coerceAtLeast(0L), track)
                            pendingResume = PendingResume(track.isrc, startPositionMs.coerceAtLeast(0L))
                            updateAwaiting()
                        }
                    } else {
                        pendingResume = null
                        raiseProgress(RESOLVE_END)
                        startMedia(track, url, soft = true, startPositionMs = startPositionMs, autoplay = autoplay)
                    }
                }
        }

        private suspend fun resolveUrl(
            track: Track,
            forceRefresh: Boolean,
            onProgress: (Float) -> Unit = {},
        ): String? {
            val active = resolver ?: return null
            repeat(RESOLVE_ATTEMPTS) { attempt ->
                val url =
                    try {
                        withContext(Dispatchers.Default) { active.resolve(track, forceRefresh || attempt > 0, onProgress) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                if (url != null) return url
                if (attempt < RESOLVE_ATTEMPTS - 1) delay(800L * (attempt + 1))
            }
            return null
        }

        private fun startMedia(
            track: Track,
            url: String,
            soft: Boolean = false,
            startPositionMs: Long = 0L,
            autoplay: Boolean = true,
        ) {
            currentTrack = track
            loadedIsrc = track.isrc
            pausedSinceMs = if (autoplay) 0L else SystemClock.elapsedRealtime()
            streamDuration.value = 0L
            if (!soft) {
                transitioning = false
                state.value = PlaybackState.Loading
            }
            resetVolume()
            if (casting) {
                startRemote(track, url, startPositionMs, autoplay)
                return
            }
            player.setMediaItem(buildMediaItem(track, url), startPositionMs)
            player.prepare()
            if (autoplay) player.play() else player.pause()
            trackBuffering()
            updateAwaiting()
            upgradedIsrc = null
            AudioPipelineInfo.onUpgraded("")
            scheduleUpgrade(track)
        }

        private fun recover(
            track: Track,
            resumeAtMs: Long,
        ): Boolean {
            if (resolver == null) return false
            if (recoveringIsrc != track.isrc ||
                (healthySinceMs != 0L && SystemClock.elapsedRealtime() - healthySinceMs >= HEALTHY_AFTER_MS)
            ) {
                recoveringIsrc = track.isrc
                recoveries = 0
            }
            healthySinceMs = 0L
            if (recoveries >= MAX_RECOVERIES) return false
            recoveries++
            if (trackAt(pos)?.isrc != track.isrc) {
                val p = order.indexOfFirst { items[it].isrc == track.isrc }
                if (p < 0) return false
                pos = p
            }
            loadAtPos(pos, startPositionMs = resumeAtMs, forceRefresh = true)
            return true
        }

        private fun beginLoad(
            startAt: Float,
            bufferFrom: Float,
        ) {
            progressJob?.cancel()
            bufferBase = bufferFrom
            progress.value = startAt
        }

        private fun raiseProgress(value: Float) {
            if (value > progress.value) progress.value = value.coerceAtMost(1f)
        }

        private fun trackBuffering() {
            progressJob?.cancel()
            progressJob =
                scope.launch {
                    while (isActive && (state.value is PlaybackState.Loading || transitioning)) {
                        val ahead = (player.bufferedPosition - player.currentPosition).coerceAtLeast(0L)
                        raiseProgress(bufferBase + (1f - bufferBase) * (ahead.toFloat() / BUFFER_FOR_PLAYBACK_MS).coerceIn(0f, 1f))
                        delay(100)
                    }
                    if (isActive) raiseProgress(1f)
                }
        }

        private val casting: Boolean get() = cast.isActive

        private class Handoff(
            val positionMs: Long,
            val playing: Boolean,
        )

        private var handoff: Handoff? = null
        private var remoteLoadIssued = false
        private var castSessionPlayer: CastSessionPlayer? = null

        private fun currentSessionPlayer(): Player =
            if (casting) {
                castSessionPlayer ?: CastSessionPlayer(this, cast).also { castSessionPlayer = it }
            } else {
                queueForwardingPlayer(player)
            }

        private fun outputPlaying(): Boolean = if (casting) cast.status.value.state == RemoteState.PLAYING else player.isPlaying

        private fun outputBuffering(): Boolean =
            if (casting) {
                cast.status.value.state == RemoteState.BUFFERING
            } else {
                player.playWhenReady && player.playbackState == Player.STATE_BUFFERING
            }

        private fun outputPositionMs(): Long = if (casting) cast.positionMs() else player.currentPosition

        private fun outputItemId(): String? = if (casting) cast.status.value.itemId else player.currentMediaItem?.mediaId

        private fun outputDurationMs(): Long =
            if (casting) {
                cast.status.value.durationMs
                    .takeIf { it > 0L } ?: C.TIME_UNSET
            } else {
                player.duration
            }

        private fun holdOutput() {
            if (casting) cast.pause() else player.pause()
        }

        private fun seekOutput(positionMs: Long) {
            if (!casting) {
                player.seekTo(positionMs)
                return
            }
            cast.seekTo(positionMs)
            val track = currentTrack ?: return
            state.value =
                if (state.value is PlaybackState.Playing) {
                    PlaybackState.Playing(positionMs, track)
                } else {
                    PlaybackState.Paused(positionMs, track)
                }
        }

        private fun startRemote(
            track: Track,
            url: String,
            startPositionMs: Long,
            autoplay: Boolean,
        ) {
            runCatching {
                player.stop()
                player.clearMediaItems()
            }
            synchronized(sourceUrls) { sourceUrls[track.isrc] = url }
            upgradedIsrc = null
            remoteLoadIssued = true
            cast.load(
                CastItem(
                    id = track.isrc,
                    url = url,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    artworkUrl = track.albumArtUrl,
                    durationMs = track.durationMs,
                ),
                positionMs = startPositionMs,
                autoplay = autoplay,
            )
            updateAwaiting()
        }

        private fun startCastWatcher() {
            scope.launch {
                cast.state
                    .map { it is CastState.Connected }
                    .distinctUntilChanged()
                    .collect { connected -> if (connected) onCastConnected() }
            }
            scope.launch { cast.status.collect(::onRemoteStatus) }
            scope.launch { cast.events.collect(::onCastEvent) }
        }

        private fun onCastConnected() {
            onSessionPlayerChanged?.invoke(currentSessionPlayer())
            val track = currentTrack ?: return
            val carried = handoff
            handoff = null
            val localHasTrack = player.currentMediaItem?.mediaId == track.isrc
            val wasPlaying = carried?.playing ?: (state.value is PlaybackState.Playing)
            val at =
                carried?.positionMs ?: when {
                    localHasTrack -> player.currentPosition
                    else -> (state.value as? PlaybackState.Playing)?.positionMs ?: (state.value as? PlaybackState.Paused)?.positionMs ?: 0L
                }
            runCatching {
                player.stop()
                player.clearMediaItems()
            }
            loadAtPos(pos, startPositionMs = at.coerceAtLeast(0L), autoplay = wasPlaying)
        }

        private fun onRemoteStatus(status: RemoteStatus) {
            if (!casting || !remoteLoadIssued) return
            val track = currentTrack ?: return
            if (status.itemId != track.isrc) return
            when (status.state) {
                RemoteState.PLAYING -> {
                    if (healthySinceMs == 0L) healthySinceMs = SystemClock.elapsedRealtime()
                    pendingResume = null
                    transitioning = false
                    progressJob?.cancel()
                    raiseProgress(1f)
                    learnDuration()
                    publishStreamDuration()
                    state.value = PlaybackState.Playing(status.positionMs, currentTrack ?: track)
                    startPositionUpdates()
                    if (prefetchedFor != track.isrc) {
                        prefetchedFor = track.isrc
                        schedulePrefetch(PREFETCH_DELAY_MS)
                    }
                }

                RemoteState.PAUSED -> {
                    positionJob?.cancel()
                    transitioning = false
                    progressJob?.cancel()
                    raiseProgress(1f)
                    learnDuration()
                    publishStreamDuration()
                    state.value = PlaybackState.Paused(status.positionMs, currentTrack ?: track)
                }

                RemoteState.BUFFERING, RemoteState.IDLE -> {
                    Unit
                }
            }
            updateAwaiting()
        }

        private fun onCastEvent(event: CastEvent) {
            when (event) {
                is CastEvent.ItemFinished -> if (event.id == currentTrack?.isrc) onRemoteFinished()
                is CastEvent.ItemFailed -> if (event.id == currentTrack?.isrc) onRemoteFailed()
                is CastEvent.Disconnected -> onCastDisconnected(event)
            }
        }

        private fun onRemoteFinished() {
            if (repeat.value == RepeatMode.ONE) {
                loadAtPos(pos)
                return
            }
            val next = nextPos()
            if (next != null) {
                loadAtPos(next)
                return
            }
            loadedIsrc = null
            positionJob?.cancel()
            currentTrack?.let { state.value = PlaybackState.Paused(0L, it) }
            updateAwaiting()
        }

        private fun onRemoteFailed() {
            val track = currentTrack ?: return
            if (recover(track, cast.status.value.positionMs)) return
            transitioning = false
            state.value = PlaybackState.Error("Playback could not start")
            updateAwaiting()
        }

        private fun onCastDisconnected(event: CastEvent.Disconnected) {
            onSessionPlayerChanged?.invoke(currentSessionPlayer())
            val last = event.last
            val wasPlaying = last.state == RemoteState.PLAYING || last.state == RemoteState.BUFFERING
            if (event.switching) {
                handoff = Handoff(last.positionMs, wasPlaying)
                return
            }
            val track = currentTrack ?: return
            val at = if (last.itemId == track.isrc) last.positionMs else 0L
            loadedIsrc = null
            positionJob?.cancel()
            loadAtPos(pos, startPositionMs = at, autoplay = event.byUser && wasPlaying)
        }

        private var crossfadeMs = 0
        private var armedIsrc: String? = null
        private var armedPos = -1
        private var armTried: String? = null
        private var armingJob: Job? = null
        private var crossfadeJob: Job? = null
        private var rampJob: Job? = null

        private fun crossfadeActive() = crossfadeMs > 0 && repeat.value != RepeatMode.ONE && !casting

        private fun crossfading() = outgoingSlot != null

        private fun standbyReady() = armedIsrc != null && standbySlot?.exo?.playbackState == Player.STATE_READY

        private fun onCrossfadeChanged() {
            if (!crossfadeActive()) {
                crossfadeJob?.cancel()
                if (armedIsrc != null || armingJob?.isActive == true) disarm()
            } else if (activeSlot?.exo?.isPlaying == true) {
                startCrossfadeWatcher()
            }
        }

        private fun startCrossfadeWatcher() {
            if (!crossfadeActive() || crossfadeJob?.isActive == true) return
            crossfadeJob = scope.launch { while (isActive) delay(watchCrossfade()) }
        }

        private fun watchCrossfade(): Long {
            val track = currentTrack
            val exo = player
            if (!crossfadeActive() || track == null || transitioning || crossfading() || !exo.isPlaying ||
                exo.currentMediaItem?.mediaId != track.isrc
            ) {
                return WATCH_IDLE_MS
            }
            val duration = exo.duration
            if (duration == C.TIME_UNSET || duration <= 0L) return WATCH_IDLE_MS
            val nextPos = peekNextPos() ?: return WATCH_IDLE_MS
            val speed = exo.playbackParameters.speed.coerceAtLeast(0.1f)
            val remaining = ((duration - exo.currentPosition) / speed).toLong()
            val fade = minOf(crossfadeMs.toLong(), (duration / speed).toLong() / 2)
            val armAt = fade + ARM_LEAD_MS
            if (remaining > armAt) return (remaining - armAt).coerceIn(250L, 2_000L)
            arm(nextPos, track)
            if (remaining > fade) return (remaining - fade).coerceIn(20L, 250L)
            if (standbyReady()) {
                beginCrossfade(minOf(fade, remaining).toInt())
                return WATCH_IDLE_MS
            }
            return if (remaining > 300L) 100L else WATCH_IDLE_MS
        }

        private fun arm(
            nextPos: Int,
            current: Track,
        ) {
            val next = trackAt(nextPos) ?: return
            val pair = "${current.isrc}>${next.isrc}"
            if (armedIsrc == next.isrc || armTried == pair) return
            armTried = pair
            armingJob?.cancel()
            armingJob =
                scope.launch {
                    val url = resolveUrl(next, forceRefresh = false) ?: return@launch
                    if (currentTrack?.isrc != current.isrc || peekNextPos()?.let { trackAt(it)?.isrc } != next.isrc) return@launch
                    val slot = standbySlot ?: newSlot(handleFocus = false).also { standbySlot = it }
                    val i = player.currentMediaItemIndex
                    if (player.mediaItemCount > i + 1) player.removeMediaItem(i + 1)
                    slot.exo.volume = 0f
                    slot.exo.playWhenReady = false
                    slot.exo.setMediaItem(buildMediaItem(next, url))
                    slot.exo.prepare()
                    armedIsrc = next.isrc
                    armedPos = nextPos
                }
        }

        private fun disarm() {
            armingJob?.cancel()
            armedIsrc = null
            armedPos = -1
            armTried = null
            standbySlot?.exo?.let {
                runCatching {
                    it.stop()
                    it.clearMediaItems()
                }
            }
        }

        private fun beginCrossfade(fadeMs: Int): Boolean {
            val incoming = standbySlot ?: return false
            val outgoing = activeSlot ?: return false
            val isrc = armedIsrc ?: return false
            val target = armedPos
            val track = trackAt(target)?.takeIf { it.isrc == isrc } ?: return false
            if (target != peekNextPos() || incoming.exo.playbackState != Player.STATE_READY) return false

            positionJob?.cancel()
            fadeJob?.cancel()
            rampJob?.cancel()
            pos = target
            currentTrack = track
            loadedIsrc = track.isrc
            streamDuration.value = 0L
            publishQueue()
            armedIsrc = null
            armedPos = -1
            armTried = null
            standbySlot = null
            outgoingSlot?.let { retire(it) }
            outgoingSlot = outgoing
            activeSlot = incoming
            incoming.exo.audioFormat?.let(AudioPipelineInfo::onSource)
            publishOrigin(incoming)
            AudioPipelineInfo.onDecoder(incoming.decoder)
            if (incoming.pcm[0] > 0) AudioPipelineInfo.onPcm(incoming.pcm[0], incoming.pcm[1], incoming.pcm[2])

            outgoing.exo.setAudioAttributes(musicAttributes, false)
            incoming.exo.setAudioAttributes(musicAttributes, true)
            incoming.exo.volume = if (fadeMs > 0) 0f else 1f
            incoming.exo.play()
            state.value = PlaybackState.Playing(0L, track)
            learnDuration()
            publishStreamDuration()
            updateAwaiting()
            onSessionPlayerChanged?.invoke(queueForwardingPlayer(incoming.exo))
            prefetchedFor = track.isrc
            schedulePrefetch(PREFETCH_DELAY_MS)

            if (fadeMs <= 0) {
                finishCrossfade()
                return true
            }
            rampJob =
                scope.launch {
                    val started = SystemClock.elapsedRealtime()
                    while (isActive) {
                        val t = ((SystemClock.elapsedRealtime() - started).toFloat() / fadeMs).coerceIn(0f, 1f)
                        incoming.exo.volume = sin(t * HALF_PI)
                        outgoing.exo.volume = cos(t * HALF_PI)
                        if (t >= 1f) break
                        delay(20L)
                    }
                    finishCrossfade()
                }
            return true
        }

        private fun finishCrossfade() {
            outgoingSlot?.let { retire(it) }
            outgoingSlot = null
            activeSlot?.exo?.volume = 1f
        }

        private fun abortCrossfade(keepVolume: Boolean = false) {
            rampJob?.cancel()
            val out = outgoingSlot ?: return
            retire(out)
            outgoingSlot = null
            if (!keepVolume) activeSlot?.exo?.volume = 1f
        }

        private fun retire(slot: Slot) {
            runCatching {
                slot.exo.pause()
                slot.exo.stop()
                slot.exo.clearMediaItems()
                slot.exo.volume = 1f
            }
            if (standbySlot == null) {
                standbySlot = slot
            } else {
                router.forget(slot.exo)
                runCatching { slot.exo.release() }
            }
        }

        private fun schedulePrefetch(delayMs: Long) {
            prefetchJob?.cancel()
            if (resolver == null || currentTrack == null) return
            prefetchJob =
                scope.launch {
                    delay(delayMs)
                    if (!prefetchAllowed()) return@launch
                    if (casting) {
                        upcomingTracks(1).firstOrNull()?.let { resolveUrl(it, forceRefresh = false) }
                        return@launch
                    }
                    val upcoming = upcomingTracks(if (isCharging()) 2 else 1)
                    upcoming.forEachIndexed { index, track ->
                        val url = resolveUrl(track, forceRefresh = false) ?: return@forEachIndexed
                        if (index == 0) attachNext(track, url)
                        warmCache(url)
                    }
                }
        }

        private fun upcomingTracks(count: Int): List<Track> {
            val result = mutableListOf<Track>()
            for (k in 1..count) {
                val at = pos + k
                val itemIndex =
                    when {
                        at < order.size -> order[at]
                        repeat.value == RepeatMode.ALL && !shuffle.value && order.isNotEmpty() -> order[at % order.size]
                        else -> null
                    } ?: break
                val track = items.getOrNull(itemIndex) ?: break
                if (track.isrc != currentTrack?.isrc && result.none { it.isrc == track.isrc }) result += track
            }
            return result
        }

        private fun attachNext(
            track: Track,
            url: String,
        ) {
            if (crossfadeActive()) return
            if (transitioning || player.currentMediaItem?.mediaId != currentTrack?.isrc) return
            val wanted = peekNextPos()?.let { trackAt(it) } ?: return
            if (wanted.isrc != track.isrc) return
            val i = player.currentMediaItemIndex
            if (player.mediaItemCount > i + 1) {
                if (player.getMediaItemAt(i + 1).mediaId == track.isrc) return
                player.removeMediaItem(i + 1)
            }
            player.addMediaItem(buildMediaItem(track, url))
        }

        private suspend fun warmCache(url: String) =
            withContext(Dispatchers.IO) {
                if (url.startsWith("file:") || url.startsWith("content:")) return@withContext
                try {
                    val spec =
                        DataSpec
                            .Builder()
                            .setUri(url)
                            .setKey(cacheKeyFor(url))
                            .setPosition(0)
                            .setLength(WARM_BYTES)
                            .build()
                    val writer = CacheWriter(cacheFactory.createDataSource(), spec, null, null)
                    val onCancel = currentCoroutineContext().job.invokeOnCompletion { cause -> if (cause != null) writer.cancel() }
                    try {
                        writer.cache()
                    } finally {
                        onCancel.dispose()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }

        private fun prefetchAllowed(): Boolean {
            val s = settings.state.value
            if (!s.preload) return false
            if (s.preloadUnmeteredOnly && !settings.onUnmeteredNetwork()) return false
            if (powerManager.isPowerSaveMode) return false
            if (Build.VERSION.SDK_INT >= 29 && powerManager.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE) return false
            val (percent, charging) = batteryState()
            return charging || percent > LOW_BATTERY_PERCENT
        }

        private fun isCharging(): Boolean = batteryState().second

        private fun batteryState(): Pair<Int, Boolean> {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val percent = if (level >= 0 && scale > 0) level * 100 / scale else 100
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            return percent to charging
        }

        private fun learnDuration() {
            val track = currentTrack ?: return
            if (track.durationMs > 0 || outputItemId() != track.isrc) return
            val duration = outputDurationMs()
            if (duration == C.TIME_UNSET || duration <= 0) return
            val fixed = track.copy(durationMs = duration)
            currentTrack = fixed
            val i = items.indexOfFirst { it.isrc == track.isrc }
            if (i >= 0) items[i] = fixed
            publishQueue()
            state.value =
                when (val s = state.value) {
                    is PlaybackState.Playing -> s.copy(track = fixed)
                    is PlaybackState.Paused -> s.copy(track = fixed)
                    else -> s
                }
        }

        private fun cacheKeyFor(url: String): String? {
            val uri = Uri.parse(url)
            val id = uri.getQueryParameter("id") ?: return null
            val itag = uri.getQueryParameter("itag") ?: return null
            val length = uri.getQueryParameter("clen") ?: return null
            return "yt:$id:$itag:$length"
        }

        private fun buildMediaItem(
            track: Track,
            url: String,
        ): MediaItem =
            MediaItem
                .Builder()
                .also { synchronized(sourceUrls) { sourceUrls[track.isrc] = url } }
                .setUri(url)
                .setMediaId(track.isrc)
                .setCustomCacheKey(cacheKeyFor(url))
                .setMediaMetadata(
                    MediaMetadata
                        .Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .setAlbumTitle(track.album)
                        .setArtworkUri((VideoStill.candidates(track.albumArtUrl).firstOrNull() ?: track.albumArtUrl)?.let(Uri::parse))
                        .also { builder ->
                            localCover(track)?.let { builder.setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER) }
                        }.build(),
                ).build()

        private fun localCover(track: Track): ByteArray? =
            try {
                File(File(context.filesDir, LocalCovers.DIR), LocalCovers.fileName(track.isrc))
                    .takeIf { it.isFile && it.length() in 1..MAX_LOCAL_COVER_BYTES }
                    ?.readBytes()
            } catch (_: Exception) {
                null
            }

        private fun syncQueuePositionTo(track: Track) {
            val itemAtPos = trackAt(pos)
            if (itemAtPos?.isrc == track.isrc) return
            val itemIndex = items.indexOfFirst { it.isrc == track.isrc }
            val newPos = if (itemIndex >= 0) order.indexOf(itemIndex) else -1
            if (newPos >= 0) {
                pos = newPos
            } else {
                items.clear()
                items.add(track)
                rebuildOrder(0)
            }
            publishQueue()
        }

        private fun rebuildOrder(currentItem: Int) {
            val indices = items.indices.toMutableList()
            if (shuffle.value) {
                indices.remove(currentItem)
                indices.shuffle()
                if (currentItem >= 0) indices.add(0, currentItem)
                order = indices
                pos = if (currentItem >= 0) 0 else -1
            } else {
                order = indices
                pos = currentItem
            }
        }

        private fun publishQueue() {
            queueFlow.value = QueueState(order.map { items[it] }, pos)
            scheduleSessionSave()
        }

        private fun startPositionUpdates() {
            positionJob?.cancel()
            positionJob =
                scope.launch {
                    while (isActive) {
                        val track = currentTrack
                        if (track != null && !transitioning && state.value !is PlaybackState.Loading &&
                            outputPlaying() && outputItemId() == track.isrc
                        ) {
                            if (streamDuration.value == 0L) {
                                learnDuration()
                                publishStreamDuration()
                            }
                            state.value = PlaybackState.Playing(outputPositionMs(), track)
                            persistPosition()
                        }
                        delay(if (powerManager.isInteractive) 500L else 2_000L)
                    }
                }
        }

        private companion object {
            const val SESSION_SAVE_DEBOUNCE_MS = 500L
            const val POSITION_SAVE_INTERVAL_MS = 10_000L
            const val MAX_LOCAL_COVER_BYTES = 400L * 1024
            const val RESTART_THRESHOLD_MS = 3_000L
            const val RESOLVE_START = 0.05f
            const val RESOLVE_END = 0.7f

            const val BUFFER_FOR_PLAYBACK_MS = 1_500

            const val CACHE_MAX_BYTES = 200L * 1024 * 1024

            const val WARM_BYTES = 256L * 1024

            const val PREFETCH_DELAY_MS = 2_000L
            const val UPGRADE_MIN_REMAINING_MS = 12_000L
            const val QUEUE_EDIT_PREFETCH_DELAY_MS = 500L

            const val LOW_BATTERY_PERCENT = 15

            const val MAX_RECOVERIES = 3

            const val HTTP_CONNECT_TIMEOUT_MS = 10_000
            const val HTTP_READ_TIMEOUT_MS = 15_000
            const val ONLINE_LOAD_RETRIES = 6
            const val OFFLINE_LOAD_RETRIES = 1_000
            const val OFFLINE_RETRY_DELAY_MS = 2_000L

            const val HEALTHY_AFTER_MS = 15_000L
            const val RECONNECT_SETTLE_MS = 600L

            const val RESOLVE_ATTEMPTS = 3
            const val TRANSITION_LOCK_MS = 90_000L

            const val ARM_LEAD_MS = 6_000L

            const val WATCH_IDLE_MS = 500L

            const val MANUAL_CROSSFADE_MS = 1_000

            const val HALF_PI = 1.5707964f
        }
    }

@UnstableApi
private class SchemeRoutingDataSource(
    private val local: DataSource,
    private val remote: DataSource,
) : DataSource {
    private var active: DataSource = remote

    override fun addTransferListener(transferListener: TransferListener) {
        local.addTransferListener(transferListener)
        remote.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        active = if (dataSpec.uri.scheme == "file" || dataSpec.uri.scheme == "content") local else remote
        return active.open(dataSpec)
    }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int = active.read(buffer, offset, length)

    override fun getUri(): Uri? = active.uri

    override fun getResponseHeaders(): Map<String, List<String>> = active.responseHeaders

    override fun close() = active.close()
}
