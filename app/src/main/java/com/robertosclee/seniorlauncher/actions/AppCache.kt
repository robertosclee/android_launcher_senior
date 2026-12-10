package com.robertosclee.seniorlauncher.actions

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Installed apps and their icons, loaded in the background and kept in memory, so the Apps
 * screen and the app pickers open at once. Reading labels and drawing icons for every app is
 * slow (hundreds of milliseconds), which is why it must not happen on the main thread.
 */
object AppCache {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val _apps = MutableStateFlow<List<InstalledApp>?>(null)
    val apps: StateFlow<List<InstalledApp>?> = _apps
    private val icons = ConcurrentHashMap<String, ImageBitmap>()
    private var iconSizePx = 0

    /** Re-reads the app list (and missing icons) in the background; the old list stays visible meanwhile. */
    fun refresh(context: Context, iconPx: Int) {
        val app = context.applicationContext
        scope.launch {
            lock.withLock {
                if (iconPx != iconSizePx) {
                    icons.clear()
                    iconSizePx = iconPx
                }
                val list = DeviceQueries.installedApps(app)
                _apps.value = list
                for (a in list) {
                    if (!icons.containsKey(a.packageName)) {
                        DeviceQueries.appIcon(app, a.packageName, iconPx)?.let { icons[a.packageName] = it }
                    }
                }
                icons.keys.retainAll(list.map { it.packageName }.toSet())
            }
        }
    }

    fun cachedIcon(packageName: String): ImageBitmap? = icons[packageName]

    /** Icon from the cache, else drawn on a background thread and cached. */
    suspend fun icon(context: Context, packageName: String, iconPx: Int): ImageBitmap? =
        icons[packageName] ?: withContext(Dispatchers.IO) {
            DeviceQueries.appIcon(context.applicationContext, packageName, iconPx)
                ?.also { if (iconPx == iconSizePx) icons[packageName] = it }
        }
}
