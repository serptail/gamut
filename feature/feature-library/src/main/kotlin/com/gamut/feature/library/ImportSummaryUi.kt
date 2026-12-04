package com.gamut.feature.library

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamut.core.designsystem.bounceOnTouch
import com.gamut.core.designsystem.ink

data class MissingSongUi(
    val title: String,
    val artist: String,
    val playlist: String? = null,
    val unchecked: Boolean = false,
)

data class ImportSummaryUi(
    val source: ImportSourceUi?,
    val requested: Int,
    val added: Int,
    val missing: List<MissingSongUi>,
    val repeated: Int = 0,
    val unavailable: Int = 0,
)

private const val MISSING_LIST_LIMIT = 80

@Composable
fun MissingSongsList(
    missing: List<MissingSongUi>,
    modifier: Modifier = Modifier,
    showPlaylist: Boolean = true,
) {
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        missing.take(MISSING_LIST_LIMIT).forEach { song ->
            Column {
                Text(
                    song.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ink(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = listOfNotNull(song.artist.ifBlank { null }, song.playlist.takeIf { showPlaylist }).joinToString(" \u00B7 ")
                if (sub.isNotEmpty()) {
                    Text(
                        sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = ink(0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (missing.size > MISSING_LIST_LIMIT) {
            Text(
                "and ${missing.size - MISSING_LIST_LIMIT} more",
                style = MaterialTheme.typography.bodySmall,
                color = ink(0.55f),
            )
        }
    }
}

@Composable
fun ImportSummaryCard(
    summary: ImportSummaryUi,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val failed = summary.missing.size
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(ink(0.08f))
            .animateContentSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            sourceIcon(summary.source)?.let {
                Icon(painterResource(it), null, tint = ink(0.85f), modifier = Modifier.padding(end = 12.dp).size(24.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (failed == 0) "Imported all ${summary.added} songs" else "Imported ${summary.added} of ${summary.requested} songs",
                    style = MaterialTheme.typography.titleSmall,
                    color = ink(),
                )
                Text(
                    buildString {
                        append(summary.source?.label()?.let { "From $it. " } ?: "")
                        val unchecked = summary.missing.count { it.unchecked }
                        val notFound = failed - unchecked
                        append(
                            when (notFound) {
                                0 -> if (unchecked == 0) "Everything was found. " else ""
                                1 -> "1 song wasn\u2019t found. "
                                else -> "$notFound songs weren\u2019t found. "
                            },
                        )
                        if (unchecked > 0) append("$unchecked couldn\u2019t be checked, so try importing again. ")
                        if (summary.repeated > 0) append("${summary.repeated} repeats skipped. ")
                        if (summary.unavailable > 0) append("${summary.unavailable} unavailable at the source.")
                    }.trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = ink(0.6f),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (expanded && failed > 0) {
            Column(Modifier.padding(top = 12.dp)) { MissingSongsList(summary.missing, showPlaylist = false) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
            if (failed > 0) {
                TextButton(onClick = { expanded = !expanded }, modifier = Modifier.bounceOnTouch()) {
                    Text(if (expanded) "Hide" else "See which", color = ink())
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.bounceOnTouch()) { Text("Dismiss", color = ink()) }
        }
    }
}

private fun sourceIcon(source: ImportSourceUi?): Int? =
    when (source) {
        ImportSourceUi.Spotify -> R.drawable.ic_spotify_mono
        ImportSourceUi.YouTubeMusic -> R.drawable.ic_ytmusic_mono
        ImportSourceUi.AppleMusic -> R.drawable.ic_applemusic_mono
        ImportSourceUi.Deezer -> R.drawable.ic_deezer_mono
        null -> null
    }

private fun ImportSourceUi.label(): String =
    when (this) {
        ImportSourceUi.Spotify -> "Spotify"
        ImportSourceUi.YouTubeMusic -> "YouTube Music"
        ImportSourceUi.AppleMusic -> "Apple Music"
        ImportSourceUi.Deezer -> "Deezer"
    }
