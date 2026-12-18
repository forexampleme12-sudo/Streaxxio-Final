package io.streaxxio.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.streaxxio.app.data.AnimeAudio
import io.streaxxio.app.data.Prefs
import io.streaxxio.app.data.ThemeChoice
import io.streaxxio.app.plugins.PluginManager
import io.streaxxio.app.repos.RepoStore
import io.streaxxio.app.ui.FilterChip
import io.streaxxio.app.ui.SectionHeader
import io.streaxxio.app.ui.theme.GlassSurface
import io.streaxxio.app.ui.theme.LocalGlass
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onBack: () -> Unit = {}) {
    val glass = LocalGlass.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val theme by Prefs.theme(context).collectAsState(initial = ThemeChoice.SYSTEM)
    val audio by Prefs.animeAudio(context).collectAsState(initial = AnimeAudio.DUBBED)
    val loadedPlugins by PluginManager.loadedCount.collectAsState()
    val syncing by RepoStore.syncing.collectAsState()
    val syncMessage by RepoStore.syncMessage.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            "Settings",
            style = MaterialTheme.typography.headlineMedium,
            color = glass.highText,
            modifier = Modifier.padding(16.dp)
        )

        SectionHeader("Appearance")
        Row(
            Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
        ) {
            ThemeChoice.entries.forEach { choice ->
                FilterChip(
                    label = choice.label,
                    selected = theme == choice,
                    onClick = { scope.launch { Prefs.setTheme(context, choice) } }
                )
            }
        }

        SectionHeader("Anime audio")
        GlassSurface(
            shape = RoundedCornerShape(16.dp),
            animated = false,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Preferred anime track",
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.highText,
                        modifier = Modifier.weight(1f)
                    )
                    AnimeAudio.entries.forEach { a ->
                        FilterChip(
                            label = a.label,
                            selected = audio == a,
                            onClick = { scope.launch { Prefs.setAnimeAudio(context, a) } }
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Dubbed keeps only anime sources that carry a dub track (English/Hindi dubs, dual audio). " +
                        "This filters home rows, search results and episode lists.",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.midText
                )
            }
        }

        SectionHeader("Repositories")
        GlassSurface(
            shape = RoundedCornerShape(16.dp),
            animated = false,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (syncing) syncMessage ?: "Syncing…" else "Re-sync CloudStream repositories",
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.highText,
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        label = if (syncing) "…" else "Sync",
                        selected = false,
                        onClick = {
                            if (!syncing) scope.launch { RepoStore.syncAll(context) }
                        }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Streaxxio only loads CloudStream repositories (repo.json → plugins.json → .cs3). " +
                        "No other source type is supported.",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.midText
                )
            }
        }

        SectionHeader("About")
        GlassSurface(
            shape = RoundedCornerShape(16.dp),
            animated = false,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    "Streaxxio 1.0.0",
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.highText
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Providers loaded: $loadedPlugins plugins' APIs registered via the CloudStream " +
                        "compatibility layer. Content is provided entirely by third-party CloudStream " +
                        "repositories; Streaxxio hosts no media of its own.",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.midText
                )
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}
