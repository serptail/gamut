package com.gamut.feature.playerui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.SheetEmpty
import com.gamut.core.designsystem.SheetHeader
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.ink
import com.gamut.core.model.Track
import com.gamut.core.player.CommentCursor
import com.gamut.core.player.CommentPage
import com.gamut.core.player.CommentsProvider
import com.gamut.core.player.TrackComment
import com.gamut.feature.playerui.components.PlayerSpinner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class CommentList(
    val comments: List<TrackComment> = emptyList(),
    val next: CommentCursor? = null,
    val loading: Boolean = false,
    val failed: Boolean = false,
)

private suspend fun attempt(block: suspend () -> CommentPage): CommentPage? =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.w("Comments", "load failed", e)
        null
    }

private object CommentsCache {
    private val pages = android.util.LruCache<String, CommentPage>(20)

    fun peek(track: Track): CommentPage? = pages.get(track.isrc)

    suspend fun load(
        track: Track,
        provider: CommentsProvider,
    ): CommentPage = peek(track) ?: provider.load(track).also { pages.put(track.isrc, it) }
}

internal class CommentPreview(
    val page: CommentPage?,
    val loading: Boolean,
)

@Composable
internal fun rememberCommentPreview(
    track: Track,
    provider: CommentsProvider,
): CommentPreview {
    var page by remember(track.isrc) { mutableStateOf(CommentsCache.peek(track)) }
    var loading by remember(track.isrc) { mutableStateOf(page == null) }
    LaunchedEffect(track.isrc) {
        if (page == null) {
            delay(1_200)
            page = attempt { CommentsCache.load(track, provider) }
            loading = false
        }
    }
    return remember(page, loading) { CommentPreview(page, loading) }
}

@Composable
internal fun CommentsPeek(
    track: Track,
    provider: CommentsProvider,
    onClick: () -> Unit,
) {
    val preview = rememberCommentPreview(track, provider)
    val page = preview.page
    val loading = preview.loading
    val comments = page?.comments.orEmpty().take(5)
    var index by remember(track.isrc) { mutableStateOf(0) }
    LaunchedEffect(comments.size) {
        while (comments.size > 1) {
            delay(6_000)
            index = (index + 1) % comments.size
        }
    }
    val font = rememberLyricsFont()

    Column(
        Modifier
            .fillMaxWidth()
            .bounceClickable(onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Comments", color = Color.White, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("See all", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(16.dp))
        when {
            loading -> PlayerSpinner(Modifier.size(22.dp), color = Color.White.copy(alpha = 0.7f))
            comments.isNotEmpty() -> Crossfade(targetState = index, animationSpec = tween(500), label = "comment") { i ->
                val comment = comments[i.coerceIn(comments.indices)]
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        comment.author,
                        color = Color.White.copy(alpha = 0.55f),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        comment.text,
                        color = Color.White,
                        style = TextStyle(fontFamily = font, fontSize = 22.sp, lineHeight = 30.sp),
                        minLines = 3,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            else -> Text(
                when {
                    page == null -> "Couldn\u2019t load a preview"
                    page?.disabled == true -> "Comments are turned off"
                    else -> "No comments yet"
                },
                color = Color.White.copy(alpha = 0.7f),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CommentsSheet(
    track: Track,
    provider: CommentsProvider,
    onDismiss: () -> Unit,
) {
    GamutSheet(onDismiss = onDismiss) {
        CommentsThread(track, provider) { SheetHeader("Comments", Modifier.padding(horizontal = 16.dp), subtitle = it) }
    }
}

@Composable
internal fun CommentsThread(
    track: Track,
    provider: CommentsProvider,
    header: @Composable (String?) -> Unit,
) {
    var retry by remember { mutableStateOf(0) }
    var first by remember(track.isrc, retry) { mutableStateOf<CommentPage?>(null) }
    var failed by remember(track.isrc, retry) { mutableStateOf(false) }
    var thread by remember(track.isrc, retry) { mutableStateOf(CommentList()) }
    val replies = remember(track.isrc, retry) { androidx.compose.runtime.mutableStateMapOf<String, CommentList>() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(track.isrc, retry) {
        val page = attempt { CommentsCache.load(track, provider) }
        if (page == null) {
            failed = true
        } else {
            thread = CommentList(page.comments, page.next)
            first = page
        }
    }

    fun loadMore() {
        val cursor = thread.next ?: return
        if (thread.loading) return
        val target = thread
        thread = CommentList(target.comments, cursor, loading = true)
        scope.launch {
            val page = attempt { provider.more(cursor) }
            thread =
                if (page == null) {
                    CommentList(target.comments, cursor, failed = true)
                } else {
                    CommentList((target.comments + page.comments).distinctBy { it.id }, page.next)
                }
        }
    }

    fun loadReplies(comment: TrackComment) {
        val current = replies[comment.id] ?: CommentList(next = comment.replies)
        val cursor = current.next ?: return
        if (current.loading) return
        replies[comment.id] = CommentList(current.comments, cursor, loading = true)
        scope.launch {
            val page = attempt { provider.more(cursor) }
            replies[comment.id] =
                if (page == null) {
                    CommentList(current.comments, cursor, failed = true)
                } else {
                    CommentList((current.comments + page.comments).distinctBy { it.id }, page.next)
                }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        header(first?.videoTitle)
        val page = first
        when {
            failed -> Column(Modifier.fillMaxWidth().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                SheetEmpty(TablerIcons.Info, "Couldn\u2019t load comments", body = "Check your connection and try again.")
                Action("Try again") { retry++ }
            }
            page == null -> Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                PlayerSpinner(Modifier.size(32.dp), color = ink())
            }
            thread.comments.isEmpty() -> SheetEmpty(
                TablerIcons.Message,
                if (page.disabled) "Comments are turned off" else "No comments yet",
                Modifier.navigationBarsPadding(),
            )
            else -> LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
                items(thread.comments) { comment ->
                    CommentRow(comment)
                    val open = replies[comment.id]
                    open?.comments?.forEach { CommentRow(it, Modifier.padding(start = 46.dp)) }
                    val label =
                        when {
                            open?.loading == true -> "Loading\u2026"
                            open?.failed == true -> "Couldn\u2019t load replies. Retry"
                            open == null && comment.replies != null ->
                                if (comment.replyCount > 0) "View replies (${comment.replyCount})" else "View replies"
                            open?.next != null -> "More replies"
                            else -> null
                        }
                    if (label != null) Action(label, Modifier.padding(start = 36.dp)) { loadReplies(comment) }
                }
                if (thread.next != null) {
                    item {
                        val label =
                            when {
                                thread.loading -> "Loading\u2026"
                                thread.failed -> "Couldn\u2019t load more. Retry"
                                else -> "Load more comments"
                            }
                        Action(label) { loadMore() }
                    }
                }
            }
        }
    }
}

@Composable
private fun Action(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Text(
        label,
        color = ink(),
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.labelLarge,
        modifier = modifier.bounceClickable(onClick = onClick).padding(10.dp),
    )
}

@Composable
private fun CommentRow(
    comment: TrackComment,
    modifier: Modifier = Modifier,
) {
    var expanded by remember(comment.id) { mutableStateOf(false) }
    Row(modifier.fillMaxWidth().bounceClickable { expanded = !expanded }.padding(vertical = 10.dp)) {
        AsyncImage(
            model = comment.avatarUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(34.dp).clip(CircleShape).background(ink(0.1f)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                listOfNotNull("Pinned".takeIf { comment.pinned }, comment.author, comment.date)
                    .filter { it.isNotBlank() }
                    .joinToString(" \u00B7 "),
                color = ink(0.6f),
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                comment.text,
                color = ink(),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (expanded) Int.MAX_VALUE else 6,
                overflow = TextOverflow.Ellipsis,
            )
            val footer =
                listOfNotNull(
                    comment.likes.takeIf { it.isNotBlank() && it != "0" }?.let { "\u2665 $it" },
                    "Liked by creator".takeIf { comment.heartedByUploader },
                ).joinToString(" \u00B7 ")
            if (footer.isNotEmpty()) Text(footer, color = ink(0.6f), style = MaterialTheme.typography.labelMedium)
        }
    }
}
