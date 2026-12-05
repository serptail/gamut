package com.gamut.feature.playerui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.SheetActionRow
import com.gamut.core.designsystem.SheetCard
import com.gamut.core.designsystem.SheetCardDivider
import com.gamut.core.designsystem.SheetCover
import com.gamut.core.designsystem.SheetField
import com.gamut.core.designsystem.SheetHeader
import com.gamut.core.designsystem.SheetPill
import com.gamut.core.designsystem.SheetSectionLabel
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.sheetContent
import com.gamut.core.designsystem.softResize
import com.gamut.core.model.Playlist
import com.gamut.core.model.Track
import com.gamut.core.designsystem.SheetColumns

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackActionsSheet(
    track: Track,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: (Playlist) -> Unit,
    onCreatePlaylist: (String) -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val submitNew = {
        if (name.isNotBlank()) {
            onCreatePlaylist(name.trim())
            onDismiss()
        }
    }

    GamutSheet(onDismiss = onDismiss, scrollable = true) {
        SheetColumns(Modifier.sheetContent(), start = {
            SheetHeader(
                title = track.title,
                subtitle = track.artist,
                card = true,
                leading = { SheetCover(track.albumArtUrl, size = 64.dp) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetPill(
                    TablerIcons.ArrowRight,
                    "Play next",
                    { onPlayNext(); onDismiss() },
                    Modifier.weight(1f),
                )
                SheetPill(
                    TablerIcons.Playlist,
                    "Add to queue",
                    { onAddToQueue(); onDismiss() },
                    Modifier.weight(1f),
                )
            }
        }, end = {
            SheetSectionLabel("Add to playlist")
            SheetCard(Modifier.softResize()) {
                if (creating) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SheetField(
                            value = name,
                            onValueChange = { name = it },
                            placeholder = "Playlist name",
                            modifier = Modifier.weight(1f),
                            onDone = { submitNew() },
                        )
                        Spacer(Modifier.width(8.dp))
                        SheetPill(TablerIcons.Check, "Create", { submitNew() }, enabled = name.isNotBlank())
                    }
                } else {
                    SheetActionRow(TablerIcons.CirclePlus, "New playlist\u2026", onClick = { creating = true })
                }
                if (playlists.isNotEmpty()) {
                    Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                        playlists.forEach { playlist ->
                            SheetCardDivider()
                            SheetActionRow(
                                icon = TablerIcons.Playlist,
                                label = playlist.name,
                                onClick = { onAddToPlaylist(playlist); onDismiss() },
                            )
                        }
                    }
                }
            }
        })
    }
}
