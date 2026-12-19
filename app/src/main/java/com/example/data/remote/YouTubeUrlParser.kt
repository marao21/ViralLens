package com.example.data.remote

object YouTubeUrlParser {
    private val patterns = listOf(
        Regex("""(?:https?://)?(?:www\.|m\.)?youtube\.com/watch\?(?:[^&\s#]*&)*v=([a-zA-Z0-9_-]{11})"""),
        Regex("""(?:https?://)?youtu\.be/([a-zA-Z0-9_-]{11})"""),
        Regex("""(?:https?://)?(?:www\.|m\.)?youtube\.com/shorts/([a-zA-Z0-9_-]{11})"""),
        Regex("""(?:https?://)?(?:www\.|m\.)?youtube\.com/live/([a-zA-Z0-9_-]{11})"""),
        Regex("""(?:https?://)?(?:www\.|m\.)?youtube\.com/embed/([a-zA-Z0-9_-]{11})"""),
        Regex("""^[a-zA-Z0-9_-]{11}$"""),
    )

    fun extractVideoId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        for (regex in patterns) {
            val match = regex.find(trimmed)
            if (match != null) {
                return if (match.groupValues.size > 1 && match.groupValues[1].length == 11) {
                    match.groupValues[1]
                } else if (match.value.length == 11) {
                    match.value
                } else {
                    null
                }
            }
        }
        return null
    }

    fun extractUrlFromSharedText(text: String): String? {
        val id = extractVideoId(text) ?: return null
        return "https://www.youtube.com/watch?v=$id"
    }
}
