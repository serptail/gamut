package com.gamut.core.player

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import com.gamut.core.model.VideoStill
import com.gamut.core.player.auto.AutoArt
import com.google.common.util.concurrent.AsyncFunction
import com.google.common.util.concurrent.FutureCallback
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

@OptIn(UnstableApi::class)
internal class ArtworkLoader(
    context: Context,
) : BitmapLoader {
    private val delegate = DataSourceBitmapLoader.Builder(context).setMaximumOutputDimension(MAX_DIMENSION).build()
    private val lock = Any()
    private val inFlight = HashMap<String, ListenableFuture<Bitmap>>()
    private val cache =
        object : LruCache<String, Bitmap>(CACHE_BYTES) {
            override fun sizeOf(
                key: String,
                value: Bitmap,
            ): Int = value.byteCount
        }

    override fun supportsMimeType(mimeType: String): Boolean = delegate.supportsMimeType(mimeType)

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> = load("data:${data.size}:${data.contentHashCode()}") { delegate.decodeBitmap(data) }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val stills = VideoStill.candidates(uri.toString())
        if (stills.isEmpty()) return load("uri:$uri") { delegate.loadBitmap(uri) }
        return load("video:${VideoStill.idOf(uri.toString())}") { firstOf(stills) }
    }

    private fun firstOf(urls: List<String>): ListenableFuture<Bitmap> {
        val first = delegate.loadBitmap(Uri.parse(urls.first()))
        if (urls.size == 1) return first
        val next = AsyncFunction<Exception, Bitmap> { firstOf(urls.drop(1)) }
        return Futures.catchingAsync(first, Exception::class.java, next, MoreExecutors.directExecutor())
    }

    fun preload(url: String?) {
        val reachable = AutoArt.reachable(url) ?: return
        loadBitmap(Uri.parse(reachable))
    }

    suspend fun awaitReady(metadata: MediaMetadata) {
        val future = loadBitmapFromMetadata(metadata) ?: return
        if (future.isDone) return
        suspendCancellableCoroutine { continuation ->
            future.addListener({ if (continuation.isActive) continuation.resume(Unit) }, MoreExecutors.directExecutor())
        }
    }

    private fun load(
        key: String,
        start: () -> ListenableFuture<Bitmap>,
    ): ListenableFuture<Bitmap> =
        synchronized(lock) {
            cache.get(key)?.let { return Futures.immediateFuture(it) }
            inFlight[key]?.let { return Futures.nonCancellationPropagating(it) }
            val future = start()
            inFlight[key] = future
            Futures.addCallback(
                future,
                object : FutureCallback<Bitmap> {
                    override fun onSuccess(result: Bitmap) {
                        synchronized(lock) {
                            cache.put(key, result)
                            inFlight.remove(key)
                        }
                    }

                    override fun onFailure(t: Throwable) {
                        synchronized(lock) { inFlight.remove(key) }
                    }
                },
                MoreExecutors.directExecutor(),
            )
            Futures.nonCancellationPropagating(future)
        }

    private companion object {
        const val MAX_DIMENSION = 1024
        const val CACHE_BYTES = 16 * 1024 * 1024
    }
}
