package com.example.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class ShortClipSuggestion(
    val rank: Int,
    val startTimestamp: String,
    val endTimestamp: String,
    val durationSeconds: Int,
    val viralChancePercent: Int,
    val suggestedTitlePt: String,
    val hookOpeningPt: String,
    val whyItWorksPt: String,
    val editTipPt: String,
    val hashtags: List<String> = emptyList(),
) {
    val rangeLabel: String
        get() = "$startTimestamp → $endTimestamp (${durationSeconds}s)"

    val readyTagsLine: String
        get() = hashtags.take(3).joinToString(" ") { raw ->
            val clean = raw.trim().replace(" ", "")
            if (clean.startsWith("#")) clean else "#$clean"
        }

    fun toCopyText(): String = buildString {
        appendLine("Corte #$rank — $rangeLabel | Chance estimada: $viralChancePercent%")
        appendLine("Título do Short: $suggestedTitlePt")
        appendLine("Gancho (0–3s): $hookOpeningPt")
        appendLine("Por que funciona: $whyItWorksPt")
        appendLine("Edição (CapCut/VN): $editTipPt")
        if (readyTagsLine.isNotBlank()) append("Hashtags: $readyTagsLine")
    }.trim()
}

@Immutable
data class BestPostingSchedule(
    val shortsWindowsPt: List<String> = emptyList(),
    val longVideoWindowPt: String = "",
    val spacingTipPt: String = "",
    val basisNotePt: String = "",
) {
    val isPopulated: Boolean
        get() = shortsWindowsPt.isNotEmpty() || longVideoWindowPt.isNotBlank()
}

@Immutable
data class ShortsClipPlanReport(
    val videoId: String,
    val videoTitle: String,
    val videoDurationLabel: String,
    val totalDurationSeconds: Int,
    val thumbnailUrl: String = "",
    val viewCount: Long = 0L,
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val evidenceBasisLabel: String = "",
    val honestyNotePt: String = "",
    val detectedChaptersCount: Int = 0,
    val detectedCommentTimestampsCount: Int = 0,
    val clips: List<ShortClipSuggestion> = emptyList(),
    val postingSchedule: BestPostingSchedule = BestPostingSchedule(),
    val fromCache: Boolean = false,
    val generatedAtMillis: Long = System.currentTimeMillis(),
) {
    val isPopulated: Boolean
        get() = clips.isNotEmpty()

    fun toMarkdown(): String = buildString {
        appendLine("# CORTES_SHORTS.md — $videoTitle")
        appendLine()
        appendLine("## 1. Base da Análise")
        appendLine("- **Vídeo:** $videoTitle")
        appendLine("- **Duração total:** $videoDurationLabel")
        appendLine("- **Views / Likes / Comentários (API):** $viewCount / $likeCount / $commentCount")
        appendLine("- **Evidência usada:** $evidenceBasisLabel")
        if (honestyNotePt.isNotBlank()) appendLine("- **Nota de transparência:** $honestyNotePt")
        appendLine()
        appendLine("## 2. ${clips.size} Cortes Sugeridos para Shorts")
        clips.forEach { clip ->
            appendLine("### Corte #${clip.rank}: `${clip.startTimestamp}` → `${clip.endTimestamp}` (${clip.durationSeconds}s) — **${clip.viralChancePercent}% de chance**")
            appendLine("- **Título do Short:** ${clip.suggestedTitlePt}")
            appendLine("- **Abertura / Gancho (0–3s):** ${clip.hookOpeningPt}")
            appendLine("- **Por que este trecho funciona:** ${clip.whyItWorksPt}")
            appendLine("- **Dica de edição (CapCut/VN):** ${clip.editTipPt}")
            if (clip.readyTagsLine.isNotBlank()) appendLine("- **Hashtags:** ${clip.readyTagsLine}")
            appendLine()
        }
        if (postingSchedule.isPopulated) {
            appendLine("## 3. Melhores Horários para Postar (Horário de Brasília)")
            if (postingSchedule.longVideoWindowPt.isNotBlank()) {
                appendLine("- **Vídeo longo:** ${postingSchedule.longVideoWindowPt}")
            }
            if (postingSchedule.shortsWindowsPt.isNotEmpty()) {
                appendLine("- **Shorts:** ${postingSchedule.shortsWindowsPt.joinToString(" | ")}")
            }
            if (postingSchedule.spacingTipPt.isNotBlank()) {
                appendLine("- **Espaçamento entre cortes:** ${postingSchedule.spacingTipPt}")
            }
            if (postingSchedule.basisNotePt.isNotBlank()) {
                appendLine("- *Nota:* ${postingSchedule.basisNotePt}")
            }
            appendLine()
        }
        appendLine("> Dica: no YouTube Studio, conecte cada Short ao vídeo completo usando **“Vídeo relacionado”**.")
    }
}

object TimestampEvidenceExtractor {
    private val TIMESTAMP_LINE_REGEX = Regex("""\b(\d{1,2}:\d{2}(?::\d{2})?)\b\s*[-–—|]?\s*(.{0,80})""")

    fun extractChaptersFromDescription(description: String): List<String> {
        if (description.isBlank()) return emptyList()
        return description.lines().mapNotNull { line ->
            val clean = line.trim()
            val match = TIMESTAMP_LINE_REGEX.find(clean) ?: return@mapNotNull null
            val ts = match.groupValues[1]
            val rest = match.groupValues[2].trim()
            if (rest.length >= 2) "$ts $rest" else null
        }.take(20)
    }

    fun extractCommentTimestampHighlights(comments: List<VideoComment>): List<String> {
        if (comments.isEmpty()) return emptyList()
        return comments.mapNotNull { c ->
            val match = TIMESTAMP_LINE_REGEX.find(c.text) ?: return@mapNotNull null
            val snippet = c.text.replace("\n", " ").trim().take(120)
            "${match.groupValues[1]} (${c.likeCount} likes): $snippet"
        }.take(15)
    }

    fun parseTimestampToSeconds(raw: String): Int {
        val parts = raw.trim().split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60) + parts[1]
            3 -> (parts[0] * 3600) + (parts[1] * 60) + parts[2]
            else -> 0
        }.coerceAtLeast(0)
    }

    fun formatSecondsToMmSs(totalSec: Int): String {
        val safe = totalSec.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return if (hours > 0) {
            String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}
