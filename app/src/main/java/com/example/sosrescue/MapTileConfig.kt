package com.example.sosrescue

import android.content.Context
import org.osmdroid.config.Configuration
import java.io.File

/** Configure requests so OSM can identify this app and reuse viewed tiles safely. */
fun configureMapTiles(context: Context) {
    Configuration.getInstance().apply {
        userAgentValue = "SOSRescue/1.0 (Android; ${context.packageName})"
        osmdroidTileCache = File(context.cacheDir, "osmdroid-sosrescue-v2")
        tileFileSystemCacheMaxBytes = 200L * 1024 * 1024
        tileFileSystemCacheTrimBytes = 160L * 1024 * 1024
        tileDownloadThreads = 2
        tileFileSystemThreads = 4
        expirationOverrideDuration = 30L * 24 * 60 * 60 * 1000L
    }
}
