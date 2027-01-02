package com.gamut.core.designsystem

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

object GamutMotion {
    const val CONTENT_MS = 150
    const val CROSSFADE_MS = 220

    const val PAGE_PRECISION = 0.0004f

    val Standard = FastOutSlowInEasing

    val Settle = Easing { MotionMath.settle(it) }

    val page: SpringSpec<Float> = springOf(response = 0.38f, threshold = PAGE_PRECISION)
    private val pageSlide: SpringSpec<IntOffset> = springOf(response = 0.38f, threshold = IntOffset.VisibilityThreshold)

    val edge: SpringSpec<Float> = springOf(response = 0.46f, bounce = 0.06f, threshold = 0.5f)

    val snap: SpringSpec<Float> = springOf(response = 0.34f, bounce = 0.16f, threshold = 0.001f)

    val pop: SpringSpec<Float> = springOf(response = 0.36f, bounce = 0.3f, threshold = 0.001f)

    val morph: SpringSpec<Float> = springOf(response = 0.4f, bounce = 0.2f, threshold = 0.001f)

    val recoil: SpringSpec<Float> = springOf(response = 0.34f, bounce = 0.5f, threshold = 0.002f)

    val breathe: SpringSpec<Float> = springOf(response = 0.58f, bounce = 0.32f, threshold = 0.0005f)

    val drift: SpringSpec<Float> = springOf(response = 0.5f, threshold = 0.001f)

    fun press(down: Boolean): SpringSpec<Float> = if (down) BounceDefaults.PressSpec else BounceDefaults.ReleaseSpec

    val navPushEnter: EnterTransition = slideInHorizontally(pageSlide) { it }
    val navPushExit: ExitTransition = slideOutHorizontally(pageSlide) { -it }
    val navPopEnter: EnterTransition = slideInHorizontally(pageSlide) { -it }
    val navPopExit: ExitTransition = slideOutHorizontally(pageSlide) { it }

    val panelEnter: EnterTransition =
        fadeIn(tween(160)) + slideInVertically(springOf(response = 0.44f, threshold = IntOffset.VisibilityThreshold)) { it }
    val panelExit: ExitTransition =
        fadeOut(tween(220, delayMillis = 60)) +
            slideOutVertically(springOf(response = 0.36f, threshold = IntOffset.VisibilityThreshold)) { it }

    val expandIn: EnterTransition =
        fadeIn(tween(200, delayMillis = 40)) +
            expandVertically(
                springOf(response = 0.36f, bounce = 0.08f, threshold = IntSize.VisibilityThreshold),
                expandFrom = Alignment.Top,
            )
    val collapseOut: ExitTransition =
        fadeOut(tween(110)) +
            shrinkVertically(springOf(response = 0.28f, threshold = IntSize.VisibilityThreshold), shrinkTowards = Alignment.Top)

    val badgeIn: EnterTransition = fadeIn(tween(90)) + scaleIn(pop, initialScale = 0.4f)
    val badgeOut: ExitTransition = fadeOut(tween(110)) + scaleOut(tween(130), targetScale = 0.6f)

    val itemPlacement: FiniteAnimationSpec<IntOffset> =
        springOf(response = 0.36f, bounce = 0.1f, threshold = IntOffset.VisibilityThreshold)

    fun <T> springOf(
        response: Float,
        bounce: Float = 0f,
        threshold: T? = null,
    ): SpringSpec<T> = spring(dampingRatio = 1f - bounce, stiffness = MotionMath.stiffness(response), visibilityThreshold = threshold)
}

fun Modifier.softResize(): Modifier =
    animateContentSize(GamutMotion.springOf(response = 0.34f, threshold = IntSize.VisibilityThreshold))

val LocalNavSettled = compositionLocalOf { true }
