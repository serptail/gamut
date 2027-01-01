package com.gamut.core.player

import com.gamut.core.model.Track

class CommentCursor(
    val videoId: String,
    val page: Any,
)

data class TrackComment(
    val id: String,
    val author: String,
    val avatarUrl: String?,
    val text: String,
    val date: String,
    val likes: String,
    val replyCount: Int,
    val pinned: Boolean,
    val heartedByUploader: Boolean,
    val replies: CommentCursor?,
)

data class CommentPage(
    val comments: List<TrackComment>,
    val next: CommentCursor?,
    val videoTitle: String? = null,
    val disabled: Boolean = false,
)

interface CommentsProvider {
    suspend fun load(track: Track): CommentPage

    suspend fun more(cursor: CommentCursor): CommentPage
}
