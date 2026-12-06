package com.afmir.typerboard

import android.content.Context
import org.json.JSONObject

object TyperPrefs {
    private const val PREF_NAME = "afmir_typer_prefs"

    var autoNums = false
    var autoAlpha = true
    var autoWords = false
    var iphoneDrop = true
    var latestEmoji = false
    var pngMode = false

    val recents = mutableListOf<String>()

    val alphaMap = mutableMapOf(
        "s" to "Hey bro, let's play fast!",
        "r" to "Ready now, start the match!",
        "g" to "Good game, well played!"
    )

    private val phrases = listOf(
        "Roll the dice fast!",
        "Nice move!",
        "One more round?",
        "Clean win!"
    )
    private var phraseIndex = 0

    fun nextPhrase(): String {
        val phrase = phrases[phraseIndex % phrases.size]
        phraseIndex++
        return phrase
    }

    fun formatOutput(raw: String): String =
        if (iphoneDrop) " ✦ " + raw + " ✦" else raw

    fun addRecent(context: Context, emoji: String) {
        recents.remove(emoji)
        recents.add(0, emoji)
        while (recents.size > 32) recents.removeAt(recents.size - 1)
        save(context)
    }

    fun save(context: Context) {
        val json = JSONObject()
        for ((key, value) in alphaMap) json.put(key, value)
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("autoNums", autoNums)
            .putBoolean("autoAlpha", autoAlpha)
            .putBoolean("autoWords", autoWords)
            .putBoolean("iphoneDrop", iphoneDrop)
            .putBoolean("latestEmoji", latestEmoji)
            .putBoolean("pngMode", pngMode)
            .putString("recents", recents.joinToString(" "))
            .putString("alphaMap", json.toString())
            .apply()
    }

    fun load(context: Context) {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        autoNums = sp.getBoolean("autoNums", false)
        autoAlpha = sp.getBoolean("autoAlpha", true)
        autoWords = sp.getBoolean("autoWords", false)
        iphoneDrop = sp.getBoolean("iphoneDrop", true)
        latestEmoji = sp.getBoolean("latestEmoji", false)
        pngMode = sp.getBoolean("pngMode", false)
        recents.clear()
        val stored = sp.getString("recents", "") ?: ""
        if (stored.isNotEmpty()) recents.addAll(stored.split(" ").filter { it.isNotEmpty() })
        sp.getString("alphaMap", null)?.let { raw ->
            try {
                val obj = JSONObject(raw)
                val loaded = mutableMapOf<String, String>()
                val it = obj.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    loaded[k] = obj.getString(k)
                }
                alphaMap.clear()
                alphaMap.putAll(loaded)
            } catch (e: Exception) {
                // Keep built-in shortcuts if stored preferences are invalid.
            }
        }
    }
}
