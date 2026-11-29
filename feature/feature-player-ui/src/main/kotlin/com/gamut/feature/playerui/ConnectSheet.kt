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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.SheetBadge
import com.gamut.core.designsystem.SheetCard
import com.gamut.core.designsystem.SheetCardDivider
import com.gamut.core.designsystem.SheetHeader
import com.gamut.core.designsystem.SheetPrimaryButton
import com.gamut.core.designsystem.SheetSectionLabel
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.sheetContent

data class OutputDevice(
    val id: Int,
    val name: String,
    val isBluetooth: Boolean,
    val isActive: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectSheet(
    @Suppress("UNUSED_PARAMETER") accent: Color,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val btOn = rememberBluetoothEnabled()
    val devices = rememberOutputDevices()
    val connectedBt = devices.firstOrNull { it.isBluetooth }

    GamutSheet(onDismiss = onDismiss, scrollable = true) {
        Column(Modifier.sheetContent(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetHeader(
                eyebrow = "Connect",
                title =
                    when {
                        !btOn -> "Bluetooth is off"
                        connectedBt != null -> connectedBt.name
                        else -> "Bluetooth is on"
                    },
                subtitle =
                    when {
                        !btOn -> "Turn it on to play on headphones or speakers"
                        connectedBt != null -> "Connected"
                        else -> "No Bluetooth device connected"
                    },
                card = true,
                leading = {
                    SheetBadge(
                        when {
                            !btOn -> TablerIcons.BluetoothOff
                            connectedBt != null -> TablerIcons.BluetoothConnected
                            else -> TablerIcons.Bluetooth
                        },
                        size = 52.dp,
                        fill = ink(if (connectedBt != null) 0.2f else 0.1f),
                    )
                },
            )
            if (devices.isNotEmpty()) {
                SheetSectionLabel("Play on")
                SheetCard {
                    devices.forEachIndexed { i, d ->
                        if (i > 0) SheetCardDivider()
                        DeviceRow(d)
                    }
                }
            }
            SheetPrimaryButton(
                text = "Find Bluetooth devices",
                icon = TablerIcons.Bluetooth,
                onClick = {
                    val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                },
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun DeviceRow(d: OutputDevice) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SheetBadge(
            if (d.isBluetooth) TablerIcons.BluetoothConnected else TablerIcons.Devices,
            fill = ink(if (d.isActive) 0.2f else 0.1f),
            tint = ink(if (d.isActive) 1f else 0.75f),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                d.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (d.isActive) FontWeight.SemiBold else FontWeight.Normal,
                color = ink(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (d.isActive) {
                Text("Playing here", style = MaterialTheme.typography.bodySmall, color = ink(0.6f))
            }
        }
        if (d.isActive) SheetBadge(TablerIcons.Check, size = 30.dp, fill = ink(0.2f))
    }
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

private fun AudioDeviceInfo.label(): String =
    when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "This phone"
        else -> productName?.toString()?.takeIf { it.isNotBlank() } ?: "Audio device"
    }
