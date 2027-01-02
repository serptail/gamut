package com.gamut.feature.playerui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

internal val WindowInsets.Companion.playerStatusBars: WindowInsets
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    get() = WindowInsets.statusBarsIgnoringVisibility

@Composable
internal fun HideStatusBar(hidden: Boolean) {
    val view = LocalView.current
    DisposableEffect(hidden, view) {
        val activity = view.context.findActivity()
        if (!hidden || activity == null) return@DisposableEffect onDispose {}

        val window = activity.window
        val controller = WindowCompat.getInsetsController(window, view)
        val previousCutout =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) window.attributes.layoutInDisplayCutoutMode else 0

        fun hide() {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes =
                window.attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        hide()

        val onFocus = ViewTreeObserver.OnWindowFocusChangeListener { focused -> if (focused) hide() }
        view.viewTreeObserver.addOnWindowFocusChangeListener(onFocus)

        onDispose {
            if (view.viewTreeObserver.isAlive) view.viewTreeObserver.removeOnWindowFocusChangeListener(onFocus)
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            controller.show(WindowInsetsCompat.Type.statusBars())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = previousCutout }
            }
        }
    }
}

@Composable
internal fun HideNavigationBar(hidden: Boolean) {
    val view = LocalView.current
    DisposableEffect(hidden, view) {
        val activity = view.context.findActivity()
        if (!hidden || activity == null) return@DisposableEffect onDispose {}
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.hide(WindowInsetsCompat.Type.navigationBars())
        onDispose { controller.show(WindowInsetsCompat.Type.navigationBars()) }
    }
}

@Composable
internal fun DarkNavigationButtons(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(enabled, view) {
        val activity = view.context.findActivity()
        if (!enabled || activity == null) return@DisposableEffect onDispose {}
        val controller = WindowCompat.getInsetsController(activity.window, view)
        val previous = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightNavigationBars = true
        onDispose { controller.isAppearanceLightNavigationBars = previous }
    }
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
