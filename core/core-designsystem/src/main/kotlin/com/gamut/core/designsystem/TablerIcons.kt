package com.gamut.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

object TablerIcons {
    private fun icon(name: String, vararg paths: String, filled: Boolean = false): ImageVector {
        val builder = ImageVector.Builder("TablerIcons.$name", 24.dp, 24.dp, 24f, 24f)
        for (d in paths) {
            builder.addPath(
                PathParser().parsePathString(d).toNodes(),
                fill = if (filled) SolidColor(Color.Black) else null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return builder.build()
    }

    val Play: ImageVector by lazy { icon("Play", "M7 4v16l13 -8l-13 -8Z", filled = true) }
    val Pause: ImageVector by lazy { icon("Pause", "M6 6a1 1 0 0 1 1 -1h2a1 1 0 0 1 1 1v12a1 1 0 0 1 -1 1h-2a1 1 0 0 1 -1 -1l0 -12", "M14 6a1 1 0 0 1 1 -1h2a1 1 0 0 1 1 1v12a1 1 0 0 1 -1 1h-2a1 1 0 0 1 -1 -1l0 -12") }
    val TrackPrev: ImageVector by lazy { icon("TrackPrev", "M21 5v14l-8 -7l8 -7Z", "M10 5v14l-8 -7l8 -7Z", filled = true) }
    val TrackNext: ImageVector by lazy { icon("TrackNext", "M3 5v14l8 -7l-8 -7Z", "M14 5v14l8 -7l-8 -7Z", filled = true) }
    val Shuffle: ImageVector by lazy { icon("Shuffle", "M18 4l3 3l-3 3", "M18 20l3 -3l-3 -3", "M3 7h3a5 5 0 0 1 5 5a5 5 0 0 0 5 5h5", "M21 7h-5a4.978 4.978 0 0 0 -3 1m-4 8a4.984 4.984 0 0 1 -3 1h-3") }
    val Repeat: ImageVector by lazy { icon("Repeat", "M4 12v-3a3 3 0 0 1 3 -3h13m-3 -3l3 3l-3 3", "M20 12v3a3 3 0 0 1 -3 3h-13m3 3l-3 -3l3 -3") }
    val RepeatOne: ImageVector by lazy { icon("RepeatOne", "M4 12v-3a3 3 0 0 1 3 -3h13m-3 -3l3 3l-3 3", "M20 12v3a3 3 0 0 1 -3 3h-13m3 3l-3 -3l3 -3", "M11 11l1 -1v4") }
    val Playlist: ImageVector by lazy { icon("Playlist", "M11 17a3 3 0 1 0 6 0a3 3 0 1 0 -6 0", "M17 17v-13h4", "M13 5h-10", "M3 9l10 0", "M9 13h-6") }
    val ListPlus: ImageVector by lazy { icon("ListPlus", "M19 8h-14", "M5 12h9", "M11 16h-6", "M15 16h6", "M18 13v6") }
    val Heart: ImageVector by lazy { icon("Heart", "M19.5 12.572l-7.5 7.428l-7.5 -7.428a5 5 0 1 1 7.5 -6.566a5 5 0 1 1 7.5 6.572") }
    val Share: ImageVector by lazy { icon("Share", "M3 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0", "M15 6a3 3 0 1 0 6 0a3 3 0 1 0 -6 0", "M15 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0", "M8.7 10.7l6.6 -3.4", "M8.7 13.3l6.6 3.4") }
    val MagicWand: ImageVector by lazy { icon("MagicWand", "M6 21l15 -15l-3 -3l-15 15l3 3", "M15 6l3 3", "M9 3a2 2 0 0 0 2 2a2 2 0 0 0 -2 2a2 2 0 0 0 -2 -2a2 2 0 0 0 2 -2", "M19 13a2 2 0 0 0 2 2a2 2 0 0 0 -2 2a2 2 0 0 0 -2 -2a2 2 0 0 0 2 -2") }
    val MoreVertical: ImageVector by lazy { icon("MoreVertical", "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0", "M11 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0", "M11 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0") }
    val ChevronDown: ImageVector by lazy { icon("ChevronDown", "M6 9l6 6l6 -6") }
    val Close: ImageVector by lazy { icon("Close", "M18 6l-12 12", "M6 6l12 12") }
    val Check: ImageVector by lazy { icon("Check", "M5 12l5 5l10 -10") }
    val Info: ImageVector by lazy { icon("Info", "M3 12a9 9 0 1 0 18 0a9 9 0 0 0 -18 0", "M12 9h.01", "M11 12h1v4h1") }
    val VolumeOff: ImageVector by lazy { icon("VolumeOff", "M6 15h-2a1 1 0 0 1 -1 -1v-4a1 1 0 0 1 1 -1h2l3.5 -4.5a.8 .8 0 0 1 1.5 .5v14a.8 .8 0 0 1 -1.5 .5l-3.5 -4.5", "M16 10l4 4m0 -4l-4 4") }
    val VolumeLow: ImageVector by lazy { icon("VolumeLow", "M15 8a5 5 0 0 1 0 8", "M6 15h-2a1 1 0 0 1 -1 -1v-4a1 1 0 0 1 1 -1h2l3.5 -4.5a.8 .8 0 0 1 1.5 .5v14a.8 .8 0 0 1 -1.5 .5l-3.5 -4.5") }
    val VolumeHigh: ImageVector by lazy { icon("VolumeHigh", "M15 8a5 5 0 0 1 0 8", "M17.7 5a9 9 0 0 1 0 14", "M6 15h-2a1 1 0 0 1 -1 -1v-4a1 1 0 0 1 1 -1h2l3.5 -4.5a.8 .8 0 0 1 1.5 .5v14a.8 .8 0 0 1 -1.5 .5l-3.5 -4.5") }
    val MusicNote: ImageVector by lazy { icon("MusicNote", "M3 17a3 3 0 1 0 6 0a3 3 0 0 0 -6 0", "M13 17a3 3 0 1 0 6 0a3 3 0 0 0 -6 0", "M9 17v-13h10v13", "M9 8h10") }
    val Microphone: ImageVector by lazy { icon("Microphone", "M15 12.9a5 5 0 1 0 -3.902 -3.9", "M15 12.9l-3.902 -3.899l-7.513 8.584a2 2 0 1 0 2.827 2.83l8.588 -7.515") }
    val Video: ImageVector by lazy { icon("Video", "M15 10l4.553 -2.276a1 1 0 0 1 1.447 .894v6.764a1 1 0 0 1 -1.447 .894l-4.553 -2.276v-4", "M3 8a2 2 0 0 1 2 -2h8a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-8a2 2 0 0 1 -2 -2l0 -8") }
    val CircleUser: ImageVector by lazy { icon("CircleUser", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0", "M9 10a3 3 0 1 0 6 0a3 3 0 1 0 -6 0", "M6.168 18.849a4 4 0 0 1 3.832 -2.849h4a4 4 0 0 1 3.834 2.855") }
    val Timer: ImageVector by lazy { icon("Timer", "M5 13a7 7 0 1 0 14 0a7 7 0 0 0 -14 0", "M14.5 10.5l-2.5 2.5", "M17 8l1 -1", "M14 3h-4") }
    val SquareArrowUp: ImageVector by lazy { icon("SquareArrowUp", "M16 12l-4 -4l-4 4", "M12 16v-8", "M3 5a2 2 0 0 1 2 -2h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14") }
    val Equalizer: ImageVector by lazy { icon("Equalizer", "M4 10a2 2 0 1 0 4 0a2 2 0 0 0 -4 0", "M6 4v4", "M6 12v8", "M10 16a2 2 0 1 0 4 0a2 2 0 0 0 -4 0", "M12 4v10", "M12 18v2", "M16 7a2 2 0 1 0 4 0a2 2 0 0 0 -4 0", "M18 4v1", "M18 9v11") }
    val Bluetooth: ImageVector by lazy { icon("Bluetooth", "M7 8l10 8l-5 4l0 -16l5 4l-10 8") }
    val BluetoothConnected: ImageVector by lazy { icon("BluetoothConnected", "M7 8l10 8l-5 4l0 -16l5 4l-10 8", "M4 12l1 0", "M18 12l1 0") }
    val BluetoothOff: ImageVector by lazy { icon("BluetoothOff", "M3 3l18 18", "M16.438 16.45l-4.438 3.55v-8m0 -4v-4l5 4l-2.776 2.22m-2.222 1.779l-5 4") }
    val Devices: ImageVector by lazy { icon("Devices", "M13 9a1 1 0 0 1 1 -1h6a1 1 0 0 1 1 1v10a1 1 0 0 1 -1 1h-6a1 1 0 0 1 -1 -1v-10", "M18 8v-3a1 1 0 0 0 -1 -1h-13a1 1 0 0 0 -1 1v12a1 1 0 0 0 1 1h9", "M16 9h2") }
    val Vinyl: ImageVector by lazy { icon("Vinyl", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0", "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0", "M7 12a5 5 0 0 1 5 -5", "M12 17a5 5 0 0 0 5 -5") }
    val Headphones: ImageVector by lazy { icon("Headphones", "M4 15a2 2 0 0 1 2 -2h1a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-1a2 2 0 0 1 -2 -2l0 -3", "M15 15a2 2 0 0 1 2 -2h1a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-1a2 2 0 0 1 -2 -2l0 -3", "M4 15v-3a8 8 0 0 1 16 0v3") }
    val Waveform: ImageVector by lazy { icon("Waveform", "M21 12h-2c-.894 0 -1.662 -.857 -1.761 -2c-.296 -3.45 -.749 -6 -2.749 -6s-2.5 3.582 -2.5 8s-.5 8 -2.5 8s-2.452 -2.547 -2.749 -6c-.1 -1.147 -.867 -2 -1.763 -2h-2") }
    val Box: ImageVector by lazy { icon("Box", "M12 3l8 4.5l0 9l-8 4.5l-8 -4.5l0 -9l8 -4.5", "M12 12l8 -4.5", "M12 12l0 9", "M12 12l-8 -4.5") }
    val Expand: ImageVector by lazy { icon("Expand", "M16 4l4 0l0 4", "M14 10l6 -6", "M8 20l-4 0l0 -4", "M4 20l6 -6", "M16 20l4 0l0 -4", "M14 14l6 6", "M8 4l-4 0l0 4", "M4 4l6 6") }
    val Collapse: ImageVector by lazy { icon("Collapse", "M5 9l4 0l0 -4", "M3 3l6 6", "M5 15l4 0l0 4", "M3 21l6 -6", "M19 9l-4 0l0 -4", "M15 9l6 -6", "M19 15l-4 0l0 4", "M15 15l6 6") }
    val HeartFilled: ImageVector by lazy { icon("HeartFilled", "M19.5 12.572l-7.5 7.428l-7.5 -7.428a5 5 0 1 1 7.5 -6.566a5 5 0 1 1 7.5 6.572Z", filled = true) }
}
