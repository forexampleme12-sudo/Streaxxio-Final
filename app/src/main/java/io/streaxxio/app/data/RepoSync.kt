package io.streaxxio.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class CatalogItem(
    val apiName: String,
    val title: String,
    val posterUrl: String?,
    val pageUrl: String,
    val kind: String, // "movie" | "anime" | "episode"
    val streamUrl: String = "",
    val headers: Map<String, String> = emptyMap(),
    val year: Int? = null,
    val rating: String? = null,
)

object RepoSync {
    @Volatile var cachedItems: List<CatalogItem> = emptyList()
        private set

    suspend fun syncAllEnabledRepos(): List<CatalogItem> = withContext(Dispatchers.IO) {
        val repos = Store.repos().filter { it.enabled }
        val now = System.currentTimeMillis()
        val collected = mutableListOf<CatalogItem>()

        for (repo in repos) {
            runCatching {
                val raw = fetchText(repo.url)
                val parsed = parseManifest(repo, raw)
                parsed.plugins.forEach { Store.upsertPlugin(it) }
                collected += parsed.items
                Store.touchRepoSync(repo.url, now)
            }
        }

        if (collected.isNotEmpty()) {
            cachedItems = collected.distinctBy { "${it.apiName}|${it.pageUrl}" }
        }
        cachedItems
    }

    private data class ParsedManifest(
        val plugins: List<PluginRow>,
        val items: List<CatalogItem>,
    )

    private fun parseManifest(repo: RepoRow, rawJson: String): ParsedManifest {
        val root = JSONObject(rawJson)
        val pluginsArr = root.optJSONArray("plugins") ?: JSONArray()
        val itemsArr = root.optJSONArray("items") ?: JSONArray()

        val plugins = buildList {
            for (i in 0 until pluginsArr.length()) {
                val obj = pluginsArr.optJSONObject(i) ?: continue
                val tvTypes = obj.optJSONArray("tvTypes")?.let { arr ->
                    (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
                } ?: listOf("Movie")
                add(
                    PluginRow(
                        internalName = obj.optString("internalName", obj.optString("name", "plugin_$i")),
                        repoUrl = repo.url,
                        name = obj.optString("name", "Extension"),
                        url = obj.optString("url", repo.url),
                        version = obj.optInt("version", 1),
                        language = obj.optString("language").takeIf { it.isNotBlank() },
                        tvTypes = tvTypes,
                        iconUrl = obj.optString("iconUrl").takeIf { it.isNotBlank() },
                        description = obj.optString("description").takeIf { it.isNotBlank() },
                        status = obj.optInt("status", 1),
                        fileHash = obj.optString("fileHash").takeIf { it.isNotBlank() },
                        installed = false,
                        filePath = null,
                        autoInstall = obj.optBoolean("autoInstall", false),
                    )
                )
            }
        }

        val items = buildList {
            for (i in 0 until itemsArr.length()) {
                val obj = itemsArr.optJSONObject(i) ?: continue
                val title = obj.optString("title").takeIf { it.isNotBlank() } ?: continue
                val pageUrl = obj.optString("pageUrl", obj.optString("url", repo.url))
                val headersObj = obj.optJSONObject("headers")
                val headers = buildMap {
                    if (headersObj != null) {
                        headersObj.keys().forEach { k -> put(k, headersObj.optString(k)) }
                    }
                }
                add(
                    CatalogItem(
                        apiName = obj.optString("apiName", repo.name),
                        title = title,
                        posterUrl = obj.optString("posterUrl").takeIf { it.isNotBlank() },
                        pageUrl = pageUrl,
                        kind = obj.optString("kind", "movie"),
                        streamUrl = obj.optString("streamUrl", ""),
                        headers = headers,
                        year = obj.optInt("year").takeIf { it > 0 },
                        rating = obj.optString("rating").takeIf { it.isNotBlank() },
                    )
                )
            }
        }

        return ParsedManifest(plugins, items)
    }

    private fun fetchText(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 15_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Streaxxio/1.0 (Android)")
        }
        return conn.inputStream.bufferedReader().use { it.readText() }
    }
}
