package io.streaxxio.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object MediaDownloader {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queueMutex = Mutex()
    @Volatile private var running = false

    fun enqueueAndStart(
        context: Context,
        title: String,
        streamUrl: String,
        headers: Map<String, String> = emptyMap(),
    ) {
        val safeName = title.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(60)
        val ext = when {
            streamUrl.contains(".m3u8", ignoreCase = true) -> "m3u8"
            streamUrl.contains(".mkv", ignoreCase = true) -> "mkv"
            else -> "mp4"
        }
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "downloads")
        if (!dir.exists()) dir.mkdirs()
        val dest = File(dir, "${safeName}_${System.currentTimeMillis()}.$ext")

        scope.launch {
            Store.addDownload(
                title = title,
                url = streamUrl,
                filePath = dest.absolutePath,
                headers = headers,
            )
            drainQueue()
        }
    }

    fun startPendingDownloads() {
        scope.launch {
            Store.resetRunningDownloads()
            drainQueue()
        }
    }

    private suspend fun drainQueue() {
        queueMutex.withLock {
            if (running) return
            running = true
        }
        try {
            while (true) {
                val next = Store.nextQueuedDownload() ?: break
                downloadOne(next)
            }
        } finally {
            queueMutex.withLock { running = false }
        }
    }

    private suspend fun downloadOne(row: DownloadRow) {
        Store.updateDownload(row.id, row.doneBytes, row.totalBytes, status = 1)
        val outFile = File(row.filePath)
        outFile.parentFile?.mkdirs()

        runCatching {
            val conn = (URL(row.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", row.headers["User-Agent"] ?: "Streaxxio/1.0 (Android)")
                row.headers.forEach { (k, v) ->
                    if (!k.equals("User-Agent", ignoreCase = true)) {
                        setRequestProperty(k, v)
                    }
                }
            }

            val total = conn.contentLengthLong.coerceAtLeast(0L)
            var done = 0L
            var lastReport = 0L

            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        done += read
                        val now = System.currentTimeMillis()
                        if (now - lastReport > 350L) {
                            Store.updateDownload(row.id, done, total, status = 1)
                            lastReport = now
                        }
                    }
                }
            }
            Store.updateDownload(row.id, done, total.coerceAtLeast(done), status = 2)
        }.onFailure {
            Store.updateDownload(row.id, row.doneBytes, row.totalBytes, status = 3)
        }
    }
}
