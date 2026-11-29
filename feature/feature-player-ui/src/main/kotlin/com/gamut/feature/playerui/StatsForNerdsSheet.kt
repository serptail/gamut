package com.gamut.feature.playerui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.SheetBadge
import com.gamut.core.designsystem.SheetCard
import com.gamut.core.designsystem.SheetCardDivider
import com.gamut.core.designsystem.SheetHeader
import com.gamut.core.designsystem.SheetSectionLabel
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.sheetContent
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.ink
import com.gamut.core.player.AudioPipelineInfo
import com.gamut.core.player.AudioStatsReport
import com.gamut.core.player.StatRow
import com.gamut.core.player.StatState
import com.gamut.core.player.StatsReport

private val Amber = Color(0xFFFFB74D)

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val playing = report.headline.isNotBlank()
            SheetHeader(
                title = "Stats for nerds",
                subtitle = if (playing) report.headline else "Play a track to see its signal path",
                card = playing,
                leading = if (playing) ({ SheetBadge(TablerIcons.Waveform, size = 48.dp) }) else null,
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
                Chain(report)
                if (report.fallbacks.isNotEmpty()) Fallbacks(report.fallbacks)
            }
            report.sections.forEach { Section(it.title, it.rows, accent) }
        }
    }
}

@Composable
private fun Chain(report: StatsReport) {
    Column(Modifier.padding(top = 2.dp)) {
        SheetSectionLabel("Signal path")
        SheetCard(Modifier.padding(top = 8.dp)) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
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
private fun Fallbacks(items: List<String>) {
    SheetCard(fill = Amber.copy(alpha = 0.14f)) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.Top) {
            SheetBadge(TablerIcons.Info, tint = Amber, fill = Amber.copy(alpha = 0.18f))
            Spacer(Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Fallbacks and notes", style = MaterialTheme.typography.titleSmall, color = Amber, fontWeight = FontWeight.SemiBold)
                items.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = ink(0.9f)) }
            }
        }
    }
}

@Composable
private fun Section(
    title: String,
    rows: List<StatRow>,
    accent: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SheetSectionLabel(title)
        SheetCard {
            rows.forEachIndexed { i, row ->
                if (i > 0) SheetCardDivider(startInset = 18.dp)
                StatLine(row, accent)
            }
        }
    }
}

@Composable
private fun StatLine(
    row: StatRow,
    accent: Color,
) {
    val dot =
        when (row.state) {
            StatState.ON -> accent
            StatState.WARN -> Amber
            StatState.OFF -> ink(0.25f)
            StatState.INFO -> Color.Transparent
        }
    val valueColor =
        when (row.state) {
            StatState.WARN -> Amber
            StatState.OFF -> ink(0.45f)
            else -> ink(0.9f)
        }
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 6.dp).size(6.dp).clip(CircleShape).background(dot))
        Text(
            row.label,
            style = MaterialTheme.typography.bodyMedium,
            color = ink(0.6f),
            modifier = Modifier.padding(start = 10.dp).weight(0.42f),
        )
        Text(
            row.value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.58f),
        )
    }
}
