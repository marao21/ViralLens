package com.example.data.ai

import android.util.Log
import com.example.data.model.ChannelBrandKit
import com.example.data.model.ChannelMentionHelper
import com.example.data.model.ChapterLine
import com.example.data.model.Formatters
import com.example.data.model.HookVariant
import com.example.data.model.OpenLoopPoint
import com.example.data.model.PublishKitPack
import com.example.data.model.ViralAnalysis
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

private const val TAG = "PublishKitAI"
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

class PublishKitAnalyzer {

    private val schema = Schema.obj(
        properties = mapOf(
            "seoDescriptionPt" to Schema.string(description = "Descrição natural em PT-BR (3 a 5 linhas) usando palavras-chave do nicho sem spam, pronta para colar no YouTube Studio"),
            "creditsNotePt" to Schema.string(description = "Linha educada de créditos/menção em PT-BR citando EXATAMENTE os @canais fornecidos pelo usuário (deixe vazio se nenhum canal foi fornecido; NUNCA invente @handles)"),
            "chapters" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "timestamp" to Schema.string(description = "Ex.: '00:00', '00:45', '02:10'"),
                        "titlePt" to Schema.string(description = "Nome curto e intrigante do capítulo sem entregar o final"),
                    )
                ),
                description = "5 a 8 capítulos começando em 00:00 cobrindo a duração planejada",
            ),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "EXATAMENTE 3 hashtags relevantes começando com #",
            ),
            "videoTags" to Schema.array(
                items = Schema.string(),
                description = "12 a 18 tags de busca para o campo 'Tags' do YouTube Studio (sem #, curtas e naturais em PT-BR, sem ultrapassar 500 caracteres somadas)",
            ),
            "pinnedCommentPt" to Schema.string(description = "Comentário fixado em PT-BR com 1 pergunta polarizadora/curiosa para multiplicar respostas"),
            "endScreenHookPt" to Schema.string(description = "Fala pronta para os últimos 10–15s puxando o espectador para o próximo vídeo (sem dizer 'acabou' ou 'tchau')"),
            "nextEpisodeIdeaPt" to Schema.string(description = "Ideia de próximo episódio da mesma série para maratonar"),
            "hookVariants" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "style" to Schema.string(description = "Ex.: 'Mistério', 'Choque direto' ou 'Inversão'"),
                        "scriptPt" to Schema.string(description = "Abertura falada EXATA em PT-BR com 28 a 38 palavras (cabe em ~12–15 segundos!), sem 'oi gente'"),
                    )
                ),
                description = "Exatamente 3 variações fortes de gancho 0–15s",
            ),
            "openLoops" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "timestamp" to Schema.string(description = "Marca a cada ~45–60s (ex.: '00:45', '01:40', '02:35')"),
                        "openQuestionPt" to Schema.string(description = "Mini-pergunta ou tensão aberta que impede o público de fechar o vídeo"),
                        "payoffHintPt" to Schema.string(description = "Onde e como essa tensão é resolvida mais adiante"),
                    )
                ),
                description = "4 a 7 open loops distribuídos ao longo do vídeo",
            ),
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um estrategista de publicação e retenção do YouTube focado em canais novos/pequenos no Brasil. " +
                        "Crie um Kit de Publicação pronto para colar no YouTube Studio: descrição natural, capítulos intrigantes, " +
                        "EXATAMENTE 3 hashtags, comentário fixado, gancho da tela final (tempo de sessão), " +
                        "3 ganchos curtos de 28–38 palavras (~15s) e um mapa de open loops a cada ~45–60s. " +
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

    suspend fun generatePublishKit(
        video: ViralVideo,
        analysis: ViralAnalysis,
        brandKit: ChannelBrandKit,
        sourceChannelsRaw: String = "",
    ): Result<PublishKitPack> = withContext(Dispatchers.IO) {
        val parsedMentions = ChannelMentionHelper.parseMentions(sourceChannelsRaw)
        val targetTitle = analysis.productionProject.titleOptions.firstOrNull()
            ?: analysis.anglePivotPlan.titleOptions.firstOrNull()?.title
            ?: analysis.lastCtrEvaluation.testedTitle.takeIf(String::isNotBlank)
            ?: video.title
        val targetDuration = analysis.productionProject.targetDuration
            .ifBlank { Formatters.formatDuration(video.durationIso).ifBlank { "08:00" } }

        val prompt = buildString {
            appendLine("Gere o KIT COMPLETO DE PUBLICAÇÃO + MAPA DE OPEN LOOPS + 3 GANCHOS (0–15s).")
            appendLine()
            appendLine("Vídeo base: ${video.title}")
            appendLine("Nosso título alvo: $targetTitle")
            appendLine("Nicho: ${analysis.detectedNiche.ifBlank { video.nicheLabel }}")
            appendLine("Duração planejada: $targetDuration")
            if (analysis.anglePivotPlan.newAngleName.isNotBlank()) {
                appendLine("Nosso ângulo diferenciado: ${analysis.anglePivotPlan.newAngleName}")
            }
            if (brandKit.isConfigured) {
                appendLine("Identidade fixa do canal: ${brandKit.toMasterPromptSummary()}")
                if (brandKit.endScreenSignature.isNotBlank()) {
                    appendLine("Assinatura/estilo de tela final preferido: ${brandKit.endScreenSignature}")
                }
            }
            if (analysis.deepIntelligence.commentMining.unansweredGaps.isNotEmpty()) {
                appendLine("Dúvidas reais do público: ${analysis.deepIntelligence.commentMining.unansweredGaps.take(3).joinToString("; ")}")
            }
            if (parsedMentions.isNotEmpty()) {
                appendLine("Canais usados / mencionados (INCLUIR @ na linha de créditos): ${parsedMentions.joinToString(", ")}")
            }
            appendLine()
            appendLine("REGRAS: exatamente 3 hashtags; 12 a 18 tags curtas sem # para o campo Tags (até 500 caracteres somadas); cada gancho 0–15s DEVE ter 28–38 palavras (sem 'oi gente'); capítulos começando em 00:00; open loops a cada ~45–60s; NUNCA invente @canais que não foram informados.")
        }

        try {
            val jsonStr = runWithFallback { model ->
                val sb = StringBuilder()
                model.generateContentStream(content { text(prompt) }).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString()
            }
            if (jsonStr.isBlank()) {
                return@withContext Result.failure(IllegalStateException("A IA retornou um kit vazio."))
            }
            val obj = JSONObject(jsonStr.trim())

            val chArr = obj.optJSONArray("chapters")
            val chapters = if (chArr != null) {
                (0 until chArr.length()).mapNotNull { i ->
                    val c = chArr.optJSONObject(i) ?: return@mapNotNull null
                    val title = c.optString("titlePt", "").trim()
                    if (title.isBlank()) null else ChapterLine(c.optString("timestamp", "00:00"), title)
                }
            } else {
                emptyList()
            }

            val tagArr = obj.optJSONArray("hashtags")
            val hashtags = if (tagArr != null) {
                (0 until tagArr.length())
                    .mapNotNull { tagArr.optString(it).trim().takeIf(String::isNotBlank) }
                    .take(3)
            } else {
                emptyList()
            }

            val vtArr = obj.optJSONArray("videoTags")
            val videoTags = if (vtArr != null) {
                (0 until vtArr.length())
                    .mapNotNull { vtArr.optString(it).trim().removePrefix("#").trim().takeIf(String::isNotBlank) }
            } else {
                emptyList()
            }

            val hArr = obj.optJSONArray("hookVariants")
            val hooks = if (hArr != null) {
                (0 until hArr.length()).mapNotNull { i ->
                    val h = hArr.optJSONObject(i) ?: return@mapNotNull null
                    val script = h.optString("scriptPt", "").trim()
                    if (script.isBlank()) null else HookVariant(h.optString("style", "Gancho"), script)
                }
            } else {
                emptyList()
            }

            val lArr = obj.optJSONArray("openLoops")
            val loops = if (lArr != null) {
                (0 until lArr.length()).mapNotNull { i ->
                    val l = lArr.optJSONObject(i) ?: return@mapNotNull null
                    val q = l.optString("openQuestionPt", "").trim()
                    if (q.isBlank()) null else OpenLoopPoint(
                        timestamp = l.optString("timestamp", "00:45"),
                        openQuestionPt = q,
                        payoffHintPt = l.optString("payoffHintPt", ""),
                    )
                }
            } else {
                emptyList()
            }

            Result.success(
                PublishKitPack(
                    seoDescriptionPt = obj.optString("seoDescriptionPt", ""),
                    creditsNotePt = obj.optString("creditsNotePt", ""),
                    mentionedChannels = parsedMentions,
                    chapters = chapters,
                    hashtags = hashtags,
                    videoTags = videoTags,
                    pinnedCommentPt = obj.optString("pinnedCommentPt", ""),
                    endScreenHookPt = obj.optString("endScreenHookPt", ""),
                    nextEpisodeIdeaPt = obj.optString("nextEpisodeIdeaPt", ""),
                    hookVariants = hooks,
                    openLoops = loops,
                    generatedAtMillis = System.currentTimeMillis(),
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Publish kit generation timed out", e)
            Result.failure(Exception("A geração do Kit de Publicação demorou demais. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Publish kit generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Não foi possível gerar o Kit de Publicação."))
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
