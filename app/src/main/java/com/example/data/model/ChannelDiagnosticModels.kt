package com.example.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class ChannelUploadedVideoSnapshot(
    val videoId: String,
    val title: String,
    val viewCount: Long = 0L,
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val durationSeconds: Int = 0,
    val publishedAtIso: String = "",
    val thumbnailUrl: String = "",
    val tagsCount: Int = 0,
    val descriptionLength: Int = 0,
) {
    val isShort: Boolean
        get() = durationSeconds in 1..60

    val engagementPercent: Double
        get() = if (viewCount > 0L) {
            ((likeCount + commentCount).toDouble() / viewCount.toDouble()) * 100.0
        } else {
            0.0
        }

    val durationLabel: String
        get() {
            if (durationSeconds <= 0) return "—"
            val m = durationSeconds / 60
            val s = durationSeconds % 60
            return String.format(java.util.Locale.US, "%02d:%02d", m, s)
        }
}

@Immutable
data class ChannelDiagnosticSnapshot(
    val channelId: String,
    val title: String,
    val handle: String = "",
    val description: String = "",
    val countryCode: String = "",
    val subscriberCount: Long = 0L,
    val totalViewCount: Long = 0L,
    val totalVideoCount: Long = 0L,
    val thumbnailUrl: String = "",
    val recentVideos: List<ChannelUploadedVideoSnapshot> = emptyList(),
) {
    val shortsVideos: List<ChannelUploadedVideoSnapshot>
        get() = recentVideos.filter { it.isShort }

    val longVideos: List<ChannelUploadedVideoSnapshot>
        get() = recentVideos.filter { !it.isShort && it.durationSeconds > 60 }

    val shortsCount: Int get() = shortsVideos.size
    val longCount: Int get() = longVideos.size

    val avgShortsViews: Long
        get() = if (shortsVideos.isEmpty()) 0L else shortsVideos.sumOf { it.viewCount } / shortsVideos.size

    val avgLongViews: Long
        get() = if (longVideos.isEmpty()) 0L else longVideos.sumOf { it.viewCount } / longVideos.size

    val avgEngagementPercent: Double
        get() = if (recentVideos.isEmpty()) {
            0.0
        } else {
            recentVideos.map { it.engagementPercent }.average()
        }

    val missingDescriptionCount: Int
        get() = recentVideos.count { it.descriptionLength < 40 }

    val missingTagsCount: Int
        get() = recentVideos.count { it.tagsCount == 0 }

    val bestVideo: ChannelUploadedVideoSnapshot?
        get() = recentVideos.maxByOrNull { it.viewCount }

    val weakestVideo: ChannelUploadedVideoSnapshot?
        get() = recentVideos.minByOrNull { it.viewCount }
}

@Immutable
data class ChannelDiagnosticIssue(
    val area: String = "",
    val severity: String = "MÉDIA",
    val problemPt: String = "",
    val fixPt: String = "",
)

@Immutable
data class ChannelDiagnosticReport(
    val snapshot: ChannelDiagnosticSnapshot,
    val healthScore: Int = 0,
    val verdictLabel: String = "",
    val honestSummaryPt: String = "",
    val formatStrategyVerdict: String = "",
    val formatStrategyReasonPt: String = "",
    val whatIsWorking: List<String> = emptyList(),
    val criticalIssues: List<ChannelDiagnosticIssue> = emptyList(),
    val next7DaysPlan: List<String> = emptyList(),
    val suggestedChannelDescriptionPt: String = "",
    val suggestedChannelKeywords: List<String> = emptyList(),
    val analyzedAtMillis: Long = System.currentTimeMillis(),
) {
    val isPopulated: Boolean
        get() = verdictLabel.isNotBlank() && healthScore > 0

    val commaSeparatedKeywords: String
        get() = ChannelMentionHelper.formatCommaSeparatedTags(suggestedChannelKeywords, maxChars = 500)

    fun toDiagnosticMarkdown(): String = buildString {
        appendLine("# DIAGNOSTICO_CANAL.md — ${snapshot.title}")
        appendLine()
        appendLine("## 1. Dados Reais do Canal")
        appendLine("- **Canal:** ${snapshot.title} ${if (snapshot.handle.isNotBlank()) "(@${snapshot.handle.removePrefix("@")})" else ""}")
        appendLine("- **Inscritos:** ${snapshot.subscriberCount}")
        appendLine("- **Visualizações totais:** ${snapshot.totalViewCount}")
        appendLine("- **Total de vídeos:** ${snapshot.totalVideoCount}")
        appendLine("- **Amostra recente analisada:** ${snapshot.recentVideos.size} vídeos (${snapshot.shortsCount} Shorts / ${snapshot.longCount} Longos)")
        appendLine("- **Média Shorts:** ${snapshot.avgShortsViews} views | **Média Longos:** ${snapshot.avgLongViews} views")
        appendLine()
        appendLine("## 2. Diagnóstico Geral")
        appendLine("- **Nota de saúde do canal:** **$healthScore/100** ($verdictLabel)")
        if (honestSummaryPt.isNotBlank()) appendLine("- **Resumo honesto:** $honestSummaryPt")
        if (formatStrategyVerdict.isNotBlank()) {
            appendLine("- **Estratégia recomendada:** **$formatStrategyVerdict** — $formatStrategyReasonPt")
        }
        appendLine()
        if (whatIsWorking.isNotEmpty()) {
            appendLine("## 3. O que Já Está Funcionando")
            whatIsWorking.forEach { appendLine("- $it") }
            appendLine()
        }
        if (criticalIssues.isNotEmpty()) {
            appendLine("## 4. O que Está Errado e Como Corrigir")
            criticalIssues.forEachIndexed { idx, issue ->
                appendLine("${idx + 1}. **[${issue.severity}] ${issue.area}**")
                appendLine("   - **Problema:** ${issue.problemPt}")
                appendLine("   - **Como corrigir:** ${issue.fixPt}")
            }
            appendLine()
        }
        if (next7DaysPlan.isNotEmpty()) {
            appendLine("## 5. Plano dos Próximos 7 Dias")
            next7DaysPlan.forEachIndexed { idx, step ->
                appendLine("${idx + 1}. $step")
            }
            appendLine()
        }
        if (suggestedChannelDescriptionPt.isNotBlank()) {
            appendLine("## 6. Descrição Sugerida para o Canal")
            appendLine("```text")
            appendLine(suggestedChannelDescriptionPt.trim())
            appendLine("```")
            appendLine()
        }
        if (commaSeparatedKeywords.isNotBlank()) {
            appendLine("## 7. Palavras-chave do Canal (com vírgula)")
            appendLine("```text")
            appendLine(commaSeparatedKeywords)
            appendLine("```")
        }
    }
}
