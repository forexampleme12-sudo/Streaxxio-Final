package io.streaxxio.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream3.TvType
import io.streaxxio.app.data.AnimeAudio
import io.streaxxio.app.data.CatalogItem
import io.streaxxio.app.data.MediaDownloader
import io.streaxxio.app.data.Prefs
import io.streaxxio.app.data.ProgressRow
import io.streaxxio.app.data.RepoSync
import io.streaxxio.app.data.Store
import io.streaxxio.app.domain.ProviderCalls
import io.streaxxio.app.repos.RepoStore
import io.streaxxio.app.ui.EmptyState
import io.streaxxio.app.ui.FilterChip
import io.streaxxio.app.ui.NavBus
import io.streaxxio.app.ui.PosterCard
import io.streaxxio.app.ui.SectionHeader
import io.streaxxio.app.ui.components.AmbientCornerSearchButton
import io.streaxxio.app.ui.components.DynamicSearchIsland
import io.streaxxio.app.ui.theme.GlassSurface
import io.streaxxio.app.ui.theme.LocalGlass
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val TYPE_FILTERS = listOf(
    "All" to emptySet<TvType>(),
    "Movies" to setOf(TvType.Movie),
    "TV" to setOf(TvType.TvSeries),
    "Anime" to setOf(TvType.Anime, TvType.AnimeMovie, TvType.OVA),
)

@Composable
fun HomeScreen(
    onOpenDetail: (apiName: String, url: String) -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val glass = LocalGlass.current
    val context = LocalContext.current

    var selectedType by remember { mutableIntStateOf(0) }
    var rows by remember { mutableStateOf<List<ProviderCalls.HomeRow>>(emptyList()) }
    var catalog by remember { mutableStateOf<List<CatalogItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var continueItems by remember { mutableStateOf(emptyList<ProgressRow>()) }
    val syncing by RepoStore.syncing.collectAsState()
    val syncMessage by RepoStore.syncMessage.collectAsState()
    val audio by Prefs.animeAudio(context).collectAsState(initial = AnimeAudio.DUBBED)

    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedPlugin by remember { mutableStateOf<String?>(null) }

    val pluginNames = remember(catalog) { catalog.map { it.apiName }.distinct().sorted() }
    val islandResults = remember(catalog, searchQuery, selectedPlugin) {
        catalog.filter { item ->
            val matchesPlugin = selectedPlugin == null || item.apiName == selectedPlugin
            val matchesQuery = searchQuery.isBlank() || item.title.contains(searchQuery, ignoreCase = true)
            matchesPlugin && matchesQuery
        }.take(20)
    }

    suspend fun refresh() {
        loading = true
        error = null
        val types = TYPE_FILTERS[selectedType].second
        val result = runCatching { ProviderCalls.homeRows(types, audio) }
        result.fold(
            onSuccess = { rows = it },
            onFailure = { error = it.message ?: "Failed to load home" },
        )
        catalog = runCatching { RepoSync.syncAllEnabledRepos() }.getOrDefault(emptyList())
        continueItems = runCatching { Store.recentProgress(12) }.getOrDefault(emptyList())
        loading = false
    }

    LaunchedEffect(selectedType, audio) { refresh() }
    LaunchedEffect(Unit) {
        while (syncing) delay(500)
        if (rows.isEmpty()) refresh()
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
                ) {
                    Text("STREAXXIO", style = MaterialTheme.typography.headlineMedium, color = glass.highText)
                    Text(
                        when {
                            syncing -> syncMessage ?: "Syncing repositories…"
                            else -> "CloudStream sources · ${audio.label.lowercase()} anime"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.midText
                    )
                }
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(TYPE_FILTERS.size) { i ->
                        FilterChip(
                            label = TYPE_FILTERS[i].first,
                            selected = selectedType == i,
                            onClick = { selectedType = i }
                        )
                    }
                }
            }

            if (continueItems.isNotEmpty()) {
                item { SectionHeader("Continue watching") }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(continueItems, key = { it.key }) { p ->
                            PosterCard(
                                title = p.title,
                                posterUrl = p.posterUrl,
                                onClick = {
                                    if (p.kind == "movie") {
                                        NavBus.play = NavBus.PlayArgs(
                                            apiName = p.apiName, data = p.data, title = p.title,
                                            poster = p.posterUrl, pageUrl = p.pageUrl,
                                            kind = "movie", startMs = p.positionMs,
                                        )
                                        onOpenPlayer()
                                    } else {
                                        onOpenDetail(p.apiName, p.pageUrl)
                                    }
                                },
                                modifier = Modifier.width(116.dp)
                            )
                        }
                    }
                }
            }

            when {
                loading && rows.isEmpty() && catalog.isEmpty() -> item {
                    EmptyState(if (syncing) (syncMessage ?: "Setting up your sources…") else "Loading home…")
                }

                error != null && rows.isEmpty() && catalog.isEmpty() -> item {
                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        EmptyState(error ?: "Error")
                        GlassSurface(shape = RoundedCornerShape(50), animated = false) {
                            Text(
                                "Retry",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable { scope.launch { refresh() } }
                                    .padding(horizontal = 18.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                rows.isEmpty() && catalog.isEmpty() && !loading -> item {
                    EmptyState("No providers yet — open Settings and sync a CloudStream repository.")
                }
            }

            items(rows, key = { it.id }) { row ->
                SectionHeader(row.title)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(row.items, key = { "${it.name}|${it.url}" }) { item ->
                        PosterCard(
                            title = item.name ?: "",
                            posterUrl = item.posterUrl,
                            badge = item.type?.name?.takeIf { it != "Others" },
                            onClick = { onOpenDetail(item.apiName ?: "", item.url) },
                            modifier = Modifier.width(116.dp)
                        )
                    }
                }
            }

            if (catalog.isNotEmpty() && rows.isEmpty()) {
                item { SectionHeader("Catalog") }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(catalog, key = { "${it.apiName}|${it.pageUrl}" }) { item ->
                            PosterCard(
                                title = item.title,
                                posterUrl = item.posterUrl,
                                badge = item.apiName,
                                onClick = { onOpenDetail(item.apiName, item.pageUrl) },
                                modifier = Modifier.width(116.dp)
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }

        DynamicSearchIsland(
            expanded = searchExpanded,
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            pluginNames = pluginNames,
            selectedPlugin = selectedPlugin,
            onSelectPlugin = { selectedPlugin = it },
            results = islandResults,
            onStream = { item ->
                searchExpanded = false
                if (item.streamUrl.isNotBlank()) {
                    NavBus.play = NavBus.PlayArgs(
                        apiName = item.apiName,
                        data = item.streamUrl,
                        title = item.title,
                        poster = item.posterUrl,
                        pageUrl = item.pageUrl,
                        kind = item.kind,
                        headers = item.headers,
                    )
                    onOpenPlayer()
                } else {
                    onOpenDetail(item.apiName, item.pageUrl)
                }
            },
            onDownload = { item ->
                if (item.streamUrl.isNotBlank()) {
                    MediaDownloader.enqueueAndStart(
                        context = context,
                        title = item.title,
                        streamUrl = item.streamUrl,
                        headers = item.headers,
                    )
                }
            },
            onClose = { searchExpanded = false },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp),
        )

        if (!searchExpanded) {
            AmbientCornerSearchButton(
                onClick = { searchExpanded = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 92.dp),
            )
        }
    }
}
