package com.ff.modmenu.pro

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.os.Build

class GetClipboard(private val context: Context) {

    @SuppressLint("SuspiciousIndentation")
    fun getClipboardData(): String {
        // Android 10+ (Q) memblokir baca clipboard dari background kecuali app
        // adalah default IME atau sedang punya fokus window. AccessibilityService
        // milik app ini bisa membaca saat ada window fokus, jadi cache terakhir
        // disimpan dan dipakai sebagai fallback supaya tidak selalu "empty".
        val clipboardManager =
            context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

        val clipData = try { clipboardManager.primaryClip } catch (e: Exception) { null }

        if (clipData != null && clipData.itemCount > 0) {
            val clipItem = clipData.getItemAt(0)
            val text = clipItem.text?.toString().orEmpty()
            if (text.isNotEmpty()) {
                ClipboardCache.save(context, text)
                return text
            }
            // Clip bisa berupa URI / Intent, bukan teks
            val uri = clipItem.uri?.toString()
            if (!uri.isNullOrEmpty()) {
                ClipboardCache.save(context, uri)
                return uri
            }
        }

        val cached = ClipboardCache.load(context)
        if (cached.isNotEmpty()) return cached

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "CLIPBOARD_BACKGROUND_RESTRICTED"
        } else {
            "Clipboard is empty or contains non-text data."
        }
    }

    companion object {
        /** Coba isi clipboard sekali saat app punya fokus (dipanggil dari MainActivity). */
        fun captureIfFocused(context: Context) {
            try {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip ?: return
                if (clip.itemCount > 0) {
                    val t = clip.getItemAt(0).text?.toString().orEmpty()
                    if (t.isNotEmpty()) ClipboardCache.save(context, t)
                }
            } catch (_: Exception) {}
        }
    }
}

/** Cache sederhana: teks clipboard terakhir yang berhasil dibaca. */
object ClipboardCache {
    private const val PREFS = "clip_cache"
    private const val KEY = "last_text"
    private const val KEY_TS = "last_ts"

    fun save(context: Context, text: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, text)
            .putLong(KEY_TS, System.currentTimeMillis())
            .apply()
    }

    fun load(context: Context): String {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "").orEmpty()
    }

    fun lastTimestamp(context: Context): Long {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_TS, 0L)
    }
}
