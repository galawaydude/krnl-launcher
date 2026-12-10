package com.krnl.launcher.media

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.service.notification.StatusBarNotification
import com.krnl.launcher.util.StateHolder

data class NavInfo(
    val active: Boolean = false,
    val title: String = "",
    val text: String = "",
    val sub: String = "",
    val arrow: Bitmap? = null
)

object NavState {

    const val MAPS = "com.google.android.apps.maps"
    val info = StateHolder(NavInfo())
    @Volatile
    private var key: String? = null
    @Volatile
    private var contentIntent: PendingIntent? = null
    private var lastIconStamp: Int = 0

    fun isNavigation(sbn: StatusBarNotification): Boolean {
        if (sbn.packageName != MAPS) return false
        val n = sbn.notification ?: return false
        if (n.category == Notification.CATEGORY_NAVIGATION) return true
        val channel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) n.channelId.orEmpty().lowercase() else ""
        return sbn.isOngoing && (channel.contains("nav") || channel.contains("guidance"))
    }

    fun onPosted(context: Context, sbn: StatusBarNotification) {
        if (!isNavigation(sbn)) return
        val n = sbn.notification
        val ex = n.extras
        val instruction = ex?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val detail = (ex?.getCharSequence(Notification.EXTRA_TEXT) ?: ex?.getCharSequence(Notification.EXTRA_BIG_TEXT))?.toString().orEmpty().trim()
        val distance = ex?.getCharSequence("android.shortCriticalText")?.toString().orEmpty().trim()
        val arrive = (ex?.getCharSequence(Notification.EXTRA_SUB_TEXT) ?: ex?.getCharSequence(Notification.EXTRA_INFO_TEXT))?.toString().orEmpty().trim()
        val max = ex?.getInt(Notification.EXTRA_PROGRESS_MAX, 0) ?: 0
        val done = ex?.getInt(Notification.EXTRA_PROGRESS, 0) ?: 0
        val left = if (max > 0 && done in 0..max) formatMeters(max - done) else ""
        val title = distance
        val text = listOf(instruction, detail).filter { it.isNotEmpty() }.joinToString(" · ")
        val sub = listOf(arrive, if (left.isNotEmpty()) "$left left" else "").filter { it.isNotEmpty() }.joinToString(" · ")
        key = sbn.key
        contentIntent = n.contentIntent
        val prev = info.value
        val arrow = arrowFrom(context, n) ?: prev.arrow
        info.value = NavInfo(true, title, text, sub, arrow)
    }

    fun onRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName != MAPS) return
        if (key != null && sbn.key != key) return
        clear()
    }

    fun clear() {
        key = null
        contentIntent = null
        lastIconStamp = 0
        info.value = NavInfo()
    }

    fun open(context: Context): Boolean {
        val pi = contentIntent
        if (pi != null) {
            val ok = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val opts = ActivityOptions.makeBasic()
                        .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    pi.send(context, 0, null, null, null, null, opts.toBundle())
                } else {
                    pi.send()
                }
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        val launch = context.packageManager.getLaunchIntentForPackage(MAPS) ?: return false
        return runCatching {
            context.startActivity(launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    fun formatMeters(m: Int): String = when {
        m >= 100_000 -> "%,d km".format(m / 1000)
        m >= 1000 -> "%.1f km".format(m / 1000f)
        else -> "${(m / 10) * 10} m"
    }

    private fun arrowFrom(context: Context, n: Notification): Bitmap? {
        val icon = n.getLargeIcon() ?: return null
        val stamp = System.identityHashCode(icon)
        if (stamp == lastIconStamp && info.value.arrow != null) return info.value.arrow
        val d = runCatching { icon.loadDrawable(context) }.getOrNull() ?: return null
        val px = 120
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        d.setBounds(0, 0, px, px)
        d.draw(c)
        lastIconStamp = stamp
        return bmp
    }
}
