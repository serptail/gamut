package com.gamut.feature.playerui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamut.core.designsystem.ArtImage
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.trackArtSize
import com.gamut.core.model.Track

private val Divider: Color
    @Composable get() = playerInk(0.12f)

@Composable
internal fun PlayerSuggestions(
    track: Track,
    active: Boolean,
    load: suspend (Track) -> List<Track>,
    onPlay: (Track, List<Track>) -> Unit,
    onAddToQueue: (Track) -> Unit,
    title: String = "Up next for you",
) {
    var songs by remember(track.isrc) { mutableStateOf<List<Track>?>(null) }
    var queued by remember(track.isrc) { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(track.isrc, active) {
        if (active && songs.isNullOrEmpty()) songs = load(track)
    }
    val loaded = songs
    if (loaded != null && loaded.isEmpty()) return

    Column(Modifier.fillMaxWidth().padding(top = 32.dp)) {
        Text(title, color = playerInk(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Divider))
        if (loaded == null) {
            Text(
                "Finding songs\u2026",
                color = playerInk(0.6f),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 24.dp),
            )
            return@Column
        }
        loaded.forEach { song ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .bounceClickable(focusShape = RoundedCornerShape(8.dp)) { onPlay(song, loaded) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtImage(song.albumArtUrl, Modifier.trackArtSize(song.albumArtUrl, 52.dp).clip(RoundedCornerShape(6.dp)))
                Spacer(Modifier.width(14.dp))
                Box(Modifier.weight(1f).height(72.dp)) {
                    Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                song.title,
                                color = playerInk(),
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                song.artist,
                                color = playerInk(0.65f),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val added = song.isrc in queued
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .bounceClickable(focusShape = CircleShape) {
                                    if (!added) {
                                        onAddToQueue(song)
                                        queued = queued + song.isrc
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (added) TablerIcons.Check else TablerIcons.Plus,
                                contentDescription = if (added) "Queued" else "Add to queue",
                                tint = playerInk(),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(1.dp).background(Divider))
                }
            }
        }
    }
}
