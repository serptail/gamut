package com.gamut.feature.resolver

import com.gamut.core.common.TrackIdentity
import com.gamut.core.network.YoutubeAlbumHit
import com.gamut.core.network.YoutubeArtistHit
import com.gamut.core.network.YoutubeCandidate
import com.gamut.core.network.YoutubeMusicSearchSource
import com.gamut.core.network.YoutubeVideoPage
import com.gamut.core.network.isValidYoutubeVideoId
import com.gamut.core.player.CommentCursor
import com.gamut.core.player.CommentPage
import com.gamut.core.player.TrackComment
import com.gamut.core.player.StreamQuality
import kotlinx.coroutines.CancellationException
import okhttp3.Headers
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.comments.CommentsInfo
import org.schabi.newpipe.extractor.comments.CommentsInfoItem
import org.schabi.newpipe.extractor.stream.Description
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.VideoStream as NewPipeVideoStream
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import okhttp3.Request as OkHttpRequest

data class VideoOption(
    val url: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val codec: String,
    val bitrate: Int,
)

@Singleton
class NewPipeYoutubeSource
    @Inject
    constructor(
        @Named("youtube") private val client: OkHttpClient,
    ) : YoutubeMusicSearchSource {
        suspend fun audioUrl(
            videoId: String,
            quality: StreamQuality = StreamQuality.NORMAL,
        ): Result<String> =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    ensureInitialized()
                    Result.success(
                        StreamInfo.getInfo("https://www.youtube.com/watch?v=$videoId").audioStreams.pickFor(quality)
                            ?: error("NewPipe returned no direct audio stream"),
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    com.gamut.core.network.NetworkDiagnostics.record("newpipe-audio", "www.youtube.com", e)
                    Result.failure(e)
                }
            }

        private fun List<AudioStream>.pickFor(quality: StreamQuality): String? {
            val usable = filter { it.isUrl && it.content.isNotBlank() }
            val ordered =
                when (quality) {
                    StreamQuality.LOW -> {
                        usable.sortedWith(
                            compareByDescending<AudioStream> { it.format == MediaFormat.M4A }
                                .thenBy { if (it.averageBitrate > 0) it.averageBitrate else Int.MAX_VALUE },
                        )
                    }

                    StreamQuality.NORMAL -> {
                        usable.sortedWith(
                            compareByDescending<AudioStream> { it.format == MediaFormat.M4A }.thenByDescending { it.averageBitrate },
                        )
                    }

                    else -> {
                        usable.sortedByDescending { it.averageBitrate }
                    }
                }
            return ordered.firstOrNull()?.content
        }

        suspend fun bestAudioUrl(videoId: String): Result<String> =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    ensureInitialized()
                    Result.success(
                        StreamInfo
                            .getInfo("https://www.youtube.com/watch?v=$videoId")
                            .audioStreams
                            .asSequence()
                            .filter { it.isUrl }
                            .sortedByDescending { it.averageBitrate }
                            .map { it.content }
                            .firstOrNull { it.isNotBlank() }
                            ?: error("NewPipe returned no direct audio stream"),
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }

        override suspend fun searchSongs(query: String): List<YoutubeCandidate> =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    ensureInitialized()
                    val service = NewPipe.getService("YouTube")
                    val handler =
                        service.getSearchQHFactory().fromQuery(
                            query,
                            listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
                            "",
                        )
                    SearchInfo
                        .getInfo(service, handler)
                        .relatedItems
                        .filterIsInstance<StreamInfoItem>()
                        .mapNotNull { it.toCandidate() }
                        .take(25)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    com.gamut.core.network.NetworkDiagnostics.record("newpipe-search", "www.youtube.com", e)
                    emptyList()
                }
            }

        suspend fun searchMusicVideos(query: String): List<YoutubeCandidate> =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    ensureInitialized()
                    val service = NewPipe.getService("YouTube")
                    val handler =
                        service.getSearchQHFactory().fromQuery(
                            query,
                            listOf(YoutubeSearchQueryHandlerFactory.MUSIC_VIDEOS),
                            "",
                        )
                    SearchInfo
                        .getInfo(service, handler)
                        .relatedItems
                        .filterIsInstance<StreamInfoItem>()
                        .mapNotNull { it.toCandidate()?.copy(category = "videos", isMusicCatalog = false) }
                        .take(15)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyList()
                }
            }

        override suspend fun musicVideos(
            query: String,
            page: Any?,
        ): YoutubeVideoPage? =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    ensureInitialized()
                    val from = page as? VideoSearchPage
                    if (from != null) {
                        val service = NewPipe.getService("YouTube")
                        val handler = service.getSearchQHFactory().fromQuery(query, listOf(from.filter), "")
                        val more = SearchInfo.getMoreItems(service, handler, from.page)
                        return@withContext more.items.toVideoPage(more.nextPage, from.filter)
                    }
                    val first = firstVideoPage(query, YoutubeSearchQueryHandlerFactory.MUSIC_VIDEOS)
                    if (first.items.isNotEmpty()) first else firstVideoPage(query, YoutubeSearchQueryHandlerFactory.VIDEOS)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    com.gamut.core.network.NetworkDiagnostics.record("newpipe-videos", "music.youtube.com", e)
                    null
                }
            }

        private class VideoSearchPage(
            val filter: String,
            val page: Page,
        )

        private fun firstVideoPage(
            query: String,
            filter: String,
        ): YoutubeVideoPage {
            val service = NewPipe.getService("YouTube")
            val info = SearchInfo.getInfo(service, service.getSearchQHFactory().fromQuery(query, listOf(filter), ""))
            return info.relatedItems.toVideoPage(info.nextPage, filter)
        }

        private fun List<InfoItem>.toVideoPage(
            next: Page?,
            filter: String,
        ) = YoutubeVideoPage(
            items =
                filterIsInstance<StreamInfoItem>()
                    .filter { it.streamType == StreamType.VIDEO_STREAM && !it.isShortFormContent }
                    .mapNotNull { it.toCandidate()?.copy(category = "videos", isMusicCatalog = false) },
            next = next?.takeIf { Page.isValid(it) }?.let { VideoSearchPage(filter, it) },
        )

        suspend fun searchVideos(query: String): List<YoutubeCandidate> =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    ensureInitialized()
                    val service = NewPipe.getService("YouTube")
                    val handler =
                        service.getSearchQHFactory().fromQuery(
                            query,
                            listOf(YoutubeSearchQueryHandlerFactory.VIDEOS),
                            "",
                        )
                    SearchInfo
                        .getInfo(service, handler)
                        .relatedItems
                        .filterIsInstance<StreamInfoItem>()
                        .mapNotNull { it.toCandidate()?.copy(category = "videos", isMusicCatalog = false) }
                        .take(15)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyList()
                }
            }

        suspend fun videoOnlyStreams(videoId: String): Result<List<VideoOption>> =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    ensureInitialized()
                    Result.success(
                        StreamInfo
                            .getInfo("https://www.youtube.com/watch?v=$videoId")
                            .videoOnlyStreams
                            .asSequence()
                            .filter { it.isUrl && it.content.isNotBlank() }
                            .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
                            .map { it.toOption() }
                            .toList(),
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }

        private fun NewPipeVideoStream.toOption() =
            VideoOption(
                url = content,
                width = width,
                height = height,
                fps = fps,
                codec = codec.orEmpty(),
                bitrate = bitrate,
            )

        override suspend fun searchBroad(query: String): List<YoutubeCandidate> = emptyList()

        override suspend fun suggestions(query: String): List<String> =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    ensureInitialized()
                    NewPipe
                        .getService("YouTube")
                        .getSuggestionExtractor()
                        .suggestionList(query)
                        .orEmpty()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyList()
                }
            }

        override suspend fun searchArtists(query: String): List<YoutubeArtistHit> =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    ensureInitialized()
                    val service = NewPipe.getService("YouTube")
                    val handler =
                        service.getSearchQHFactory().fromQuery(
                            query,
                            listOf(YoutubeSearchQueryHandlerFactory.MUSIC_ARTISTS),
                            "",
                        )
                    SearchInfo
                        .getInfo(service, handler)
                        .relatedItems
                        .filterIsInstance<ChannelInfoItem>()
                        .map { item ->
                            YoutubeArtistHit(
                                name = item.name.orEmpty(),
                                thumbnailUrl =
                                    item.thumbnails
                                        .filter { it.url.isNotBlank() }
                                        .maxByOrNull { it.height.coerceAtLeast(0) * it.width.coerceAtLeast(0) }
                                        ?.url,
                                subscribers = item.subscriberCount.coerceAtLeast(0),
                            )
                        }.take(8)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    com.gamut.core.network.NetworkDiagnostics.record("newpipe-artist", "music.youtube.com", e)
                    emptyList()
                }
            }

        override suspend fun searchAlbums(query: String): List<YoutubeAlbumHit> =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    ensureInitialized()
                    val service = NewPipe.getService("YouTube")
                    val handler =
                        service.getSearchQHFactory().fromQuery(
                            query,
                            listOf(YoutubeSearchQueryHandlerFactory.MUSIC_ALBUMS),
                            "",
                        )
                    SearchInfo
                        .getInfo(service, handler)
                        .relatedItems
                        .filterIsInstance<PlaylistInfoItem>()
                        .mapNotNull { it.toAlbumHit() }
                        .take(8)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    com.gamut.core.network.NetworkDiagnostics.record("newpipe-album-search", "music.youtube.com", e)
                    emptyList()
                }
            }

        override suspend fun artistAlbums(artistName: String): List<YoutubeAlbumHit> =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    ensureInitialized()
                    val wanted = TrackIdentity.fold(artistName)
                    if (wanted.isBlank()) return@withContext emptyList()
                    val service = NewPipe.getService("YouTube")
                    val handler =
                        service.getSearchQHFactory().fromQuery(
                            artistName,
                            listOf(YoutubeSearchQueryHandlerFactory.MUSIC_ARTISTS),
                            "",
                        )
                    // An exact name match only: another artist's discography under this artist's name is worse than none.
                    val channel =
                        SearchInfo
                            .getInfo(service, handler)
                            .relatedItems
                            .filterIsInstance<ChannelInfoItem>()
                            .filter { TrackIdentity.fold(it.name.orEmpty()) == wanted }
                            .maxByOrNull { it.subscriberCount }
                            ?: return@withContext emptyList()
                    val channelUrl = canonicalChannelUrl(channel.url.orEmpty()) ?: return@withContext emptyList()
                    val tab =
                        ChannelInfo
                            .getInfo(service, channelUrl)
                            .tabs
                            .firstOrNull { ChannelTabs.ALBUMS in it.contentFilters }
                            ?: return@withContext emptyList()
                    val first = ChannelTabInfo.getInfo(service, tab)
                    val items = first.relatedItems.toMutableList()
                    var page = first.nextPage
                    var extraPages = 0
                    while (page != null && extraPages < MAX_RELEASE_PAGES) {
                        val more = ChannelTabInfo.getMoreItems(service, tab, page)
                        items += more.items
                        page = more.nextPage
                        extraPages++
                    }
                    items
                        .filterIsInstance<PlaylistInfoItem>()
                        .mapNotNull { it.toAlbumHit()?.copy(artist = artistName) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    com.gamut.core.network.NetworkDiagnostics.record("newpipe-artist-albums", "music.youtube.com", e)
                    emptyList()
                }
            }

        private fun canonicalChannelUrl(url: String): String? {
            val id = url.substringAfter("/channel/", "").substringBefore('/').substringBefore('?')
            return id.takeIf { it.startsWith("UC") && it.length >= 20 }?.let { "https://www.youtube.com/channel/$it" }
        }

        override suspend fun albumTracks(playlistUrl: String): List<YoutubeCandidate> =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    ensureInitialized()
                    val service = NewPipe.getService("YouTube")
                    val url = canonicalPlaylistUrl(playlistUrl) ?: return@withContext emptyList()
                    val info = PlaylistInfo.getInfo(service, url)
                    val items = info.relatedItems.toMutableList()
                    var page = info.nextPage
                    var extraPages = 0
                    while (page != null && items.size < MAX_ALBUM_TRACKS && extraPages < MAX_ALBUM_PAGES) {
                        val more = PlaylistInfo.getMoreItems(service, url, page)
                        items += more.items
                        page = more.nextPage
                        extraPages++
                    }
                    items.mapNotNull { it.toCandidate() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    com.gamut.core.network.NetworkDiagnostics.record("newpipe-album-tracks", "www.youtube.com", e)
                    emptyList()
                }
            }

        /** Album playlists are read through the regular YouTube playlist page, which the extractor handles best. */
        private fun canonicalPlaylistUrl(url: String): String? {
            val id = url.substringAfter("list=", "").substringBefore('&')
            return id.takeIf { it.length >= 10 }?.let { "https://www.youtube.com/playlist?list=$it" }
        }

        private fun PlaylistInfoItem.toAlbumHit(): YoutubeAlbumHit? {
            val link = url.orEmpty()
            if (!link.contains("list=")) return null
            return YoutubeAlbumHit(
                name = name.orEmpty(),
                artist = uploaderName.orEmpty(),
                playlistUrl = link,
                thumbnailUrl =
                    thumbnails
                        .filter { it.url.isNotBlank() }
                        .maxByOrNull { it.height.coerceAtLeast(0) * it.width.coerceAtLeast(0) }
                        ?.url,
            )
        }

        suspend fun comments(videoId: String): CommentPage =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                ensureInitialized()
                val info = CommentsInfo.getInfo(watchUrl(videoId)) ?: error("Comments are not supported")
                if (info.relatedItems.isEmpty() && !info.isCommentsDisabled) info.errors.firstOrNull()?.let { throw it }
                CommentPage(
                    comments = info.relatedItems.map { it.toTrackComment(videoId) },
                    next = info.nextPage.toCursor(videoId),
                    disabled = info.isCommentsDisabled,
                )
            }

        suspend fun moreComments(cursor: CommentCursor): CommentPage =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                ensureInitialized()
                val result = CommentsInfo.getMoreItems(ServiceList.YouTube, watchUrl(cursor.videoId), cursor.page as Page)
                CommentPage(
                    comments = result.items.map { it.toTrackComment(cursor.videoId) },
                    next = result.nextPage.toCursor(cursor.videoId),
                )
            }

        private fun watchUrl(videoId: String) = "https://www.youtube.com/watch?v=$videoId"

        private fun Page?.toCursor(videoId: String): CommentCursor? =
            if (this != null && Page.isValid(this)) CommentCursor(videoId, this) else null

        private fun CommentsInfoItem.toTrackComment(videoId: String): TrackComment {
            val raw = commentText.content
            val text =
                if (commentText.type == Description.Type.HTML) {
                    android.text.Html.fromHtml(raw, android.text.Html.FROM_HTML_MODE_COMPACT).toString().trim()
                } else {
                    raw
                }
            return TrackComment(
                id = commentId.orEmpty(),
                author = uploaderName.orEmpty(),
                avatarUrl = uploaderAvatars.firstOrNull()?.url,
                text = text,
                date = textualUploadDate.orEmpty(),
                likes = textualLikeCount.orEmpty(),
                replyCount = replyCount.coerceAtLeast(0),
                pinned = isPinned,
                heartedByUploader = isHeartedByUploader,
                replies = replies.toCursor(videoId),
            )
        }

        suspend fun warmUp() {
            runCatching { searchSongs("music") }
        }

        private fun StreamInfoItem.toCandidate(): YoutubeCandidate? {
            val videoId =
                url
                    .substringAfter("v=", missingDelimiterValue = "")
                    .substringBefore('&')
                    .takeIf(::isValidYoutubeVideoId) ?: return null
            val uploader = uploaderName.orEmpty()
            return YoutubeCandidate(
                videoId = videoId,
                title = name,
                channelName = uploader,
                channelIsTopicChannel = uploader.endsWith("- Topic", ignoreCase = true),
                durationMs = duration.coerceAtLeast(0) * 1_000L,
                viewCount = viewCount.coerceAtLeast(0),
                category = "songs",
                isMusicCatalog = true,
                thumbnailUrl =
                    thumbnails
                        .filter { it.url.isNotBlank() }
                        .maxByOrNull { it.height.coerceAtLeast(0) * it.width.coerceAtLeast(0) }
                        ?.url,
            )
        }

        private companion object {
            const val MAX_ALBUM_TRACKS = 300
            const val MAX_ALBUM_PAGES = 3
            const val MAX_RELEASE_PAGES = 3
        }

        @Synchronized
        private fun ensureInitialized() {
            if (NewPipe.getDownloader() == null) NewPipe.init(OkHttpDownloader(client))
        }
    }

@Singleton
class HybridYoutubeMusicSearchSource
    @Inject
    constructor(
        private val newPipe: NewPipeYoutubeSource,
        private val ytDlp: AndroidYtDlpEngine,
    ) : YoutubeMusicSearchSource {
        override suspend fun searchSongs(query: String): List<YoutubeCandidate> {
            val extracted = newPipe.searchSongs(query)
            return extracted.ifEmpty { ytDlp.searchSongs(query) }
        }

        override suspend fun searchBroad(query: String): List<YoutubeCandidate> = ytDlp.searchBroad(query)

        override suspend fun searchVideoUploads(query: String): List<YoutubeCandidate> =
            newPipe.searchMusicVideos(query).ifEmpty { newPipe.searchVideos(query) }

        override suspend fun musicVideos(
            query: String,
            page: Any?,
        ): YoutubeVideoPage? = newPipe.musicVideos(query, page)

        override suspend fun suggestions(query: String): List<String> = newPipe.suggestions(query)

        override suspend fun searchArtists(query: String): List<YoutubeArtistHit> = newPipe.searchArtists(query)

        override suspend fun searchAlbums(query: String): List<YoutubeAlbumHit> = newPipe.searchAlbums(query)

        override suspend fun artistAlbums(artistName: String): List<YoutubeAlbumHit> = newPipe.artistAlbums(artistName)

        override suspend fun albumTracks(playlistUrl: String): List<YoutubeCandidate> =
            newPipe.albumTracks(playlistUrl).ifEmpty { ytDlp.albumTracks(playlistUrl) }
    }

private class OkHttpDownloader(
    private val client: OkHttpClient,
) : Downloader() {
    override fun execute(request: Request): Response {
        val headers =
            Headers
                .Builder()
                .apply {
                    request.headers().forEach { (name, values) -> values.forEach { value -> add(name, value) } }
                }.build()
        val body = request.dataToSend()?.let { okhttp3.RequestBody.create(null, it) }
        val call =
            OkHttpRequest
                .Builder()
                .url(request.url())
                .headers(headers)
                .method(request.httpMethod(), body)
                .build()
        client.newCall(call).execute().use { response ->
            return Response(
                response.code,
                response.message,
                response.headers.toMultimap(),
                response.body?.string().orEmpty(),
                response.request.url.toString(),
            )
        }
    }
}
