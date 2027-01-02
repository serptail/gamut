package com.gamut.feature.playerui

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalView
import com.gamut.core.designsystem.ArtistPickerSheet
import com.gamut.core.designsystem.LocalNotifier
import com.gamut.core.designsystem.LocalPlayerMotion
import com.gamut.core.designsystem.splitArtists
import com.gamut.core.player.CommentsProvider
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.gamut.core.cast.CastController
import com.gamut.core.cast.CastState
import com.gamut.core.designsystem.AcrylicHost
import com.gamut.core.designsystem.AdaptiveLayout
import com.gamut.core.designsystem.ArtistLine
import com.gamut.core.designsystem.CoverPalette
import com.gamut.core.designsystem.ExplicitMark
import com.gamut.core.designsystem.FocusLive
import com.gamut.core.designsystem.GamutMotion
import com.gamut.core.designsystem.LocalAppearance
import com.gamut.core.designsystem.LocalCoverPalette
import com.gamut.core.designsystem.PlayerStyle
import com.gamut.core.designsystem.LyricsShareSheet
import com.gamut.core.designsystem.ShareSheet
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.VideoViewMode
import com.gamut.core.designsystem.acrylicSource
import com.gamut.core.designsystem.adaptiveGutter
import com.gamut.core.designsystem.isWideLayout
import com.gamut.core.designsystem.rememberArtistTap
import com.gamut.core.designsystem.wideEdgeMargin
import com.gamut.core.model.MotionCoverProvider
import com.gamut.core.model.PlaybackState
import com.gamut.core.model.RepeatMode as PlaybackRepeatMode
import com.gamut.core.model.Track
import com.gamut.core.model.isVideo
import com.gamut.core.player.AudioPipelineInfo
import com.gamut.core.player.EqualizerController
import com.gamut.core.player.ModController
import com.gamut.core.player.ModPreset
import com.gamut.core.player.MusicPlayer
import com.gamut.core.player.SoundCheck
import com.gamut.core.player.VideoIntent
import com.gamut.core.player.VideoStreamProvider
import com.gamut.feature.playerui.components.ArtworkWithRing
import com.gamut.feature.playerui.components.BouncingText
import com.gamut.feature.playerui.components.DepthIcon
import com.gamut.feature.playerui.components.DoubleTapSeek
import com.gamut.feature.playerui.components.DoubleTapSeekMs
import com.gamut.feature.playerui.components.DoubleTapSeekOverlay
import com.gamut.feature.playerui.components.GestureTutorial
import com.gamut.feature.playerui.components.TimeRow
import com.gamut.feature.playerui.components.VolumeHud
import com.gamut.feature.playerui.components.VolumeHudOverlay
import com.gamut.feature.playerui.components.WaveformSource
import com.gamut.feature.playerui.components.backdropArtUrl
import com.gamut.feature.playerui.components.bounceTap
import com.gamut.feature.playerui.components.doubleTapSeekGesture
import com.gamut.feature.playerui.components.rememberCoverAccent
import com.gamut.feature.playerui.components.rememberCoverSubAccent
import com.gamut.feature.playerui.components.rememberCoverTint
import com.gamut.feature.playerui.components.rememberIsTelevision
import com.gamut.feature.playerui.components.rememberMotionCover
import com.gamut.feature.playerui.components.rememberWaveform
import com.gamut.feature.playerui.components.skipTap
import com.gamut.feature.playerui.components.swipeVolumeGesture
import com.gamut.feature.playerui.components.tapTarget
import com.gamut.feature.playerui.components.volumeHudAnchor
import com.gamut.feature.playerui.components.volumeHudHeaderAnchor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged

private val FavoriteColor = Color(0xFFFF4D6D)
private const val PrefsName = "player_ui"
private const val PrefLyricsOn = "lyrics_on"
private const val PrefGestureTutorialSeen = "gesture_tutorial_seen"
private const val PrefVideoOn = "video_on"

private val VideoTopSpace = 200.dp

private const val VideoUiScale = 0.8f

private fun Modifier.shrunk(scale: Float): Modifier =
    if (scale >= 1f) {
        this
    } else {
        layout { measurable, constraints ->
            val innerWidth = (constraints.maxWidth / scale).roundToInt()
            val placeable = measurable.measure(Constraints(minWidth = innerWidth, maxWidth = innerWidth))
            layout(constraints.maxWidth, (placeable.height * scale).roundToInt()) {
                placeable.placeWithLayer(0, 0) {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0f)
                }
            }
        }
    }

@Composable
fun PlayerScreen(
    player: MusicPlayer,
    onBack: () -> Unit = {},
    favoriteIsrcs: Set<String> = emptySet(),
    onToggleFavorite: (Track) -> Unit = {},
    playlists: List<PlaylistPickerItem> = emptyList(),
    onAddToPlaylist: (Track, String) -> Unit = { _, _ -> },
    playlistIdsWithTrack: Set<String> = emptySet(),
    onRemoveFromPlaylist: (Track, String) -> Unit = { _, _ -> },
    exactPlaylistIds: Set<String> = emptySet(),
    onRemoveExactFromPlaylist: (Track, String) -> Unit = { _, _ -> },
    onCreatePlaylistAndAdd: (Track, String) -> Unit = { _, _ -> },
    onGoToArtist: (Track) -> Unit = {},
    onGoToAlbum: ((Track) -> Unit)? = null,
    active: Boolean = true,
    videoProvider: VideoStreamProvider? = null,
    motionCoverProvider: MotionCoverProvider? = null,
    commentsProvider: CommentsProvider? = null,
    onDownload: ((Track) -> Unit)? = null,
    downloadStatusOf: (Track) -> String? = { null },
    suggestionsFor: (suspend (Track) -> List<Track>)? = null,
    onPlaySuggestion: (Track, List<Track>) -> Unit = { _, _ -> },
    videosFor: (suspend (Track) -> List<Track>)? = null,
    followedArtists: Set<String> = emptySet(),
    followKeyOf: suspend (String) -> String? = { null },
    onToggleFollow: ((key: String, name: String, imageUrl: String?) -> Unit)? = null,
) {
    val state by player.playbackState.collectAsStateWithLifecycle()
    val liveTrack by remember { derivedStateOf { (state as? PlaybackState.Playing)?.track ?: (state as? PlaybackState.Paused)?.track } }
    var lastTrack by remember { mutableStateOf<Track?>(null) }
    LaunchedEffect(liveTrack) { liveTrack?.let { lastTrack = it } }
    val track: Track? = liveTrack ?: lastTrack

    val isPlaying by remember { derivedStateOf { state is PlaybackState.Playing } }
    var shownPlaying by remember { mutableStateOf(isPlaying) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            shownPlaying = true
        } else {
            delay(700)
            shownPlaying = false
        }
    }
    val showLoading by player.loadingTrack.collectAsStateWithLifecycle()
    val loadProgressState = player.loadProgress.collectAsStateWithLifecycle()
    val awaiting by player.awaitingAudio.collectAsStateWithLifecycle()
    var bufferingShown by remember { mutableStateOf(false) }
    LaunchedEffect(awaiting) {
        if (awaiting) {
            delay(500)
            bufferingShown = true
        } else {
            bufferingShown = false
        }
    }
    val spinnerOn = showLoading || bufferingShown

    val streamDuration by player.streamDurationMs.collectAsStateWithLifecycle()
    val catalogDuration = track?.durationMs ?: 0L
    val effectiveDurationMs = effectiveDuration(catalogDuration, streamDuration)
    val duration = effectiveDurationMs.coerceAtLeast(1L)
    val shuffleOn by player.shuffleEnabled.collectAsStateWithLifecycle()
    val repeatMode by player.repeatMode.collectAsStateWithLifecycle()
    val queueState by player.queue.collectAsStateWithLifecycle()
    var showQueue by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val eq = remember { EqualizerController.get(context) }
    val eqState by eq.state.collectAsStateWithLifecycle()
    var showEq by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    val cast = remember { CastController.get(context) }
    val castState by cast.state.collectAsStateWithLifecycle()
    var showCast by remember { mutableStateOf(false) }
    LaunchedEffect(cast) { cast.ensureInitialized() }
    var showMore by remember { mutableStateOf(false) }
    val pipelineDetails by AudioPipelineInfo.details.collectAsStateWithLifecycle()
    var showShare by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    val playlistChanges = remember { androidx.compose.runtime.mutableStateMapOf<String, Map<String, Boolean>>() }
    val modState by ModController.state.collectAsStateWithLifecycle()
    var showMod by remember { mutableStateOf(false) }
    val sleepEndsAt by SleepTimer.endsAt.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val volumeHud = remember { VolumeHud(context.getSystemService(AudioManager::class.java), haptic) }

    val prefs = remember { context.getSharedPreferences(PrefsName, Context.MODE_PRIVATE) }
    var lyricsOn by remember { mutableStateOf(prefs.getBoolean(PrefLyricsOn, true)) }
    var lyricsPanelOpen by remember { mutableStateOf(false) }
    var videoChosen by remember { mutableStateOf(prefs.getBoolean(PrefVideoOn, false)) }
    val audioOnly by VideoIntent.audioOnly.collectAsStateWithLifecycle()
    val videoItem = track?.takeIf { it.isVideo }?.isrc
    val videoOn = if (videoItem != null) videoItem !in audioOnly else videoChosen
    val doubleTapSeek = remember { DoubleTapSeek() }
    var showGestureTutorial by remember { mutableStateOf(false) }
    var tutorialVolume by remember { mutableStateOf<Float?>(null) }
    val isTv = rememberIsTelevision()
    val gesturesOn = LocalAppearance.current.playerGestures

    var videoAsked by remember(track?.isrc) { mutableStateOf(false) }
    val toggleVideo: () -> Unit = {
        videoAsked = !videoOn
        if (videoItem != null) {
            VideoIntent.setPicture(videoItem, !videoOn)
        } else {
            videoChosen = !videoChosen
            prefs.edit().putBoolean(PrefVideoOn, videoChosen).apply()
        }
    }

    val leave: () -> Unit = { if (active) onBack() }
    BackHandler(enabled = active && !lyricsPanelOpen) { leave() }
    BackHandler(enabled = active && lyricsPanelOpen) { lyricsPanelOpen = false }
    BackHandler(enabled = active && showGestureTutorial) { showGestureTutorial = false }
    LaunchedEffect(active, track != null, gesturesOn) {
        if (gesturesOn && active && track != null && !prefs.getBoolean(PrefGestureTutorialSeen, false)) {
            delay(1000L)
            if ((isTv || volumeHud.anchor.width > 0f) && !lyricsPanelOpen) {
                prefs.edit().putBoolean(PrefGestureTutorialSeen, true).apply()
                showGestureTutorial = true
            }
        }
    }
    LaunchedEffect(active) { if (!active) showGestureTutorial = false }
    LaunchedEffect(gesturesOn) { if (!gesturesOn) showGestureTutorial = false }
    LaunchedEffect(active) {
        if (!active) {
            delay(850L)
            lyricsPanelOpen = false
        }
    }
    val clock = remember { PlayerClock() }
    LaunchedEffect(modState.settings.speed) { clock.setSpeed(modState.settings.speed) }
    LaunchedEffect(player) { clock.follow(player) }
    LaunchedEffect(player, clock.live) { if (clock.live) clock.sample(player) }
    LaunchedEffect(clock.live, duration, active) { if (clock.live && active) clock.tick(duration) }

    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    val durationKnown = effectiveDurationMs > 0L
    val currentKey = track?.let { it.isrc.orEmpty() + "|" + it.title }
    val progressProvider =
        remember(duration, durationKnown, currentKey, showLoading) {
            {
                val clockPosition = clock.positionMs
                val clockKey = clock.anchoredKey
                scrubFraction ?: when {
                    showLoading -> loadProgressState.value.coerceIn(0f, 1f)
                    durationKnown && clockKey == currentKey -> (clockPosition / duration).coerceIn(0f, 1f)
                    else -> 0f
                }
            }
        }
    val positionProvider = remember(progressProvider, duration) { { (progressProvider() * duration).toLong() } }
    val lyricsPosition = remember(clock) { { clock.positionMs.toLong() + LyricsSyncOffsetMs } }

    val seekToFraction: (Float) -> Unit = { fraction ->
        val target = (fraction * duration).toLong()
        clock.seeked(target)
        player.seekTo(target)
    }
    val seekToMs: (Long) -> Unit = { ms ->
        val target = (ms - LyricsSyncOffsetMs).coerceAtLeast(0L)
        clock.seeked(target)
        player.seekTo(target)
    }
    val seekByMs: (Long) -> Unit = { delta ->
        if (durationKnown) {
            val now = (progressProvider() * duration).toLong()
            seekToFraction(((now + delta).toFloat() / duration).coerceIn(0f, 1f))
        }
    }
    val togglePlay: () -> Unit = {
        if (shownPlaying) player.pause() else player.resume()
        shownPlaying = !shownPlaying
    }
    val currentSeekByMs by androidx.compose.runtime.rememberUpdatedState(seekByMs)
    val coverDoubleTap: (Int) -> Unit = { direction ->
        doubleTapSeek.registerSeek(direction)
        seekByMs(direction * DoubleTapSeekMs)
    }
    val coverFocus = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current
    LaunchedEffect(active) {
        if (active && inputMode.inputMode == InputMode.Keyboard) {
            delay(420L)
            runCatching { coverFocus.requestFocus() }
        }
    }

    val lyricsKey = track?.let { it.isrc.orEmpty().ifBlank { "${it.title}|${it.artist}" } }
    var lyricsState by remember(lyricsKey) {
        mutableStateOf<LyricsState>(track?.let { LyricsRepository.cached(it) } ?: LyricsState.Loading)
    }
    var lyricsRetry by remember(lyricsKey) { mutableIntStateOf(0) }
    var lyricsTriedSeconds by remember(lyricsKey) { mutableIntStateOf(-1) }
    val lyricsSeconds = (effectiveDurationMs / 1000).toInt()
    LaunchedEffect(lyricsKey, lyricsRetry, lyricsOn, lyricsSeconds, active) {
        val t = track ?: return@LaunchedEffect
        if (!lyricsOn || !active) return@LaunchedEffect
        if (SoundCheck.isSample(t)) {
            lyricsState = LyricsState.NotAvailable("The sound check loop has no words")
            return@LaunchedEffect
        }
        val shown = lyricsState
        if (shown is LyricsState.Loaded && (shown.isSynced || lyricsTriedSeconds == lyricsSeconds)) return@LaunchedEffect
        if (shown !is LyricsState.Loaded) lyricsState = LyricsState.Loading
        lyricsTriedSeconds = lyricsSeconds
        var attempt = 0
        while (true) {
            val result = LyricsRepository.fetchLyrics(t, effectiveDurationMs)
            if (result is LyricsState.Loaded || shown !is LyricsState.Loaded) lyricsState = result
            if (result !is LyricsState.Error || ++attempt >= 20) break
            delay((2_000L * attempt).coerceAtMost(15_000L))
        }
    }
    val activeLine =
        remember(lyricsState, clock) {
            derivedStateOf {
                val s = lyricsState
                if (s is LyricsState.Loaded && s.isSynced) activeLineIndex(s.lines, lyricsPosition()) else -1
            }
        }
    val activeIndex: () -> Int = remember(activeLine) { { activeLine.value } }

    var artistInfo by remember(lyricsKey) { mutableStateOf(track?.let { ArtistInfoRepository.cached(it) }) }
    var artistLoading by remember(lyricsKey) { mutableStateOf(artistInfo == null) }
    LaunchedEffect(lyricsKey, active) {
        val t = track ?: return@LaunchedEffect
        if (!active) return@LaunchedEffect
        if (artistInfo != null) {
            artistLoading = false
            return@LaunchedEffect
        }
        var attempt = 0
        while (artistInfo == null && attempt < 3) {
            artistInfo = ArtistInfoRepository.fetch(t).takeIf { it.imageUrl != null || it.credits.size > 1 }
            if (artistInfo == null) {
                attempt++
                if (attempt < 3) delay(10_000L * attempt)
            }
        }
        artistLoading = false
    }

    val rawArt = track?.albumArtUrl
    val motionCover by rememberMotionCover(track, motionCoverProvider, active)
    val artUrl = remember(rawArt) { backdropArtUrl(rawArt) }
    val accent = rememberCoverAccent(artUrl)
    val lyricHighlight = rememberCoverSubAccent(artUrl, fallback = accent)
    val tint = rememberCoverTint(artUrl)
    SideEffect {
        WaveformSource.init(context)
        WaveformSource.provider = { t -> player.sourceUrlFor(t.isrc) }
    }
    val waveform = rememberWaveform(track.takeIf { active })
    val waveformDone = waveform.isNotEmpty() && waveform.indexOfLast { it > 0f } >= waveform.size * 9 / 10
    val alignedLyrics =
        remember(lyricsState, waveformDone, effectiveDurationMs) {
            val s = lyricsState
            if (s is LyricsState.Loaded && s.isSynced && waveformDone) {
                LyricsState.Loaded(LyricsAudioAligner.refine(s.lines, waveform, effectiveDurationMs), true)
            } else {
                s
            }
        }

    val shownLyrics = rememberTranslatedLyrics(alignedLyrics)

    val artistTap =
        rememberArtistTap(track?.artist.orEmpty(), track?.album) { name ->
            track?.let { t -> onGoToArtist(t.copy(artist = name)) }
        }
    val goToArtist: () -> Unit = artistTap.onClick

    val gutter = adaptiveGutter(AdaptiveLayout.PlayerMaxWidth)

    val videoSource = rememberVideoSource(track, videoProvider, enabled = videoOn, active = active)
    val swap = rememberVideoSwap()
    val videoViewMode = LocalAppearance.current.videoViewMode
    val watchMode = videoViewMode == VideoViewMode.Watch && !isTv
    val liveStream = videoSource.stream.value
    val videoWanted =
        videoOn && videoProvider != null && track != null && !videoSource.missing.value &&
            (liveStream != null || watchMode || (active && (videoAsked || swap.showsVideo)))
    val heroStream =
        when {
            !swap.showsVideo -> null
            videoWanted -> liveStream.takeIf { swap.mayStart }
            else -> swap.lastStream
        }
    SideEffect { if (videoWanted || !swap.showsVideo) swap.lastStream = heroStream }
    val playerMotion = LocalPlayerMotion.current
    val currentStream by rememberUpdatedState(liveStream)
    LaunchedEffect(swap, videoWanted, active) {
        val open = active && (playerMotion == null || playerMotion.fraction >= 0.999f)
        swap.go(videoWanted, animated = open) { currentStream != null }
    }
    val notifier = LocalNotifier.current
    LaunchedEffect(videoSource.missing.value) {
        if (videoSource.missing.value && videoAsked && videoOn) {
            videoAsked = false
            notifier.info("No video found for this song")
        }
    }
    var videoShown by remember(heroStream?.url) { mutableStateOf(false) }
    val videoMode = swap.showsVideo
    val watching = videoMode && watchMode
    val videoReveal = if (videoMode) 1f else 0f

    var videoExpanded by remember { mutableStateOf(false) }
    val boxedVideo = videoMode && videoViewMode == VideoViewMode.Boxed && (!isWideLayout() || videoExpanded)
    LaunchedEffect(boxedVideo, watching, active) { if ((!boxedVideo && !watching) || !active) videoExpanded = false }
    BackHandler(enabled = active && videoExpanded) { videoExpanded = false }
    ExpandedVideoWindow(enabled = videoExpanded, keepStatusBarHidden = active)
    HideStatusBar(hidden = active)
    var videoSlot by remember { mutableStateOf<Rect?>(null) }
    val boxedScroll = rememberPlayerScroll()
    var watchSlot by remember { mutableStateOf<Rect?>(null) }
    val watchScroll = rememberPlayerScroll()
    val watchPalette = rememberWatchPalette()
    DarkNavigationButtons(enabled = watching && active && !videoExpanded && !lyricsPanelOpen && watchPalette.isLight)
    var watchComments by remember { mutableStateOf(false) }
    LaunchedEffect(watching, active) { if (!watching || !active) watchComments = false }
    var boxedViewportTop by remember { mutableStateOf(0f) }
    val fullScroll = rememberPlayerScroll()
    val windowSize = LocalView.current.let { view -> { Size(view.width.toFloat(), view.height.toFloat()) } }
    val boxCornerPx = with(LocalDensity.current) { BoxCorner.toPx() }
    SideEffect {
        swap.clearVideoPose = {
            videoSlot = null
            watchSlot = null
        }
        swap.videoPose = {
            val whole = Rect(Offset.Zero, windowSize())
            when {
                videoExpanded -> PicturePose(whole)
                watching -> watchSlot?.let { PicturePose(it) }
                boxedVideo -> {
                    videoSlot?.translate(0f, -boxedScroll.value.toFloat())?.takeIf { it.bottom > it.height * 0.6f }?.let {
                        PicturePose(it, boxCornerPx)
                    }
                }
                videoBehindScroll(fullScroll.value / whole.height) > 0.5f -> PicturePose(whole, alpha = 0f, behindPage = true)
                else -> null
            }
        }
    }

    // Full video mode: the player UI folds away on tap or after a short idle.
    val fullVideo = videoMode && !boxedVideo && !watching
    var immersive by remember { mutableStateOf(false) }
    var touching by remember { mutableStateOf(false) }
    var touches by remember { mutableIntStateOf(0) }
    val videoHud = remember { VolumeHud(context.getSystemService(AudioManager::class.java), haptic) }
    val overlayOpen =
        lyricsPanelOpen || showGestureTutorial || showQueue || showEq || showStats || showComments || showSleep ||
            showCast || showMore || showShare || showAddToPlaylist || showMod
    val canFold = fullVideo && active && !overlayOpen && !swap.busy
    LaunchedEffect(canFold) { if (!canFold) immersive = false }
    LaunchedEffect(canFold, immersive, touching, touches, isPlaying, videoShown, scrubFraction != null, fullScroll.value == 0) {
        if (canFold && !immersive && !touching && !isTv && isPlaying && videoShown && scrubFraction == null && fullScroll.value == 0) {
            delay(ImmersiveAfterMs)
            immersive = true
        }
    }
    BackHandler(enabled = active && immersive) { immersive = false }
    HideNavigationBar(hidden = immersive)
    val fold = animateFloatAsState(
        if (immersive) 1f else 0f,
        tween(450, easing = GamutMotion.Settle),
        label = "videoFold",
    )

    val meshStyle = LocalAppearance.current.playerStyle == PlayerStyle.Mesh && !videoMode
    val artworkMesh = if (meshStyle) rememberArtworkMesh(artUrl) else null
    val fullBleedStyle = LocalAppearance.current.playerStyle.let { it == PlayerStyle.Cover || it == PlayerStyle.Immersive }
    val classicPlayer = !meshStyle && !(fullBleedStyle && !videoMode)
    val topBarPx = with(LocalDensity.current) { WindowInsets.playerStatusBars.getTop(this) + 64.dp.toPx() }
    val meshSeam = remember { MeshSeam() }
    val meshSeamLift = animateFloatAsState(if (lyricsPanelOpen) 0f else 1f, tween(400), label = "mesh-seam-lift")

    val videoLoading = videoOn && (videoSource.resolving.value || (heroStream != null && !videoShown))
    CompositionLocalProvider(
        LocalCoverPalette provides CoverPalette.Neutral,
        LocalVideoLoading provides videoLoading,
        LocalLyricsOnVideo provides fullVideo,
    ) {
        AcrylicHost(
            Modifier
                .fillMaxSize()
                .background(CoverPalette.Neutral.base)
                .onPreviewKeyEvent {
                    immersive = false
                    touches++
                    false
                }.then(
                    if (!canFold) {
                        Modifier
                    } else {
                        Modifier.videoFoldTaps(
                            onTouching = {
                                touching = it
                                if (!it) touches++
                            },
                            onTap = { immersive = true },
                        )
                    },
                )
                .then(if (meshStyle) meshSeam.onHost else Modifier)
                .then(if (lyricsPanelOpen || videoExpanded || immersive || watching || !gesturesOn) Modifier else Modifier.swipeVolumeGesture(volumeHud))
                .then(
                    if (lyricsPanelOpen || videoMode || showGestureTutorial || classicPlayer || !gesturesOn) {
                        Modifier
                    } else {
                        Modifier.doubleTapSeekGesture(
                            hud = volumeHud,
                            seek = doubleTapSeek,
                            topExclusionPx = { topBarPx },
                            onSeekBy = { currentSeekByMs(it) },
                        )
                    },
                ),
        ) {
            val coverStyle = fullBleedStyle && !videoMode
            val exactLyrics = (shownLyrics as? LyricsState.Loaded)?.lines?.any { it.exact } == true
            val playhead = remember(clock, exactLyrics) { FlowPlayhead(clock, if (exactLyrics) 0L else LyricsSyncOffsetMs) }
            val lyricsLoaded = shownLyrics as? LyricsState.Loaded
            val flowLines = remember(lyricsLoaded) { lyricsLoaded?.lines?.toFlowLines(lyricsLoaded.isSynced) }
            val stripKey = lyricsKey.orEmpty()
            val extrasContent: @Composable () -> Unit = {
                val hideLyricsCard = videoMode && !boxedVideo && !isWideLayout()
                if (lyricsOn && !hideLyricsCard) {
                    LyricsPreviewCard(
                        lyricsState = alignedLyrics,
                        activeIndex = activeIndex,
                        tint = tint,
                        onShowLyrics = { lyricsPanelOpen = true },
                        onRetry = { lyricsRetry++ },
                    )
                    Spacer(Modifier.height(24.dp))
                }
                if (track != null) {
                    if (commentsProvider != null) {
                        CommentsPeek(track, commentsProvider, onClick = { showComments = true })
                        Spacer(Modifier.height(24.dp))
                    }
                    ArtistAboutSection(
                        artistName = track.artist,
                        info = artistInfo,
                        loading = artistLoading,
                        fallbackArtUrl = rawArt,
                        onArtistClick = goToArtist,
                    )
                    if (suggestionsFor != null) {
                        PlayerSuggestions(
                            track = track,
                            active = active,
                            load = suggestionsFor,
                            onPlay = onPlaySuggestion,
                            onAddToQueue = { player.addToQueue(it) },
                        )
                    }
                }
            }

            val swapBackdrop = rememberFullArtworkBlurImage(artUrl, prepare = active)
            if (swap.busy) FullArtworkBlurBackdrop(image = swapBackdrop)
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = swap.page.value }) {
            if (coverStyle) {
                StyledPlayerLayer(
                    style = LocalAppearance.current.playerStyle,
                    motion = motionCover,
                    track = track,
                    rawArt = rawArt,
                    blurArt = artUrl,
                    active = active,
                    isPlaying = shownPlaying,
                    live = clock.live,
                    loading = spinnerOn,
                    progress = progressProvider,
                    positionMs = positionProvider,
                    durationMs = effectiveDurationMs,
                    onScrub = { scrubFraction = it },
                    onSeekFraction = seekToFraction,
                    onTogglePlay = togglePlay,
                    onPrevious = player::skipPrevious,
                    onNext = player::skipNext,
                    isFavorite = track?.isrc?.let { it in favoriteIsrcs } == true,
                    onToggleFavorite = { track?.let(onToggleFavorite) },
                    onArtist = { name -> track?.let { t -> onGoToArtist(t.copy(artist = name)) } },
                    lyricsOn = lyricsOn,
                    lyricsState = shownLyrics,
                    playhead = playhead,
                    lyricsOpen = lyricsPanelOpen,
                    onLyricsOpenChange = { lyricsPanelOpen = it },
                    onSeekToMs = seekToMs,
                    onRetryLyrics = { lyricsRetry++ },
                    shuffleOn = shuffleOn,
                    repeatMode = repeatMode,
                    accent = accent,
                    modActive = modState.preset != ModPreset.ORIGINAL,
                    onShuffle = { player.setShuffle(!shuffleOn) },
                    onQueue = { showQueue = true },
                    onAddToPlaylist = { showAddToPlaylist = true },
                    onRepeat = {
                        player.setRepeatMode(
                            when (repeatMode) {
                                PlaybackRepeatMode.OFF -> PlaybackRepeatMode.ALL
                                PlaybackRepeatMode.ALL -> PlaybackRepeatMode.ONE
                                PlaybackRepeatMode.ONE -> PlaybackRepeatMode.OFF
                            },
                        )
                    },
                    onMod = { showMod = true },
                    onMore = { showMore = true },
                    videoSupported = videoProvider != null,
                    videoOn = videoOn,
                    onToggleVideo = toggleVideo,
                    onBack = leave,
                    volumeHud = volumeHud,
                    coverFocus = coverFocus,
                    extras = extrasContent,
                    highlight = lyricHighlight,
                    waveform = waveform,
                )
                VolumeHudOverlay(volumeHud, preview = tutorialVolume)
                DoubleTapSeekOverlay(volumeHud, doubleTapSeek)
                if (showGestureTutorial && !lyricsPanelOpen) {
                    GestureTutorial(
                        hud = volumeHud,
                        remote = isTv,
                        onPreviewVolume = { tutorialVolume = it },
                        onDone = {
                            showGestureTutorial = false
                            tutorialVolume = null
                            if (isTv) runCatching { coverFocus.requestFocus() }
                        },
                    )
                }
            } else {
                if (meshStyle) {
                    ArtworkMeshBackdrop(artworkMesh, animate = active, seam = { meshSeam.px * meshSeamLift.value })
                } else if (artUrl != null && !watching) {
                    val classicBackdrop = rememberFullArtworkBlurImage(artUrl, prepare = active)
                    var heldBackdrop by remember { mutableStateOf(classicBackdrop) }
                    LaunchedEffect(classicBackdrop) { if (classicBackdrop != null) heldBackdrop = classicBackdrop }
                    FullArtworkBlurBackdrop(image = classicBackdrop ?: heldBackdrop)
                }

                val wide = isWideLayout()

                if (heroStream != null && !boxedVideo && !watching) {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = fold.value }.background(Color.Black))
                    VideoHero(
                        stream = heroStream,
                        player = player,
                        active = active && !lyricsPanelOpen,
                        speed = modState.settings.speed,
                        onFailed = videoSource.refresh,
                        onRendered = { videoShown = true },
                        mode = if (wide) HeroMode.Backdrop else HeroMode.Rotated,
                        fit = { fold.value },
                        frame = swap.frame,
                        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = videoBehindScroll(fullScroll.value / size.height) },
                    )
                }

                val edge = if (wide) (wideEdgeMargin() - 24.dp).coerceAtLeast(0.dp) else gutter

                val trackHeader: @Composable () -> Unit = {
                    Box(Modifier.volumeHudHeaderAnchor(volumeHud)) {
                        TrackHeader(
                            title = track?.title.orEmpty(),
                            artist = track?.artist.orEmpty(),
                            albumTitle = track?.album,
                            explicit = track?.isExplicit,
                            onArtist = { name -> track?.let { t -> onGoToArtist(t.copy(artist = name)) } },
                            isFavorite = track?.isrc?.let { it in favoriteIsrcs } == true,
                            onToggleFavorite = { track?.let(onToggleFavorite) },
                            showFavorite = !videoMode || boxedVideo,
                            videoSupported = videoProvider != null,
                            videoOn = videoOn,
                            onToggleVideo = toggleVideo,
                        )
                    }
                }

                val controlsGrid: @Composable () -> Unit = {
                    ControlsGrid(
                        shuffleOn = shuffleOn,
                        repeatMode = repeatMode,
                        accent = accent,
                        modActive = modState.preset != ModPreset.ORIGINAL,
                        onShuffle = { player.setShuffle(!shuffleOn) },
                        onQueue = { showQueue = true },
                        onAddToPlaylist = { showAddToPlaylist = true },
                        onRepeat = {
                            player.setRepeatMode(
                                when (repeatMode) {
                                    PlaybackRepeatMode.OFF -> PlaybackRepeatMode.ALL
                                    PlaybackRepeatMode.ALL -> PlaybackRepeatMode.ONE
                                    PlaybackRepeatMode.ONE -> PlaybackRepeatMode.OFF
                                },
                            )
                        },
                        onShare = { showShare = true },
                        onMod = { showMod = true },
                    )
                }

                val seekStep = if (duration > 0) (10_000f / duration).coerceIn(0.005f, 0.1f) else 0.04f

                val playerContent: @Composable ColumnScope.(Dp) -> Unit = { coverMax ->
                    if (videoMode || meshStyle) {
                        if (videoMode) {
                            if (wide) {
                                Spacer(Modifier.height(VideoTopSpace).volumeHudAnchor(volumeHud))
                            } else {
                                Spacer(Modifier.height(0.dp).volumeHudAnchor(volumeHud))
                            }
                        } else {
                            Spacer(Modifier.height(10.dp))
                            Spacer(Modifier.weight(0.2f))
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                MeshSleeve(
                                    url = rawArt,
                                    isPlaying = shownPlaying,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .widthIn(max = minOf(coverMax, MeshSleeveMaxWidth))
                                            .then(meshSeam.onSleeve)
                                            .volumeHudAnchor(volumeHud),
                                    dockEnabled = !lyricsPanelOpen,
                                    motion = motionCover,
                                )
                            }
                            Spacer(Modifier.height(28.dp))
                            Spacer(Modifier.weight(0.5f))
                        }
                        trackHeader()
                        Spacer(Modifier.height(6.dp))
                        LyricStripBlock(
                            lyricsOn = lyricsOn,
                            lyricsState = shownLyrics,
                            flowLines = flowLines,
                            trackKey = stripKey,
                            playhead = playhead,
                            isPlaying = clock.live,
                            onOpen = { lyricsPanelOpen = true },
                            highlight = lyricHighlight,
                        )
                        Spacer(Modifier.height(6.dp))
                        if (!videoMode) Spacer(Modifier.weight(0.8f))
                        MeshScrubber(
                            progress = progressProvider,
                            onScrub = { scrubFraction = it },
                            onSeekFraction = seekToFraction,
                            seekStep = seekStep,
                            waveform = waveform,
                        )
                        TimeRow(positionProvider, effectiveDurationMs)
                        Spacer(Modifier.height(6.dp))
                        MeshTransport(
                            isPlaying = shownPlaying,
                            loading = spinnerOn,
                            onPrevious = player::skipPrevious,
                            onTogglePlay = togglePlay,
                            onNext = player::skipNext,
                            playModifier = Modifier.focusRequester(coverFocus),
                        )
                        Spacer(Modifier.height(4.dp))
                        if (!videoMode) Spacer(Modifier.weight(0.5f))
                        controlsGrid()
                    } else {
                        Spacer(Modifier.height(10.dp))
                        trackHeader()
                        Spacer(Modifier.height(36.dp))
                        Spacer(Modifier.weight(0.7f))

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .layout { measurable, constraints ->
                                    val extra = ArtworkExtraWidth.roundToPx()
                                    val w = constraints.maxWidth + extra * 2
                                    val placeable = measurable.measure(Constraints(minWidth = w, maxWidth = w))
                                    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DepthIcon(
                                TablerIcons.TrackPrev,
                                "Previous",
                                Modifier.skipTap(-1, player::skipPrevious).padding(SideButtonPadding),
                                size = SideButtonSize,
                            )
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                ArtworkWithRing(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .widthIn(max = coverMax)
                                            .focusRequester(coverFocus)
                                            .volumeHudAnchor(volumeHud),
                                    url = rawArt,
                                    progress = progressProvider,
                                    onScrub = { scrubFraction = it },
                                    isPlaying = shownPlaying,
                                    enabled = true,
                                    loading = spinnerOn,
                                    waveform = waveform,
                                    onTogglePlay = togglePlay,
                                    onSeekFraction = seekToFraction,
                                    seekStep = seekStep,
                                    dockEnabled = !lyricsPanelOpen,
                                    onDoubleTapSeek = if (videoMode || !gesturesOn) null else coverDoubleTap,
                                    motion = motionCover,
                                )
                            }
                            DepthIcon(
                                TablerIcons.TrackNext,
                                "Next",
                                Modifier.skipTap(1, player::skipNext).padding(SideButtonPadding),
                                size = SideButtonSize,
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        TimeRow(positionProvider, effectiveDurationMs)
                        Spacer(Modifier.weight(0.5f))

                        LyricStripBlock(
                            lyricsOn = lyricsOn,
                            lyricsState = shownLyrics,
                            flowLines = flowLines,
                            trackKey = stripKey,
                            playhead = playhead,
                            isPlaying = clock.live,
                            onOpen = { lyricsPanelOpen = true },
                            highlight = lyricHighlight,
                            modifier = Modifier.padding(top = 4.dp),
                        )

                        Spacer(Modifier.height(4.dp))
                        Spacer(Modifier.weight(0.8f))
                        controlsGrid()
                    }
                }

                if (!watching) Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.playerStatusBars)) {
                    FocusLive(!lyricsPanelOpen) {
                        PlayerTopBar(
                            leave,
                            onMore = { showMore = true },
                            favorite = if (videoMode && !boxedVideo) track?.isrc?.let { it in favoriteIsrcs } == true else null,
                            onToggleFavorite = { track?.let(onToggleFavorite) },
                            modifier =
                                Modifier.foldAway(fold, up = true).fillMaxWidth().padding(
                                    start = 24.dp + edge,
                                    end =
                                        24.dp + edge,
                                ),
                        )

                        if (boxedVideo) {
                            if (!videoExpanded) {
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .onGloballyPositioned { boxedViewportTop = it.positionInRoot().y }
                                        .verticalScroll(boxedScroll),
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp + gutter)
                                            .padding(top = 8.dp, bottom = 14.dp)
                                            .layout { measurable, constraints ->
                                                val placeable = measurable.measure(constraints)
                                                layout(placeable.width, (placeable.height * videoReveal).roundToInt()) { placeable.place(0, 0) }
                                            },
                                    ) {
                                        Spacer(
                                            Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(16f / 9f)
                                                .volumeHudAnchor(volumeHud)
                                                .onGloballyPositioned {
                                                    val at = it.positionInRoot()
                                                    videoSlot = Rect(Offset(at.x, at.y + boxedScroll.value), it.size.toSize())
                                                },
                                        )
                                    }
                                    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp + gutter)) {
                                        trackHeader()
                                        Spacer(Modifier.height(6.dp))
                                        LyricStripBlock(
                                            lyricsOn = lyricsOn,
                                            lyricsState = shownLyrics,
                                            flowLines = flowLines,
                                            trackKey = stripKey,
                                            playhead = playhead,
                                            isPlaying = clock.live,
                                            onOpen = { lyricsPanelOpen = true },
                                            highlight = lyricHighlight,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        MeshScrubber(
                                            progress = progressProvider,
                                            onScrub = { scrubFraction = it },
                                            onSeekFraction = seekToFraction,
                                            seekStep = seekStep,
                                            waveform = waveform,
                                        )
                                        TimeRow(positionProvider, effectiveDurationMs)
                                        Spacer(Modifier.height(6.dp))
                                        MeshTransport(
                                            isPlaying = shownPlaying,
                                            loading = spinnerOn,
                                            onPrevious = player::skipPrevious,
                                            onTogglePlay = togglePlay,
                                            onNext = player::skipNext,
                                            playModifier = Modifier.focusRequester(coverFocus),
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        controlsGrid()
                                        Spacer(Modifier.height(28.dp))
                                        extrasContent()
                                        Spacer(Modifier.height(32.dp).navigationBarsPadding())
                                    }
                                }
                            }
                        } else if (wide && videoMode) {
                            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().foldAway(fold)) {
                                val firstScreen = maxHeight
                                Column(
                                    Modifier
                                        .fillMaxSize()
                                        .verticalScroll(fullScroll)
                                        .padding(horizontal = 32.dp),
                                ) {
                                    Column(
                                        Modifier.fillMaxWidth().height(firstScreen).volumeHudAnchor(volumeHud),
                                        verticalArrangement = Arrangement.Bottom,
                                    ) {
                                        trackHeader()
                                        Spacer(Modifier.height(6.dp))
                                        MeshScrubber(
                                            progress = progressProvider,
                                            onScrub = { scrubFraction = it },
                                            onSeekFraction = seekToFraction,
                                            seekStep = seekStep,
                                            waveform = waveform,
                                        )
                                        TimeRow(positionProvider, effectiveDurationMs)
                                        Spacer(Modifier.height(12.dp))
                                    }
                                    MeshTransport(
                                        isPlaying = shownPlaying,
                                        loading = spinnerOn,
                                        onPrevious = player::skipPrevious,
                                        onTogglePlay = togglePlay,
                                        onNext = player::skipNext,
                                        playModifier = Modifier.focusRequester(coverFocus),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    controlsGrid()
                                    LyricStripBlock(
                                        lyricsOn = lyricsOn,
                                        lyricsState = shownLyrics,
                                        flowLines = flowLines,
                                        trackKey = stripKey,
                                        playhead = playhead,
                                        isPlaying = clock.live,
                                        onOpen = { lyricsPanelOpen = true },
                                        highlight = lyricHighlight,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                    Spacer(Modifier.height(24.dp))
                                    extrasContent()
                                    Spacer(Modifier.height(32.dp).navigationBarsPadding())
                                }
                            }
                        } else if (wide) {
                            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                                val stageHeight = maxHeight
                                val coverSide = (stageHeight - 48.dp).coerceIn(200.dp, 520.dp)
                                Column(
                                    Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberPlayerScroll())
                                        .padding(horizontal = wideEdgeMargin()),
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().heightIn(min = stageHeight),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(48.dp),
                                    ) {
                                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                            if (meshStyle) {
                                                MeshSleeve(
                                                    url = rawArt,
                                                    isPlaying = shownPlaying,
                                                    modifier =
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .widthIn(max = minOf(coverSide, MeshSleeveMaxWidth))
                                                            .then(meshSeam.onSleeve)
                                                            .volumeHudAnchor(volumeHud),
                                                    dockEnabled = !lyricsPanelOpen,
                                                    motion = motionCover,
                                                )
                                            } else {
                                                ArtworkWithRing(
                                                    modifier =
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .widthIn(max = coverSide)
                                                            .focusRequester(coverFocus)
                                                            .volumeHudAnchor(volumeHud),
                                                    url = rawArt,
                                                    progress = progressProvider,
                                                    onScrub = { scrubFraction = it },
                                                    isPlaying = shownPlaying,
                                                    enabled = true,
                                                    loading = spinnerOn,
                                                    waveform = waveform,
                                                    onTogglePlay = togglePlay,
                                                    onSeekFraction = seekToFraction,
                                                    seekStep = seekStep,
                                                    dockEnabled = !lyricsPanelOpen,
                                                    onDoubleTapSeek = if (!gesturesOn) null else coverDoubleTap,
                                                    motion = motionCover,
                                                )
                                            }
                                        }
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                                            trackHeader()
                                            Spacer(Modifier.height(10.dp))
                                            if (meshStyle) {
                                                LyricStripBlock(
                                                    lyricsOn = lyricsOn,
                                                    lyricsState = shownLyrics,
                                                    flowLines = flowLines,
                                                    trackKey = stripKey,
                                                    playhead = playhead,
                                                    isPlaying = clock.live,
                                                    onOpen = { lyricsPanelOpen = true },
                                                    highlight = lyricHighlight,
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                MeshScrubber(
                                                    progress = progressProvider,
                                                    onScrub = { scrubFraction = it },
                                                    onSeekFraction = seekToFraction,
                                                    seekStep = seekStep,
                                                    waveform = waveform,
                                                )
                                                TimeRow(positionProvider, effectiveDurationMs)
                                                Spacer(Modifier.height(6.dp))
                                                MeshTransport(
                                                    isPlaying = shownPlaying,
                                                    loading = spinnerOn,
                                                    onPrevious = player::skipPrevious,
                                                    onTogglePlay = togglePlay,
                                                    onNext = player::skipNext,
                                                    playModifier = Modifier.focusRequester(coverFocus),
                                                )
                                            } else {
                                                TimeRow(positionProvider, effectiveDurationMs)
                                                Spacer(Modifier.height(8.dp))
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    DepthIcon(
                                                        TablerIcons.TrackPrev,
                                                        "Previous",
                                                        Modifier.skipTap(-1, player::skipPrevious).padding(SideButtonPadding),
                                                        size = SideButtonSize,
                                                    )
                                                    Spacer(Modifier.width(32.dp))
                                                    DepthIcon(
                                                        TablerIcons.TrackNext,
                                                        "Next",
                                                        Modifier.skipTap(1, player::skipNext).padding(SideButtonPadding),
                                                        size = SideButtonSize,
                                                    )
                                                }
                                                LyricStripBlock(
                                                    lyricsOn = lyricsOn,
                                                    lyricsState = shownLyrics,
                                                    flowLines = flowLines,
                                                    trackKey = stripKey,
                                                    playhead = playhead,
                                                    isPlaying = clock.live,
                                                    onOpen = { lyricsPanelOpen = true },
                                                    highlight = lyricHighlight,
                                                    modifier = Modifier.padding(top = 4.dp),
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            controlsGrid()
                                        }
                                    }
                                    Spacer(Modifier.height(24.dp))
                                    extrasContent()
                                    Spacer(Modifier.height(32.dp).navigationBarsPadding())
                                }
                            }
                        } else {
                            val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().foldAway(fold)) {
                                val viewport = maxHeight
                                Column(
                                    Modifier
                                        .fillMaxSize()
                                        .verticalScroll(fullScroll)
                                        .padding(horizontal = 24.dp + gutter),
                                ) {
                                    Column(
                                        Modifier.fillMaxWidth().heightIn(min = viewport * videoReveal),
                                        verticalArrangement = Arrangement.Bottom,
                                    ) {
                                        val firstScreen =
                                            if (videoMode) {
                                                Modifier.padding(bottom = (navInset + 12.dp) * videoReveal)
                                            } else {
                                                Modifier.heightIn(min = viewport).padding(bottom = navInset + 12.dp)
                                            }
                                        Column(firstScreen.shrunk(1f - (1f - VideoUiScale) * videoReveal)) {
                                            playerContent(Dp.Infinity)
                                        }
                                    }
                                    Spacer(Modifier.height(28.dp))
                                    extrasContent()
                                    Spacer(Modifier.height(32.dp).navigationBarsPadding())
                                }
                            }
                        }
                    }
                }

                if (watching && !videoExpanded) {
                    WatchTheme(watchPalette) {
                        FocusLive(!lyricsPanelOpen) {
                            track?.let { t ->
                                val liked = t.isrc in favoriteIsrcs
                                WatchPage(
                                    track = t,
                                    info = artistInfo,
                                    artistLoading = artistLoading,
                                    active = active,
                                    wide = wide,
                                    gutter = gutter,
                                    scroll = watchScroll,
                                    actions =
                                        listOfNotNull(
                                            WatchAction(
                                                if (liked) TablerIcons.HeartFilled else TablerIcons.Heart,
                                                if (liked) "Liked" else "Like",
                                                if (liked) FavoriteColor else null,
                                            ) { onToggleFavorite(t) },
                                            WatchAction(TablerIcons.ListPlus, "Save") { showAddToPlaylist = true },
                                            WatchAction(TablerIcons.Share, "Share") { showShare = true },
                                            WatchAction(TablerIcons.Playlist, "Queue") { showQueue = true },
                                            if (lyricsOn) WatchAction(TablerIcons.Microphone, "Lyrics") { lyricsPanelOpen = true } else null,
                                            onDownload?.let { save -> WatchAction(TablerIcons.Download, downloadStatusOf(t) ?: "Download") { save(t) } },
                                            WatchAction(TablerIcons.Shuffle, "Shuffle", if (shuffleOn) accent.on(watchPalette) else null) {
                                                player.setShuffle(!shuffleOn)
                                            },
                                            WatchAction(
                                                if (repeatMode == PlaybackRepeatMode.ONE) TablerIcons.RepeatOne else TablerIcons.Repeat,
                                                when (repeatMode) {
                                                    PlaybackRepeatMode.OFF -> "Repeat"
                                                    PlaybackRepeatMode.ALL -> "Repeat all"
                                                    PlaybackRepeatMode.ONE -> "Repeat one"
                                                },
                                                if (repeatMode != PlaybackRepeatMode.OFF) accent.on(watchPalette) else null,
                                            ) {
                                                player.setRepeatMode(
                                                    when (repeatMode) {
                                                        PlaybackRepeatMode.OFF -> PlaybackRepeatMode.ALL
                                                        PlaybackRepeatMode.ALL -> PlaybackRepeatMode.ONE
                                                        PlaybackRepeatMode.ONE -> PlaybackRepeatMode.OFF
                                                    },
                                                )
                                            },
                                            WatchAction(
                                                TablerIcons.MagicWand,
                                                "Mod",
                                                if (modState.preset != ModPreset.ORIGINAL) accent.on(watchPalette) else null,
                                            ) { showMod = true },
                                        ),
                                    toggle = { VideoAudioToggle(videoOn = videoOn, onToggle = toggleVideo) },
                                    lyric = {
                                        LyricStripBlock(
                                            lyricsOn = lyricsOn,
                                            lyricsState = shownLyrics,
                                            flowLines = flowLines,
                                            trackKey = stripKey,
                                            playhead = playhead,
                                            isPlaying = clock.live,
                                            onOpen = { lyricsPanelOpen = true },
                                            highlight = lyricHighlight.on(watchPalette),
                                        )
                                    },
                                    songs = {
                                        if (suggestionsFor != null) {
                                            PlayerSuggestions(
                                                track = t,
                                                active = active,
                                                load = suggestionsFor,
                                                onPlay = onPlaySuggestion,
                                                onAddToQueue = { player.addToQueue(it) },
                                                title = if (videosFor != null) "Songs you might like" else "Up next for you",
                                            )
                                        }
                                    },
                                    follow = onToggleFollow?.let { WatchFollow(followedArtists, followKeyOf, it) },
                                    comments = commentsProvider,
                                    commentsOpen = watchComments,
                                    onCommentsOpen = { watchComments = it },
                                    videosFor = videosFor,
                                    onPlay = onPlaySuggestion,
                                    onQueue = { player.addToQueue(it) },
                                    onArtist = goToArtist,
                                    onSlot = {
                                        watchSlot = it
                                        volumeHud.anchor = it
                                    },
                                )
                            }
                        }
                    }
                }

                if (boxedVideo || watching) {
                    BoxedVideoPlayer(
                        stream = heroStream,
                        player = player,
                        active = active && !lyricsPanelOpen,
                        speed = modState.settings.speed,
                        onFailed = videoSource.refresh,
                        onRendered = { videoShown = true },
                        expanded = videoExpanded,
                        slot = { if (watching) watchSlot else videoSlot?.translate(0f, -boxedScroll.value.toFloat()) },
                        viewportTop = { if (watching) 0f else boxedViewportTop },
                        reveal = { if (swap.lent) 0f else 1f },
                        frame = swap.frame,
                        stillUrl = rawArt,
                        playing = videoShown && heroStream != null,
                        boxCorner = if (watching) 0.dp else BoxCorner,
                    ) {
                        if (watching && !videoExpanded) {
                            WatchControls(
                                ready = videoShown && heroStream != null,
                                isPlaying = shownPlaying,
                                loading = spinnerOn || videoLoading,
                                progress = progressProvider,
                                positionMs = positionProvider,
                                durationMs = effectiveDurationMs,
                                onScrub = { scrubFraction = it },
                                onSeekFraction = seekToFraction,
                                onTogglePlay = togglePlay,
                                onPrevious = player::skipPrevious,
                                onNext = player::skipNext,
                                onExpand = { videoExpanded = true },
                                onClose = leave,
                                onMore = { showMore = true },
                                gesturesOn = gesturesOn,
                                hud = videoHud,
                                seek = doubleTapSeek,
                                onSeekBy = coverDoubleTap,
                                playModifier = Modifier.focusRequester(coverFocus),
                            )
                            return@BoxedVideoPlayer
                        }
                        BoxedVideoControls(
                            expanded = videoExpanded,
                            isPlaying = shownPlaying,
                            loading = spinnerOn,
                            title = track?.title.orEmpty(),
                            artist = track?.artist.orEmpty(),
                            progress = progressProvider,
                            positionMs = positionProvider,
                            durationMs = effectiveDurationMs,
                            onScrub = { scrubFraction = it },
                            onSeekFraction = seekToFraction,
                            onTogglePlay = togglePlay,
                            onToggleExpand = { videoExpanded = !videoExpanded },
                            gesturesOn = gesturesOn,
                            hud = videoHud,
                            seek = doubleTapSeek,
                            onSeekBy = coverDoubleTap,
                            lyric = {
                                CompositionLocalProvider(LocalLyricsOnVideo provides true) {
                                    LyricStripBlock(
                                        lyricsOn = lyricsOn,
                                        lyricsState = shownLyrics,
                                        flowLines = flowLines,
                                        trackKey = stripKey,
                                        playhead = playhead,
                                        isPlaying = clock.live,
                                        onOpen = {},
                                        highlight = lyricHighlight,
                                    )
                                }
                            },
                        )
                    }
                }

                if (immersive) {
                    ImmersiveVideoGestures(
                        rotated = !wide,
                        gesturesOn = gesturesOn,
                        hud = videoHud,
                        seek = doubleTapSeek,
                        onSeekBy = coverDoubleTap,
                        onTap = { immersive = false },
                    ) {
                        FoldedVideoCaption(title = track?.title.orEmpty(), artist = track?.artist.orEmpty()) {
                            LyricStripBlock(
                                lyricsOn = lyricsOn,
                                lyricsState = shownLyrics,
                                flowLines = flowLines,
                                trackKey = stripKey,
                                playhead = playhead,
                                isPlaying = clock.live,
                                onOpen = { immersive = false },
                                highlight = lyricHighlight,
                            )
                        }
                    }
                }

                VolumeHudOverlay(volumeHud, preview = tutorialVolume)
                if (!immersive && !videoExpanded && !watching) DoubleTapSeekOverlay(volumeHud, doubleTapSeek)
                if (showGestureTutorial && !lyricsPanelOpen) {
                    GestureTutorial(
                        hud = volumeHud,
                        remote = isTv,
                        onPreviewVolume = { tutorialVolume = it },
                        onDone = {
                            showGestureTutorial = false
                            tutorialVolume = null
                            if (isTv) runCatching { coverFocus.requestFocus() }
                        },
                    )
                }

                AnimatedVisibility(
                    visible = lyricsPanelOpen && track != null,
                    enter = GamutMotion.panelEnter,
                    exit = GamutMotion.panelExit,
                ) {
                    FullLyricsPanel(
                        title = track?.title.orEmpty(),
                        artist = track?.artist.orEmpty(),
                        lyricsState = shownLyrics,
                        flowLines = flowLines,
                        trackKey = stripKey,
                        playhead = playhead,
                        tint = tint,
                        isPlaying = clock.live,
                        isLoading = spinnerOn,
                        progress = progressProvider,
                        labelPositionMs = positionProvider,
                        durationMs = effectiveDurationMs,
                        onScrub = { scrubFraction = it },
                        onSeekFraction = seekToFraction,
                        onSeekToMs = seekToMs,
                        onClose = { lyricsPanelOpen = false },
                        onMore = { showMore = true },
                        onTogglePlay = togglePlay,
                        onPrevious = player::skipPrevious,
                        onNext = player::skipNext,
                        onRetry = { lyricsRetry++ },
                        waveform = waveform,
                    )
                }
            }
            }
            SwapPicture(swap, rawArt, active)
        }
    }

    if (LyricsTranslation.pickerOpen) TranslationLanguageSheet()

    LyricsShare.request?.let { request ->
        val shared = remember(request) { track }
        shared?.let { t ->
            LyricsShareSheet(
                trackId = t.youtubeVideoId ?: t.isrc,
                title = t.title,
                artist = t.artist,
                artUrl = t.albumArtUrl,
                lines = request.lines,
                initialIndex = request.index,
                onDismiss = LyricsShare::close,
            )
        }
    }

    if (showMore) {
        PlayerOptionsSheet(
            translation =
                when {
                    !lyricsOn -> "Turn on Lyrics first"
                    shownLyrics is LyricsState.Loading -> "Looking for lyrics\u2026"
                    shownLyrics !is LyricsState.Loaded -> "No lyrics for this song"
                    LyricsTranslation.enabled -> LyricsTranslation.languageName()
                    else -> "Off"
                },
            onTranslate =
                if (lyricsOn && shownLyrics is LyricsState.Loaded) {
                    {
                        showMore = false
                        LyricsTranslation.pickerOpen = true
                    }
                } else {
                    null
                },
            isFavorite = track?.isrc?.let { it in favoriteIsrcs } == true,
            lyricsOn = lyricsOn,
            eqActive = eqState.enabled,
            sleepActive = sleepEndsAt != null,
            onShare = {
                showMore = false
                showShare = true
            },
            onToggleLyrics = {
                lyricsOn = !lyricsOn
                prefs.edit().putBoolean(PrefLyricsOn, lyricsOn).apply()
                if (!lyricsOn) lyricsPanelOpen = false
            },
            videoSupported = videoProvider != null,
            videoOn = videoOn,
            onToggleVideo = toggleVideo,
            onToggleFavorite = { track?.let(onToggleFavorite) },
            onDownload =
                if (onDownload != null && track != null) {
                    {
                        showMore = false
                        track?.let(onDownload)
                    }
                } else {
                    null
                },
            downloadStatus = track?.let(downloadStatusOf),
            accent = accent,
            onCast =
                if (castState !is CastState.Unavailable) {
                    {
                        showMore = false
                        showCast = true
                    }
                } else {
                    null
                },
            castStatus =
                when (val s = castState) {
                    is CastState.Connected -> s.deviceName
                    is CastState.Connecting -> "Connecting\u2026"
                    else -> null
                },
            onUpgradeQuality =
                track?.takeIf { castState !is CastState.Connected }?.let {
                    {
                        if (pipelineDetails.upgradeSearch != AudioPipelineInfo.UPGRADE_SEARCHING) player.upgradeQuality()
                    }
                },
            upgradeStatus =
                when {
                    pipelineDetails.upgradeSearch == AudioPipelineInfo.UPGRADE_SEARCHING -> "Searching\u2026"
                    pipelineDetails.upgradeSearch == AudioPipelineInfo.UPGRADE_NONE -> "Nothing better found"
                    pipelineDetails.upgradedFrom.isNotEmpty() -> "Upgraded"
                    else -> null
                },
            removableFrom = playlists.filter { it.id in exactPlaylistIds },
            onRemoveFrom = { picked ->
                showMore = false
                track?.let {
                    onRemoveExactFromPlaylist(it, picked.id)
                    playlistChanges[it.isrc] = (playlistChanges[it.isrc] ?: emptyMap()) + (picked.id to false)
                }
            },
            onAddToPlaylist = {
                showMore = false
                showAddToPlaylist = true
            },
            onGoToArtist = {
                showMore = false
                goToArtist()
            },
            onGoToAlbum =
                onGoToAlbum
                    ?.takeIf { track?.let { t -> !t.album.isNullOrBlank() || t.isrc.startsWith("apple:") } == true }
                    ?.let { go ->
                        {
                            showMore = false
                            track?.let(go)
                            Unit
                        }
                    },
            onEqualizer = {
                showMore = false
                showEq = true
            },
            onSleepTimer = {
                showMore = false
                showSleep = true
            },
            onStats = {
                showMore = false
                showStats = true
            },
            onComments =
                commentsProvider?.let {
                    {
                        showMore = false
                        if (watching) watchComments = true else showComments = true
                    }
                },
            onDismiss = { showMore = false },
        )
    }
    artistTap.Sheet()
    if (showShare) {
        track?.let { t ->
            ShareSheet(trackId = t.youtubeVideoId ?: t.isrc, title = t.title, artist = t.artist, artUrl = t.albumArtUrl, onDismiss = { showShare = false })
        }
    }
    if (showAddToPlaylist) {
        AddToPlaylistSheet(
            playlists = playlists,
            alreadyIn =
                run {
                    val delta = track?.isrc?.let { playlistChanges[it] }.orEmpty()
                    playlistIdsWithTrack.filter { delta[it] != false }.toSet() + delta.filterValues { it }.keys
                },
            onPick = { picked ->
                track?.let {
                    onAddToPlaylist(it, picked.id)
                    playlistChanges[it.isrc] = (playlistChanges[it.isrc] ?: emptyMap()) + (picked.id to true)
                }
            },
            onRemove = { picked ->
                track?.let {
                    onRemoveFromPlaylist(it, picked.id)
                    playlistChanges[it.isrc] = (playlistChanges[it.isrc] ?: emptyMap()) + (picked.id to false)
                }
            },
            onDismiss = { showAddToPlaylist = false },
            onCreate = { name ->
                track?.let { onCreatePlaylistAndAdd(it, name) }
                showAddToPlaylist = false
            },
        )
    }
    if (showCast) CastSheet(accent, onDismiss = { showCast = false })
    if (showEq) EqualizerSheet(eq, accent, onDismiss = { showEq = false })
    if (showStats) StatsForNerdsSheet(accent, onDismiss = { showStats = false })
    if (showComments && commentsProvider != null) {
        track?.let { CommentsSheet(it, commentsProvider, onDismiss = { showComments = false }) }
    }
    if (showMod) ModSheet(accent, onDismiss = { showMod = false })
    if (showSleep) {
        SleepTimerSheet(
            onPick = { minutes ->
                SleepTimer.start(minutes) { player.pause() }
                showSleep = false
            },
            onTurnOff = {
                SleepTimer.cancel()
                showSleep = false
            },
            onDismiss = { showSleep = false },
        )
    }
    if (showQueue) {
        QueueSheet(
            queue = queueState,
            accent = accent,
            onDismiss = { showQueue = false },
            onPlay = player::skipTo,
            onRemove = player::removeFromQueue,
            onMove = player::moveInQueue,
        )
    }
}

@Composable
internal fun PlayerTopBar(
    onBack: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    favorite: Boolean? = null,
    onToggleFavorite: () -> Unit = {},
) {
    Box(modifier.height(54.dp)) {
        PlayerPill(onDismiss = onBack, modifier = Modifier.fillMaxWidth(), height = 54.dp)
        Row(Modifier.align(Alignment.TopEnd), verticalAlignment = Alignment.CenterVertically) {
            if (favorite != null) {
                DepthIcon(
                    if (favorite) TablerIcons.HeartFilled else TablerIcons.Heart,
                    if (favorite) "Remove from favorites" else "Add to favorites",
                    Modifier.bounceTap(onClick = onToggleFavorite).padding(8.dp),
                    tint = if (favorite) FavoriteColor else Color.White,
                )
            }
            DepthIcon(
                TablerIcons.MoreVertical,
                "More",
                Modifier.tapTarget(onClick = onMore).padding(8.dp),
            )
        }
    }
}

@Composable
internal fun TrackHeader(
    title: String,
    artist: String,
    albumTitle: String?,
    onArtist: (String) -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onMore: (() -> Unit)? = null,
    explicit: Boolean? = null,
    titleStyle: TextStyle = MaterialTheme.typography.headlineLarge.copy(letterSpacing = (-0.3).sp),
    showFavorite: Boolean = true,
    videoSupported: Boolean = false,
    videoOn: Boolean = false,
    onToggleVideo: () -> Unit = {},
    toggleBelow: Boolean = false,
) {
    val favoriteButton: @Composable () -> Unit = {
        DepthIcon(
            if (isFavorite) TablerIcons.HeartFilled else TablerIcons.Heart,
            if (isFavorite) "Remove from favorites" else "Add to favorites",
            Modifier.bounceTap(onClick = onToggleFavorite).padding(4.dp),
            tint = if (isFavorite) FavoriteColor else Color.White,
            size = 26.dp,
        )
    }
    val moreButton: @Composable () -> Unit = {
        if (onMore != null) {
            DepthIcon(TablerIcons.MoreVertical, "More", Modifier.bounceTap(onClick = onMore).padding(4.dp), size = 26.dp)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExplicitMark(explicit, Color.White.copy(alpha = 0.65f), size = 18.dp)
                BouncingText(
                    text = title,
                    style = titleStyle,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(2.dp))
            ArtistLine(artist, albumTitle, onArtist, stackSize = 22.dp) { m ->
                Box(m) {
                    BouncingText(
                        text = artist,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
            }
            QualityTagRow(Modifier.padding(top = 6.dp))
        }
        if (toggleBelow && videoSupported) {
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showFavorite) favoriteButton()
                    moreButton()
                }
                VideoAudioToggle(videoOn = videoOn, onToggle = onToggleVideo, modifier = Modifier.offset(x = 4.dp))
            }
        } else {
            if (videoSupported) {
                VideoAudioToggle(videoOn = videoOn, onToggle = onToggleVideo)
            }
            if (showFavorite) favoriteButton()
            moreButton()
        }
    }
}

@Composable
private fun ControlsGrid(
    shuffleOn: Boolean,
    repeatMode: PlaybackRepeatMode,
    accent: Color,
    modActive: Boolean,
    onShuffle: () -> Unit,
    onQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRepeat: () -> Unit,
    onShare: () -> Unit,
    onMod: () -> Unit,
) {
    val idle = Color.White.copy(alpha = 0.8f)
    val iconSize = ControlIconSize
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        GridCell {
            DepthIcon(
                TablerIcons.Shuffle,
                if (shuffleOn) "Shuffle on" else "Shuffle off",
                Modifier.bounceTap(onClick = onShuffle).padding(8.dp),
                tint = if (shuffleOn) accent else idle,
                size = iconSize,
            )
        }
        GridCell {
            DepthIcon(
                if (repeatMode == PlaybackRepeatMode.ONE) TablerIcons.RepeatOne else TablerIcons.Repeat,
                when (repeatMode) {
                    PlaybackRepeatMode.OFF -> "Repeat off"
                    PlaybackRepeatMode.ALL -> "Repeat all"
                    PlaybackRepeatMode.ONE -> "Repeat one"
                },
                Modifier.bounceTap(onClick = onRepeat).padding(8.dp),
                tint = if (repeatMode != PlaybackRepeatMode.OFF) accent else idle,
                size = iconSize,
            )
        }
        GridCell {
            DepthIcon(
                TablerIcons.MagicWand,
                if (modActive) "Mod on" else "Mod",
                Modifier.bounceTap(onClick = onMod).padding(8.dp),
                tint = if (modActive) accent else idle,
                size = iconSize,
            )
        }
        Box(Modifier.width(1.dp).height(14.dp).background(Color.White.copy(alpha = 0.18f)))
        GridCell {
            DepthIcon(
                TablerIcons.ListPlus,
                "Add to playlist",
                Modifier.bounceTap(onClick = onAddToPlaylist).padding(8.dp),
                tint = idle,
                size = iconSize,
            )
        }
        GridCell {
            DepthIcon(
                TablerIcons.Playlist,
                "Queue",
                Modifier.bounceTap(onClick = onQueue).padding(8.dp),
                tint = idle,
                size = iconSize,
            )
        }
        GridCell {
            DepthIcon(
                TablerIcons.Share,
                "Share",
                Modifier.bounceTap(onClick = onShare).padding(8.dp),
                tint = idle,
                size = iconSize,
            )
        }
    }
}

@Composable
private fun RowScope.GridCell(content: @Composable () -> Unit) {
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { content() }
}

internal const val LyricsSyncOffsetMs = 250L

private val ArtworkExtraWidth = 14.dp

internal val ControlIconSize = 18.dp

private val SideButtonSize = 24.dp
private val SideButtonPadding = 4.dp

private const val RESYNC_THRESHOLD_MS = 400L

private const val OUTSIDE_SEEK_MS = 1_500L

@Stable
internal class PlayerClock {
    private var basePosition = 0L
    private var baseTimestamp = SystemClock.elapsedRealtime()
    private var speed = 1f

    val rate: Float get() = speed

    var anchoredKey by mutableStateOf<String?>(null)
        private set

    var live by mutableStateOf(false)
        private set

    var positionMs by mutableFloatStateOf(0f)
        private set

    var readingMs by mutableLongStateOf(0L)
        private set
    var readingAtNanos by mutableLongStateOf(0L)
        private set
    var seeks by mutableIntStateOf(0)
        private set

    private fun reading(ms: Long) {
        readingMs = ms
        readingAtNanos = System.nanoTime()
    }

    fun seeked(positionMs: Long) {
        seeks++
        reading(positionMs)
        anchor(positionMs)
    }

    suspend fun sample(player: MusicPlayer) {
        while (true) {
            player.currentPositionMs().takeIf { it >= 0L }?.let { reading(it) }
            delay(250)
        }
    }

    fun anchor(positionMs: Long) {
        basePosition = positionMs
        baseTimestamp = SystemClock.elapsedRealtime()
        this.positionMs = positionMs.toFloat()
    }

    fun setSpeed(value: Float) {
        if (value == speed) return
        anchor(positionMs.toLong())
        speed = value
    }

    suspend fun follow(player: MusicPlayer) {
        var lastTrackKey: String? = null
        var wasLive = false
        combine(player.playbackState, player.awaitingAudio) { s, awaiting -> s to awaiting }.collect { (s, awaiting) ->
            val reported: Long
            val track: Track
            when (s) {
                is PlaybackState.Playing -> {
                    reported = player.currentPositionMs().takeIf { it >= 0L } ?: s.positionMs
                    track = s.track
                }

                is PlaybackState.Paused -> {
                    reported = player.currentPositionMs().takeIf { it >= 0L } ?: s.positionMs
                    track = s.track
                }

                else -> {
                    live = false
                    wasLive = false
                    lastTrackKey = null
                    anchoredKey = null
                    anchor(0L)
                    return@collect
                }
            }
            val key = track.isrc.orEmpty() + "|" + track.title
            val nowLive = s is PlaybackState.Playing && !awaiting
            if (key != lastTrackKey) anchoredKey = null
            val now = SystemClock.elapsedRealtime()
            val estimate = if (wasLive) basePosition + ((now - baseTimestamp) * speed).toLong() else basePosition
            if (nowLive && wasLive && key == lastTrackKey && abs(reported - estimate) > OUTSIDE_SEEK_MS) seeks++
            reading(reported)
            if (!nowLive || key != lastTrackKey || nowLive != wasLive || abs(reported - estimate) > RESYNC_THRESHOLD_MS) {
                anchoredKey = key
                anchor(reported)
            }
            anchoredKey = key
            lastTrackKey = key
            wasLive = nowLive
            live = nowLive
        }
    }

    suspend fun tick(durationMs: Long) {
        while (true) {
            withFrameNanos {}
            val elapsed = (SystemClock.elapsedRealtime() - baseTimestamp) * speed
            positionMs = (basePosition + elapsed).toFloat().coerceAtMost(durationMs.toFloat())
        }
    }
}

private val BackgroundBlur = 24.dp

@Composable
internal fun PlayerBackdrop(
    artUrl: String,
    animateChanges: Boolean = true,
) {
    Box(Modifier.fillMaxSize().acrylicSource()) {
        Box(Modifier.fillMaxSize().clipToBounds()) {
            AsyncImage(
                model = rememberFadeRequest(artUrl, durationMs = if (animateChanges) 600 else 0),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.3f
                            scaleY = 1.3f
                        }.then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(BackgroundBlur) else Modifier),
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        CoverPalette.Neutral.base.copy(alpha = 0.50f),
                        CoverPalette.Neutral.base.copy(alpha = 0.78f),
                    ),
                ),
            ),
        )
        Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.05f)))
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.13f), Color.White.copy(alpha = 0.02f), Color.White.copy(alpha = 0.06f)),
                    start = Offset(0f, 0f),
                    end = Offset(1000f, 1700f),
                ),
            ),
        )
    }
}

@Composable
private fun rememberFadeRequest(
    url: String?,
    durationMs: Int = 600,
): ImageRequest {
    val context = LocalContext.current
    val firstUrl = remember { url }
    return remember(url, durationMs == 0) {
        ImageRequest
            .Builder(context)
            .data(url)
            .memoryCachePolicy(coil.request.CachePolicy.ENABLED)
            .crossfade(if (url == firstUrl || durationMs == 0) 0 else durationMs)
            .build()
    }
}

private const val ImmersiveAfterMs = 3_500L

private fun Modifier.foldAway(
    fold: State<Float>,
    up: Boolean = false,
): Modifier =
    graphicsLayer {
        val f = fold.value
        val direction = if (up) -1f else 1f
        transformOrigin = TransformOrigin(0.5f, if (up) 0f else 1f)
        translationY = direction * f * size.height * 0.35f
        rotationX = direction * f * 35f
        alpha = 1f - f
    }

private fun Modifier.videoFoldTaps(
    onTouching: (Boolean) -> Unit,
    onTap: () -> Unit,
): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            onTouching(true)
            var tap = !down.isConsumed
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val moved = event.changes.any { (it.position - down.position).getDistance() > viewConfiguration.touchSlop }
                    if (event.changes.size > 1 || moved || event.changes.any { it.isConsumed }) tap = false
                } while (event.changes.any { it.pressed })
                if (tap) onTap()
            } finally {
                onTouching(false)
            }
        }
    }

private fun effectiveDuration(
    catalogMs: Long,
    streamMs: Long,
): Long {
    val plausible = streamMs > 0L && (catalogMs <= 0L || streamMs in (catalogMs / 2)..(catalogMs * 2))
    return if (plausible) streamMs else catalogMs
}

@Composable
fun LyricsPrefetch(player: MusicPlayer) {
    val context = LocalContext.current.applicationContext
    LaunchedEffect(player) {
        val prefs = context.getSharedPreferences(PrefsName, Context.MODE_PRIVATE)
        combine(player.playbackState, player.streamDurationMs) { state, streamMs ->
            val track = (state as? PlaybackState.Playing)?.track ?: (state as? PlaybackState.Paused)?.track
            track?.let { it to effectiveDuration(it.durationMs, streamMs) }
        }.distinctUntilChanged()
            .collectLatest { playing ->
                val (track, durationMs) = playing ?: return@collectLatest
                if (!prefs.getBoolean(PrefLyricsOn, true) || SoundCheck.isSample(track)) return@collectLatest
                delay(PrefetchSettleMs)
                LyricsRepository.fetchLyrics(track, durationMs)
            }
    }
}

private const val PrefetchSettleMs = 1_000L
