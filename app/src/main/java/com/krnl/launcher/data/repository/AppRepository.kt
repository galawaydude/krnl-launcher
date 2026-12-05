package com.krnl.launcher.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Telephony
import android.provider.Settings
import com.krnl.launcher.data.model.AppEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppRepository(private val context: Context) {

    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: UserHandle?) = refresh()
        override fun onPackageAdded(packageName: String?, user: UserHandle?) = refresh()
        override fun onPackageChanged(packageName: String?, user: UserHandle?) = refresh()
        override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = refresh()
        override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = refresh()
        override fun onPackagesSuspended(packageNames: Array<out String>?, user: UserHandle?) = refresh()
        override fun onPackagesUnsuspended(packageNames: Array<out String>?, user: UserHandle?) = refresh()
    }

    init {
        launcherApps.registerCallback(callback)
        refresh()
    }

    fun refresh() {
        scope.launch {
            val myHandle = Process.myUserHandle()
            val myPackage = context.packageName
            val profiles = runCatching { userManager.userProfiles }.getOrDefault(listOf(myHandle))
            val loaded = mutableListOf<AppEntry>()

            for (profile in profiles) {
                val activities = runCatching {
                    launcherApps.getActivityList(null, profile)
                }.getOrDefault(emptyList())

                for (info in activities) {
                    val pkg = info.componentName.packageName
                    if (pkg == myPackage) continue
                    loaded += AppEntry(
                        packageName = pkg,
                        activityName = info.componentName.className,
                        label = info.label?.toString()?.trim().orEmpty().ifEmpty { pkg },
                        userHandle = profile,
                        isWorkProfile = profile != myHandle
                    )
                }
            }

            loaded.sortBy { it.label.lowercase() }
            _apps.value = loaded
        }
    }

    fun launch(entry: AppEntry): Boolean {
        if (entry.isWorkProfile && runCatching { userManager.isQuietModeEnabled(entry.userHandle) }.getOrDefault(false)) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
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
            { byIntent(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) ?: byKeywords("camera") },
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

        return resolvers.map { resolve ->
            val entry = runCatching { resolve() }.getOrNull()
            entry?.key?.also { used += it }
        }
    }

    fun openDefaultClock() {
        val candidates = listOf(
            Intent(AlarmClock.ACTION_SHOW_ALARMS),
            Intent(AlarmClock.ACTION_SET_ALARM)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) return
        }
    }

    fun openDefaultCalendar() {
        runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_CALENDAR)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    data = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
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
}
