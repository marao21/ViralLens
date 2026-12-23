package com.example.data.ai

import android.util.Log
import com.example.data.model.BrCompetitorVideo
import com.example.data.model.BrazilSaturationReport
import com.example.data.model.ChannelOutlierReport
import com.example.data.model.ChannelSpyReport
import com.example.data.model.CommentMiningReport
import com.example.data.model.DeepIntelligencePack
import com.example.data.model.Formatters
import com.example.data.model.ScoringMath
import com.example.data.model.TitleCtrEvaluation
import com.example.data.model.VideoComment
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

private const val TAG = "DeepIntelligenceAI"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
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

class DeepIntelligenceAnalyzer {

    private val deepIntelSchema = Schema.obj(
        properties = mapOf(
            "commentSentimentSummary" to Schema.string(description = "Resumo direto do clima emocional real dos comentários do vídeo"),
            "whatAudienceLoved" to Schema.array(
                items = Schema.string(),
                description = "3 pontos concretos que o público real mais amou, elogiou ou se identificou nos comentários"
            ),
            "unansweredGaps" to Schema.array(
                items = Schema.string(),
                description = "3 lacunas, críticas, dúvidas ou pedidos de parte 2 reais que surgiram nos comentários — ouro para superar o vídeo original"
            ),
            "recurringPhrases" to Schema.array(
                items = Schema.string(),
                description = "3 a 5 expressões ou palavras curtas recorrentes nos comentários para usar em títulos e ganchos"
            ),
            "blueOceanScore" to Schema.integer(description = "Índice de Oceano Azul no Brasil de 0 (totalmente saturado) a 100 (virgem/grande oportunidade)"),
            "saturationVerdict" to Schema.string(description = "Rótulo curto: Oceano Azul, Espaço Aberto, ou Mercado Saturado"),
            "saturationAdvice" to Schema.string(description = "Análise direta comparando o vídeo original com os concorrentes reais encontrados no Brasil e como entrar vencendo"),
            "channelPatternSummary" to Schema.string(description = "Diagnóstico do espião de canal: se este canal acerta repetidamente por método ou foi um único viral isolado, baseado nos vídeos recentes reais"),
            "repeatableFormat" to Schema.string(description = "Fórmula repetível identificada nos títulos/temas de maior desempenho do canal"),
            "bestDurationSweetSpot" to Schema.string(description = "Faixa de duração ideal comprovada pelos vídeos de maior view do canal (ex.: 8–12 min)"),
        )
    )

    private val ctrSchema = Schema.obj(
        properties = mapOf(
            "ctrScore" to Schema.integer(description = "Nota geral de potencial de CTR de 0 a 100 comparando com os concorrentes do feed"),
            "curiosityScore" to Schema.integer(description = "0 a 100: força da lacuna de curiosidade"),
            "clarityScore" to Schema.integer(description = "0 a 100: clareza instantânea em 1 segundo no celular"),
            "emotionScore" to Schema.integer(description = "0 a 100: impacto emocional ou urgência"),
            "verdict" to Schema.string(description = "Veredito curto: Clique Magnético, Bom Potencial, Mediano, ou Fraco no Feed"),
            "diagnosis" to Schema.string(description = "Explicação direta comparando seu título com os vídeos concorrentes reais do feed — o que está bom e o que está perdendo cliques"),
            "upgradedTitles" to Schema.array(
                items = Schema.string(),
                description = "Exatamente 3 versões mais agressivas e clicáveis em PT-BR do título testado"
            ),
        )
    )

    private val fastQueryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            systemInstruction = content {
                text("Retorne APENAS uma frase curta de busca em português do Brasil (2 a 5 palavras), sem aspas, sem pontuação final e sem explicações.")
            },
            generationConfig = generationConfig {
                maxOutputTokens = 64
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private fun createDeepIntelModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um analista forense de crescimento no YouTube especializado em dados reais de canais outliers, " +
                        "mineração de comentários e inteligência competitiva no Brasil. Responda sempre em Português do Brasil, " +
                        "usando APENAS os dados reais fornecidos (não invente números nem comentários)."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = deepIntelSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryDeepIntelModel by lazy { createDeepIntelModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackDeepIntelModel by lazy { createDeepIntelModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private fun createCtrModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um auditor técnico e consistente de CTR (taxa de clique) no YouTube Brasil. " +
                        "Avalie o título usando SEMPRE esta rubrica fixa de 0 a 100 (não chute valores aleatórios):\n" +
                        "• Clareza em 1s (clarityScore): 0–30 se usar pronomes vagos ('eles', 'isso', 'aquilo') ou esconder o tema/artista/nicho; " +
                        "31–55 se o tema ficar meio confuso; 56–79 se der para entender rápido; 80–100 se o objeto/tema/promessa ficar claro em 1 segundo no celular.\n" +
                        "• Curiosidade (curiosityScore): 0–30 se for genérico/clichê ('chocou todo mundo', 'incrível'); " +
                        "31–55 se despertar interesse leve; 56–79 se abrir uma pergunta real; 80–100 se criar lacuna específica impossível de ignorar.\n" +
                        "• Impacto emocional (emotionScore): 0–30 se for frio/vazio/clickbait gasto; " +
                        "31–55 se tiver emoção moderada; 56–79 se acionar surpresa, urgência, tensão ou identificação real; 80–100 se tiver alta carga emocional específica ao nicho.\n" +
                        "Penalize rigorosamente títulos desconectados do nicho ou vagos para um canal com 0 inscritos."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = ctrSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryCtrModel by lazy { createCtrModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackCtrModel by lazy { createCtrModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private fun fullCauseChainMessage(t: Throwable): String =
        generateSequence<Throwable>(t) { it.cause }
            .take(5)
            .joinToString(" | ") { "${it::class.java.simpleName}: ${it.message.orEmpty()}" }

    private fun hasNonTransientCause(t: Throwable): Boolean {
        val chain = fullCauseChainMessage(t).lowercase()
        return "app check" in chain ||
            "attestation" in chain ||
            NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(chain)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (hasNonTransientCause(e)) return false
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = fullCauseChainMessage(e).lowercase()
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        if (e is UnknownException) {
            if (e.cause is IOException) return true
            val msg = fullCauseChainMessage(e).lowercase()
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg } ||
                "timeout" in msg || "connection" in msg || "stream" in msg || "eof" in msg || "unexpected" in msg
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient error (${fullCauseChainMessage(e)}); falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun buildBrazilSearchQueryPt(video: ViralVideo, analysis: ViralAnalysis): String =
        withContext(Dispatchers.IO) {
            val fallbackQuery = video.title
                .replace(Regex("#\\S+"), "")
                .trim()
                .split(Regex("\\s+"))
                .take(5)
                .joinToString(" ")
            try {
                val prompt = "Traduza/adapte o tema central deste vídeo em UMA busca curta no YouTube do Brasil (2 a 5 palavras):\n" +
                    "Título: ${video.title}\nNicho: ${analysis.detectedNiche}"
                val raw = withTimeout(12_000L) {
                    fastQueryModel.generateContent(prompt).text.orEmpty()
                }
                raw.trim().replace("\"", "").replace("'", "").take(60).ifBlank { fallbackQuery }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Search query generation fallback used", e)
                fallbackQuery
            }
        }

    /**
     * Builds concise 2–5 word core-topic YouTube search queries for 5 major markets
     * (pt, en, es, fr, de) in one single fast call so we can detect whether the same
     * idea/topic already exists in other countries—even under different angles.
     */
    suspend fun buildGlobalSearchQueries(
        video: ViralVideo,
        analysis: ViralAnalysis,
    ): Map<String, String> = withContext(Dispatchers.IO) {
        val fallback = video.title
            .replace(Regex("#\\S+"), "")
            .trim()
            .split(Regex("\\s+"))
            .take(5)
            .joinToString(" ")
        val defaultMap = mapOf(
            "pt" to fallback,
            "en" to fallback,
            "es" to fallback,
            "fr" to fallback,
            "de" to fallback,
        )
        val prompt = """
            Converta o TEMA CENTRAL (sem depender de título literal ou ângulo) deste vídeo em 1 busca curta de 2 a 5 palavras no YouTube para cada idioma abaixo.
            Título: ${video.title}
            Nicho: ${analysis.detectedNiche}
            Responda APENAS JSON válido no formato:
            {"pt":"...","en":"...","es":"...","fr":"...","de":"..."}
        """.trimIndent()
        try {
            val raw = if (AiProviderRuntime.isExternalActive()) {
                AiProviderRuntime.client.generateJson(
                    systemInstruction = "Extraia o tema central em buscas curtas multilíngues (2 a 5 palavras) para o YouTube.",
                    prompt = prompt,
                    schemaHint = "{\"pt\":\"string\",\"en\":\"string\",\"es\":\"string\",\"fr\":\"string\",\"de\":\"string\"}",
                    maxTokens = 300,
                )
            } else {
                withTimeout(15_000L) {
                    fastQueryModel.generateContent(prompt).text.orEmpty()
                }
            }
            val cleaned = raw.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start < 0 || end <= start) return@withContext defaultMap
            val json = JSONObject(cleaned.substring(start, end + 1))
            buildMap {
                listOf("pt", "en", "es", "fr", "de").forEach { lang ->
                    val q = json.optString(lang, "")
                        .trim()
                        .replace("\"", "")
                        .replace("'", "")
                        .take(60)
                    put(lang, q.ifBlank { fallback })
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Global search query generation fallback used", e)
            defaultMap
        }
    }

    suspend fun analyzeDeepIntelligence(
        video: ViralVideo,
        analysis: ViralAnalysis,
        channelOutlier: ChannelOutlierReport,
        comments: List<VideoComment>,
        brQueryPt: String,
        brCompetitors: List<BrCompetitorVideo>,
        onProgressChars: (Int) -> Unit = {},
    ): Result<DeepIntelligencePack> {
        val prompt = buildString {
            appendLine("Analise os DADOS REAIS coletados diretamente da API do YouTube para este vídeo.")
            appendLine("Vídeo: ${video.title}")
            appendLine("Canal: ${video.channelTitle} (${video.channelTier.label})")
            appendLine("País de origem: ${analysis.originCountry.ifBlank { video.effectiveCountryName }}")
            appendLine("Views do vídeo: ${Formatters.compactNumber(video.viewCount)}")
            appendLine()
            appendLine("=== 1. DADOS REAIS DO CANAL (OUTLIER VS MEDIANA) ===")
            if (channelOutlier.hasData) {
                appendLine("Amostra de vídeos recentes analisados: ${channelOutlier.sampleSize}")
                appendLine("Mediana real do canal: ${Formatters.compactNumber(channelOutlier.channelMedianViews)} views")
                appendLine("Média real do canal: ${Formatters.compactNumber(channelOutlier.channelAvgViews)} views")
                appendLine("Outlier real deste vídeo (views / mediana): ${Formatters.formatMultiplier(channelOutlier.trueOutlierMultiplier)}")
                appendLine("Vídeos recentes que bateram >= 2x a mediana: ${channelOutlier.recentViralCount}")
                channelOutlier.topRecentVideos.forEach { mv ->
                    appendLine("• \"${mv.title}\" — ${Formatters.compactNumber(mv.viewCount)} views (${Formatters.formatDuration(mv.durationIso)}) [${Formatters.formatMultiplier(mv.outlierVsMedian)}]")
                }
            } else {
                appendLine("Histórico recente do canal indisponível; comente isso honestamente sem inventar números.")
            }
            appendLine()
            appendLine("=== 2. COMENTÁRIOS REAIS DO PÚBLICO (${comments.size} coletados) ===")
            if (comments.isNotEmpty()) {
                comments.take(30).forEach { c ->
                    appendLine("[${c.likeCount} likes] ${c.text}")
                }
            } else {
                appendLine("Nenhum comentário público disponível (podem estar desativados); diga isso claramente em commentSentimentSummary e dê 3 lacunas estratégicas baseadas no tema.")
            }
            appendLine()
            appendLine("=== 3. CONCORRÊNCIA REAL NO BRASIL (busca: \"$brQueryPt\") ===")
            if (brCompetitors.isNotEmpty()) {
                brCompetitors.forEach { comp ->
                    appendLine("• \"${comp.title}\" — ${comp.channelTitle} (${Formatters.compactNumber(comp.viewCount)} views)")
                }
            } else {
                appendLine("Poucos ou nenhum vídeo brasileiro encontrado para \"$brQueryPt\" — sinal forte de oceano azul.")
            }
        }

        return withContext(Dispatchers.IO) {
            try {
                val jsonString = if (AiProviderRuntime.isExternalActive()) {
                    AiProviderRuntime.client.generateJson(
                        systemInstruction = "Você é um analista forense do YouTube Brasil. Analise comentários reais, saturação brasileira e padrão do canal em PT-BR.",
                        prompt = prompt,
                        schemaHint = AiSchemaHints.DEEP_INTEL_JSON,
                        maxTokens = 3072,
                        onProgressChars = onProgressChars,
                    )
                } else {
                    try {
                        runWithFallback(primaryDeepIntelModel, fallbackDeepIntelModel) { model ->
                            val buffer = StringBuilder()
                            model.generateContentStream(prompt).collect { chunk ->
                                val delta = chunk.text
                                if (!delta.isNullOrEmpty()) {
                                    buffer.append(delta)
                                    onProgressChars(buffer.length)
                                }
                            }
                            buffer.toString()
                        }
                    } catch (streamError: UnknownException) {
                        if (hasNonTransientCause(streamError)) throw streamError
                        withTimeout(FALLBACK_TIMEOUT_MS) {
                            fallbackDeepIntelModel.generateContent(prompt).text.orEmpty()
                        }
                    }
                }

                if (jsonString.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Resposta vazia na inteligência profunda."))
                }
                val obj = JSONObject(jsonString)
                fun strList(key: String): List<String> {
                    val arr = obj.optJSONArray(key) ?: return emptyList()
                    return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
                }

                val topBr = brCompetitors.maxOfOrNull { it.viewCount } ?: 0L
                val avgBr = if (brCompetitors.isNotEmpty()) brCompetitors.map { it.viewCount }.average().toLong() else 0L
                val blueOcean = obj.optInt("blueOceanScore", 65).coerceIn(0, 100)

                val pack = DeepIntelligencePack(
                    channelOutlier = channelOutlier,
                    commentMining = CommentMiningReport(
                        commentsAnalyzed = comments.size,
                        sentimentSummary = obj.optString("commentSentimentSummary", ""),
                        whatAudienceLoved = strList("whatAudienceLoved"),
                        unansweredGaps = strList("unansweredGaps"),
                        recurringPhrases = strList("recurringPhrases"),
                    ),
                    brazilSaturation = BrazilSaturationReport(
                        searchQueryPt = brQueryPt,
                        similarVideosFound = brCompetitors.size,
                        topBrViews = topBr,
                        avgBrViews = avgBr,
                        blueOceanScore = blueOcean,
                        verdictLabel = ScoringMath.classifyBlueOceanScore(blueOcean),
                        strategicAdvice = obj.optString("saturationAdvice", ""),
                        competitors = brCompetitors.take(5),
                    ),
                    channelSpy = ChannelSpyReport(
                        isRepeatableChannel = channelOutlier.recentViralCount >= 2,
                        patternSummary = obj.optString("channelPatternSummary", ""),
                        repeatableFormat = obj.optString("repeatableFormat", ""),
                        bestDurationSweetSpot = obj.optString("bestDurationSweetSpot", ""),
                    ),
                    generatedAtMillis = System.currentTimeMillis(),
                )
                Result.success(pack)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Deep intelligence timed out", e)
                Result.failure(Exception("A investigação profunda demorou mais que o esperado. Tente novamente."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Deep intelligence failed: ${fullCauseChainMessage(e)}", e)
                Result.failure(Exception(e.localizedMessage ?: "Falha ao executar inteligência profunda."))
            }
        }
    }

    suspend fun evaluateTitleCtr(
        video: ViralVideo,
        analysis: ViralAnalysis,
        candidateTitle: String,
        competitors: List<String>,
    ): Result<TitleCtrEvaluation> {
        val cleanTitle = candidateTitle.trim()
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Digite um título para testar."))
        }
        val prompt = buildString {
            appendLine("Avalie este título candidato que o usuário quer usar no Brasil (canal pequeno / 0 inscritos):")
            appendLine("TÍTULO TESTADO: \"$cleanTitle\"")
            appendLine("Nicho: ${analysis.detectedNiche}")
            appendLine("Referência viral original: \"${video.title}\" (${Formatters.compactNumber(video.viewCount)} views)")
            if (competitors.isNotEmpty()) {
                appendLine("Títulos concorrentes no mesmo feed:")
                competitors.take(5).forEach { appendLine("• \"$it\"") }
            }
            appendLine("Compare diretamente se o título do usuário ganharia ou perderia o clique no feed e entregue 3 versões mais agressivas.")
        }

        return withContext(Dispatchers.IO) {
            try {
                val jsonString = if (AiProviderRuntime.isExternalActive()) {
                    AiProviderRuntime.client.generateJson(
                        systemInstruction = "Você é um especialista em CTR de títulos do YouTube Brasil. Avalie objetivamente o título em PT-BR.",
                        prompt = prompt,
                        schemaHint = AiSchemaHints.CTR_EVAL_JSON,
                        maxTokens = 1024,
                    )
                } else {
                    runWithFallback(primaryCtrModel, fallbackCtrModel) { model ->
                        val buffer = StringBuilder()
                        model.generateContentStream(prompt).collect { chunk ->
                            buffer.append(chunk.text.orEmpty())
                        }
                        buffer.toString()
                    }
                }
                if (jsonString.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Resposta vazia ao avaliar CTR."))
                }
                val obj = JSONObject(jsonString)
                val arr = obj.optJSONArray("upgradedTitles")
                val upgraded = if (arr != null) {
                    (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
                } else {
                    emptyList()
                }
                val curiosity = obj.optInt("curiosityScore", 50).coerceIn(0, 100)
                val clarity = obj.optInt("clarityScore", 50).coerceIn(0, 100)
                val emotion = obj.optInt("emotionScore", 50).coerceIn(0, 100)
                // Always derive overall CTR score & verdict mathematically so the headline matches the 3 bars
                val deterministicCtr = ScoringMath.computeCtrScore(curiosity, clarity, emotion)
                val deterministicVerdict = ScoringMath.classifyCtrScore(deterministicCtr)
                Result.success(
                    TitleCtrEvaluation(
                        testedTitle = cleanTitle,
                        ctrScore = deterministicCtr,
                        curiosityScore = curiosity,
                        clarityScore = clarity,
                        emotionScore = emotion,
                        verdict = deterministicVerdict,
                        diagnosis = obj.optString("diagnosis", ""),
                        upgradedTitles = upgraded,
                        evaluatedAtMillis = System.currentTimeMillis(),
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "CTR evaluation timed out", e)
                Result.failure(Exception("A avaliação de CTR demorou demais. Tente novamente."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "CTR evaluation failed: ${fullCauseChainMessage(e)}", e)
                Result.failure(Exception(e.localizedMessage ?: "Falha ao avaliar o título."))
            }
        }
    }
}
