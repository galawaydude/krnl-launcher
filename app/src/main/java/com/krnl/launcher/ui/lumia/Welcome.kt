package com.krnl.launcher.ui.lumia

import android.app.AlarmManager
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

data class WelcomePerm(val id: String, val title: String, val why: String, val granted: Boolean)

object LumoPerms {
    const val HOME = "home"
    const val USAGE = "usage"
    const val MEDIA = "media"
    const val REMIND = "remind"

    fun list(context: Context): List<WelcomePerm> = listOf(
        WelcomePerm(HOME, "default home screen", "so the home button always brings you back to Start", isHome(context)),
        WelcomePerm(USAGE, "screen time", "lets the screen time tile count how long you use each app", hasUsage(context)),
        WelcomePerm(MEDIA, "now playing", "lets the music tile show and control what's playing", hasMedia(context)),
        WelcomePerm(REMIND, "reminders", "lets reminders notify you right on time", hasRemind(context))
    )

    fun isHome(context: Context): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val info = context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        return info?.activityInfo?.packageName == context.packageName
    }

    fun hasUsage(context: Context): Boolean {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasMedia(context: Context): Boolean =
        Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty().contains(context.packageName)

    fun hasNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun hasExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return true
        return am.canScheduleExactAlarms()
    }

    fun hasRemind(context: Context): Boolean = hasNotify(context) && hasExact(context)

    fun openSettings(context: Context, action: String, withPackage: Boolean = false) {
        runCatching {
            val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (withPackage) intent.data = Uri.parse("package:${context.packageName}")
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun openNotificationSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { openSettings(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, withPackage = true) }
    }
}

class WelcomeView(
    context: Context,
    private val fonts: MetroFonts,
    private var metro: Metro,
    private var topInsetPx: Int,
    private var bottomInsetPx: Int,
    private val onPerm: (String) -> Unit,
    private val onDone: () -> Unit
) : FrameLayout(context) {

    private var page = 0
    private var perms: List<WelcomePerm> = LumoPerms.list(context)
    private val scroll = ScrollView(context).apply {
        isVerticalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
    }
    private val bar = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    init {
        setBackgroundColor(metro.bg)
        isClickable = true
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(bar, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        render()
    }

    fun setInsets(top: Int, bottom: Int) {
        if (top == topInsetPx && bottom == bottomInsetPx) return
        topInsetPx = top
        bottomInsetPx = bottom
        render()
    }

    fun setTheme(next: Metro) {
        if (next == metro) return
        metro = next
        setBackgroundColor(metro.bg)
        render()
    }

    fun refreshPerms() {
        val next = LumoPerms.list(context)
        if (next == perms) return
        perms = next
        if (page == PAGES - 1) render()
    }

    fun back(): Boolean {
        if (page == 0) return false
        go(page - 1)
        return true
    }

    private fun side() = (resources.displayMetrics.widthPixels * 0.05f).toInt()

    private fun go(next: Int) {
        val dir = if (next > page) 1 else -1
        page = next
        scroll.animate().cancel()
        scroll.alpha = 0f
        scroll.translationX = dir * resources.displayMetrics.widthPixels / 6f
        render()
        scroll.scrollTo(0, 0)
        scroll.animate().alpha(1f).translationX(0f).setDuration(280L).setInterpolator(MetroEase).start()
    }

    private fun render() {
        scroll.removeAllViews()
        val side = side()
        val barH = fonts.dpi(76f)
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(side, topInsetPx + (side * 0.8f).toInt(), side, bottomInsetPx + barH + side)
        }
        when (page) {
            0 -> intro(col, side)
            1 -> startTips(col, side)
            2 -> appTips(col, side)
            else -> permissions(col, side)
        }
        scroll.addView(col, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        renderBar(side, barH)
    }

    private fun header(col: LinearLayout, side: Int, big: String) {
        col.addView(TextView(context).apply {
            text = "LUMO"
            typeface = fonts.semibold
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(metro.fg)
        })
        col.addView(TextView(context).apply {
            text = big
            typeface = fonts.light
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 56f)
            letterSpacing = -1f / 56f
            setTextColor(metro.fg)
            translationX = -fonts.dp(2f)
            setPadding(0, fonts.dpi(2f), 0, side)
            includeFontPadding = false
        })
    }

    private fun body(col: LinearLayout, side: Int, text: String) {
        col.addView(TextView(context).apply {
            this.text = text
            typeface = fonts.regular
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(metro.subtle)
            setLineSpacing(0f, 1.1f)
            setPadding(0, 0, 0, side)
        })
    }

    private fun tip(col: LinearLayout, title: String, sub: String, subColor: Int = metro.subtle, onTap: (() -> Unit)? = null) {
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, fonts.dpi(10f), 0, fonts.dpi(10f))
            if (onTap != null) {
                isClickable = true
                attachTilt()
                setOnClickListener { onTap() }
            }
        }
        box.addView(TextView(context).apply {
            text = title
            typeface = fonts.semilight
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            setTextColor(metro.fg)
            includeFontPadding = false
        })
        box.addView(TextView(context).apply {
            text = sub
            typeface = fonts.regular
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(subColor)
            includeFontPadding = false
            setPadding(0, fonts.dpi(3f), 0, 0)
        })
        col.addView(box, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    private fun intro(col: LinearLayout, side: Int) {
        header(col, side, "welcome")
        body(col, side, "Lumo turns your phone into a Windows Phone style Start screen: live tiles, a simple app list, and nothing running that you didn't ask for. Here's a quick tour, it takes half a minute.")
        tip(col, "tiny", "an app under 300 KB that barely touches your memory")
        tip(col, "private", "lumo only goes online to check for its own updates")
        tip(col, "yours", "every tile can be any app, any size, anywhere")
    }

    private fun startTips(col: LinearLayout, side: Int) {
        header(col, side, "start")
        body(col, side, "Start is your home screen. Pin the apps you use most and arrange them however you like.")
        tip(col, "tap a tile", "opens the app or the widget")
        tip(col, "hold a tile", "then drag to move it, use the corners to unpin, resize, or see more")
        tip(col, "hold empty space", "opens settings: dark or light, accent colour, rounded corners and more")
        tip(col, "the + button", "adds widgets like notes, reminders, torch, clock and now playing")
        tip(col, "swipe the notes tile", "starts a new note straight away")
    }

    private fun appTips(col: LinearLayout, side: Int) {
        header(col, side, "apps")
        body(col, side, "Everything else lives in the app list, one swipe away.")
        tip(col, "swipe left", "to see all your apps, A to Z")
        tip(col, "tap a letter", "jumps straight to apps starting with that letter")
        tip(col, "search", "the search button finds any app as you type")
        tip(col, "settings", "the gear at the top of the app list opens settings")
        tip(col, "hold an app", "pin it to Start, open app info, or uninstall it")
    }

    private fun permissions(col: LinearLayout, side: Int) {
        header(col, side, "permissions")
        body(col, side, "Lumo works without any of these, but some tiles need them. Tap one to allow it.")
        for (p in perms) {
            if (p.granted) {
                tip(col, "✓  ${p.title}", "allowed", metro.subtle) { onPerm(p.id) }
            } else {
                tip(col, p.title, "${p.why} · tap to allow", metro.accent) { onPerm(p.id) }
            }
        }
        col.addView(TextView(context).apply {
            text = "You can come back to this any time from settings. AI mode, where agents can use your phone for you, is in settings too and stays off until you set it up."
            typeface = fonts.regular
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(metro.subtle)
            setPadding(0, side, 0, 0)
        })
    }

    private fun renderBar(side: Int, barH: Int) {
        bar.removeAllViews()
        bar.setBackgroundColor(metro.bg)
        bar.setPadding(side, 0, side, bottomInsetPx)
        bar.layoutParams = (bar.layoutParams as LayoutParams).apply { height = barH + bottomInsetPx }
        val last = page == PAGES - 1
        bar.addView(TextView(context).apply {
            text = if (last) "" else "skip"
            typeface = fonts.semibold
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(metro.subtle)
            setPadding(0, fonts.dpi(12f), fonts.dpi(16f), fonts.dpi(12f))
            if (!last) {
                isClickable = true
                setOnClickListener { go(PAGES - 1) }
            }
        }, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        val dots = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        for (i in 0 until PAGES) {
            dots.addView(android.view.View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (i == page) metro.fg else metro.disabled)
                }
            }, LinearLayout.LayoutParams(fonts.dpi(7f), fonts.dpi(7f)).apply {
                leftMargin = fonts.dpi(4f)
                rightMargin = fonts.dpi(4f)
            })
        }
        bar.addView(dots, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        bar.addView(TextView(context).apply {
            text = if (last) "done" else "next"
            typeface = fonts.semibold
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(metro.accent)
                if (metro.rounded) cornerRadius = fonts.dp(CORNER_DP * 0.75f)
            }
            minWidth = fonts.dpi(96f)
            setPadding(fonts.dpi(20f), fonts.dpi(11f), fonts.dpi(20f), fonts.dpi(11f))
            isClickable = true
            attachTilt()
            setOnClickListener { if (last) onDone() else go(page + 1) }
        }, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
    }

    private companion object {
        const val PAGES = 4
    }
}
