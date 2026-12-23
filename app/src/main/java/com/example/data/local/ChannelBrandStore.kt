package com.example.data.local

import android.content.Context
import com.example.data.model.ChannelBrandKit
import org.json.JSONObject

private const val PREFS_NAME = "virallens_channel_brand_kit"
private const val KEY_BRAND_KIT = "channel_brand_kit_json"

class ChannelBrandStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ChannelBrandKit {
        val raw = prefs.getString(KEY_BRAND_KIT, null) ?: return ChannelBrandKit()
        return runCatching {
            val obj = JSONObject(raw)
            ChannelBrandKit(
                channelName = obj.optString("channelName", ""),
                niche = obj.optString("niche", ""),
                visualStyleLock = obj.optString("visualStyleLock", ""),
                colorPalette = obj.optString("colorPalette", ""),
                voiceTone = obj.optString("voiceTone", ""),
                masterCharactersPrompt = obj.optString("masterCharactersPrompt", ""),
                endScreenSignature = obj.optString("endScreenSignature", ""),
                updatedAtMillis = obj.optLong("updatedAtMillis", 0L),
            )
        }.getOrDefault(ChannelBrandKit())
    }

    fun save(kit: ChannelBrandKit) {
        val updated = kit.copy(updatedAtMillis = System.currentTimeMillis())
        val obj = JSONObject().apply {
            put("channelName", updated.channelName)
            put("niche", updated.niche)
            put("visualStyleLock", updated.visualStyleLock)
            put("colorPalette", updated.colorPalette)
            put("voiceTone", updated.voiceTone)
            put("masterCharactersPrompt", updated.masterCharactersPrompt)
            put("endScreenSignature", updated.endScreenSignature)
            put("updatedAtMillis", updated.updatedAtMillis)
        }
        prefs.edit().putString(KEY_BRAND_KIT, obj.toString()).apply()
    }
}
