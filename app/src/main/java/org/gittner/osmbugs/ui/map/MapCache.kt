package org.gittner.osmbugs.ui.map

import android.content.Context
import org.maplibre.android.MapLibre
import org.maplibre.android.offline.OfflineManager
import timber.log.Timber

/** Limits the space for tiles that the map keeps after downloading them */
fun setMapCacheSize(context: Context, megabytes: Int) {
    offlineManager(context).setMaximumAmbientCacheSize(megabytes * 1024L * 1024L, callback {
        if (!it) Timber.w("The cache size was not changed")
    })
}

fun clearMapCache(context: Context, onDone: (success: Boolean) -> Unit) {
    offlineManager(context).clearAmbientCache(callback(onDone))
}

private fun offlineManager(context: Context): OfflineManager {
    MapLibre.getInstance(context)
    return OfflineManager.getInstance(context)
}

private fun callback(onDone: (Boolean) -> Unit) = object : OfflineManager.FileSourceCallback {
    override fun onSuccess() = onDone(true)

    override fun onError(message: String) {
        Timber.w(message)
        onDone(false)
    }
}
