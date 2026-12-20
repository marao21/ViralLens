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

        val cleanCharDesc = characterDescription.trim()
        val cleanHeadline = headlineTextPt.trim()
        val cleanAngle = chosenAngleHint.trim()
            .ifBlank { analysis.anglePivotPlan.newAngleName.trim() }

        val prompt = buildString {
            appendLine("Create a high-CTR, professional 16:9 YouTube thumbnail image.")
            if (safeRef != null) {
                appendLine(
                    "Use the FIRST attached image (reference viral thumbnail) ONLY for layout geometry, " +
                        "dramatic lighting, color contrast, camera framing, visual hierarchy, and stopping power. " +
                        "Do NOT copy the exact original people or foreign text verbatim."
                )
            }
            if (safeChar != null) {
                appendLine(
                    "Use the ${if (safeRef != null) "SECOND" else "FIRST"} attached image as the main character reference. " +
                        "Preserve this character's face, hair, age, skin tone, and recognizable visual identity faithfully " +
                        "while placing them naturally inside the dramatic scene with matching lighting and expression."
                )
            }
            if (cleanCharDesc.isNotBlank()) {
                appendLine("Main character description and style to keep consistent: $cleanCharDesc.")
            }
            if (cleanAngle.isNotBlank()) {
                appendLine("Video angle / concept to communicate visually in 1 second: $cleanAngle.")
            }
            if (cleanHeadline.isNotBlank()) {
                appendLine(
                    "Include ONLY this short, bold, ultra-legible Brazilian Portuguese text overlay with strong outline and contrast: \"$cleanHeadline\". " +
                        "Do NOT add any extra words, watermarks, fake view counters, or foreign text."
                )
            } else {
                appendLine("Do NOT put any text, letters, numbers, logos, watermarks, or fake view badges inside the image.")
            }
            appendLine("Topic context (for mood/props only): ${analysis.detectedNiche.ifBlank { video.nicheLabel }} — ${video.title}.")
            if (analysis.brazilBlueprint.zeroSubThumbnailConcept.isNotBlank()) {
                appendLine("Art direction hint: ${analysis.brazilBlueprint.zeroSubThumbnailConcept.take(260)}")
            }
            appendLine("Requirements: crisp studio lighting, strong subject separation, rich contrast, clean background, expressive face/subject, mobile-feed legible at small size, 16:9 aspect ratio.")
        }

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
                "A geração de capas por IA exige o plano Blaze ativo no projeto Firebase."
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
