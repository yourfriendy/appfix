package com.afmir.typerboard

import android.content.ClipDescription
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import android.graphics.Typeface
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class AfMirInputMethodService : InputMethodService() {

    private enum class Layer { LETTERS, SYM1, SYM2 }
    private enum class Shift { OFF, ONCE, LOCK }

    private val handler = Handler(Looper.getMainLooper())
    private var layer = Layer.LETTERS
    private var shift = Shift.OFF
    private var lastShiftTap = 0L
    private var emojiTab = 0

    private val light = 0xFFF3F4F6.toInt()
    private val soft = 0xFFC7D0DD.toInt()
    private val dark = 0xFF04120B.toInt()

    private lateinit var keysArea: LinearLayout
    private lateinit var emojiPanel: LinearLayout
    private lateinit var emojiTabs: LinearLayout
    private lateinit var emojiGrid: LinearLayout
    private lateinit var emojiScroll: ScrollView
    private lateinit var emojiBottom: LinearLayout
    private lateinit var suggestStrip: LinearLayout
    private lateinit var suggestScroll: HorizontalScrollView
    private lateinit var btnStar: TextView

    private val letterKeys = mutableListOf<Pair<TextView, String>>()
    private var shiftKey: TextView? = null
    private val tabViews = mutableListOf<TextView>()
    private var pngKey: TextView? = null
    private var groups: List<Pair<String, List<String>>> = emptyList()

    override fun onCreate() {
        super.onCreate()
        TyperPrefs.load(this)
        EmojiData.useTypeface(EmojiFont.current(this))
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        val view = LayoutInflater.from(this).inflate(R.layout.keyboard_view, null)
        keysArea = view.findViewById(R.id.keysArea)
        emojiPanel = view.findViewById(R.id.emojiPanel)
        emojiTabs = view.findViewById(R.id.emojiTabs)
        emojiGrid = view.findViewById(R.id.emojiGrid)
        emojiScroll = view.findViewById(R.id.emojiScroll)
        emojiBottom = view.findViewById(R.id.emojiBottom)
        suggestStrip = view.findViewById(R.id.suggestStrip)
        suggestScroll = view.findViewById(R.id.suggestScroll)
        btnStar = view.findViewById(R.id.kbToggleEmoji)

        tap(btnStar) { toggleLatestEmoji() }
        tap(view.findViewById<View>(R.id.kbShortcuts)) { openShortcuts() }
        tap(view.findViewById<View>(R.id.kbHide)) { requestHideSelf(0) }

        buildEmojiBottom()
        buildKeys()
        refreshToolbar()
        refreshSuggestions()
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        TyperPrefs.load(this)
        EmojiData.useTypeface(EmojiFont.current(this))
        if (!::keysArea.isInitialized) return
        val cls = (info?.inputType ?: 0) and InputType.TYPE_MASK_CLASS
        layer = if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE) Layer.SYM1 else Layer.LETTERS
        shift = Shift.OFF
        showEmoji(false)
        buildKeys()
        updateAutoCap()
        refreshToolbar()
        refreshSuggestions()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        handler.removeCallbacksAndMessages(null)
    }

    // ---------- helpers ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun applyEmojiFont(tv: TextView) {
        val tf = EmojiFont.current(this)
        if (tf != null) tv.typeface = tf
    }

    private fun tap(v: View, action: () -> Unit) {
        v.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            action()
        }
    }

    private fun attachRepeat(v: View, action: () -> Unit) {
        val repeat = object : Runnable {
            override fun run() {
                action()
                handler.postDelayed(this, 55L)
            }
        }
        v.setOnTouchListener { view, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    view.isPressed = true
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    action()
                    handler.postDelayed(repeat, 380L)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.isPressed = false
                    handler.removeCallbacks(repeat)
                }
            }
            true
        }
    }

    private fun keyView(label: String, weight: Float, bg: Int, size: Float = 18f): TextView {
        val tv = TextView(this)
        val lp = LinearLayout.LayoutParams(0, dp(44), weight)
        lp.setMargins(dp(2), dp(2), dp(2), dp(2))
        tv.layoutParams = lp
        tv.gravity = Gravity.CENTER
        tv.text = label
        tv.setTextColor(light)
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        tv.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        tv.background = getDrawable(bg)
        tv.isClickable = true
        return tv
    }

    private fun newRow(sidePad: Int): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        row.setPadding(dp(sidePad), 0, dp(sidePad), 0)
        return row
    }

    // ---------- key layers ----------

    private fun buildKeys() {
        keysArea.removeAllViews()
        letterKeys.clear()
        shiftKey = null
        when (layer) {
            Layer.LETTERS -> {
                keysArea.addView(digitRow())
                keysArea.addView(letterRow("qwertyuiop", 0))
                keysArea.addView(letterRow("asdfghjkl", 16))
                keysArea.addView(letterThirdRow())
            }
            Layer.SYM1 -> {
                keysArea.addView(digitRow())
                keysArea.addView(symRow(listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/"), 0))
                keysArea.addView(symRow(listOf("~", "|", "^", "=", "{", "}", "[", "]", "<", ">"), 0))
                keysArea.addView(symbolThirdRow())
            }
            Layer.SYM2 -> {
                keysArea.addView(digitRow())
                keysArea.addView(symRow(listOf("£", "¢", "€", "¥", "•", "√", "π", "÷", "×", "¶"), 0))
                keysArea.addView(symRow(listOf("°", "¡", "¿", "…", "→", "←", "♥", "★", "♪", "«"), 0))
                keysArea.addView(symbolThirdRow())
            }
        }
        keysArea.addView(bottomRow())
        updateShiftUi()
    }

    private fun digitRow(): LinearLayout {
        val row = newRow(0)
        for (d in "1234567890") {
            val k = d.toString()
            val v = keyView(k, 1f, R.drawable.key_bg, 17f)
            v.setTextColor(soft)
            tap(v) { onDigit(k) }
            row.addView(v)
        }
        return row
    }

    private fun letterRow(chars: String, pad: Int): LinearLayout {
        val row = newRow(pad)
        for (ch in chars) {
            val c = ch.toString()
            val v = keyView(if (shift == Shift.OFF) c else c.uppercase(), 1f, R.drawable.key_bg)
            tap(v) { onLetter(c) }
            letterKeys.add(Pair(v, c))
            row.addView(v)
        }
        return row
    }

    private fun letterThirdRow(): LinearLayout {
        val row = newRow(0)
        val sh = keyView("⇧", 1.5f, R.drawable.key_func_bg, 20f)
        tap(sh) { onShift() }
        shiftKey = sh
        row.addView(sh)
        for (ch in "zxcvbnm") {
            val c = ch.toString()
            val v = keyView(if (shift == Shift.OFF) c else c.uppercase(), 1f, R.drawable.key_bg)
            tap(v) { onLetter(c) }
            letterKeys.add(Pair(v, c))
            row.addView(v)
        }
        val del = keyView("⌫", 1.5f, R.drawable.key_func_bg, 20f)
        attachRepeat(del) { doDelete() }
        row.addView(del)
        return row
    }

    private fun symRow(symbols: List<String>, pad: Int): LinearLayout {
        val row = newRow(pad)
        for (s in symbols) {
            val v = keyView(s, 1f, R.drawable.key_bg, 17f)
            tap(v) { onSymbol(s) }
            row.addView(v)
        }
        return row
    }

    private fun symbolThirdRow(): LinearLayout {
        val row = newRow(0)
        val toSecond = layer == Layer.SYM1
        val sw = keyView(if (toSecond) "=<" else "?123", 1.5f, R.drawable.key_func_bg, 15f)
        tap(sw) {
            layer = if (toSecond) Layer.SYM2 else Layer.SYM1
            buildKeys()
        }
        row.addView(sw)
        val quote = 34.toChar().toString()
        val symbols = if (toSecond) {
            listOf("*", quote, "'", ":", ";", "!", "?")
        } else {
            listOf("%", "©", "®", "™", "✓", "±", "≠")
        }
        for (s in symbols) {
            val v = keyView(s, 1f, R.drawable.key_bg, 17f)
            tap(v) { onSymbol(s) }
            row.addView(v)
        }
        val del = keyView("⌫", 1.5f, R.drawable.key_func_bg, 20f)
        attachRepeat(del) { doDelete() }
        row.addView(del)
        return row
    }

    private fun bottomRow(): LinearLayout {
        val row = newRow(0)
        val sym = keyView(if (layer == Layer.LETTERS) "?123" else "ABC", 1.3f, R.drawable.key_func_bg, 15f)
        tap(sym) {
            layer = if (layer == Layer.LETTERS) Layer.SYM1 else Layer.LETTERS
            buildKeys()
        }
        row.addView(sym)

        val globe = keyView("🌐", 0.9f, R.drawable.key_func_bg, 17f)
        tap(globe) {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }
        row.addView(globe)

        val emoji = keyView("😀", 0.9f, R.drawable.key_func_bg, 18f)
        tap(emoji) { showEmoji(true) }
        row.addView(emoji)

        val comma = keyView(",", 0.9f, R.drawable.key_bg, 18f)
        tap(comma) { onSymbol(",") }
        row.addView(comma)

        val space = keyView("AF Mir", 3.6f, R.drawable.key_bg, 13f)
        space.setTextColor(0xFF8B95A7.toInt())
        tap(space) { onSpace() }
        row.addView(space)

        val dot = keyView(".", 0.9f, R.drawable.key_bg, 18f)
        tap(dot) { onSymbol(".") }
        row.addView(dot)

        val enter = keyView("↵", 1.5f, R.drawable.key_special_bg, 20f)
        tap(enter) { doEnter() }
        row.addView(enter)
        return row
    }

    // ---------- typing ----------

    private fun resolveOutput(raw: String): String {
        val lower = raw.lowercase()
        return when {
            TyperPrefs.autoAlpha && TyperPrefs.alphaMap.containsKey(lower) ->
                TyperPrefs.formatOutput(TyperPrefs.alphaMap[lower] ?: raw)
            TyperPrefs.autoNums && lower.length == 1 && lower[0].isDigit() ->
                TyperPrefs.formatOutput(lower + " > 10-20-30-40-50")
            TyperPrefs.autoWords ->
                TyperPrefs.formatOutput(TyperPrefs.nextPhrase())
            else -> raw
        }
    }

    private fun onLetter(c: String) {
        val ic = currentInputConnection ?: return
        val shown = if (shift == Shift.OFF) c.lowercase() else c.uppercase()
        ic.commitText(resolveOutput(shown), 1)
        if (shift == Shift.ONCE) {
            shift = Shift.OFF
            updateShiftUi()
        }
        refreshSuggestions()
    }

    private fun onDigit(d: String) {
        val ic = currentInputConnection ?: return
        ic.commitText(resolveOutput(d), 1)
        refreshSuggestions()
    }

    private fun onSymbol(s: String) {
        val ic = currentInputConnection ?: return
        ic.commitText(s, 1)
        refreshSuggestions()
    }

    private fun onSpace() {
        val ic = currentInputConnection ?: return
        val output = if (TyperPrefs.autoWords) {
            TyperPrefs.formatOutput(TyperPrefs.nextPhrase()) + " "
        } else " "
        ic.commitText(output, 1)
        updateAutoCap()
        refreshSuggestions()
    }

    private fun doDelete() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (selected != null && selected.isNotEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingTextInCodePoints(1, 0)
        }
        updateAutoCap()
        refreshSuggestions()
    }

    private fun doEnter() {
        val ic = currentInputConnection ?: return
        val ei = currentInputEditorInfo
        val action = if (ei == null) EditorInfo.IME_ACTION_NONE else (ei.imeOptions and EditorInfo.IME_MASK_ACTION)
        val noAction = ei != null && (ei.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        if (!noAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
        updateAutoCap()
        refreshSuggestions()
    }

    private fun onShift() {
        val now = SystemClock.uptimeMillis()
        shift = when {
            shift == Shift.LOCK -> Shift.OFF
            now - lastShiftTap < 350L -> Shift.LOCK
            shift == Shift.ONCE -> Shift.OFF
            else -> Shift.ONCE
        }
        lastShiftTap = now
        updateShiftUi()
    }

    private fun updateShiftUi() {
        for (pair in letterKeys) {
            pair.first.text = if (shift == Shift.OFF) pair.second else pair.second.uppercase()
        }
        val sk = shiftKey ?: return
        sk.text = if (shift == Shift.LOCK) "⇪" else "⇧"
        sk.background = getDrawable(if (shift == Shift.OFF) R.drawable.key_func_bg else R.drawable.key_shift_on_bg)
        sk.setTextColor(if (shift == Shift.OFF) light else dark)
    }

    private fun updateAutoCap() {
        if (layer != Layer.LETTERS || shift == Shift.LOCK) return
        val ic = currentInputConnection ?: return
        val ei = currentInputEditorInfo ?: return
        val caps = ic.getCursorCapsMode(ei.inputType)
        val want = if (caps != 0) Shift.ONCE else Shift.OFF
        if (want != shift) {
            shift = want
            updateShiftUi()
        }
    }

    // ---------- toolbar + suggestions ----------

    private fun openShortcuts() {
        val i = Intent(this, ShortcutsActivity::class.java)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(i)
    }

    private fun toggleLatestEmoji() {
        TyperPrefs.latestEmoji = !TyperPrefs.latestEmoji
        TyperPrefs.save(this)
        refreshToolbar()
        refreshSuggestions()
        if (emojiPanel.visibility == View.VISIBLE) showEmoji(true)
    }

    private fun refreshToolbar() {
        btnStar.background = getDrawable(if (TyperPrefs.latestEmoji) R.drawable.bg_toolbar_btn_on else R.drawable.bg_toolbar_btn)
    }

    private fun lastWord(): String {
        val before = currentInputConnection?.getTextBeforeCursor(24, 0)?.toString() ?: return ""
        val m = Regex("[A-Za-z']+$").find(before)
        return m?.value?.lowercase() ?: ""
    }

    private fun addChip(label: String, big: Boolean, onClick: () -> Unit) {
        val tv = TextView(this)
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34))
        lp.setMargins(dp(3), 0, dp(3), 0)
        tv.layoutParams = lp
        tv.gravity = Gravity.CENTER
        tv.setPadding(dp(14), 0, dp(14), 0)
        tv.text = label
        if (big) applyEmojiFont(tv)
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (big) 20f else 13f)
        tv.setTextColor(light)
        tv.background = getDrawable(R.drawable.bg_chip_suggest)
        tv.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onClick()
        }
        suggestStrip.addView(tv)
    }

    private fun refreshSuggestions() {
        if (!::suggestStrip.isInitialized) return
        suggestStrip.removeAllViews()
        if (TyperPrefs.latestEmoji) {
            var list = EmojiData.suggest(lastWord())
            if (list.isEmpty()) list = EmojiData.latestSupported.take(14)
            if (list.isEmpty()) list = EmojiData.defaults()
            for (e in list) addChip(e, true) { commitEmoji(e) }
        } else {
            val items = TyperPrefs.alphaMap.entries.sortedBy { it.key }
            if (items.isEmpty()) {
                addChip("Tap the lightning button to add shortcuts", false) { openShortcuts() }
            }
            for (entry in items) {
                val text = entry.value
                addChip(entry.key.uppercase() + "  " + text.take(16), false) {
                    currentInputConnection?.commitText(TyperPrefs.formatOutput(text), 1)
                }
            }
        }
        suggestScroll.scrollTo(0, 0)
    }

    // ---------- emoji panel ----------

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun updatePngKey() {
        val k = pngKey ?: return
        k.background = getDrawable(if (TyperPrefs.pngMode) R.drawable.key_shift_on_bg else R.drawable.key_func_bg)
        k.setTextColor(if (TyperPrefs.pngMode) dark else light)
    }

    // Long-press on an emoji: save it as a transparent PNG in Pictures/AFMirEmoji.
    private fun saveEmojiPng(e: String) {
        val ok = try {
            EmojiPng.saveToGallery(this, e)
        } catch (ex: Exception) {
            false
        }
        toast(if (ok) "PNG saved to Pictures/AFMirEmoji" else "Could not save the PNG")
    }

    // PNG mode: hand the picture to the app if it accepts images, otherwise save it to the gallery.
    private fun sendEmojiPng(e: String) {
        val ic = currentInputConnection
        val ei = currentInputEditorInfo
        var sent = false
        try {
            if (ic != null && ei != null) {
                val mimes = EditorInfoCompat.getContentMimeTypes(ei)
                val accepts = mimes.any { ClipDescription.compareMimeTypes("image/png", it) }
                if (accepts) {
                    val file = EmojiPng.cacheFile(this, e)
                    val uri = FileProvider.getUriForFile(this, packageName + ".fileprovider", file)
                    val info = InputContentInfoCompat(uri, ClipDescription("emoji", arrayOf("image/png")), null)
                    var flags = 0
                    if (Build.VERSION.SDK_INT >= 25) {
                        flags = flags or InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
                    }
                    sent = InputConnectionCompat.commitContent(ic, ei, info, flags, null)
                }
            }
        } catch (ex: Exception) {
            sent = false
        }
        if (!sent) saveEmojiPng(e)
    }

    private fun commitEmoji(e: String) {
        if (TyperPrefs.pngMode) {
            sendEmojiPng(e)
        } else {
            currentInputConnection?.commitText(e, 1)
        }
        TyperPrefs.addRecent(this, e)
    }

    private fun showEmoji(show: Boolean) {
        emojiPanel.visibility = if (show) View.VISIBLE else View.GONE
        keysArea.visibility = if (show) View.GONE else View.VISIBLE
        if (show) {
            buildEmojiTabs()
            updatePngKey()
        }
    }

    private fun emojiGroups(): List<Pair<String, List<String>>> {
        val result = mutableListOf<Pair<String, List<String>>>()
        result.add(Pair("🕘", TyperPrefs.recents.toList()))
        if (TyperPrefs.latestEmoji) result.add(Pair("✨", EmojiData.latestSupported))
        for (c in EmojiData.categories) result.add(Pair(c.icon, c.emojis))
        return result
    }

    private fun buildEmojiTabs() {
        groups = emojiGroups()
        emojiTabs.removeAllViews()
        tabViews.clear()
        emojiTab = 1
        groups.forEachIndexed { index, g ->
            val tv = TextView(this)
            val lp = LinearLayout.LayoutParams(dp(46), dp(34))
            lp.setMargins(dp(3), dp(3), dp(3), dp(3))
            tv.layoutParams = lp
            tv.gravity = Gravity.CENTER
            tv.text = g.first
            applyEmojiFont(tv)
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            tv.isClickable = true
            tv.setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                selectTab(index)
            }
            tabViews.add(tv)
            emojiTabs.addView(tv)
        }
        selectTab(if (groups.size > 1) 1 else 0)
    }

    private fun selectTab(index: Int) {
        emojiTab = index
        for (i in tabViews.indices) {
            tabViews[i].background = if (i == index) getDrawable(R.drawable.bg_emoji_tab_sel) else null
        }
        renderEmojiGrid(groups[index].second)
    }

    private fun renderEmojiGrid(list: List<String>) {
        emojiGrid.removeAllViews()
        if (list.isEmpty()) {
            val msg = TextView(this)
            msg.text = "Nothing here yet"
            msg.setTextColor(0xFF8B95A7.toInt())
            msg.gravity = Gravity.CENTER
            msg.setPadding(0, dp(40), 0, 0)
            emojiGrid.addView(msg)
            return
        }
        val perRow = 8
        var i = 0
        while (i < list.size) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            for (j in 0 until perRow) {
                val idx = i + j
                if (idx < list.size) {
                    row.addView(emojiCell(list[idx]))
                } else {
                    val spacer = View(this)
                    spacer.layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f)
                    row.addView(spacer)
                }
            }
            emojiGrid.addView(row)
            i += perRow
        }
        emojiScroll.scrollTo(0, 0)
    }

    private fun emojiCell(e: String): TextView {
        val tv = TextView(this)
        tv.layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f)
        tv.gravity = Gravity.CENTER
        tv.text = e
        applyEmojiFont(tv)
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
        tv.background = getDrawable(R.drawable.bg_emoji_cell)
        tv.isClickable = true
        tv.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            commitEmoji(e)
        }
        tv.setOnLongClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            saveEmojiPng(e)
            true
        }
        return tv
    }

    private fun buildEmojiBottom() {
        emojiBottom.removeAllViews()
        val abc = keyView("ABC", 1.6f, R.drawable.key_func_bg, 15f)
        tap(abc) { showEmoji(false) }
        emojiBottom.addView(abc)

        val png = keyView("PNG", 1.4f, R.drawable.key_func_bg, 13f)
        tap(png) {
            TyperPrefs.pngMode = !TyperPrefs.pngMode
            TyperPrefs.save(this)
            updatePngKey()
            toast(if (TyperPrefs.pngMode) "PNG mode on: emoji are sent as pictures" else "PNG mode off")
        }
        pngKey = png
        emojiBottom.addView(png)
        updatePngKey()

        val space = keyView("AF Mir", 5f, R.drawable.key_bg, 13f)
        space.setTextColor(0xFF8B95A7.toInt())
        tap(space) { onSpace() }
        emojiBottom.addView(space)

        val del = keyView("⌫", 1.6f, R.drawable.key_func_bg, 20f)
        attachRepeat(del) { doDelete() }
        emojiBottom.addView(del)
    }
}
