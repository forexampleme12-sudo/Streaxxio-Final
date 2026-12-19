package io.streaxxio.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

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
        runCatching {
            HlsDownloader.downloadStream(row) { done, total ->
                Store.updateDownload(row.id, done, total, status = 1)
            }
            val size = File(row.filePath).length()
            Store.updateDownload(row.id, size, size, status = 2)
        }.onFailure {
            Store.updateDownload(row.id, row.doneBytes, row.totalBytes, status = 3)
        }
    }
}
