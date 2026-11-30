package com.afmir.typerboard

import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class ShortcutsActivity : AppCompatActivity() {

    private lateinit var sheet: View
    private lateinit var list: LinearLayout
    private lateinit var tvEmpty: TextView
    private lateinit var tvCount: TextView
    private lateinit var etKey: EditText
    private lateinit var etVal: EditText
    private lateinit var btnAdd: Button
    private lateinit var btnAuto: Button
    private lateinit var btnLatest: Button
    private var editingKey: String? = null
    private var closing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TyperPrefs.load(this)
        setContentView(R.layout.shortcuts_popup)

        sheet = findViewById(R.id.sheet)
        list = findViewById(R.id.popupList)
        tvEmpty = findViewById(R.id.tvEmpty)
        tvCount = findViewById(R.id.tvCount)
        etKey = findViewById(R.id.etKey)
        etVal = findViewById(R.id.etVal)
        btnAdd = findViewById(R.id.btnAdd)
        btnAuto = findViewById(R.id.btnAutoAlpha)
        btnLatest = findViewById(R.id.btnLatest)

        findViewById<View>(R.id.popupRoot).setOnClickListener { closeSheet() }
        sheet.setOnClickListener { }
        findViewById<View>(R.id.btnClose).setOnClickListener { closeSheet() }

        btnAuto.setOnClickListener {
            TyperPrefs.autoAlpha = !TyperPrefs.autoAlpha
            TyperPrefs.save(this)
            refreshToggles()
        }
        btnLatest.setOnClickListener {
            TyperPrefs.latestEmoji = !TyperPrefs.latestEmoji
            TyperPrefs.save(this)
            refreshToggles()
        }
        btnAdd.setOnClickListener { saveShortcut() }

        render()
        refreshToggles()

        sheet.alpha = 0f
        sheet.post {
            sheet.translationY = sheet.height.toFloat()
            sheet.alpha = 1f
            sheet.animate()
                .translationY(0f)
                .setDuration(320L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }

    private fun setToggle(b: Button, on: Boolean) {
        b.text = if (on) "ON" else "OFF"
        b.setBackgroundResource(if (on) R.drawable.bg_toggle_on else R.drawable.bg_toggle_off)
        b.setTextColor(if (on) 0xFF04120B.toInt() else 0xFF9CA3AF.toInt())
    }

    private fun refreshToggles() {
        setToggle(btnAuto, TyperPrefs.autoAlpha)
        setToggle(btnLatest, TyperPrefs.latestEmoji)
    }

    private fun saveShortcut() {
        val key = etKey.text.toString().trim().lowercase()
        val value = etVal.text.toString().trim()
        if (key.length != 1 || value.isEmpty()) {
            Toast.makeText(this, "Enter one key and some text", Toast.LENGTH_SHORT).show()
            return
        }
        val old = editingKey
        if (old != null && old != key) TyperPrefs.alphaMap.remove(old)
        TyperPrefs.alphaMap[key] = value
        TyperPrefs.save(this)
        editingKey = null
        etKey.text.clear()
        etVal.text.clear()
        btnAdd.text = "Add shortcut"
        render()
        Toast.makeText(this, "Shortcut saved", Toast.LENGTH_SHORT).show()
    }

    private fun render() {
        list.removeAllViews()
        val items = TyperPrefs.alphaMap.entries.sortedBy { it.key }
        tvEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        tvCount.text = items.size.toString() + " saved"
        for (entry in items) {
            val k = entry.key
            val v = entry.value
            val row = layoutInflater.inflate(R.layout.item_shortcut, list, false)
            row.findViewById<TextView>(R.id.scKey).text = k.uppercase()
            row.findViewById<TextView>(R.id.scText).text = v
            row.setOnClickListener {
                etKey.setText(k)
                etVal.setText(v)
                editingKey = k
                btnAdd.text = "Update shortcut"
                etVal.requestFocus()
                etVal.setSelection(etVal.text.length)
            }
            row.findViewById<View>(R.id.scDelete).setOnClickListener {
                TyperPrefs.alphaMap.remove(k)
                TyperPrefs.save(this)
                if (editingKey == k) {
                    editingKey = null
                    etKey.text.clear()
                    etVal.text.clear()
                    btnAdd.text = "Add shortcut"
                }
                render()
            }
            list.addView(row)
        }
    }

    private fun closeSheet() {
        if (closing) return
        closing = true
        sheet.animate()
            .translationY(sheet.height.toFloat())
            .setDuration(220L)
            .withEndAction { finish() }
            .start()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        closeSheet()
    }
}
