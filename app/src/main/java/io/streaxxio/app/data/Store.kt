package io.streaxxio.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// ---------------------------------------------------------------- models

data class RepoRow(
    val url: String,
    val name: String,
    val iconUrl: String?,
    val description: String?,
    val manifestVersion: Int,
    val enabled: Boolean,
    val lastSync: Long,
)

data class PluginRow(
    val internalName: String,
    val repoUrl: String,
    val name: String,
    val url: String,
    val version: Int,
    val language: String?,
    val tvTypes: List<String>,
    val iconUrl: String?,
    val description: String?,
    val status: Int,
    val fileHash: String?,
    val installed: Boolean,
    val filePath: String?,
    val autoInstall: Boolean,
)

data class DownloadRow(
    val id: Long,
    val title: String,
    val url: String,
    val filePath: String,
    val totalBytes: Long,
    val doneBytes: Long,
    val status: Int,
    val createdAt: Long,
    val headers: Map<String, String>,
)

data class ProgressRow(
    val key: String,
    val apiName: String,
    val title: String,
    val posterUrl: String?,
    val pageUrl: String,
    val kind: String,
    val data: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
)

// ---------------------------------------------------------------- db

class Db(context: Context) : SQLiteOpenHelper(context, "streaxxio.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE repos(
                url TEXT PRIMARY KEY, name TEXT, iconUrl TEXT, description TEXT,
                manifestVersion INTEGER DEFAULT 1, enabled INTEGER DEFAULT 1, lastSync INTEGER DEFAULT 0)"""
        )
        db.execSQL(
            """CREATE TABLE plugins(
                internalName TEXT PRIMARY KEY, repoUrl TEXT, name TEXT, url TEXT,
                version INTEGER DEFAULT 0, language TEXT, tvTypes TEXT, iconUrl TEXT,
                description TEXT, status INTEGER DEFAULT 1, fileHash TEXT,
                installed INTEGER DEFAULT 0, filePath TEXT, autoInstall INTEGER DEFAULT 0)"""
        )
        db.execSQL(
            """CREATE TABLE downloads(
                id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, url TEXT, filePath TEXT,
                totalBytes INTEGER DEFAULT 0, doneBytes INTEGER DEFAULT 0,
                status INTEGER DEFAULT 0, createdAt INTEGER, headers TEXT)"""
        )
        db.execSQL(
            """CREATE TABLE progress(
                key TEXT PRIMARY KEY, apiName TEXT, title TEXT, posterUrl TEXT,
                pageUrl TEXT, kind TEXT, data TEXT,
                positionMs INTEGER DEFAULT 0, durationMs INTEGER DEFAULT 0, updatedAt INTEGER)"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) { db.execSQL("DROP TABLE IF EXISTS repos"); db.execSQL("DROP TABLE IF EXISTS plugins"); db.execSQL("DROP TABLE IF EXISTS downloads"); db.execSQL("DROP TABLE IF EXISTS progress"); onCreate(db) }
}

object Store {
    @Volatile private var helper: Db? = null
    private fun db(context: Context): Db =
        helper ?: synchronized(this) { helper ?: Db(context.applicationContext).also { helper = it } }

    private fun writable(): SQLiteDatabase = db(ctx()).writableDatabase

    private fun jsonList(list: List<String>): String = JSONArray(list).toString()
    private fun parseList(s: String?): List<String> =
        if (s.isNullOrBlank()) emptyList()
        else runCatching { val a = JSONArray(s); (0 until a.length()).map { a.getString(it) } }.getOrDefault(emptyList())

    private fun headersJson(h: Map<String, String>): String =
        JSONObject(h as Map<*, *>).toString()

    private fun parseHeaders(s: String?): Map<String, String> =
        if (s.isNullOrBlank()) emptyMap()
        else runCatching {
            val o = JSONObject(s); o.keys().asSequence().associateWith { o.getString(it) }
        }.getOrDefault(emptyMap())

    suspend fun repos(): List<RepoRow> = withContext(Dispatchers.IO) {
        writable().rawQuery("SELECT * FROM repos ORDER BY name", null).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    RepoRow(
                        c.getString(0), c.getString(1), c.getString(2), c.getString(3),
                        c.getInt(4), c.getInt(5) == 1, c.getLong(6)
                    )
                )
            }
        }
    }

    suspend fun upsertRepo(r: RepoRow) = withContext(Dispatchers.IO) {
        val v = ContentValues().apply {
            put("url", r.url); put("name", r.name); put("iconUrl", r.iconUrl)
            put("description", r.description); put("manifestVersion", r.manifestVersion)
            put("enabled", if (r.enabled) 1 else 0); put("lastSync", r.lastSync)
        }
        writable().insertWithOnConflict("repos", null, v, SQLiteDatabase.CONFLICT_REPLACE)
        Unit
    }

    suspend fun setRepoEnabled(url: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        val v = ContentValues().apply { put("enabled", if (enabled) 1 else 0) }
        writable().update("repos", v, "url=?", arrayOf(url))
        Unit
    }

    suspend fun deleteRepo(url: String) = withContext(Dispatchers.IO) {
        val w = writable()
        w.delete("plugins", "repoUrl=?", arrayOf(url))
        w.delete("repos", "url=?", arrayOf(url))
        Unit
    }

    suspend fun touchRepoSync(url: String, time: Long) = withContext(Dispatchers.IO) {
        val v = ContentValues().apply { put("lastSync", time) }
        writable().update("repos", v, "url=?", arrayOf(url))
        Unit
    }

    suspend fun plugins(): List<PluginRow> = withContext(Dispatchers.IO) {
        writable().rawQuery("SELECT * FROM plugins ORDER BY name COLLATE NOCASE", null).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    PluginRow(
                        internalName = c.getString(0), repoUrl = c.getString(1), name = c.getString(2),
                        url = c.getString(3), version = c.getInt(4), language = c.getString(5),
                        tvTypes = parseList(c.getString(6)), iconUrl = c.getString(7),
                        description = c.getString(8), status = c.getInt(9), fileHash = c.getString(10),
                        installed = c.getInt(11) == 1, filePath = c.getString(12),
                        autoInstall = c.getInt(13) == 1,
                    )
                )
            }
        }
    }

    suspend fun upsertPlugin(p: PluginRow) = withContext(Dispatchers.IO) {
        val w = writable()
        val installedRow = w.rawQuery(
            "SELECT installed, filePath, autoInstall FROM plugins WHERE internalName=?",
            arrayOf(p.internalName)
        ).use { c -> if (c.moveToFirst()) Triple(c.getInt(0) == 1, c.getString(1), c.getInt(2) == 1) else null }
        val v = ContentValues().apply {
            put("internalName", p.internalName); put("repoUrl", p.repoUrl); put("name", p.name)
            put("url", p.url); put("version", p.version); put("language", p.language)
            put("tvTypes", jsonList(p.tvTypes)); put("iconUrl", p.iconUrl)
            put("description", p.description); put("status", p.status); put("fileHash", p.fileHash)
            put("installed", if (p.installed) 1 else 0)
            put("filePath", p.filePath)
            put("autoInstall", if (p.autoInstall) 1 else 0)
        }
        if (installedRow != null && !p.installed && installedRow.first) {
            putKeep(v, "installed", 1); putKeep(v, "filePath", installedRow.second)
            putKeep(v, "autoInstall", if (installedRow.third) 1 else 0)
        }
        w.insertWithOnConflict("plugins", null, v, SQLiteDatabase.CONFLICT_REPLACE)
        Unit
    }

    private fun putKeep(v: ContentValues, k: String, value: Any?) {
        when (value) {
            null -> v.putNull(k)
            is Int -> v.put(k, value)
            is String -> v.put(k, value)
            else -> v.put(k, value.toString())
        }
    }

    suspend fun setPluginInstalled(internalName: String, installed: Boolean, filePath: String?) =
        withContext(Dispatchers.IO) {
            val v = ContentValues().apply {
                put("installed", if (installed) 1 else 0)
                if (filePath != null) put("filePath", filePath) else putNull("filePath")
            }
            writable().update("plugins", v, "internalName=?", arrayOf(internalName))
            Unit
        }

    suspend fun deletePlugin(internalName: String) = withContext(Dispatchers.IO) {
        writable().delete("plugins", "internalName=?", arrayOf(internalName))
        Unit
    }

    suspend fun downloads(): List<DownloadRow> = withContext(Dispatchers.IO) {
        writable().rawQuery("SELECT * FROM downloads ORDER BY createdAt DESC", null).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    DownloadRow(
                        id = c.getLong(0), title = c.getString(1), url = c.getString(2),
                        filePath = c.getString(3), totalBytes = c.getLong(4), doneBytes = c.getLong(5),
                        status = c.getInt(6), createdAt = c.getLong(7),
                        headers = parseHeaders(c.getString(8)),
                    )
                )
            }
        }
    }

    suspend fun addDownload(title: String, url: String, filePath: String, headers: Map<String, String>): Long =
        withContext(Dispatchers.IO) {
            val v = ContentValues().apply {
                put("title", title); put("url", url); put("filePath", filePath)
                put("status", 0); put("createdAt", System.currentTimeMillis())
                put("headers", headersJson(headers))
            }
            writable().insert("downloads", null, v)
        }

    suspend fun updateDownload(id: Long, done: Long, total: Long, status: Int?) = withContext(Dispatchers.IO) {
        val v = ContentValues().apply {
            put("doneBytes", done); put("totalBytes", total)
            if (status != null) put("status", status)
        }
        writable().update("downloads", v, "id=?", arrayOf(id.toString()))
        Unit
    }

    suspend fun deleteDownload(id: Long) = withContext(Dispatchers.IO) {
        writable().delete("downloads", "id=?", arrayOf(id.toString()))
        Unit
    }

    suspend fun resetRunningDownloads() = withContext(Dispatchers.IO) {
        val v = ContentValues().apply { put("status", 0) }
        writable().update("downloads", v, "status=1", null)
        Unit
    }

    suspend fun nextQueuedDownload(): DownloadRow? = withContext(Dispatchers.IO) {
        writable().rawQuery("SELECT * FROM downloads WHERE status=0 ORDER BY createdAt LIMIT 1", null).use { c ->
            if (c.moveToFirst()) DownloadRow(
                id = c.getLong(0), title = c.getString(1), url = c.getString(2),
                filePath = c.getString(3), totalBytes = c.getLong(4), doneBytes = c.getLong(5),
                status = c.getInt(6), createdAt = c.getLong(7), headers = parseHeaders(c.getString(8)),
            ) else null
        }
    }

    suspend fun putProgress(p: ProgressRow) = withContext(Dispatchers.IO) {
        val v = ContentValues().apply {
            put("key", p.key); put("apiName", p.apiName); put("title", p.title)
            put("posterUrl", p.posterUrl); put("pageUrl", p.pageUrl); put("kind", p.kind)
            put("data", p.data); put("positionMs", p.positionMs); put("durationMs", p.durationMs)
            put("updatedAt", p.updatedAt)
        }
        writable().insertWithOnConflict("progress", null, v, SQLiteDatabase.CONFLICT_REPLACE)
        Unit
    }

    suspend fun recentProgress(limit: Int): List<ProgressRow> = withContext(Dispatchers.IO) {
        writable().rawQuery("SELECT * FROM progress ORDER BY updatedAt DESC LIMIT ?", arrayOf(limit.toString())).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    ProgressRow(
                        key = c.getString(0), apiName = c.getString(1), title = c.getString(2),
                        posterUrl = c.getString(3), pageUrl = c.getString(4), kind = c.getString(5),
                        data = c.getString(6), positionMs = c.getLong(7), durationMs = c.getLong(8),
                        updatedAt = c.getLong(9),
                    )
                )
            }
        }
    }

    suspend fun clearProgress(key: String) = withContext(Dispatchers.IO) {
        writable().delete("progress", "key=?", arrayOf(key))
        Unit
    }

    @Volatile private var appContext: Context? = null
    fun init(context: Context) { appContext = context.applicationContext }
    private fun ctx(): Context = appContext ?: error("Store.init(context) not called")
}
