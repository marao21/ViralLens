package com.example.data.model

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable

@Immutable
data class VideoTimestampFix(
    val timestamp: String = "",
    val priority: String = "MÉDIA",
    val area: String = "",
    val problem: String = "",
    val howToFix: String = "",
    val estimatedGain: String = "",
)

@Immutable
data class UploadedVideoMetadata(
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val hasAudio: Boolean,
    val previewThumbnail: Bitmap? = null,
    val detectedContainer: String = "",
    val detectedCodec: String = "",
    val metadataDecoded: Boolean = true,
    val decodedByVlc: Boolean = false,
    val compatibilityNote: String = "",
) {
    val fileSizeMb: Double get() = fileSizeBytes / (1024.0 * 1024.0)

    val fileSizeLabel: String
        get() = if (fileSizeBytes <= 0L) {
            "—"
        } else {
            String.format(java.util.Locale.US, "%.1f MB", fileSizeMb)
        }

    val durationLabel: String
        get() {
            if (durationMs <= 0L) return "—"
            val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
        }

    val resolutionLabel: String
        get() = if (width > 0 && height > 0) "${width}x${height}" else "—"

    val aspectLabel: String
        get() {
            if (width <= 0 || height <= 0) return if (!metadataDecoded) "Codec não nativo" else "—"
            val ratio = width.toFloat() / height.toFloat()
            return when {
                ratio < 0.72f -> "9:16 (Vertical)"
                ratio > 1.35f -> "16:9 (Horizontal)"
                else -> "1:1 (Quadrado)"
            }
        }

    val formatBadgeLabel: String
        get() = listOf(detectedContainer, detectedCodec)
            .filter { it.isNotBlank() }
            .joinToString(" • ")

    val usesFullVideoMode: Boolean
        get() = fileSizeBytes in 1L..MAX_INLINE_VIDEO_BYTES

    companion object {
        // Keep well below Gemini's 20 MB inline payload limit (Base64 adds ~33% overhead)
        const val MAX_INLINE_VIDEO_BYTES: Long = 14L * 1024L * 1024L
    }
}

@Immutable
data class UploadedVideoAuditReport(
    val fileName: String = "",
    val durationLabel: String = "",
    val resolutionLabel: String = "",
    val aspectLabel: String = "",
    val fileSizeLabel: String = "",
    val analysisModeLabel: String = "",
    val analyzedAgainstRefTitle: String = "",
    val detectedTopic: String = "",
    val hookObservation: String = "",
    val viralChancePercent: Int = 0,
    val verdictLabel: String = "",
    val honestSummary: String = "",
    val hookScore: Int = 0,
    val pacingScore: Int = 0,
    val visualAudioScore: Int = 0,
    val promiseClarityScore: Int = 0,
    val whatIsWorking: List<String> = emptyList(),
    val timestampedFixes: List<VideoTimestampFix> = emptyList(),
    val improvedTitleSuggestion: String = "",
    val improvedHookSuggestion: String = "",
    val readyYoutubeDescription: String = "",
    val suggestedHashtags: List<String> = emptyList(),
    val videoTags: List<String> = emptyList(),
    val creditedChannels: List<String> = emptyList(),
    val publishChecklist: List<String> = emptyList(),
    val generatedAtMillis: Long = System.currentTimeMillis(),
    val fromCache: Boolean = false,
) {
    val isPopulated: Boolean
        get() = verdictLabel.isNotBlank() && viralChancePercent > 0

    val commaSeparatedTags: String
        get() = ChannelMentionHelper.formatCommaSeparatedTags(videoTags)

    fun formattedYoutubeDescription(extraMentions: List<String> = emptyList()): String = buildString {
        if (readyYoutubeDescription.isNotBlank()) {
            appendLine(readyYoutubeDescription.trim())
            appendLine()
        }
        val mergedMentions = ChannelMentionHelper.parseMentions(
            (creditedChannels + extraMentions).joinToString(" ")
        )
        val creditsBlock = ChannelMentionHelper.formatCreditsSection(mentions = mergedMentions)
        if (creditsBlock.isNotBlank()) {
            appendLine(creditsBlock)
            appendLine()
        }
        val cleanTags = suggestedHashtags.take(3).map { tag ->
            val t = tag.trim().replace(" ", "")
            if (t.startsWith("#")) t else "#$t"
        }
        if (cleanTags.isNotEmpty()) {
            append(cleanTags.joinToString(" "))
        }
    }.trim()

    val isReadyToPost: Boolean
        get() = viralChancePercent >= 65

    val isQuickTweak: Boolean
        get() = viralChancePercent in 48..64

    val publishDecisionTitle: String
        get() = when {
            isReadyToPost -> "PODE POSTAR ASSIM"
            isQuickTweak -> "AJUSTE RÁPIDO — NÃO REFAÇA DO ZERO"
            else -> "REFAZER ANTES DE POSTAR"
        }

    val publishDecisionSubtitle: String
        get() = when {
            isReadyToPost -> "Vídeo com bom potencial de viralizar ($viralChancePercent%). Os ajustes abaixo são opcionais — não perca tempo refazendo o vídeo."
            isQuickTweak -> "A base está boa ($viralChancePercent%). Faça apenas os ajustes rápidos no título, gancho ou edição antes de subir."
            else -> "Há pontos críticos travando a retenção ($viralChancePercent%). Vale corrigir antes de publicar para não desperdiçar o vídeo."
        }

    fun toCorrectionPromptMarkdown(): String = buildString {
        appendLine("# CORRECAO_VIDEO.md — Plano Completo de Correção com IA")
        appendLine()
        appendLine("> Cole ou anexe este arquivo no **Claude, ChatGPT ou Gemini** (ou junto ao seu `VIDEO.md`) para receber o roteiro, cortes, textos na tela e prompts de cena **já corrigidos**.")
        appendLine()
        appendLine("## 1. Instrução Mestre para a IA")
        appendLine("Você é um diretor criativo e editor sênior de retenção para YouTube (especialista em canais novos/pequenos).")
        appendLine("Com base no diagnóstico real abaixo, **reescreva e corrija TUDO o que precisa mudar neste vídeo**, mantendo exatamente o que já está funcionando.")
        appendLine("Para cada correção, entregue:")
        appendLine("1. O **texto/fala exata corrigida** em Português do Brasil (pronta para gravar ou gerar áudio).")
        appendLine("2. A **instrução exata de edição** no CapCut/VN (corte, zoom, B-roll, legenda, SFX, ritmo).")
        appendLine("3. Se houver falha visual, entregue o **prompt de imagem/cena em inglês** pronto para gerar a substituição.")
        appendLine("4. Ao final, entregue uma **timeline resumida do vídeo corrigido** do segundo `00:00` até o final.")
        appendLine()
        appendLine("## 2. Dados Reais do Vídeo Analisado")
        appendLine("- **Arquivo:** ${fileName.ifBlank { "video.mp4" }}")
        appendLine("- **Duração:** ${durationLabel.ifBlank { "—" }}")
        appendLine("- **Resolução / Formato:** ${resolutionLabel.ifBlank { "—" }} (${aspectLabel.ifBlank { "—" }})")
        appendLine("- **Tamanho:** ${fileSizeLabel.ifBlank { "—" }}")
        appendLine("- **Modo de leitura:** ${analysisModeLabel.ifBlank { "—" }}")
        if (analyzedAgainstRefTitle.isNotBlank()) {
            appendLine("- **Comparado com vídeo viral de referência:** $analyzedAgainstRefTitle")
        }
        if (detectedTopic.isNotBlank()) {
            appendLine("- **Tema identificado:** $detectedTopic")
        }
        appendLine()
        appendLine("## 3. Diagnóstico Atual")
        appendLine("- **Chance plausível de viralizar:** **${viralChancePercent}%** ($verdictLabel)")
        if (honestSummary.isNotBlank()) {
            appendLine("- **Resumo honesto:** $honestSummary")
        }
        appendLine("- **Notas por pilar (0–100):** Gancho 0–15s: `$hookScore` | Ritmo & Edição: `$pacingScore` | Visual & Áudio: `$visualAudioScore` | Clareza: `$promiseClarityScore`")
        if (hookObservation.isNotBlank()) {
            appendLine("- **O que acontece nos primeiros 0–15s:** $hookObservation")
        }
        appendLine()
        if (whatIsWorking.isNotEmpty()) {
            appendLine("## 4. O que MANTER (Não Mexer)")
            whatIsWorking.forEach { appendLine("- $it") }
            appendLine()
        }
        appendLine("## 5. Tudo o que Vamos Mudar e Como Será Feito")
        if (timestampedFixes.isEmpty()) {
            appendLine("- Nenhum erro crítico listado; peça à IA uma revisão fina de ritmo, legendas e retenção.")
        } else {
            appendLine("| Tempo | Prioridade | Área | O que está errado | Como será corrigido | Ganho estimado |")
            appendLine("| :--- | :---: | :--- | :--- | :--- | :---: |")
            timestampedFixes.forEach { fix ->
                val cleanProb = fix.problem.replace("|", "/").replace("\n", " ")
                val cleanHow = fix.howToFix.replace("|", "/").replace("\n", " ")
                appendLine("| `${fix.timestamp}` | **${fix.priority}** | ${fix.area} | $cleanProb | $cleanHow | ${fix.estimatedGain.ifBlank { "—" }} |")
            }
            appendLine()
            appendLine("### Detalhamento para Execução")
            timestampedFixes.forEachIndexed { idx, fix ->
                appendLine("${idx + 1}. **[${fix.timestamp}] ${fix.area} (Prioridade ${fix.priority}${if (fix.estimatedGain.isNotBlank()) " • ${fix.estimatedGain}" else ""})**")
                if (fix.problem.isNotBlank()) appendLine("   - **O que mudar / Erro atual:** ${fix.problem}")
                if (fix.howToFix.isNotBlank()) appendLine("   - **Como será feito:** ${fix.howToFix}")
            }
        }
        appendLine()
        appendLine("## 6. Substituições Prontas (Título & Gancho 0–15s)")
        if (improvedTitleSuggestion.isNotBlank()) {
            appendLine("- **Novo título sugerido:** $improvedTitleSuggestion")
        }
        if (improvedHookSuggestion.isNotBlank()) {
            appendLine("- **Novo gancho 0–15s sugerido:**")
            appendLine("  > $improvedHookSuggestion")
        }
        val readyDesc = formattedYoutubeDescription()
        if (readyDesc.isNotBlank()) {
            appendLine()
            appendLine("### Descrição Pronta para o YouTube Studio (com menções @)")
            appendLine("```text")
            appendLine(readyDesc)
            appendLine("```")
        }
        if (commaSeparatedTags.isNotBlank()) {
            appendLine()
            appendLine("### Tags Separadas por Vírgula (${commaSeparatedTags.length}/500 caracteres)")
            appendLine("```text")
            appendLine(commaSeparatedTags)
            appendLine("```")
        }
        appendLine()
        if (publishChecklist.isNotEmpty()) {
            appendLine("## 7. Checklist Final Antes de Publicar")
            publishChecklist.forEach { appendLine("- [ ] $it") }
            appendLine()
        }
        appendLine("## 8. Pedido Final à IA")
        appendLine("Agora aplique TODAS as correções da Seção 5 em ordem cronológica e me entregue:")
        appendLine("1. **3 opções finais de título** + **conceito de capa (thumbnail)** com texto curto (máx. 4 palavras) e prompt de imagem em inglês.")
        appendLine("2. **Roteiro revisado apenas dos trechos alterados**, com marcação exata de tempo (`MM:SS`).")
        appendLine("3. **Passo a passo de edição no CapCut/VN** (onde cortar, adicionar zoom, trocar imagem/B-roll, efeito sonoro e legenda).")
        appendLine("4. **Prompts de imagem/vídeo em inglês** para cada cena que precisa ser recriada.")
        appendLine("5. **Nova estimativa honesta** da chance de viralizar após aplicar todas essas mudanças.")
    }
}
