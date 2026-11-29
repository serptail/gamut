package com.gamut.core.cast

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.Cast
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaSeekOptions
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManager
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.images.WebImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import com.google.android.gms.cast.MediaMetadata as CastMetadata

class CastController private constructor(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val server = CastMediaServer(appContext)
    private val router: MediaRouter by lazy { MediaRouter.getInstance(appContext) }

    private val mutableState = MutableStateFlow<CastState>(CastState.Unavailable)
    val state: StateFlow<CastState> = mutableState.asStateFlow()

    private val mutableDevices = MutableStateFlow<List<CastDevice>>(emptyList())

    val devices: StateFlow<List<CastDevice>> = mutableDevices.asStateFlow()

    private val mutableStatus = MutableStateFlow(RemoteStatus())

    val status: StateFlow<RemoteStatus> = mutableStatus.asStateFlow()

    private val mutableEvents = MutableSharedFlow<CastEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<CastEvent> = mutableEvents.asSharedFlow()

    private var initStarted = false
    private var castContext: CastContext? = null
    private var sessionManager: SessionManager? = null
    private var session: CastSession? = null
    private var client: RemoteMediaClient? = null
    private var sessionActive = false

    private var discoveryWanted = false
    private var discoveryCallback: MediaRouter.Callback? = null
    private var selector: MediaRouteSelector? = null

    private var userEnding = false
    private var switching = false
    private var switchSnapshot: RemoteStatus? = null

    private var loadToken = 0
    private var loadPending = false
    private var loadedId: String? = null
    private var finishedFor: String? = null
    private var failedFor: String? = null

    val isActive: Boolean get() = sessionActive && client != null

    fun ensureInitialized() {
        if (initStarted) return
        initStarted = true
        try {
            CastContext
                .getSharedInstance(appContext, Dispatchers.IO.asExecutor())
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        onContext(task.result)
                    } else {
                        Log.w(TAG, "Cast is not available on this device", task.exception)
                    }
                }
        } catch (error: RuntimeException) {
            Log.w(TAG, "Cast is not available on this device", error)
        }
    }

    private fun onContext(context: CastContext) {
        castContext = context
        sessionManager = context.sessionManager
        sessionManager?.addSessionManagerListener(sessionListener, CastSession::class.java)
        mutableState.value = CastState.Ready
        context.sessionManager.currentCastSession
            ?.takeIf { it.isConnected }
            ?.let(::sessionUp)
        if (discoveryWanted) startRouteDiscovery()
    }

    fun startDiscovery() {
        discoveryWanted = true
        if (castContext != null) startRouteDiscovery()
    }

    fun stopDiscovery() {
        discoveryWanted = false
        discoveryCallback?.let { runCatching { router.removeCallback(it) } }
        discoveryCallback = null
        selector = null
        mutableDevices.value = emptyList()
    }

    private fun startRouteDiscovery() {
        if (discoveryCallback != null) {
            refreshDevices()
            return
        }
        val castSelector = castContext?.mergedSelector ?: return
        selector = castSelector
        val callback =
            object : MediaRouter.Callback() {
                override fun onRouteAdded(
                    router: MediaRouter,
                    route: MediaRouter.RouteInfo,
                ) = refreshDevices()

                override fun onRouteRemoved(
                    router: MediaRouter,
                    route: MediaRouter.RouteInfo,
                ) = refreshDevices()

                override fun onRouteChanged(
                    router: MediaRouter,
                    route: MediaRouter.RouteInfo,
                ) = refreshDevices()

                override fun onRouteSelected(
                    router: MediaRouter,
                    selectedRoute: MediaRouter.RouteInfo,
                    reason: Int,
                    requestedRoute: MediaRouter.RouteInfo,
                ) = refreshDevices()

                override fun onRouteUnselected(
                    router: MediaRouter,
                    route: MediaRouter.RouteInfo,
                    reason: Int,
                ) = refreshDevices()
            }
        discoveryCallback = callback
        router.addCallback(
            castSelector,
            callback,
            MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY or MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN,
        )
        refreshDevices()
    }

    private fun refreshDevices() {
        val castSelector = selector ?: return
        mutableDevices.value =
            router.routes
                .filter { it.isCastRoute(castSelector) }
                .map { route ->
                    CastDevice(
                        id = route.id,
                        name = route.name,
                        description = route.description?.takeIf { it.isNotBlank() },
                        selected = route.isSelected,
                        connecting = route.connectionState == MediaRouter.RouteInfo.CONNECTION_STATE_CONNECTING,
                    )
                }.sortedWith(compareByDescending<CastDevice> { it.selected }.thenBy { it.name.lowercase() })
    }

    private fun MediaRouter.RouteInfo.isCastRoute(castSelector: MediaRouteSelector): Boolean =
        isEnabled && !isDefault && !isSystemRoute && matchesSelector(castSelector)

    fun connect(deviceId: String) {
        val castSelector = selector ?: return
        val route = router.routes.firstOrNull { it.id == deviceId && it.isCastRoute(castSelector) } ?: return
        if (route.isSelected) return
        if (sessionActive) {
            switching = true
            switchSnapshot = snapshot()
        }
        router.selectRoute(route)
    }

    fun disconnect() {
        userEnding = true
        sessionManager?.endCurrentSession(true)
    }

    fun setVolume(volume: Float) {
        val current = session ?: return
        val level = volume.coerceIn(0f, 1f)
        runCatching { current.setVolume(level.toDouble()) }.onFailure { Log.w(TAG, "Could not set the Cast volume", it) }
        (mutableState.value as? CastState.Connected)?.let { mutableState.value = it.copy(volume = level) }
    }

    private val sessionListener =
        object : SessionManagerListener<CastSession> {
            override fun onSessionStarting(session: CastSession) {
                mutableState.value = CastState.Connecting(session.castDevice?.friendlyName)
            }

            override fun onSessionStarted(
                session: CastSession,
                sessionId: String,
            ) = sessionUp(session)

            override fun onSessionStartFailed(
                session: CastSession,
                error: Int,
            ) = sessionFailed()

            override fun onSessionEnding(session: CastSession) = sessionDown(userEnding = userEnding)

            override fun onSessionEnded(
                session: CastSession,
                error: Int,
            ) {
                sessionDown(userEnding = userEnding)
                userEnding = false
            }

            override fun onSessionResuming(
                session: CastSession,
                sessionId: String,
            ) {
                mutableState.value = CastState.Connecting(session.castDevice?.friendlyName)
            }

            override fun onSessionResumed(
                session: CastSession,
                wasSuspended: Boolean,
            ) = sessionUp(session)

            override fun onSessionResumeFailed(
                session: CastSession,
                error: Int,
            ) = sessionFailed()

            override fun onSessionSuspended(
                session: CastSession,
                reason: Int,
            ) = sessionDown(userEnding = false)
        }

    private val castListener =
        object : Cast.Listener() {
            override fun onVolumeChanged() {
                val current = session ?: return
                val level = current.volume.toFloat().coerceIn(0f, 1f)
                (mutableState.value as? CastState.Connected)?.let { mutableState.value = it.copy(volume = level) }
            }
        }

    private val clientCallback =
        object : RemoteMediaClient.Callback() {
            override fun onStatusUpdated() = publishStatus()
        }

    private fun sessionUp(newSession: CastSession) {
        val remote = newSession.remoteMediaClient ?: return
        if (sessionActive) detach()
        session = newSession
        client = remote
        remote.registerCallback(clientCallback)
        newSession.addCastListener(castListener)
        sessionActive = true
        switching = false
        switchSnapshot = null
        loadedId = null
        loadPending = false
        mutableStatus.value = RemoteStatus()
        mutableState.value =
            CastState.Connected(
                deviceName = newSession.castDevice?.friendlyName ?: "Cast device",
                volume = newSession.volume.toFloat().coerceIn(0f, 1f),
            )
    }

    private fun sessionDown(userEnding: Boolean) {
        if (!sessionActive) return
        val last = snapshot()
        sessionActive = false
        detach()
        loadToken++
        mutableState.value = CastState.Ready
        mutableStatus.value = RemoteStatus()
        server.stop()
        mutableEvents.tryEmit(CastEvent.Disconnected(last = last, byUser = userEnding, switching = switching))
    }

    private fun sessionFailed() {
        if (sessionActive) return
        mutableState.value = CastState.Ready
        val last = switchSnapshot
        if (switching && last != null) {
            mutableEvents.tryEmit(CastEvent.Disconnected(last = last, byUser = false, switching = false))
        }
        switching = false
        switchSnapshot = null
    }

    private fun detach() {
        client?.unregisterCallback(clientCallback)
        session?.removeCastListener(castListener)
        client = null
        session = null
    }

    fun load(
        item: CastItem,
        positionMs: Long,
        autoplay: Boolean,
    ) {
        val remote = client ?: return
        val token = ++loadToken
        val start = positionMs.coerceAtLeast(0L)
        loadedId = item.id
        loadPending = true
        finishedFor = null
        failedFor = null
        mutableStatus.value = RemoteStatus(item.id, RemoteState.BUFFERING, start, item.durationMs)
        scope.launch {
            val info = withContext(Dispatchers.IO) { mediaInfoFor(item) }
            if (token != loadToken || client !== remote) return@launch
            if (info == null) return@launch failItem(item.id)
            val request =
                MediaLoadRequestData
                    .Builder()
                    .setMediaInfo(info)
                    .setAutoplay(autoplay)
                    .setCurrentTime(start)
                    .build()
            remote.load(request).setResultCallback { result ->
                if (token != loadToken) return@setResultCallback
                loadPending = false
                if (result.status.isSuccess) publishStatus() else failItem(item.id)
            }
        }
    }

    fun play() {
        client?.play()
    }

    fun pause() {
        client?.pause()
    }

    fun seekTo(positionMs: Long) {
        client?.seek(MediaSeekOptions.Builder().setPosition(positionMs.coerceAtLeast(0L)).build())
    }

    fun positionMs(): Long {
        val remote = client ?: return -1L
        return if (loadPending) mutableStatus.value.positionMs else remote.approximateStreamPosition.coerceAtLeast(0L)
    }

    private fun mediaInfoFor(item: CastItem): MediaInfo? {
        val source = Uri.parse(item.url)
        val local = source.scheme.equals("file", ignoreCase = true) || source.scheme.equals("content", ignoreCase = true)
        val url = if (local) server.urlFor(source) ?: return null else item.url
        val metadata =
            CastMetadata(CastMetadata.MEDIA_TYPE_MUSIC_TRACK).apply {
                putString(CastMetadata.KEY_TITLE, item.title)
                item.artist?.let { putString(CastMetadata.KEY_ARTIST, it) }
                item.album?.let { putString(CastMetadata.KEY_ALBUM_TITLE, it) }
                item.artworkUrl?.takeIf { it.startsWith("http") }?.let { addImage(WebImage(Uri.parse(it))) }
            }
        val contentType =
            if (local) {
                audioMimeFor(source.lastPathSegment?.substringAfterLast('.', "").orEmpty()) ?: "audio/mp4"
            } else {
                streamContentType(item.url)
            }
        return MediaInfo
            .Builder(url)
            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
            .setContentType(contentType)
            .setMetadata(metadata)
            .setCustomData(JSONObject().put("id", item.id))
            .build()
    }

    private fun publishStatus() {
        val remote = client ?: return
        val id = loadedId ?: return
        if (loadPending) return
        val state =
            when (remote.playerState) {
                MediaStatus.PLAYER_STATE_PLAYING -> {
                    RemoteState.PLAYING
                }

                MediaStatus.PLAYER_STATE_PAUSED -> {
                    RemoteState.PAUSED
                }

                MediaStatus.PLAYER_STATE_BUFFERING, MediaStatus.PLAYER_STATE_LOADING -> {
                    RemoteState.BUFFERING
                }

                MediaStatus.PLAYER_STATE_IDLE -> {
                    when (remote.idleReason) {
                        MediaStatus.IDLE_REASON_FINISHED -> {
                            if (finishedFor != id) {
                                finishedFor = id
                                mutableEvents.tryEmit(CastEvent.ItemFinished(id))
                            }
                        }

                        MediaStatus.IDLE_REASON_ERROR -> {
                            failItem(id)
                        }
                    }
                    return
                }

                else -> {
                    return
                }
            }
        val known = mutableStatus.value
        mutableStatus.value =
            RemoteStatus(
                itemId = id,
                state = state,
                positionMs = remote.approximateStreamPosition.coerceAtLeast(0L),
                durationMs = remote.streamDuration.takeIf { it > 0L } ?: known.durationMs,
            )
    }

    private fun failItem(id: String) {
        if (failedFor == id) return
        failedFor = id
        mutableEvents.tryEmit(CastEvent.ItemFailed(id))
    }

    private fun snapshot(): RemoteStatus {
        val remote = client
        val known = mutableStatus.value
        if (remote == null || loadPending || known.itemId == null) return known
        val state =
            when (remote.playerState) {
                MediaStatus.PLAYER_STATE_PLAYING -> RemoteState.PLAYING
                MediaStatus.PLAYER_STATE_PAUSED -> RemoteState.PAUSED
                MediaStatus.PLAYER_STATE_BUFFERING, MediaStatus.PLAYER_STATE_LOADING -> RemoteState.BUFFERING
                else -> known.state
            }
        return known.copy(state = state, positionMs = remote.approximateStreamPosition.coerceAtLeast(0L))
    }

    companion object {
        private const val TAG = "GamutCast"

        @Volatile private var instance: CastController? = null

        fun get(context: Context): CastController =
            instance ?: synchronized(this) {
                instance ?: CastController(context.applicationContext).also { instance = it }
            }
    }
}
