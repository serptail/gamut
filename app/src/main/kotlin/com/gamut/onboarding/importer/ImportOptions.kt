package com.gamut.onboarding.importer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamut.core.designsystem.LocalCoverPalette
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.ink

@Composable
internal fun ImportOptionsLabel(text: String) {
    Spacer(Modifier.height(18.dp))
    Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = ink(0.6f))
}

@Composable
internal fun ImportOption(
    icon: ImageVector,
    title: String,
    detail: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(18.dp)
    Spacer(Modifier.height(10.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ink(0.08f))
            .border(1.dp, ink(0.16f), shape)
            .bounceClickable(enabled = enabled, onClick = onClick, focusShape = shape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = LocalCoverPalette.current.accent, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = ink(if (enabled) 1f else 0.5f))
            Text(detail, style = MaterialTheme.typography.bodySmall, color = ink(0.6f))
        }
        Spacer(Modifier.width(8.dp))
        Icon(TablerIcons.ChevronRight, contentDescription = null, tint = ink(0.5f), modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun YouTubeAccountOption(
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    ImportOptionsLabel("Or use your account")
    ImportOption(
        TablerIcons.CircleUser,
        "Sign in to YouTube Music",
        "Import your library, including liked songs and private playlists",
        onClick,
        enabled,
    )
}

@Composable
internal fun SpotifyDataOptions(
    onChooseFiles: () -> Unit,
    onGetData: () -> Unit,
    enabled: Boolean = true,
) {
    ImportOptionsLabel("Or import liked songs and private playlists")
    ImportOption(
        TablerIcons.Download,
        "Choose your Spotify data files",
        "Pick the .zip, .json or .csv files you downloaded",
        onChooseFiles,
        enabled,
    )
    ImportOption(TablerIcons.World, "Don\u2019t have them yet?", "Request your data from Spotify. It can take a few days.", onGetData)
}
