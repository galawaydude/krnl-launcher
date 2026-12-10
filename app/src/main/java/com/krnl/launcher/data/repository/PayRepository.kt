package com.krnl.launcher.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.net.Uri
import android.os.Process

data class UpiApp(val packageName: String, val label: String)

enum class PayAction(val label: String, private val words: List<String>) {
    SCAN("scan & pay", listOf("scan")),
    SEND("send money", listOf("send", "pay contact", "pay to", "transfer", "to mobile", "pay phone")),
    BALANCE("check balance", listOf("balance")),
    BILLS("pay bills", listOf("bill", "recharge"));

    fun matches(label: CharSequence?): Boolean {
        val l = label?.toString()?.lowercase() ?: return false
        return words.any { l.contains(it) }
    }
}

class PayRepository(private val context: Context) {

    private val pm: PackageManager = context.packageManager
    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps

    fun upiApps(): List<UpiApp> {
        val probe = Intent(Intent.ACTION_VIEW, Uri.parse("upi://pay?pa=x@upi"))
        val found = runCatching { pm.queryIntentActivities(probe, 0) }.getOrDefault(emptyList())
        val seen = LinkedHashMap<String, UpiApp>()
        for (ri in found) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg in seen) continue
            val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
            seen[pkg] = UpiApp(pkg, label)
        }
        return seen.values.sortedBy { rank(it.packageName) }
    }

    fun resolve(preferred: String): UpiApp? {
        val apps = upiApps()
        return apps.firstOrNull { it.packageName == preferred } ?: apps.firstOrNull()
    }

    fun next(current: String): UpiApp? {
        val apps = upiApps()
        if (apps.isEmpty()) return null
        val idx = apps.indexOfFirst { it.packageName == current }
        return apps[(idx + 1) % apps.size]
    }

    fun available(pkg: String): List<PayAction> {
        val shortcuts = shortcutsFor(pkg)
        return PayAction.entries.filter { a -> shortcuts.any { a.matches(it.shortLabel) || a.matches(it.longLabel) } }
    }

    fun run(pkg: String, action: PayAction): Boolean {
        val sc = shortcutsFor(pkg).firstOrNull { action.matches(it.shortLabel) || action.matches(it.longLabel) }
        if (sc != null) {
            val ok = runCatching {
                launcherApps.startShortcut(sc, null, null)
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        return openApp(pkg)
    }

    fun payTo(pkg: String, vpa: String, amount: String?): Boolean {
        val b = Uri.Builder().scheme("upi").authority("pay").appendQueryParameter("pa", vpa).appendQueryParameter("cu", "INR")
        if (!amount.isNullOrBlank()) b.appendQueryParameter("am", amount)
        val intent = Intent(Intent.ACTION_VIEW, b.build()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (pkg.isNotBlank()) intent.setPackage(pkg)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(Intent.createChooser(intent.setPackage(null), "Pay with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }.getOrDefault(false)
        }
    }

    fun openApp(pkg: String): Boolean {
        val launch = pm.getLaunchIntentForPackage(pkg) ?: return false
        return runCatching {
            context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    private fun shortcutsFor(pkg: String): List<ShortcutInfo> {
        if (pkg.isBlank()) return emptyList()
        if (!runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)) return emptyList()
        val q = LauncherApps.ShortcutQuery()
            .setPackage(pkg)
            .setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
            )
        return runCatching { launcherApps.getShortcuts(q, Process.myUserHandle()) }.getOrNull().orEmpty()
    }

    private fun rank(pkg: String): Int = PREFERRED.indexOf(pkg).let { if (it < 0) PREFERRED.size else it }

    companion object {
        val PREFERRED = listOf(
            "money.super.payments",
            "com.phonepe.app",
            "com.google.android.apps.nbu.paisa.user",
            "net.one97.paytm",
            "in.org.npci.upiapp",
            "in.amazon.mShop.android.shopping",
            "com.whatsapp"
        )
        private val VPA = Regex("""^[a-zA-Z0-9.\-_]{2,256}@[a-zA-Z][a-zA-Z0-9]{1,63}$""")
        private val AMOUNT = Regex("""^(?:₹|rs\.?|inr)?\s*(\d{1,6}(?:\.\d{1,2})?)$""", RegexOption.IGNORE_CASE)

        fun parsePayQuery(query: String): Pair<String, String?>? {
            val parts = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() && !it.equals("pay", true) && !it.equals("to", true) }
            if (parts.isEmpty() || parts.size > 3) return null
            val vpa = parts.firstOrNull { VPA.matches(it) } ?: return null
            val rest = parts.filter { it != vpa }
            if (rest.size > 1) return null
            val amount = rest.firstOrNull()?.let { AMOUNT.find(it)?.groupValues?.get(1) ?: return null }
            return vpa.lowercase() to amount
        }
    }
}
