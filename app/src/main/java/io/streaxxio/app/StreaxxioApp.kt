package io.streaxxio.app

import android.app.Application
import io.streaxxio.app.data.Store
import io.streaxxio.app.download.Downloader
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
        Downloader.init(this)

        appScope.launch {
            runCatching { RepoStore.seedDefaults(this@StreaxxioApp) }
            val firstRun = runCatching {
                Store.repos().any { it.lastSync == 0L } || Store.plugins().isEmpty()
            }.getOrDefault(true)
            if (firstRun) {
                // seeds + downloads the starter provider set on first launch
                runCatching { RepoStore.syncAll(this@StreaxxioApp) }
            } else {
                runCatching { PluginManager.loadInstalled(this@StreaxxioApp) }
            }
        }
    }
}
