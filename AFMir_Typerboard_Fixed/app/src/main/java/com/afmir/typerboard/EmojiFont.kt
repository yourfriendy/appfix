package com.afmir.typerboard

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

object EmojiFont {

    interface Listener {
        fun onProgress(text: String)
        fun onDone(ok: Boolean, message: String)
    }

    @Volatile
    var isBusy = false
        private set

    private var cached: Typeface? = null
    private var cachedStamp = -1L

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("afmir_emoji", Context.MODE_PRIVATE)
    private fun fontFile(ctx: Context) = File(File(ctx.filesDir, "emoji"), "emoji.ttf")

    // The installed pack as a Typeface (null = use the phone's own emoji font).
    fun current(ctx: Context): Typeface? {
        val f = fontFile(ctx)
        if (!f.exists()) copyFromAssets(ctx)
        if (!f.exists()) return null
        val stamp = f.lastModified() + f.length()
        if (cached == null || stamp != cachedStamp) {
            cached = try {
                Typeface.createFromFile(f)
            } catch (e: Exception) {
                null
            }
            cachedStamp = stamp
        }
        return cached
    }

    fun isInstalled(ctx: Context): Boolean = current(ctx) != null

    fun remove(ctx: Context) {
        fontFile(ctx).delete()
        prefs(ctx).edit().putBoolean("removed", true).apply()
        cached = null
        cachedStamp = -1L
    }

    // A font committed to assets/emoji/emoji.ttf (by the GitHub workflow) is used automatically.
    private fun copyFromAssets(ctx: Context) {
        if (prefs(ctx).getBoolean("removed", false)) return
        try {
            val names = ctx.assets.list("emoji") ?: return
            if (!names.contains("emoji.ttf")) return
            val target = fontFile(ctx)
            target.parentFile?.mkdirs()
            ctx.assets.open("emoji/emoji.ttf").use { input ->
                FileOutputStream(target).use { out -> input.copyTo(out) }
            }
        } catch (e: Exception) {
            // no bundled font
        }
    }

    // URLs come from emojis.txt (a copy in app files wins over the one in assets).
    fun readUrls(ctx: Context): List<String> {
        val override = File(ctx.filesDir, "emojis.txt")
        val text = try {
            if (override.exists()) override.readText()
            else ctx.assets.open("emojis.txt").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            ""
        }
        return text.lines()
            .map { it.trim() }
            .filter { it.startsWith("https://") || it.startsWith("http://") }
    }

    fun install(ctx: Context, listener: Listener) {
        if (isBusy) return
        isBusy = true
        val app = ctx.applicationContext
        val main = Handler(Looper.getMainLooper())
        Thread {
            var ok = false
            var msg = ""
            try {
                val urls = readUrls(app)
                if (urls.isEmpty()) throw Exception("emojis.txt has no links")
                val work = File(app.cacheDir, "emoji_dl")
                work.deleteRecursively()
                work.mkdirs()
                var lastError = "No usable font found"
                for ((idx, url) in urls.withIndex()) {
                    try {
                        main.post { listener.onProgress("Link " + (idx + 1) + "/" + urls.size) }
                        val dl = File(work, "dl" + idx)
                        download(url, dl) { p -> main.post { listener.onProgress(p) } }
                        val h = head(dl)
                        val font: File? = when {
                            isZip(h) -> {
                                main.post { listener.onProgress("Unzipping") }
                                extractBest(dl, File(work, "x" + idx))
                            }
                            isFont(h) -> dl
                            else -> null
                        }
                        if (font == null) {
                            lastError = "No .ttf found at link " + (idx + 1)
                            continue
                        }
                        val target = fontFile(app)
                        target.parentFile?.mkdirs()
                        font.copyTo(target, overwrite = true)
                        Typeface.createFromFile(target)
                        prefs(app).edit().putBoolean("removed", false).apply()
                        cached = null
                        cachedStamp = -1L
                        ok = true
                        msg = "Emoji pack installed (link " + (idx + 1) + ")"
                        break
                    } catch (e: Exception) {
                        lastError = e.message ?: e.toString()
                    }
                }
                if (!ok) msg = lastError
                work.deleteRecursively()
            } catch (e: Exception) {
                msg = e.message ?: e.toString()
            }
            isBusy = false
            main.post { listener.onDone(ok, msg) }
        }.start()
    }

    // Install from a file the user picked on the phone (.ttf/.otf, or a .zip that contains one).
    fun installFromUri(ctx: Context, uri: Uri, listener: Listener) {
        if (isBusy) return
        isBusy = true
        val app = ctx.applicationContext
        val main = Handler(Looper.getMainLooper())
        Thread {
            var ok = false
            var msg = ""
            try {
                val work = File(app.cacheDir, "emoji_local")
                work.deleteRecursively()
                work.mkdirs()
                val picked = File(work, "picked")
                main.post { listener.onProgress("Reading") }
                val input = app.contentResolver.openInputStream(uri) ?: throw Exception("Cannot open that file")
                input.use { ins ->
                    FileOutputStream(picked).use { out -> ins.copyTo(out) }
                }
                if (picked.length() < 4L) throw Exception("That file is empty")
                val h = head(picked)
                val font: File? = when {
                    isZip(h) -> {
                        main.post { listener.onProgress("Unzipping") }
                        extractBest(picked, File(work, "x"))
                    }
                    isFont(h) -> picked
                    else -> null
                }
                if (font == null) throw Exception("No .ttf found in that file")
                val target = fontFile(app)
                target.parentFile?.mkdirs()
                font.copyTo(target, overwrite = true)
                Typeface.createFromFile(target)
                prefs(app).edit().putBoolean("removed", false).apply()
                cached = null
                cachedStamp = -1L
                ok = true
                msg = "Emoji pack installed from storage"
                work.deleteRecursively()
            } catch (e: Exception) {
                msg = e.message ?: e.toString()
            }
            isBusy = false
            main.post { listener.onDone(ok, msg) }
        }.start()
    }

    // ---------- networking ----------

    private fun open(start: String): HttpURLConnection {
        var current = start
        for (i in 0 until 6) {
            val conn = URL(current).openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", "AFMirTyperboard/1.0")
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location") ?: throw Exception("Bad redirect")
                current = URL(URL(current), loc).toString()
                conn.disconnect()
                continue
            }
            if (code != 200) {
                conn.disconnect()
                throw Exception("HTTP " + code)
            }
            return conn
        }
        throw Exception("Too many redirects")
    }

    private fun download(url: String, dest: File, progress: (String) -> Unit) {
        val conn = open(url)
        val total = conn.contentLengthLong
        conn.inputStream.use { input ->
            FileOutputStream(dest).use { out ->
                val buf = ByteArray(32 * 1024)
                var done = 0L
                var last = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                    val now = System.currentTimeMillis()
                    if (now - last > 250) {
                        last = now
                        progress(
                            if (total > 0) ((done * 100) / total).toString() + "%"
                            else (done / 1024).toString() + " KB"
                        )
                    }
                }
            }
        }
        conn.disconnect()
    }

    // ---------- file type + unzip ----------

    private fun head(file: File): ByteArray {
        val b = ByteArray(4)
        file.inputStream().use { it.read(b) }
        return b
    }

    private fun isZip(b: ByteArray): Boolean = b[0] == 0x50.toByte() && b[1] == 0x4B.toByte()

    private fun isFont(b: ByteArray): Boolean {
        val s = String(b, Charsets.ISO_8859_1)
        val ttf = b[0].toInt() == 0 && b[1].toInt() == 1 && b[2].toInt() == 0 && b[3].toInt() == 0
        return ttf || s == "OTTO" || s == "true" || s == "ttcf"
    }

    // Finds every .ttf/.otf inside the zip (any folder depth) and keeps the best one:
    // names containing "emoji" win, then the biggest file.
    private fun extractBest(zip: File, outDir: File): File? {
        outDir.mkdirs()
        val found = mutableListOf<Pair<String, File>>()
        ZipInputStream(BufferedInputStream(zip.inputStream())).use { zin ->
            var entry = zin.nextEntry
            var i = 0
            while (entry != null) {
                val name = entry.name.lowercase()
                if (!entry.isDirectory && (name.endsWith(".ttf") || name.endsWith(".otf"))) {
                    val tmp = File(outDir, "cand" + i + ".tmp")
                    i++
                    FileOutputStream(tmp).use { out -> zin.copyTo(out) }
                    found.add(Pair(name, tmp))
                }
                entry = zin.nextEntry
            }
        }
        if (found.isEmpty()) return null
        val emojiNamed = found.filter { it.first.contains("emoji") }
        val pool = if (emojiNamed.isNotEmpty()) emojiNamed else found
        var best = pool[0]
        for (p in pool) if (p.second.length() > best.second.length()) best = p
        return best.second
    }
}
