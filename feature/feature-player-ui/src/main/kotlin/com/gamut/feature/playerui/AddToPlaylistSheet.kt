package com.gamut.feature.playerui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.SheetAddedMark
import com.gamut.core.designsystem.SheetCoverRow
import com.gamut.core.designsystem.SheetCreateRow
import com.gamut.core.designsystem.SheetEmpty
import com.gamut.core.designsystem.SheetHeader
import com.gamut.core.designsystem.TablerIcons
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import com.gamut.core.designsystem.rememberListColumns
import androidx.compose.foundation.lazy.grid.items

data class PlaylistPickerItem(
    val id: String,
    val name: String,
    val coverUrl: String?,
    val trackCount: Int? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddToPlaylistSheet(
    playlists: List<PlaylistPickerItem>,
    alreadyIn: Set<String>,
    onPick: (PlaylistPickerItem) -> Unit,
    onRemove: (PlaylistPickerItem) -> Unit,
    onDismiss: () -> Unit,
    onCreate: ((String) -> Unit)? = null,
) {
    GamutSheet(onDismiss = onDismiss) {
        if (playlists.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SheetHeader("Add to playlist")
                SheetEmpty(
                    icon = TablerIcons.Playlist,
                    title = "No playlists yet",
                    body = if (onCreate != null) "Make one and this song goes straight in." else "Create a playlist in your library first.",
                )
                if (onCreate != null) SheetCreateRow("Create playlist", "Playlist name", onCreate)
            }
            return@GamutSheet
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(rememberListColumns()),
            modifier = Modifier.navigationBarsPadding().imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                val inCount = playlists.count { it.id in alreadyIn }
                SheetHeader(
                    title = "Add to playlist",
                    subtitle = if (inCount > 0) "In $inCount of ${playlists.size}" else "${playlists.size} playlists",
                )
            }
            if (onCreate != null) item(span = { GridItemSpan(maxLineSpan) }) { SheetCreateRow("Create playlist", "Playlist name", onCreate) }
            items(playlists, key = { it.id }) { playlist ->
                val added = playlist.id in alreadyIn
                SheetCoverRow(
                    title = playlist.name,
                    subtitle = playlist.trackCount?.let { n -> if (n == 1) "1 song" else "$n songs" },
                    coverUrl = playlist.coverUrl,
                    selected = added,
                    fallbackIcon = TablerIcons.Playlist,
                    onClick = { if (added) onRemove(playlist) else onPick(playlist) },
                    trailing = { SheetAddedMark(added) },
                )
            }
        }
    }
}
