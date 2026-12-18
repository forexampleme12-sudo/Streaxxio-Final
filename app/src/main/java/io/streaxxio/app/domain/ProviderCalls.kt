package io.streaxxio.app.domain

import com.lagradost.cloudstream3.HomePageResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.utils.ExtractorLink
import io.streaxxio.app.data.AnimeAudio
import io.streaxxio.app.plugins.PluginManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** UI-facing calls into the loaded CloudStream providers, with timeouts + isolation. */
object ProviderCalls {

    data class HomeRow(val id: String, val provider: String, val title: String, val items: List<SearchResponse>)
    data class SearchResult(val item: SearchResponse, val provider: String)
    data class LinksResult(val links: List<ExtractorLink>, val subtitles: List<SubtitleFile>, val error: String?)

    private val TYPES: Set<TvType> = TvType.entries.toSet()

    fun providersFor(types: Set<TvType>): List<MainAPI> =
        PluginManager.providers().filter { api ->
            val supported = api.supportedTypes.ifEmpty { TYPES }
            types.isEmpty() || supported.any { it in types }
        }

    suspend fun homeRows(types: Set<TvType>, audio: AnimeAudio): List<HomeRow> =
        withContext(Dispatchers.IO) {
            val providers = providersFor(types).filter { it.hasMainPage }.take(12)
            val rows = java.util.Collections.synchronizedList(mutableListOf<HomeRow>())
            val sem = Semaphore(4)
            coroutineScope {
                for (api in providers) {
                    launch {
                        sem.withPermit {
                            val request = api.mainPage.firstOrNull() ?: return@withPermit
                            val resp = try {
                                withTimeoutOrNull(20_000) {
                                    api.getMainPage(1, MainPageRequest(request.name, request.data, request.horizontalImages))
                                }
                            } catch (c: CancellationException) {
                                throw c
                            } catch (_: Throwable) {
                                null
                            } ?: return@withPermit
                            appendRows(rows, api, resp, audio)
                        }
                    }
                }
            }
            rows.toList()
        }

    private fun appendRows(
        rows: MutableList<HomeRow>,
        api: MainAPI,
        resp: HomePageResponse,
        audio: AnimeAudio,
    ) {
        for (list in resp.items) {
            val items = DubFilter.filter(list.list, audio)
            if (items.isEmpty()) continue
            rows += HomeRow(
                id = "${api.name}|${list.name}",
                provider = api.name,
                title = if (list.name.isBlank()) api.name else "${api.name} · ${list.name}",
                items = items,
            )
        }
    }

    suspend fun search(query: String, types: Set<TvType>, audio: AnimeAudio): List<SearchResult> =
        withContext(Dispatchers.IO) {
            val providers = providersFor(types)
            val out = java.util.Collections.synchronizedList(mutableListOf<SearchResult>())
            val sem = Semaphore(6)
            coroutineScope {
                for (api in providers) {
                    launch {
                        sem.withPermit {
                            val results = try {
                                withTimeoutOrNull(12_000) {
                                    api.search(query) ?: api.quickSearch(query)
                                }
                            } catch (c: CancellationException) {
                                throw c
                            } catch (_: Throwable) {
                                null
                            } ?: return@withPermit
                            for (sr in DubFilter.filter(results, audio)) {
                                out += SearchResult(sr, api.name)
                            }
                        }
                    }
                }
            }
            // de-duplicate identical titles/urls coming from several repos
            out.distinctBy { "${it.item.name}|${it.item.url}" }
        }

    suspend fun load(apiName: String, url: String): Pair<MainAPI, LoadResponse>? =
        withContext(Dispatchers.IO) {
            val api = PluginManager.providerByName(apiName) ?: return@withContext null
            val resp = try {
                withTimeoutOrNull(25_000) { api.load(url) }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
                null
            }
            resp?.let { api to it }
        }

    suspend fun links(apiName: String, data: String): LinksResult =
        withContext(Dispatchers.IO) {
            val api = PluginManager.providerByName(apiName)
                ?: return@withContext LinksResult(emptyList(), emptyList(), "Provider '$apiName' is not installed")
            val links = mutableListOf<ExtractorLink>()
            val subs = mutableListOf<SubtitleFile>()
            val error = try {
                val ok = withTimeoutOrNull(120_000) {
                    api.loadLinks(data, false, { s -> subs += s }, { l -> links += l })
                }
                when {
                    ok == null -> "Extraction timed out"
                    links.isEmpty() -> "No playable sources found"
                    else -> null
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                t.message ?: t.javaClass.simpleName
            }
            val sorted = links
                .distinctBy { it.url }
                .sortedWith(compareByDescending<ExtractorLink> { it.quality }.thenByDescending { it.isM3u8 })
            LinksResult(sorted, subs, if (sorted.isEmpty()) error else null)
        }
}
