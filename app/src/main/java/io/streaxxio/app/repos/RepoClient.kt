package io.streaxxio.app.repos

import com.lagradost.cloudstream3.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@Serializable
data class RepoManifest(
    val name: String? = null,
    val iconUrl: String? = null,
    val description: String? = null,
    val manifestVersion: Int? = 1,
    val pluginLists: List<String>? = null,
    val plugins: List<RepoPlugin>? = null,
)

@Serializable
data class RepoPlugin(
    val url: String,
    val status: Int = 1,
    val version: Int = 0,
    val apiVersion: Int? = 1,
    val name: String,
    val internalName: String,
    val authors: List<String>? = null,
    val description: String? = null,
    val repositoryUrl: String? = null,
    val tvTypes: List<String>? = null,
    val language: String? = null,
    val iconUrl: String? = null,
    val fileSize: Long? = null,
    val fileHash: String? = null,
)

@Serializable
data class PluginListWrapper(val plugins: List<RepoPlugin> = emptyList())

object RepoClient {

    val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(120, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    internal suspend fun text(url: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
            .build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) error("HTTP ${r.code} for $url")
            r.body?.string() ?: error("empty body for $url")
        }
    }

    suspend fun fetchManifest(url: String): RepoManifest =
        json.decodeFromString(text(url))

    suspend fun fetchPluginList(url: String): List<RepoPlugin> =
        json.decodeFromString(text(url))

    suspend fun fetchAllPlugins(repoUrl: String): List<RepoPlugin> {
        val manifest = fetchManifest(repoUrl)
        val all = mutableListOf<RepoPlugin>()
        for (listUrl in manifest.pluginLists ?: emptyList()) {
            val resolved = if (listUrl.startsWith("http")) listUrl
            else repoUrl.substringBeforeLast('/') + "/" + listUrl.trimStart('/')
            val raw = text(resolved)
            val fromArray = runCatching { json.decodeFromString<List<RepoPlugin>>(raw) }.getOrNull()
            if (fromArray != null) {
                all += fromArray
            } else {
                val wrapped = runCatching { json.decodeFromString<PluginListWrapper>(raw) }.getOrNull()
                if (wrapped != null) all += wrapped.plugins
            }
        }
        all += manifest.plugins ?: emptyList()
        return all
    }

    suspend fun downloadPlugin(pluginUrl: String, dest: File, expectedHash: String?): File =
        withContext(Dispatchers.IO) {
            val tmp = File(dest.parentFile, dest.name + ".tmp")
            val req = Request.Builder().url(pluginUrl)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                .build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) error("HTTP ${r.code} for $pluginUrl")
                tmp.outputStream().use { out -> r.body?.byteStream()?.copyTo(out) ?: error("empty body") }
            }
            if (!expectedHash.isNullOrBlank()) {
                val actual = "sha256-" + sha256(tmp)
                if (!actual.equals(expectedHash, ignoreCase = true)) {
                    tmp.delete()
                    error("hash mismatch for ${dest.name}")
                }
            }
            dest.parentFile?.mkdirs()
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            dest
        }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
