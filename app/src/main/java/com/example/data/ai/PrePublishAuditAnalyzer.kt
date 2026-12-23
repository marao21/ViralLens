package com.example.data.ai

import android.util.Log
import com.example.data.model.AuditFixItem
import com.example.data.model.Formatters
import com.example.data.model.PrePublishAuditReport
import com.example.data.model.ViralAnalysis
import com.example.data.model.ViralVideo
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "PrePublishAuditAI"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 38_000L

class PrePublishAuditAnalyzer {

    private val auditSchema = Schema.obj(
        properties = mapOf(
            "viralChancePercent" to Schema.integer(description = "Chance PLAUSÍVEL e realista (5 a 88) para um canal pequeno/novo viralizar com as mudanças descritas. Seja honesto e rigoroso: cópia direta ou título genérico = 10–35; bom ângulo mas falhas = 40–64; bem diferenciado + gancho forte + mercado livre = 65–88."),
            "verdictLabel" to Schema.string(description = "Exatamente um: 'Alto potencial', 'Bom potencial (ajustar)', 'Arriscado' ou 'Baixo potencial'"),
            "honestSummary" to Schema.string(description = "Diagnóstico direto em PT-BR (2–3 frases) explicando por que a chance é essa para um canal pequeno/novo."),
            "differentiationScore" to Schema.integer(description = "Nota 0–100 do quanto o vídeo realmente mudou o ângulo em relação ao original"),
            "clickPowerScore" to Schema.integer(description = "Nota 0–100 de força do conjunto Título + Capa no celular"),
            "retentionHookScore" to Schema.integer(description = "Nota 0–100 da capacidade do gancho dos primeiros 15s prender o espectador"),
            "marketTimingScore" to Schema.integer(description = "Nota 0–100 considerando saturação real no Brasil e nos 5 países pesquisados"),
            "whatIsWorking" to Schema.array(
                items = Schema.string(),
                description = "Lista de 3 a 4 pontos fortes reais do que o usuário mudou",
            ),
            "criticalFixes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "priority" to Schema.string(description = "ALTA, MÉDIA ou BAIXA"),
                        "area" to Schema.string(description = "Ex.: Título, Gancho 15s, Novo ângulo, Capa, Duração ou Mercado"),
                        "problem" to Schema.string(description = "Qual é exatamente o problema atual"),
                        "howToFix" to Schema.string(description = "Como corrigir de forma prática e imediata"),
                        "estimatedGain" to Schema.string(description = "Ganho realista estimado (ex.: '+8% a +12%')"),
                    )
                ),
                description = "3 a 5 correções priorizadas do maior impacto para o menor",
            ),
            "improvedTitleSuggestion" to Schema.string(description = "1 versão mais forte e clicável do título em PT-BR (máx 70 caracteres)"),
            "improvedHookSuggestion" to Schema.string(description = "1 abertura pronta para os primeiros 15 segundos em PT-BR, direta ao ponto, sem 'oi gente'"),
            "publishReadyChecklist" to Schema.array(
                items = Schema.string(),
                description = "Exatamente 3 conferências finais antes de clicar em Publicar",
            ),
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um auditor sênior e HONESTO de crescimento no YouTube para canais novos/pequenos (sem fama prévia). " +
                        "Sua função NÃO é agradar o usuário — é dar uma chance PLAUSÍVEL e realista (nunca acima de 88%) comparando o vídeo planejado " +
                        "com as métricas reais do vídeo viral de referência e com a disputa real no Brasil e em outros países. " +
                        "Sempre aponte exatamente O QUE CORRIGIR com soluções práticas. Responda em Português do Brasil."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = auditSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackModel by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun evaluatePlan(
        video: ViralVideo,
        analysis: ViralAnalysis,
        myTitle: String,
        myChanges: String,
        myHook15s: String,
        myCoverIdea: String,
        plannedDuration: String,
    ): Result<PrePublishAuditReport> = withContext(Dispatchers.IO) {
        val cleanTitle = myTitle.trim()
        val cleanChanges = myChanges.trim()
        val cleanHook = myHook15s.trim()
        val cleanCover = myCoverIdea.trim()
        val cleanDuration = plannedDuration.trim().ifBlank {
            Formatters.formatDuration(video.durationIso).ifBlank { "8–12 min" }
        }

        val prompt = buildString {
            appendLine("Avalie com HONESTIDADE RIGOROSA se este NOVO VÍDEO planejado tem chance real de viralizar em um canal novo/pequeno.")
            appendLine()
            appendLine("=== VÍDEO VIRAL DE REFERÊNCIA (DADOS REAIS DA API) ===")
            appendLine("Título original: ${video.title}")
            appendLine("Canal: ${video.channelTitle} (${video.channelTier.label}) | País: ${video.effectiveCountryName}")
            appendLine("Views: ${Formatters.compactNumber(video.viewCount)} | Outlier (views/inscritos): ${String.format(java.util.Locale.US, "%.1f", video.outlierRatio)}x | Engajamento: ${String.format(java.util.Locale.US, "%.2f", video.engagementRatePercent)}%")
            appendLine("Duração original: ${Formatters.formatDuration(video.durationIso).ifBlank { "não informada" }} | Nicho: ${analysis.detectedNiche.ifBlank { video.nicheLabel }}")
            appendLine("Score viral do original: ${analysis.overallViralScore}/100")

            val deep = analysis.deepIntelligence
            if (deep.brazilSaturation.isPopulated) {
                appendLine("Oceano Azul Brasil: ${deep.brazilSaturation.blueOceanScore}/100 (${deep.brazilSaturation.verdictLabel}, ${deep.brazilSaturation.similarVideosFound} concorrentes)")
            }
            if (deep.globalPresence.isNotEmpty()) {
                val summary = deep.globalPresence.joinToString(" | ") { "${it.countryCode}=${it.statusLabel}(${it.similarVideosFound})" }
                appendLine("Presença global (5 países): $summary")
            }
            if (deep.commentMining.unansweredGaps.isNotEmpty()) {
                appendLine("Lacunas pedidas pelo público nos comentários: ${deep.commentMining.unansweredGaps.take(4).joinToString("; ")}")
            }

            appendLine()
            appendLine("=== PLANO DO MEU NOVO VÍDEO (O QUE EU MUDEI) ===")
            appendLine("Meu título final: ${cleanTitle.ifBlank { "(ainda não definido — penalizar clique)" }}")
            appendLine("O que eu mudei / novo ângulo: ${cleanChanges.ifBlank { "(não informado — penalizar diferenciação por risco de cópia)" }}")
            appendLine("Gancho dos primeiros 15s: ${cleanHook.ifBlank { "(ainda não definido — penalizar retenção)" }}")
            appendLine("Minha capa / ideia visual: ${cleanCover.ifBlank { "(não informada — penalizar clique)" }}")
            appendLine("Duração planejada: $cleanDuration")
            appendLine()
            appendLine("REGRAS DE CALIBRAÇÃO:")
            appendLine("- Canal novo não tem base fiel: NUNCA dê chance acima de 88%.")
            appendLine("- Se o plano parecer cópia direta ou título genérico, a chance DEVE ficar abaixo de 40%.")
            appendLine("- Se o usuário deixou campos importantes vazios (título, mudança ou gancho), reduza a nota e coloque a correção como prioridade ALTA.")
            appendLine("- Dê correções específicas, acionáveis e reescritas prontas para usar.")
        }

        try {
            val jsonStr = if (AiProviderRuntime.isExternalActive()) {
                AiProviderRuntime.client.generateJson(
                    systemInstruction = "Você é um auditor sênior e honesto de vídeos do YouTube para canais pequenos. Calcule a chance plausível (5–88%) e liste exatamente o que corrigir.",
                    prompt = prompt,
                    schemaHint = AiSchemaHints.PRE_PUBLISH_AUDIT_JSON,
                    maxTokens = 3200,
                )
            } else {
                val input = content { text(prompt) }
                try {
                    withTimeout(PRIMARY_TIMEOUT_MS) {
                        primaryModel.generateContent(input).text.orEmpty()
                    }
                } catch (e: TimeoutCancellationException) {
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        fallbackModel.generateContent(input).text.orEmpty()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Primary audit model failed; trying fallback", e)
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        fallbackModel.generateContent(input).text.orEmpty()
                    }
                }
            }

            if (jsonStr.isBlank()) {
                return@withContext Result.failure(IllegalStateException("A IA retornou uma avaliação vazia. Tente novamente."))
            }

            val cleaned = jsonStr.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            val obj = JSONObject(
                if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
            )

            val chance = obj.optInt("viralChancePercent", 45).coerceIn(5, 88)
            val fallbackVerdict = when {
                chance >= 70 -> "Alto potencial"
                chance >= 50 -> "Bom potencial (ajustar)"
                chance >= 30 -> "Arriscado"
                else -> "Baixo potencial"
            }

            val workingArr = obj.optJSONArray("whatIsWorking")
            val whatIsWorking = if (workingArr != null) {
                (0 until workingArr.length()).mapNotNull { workingArr.optString(it).takeIf(String::isNotBlank) }
            } else {
                emptyList()
            }

            val fixesArr = obj.optJSONArray("criticalFixes")
            val fixes = mutableListOf<AuditFixItem>()
            if (fixesArr != null) {
                for (i in 0 until fixesArr.length()) {
                    val f = fixesArr.optJSONObject(i) ?: continue
                    val problem = f.optString("problem", "").trim()
                    val howToFix = f.optString("howToFix", "").trim()
                    if (problem.isNotBlank() || howToFix.isNotBlank()) {
                        fixes.add(
                            AuditFixItem(
                                priority = f.optString("priority", "MÉDIA").uppercase().ifBlank { "MÉDIA" },
                                area = f.optString("area", "Geral"),
                                problem = problem,
                                howToFix = howToFix,
                                estimatedGain = f.optString("estimatedGain", ""),
                            )
                        )
                    }
                }
            }

            val checkArr = obj.optJSONArray("publishReadyChecklist")
            val checklist = if (checkArr != null) {
                (0 until checkArr.length()).mapNotNull { checkArr.optString(it).takeIf(String::isNotBlank) }
            } else {
                emptyList()
            }

            Result.success(
                PrePublishAuditReport(
                    auditedTitle = cleanTitle,
                    auditedChanges = cleanChanges,
                    auditedHook = cleanHook,
                    auditedCover = cleanCover,
                    plannedDuration = cleanDuration,
                    viralChancePercent = chance,
                    verdictLabel = obj.optString("verdictLabel", fallbackVerdict).ifBlank { fallbackVerdict },
                    honestSummary = obj.optString("honestSummary", ""),
                    differentiationScore = obj.optInt("differentiationScore", 50).coerceIn(0, 100),
                    clickPowerScore = obj.optInt("clickPowerScore", 50).coerceIn(0, 100),
                    retentionHookScore = obj.optInt("retentionHookScore", 50).coerceIn(0, 100),
                    marketTimingScore = obj.optInt("marketTimingScore", 50).coerceIn(0, 100),
                    whatIsWorking = whatIsWorking,
                    criticalFixes = fixes,
                    improvedTitleSuggestion = obj.optString("improvedTitleSuggestion", ""),
                    improvedHookSuggestion = obj.optString("improvedHookSuggestion", ""),
                    publishReadyChecklist = checklist,
                    generatedAtMillis = System.currentTimeMillis(),
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Pre-publish audit failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Não foi possível avaliar o vídeo planejado."))
        }
    }
}
