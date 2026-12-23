package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.data.model.ViralAnalysis
import com.example.data.model.ViralVideo
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "CoverStudioGenerator"
private const val IMAGE_MODEL = "gemini-nano-banana-2.1"
private const val IMAGE_TIMEOUT_MS = 60_000L
private const val MAX_INPUT_DIM = 1024

class CoverStudioGenerator {

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    suspend fun generateCustomCover(
        video: ViralVideo,
        analysis: ViralAnalysis,
        referenceThumbBitmap: Bitmap?,
        characterRefBitmap: Bitmap?,
        characterDescription: String,
        headlineTextPt: String,
        chosenAngleHint: String,
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        val safeRef = referenceThumbBitmap?.let(::scaleDownSafe)
        val safeChar = characterRefBitmap?.let(::scaleDownSafe)

        val prompt = buildCoverPrompt(
            video = video,
            analysis = analysis,
            hasReferenceThumb = safeRef != null,
            hasCharacterPhoto = safeChar != null,
            characterDescription = characterDescription,
            headlineTextPt = headlineTextPt,
            chosenAngleHint = chosenAngleHint,
        )

        val inputContent = content {
            if (safeRef != null) image(safeRef)
            if (safeChar != null) image(safeChar)
            text(prompt)
        }

        try {
            val response = withTimeout(IMAGE_TIMEOUT_MS) {
                imageModel.generateContent(inputContent)
            }
            val bitmap = response.candidates.firstOrNull()
                ?.content?.parts
                ?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image

            if (bitmap == null) {
                val blockReason = response.promptFeedback?.blockReason?.name
                val detail = if (!blockReason.isNullOrBlank()) {
                    "Geração bloqueada por filtro ($blockReason). Tente ajustar a descrição ou a foto."
                } else {
                    "O modelo não retornou imagem para esse pedido. Tente simplificar o texto ou trocar a foto."
                }
                return@withContext Result.failure(IllegalStateException(detail))
            }
            Result.success(bitmap)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Cover generation timed out after ${IMAGE_TIMEOUT_MS}ms", e)
            Result.failure(Exception("A geração da capa passou de 60 segundos. Verifique sua conexão e tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cover generation failed: ${fullCauseChain(e)}", e)
            Result.failure(Exception(userFriendlyImageError(e)))
        }
    }

    private fun fullCauseChain(t: Throwable): String =
        generateSequence<Throwable>(t) { it.cause }
            .take(5)
            .joinToString(" | ") { "${it::class.java.simpleName}: ${it.message.orEmpty()}" }

    private fun userFriendlyImageError(e: Exception): String {
        val raw = fullCauseChain(e).lowercase()
        return when {
            "billing" in raw || "blaze" in raw || "pay-as-you-go" in raw ->
                "A geração direta usa o Gemini ($IMAGE_MODEL), mas o Firebase exige o plano Blaze ativo para modelos de imagem. Você pode ativar o Blaze no projeto Firebase ou tocar em \"Copiar prompt p/ Gemini\" abaixo para gerar a capa direto no app/site do Gemini."
            "quota" in raw || "429" in raw || "resource_exhausted" in raw ->
                "Cota temporária de geração de imagem atingida. Aguarde alguns minutos e tente de novo."
            "app check" in raw || "attestation" in raw ->
                "Falha de verificação do App Check ao gerar imagem. Tente reabrir o app."
            e is UnknownException && e.cause?.message?.isNotBlank() == true ->
                "${e.localizedMessage ?: "Falha ao gerar capa"} (${e.cause?.message})"
            else ->
                e.localizedMessage?.takeIf(String::isNotBlank)
                    ?: "Não foi possível gerar a capa agora. Tente novamente."
        }
    }

    companion object {
        private fun formatCharacterIdentity(
            characterDescription: String,
            analysis: ViralAnalysis,
        ): String {
            val direct = characterDescription.trim()
            if (direct.isNotBlank()) return direct
            val sheet = analysis.productionProject.characterSheet
            return listOfNotNull(
                sheet.name.takeIf(String::isNotBlank)?.let { "Name: $it" },
                sheet.appearance.takeIf(String::isNotBlank),
                sheet.outfit.takeIf(String::isNotBlank)?.let { "Outfit: $it" },
                sheet.expressionStyle.takeIf(String::isNotBlank)?.let { "Expression: $it" },
            ).joinToString(" | ")
        }

        fun buildCoverPrompt(
            video: ViralVideo,
            analysis: ViralAnalysis,
            hasReferenceThumb: Boolean,
            hasCharacterPhoto: Boolean,
            characterDescription: String,
            headlineTextPt: String,
            chosenAngleHint: String = "",
        ): String {
            val cleanCharDesc = formatCharacterIdentity(characterDescription, analysis)
            val cleanHeadline = headlineTextPt.trim()
            val cleanAngle = chosenAngleHint.trim()
                .ifBlank { analysis.anglePivotPlan.newAngleName.trim() }
                .ifBlank { analysis.productionProject.basedOnAngle.trim() }
            val triggers = analysis.emotionalTriggers.take(3).joinToString(", ") { it.name }
            val styleLock = analysis.productionProject.visualStyleLock.trim()

            return buildString {
                appendLine("Create a HIGHER-CTR, superior 16:9 YouTube thumbnail designed to beat the competitor's viral cover in the mobile feed.")
                if (hasReferenceThumb) {
                    appendLine(
                        "Use the FIRST attached image (competitor's viral thumbnail) to analyze what grabs attention " +
                            "(framing, dramatic lighting, emotional tension, visual hierarchy). Keep what stops the scroll, " +
                            "but UPGRADE contrast, clarity, subject separation, and storytelling so OUR cover looks sharper, cleaner, and more clickable. " +
                            "Do NOT copy the original people, logos, or foreign text verbatim."
                    )
                }
                if (analysis.thumbnailVisualAnalysis.isNotBlank()) {
                    appendLine("Competitor cover analysis to outperform: ${analysis.thumbnailVisualAnalysis.take(450)}")
                }
                if (hasCharacterPhoto) {
                    appendLine(
                        "Use the ${if (hasReferenceThumb) "SECOND" else "FIRST"} attached image as the main character reference. " +
                            "Preserve this character's face, hair, age, skin tone, and recognizable visual identity faithfully " +
                            "with an even more expressive reaction and matching cinematic lighting."
                    )
                }
                if (cleanCharDesc.isNotBlank()) {
                    appendLine("Main character identity & style lock: $cleanCharDesc.")
                }
                if (styleLock.isNotBlank()) {
                    appendLine("Visual style lock: ${styleLock.take(260)}.")
                }
                if (cleanAngle.isNotBlank()) {
                    appendLine("Our differentiated video angle to communicate in 0.5 seconds: $cleanAngle.")
                }
                if (triggers.isNotBlank()) {
                    appendLine("Target emotional triggers: $triggers.")
                }
                if (cleanHeadline.isNotBlank()) {
                    appendLine(
                        "Include ONLY this short, ultra-bold, ultra-legible Brazilian Portuguese text overlay (strong outline + drop shadow): \"$cleanHeadline\". " +
                            "Do NOT add any extra words, watermarks, fake view counters, or foreign text."
                    )
                } else {
                    appendLine("Do NOT put any text, letters, numbers, logos, watermarks, or fake view badges inside the image.")
                }
                appendLine("Topic context: ${analysis.detectedNiche.ifBlank { video.nicheLabel }} — ${video.title}.")
                if (analysis.brazilBlueprint.zeroSubThumbnailConcept.isNotBlank()) {
                    appendLine("Blueprint concept for Brazil (new channel): ${analysis.brazilBlueprint.zeroSubThumbnailConcept.take(300)}")
                }
                val negative = analysis.productionProject.characterSheet.negativePrompt.trim()
                if (negative.isNotBlank()) {
                    appendLine("Avoid: $negative.")
                }
                appendLine("Mandatory quality rules: 16:9 aspect ratio (1280x720+), max 2 focal elements, rich dark/bright contrast that pops in YouTube dark & light themes, keep the bottom-right corner uncluttered for YouTube's duration badge, mobile-feed legible at tiny thumbnail size.")
            }
        }

        fun buildMasterThumbnailMarkdown(
            video: ViralVideo,
            analysis: ViralAnalysis,
            hasCharacterPhoto: Boolean,
            characterDescription: String,
            headlineTextPt: String,
            chosenAngleHint: String = "",
        ): String {
            val cleanHeadline = headlineTextPt.trim()
            val cleanCharDesc = formatCharacterIdentity(characterDescription, analysis)
            val cleanAngle = chosenAngleHint.trim()
                .ifBlank { analysis.anglePivotPlan.newAngleName.trim() }
                .ifBlank { analysis.productionProject.basedOnAngle.trim() }
            val bestTitle = analysis.productionProject.titleOptions.firstOrNull()
                ?: analysis.anglePivotPlan.titleOptions.firstOrNull()?.title
                ?: analysis.lastCtrEvaluation.testedTitle.takeIf(String::isNotBlank)
                ?: video.title
            val readyPrompt = buildCoverPrompt(
                video = video,
                analysis = analysis,
                hasReferenceThumb = true,
                hasCharacterPhoto = hasCharacterPhoto,
                characterDescription = characterDescription,
                headlineTextPt = headlineTextPt,
                chosenAngleHint = chosenAngleHint,
            )

            return buildString {
                appendLine("# THUMBNAIL_MASTER.md — Prompt Completo para Superar a Capa do Concorrente")
                appendLine()
                appendLine(
                    "> **Como usar:** Anexe este arquivo `.md` + a **capa do concorrente** (link abaixo)" +
                        (if (hasCharacterPhoto) " + **sua foto de personagem**" else "") +
                        " no **Gemini, Claude, ChatGPT, Ideogram ou Midjourney** para gerar uma thumbnail 16:9 **melhor** que a original."
                )
                appendLine()
                appendLine("## 1. Capa e Dados do Concorrente")
                appendLine("- **Título original:** ${video.title}")
                appendLine("- **Link da capa do concorrente:** ${video.highResThumbnailUrl.ifBlank { video.thumbnailUrl }}")
                appendLine("- **Desempenho real:** ${com.example.data.model.Formatters.compactNumber(video.viewCount)} views | Outlier: ${String.format(java.util.Locale.US, "%.1f", video.outlierRatio)}x | Score Viral: ${analysis.overallViralScore}/100")
                appendLine("- **Nicho:** ${analysis.detectedNiche.ifBlank { video.nicheLabel }}")
                if (analysis.thumbnailVisualAnalysis.isNotBlank()) {
                    appendLine("- **Análise forense da capa do concorrente:**")
                    appendLine("  > ${analysis.thumbnailVisualAnalysis}")
                }
                appendLine()
                appendLine("## 2. Tudo o que Foi Analisado no Nosso Projeto")
                appendLine("- **Nosso título alvo:** $bestTitle")
                if (cleanAngle.isNotBlank()) {
                    appendLine("- **Nosso novo ângulo (diferenciação):** $cleanAngle")
                }
                if (analysis.emotionalTriggers.isNotEmpty()) {
                    appendLine("- **Gatilhos emocionais que mais convertem:** ${analysis.emotionalTriggers.joinToString(", ") { "${it.name} (${it.intensity}/100)" }}")
                }
                if (analysis.brazilBlueprint.zeroSubThumbnailConcept.isNotBlank()) {
                    appendLine("- **Direção de arte para canal novo no Brasil:** ${analysis.brazilBlueprint.zeroSubThumbnailConcept}")
                }
                if (analysis.deepIntelligence.brazilSaturation.isPopulated) {
                    appendLine("- **Oceano Azul Brasil:** ${analysis.deepIntelligence.brazilSaturation.blueOceanScore}/100 (${analysis.deepIntelligence.brazilSaturation.verdictLabel})")
                }
                if (analysis.deepIntelligence.commentMining.unansweredGaps.isNotEmpty()) {
                    appendLine("- **Lacunas pedidas pelo público nos comentários:** ${analysis.deepIntelligence.commentMining.unansweredGaps.take(4).joinToString("; ")}")
                }
                if (cleanHeadline.isNotBlank()) {
                    appendLine("- **Texto curto na capa (PT-BR):** `$cleanHeadline`")
                }
                if (cleanCharDesc.isNotBlank()) {
                    appendLine("- **Consistência de personagem/estilo:** $cleanCharDesc")
                }
                if (analysis.productionProject.thumbnailPrompt.isNotBlank()) {
                    appendLine("- **Prompt complementar do VIDEO.md:** ${analysis.productionProject.thumbnailPrompt}")
                }
                if (analysis.prePublishAudit.isPopulated) {
                    appendLine("- **Feedback do Avaliador Pré-Publicação:** ${analysis.prePublishAudit.viralChancePercent}% (${analysis.prePublishAudit.verdictLabel}) — ${analysis.prePublishAudit.honestSummary}")
                }
                appendLine()
                appendLine("## 3. Como Deixar Nossa Capa MELHOR que a do Concorrente")
                appendLine("- **Manter:** A clareza emocional, o enquadramento forte e o impacto em 0,5 segundo.")
                appendLine("- **Superar:** Aumentar o contraste entre sujeito e fundo, reduzir poluição visual (máximo 2 focos), garantir leitura instantânea no celular e **nunca repetir o título inteiro** no texto da capa.")
                appendLine("- **Área segura:** Manter o **canto inferior direito limpo** (onde o YouTube coloca o carimbo de duração).")
                appendLine("- **Especificação técnica:** `16:9`, mínimo `1280x720`, arquivo final **abaixo de 2 MB** (`.jpg` ou `.png`).")
                appendLine()
                appendLine("## 4. PROMPT PRONTO PARA PRODUZIR A CAPA (Copie e Cole na IA de Imagem)")
                appendLine("```text")
                appendLine(readyPrompt.trim())
                appendLine("```")
                appendLine()
                appendLine("## 5. Pedido Extra (se usar Claude/ChatGPT antes de gerar)")
                appendLine("Com base em TODO o contexto acima e na capa do concorrente anexada, me entregue:")
                appendLine("1. **3 variações distintas de prompt em inglês (`16:9`)** ainda mais fortes que a capa do concorrente (uma dramática/misteriosa, uma de contraste extremo e uma minimalista).")
                appendLine("2. **3 opções de texto curto (máx. 4 palavras)** em PT-BR que gerem curiosidade sem repetir o título.")
                appendLine("3. **Justificativa rápida** de por que cada variação pode vencer a capa do concorrente no clique (CTR).")
            }
        }

        fun scaleDownSafe(source: Bitmap, maxDim: Int = MAX_INPUT_DIM): Bitmap? {
            if (source.isRecycled || source.width <= 0 || source.height <= 0) return null
            val largest = max(source.width, source.height)
            if (largest <= maxDim) return source
            val ratio = maxDim.toFloat() / largest.toFloat()
            val targetW = (source.width * ratio).roundToInt().coerceAtLeast(1)
            val targetH = (source.height * ratio).roundToInt().coerceAtLeast(1)
            return runCatching { Bitmap.createScaledBitmap(source, targetW, targetH, true) }
                .getOrNull()
        }

        suspend fun decodeUriBitmap(
            context: Context,
            uri: Uri,
            maxDim: Int = MAX_INPUT_DIM,
        ): Bitmap? = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                var sampleSize = 1
                while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > maxDim * 2) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                } ?: return@runCatching null
                scaleDownSafe(raw, maxDim)
            }.getOrNull()
        }
    }
}
