package com.gamut.feature.resolver

import com.gamut.core.model.Track
import com.gamut.core.model.TrackSource
import com.gamut.core.network.YoutubeCandidate
import com.gamut.core.network.isValidYoutubeVideoId
import com.gamut.core.player.CommentCursor
import com.gamut.core.player.CommentPage
import com.gamut.core.player.CommentsProvider
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CommentsRepository
    @Inject
    constructor(
        private val newPipe: NewPipeYoutubeSource,
        private val scorer: CandidateScorer,
        private val resolveTrackSource: ResolveTrackSourceUseCase,
    ) : CommentsProvider {
        override suspend fun load(track: Track): CommentPage {
            val own = track.youtubeVideoId?.takeIf { track.source == TrackSource.YOUTUBE && isValidYoutubeVideoId(it) }
            val video = if (own == null) musicVideo(track) else null
            val videoId = own ?: video?.videoId ?: resolveTrackSource(track).getOrThrow().youtubeVideoId
            return newPipe.comments(videoId).copy(videoTitle = video?.title ?: track.title)
        }

        override suspend fun more(cursor: CommentCursor): CommentPage = newPipe.moreComments(cursor)

        private suspend fun musicVideo(track: Track): YoutubeCandidate? =
            scorer
                .rank(newPipe.searchMusicVideos("${track.artist} ${track.title}"), track)
                .filter { it.score >= CandidateScorer.ACCEPT }
                .maxByOrNull { it.candidate.viewCount }
                ?.candidate
    }
