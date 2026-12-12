package com.gamut

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.work.Configuration
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.gamut.account.ProfileStore
import com.gamut.core.database.DownloadIndex
import com.gamut.core.player.MusicPlayer
import com.gamut.core.player.NetworkMonitor
import com.gamut.image.NetworkRetryInterceptor
import com.gamut.core.sync.SyncManager
import com.gamut.feature.playerui.LyricsRepository
import com.gamut.feature.resolver.AndroidYtDlpEngine
import com.gamut.feature.resolver.AudioSourceRepository
import com.gamut.feature.resolver.DownloadStorage
import com.gamut.feature.resolver.ResolveTrackSourceUseCase
import com.gamut.feature.resolver.YtDlpUpdateWorker
import com.gamut.feature.search.ShazamSession
import com.gamut.onboarding.AutoBackup
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import javax.inject.Inject

@HiltAndroidApp
class GamutApplication :
    Application(),
    Configuration.Provider,
    ImageLoaderFactory {
    override val workManagerConfiguration: Configuration get() = Configuration.Builder().build()

    @Inject lateinit var ytDlp: AndroidYtDlpEngine

    @Inject lateinit var player: MusicPlayer

    @Inject lateinit var resolveTrackSource: ResolveTrackSourceUseCase

    @Inject lateinit var audioSources: AudioSourceRepository

    @Inject lateinit var downloadIndex: DownloadIndex

    @Inject lateinit var losslessStreams: com.gamut.feature.resolver.lossless.LosslessStreamResolver

    @Inject lateinit var downloadStorage: DownloadStorage

    @Inject lateinit var syncManager: SyncManager

    @Inject lateinit var profileStore: ProfileStore

    @Inject lateinit var shazamSession: ShazamSession

    @Inject lateinit var networkMonitor: NetworkMonitor

    override fun newImageLoader(): ImageLoader =
        ImageLoader
            .Builder(this)
            .components { add(NetworkRetryInterceptor(networkMonitor)) }
            .okHttpClient {
                OkHttpClient
                    .Builder()
                    .dispatcher(Dispatcher().apply { maxRequests = 64; maxRequestsPerHost = 16 })
                    .build()
            }.respectCacheHeaders(false)
            .crossfade(false)
            .build()

    override fun onCreate() {
        com.gamut.settings.SettingsDefaults.applyOnStartup(this)
        super.onCreate()
        LyricsRepository.init(this)
        com.gamut.core.player.audio.LosslessOutput.init(this)
        player.setSourceResolver { track, forceRefresh, onProgress ->
            if (!forceRefresh) {
                downloadStorage.playableUri(downloadIndex.pathFor(track.isrc))?.let {
                    return@setSourceResolver it.toString()
                }
            }
            losslessStreams.urlFor(track, fastOnly = true)?.let { return@setSourceResolver it }
            val source = resolveTrackSource(track).getOrNull() ?: return@setSourceResolver null
            onProgress(0.5f)
            audioSources.audioUrl(source.youtubeVideoId, forceRefresh).getOrNull()
        }
        player.setUpgradeResolver { track, force -> losslessStreams.urlFor(track, force = force) }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            ytDlp.warmUp()
            YtDlpUpdateWorker.schedule(applicationContext)
        }
        syncManager.start(CoroutineScope(SupervisorJob() + Dispatchers.Default))
        registerActivityLifecycleCallbacks(
            object : ActivityLifecycleCallbacks {
                private var started = 0
                private var lastSyncAt = 0L

                override fun onActivityStarted(activity: Activity) {
                    if (started++ == 0) shazamSession.appVisible = true
                    if (started == 1 && System.currentTimeMillis() - lastSyncAt > 30_000) {
                        lastSyncAt = System.currentTimeMillis()
                        syncManager.syncNow()
                    }
                }

                override fun onActivityStopped(activity: Activity) {
                    if (--started == 0) shazamSession.appVisible = false
                }

                override fun onActivityCreated(
                    activity: Activity,
                    savedInstanceState: Bundle?,
                ) {}

                override fun onActivityResumed(activity: Activity) {}

                override fun onActivityPaused(activity: Activity) {}

                override fun onActivitySaveInstanceState(
                    activity: Activity,
                    outState: Bundle,
                ) {}

                override fun onActivityDestroyed(activity: Activity) {}
            },
        )
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            profileStore.autoBackup.collect { AutoBackup.apply(applicationContext, it) }
        }
    }
}
