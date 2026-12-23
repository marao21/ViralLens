package com.example.data.local

import android.content.Context
import com.example.data.model.ChannelMatchProfile
import org.json.JSONArray
import org.json.JSONObject

private const val PREFS_NAME = "virallens_channel_match"
private const val KEY_ACTIVE_PROFILE = "active_channel_profile"

class ChannelProfileStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ChannelMatchProfile? {
        val raw = prefs.getString(KEY_ACTIVE_PROFILE, null) ?: return null
        return runCatching { decodeProfile(JSONObject(raw)) }.getOrNull()
    }

    fun save(profile: ChannelMatchProfile?) {
        if (profile == null) {
            prefs.edit().remove(KEY_ACTIVE_PROFILE).apply()
        } else {
            prefs.edit().putString(KEY_ACTIVE_PROFILE, encodeProfile(profile).toString()).apply()
        }
    }

    companion object {
        fun encodeProfile(profile: ChannelMatchProfile): JSONObject = JSONObject().apply {
            put("inputRaw", profile.inputRaw)
            put("channelId", profile.channelId)
            put("channelTitle", profile.channelTitle)
            put("channelHandle", profile.channelHandle)
            put("countryCode", profile.countryCode)
            put("subscriberCount", profile.subscriberCount)
            put("thumbnailUrl", profile.thumbnailUrl)
            put("detectedNiche", profile.detectedNiche)
            put("primaryCategoryId", profile.primaryCategoryId)
            put("secondaryCategoryIds", JSONArray(profile.secondaryCategoryIds))
            put("searchKeywords", JSONArray(profile.searchKeywords))
            put("contentTone", profile.contentTone)
            put("audienceProfile", profile.audienceProfile)
            put("whyTheseMatch", profile.whyTheseMatch)
            put("matchedAtMillis", profile.matchedAtMillis)
        }

        fun decodeProfile(obj: JSONObject): ChannelMatchProfile {
            val secArr = obj.optJSONArray("secondaryCategoryIds") ?: JSONArray()
            val kwArr = obj.optJSONArray("searchKeywords") ?: JSONArray()
            return ChannelMatchProfile(
                inputRaw = obj.optString("inputRaw", ""),
                channelId = obj.optString("channelId", ""),
                channelTitle = obj.optString("channelTitle", ""),
                channelHandle = obj.optString("channelHandle", ""),
                countryCode = obj.optString("countryCode", ""),
                subscriberCount = obj.optLong("subscriberCount", 0L),
                thumbnailUrl = obj.optString("thumbnailUrl", ""),
                detectedNiche = obj.optString("detectedNiche", ""),
                primaryCategoryId = obj.optString("primaryCategoryId", "0"),
                secondaryCategoryIds = (0 until secArr.length()).mapNotNull { secArr.optString(it).takeIf(String::isNotBlank) },
                searchKeywords = (0 until kwArr.length()).mapNotNull { kwArr.optString(it).takeIf(String::isNotBlank) },
                contentTone = obj.optString("contentTone", ""),
                audienceProfile = obj.optString("audienceProfile", ""),
                whyTheseMatch = obj.optString("whyTheseMatch", ""),
                matchedAtMillis = obj.optLong("matchedAtMillis", 0L),
            )
        }
    }
}
