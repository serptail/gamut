package com.gamut.feature.playerui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

internal val LocalPlayerInk = compositionLocalOf { Color.White }

@Composable
@ReadOnlyComposable
internal fun playerInk(alpha: Float = 1f): Color = LocalPlayerInk.current.copy(alpha = alpha)
