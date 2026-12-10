package com.krnl.launcher.ui.lumia

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.krnl.launcher.ai.AgentInfo
import com.krnl.launcher.ai.AiHub
import com.krnl.launcher.ai.AiState
import com.krnl.launcher.ai.ChatLine

private fun FrameLayout.side() = (resources.displayMetrics.widthPixels * 0.05f).toInt()

private fun header(context: Context, fonts: MetroFonts, metro: Metro, col: LinearLayout, small: String, big: String, side: Int) {
    col.addView(TextView(context).apply {
        text = small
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

class AiSetupView(
    context: Context,
    private val fonts: MetroFonts,
    private var metro: Metro,
    private val hub: AiHub,
    private var topInsetPx: Int,
    private var bottomInsetPx: Int,
    private val onRequestPermission: () -> Unit,
    private val onOpenChat: (String) -> Unit,
    private val onToast: (String) -> Unit
) : FrameLayout(context) {

    private var st: AiState = hub.state.value
    private val scroll = ScrollView(context).apply {
        isVerticalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
    }

    init {
        setBackgroundColor(metro.bg)
        isClickable = true
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        render()
    }

    fun setInsets(top: Int, bottom: Int) {
        if (top == topInsetPx && bottom == bottomInsetPx) return
        topInsetPx = top
        bottomInsetPx = bottom
        render()
    }

    fun update(next: AiState, nextMetro: Metro) {
        if (next == st && nextMetro == metro) return
        st = next
        metro = nextMetro
        setBackgroundColor(metro.bg)
        val y = scroll.scrollY
        render()
        scroll.post { scroll.scrollTo(0, y) }
    }

    private fun render() {
        scroll.removeAllViews()
        val side = side()
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(side, topInsetPx + (side * 0.8f).toInt(), side, bottomInsetPx + side * 2)
        }
        header(context, fonts, metro, col, "LUMO", "ai mode", side)

        col.addView(TextView(context).apply {
            text = "Run Claude Code and Antigravity on this phone with your own accounts. They live in Termux, can search the web, and can use your phone for you when you ask."
            typeface = fonts.regular
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(metro.subtle)
            setPadding(0, 0, 0, side)
        })

        section(col, "SET UP")
        val termuxDone = st.termux
        step(col, 1, "termux", when {
            termuxDone -> "installed" to State.DONE
            else -> "tap to download it, tap install (allow your browser if asked), then open termux once" to State.TODO
        }) { hub.openTermuxPage() }

        step(col, 2, "let lumo use termux", when {
            !termuxDone -> "after termux" to State.WAIT
            st.permitted -> "allowed" to State.DONE
            else -> "tap, then allow" to State.TODO
        }) { if (termuxDone && !st.permitted) onRequestPermission() }

        val linkSub = when {
            !st.permitted -> "after the step above" to State.WAIT
            st.checking && !st.linked -> "checking…" to State.BUSY
            st.needsPaste -> "tap to copy one line, paste it in termux, press enter, come back" to State.TODO
            st.preparing -> "setting up termux, this takes a minute…" to State.BUSY
            st.linked && st.prepared -> "connected" to State.DONE
            st.linked -> "tap to finish setting up" to State.TODO
            else -> "tap to connect" to State.TODO
        }
        step(col, 3, "connect", linkSub) {
            when {
                !st.permitted -> Unit
                st.needsPaste -> {
                    hub.copyPasteLine()
                    onToast("copied, paste it in termux")
                    hub.openTermux()
                }
                else -> hub.refresh(force = st.linked && !st.prepared)
            }
        }

        step(col, 4, "phone control", if (st.control) "on, agents can read the screen and tap for you" to State.DONE
        else "tap, find Lumo phone control, turn it on" to State.TODO) { hub.openAccessibilitySettings() }

        step(col, 5, "keep agents running", "tap, then set termux battery to unrestricted" to State.OPTIONAL) { hub.openTermuxBattery() }

        section(col, "AGENTS")
        for (a in st.agents) agentRow(col, a)

        section(col, "SAFETY")
        val ask = hub.askBeforeRisky
        row(col, "ask before sending", if (ask) "on, lumo checks with you before an agent sends, pays, deletes or calls" else "off, agents act without asking", if (ask) metro.accent else metro.subtle) {
            hub.setAskBeforeRisky(!ask)
            render()
        }

        if (st.note.isNotBlank()) {
            col.addView(TextView(context).apply {
                text = st.note
                typeface = fonts.regular
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTextColor(metro.subtle)
                setPadding(0, side, 0, 0)
            })
        }

        if (st.anyReady) {
            val first = st.agents.first { it.ready }.id
            col.addView(TextView(context).apply {
                text = "open chat"
                typeface = fonts.semibold
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    setColor(metro.accent)
                    if (metro.rounded) cornerRadius = fonts.dp(CORNER_DP * 0.75f)
                }
                setPadding(0, fonts.dpi(14f), 0, fonts.dpi(14f))
                isClickable = true
                attachTilt()
                setOnClickListener { onOpenChat(if (st.agent(hub.lastAgent)?.ready == true) hub.lastAgent else first) }
            }, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = side })
        }
        scroll.addView(col, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    private enum class State { DONE, TODO, BUSY, WAIT, OPTIONAL }

    private fun section(col: LinearLayout, label: String) {
        col.addView(TextView(context).apply {
            text = label
            typeface = fonts.semibold
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(metro.subtle)
            setPadding(0, fonts.dpi(18f), 0, fonts.dpi(2f))
        })
    }

    private fun step(col: LinearLayout, n: Int, title: String, sub: Pair<String, State>, onTap: () -> Unit) {
        val (text, state) = sub
        val subColor = when (state) {
            State.DONE -> metro.subtle
            State.TODO, State.BUSY -> metro.accent
            State.WAIT, State.OPTIONAL -> metro.subtle
        }
        val mark = when (state) {
            State.DONE -> "✓  "
            else -> "$n  "
        }
        row(col, mark + title, text, subColor, dim = state == State.WAIT, onTap = onTap)
    }

    private fun agentRow(col: LinearLayout, a: AgentInfo) {
        val canAct = st.linked && st.prepared
        val (sub, color) = when {
            !canAct -> "finish set up first" to metro.subtle
            a.installing -> (a.progress.ifBlank { "installing…" }) to metro.accent
            !a.installed && a.error.isNotBlank() -> "install failed: ${a.error.take(120)} · tap to retry" to metro.accent
            !a.installed -> (if (a.id == "claude") "not installed, about 250 MB · tap to install" else "not installed, about 120 MB · tap to install") to metro.accent
            !a.signedIn -> "installed ${a.version} · tap to sign in" to metro.accent
            else -> "ready ${a.version} · tap to chat, hold to sign in again" to metro.subtle
        }
        val box = row(col, a.name, sub, color, dim = !canAct) {
            if (!canAct || a.installing) return@row
            when {
                !a.installed -> hub.install(a.id)
                !a.signedIn -> hub.login(a.id)
                else -> onOpenChat(a.id)
            }
        }
        box.setOnLongClickListener {
            if (canAct && a.installed) hub.login(a.id)
            true
        }
    }

    private fun row(col: LinearLayout, title: String, sub: String, subColor: Int, dim: Boolean = false, onTap: () -> Unit): LinearLayout {
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, fonts.dpi(10f), 0, fonts.dpi(10f))
            isClickable = true
            isLongClickable = true
            attachTilt()
            setOnClickListener { onTap() }
        }
        box.addView(TextView(context).apply {
            text = title
            typeface = fonts.semilight
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            setTextColor(if (dim) metro.disabled else metro.fg)
            includeFontPadding = false
        })
        box.addView(TextView(context).apply {
            text = sub
            typeface = fonts.regular
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(if (dim) metro.disabled else subColor)
            includeFontPadding = false
            setPadding(0, fonts.dpi(2f), 0, 0)
        })
        col.addView(box, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        return box
    }
}

class ChatView(
    context: Context,
    private val fonts: MetroFonts,
    private var metro: Metro,
    private val hub: AiHub,
    private var agent: String,
    private var topInsetPx: Int,
    private var bottomInsetPx: Int,
    private val onSetup: () -> Unit,
    private val onAgent: (String) -> Unit
) : FrameLayout(context) {

    private var st: AiState = hub.state.value
    private var imeBottomPx = 0
    private val rendered = ArrayList<ChatLine>()
    private val lineViews = ArrayList<TextView>()

    private val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val pivots = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
    private val scroll = ScrollView(context).apply {
        isVerticalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
        isFillViewport = true
    }
    private val messages = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val status = TextView(context)
    private val emptyBox = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val bar = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val field = EditText(context)
    private val sendBtn = RoundGlyphView(context, Glyph.SEND, Color.WHITE, Color.BLACK)
    private val stopBtn = TextView(context)
    private val newBtn = TextView(context)

    init {
        isClickable = true
        build()
        applyTheme()
        sync(force = true)
    }

    val currentAgent: String get() = agent

    fun update(next: AiState, nextMetro: Metro) {
        val themeChanged = nextMetro != metro
        st = next
        metro = nextMetro
        if (themeChanged) {
            applyTheme()
            sync(force = true)
        } else {
            sync(force = false)
        }
    }

    fun setInsets(top: Int, bottom: Int) {
        if (top == topInsetPx && bottom == bottomInsetPx) return
        topInsetPx = top
        bottomInsetPx = bottom
        val side = side()
        column.setPadding(side, topInsetPx + (side * 0.8f).toInt(), side, column.paddingBottom)
        layoutPads()
    }

    fun setImeBottom(px: Int) {
        if (imeBottomPx == px) return
        imeBottomPx = px
        layoutPads()
        scrollToEnd()
    }

    fun hideKeyboard() {
        (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.hideSoftInputFromWindow(windowToken, 0)
    }

    private fun build() {
        val side = side()
        column.setPadding(side, topInsetPx + (side * 0.8f).toInt(), side, 0)
        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(TextView(context).apply {
            text = "LUMO"
            typeface = fonts.semibold
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            tag = "fg"
        }, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        newBtn.apply {
            text = "new chat"
            typeface = fonts.semibold
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(fonts.dpi(10f), fonts.dpi(6f), 0, fonts.dpi(6f))
            isClickable = true
            setOnClickListener {
                hub.newChat(agent)
            }
        }
        top.addView(newBtn)
        column.addView(top)
        column.addView(pivots, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        messages.setPadding(0, side / 2, 0, side)
        status.apply {
            typeface = fonts.regular
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(0, fonts.dpi(6f), 0, fonts.dpi(6f))
        }
        val inner = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        inner.addView(emptyBox)
        inner.addView(messages)
        inner.addView(status)
        scroll.addView(inner, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        column.addView(scroll, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        addView(column, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        field.apply {
            background = null
            typeface = fonts.semilight
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            hint = "ask anything"
            inputType = EditorInfo.TYPE_CLASS_TEXT or EditorInfo.TYPE_TEXT_FLAG_CAP_SENTENCES or EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE
            imeOptions = EditorInfo.IME_ACTION_SEND
            setHorizontallyScrolling(false)
            maxLines = 5
            setPadding(side, fonts.dpi(12f), fonts.dpi(8f), fonts.dpi(12f))
            typeface = fonts.semilight
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_SEND) {
                    submit()
                    true
                } else {
                    false
                }
            }
        }
        sendBtn.apply {
            isClickable = true
            attachTilt()
            setOnClickListener { submit() }
        }
        stopBtn.apply {
            text = "stop"
            typeface = fonts.semibold
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            gravity = Gravity.CENTER
            setPadding(fonts.dpi(16f), fonts.dpi(10f), fonts.dpi(16f), fonts.dpi(10f))
            isClickable = true
            setOnClickListener { hub.stop(agent) }
        }
        bar.addView(field, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        bar.addView(stopBtn, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = fonts.dpi(8f) })
        val sz = fonts.dpi(44f)
        bar.addView(sendBtn, LinearLayout.LayoutParams(sz, sz).apply { marginEnd = side })
        addView(bar, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        layoutPads()
    }

    private fun layoutPads() {
        val bottom = maxOf(bottomInsetPx, imeBottomPx)
        bar.setPadding(0, fonts.dpi(6f), 0, fonts.dpi(6f) + bottom)
        bar.post {
            column.setPadding(column.paddingLeft, column.paddingTop, column.paddingRight, bar.height)
        }
    }

    private fun applyTheme() {
        setBackgroundColor(metro.bg)
        for (i in 0 until column.childCount) {
            val v = column.getChildAt(i)
            if (v is LinearLayout) for (j in 0 until v.childCount) (v.getChildAt(j) as? TextView)?.takeIf { it.tag == "fg" }?.setTextColor(metro.fg)
        }
        newBtn.setTextColor(metro.accent)
        bar.setBackgroundColor(metro.chrome)
        field.setTextColor(metro.fg)
        field.setHintTextColor(metro.subtle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            field.textCursorDrawable = GradientDrawable().apply {
                setColor(metro.accent)
                setSize(fonts.dpi(2f), fonts.dpi(24f))
            }
        }
        sendBtn.fg = Color.WHITE
        sendBtn.bg = metro.chrome
        sendBtn.invalidate()
        stopBtn.setTextColor(metro.fg)
        stopBtn.background = GradientDrawable().apply { setStroke(fonts.dpi(2f), metro.fg) }
        status.setTextColor(metro.subtle)
        rendered.clear()
        lineViews.clear()
        messages.removeAllViews()
    }

    private fun renderPivots() {
        pivots.removeAllViews()
        for ((id, name) in AiHub.AGENTS) {
            pivots.addView(TextView(context).apply {
                text = name
                typeface = fonts.light
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (id == agent) 44f else 30f)
                letterSpacing = -1f / 56f
                setTextColor(if (id == agent) metro.fg else metro.subtle)
                includeFontPadding = false
                setPadding(0, fonts.dpi(4f), fonts.dpi(18f), fonts.dpi(8f))
                gravity = Gravity.BOTTOM
                isClickable = true
                setOnClickListener {
                    if (agent != id) {
                        agent = id
                        onAgent(id)
                        rendered.clear()
                        lineViews.clear()
                        messages.removeAllViews()
                        sync(force = true)
                    }
                }
            }, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { gravity = Gravity.BOTTOM })
        }
    }

    private var lastPivotAgent = ""
    private var lastReady: Boolean? = null

    private fun sync(force: Boolean) {
        if (force || lastPivotAgent != agent) {
            lastPivotAgent = agent
            renderPivots()
        }
        val info = st.agent(agent)
        val ready = info?.ready == true
        val running = agent in st.running
        if (force || lastReady != ready) {
            lastReady = ready
            renderEmpty(info)
        }
        val lines = st.chats[agent].orEmpty()
        var changed = false
        if (rendered.size > lines.size) {
            rendered.clear()
            lineViews.clear()
            messages.removeAllViews()
        }
        for (i in lines.indices) {
            if (i < rendered.size) {
                if (rendered[i] != lines[i]) {
                    bindLine(lineViews[i], lines[i])
                    rendered[i] = lines[i]
                    changed = true
                }
            } else {
                val tv = TextView(context)
                bindLine(tv, lines[i])
                messages.addView(tv, lineParams(lines[i]))
                lineViews.add(tv)
                rendered.add(lines[i])
                changed = true
            }
        }
        emptyBox.visibility = if (lines.isEmpty()) View.VISIBLE else View.GONE
        status.visibility = if (running) View.VISIBLE else View.GONE
        status.text = if (running) "${info?.name ?: agent} is working, you can leave this screen" else ""
        stopBtn.visibility = if (running) View.VISIBLE else View.GONE
        sendBtn.visibility = if (running) View.GONE else View.VISIBLE
        field.isEnabled = ready
        newBtn.visibility = if (lines.isNotEmpty() && !running) View.VISIBLE else View.INVISIBLE
        if (changed || force) scrollToEnd()
    }

    private fun renderEmpty(info: AgentInfo?) {
        emptyBox.removeAllViews()
        val ready = info?.ready == true
        emptyBox.addView(TextView(context).apply {
            text = if (ready) "ask ${info?.name} to do something" else "${info?.name ?: agent} isn't set up yet"
            typeface = fonts.semilight
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTextColor(metro.subtle)
            setPadding(0, side(), 0, fonts.dpi(4f))
        })
        emptyBox.addView(TextView(context).apply {
            text = if (ready) "try \"send a hi to myself on whatsapp\" or \"what's the weather in hyderabad\"" else "tap here to set it up"
            typeface = fonts.regular
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(if (ready) metro.subtle else metro.accent)
            if (!ready) {
                isClickable = true
                setOnClickListener { onSetup() }
            }
        })
    }

    private fun lineParams(l: ChatLine): LinearLayout.LayoutParams {
        val lp = LinearLayout.LayoutParams(
            if (l.role == 'u') LayoutParams.WRAP_CONTENT else LayoutParams.MATCH_PARENT,
            LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = when (l.role) {
            'u' -> fonts.dpi(16f)
            't' -> fonts.dpi(2f)
            else -> fonts.dpi(8f)
        }
        if (l.role == 'u') {
            lp.gravity = Gravity.END
            lp.marginStart = fonts.dpi(48f)
        }
        return lp
    }

    private fun bindLine(tv: TextView, l: ChatLine) {
        tv.setTextIsSelectable(l.role == 'a')
        when (l.role) {
            'u' -> {
                tv.text = l.text
                tv.typeface = fonts.semilight
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                tv.setTextColor(Color.WHITE)
                tv.background = GradientDrawable().apply {
                    setColor(metro.accent)
                    if (metro.rounded) cornerRadius = fonts.dp(CORNER_DP * 0.75f)
                }
                tv.setPadding(fonts.dpi(12f), fonts.dpi(8f), fonts.dpi(12f), fonts.dpi(10f))
            }
            'a' -> {
                tv.text = tidy(l.text)
                tv.typeface = fonts.semilight
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
                tv.setTextColor(metro.fg)
                tv.background = null
                tv.setPadding(0, 0, 0, 0)
                tv.setLineSpacing(0f, 1.05f)
            }
            't' -> {
                tv.text = "›  ${l.text}"
                tv.typeface = fonts.regular
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                tv.setTextColor(metro.subtle)
                tv.background = null
                tv.setPadding(0, 0, 0, 0)
                tv.maxLines = 2
            }
            else -> {
                tv.text = l.text
                tv.typeface = fonts.regular
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                tv.setTextColor(metro.accent)
                tv.background = null
                tv.setPadding(0, 0, 0, 0)
            }
        }
    }

    private fun tidy(s: String): String = s
        .replace(Regex("\\*\\*(.+?)\\*\\*"), "$1")
        .replace(Regex("(?m)^#{1,6}\\s*"), "")
        .replace(Regex("(?m)^\\s*[-*]\\s+"), "• ")
        .replace("`", "")
        .trim()

    private fun submit() {
        val text = field.text?.toString().orEmpty().trim()
        if (text.isEmpty() || agent in st.running) return
        if (st.agent(agent)?.ready != true) {
            onSetup()
            return
        }
        field.setText("")
        hub.send(agent, text)
    }

    private fun scrollToEnd() {
        scroll.post { scroll.getChildAt(0)?.let { scroll.scrollTo(0, it.height) } }
    }
}
