package com.gamut.feature.playerui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamut.core.designsystem.GamutMotion
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.ink

private val PillShape = RoundedCornerShape(50)
private val TileShape = RoundedCornerShape(32.dp)
private val GroupShape = RoundedCornerShape(30.dp)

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
    onEqualizer: () -> Unit,
    onSleepTimer: () -> Unit,
    onStats: () -> Unit,
    onDismiss: () -> Unit,
    videoSupported: Boolean = false,
    videoOn: Boolean = false,
    onToggleVideo: () -> Unit = {},
    onUpgradeQuality: (() -> Unit)? = null,
    upgradeStatus: String? = null,
    onDownload: (() -> Unit)? = null,
    downloadStatus: String? = null,
    @Suppress("UNUSED_PARAMETER") accent: Color = MaterialTheme.colorScheme.primary,
) {
    val tiles =
        buildList {
            add(Tile(TablerIcons.Microphone, "Lyrics", lyricsOn, onToggleLyrics))
            if (videoSupported) add(Tile(TablerIcons.Video, "Music video", videoOn, onToggleVideo))
            add(Tile(TablerIcons.Timer, "Sleep timer", sleepActive, onSleepTimer))
            add(Tile(TablerIcons.Equalizer, "Equalizer", eqActive, onEqualizer))
        }
    GamutSheet(onDismiss = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Options",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = ink(),
                modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 2.dp),
            )
            if (onUpgradeQuality != null || onDownload != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (onUpgradeQuality != null) {
                        ActionPill(TablerIcons.RippleUp, "Upgrade quality", upgradeStatus, onUpgradeQuality, Modifier.weight(1f))
                    }
                    if (onDownload != null) {
                        ActionPill(TablerIcons.Download, "Download", downloadStatus, onDownload, Modifier.weight(1f))
                    }
                }
            }
            tiles.chunked(2).forEach { pair ->
                Row(
                    Modifier.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pair.forEach { tile ->
                        ToggleTile(tile, Modifier.weight(1f).fillMaxHeight())
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(GroupShape).background(ink(0.06f)),
            ) {
                GroupRow(TablerIcons.Share, "Share", onShare)
                GroupDivider()
                GroupRow(
                    TablerIcons.Heart,
                    if (isFavorite) "Remove from favorites" else "Add to favorites",
                    onToggleFavorite,
                )
                GroupDivider()
                GroupRow(TablerIcons.ListPlus, "Add to playlist", onAddToPlaylist)
                GroupDivider()
                GroupRow(TablerIcons.CircleUser, "Go to artist", onGoToArtist)
                GroupDivider()
                GroupRow(TablerIcons.Info, "Stats for nerds", onStats)
            }
        }
    }
}

private data class Tile(
    val icon: ImageVector,
    val label: String,
    val on: Boolean,
    val onClick: () -> Unit,
)

@Composable
private fun ActionPill(
    icon: ImageVector,
    label: String,
    status: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .clip(PillShape)
            .background(ink(0.12f))
            .bounceClickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = ink(), modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = ink(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (status != null) {
                Text(status, style = MaterialTheme.typography.bodySmall, color = ink(0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ToggleTile(
    tile: Tile,
    modifier: Modifier = Modifier,
) {
    val fill by animateColorAsState(if (tile.on) ink(0.18f) else ink(0.06f), tween(GamutMotion.CONTENT_MS), label = "tile-fill")
    Column(
        modifier
            .clip(TileShape)
            .background(fill)
            .bounceClickable(onClick = tile.onClick)
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(ink(if (tile.on) 0.16f else 0.1f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(tile.icon, contentDescription = null, tint = ink(), modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(
            tile.label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = ink(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        ToggleValue(on = tile.on)
    }
}

@Composable
private fun GroupRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().bounceClickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(ink(0.1f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = ink(), modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = ink(), modifier = Modifier.weight(1f))
    }
}

@Composable
private fun GroupDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 68.dp).height(1.dp).background(ink(0.08f)))
}

@Composable
internal fun ToggleValue(
    on: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(50)
    val tween = tween<Color>(GamutMotion.CONTENT_MS)
    val tone by animateColorAsState(if (on) ink() else ink(0.45f), tween, label = "toggle-value-tone")
    val fill by animateColorAsState(if (on) ink(0.12f) else Color.Transparent, tween, label = "toggle-value-fill")
    val ring by animateColorAsState(if (on) ink(0.4f) else ink(0.16f), tween, label = "toggle-value-ring")
    Text(
        if (on) "ON" else "OFF",
        color = tone,
        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.8.sp,
        modifier =
            modifier
                .clip(shape)
                .background(fill)
                .border(1.dp, ring, shape)
                .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}
