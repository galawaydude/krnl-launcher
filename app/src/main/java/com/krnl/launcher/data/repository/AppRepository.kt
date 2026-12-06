package com.krnl.launcher.data.repository

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.AlarmClock
import android.provider.Settings
import android.provider.Telephony
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.util.StateHolder
import java.util.Locale
import java.util.concurrent.Executor

class AppRepository(private val context: Context, private val io: Executor) {

    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager
    private val labelPrefs: SharedPreferences = context.getSharedPreferences("krnl_labels", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())

    val apps = StateHolder<List<AppEntry>>(emptyList())

    @Volatile
    private var eagerKeys: Set<String> = emptySet()

    @Volatile
    private var allLabelsResolved = false

    @Volatile
    var hasFullList = false
        private set

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: UserHandle?) {
            if (!packageName.isNullOrBlank()) {
                main.postDelayed({
                    invalidatePackage(packageName)
                    refresh()
                }, 260L)
            } else {
                refresh()
            }
        }
        override fun onPackageAdded(packageName: String?, user: UserHandle?) {
            invalidatePackage(packageName)
            refresh()
        }
        override fun onPackageChanged(packageName: String?, user: UserHandle?) {
            invalidatePackage(packageName)
            refresh()
        }
        override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) {
            packageNames?.forEach { invalidatePackage(it) }
            refresh()
        }
        override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) {
            packageNames?.forEach { invalidatePackage(it) }
            refresh()
        }
        override fun onPackagesSuspended(packageNames: Array<out String>?, user: UserHandle?) = refresh()
        override fun onPackagesUnsuspended(packageNames: Array<out String>?, user: UserHandle?) = refresh()
    }

    init {
        launcherApps.registerCallback(callback)
    }

    fun start(pinnedKeys: Set<String>) {
        eagerKeys = pinnedKeys
        restorePinnedSnapshot(pinnedKeys)
        refresh(resolveAll = false)
    }

    private fun restorePinnedSnapshot(pinnedKeys: Set<String>) {
        if (pinnedKeys.isEmpty()) return
        val myHandle = Process.myUserHandle()
        val restored = ArrayList<AppEntry>(pinnedKeys.size)
        for (key in pinnedKeys) {
            if (key.startsWith("w:") || key.contains('@')) continue
            val slash = key.indexOf('/')
            if (slash <= 0 || slash >= key.lastIndex) continue
            val pkg = key.substring(0, slash)
            val act = key.substring(slash + 1)
            val cached = labelPrefs.getString(key, null)
            val sep = cached?.indexOf('|') ?: -1
            val label = if (cached != null && sep >= 0 && sep < cached.lastIndex) {
                cached.substring(sep + 1)
            } else {
                fallbackLabel(pkg)
            }
            restored.add(AppEntry(pkg, act, label, myHandle, false))
        }
        if (restored.isNotEmpty()) {
            restored.sortBy { it.label.lowercase(Locale.US) }
            apps.value = restored
        }
    }

    fun ensureAllLabelsResolved() {
        if (!allLabelsResolved) refresh(resolveAll = true)
    }

    fun cachedLabelForPackage(pkg: String): String? {
        val raw = labelPrefs.getString("pkg:$pkg", null) ?: return null
        val sep = raw.indexOf('|')
        return if (sep >= 0 && sep < raw.lastIndex) raw.substring(sep + 1) else null
    }

    fun cachePackageLabel(pkg: String, label: String) {
        if (label.isNotBlank()) {
            labelPrefs.edit().putString("pkg:$pkg", "0|$label").apply()
        }
    }

    private fun invalidatePackage(pkg: String?) {
        if (pkg.isNullOrBlank()) return
        val prefix = "$pkg/"
        val editor = labelPrefs.edit()
        var dirty = false
        for (k in labelPrefs.all.keys) {
            if (k.startsWith(prefix) || k == "pkg:$pkg") {
                editor.remove(k)
                dirty = true
            }
        }
        if (dirty) editor.apply()
        allLabelsResolved = false
    }

    fun refresh(resolveAll: Boolean = allLabelsResolved) {
        io.execute {
            val localeTag = Locale.getDefault().toLanguageTag()
            if (labelPrefs.getString(KEY_LOCALE, null) != localeTag) {
                labelPrefs.edit().clear().putString(KEY_LOCALE, localeTag).apply()
            }

            val myHandle = Process.myUserHandle()
            val myPackage = context.packageName
            val profiles = runCatching { userManager.userProfiles }.getOrDefault(listOf(myHandle))
            val loaded = ArrayList<AppEntry>(64)
            val editor = labelPrefs.edit()
            var dirty = false
            var unresolved = false
            val eager = eagerKeys

            for (profile in profiles) {
                val activities = runCatching {
                    launcherApps.getActivityList(null, profile)
                }.getOrDefault(emptyList())

                for (info in activities) {
                    val pkg = info.componentName.packageName
                    if (pkg == myPackage) continue
                    val act = info.componentName.className
                    val isWork = profile != myHandle
                    val key = if (isWork) "$pkg/$act@${profile.hashCode()}" else "$pkg/$act"
                    val stamp = (info.applicationInfo?.sourceDir ?: "").hashCode().toString()

                    val label = resolveCachedLabel(info, key, pkg, stamp, resolveAll || key in eager) { fresh ->
                        editor.putString(key, "$stamp|$fresh")
                        if (!isWork) editor.putString("pkg:$pkg", "$stamp|$fresh")
                        dirty = true
                    }
                    val finalLabel = if (label != null) {
                        label
                    } else {
                        unresolved = true
                        fallbackLabel(pkg)
                    }

                    loaded.add(
                        AppEntry(
                            packageName = pkg,
                            activityName = act,
                            label = finalLabel,
                            userHandle = profile,
                            isWorkProfile = isWork
                        )
                    )
                }
            }

            if (dirty) editor.apply()
            allLabelsResolved = !unresolved
            loaded.sortBy { it.label.lowercase(Locale.US) }
            hasFullList = true
            apps.value = loaded
        }
    }

    private inline fun resolveCachedLabel(
        info: LauncherActivityInfo,
        key: String,
        pkg: String,
        stamp: String,
        allowIpc: Boolean,
        onPersist: (String) -> Unit
    ): String? {
        val nonLocal = info.applicationInfo?.nonLocalizedLabel?.toString()?.trim()
        val cached = labelPrefs.getString(key, null)
        if (cached != null) {
            val sep = cached.indexOf('|')
            if (sep > 0 && cached.substring(0, sep) == stamp && sep < cached.lastIndex) {
                return cached.substring(sep + 1)
            }
        }
        if (!allowIpc) {
            if (!nonLocal.isNullOrEmpty() && info.applicationInfo?.labelRes == 0) return nonLocal
            return null
        }
        val resolved = runCatching { info.label?.toString()?.trim() }.getOrNull()
            .orEmpty()
            .ifEmpty { fallbackLabel(pkg) }
        onPersist(resolved)
        return resolved
    }

    private fun fallbackLabel(pkg: String): String {
        val seg = pkg.substringAfterLast('.').ifBlank { pkg }
        return seg.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    }

    fun launch(entry: AppEntry): Boolean {
        if (entry.isWorkProfile && runCatching { userManager.isQuietModeEnabled(entry.userHandle) }.getOrDefault(false)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { userManager.requestQuietModeEnabled(false, entry.userHandle) }
                return true
            }
            return false
        }
        return runCatching {
            if (!launcherApps.isActivityEnabled(entry.componentName, entry.userHandle)) return@runCatching false
            launcherApps.startMainActivity(entry.componentName, entry.userHandle, null, null)
            true
        }.getOrElse {
            if (entry.isWorkProfile) return@getOrElse false
            runCatching {
                val intent = context.packageManager.getLaunchIntentForPackage(entry.packageName)
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent != null) {
                    context.startActivity(intent)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
        }
    }

    fun openAppInfo(entry: AppEntry) {
        runCatching {
            launcherApps.startAppDetailsActivity(entry.componentName, entry.userHandle, null, null)
        }.onFailure {
            runCatching {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", entry.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    fun requestUninstall(entry: AppEntry) {
        runCatching {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.fromParts("package", entry.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun resolveDefaultSlots(apps: List<AppEntry>): List<String?> {
        val personal = apps.filterNot { it.isWorkProfile }
        val used = HashSet<String>()

        fun entryFor(pkg: String?): AppEntry? {
            if (pkg.isNullOrBlank() || pkg == "android") return null
            return personal.firstOrNull { it.packageName == pkg && it.key !in used }
        }

        fun byIntent(intent: Intent): AppEntry? {
            val pm = context.packageManager
            val preferred = runCatching {
                pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            }.getOrNull()
            entryFor(preferred)?.let { return it }
            val candidates = runCatching {
                pm.queryIntentActivities(intent, 0).map { it.activityInfo.packageName }
            }.getOrDefault(emptyList())
            return candidates.firstNotNullOfOrNull { entryFor(it) }
        }

        fun byKeywords(vararg keywords: String): AppEntry? = keywords.firstNotNullOfOrNull { kw ->
            personal.firstOrNull { app ->
                app.key !in used && (app.packageName.lowercase().contains(kw) || app.label.lowercase().contains(kw))
            }
        }

        fun selector(category: String) = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category)

        val resolvers: List<() -> AppEntry?> = listOf(
            { byIntent(Intent(Intent.ACTION_DIAL)) ?: byKeywords("dialer") },
            {
                entryFor(runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull())
                    ?: byIntent(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")))
                    ?: byKeywords("messaging", "messages")
            },
            { byIntent(Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) ?: byKeywords("camera") },
            {
                byIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE))
                    ?: byKeywords("browser", "chrome", "firefox")
            },
            { byKeywords("keep", "notes", "obsidian", "notion", "memo") },
            { byIntent(selector(Intent.CATEGORY_APP_GALLERY)) ?: byKeywords("photos", "gallery") },
            { byIntent(selector(Intent.CATEGORY_APP_MAPS)) ?: byKeywords("maps", "osmand") },
            { byIntent(Intent(AlarmClock.ACTION_SHOW_ALARMS)) ?: byKeywords("deskclock", "clock") },
            { byIntent(selector(Intent.CATEGORY_APP_CONTACTS)) ?: byKeywords("contacts") },
            { byKeywords("documentsui", "files", "filemanager", "myfiles") },
            { byIntent(selector(Intent.CATEGORY_APP_CALCULATOR)) ?: byKeywords("calculator") },
            { byIntent(Intent(Settings.ACTION_SETTINGS)) }
        )

        val slots = resolvers.map { resolve ->
            val entry = runCatching { resolve() }.getOrNull()
            entry?.key?.also { used += it }
        }
        val resolvedKeys = slots.filterNotNull().toSet()
        if (resolvedKeys.isNotEmpty() && !allLabelsResolved) {
            eagerKeys = resolvedKeys
            refresh(resolveAll = false)
        }
        return slots
    }

    fun openDefaultHomeSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun cleanup() {
        runCatching { launcherApps.unregisterCallback(callback) }
    }

    private companion object {
        const val KEY_LOCALE = "_locale"
    }
}
