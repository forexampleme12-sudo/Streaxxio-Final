package io.streaxxio.app

import android.app.Application
import io.streaxxio.app.data.MediaDownloader
import io.streaxxio.app.data.Store

class StreaxxioApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        MediaDownloader.startPendingDownloads()
    }
}
