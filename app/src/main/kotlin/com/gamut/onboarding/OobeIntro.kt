package com.gamut.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.gamut.core.designsystem.GamutDisplayFont
import com.gamut.core.designsystem.GamutMotion
import com.gamut.core.designsystem.ink
import kotlinx.coroutines.delay

@Composable
internal fun OobeIntro(onFinished: () -> Unit) {
    val alpha = remember { Animatable(0f) }
    val finished by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        delay(350)
        alpha.animateTo(1f, tween(800, easing = GamutMotion.Standard))
        delay(1000)
        alpha.animateTo(0f, tween(650, easing = GamutMotion.Standard))
        delay(150)
        finished()
    }

    Box(Modifier.fillMaxSize()) {
        Text(
            "Hi.",
            style =
                MaterialTheme.typography.displayMedium.copy(
                    fontFamily = GamutDisplayFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 56.sp,
                    lineHeight = 60.sp,
                    letterSpacing = (-2).sp,
                ),
            color = ink(),
            modifier =
                Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        this.alpha = alpha.value
                        val s = 0.96f + 0.04f * alpha.value
                        scaleX = s
                        scaleY = s
                    },
        )
    }
}
