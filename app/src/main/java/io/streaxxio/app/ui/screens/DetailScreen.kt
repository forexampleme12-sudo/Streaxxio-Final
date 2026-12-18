package io.streaxxio.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.DubStatus
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvType
import io.streaxxio.app.data.AnimeAudio
import io.streaxxio.app.data.Prefs
import io.streaxxio.app.domain.DubFilter
import io.streaxxio.app.domain.ProviderCalls
import io.streaxxio.app.ui.EmptyState
import io.streaxxio.app.ui.FilterChip
import io.streaxxio.app.ui.LoadingDots
import io.streaxxio.app.ui.NavBus
import io.streaxxio.app.ui.theme.GlassSurface
import io.streaxxio.app.ui.theme.LocalGlass
import kotlinx.coroutines.launch

private data class DetailUi(
    val apiName: String,
    val pageUrl: String,
    val resp: LoadResponse,
)

@Composable
fun DetailScreen(
    onBack: () -> Unit,
    onOpenPlayer: (NavBus.PlayArgs) -> Unit,
) {
    val glass = LocalGlass.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val apiName = remember { NavBus.detailApi ?: "" }
    val pageUrl = remember { NavBus.detailUrl ?: "" }

    var state by remember { mutableStateOf<DetailUi?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val audio by Prefs.animeAudio(context).collectAsState(initial = AnimeAudio.DUBBED)

    // anime dub/sub selector
    var selectedStatus by remember { mutableStateOf<DubStatus?>(null) }

    fun reload() {
        loading = true
        error = null
        scope.launch {
            val res = runCatching { ProviderCalls.load(apiName, pageUrl) }
            res.fold(
                onSuccess = { pair ->
                    if (pair == null) error = "Provider not found or page failed to load"
                    else state = DetailUi(pair.first.name, pageUrl, pair.second)
                },
                onFailure = { error = it.message ?: "Failed to load" },
            )
            loading = false
        }
    }

    LaunchedEffect(apiName, pageUrl) { reload() }

    // default the dub/sub selector to the user's audio preference
    LaunchedEffect(state, audio) {
        val anime = state?.resp as? AnimeLoadResponse ?: return@LaunchedEffect
        val statuses = DubFilter.availableStatuses(anime.episodes)
        if (selectedStatus !in statuses) {
            selectedStatus = DubFilter.pickEpisodes(anime.episodes, audio).first ?: statuses.firstOrNull()
        }
    }

    Box(Modifier.fillMaxSize()) {
        when {
            loading -> LoadingDots()
            error != null -> Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                EmptyState(error ?: "Error")
                GlassSurface(shape = RoundedCornerShape(50), animated = false) {
                    Text(
                        "Retry",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable { reload() }
                            .padding(horizontal = 18.dp, vertical = 9.dp)
                    )
                }
            }

            state != null -> Content(
                ui = state!!,
                audio = audio,
                selectedStatus = selectedStatus,
                onSelectStatus = { selectedStatus = it },
                onBack = onBack,
                onOpenPlayer = onOpenPlayer,
            )
        }
    }
}

@Composable
private fun Content(
    ui: DetailUi,
    audio: AnimeAudio,
    selectedStatus: DubStatus?,
    onSelectStatus: (DubStatus) -> Unit,
    onBack: () -> Unit,
    onOpenPlayer: (NavBus.PlayArgs) -> Unit,
) {
    val glass = LocalGlass.current
    val resp = ui.resp

    val episodes: List<Episode> = when (resp) {
        is AnimeLoadResponse -> {
            val status = selectedStatus ?: DubFilter.pickEpisodes(resp.episodes, audio).first
            status?.let { resp.episodes[it] } ?: emptyList()
        }
        is TvSeriesLoadResponse -> resp.episodes
        else -> emptyList()
    }
    val animeStatuses = (resp as? AnimeLoadResponse)?.let { DubFilter.availableStatuses(it.episodes) }
        ?: emptyList()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // hero
        item {
            Box(Modifier.fillMaxWidth().height(260.dp)) {
                if (resp.posterUrl != null) {
                    AsyncImage(
                        model = resp.posterUrl,
                        contentDescription = resp.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.background.copy(alpha = 0.35f),
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
                )
                IconButton(onClick = onBack, modifier = Modifier.padding(8.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Row(
                    Modifier.align(Alignment.BottomStart).padding(16.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    if (resp.posterUrl != null) {
                        AsyncImage(
                            model = resp.posterUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(92.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Column {
                        Text(
                            resp.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = glass.highText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = listOfNotNull(
                            resp.year?.toString(),
                            resp.type?.name,
                            resp.duration?.let { "${it}m" },
                            resp.score?.let { "★ ${it.toInt(10)}" },
                        ).joinToString("  ·  ")
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.labelSmall, color = glass.midText)
                        }
                    }
                }
            }
        }

        // play / actions
        item {
            val movieData = (resp as? MovieLoadResponse)?.dataUrl
            val canPlayMovie = movieData != null && movieData.isNotBlank() && episodes.isEmpty()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassSurface(
                    shape = RoundedCornerShape(50),
                    animated = false,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        Modifier
                            .background(
                                if (canPlayMovie) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                else glass.tint
                            )
                            .clickable(enabled = canPlayMovie) {
                                val args = NavBus.PlayArgs(
                                    apiName = ui.apiName, data = movieData ?: "",
                                    title = resp.name, poster = resp.posterUrl,
                                    pageUrl = ui.pageUrl, kind = "movie",
                                )
                                NavBus.play = args
                                onOpenPlayer(args)
                            }
                            .padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (episodes.isEmpty()) "Play" else "${episodes.size} episodes",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // dub/sub selector for anime
        if (animeStatuses.size > 1) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    animeStatuses.forEach { status ->
                        FilterChip(
                            label = if (status == DubStatus.Dubbed) "Dubbed" else "Subbed",
                            selected = status == selectedStatus,
                            onClick = { onSelectStatus(status) }
                        )
                    }
                }
            }
        }

        // tags + plot
        item {
            if (!resp.tags.isNullOrEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(count = resp.tags!!.size) { i ->
                        GlassSurface(shape = RoundedCornerShape(50), animated = false) {
                            Text(
                                resp.tags!![i],
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.midText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            if (!resp.plot.isNullOrBlank()) {
                Text(
                    resp.plot!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.midText,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(Modifier.height(12.dp))
            }
        }

        // episodes
        if (episodes.isNotEmpty()) {
            item {
                Text(
                    if (selectedStatus == DubStatus.Dubbed && animeStatuses.size > 1) "Episodes · Dubbed"
                    else if (selectedStatus == DubStatus.Subbed && animeStatuses.size > 1) "Episodes · Subbed"
                    else "Episodes",
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.highText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            items(episodes, key = { "${it.season}-${it.episode}-${it.data.hashCode()}" }) { ep ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            val args = NavBus.PlayArgs(
                                apiName = ui.apiName,
                                data = ep.data,
                                title = "${resp.name} · " + listOfNotNull(
                                    ep.season?.let { "S$it" },
                                    ep.episode?.let { "E$it" },
                                ).joinToString("") + " " + (ep.name ?: ""),
                                poster = ep.posterUrl ?: resp.posterUrl,
                                pageUrl = ui.pageUrl,
                                kind = "episode",
                            )
                            NavBus.play = args
                            onOpenPlayer(args)
                        }
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassSurface(shape = RoundedCornerShape(12.dp), animated = false) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .background(glass.tint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        val label = listOfNotNull(
                            ep.season?.let { "S$it" },
                            ep.episode?.let { "E$it" },
                        ).joinToString(" ")
                        Text(
                            (if (label.isBlank()) "" else "$label  ") + (ep.name ?: "Episode"),
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.highText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!ep.description.isNullOrBlank()) {
                            Text(
                                ep.description!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.midText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (ep.date != null) {
                        Text(
                            java.text.SimpleDateFormat("dd MMM", java.util.Locale.getDefault())
                                .format(java.util.Date(ep.date!!)),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.midText
                        )
                    }
                }
            }
        } else if (resp.type == TvType.Anime || resp is AnimeLoadResponse) {
            item {
                EmptyState(
                    when {
                        audio == AnimeAudio.DUBBED -> "No dubbed episodes found for this title — switch Settings ▸ Anime audio to Subbed or Both."
                        else -> "No episodes found."
                    }
                )
            }
        }
    }
}

@Suppress("unused")
private val unusedDownloadIcon = Icons.Filled.Download
