package com.gamut.changelog

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamut.core.designsystem.CoverTheme
import com.gamut.core.designsystem.GamutDisplayFont
import com.gamut.core.designsystem.GamutMotion
import com.gamut.core.designsystem.LocalCoverPalette
import com.gamut.core.designsystem.ink
import com.gamut.settings.GamutButton
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChangelogViewModel
    @Inject
    constructor(
        val store: ChangelogStore,
    ) : ViewModel()

@Composable
fun ChangelogHost(
    ready: Boolean,
    vm: ChangelogViewModel = hiltViewModel(),
) {
    val pending by vm.store.pending.collectAsStateWithLifecycle()
    if (!ready || pending.isEmpty()) return
    CoverTheme(LocalCoverPalette.current) {
        ChangelogDialog(releases = pending, onClose = vm.store::markSeen)
    }
}

private const val EXIT_MS = 150

@Composable
fun ChangelogDialog(
    releases: List<ChangelogRelease>,
    onClose: () -> Unit,
) {
    val palette = LocalCoverPalette.current
    val state = remember { MutableTransitionState(false).apply { targetState = true } }
    var closing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val dismiss: () -> Unit = {
        if (!closing) {
            closing = true
            state.targetState = false
            scope.launch {
                delay(EXIT_MS + 20L)
                onClose()
            }
        }
    }
    val dismissNow by rememberUpdatedState(dismiss)
    val head = releases.first()

    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { dismissNow() } }
                .padding(horizontal = 12.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedVisibility(
                visibleState = state,
                enter =
                    fadeIn(tween(180)) +
                        scaleIn(tween(GamutMotion.CONTENT_MS + 40, easing = GamutMotion.Standard), initialScale = 0.94f),
                exit = fadeOut(tween(EXIT_MS - 20)) + scaleOut(tween(EXIT_MS, easing = GamutMotion.Standard), targetScale = 0.97f),
                modifier = Modifier.fillMaxHeight(),
            ) {
                val dim by transition.animateFloat(label = "changelog-dim", transitionSpec = { tween(GamutMotion.CONTENT_MS) }) {
                    if (it == EnterExitState.Visible) 0.55f else 0f
                }
                SideEffect { window?.setDimAmount(dim) }
                CoverTheme(palette) {
                    Box(
                        Modifier
                            .widthIn(max = CARD_MAX_WIDTH)
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(28.dp))
                            .background(palette.base)
                            .pointerInput(Unit) { detectTapGestures { } },
                    ) {
                        Column(Modifier.fillMaxSize()) {
                            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 30.dp)) {
                                Text(
                                    head.title.uppercase(),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = ink(),
                                )
                                Text(
                                    head.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ink(0.6f),
                                    modifier = Modifier.padding(top = 10.dp),
                                )
                            }
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                Column(
                                    Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 24.dp)
                                        .padding(top = 4.dp, bottom = 24.dp),
                                ) {
                                    releases.forEachIndexed { index, release ->
                                        if (index > 0) {
                                            Text(
                                                release.title.uppercase(),
                                                style = MaterialTheme.typography.headlineLarge,
                                                color = ink(),
                                                modifier = Modifier.padding(top = 48.dp),
                                            )
                                        }
                                        release.sections.forEach { section -> SectionBlock(section) }
                                    }
                                }
                                Box(
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(32.dp)
                                        .background(Brush.verticalGradient(listOf(Color.Transparent, palette.base))),
                                )
                            }
                            GamutButton(
                                label = "GOT IT",
                                onClick = dismiss,
                                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private val CARD_MAX_WIDTH = 560.dp

private val ItemTitleStyle =
    TextStyle(
        fontFamily = GamutDisplayFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.6.sp,
    )

@Composable
private fun SectionBlock(section: ChangeSection) {
    Column(Modifier.fillMaxWidth().padding(top = 44.dp)) {
        Text(section.title.uppercase(), style = MaterialTheme.typography.headlineLarge, color = ink())
        section.items.forEach { item -> ItemRow(item) }
    }
}

@Composable
private fun ItemRow(item: ChangeItem) {
    Column(Modifier.fillMaxWidth().padding(top = 28.dp)) {
        Text(item.title.uppercase(), style = ItemTitleStyle, color = ink())
        if (item.detail != null) {
            Text(
                item.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = ink(0.62f),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (item.shots.isNotEmpty()) {
            ShotDeck(item.shots, Modifier.padding(top = 28.dp, bottom = 4.dp))
        }
    }
}
