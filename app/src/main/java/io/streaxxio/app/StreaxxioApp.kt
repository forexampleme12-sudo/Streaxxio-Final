package io.streaxxio.app

import android.app.Application
import android.util.Log
import io.streaxxio.app.data.MediaDownloader
import io.streaxxio.app.data.Store
import io.streaxxio.app.plugins.CloudstreamBridge
import io.streaxxio.app.plugins.PluginManager
import io.streaxxio.app.repos.RepoStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StreaxxioApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Store.init(this)

        runCatching { CloudstreamBridge.install() }
            .onFailure { Log.w("StreaxxioApp", "CloudstreamBridge.install failed", it) }

        appScope.launch {
            runCatching { RepoStore.seedDefaults(this@StreaxxioApp) }
                .onFailure { Log.w("StreaxxioApp", "seedDefaults failed", it) }
            runCatching { RepoStore.syncAll(this@StreaxxioApp) }
                .onFailure { Log.w("StreaxxioApp", "syncAll failed", it) }
            runCatching { PluginManager.loadInstalled(this@StreaxxioApp) }
                .onFailure { Log.w("StreaxxioApp", "loadInstalled failed", it) }
            runCatching { MediaDownloader.startPendingDownloads() }
                .onFailure { Log.w("StreaxxioApp", "startPendingDownloads failed", it) }
        }
    }
}
