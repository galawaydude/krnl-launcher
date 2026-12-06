package com.krnl.launcher.data.repository

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.krnl.launcher.data.model.AppEntry
import org.xmlpull.v1.XmlPullParser

@Immutable
data class IconPackOption(
    val id: String,
    val label: String,
    val subtitle: String,
    val isExternal: Boolean = false
)

class IconPackRepository(private val context: Context) {

    private val bitmapCache = object : LruCache<String, ImageBitmap>(24) {}
    private var loadedPackPkg: String? = null
    private var appFilterMap: Map<String, String> = emptyMap()

    fun availablePacks(): List<IconPackOption> {
        val builtIn = listOf(
            IconPackOption(ID_SYSTEM, "App Icons", "Original full-color icons"),
            IconPackOption(ID_THEMED, "Themed Icons", "Adaptive monochrome icons in theme color"),
            IconPackOption(ID_MINIMAL, "Minimal Glyphs", "Clean monochrome strokes · 0 KB bitmap cache")
        )
        val pm = context.packageManager
        val discovered = LinkedHashMap<String, IconPackOption>()
        for (action in PACK_ACTIONS) {
            val matches = runCatching { pm.queryIntentActivities(Intent(action), 0) }.getOrDefault(emptyList())
            for (ri in matches) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || discovered.containsKey(pkg)) continue
                val label = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg.substringAfterLast('.'))
                discovered[pkg] = IconPackOption(
                    id = "$EXTERNAL_PREFIX$pkg",
                    label = label,
                    subtitle = "Installed icon pack",
                    isExternal = true
                )
            }
        }
        return builtIn + discovered.values
    }

    fun loadTileIcon(app: AppEntry, packId: String, tintColorArgb: Int = 0): ImageBitmap? {
        if (packId == ID_MINIMAL) return null
        val cacheKey = if (packId == ID_THEMED) "$packId|$tintColorArgb|${app.key}" else "$packId|${app.key}"
        synchronized(bitmapCache) {
            bitmapCache.get(cacheKey)?.let { return it }
        }
        val drawable = when {
            packId.startsWith(EXTERNAL_PREFIX) -> loadExternalIcon(packId.removePrefix(EXTERNAL_PREFIX), app)
                ?: loadSystemIcon(app)
            packId == ID_THEMED -> loadThemedIcon(app, tintColorArgb) ?: loadSystemIcon(app)
            else -> loadSystemIcon(app)
        } ?: return null

        val bmp = drawableToBitmap(drawable, ICON_PX) ?: return null
        val img = bmp.asImageBitmap()
        synchronized(bitmapCache) {
            bitmapCache.put(cacheKey, img)
        }
        return img
    }

    fun loadPackageIcon(packageName: String): ImageBitmap? {
        if (packageName.isBlank()) return null
        val cacheKey = "pkg|$packageName"
        synchronized(bitmapCache) {
            bitmapCache.get(cacheKey)?.let { return it }
        }
        val drawable = runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull() ?: return null
        val bmp = drawableToBitmap(drawable, ICON_PX) ?: return null
        val img = bmp.asImageBitmap()
        synchronized(bitmapCache) {
            bitmapCache.put(cacheKey, img)
        }
        return img
    }

    fun trimCaches() {
        synchronized(bitmapCache) {
            bitmapCache.evictAll()
        }
        loadedPackPkg = null
        appFilterMap = emptyMap()
    }

    private fun loadSystemIcon(app: AppEntry): Drawable? = runCatching {
        context.packageManager.getActivityIcon(app.componentName)
    }.getOrElse {
        runCatching { context.packageManager.getApplicationIcon(app.packageName) }.getOrNull()
    }

    private fun loadThemedIcon(app: AppEntry, tintColorArgb: Int): Drawable? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val d = loadSystemIcon(app) as? AdaptiveIconDrawable ?: return null
        val mono = d.monochrome?.mutate() ?: return null
        if (tintColorArgb != 0) mono.setTint(tintColorArgb)
        return mono
    }

    private fun loadExternalIcon(packPkg: String, app: AppEntry): Drawable? {
        val map = ensureAppFilter(packPkg)
        val compKey = "ComponentInfo{${app.packageName}/${app.activityName}}"
        val resName = map[compKey]
            ?: map.entries.firstOrNull { it.key.startsWith("ComponentInfo{${app.packageName}/") }?.value
            ?: return null
        return runCatching {
            val res = context.packageManager.getResourcesForApplication(packPkg)
            val id = res.getIdentifier(resName, "drawable", packPkg)
            if (id != 0) res.getDrawable(id, null) else null
        }.getOrNull()
    }

    @Synchronized
    private fun ensureAppFilter(packPkg: String): Map<String, String> {
        if (loadedPackPkg == packPkg) return appFilterMap
        val out = HashMap<String, String>(256)
        runCatching {
            val res = context.packageManager.getResourcesForApplication(packPkg)
            val xmlId = res.getIdentifier("appfilter", "xml", packPkg)
            if (xmlId != 0) {
                val parser = res.getXml(xmlId)
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name == "item") {
                        val comp = parser.getAttributeValue(null, "component")
                        val draw = parser.getAttributeValue(null, "drawable")
                        if (!comp.isNullOrBlank() && !draw.isNullOrBlank()) {
                            out[comp] = draw
                        }
                    }
                    event = parser.next()
                }
            }
        }
        loadedPackPkg = packPkg
        appFilterMap = out
        return out
    }

    private fun drawableToBitmap(d: Drawable, sizePx: Int): Bitmap? = runCatching {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        d.setBounds(0, 0, sizePx, sizePx)
        d.draw(canvas)
        bmp
    }.getOrNull()

    companion object {
        const val ID_SYSTEM = "system"
        const val ID_THEMED = "themed"
        const val ID_MINIMAL = "minimal"
        const val EXTERNAL_PREFIX = "pack:"
        private const val ICON_PX = 128
        private val PACK_ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.anddoes.launcher.THEME",
            "com.teslacoilsw.launcher.THEME"
        )
    }
}
