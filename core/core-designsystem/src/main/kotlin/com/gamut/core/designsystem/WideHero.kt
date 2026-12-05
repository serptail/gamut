package com.gamut.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow

@Composable
fun wideHeroArtSize(): Dp {
    val height = LocalConfiguration.current.screenHeightDp.dp
    val max = if (isTv()) 300.dp else 260.dp
    return (height * 0.38f).coerceIn(150.dp, max)
}

@Composable
fun WideHero(
    modifier: Modifier = Modifier,
    horizontalMargin: Dp = wideEdgeMargin(),
    clearsTopBar: Boolean = true,
    art: @Composable (size: Dp) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val edge = horizontalMargin
    val artSize = wideHeroArtSize()
    Row(
        modifier
            .fillMaxWidth()
            .then(if (clearsTopBar) Modifier.statusBarsPadding() else Modifier)
            .padding(
                start = edge,
                end = edge,
                top = if (clearsTopBar) 64.dp + tvVerticalMargin() else 8.dp,
                bottom = 20.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isTv()) 40.dp else 32.dp),
    ) {
        art(artSize)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center, content = content)
    }
}

@Composable
fun WideHeroTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        style =
            (if (isTv()) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium).copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
            ),
        color = ink(),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
fun HeroPillButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    autoFocus: Boolean = false,
) {
    val palette = LocalCoverPalette.current
    val tv = isTv()
    val foreground = if (primary) palette.base else ink()
    Row(
        modifier
            .autoFocusOnTv(enabled = autoFocus)
            .pressScale(onClick = onClick, focusCorner = 999.dp)
            .clip(RoundedCornerShape(50))
            .background(if (primary) ink(0.95f) else ink(0.13f))
            .padding(horizontal = if (tv) 34.dp else 26.dp, vertical = if (tv) 16.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = foreground, modifier = Modifier.size(if (tv) 22.dp else 16.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = foreground,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
