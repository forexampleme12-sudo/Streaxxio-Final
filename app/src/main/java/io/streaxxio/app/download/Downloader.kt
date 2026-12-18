package io.streaxxio.app.download

import android.content.Context
import android.content.Intent
import io.streaxxio.app.data.DownloadRow
import io.streaxxio.app.data.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Resumable download queue backed by OkHttp ranged requests, surfaced through a
 * foreground service (StreaxxioDownloadService) so transfers survive app death.
 */
object Downloader {

    val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _downloads = MutableStateFlow<List<DownloadRow>>(emptyList())
    val downloads: StateFlow<List<DownloadRow>> = _downloads

    @Volatile private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        refresh()
        scope.launch {
            Store.resetRunningDownloads()
            val pending = Store.downloads().any { it.status == 0 }
            if (pending) startQueue(context.applicationContext)
        }
    }

    fun refresh() {
        val ctx = appContext ?: return
        scope.launch { _downloads.value = Store.downloads() }
    }

    fun dir(context: Context): File = File(context.filesDir, "downloads").apply { mkdirs() }

    suspend fun enqueue(context: Context, title: String, url: String, headers: Map<String, String>) {
        val ext = runCatching {
            val path = java.net.URI(url).path ?: ""
            path.substringAfterLast('.', "").takeIf { it.length in 2..5 && it.all { c -> c.isLetterOrDigit() } }
                ?: "mp4"
        }.getOrDefault("mp4")
        val safe = title.replace(Regex("[^A-Za-z0-9._ -]"), "_").trim().ifBlank { "video" }
        var dest = File(dir(context), "$safe.$ext")
        var n = 1
        while (dest.exists()) dest = File(dir(context), "$safe ($n).${ext}").also { n++ }
        Store.addDownload(title, url, dest.absolutePath, headers)
        refresh()
        startQueue(context)
    }

    fun startQueue(context: Context) {
        val intent = Intent(context, StreaxxioDownloadService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun cancel(context: Context, row: DownloadRow) {
        scope.launch {
            Store.updateDownload(row.id, row.doneBytes, row.totalBytes, 4)
            File(row.filePath).delete()
            refresh()
        }
    }

    fun remove(context: Context, row: DownloadRow) {
        scope.launch {
            Store.deleteDownload(row.id)
            if (row.status != 2) File(row.filePath).delete()
            refresh()
        }
    }

    /**
     * Runs one queued item to completion. Returns true if more items may exist.
     * Supports HTTP resume via `Range` when a partial file is present.
     */
    internal suspend fun processOne(row: DownloadRow): Boolean {
        val dest = File(row.filePath)
        var done = if (dest.exists()) dest.length() else 0L
        Store.updateDownload(row.id, done, row.totalBytes, 1)
        refresh()

        val request = Request.Builder().url(row.url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
            .apply { row.headers.forEach { (k, v) -> if (!k.equals("user-agent", true)) header(k, v) } }
            .apply { if (done > 0) header("Range", "bytes=$done-") }
            .build()

        try {
            http.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) {
                    Store.updateDownload(row.id, done, row.totalBytes, 3)
                    refresh()
                    return true
                }
                if (resp.code == 200) {
                    // server ignored range → restart from zero
                    done = 0L
                    if (dest.exists()) dest.delete()
                }
                val body = resp.body ?: run {
                    Store.updateDownload(row.id, done, row.totalBytes, 3)
                    refresh()
                    return true
                }
                val contentLen = body.contentLength()
                val total = when {
                    resp.code == 206 -> {
                        val rangeTotal = resp.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
                        rangeTotal ?: (if (contentLen >= 0) done + contentLen else row.totalBytes)
                    }
                    contentLen >= 0 -> contentLen
                    else -> row.totalBytes
                }
                dest.parentFile?.mkdirs()
                val append = done > 0 && resp.code == 206
                dest.outputStream().use { out ->
                    if (append) out.flush()
                    body.byteStream().use { input ->
                        val buf = ByteArray(128 * 1024)
                        var lastFlush = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            done += n
                            val now = System.currentTimeMillis()
                            if (now - lastFlush > 700) {
                                lastFlush = now
                                Store.updateDownload(row.id, done, total, 1)
                                refresh()
                            }
                        }
                    }
                }
                val status = if (total > 0 && done >= total) 2 else if (contentLen < 0 && resp.code == 200) 2 else 3
                Store.updateDownload(row.id, done, if (total > 0) total else done, status)
                refresh()
            }
        } catch (t: Throwable) {
            Store.updateDownload(row.id, done, row.totalBytes, if (done > 0) 0 else 3)
            refresh()
        }
        return true
    }
}
