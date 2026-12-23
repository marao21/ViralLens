package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.data.model.StudioActionItem
import com.example.data.model.StudioScreenshotReport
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

private const val TAG = "StudioScreenshotAI"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 30_000L
private const val FALLBACK_TIMEOUT_MS = 40_000L
private const val MAX_DIM = 1280

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
)

class StudioScreenshotAnalyzer {

    private val schema = Schema.obj(
        properties = mapOf(
            "detectedMetricsSummary" to Schema.string(description = "Resumo fiel dos números visíveis nos prints (impressões, CTR %, views, duração média %, etc.). Se algum número não aparecer, diga que não está visível."),
            "bottleneckLabel" to Schema.string(description = "Qual é o gargalo principal: 'Capa/Título (CTR baixo)', 'Início 0–30s (queda brusca)', 'Meio do vídeo (perda de ritmo)', 'Pouca distribuição / Público' ou 'Performance saudável'"),
            "dropOffTimestamp" to Schema.string(description = "Segundo/minuto aproximado onde o gráfico cai mais (vazio se não houver gráfico de retenção)"),
            "overallScore" to Schema.integer(description = "Nota honesta 0–100 da saúde desse vídeo segundo os prints"),
            "verdictLabel" to Schema.string(description = "Ex.: 'Saudável / Escalar', 'Bom (ajustar próximo)', 'Gargalo claro' ou 'Crítico — refazer estratégia'"),
            "honestDiagnosis" to Schema.string(description = "Diagnóstico direto em PT-BR (2–3 frases) baseado apenas no que aparece nos prints."),
            "whatIsWorking" to Schema.array(
                items = Schema.string(),
                description = "2 a 4 pontos positivos reais lidos nos prints",
            ),
            "actionPlan" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "priority" to Schema.string(description = "ALTA, MÉDIA ou BAIXA"),
                        "area" to Schema.string(description = "Ex.: Capa, Título, Gancho 0–30s, Ritmo, Distribuição ou Tela Final"),
                        "finding" to Schema.string(description = "O que exatamente os números/gráfico mostram"),
                        "nextVideoChange" to Schema.string(description = "O que fazer diferente no próximo vídeo (prático)"),
                        "expectedImpact" to Schema.string(description = "Ex.: '+2% CTR' ou '+10% retenção'"),
                    )
                ),
                description = "3 a 5 ações priorizadas para o próximo vídeo",
            ),
            "retitleSuggestion" to Schema.string(description = "Sugestão de novo título para testar (caso CTR esteja baixo ou vídeo possa melhorar)"),
            "newCoverAngleSuggestion" to Schema.string(description = "Ideia prática de ajuste na capa para testar no próximo ou trocar agora"),
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um analista sênior de métricas reais do YouTube Studio (CTR, impressões, curva de retenção, origem de tráfego). " +
                        "Leia os prints REAIS enviados pelo usuário com precisão cirúrgica — nunca invente números que não estão visíveis. " +
                        "Crave claramente se o problema foi CAPA/TÍTULO, INÍCIO (0–30s), MEIO DO VÍDEO ou DISTRIBUIÇÃO, e diga o que mudar no próximo vídeo. " +
                        "Responda inteiramente em Português do Brasil."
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

    suspend fun decodeScreenshots(
        context: Context,
        uris: List<Uri>,
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        uris.take(3).mapNotNull { uri ->
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                var sample = 1
                while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_DIM) sample *= 2
                val raw = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                } ?: return@runCatching null
                if (max(raw.width, raw.height) > MAX_DIM) {
                    val ratio = MAX_DIM.toFloat() / max(raw.width, raw.height).toFloat()
                    val scaled = Bitmap.createScaledBitmap(
                        raw,
                        (raw.width * ratio).roundToInt().coerceAtLeast(1),
                        (raw.height * ratio).roundToInt().coerceAtLeast(1),
                        true,
                    )
                    if (scaled !== raw) raw.recycle()
                    scaled
                } else {
                    raw
                }
            }.getOrNull()
        }
    }

    suspend fun analyzeScreenshots(
        bitmaps: List<Bitmap>,
        videoContext: String,
    ): Result<StudioScreenshotReport> = withContext(Dispatchers.IO) {
        if (bitmaps.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Envie pelo menos 1 print do YouTube Studio."))
        }

        val payload = content {
            text(
                buildString {
                    appendLine("Analise estes ${bitmaps.size} print(s) reais do YouTube Studio.")
                    if (videoContext.isNotBlank()) {
                        appendLine("Contexto informado pelo criador (título/nicho/tempo): $videoContext")
                    }
                    appendLine("Identifique todos os números visíveis, encontre o gargalo real e diga exatamente o que ajustar neste vídeo ou no próximo.")
                }
            )
            bitmaps.forEachIndexed { idx, bmp ->
                text("Print ${idx + 1}/${bitmaps.size}:")
                image(bmp)
            }
        }

        try {
            val jsonStr = runWithFallback { model ->
                val sb = StringBuilder()
                model.generateContentStream(payload).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString()
            }
            if (jsonStr.isBlank()) {
                return@withContext Result.failure(IllegalStateException("A IA retornou uma análise vazia."))
            }
            val obj = JSONObject(jsonStr.trim())
            val workingArr = obj.optJSONArray("whatIsWorking")
            val whatIsWorking = if (workingArr != null) {
                (0 until workingArr.length()).mapNotNull { workingArr.optString(it).takeIf(String::isNotBlank) }
            } else {
                emptyList()
            }
            val actionsArr = obj.optJSONArray("actionPlan")
            val actions = mutableListOf<StudioActionItem>()
            if (actionsArr != null) {
                for (i in 0 until actionsArr.length()) {
                    val a = actionsArr.optJSONObject(i) ?: continue
                    val finding = a.optString("finding", "").trim()
                    val change = a.optString("nextVideoChange", "").trim()
                    if (finding.isNotBlank() || change.isNotBlank()) {
                        actions.add(
                            StudioActionItem(
                                priority = a.optString("priority", "MÉDIA").uppercase().ifBlank { "MÉDIA" },
                                area = a.optString("area", "Geral").ifBlank { "Geral" },
                                finding = finding,
                                nextVideoChange = change,
                                expectedImpact = a.optString("expectedImpact", ""),
                            )
                        )
                    }
                }
            }
            val score = obj.optInt("overallScore", 50).coerceIn(0, 100)
            Result.success(
                StudioScreenshotReport(
                    screenshotCount = bitmaps.size,
                    detectedMetricsSummary = obj.optString("detectedMetricsSummary", ""),
                    bottleneckLabel = obj.optString("bottleneckLabel", "Análise geral"),
                    dropOffTimestamp = obj.optString("dropOffTimestamp", ""),
                    overallScore = score,
                    verdictLabel = obj.optString("verdictLabel", "Bom (ajustar próximo)"),
                    honestDiagnosis = obj.optString("honestDiagnosis", ""),
                    whatIsWorking = whatIsWorking,
                    actionPlan = actions,
                    retitleSuggestion = obj.optString("retitleSuggestion", ""),
                    newCoverAngleSuggestion = obj.optString("newCoverAngleSuggestion", ""),
                    generatedAtMillis = System.currentTimeMillis(),
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Studio screenshot audit timed out", e)
            Result.failure(Exception("A análise dos prints demorou demais. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Studio screenshot audit failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Não foi possível analisar os prints."))
        }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }
}
