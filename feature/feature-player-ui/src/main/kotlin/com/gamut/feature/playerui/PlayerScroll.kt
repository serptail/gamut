package com.gamut.feature.playerui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.gamut.core.designsystem.LocalPlayerMotion
import kotlinx.coroutines.launch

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
