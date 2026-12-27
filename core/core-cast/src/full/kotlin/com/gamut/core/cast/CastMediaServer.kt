package com.gamut.core.cast

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import android.webkit.MimeTypeMap
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

internal class CastMediaServer(
    private val context: Context,
) {
    private val served = ConcurrentHashMap<String, Uri>()
    private var server: ServerSocket? = null
    private var pool: ExecutorService? = null

    @Synchronized
    fun urlFor(source: Uri): String? {
        val host = lanAddress() ?: return null
        val socket = ensureStarted() ?: return null
        val token = UUID.randomUUID().toString().replace("-", "")
        served[token] = source
        return "http://$host:${socket.localPort}/m/$token"
    }

    @Synchronized
    fun stop() {
        served.clear()
        runCatching { server?.close() }
        server = null
        pool?.shutdownNow()
        pool = null
    }

    @Synchronized
    private fun ensureStarted(): ServerSocket? {
        server?.takeIf { !it.isClosed }?.let { return it }
        val socket =
            try {
                ServerSocket(0, BACKLOG)
            } catch (error: IOException) {
                Log.w(TAG, "Could not open the local media server", error)
                return null
            }
        val executor = Executors.newCachedThreadPool()
        server = socket
        pool = executor
        Thread(
            {
                while (!socket.isClosed) {
                    val client =
                        try {
                            socket.accept()
                        } catch (_: IOException) {
                            break
                        }
                    try {
                        executor.execute { serve(client) }
                    } catch (_: RejectedExecutionException) {
                        runCatching { client.close() }
                    }
                }
            },
            "gamut-cast-server",
        ).apply {
            isDaemon = true
            start()
        }
        return socket
    }

    private fun serve(client: Socket) {
        try {
            client.use { socket ->
                socket.soTimeout = READ_TIMEOUT_MS
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.ISO_8859_1))
                val requestLine = reader.readLine()
                if (requestLine != null) {
                    val headers = HashMap<String, String>()
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                        val colon = line.indexOf(':')
                        if (colon > 0) {
                            headers[line.substring(0, colon).trim().lowercase(Locale.US)] = line.substring(colon + 1).trim()
                        }
                    }
                    val out = BufferedOutputStream(socket.getOutputStream())
                    respond(requestLine, headers, out)
                    out.flush()
                }
            }
        } catch (_: IOException) {
        } catch (error: RuntimeException) {
            Log.w(TAG, "Cast media request failed", error)
        }
    }

    private fun respond(
        requestLine: String,
        headers: Map<String, String>,
        out: OutputStream,
    ) {
        val parts = requestLine.split(' ')
        val method = parts.getOrNull(0).orEmpty()
        val path = parts.getOrNull(1).orEmpty()
        val source = if (path.startsWith(ROUTE)) served[path.removePrefix(ROUTE).substringBefore('?')] else null
        if (source == null || (method != "GET" && method != "HEAD")) {
            writeHead(out, "404 Not Found", emptyMap())
            return
        }
        val opened = open(source)
        if (opened == null) {
            writeHead(out, "404 Not Found", emptyMap())
            return
        }
        opened.use { file ->
            val length = file.length
            val type = mimeOf(source)
            val rangeHeader = headers["range"]
            val range = rangeHeader?.let { parseRange(it, length) }
            if (rangeHeader != null && range == null) {
                writeHead(out, "416 Range Not Satisfiable", mapOf("Content-Range" to "bytes */$length"))
                return
            }
            val first = range?.first ?: 0L
            val last = range?.last ?: (length - 1)
            val count = if (length == 0L) 0L else last - first + 1
            val common =
                linkedMapOf(
                    "Content-Type" to type,
                    "Content-Length" to count.toString(),
                    "Accept-Ranges" to "bytes",
                    "Access-Control-Allow-Origin" to "*",
                )
            if (range != null) {
                common["Content-Range"] = "bytes $first-$last/$length"
                writeHead(out, "206 Partial Content", common)
            } else {
                writeHead(out, "200 OK", common)
            }
            if (method == "GET" && count > 0) copy(file.channel, first, count, out)
        }
    }

    private fun copy(
        channel: FileChannel,
        start: Long,
        count: Long,
        out: OutputStream,
    ) {
        channel.position(start)
        val buffer = ByteBuffer.allocate(CHUNK)
        var remaining = count
        while (remaining > 0) {
            buffer.clear()
            if (remaining < buffer.capacity()) buffer.limit(remaining.toInt())
            val read = channel.read(buffer)
            if (read < 0) break
            out.write(buffer.array(), 0, read)
            remaining -= read
        }
    }

    private fun writeHead(
        out: OutputStream,
        status: String,
        headers: Map<String, String>,
    ) {
        val head =
            buildString {
                append("HTTP/1.1 ").append(status).append("\r\n")
                headers.forEach { (name, value) -> append(name).append(": ").append(value).append("\r\n") }
                if (!headers.containsKey("Content-Length")) append("Content-Length: 0\r\n")
                append("Connection: close\r\n\r\n")
            }
        out.write(head.toByteArray(Charsets.ISO_8859_1))
    }

    private fun parseRange(
        header: String,
        length: Long,
    ): LongRange? {
        if (length <= 0) return null
        val spec = header.trim().removePrefix("bytes=").substringBefore(',').trim()
        val dash = spec.indexOf('-')
        if (dash < 0) return null
        val head = spec.substring(0, dash)
        val tail = spec.substring(dash + 1)
        if (head.isEmpty()) {
            val suffix = tail.toLongOrNull() ?: return null
            if (suffix <= 0) return null
            return maxOf(0L, length - suffix)..(length - 1)
        }
        val first = head.toLongOrNull() ?: return null
        val last = if (tail.isEmpty()) length - 1 else (tail.toLongOrNull() ?: return null).coerceAtMost(length - 1)
        return if (first in 0..last) first..last else null
    }

    private class Opened(
        val channel: FileChannel,
        val length: Long,
        private val owner: Closeable,
    ) : Closeable {
        override fun close() {
            runCatching { owner.close() }
        }
    }

    private fun open(source: Uri): Opened? =
        try {
            if (source.scheme.equals("file", ignoreCase = true)) {
                val stream = FileInputStream(File(source.path.orEmpty()))
                Opened(stream.channel, stream.channel.size(), stream)
            } else {
                val descriptor = context.contentResolver.openFileDescriptor(source, "r")
                if (descriptor == null) {
                    null
                } else if (descriptor.statSize < 0) {
                    descriptor.close()
                    null
                } else {
                    val stream = ParcelFileDescriptor.AutoCloseInputStream(descriptor)
                    Opened(stream.channel, descriptor.statSize, stream)
                }
            }
        } catch (error: IOException) {
            Log.w(TAG, "Could not open $source for Cast", error)
            null
        } catch (error: SecurityException) {
            Log.w(TAG, "No access to $source for Cast", error)
            null
        }

    private fun mimeOf(source: Uri): String {
        if (source.scheme.equals("content", ignoreCase = true)) {
            context.contentResolver
                .getType(source)
                ?.takeIf { it.startsWith("audio/") }
                ?.let { return it }
        }
        val extension = source.lastPathSegment?.substringAfterLast('.', "").orEmpty()
        return audioMimeFor(extension)
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.lowercase(Locale.US))
            ?: DEFAULT_MIME
    }

    private fun lanAddress(): String? =
        runCatching {
            NetworkInterface
                .getNetworkInterfaces()
                .toList()
                .filter { it.isUp && !it.isLoopback }
                .sortedByDescending { it.name.startsWith("wlan") }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .firstOrNull { it.isSiteLocalAddress }
                ?.hostAddress
        }.getOrNull()

    private companion object {
        const val TAG = "CastMediaServer"
        const val ROUTE = "/m/"
        const val BACKLOG = 16
        const val READ_TIMEOUT_MS = 30_000
        const val CHUNK = 64 * 1024
        const val DEFAULT_MIME = "audio/mp4"
    }
}
