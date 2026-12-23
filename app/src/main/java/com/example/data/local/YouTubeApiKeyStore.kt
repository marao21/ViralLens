package com.example.data.local

import android.content.Context

private const val PREFS_NAME = "virallens_youtube_key"
private const val KEY_CUSTOM_YOUTUBE_API = "custom_youtube_api_key"

class YouTubeApiKeyStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadCustomKey(): String =
        prefs.getString(KEY_CUSTOM_YOUTUBE_API, null)?.trim().orEmpty()

    fun saveCustomKey(apiKey: String) {
        val cleaned = apiKey.trim()
        if (cleaned.isEmpty()) {
            prefs.edit().remove(KEY_CUSTOM_YOUTUBE_API).apply()
        } else {
            prefs.edit().putString(KEY_CUSTOM_YOUTUBE_API, cleaned).apply()
        }
    }

    fun clearCustomKey() {
        prefs.edit().remove(KEY_CUSTOM_YOUTUBE_API).apply()
    }
}
