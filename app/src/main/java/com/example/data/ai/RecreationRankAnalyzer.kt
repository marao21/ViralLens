package com.example.data.ai

import android.util.Log
import com.example.data.model.Formatters
import com.example.data.model.RecreationContender
import com.example.data.model.RecreationRankingResult
import com.example.data.model.RecreationScoreCalculator
import com.example.data.model.ViralVideo
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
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
import java.io.IOException

private const val TAG = "RecreationRankAI"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 38_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")

class RecreationRankAnalyzer {

    private val rankingSchema = Schema.obj(
        properties = mapOf(
            "winnerVideoId" to Schema.string(description = "EXATO videoId do vídeo escolhido como #1 com maior chance de viralizar se recriado no Brasil por um canal pequeno/zero inscritos"),
            "winnerChancePercent" to Schema.integer(description = "Probabilidade estratégica estimada de 40 a 98 de viralizar se bem recriado com o novo ângulo"),
            "winnerHeadline" to Schema.string(description = "Veredito curto e agressivo em PT-BR (máx 12 palavras), ex.: Este formato explode no BR com canal pequeno"),
            "whyWinnerBeatsOthers" to Schema.string(description = "Comparação objetiva (2 a 3 frases) explicando por que este vídeo vence os outros candidatos usando os números reais (outlier, views, tamanho do canal, país de origem)"),
            "winningAngleName" to Schema.string(description = "Nome curto e memorável do novo ângulo viral que deve ser usado na recriação"),
            "winningAnglePitch" to Schema.string(description = "Explicação direta de COMO mudar o ângulo (De → Para) para viralizar ainda mais no Brasil, sem parecer cópia"),
            "readyTitlePt" to Schema.string(description = "1 título irresistível pronto em Português do Brasil para o novo ângulo (máx 72 caracteres)"),
            "first15SecHook" to Schema.string(description = "Fala exata dos primeiros 15 segundos para prender retenção máxima na recriação"),
            "effortLevel" to Schema.string(description = "Baixo, Médio ou Alto (facilidade de recriar sozinho ou com IA)"),
            "contenders" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "videoId" to Schema.string(description = "EXATO videoId da lista fornecida"),
                        "rank" to Schema.integer(description = "Posição de 1 a 5"),
                        "chancePercent" to Schema.integer(description = "Nota de chance ao recriar de 30 a 98"),
                        "viralAngleName" to Schema.string(description = "Ângulo viral recomendado para recriar este vídeo"),
                        "readyTitlePt" to Schema.string(description = "Título pronto em PT-BR com alto CTR"),
                        "oneLineReason" to Schema.string(description = "Por que vale (ou perde do #1) em 1 frase objetiva"),
                        "effortLevel" to Schema.string(description = "Baixo, Médio ou Alto"),
                    )
                ),
                description = "Top 5 vídeos rankeados (começando pelo vencedor em rank 1)"
            ),
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um estrategista-chefe de viralização no YouTube Brasil. " +
                        "Sua missão é analisar uma lista REAL de vídeos virais e eleger qual tem a MAIOR CHANCE " +
                        "de viralizar se for RECRIADO para o público brasileiro por um canal pequeno ou com 0 inscritos. " +
                        "Valorize acima de tudo: alto outlier (views muito acima dos inscritos), facilidade de recriação " +
                        "com IA/solo, conceito universal que pode ser trazido de fora para o BR (arbitragem geográfica), " +
                        "forte lacuna emocional e retenção em 3–20 min. Use APENAS videoIds exatos da lista recebida."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = rankingSchema
                maxOutputTokens = 3072
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    suspend fun rankForRecreation(
        candidates: List<ViralVideo>,
        poolLabel: String,
    ): Result<RecreationRankingResult> = withContext(Dispatchers.IO) {
        if (candidates.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Carregue vídeos no Explorar antes de calcular o ranking.")
            )
        }

        // Send top 12 candidates sorted by real mathematical recreation score for sharper AI comparison
        val shortlist = candidates
            .distinctBy { it.videoId }
            .sortedByDescending { RecreationScoreCalculator.calculate(it) }
            .take(12)

        val candidatesBlock = shortlist.mapIndexed { idx, v ->
            val preScore = RecreationScoreCalculator.calculate(v)
            val subs = if (v.hasSubscriberCount) Formatters.compactNumber(v.subscriberCount) else "ocultos"
            val outlier = if (v.outlierRatio > 0.0) Formatters.formatMultiplier(v.outlierRatio) else "n/d"
            val dur = Formatters.formatDuration(v.durationIso).ifBlank { "n/d" }
            val vph = if (v.viewsPerHour > 0L) Formatters.compactVelocity(v.viewsPerHour) else "n/d"
            """
            ${idx + 1}. videoId=${v.videoId}
               Título: ${v.title}
               Canal: ${v.channelTitle} (${v.channelTier.label}, $subs inscritos)
               País: ${v.effectiveCountryName} | Categoria: ${v.nicheLabel} | Duração: $dur
               Views: ${Formatters.compactNumber(v.viewCount)} | Outlier: $outlier | Velocidade: $vph | Engajamento: ${Formatters.percent(v.engagementRatePercent)}
               Pré-score matemático: $preScore/99
            """.trimIndent()
        }.joinToString("\n\n")

        val prompt = """
            Analise estes ${shortlist.size} vídeos REAIS do filtro "$poolLabel" e eleja:
            1) Qual é o ÚNICO vídeo #1 com maior chance de viralizar se for RECRIADO para o Brasil com canal pequeno/0 inscritos.
            2) O melhor ÂNGULO VIRAL para recriá-lo (sem copiar o original), com título pronto em PT-BR e gancho dos primeiros 15 segundos.
            3) Um Top 5 rankeado com o ângulo específico de cada candidato.

            CANDIDATOS REAIS:
            $candidatesBlock
        """.trimIndent()

        val validIds = shortlist.map { it.videoId }.toSet()

        try {
            val rawJson = if (AiProviderRuntime.isExternalActive()) {
                AiProviderRuntime.client.generateJson(
                    systemInstruction = "Você é um estrategista-chefe de viralização no YouTube Brasil. Escolha o melhor vídeo real para recriar no BR com canal pequeno/0 inscritos usando APENAS videoIds exatos da lista.",
                    prompt = prompt,
                    schemaHint = AiSchemaHints.RECREATION_RANK_JSON,
                    maxTokens = 3072,
                )
            } else {
                executeWithFallback(prompt)
            }
            val parsed = parseRankingJson(rawJson, shortlist, validIds, poolLabel)
            Result.success(parsed)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Failed to rank recreation candidates", e)
            Result.failure(e)
        }
    }

    private suspend fun executeWithFallback(prompt: String): String {
        val primary = createModel(PRIMARY_MODEL, ThinkingLevel.LOW)
        val fallback = createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                callUnary(primary, prompt)
            }
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary model timed out, retrying with fallback")
                withTimeout(FALLBACK_TIMEOUT_MS) { callUnary(fallback, prompt) }
            } else {
                throw ce
            }
        } catch (e: Exception) {
            if (shouldFallback(e)) {
                Log.w(TAG, "Primary model failed (${e::class.simpleName}), retrying with fallback", e)
                withTimeout(FALLBACK_TIMEOUT_MS) { callUnary(fallback, prompt) }
            } else {
                throw e
            }
        }
    }

    private suspend fun callUnary(model: GenerativeModel, prompt: String): String {
        val response = model.generateContent(prompt)
        return response.text?.trim()?.takeIf(String::isNotEmpty)
            ?: throw IOException("A IA retornou uma resposta vazia ao calcular o ranking.")
    }

    private fun shouldFallback(error: Throwable): Boolean = when (error) {
        is QuotaExceededException, is RequestTimeoutException, is ServerException, is UnknownException -> true
        else -> {
            val msg = error.message.orEmpty()
            TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                msg.contains("overloaded", ignoreCase = true) ||
                msg.contains("unavailable", ignoreCase = true)
        }
    }

    private fun parseRankingJson(
        rawJson: String,
        shortlist: List<ViralVideo>,
        validIds: Set<String>,
        poolLabel: String,
    ): RecreationRankingResult {
        val clean = rawJson
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val obj = JSONObject(clean)

        val fallbackWinner = shortlist.first()
        val requestedWinnerId = obj.optString("winnerVideoId", "").trim()
        val finalWinnerId = if (requestedWinnerId in validIds) requestedWinnerId else fallbackWinner.videoId
        val fallbackScore = RecreationScoreCalculator.calculate(
            shortlist.firstOrNull { it.videoId == finalWinnerId } ?: fallbackWinner
        )

        val contendersArr = obj.optJSONArray("contenders")
        val contenders = mutableListOf<RecreationContender>()
        if (contendersArr != null) {
            for (i in 0 until contendersArr.length()) {
                val item = contendersArr.optJSONObject(i) ?: continue
                val vid = item.optString("videoId", "").trim()
                if (vid !in validIds) continue
                if (contenders.any { it.videoId == vid }) continue
                val matched = shortlist.firstOrNull { it.videoId == vid }
                contenders.add(
                    RecreationContender(
                        videoId = vid,
                        rank = item.optInt("rank", contenders.size + 1).coerceIn(1, 5),
                        chancePercent = item.optInt(
                            "chancePercent",
                            matched?.let(RecreationScoreCalculator::calculate) ?: 70
                        ).coerceIn(25, 99),
                        viralAngleName = item.optString("viralAngleName", "Ângulo de Alto Contraste").trim(),
                        readyTitlePt = item.optString("readyTitlePt", matched?.title.orEmpty()).trim(),
                        oneLineReason = item.optString("oneLineReason", "").trim(),
                        effortLevel = item.optString("effortLevel", "Médio").trim().ifBlank { "Médio" },
                    )
                )
            }
        }

        // Ensure winner is always present and ranked #1
        val orderedContenders = contenders
            .sortedBy { it.rank }
            .let { list ->
                if (list.any { it.videoId == finalWinnerId }) {
                    val winnerEntry = list.first { it.videoId == finalWinnerId }.copy(rank = 1)
                    val others = list.filterNot { it.videoId == finalWinnerId }
                        .mapIndexed { idx, c -> c.copy(rank = idx + 2) }
                    listOf(winnerEntry) + others
                } else {
                    val topEntry = RecreationContender(
                        videoId = finalWinnerId,
                        rank = 1,
                        chancePercent = obj.optInt("winnerChancePercent", fallbackScore).coerceIn(35, 99),
                        viralAngleName = obj.optString("winningAngleName", "Ângulo Vencedor").trim(),
                        readyTitlePt = obj.optString("readyTitlePt", fallbackWinner.title).trim(),
                        oneLineReason = obj.optString("winnerHeadline", "").trim(),
                        effortLevel = obj.optString("effortLevel", "Médio").trim().ifBlank { "Médio" },
                    )
                    listOf(topEntry) + list.take(4).mapIndexed { idx, c -> c.copy(rank = idx + 2) }
                }
            }

        return RecreationRankingResult(
            winnerVideoId = finalWinnerId,
            winnerChancePercent = obj.optInt("winnerChancePercent", fallbackScore).coerceIn(35, 99),
            winnerHeadline = obj.optString("winnerHeadline", "Maior potencial real de recriação neste filtro").trim(),
            whyWinnerBeatsOthers = obj.optString("whyWinnerBeatsOthers", "").trim(),
            winningAngleName = obj.optString("winningAngleName", "Ângulo de Oportunidade").trim(),
            winningAnglePitch = obj.optString("winningAnglePitch", "").trim(),
            readyTitlePt = obj.optString("readyTitlePt", fallbackWinner.title).trim(),
            first15SecHook = obj.optString("first15SecHook", "").trim(),
            effortLevel = obj.optString("effortLevel", "Médio").trim().ifBlank { "Médio" },
            contenders = orderedContenders.take(5),
            evaluatedPoolLabel = poolLabel,
        )
    }
}
