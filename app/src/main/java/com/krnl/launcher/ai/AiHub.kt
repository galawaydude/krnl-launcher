package com.krnl.launcher.ai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.krnl.launcher.MainActivity
import com.krnl.launcher.R
import com.krnl.launcher.util.StateHolder
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.concurrent.Executors

data class AgentInfo(
    val id: String,
    val name: String,
    val installed: Boolean = false,
    val version: String = "",
    val signedIn: Boolean = false,
    val installing: Boolean = false,
    val progress: String = "",
    val error: String = ""
) {
    val ready: Boolean get() = installed && signedIn
}

data class ChatLine(val role: Char, val text: String)

data class AiState(
    val termux: Boolean = false,
    val permitted: Boolean = false,
    val linked: Boolean = false,
    val needsPaste: Boolean = false,
    val preparing: Boolean = false,
    val prepared: Boolean = false,
    val control: Boolean = false,
    val checking: Boolean = false,
    val agents: List<AgentInfo> = AiHub.AGENTS.map { AgentInfo(it.first, it.second) },
    val chats: Map<String, List<ChatLine>> = emptyMap(),
    val running: Set<String> = emptySet(),
    val note: String = ""
) {
    fun agent(id: String): AgentInfo? = agents.firstOrNull { it.id == id }
    val anyReady: Boolean get() = agents.any { it.ready }
}

class AiHub private constructor(private val app: Context) {

    private val prefs: SharedPreferences = app.getSharedPreferences("lumo_ai", Context.MODE_PRIVATE)
    val state = StateHolder(AiState(chats = loadChats()))
    private val control = Executors.newSingleThreadExecutor { r -> Thread(r, "lumo-control").apply { isDaemon = true } }
    private val openDelta = HashSet<String>()
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var runSeq = 0
    private val runIds = HashMap<String, Int>()

    @Volatile var accentColor: Int = 0xFF1BA1E2.toInt()
    @Volatile var chatVisible: String? = null

    val askBeforeRisky: Boolean get() = prefs.getBoolean(K_ASK, true)

    val token: String by lazy {
        prefs.getString(K_TOKEN, null) ?: run {
            val b = ByteArray(24)
            SecureRandom().nextBytes(b)
            val t = b.joinToString("") { "%02x".format(it) }
            prefs.edit().putString(K_TOKEN, t).apply()
            t
        }
    }

    var lastAgent: String
        get() = prefs.getString(K_LAST, null)?.takeIf { id -> AGENTS.any { it.first == id } } ?: AGENTS.first().first
        set(v) { prefs.edit().putString(K_LAST, v).apply() }

    fun setAskBeforeRisky(on: Boolean) {
        prefs.edit().putBoolean(K_ASK, on).apply()
        state.update { it.copy(note = it.note) }
    }

    fun onControlChanged() {
        state.update { it.copy(control = PhoneControlService.active) }
    }

    fun refresh(force: Boolean = false) {
        val termux = Termux.installed(app)
        val permitted = termux && Termux.permitted(app)
        state.update { it.copy(termux = termux, permitted = permitted, control = PhoneControlService.active) }
        if (!termux || !permitted) {
            state.update { it.copy(linked = false, prepared = false) }
            return
        }
        if (state.value.checking || state.value.preparing) return
        state.update { it.copy(checking = true) }
        Termux.run(app, Termux.BASH, listOf("-c", "echo LUMO_OK"), timeoutMs = 8_000L) { r ->
            if (r.stdout.contains("LUMO_OK")) {
                state.update { it.copy(linked = true, needsPaste = false, checking = false) }
                if (force || !scriptsCurrent()) prepare() else status()
            } else {
                state.update { it.copy(linked = false, needsPaste = true, checking = false, note = r.error ?: r.stderr.take(200)) }
            }
        }
    }

    private fun scriptsCurrent(): Boolean = prefs.getInt(K_PUSHED, 0) == setupScript().hashCode()

    private fun prepare() {
        val script = setupScript()
        state.update { it.copy(preparing = true, note = "") }
        Termux.run(app, Termux.BASH, listOf("-s"), stdin = script, label = "lumo setup", timeoutMs = 300_000L) { r ->
            if (r.stdout.contains("LUMO_READY")) {
                prefs.edit().putInt(K_PUSHED, script.hashCode()).apply()
                state.update { it.copy(preparing = false, prepared = true) }
                status()
            } else {
                val why = (r.error ?: (r.stderr + "\n" + r.stdout).lines().filter { it.isNotBlank() }.takeLast(2).joinToString(" ")).take(220)
                state.update { it.copy(preparing = false, prepared = false, note = "setup failed: $why") }
            }
        }
    }

    fun status() {
        state.update { it.copy(checking = true) }
        Termux.script(app, "lumo-status", timeoutMs = 60_000L) { r ->
            val kv = HashMap<String, String>()
            for (line in r.stdout.lines()) {
                val i = line.indexOf('=')
                if (i > 0) kv[line.substring(0, i).trim()] = line.substring(i + 1).trim()
            }
            if (r.error != null && kv.isEmpty()) {
                state.update { it.copy(checking = false, prepared = false, note = r.error) }
                prefs.edit().putInt(K_PUSHED, 0).apply()
                return@script
            }
            state.update { s ->
                s.copy(
                    checking = false,
                    prepared = kv["control_ready"] == "1",
                    agents = s.agents.map { a ->
                        a.copy(
                            installed = kv["${a.id}_installed"] == "1",
                            version = kv["${a.id}_version"].orEmpty(),
                            signedIn = kv["${a.id}_auth"] == "1"
                        )
                    }
                )
            }
        }
    }

    fun install(agent: String) {
        updateAgent(agent) { it.copy(installing = true, progress = "starting", error = "") }
        Termux.script(app, "lumo-install", listOf(agent), timeoutMs = 0L) { r ->
            if (r.error != null) updateAgent(agent) { it.copy(installing = false, error = r.error) }
        }
    }

    fun login(agent: String) {
        Termux.script(app, "lumo-login", listOf(agent), background = false)
        Termux.openApp(app)
    }

    fun copyPasteLine() {
        val cm = app.getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("termux", PASTE_LINE))
    }

    fun openTermux() = Termux.openApp(app)

    fun openTermuxPage() {
        runCatching {
            app.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Termux.APK_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            runCatching {
                app.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Termux.FDROID_PAGE)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    fun openAccessibilitySettings() {
        runCatching {
            app.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openTermuxBattery() {
        runCatching {
            app.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${Termux.PKG}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun send(agent: String, text: String) {
        val msg = text.trim()
        if (msg.isEmpty() || agent in state.value.running) return
        lastAgent = agent
        appendLine(agent, ChatLine('u', msg))
        openDelta.remove(agent)
        state.update { it.copy(running = it.running + agent) }
        saveChats()
        val fresh = state.value.chats[agent].orEmpty().count { it.role == 'u' } <= 1
        val session = if (fresh) "" else prefs.getString(K_SESSION + agent, null).orEmpty()
        val run = ++runSeq
        runIds[agent] = run
        val started = Termux.script(app, "lumo-run", listOf(agent, agent, session), stdin = msg) { r ->
            mainHandler.postDelayed({
                if (agent in state.value.running && runIds[agent] == run) {
                    val why = r.error ?: r.stderr.lines().filter { it.isNotBlank() }.takeLast(2).joinToString(" ").ifBlank { "the agent stopped without answering" }
                    finish(agent, "error: $why")
                }
            }, 4_000L)
        }
        if (!started) finish(agent, "error: could not reach Termux")
    }

    fun stop(agent: String) {
        Termux.script(app, "lumo-stop", listOf(agent))
    }

    fun newChat(agent: String) {
        if (agent in state.value.running) return
        prefs.edit().remove(K_SESSION + agent).apply()
        state.update { it.copy(chats = it.chats - agent) }
        saveChats()
    }

    internal fun onEvent(chat: String, kind: String, body: String) {
        if (chat.startsWith("install-")) {
            val agent = chat.removePrefix("install-")
            when (kind) {
                "progress" -> updateAgent(agent) { it.copy(installing = true, progress = body) }
                "done" -> {
                    updateAgent(agent) { it.copy(installing = false, progress = "", error = if (body == "ok") "" else body.removePrefix("error: ")) }
                    status()
                }
            }
            return
        }
        if (AGENTS.none { it.first == chat }) return
        when (kind) {
            "session" -> if (body.isNotBlank()) prefs.edit().putString(K_SESSION + chat, body).apply()
            "text" -> {
                openDelta.remove(chat)
                if (body.isNotBlank()) appendLine(chat, ChatLine('a', body.trim()))
            }
            "delta" -> {
                if (chat in openDelta) {
                    state.update { s ->
                        val list = s.chats[chat].orEmpty()
                        val last = list.lastOrNull()
                        if (last != null && last.role == 'a') s.copy(chats = s.chats + (chat to (list.dropLast(1) + last.copy(text = last.text + body))))
                        else s.copy(chats = s.chats + (chat to (list + ChatLine('a', body))))
                    }
                } else if (body.isNotBlank()) {
                    openDelta.add(chat)
                    appendLine(chat, ChatLine('a', body.trimStart()))
                }
            }
            "tool" -> {
                openDelta.remove(chat)
                if (body.isNotBlank()) appendLine(chat, ChatLine('t', body.trim().take(140)))
            }
            "done" -> finish(chat, body)
        }
    }

    private fun finish(agent: String, result: String) {
        openDelta.remove(agent)
        when {
            result == "ok" -> Unit
            result == "stopped" -> appendLine(agent, ChatLine('e', "stopped"))
            else -> appendLine(agent, ChatLine('e', result.removePrefix("error: ").ifBlank { "something went wrong" }))
        }
        state.update { it.copy(running = it.running - agent) }
        PhoneControlService.instance?.endRun()
        saveChats()
        if (chatVisible != agent) notifyDone(agent)
    }

    internal fun onCommand(id: String, cmd: String, args: List<String>, who: String) {
        control.execute {
            val service = PhoneControlService.instance
            if (cmd == "shot") {
                if (service != null) onAction(displayName(who), "taking a screenshot")
                val b64 = service?.screenshotBase64()
                if (b64 != null) {
                    Termux.script(app, "lumo-put", listOf(id, "shot"), stdin = b64)
                } else {
                    reply(id, false, if (service == null) OFF else "could not take a screenshot")
                }
                return@execute
            }
            if (service == null) {
                reply(id, false, OFF)
                return@execute
            }
            val (ok, text) = service.handle(cmd, args, displayName(who))
            reply(id, ok, text)
        }
    }

    private fun displayName(raw: String): String = AGENTS.firstOrNull { it.first.equals(raw, ignoreCase = true) }?.second ?: raw

    internal fun onAction(who: String, label: String) {
        val chat = AGENTS.firstOrNull { it.second == who || it.first == who }?.first ?: return
        mainHandler.post {
            if (chat !in state.value.running) return@post
            openDelta.remove(chat)
            val last = state.value.chats[chat]?.lastOrNull()
            if (last?.role == 't' && last.text == label) return@post
            appendLine(chat, ChatLine('t', label))
        }
    }

    private fun reply(id: String, ok: Boolean, text: String) {
        Termux.script(app, "lumo-put", listOf(id), stdin = (if (ok) "ok\n" else "err\n") + text + "\n")
    }

    private fun appendLine(agent: String, line: ChatLine) {
        state.update { s ->
            val list = s.chats[agent].orEmpty() + line
            s.copy(chats = s.chats + (agent to if (list.size > MAX_LINES) list.takeLast(MAX_LINES) else list))
        }
    }

    private fun updateAgent(id: String, f: (AgentInfo) -> AgentInfo) {
        state.update { s -> s.copy(agents = s.agents.map { if (it.id == id) f(it) else it }) }
    }

    private fun loadChats(): Map<String, List<ChatLine>> = runCatching {
        val o = JSONObject(prefs.getString(K_CHATS, null) ?: return emptyMap())
        val out = HashMap<String, List<ChatLine>>()
        for (k in o.keys()) {
            val arr = o.getJSONArray(k)
            val list = ArrayList<ChatLine>(arr.length())
            for (i in 0 until arr.length()) {
                val s = arr.getString(i)
                if (s.length >= 2) list.add(ChatLine(s[0], s.substring(2)))
            }
            out[k] = list
        }
        out
    }.getOrDefault(emptyMap())

    private fun saveChats() {
        val o = JSONObject()
        for ((k, v) in state.value.chats) {
            val arr = JSONArray()
            for (l in v) arr.put("${l.role}:${l.text}")
            o.put(k, arr)
        }
        prefs.edit().putString(K_CHATS, o.toString()).apply()
    }

    private fun notifyDone(agent: String) {
        val nm = app.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Assistant", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val lines = state.value.chats[agent].orEmpty()
        val last = lines.lastOrNull { it.role == 'a' || it.role == 'e' }?.text ?: "done"
        val open = Intent(app, MainActivity::class.java).setAction(ACTION_CHAT).putExtra(EXTRA_AGENT, agent)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = PendingIntent.getActivity(app, agent.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(app, CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(app))
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(AGENTS.firstOrNull { it.first == agent }?.second ?: agent)
            .setContentText(last.take(200))
            .setStyle(Notification.BigTextStyle().bigText(last.take(1200)))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIFY_BASE + AGENTS.indexOfFirst { it.first == agent }, n) }
    }

    private fun setupScript(): String {
        val sb = StringBuilder(32_000)
        sb.append("set -e\numask 077\n")
        sb.append("L=\"\$HOME/.lumo\"\nmkdir -p \"\$L/bin\" \"\$L/inbox\" \"\$L/run\" \"\$L/shots\" \"\$HOME/lumo\"\n")
        fun file(dest: String, asset: String) {
            val body = app.assets.open("termux/$asset").bufferedReader().use { it.readText() }
            sb.append("cat > \"").append(dest).append("\" <<'__LUMO_EOF__'\n").append(body)
            if (!body.endsWith("\n")) sb.append('\n')
            sb.append("__LUMO_EOF__\n")
        }
        for (b in BIN_FILES) file("\$L/bin/$b", b)
        file("\$L/env", "env")
        file("\$L/HELP", "HELP")
        file("\$L/claude.jq", "claude.jq")
        file("\$L/agy.jq", "agy.jq")
        file("\$HOME/lumo/PHONE.md", "PHONE.md")
        sb.append("chmod 700 \"\$L\"/bin/*\n")
        sb.append("printf '%s' '").append(token).append("' > \"\$L/token\"\n")
        sb.append("ln -sf PHONE.md \"\$HOME/lumo/AGENTS.md\"\nln -sf PHONE.md \"\$HOME/lumo/GEMINI.md\"\n")
        sb.append("touch \"\$HOME/.bashrc\"\ngrep -q '.lumo/env' \"\$HOME/.bashrc\" || echo '. \"\$HOME/.lumo/env\"' >> \"\$HOME/.bashrc\"\n")
        sb.append("export DEBIAN_FRONTEND=noninteractive\n")
        sb.append("if ! command -v jq >/dev/null || ! command -v setsid >/dev/null; then\n")
        sb.append("  apt-get update -y >/dev/null 2>&1 || true\n")
        sb.append("  apt-get install -y -o Dpkg::Options::=--force-confold jq util-linux >/dev/null\n")
        sb.append("fi\n")
        sb.append("date +%s > \"\$L/version\"\necho LUMO_READY\n")
        return sb.toString()
    }

    companion object {
        val AGENTS = listOf("claude" to "claude", "antigravity" to "antigravity")
        const val PASTE_LINE = "mkdir -p ~/.termux && echo allow-external-apps=true >> ~/.termux/termux.properties && termux-reload-settings"
        const val ACTION_CHAT = "com.krnl.launcher.AI_CHAT"
        const val ACTION_SETUP = "com.krnl.launcher.AI_SETUP"
        const val EXTRA_AGENT = "agent"
        private const val OFF = "phone control is off. Tell the user to turn on Lumo phone control (Lumo settings, ai mode)."
        private val BIN_FILES = listOf("lumo", "lumo-put", "lumo-run", "lumo-stop", "lumo-install", "lumo-status", "lumo-login")
        private const val K_TOKEN = "token"
        private const val K_PUSHED = "pushed"
        private const val K_SESSION = "session_"
        private const val K_CHATS = "chats"
        private const val K_LAST = "last_agent"
        private const val K_ASK = "ask_risky"
        private const val CHANNEL = "assistant"
        private const val NOTIFY_BASE = 7300
        private const val MAX_LINES = 80

        @Volatile private var inst: AiHub? = null

        fun get(context: Context): AiHub = inst ?: synchronized(this) {
            inst ?: AiHub(context.applicationContext).also { inst = it }
        }

        fun peek(): AiHub? = inst
    }
}
