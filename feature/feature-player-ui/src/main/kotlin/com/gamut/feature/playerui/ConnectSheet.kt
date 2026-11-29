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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamut.core.designsystem.GamutMotion
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.LocalCoverPalette
import com.gamut.core.designsystem.NowPlayingBars
import com.gamut.core.designsystem.SheetBadge
import com.gamut.core.designsystem.SheetPrimaryButton
import com.gamut.core.designsystem.SheetSectionLabel
import com.gamut.core.designsystem.TablerIcons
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

private fun mix(
    from: Float,
    to: Float,
    t: Float,
): Float = from + (to - from) * t

private val DeviceShape = RoundedCornerShape(24.dp)
private val HeroHeight = 176.dp
private val HeroDisc = 76.dp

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
    val route =
        when {
            !btOn -> Route.Off
            connectedBt != null -> Route.Connected
            else -> Route.Ready
        }

    GamutSheet(onDismiss = onDismiss, scrollable = true) {
        Column(Modifier.sheetContent(), horizontalAlignment = Alignment.CenterHorizontally) {
            RouteHero(route)
            Spacer(Modifier.height(6.dp))
            Text(
                if (isPlaying) "NOW PLAYING ON" else "OUTPUT",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.sp,
                color = ink(0.5f),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                active?.name ?: "No output",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = ink(),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                when (route) {
                    Route.Connected -> "Connected over Bluetooth"
                    Route.Off -> "Bluetooth is off"
                    Route.Ready -> "Bluetooth is on, nothing connected"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = ink(0.6f),
                textAlign = TextAlign.Center,
            )

            if (devices.isNotEmpty()) {
                Spacer(Modifier.height(22.dp))
                SheetSectionLabel("Play on", Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    devices.forEach { d -> key(d.id) { DeviceTile(d, isPlaying) } }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Android picks the output for you. Connect a device and sound moves to it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ink(0.45f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }

            Spacer(Modifier.height(18.dp))
            SheetPrimaryButton(
                text = if (route == Route.Off) "Turn on Bluetooth" else "Find Bluetooth devices",
                icon = if (route == Route.Off) TablerIcons.BluetoothOff else TablerIcons.Bluetooth,
                onClick = {
                    val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                },
            )
        }
    }
}

@Composable
private fun RouteHero(route: Route) {
    val icon: ImageVector =
        when (route) {
            Route.Off -> TablerIcons.BluetoothOff
            Route.Ready -> TablerIcons.Bluetooth
            Route.Connected -> TablerIcons.BluetoothConnected
        }
    val disc by animateColorAsState(
        ink(if (route == Route.Connected) 0.16f else 0.09f),
        tween(GamutMotion.CONTENT_MS * 2),
        label = "hero-disc",
    )
    Box(Modifier.fillMaxWidth().height(HeroHeight), contentAlignment = Alignment.Center) {
        RouteRings(route, Modifier.fillMaxSize())
        Box(
            Modifier.size(HeroDisc).clip(CircleShape).background(disc).border(1.dp, ink(0.14f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = icon,
                transitionSpec = {
                    (fadeIn(tween(260, delayMillis = 90)) + scaleIn(tween(260, delayMillis = 90), initialScale = 0.82f))
                        .togetherWith(fadeOut(tween(110)) + scaleOut(tween(110), targetScale = 0.82f))
                },
                label = "hero-icon",
            ) { shown ->
                Icon(
                    shown,
                    contentDescription = null,
                    tint = ink(if (route == Route.Off) 0.55f else 1f),
                    modifier = Modifier.size(34.dp),
                )
            }
        }
    }
}

@Composable
private fun RouteRings(
    route: Route,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val animate = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f }
    val inkColor = ink()
    val accent = LocalCoverPalette.current.accent
    val tint by animateColorAsState(if (route == Route.Connected) accent else inkColor, tween(500), label = "ring-tint")
    val strength by animateFloatAsState(
        when (route) {
            Route.Connected -> 1f
            Route.Ready -> 0.55f
            Route.Off -> 0f
        },
        tween(500),
        label = "ring-strength",
    )
    val phaseState: State<Float> =
        if (animate) {
            rememberInfiniteTransition(label = "connect-rings").animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(if (route == Route.Connected) 3600 else 5400, easing = LinearEasing)),
                label = "ring-phase",
            )
        } else {
            remember { mutableStateOf(0.3f) }
        }

    Canvas(modifier) {
        val phase = phaseState.value
        val minR = HeroDisc.toPx() / 2f + 1.dp.toPx()
        val maxR = size.height / 2f
        listOf(0.0f, 0.5f, 1f).forEach { f ->
            drawCircle(inkColor.copy(alpha = 0.06f), radius = mix(minR, maxR, f), center = center, style = Stroke(1.dp.toPx()))
        }
        if (strength > 0.01f) {
            for (i in 0..2) {
                val p = (phase + i / 3f) % 1f
                val travel = 1f - (1f - p) * (1f - p)
                val alpha = smooth(p / 0.14f) * (1f - smooth(p)) * 0.6f * strength
                drawCircle(
                    tint.copy(alpha = alpha.coerceIn(0f, 1f)),
                    radius = mix(minR, maxR, travel),
                    center = center,
                    style = Stroke(mix(1.75f, 1f, p).dp.toPx()),
                )
            }
        }
    }
}

private fun smooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

@Composable
private fun DeviceTile(
    d: OutputDevice,
    isPlaying: Boolean,
) {
    val fill by animateColorAsState(ink(if (d.isActive) 0.12f else 0.05f), tween(GamutMotion.CONTENT_MS), label = "device-fill")
    val edge by animateColorAsState(if (d.isActive) ink(0.22f) else Color.Transparent, tween(GamutMotion.CONTENT_MS), label = "device-edge")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(DeviceShape)
            .background(fill)
            .border(1.dp, edge, DeviceShape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SheetBadge(d.kind.icon(), size = 40.dp, tint = ink(if (d.isActive) 1f else 0.7f))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                d.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (d.isActive) FontWeight.SemiBold else FontWeight.Medium,
                color = ink(if (d.isActive) 1f else 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(d.kind.label(), style = MaterialTheme.typography.bodySmall, color = ink(0.55f), maxLines = 1)
        }
        if (d.isActive) {
            Spacer(Modifier.width(10.dp))
            if (isPlaying) {
                NowPlayingBars(color = ink())
            } else {
                Icon(TablerIcons.Check, contentDescription = null, tint = ink(0.8f), modifier = Modifier.size(20.dp))
            }
        }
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
