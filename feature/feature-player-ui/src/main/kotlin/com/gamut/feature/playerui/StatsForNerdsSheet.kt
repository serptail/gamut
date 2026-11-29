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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.SheetCard
import com.gamut.core.designsystem.SheetCardDivider
import com.gamut.core.designsystem.SheetHeader
import com.gamut.core.designsystem.SheetSectionLabel
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.sheetContent
import com.gamut.core.player.AudioPipelineInfo
import com.gamut.core.player.AudioStatsReport
import com.gamut.core.player.StatRow
import com.gamut.core.player.StatState
import com.gamut.core.player.StatsReport
import com.gamut.core.player.StatsSection

private val Amber = Color(0xFFFFB74D)

private val HeroLabels = setOf("Codec", "Bitrate", "Sample rate", "Channels", "Lossless", "Dolby Atmos")

private val EffectSections = setOf("Sound engine", "Mod", "Transitions")

private const val LONG_VALUE = 26

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatsForNerdsSheet(
    accent: Color,
    onDismiss: () -> Unit,
) {
    val path by AudioPipelineInfo.state.collectAsState()
    val details by AudioPipelineInfo.details.collectAsState()
    val report = remember(path, details) { AudioStatsReport.build(path, details) }
    val clipboard = LocalClipboardManager.current

    DisposableEffect(Unit) {
        AudioPipelineInfo.watching = true
        onDispose { AudioPipelineInfo.watching = false }
    }

    GamutSheet(onDismiss = onDismiss) {
        Column(
            Modifier.sheetContent().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            val playing = report.headline.isNotBlank()
            SheetHeader(
                title = "Stats for nerds",
                subtitle = if (playing) null else "Play a track to see its signal path",
                trailing = {
                    Text(
                        "Copy",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = ink(),
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(ink(0.12f))
                                .bounceClickable { clipboard.setText(AnnotatedString(report.asText())) }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                },
            )
            if (playing) {
                Hero(report, accent)
                Chain(report)
            }
            report.sections.forEach { Section(it, accent) }
            if (playing && report.fallbacks.isNotEmpty()) Notes(report.fallbacks)
        }
    }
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
private fun Chain(report: StatsReport) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SheetSectionLabel("Signal path")
        SheetCard {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                report.chain.forEachIndexed { i, stage ->
                    val last = i == report.chain.lastIndex
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        Column(Modifier.width(18.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .padding(top = 5.dp)
                                    .size(if (i == 0 || last) 10.dp else 8.dp)
                                    .clip(CircleShape)
                                    .background(ink(if (i == 0 || last) 0.9f else 0.45f)),
                            )
                            if (!last) {
                                Box(Modifier.width(2.dp).weight(1f).background(ink(0.18f)))
                            }
                        }
                        Text(
                            stage,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            color = ink(0.92f),
                            modifier = Modifier.padding(start = 12.dp, bottom = if (last) 0.dp else 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(
    section: StatsSection,
    accent: Color,
) {
    val rows = visibleRows(section)
    if (rows.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SheetSectionLabel(section.title)
        SheetCard {
            if (section.title in EffectSections) {
                EffectRows(rows, accent)
            } else {
                rows.forEachIndexed { i, row ->
                    if (i > 0) SheetCardDivider(startInset = 16.dp)
                    StatLine(row, accent)
                }
            }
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
        if (i > 0) SheetCardDivider(startInset = 16.dp)
        StatLine(row, accent)
    }
    idle.entries.forEachIndexed { i, (reason, group) ->
        if (active.isNotEmpty() || i > 0) SheetCardDivider(startInset = 16.dp)
        val warn = group.first().state == StatState.WARN
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
    val frame = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
    if (row.value.length > LONG_VALUE) {
        Column(frame, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(row.label, style = MaterialTheme.typography.bodySmall, color = ink(0.5f))
            Text(row.value, style = MaterialTheme.typography.bodyMedium, color = valueColor)
        }
    } else {
        Row(frame, verticalAlignment = Alignment.Top) {
            Text(row.label, style = MaterialTheme.typography.bodyMedium, color = ink(0.55f), modifier = Modifier.weight(0.4f))
            Row(Modifier.weight(0.6f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.Top) {
                if (row.state == StatState.ON) {
                    Box(Modifier.padding(top = 7.dp, end = 8.dp).size(6.dp).clip(CircleShape).background(accent))
                }
                Text(row.value, style = MaterialTheme.typography.bodyMedium, color = valueColor, textAlign = TextAlign.End)
            }
        }
    }
}

@Composable
private fun Notes(items: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SheetSectionLabel("Notes")
        SheetCard(fill = Amber.copy(alpha = 0.10f)) {
            items.forEachIndexed { i, text ->
                if (i > 0) Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(Amber.copy(alpha = 0.18f)))
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.padding(top = 7.dp).size(6.dp).clip(CircleShape).background(Amber))
                    Spacer(Modifier.width(12.dp))
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = ink(0.85f))
                }
            }
        }
    }
}
