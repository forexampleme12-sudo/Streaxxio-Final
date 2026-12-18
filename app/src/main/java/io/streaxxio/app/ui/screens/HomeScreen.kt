package io.streaxxio.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream3.TvType
import io.streaxxio.app.data.AnimeAudio
import io.streaxxio.app.data.Prefs
import io.streaxxio.app.data.ProgressRow
import io.streaxxio.app.data.Store
import io.streaxxio.app.domain.ProviderCalls
import io.streaxxio.app.repos.RepoStore
import io.streaxxio.app.ui.EmptyState
import io.streaxxio.app.ui.FilterChip
import io.streaxxio.app.ui.NavBus
import io.streaxxio.app.ui.PosterCard
import io.streaxxio.app.ui.SectionHeader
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
    onOpenPlayer: (NavBus.PlayArgs) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val glass = LocalGlass.current
    val context = LocalContext.current

    var selectedType by remember { mutableIntStateOf(0) }
    var rows by remember { mutableStateOf<List<ProviderCalls.HomeRow>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var continueItems by remember { mutableStateOf(emptyList<ProgressRow>()) }
    val syncing by RepoStore.syncing.collectAsState()
    val syncMessage by RepoStore.syncMessage.collectAsState()
    val audio by Prefs.animeAudio(context).collectAsState(initial = AnimeAudio.DUBBED)

    suspend fun refresh() {
        loading = true
        error = null
        val types = TYPE_FILTERS[selectedType].second
        val result = runCatching { ProviderCalls.homeRows(types, audio) }
        result.fold(
            onSuccess = { rows = it },
            onFailure = { error = it.message ?: "Failed to load home" },
        )
        continueItems = runCatching { Store.recentProgress(12) }.getOrDefault(emptyList())
        loading = false
    }

    LaunchedEffect(selectedType, audio) { refresh() }
    LaunchedEffect(Unit) {
        // first-run repo sync may still be running; refresh once it settles
        while (syncing) delay(500)
        if (rows.isEmpty()) refresh()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
            ) {
                Text(
                    "Streaxxio",
                    style = MaterialTheme.typography.headlineMedium,
                    color = glass.highText
                )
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
                                    val args = NavBus.PlayArgs(
                                        apiName = p.apiName, data = p.data, title = p.title,
                                        poster = p.posterUrl, pageUrl = p.pageUrl,
                                        kind = "movie", startMs = p.positionMs,
                                    )
                                    NavBus.play = args
                                    onOpenPlayer(args)
                                } else {
                                    NavBus.detailApi = p.apiName
                                    NavBus.detailUrl = p.pageUrl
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
            loading && rows.isEmpty() -> item {
                EmptyState(if (syncing) (syncMessage ?: "Setting up your sources…") else "Loading home…")
            }

            error != null && rows.isEmpty() -> item {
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

            rows.isEmpty() && !loading -> item {
                EmptyState("No providers yet — open Extensions and sync a CloudStream repository.")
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

        item { Spacer(Modifier.height(8.dp)) }
    }
}
