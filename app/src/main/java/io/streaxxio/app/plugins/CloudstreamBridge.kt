package io.streaxxio.app.plugins

import io.streaxxio.app.data.CatalogItem
import io.streaxxio.app.data.HybridCatalogBridge
import io.streaxxio.app.data.PluginCatalogProvider
import io.streaxxio.app.data.ResolvedStream
import io.streaxxio.app.domain.ProviderCalls

object CloudstreamBridge : PluginCatalogProvider {

    fun install() {
        HybridCatalogBridge.pluginProvider = this
    }

    override suspend fun fetchPluginItems(): List<CatalogItem> {
        val providers = PluginManager.providers()
        if (providers.isEmpty()) return emptyList()
        val out = mutableListOf<CatalogItem>()
        for (api in providers) {
            val firstPage = api.mainPage.firstOrNull() ?: continue
            val resp = runCatching { api.getMainPage(1, firstPage) }.getOrNull() ?: continue
            for (list in resp.items) {
                for (sr in list.list) {
                    out += CatalogItem(
                        apiName = api.name,
                        title = sr.name ?: "",
                        posterUrl = sr.posterUrl,
                        pageUrl = sr.url,
                        kind = sr.type?.name ?: "movie",
                    )
                }
            }
        }
        return out
    }

    override suspend fun resolveStream(item: CatalogItem): ResolvedStream? {
        // 1. Load the detail page to get the real data string
        val loaded = ProviderCalls.load(item.apiName, item.pageUrl) ?: return null
        val (_, loadResponse) = loaded
        // 2. Extract data string from MovieLoadResponse or Episode
        val data = when (loadResponse) {
            is com.lagradost.cloudstream3.MovieLoadResponse -> loadResponse.dataUrl
            is com.lagradost.cloudstream3.AnimeLoadResponse -> {
                loadResponse.episodes.values.flatten().firstOrNull()?.data
            }
            is com.lagradost.cloudstream3.TvSeriesLoadResponse -> {
                loadResponse.episodes.firstOrNull()?.data
            }
            else -> null
        } ?: return null
        // 3. Resolve extractor links
        val links = ProviderCalls.links(item.apiName, data).links
        val best = links.firstOrNull() ?: return null
        return ResolvedStream(best.url, best.headers)
    }
}
