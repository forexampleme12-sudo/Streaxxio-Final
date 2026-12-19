package io.streaxxio.app.data

import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object HlsDownloader {

    suspend fun downloadStream(
        row: DownloadRow,
        onProgress: suspend (doneBytes: Long, totalBytes: Long) -> Unit,
    ) {
        val outFile = File(row.filePath)
        outFile.parentFile?.mkdirs()

        if (!row.url.contains(".m3u8", ignoreCase = true)) {
            downloadDirect(row.url, row.headers, outFile, onProgress)
            return
        }

        val playlistText = fetchText(row.url, row.headers)
        val baseUrl = URL(row.url)
        val mediaPlaylistUrl = resolveMediaPlaylist(baseUrl, playlistText, row.headers)
        val mediaText = if (mediaPlaylistUrl == row.url) {
            playlistText
        } else {
            fetchText(mediaPlaylistUrl, row.headers)
        }

        val mediaBase = URL(mediaPlaylistUrl)
        val segments = mediaText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { URL(mediaBase, it).toString() }
            .toList()

        require(segments.isNotEmpty()) { "Empty HLS playlist" }

        val totalSegments = segments.size.toLong()
        var doneBytes = 0L

        FileOutputStream(outFile, false).use { out ->
            segments.forEachIndexed { index, segUrl ->
                val conn = openConn(segUrl, row.headers)
                conn.inputStream.use { input ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        doneBytes += read
                    }
                }
                val estimatedTotal = ((doneBytes.toDouble() / (index + 1)) * totalSegments).toLong()
                onProgress(doneBytes, estimatedTotal.coerceAtLeast(doneBytes))
            }
        }
        onProgress(doneBytes, doneBytes)
    }

    private fun resolveMediaPlaylist(
        base: URL,
        playlistText: String,
        headers: Map<String, String>,
    ): String {
        val variants = mutableListOf<Pair<Int, String>>()
        val lines = playlistText.lineSequence().map { it.trim() }.toList()
        for (i in lines.indices) {
            val line = lines[i]
            if (line.startsWith("#EXT-X-STREAM-INF:")) {
                val bw = Regex("""BANDWIDTH=(\d+)""").find(line)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                val uri = lines.getOrNull(i + 1)?.takeIf { it.isNotEmpty() && !it.startsWith("#") }
                if (uri != null) variants += bw to URL(base, uri).toString()
            }
        }
        if (variants.isEmpty()) return base.toString()
        return variants.maxByOrNull { it.first }?.second ?: base.toString()
    }

    private suspend fun downloadDirect(
        url: String,
        headers: Map<String, String>,
        outFile: File,
        onProgress: suspend (doneBytes: Long, totalBytes: Long) -> Unit,
    ) {
        val conn = openConn(url, headers)
        val total = conn.contentLengthLong.coerceAtLeast(0L)
        var done = 0L
        var lastEmit = 0L

        conn.inputStream.use { input ->
            FileOutputStream(outFile).use { out ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                    done += read
                    val now = System.currentTimeMillis()
                    if (now - lastEmit > 350L) {
                        onProgress(done, total)
                        lastEmit = now
                    }
                }
            }
        }
        onProgress(done, total.coerceAtLeast(done))
    }

    private fun fetchText(url: String, headers: Map<String, String>): String =
        openConn(url, headers).inputStream.bufferedReader().use { it.readText() }

    private fun openConn(url: String, headers: Map<String, String>): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", headers["User-Agent"] ?: "Streaxxio/1.0 (Android)")
            headers.forEach { (k, v) ->
                if (!k.equals("User-Agent", ignoreCase = true)) setRequestProperty(k, v)
            }
        }
}
