package com.gamut.core.designsystem

import androidx.compose.animation.core.animate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val KICK_SPEED = 26f
private const val KICK_STRETCH = 0.16f

@Stable
class Kick(
    private val scope: CoroutineScope,
) {
    var offset by mutableFloatStateOf(0f)
        private set

    private var speed = 0f
    private var job: Job? = null

    fun fire(direction: Int) {
        job?.cancel()
        val start = (speed + direction * KICK_SPEED).coerceIn(-KICK_SPEED * 1.5f, KICK_SPEED * 1.5f)
        job =
            scope.launch {
                animate(offset, 0f, initialVelocity = start, animationSpec = GamutMotion.recoil) { value, velocity ->
                    offset = value
                    speed = velocity
                }
                offset = 0f
                speed = 0f
            }
    }
}

@Composable
fun rememberKick(): Kick {
    val scope = rememberCoroutineScope()
    return remember(scope) { Kick(scope) }
}

fun Modifier.kicked(kick: Kick): Modifier =
    graphicsLayer {
        val x = kick.offset
        translationX = x * 7.dp.toPx()
        scaleX = 1f + KICK_STRETCH * abs(x)
        scaleY = 1f - KICK_STRETCH * 0.5f * abs(x)
    }
