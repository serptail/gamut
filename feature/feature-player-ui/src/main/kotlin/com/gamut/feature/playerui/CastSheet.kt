package com.gamut.feature.playerui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamut.core.cast.CastController
import com.gamut.core.cast.CastDevice
import com.gamut.core.cast.CastState
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.ink
import kotlinx.coroutines.delay

private const val SearchGiveUpMs = 4_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastSheet(
    accent: Color,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val cast = remember { CastController.get(context) }
    val castState by cast.state.collectAsStateWithLifecycle()
    val devices by cast.devices.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var gaveUp by remember { mutableStateOf(false) }

    DisposableEffect(cast) {
        cast.ensureInitialized()
        cast.startDiscovery()
        onDispose { cast.stopDiscovery() }
    }
    LaunchedEffect(devices.isEmpty()) {
        gaveUp = false
        if (devices.isEmpty()) {
            delay(SearchGiveUpMs)
            gaveUp = true
        }
    }

    val connected = castState as? CastState.Connected
    val connecting = castState as? CastState.Connecting

    GamutSheet(onDismiss = onDismiss, sheetState = sheetState) {
        Text(
            "Cast",
            style = MaterialTheme.typography.titleLarge,
            color = ink(),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(ink(0.06f))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                TablerIcons.Cast,
                null,
                tint = if (connected != null) accent else ink(0.9f),
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        connected != null -> "Connected"
                        connecting != null -> "Connecting\u2026"
                        castState is CastState.Unavailable -> "Cast is not available"
                        else -> "Not connected"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = ink(),
                )
                Text(
                    when {
                        connected != null -> connected.deviceName
                        connecting != null -> connecting.deviceName ?: "Waiting for the device"
                        castState is CastState.Unavailable -> "This device has no Google Play services"
                        else -> "Pick a device to play on"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ink(0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (connected != null || connecting != null) {
                Spacer(Modifier.width(12.dp))
                Text(
                    "Disconnect",
                    style = MaterialTheme.typography.labelLarge,
                    color = ink(),
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, ink(0.3f), RoundedCornerShape(50))
                            .bounceClickable { cast.disconnect() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }

        if (connected != null) {
            var dragging by remember { mutableStateOf<Float?>(null) }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(TablerIcons.VolumeLow, null, tint = ink(0.7f), modifier = Modifier.size(22.dp))
                Slider(
                    value = dragging ?: connected.volume,
                    onValueChange = {
                        dragging = it
                        cast.setVolume(it)
                    },
                    onValueChangeFinished = { dragging = null },
                    colors =
                        SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = ink(0.15f),
                        ),
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
                Icon(TablerIcons.VolumeHigh, null, tint = ink(0.7f), modifier = Modifier.size(22.dp))
            }
        }

        if (castState !is CastState.Unavailable) {
            if (devices.isEmpty()) {
                SearchingRow(searching = !gaveUp)
            } else {
                LazyColumn(Modifier.weight(1f, fill = false), contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(devices, key = { it.id }) { device ->
                        DeviceRow(device = device, accent = accent, onClick = { cast.connect(device.id) })
                    }
                }
            }
            Text(
                "Your phone and the device need to be on the same Wi-Fi network.",
                style = MaterialTheme.typography.bodySmall,
                color = ink(0.5f),
                modifier =
                    Modifier
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                        .navigationBarsPadding(),
            )
        } else {
            Box(Modifier.navigationBarsPadding().padding(bottom = 16.dp))
        }
    }
}

@Composable
private fun SearchingRow(searching: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (searching) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = ink(0.6f))
            Spacer(Modifier.width(16.dp))
        }
        Text(
            if (searching) "Looking for devices\u2026" else "No Cast devices found",
            style = MaterialTheme.typography.bodyLarge,
            color = ink(0.7f),
        )
    }
}

@Composable
private fun DeviceRow(
    device: CastDevice,
    accent: Color,
    onClick: () -> Unit,
) {
    val busy = device.selected || device.connecting
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (busy) Modifier else Modifier.bounceClickable(onClick = onClick))
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            TablerIcons.Devices,
            null,
            tint = if (device.selected) accent else ink(0.75f),
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                device.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (device.selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (device.selected) accent else ink(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle =
                when {
                    device.connecting -> "Connecting\u2026"
                    device.selected -> "Playing here"
                    else -> device.description
                }
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ink(0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (device.connecting) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = accent)
        } else if (device.selected) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(accent))
        }
    }
}
