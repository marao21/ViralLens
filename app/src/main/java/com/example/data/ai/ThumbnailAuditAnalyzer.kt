package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.model.ThumbnailAuditReport
import com.example.data.model.ThumbnailFixItem
import com.example.data.model.UploadedThumbnailMetadata
import com.example.data.model.ViralVideo
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "ThumbnailAuditAI"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 38_000L
private const val MAX_BITMAP_WIDTH = 1024

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class ThumbnailAuditAnalyzer {

    private val schema = Schema.obj(
        properties = mapOf(
            "whatAiSees" to Schema.string(description = "Descrição curta e fiel do que realmente aparece na capa"),
            "detectedTextInCover" to Schema.string(description = "Texto exato escrito na capa (vazio se não houver texto)"),
            "clickScorePercent" to Schema.integer(description = "Força PLAUSÍVEL de clique (5 a 92). Seja honesto e rigoroso: poluída/ilegível/genérica = 10–40; mediana = 45–64; contraste forte + curiosidade clara + ótima no celular = 68–92."),
            "verdictLabel" to Schema.string(description = "Exatamente um: 'Capa forte', 'Boa (ajustar detalhes)', 'Arriscada / Fraca' ou 'Precisa refazer'"),
            "honestSummary" to Schema.string(description = "Veredito direto em PT-BR (2–3 frases) avaliando a capa como ela aparece num feed de celular."),
            "contrastColorScore" to Schema.integer(description = "Nota 0–100 de contraste, brilho e destaque no feed escuro/claro do YouTube"),
            "mobileReadabilityScore" to Schema.integer(description = "Nota 0–100 de legibilidade do texto e clareza da imagem quando reduzida para tamanho de celular"),
            "curiosityEmotionScore" to Schema.integer(description = "Nota 0–100 da capacidade de gerar curiosidade, emoção ou tensão e evitar repetir o título"),
            "compositionFocusScore" to Schema.integer(description = "Nota 0–100 de foco visual (1–2 elementos claros), hierarquia e espaço livre no canto inferior direito (carimbo de duração)"),
            "whatIsWorking" to Schema.array(
                items = Schema.string(),
                description = "2 a 4 pontos fortes reais observados nesta capa",
            ),
            "fixes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "priority" to Schema.string(description = "ALTA, MÉDIA ou BAIXA"),
                        "area" to Schema.string(description = "Ex.: Texto, Contraste, Composição, Emoção, Proporção ou Canto da Duração"),
                        "problem" to Schema.string(description = "Erro específico observado nesta capa"),
                        "howToFix" to Schema.string(description = "Instrução prática de como corrigir (Canva/Photoshop/CapCut/IA)"),
                        "estimatedGain" to Schema.string(description = "Ganho estimado realista (ex.: '+10% CTR')"),
                    )
                ),
                description = "3 a 5 correções priorizadas",
            ),
            "suggestedCoverText" to Schema.string(description = "Sugestão de texto curto (máx. 4 palavras) em PT-BR para colocar na capa"),
            "suggestedImprovedPromptEn" to Schema.string(description = "Prompt detalhado em inglês (16:9, cinematic YouTube thumbnail, high contrast, focal point, clean layout, space for text) para recriar uma capa melhor"),
            "checklist" to Schema.array(
                items = Schema.string(),
                description = "Exatamente 3 conferências rápidas antes de publicar esta capa",
            ),
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um designer sênior e auditor HONESTO de thumbnails de YouTube com foco em CTR no celular. " +
                        "Analise visualmente a capa REAL enviada pelo criador. Não elogie por educação: " +
                        "aponte poluição visual, texto pequeno ou excessivo, repetição do título, baixo contraste, falta de emoção/foco, " +
                        "proporção errada e risco de o carimbo de duração cobrir o texto no canto inferior direito. " +
                        "Responda em Português do Brasil (mantendo apenas suggestedImprovedPromptEn em inglês)."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackModel by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun extractMetadata(
        context: Context,
        uri: Uri,
    ): Result<UploadedThumbnailMetadata> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName = "capa.png"
        var fileSizeBytes = 0L

        runCatching {
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx).ifBlank { displayName }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        fileSizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    }
                }
            }
        }

        if (fileSizeBytes <= 0L) {
            runCatching {
                resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length > 0L) fileSizeBytes = afd.length
                }
            }
        }

        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            val origW = bounds.outWidth
            val origH = bounds.outHeight
            if (origW <= 0 || origH <= 0) {
                return@withContext Result.failure(
                    Exception("Não foi possível ler esta imagem. Tente um arquivo .jpg, .png ou .webp.")
                )
            }

            val sampleSize = computeInSampleSize(origW, origH, MAX_BITMAP_WIDTH)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = resolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: return@withContext Result.failure(
                Exception("Não foi possível abrir o arquivo da capa.")
            )

            val rotation = readExifRotationDegrees(context, uri)
            val rotated = if (rotation != 0) {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                val r = Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                if (r !== rawBitmap) rawBitmap.recycle()
                r
            } else {
                rawBitmap
            }

            val finalBitmap = if (rotated.width > MAX_BITMAP_WIDTH) {
                val ratio = MAX_BITMAP_WIDTH.toFloat() / rotated.width.toFloat()
                val newH = (rotated.height * ratio).roundToInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(rotated, MAX_BITMAP_WIDTH, newH, true)
                if (scaled !== rotated) rotated.recycle()
                scaled
            } else {
                rotated
            }

            val (realW, realH) = if (rotation == 90 || rotation == 270) origH to origW else origW to origH

            Result.success(
                UploadedThumbnailMetadata(
                    uriString = uri.toString(),
                    displayName = displayName,
                    fileSizeBytes = fileSizeBytes,
                    width = realW,
                    height = realH,
                    previewBitmap = finalBitmap,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read thumbnail image", e)
            Result.failure(
                Exception("Não foi possível ler esta capa. Tente outra imagem .jpg ou .png.")
            )
        }
    }

    suspend fun evaluateThumbnail(
        metadata: UploadedThumbnailMetadata,
        videoTitle: String,
        targetNiche: String,
        referenceVideo: ViralVideo? = null,
    ): Result<ThumbnailAuditReport> = withContext(Dispatchers.IO) {
        val bitmap = metadata.previewBitmap
            ?: return@withContext Result.failure(
                IllegalStateException("Selecione uma imagem de capa primeiro.")
            )

        val cleanTitle = videoTitle.trim()
        val cleanNiche = targetNiche.trim()

        val prompt = buildString {
            appendLine("Avalie com HONESTIDADE RIGOROSA esta thumbnail/capa real de YouTube.")
            appendLine()
            appendLine("=== DADOS TÉCNICOS DA CAPA ===")
            appendLine("Arquivo: ${metadata.displayName}")
            appendLine("Resolução: ${metadata.resolutionLabel} (${metadata.aspectLabel})")
            appendLine("Tamanho: ${metadata.fileSizeLabel}" + if (metadata.exceedsYouTubeLimit) " (ATENÇÃO: acima do limite de 2 MB do YouTube!)" else "")
            if (cleanTitle.isNotBlank()) {
                appendLine("Título que acompanhará esta capa: \"$cleanTitle\"")
            } else {
                appendLine("Título ainda não informado — avalie a capa isoladamente e sugira complemento.")
            }
            if (cleanNiche.isNotBlank()) {
                appendLine("Nicho do canal: $cleanNiche")
            }
            if (referenceVideo != null) {
                appendLine()
                appendLine("=== REFERÊNCIA VIRAL PARA COMPARAÇÃO ===")
                appendLine("Vídeo de referência: \"${referenceVideo.title}\"")
                appendLine("Compare se esta capa chama tanta ou mais atenção que um vídeo viral do mesmo tema sem parecer cópia.")
            }
            appendLine()
            appendLine("VERIFIQUE OBRIGATORIAMENTE:")
            appendLine("1. Legibilidade quando reduzida a miniatura pequena no celular (textos > 4 palavras geralmente perdem CTR).")
            appendLine("2. Se o texto da capa apenas repete o título (isso desperdiça curiosidade).")
            appendLine("3. Contraste, saturação e nitidez contra o fundo escuro e claro do YouTube.")
            appendLine("4. Se o canto inferior direito (onde o YouTube põe a duração do vídeo) cobre algo importante.")
            appendLine("5. Se a proporção está correta (16:9 para vídeos longos; >2 MB não é aceito no upload).")
        }

        val payload = content {
            text(prompt)
            image(bitmap)
        }

        try {
            val jsonStr = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(payload).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonStr.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("A IA retornou uma avaliação vazia. Tente novamente.")
                )
            }

            val obj = JSONObject(jsonStr.trim())
            val score = obj.optInt("clickScorePercent", 48).coerceIn(5, 92)
            val fallbackVerdict = when {
                score >= 72 -> "Capa forte"
                score >= 52 -> "Boa (ajustar detalhes)"
                score >= 32 -> "Arriscada / Fraca"
                else -> "Precisa refazer"
            }

            val workingArr = obj.optJSONArray("whatIsWorking")
            val whatIsWorking = if (workingArr != null) {
                (0 until workingArr.length()).mapNotNull { workingArr.optString(it).takeIf(String::isNotBlank) }
            } else {
                emptyList()
            }

            val fixesArr = obj.optJSONArray("fixes")
            val fixes = mutableListOf<ThumbnailFixItem>()
            if (fixesArr != null) {
                for (i in 0 until fixesArr.length()) {
                    val f = fixesArr.optJSONObject(i) ?: continue
                    val prob = f.optString("problem", "").trim()
                    val how = f.optString("howToFix", "").trim()
                    if (prob.isNotBlank() || how.isNotBlank()) {
                        fixes.add(
                            ThumbnailFixItem(
                                priority = f.optString("priority", "MÉDIA").uppercase().ifBlank { "MÉDIA" },
                                area = f.optString("area", "Geral").ifBlank { "Geral" },
                                problem = prob,
                                howToFix = how,
                                estimatedGain = f.optString("estimatedGain", ""),
                            )
                        )
                    }
                }
            }

            val checkArr = obj.optJSONArray("checklist")
            val checklist = if (checkArr != null) {
                (0 until checkArr.length()).mapNotNull { checkArr.optString(it).takeIf(String::isNotBlank) }
            } else {
                emptyList()
            }

            Result.success(
                ThumbnailAuditReport(
                    fileName = metadata.displayName,
                    resolutionLabel = metadata.resolutionLabel,
                    aspectLabel = metadata.aspectLabel,
                    fileSizeLabel = metadata.fileSizeLabel,
                    testedTitle = cleanTitle,
                    comparedWithRefTitle = referenceVideo?.title.orEmpty(),
                    whatAiSees = obj.optString("whatAiSees", ""),
                    detectedTextInCover = obj.optString("detectedTextInCover", ""),
                    clickScorePercent = score,
                    verdictLabel = obj.optString("verdictLabel", fallbackVerdict).ifBlank { fallbackVerdict },
                    honestSummary = obj.optString("honestSummary", ""),
                    contrastColorScore = obj.optInt("contrastColorScore", 50).coerceIn(0, 100),
                    mobileReadabilityScore = obj.optInt("mobileReadabilityScore", 50).coerceIn(0, 100),
                    curiosityEmotionScore = obj.optInt("curiosityEmotionScore", 50).coerceIn(0, 100),
                    compositionFocusScore = obj.optInt("compositionFocusScore", 50).coerceIn(0, 100),
                    whatIsWorking = whatIsWorking,
                    fixes = fixes,
                    suggestedCoverText = obj.optString("suggestedCoverText", ""),
                    suggestedImprovedPromptEn = obj.optString("suggestedImprovedPromptEn", ""),
                    checklist = checklist,
                    generatedAtMillis = System.currentTimeMillis(),
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Thumbnail audit timed out", e)
            Result.failure(Exception("A análise da capa demorou demais. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Thumbnail audit failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Não foi possível analisar esta capa."))
        }
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        val largest = max(width, height)
        while (largest / (sample * 2) >= maxDim) {
            sample *= 2
        }
        return sample
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Int =
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val exif = ExifInterface(input)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary thumbnail audit model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary thumbnail audit model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }
}
