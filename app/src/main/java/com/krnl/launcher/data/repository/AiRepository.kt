package com.krnl.launcher.data.repository

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Immutable
import com.krnl.launcher.data.model.AppEntry

@Immutable
data class AiProviderOption(
    val packageName: String,
    val name: String,
    val installed: Boolean,
    val supportsAssist: Boolean
)

enum class AiDispatchResult { SENT, COPIED_AND_OPENED, OPENED_ASSIST, FAILED }

class AiRepository(private val context: Context) {

    fun catalog(installed: List<AppEntry>): List<AiProviderOption> {
        val pm = context.packageManager
        val installedPkgs = installed.filterNot { it.isWorkProfile }.mapTo(HashSet()) { it.packageName }
        val assistPkgs = runCatching {
            pm.queryIntentActivities(Intent(Intent.ACTION_ASSIST), 0)
                .mapNotNullTo(HashSet()) { it.activityInfo?.packageName }
        }.getOrDefault(emptySet())

        return CATALOG.map { (pkg, name) ->
            AiProviderOption(
                packageName = pkg,
                name = name,
                installed = pkg in installedPkgs,
                supportsAssist = pkg in assistPkgs
            )
        }.sortedByDescending { it.installed }
    }

    fun resolveActiveProvider(preferredPkg: String, installed: List<AppEntry>): AiProviderOption? {
        val all = catalog(installed).filter { it.installed }
        if (all.isEmpty()) return null
        if (preferredPkg.isNotBlank()) {
            all.firstOrNull { it.packageName == preferredPkg }?.let { return it }
        }
        return all.first()
    }

    fun sendPrompt(packageName: String, prompt: String): AiDispatchResult {
        if (packageName.isBlank() || prompt.isBlank()) return AiDispatchResult.FAILED
        val pm = context.packageManager

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, prompt)
            setPackage(packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (pm.resolveActivity(sendIntent, 0) != null) {
            if (runCatching { context.startActivity(sendIntent); true }.getOrDefault(false)) {
                return AiDispatchResult.SENT
            }
        }

        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("KRNL Prompt", prompt))

        val launch = pm.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return AiDispatchResult.FAILED
        return if (runCatching { context.startActivity(launch); true }.getOrDefault(false)) {
            AiDispatchResult.COPIED_AND_OPENED
        } else {
            AiDispatchResult.FAILED
        }
    }

    fun launchAssist(packageName: String): AiDispatchResult {
        if (packageName.isBlank()) return AiDispatchResult.FAILED
        val pm = context.packageManager

        val assistIntent = Intent(Intent.ACTION_ASSIST).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            setPackage(packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (pm.resolveActivity(assistIntent, 0) != null) {
            if (runCatching { context.startActivity(assistIntent); true }.getOrDefault(false)) {
                return AiDispatchResult.OPENED_ASSIST
            }
        }

        val launch = pm.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return AiDispatchResult.FAILED
        return if (runCatching { context.startActivity(launch); true }.getOrDefault(false)) {
            AiDispatchResult.OPENED_ASSIST
        } else {
            AiDispatchResult.FAILED
        }
    }

    private companion object {
        val CATALOG = listOf(
            "com.anthropic.claude" to "Claude",
            "com.openai.chatgpt" to "ChatGPT",
            "com.google.android.apps.bard" to "Gemini",
            "com.deepseek.chat" to "DeepSeek",
            "ai.perplexity.app.android" to "Perplexity",
            "ai.x.grok" to "Grok"
        )
    }
}
