package com.gamut.feature.playerui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.SheetBadge
import com.gamut.core.designsystem.SheetCard
import com.gamut.core.designsystem.SheetCardDivider
import com.gamut.core.designsystem.SheetFold
import com.gamut.core.designsystem.SheetFoldInset
import com.gamut.core.designsystem.SheetHeader
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.sheetContent
import com.gamut.core.player.AudioPipelineInfo
import com.gamut.core.player.AudioStatsReport
import com.gamut.core.player.StatRow
import com.gamut.core.player.StatState
import com.gamut.core.player.StatsReport
import com.gamut.core.player.StatsSection
import kotlinx.coroutines.delay

private val Amber = Color(0xFFFFB74D)

private val HeroLabels = setOf("Codec", "Bitrate", "Sample rate", "Channels", "Lossless", "Dolby Atmos")

private val EffectSections = setOf("Sound engine", "Mod", "Transitions")

private const val LONG_VALUE = 18
private const val LONG_PAIR = 32

private const val PATH = "Signal path"
private const val NOTES = "Notes"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatsForNerdsSheet(
    accent: Color,
    onDismiss: () -> Unit,
) {
    val path by AudioPipelineInfo.state.collectAsStateWithLifecycle()
    val details by AudioPipelineInfo.details.collectAsStateWithLifecycle()
    val report = remember(path, details) { AudioStatsReport.build(path, details) }
    val clipboard = LocalClipboardManager.current

    DisposableEffect(Unit) {
        AudioPipelineInfo.watching = true
        onDispose { AudioPipelineInfo.watching = false }
    }

    val playing = report.headline.isNotBlank()
    val shown = remember(report) { report.sections.mapNotNull { s -> visibleRows(s).takeIf { it.isNotEmpty() }?.let { s to it } } }
    val hasPath = playing && report.chain.isNotEmpty()
    val hasNotes = playing && report.fallbacks.isNotEmpty()

    val folds = remember { mutableStateMapOf<String, Boolean>() }

    fun isOpen(key: String) = folds[key] ?: (!playing || key == PATH)

    fun flip(key: String) {
        folds[key] = !isOpen(key)
    }

    val keys =
        buildList {
            if (hasPath) add(PATH)
            shown.forEach { add(it.first.title) }
            if (hasNotes) add(NOTES)
        }
    val allOpen = keys.all { isOpen(it) }

    GamutSheet(onDismiss = onDismiss) {
        Column(
            Modifier.sheetContent().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SheetHeader(
                title = "Stats for nerds",
                subtitle = if (playing) null else "Play a track to see its signal path",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (keys.size > 1) {
                            HeaderButton(
                                icon = if (allOpen) TablerIcons.Collapse else TablerIcons.Expand,
                                description = if (allOpen) "Collapse all" else "Expand all",
                                onClick = { keys.forEach { folds[it] = !allOpen } },
                            )
                        }
                        CopyButton { clipboard.setText(AnnotatedString(report.asText())) }
                    }
                },
            )
            if (playing) Hero(report, accent)
            if (hasPath || shown.isNotEmpty()) {
                SheetCard {
                    if (hasPath) {
                        SheetFold(
                            title = PATH,
                            icon = TablerIcons.Link,
                            summary = "${report.chain.size} stages",
                            expanded = isOpen(PATH),
                            onToggle = { flip(PATH) },
                        ) { ChainStages(report.chain) }
                    }
                    shown.forEachIndexed { i, (section, rows) ->
                        if (hasPath || i > 0) SheetCardDivider(startInset = 16.dp)
                        SheetFold(
                            title = section.title,
                            icon = sectionIcon(section.title),
                            summary = summaryOf(section),
                            expanded = isOpen(section.title),
                            onToggle = { flip(section.title) },
                            badge =
                                if (section.rows.any { it.state == StatState.WARN }) {
                                    { Icon(TablerIcons.AlertTriangle, contentDescription = "Needs a look", tint = Amber, modifier = Modifier.size(16.dp)) }
                                } else {
                                    null
                                },
                        ) { SectionBody(section, rows, accent) }
                    }
                }
            }
            if (hasNotes) Notes(report.fallbacks, expanded = isOpen(NOTES), onToggle = { flip(NOTES) })
        }
    }
}

@Composable
private fun HeaderButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(ink(0.1f))
            .bounceClickable(role = Role.Button, onClick = onClick, focusShape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = ink(), modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun CopyButton(onCopy: () -> Unit) {
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }
    HeaderButton(
        icon = if (copied) TablerIcons.Check else TablerIcons.Copy,
        description = "Copy report",
        onClick = {
            onCopy()
            copied = true
        },
    )
}

@Composable
private fun Hero(
    report: StatsReport,
    accent: Color,
) {
    val stream = report.sections.firstOrNull { it.title == "Stream" }?.rows.orEmpty()

    fun value(label: String) = stream.firstOrNull { it.label == label }?.value ?: "\u2014"

    fun on(label: String) = stream.firstOrNull { it.label == label }?.state == StatState.ON
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile("Codec", value("Codec"), Modifier.weight(1f))
            Tile("Bitrate", value("Bitrate"), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile("Sample rate", value("Sample rate"), Modifier.weight(1f))
            Tile("Channels", value("Channels"), Modifier.weight(1f))
        }
        Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(if (on("Lossless")) "Lossless" else "Lossy", highlight = on("Lossless"), accent = accent)
            if (on("Dolby Atmos")) Chip("Dolby Atmos", highlight = true, accent = accent)
        }
    }
}

@Composable
private fun Tile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(ink(0.06f))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            statValue(value, unitColor = ink(0.55f)),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = ink(),
            maxLines = 1,
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = ink(0.5f), modifier = Modifier.padding(top = 2.dp))
    }
}

private fun statValue(
    value: String,
    unitColor: Color,
): AnnotatedString {
    val gap = value.indexOf(' ')
    if (gap <= 0 || value.getOrNull(gap + 1)?.isLetter() != true) return AnnotatedString(value)
    return buildAnnotatedString {
        append(value.substring(0, gap))
        withStyle(SpanStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = unitColor)) {
            append(value.substring(gap))
        }
    }
}

@Composable
private fun Chip(
    text: String,
    highlight: Boolean = false,
    accent: Color = Color.Unspecified,
    warn: Boolean = false,
) {
    val fill =
        when {
            warn -> Amber.copy(alpha = 0.14f)
            highlight -> accent.copy(alpha = 0.18f)
            else -> ink(0.07f)
        }
    val color =
        when {
            warn -> Amber
            highlight -> ink(0.95f)
            else -> ink(0.55f)
        }
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        color = color,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(fill).padding(horizontal = 11.dp, vertical = 5.dp),
    )
}

@Composable
private fun ChainStages(stages: List<String>) {
    Column(Modifier.padding(start = SheetFoldInset, end = 16.dp, top = 2.dp, bottom = 4.dp)) {
        stages.forEachIndexed { i, stage ->
            val last = i == stages.lastIndex
            val end = i == 0 || last
            Row(Modifier.height(IntrinsicSize.Min)) {
                Column(Modifier.width(18.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .padding(top = if (end) 3.dp else 4.dp)
                            .size(if (end) 10.dp else 8.dp)
                            .clip(CircleShape)
                            .background(ink(if (end) 0.9f else 0.45f)),
                    )
                    if (!last) {
                        Box(Modifier.width(2.dp).weight(1f).background(ink(0.18f)))
                    }
                }
                Text(
                    stage,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = ink(0.92f),
                    modifier = Modifier.padding(start = 12.dp, bottom = if (last) 0.dp else 12.dp),
                )
            }
        }
    }
}

private fun sectionIcon(title: String): ImageVector =
    when (title) {
        "Stream" -> TablerIcons.Waveform
        "Decoder" -> TablerIcons.Box
        "Sound engine" -> TablerIcons.Equalizer
        "Mod" -> TablerIcons.MagicWand
        "Transitions" -> TablerIcons.Timer
        "Output" -> TablerIcons.Headphones
        "Network" -> TablerIcons.World
        else -> TablerIcons.Info
    }

private fun summaryOf(section: StatsSection): String {
    val rows = section.rows

    fun value(label: String) = rows.firstOrNull { it.label == label }?.value
    return when (section.title) {
        in EffectSections -> {
            val on = rows.count { it.state == StatState.ON }
            when {
                on > 0 -> "$on on"
                rows.any { it.state == StatState.WARN } -> "Skipped"
                else -> "All off"
            }
        }
        "Stream" -> listOfNotNull(value("Source"), value("Quality setting")).joinToString(" \u00B7 ")
        "Decoder" -> value("Decoder")
        "Output" -> value("Route")
        "Network" -> value("Bandwidth estimate")
        else -> null
    } ?: rows.firstOrNull()?.value.orEmpty()
}

@Composable
private fun SectionBody(
    section: StatsSection,
    rows: List<StatRow>,
    accent: Color,
) {
    if (section.title in EffectSections) {
        EffectRows(rows, accent)
    } else {
        rows.forEachIndexed { i, row ->
            if (i > 0) SheetCardDivider(startInset = SheetFoldInset)
            StatLine(row, accent)
        }
    }
}

private fun visibleRows(section: StatsSection): List<StatRow> =
    when (section.title) {
        "Stream" -> section.rows.filter { it.label !in HeroLabels }
        "Decoder" -> foldPcm(section.rows)
        else -> section.rows
    }

private fun foldPcm(rows: List<StatRow>): List<StatRow> {
    val pcm = rows.firstOrNull { it.label == "PCM format" } ?: return rows
    val rate = rows.firstOrNull { it.label == "Rate" } ?: return rows
    val channels = rows.firstOrNull { it.label == "Channels" } ?: return rows
    val merged = StatRow("PCM format", "${pcm.value} \u00B7 ${rate.value} \u00B7 ${channels.value}")
    return rows.filter { it.label != "Rate" && it.label != "Channels" }.map { if (it.label == "PCM format") merged else it }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EffectRows(
    rows: List<StatRow>,
    accent: Color,
) {
    val active = rows.filter { it.state == StatState.ON }
    val idle = rows.filter { it.state != StatState.ON }.groupBy(::idleReason)
    active.forEachIndexed { i, row ->
        if (i > 0) SheetCardDivider(startInset = SheetFoldInset)
        StatLine(row, accent)
    }
    idle.entries.forEachIndexed { i, (reason, group) ->
        if (active.isNotEmpty() || i > 0) SheetCardDivider(startInset = SheetFoldInset)
        val warn = group.first().state == StatState.WARN
        Column(
            Modifier.fillMaxWidth().padding(start = SheetFoldInset, end = 16.dp, top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(reason, style = MaterialTheme.typography.labelMedium, color = if (warn) Amber else ink(0.5f))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                group.forEach { Chip(it.label, warn = warn) }
            }
        }
    }
}

private fun idleReason(row: StatRow): String {
    val reasoned = row.value.contains("bit-perfect", ignoreCase = true) || row.value.startsWith("Skipped")
    return if (row.state == StatState.OFF && !reasoned) "Off" else row.value
}

@Composable
private fun StatLine(
    row: StatRow,
    accent: Color,
) {
    val valueColor =
        when (row.state) {
            StatState.WARN -> Amber
            StatState.OFF -> ink(0.45f)
            else -> ink(0.95f)
        }
    val frame = Modifier.fillMaxWidth().padding(start = SheetFoldInset, end = 16.dp, top = 9.dp, bottom = 9.dp)
    val stacked = row.value.length > LONG_VALUE || row.label.length + row.value.length > LONG_PAIR
    val on = row.state == StatState.ON
    if (stacked) {
        Column(frame, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.label, style = MaterialTheme.typography.bodySmall, color = ink(0.5f))
            Row(verticalAlignment = Alignment.Top) {
                if (on) Icon(TablerIcons.Check, contentDescription = null, tint = accent, modifier = Modifier.padding(top = 3.dp, end = 6.dp).size(14.dp))
                Text(row.value, style = MaterialTheme.typography.bodyMedium, color = valueColor)
            }
        }
    } else {
        Row(frame, verticalAlignment = Alignment.Top) {
            Text(row.label, style = MaterialTheme.typography.bodyMedium, color = ink(0.55f))
            Spacer(Modifier.width(12.dp))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.Top) {
                if (on) Icon(TablerIcons.Check, contentDescription = null, tint = accent, modifier = Modifier.padding(top = 3.dp, end = 6.dp).size(14.dp))
                Text(row.value, style = MaterialTheme.typography.bodyMedium, color = valueColor, textAlign = TextAlign.End)
            }
        }
    }
}

@Composable
private fun Notes(
    items: List<String>,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    SheetCard(fill = Amber.copy(alpha = 0.10f)) {
        SheetFold(
            title = if (items.size == 1) "1 note" else "${items.size} notes",
            icon = TablerIcons.AlertTriangle,
            iconTint = Amber,
            expanded = expanded,
            onToggle = onToggle,
        ) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items.forEach { text ->
                    Row(verticalAlignment = Alignment.Top) {
                        SheetBadge(noteIcon(text), tint = Amber, size = 28.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ink(0.85f),
                            modifier = Modifier.weight(1f).padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun noteIcon(text: String): ImageVector {
    val t = text.lowercase()
    return when {
        "resamples" in t -> TablerIcons.Waveform
        "speed and pitch" in t || "fades" in t -> TablerIcons.Timer
        "bit-perfect" in t || "android 14" in t -> TablerIcons.Usb
        "sound engine" in t || "reverb" in t -> TablerIcons.Equalizer
        "spatial" in t || "atmos" in t -> TablerIcons.Headphones
        "decoder" in t -> TablerIcons.Box
        "ran dry" in t || "quality" in t -> TablerIcons.World
        else -> TablerIcons.Info
    }
}
