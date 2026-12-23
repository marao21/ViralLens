package com.example.data.ai

import android.util.Log
import com.example.data.model.ChannelDiagnosticIssue
import com.example.data.model.ChannelDiagnosticReport
import com.example.data.model.ChannelDiagnosticSnapshot
import com.example.data.model.Formatters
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
import java.util.Locale

private const val TAG = "ChannelDiagnosticAI"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 32_000L
private const val FALLBACK_TIMEOUT_MS = 42_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
)

class ChannelDiagnosticAnalyzer {

    private val schema = Schema.obj(
        properties = mapOf(
            "healthScore" to Schema.integer(description = "Nota honesta de saúde do canal (10 a 95) com base nos dados reais observados"),
            "verdictLabel" to Schema.string(description = "Exatamente um: 'Canal bem posicionado', 'Crescendo (ajustar)', 'Travando no algoritmo' ou 'Início crítico'"),
            "honestSummaryPt" to Schema.string(description = "Resumo direto e honesto (2 a 3 frases) explicando o momento real do canal e o principal gargalo"),
            "formatStrategyVerdict" to Schema.string(description = "Exatamente um: 'Híbrido (Longos + Cortes Shorts)', 'Focar em Vídeos Longos' ou 'Focar em Shorts'"),
            "formatStrategyReasonPt" to Schema.string(description = "Explicação prática (2 frases) de por que essa estratégia é melhor para ESTE canal agora"),
            "whatIsWorking" to Schema.array(
                items = Schema.string(),
                description = "2 a 4 pontos positivos reais encontrados no canal",
            ),
            "criticalIssues" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "area" to Schema.string(description = "Ex.: Títulos, Formato, Frequência, Descrição/SEO, Tags, Consistência ou Posicionamento"),
                        "severity" to Schema.string(description = "ALTA, MÉDIA ou BAIXA"),
                        "problemPt" to Schema.string(description = "O erro exato observado nos dados reais do canal"),
                        "fixPt" to Schema.string(description = "Ação prática imediata para corrigir nos próximos vídeos"),
                    )
                ),
                description = "3 a 6 problemas priorizados com solução direta",
            ),
            "next7DaysPlan" to Schema.array(
                items = Schema.string(),
                description = "4 a 5 passos concretos em ordem para os próximos 7 dias",
            ),
            "suggestedChannelDescriptionPt" to Schema.string(description = "Descrição otimizada (3 a 5 linhas naturais em PT-BR) para a aba Sobre/Personalização do canal"),
            "suggestedChannelKeywords" to Schema.array(
                items = Schema.string(),
                description = "10 a 15 palavras-chave de canal (sem #, curtas em PT-BR) para as configurações do YouTube Studio",
            ),
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um consultor sênior e HONESTO de crescimento de canais do YouTube no Brasil, especializado em canais novos e pequenos. " +
                        "Analise EXCLUSIVAMENTE os dados reais enviados (inscritos, views, descrição, Shorts vs Vídeos Longos, títulos, duração, engajamento, tags e frequência). " +
                        "Nunca invente métricas que não estão nos dados (ex.: nunca chute CTR ou retenção exata em %). " +
                        "Diga claramente o que está errado, o que já está bom e se este canal deve priorizar Shorts, Vídeos Longos ou Estratégia Híbrida. " +
                        "Responda inteiramente em Português do Brasil."
                )
            },
            generationConfig = generationConfig {
                temperature = 0.0f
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

    suspend fun analyzeChannel(
        snapshot: ChannelDiagnosticSnapshot,
    ): Result<ChannelDiagnosticReport> = withContext(Dispatchers.IO) {
        val prompt = buildPrompt(snapshot)
        try {
            val jsonStr = runWithFallback { model ->
                val sb = StringBuilder()
                model.generateContentStream(content { text(prompt) }).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString()
            }
            if (jsonStr.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("A IA retornou um diagnóstico vazio. Tente novamente.")
                )
            }
            val obj = JSONObject(jsonStr.trim())
            val healthScore = obj.optInt("healthScore", 45).coerceIn(10, 95)
            val fallbackVerdict = when {
                healthScore >= 75 -> "Canal bem posicionado"
                healthScore >= 55 -> "Crescendo (ajustar)"
                healthScore >= 35 -> "Travando no algoritmo"
                else -> "Início crítico"
            }

            val workingArr = obj.optJSONArray("whatIsWorking")
            val whatIsWorking = if (workingArr != null) {
                (0 until workingArr.length()).mapNotNull { workingArr.optString(it).trim().takeIf(String::isNotBlank) }
            } else emptyList()

            val issuesArr = obj.optJSONArray("criticalIssues")
            val issues = mutableListOf<ChannelDiagnosticIssue>()
            if (issuesArr != null) {
                for (i in 0 until issuesArr.length()) {
                    val item = issuesArr.optJSONObject(i) ?: continue
                    val prob = item.optString("problemPt", "").trim()
                    val fix = item.optString("fixPt", "").trim()
                    if (prob.isNotBlank() || fix.isNotBlank()) {
                        issues.add(
                            ChannelDiagnosticIssue(
                                area = item.optString("area", "Geral").ifBlank { "Geral" },
                                severity = item.optString("severity", "MÉDIA").uppercase().ifBlank { "MÉDIA" },
                                problemPt = prob,
                                fixPt = fix,
                            )
                        )
                    }
                }
            }

            val planArr = obj.optJSONArray("next7DaysPlan")
            val plan = if (planArr != null) {
                (0 until planArr.length()).mapNotNull { planArr.optString(it).trim().takeIf(String::isNotBlank) }
            } else emptyList()

            val kwArr = obj.optJSONArray("suggestedChannelKeywords")
            val keywords = if (kwArr != null) {
                (0 until kwArr.length()).mapNotNull { kwArr.optString(it).trim().removePrefix("#").trim().takeIf(String::isNotBlank) }
            } else emptyList()

            Result.success(
                ChannelDiagnosticReport(
                    snapshot = snapshot,
                    healthScore = healthScore,
                    verdictLabel = obj.optString("verdictLabel", fallbackVerdict).ifBlank { fallbackVerdict },
                    honestSummaryPt = obj.optString("honestSummaryPt", ""),
                    formatStrategyVerdict = obj.optString("formatStrategyVerdict", "Híbrido (Longos + Cortes Shorts)"),
                    formatStrategyReasonPt = obj.optString("formatStrategyReasonPt", ""),
                    whatIsWorking = whatIsWorking,
                    criticalIssues = issues,
                    next7DaysPlan = plan,
                    suggestedChannelDescriptionPt = obj.optString("suggestedChannelDescriptionPt", ""),
                    suggestedChannelKeywords = keywords,
                    analyzedAtMillis = System.currentTimeMillis(),
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Channel diagnostic timed out", e)
            Result.failure(Exception("A análise do canal demorou demais. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Channel diagnostic failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Não foi possível diagnosticar o canal."))
        }
    }

    private fun buildPrompt(s: ChannelDiagnosticSnapshot): String = buildString {
        appendLine("Faça um DIAGNÓSTICO REAL E HONESTO deste canal do YouTube.")
        appendLine()
        appendLine("=== DADOS REAIS DO CANAL ===")
        appendLine("Nome: ${s.title}")
        if (s.handle.isNotBlank()) appendLine("Handle: @${s.handle.removePrefix("@")}")
        appendLine("País: ${s.countryCode.ifBlank { "Não informado" }}")
        appendLine("Inscritos: ${s.subscriberCount}")
        appendLine("Visualizações totais: ${s.totalViewCount}")
        appendLine("Total de vídeos públicos: ${s.totalVideoCount}")
        appendLine("Descrição do canal (${s.description.trim().length} caracteres): ${s.description.trim().take(500).ifBlank { "(VAZIA!)" }}")
        appendLine()
        appendLine("=== RESUMO DA AMOSTRA RECENTE (${s.recentVideos.size} vídeos) ===")
        appendLine("Shorts (<= 60s): ${s.shortsCount} vídeos | Média: ${Formatters.compactNumber(s.avgShortsViews)} views")
        appendLine("Vídeos longos (> 60s): ${s.longCount} vídeos | Média: ${Formatters.compactNumber(s.avgLongViews)} views")
        appendLine("Engajamento médio (likes+comentários/views): ${String.format(Locale.US, "%.2f", s.avgEngagementPercent)}%")
        appendLine("Vídeos com descrição curta/vazia (< 40 chars): ${s.missingDescriptionCount}")
        appendLine("Vídeos sem tags: ${s.missingTagsCount}")
        appendLine()
        appendLine("=== ÚLTIMOS VÍDEOS REAIS PUBLICADOS ===")
        if (s.recentVideos.isEmpty()) {
            appendLine("(Nenhum vídeo público retornado ainda)")
        } else {
            s.recentVideos.take(20).forEachIndexed { idx, v ->
                val kind = if (v.isShort) "SHORT" else "LONGO"
                appendLine(
                    "${idx + 1}. [$kind | ${v.durationLabel}] \"${v.title}\" | " +
                        "${v.viewCount} views | ${v.likeCount} likes | ${v.commentCount} com. | " +
                        "desc=${v.descriptionLength}c | tags=${v.tagsCount} | data=${v.publishedAtIso.take(10)}"
                )
            }
        }
        appendLine()
        appendLine("REGRAS:")
        appendLine("- Se o canal for muito novo (poucos vídeos ou poucas views), seja acolhedor mas realista: explique que o YouTube ainda está testando o público e aponte erros concretos de título, SEO, descrição, tags e consistência.")
        appendLine("- Compare Shorts vs Vídeos Longos com base nos números acima (se não tiver ambos, diga o que vale testar primeiro).")
        appendLine("- Nunca invente números de CTR ou retenção — eles só aparecem no YouTube Studio (o usuário pode usar o card de prints do Studio se quiser).")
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
            Log.w(TAG, "Primary channel diagnostic timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary channel diagnostic transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }
}
