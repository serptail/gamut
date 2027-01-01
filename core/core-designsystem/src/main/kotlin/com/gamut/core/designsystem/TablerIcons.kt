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
    val Pause: ImageVector by lazy { icon("Pause", "M6 6a1 1 0 0 1 1 -1h2a1 1 0 0 1 1 1v12a1 1 0 0 1 -1 1h-2a1 1 0 0 1 -1 -1l0 -12", "M14 6a1 1 0 0 1 1 -1h2a1 1 0 0 1 1 1v12a1 1 0 0 1 -1 1h-2a1 1 0 0 1 -1 -1l0 -12", filled = true) }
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
    val Language: ImageVector by lazy { icon("Language", "M4 5h7", "M9 3v2c0 4.418 -2.239 8 -5 8", "M5 9c0 2.144 2.952 3.908 6.7 4", "M12 20l4 -9l4 9", "M19.1 18h-6.2") }
    val Close: ImageVector by lazy { icon("Close", "M18 6l-12 12", "M6 6l12 12") }
    val Check: ImageVector by lazy { icon("Check", "M5 12l5 5l10 -10") }
    val Message: ImageVector by lazy { icon("Message", "M3 20l1.3 -3.9c-2.324 -3.437 -1.426 -7.872 2.1 -10.374c3.526 -2.501 8.59 -2.296 11.845 .48c3.255 2.777 3.695 7.266 1.029 10.501c-2.666 3.235 -7.615 4.215 -11.574 2.293l-4.7 1") }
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
    val Cast: ImageVector by lazy { icon("Cast", "M3 19l.01 0", "M7 19a4 4 0 0 0 -4 -4", "M11 19a8 8 0 0 0 -8 -8", "M15 19h3a3 3 0 0 0 3 -3v-8a3 3 0 0 0 -3 -3h-12a3 3 0 0 0 -2.8 2") }
    val BluetoothOff: ImageVector by lazy { icon("BluetoothOff", "M3 3l18 18", "M16.438 16.45l-4.438 3.55v-8m0 -4v-4l5 4l-2.776 2.22m-2.222 1.779l-5 4") }
    val Devices: ImageVector by lazy { icon("Devices", "M13 9a1 1 0 0 1 1 -1h6a1 1 0 0 1 1 1v10a1 1 0 0 1 -1 1h-6a1 1 0 0 1 -1 -1v-10", "M18 8v-3a1 1 0 0 0 -1 -1h-13a1 1 0 0 0 -1 1v12a1 1 0 0 0 1 1h9", "M16 9h2") }
    val DeviceMobile: ImageVector by lazy { icon("DeviceMobile", "M6 5a2 2 0 0 1 2 -2h8a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-8a2 2 0 0 1 -2 -2v-14", "M11 4h2", "M12 17v.01") }
    val DeviceTv: ImageVector by lazy { icon("DeviceTv", "M3 9a2 2 0 0 1 2 -2h14a2 2 0 0 1 2 2v9a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2l0 -9", "M16 3l-4 4l-4 -4") }
    val Usb: ImageVector by lazy { icon("Usb", "M10 19a2 2 0 1 0 4 0a2 2 0 1 0 -4 0", "M12 17v-11.5", "M7 10v3l5 3", "M12 14.5l5 -2v-2.5", "M16 10h2v-2h-2l0 2", "M6 9a1 1 0 1 0 2 0a1 1 0 1 0 -2 0", "M10 5.5h4l-2 -2.5l-2 2.5") }
    val Vinyl: ImageVector by lazy { icon("Vinyl", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0", "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0", "M7 12a5 5 0 0 1 5 -5", "M12 17a5 5 0 0 0 5 -5") }
    val Headphones: ImageVector by lazy { icon("Headphones", "M4 15a2 2 0 0 1 2 -2h1a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-1a2 2 0 0 1 -2 -2l0 -3", "M15 15a2 2 0 0 1 2 -2h1a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-1a2 2 0 0 1 -2 -2l0 -3", "M4 15v-3a8 8 0 0 1 16 0v3") }
    val Waveform: ImageVector by lazy { icon("Waveform", "M21 12h-2c-.894 0 -1.662 -.857 -1.761 -2c-.296 -3.45 -.749 -6 -2.749 -6s-2.5 3.582 -2.5 8s-.5 8 -2.5 8s-2.452 -2.547 -2.749 -6c-.1 -1.147 -.867 -2 -1.763 -2h-2") }
    val Box: ImageVector by lazy { icon("Box", "M12 3l8 4.5l0 9l-8 4.5l-8 -4.5l0 -9l8 -4.5", "M12 12l8 -4.5", "M12 12l0 9", "M12 12l-8 -4.5") }
    val Expand: ImageVector by lazy { icon("Expand", "M16 4l4 0l0 4", "M14 10l6 -6", "M8 20l-4 0l0 -4", "M4 20l6 -6", "M16 20l4 0l0 -4", "M14 14l6 6", "M8 4l-4 0l0 4", "M4 4l6 6") }
    val Collapse: ImageVector by lazy { icon("Collapse", "M5 9l4 0l0 -4", "M3 3l6 6", "M5 15l4 0l0 4", "M3 21l6 -6", "M19 9l-4 0l0 -4", "M15 9l6 -6", "M19 15l-4 0l0 4", "M15 15l6 6") }
    val RippleUp: ImageVector by lazy { icon("RippleUp", "M3 7q 4.5 -3 9 0t 9 0", "M3 17q 4.5 -3 9 0q .218 .144 .434 .275", "M3 12q 4.5 -3 9 0q 1.941 1.294 3.882 1.472", "M19 22v-6", "M22 19l-3 -3l-3 3") }
    val PlayRegular: ImageVector by lazy { icon("PlayRegular", "M7 4v16l13 -8l-13 -8") }
    val CircleCheck: ImageVector by lazy { icon("CircleCheck", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0", "M9 12l2 2l4 -4") }
    val CirclePlus: ImageVector by lazy { icon("CirclePlus", "M3 12a9 9 0 1 0 18 0a9 9 0 0 0 -18 0", "M9 12h6", "M12 9v6") }
    val CircleOutline: ImageVector by lazy { icon("CircleOutline", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0") }
    val CircleArrowDown: ImageVector by lazy { icon("CircleArrowDown", "M3 12a9 9 0 1 0 18 0a9 9 0 0 0 -18 0", "M8 12l4 4", "M12 8v8", "M16 12l-4 4") }
    val Dots: ImageVector by lazy { icon("Dots", "M4 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0", "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0", "M18 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0") }
    val GripVertical: ImageVector by lazy { icon("GripVertical", "M8 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0", "M8 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0", "M8 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0", "M14 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0", "M14 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0", "M14 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0") }
    val Stack: ImageVector by lazy { icon("Stack", "M12 4l-8 4l8 4l8 -4l-8 -4", "M4 12l8 4l8 -4", "M4 16l8 4l8 -4") }
    val Trash: ImageVector by lazy { icon("Trash", "M4 7l16 0", "M10 11l0 6", "M14 11l0 6", "M5 7l1 12a2 2 0 0 0 2 2h8a2 2 0 0 0 2 -2l1 -12", "M9 7v-3a1 1 0 0 1 1 -1h4a1 1 0 0 1 1 1v3") }
    val ArrowLeft: ImageVector by lazy { icon("ArrowLeft", "M5 12l14 0", "M5 12l6 6", "M5 12l6 -6") }
    val ArrowUp: ImageVector by lazy { icon("ArrowUp", "M12 5l0 14", "M18 11l-6 -6", "M6 11l6 -6") }
    val ArrowDown: ImageVector by lazy { icon("ArrowDown", "M12 5l0 14", "M18 13l-6 6", "M6 13l6 6") }
    val ChevronRight: ImageVector by lazy { icon("ChevronRight", "M9 6l6 6l-6 6") }
    val User: ImageVector by lazy { icon("User", "M8 7a4 4 0 1 0 8 0a4 4 0 0 0 -8 0", "M6 21v-2a4 4 0 0 1 4 -4h4a4 4 0 0 1 4 4v2") }
    val Plus: ImageVector by lazy { icon("Plus", "M12 5l0 14", "M5 12l14 0") }
    val Pencil: ImageVector by lazy { icon("Pencil", "M4 20h4l10.5 -10.5a2.828 2.828 0 1 0 -4 -4l-10.5 10.5v4", "M13.5 6.5l4 4") }
    val RowInsertTop: ImageVector by lazy { icon("RowInsertTop", "M4 18v-4a1 1 0 0 1 1 -1h14a1 1 0 0 1 1 1v4a1 1 0 0 1 -1 1h-14a1 1 0 0 1 -1 -1", "M12 9v-4", "M10 7l4 0") }
    val Photo: ImageVector by lazy { icon("Photo", "M15 8h.01", "M3 6a3 3 0 0 1 3 -3h12a3 3 0 0 1 3 3v12a3 3 0 0 1 -3 3h-12a3 3 0 0 1 -3 -3v-12", "M3 16l5 -5c.928 -.893 2.072 -.893 3 0l5 5", "M14 14l1 -1c.928 -.893 2.072 -.893 3 0l3 3") }
    val Tag: ImageVector by lazy { icon("Tag", "M6.5 7.5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0", "M3 6v5.172a2 2 0 0 0 .586 1.414l7.71 7.71a2.41 2.41 0 0 0 3.408 0l5.592 -5.592a2.41 2.41 0 0 0 0 -3.408l-7.71 -7.71a2 2 0 0 0 -1.414 -.586h-5.172a3 3 0 0 0 -3 3") }
    val World: ImageVector by lazy { icon("World", "M3 12a9 9 0 1 0 18 0a9 9 0 0 0 -18 0", "M3.6 9h16.8", "M3.6 15h16.8", "M11.5 3a17 17 0 0 0 0 18", "M12.5 3a17 17 0 0 1 0 18") }
    val Link: ImageVector by lazy { icon("Link", "M9 15l6 -6", "M11 6l.463 -.536a5 5 0 0 1 7.071 7.072l-.534 .464", "M13 18l-.397 .534a5.068 5.068 0 0 1 -7.127 0a4.972 4.972 0 0 1 0 -7.071l.524 -.463") }
    val History: ImageVector by lazy { icon("History", "M12 8l0 4l2 2", "M3.05 11a9 9 0 1 1 .5 4m-.5 5v-5h5") }
    val BrandShazam: ImageVector by lazy { icon("BrandShazam", "M10 12l2 -2a2.828 2.828 0 0 1 4 0a2.828 2.828 0 0 1 0 4l-3 3", "M14 12l-2 2a2.828 2.828 0 1 1 -4 -4l3 -3", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0") }
    val Download: ImageVector by lazy { icon("Download", "M4 17v2a2 2 0 0 0 2 2h12a2 2 0 0 0 2 -2v-2", "M7 11l5 5l5 -5", "M12 4l0 12") }
    val PackageImport: ImageVector by lazy { icon("PackageImport", "M12 21l-8 -4.5v-9l8 -4.5l8 4.5v4.5", "M12 12l8 -4.5", "M12 12v9", "M12 12l-8 -4.5", "M22 18h-7", "M18 15l-3 3l3 3") }
    val Archive: ImageVector by lazy { icon("Archive", "M3 6a2 2 0 0 1 2 -2h14a2 2 0 0 1 2 2a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2", "M5 8v10a2 2 0 0 0 2 2h10a2 2 0 0 0 2 -2v-10", "M10 12l4 0") }
    val Search: ImageVector by lazy { icon("Search", "M3 10a7 7 0 1 0 14 0a7 7 0 1 0 -14 0", "M21 21l-6 -6") }
    val Refresh: ImageVector by lazy { icon("Refresh", "M20 11a8.1 8.1 0 0 0 -15.5 -2m-.5 -4v4h4", "M4 13a8.1 8.1 0 0 0 15.5 2m.5 4v-4h-4") }
    val ArrowRight: ImageVector by lazy { icon("ArrowRight", "M5 12l14 0", "M13 18l6 -6", "M13 6l6 6") }
    val RewindForward5: ImageVector by lazy { icon("RewindForward5", "M9 18a6 6 0 1 1 0 -12h11", "M13 20h2a1 1 0 0 0 1 -1v-1a1 1 0 0 0 -1 -1h-2v-3h3", "M17 9l3 -3l-3 -3") }
    val RewindForward10: ImageVector by lazy { icon("RewindForward10", "M17 9l3 -3l-3 -3", "M8 17.918a5.997 5.997 0 0 1 -5 -5.918a6 6 0 0 1 6 -6h11", "M12 14v6", "M15 15.5v3a1.5 1.5 0 0 0 3 0v-3a1.5 1.5 0 0 0 -3 0") }
    val RewindForward15: ImageVector by lazy { icon("RewindForward15", "M17 9l3 -3l-3 -3", "M9 18a6 6 0 1 1 0 -12h11", "M16 20h2a1 1 0 0 0 1 -1v-1a1 1 0 0 0 -1 -1h-2v-3h3", "M13 14v6") }
    val RewindForward20: ImageVector by lazy { icon("RewindForward20", "M5.007 16.478a6 6 0 0 1 3.993 -10.478h11", "M15 15.5v3a1.5 1.5 0 0 0 3 0v-3a1.5 1.5 0 0 0 -3 0", "M17 9l3 -3l-3 -3", "M9 14h2a1 1 0 0 1 1 1v1a1 1 0 0 1 -1 1h-1a1 1 0 0 0 -1 1v1a1 1 0 0 0 1 1h2") }
    val RewindBackward5: ImageVector by lazy { icon("RewindBackward5", "M15 18a6 6 0 1 0 0 -12h-11", "M7 9l-3 -3l3 -3", "M8 20h2a1 1 0 0 0 1 -1v-1a1 1 0 0 0 -1 -1h-2v-3h3") }
    val RewindBackward10: ImageVector by lazy { icon("RewindBackward10", "M7 9l-3 -3l3 -3", "M15.997 17.918a6.002 6.002 0 0 0 -.997 -11.918h-11", "M6 14v6", "M9 15.5v3a1.5 1.5 0 0 0 3 0v-3a1.5 1.5 0 0 0 -3 0") }
    val RewindBackward15: ImageVector by lazy { icon("RewindBackward15", "M8 20h2a1 1 0 0 0 1 -1v-1a1 1 0 0 0 -1 -1h-2v-3h3", "M15 18a6 6 0 1 0 0 -12h-11", "M5 14v6", "M7 9l-3 -3l3 -3") }
    val RewindBackward20: ImageVector by lazy { icon("RewindBackward20", "M19.007 16.466a6 6 0 0 0 -4.007 -10.466h-11", "M7 9l-3 -3l3 -3", "M12 15.5v3a1.5 1.5 0 0 0 3 0v-3a1.5 1.5 0 0 0 -3 0", "M6 14h2a1 1 0 0 1 1 1v1a1 1 0 0 1 -1 1h-1a1 1 0 0 0 -1 1v1a1 1 0 0 0 1 1h2") }
    val AlertTriangle: ImageVector by lazy { icon("AlertTriangle", "M12 9v4", "M10.363 3.591l-8.106 13.534a1.914 1.914 0 0 0 1.636 2.871h16.214a1.914 1.914 0 0 0 1.636 -2.87l-8.106 -13.536a1.914 1.914 0 0 0 -3.274 0", "M12 16h.01") }
    val Copy: ImageVector by lazy { icon("Copy", "M7 9.667a2.667 2.667 0 0 1 2.667 -2.667h8.666a2.667 2.667 0 0 1 2.667 2.667v8.666a2.667 2.667 0 0 1 -2.667 2.667h-8.666a2.667 2.667 0 0 1 -2.667 -2.667l0 -8.666", "M4.012 16.737a2.005 2.005 0 0 1 -1.012 -1.737v-10c0 -1.1 .9 -2 2 -2h10c.75 0 1.158 .385 1.5 1") }
    val HeartFilled: ImageVector by lazy { icon("HeartFilled", "M19.5 12.572l-7.5 7.428l-7.5 -7.428a5 5 0 1 1 7.5 -6.566a5 5 0 1 1 7.5 6.572Z", filled = true) }
}
