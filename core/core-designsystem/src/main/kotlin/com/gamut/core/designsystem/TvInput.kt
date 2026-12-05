package com.gamut.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.delay

@Composable
fun Modifier.autoFocusOnTv(enabled: Boolean = true): Modifier {
    val requester = remember { FocusRequester() }
    val tv = isTv()
    LaunchedEffect(tv, enabled) {
        if (tv && enabled) runCatching { requester.requestFocus() }
    }
    return this.focusRequester(requester)
}

@Composable
fun Modifier.autoFocusOnTv(
    requester: FocusRequester,
    enabled: Boolean = true,
): Modifier {
    val tv = isTv()
    LaunchedEffect(tv, enabled) {
        if (tv && enabled) runCatching { requester.requestFocus() }
    }
    return this.focusRequester(requester)
}

@Composable
fun EnterFocusOnTv() {
    val manager = LocalFocusManager.current
    val tv = isTv()
    LaunchedEffect(tv) {
        if (!tv) return@LaunchedEffect
        repeat(5) {
            withFrameNanos { }
            if (manager.moveFocus(FocusDirection.Next)) return@LaunchedEffect
            delay(100)
        }
    }
}

fun Modifier.onMenuKey(action: () -> Unit): Modifier =
    this.onKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown && event.key == Key.Menu) {
            action()
            true
        } else {
            false
        }
    }
