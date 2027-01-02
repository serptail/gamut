package com.gamut.feature.playerui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import com.gamut.core.designsystem.ArtImage
import com.gamut.core.designsystem.CoverPalette
import com.gamut.core.designsystem.CoverTheme
import com.gamut.core.designsystem.GamutMotion
import com.gamut.core.designsystem.LocalCoverPalette
import com.gamut.core.designsystem.MotionMath
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.appNeutralPalette
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.splitArtists
import com.gamut.core.designsystem.thumbnailBorder
import com.gamut.core.model.Track
import com.gamut.core.model.VideoStill
import com.gamut.core.player.CommentsProvider
import com.gamut.feature.playerui.components.PlayerSpinner
import com.gamut.feature.playerui.components.formatTime
import com.gamut.feature.playerui.components.tapTarget
import kotlinx.coroutines.launch

private val PageSide = 16.dp
private val CardShape = RoundedCornerShape(18.dp)
private val PanelShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
private val CardFill: Color
    @Composable get() = playerInk(0.07f)
private val Faint: Color
    @Composable get() = playerInk(0.62f)

internal class WatchAction(
    val icon: ImageVector,
    val label: String,
    val tint: Color? = null,
    val onClick: () -> Unit,
)

internal class WatchFollow(
    val keys: Set<String>,
    val keyOf: suspend (artist: String) -> String?,
    val toggle: (key: String, name: String, imageUrl: String?) -> Unit,
)

internal fun shortCount(n: Long): String {
    fun cut(
        unit: Long,
        mark: String,
    ): String {
        val tenths = n * 10 / unit
        return if (tenths >= 100 || tenths % 10 == 0L) "${tenths / 10}$mark" else "${tenths / 10}.${tenths % 10}$mark"
    }
    return when {
        n >= 1_000_000_000 -> cut(1_000_000_000, "B")
        n >= 1_000_000 -> cut(1_000_000, "M")
        n >= 1_000 -> cut(1_000, "K")
        else -> n.toString()
    }
}

@Composable
internal fun WatchPage(
    track: Track,
    info: ArtistInfo?,
    artistLoading: Boolean,
    active: Boolean,
    wide: Boolean,
    gutter: Dp,
    scroll: ScrollState,
    actions: List<WatchAction>,
    toggle: @Composable () -> Unit,
    lyric: @Composable () -> Unit,
    songs: @Composable () -> Unit,
    follow: WatchFollow?,
    comments: CommentsProvider?,
    commentsOpen: Boolean,
    onCommentsOpen: (Boolean) -> Unit,
    videosFor: (suspend (Track) -> List<Track>)?,
    onPlay: (Track, List<Track>) -> Unit,
    onQueue: (Track) -> Unit,
    onArtist: () -> Unit,
    onSlot: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = active && commentsOpen) { onCommentsOpen(false) }
    LaunchedEffect(track.isrc) { scroll.animateScrollTo(0) }

    val widest = if (wide) LocalConfiguration.current.screenHeightDp.dp * (WIDE_HEIGHT * VideoStill.ASPECT) else Dp.Infinity
    val slot: @Composable () -> Unit = {
        Box(
            Modifier
                .widthIn(max = widest)
                .fillMaxWidth()
                .aspectRatio(VideoStill.ASPECT)
                .background(Color.Black)
                .onGloballyPositioned { onSlot(Rect(it.positionInRoot(), it.size.toSize())) },
        )
    }
    val about: @Composable () -> Unit = {
        WatchHeading(track, info, toggle)
        Spacer(Modifier.height(14.dp))
        WatchArtist(track, info, artistLoading, follow, onArtist)
        Spacer(Modifier.height(14.dp))
        WatchActions(actions)
        Spacer(Modifier.height(10.dp))
        Box(Modifier.padding(horizontal = PageSide)) { lyric() }
        if (comments != null) {
            Spacer(Modifier.height(10.dp))
            WatchComments(track, comments) { onCommentsOpen(true) }
        }
    }
    val next: @Composable () -> Unit = {
        if (videosFor != null) WatchNext(track, active, videosFor, onPlay, onQueue)
        Box(Modifier.padding(horizontal = PageSide)) { songs() }
    }
    val end: @Composable () -> Unit = { Spacer(Modifier.height(32.dp).navigationBarsPadding()) }

    val panel: @Composable () -> Unit = {
        AnimatedVisibility(visible = commentsOpen && comments != null, enter = GamutMotion.panelEnter, exit = GamutMotion.panelExit) {
            if (comments != null) CommentsPanel(track, comments) { onCommentsOpen(false) }
        }
    }

    val page = modifier.fillMaxSize().background(LocalCoverPalette.current.base)
    if (wide) {
        Row(
            page
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(start = PageSide, end = PageSide, top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(WIDE_PICTURE)) {
                slot()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(top = 16.dp)) {
                        about()
                        end()
                    }
                    panel()
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                next()
                end()
            }
        }
    } else {
        Column(page) {
            slot()
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = gutter).padding(top = 16.dp)) {
                    about()
                    Spacer(Modifier.height(28.dp))
                    next()
                    end()
                }
                panel()
            }
        }
    }
    BottomFade()
}

@Composable
private fun BottomFade() {
    val base = LocalCoverPalette.current.base
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(0f to base.copy(alpha = 0f), 0.55f to base.copy(alpha = 0.92f), 1f to base))
                .padding(top = 22.dp)
                .navigationBarsPadding(),
        )
    }
}

@Composable
internal fun rememberWatchPalette(): CoverPalette {
    val light = LocalCoverPalette.current.isLight
    val plain = appNeutralPalette()
    return when {
        plain.isLight == light -> plain
        light -> CoverPalette.NeutralLight
        else -> CoverPalette.Neutral
    }
}

@Composable
internal fun WatchTheme(
    palette: CoverPalette,
    content: @Composable () -> Unit,
) {
    CoverTheme(palette) { CompositionLocalProvider(LocalPlayerInk provides palette.onBase, content = content) }
}

internal fun Color.on(palette: CoverPalette): Color = if (palette.isLight) lerp(this, Color.Black, 0.5f) else this

private const val WIDE_PICTURE = 1.7f
private const val WIDE_HEIGHT = 0.6f

@Composable
private fun WatchHeading(
    track: Track,
    info: ArtistInfo?,
    toggle: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(start = PageSide, end = 10.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                track.title,
                color = playerInk(),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val from = listOfNotNull((info?.album ?: track.album)?.takeIf { it.isNotBlank() }, info?.year).joinToString(" \u00B7 ")
            if (from.isNotEmpty()) {
                Text(
                    from,
                    color = Faint,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            QualityTagRow(Modifier.padding(top = 8.dp))
        }
        toggle()
    }
}

@Composable
private fun WatchArtist(
    track: Track,
    info: ArtistInfo?,
    loading: Boolean,
    follow: WatchFollow?,
    onArtist: () -> Unit,
) {
    var open by remember(track.isrc) { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, GamutMotion.snap, label = "watch-credits")
    val name = remember(track.artist) { splitArtists(track.artist).firstOrNull() ?: track.artist }
    val photo = info?.imageUrl
    Column(Modifier.fillMaxWidth().padding(horizontal = PageSide).clip(CardShape).background(CardFill)) {
        Row(
            Modifier
                .fillMaxWidth()
                .bounceClickable(
                    onClickLabel = if (open) "Hide credits" else "Show credits",
                    scaleDown = 0.985f,
                    focusShape = CardShape,
                ) { open = !open }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(playerInk(0.1f))
                    .thumbnailBorder(CircleShape)
                    .tapTarget(onArtist),
                contentAlignment = Alignment.Center,
            ) {
                if (photo != null) {
                    AsyncImage(photo, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Icon(TablerIcons.User, null, tint = playerInk(0.55f), modifier = Modifier.size(22.dp))
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    track.artist,
                    color = playerInk(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val fans = info?.fans?.takeIf { it > 0 }
                    Text(
                        if (fans != null) "${shortCount(fans)} fans" else "Credits",
                        color = Faint,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                    )
                    Icon(
                        TablerIcons.ChevronDown,
                        null,
                        tint = Faint,
                        modifier = Modifier.padding(start = 3.dp).size(15.dp).graphicsLayer { rotationZ = turn },
                    )
                }
            }
            if (follow != null) FollowPill(name, photo, follow)
        }
        AnimatedVisibility(visible = open, enter = GamutMotion.expandIn, exit = GamutMotion.collapseOut) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp)) {
                when {
                    info?.credits.orEmpty().isNotEmpty() -> CreditsList(info)
                    loading -> PlayerSpinner(Modifier.size(20.dp), Faint)
                    else -> Text("No credits listed for this song", color = Faint, style = MaterialTheme.typography.bodyMedium)
                }
                Row(
                    Modifier.padding(top = 14.dp).tapTarget(onArtist).padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Go to artist",
                        color = playerInk(),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Icon(TablerIcons.ChevronRight, null, tint = playerInk(), modifier = Modifier.padding(start = 4.dp).size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun FollowPill(
    name: String,
    photo: String?,
    follow: WatchFollow,
) {
    var key by remember(name) { mutableStateOf<String?>(null) }
    LaunchedEffect(name) { key = follow.keyOf(name) }
    val saved = key ?: return
    val following = saved in follow.keys
    val fill by animateColorAsState(if (following) playerInk(0.14f) else playerInk(), tween(200), label = "follow-fill")
    val text by animateColorAsState(if (following) playerInk() else LocalCoverPalette.current.base, tween(200), label = "follow-ink")
    Box(
        Modifier
            .bounceClickable(haptics = true, focusShape = CircleShape) { follow.toggle(saved, name, photo) }
            .height(36.dp)
            .clip(CircleShape)
            .background(fill)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (following) "Following" else "Follow",
            color = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
    }
}

@Composable
private fun WatchActions(actions: List<WatchAction>) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = PageSide),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        actions.forEach { action ->
            val tint by animateColorAsState(action.tint ?: playerInk(), tween(180), label = "watch-action")
            Row(
                Modifier
                    .bounceClickable(haptics = true, focusShape = CircleShape, onClick = action.onClick)
                    .height(38.dp)
                    .clip(CircleShape)
                    .background(CardFill)
                    .padding(start = 13.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(action.icon, null, tint = tint, modifier = Modifier.size(18.dp))
                Text(
                    action.label,
                    color = playerInk(),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun WatchComments(
    track: Track,
    provider: CommentsProvider,
    onOpen: () -> Unit,
) {
    val preview = rememberCommentPreview(track, provider)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PageSide)
            .bounceClickable(onClickLabel = "Open comments", scaleDown = 0.985f, focusShape = CardShape, onClick = onOpen)
            .clip(CardShape)
            .background(CardFill)
            .padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Comments",
                color = playerInk(),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f),
            )
            Icon(TablerIcons.ChevronRight, null, tint = Faint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        Crossfade(preview, animationSpec = tween(260), label = "watch-comment") { shown ->
            val first = shown.page?.comments?.firstOrNull()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (first != null) {
                    AsyncImage(
                        first.avatarUrl,
                        null,
                        Modifier.size(28.dp).clip(CircleShape).background(playerInk(0.1f)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    when {
                        first != null -> first.text
                        shown.loading -> "Loading\u2026"
                        shown.page == null -> "Couldn\u2019t load a preview"
                        shown.page.disabled -> "Comments are turned off"
                        else -> "No comments yet"
                    },
                    color = if (first != null) playerInk(0.9f) else Faint,
                    style = MaterialTheme.typography.bodyMedium,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CommentsPanel(
    track: Track,
    provider: CommentsProvider,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pulled = remember { Animatable(0f) }
    var height by remember { mutableFloatStateOf(1f) }
    val drag = rememberDraggableState { delta -> scope.launch { pulled.snapTo((pulled.value + delta).coerceAtLeast(0f)) } }
    Column(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { height = it.size.height.toFloat().coerceAtLeast(1f) }
            .graphicsLayer { translationY = pulled.value }
            .clip(PanelShape)
            .background(LocalCoverPalette.current.base)
            .pointerInput(Unit) { detectTapGestures {} },
    ) {
        CommentsThread(track, provider) { video ->
            Column(
                Modifier.fillMaxWidth().draggable(
                    state = drag,
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity ->
                        if (MotionMath.coast(pulled.value, velocity) > height * 0.35f) {
                            onClose()
                        } else {
                            pulled.animateTo(0f, GamutMotion.edge, initialVelocity = velocity)
                        }
                    },
                ),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 9.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(playerInk(0.3f)),
                )
                Row(
                    Modifier.fillMaxWidth().padding(start = PageSide, end = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Comments",
                            color = playerInk(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        if (video != null) {
                            Text(
                                video,
                                color = Faint,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Box(Modifier.size(44.dp).tapTarget(onClose), contentAlignment = Alignment.Center) {
                        Icon(TablerIcons.Close, "Close comments", tint = playerInk(), modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchNext(
    track: Track,
    active: Boolean,
    load: suspend (Track) -> List<Track>,
    onPlay: (Track, List<Track>) -> Unit,
    onQueue: (Track) -> Unit,
) {
    var videos by remember(track.isrc) { mutableStateOf<List<Track>>(emptyList()) }
    LaunchedEffect(track.isrc, active) { if (active && videos.isEmpty()) videos = load(track) }
    AnimatedVisibility(visible = videos.isNotEmpty(), enter = GamutMotion.expandIn, exit = GamutMotion.collapseOut) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                "Watch next",
                color = playerInk(),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(start = PageSide, end = PageSide, bottom = 8.dp),
            )
            videos.forEach { video -> WatchNextRow(video, onClick = { onPlay(video, videos) }, onQueue = { onQueue(video) }) }
        }
    }
}

private val NextStill = 148.dp
private val NextStillShape = RoundedCornerShape(12.dp)

@Composable
private fun WatchNextRow(
    video: Track,
    onClick: () -> Unit,
    onQueue: () -> Unit,
) {
    var queued by remember(video.isrc) { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .bounceClickable(scaleDown = 0.98f, focusShape = NextStillShape, onClick = onClick)
            .padding(start = PageSide, end = 6.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtImage(
            video.albumArtUrl,
            Modifier.width(NextStill).aspectRatio(VideoStill.ASPECT).clip(NextStillShape).thumbnailBorder(NextStillShape),
        )
        Column(Modifier.weight(1f).padding(start = 13.dp, end = 4.dp)) {
            Text(
                video.title,
                color = playerInk(),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(video.artist, video.durationMs.takeIf { it > 0 }?.let { formatTime(it) })
                    .joinToString(" \u00B7 "),
                color = Faint,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape).bounceClickable(focusShape = CircleShape) {
                if (!queued) {
                    onQueue()
                    queued = true
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (queued) TablerIcons.Check else TablerIcons.Plus,
                if (queued) "Queued" else "Add to queue",
                tint = playerInk(0.85f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
