package com.example.data.model

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import java.util.Locale
import kotlin.math.roundToInt

@Immutable
data class ChannelBrandKit(
    val channelName: String = "",
    val niche: String = "",
    val visualStyleLock: String = "",
    val colorPalette: String = "",
    val voiceTone: String = "",
    val masterCharactersPrompt: String = "",
    val endScreenSignature: String = "",
    val updatedAtMillis: Long = 0L,
) {
    val isConfigured: Boolean
        get() = channelName.isNotBlank() ||
            visualStyleLock.isNotBlank() ||
            masterCharactersPrompt.isNotBlank() ||
            voiceTone.isNotBlank()

    fun toMasterPromptSummary(): String = buildString {
        if (channelName.isNotBlank()) append("Canal: $channelName. ")
        if (niche.isNotBlank()) append("Nicho: $niche. ")
        if (visualStyleLock.isNotBlank()) append("Estilo visual fixo: $visualStyleLock. ")
        if (colorPalette.isNotBlank()) append("Paleta: $colorPalette. ")
        if (voiceTone.isNotBlank()) append("Tom de voz/narração: $voiceTone. ")
        if (masterCharactersPrompt.isNotBlank()) append("Personagens fixos (consistência): $masterCharactersPrompt. ")
    }.trim()
}

@Immutable
data class StudioActionItem(
    val priority: String = "MÉDIA",
    val area: String = "",
    val finding: String = "",
    val nextVideoChange: String = "",
    val expectedImpact: String = "",
)

@Immutable
data class StudioScreenshotReport(
    val screenshotCount: Int = 1,
    val detectedMetricsSummary: String = "",
    val bottleneckLabel: String = "",
    val dropOffTimestamp: String = "",
    val overallScore: Int = 0,
    val verdictLabel: String = "",
    val honestDiagnosis: String = "",
    val whatIsWorking: List<String> = emptyList(),
    val actionPlan: List<StudioActionItem> = emptyList(),
    val retitleSuggestion: String = "",
    val newCoverAngleSuggestion: String = "",
    val generatedAtMillis: Long = System.currentTimeMillis(),
) {
    val isPopulated: Boolean
        get() = verdictLabel.isNotBlank() && overallScore > 0

    fun toNextVideoMarkdown(): String = buildString {
        appendLine("# PLANO_PROXIMO_VIDEO.md — Diagnóstico do YouTube Studio")
        appendLine()
        appendLine("> Cole ou anexe este arquivo no **Claude, ChatGPT ou Gemini** para corrigir o gargalo real encontrado nos seus prints do YouTube Studio.")
        appendLine()
        appendLine("## 1. Leitura Real dos Prints")
        appendLine("- **Prints analisados:** $screenshotCount")
        if (detectedMetricsSummary.isNotBlank()) {
            appendLine("- **Métricas identificadas:** $detectedMetricsSummary")
        }
        appendLine("- **Gargalo principal:** **$bottleneckLabel**")
        if (dropOffTimestamp.isNotBlank()) {
            appendLine("- **Ponto crítico de queda na retenção:** `$dropOffTimestamp`")
        }
        appendLine("- **Nota geral:** **${overallScore}/100** ($verdictLabel)")
        if (honestDiagnosis.isNotBlank()) {
            appendLine("- **Diagnóstico honesto:** $honestDiagnosis")
        }
        appendLine()
        if (whatIsWorking.isNotEmpty()) {
            appendLine("## 2. O que MANTER (Já deu certo)")
            whatIsWorking.forEach { appendLine("- $it") }
            appendLine()
        }
        appendLine("## 3. O que Corrigir no Próximo Vídeo")
        actionPlan.forEachIndexed { i, item ->
            appendLine("${i + 1}. **${item.area} (Prioridade ${item.priority}${if (item.expectedImpact.isNotBlank()) " • ${item.expectedImpact}" else ""})**")
            if (item.finding.isNotBlank()) appendLine("   - **O que o print mostrou:** ${item.finding}")
            if (item.nextVideoChange.isNotBlank()) appendLine("   - **O que fazer diferente:** ${item.nextVideoChange}")
        }
        appendLine()
        if (retitleSuggestion.isNotBlank() || newCoverAngleSuggestion.isNotBlank()) {
            appendLine("## 4. Sugestões Imediatas para Testar")
            if (retitleSuggestion.isNotBlank()) appendLine("- **Novo título sugerido:** $retitleSuggestion")
            if (newCoverAngleSuggestion.isNotBlank()) appendLine("- **Novo ângulo de capa:** $newCoverAngleSuggestion")
            appendLine()
        }
        appendLine("## 5. Pedido à IA")
        appendLine("Com base neste diagnóstico real do meu YouTube Studio, monte o plano completo do próximo vídeo atacando diretamente o gargalo **$bottleneckLabel** (título, conceito de capa 16:9, gancho dos primeiros 15s e estrutura de retenção).")
    }
}

@Immutable
data class AbThumbnailSlot(
    val uriString: String,
    val displayName: String,
    val bitmap: Bitmap,
)

@Immutable
data class ThumbnailAbTestReport(
    val winnerLabel: String = "",
    val titleA: String = "",
    val titleB: String = "",
    val scoreA: Int = 0,
    val scoreB: Int = 0,
    val predictedCtrEdge: String = "",
    val summary: String = "",
    val whyWinnerWins: List<String> = emptyList(),
    val winnerTweaks: List<String> = emptyList(),
    val loserMistakes: List<String> = emptyList(),
    val generatedAtMillis: Long = System.currentTimeMillis(),
) {
    val isPopulated: Boolean
        get() = winnerLabel.isNotBlank() && (scoreA > 0 || scoreB > 0)
}

@Immutable
data class HookVariant(
    val style: String = "",
    val scriptPt: String = "",
) {
    val wordCount: Int
        get() = scriptPt.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    val estimatedSeconds: Int
        get() = (wordCount / 2.55).roundToInt().coerceAtLeast(if (wordCount > 0) 1 else 0)
}

@Immutable
data class OpenLoopPoint(
    val timestamp: String = "",
    val openQuestionPt: String = "",
    val payoffHintPt: String = "",
)

@Immutable
data class ChapterLine(
    val timestamp: String = "00:00",
    val titlePt: String = "",
)

object ChannelMentionHelper {
    private val SPLIT_REGEX = Regex("[,;\\s\\n]+")
    private val CLEAN_HANDLE_REGEX = Regex("[^A-Za-z0-9_.-]")
    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

    fun parseMentions(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val seen = LinkedHashSet<String>()
        raw.split(SPLIT_REGEX).forEach { token ->
            val trimmed = token.trim().trimEnd('.', ',', ';', ':', ')', ']')
            if (trimmed.isBlank()) return@forEach
            val body = trimmed.removePrefix("@").trim()
            val clean = CLEAN_HANDLE_REGEX.replace(normalizeAscii(body), "")
            if (clean.length >= 2) {
                val handle = "@$clean"
                if (seen.none { it.equals(handle, ignoreCase = true) }) {
                    seen.add(handle)
                }
            }
        }
        return seen.toList()
    }

    fun suggestHandleFromChannelName(channelTitle: String): String {
        val normalized = normalizeAscii(channelTitle).replace(" ", "")
        val clean = CLEAN_HANDLE_REGEX.replace(normalized, "").take(30)
        return if (clean.length >= 2) "@$clean" else ""
    }

    fun formatCreditsSection(mentions: List<String>, notePt: String = ""): String = buildString {
        val cleanMentions = parseMentions(mentions.joinToString(" "))
        val cleanNote = notePt.trim()
        if (cleanMentions.isEmpty() && cleanNote.isBlank()) return@buildString
        appendLine("Créditos / Canais mencionados:")
        if (cleanNote.isNotBlank()) {
            val missing = cleanMentions.filter { m -> !cleanNote.contains(m, ignoreCase = true) }
            if (missing.isNotEmpty()) {
                appendLine("$cleanNote ${missing.joinToString(" ")}")
            } else {
                appendLine(cleanNote)
            }
        } else {
            appendLine("Trechos, referências ou inspiração: ${cleanMentions.joinToString(" ")}")
        }
    }.trim()

    fun formatCommaSeparatedTags(tags: List<String>, maxChars: Int = 500): String {
        val seen = LinkedHashSet<String>()
        tags.forEach { raw ->
            raw.split(",", ";", "\n").forEach { part ->
                val clean = part.trim().removePrefix("#").trim().replace(Regex("\\s+"), " ")
                if (clean.length >= 2 && seen.none { it.equals(clean, ignoreCase = true) }) {
                    seen.add(clean)
                }
            }
        }
        val kept = mutableListOf<String>()
        var currentLen = 0
        for (tag in seen) {
            val extra = if (kept.isEmpty()) tag.length else tag.length + 2
            if (currentLen + extra > maxChars) break
            kept.add(tag)
            currentLen += extra
        }
        return kept.joinToString(", ")
    }

    private fun normalizeAscii(input: String): String {
        val decomposed = java.text.Normalizer.normalize(input, java.text.Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(decomposed, "")
    }
}

@Immutable
data class PublishKitPack(
    val seoDescriptionPt: String = "",
    val creditsNotePt: String = "",
    val mentionedChannels: List<String> = emptyList(),
    val chapters: List<ChapterLine> = emptyList(),
    val hashtags: List<String> = emptyList(),
    val videoTags: List<String> = emptyList(),
    val pinnedCommentPt: String = "",
    val endScreenHookPt: String = "",
    val nextEpisodeIdeaPt: String = "",
    val hookVariants: List<HookVariant> = emptyList(),
    val openLoops: List<OpenLoopPoint> = emptyList(),
    val generatedAtMillis: Long = 0L,
) {
    val isPopulated: Boolean
        get() = seoDescriptionPt.isNotBlank() ||
            chapters.isNotEmpty() ||
            hookVariants.isNotEmpty() ||
            openLoops.isNotEmpty()

    fun formattedDescriptionBlock(extraMentions: List<String> = emptyList()): String = buildString {
        if (seoDescriptionPt.isNotBlank()) {
            appendLine(seoDescriptionPt.trim())
            appendLine()
        }
        val mergedMentions = ChannelMentionHelper.parseMentions(
            (mentionedChannels + extraMentions).joinToString(" ")
        )
        val creditsBlock = ChannelMentionHelper.formatCreditsSection(
            mentions = mergedMentions,
            notePt = creditsNotePt,
        )
        if (creditsBlock.isNotBlank()) {
            appendLine(creditsBlock)
            appendLine()
        }
        if (chapters.isNotEmpty()) {
            appendLine("Capítulos:")
            chapters.forEach { appendLine("${it.timestamp} ${it.titlePt}") }
            appendLine()
        }
        val cleanTags = hashtags.take(3).map { tag ->
            val t = tag.trim().replace(" ", "")
            if (t.startsWith("#")) t else "#$t"
        }
        if (cleanTags.isNotEmpty()) {
            append(cleanTags.joinToString(" "))
        }
    }.trim()

    val commaSeparatedTags: String
        get() = ChannelMentionHelper.formatCommaSeparatedTags(videoTags)

    fun toPublishKitMarkdown(videoTitle: String): String = buildString {
        appendLine("# KIT_PUBLICACAO.md — $videoTitle")
        appendLine()
        appendLine("## 1. Descrição Pronta para Colar no YouTube Studio")
        appendLine("```text")
        appendLine(formattedDescriptionBlock())
        appendLine("```")
        appendLine()
        if (commaSeparatedTags.isNotBlank()) {
            appendLine("## 1B. Tags Separadas por Vírgula (${commaSeparatedTags.length}/500 caracteres)")
            appendLine("```text")
            appendLine(commaSeparatedTags)
            appendLine("```")
            appendLine()
        }
        if (pinnedCommentPt.isNotBlank()) {
            appendLine("## 2. Comentário Fixado (Gera Respostas)")
            appendLine("> $pinnedCommentPt")
            appendLine()
        }
        if (endScreenHookPt.isNotBlank() || nextEpisodeIdeaPt.isNotBlank()) {
            appendLine("## 3. Gancho da Tela Final (Aumenta Tempo de Sessão)")
            if (endScreenHookPt.isNotBlank()) appendLine("- **Fala final (10–15s):** \"$endScreenHookPt\"")
            if (nextEpisodeIdeaPt.isNotBlank()) appendLine("- **Próximo episódio sugerido:** $nextEpisodeIdeaPt")
            appendLine()
        }
        if (hookVariants.isNotEmpty()) {
            appendLine("## 4. 3 Variações de Gancho (0–15 segundos)")
            hookVariants.forEach { h ->
                appendLine("- **${h.style}** (${h.wordCount} palavras • ~${h.estimatedSeconds}s):")
                appendLine("  > ${h.scriptPt}")
            }
            appendLine()
        }
        if (openLoops.isNotEmpty()) {
            appendLine("## 5. Mapa de Open Loops (Segura a Retenção no Meio)")
            openLoops.forEach { loop ->
                appendLine("- **`${loop.timestamp}`** — Abrir tensão: *${loop.openQuestionPt}* (Pagar em: ${loop.payoffHintPt})")
            }
        }
    }

    fun toSrtCaptions(productionScenes: List<ProductionScene>): String {
        val sb = StringBuilder()
        if (productionScenes.isNotEmpty()) {
            productionScenes.forEachIndexed { index, scene ->
                val parts = scene.timeRange.split("–", "-", "—").map { it.trim() }
                val startSrt = mmSsToSrt(parts.getOrNull(0) ?: "00:00")
                val endSrt = mmSsToSrt(parts.getOrNull(1) ?: addSecondsMmSs(parts.getOrNull(0) ?: "00:00", 12))
                sb.appendLine(index + 1)
                sb.appendLine("$startSrt --> $endSrt")
                sb.appendLine(scene.voiceScriptPt.trim().ifBlank { scene.onScreenText.trim() })
                sb.appendLine()
            }
        } else {
            // Build starter SRT from chapters & first hook variant
            val firstHook = hookVariants.firstOrNull()?.scriptPt.orEmpty()
            var idx = 1
            if (firstHook.isNotBlank()) {
                sb.appendLine(idx++)
                sb.appendLine("00:00:00,000 --> 00:00:15,000")
                sb.appendLine(firstHook.trim())
                sb.appendLine()
            }
            chapters.forEachIndexed { cIdx, ch ->
                val start = mmSsToSrt(ch.timestamp)
                val end = mmSsToSrt(chapters.getOrNull(cIdx + 1)?.timestamp ?: addSecondsMmSs(ch.timestamp, 45))
                sb.appendLine(idx++)
                sb.appendLine("$start --> $end")
                sb.appendLine(ch.titlePt.trim())
                sb.appendLine()
            }
        }
        return sb.toString().trim() + "\n"
    }

    private fun mmSsToSrt(raw: String): String {
        val clean = raw.trim()
        val parts = clean.split(":").mapNotNull { it.toIntOrNull() }
        val (h, m, s) = when (parts.size) {
            3 -> Triple(parts[0], parts[1], parts[2])
            2 -> Triple(0, parts[0], parts[1])
            else -> Triple(0, 0, 0)
        }
        return String.format(Locale.US, "%02d:%02d:%02d,000", h, m, s)
    }

    private fun addSecondsMmSs(raw: String, addSec: Int): String {
        val parts = raw.trim().split(":").mapNotNull { it.toIntOrNull() }
        val total = when (parts.size) {
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            2 -> parts[0] * 60 + parts[1]
            else -> 0
        } + addSec
        return String.format(Locale.US, "%02d:%02d", total / 60, total % 60)
    }
}

object HookTimingValidator {
    private val FILLER_PATTERNS = listOf(
        "oi gente",
        "olá pessoal",
        "ola pessoal",
        "fala galera",
        "bem-vindo",
        "bem vindo",
        "meu nome é",
        "hoje vamos falar",
        "nesse vídeo vamos",
        "nesse video vamos",
        "antes de começar",
        "antes de comecar",
        "já deixa o like",
        "ja deixa o like",
        "se inscreve",
    )

    data class Result(
        val wordCount: Int,
        val estimatedSeconds: Int,
        val detectedFillers: List<String>,
        val verdict: String,
    ) {
        val isIdeal: Boolean
            get() = wordCount in 18..42 && detectedFillers.isEmpty()
    }

    fun evaluate(hookText: String): Result {
        val clean = hookText.trim()
        if (clean.isBlank()) {
            return Result(0, 0, emptyList(), "Escreva seu gancho (ideal: 25–40 palavras / até 15s)")
        }
        val words = clean.split(Regex("\\s+")).count { it.isNotBlank() }
        val estSec = (words / 2.55).roundToInt().coerceAtLeast(1)
        val lower = clean.lowercase()
        val fillers = FILLER_PATTERNS.filter { it in lower }
        val verdict = when {
            fillers.isNotEmpty() -> "Cuidado: abertura com enrolação (${fillers.first()})"
            words > 48 -> "Longo demais (~${estSec}s) — corte para até 40 palavras"
            words < 14 -> "Curto demais (~${estSec}s) — faltando tensão/promessa"
            else -> "Tempo ótimo (~${estSec}s • ritmo direto!)"
        }
        return Result(words, estSec, fillers, verdict)
    }
}
