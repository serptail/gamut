package com.gamut.feature.playerui

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.LocalCoverPalette
import com.gamut.core.designsystem.NowPlayingBars
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.sheetContent

enum class OutputKind { Phone, Bluetooth, Wired, Usb, Hdmi }

data class OutputDevice(
    val id: Int,
    val name: String,
    val isBluetooth: Boolean,
    val isActive: Boolean,
    val kind: OutputKind = if (isBluetooth) OutputKind.Bluetooth else OutputKind.Wired,
)

private enum class Route { Off, Ready, Connected }

private val RowShape = RoundedCornerShape(16.dp)
private val PillShape = RoundedCornerShape(50)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectSheet(
    @Suppress("UNUSED_PARAMETER") accent: Color,
    onDismiss: () -> Unit,
    isPlaying: Boolean = false,
) {
    val context = LocalContext.current
    val btOn = rememberBluetoothEnabled()
    val devices = rememberOutputDevices()
    val connectedBt = devices.firstOrNull { it.isBluetooth }
    val active = devices.firstOrNull { it.isActive }
    val others = devices.filter { it.id != active?.id }
    val route =
        when {
            !btOn -> Route.Off
            connectedBt != null -> Route.Connected
            else -> Route.Ready
        }
    val openBluetoothSettings = {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
        Unit
    }

    GamutSheet(onDismiss = onDismiss, scrollable = true) {
        Column(Modifier.sheetContent()) {
            Text(
                "Connect to a device",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = ink(),
                modifier = Modifier.padding(start = 8.dp, top = 4.dp),
            )
            Spacer(Modifier.height(18.dp))

            SectionTitle("Current device")
            if (active != null) {
                CurrentDevice(active, isPlaying)
            } else {
                Text(
                    "No output",
                    style = MaterialTheme.typography.bodyLarge,
                    color = ink(0.6f),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                )
            }

            if (route == Route.Off) {
                Spacer(Modifier.height(8.dp))
                BluetoothOffRow(onTurnOn = openBluetoothSettings)
            }

            if (others.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                SectionTitle("Other devices")
                Column(Modifier.fillMaxWidth().animateContentSize()) {
                    others.forEach { d -> key(d.id) { DeviceRow(d) } }
                }
            }

            Spacer(Modifier.height(24.dp))
            OutlinedAction(
                text = if (route == Route.Off) "Turn on Bluetooth" else "Connect a Bluetooth device",
                icon = if (route == Route.Off) TablerIcons.BluetoothOff else TablerIcons.Bluetooth,
                onClick = openBluetoothSettings,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Android picks the output for you. Connect a device and sound moves to it.",
                style = MaterialTheme.typography.bodySmall,
                color = ink(0.45f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = ink(0.6f),
        modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
    )
}

@Composable
private fun CurrentDevice(
    d: OutputDevice,
    isPlaying: Boolean,
) {
    val accent = LocalCoverPalette.current.accent
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(d.kind.icon(), contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                d.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                d.kind.label() + if (isPlaying) " \u00B7 Playing" else "",
                style = MaterialTheme.typography.bodySmall,
                color = ink(0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isPlaying) {
            Spacer(Modifier.width(12.dp))
            NowPlayingBars(color = accent)
        }
    }
}

@Composable
private fun DeviceRow(d: OutputDevice) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(d.kind.icon(), contentDescription = null, tint = ink(0.75f), modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                d.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = ink(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(d.kind.label(), style = MaterialTheme.typography.bodySmall, color = ink(0.55f), maxLines = 1)
        }
    }
}

@Composable
private fun BluetoothOffRow(onTurnOn: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(ink(0.06f))
            .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(TablerIcons.BluetoothOff, contentDescription = null, tint = ink(0.7f), modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Bluetooth is off", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = ink())
            Text("Turn it on to use headphones and speakers", style = MaterialTheme.typography.bodySmall, color = ink(0.55f))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            "Turn on",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = LocalCoverPalette.current.base,
            modifier =
                Modifier
                    .clip(PillShape)
                    .background(ink())
                    .bounceClickable(focusShape = PillShape, onClick = onTurnOn)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun OutlinedAction(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(PillShape)
            .border(1.dp, ink(0.28f), PillShape)
            .bounceClickable(focusShape = PillShape, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = ink(), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = ink())
    }
}

private fun OutputKind.icon(): ImageVector =
    when (this) {
        OutputKind.Phone -> TablerIcons.DeviceMobile
        OutputKind.Bluetooth -> TablerIcons.BluetoothConnected
        OutputKind.Wired -> TablerIcons.Headphones
        OutputKind.Usb -> TablerIcons.Usb
        OutputKind.Hdmi -> TablerIcons.DeviceTv
    }

private fun OutputKind.label(): String =
    when (this) {
        OutputKind.Phone -> "Built-in speaker"
        OutputKind.Bluetooth -> "Bluetooth"
        OutputKind.Wired -> "Wired"
        OutputKind.Usb -> "USB audio"
        OutputKind.Hdmi -> "HDMI"
    }

@Composable
fun rememberBluetoothEnabled(): Boolean {
    val context = LocalContext.current

    fun read(): Boolean = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter?.isEnabled == true
    var enabled by remember { mutableStateOf(read()) }
    DisposableEffect(context) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    c: Context?,
                    i: Intent?,
                ) {
                    enabled = i?.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1) == BluetoothAdapter.STATE_ON
                }
            }
        context.registerReceiver(receiver, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED))
        enabled = read()
        onDispose { context.unregisterReceiver(receiver) }
    }
    return enabled
}

@Composable
fun rememberOutputDevices(): List<OutputDevice> {
    val context = LocalContext.current
    val am = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    fun read(): List<OutputDevice> {
        val raw = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.type in SHOWN_TYPES }
        val active = raw.minByOrNull { priority(it.type) }?.id
        return raw.sortedBy { priority(it.type) }.map {
            OutputDevice(
                id = it.id,
                name = it.label(),
                isBluetooth = it.type in BT_TYPES,
                isActive = it.id == active,
                kind = it.kind(),
            )
        }
    }
    var devices by remember { mutableStateOf(read()) }
    DisposableEffect(am) {
        val cb =
            object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>?) {
                    devices = read()
                }

                override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>?) {
                    devices = read()
                }
            }
        am.registerAudioDeviceCallback(cb, null)
        onDispose { am.unregisterAudioDeviceCallback(cb) }
    }
    return devices
}

private val BT_TYPES = setOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER)
private val SHOWN_TYPES =
    BT_TYPES +
        setOf(
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_HDMI,
        )

private fun priority(type: Int) =
    when (type) {
        in BT_TYPES -> 0
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> 2
        else -> 1
    }

private fun AudioDeviceInfo.kind(): OutputKind =
    when (type) {
        in BT_TYPES -> OutputKind.Bluetooth
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> OutputKind.Phone
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> OutputKind.Usb
        AudioDeviceInfo.TYPE_HDMI -> OutputKind.Hdmi
        else -> OutputKind.Wired
    }

private fun AudioDeviceInfo.label(): String =
    when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "This phone"
        else -> productName?.toString()?.takeIf { it.isNotBlank() } ?: "Audio device"
    }
