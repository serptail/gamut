package com.gamut.core.designsystem

import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class FormFactor { Phone, Tablet, Tv }

val LocalFormFactor = compositionLocalOf { FormFactor.Phone }

@Composable
fun rememberFormFactor(): FormFactor {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    return remember(config.uiMode, config.smallestScreenWidthDp) {
        val television = config.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION
        when {
            television -> FormFactor.Tv
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) -> FormFactor.Tv
            config.smallestScreenWidthDp >= 600 -> FormFactor.Tablet
            else -> FormFactor.Phone
        }
    }
}

@Composable
fun isTv(): Boolean = LocalFormFactor.current == FormFactor.Tv

@Composable
fun isLargeScreen(): Boolean = LocalFormFactor.current != FormFactor.Phone

@Composable
fun wideEdgeMargin(): Dp =
    when (LocalFormFactor.current) {
        FormFactor.Phone -> 24.dp
        FormFactor.Tablet -> 32.dp
        FormFactor.Tv -> 48.dp
    }

@Composable
fun tvVerticalMargin(): Dp = if (LocalFormFactor.current == FormFactor.Tv) 24.dp else 0.dp

fun listColumnsFor(width: Dp): Int =
    when {
        width >= 1500.dp -> 3
        width >= 900.dp -> 2
        else -> 1
    }

@Composable
fun rememberListColumns(): Int = listColumnsFor(LocalConfiguration.current.screenWidthDp.dp)

@Composable
fun wideGutter(): Dp = if (LocalFormFactor.current == FormFactor.Tv) 28.dp else 16.dp
