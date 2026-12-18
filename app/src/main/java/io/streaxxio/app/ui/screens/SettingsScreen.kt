package io.streaxxio.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.streaxxio.app.data.PluginRow
import io.streaxxio.app.data.RepoRow
import io.streaxxio.app.data.RepoSync
import io.streaxxio.app.data.Store
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onBack: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    var repos by remember { mutableStateOf<List<RepoRow>>(emptyList()) }
    var plugins by remember { mutableStateOf<List<PluginRow>>(emptyList()) }
    var repoUrlInput by remember { mutableStateOf("") }
    var repoNameInput by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    var wifiOnlyDownloads by remember { mutableStateOf(true) }
    var autoResume by remember { mutableStateOf(true) }
    var autoNextEpisode by remember { mutableStateOf(true) }
    var preferSubAnime by remember { mutableStateOf(true) }
    var preferHardwareCodec by remember { mutableStateOf(true) }
    var defaultQualityIdx by remember { mutableIntStateOf(2) }
    var maxParallelDownloads by remember { mutableIntStateOf(2) }
    val qualities = listOf("480p", "720p", "1080p", "Auto")

    suspend fun refresh() {
        repos = runCatching { Store.repos() }.getOrDefault(emptyList())
        plugins = runCatching { Store.plugins() }.getOrDefault(emptyList())
    }

    LaunchedEffect(Unit) { refresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "Settings & Extensions",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }

        item {
            GlassSectionCard(title = "Extensions & Repositories") {
                OutlinedTextField(
                    value = repoNameInput,
                    onValueChange = { repoNameInput = it },
                    label = { Text("Repo Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = repoUrlInput,
                    onValueChange = { repoUrlInput = it },
                    label = { Text("Manifest JSON URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val url = repoUrlInput.trim()
                            if (url.isNotEmpty()) {
                                scope.launch {
                                    Store.upsertRepo(
                                        RepoRow(
                                            url = url,
                                            name = repoNameInput.trim().ifEmpty { "Custom Repo" },
                                            iconUrl = null,
                                            description = null,
                                            manifestVersion = 1,
                                            enabled = true,
                                            lastSync = 0L,
                                        )
                                    )
                                    repoUrlInput = ""
                                    repoNameInput = ""
                                    statusMsg = "Saved repository"
                                    refresh()
                                }
                            }
                        },
                    ) { Text("Add Repo") }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val items = RepoSync.syncAllEnabledRepos()
                                statusMsg = "Synced ${items.size} items, ${plugins.size} plugins"
                                refresh()
                            }
                        },
                    ) { Text("Sync Now") }
                }
                if (statusMsg != null) {
                    Text(statusMsg!!, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                }
            }
        }

        items(repos, key = { it.url }) { repo ->
            GlassSectionCard(title = repo.name) {
                Text(repo.url, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Switch(
                        checked = repo.enabled,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                Store.setRepoEnabled(repo.url, enabled)
                                refresh()
                            }
                        },
                    )
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                Store.deleteRepo(repo.url)
                                refresh()
                            }
                        },
                    ) { Text("Remove") }
                }
            }
        }

        item {
            GlassSectionCard(title = "Streaming & Anime") {
                SettingSwitch("Auto-resume playback", autoResume) { autoResume = it }
                SettingSwitch("Auto-play next episode", autoNextEpisode) { autoNextEpisode = it }
                SettingSwitch("Prefer Sub (JP) for anime", preferSubAnime) { preferSubAnime = it }
                SettingSwitch("Hardware decoder (Media3)", preferHardwareCodec) { preferHardwareCodec = it }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Default quality", color = Color.White)
                    OutlinedButton(onClick = { defaultQualityIdx = (defaultQualityIdx + 1) % qualities.size }) {
                        Text(qualities[defaultQualityIdx])
                    }
                }
            }
        }

        item {
            GlassSectionCard(title = "Downloads & Storage") {
                SettingSwitch("Wi-Fi only downloads", wifiOnlyDownloads) { wifiOnlyDownloads = it }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Parallel downloads: $maxParallelDownloads", color = Color.White)
                    OutlinedButton(onClick = { maxParallelDownloads = if (maxParallelDownloads >= 4) 1 else maxParallelDownloads + 1 }) {
                        Text("Cycle")
                    }
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            Store.resetRunningDownloads()
                            statusMsg = "Reset stuck running downloads"
                        }
                    },
                ) { Text("Reset Queued Downloads") }
            }
        }
    }
}

@Composable
private fun GlassSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White.copy(alpha = 0.07f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
            content()
        }
    }
}

@Composable
private fun SettingSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color.White)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
