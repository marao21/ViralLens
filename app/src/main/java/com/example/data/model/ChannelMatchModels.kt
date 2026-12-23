package com.example.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class ChannelRawInfo(
    val channelId: String,
    val title: String,
    val handle: String = "",
    val description: String = "",
    val countryCode: String = "",
    val subscriberCount: Long = 0L,
    val thumbnailUrl: String = "",
    val recentVideoTitles: List<String> = emptyList(),
)

@Immutable
data class ChannelMatchProfile(
    val inputRaw: String,
    val channelId: String,
    val channelTitle: String,
    val channelHandle: String = "",
    val countryCode: String = "",
    val subscriberCount: Long = 0L,
    val thumbnailUrl: String = "",
    val detectedNiche: String = "",
    val primaryCategoryId: String = "0",
    val secondaryCategoryIds: List<String> = emptyList(),
    val searchKeywords: List<String> = emptyList(),
    val contentTone: String = "",
    val audienceProfile: String = "",
    val whyTheseMatch: String = "",
    val matchedAtMillis: Long = System.currentTimeMillis(),
) {
    val allCategoryIds: List<String>
        get() = (listOf(primaryCategoryId) + secondaryCategoryIds)
            .map { it.trim() }
            .filter { it.isNotBlank() && it != "0" }
            .distinct()
}

sealed interface ChannelIdentifier {
    data class Handle(val handle: String) : ChannelIdentifier
    data class ChannelId(val id: String) : ChannelIdentifier
    data class LegacyUsername(val username: String) : ChannelIdentifier
    data class SearchQuery(val query: String) : ChannelIdentifier
}

object YouTubeChannelParser {
    private val CHANNEL_ID_REGEX = Regex("""^(UC[a-zA-Z0-9_-]{22})$""")
    private val URL_CHANNEL_ID_REGEX = Regex("""youtube\.com/channel/(UC[a-zA-Z0-9_-]{22})""", RegexOption.IGNORE_CASE)
    private val URL_HANDLE_REGEX = Regex("""youtube\.com/@([a-zA-Z0-9._-]+)""", RegexOption.IGNORE_CASE)
    private val URL_USER_REGEX = Regex("""youtube\.com/user/([a-zA-Z0-9._-]+)""", RegexOption.IGNORE_CASE)
    private val URL_CUSTOM_REGEX = Regex("""youtube\.com/c/([a-zA-Z0-9._-]+)""", RegexOption.IGNORE_CASE)

    fun parse(rawInput: String): ChannelIdentifier? {
        val cleaned = rawInput.trim()
        if (cleaned.isBlank()) return null

        URL_CHANNEL_ID_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.let {
            return ChannelIdentifier.ChannelId(it)
        }
        URL_HANDLE_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.let {
            return ChannelIdentifier.Handle(it.removePrefix("@"))
        }
        URL_USER_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.let {
            return ChannelIdentifier.LegacyUsername(it)
        }
        URL_CUSTOM_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.let {
            return ChannelIdentifier.SearchQuery(it.replace('-', ' ').replace('_', ' '))
        }
        if (CHANNEL_ID_REGEX.matches(cleaned)) {
            return ChannelIdentifier.ChannelId(cleaned)
        }
        if (cleaned.startsWith("@") && cleaned.length >= 2) {
            return ChannelIdentifier.Handle(cleaned.removePrefix("@").substringBefore('/').substringBefore('?'))
        }
        return ChannelIdentifier.SearchQuery(cleaned)
    }
}
