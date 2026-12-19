package io.streaxxio.app

import android.app.Application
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

        appScope.launch {
            runCatching { RepoStore.seedDefaults(this@StreaxxioApp) }
            runCatching { RepoStore.syncAll(this@StreaxxioApp) }
            runCatching { PluginManager.loadInstalled(this@StreaxxioApp) }
            runCatching { MediaDownloader.startPendingDownloads() }
        }
    }
}
