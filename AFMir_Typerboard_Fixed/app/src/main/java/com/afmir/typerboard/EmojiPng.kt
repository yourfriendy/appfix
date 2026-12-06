package com.afmir.typerboard

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream

object EmojiPng {

    // Draws one emoji (transparent background) with the installed pack, or the phone font if none.
    fun render(ctx: Context, emoji: String, size: Int = 512): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.typeface = EmojiFont.current(ctx)
        paint.textSize = size * 0.78f
        paint.textAlign = Paint.Align.CENTER
        val w = paint.measureText(emoji)
        val maxW = size * 0.9f
        if (w > maxW) paint.textSize = paint.textSize * maxW / w
        val fm = paint.fontMetrics
        val y = size / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(emoji, size / 2f, y, paint)
        return bmp
    }

    private fun codeName(emoji: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < emoji.length) {
            val cp = emoji.codePointAt(i)
            if (sb.isNotEmpty()) sb.append('-')
            sb.append(Integer.toHexString(cp))
            i += Character.charCount(cp)
        }
        return sb.toString()
    }

    // Temporary file used to send the PNG straight into the app you are typing in.
    fun cacheFile(ctx: Context, emoji: String): File {
        val dir = File(ctx.cacheDir, "emoji_png")
        dir.mkdirs()
        val file = File(dir, "emoji_" + codeName(emoji) + ".png")
        val bmp = render(ctx, emoji)
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        return file
    }

    // Saves the PNG to Pictures/AFMirEmoji so it shows up in the gallery.
    fun saveToGallery(ctx: Context, emoji: String): Boolean {
        val bmp = render(ctx, emoji)
        val name = "emoji_" + codeName(emoji) + ".png"
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues()
            values.put(MediaStore.Images.Media.DISPLAY_NAME, name)
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AFMirEmoji")
            values.put(MediaStore.Images.Media.IS_PENDING, 1)
            val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            val stream = ctx.contentResolver.openOutputStream(uri) ?: return false
            stream.use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            ctx.contentResolver.update(uri, values, null, null)
            return true
        }
        val base = ctx.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: ctx.filesDir
        val dir = File(base, "AFMirEmoji")
        dir.mkdirs()
        FileOutputStream(File(dir, name)).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        return true
    }
}
