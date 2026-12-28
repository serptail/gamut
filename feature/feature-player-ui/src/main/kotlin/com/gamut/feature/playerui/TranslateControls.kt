package com.gamut.feature.playerui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.SheetActionRow
import com.gamut.core.designsystem.SheetEmpty
import com.gamut.core.designsystem.SheetField
import com.gamut.core.designsystem.SheetHeader
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.focusRing
import com.gamut.core.designsystem.sheetContent

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TranslateButton(
    modifier: Modifier = Modifier,
    glow: Color = Color.White,
) {
    val context = LocalContext.current
    val on = LyricsTranslation.enabled
    val working = on && LyricsTranslation.status == TranslationStatus.WORKING
    val failed = on && LyricsTranslation.status == TranslationStatus.FAILED
    val pulse =
        if (working) {
            val transition = rememberInfiniteTransition(label = "translating")
            val value by transition.animateFloat(
                initialValue = 1f,
                targetValue = 0.35f,
                animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
                label = "translatingAlpha",
            )
            value
        } else {
            1f
        }
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .focusRing(CircleShape)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onLongClickLabel = "Choose language",
                onLongClick = { LyricsTranslation.pickerOpen = true },
                onClick = { LyricsTranslation.onButtonClick(context.applicationContext) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (on && !failed) {
            Box(
                Modifier
                    .size(48.dp)
                    .alpha(pulse)
                    .background(Brush.radialGradient(listOf(glow.copy(alpha = 0.55f), Color.Transparent))),
            )
        }
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (on && !failed) Color.White else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                TablerIcons.Language,
                contentDescription = if (on) "Turn off translation" else "Translate lyrics",
                tint = if (on && !failed) Color.Black else Color.White,
                modifier = Modifier.size(22.dp).alpha(pulse),
            )
        }
        if (failed) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF5C5C)),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TranslationLanguageSheet() {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val close = { LyricsTranslation.pickerOpen = false }
    val selected = LyricsTranslation.targetLanguage()
    val device = LyricsTranslation.deviceLanguage()
    val matches =
        remember(query, device) {
            TranslationLanguages
                .filter { it.name.contains(query.trim(), ignoreCase = true) || it.code.equals(query.trim(), ignoreCase = true) }
                // The phone's own language goes first.
                .sortedBy { if (it.code == device) 0 else 1 }
        }
    GamutSheet(onDismiss = close) {
        Column(Modifier.sheetContent().imePadding()) {
            SheetHeader("Translate lyrics to")
            SheetField(value = query, onValueChange = { query = it }, placeholder = "Search languages", modifier = Modifier.fillMaxWidth())
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                if (LyricsTranslation.enabled) {
                    item(key = "off") {
                        SheetActionRow(TablerIcons.Close, "Show original only", {
                            LyricsTranslation.turnOff(context.applicationContext)
                            close()
                        })
                    }
                }
                items(matches, key = { it.code }) { language ->
                    val current = LyricsTranslation.enabled && language.code == selected
                    SheetActionRow(
                        icon = if (current) TablerIcons.Check else TablerIcons.Language,
                        label = language.name,
                        onClick = {
                            LyricsTranslation.turnOn(context.applicationContext, language.code)
                            close()
                        },
                        subtitle = if (language.code == device) "Phone language" else null,
                    )
                }
                if (matches.isEmpty()) {
                    item(key = "none") { SheetEmpty(icon = TablerIcons.Search, title = "No language found") }
                }
            }
        }
    }
}
