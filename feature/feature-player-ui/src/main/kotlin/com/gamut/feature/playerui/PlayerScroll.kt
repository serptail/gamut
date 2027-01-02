package com.gamut.feature.playerui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.gamut.core.designsystem.LocalPlayerMotion
import kotlinx.coroutines.launch

private const val VIDEO_HOLDS = 0.04f
private const val VIDEO_GONE = 0.42f

private const val VIDEO_TRACE = 0.01f

internal fun videoBehindScroll(screens: Float): Float {
    if (screens.isNaN()) return 1f
    val t = ((screens - VIDEO_HOLDS) / (VIDEO_GONE - VIDEO_HOLDS)).coerceIn(0f, 1f)
    return (1f - t * t * (3f - 2f * t)).coerceAtLeast(VIDEO_TRACE)
}

@Composable
internal fun rememberPlayerScroll(): ScrollState {
    val scroll = rememberScrollState()
    val motion = LocalPlayerMotion.current
    LaunchedEffect(scroll, motion) {
        if (motion == null) return@LaunchedEffect
        snapshotFlow { motion.fraction <= 0f }.collect { closed ->
            if (closed) launch { scroll.scrollTo(0) }
        }
    }
    return scroll
}
