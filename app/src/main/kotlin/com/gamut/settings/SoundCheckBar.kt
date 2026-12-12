package com.gamut.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.pressScale
import com.gamut.core.model.PlaybackState
import com.gamut.core.player.AudioPipelineInfo
import com.gamut.core.player.BitPerfectStatus
import com.gamut.core.player.SoundCheck

@Composable
internal fun SoundCheckControl(vm: PlaybackSettingsViewModel) {
    val original by vm.sound.hearOriginal.collectAsStateWithLifecycle()
    val playback by vm.player.playbackState.collectAsStateWithLifecycle()
    val path by AudioPipelineInfo.state.collectAsStateWithLifecycle()

    val track = (playback as? PlaybackState.Playing)?.track ?: (playback as? PlaybackState.Paused)?.track
    val playing = playback is PlaybackState.Playing
    val onLoop = SoundCheck.isSample(track)
    val bypassed = path.bitPerfect == BitPerfectStatus.ACTIVE

    val pageActive = LocalPageActive.current
    DisposableEffect(pageActive) { onDispose { if (pageActive) vm.leaveSoundCheck() } }

    LaunchedEffect(onLoop) { if (!onLoop) vm.restoreRepeat() }

    Row(
        Modifier
            .alpha(if (bypassed) 0.4f else 1f)
            .clip(CircleShape)
            .background(ink(0.07f))
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(ink(0.16f))
                .pressScale(
                    enabled = !bypassed,
                    onClick = {
                        when {
                            playing -> vm.player.pause()
                            track != null -> vm.player.resume()
                            playback is PlaybackState.Loading -> Unit
                            else -> vm.startSoundCheck()
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (playing) TablerIcons.Pause else TablerIcons.Play,
                contentDescription = if (playing) "Pause sound check" else "Play sound check",
                tint = ink(),
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        SoundCheckSegment("Original", selected = original) { if (!bypassed) vm.sound.setHearOriginal(true) }
        SoundCheckSegment("Yours", selected = !original) { if (!bypassed) vm.sound.setHearOriginal(false) }
    }
}

@Composable
private fun SoundCheckSegment(label: String, selected: Boolean, onClick: () -> Unit) {
    val fill by animateColorAsState(if (selected) ink(0.16f) else ink(0f), tween(180), label = "sound-check-seg")
    Box(
        Modifier
            .height(34.dp)
            .clip(CircleShape)
            .background(fill)
            .pressScale(onClick = onClick, scaleDown = 0.95f)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) ink() else ink(0.5f),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}

@Composable
internal fun SoundCheckNote(vm: PlaybackSettingsViewModel) {
    val playback by vm.player.playbackState.collectAsStateWithLifecycle()
    val path by AudioPipelineInfo.state.collectAsStateWithLifecycle()
    val track = (playback as? PlaybackState.Playing)?.track ?: (playback as? PlaybackState.Paused)?.track
    val note =
        when {
            path.bitPerfect == BitPerfectStatus.ACTIVE -> "Bit-perfect is on, so these effects are bypassed. Turn it off to compare."
            track == null -> "Tap play at the top, then switch between Original and Yours to hear the difference."
            else -> null
        } ?: return
    Text(
        note,
        style = MaterialTheme.typography.bodyMedium,
        color = ink(0.55f),
        modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 4.dp),
    )
}
