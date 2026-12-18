package io.streaxxio.app.repos

import android.content.Context
import io.streaxxio.app.data.PluginRow
import io.streaxxio.app.data.RepoRow
import io.streaxxio.app.data.Store
import io.streaxxio.app.plugins.PluginManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Orchestrates repository sync + plugin installation:
 *  1. seeds the default CloudStream repositories on first launch,
 *  2. refreshes plugin metadata for every enabled repo,
 *  3. auto-installs a working starter set (English/Hindi, movies/TV/anime, no NSFW),
 *     so a fresh install has providers without any manual setup.
 */
object RepoStore {

    val syncing = MutableStateFlow(false)
    val syncMessage = MutableStateFlow<String?>(null)
    private val _lastSync = MutableStateFlow(0L)
    val lastSync: StateFlow<Long> = _lastSync

    private const val MAX_AUTO_INSTALL = 60

    private val CONTENT_TYPES = setOf(
        "Movie", "TvSeries", "Anime", "AnimeMovie", "Cartoon",
        "Documentary", "AsianDrama", "Live", "OVA", "Others"
    )

    suspend fun seedDefaults(context: Context) {
        val existing = Store.repos()
        if (existing.isNotEmpty()) return
        DefaultRepos.all.forEach { e ->
            Store.upsertRepo(
                RepoRow(
                    url = e.url, name = e.name, iconUrl = null, description = null,
                    manifestVersion = 1, enabled = true, lastSync = 0,
                )
            )
        }
    }

    /** Refresh metadata for all enabled repos, then auto-install missing plugins. */
    suspend fun syncAll(context: Context) {
        if (syncing.value) return
        syncing.value = true
        try {
            syncMessage.value = "Fetching repositories…"
            val repos = Store.repos().filter { it.enabled }
            val seen = mutableSetOf<String>() // internalName dedupe across repos
            for (repo in repos) {
                syncMessage.value = "Syncing ${repo.name}…"
                val fetched = runCatching { RepoClient.fetchAllPlugins(repo.url) }
                val plugins = fetched.getOrNull()
                if (plugins == null) {
                    syncMessage.value =
                        "Failed: ${repo.name} (${fetched.exceptionOrNull()?.message})"
                    continue
                }
                var manifestVersion = 1
                var name = repo.name
                var desc = repo.description
                var icon = repo.iconUrl
                runCatching {
                    val m = RepoClient.fetchManifest(repo.url)
                    manifestVersion = m.manifestVersion ?: 1
                    name = m.name ?: repo.name
                    desc = m.description ?: repo.description
                    icon = m.iconUrl ?: repo.iconUrl
                }
                Store.upsertRepo(
                    repo.copy(
                        name = name, description = desc, iconUrl = icon,
                        manifestVersion = manifestVersion,
                        lastSync = System.currentTimeMillis(),
                    )
                )
                for (p in plugins) {
                    if (!seen.add(p.internalName)) continue
                    Store.upsertPlugin(
                        PluginRow(
                            internalName = p.internalName, repoUrl = repo.url, name = p.name,
                            url = p.url, version = p.version, language = p.language,
                            tvTypes = p.tvTypes ?: emptyList(), iconUrl = p.iconUrl,
                            description = p.description, status = p.status,
                            fileHash = p.fileHash, installed = false, filePath = null,
                            autoInstall = false,
                        )
                    )
                }
            }

            autoInstall(context)
            _lastSync.value = System.currentTimeMillis()
            syncMessage.value = null
        } finally {
            syncing.value = false
        }
    }

    /** Downloads a curated starter set of plugins (idempotent). */
    private suspend fun autoInstall(context: Context) {
        val all = Store.plugins()
        val installedCount = all.count { it.installed }
        var budget = MAX_AUTO_INSTALL - installedCount
        if (budget <= 0) return

        val candidates = all.filter { p ->
            !p.installed && p.status == 1 &&
                (p.language == "en" || p.language == "hi") &&
                p.tvTypes.any { it in CONTENT_TYPES } &&
                p.tvTypes.none { it == "NSFW" }
        }.sortedByDescending { it.version }

        val pluginDir = File(context.filesDir, "plugins").apply { mkdirs() }
        for (p in candidates) {
            if (budget <= 0) break
            val dest = File(pluginDir, "${p.internalName}.cs3")
            try {
                syncMessage.value = "Installing ${p.name}…"
                RepoClient.downloadPlugin(p.url, dest, p.fileHash)
                Store.setPluginInstalled(p.internalName, true, dest.absolutePath)
                budget--
            } catch (_: Throwable) {
                // leave uninstalled; visible in the Extensions screen
            }
        }
    }

    suspend fun install(context: Context, row: PluginRow): Result<Unit> = runCatching {
        val pluginDir = File(context.filesDir, "plugins").apply { mkdirs() }
        val dest = File(pluginDir, "${row.internalName}.cs3")
        syncMessage.value = "Installing ${row.name}…"
        RepoClient.downloadPlugin(row.url, dest, row.fileHash)
        Store.setPluginInstalled(row.internalName, true, dest.absolutePath)
        PluginManager.loadOne(context, dest.absolutePath, row.internalName)
        syncMessage.value = null
    }

    suspend fun uninstall(context: Context, row: PluginRow): Result<Unit> = runCatching {
        PluginManager.unload(context, row.internalName)
        row.filePath?.let { withContext(Dispatchers.IO) { File(it).delete() } }
        Store.setPluginInstalled(row.internalName, false, null)
        syncMessage.value = null
    }

    suspend fun removeRepo(context: Context, url: String) {
        val rows = Store.plugins().filter { it.repoUrl == url && it.installed }
        rows.forEach { uninstall(context, it) }
        Store.deleteRepo(url)
    }
}
