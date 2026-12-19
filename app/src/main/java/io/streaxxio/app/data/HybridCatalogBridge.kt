package io.streaxxio.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface PluginCatalogProvider {
    suspend fun fetchPluginItems(): List<CatalogItem>
    suspend fun resolveStream(item: CatalogItem): ResolvedStream?
}

data class ResolvedStream(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
)

object HybridCatalogBridge {
    @Volatile var pluginProvider: PluginCatalogProvider? = null

    suspend fun fetchAllItems(syncReposFirst: Boolean = true): List<CatalogItem> =
        withContext(Dispatchers.IO) {
            val jsonItems = if (syncReposFirst) {
                runCatching { RepoSync.syncAllEnabledRepos() }.getOrDefault(RepoSync.cachedItems)
            } else {
                RepoSync.cachedItems
            }

            val pluginItems = pluginProvider?.let { provider ->
                runCatching { provider.fetchPluginItems() }.getOrDefault(emptyList())
            }.orEmpty()

            (pluginItems + jsonItems).distinctBy { "${it.apiName}|${it.pageUrl}" }
        }

    suspend fun resolveForPlayback(item: CatalogItem): ResolvedStream? =
        withContext(Dispatchers.IO) {
            if (item.streamUrl.isNotBlank()) {
                return@withContext ResolvedStream(item.streamUrl, item.headers)
            }
            pluginProvider?.resolveStream(item)
        }
}
