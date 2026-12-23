package com.example.data.model

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable

@Immutable
data class ThumbnailFixItem(
    val priority: String = "MÉDIA",
    val area: String = "",
    val problem: String = "",
    val howToFix: String = "",
    val estimatedGain: String = "",
)

@Immutable
data class UploadedThumbnailMetadata(
    val uriString: String,
    val displayName: String,
    val fileSizeBytes: Long,
    val width: Int,
    val height: Int,
    val previewBitmap: Bitmap? = null,
) {
    val fileSizeLabel: String
        get() = when {
            fileSizeBytes <= 0L -> "—"
            fileSizeBytes >= 1024L * 1024L ->
                String.format(java.util.Locale.US, "%.2f MB", fileSizeBytes / (1024.0 * 1024.0))
            else -> "${(fileSizeBytes / 1024L).coerceAtLeast(1L)} KB"
        }

    val resolutionLabel: String
        get() = if (width > 0 && height > 0) "${width}x${height}" else "—"

    val isIdealYouTubeRatio: Boolean
        get() {
            if (width <= 0 || height <= 0) return false
            val ratio = width.toFloat() / height.toFloat()
            return ratio in 1.65f..1.90f
        }

    val isShortVerticalRatio: Boolean
        get() {
            if (width <= 0 || height <= 0) return false
            val ratio = width.toFloat() / height.toFloat()
            return ratio < 0.72f
        }

    val aspectLabel: String
        get() {
            if (width <= 0 || height <= 0) return "—"
            return when {
                isIdealYouTubeRatio -> "16:9 (Ideal YouTube)"
                isShortVerticalRatio -> "9:16 (Vertical/Shorts)"
                else -> String.format(java.util.Locale.US, "%.2f:1 (Fora do 16:9)", width.toFloat() / height.toFloat())
            }
        }

    val exceedsYouTubeLimit: Boolean
        get() = fileSizeBytes > 2L * 1024L * 1024L
}

@Immutable
data class ThumbnailAuditReport(
    val fileName: String = "",
    val resolutionLabel: String = "",
    val aspectLabel: String = "",
    val fileSizeLabel: String = "",
    val testedTitle: String = "",
    val comparedWithRefTitle: String = "",
    val whatAiSees: String = "",
    val detectedTextInCover: String = "",
    val clickScorePercent: Int = 0,
    val verdictLabel: String = "",
    val honestSummary: String = "",
    val contrastColorScore: Int = 0,
    val mobileReadabilityScore: Int = 0,
    val curiosityEmotionScore: Int = 0,
    val compositionFocusScore: Int = 0,
    val whatIsWorking: List<String> = emptyList(),
    val fixes: List<ThumbnailFixItem> = emptyList(),
    val suggestedCoverText: String = "",
    val suggestedImprovedPromptEn: String = "",
    val checklist: List<String> = emptyList(),
    val generatedAtMillis: Long = System.currentTimeMillis(),
) {
    val isPopulated: Boolean
        get() = verdictLabel.isNotBlank() && clickScorePercent > 0

    fun toCorrectionPromptMarkdown(): String = buildString {
        appendLine("# CORRECAO_CAPA.md — Plano de Correção da Thumbnail com IA")
        appendLine()
        appendLine("> Cole ou anexe este arquivo no **Claude, ChatGPT, Gemini, Ideogram ou Midjourney** (junto com a capa atual) para gerar uma versão com mais cliques (CTR).")
        appendLine()
        appendLine("## 1. Instrução Mestre para a IA")
        appendLine("Você é um designer especialista em thumbnails virais de YouTube (alta taxa de clique no celular).")
        appendLine("Use o diagnóstico real abaixo para **corrigir cada falha da capa**, mantendo os pontos fortes que já funcionam.")
        appendLine()
        appendLine("## 2. Dados da Capa Analisada")
        appendLine("- **Arquivo:** ${fileName.ifBlank { "capa.png" }}")
        appendLine("- **Resolução / Proporção:** ${resolutionLabel.ifBlank { "—" }} (${aspectLabel.ifBlank { "—" }})")
        appendLine("- **Tamanho:** ${fileSizeLabel.ifBlank { "—" }}")
        if (testedTitle.isNotBlank()) {
            appendLine("- **Título que vai acompanhar a capa:** \"$testedTitle\"")
        }
        if (comparedWithRefTitle.isNotBlank()) {
            appendLine("- **Comparada com o vídeo viral:** $comparedWithRefTitle")
        }
        if (whatAiSees.isNotBlank()) {
            appendLine("- **O que foi identificado na imagem:** $whatAiSees")
        }
        if (detectedTextInCover.isNotBlank()) {
            appendLine("- **Texto lido na capa:** \"$detectedTextInCover\"")
        }
        appendLine()
        appendLine("## 3. Diagnóstico Honesto")
        appendLine("- **Força de clique (CTR plausível):** **${clickScorePercent}%** ($verdictLabel)")
        if (honestSummary.isNotBlank()) appendLine("- **Resumo:** $honestSummary")
        appendLine("- **Notas por pilar (0–100):** Contraste/Cores: `$contrastColorScore` | Legibilidade no celular: `$mobileReadabilityScore` | Curiosidade/Emoção: `$curiosityEmotionScore` | Composição/Foco: `$compositionFocusScore`")
        appendLine()
        if (whatIsWorking.isNotEmpty()) {
            appendLine("## 4. O que MANTER")
            whatIsWorking.forEach { appendLine("- $it") }
            appendLine()
        }
        appendLine("## 5. Tudo o que Vamos Mudar e Como Será Feito")
        if (fixes.isEmpty()) {
            appendLine("- Nenhum erro crítico listado; faça apenas ajuste fino de contraste e nitidez.")
        } else {
            fixes.forEachIndexed { idx, fix ->
                appendLine("${idx + 1}. **${fix.area} (Prioridade ${fix.priority}${if (fix.estimatedGain.isNotBlank()) " • ${fix.estimatedGain}" else ""})**")
                if (fix.problem.isNotBlank()) appendLine("   - **O que mudar:** ${fix.problem}")
                if (fix.howToFix.isNotBlank()) appendLine("   - **Como será feito:** ${fix.howToFix}")
            }
        }
        appendLine()
        appendLine("## 6. Substituições Prontas")
        if (suggestedCoverText.isNotBlank()) {
            appendLine("- **Texto curto ideal na capa (máx. 4 palavras):** `$suggestedCoverText`")
        }
        if (suggestedImprovedPromptEn.isNotBlank()) {
            appendLine("- **Prompt em inglês para gerar a nova capa:**")
            appendLine("```text")
            appendLine(suggestedImprovedPromptEn)
            appendLine("```")
        }
        appendLine()
        if (checklist.isNotEmpty()) {
            appendLine("## 7. Checklist Antes de Publicar")
            checklist.forEach { appendLine("- [ ] $it") }
            appendLine()
        }
        appendLine("## 8. Pedido Final à IA")
        appendLine("Aplique todas as correções da Seção 5 e me devolva:")
        appendLine("1. **3 variações de prompt em inglês (16:9, sem poluição visual)** prontas para gerar a capa corrigida.")
        appendLine("2. **3 opções de texto curto (2–4 palavras)** em PT-BR que criam curiosidade sem repetir o título.")
        appendLine("3. **Cores exatas (fundo, destaque e texto)** para se destacar tanto no tema escuro quanto claro do YouTube.")
    }
}
