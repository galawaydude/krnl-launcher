package com.krnl.launcher.data.repository

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.krnl.launcher.data.model.AppEntry
import java.io.File
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class TileIcon(val image: ImageBitmap, val glyph: Boolean, val color: Int)

class TileIconCache(private val context: Context) {

    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val dir = File(context.cacheDir, "tile_icons").apply { mkdirs() }
    private val index: MutableMap<String, String> by lazy {
        ConcurrentHashMap<String, String>().apply {
            dir.list()?.forEach { name -> name.substringBeforeLast('_', "").takeIf { it.isNotEmpty() }?.let { put(it.substringBeforeLast('_'), name) } }
        }
    }
    private val memory = object : LruCache<String, TileIcon>(MEMORY_BYTES) {
        override fun sizeOf(key: String, value: TileIcon): Int = value.image.width * value.image.height * 4
    }

    fun peek(app: AppEntry): TileIcon? = synchronized(memory) { memory.get(app.key) }

    fun load(app: AppEntry): TileIcon? {
        peek(app)?.let { return it }
        val stamp = runCatching {
            context.packageManager.getPackageInfo(app.packageName, 0).lastUpdateTime
        }.getOrDefault(0L)
        val base = "${VERSION}${app.key.hashCode().toUInt().toString(36)}_${stamp.toString(36)}"
        val icon = index[base]?.let { fromDisk(it) } ?: render(app)?.also { (bmp, glyph, color) ->
            runCatching {
                clearStale(app)
                val name = "${base}_${if (glyph) 'g' else 'c'}_${Integer.toHexString(color)}.png"
                File(dir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                index[base] = name
            }
        }?.let { (bmp, glyph, color) -> TileIcon(bmp.asImageBitmap(), glyph, color) } ?: return null
        synchronized(memory) { memory.put(app.key, icon) }
        return icon
    }

    private fun fromDisk(name: String): TileIcon? = runCatching {
        val parts = name.removeSuffix(".png").split('_')
        val color = parts.last().toLong(16).toInt()
        val glyph = parts[parts.size - 2] == "g"
        BitmapFactory.decodeFile(File(dir, name).path)?.let { TileIcon(it.asImageBitmap(), glyph, color) }
    }.getOrNull()

    private fun clearStale(app: AppEntry) {
        val hash = app.key.hashCode().toUInt().toString(36)
        dir.listFiles()?.forEach { f ->
            val n = f.name
            if (n.startsWith("${VERSION}${hash}_") || (!n.startsWith(VERSION) && n.startsWith("${hash}_"))) {
                f.delete()
                index.entries.removeAll { it.value == n }
            }
        }
    }

    private fun isSystem(app: AppEntry): Boolean = runCatching {
        val flags = context.packageManager.getApplicationInfo(app.packageName, 0).flags
        flags and ApplicationInfo.FLAG_SYSTEM != 0
    }.getOrDefault(false)

    private fun render(app: AppEntry): Triple<Bitmap, Boolean, Int>? {
        val drawable = runCatching {
            launcherApps.getActivityList(app.packageName, app.userHandle)
                .firstOrNull { it.componentName.className == app.activityName }
                ?.getIcon(0)
        }.getOrNull() ?: runCatching { context.packageManager.getApplicationIcon(app.packageName) }.getOrNull()
        ?: return null
        val system = isSystem(app)
        val adaptive = drawable as? AdaptiveIconDrawable
        val plate = adaptive?.background?.let { solidColor(it) }?.let { tame(it) } ?: 0
        val color = when {
            system -> 0
            plate != 0 -> plate
            else -> dominant(drawable)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && adaptive != null) {
            val mono = adaptive.monochrome
            if (mono != null) {
                val m = mono.mutate()
                m.setTint(Color.WHITE)
                return Triple(draw(m, GLYPH_PX, inset = 0.19f), true, color)
            }
        }
        if (!system && adaptive != null && plate != 0) {
            val fg = adaptive.foreground
            if (fg != null) return Triple(draw(fg, GLYPH_PX, inset = 0.19f), true, color)
        }
        return Triple(draw(drawable, COLOR_PX, inset = 0f), false, color)
    }

    private fun solidColor(d: Drawable): Int? {
        val bmp = draw(d, SAMPLE_PX, 0f)
        val px = IntArray(SAMPLE_PX * SAMPLE_PX)
        bmp.getPixels(px, 0, SAMPLE_PX, 0, 0, SAMPLE_PX, SAMPLE_PX)
        bmp.recycle()
        var r = 0L; var g = 0L; var b = 0L; var n = 0
        for (p in px) if (Color.alpha(p) > 200) { r += Color.red(p); g += Color.green(p); b += Color.blue(p); n++ }
        if (n < px.size * 0.9) return null
        val ar = (r / n).toInt(); val ag = (g / n).toInt(); val ab = (b / n).toInt()
        var dev = 0L
        for (p in px) if (Color.alpha(p) > 200) dev += Math.abs(Color.red(p) - ar) + Math.abs(Color.green(p) - ag) + Math.abs(Color.blue(p) - ab)
        if (dev / n > 60) return null
        return Color.rgb(ar, ag, ab)
    }

    private fun dominant(d: Drawable): Int {
        val bmp = draw(d, SAMPLE_PX, 0f)
        val px = IntArray(SAMPLE_PX * SAMPLE_PX)
        bmp.getPixels(px, 0, SAMPLE_PX, 0, 0, SAMPLE_PX, SAMPLE_PX)
        bmp.recycle()
        val hsv = FloatArray(3)
        val weight = FloatArray(BINS)
        val sums = Array(BINS) { FloatArray(3) }
        var opaque = 0
        for (p in px) {
            if (Color.alpha(p) < 200) continue
            opaque++
            Color.colorToHSV(p, hsv)
            if (hsv[1] < 0.35f || hsv[2] < 0.25f) continue
            val bin = ((hsv[0] / 360f) * BINS).toInt().coerceIn(0, BINS - 1)
            val w = hsv[1] * hsv[2]
            weight[bin] += w
            sums[bin][0] += Color.red(p) * w; sums[bin][1] += Color.green(p) * w; sums[bin][2] += Color.blue(p) * w
        }
        val best = weight.indices.maxByOrNull { weight[it] } ?: return 0
        if (opaque == 0 || weight[best] < opaque * 0.08f) return 0
        val w = weight[best]
        return tame(Color.rgb((sums[best][0] / w).toInt(), (sums[best][1] / w).toInt(), (sums[best][2] / w).toInt()))
    }

    private fun tame(c: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(c, hsv)
        if (hsv[1] < 0.22f || hsv[2] < 0.18f) return 0
        hsv[2] = hsv[2].coerceAtMost(0.86f)
        return Color.HSVToColor(hsv)
    }

    private fun draw(d: Drawable, size: Int, inset: Float): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pad = -(size * inset).toInt()
        d.setBounds(pad, pad, size - pad, size - pad)
        d.draw(canvas)
        return bmp
    }

    fun trim() = synchronized(memory) { memory.evictAll() }

    private companion object {
        const val VERSION = "v4"
        const val GLYPH_PX = 112
        const val COLOR_PX = 96
        const val SAMPLE_PX = 24
        const val BINS = 12
        const val MEMORY_BYTES = 3 * 512 * 1024
    }
}
