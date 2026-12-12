package com.gamut.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
internal fun SoundCheckBar(vm: PlaybackSettingsViewModel) {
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

    val caption =
        when {
            bypassed -> "Bit-perfect is on, so these effects are bypassed. Turn it off to compare."
            track == null -> "Plays a short built-in loop. Flip the switch to hear the difference."
            onLoop -> "Built-in sound check loop"
            else -> "Using ${track.title}"
        }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 8.dp, bottom = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(ink(0.06f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(ink(0.14f))
                    .alpha(if (bypassed) 0.4f else 1f)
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
                    contentDescription = if (playing) "Pause" else "Play",
                    tint = ink(),
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f).alpha(if (bypassed) 0.4f else 1f)) {
                SegmentedControl(
                    options = listOf(Choice(true, "Original"), Choice(false, "Your sound")),
                    selected = original,
                    onSelect = { if (!bypassed) vm.sound.setHearOriginal(it) },
                )
            }
        }
        Text(
            caption,
            style = MaterialTheme.typography.bodyMedium,
            color = ink(0.55f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp),
        )
    }
}
