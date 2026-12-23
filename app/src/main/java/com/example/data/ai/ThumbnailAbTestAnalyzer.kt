package com.example.data.ai

import android.util.Log
import com.example.data.model.AbThumbnailSlot
import com.example.data.model.ThumbnailAbTestReport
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

private const val TAG = "ThumbnailAbTestAI"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 38_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
)

class ThumbnailAbTestAnalyzer {

    private val schema = Schema.obj(
        properties = mapOf(
            "winnerLabel" to Schema.string(description = "Exatamente um: 'Opção A vence', 'Opção B vence' ou 'Empate (melhorar ambas)'"),
            "scoreA" to Schema.integer(description = "Força de clique 0–100 da Opção A (capa A + título A)"),
            "scoreB" to Schema.integer(description = "Força de clique 0–100 da Opção B (capa B + título B)"),
            "predictedCtrEdge" to Schema.string(description = "Vantagem plausível estimada (ex.: '+12% de chance de clique' ou 'quase empatadas')"),
            "summary" to Schema.string(description = "Explicação direta em PT-BR (2–3 frases) de qual opção faz mais gente parar o scroll no celular e por quê."),
            "whyWinnerWins" to Schema.array(
                items = Schema.string(),
                description = "2 a 4 motivos concretos pelos quais a vencedora chama mais clique",
            ),
            "winnerTweaks" to Schema.array(
                items = Schema.string(),
                description = "2 ajustes rápidos para deixar a vencedora ainda mais forte",
            ),
            "loserMistakes" to Schema.array(
                items = Schema.string(),
                description = "2 a 3 pontos fracos da perdedora que tiraram cliques",
            ),
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um especialista sênior em Teste A/B de Thumbnails e Títulos do YouTube para feed de celular. " +
                        "Compare HONESTAMENTE a Opção A (primeira imagem + título A) contra a Opção B (segunda imagem + título B). " +
                        "Escolha a que gera mais cliques reais (contraste, leitura pequena, curiosidade sem repetir o título, emoção). " +
                        "Responda inteiramente em Português do Brasil."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 3072
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackModel by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun compareOptions(
        slotA: AbThumbnailSlot,
        titleA: String,
        slotB: AbThumbnailSlot,
        titleB: String,
        nicheHint: String,
    ): Result<ThumbnailAbTestReport> = withContext(Dispatchers.IO) {
        val cleanA = titleA.trim()
        val cleanB = titleB.trim()

        val payload = content {
            text(
                buildString {
                    appendLine("Faça um Teste A/B rigoroso de YouTube entre OPÇÃO A e OPÇÃO B:")
                    if (nicheHint.isNotBlank()) appendLine("Nicho: $nicheHint")
                    appendLine("OPÇÃO A — Título A: ${cleanA.ifBlank { "(não informado)" }}")
                    appendLine("OPÇÃO B — Título B: ${cleanB.ifBlank { "(não informado)" }}")
                    appendLine("Avalie contraste no feed escuro e claro, legibilidade pequena, curiosidade e complementaridade entre capa e título.")
                }
            )
            text("IMAGEM DA OPÇÃO A:")
            image(slotA.bitmap)
            text("IMAGEM DA OPÇÃO B:")
            image(slotB.bitmap)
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
                return@withContext Result.failure(IllegalStateException("A IA retornou uma comparação vazia."))
            }
            val obj = JSONObject(jsonStr.trim())

            fun readStringList(key: String): List<String> {
                val arr = obj.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
            }

            Result.success(
                ThumbnailAbTestReport(
                    winnerLabel = obj.optString("winnerLabel", "Empate (melhorar ambas)"),
                    titleA = cleanA,
                    titleB = cleanB,
                    scoreA = obj.optInt("scoreA", 50).coerceIn(0, 100),
                    scoreB = obj.optInt("scoreB", 50).coerceIn(0, 100),
                    predictedCtrEdge = obj.optString("predictedCtrEdge", ""),
                    summary = obj.optString("summary", ""),
                    whyWinnerWins = readStringList("whyWinnerWins"),
                    winnerTweaks = readStringList("winnerTweaks"),
                    loserMistakes = readStringList("loserMistakes"),
                    generatedAtMillis = System.currentTimeMillis(),
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "A/B test timed out", e)
            Result.failure(Exception("A comparação A/B demorou demais. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "A/B test failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Não foi possível comparar as duas capas."))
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
