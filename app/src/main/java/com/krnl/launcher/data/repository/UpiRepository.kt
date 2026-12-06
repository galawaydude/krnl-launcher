package com.krnl.launcher.data.repository

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.net.Uri
import android.os.Process
import androidx.compose.runtime.Immutable
import com.krnl.launcher.data.model.AppEntry

@Immutable
data class UpiAppOption(
    val packageName: String,
    val label: String,
    val installed: Boolean,
    val hasDirectScan: Boolean
)

enum class UpiLaunchResult { SCANNED, OPENED_APP, FAILED }

class UpiRepository(
    private val context: Context,
    private val labelLookup: (String) -> String? = { null },
    private val labelStore: (String, String) -> Unit = { _, _ -> }
) {

    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps

    fun hasShortcutPermission(): Boolean = runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)

    fun catalogOptions(installed: List<AppEntry>): List<UpiAppOption> {
        val pm = context.packageManager
        val installedPkgs = installed.filterNot { it.isWorkProfile }.mapTo(HashSet()) { it.packageName }
        val shortcutOk = hasShortcutPermission()

        return SUPPORTED_CATALOG.map { (pkg, fallbackName) ->
            val isInstalled = pkg in installedPkgs
            val label = if (isInstalled) resolveLabel(pm, pkg, fallbackName) else fallbackName
            val direct = isInstalled && (
                (shortcutOk && findScanShortcut(pkg) != null) ||
                    hasResolvableDeepLink(pm, pkg)
                )
            UpiAppOption(
                packageName = pkg,
                label = label,
                installed = isInstalled,
                hasDirectScan = direct
            )
        }.sortedByDescending { it.installed }
    }

    fun labelForPackage(pkg: String): String {
        if (pkg.isBlank()) return ""
        val fallback = SUPPORTED_CATALOG.firstOrNull { it.first == pkg }?.second ?: pkg.substringAfterLast('.')
        return resolveLabel(context.packageManager, pkg, fallback)
    }

    fun launchScan(packageName: String): UpiLaunchResult {
        if (packageName.isBlank()) return UpiLaunchResult.FAILED
        val pm = context.packageManager

        if (hasShortcutPermission()) {
            val shortcut = findScanShortcut(packageName)
            if (shortcut != null) {
                val ok = runCatching {
                    launcherApps.startShortcut(shortcut, null, null)
                    true
                }.getOrDefault(false)
                if (ok) return UpiLaunchResult.SCANNED
            }
        }

        val uris = DEEP_LINKS[packageName].orEmpty()
        for (raw in uris) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(raw)).apply {
                setPackage(packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            if (pm.resolveActivity(intent, 0) != null) {
                val ok = runCatching {
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (ok) return UpiLaunchResult.SCANNED
            }
        }

        val exportedScanner = findExportedScannerActivity(pm, packageName)
        if (exportedScanner != null) {
            val intent = Intent().apply {
                component = ComponentName(packageName, exportedScanner)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val ok = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (ok) return UpiLaunchResult.SCANNED
        }

        val mainIntent = pm.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return UpiLaunchResult.FAILED
        return if (runCatching { context.startActivity(mainIntent); true }.getOrDefault(false)) {
            UpiLaunchResult.OPENED_APP
        } else {
            UpiLaunchResult.FAILED
        }
    }

    private fun resolveLabel(pm: PackageManager, pkg: String, fallback: String): String {
        labelLookup(pkg)?.let { return it }
        return runCatching {
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString().also { labelStore(pkg, it) }
        }.getOrDefault(fallback)
    }

    private fun hasResolvableDeepLink(pm: PackageManager, pkg: String): Boolean {
        val uris = DEEP_LINKS[pkg].orEmpty()
        return uris.any { raw ->
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(raw)).setPackage(pkg)
            runCatching { pm.resolveActivity(intent, 0) != null }.getOrDefault(false)
        }
    }

    private fun findScanShortcut(pkg: String): ShortcutInfo? {
        val query = LauncherApps.ShortcutQuery()
            .setPackage(pkg)
            .setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
            )
        val shortcuts = runCatching {
            launcherApps.getShortcuts(query, Process.myUserHandle())
        }.getOrNull().orEmpty()

        var best: ShortcutInfo? = null
        var bestScore = 0
        for (s in shortcuts) {
            if (!s.isEnabled) continue
            val text = "${s.id} ${s.shortLabel ?: ""} ${s.longLabel ?: ""}".lowercase()
            val score = when {
                "scan" in text && "qr" in text -> 100
                "scan" in text && "pay" in text -> 90
                "scan" in text -> 80
                "qr" in text && ("pay" in text || "upi" in text) -> 75
                else -> 0
            }
            if (score > bestScore) {
                bestScore = score
                best = s
            }
        }
        return best
    }

    private fun findExportedScannerActivity(pm: PackageManager, pkg: String): String? {
        val info = runCatching { pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES) }.getOrNull() ?: return null
        val activities = info.activities ?: return null
        return activities.firstOrNull { act ->
            if (!act.exported || !act.enabled || act.permission != null) return@firstOrNull false
            val n = act.name.lowercase()
            ("scanqr" in n || "qrscan" in n || "upiscan" in n || "scanneractivity" in n) &&
                "identity" !in n && "ndef" !in n
        }?.name
    }

    private companion object {
        val SUPPORTED_CATALOG = listOf(
            "com.google.android.apps.nbu.paisa.user" to "Google Pay",
            "com.phonepe.app" to "PhonePe",
            "net.one97.paytm" to "Paytm",
            "in.org.npci.upiapp" to "BHIM",
            "com.dreamplug.androidapp" to "CRED",
            "money.super.payments" to "super.money",
            "com.naviapp" to "Navi",
            "in.amazon.mShop.android.shopping" to "Amazon Pay",
            "com.mobikwik_new" to "MobiKwik",
            "com.fampay.in" to "FamPay",
            "money.jupiter" to "Jupiter",
            "com.whatsapp" to "WhatsApp"
        )

        val DEEP_LINKS: Map<String, List<String>> = mapOf(
            "com.google.android.apps.nbu.paisa.user" to listOf("tez://upi/scan", "gpay://upi/scan"),
            "com.phonepe.app" to listOf("phonepe://scan", "phonepe://native?id=scan"),
            "net.one97.paytm" to listOf("paytmmp://scan_pay", "paytmmp://cash_wallet?featuretype=scanner"),
            "in.org.npci.upiapp" to listOf("bhim://upi/scan"),
            "com.dreamplug.androidapp" to listOf("cred://scan", "cred://upi/scan"),
            "money.super.payments" to listOf("supermoney://scan"),
            "com.naviapp" to listOf("navi://upi/scan"),
            "in.amazon.mShop.android.shopping" to listOf("amazonpay://scan"),
            "com.mobikwik_new" to listOf("mobikwik://scan"),
            "com.whatsapp" to listOf("whatsapp://pay")
        )
    }
}
