package com.afmir.typerboard

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusEnable: TextView
    private lateinit var statusSelect: TextView
    private lateinit var statusOverlay: TextView
    private lateinit var statusManage: TextView
    private lateinit var statusEmojiPack: TextView
    private lateinit var statusEmojiLocal: TextView

    private val pickEmojiFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) startLocalInstall(uri)
    }
    private lateinit var shortcutList: LinearLayout
    private lateinit var emptyView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TyperPrefs.load(this)
        setContentView(R.layout.activity_main)

        statusEnable = findViewById(R.id.statusEnable)
        statusSelect = findViewById(R.id.statusSelect)
        statusOverlay = findViewById(R.id.statusOverlay)
        statusManage = findViewById(R.id.statusManage)
        statusEmojiPack = findViewById(R.id.statusEmojiPack)
        statusEmojiLocal = findViewById(R.id.statusEmojiLocal)
        shortcutList = findViewById(R.id.shortcutList)
        emptyView = findViewById(R.id.tvEmpty)

        findViewById<View>(R.id.btnEnableIme).setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }

        findViewById<View>(R.id.btnSelectIme).setOnClickListener {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }

        findViewById<View>(R.id.btnStartOverlay).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
                Toast.makeText(this, "Allow overlay, then tap this card again", Toast.LENGTH_LONG).show()
            } else {
                startService(Intent(this, FloatingTyperService::class.java))
                Toast.makeText(this, "Floating panel started", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<View>(R.id.btnManage).setOnClickListener {
            startActivity(Intent(this, ShortcutsActivity::class.java))
        }

        findViewById<View>(R.id.btnEmojiPack).setOnClickListener { startEmojiInstall() }
        findViewById<View>(R.id.btnEmojiLocal).setOnClickListener {
            if (EmojiFont.isBusy) {
                Toast.makeText(this, "Please wait, installing", Toast.LENGTH_SHORT).show()
            } else {
                pickEmojiFile.launch(arrayOf("*/*"))
            }
        }
        findViewById<View>(R.id.btnEmojiPack).setOnLongClickListener {
            EmojiFont.remove(this)
            refreshStatus()
            Toast.makeText(this, "Emoji pack removed", Toast.LENGTH_SHORT).show()
            true
        }

        val keyInput = findViewById<EditText>(R.id.etShortcutKey)
        val valueInput = findViewById<EditText>(R.id.etShortcutVal)
        findViewById<View>(R.id.btnSaveShortcut).setOnClickListener {
            val key = keyInput.text.toString().trim().lowercase()
            val value = valueInput.text.toString().trim()
            if (key.length == 1 && value.isNotEmpty()) {
                TyperPrefs.alphaMap[key] = value
                TyperPrefs.save(this)
                keyInput.text.clear()
                valueInput.text.clear()
                renderShortcuts()
                Toast.makeText(this, "Shortcut saved", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Enter one key and some text", Toast.LENGTH_SHORT).show()
            }
        }

        renderShortcuts()
        if (savedInstanceState == null) animateIn()
    }

    override fun onResume() {
        super.onResume()
        TyperPrefs.load(this)
        renderShortcuts()
        refreshStatus()
    }

    private fun setStatus(view: TextView, ok: Boolean, onText: String, offText: String) {
        view.text = if (ok) onText else offText
        view.setBackgroundResource(if (ok) R.drawable.bg_status_on else R.drawable.bg_status_off)
        view.setTextColor(ContextCompat.getColor(this, if (ok) R.color.accent else R.color.warn))
    }

    private fun refreshStatus() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
        val selected = current.startsWith("$packageName/")
        setStatus(statusEnable, enabled, "Enabled", "Off")
        setStatus(statusSelect, selected, "Active", "Not active")
        setStatus(statusOverlay, Settings.canDrawOverlays(this), "Allowed", "Needs access")
        setStatus(statusManage, true, "Open", "Open")
        if (!EmojiFont.isBusy) {
            setStatus(statusEmojiPack, EmojiFont.isInstalled(this), "Installed", "Not installed")
        }
        setStatus(statusEmojiLocal, true, "Browse", "Browse")
    }

    private fun startLocalInstall(uri: Uri) {
        if (EmojiFont.isBusy) {
            Toast.makeText(this, "Please wait, installing", Toast.LENGTH_SHORT).show()
            return
        }
        setStatus(statusEmojiPack, false, "", "Reading")
        EmojiFont.installFromUri(this, uri, object : EmojiFont.Listener {
            override fun onProgress(text: String) {
                if (!isFinishing) setStatus(statusEmojiPack, false, "", text)
            }

            override fun onDone(ok: Boolean, message: String) {
                if (!isFinishing) {
                    refreshStatus()
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                }
            }
        })
    }

    private fun startEmojiInstall() {
        if (EmojiFont.isBusy) {
            Toast.makeText(this, "Download already running", Toast.LENGTH_SHORT).show()
            return
        }
        setStatus(statusEmojiPack, false, "", "Starting")
        EmojiFont.install(this, object : EmojiFont.Listener {
            override fun onProgress(text: String) {
                if (!isFinishing) setStatus(statusEmojiPack, false, "", text)
            }

            override fun onDone(ok: Boolean, message: String) {
                if (!isFinishing) {
                    refreshStatus()
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                }
            }
        })
    }

    private fun renderShortcuts() {
        shortcutList.removeAllViews()
        val items = TyperPrefs.alphaMap.entries.sortedBy { it.key }
        emptyView.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        for (entry in items) {
            val shortcutKey = entry.key
            val row = layoutInflater.inflate(R.layout.item_shortcut, shortcutList, false)
            row.findViewById<TextView>(R.id.scKey).text = shortcutKey.uppercase()
            row.findViewById<TextView>(R.id.scText).text = entry.value
            row.findViewById<View>(R.id.scDelete).setOnClickListener {
                TyperPrefs.alphaMap.remove(shortcutKey)
                TyperPrefs.save(this)
                renderShortcuts()
            }
            shortcutList.addView(row)
        }
    }

    private fun animateIn() {
        val root = findViewById<LinearLayout>(R.id.contentRoot)
        for (i in 0 until root.childCount) {
            val v = root.getChildAt(i)
            v.alpha = 0f
            v.translationY = 48f
            v.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(70L * i)
                .setDuration(380L)
                .start()
        }
    }
}
