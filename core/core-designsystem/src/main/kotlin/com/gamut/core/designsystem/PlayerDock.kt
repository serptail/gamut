package com.gamut.core.designsystem

import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private const val PULL_FULL = 0.12f

private const val OPEN_RESPONSE = 0.42f
private const val CLOSE_RESPONSE = 0.52f

private const val HOME = 0.012f

private const val PACE_MEMORY = 0.05f

private const val SHOWS_ENOUGH = 0.6f

private const val MIN_TRAVEL_PX = 240f
private const val TILT_DEGREES = -3f

internal fun dockSmooth(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun dockSmoother(t: Float): Float = t * t * t * (t * (t * 6f - 15f) + 10f)

@Stable
class PlayerMotion(
    private val scope: CoroutineScope,
    private val travel: () -> Float,
    private val onTarget: (open: Boolean) -> Unit = {},
    private val onCovering: (covering: Boolean) -> Unit = {},
    private val onLand: () -> Unit = {},
    private val onGrab: () -> Unit = {},
) {
    var fraction by mutableFloatStateOf(0f)
        private set

    private var flight: Job? = null
    private var grabbed = false
    private var pace = 0f
    private var movedAt = 0L

    fun pulled(): Float = ((1f - fraction) / PULL_FULL).coerceAtLeast(0f)

    fun open() = head(open = true, speed = 0f)

    fun close() = head(open = false, speed = 0f)

    fun dragBy(deltaPx: Float) {
        val distance = travel()
        if (distance <= 0f) return
        val now = System.nanoTime()
        if (!grabbed) {
            grabbed = true
            flight?.cancel()
            pace = 0f
            movedAt = now
            onCovering(false)
            onGrab()
        }
        val step = -deltaPx / distance
        val seconds = secondsSince(now)
        if (seconds > 0f) pace += (step / seconds - pace) * (1f - exp(-seconds / PACE_MEMORY))
        movedAt = now
        fraction = (fraction + step).coerceIn(0f, 1f)
    }

    fun release(velocityPx: Float) {
        if (!grabbed) return
        grabbed = false
        val speed =
            if (velocityPx != 0f) {
                -velocityPx / travel().coerceAtLeast(1f)
            } else {
                pace * exp(-secondsSince(System.nanoTime()) / PACE_MEMORY)
            }
        head(open = MotionMath.coast(fraction, speed) > 0.5f, speed = speed)
    }

    private fun secondsSince(now: Long): Float = (now - movedAt) / 1e9f

    private fun head(
        open: Boolean,
        speed: Float,
    ) {
        flight?.cancel()
        grabbed = false
        if (!open) onCovering(false)
        onTarget(open)
        flight =
            scope.launch {
                val end = if (open) 1f else 0f
                animate(
                    initialValue = fraction,
                    targetValue = end,
                    initialVelocity = speed,
                    animationSpec =
                        GamutMotion.springOf(
                            response = if (open) OPEN_RESPONSE else CLOSE_RESPONSE,
                            threshold = GamutMotion.PAGE_PRECISION,
                        ),
                ) { value, _ ->
                    val next = value.coerceIn(0f, 1f)
                    if (!open && fraction > HOME && next <= HOME) onLand()
                    fraction = next
                }
                fraction = end
                if (open) onCovering(true)
            }
    }
}

class PlayerArtSpot(
    val rect: Rect,
    val cornerPx: Float,
    val fadeFraction: Float,
)

class FlightPose(
    val rect: Rect,
    val cornerPx: Float,
    val tilt: Float,
    val fadeFraction: Float,
    val fadeAmount: Float,
    val scrim: Boolean,
    val border: Float,
)

@Stable
class PlayerDock {
    private val strips = ArrayList<LayoutCoordinates>(2)
    private val covers = ArrayList<LayoutCoordinates>(2)
    private var playerArt: LayoutCoordinates? = null
    private var playerCornerPx = 0f
    private var playerFadeFraction = 0f
    private var playerScrim = false
    private var miniCornerPx = 0f

    private var underWay = false
    private var flies = true

    var hostOrigin: Offset = Offset.Zero
    var hostSize: Size = Size.Zero

    var artModel: Any? by mutableStateOf(null)

    var pose: FlightPose? = null

    internal fun reportStrip(c: LayoutCoordinates) {
        if (strips.none { it === c }) strips.add(c)
    }

    internal fun releaseStrip(c: LayoutCoordinates) {
        strips.removeAll { it === c }
    }

    internal fun reportCover(
        c: LayoutCoordinates,
        cornerPx: Float,
    ) {
        if (covers.none { it === c }) covers.add(c)
        miniCornerPx = cornerPx
    }

    internal fun releaseCover(c: LayoutCoordinates) {
        covers.removeAll { it === c }
    }

    internal fun reportPlayerArt(
        c: LayoutCoordinates,
        cornerPx: Float,
        fadeFraction: Float,
        scrim: Boolean,
    ) {
        playerArt = c
        playerCornerPx = cornerPx
        playerFadeFraction = fadeFraction
        playerScrim = scrim
    }

    internal fun releasePlayerArt(c: LayoutCoordinates) {
        if (playerArt === c) playerArt = null
    }

    private fun rect(c: LayoutCoordinates): Rect {
        val a = c.localToRoot(Offset.Zero) - hostOrigin
        val b = c.localToRoot(Offset(c.size.width.toFloat(), c.size.height.toFloat())) - hostOrigin
        return Rect(a, b)
    }

    private fun onScreen(list: List<LayoutCoordinates>): LayoutCoordinates? {
        for (i in list.indices.reversed()) {
            val c = list[i]
            if (!c.isAttached) continue
            val center = rect(c).center
            if (center.x in 0f..hostSize.width && center.y in 0f..hostSize.height) return c
        }
        return null
    }

    fun stripRect(): Rect? = onScreen(strips)?.let(::rect)

    fun travelPx(): Float = (stripRect()?.top ?: hostSize.height).coerceAtLeast(MIN_TRAVEL_PX)

    fun irisRect(
        t: Float,
        width: Float,
        height: Float,
    ): Rect {
        val s = stripRect() ?: Rect(0f, height, width, height)
        return Rect(
            left = lerp(s.left, 0f, t),
            top = lerp(s.top, 0f, t),
            right = lerp(s.right, width, t),
            bottom = lerp(s.bottom, height, t),
        )
    }

    fun ready(): Boolean {
        val art = playerArt
        return artModel != null && art != null && art.isAttached && onScreen(covers) != null
    }

    private fun flying(t: Float): Boolean {
        if (t <= 0f || t >= 1f) {
            underWay = false
            return ready()
        }
        if (!underWay) {
            underWay = true
            flies = !scrolledAway()
        }
        return flies && ready()
    }

    private fun scrolledAway(): Boolean {
        val art = playerArt?.takeIf { it.isAttached }?.let(::rect) ?: return false
        return art.bottom < art.height * SHOWS_ENOUGH
    }

    var artLent: Boolean by mutableStateOf(false)

    fun playerArtSpot(): PlayerArtSpot? {
        val art = playerArt?.takeIf { it.isAttached && it.size.width > 0 } ?: return null
        if (scrolledAway()) return null
        return PlayerArtSpot(rect(art).translate(hostOrigin), playerCornerPx, playerFadeFraction)
    }

    fun hidesPlayerArt(t: Float): Boolean = artLent || (t < 1f && flying(t))

    fun hidesMiniCover(t: Float): Boolean = t > 0f && flying(t)

    fun poseFor(t: Float): FlightPose? {
        if (!flying(t) || t <= 0f || t >= 1f) return null
        val art = playerArt ?: return null
        val mini = onScreen(covers) ?: return null
        val to = rect(art)
        val from = rect(mini)
        val u = 1f - t
        val lead = 1f - (1f - u) * (1f - u)
        val cx = lerp(to.center.x, from.center.x, lead)
        val cy = lerp(to.center.y, from.center.y, u)
        val w = lerp(to.width, from.width, u)
        val h = lerp(to.height, from.height, u)
        val fadeAmount = if (playerFadeFraction > 0f) dockSmooth(0.55f, 1f, t) else 0f
        return FlightPose(
            rect = Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f),
            cornerPx = lerp(playerCornerPx, miniCornerPx, u),
            tilt = sin(PI.toFloat() * u) * TILT_DEGREES,
            fadeFraction = playerFadeFraction,
            fadeAmount = fadeAmount,
            scrim = playerScrim,
            border = 1f - fadeAmount,
        )
    }
}

val LocalPlayerDock = staticCompositionLocalOf<PlayerDock?> { null }
val LocalPlayerMotion = staticCompositionLocalOf<PlayerMotion?> { null }

private class CoordsHolder {
    var c: LayoutCoordinates? = null
}

@Composable
fun Modifier.dockStrip(): Modifier {
    val dock = LocalPlayerDock.current ?: return this
    val holder = remember { CoordsHolder() }
    DisposableEffect(dock) {
        onDispose {
            holder.c?.let(dock::releaseStrip)
            holder.c = null
        }
    }
    return this
        .onGloballyPositioned {
            holder.c = it
            dock.reportStrip(it)
        }
}

@Composable
fun Modifier.dockCaption(): Modifier {
    val motion = LocalPlayerMotion.current ?: return this
    return this.graphicsLayer {
        val away = dockSmooth(0f, 0.3f, motion.fraction)
        alpha = 1f - away
        translationY = -10.dp.toPx() * away
    }
}

@Composable
fun Modifier.dockCover(corner: Dp): Modifier {
    val dock = LocalPlayerDock.current
    val motion = LocalPlayerMotion.current
    if (dock == null || motion == null) return this
    val holder = remember { CoordsHolder() }
    val cornerPx = with(LocalDensity.current) { corner.toPx() }
    DisposableEffect(dock) {
        onDispose {
            holder.c?.let(dock::releaseCover)
            holder.c = null
        }
    }
    return this
        .onGloballyPositioned {
            holder.c = it
            dock.reportCover(it, cornerPx)
        }.graphicsLayer {
            alpha = if (dock.hidesMiniCover(motion.fraction)) 0f else 1f
        }
}

@Composable
fun Modifier.dockArtHide(enabled: Boolean = true): Modifier {
    val dock = LocalPlayerDock.current
    val motion = LocalPlayerMotion.current
    if (dock == null || motion == null || !enabled) return this
    return this.graphicsLayer { alpha = if (dock.hidesPlayerArt(motion.fraction)) 0f else 1f }
}

@Composable
fun Modifier.dockArtReport(
    model: Any?,
    corner: Dp,
    enabled: Boolean = true,
    fadeFraction: Float = 0f,
    scrim: Boolean = false,
): Modifier {
    val dock = LocalPlayerDock.current ?: return this
    val holder = remember { CoordsHolder() }
    val cornerPx = with(LocalDensity.current) { corner.toPx() }
    val currentFade by rememberUpdatedState(fadeFraction)
    val currentScrim by rememberUpdatedState(scrim)
    SideEffect { if (enabled) dock.artModel = model }
    DisposableEffect(dock, enabled) {
        onDispose {
            holder.c?.let(dock::releasePlayerArt)
            holder.c = null
        }
    }
    if (!enabled) return this
    return this.onGloballyPositioned {
        holder.c = it
        dock.reportPlayerArt(it, cornerPx, currentFade, currentScrim)
    }
}

private class IrisShape(
    private val rect: Rect,
    private val radius: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = Outline.Rounded(RoundRect(rect, CornerRadius(radius)))
}

fun androidx.compose.ui.graphics.GraphicsLayerScope.irisLayer(
    dock: PlayerDock,
    t: Float,
) {
    if (t <= 0f) {
        alpha = 0f
        translationY = size.height
        return
    }
    alpha = dockSmooth(0f, 0.22f, t)
    if (t < 1f) {
        shape = IrisShape(dock.irisRect(t, size.width, size.height), (28.dp.toPx()) * (1f - t))
        clip = true
    }
}

fun contentFade(t: Float): Float = dockSmooth(0f, 0.22f, t)

@Composable
fun PlayerArtFlight(
    dock: PlayerDock,
    motion: PlayerMotion,
    modifier: Modifier = Modifier,
) {
    val model = dock.artModel
    val tile = artTileColor()
    val borderColor = thumbnailBorderColor()
    Box(
        modifier.fillMaxSize().onGloballyPositioned {
            dock.hostOrigin = it.positionInRoot()
            dock.hostSize = it.size.toSize()
        },
    ) {
        if (model == null) return@Box
        Box(
            Modifier.layout { measurable, constraints ->
                val pose = dock.poseFor(motion.fraction)
                dock.pose = pose
                if (pose == null) {
                    layout(0, 0) {}
                } else {
                    val w = pose.rect.width.roundToInt().coerceAtLeast(1)
                    val h = pose.rect.height.roundToInt().coerceAtLeast(1)
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(pose.rect.left.roundToInt(), pose.rect.top.roundToInt())
                    }
                }
            },
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        motion.fraction
                        val p = dock.pose
                        if (p != null) {
                            rotationZ = p.tilt
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(p.cornerPx)
                            clip = true
                            if (p.fadeAmount > 0f) compositingStrategy = CompositingStrategy.Offscreen
                        }
                    }.drawWithContent {
                        drawRect(tile)
                        drawContent()
                        val p = dock.pose ?: return@drawWithContent
                        if (p.fadeAmount > 0f) {
                            val stops =
                                Array(FADE_STOPS + 1) { i ->
                                    val x = i / FADE_STOPS.toFloat()
                                    x to Color.Black.copy(alpha = 1f - p.fadeAmount * dockSmoother(x))
                                }
                            drawRect(
                                brush =
                                    Brush.verticalGradient(
                                        colorStops = stops,
                                        startY = size.height * (1f - p.fadeFraction),
                                        endY = size.height,
                                    ),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                        if (p.border > 0.01f) {
                            val s = 1.dp.toPx()
                            drawRoundRect(
                                color = borderColor.copy(alpha = borderColor.alpha * p.border),
                                topLeft = Offset(s / 2f, s / 2f),
                                size = Size(size.width - s, size.height - s),
                                cornerRadius = CornerRadius(max(0f, p.cornerPx - s / 2f)),
                                style = Stroke(s),
                            )
                        }
                    },
            ) {
                AsyncImage(
                    model = model,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier.fillMaxSize().drawWithContent {
                        val p = dock.pose
                        if (p != null && p.scrim && p.fadeAmount > 0f) {
                            drawRect(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.38f * p.fadeAmount), Color.Transparent),
                                    endY = 120.dp.toPx(),
                                ),
                            )
                        }
                    },
                )
            }
        }
    }
}

private const val FADE_STOPS = 8
