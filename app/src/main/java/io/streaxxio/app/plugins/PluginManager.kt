package io.streaxxio.app.plugins

import android.content.Context
import android.util.Log
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.Plugin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Loads installed CloudStream `.cs3` plugin packages exactly the way CloudStream
 * itself does: the file is a zip containing `manifest.json` + `classes.dex`, the
 * plugin entry class is taken from the manifest and instantiated through a
 * PathClassLoader whose parent is the app classloader (so `com.lagradost.*`
 * resolves to the in-app csapi surface).
 *
 * Every plugin load is isolated: one broken plugin can never crash the app.
 */
object PluginManager {

    private const val TAG = "PluginManager"

    data class LoadedPlugin(
        val internalName: String,
        val path: String,
        val plugin: BasePlugin,
        val apiNames: List<String>,
    )

    data class LoadFailure(val internalName: String, val reason: String)

    private val loaded = linkedMapOf<String, LoadedPlugin>()
    private val _failures = MutableStateFlow<List<LoadFailure>>(emptyList())
    val failures: StateFlow<List<LoadFailure>> = _failures

    private val _loadedCount = MutableStateFlow(0)
    val loadedCount: StateFlow<Int> = _loadedCount

    /** All registered providers (populated by BasePlugin.registerMainAPI). */
    fun providers(): List<MainAPI> = synchronized(APIHolder.allProviders) {
        APIHolder.allProviders.toList()
    }

    fun providerByName(name: String): MainAPI? = providers().firstOrNull { it.name == name }

    /** Loads every installed plugin from the database. Safe to call repeatedly. */
    suspend fun loadInstalled(context: Context) = withContext(Dispatchers.IO) {
        val installed = io.streaxxio.app.data.Store.plugins().filter { it.installed }
        for (row in installed) {
            val path = row.filePath
            if (path.isNullOrBlank() || !File(path).exists()) continue
            if (loaded.containsKey(row.internalName)) continue
            loadOne(context, path, row.internalName)
        }
        _loadedCount.value = loaded.size
    }

    /** Loads a single .cs3 file; returns null on success or a failure record. */
    fun loadOne(context: Context, path: String, internalName: String): LoadFailure? {
        synchronized(this) {
            if (loaded.containsKey(internalName)) return null
            val file = File(path)
            if (!file.exists()) return LoadFailure(internalName, "file missing")

            // Same pipeline as CloudStream's PluginManager.loadPlugin
            file.setReadOnly()
            return try {
                val loader = dalvik.system.PathClassLoader(path, context.classLoader)

                val manifestText = loader.getResourceAsStream("manifest.json")?.use {
                    it.readBytes().decodeToString()
                } ?: return fail(internalName, "no manifest.json in plugin")

                val manifest = runCatching {
                    com.lagradost.cloudstream3.json.decodeFromString<PluginManifest>(manifestText)
                }.getOrElse { return fail(internalName, "bad manifest: ${it.message}") }

                val className = manifest.pluginClassName
                    ?: return fail(internalName, "manifest has no pluginClassName")

                val pluginClass = loader.loadClass(className)
                val instance = pluginClass.getDeclaredConstructor().newInstance()
                val base = instance as? BasePlugin
                    ?: return fail(internalName, "$className is not a BasePlugin")

                // Snapshot providers before load so we can attribute registrations
                val before = APIHolder.allProviders.toList()
                base.filename = file.absolutePath
                if (base is Plugin) {
                    base.load(context)
                } else {
                    base.load()
                }
                val added = APIHolder.allProviders.toList().filter { it !in before }

                loaded[internalName] = LoadedPlugin(
                    internalName = internalName,
                    path = path,
                    plugin = base,
                    apiNames = added.map { it.name },
                )
                Log.i(TAG, "loaded $internalName (${added.size} providers)")
                _loadedCount.value = loaded.size
                null
            } catch (t: Throwable) {
                Log.e(TAG, "failed to load $internalName", t)
                fail(internalName, t.message ?: t.javaClass.simpleName)
            }
        }
    }

    private fun fail(internalName: String, reason: String): LoadFailure {
        val f = LoadFailure(internalName, reason)
        _failures.value = _failures.value.filterNot { it.internalName == internalName } + f
        return f
    }

    /** Unloads a plugin: its providers are dropped from the registry. */
    fun unload(context: Context, internalName: String) {
        synchronized(this) {
            val lp = loaded.remove(internalName) ?: return
            runCatching { lp.plugin.beforeUnload() }
            val keep = APIHolder.allProviders.filter { api ->
                api.sourcePlugin != lp.path
            }
            APIHolder.allProviders.clear()
            APIHolder.allProviders.addAll(keep)
            APIHolder.apis = com.lagradost.cloudstream3.utils.AtomicList(keep)
            _loadedCount.value = loaded.size
        }
    }

    /** Full reload (used after repo sync). */
    suspend fun reload(context: Context) {
        synchronized(this) {
            val paths = loaded.values.map { it.internalName }
            loaded.clear()
        }
        APIHolder.allProviders.clear()
        APIHolder.apis = com.lagradost.cloudstream3.utils.AtomicList()
        _loadedCount.value = 0
        loadInstalled(context)
    }

    @kotlinx.serialization.Serializable
    data class PluginManifest(
        val pluginClassName: String? = null,
        val name: String? = null,
        val version: Int? = null,
        val requiresResources: Boolean = false,
    )
}
