package com.gamut.feature.playerui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.SheetActionRow
import com.gamut.core.designsystem.SheetCard
import com.gamut.core.designsystem.SheetCardDivider
import com.gamut.core.designsystem.SheetHeader
import com.gamut.core.designsystem.SheetPill
import com.gamut.core.designsystem.SheetTile
import com.gamut.core.designsystem.SheetToggleValue
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.sheetContent
import androidx.compose.ui.unit.dp
import com.gamut.core.designsystem.SheetColumns
import com.gamut.core.designsystem.SheetTileGrid

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerOptionsSheet(
    isFavorite: Boolean,
    lyricsOn: Boolean,
    eqActive: Boolean,
    sleepActive: Boolean,
    onShare: () -> Unit,
    onToggleLyrics: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onGoToArtist: () -> Unit,
    onGoToAlbum: (() -> Unit)? = null,
    onEqualizer: () -> Unit,
    onSleepTimer: () -> Unit,
    onStats: () -> Unit,
    onComments: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    translation: String,
    onTranslate: (() -> Unit)?,
    videoSupported: Boolean = false,
    videoOn: Boolean = false,
    onToggleVideo: () -> Unit = {},
    onUpgradeQuality: (() -> Unit)? = null,
    upgradeStatus: String? = null,
    onDownload: (() -> Unit)? = null,
    downloadStatus: String? = null,
    onCast: (() -> Unit)? = null,
    castStatus: String? = null,
    removableFrom: List<PlaylistPickerItem> = emptyList(),
    onRemoveFrom: (PlaylistPickerItem) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") accent: Color = MaterialTheme.colorScheme.primary,
) {
    val tiles =
        buildList {
            add(OptionTile(TablerIcons.Microphone, "Lyrics", lyricsOn, onToggleLyrics))
            if (videoSupported) add(OptionTile(TablerIcons.Video, "Music video", videoOn, onToggleVideo))
            add(OptionTile(TablerIcons.Timer, "Sleep timer", sleepActive, onSleepTimer))
            add(OptionTile(TablerIcons.Equalizer, "Equalizer", eqActive, onEqualizer))
        }
    GamutSheet(onDismiss = onDismiss) {
        SheetColumns(Modifier.sheetContent().verticalScroll(rememberScrollState()), start = {
            SheetHeader("Options")
            if (onUpgradeQuality != null || onDownload != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (onUpgradeQuality != null) {
                        SheetPill(TablerIcons.RippleUp, "Upgrade quality", onUpgradeQuality, Modifier.weight(1f), status = upgradeStatus)
                    }
                    if (onDownload != null) {
                        SheetPill(TablerIcons.Download, "Download", onDownload, Modifier.weight(1f), status = downloadStatus)
                    }
                }
            }
            SheetTileGrid(tiles, columns = 2) { t, tileModifier ->
                SheetTile(
                    icon = t.icon,
                    label = t.label,
                    onClick = t.onClick,
                    modifier = tileModifier,
                    selected = t.on,
                    value = { SheetToggleValue(on = t.on) },
                )
            }
        }, end = {
            SheetCard {
                SheetActionRow(
                    TablerIcons.Language,
                    "Translate lyrics",
                    { onTranslate?.invoke() },
                    subtitle = translation,
                    enabled = onTranslate != null,
                )
                SheetCardDivider()
                if (onComments != null) {
                    SheetActionRow(TablerIcons.Message, "Comments", onComments)
                    SheetCardDivider()
                }
                SheetActionRow(TablerIcons.Share, "Share", onShare)
                SheetCardDivider()
                if (onCast != null) {
                    SheetActionRow(TablerIcons.Cast, "Cast", onCast, subtitle = castStatus)
                    SheetCardDivider()
                }
                SheetActionRow(
                    TablerIcons.Heart,
                    if (isFavorite) "Remove from favorites" else "Add to favorites",
                    onToggleFavorite,
                )
                SheetCardDivider()
                SheetActionRow(TablerIcons.ListPlus, "Add to playlist", onAddToPlaylist)
                SheetCardDivider()
                removableFrom.forEach { playlist ->
                    SheetActionRow(
                        TablerIcons.Trash,
                        "Remove from playlist",
                        { onRemoveFrom(playlist) },
                        subtitle = playlist.name,
                    )
                    SheetCardDivider()
                }
                SheetActionRow(TablerIcons.CircleUser, "Go to artist", onGoToArtist)
                SheetCardDivider()
                if (onGoToAlbum != null) {
                    SheetActionRow(TablerIcons.Vinyl, "Go to album", onGoToAlbum)
                    SheetCardDivider()
                }
                SheetActionRow(TablerIcons.Info, "Stats for nerds", onStats)
            }
        })
    }
}

private data class OptionTile(
    val icon: ImageVector,
    val label: String,
    val on: Boolean,
    val onClick: () -> Unit,
)
