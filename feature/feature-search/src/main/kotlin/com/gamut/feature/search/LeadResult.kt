package com.gamut.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamut.core.designsystem.ArtImage
import com.gamut.core.designsystem.ExplicitMark
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.pressScale
import com.gamut.core.designsystem.squareArtUrl
import com.gamut.core.designsystem.thumbnailBorder
import com.gamut.core.designsystem.trackArtShape
import com.gamut.core.designsystem.trackArtSize
import com.gamut.core.model.VideoStill

private val LeadArt = 116.dp
private val LeadVideoArt = 98.dp
private val LeadControl = 42.dp

internal data class LeadFace(
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val circle: Boolean = false,
    val verified: Boolean = false,
    val explicit: Boolean = false,
)

internal class LeadAction(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
)

internal fun Suggestion.leadFace(now: Long): LeadFace {
    val subtitle = SuggestionLabels.of(this, now)
    return when (this) {
        is Suggestion.Artist -> LeadFace(name, subtitle, imageUrl, circle = true, verified = isVerifiedArtist(fans))
        is Suggestion.Song -> LeadFace(title, subtitle, imageUrl, explicit = explicit)
        is Suggestion.Album -> LeadFace(title, subtitle, imageUrl)
        is Suggestion.Video -> LeadFace(title, subtitle, videoTrack(videoId, title, artist).albumArtUrl)
        is Suggestion.Text -> LeadFace(text, subtitle, null)
        is Suggestion.Tag -> LeadFace(label, subtitle, null)
    }
}

@Composable
internal fun LeadResult(
    face: LeadFace,
    actions: List<LeadAction>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onMore: (() -> Unit)? = null,
) {
    val video = VideoStill.matches(face.imageUrl)
    val kind = face.subtitle.substringBefore(LABEL_BREAK)
    val detail = face.subtitle.substringAfter(LABEL_BREAK, "")
    Row(
        modifier
            .fillMaxWidth()
            .pressScale(onClick = onClick, scaleDown = 0.98f, onLongClick = onMore)
            .padding(start = DiscoverInset, end = DiscoverInset, top = 12.dp, bottom = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 18.dp)) {
            Text(
                kind,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    face.title,
                    style =
                        MaterialTheme.typography.headlineMedium.copy(
                            fontSize = if (video) 21.sp else 27.sp,
                            lineHeight = if (video) 25.sp else 31.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (face.verified) VerifiedBadge(Modifier.padding(start = 6.dp), size = 20.dp)
            }
            if (detail.isNotEmpty() || face.explicit) {
                Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    ExplicitMark(face.explicit, ink(0.6f))
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                Modifier.padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions.forEachIndexed { i, action ->
                    if (i == 0) LeadButton(action) else LeadIcon(action.icon, action.label, action.onClick)
                }
                if (onMore != null) LeadIcon(TablerIcons.MoreVertical, "More options", onMore)
            }
        }
        val shape = trackArtShape(face.imageUrl, if (face.circle) CircleShape else RoundedCornerShape(16.dp))
        ArtImage(
            url = remember(face.imageUrl) { squareArtUrl(face.imageUrl, if (video) 640 else 400) },
            modifier = Modifier.trackArtSize(face.imageUrl, if (video) LeadVideoArt else LeadArt).clip(shape).thumbnailBorder(shape),
            fallback = { ArtworkFallbackIcon() },
        )
    }
}

private const val LABEL_BREAK = " \u00B7 "

@Composable
private fun LeadButton(action: LeadAction) {
    Row(
        Modifier
            .pressScale(onClick = action.onClick, scaleDown = 0.95f, focusCorner = 999.dp)
            .height(LeadControl)
            .clip(CircleShape)
            .background(ink())
            .padding(start = 15.dp, end = 19.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(action.icon, null, tint = onInk(), modifier = Modifier.size(17.dp))
        Text(
            action.label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = onInk(),
            maxLines = 1,
        )
    }
}

@Composable
private fun LeadIcon(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .pressScale(onClick = onClick, scaleDown = 0.9f, focusCorner = 999.dp)
            .size(LeadControl)
            .clip(CircleShape)
            .background(ink(0.09f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = TextPrimary, modifier = Modifier.size(20.dp)) }
}

@Composable
internal fun Modifier.rowLine(shown: Boolean): Modifier {
    if (!shown) return this
    val color = ink(0.08f)
    return drawBehind {
        val inset = DiscoverInset.toPx()
        drawLine(color, Offset(inset, 0f), Offset(size.width - inset, 0f), strokeWidth = 0.75.dp.toPx())
    }
}
