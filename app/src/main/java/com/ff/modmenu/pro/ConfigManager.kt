package com.ff.modmenu.pro

import android.content.Context
import android.util.Log
import org.json.JSONObject

object ConfigManager {
    private const val TAG = "ConfigManager"
    private var cachedOwnerUid: String? = null

    fun getOwnerUid(context: Context): String {
        // Use Config.ownerId if set (from /get-config)
        if (Config.ownerId.isNotEmpty()) {
            return Config.ownerId
        }

        if (cachedOwnerUid != null) {
            return cachedOwnerUid!!
        }

        cachedOwnerUid = try {
            val inputStream = context.assets.open("config_core.json")
            val jsonString = inputStream.bufferedReader().use { it.readText() }
            if (jsonString.isBlank()) {
                Log.e(TAG, "Config file is empty")
                "UNKNOWN_OWNER"
            } else {
                val jsonObject = JSONObject(jsonString)
                // uid = owner akun (database.json "id"), di-bake per-build.
                // "sha" dipertahankan sebagai fallback untuk APK lama.
                val uid = jsonObject.optString("uid", "").trim()
                if (uid.isNotEmpty()) uid
                else jsonObject.optString("sha", "UNKNOWN_OWNER").ifEmpty { "UNKNOWN_OWNER" }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error reading/parsing config_core.json", e)
            "UNKNOWN_OWNER"
        }

        return cachedOwnerUid!!
    }
}
