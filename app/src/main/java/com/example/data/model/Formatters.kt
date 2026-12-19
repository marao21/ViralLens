package com.example.data.model

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object Formatters {
    private val ptBr = Locale("pt", "BR")

    fun compactNumber(value: Long): String {
        if (value <= 0L) return "—"
        return when {
            value >= 1_000_000_000L -> String.format(ptBr, "%.1fB", value / 1_000_000_000.0)
            value >= 1_000_000L -> String.format(ptBr, "%.1fM", value / 1_000_000.0)
            value >= 1_000L -> String.format(ptBr, "%.1fK", value / 1_000.0)
            else -> NumberFormat.getIntegerInstance(ptBr).format(value)
        }
    }

    fun compactVelocity(viewsPerHour: Long): String {
        if (viewsPerHour <= 0L) return ""
        return "${compactNumber(viewsPerHour)}/h"
    }

    fun percent(value: Double): String {
        if (value <= 0.0) return "—"
        return String.format(ptBr, "%.1f%%", value)
    }

    fun formatMultiplier(ratio: Double): String {
        if (ratio <= 0.0) return "—"
        return if (ratio >= 10.0) {
            String.format(ptBr, "%.0fx", ratio)
        } else {
            String.format(ptBr, "%.1fx", ratio)
        }
    }

    fun parseIsoDurationSeconds(iso: String): Int {
        if (iso.isBlank()) return 0
        val regex = Regex("""PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""")
        val match = regex.matchEntire(iso.trim()) ?: return 0
        val h = match.groupValues[1].toIntOrNull() ?: 0
        val m = match.groupValues[2].toIntOrNull() ?: 0
        val s = match.groupValues[3].toIntOrNull() ?: 0
        return h * 3600 + m * 60 + s
    }

    fun formatDuration(iso: String): String {
        val total = parseIsoDurationSeconds(iso)
        if (total <= 0) return ""
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%d:%02d", m, s)
        }
    }

    fun parseIsoMillis(iso: String): Long? {
        if (iso.isBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd",
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                return sdf.parse(iso.trim())?.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }

    fun hoursSinceIso(iso: String): Double {
        val millis = parseIsoMillis(iso) ?: return 24.0
        val diff = System.currentTimeMillis() - millis
        return (diff / 3_600_000.0).coerceAtLeast(0.5)
    }

    fun relativeTimePt(iso: String): String {
        val millis = parseIsoMillis(iso) ?: return ""
        val diffMs = System.currentTimeMillis() - millis
        val hours = diffMs / 3_600_000L
        val days = hours / 24L
        return when {
            hours < 1L -> "agora há pouco"
            hours < 24L -> "há ${hours}h"
            days == 1L -> "ontem"
            days < 30L -> "há $days dias"
            days < 365L -> "há ${days / 30L} meses"
            else -> "há ${days / 365L} anos"
        }
    }

    fun relativeDateFromMillis(millis: Long): String {
        val diff = abs(System.currentTimeMillis() - millis)
        val minutes = diff / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            minutes < 2L -> "agora"
            minutes < 60L -> "há ${minutes} min"
            hours < 24L -> "há ${hours}h"
            days == 1L -> "ontem"
            else -> "há $days dias"
        }
    }
}
