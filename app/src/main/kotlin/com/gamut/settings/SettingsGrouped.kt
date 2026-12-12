package com.gamut.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Regular
import com.adamglin.phosphoricons.regular.CaretRight
import com.gamut.core.designsystem.CoverPalette
import com.gamut.core.designsystem.LocalCoverPalette
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.pressScale
import com.gamut.core.designsystem.softResize
import java.util.Locale

private val BlockShape = RoundedCornerShape(22.dp)
internal val GroupedIconSize = 22.dp
internal val GroupedRowInset = 16.dp
internal val GroupedIconGap = 14.dp

private val OnLightFill = Color(0xFF111114)
private val OnDarkFill = Color(0xFFF2F2F5)

internal fun autoSurfaceColor(dark: Boolean): Color = if (dark) Color(0xFF27272C) else Color(0xFFE7E7EB)

private val TextInset = GroupedRowInset + GroupedIconSize + GroupedIconGap

@Composable
fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().softResize()) {
        GroupedHeader(title)
        SettingsBlock(topPadding = 0.dp, content = content)
        if (footer != null) GroupedFooter(footer)
    }
}

@Composable
fun SettingsBlock(
    modifier: Modifier = Modifier,
    topPadding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val vm = hiltViewModel<AppearanceViewModel>()
    val opacity = vm.surfaceOpacity.collectAsStateWithLifecycle()
    val solid by vm.surfaceSolid.collectAsStateWithLifecycle()
    val picked by vm.surfaceColor.collectAsStateWithLifecycle()

    val palette = LocalCoverPalette.current
    val isDark = !palette.isLight
    val solidFill: Color? =
        when {
            !solid -> null
            picked == AppearanceStore.SURFACE_COLOR_AUTO -> autoSurfaceColor(isDark)
            else -> Color(picked)
        }

    val shaped = modifier.fillMaxWidth().padding(top = topPadding).clip(BlockShape)
    if (solidFill == null) {
        val colors = MaterialTheme.colorScheme
        Column(shaped.drawBehind { drawRect(colors.onBackground.copy(alpha = opacity.value)) }, content = content)
    } else {
        val fillIsLight = solidFill.luminance() > 0.5f
        val onFillPalette =
            CoverPalette(
                primary = palette.primary,
                secondary = palette.secondary,
                tertiary = palette.tertiary,
                accent = palette.accent,
                base = palette.base,
                onBase = if (fillIsLight) OnLightFill else OnDarkFill,
                isLight = fillIsLight,
                flows = palette.flows,
            )
        val onFill = if (fillIsLight) OnLightFill else OnDarkFill
        val scheme =
            MaterialTheme.colorScheme.copy(
                background = solidFill,
                surface = solidFill,
                onBackground = onFill,
                onSurface = onFill,
                onSurfaceVariant = onFill.copy(alpha = 0.7f),
            )
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
            CompositionLocalProvider(
                LocalCoverPalette provides onFillPalette,
                LocalContentColor provides onFill,
            ) {
                Column(shaped.background(solidFill), content = content)
            }
        }
    }
}

@Composable
fun GroupedHeader(text: String) {
    Text(
        text.uppercase(Locale.ROOT),
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp),
        color = ink(0.5f),
        modifier = Modifier.fillMaxWidth().padding(start = GroupedRowInset, end = GroupedRowInset, top = 20.dp, bottom = 6.dp),
    )
}

@Composable
fun GroupedFooter(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = ink(0.45f),
        modifier = Modifier.fillMaxWidth().padding(start = GroupedRowInset, end = GroupedRowInset, top = 8.dp, bottom = 2.dp),
    )
}

@Composable
fun GroupedDivider(start: Dp = TextInset) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = start)
            .height(0.5.dp)
            .background(ink(0.08f)),
    )
}

internal const val SubtitleMaxLines = 4

@Composable
internal fun GroupedValue(value: String) {
    Text(
        value,
        style = MaterialTheme.typography.bodyLarge,
        color = ink(0.5f),
        textAlign = TextAlign.End,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 132.dp),
    )
}

@Composable
fun GroupedRow(
    title: String,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
    painter: Painter? = null,
    subtitle: String? = null,
    value: String? = null,
    destructive: Boolean = false,
    chevron: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val tone = if (destructive) GamutDestructive else ink()
    val tap = if (onClick != null) Modifier.pressScale(onClick = onClick, scaleDown = 0.985f) else Modifier
    Row(
        modifier
            .fillMaxWidth()
            .then(tap)
            .heightIn(min = 56.dp)
            .padding(horizontal = GroupedRowInset, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            painter != null -> Icon(painter, null, tint = Color.Unspecified, modifier = Modifier.size(GroupedIconSize))
            icon != null ->
                Icon(
                    icon,
                    null,
                    tint = if (destructive) GamutDestructive else ink(0.9f),
                    modifier = Modifier.size(GroupedIconSize),
                )
        }
        Spacer(Modifier.width(GroupedIconGap))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = tone, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ink(0.55f),
                    maxLines = SubtitleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
        if (value != null) {
            Spacer(Modifier.width(10.dp))
            GroupedValue(value)
        }
        if (trailing != null) {
            trailing()
        } else if (onClick != null && chevron && !destructive) {
            Spacer(Modifier.width(6.dp))
            Icon(PhosphorIcons.Regular.CaretRight, null, tint = ink(0.35f), modifier = Modifier.size(14.dp))
        }
    }
}
