package com.krnl.launcher.ui.lumia

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.krnl.launcher.domain.Reminder
import com.krnl.launcher.domain.ReminderLogic
import com.krnl.launcher.domain.WhenParser
import java.time.LocalDateTime
import java.time.ZoneId

class RemindersOverlayView(
    context: Context,
    private val fonts: MetroFonts,
    private var metro: Metro,
    private var reminders: List<Reminder>,
    private val topInsetPx: Int,
    private val bottomInsetPx: Int,
    startInEditor: Boolean,
    private val onAdd: (String, Long) -> Unit,
    private val onDone: (String) -> Unit,
    private val onSnooze: (String) -> Unit,
    private val onToast: (String) -> Unit
) : FrameLayout(context) {

    var editing: Boolean = startInEditor
        private set

    private var imeBottomPx = 0
    private var editorRoot: LinearLayout? = null
    private var menuOverlay: FrameLayout? = null
    private var chosenAt: LocalDateTime? = null
    private var chosenChip: Int = -1
    private var draft: String = ""
    private val zone: ZoneId = ZoneId.systemDefault()

    init {
        setBackgroundColor(metro.bg)
        isClickable = true
        render()
    }

    fun update(next: List<Reminder>, nextMetro: Metro) {
        val themeChanged = nextMetro != metro
        reminders = next
        metro = nextMetro
        setBackgroundColor(metro.bg)
        if (!editing || themeChanged) render()
    }

    fun setImeBottom(px: Int) {
        if (imeBottomPx == px) return
        imeBottomPx = px
        val side = side()
        editorRoot?.setPadding(side, topInsetPx + (side * 0.8f).toInt(), side, maxOf(bottomInsetPx, imeBottomPx) + side)
    }

    fun closeEditor(): Boolean {
        if (!editing) return false
        editing = false
        hideKeyboard()
        render()
        return true
    }

    fun dismissMenu(): Boolean {
        val m = menuOverlay ?: return false
        removeView(m)
        menuOverlay = null
        return true
    }

    private fun side() = (resources.displayMetrics.widthPixels * 0.05f).toInt()

    private fun render() {
        removeAllViews()
        editorRoot = null
        menuOverlay = null
        if (editing) renderEditor() else renderList()
    }

    private fun header(col: LinearLayout, small: String, big: String) {
        val side = side()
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

    private fun sectionLabel(col: LinearLayout, label: String) {
        col.addView(TextView(context).apply {
            text = label
            typeface = fonts.semibold
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(metro.subtle)
            setPadding(0, fonts.dpi(14f), 0, fonts.dpi(2f))
        })
    }

    private fun renderList() {
        val side = side()
        val bar = fonts.dpi(72f)
        val nowMs = System.currentTimeMillis()
        val now = LocalDateTime.now()
        val h24 = DateFormat.is24HourFormat(context)
        val upcoming = ReminderLogic.upcoming(reminders, nowMs)
        val overdue = ReminderLogic.overdue(reminders, nowMs)

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = OVER_SCROLL_NEVER
        }
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(side, topInsetPx + (side * 0.8f).toInt(), side, bottomInsetPx + bar + side)
        }
        header(col, "LUMO", "reminders")

        if (upcoming.isEmpty() && overdue.isEmpty()) {
            col.addView(TextView(context).apply {
                text = "nothing to remember"
                typeface = fonts.semilight
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
                setTextColor(metro.subtle)
            })
            col.addView(TextView(context).apply {
                text = "tap + and type something like \"call mom at 6pm\""
                typeface = fonts.regular
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setTextColor(metro.subtle)
            })
        }
        fun row(r: Reminder, missed: Boolean) {
            val item = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, fonts.dpi(10f), 0, fonts.dpi(10f))
                isClickable = true
                isLongClickable = true
                attachTilt()
                setOnClickListener { showMenu(r.id) }
                setOnLongClickListener {
                    showMenu(r.id)
                    true
                }
            }
            item.addView(TextView(context).apply {
                text = r.text
                typeface = fonts.semilight
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
                setTextColor(if (missed) metro.subtle else metro.fg)
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                includeFontPadding = false
            })
            item.addView(TextView(context).apply {
                text = ReminderLogic.whenLabel(r.atMs, now, zone, h24)
                typeface = fonts.regular
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setTextColor(if (missed) metro.subtle else metro.accent)
                includeFontPadding = false
            })
            col.addView(item, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
        if (upcoming.isNotEmpty()) {
            if (overdue.isNotEmpty()) sectionLabel(col, "COMING UP")
            upcoming.forEach { row(it, false) }
        }
        if (overdue.isNotEmpty()) {
            sectionLabel(col, "EARLIER")
            overdue.forEach { row(it, true) }
        }

        scroll.addView(col, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addAppBar(Glyph.ADD) { openEditor() }
    }

    private fun addAppBar(glyph: Glyph, onTap: () -> Unit) {
        val bar = fonts.dpi(72f)
        val box = FrameLayout(context).apply {
            setBackgroundColor(metro.chrome)
            setPadding(0, 0, 0, bottomInsetPx)
        }
        val btn = RoundGlyphView(context, glyph, metro.fg, metro.chrome).apply {
            isClickable = true
            attachTilt()
            setOnClickListener { onTap() }
        }
        val sz = fonts.dpi(44f)
        box.addView(btn, LayoutParams(sz, sz, Gravity.CENTER))
        addView(box, LayoutParams(LayoutParams.MATCH_PARENT, bar + bottomInsetPx, Gravity.BOTTOM))
    }

    private fun showMenu(id: String) {
        dismissMenu()
        val wrap = FrameLayout(context).apply {
            setBackgroundColor(SCRIM_40)
            isClickable = true
            setOnClickListener { dismissMenu() }
        }
        val sheet = ContextMenuView(
            context, fonts, metro,
            listOf(
                "done" to { onDone(id) },
                "remind me in an hour" to { onSnooze(id) }
            )
        ) { dismissMenu() }
        wrap.addView(sheet, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
            bottomMargin = bottomInsetPx
        })
        menuOverlay = wrap
        addView(wrap, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    private fun openEditor() {
        editing = true
        draft = ""
        chosenAt = null
        chosenChip = -1
        render()
    }

    private fun renderEditor() {
        val side = side()
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(side, topInsetPx + (side * 0.8f).toInt(), side, maxOf(bottomInsetPx, imeBottomPx) + side)
        }
        editorRoot = root
        root.addView(TextView(context).apply {
            text = "NEW REMINDER"
            typeface = fonts.semibold
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(metro.fg)
        })

        val whenView = TextView(context).apply {
            typeface = fonts.semilight
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            includeFontPadding = false
            setPadding(0, side / 2, 0, side / 2)
        }

        val chips = ArrayList<TextView>(4)
        fun effective(): LocalDateTime? = chosenAt ?: WhenParser.parse(draft, LocalDateTime.now()).at
        fun refreshWhen() {
            val at = effective()
            if (at == null) {
                whenView.text = "when? type a time or pick one"
                whenView.setTextColor(metro.subtle)
            } else {
                val ms = at.atZone(zone).toInstant().toEpochMilli()
                whenView.text = ReminderLogic.whenLabel(ms, LocalDateTime.now(), zone, DateFormat.is24HourFormat(context))
                whenView.setTextColor(metro.accent)
            }
            chips.forEachIndexed { i, c -> styleChip(c, i == chosenChip) }
        }

        val field = EditText(context).apply {
            background = null
            gravity = Gravity.TOP or Gravity.START
            typeface = fonts.semilight
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            setTextColor(metro.fg)
            setHintTextColor(metro.subtle)
            hint = "remind me to…"
            setPadding(0, side, 0, 0)
            inputType = EditorInfo.TYPE_CLASS_TEXT or EditorInfo.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_ACTION_DONE
            setHorizontallyScrolling(false)
            maxLines = 4
            typeface = fonts.semilight
            typeface = fonts.semilight
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                textCursorDrawable = GradientDrawable().apply {
                    setColor(metro.accent)
                    setSize(fonts.dpi(2f), fonts.dpi(28f))
                }
            }
            setText(draft)
            setSelection(draft.length)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    draft = s?.toString().orEmpty()
                    if (chosenAt != null && WhenParser.parse(draft, LocalDateTime.now()).at != null) {
                        chosenAt = null
                        chosenChip = -1
                    }
                    refreshWhen()
                }
            })
            setOnEditorActionListener { _, action, ev ->
                if (action == EditorInfo.IME_ACTION_DONE || (ev != null && ev.keyCode == android.view.KeyEvent.KEYCODE_ENTER && ev.action == android.view.KeyEvent.ACTION_DOWN)) {
                    save()
                    true
                } else {
                    false
                }
            }
        }
        root.addView(field, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        root.addView(whenView)

        val options = listOf(
            "in 1 hour" to { LocalDateTime.now().plusHours(1).withSecond(0).withNano(0) },
            "this evening" to {
                val now = LocalDateTime.now()
                val eve = now.toLocalDate().atTime(18, 0)
                if (eve.isAfter(now)) eve else now.toLocalDate().plusDays(1).atTime(18, 0)
            },
            "tomorrow morning" to { LocalDateTime.now().toLocalDate().plusDays(1).atTime(9, 0) }
        )
        val grid = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val gap = fonts.dpi(8f)
        fun chip(label: String, onTap: (TextView) -> Unit): TextView = TextView(context).apply {
            text = label
            typeface = fonts.semilight
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            gravity = Gravity.CENTER
            setPadding(fonts.dpi(10f), fonts.dpi(10f), fonts.dpi(10f), fonts.dpi(10f))
            isClickable = true
            attachTilt()
            setOnClickListener { onTap(this) }
        }
        options.forEachIndexed { i, (label, compute) ->
            chips += chip(label) {
                chosenAt = compute()
                chosenChip = i
                refreshWhen()
            }
        }
        chips += chip("pick a time…") { pickDateTime { picked -> chosenAt = picked; chosenChip = 3; refreshWhen() } }
        for (pair in chips.chunked(2)) {
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEachIndexed { i, c ->
                row.addView(c, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { if (i > 0) marginStart = gap })
            }
            grid.addView(row, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = gap })
        }
        root.addView(grid, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        val saveRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, side, 0, 0)
        }
        val saveBtn = RoundGlyphView(context, Glyph.CHECK, metro.fg, metro.bg).apply {
            isClickable = true
            attachTilt()
            setOnClickListener { save() }
        }
        val sz = fonts.dpi(48f)
        saveRow.addView(saveBtn, LinearLayout.LayoutParams(sz, sz))
        root.addView(saveRow, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = OVER_SCROLL_NEVER
            isFillViewport = true
        }
        scroll.addView(root, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        refreshWhen()

        field.postDelayed({
            if (field.isAttachedToWindow) {
                field.requestFocus()
                (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.showSoftInput(field, InputMethodManager.SHOW_IMPLICIT)
            }
        }, 120L)
    }

    private fun styleChip(c: TextView, selected: Boolean) {
        c.background = GradientDrawable().apply {
            setColor(if (selected) metro.accent else Color.TRANSPARENT)
            setStroke(fonts.dpi(2f), if (selected) metro.accent else metro.subtle)
        }
        c.setTextColor(if (selected) Color.WHITE else metro.fg)
    }

    private fun pickDateTime(onPicked: (LocalDateTime) -> Unit) {
        val now = LocalDateTime.now()
        val theme = if (metro.light) android.R.style.Theme_DeviceDefault_Light_Dialog else android.R.style.Theme_DeviceDefault_Dialog
        DatePickerDialog(context, theme, { _, y, m, d ->
            TimePickerDialog(context, theme, { _, hh, mm ->
                var at = LocalDateTime.of(y, m + 1, d, hh, mm)
                if (at.isBefore(LocalDateTime.now())) at = at.plusDays(1)
                onPicked(at)
            }, (now.hour + 1) % 24, 0, DateFormat.is24HourFormat(context)).show()
        }, now.year, now.monthValue - 1, now.dayOfMonth).apply {
            datePicker.minDate = System.currentTimeMillis() - 1000L
        }.show()
    }

    private fun save() {
        val parsed = WhenParser.parse(draft, LocalDateTime.now())
        val text = (if (chosenAt != null) draft.trim() else parsed.text).ifBlank { draft.trim() }
        if (text.isBlank()) {
            onToast("write what to remember")
            return
        }
        val at = chosenAt ?: parsed.at
        if (at == null) {
            onToast("pick when")
            return
        }
        var ms = at.atZone(zone).toInstant().toEpochMilli()
        if (ms <= System.currentTimeMillis()) ms = System.currentTimeMillis() + 60_000L
        onAdd(text, ms)
        editing = false
        hideKeyboard()
        render()
    }

    private fun hideKeyboard() {
        (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.hideSoftInputFromWindow(windowToken, 0)
    }
}
