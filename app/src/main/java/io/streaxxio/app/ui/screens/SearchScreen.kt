package io.streaxxio.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream3.TvType
import io.streaxxio.app.data.AnimeAudio
import io.streaxxio.app.data.Prefs
import io.streaxxio.app.domain.ProviderCalls
import io.streaxxio.app.ui.EmptyState
import io.streaxxio.app.ui.FilterChip
import io.streaxxio.app.ui.GridContentPadding
import io.streaxxio.app.ui.LoadingDots
import io.streaxxio.app.ui.PosterCard
import io.streaxxio.app.ui.theme.LocalGlass
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SEARCH_TYPES = listOf(
    "All" to emptySet<TvType>(),
    "Movies" to setOf(TvType.Movie),
    "TV" to setOf(TvType.TvSeries),
    "Anime" to setOf(TvType.Anime, TvType.AnimeMovie, TvType.OVA),
)

@Composable
fun SearchScreen(onOpenDetail: (apiName: String, url: String) -> Unit) {
    val glass = LocalGlass.current
    val context = LocalContext.current

    var query by remember { mutableStateOf("") }
    var selectedType by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<List<ProviderCalls.SearchResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val audio by Prefs.animeAudio(context).collectAsState(initial = AnimeAudio.DUBBED)

    var searchJob by remember { mutableStateOf<Job?>(null) }

    fun runSearch() {
        val q = query.trim()
        if (q.isEmpty()) return
        searchJob?.cancel()
        searchJob = kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.Dispatchers.Main.immediate
        ).let { scope ->
            scope.launch {
                loading = true
                error = null
                val types = SEARCH_TYPES[selectedType].second
                val res = runCatching { ProviderCalls.search(q, types, audio) }
                res.fold(
                    onSuccess = { results = it; searched = true },
                    onFailure = { error = it.message ?: "Search failed" },
                )
                loading = false
            }
        }
    }

    LaunchedEffect(selectedType, audio) {
        if (searched) runSearch()
    }
    // debounce typing
    LaunchedEffect(query, selectedType, audio) {
        if (query.trim().length >= 3) {
            delay(700)
            runSearch()
        }
    }

    Column(Modifier.fillMaxSize()) {
        TextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search movies, TV, anime…", color = glass.midText) },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = glass.tint,
                unfocusedContainerColor = glass.tint,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = MaterialTheme.colorScheme.primary,
                focusedTextColor = glass.highText,
                unfocusedTextColor = glass.highText,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SEARCH_TYPES.size) { i ->
                FilterChip(
                    label = SEARCH_TYPES[i].first,
                    selected = selectedType == i,
                    onClick = { selectedType = i }
                )
            }
        }

        when {
            loading -> LoadingDots()
            error != null -> EmptyState(error ?: "Error")
            results.isEmpty() && searched -> EmptyState("No results for “$query”")
            results.isEmpty() -> EmptyState("Type at least 3 characters to search all installed CloudStream providers.")
        }

        if (results.isNotEmpty()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = GridContentPadding,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(results, key = { "${it.item.name}|${it.item.url}" }) { r ->
                    PosterCard(
                        title = r.item.name ?: "",
                        posterUrl = r.item.posterUrl,
                        badge = r.provider,
                        onClick = { onOpenDetail(r.item.apiName ?: r.provider, r.item.url) },
                    )
                }
            }
        }
    }
}
