package com.gamut.core.designsystem

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import kotlin.math.roundToInt

@Immutable
data class ShareLyric(
    val text: String,
    val original: String? = null,
)

private const val MaxLines = 5
private val PanelHeight = 150.dp

private val CardWidth = 360.dp
private const val CardDensity = 3f

private enum class Look(val label: String) {
    Glow("Glow"),
    Solid("Solid"),
    Poster("Poster"),
    Marker("Marker"),
}

private enum class Format(val label: String, val height: Dp) {
    Post("Post", 450.dp),
    Story("Story", 640.dp),
    Square("Square", 360.dp),
}

private class Artwork(
    val cover: Bitmap?,
    val blurred: Bitmap?,
    val deep: Color,
    val bright: Color,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsShareSheet(
    title: String,
    artist: String,
    artUrl: String?,
    lines: List<ShareLyric>,
    initialIndex: Int,
    onDismiss: () -> Unit,
    trackId: String? = null,
    shareUrl: String = defaultShareUrl(title, artist, trackId, artUrl),
) {
    val context = LocalContext.current
    val item = remember(title, artist, artUrl) { ShareItem(title, artist, artUrl) }
    var picked by remember(lines) { mutableStateOf(setOf(initialIndex.coerceIn(0, (lines.size - 1).coerceAtLeast(0)))) }
    var look by remember { mutableStateOf(Look.Glow) }
    var format by remember { mutableStateOf(Format.Post) }
    var showOriginal by remember { mutableStateOf(true) }
    var styling by remember { mutableStateOf(false) }
    val translated = remember(lines) { lines.any { it.original != null } }
    val layer = rememberGraphicsLayer()
    val art by produceState<Artwork?>(null, artUrl) { value = loadArtwork(context, artUrl) }
    val chosen = picked.sorted().mapNotNull(lines::getOrNull)

    GamutSheet(onDismiss = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
            SheetHeader(title = "Share lyrics", subtitle = title, modifier = Modifier.padding(horizontal = 16.dp))

            Box(
                Modifier.weight(1f, fill = false).fillMaxWidth().height(320.dp).padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                art?.let { loaded ->
                    ScaledCard(format) {
                        LyricCard(item, chosen, showOriginal, look, loaded, layer)
                    }
                }
            }

            ChipRow(listOf(false, true), styling, { if (it) "Style" else "Lines ${picked.size}/$MaxLines" }) { styling = it }
            Box(Modifier.fillMaxWidth().height(PanelHeight).padding(top = 8.dp)) {
                if (styling) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChipRow(Look.entries, look, { it.label }) { look = it }
                        ChipRow(Format.entries, format, { it.label }) { format = it }
                        if (translated) {
                            ChipRow(
                                listOf(true, false),
                                showOriginal,
                                { if (it) "With original" else "Translation only" },
                            ) { showOriginal = it }
                        }
                    }
                } else {
                    LinePicker(lines, picked, initialIndex) { index ->
                        picked =
                            when {
                                index in picked -> if (picked.size > 1) picked - index else picked
                                picked.size < MaxLines -> picked + index
                                else -> picked
                            }
                    }
                }
            }

            ShareTargets(
                track = item,
                includeImage = true,
                capture = { if (art != null) captureCard(layer) else null },
                shareUrl = shareUrl,
                instagramAppId = null,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun <T> ChipRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        options.forEach { option ->
            val on = option == selected
            Text(
                label(option),
                style = MaterialTheme.typography.labelLarge,
                color = ink(),
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .background(ink(if (on) 0.14f else 0.05f))
                        .border(1.dp, ink(if (on) 0.35f else 0.12f), CircleShape)
                        .bounceClickable(focusShape = CircleShape) { onSelect(option) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun LinePicker(
    lines: List<ShareLyric>,
    picked: Set<Int>,
    initialIndex: Int,
    onToggle: (Int) -> Unit,
) {
    val state = rememberLazyListState((initialIndex - 1).coerceAtLeast(0))
    LazyColumn(state = state, modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        itemsIndexed(lines) { index, line ->
            val on = index in picked
            val full = !on && picked.size >= MaxLines
            Text(
                line.text,
                style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Content),
                color = ink(if (on) 1f else if (full) 0.25f else 0.55f),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ink(if (on) 0.12f else 0f))
                        .bounceClickable(focusShape = RoundedCornerShape(12.dp)) { onToggle(index) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun ScaledCard(
    format: Format,
    card: @Composable () -> Unit,
) {
    Box(
        Modifier.layout { measurable, constraints ->
            val width = (CardWidth.value * CardDensity).roundToInt()
            val height = (format.height.value * CardDensity).roundToInt()
            val placeable = measurable.measure(Constraints.fixed(width, height))
            val scale = minOf(constraints.maxWidth.toFloat() / width, constraints.maxHeight.toFloat() / height, 1f)
            val w = (width * scale).roundToInt()
            val h = (height * scale).roundToInt()
            layout(w, h) {
                placeable.placeWithLayer((w - width) / 2, (h - height) / 2) {
                    scaleX = scale
                    scaleY = scale
                }
            }
        },
    ) {
        CompositionLocalProvider(LocalDensity provides Density(CardDensity, 1f), content = card)
    }
}

@Composable
private fun LyricCard(
    track: ShareItem,
    lines: List<ShareLyric>,
    showOriginal: Boolean,
    look: Look,
    art: Artwork,
    layer: GraphicsLayer,
) {
    Box(
        Modifier
            .fillMaxSize()
            .drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            }.background(if (look == Look.Solid) art.deep else Color(0xFF0D0D10)),
    ) {
        if (look == Look.Glow || look == Look.Marker) {
            art.blurred?.let {
                Image(
                    it.asImageBitmap(),
                    null,
                    Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.High,
                )
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (look == Look.Glow) 0.45f else 0.6f)))
        }
        Column(Modifier.fillMaxSize()) {
            if (look == Look.Poster) {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(0.8f)) {
                    Cover(art, Modifier.fillMaxSize())
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color(0xFF0D0D10)),
                        ),
                    )
                }
            }
            Column(Modifier.fillMaxWidth().weight(1f).padding(24.dp)) {
                if (look == Look.Solid) TrackRow(track, art)
                FittedLyrics(
                    lines,
                    showOriginal,
                    marker = if (look == Look.Marker) art.bright else null,
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 14.dp),
                )
                if (look != Look.Solid) TrackRow(track, art, showCover = look != Look.Poster)
                Text(
                    "Gamut",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.align(Alignment.End).padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun Cover(
    art: Artwork,
    modifier: Modifier,
) {
    val cover = art.cover
    if (cover != null) {
        Image(cover.asImageBitmap(), null, modifier, contentScale = ContentScale.Crop, filterQuality = FilterQuality.High)
    } else {
        ArtPlaceholder(modifier, tile = art.deep, tint = Color.White.copy(alpha = 0.6f))
    }
}

@Composable
private fun TrackRow(
    track: ShareItem,
    art: Artwork,
    showCover: Boolean = true,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (showCover) {
            Cover(art, Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)))
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FittedLyrics(
    lines: List<ShareLyric>,
    showOriginal: Boolean,
    marker: Color?,
    modifier: Modifier,
) {
    val font = remember { FontFamily(Font(R.font.lyrics)) }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier, contentAlignment = Alignment.CenterStart) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight

        fun style(size: Int) =
            TextStyle(
                fontFamily = font,
                fontWeight = FontWeight.ExtraBold,
                fontSize = size.sp,
                lineHeight = (size * 1.3f).sp,
                textDirection = TextDirection.Content,
            )

        fun text(
            line: String,
            highlighted: Boolean,
        ): AnnotatedString =
            buildAnnotatedString {
                if (highlighted && marker != null) {
                    withStyle(SpanStyle(color = Color.Black, background = marker)) { append(line) }
                } else {
                    append(line)
                }
            }

        val size =
            remember(lines, showOriginal, marker, width, height) {
                (34 downTo 9).firstOrNull { size ->
                    val gap = with(density) { (size * 0.5f).dp.roundToPx() }
                    val total =
                        lines.sumOf { line ->
                            val main = measurer.measure(text(line.text, true), style(size), constraints = Constraints(maxWidth = width))
                            val sub =
                                line.original?.takeIf { showOriginal }?.let {
                                    measurer.measure(it, style(size * 6 / 10), constraints = Constraints(maxWidth = width)).size.height
                                } ?: 0
                            main.size.height + sub
                        } + gap * (lines.size - 1).coerceAtLeast(0)
                    total <= height
                } ?: 9
            }

        Column(verticalArrangement = Arrangement.spacedBy((size * 0.5f).dp)) {
            lines.forEach { line ->
                Column(Modifier.fillMaxWidth()) {
                    Text(text(line.text, true), style = style(size), color = Color.White, modifier = Modifier.fillMaxWidth())
                    line.original?.takeIf { showOriginal }?.let {
                        Text(it, style = style(size * 6 / 10), color = Color.White.copy(alpha = 0.65f), modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

private suspend fun loadArtwork(
    context: Context,
    url: String?,
): Artwork {
    val cover =
        try {
            val request =
                ImageRequest
                    .Builder(context)
                    .data(squareArtUrl(url, 1200))
                    .size(1200)
                    .allowHardware(false) // needed to sample and scale the pixels
                    .build()
            context.imageLoader.execute(request).drawable?.toBitmap()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    if (cover == null) return Artwork(null, null, Color(0xFF2A2A2E), Color(0xFFF2F2F4))

    fun Bitmap.to(px: Int) = Bitmap.createScaledBitmap(this, px, px, true)
    val blurred = cover.to(96).to(24).to(8).to(32).to(128)

    val average = cover.to(64).to(16).to(4).to(1).getPixel(0, 0)
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(average, it) }
    val grey = hsv[1] < 0.08f
    val deep = Color.hsv(hsv[0], if (grey) 0f else hsv[1].coerceAtLeast(0.55f), 0.42f)
    val bright = Color.hsv(hsv[0], if (grey) 0f else 0.4f, 0.97f)
    return Artwork(cover, blurred, deep, bright)
}
