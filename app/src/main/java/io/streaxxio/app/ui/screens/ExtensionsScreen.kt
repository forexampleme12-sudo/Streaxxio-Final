package io.streaxxio.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.streaxxio.app.data.PluginRow
import io.streaxxio.app.data.RepoRow
import io.streaxxio.app.data.Store
import io.streaxxio.app.repos.RepoClient
import io.streaxxio.app.repos.RepoStore
import io.streaxxio.app.ui.EmptyState
import io.streaxxio.app.ui.FilterChip
import io.streaxxio.app.ui.SectionHeader
import io.streaxxio.app.ui.theme.GlassSurface
import io.streaxxio.app.ui.theme.LocalGlass
import kotlinx.coroutines.launch

@Composable
fun ExtensionsScreen() {
    val glass = LocalGlass.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var repos by remember { mutableStateOf<List<RepoRow>>(emptyList()) }
    var plugins by remember { mutableStateOf<List<PluginRow>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var showInstalled by remember { mutableStateOf(false) }
    var showAddRepo by remember { mutableStateOf(false) }
    var busyInternal by remember { mutableStateOf<String?>(null) }

    val syncing by RepoStore.syncing.collectAsState()
    val syncMessage by RepoStore.syncMessage.collectAsState()

    suspend fun refresh() {
        repos = Store.repos()
        plugins = Store.plugins()
    }

    LaunchedEffect(Unit) { refresh() }
    LaunchedEffect(Unit) {
        while (syncing) {
            kotlinx.coroutines.delay(400)
            refresh()
        }
    }

    val visiblePlugins = plugins
        .filter { !showInstalled || it.installed }
        .filter {
            query.isBlank() ||
                it.name.contains(query, true) ||
                it.internalName.contains(query, true) ||
                it.tvTypes.any { t -> t.contains(query, true) }
        }
        .sortedWith(compareByDescending<PluginRow> { it.installed }.thenBy { it.name })

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Extensions",
                    style = MaterialTheme.typography.headlineMedium,
                    color = glass.highText
                )
                Text(
                    if (syncing) syncMessage ?: "Syncing…" else "${plugins.count { it.installed }} installed · CloudStream repos",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.midText
                )
            }
            IconButton(onClick = {
                scope.launch { RepoStore.syncAll(context); refresh() }
            }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Sync all", tint = glass.highText)
            }
            IconButton(onClick = { showAddRepo = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Add repository", tint = glass.highText)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item { SectionHeader("Repositories") }
            items(repos, key = { it.url }) { repo ->
                GlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    animated = false,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                repo.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = glass.highText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                repo.url.removePrefix("https://"),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.midText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (syncing && repo.enabled) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Switch(
                            checked = repo.enabled,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    Store.setRepoEnabled(repo.url, enabled)
                                    refresh()
                                }
                            }
                        )
                        TextButton(onClick = {
                            scope.launch { RepoStore.removeRepo(context, repo.url); refresh() }
                        }) {
                            Text("Remove", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Plugins",
                        style = MaterialTheme.typography.titleLarge,
                        color = glass.highText,
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(label = "Installed", selected = showInstalled, onClick = { showInstalled = !showInstalled })
                }
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter plugins…", color = glass.midText) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = glass.stroke,
                        focusedTextColor = glass.highText,
                        unfocusedTextColor = glass.highText,
                        cursorColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )
            }

            if (visiblePlugins.isEmpty()) {
                item { EmptyState("No plugins match — tap ↻ to sync repositories.") }
            }

            items(visiblePlugins, key = { it.internalName }) { p ->
                val busy = busyInternal == p.internalName
                GlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    animated = false,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (p.iconUrl != null) {
                            AsyncImage(
                                model = p.iconUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    p.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = glass.highText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (p.status != 1) {
                                    Text(
                                        when (p.status) { 0 -> "DOWN"; 2 -> "SLOW"; else -> "BETA" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
                            }
                            val meta = listOfNotNull(
                                "v${p.version}",
                                p.language?.uppercase(),
                                p.tvTypes.take(3).joinToString(", ").ifBlank { null },
                            ).joinToString(" · ")
                            Text(
                                meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.midText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!p.description.isNullOrBlank()) {
                                Text(
                                    p.description!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.midText.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (busy) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Switch(
                                checked = p.installed,
                                onCheckedChange = { want ->
                                    scope.launch {
                                        busyInternal = p.internalName
                                        if (want) RepoStore.install(context, p)
                                        else RepoStore.uninstall(context, p)
                                        busyInternal = null
                                        refresh()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddRepo) {
        var url by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = { showAddRepo = false },
            title = { Text("Add CloudStream repository") },
            text = {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    placeholder = { Text("https://…/repo.json") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val u = url.trim()
                    if (u.startsWith("http")) {
                        scope.launch {
                            runCatching {
                                val m = RepoClient.fetchManifest(u)
                                Store.upsertRepo(
                                    RepoRow(
                                        url = u, name = m.name ?: u, iconUrl = m.iconUrl,
                                        description = m.description,
                                        manifestVersion = m.manifestVersion ?: 1,
                                        enabled = true, lastSync = 0,
                                    )
                                )
                                RepoStore.syncAll(context)
                                refresh()
                            }
                            showAddRepo = false
                        }
                    }
                }) { Text("Add & sync") }
            },
            dismissButton = {
                TextButton(onClick = { showAddRepo = false }) { Text("Cancel") }
            }
        )
    }
}

@Suppress("unused")
private val unusedClickable = Modifier.clickable { }
