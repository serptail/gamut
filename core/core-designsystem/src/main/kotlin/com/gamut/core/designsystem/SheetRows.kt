package com.gamut.core.designsystem

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp

@Composable
fun SheetCoverRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    coverUrl: String? = null,
    selected: Boolean = false,
    fallbackIcon: ImageVector = TablerIcons.MusicNote,
    coverSize: Dp = 52.dp,
    trailing: (@Composable () -> Unit)? = null,
) {
    val fill by animateColorAsState(if (selected) ink(0.16f) else ink(0.06f), tween(GamutMotion.CONTENT_MS), label = "sheet-cover-row-fill")
    Row(
        modifier
            .fillMaxWidth()
            .clip(SheetCardShape)
            .background(fill)
            .focusRing(SheetCardShape)
            .bounceClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SheetCover(coverUrl, size = coverSize, fallbackIcon = fallbackIcon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = ink(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ink(0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
fun SheetAddedMark(on: Boolean) {
    Crossfade(targetState = on, label = "sheet-added-mark") { added ->
        if (added) {
            SheetBadge(TablerIcons.Check, size = 34.dp, fill = ink(0.2f))
        } else {
            SheetBadge(TablerIcons.Plus, size = 34.dp, tint = ink(0.6f), fill = ink(0.06f))
        }
    }
}

@Composable
fun SheetCreateRow(
    label: String,
    placeholder: String,
    onCreate: (String) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = TablerIcons.ListPlus,
) {
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val submit = { if (name.isNotBlank()) onCreate(name.trim()) }
    SheetCard(modifier) {
        Crossfade(targetState = creating, label = "sheet-create-row") { isCreating ->
            if (isCreating) {
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SheetField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = placeholder,
                        modifier = Modifier.weight(1f),
                        onDone = { submit() },
                        focusRequester = focus,
                    )
                    Spacer(Modifier.width(8.dp))
                    SheetPill(TablerIcons.Check, "Create", { submit() }, enabled = name.isNotBlank())
                }
            } else {
                SheetActionRow(icon, label, onClick = { creating = true })
            }
        }
    }
}
