package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AnglePivotMasterplan
import com.example.data.model.AngleTitleOption
import com.example.data.model.BrazilZeroSubBlueprint
import com.example.data.model.ChatMessage
import com.example.data.model.EmotionalTrigger
import com.example.data.model.Formatters
import com.example.data.model.NicheFormula
import com.example.data.model.NicheRadarResult
import com.example.data.model.PlaybookStep
import com.example.data.model.ScoringMath
import com.example.data.model.ScriptBlockGuide
import com.example.data.model.ViralAnalysis
import com.example.data.model.ViralPillarScores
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

private const val TAG = "ViralAiAnalyzer"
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

class ViralAiAnalyzer {

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "overallViralScore" to Schema.integer(description = "Pontuação geral de viralidade de 0 a 100"),
            "classification" to Schema.string(description = "Rótulo curto em PT-BR: Fenômeno Viral, Explosão de Alcance, Alta Tração, ou Crescimento Sólido"),
            "detectedNiche" to Schema.string(description = "Nicho principal e subnicho identificados em PT-BR"),
            "originCountry" to Schema.string(description = "Nome completo do país de origem real do vídeo/canal em PT-BR (ex.: Hong Kong, Estados Unidos, Japão, Brasil, Coreia do Sul, Reino Unido)"),
            "executiveSummary" to Schema.string(description = "Tese central rica e detalhada (3 a 4 frases) explicando exatamente por que o vídeo viralizou"),
            "subscriberFactorAnalysis" to Schema.string(description = "Análise honesta do efeito tamanho do canal: se for canal pequeno/médio que superou a própria base de inscritos, explique como rompeu a bolha algorítmica sem depender de fama; se for canal grande, separe claramente o que foi impulso natural da audiência fiel do que foi mérito real de viralização que atraiu não-inscritos"),
            "thumbnailVisualAnalysis" to Schema.string(description = "Análise visual profunda da thumbnail: paleta de cores, contraste, expressão/sujeito focal, legibilidade, enquadramento, curiosidade visual e o que faz o dedo parar no feed"),
            "titlePsychology" to Schema.string(description = "Dissecação psicológica palavra por palavra do título: lacuna de curiosidade, promessa, especificidade, tensão e gatilhos semânticos"),
            "clickSynergy" to Schema.string(description = "Como título e thumbnail trabalham em dupla complementar sem repetir informação para maximizar o CTR"),
            "emotionalTriggers" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Nome do gatilho emocional (ex.: Curiosidade, Espanto, Prova Social, Identificação, Urgência, Controvérsia)"),
                        "intensity" to Schema.integer(description = "Intensidade de 0 a 100"),
                        "explanation" to Schema.string(description = "Explicação específica de como esse vídeo ativa esse gatilho"),
                    )
                ),
                description = "Lista de 4 a 5 gatilhos psicológicos ativados pelo vídeo"
            ),
            "hookFirst30Seconds" to Schema.string(description = "Como o conceito/abertura ideal dos primeiros 30 segundos prende atenção imediata, valida a promessa do clique e impede o abandono"),
            "retentionStructure" to Schema.string(description = "Arquitetura narrativa provável que mantém o espectador até o final: loops abertos, escalada, micro-recompensas e payoff"),
            "algorithmSignals" to Schema.string(description = "Por que o algoritmo do YouTube recomendou em massa: análise de CTR, tempo de exibição, velocidade inicial, satisfação e engajamento"),
            "commentAndShareDrivers" to Schema.string(description = "O que leva as pessoas a comentarem, debaterem e enviarem esse vídeo no WhatsApp/grupos"),
            "replicablePlaybook" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "stepNumber" to Schema.integer(description = "Número sequencial do passo"),
                        "title" to Schema.string(description = "Título curto e direto do passo"),
                        "action" to Schema.string(description = "Instrução prática e acionável para aplicar essa mecânica em outro vídeo"),
                    )
                ),
                description = "Lista de 4 passos práticos e replicáveis para qualquer criador"
            ),
            "saturationAndAdaptation" to Schema.string(description = "Risco de saturação desse formato e como diferenciar para não parecer cópia"),
            "customNicheTip" to Schema.string(description = "Dica específica adaptando a fórmula para o nicho informado pelo usuário ou para um nicho diferente de alto potencial"),
            "keyTakeawayQuote" to Schema.string(description = "Uma única frase marcante que resume o segredo deste viral"),
            "scores" to Schema.obj(
                properties = mapOf(
                    "hookScore" to Schema.integer(description = "0 a 100"),
                    "thumbnailScore" to Schema.integer(description = "0 a 100"),
                    "titleScore" to Schema.integer(description = "0 a 100"),
                    "emotionScore" to Schema.integer(description = "0 a 100"),
                    "retentionScore" to Schema.integer(description = "0 a 100"),
                    "shareabilityScore" to Schema.integer(description = "0 a 100"),
                )
            ),
            "brazilBlueprint" to Schema.obj(
                properties = mapOf(
                    "adaptableNiches" to Schema.array(
                        items = Schema.string(),
                        description = "Exatamente 4 nichos brasileiros promissores para os quais essa fórmula viral se adapta muito bem (nomes curtos de 1 a 3 palavras, ex.: Finanças pessoais, Fitness em casa, Tecnologia barata, Culinária rápida)"
                    ),
                    "culturalBridge" to Schema.string(description = "Como adaptar o conceito, referências culturais, humor, ritmo e exemplos do país de origem (ex.: Hong Kong, EUA, Japão) para o público brasileiro de forma natural, sem parecer tradução literal"),
                    "howToMakeItBetter" to Schema.array(
                        items = Schema.string(),
                        description = "Exatamente 3 melhorias concretas e específicas para superar o vídeo original (ex.: lacunas, ritmo, profundidade, visual, ângulo mais forte)"
                    ),
                    "zeroSubTitleSuggestions" to Schema.array(
                        items = Schema.string(),
                        description = "Exatamente 3 opções de títulos prontos e magnéticos em PT-BR pensados especificamente para um canal com 0 inscritos onde ninguém conhece o criador"
                    ),
                    "zeroSubThumbnailConcept" to Schema.string(description = "Conceito visual exato da thumbnail em PT-BR (texto curto máximo 3 palavras, cores, composição, contraste e foco) para vencer no feed brasileiro sem usar rosto famoso"),
                    "zeroSubFirst15Seconds" to Schema.string(description = "Roteiro/gancho exato dos primeiros 15 segundos em PT-BR pronto para gravar, validando o clique imediatamente para retenção máxima"),
                    "zeroSubLaunchStrategy" to Schema.string(description = "Plano prático de lançamento para um canal com 0 inscritos: duração ideal (dentro de 3 a 20 min), SEO/busca vs navegação, como criar os primeiros vídeos para treinar o algoritmo e CTA natural"),
                    "biggestMistakeToAvoid" to Schema.string(description = "O maior erro que faz adaptações internacionais floparem no Brasil em canais começando do zero"),
                ),
                description = "Plano completo para recriar e superar este vídeo no Brasil começando com 0 inscritos"
            ),
        )
    )

    private val nicheRadarSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Diagnóstico direto em 1 frase sobre o que está explodindo neste nicho"),
            "formulas" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "formulaName" to Schema.string(description = "Nome criativo da fórmula viral"),
                        "whyItWorks" to Schema.string(description = "Por que prende atenção e gera cliques/compartilhamentos"),
                        "titleTemplate" to Schema.string(description = "Modelo de título preenchível"),
                        "emotionalHook" to Schema.string(description = "Principal emoção acionada"),
                    )
                ),
                description = "Exatamente 3 fórmulas virais de alto impacto para o nicho"
            ),
            "goldenRule" to Schema.string(description = "Regra de ouro acionável para se destacar neste nicho"),
        )
    )

    private val brazilBlueprintOnlySchema = Schema.obj(
        properties = mapOf(
            "adaptableNiches" to Schema.array(
                items = Schema.string(),
                description = "Exatamente 4 nichos brasileiros promissores para os quais essa fórmula viral se adapta muito bem (nomes curtos de 1 a 3 palavras)"
            ),
            "culturalBridge" to Schema.string(description = "Como adaptar o conceito, referências, humor e ritmo do vídeo original para o Brasil dentro do nicho pedido"),
            "howToMakeItBetter" to Schema.array(
                items = Schema.string(),
                description = "Exatamente 3 melhorias concretas para superar o original nesse nicho"
            ),
            "zeroSubTitleSuggestions" to Schema.array(
                items = Schema.string(),
                description = "Exatamente 3 títulos prontos em PT-BR pensados para canal com 0 inscritos nesse nicho"
            ),
            "zeroSubThumbnailConcept" to Schema.string(description = "Conceito visual completo da thumbnail para vencer no feed brasileiro sem rosto famoso nesse nicho"),
            "zeroSubFirst15Seconds" to Schema.string(description = "Roteiro pronto dos primeiros 15 segundos em PT-BR para esse nicho"),
            "zeroSubLaunchStrategy" to Schema.string(description = "Estratégia prática de lançamento para 0 inscritos (duração 3 a 20 min, SEO, sequência de vídeos)"),
            "biggestMistakeToAvoid" to Schema.string(description = "O maior erro a evitar ao adaptar essa fórmula para esse nicho no Brasil"),
        )
    )

    private val anglePivotSchema = Schema.obj(
        properties = mapOf(
            "originalAngle" to Schema.string(description = "Resumo direto do ângulo original do vídeo: o que ele promete, para quem fala e qual tensão central explora"),
            "newAngleName" to Schema.string(description = "Nome forte e claro do novo ângulo proposto"),
            "whyNewAngleWins" to Schema.string(description = "Por que mudar para esse novo ângulo tem alto potencial de viralização sem parecer cópia, mesmo em um canal pequeno ou com 0 inscritos"),
            "whatToKeep" to Schema.array(
                items = Schema.string(),
                description = "3 a 4 elementos psicológicos ou estruturais do vídeo original que DEVEM ser mantidos"
            ),
            "whatToChange" to Schema.array(
                items = Schema.string(),
                description = "3 a 4 elementos que DEVEM ser mudados para criar um vídeo 100% original e mais forte"
            ),
            "titleOptions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Título pronto em PT-BR usando o novo ângulo"),
                        "clickLogic" to Schema.string(description = "Em 1 frase: por que esse título gera clique e curiosidade"),
                    )
                ),
                description = "Exatamente 4 títulos prontos em PT-BR com lógicas de clique diferentes"
            ),
            "thumbnailMasterplan" to Schema.string(description = "Direção visual completa da thumbnail: elemento principal/expressão, lado esquerdo vs direito, contraste de cores, texto curto (máximo 3 palavras) e o que NÃO colocar"),
            "scriptBlocks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "phaseLabel" to Schema.string(description = "Minutagem e nome do bloco, ex.: 0:00 – 0:15 • Gancho"),
                        "goal" to Schema.string(description = "Objetivo estratégico deste bloco na cabeça do espectador"),
                        "scriptAndDirection" to Schema.string(description = "Fala exemplo pronta ou direção exata do que mostrar e dizer neste bloco"),
                        "retentionTrick" to Schema.string(description = "Micro-gancho, loop aberto ou corte que impede o abandono neste momento"),
                    )
                ),
                description = "Exatamente 6 blocos cronológicos cobrindo todo o vídeo do segundo 0 até o encerramento (escala de 3 a 20 min)"
            ),
            "editingAndPacing" to Schema.string(description = "Guia completo de edição: ritmo de cortes, B-roll, legendas, zooms, variação de energia, música e uso estratégico de silêncio"),
            "commentPromptInVideo" to Schema.string(description = "Pergunta ou provocação exata para falar no vídeo que gera comentários de debate"),
            "pinnedCommentTemplate" to Schema.string(description = "Texto pronto para o criador fixar nos comentários logo após publicar"),
            "publishingPlan" to Schema.string(description = "Plano completo de publicação para canal pequeno/0 inscritos: duração ideal, SEO (descrição e capítulos), como fazer as primeiras impressões engrenarem e qual vídeo sugerir no final"),
            "executionChecklist" to Schema.array(
                items = Schema.string(),
                description = "6 itens práticos e verificáveis para checar antes de apertar Publicar"
            ),
            "commonTraps" to Schema.array(
                items = Schema.string(),
                description = "Exatamente 3 erros fatais que matam a viralização quando alguém tenta mudar o ângulo de um vídeo"
            ),
            "metricsToWatch" to Schema.string(description = "Quais métricas olhar no YouTube Studio (primeiras 24h e 7 dias: CTR, retenção aos 30s, tempo médio) e exatamente o que mudar se cada uma estiver baixa"),
        )
    )

    private val analysisSystemInstruction = content {
        text(
            "Você é um estrategista sênior de crescimento no YouTube e analista forense de viralização. " +
                "Responda sempre em Português do Brasil com profundidade real, linguagem clara, editorial e zero clichês vagos. " +
                "Quando receber a imagem da thumbnail, descreva elementos visuais REAIS que você vê na imagem (cores, rostos, objetos, texto, contraste, composição). " +
                "Conecte cada afirmação aos dados reais do vídeo (título, canal, views, curtidas, comentários, taxa de engajamento, duração, descrição e tags). " +
                "Para pontuar os 6 pilares (0 a 100), siga SEMPRE esta rubrica fixa:\n" +
                "• 0–44: fraco ou ausente para viralizar.\n" +
                "• 45–64: mediano, depende de sorte ou base existente.\n" +
                "• 65–79: sólido, acima da média do nicho.\n" +
                "• 80–91: muito forte, alto poder de clique/retenção comprovado.\n" +
                "• 92–100: excepcional, nível fenômeno global."
        )
    }

    private fun createAnalysisModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = analysisSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = analysisSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryAnalysisModel by lazy {
        createAnalysisModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackAnalysisModel by lazy {
        createAnalysisModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun createRadarModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text("Você é um especialista em tendências e psicologia viral do YouTube. Responda em Português do Brasil com precisão estratégica.")
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = nicheRadarSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryRadarModel by lazy {
        createRadarModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackRadarModel by lazy {
        createRadarModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é o estrategista viral do ViralLens. Responda sempre em Português do Brasil de forma direta, prática e rica em exemplos " +
                        "baseando-se no vídeo analisado. Use parágrafos curtos e tópicos claros quando listar ideias."
                )
            },
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun createAnglePivotModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é o diretor criativo e estrategista sênior de retenção do YouTube do ViralLens. " +
                        "Sua missão é ensinar o criador passo a passo, em Português do Brasil, TUDO o que ele precisa fazer " +
                        "ao pegar um vídeo viral de referência e mudar o ângulo para criar um novo viral original. " +
                        "Seja extremamente claro, didático, completo e acionável — sem clichês vagos, com exemplos concretos, " +
                        "roteiro pronto, direção visual, edição, comentários, checklist e leitura de métricas."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = anglePivotSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryAnglePivotModel by lazy {
        createAnglePivotModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackAnglePivotModel by lazy {
        createAnglePivotModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun createBrazilModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um estrategista de crescimento no YouTube especializado no mercado brasileiro e em canais começando do zero (0 inscritos). " +
                        "Responda sempre em Português do Brasil com exemplos concretos, títulos prontos e zero clichês vagos."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = brazilBlueprintOnlySchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryBrazilModel by lazy {
        createBrazilModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackBrazilModel by lazy {
        createBrazilModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun fullCauseChainMessage(t: Throwable): String {
        return generateSequence(t) { it.cause }
            .take(5)
            .joinToString(" | ") { "${it::class.java.simpleName}: ${it.message.orEmpty()}" }
    }

    private fun hasNonTransientCause(t: Throwable): Boolean {
        val chain = fullCauseChainMessage(t).lowercase()
        return "app check" in chain ||
            "attestation" in chain ||
            NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(chain)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (hasNonTransientCause(e)) return false
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = fullCauseChainMessage(e).lowercase()
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        if (e is UnknownException) {
            val cause = e.cause
            if (cause is IOException) return true
            val chain = fullCauseChainMessage(e).lowercase()
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(chain) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in chain } ||
                "timeout" in chain ||
                "connection" in chain ||
                "stream" in chain ||
                "eof" in chain ||
                "unexpected" in chain
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error (${fullCauseChainMessage(e)}); falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun userFacingError(e: Exception, defaultMessage: String): String {
        val causeDetail = generateSequence<Throwable>(e) { it.cause }
            .drop(1)
            .mapNotNull { it.message?.takeIf(String::isNotBlank) }
            .firstOrNull()
        val base = e.localizedMessage?.takeIf(String::isNotBlank) ?: defaultMessage
        return if (e is UnknownException && !causeDetail.isNullOrBlank()) {
            "$base ($causeDetail)"
        } else {
            base
        }
    }

    suspend fun analyzeVideo(
        video: ViralVideo,
        thumbnailBitmap: Bitmap?,
        targetUserNiche: String = "",
        onProgressChars: (Int) -> Unit = {},
    ): Result<ViralAnalysis> {
        val metricsBlock = buildString {
            appendLine("Título: ${video.title}")
            appendLine("Canal: ${video.channelTitle}")
            if (video.hasSubscriberCount && video.subscriberCount > 0L) {
                appendLine("Inscritos do canal: ${Formatters.compactNumber(video.subscriberCount)} (${video.channelTier.label})")
                if (video.outlierRatio > 0.0) {
                    appendLine("Multiplicador Outlier (views / inscritos): ${Formatters.formatMultiplier(video.outlierRatio)}")
                }
            }
            appendLine("Nicho/Categoria: ${video.nicheLabel}")
            appendLine("País do canal/vídeo: ${video.effectiveCountryName} (${video.effectiveCountryCode}) | Região em alta: ${video.regionCode}")
            if (video.viewCount > 0L) appendLine("Visualizações: ${Formatters.compactNumber(video.viewCount)} (${video.viewCount})")
            if (video.likeCount > 0L) appendLine("Curtidas: ${Formatters.compactNumber(video.likeCount)} (${video.likeCount})")
            if (video.commentCount > 0L) appendLine("Comentários: ${Formatters.compactNumber(video.commentCount)} (${video.commentCount})")
            if (video.viewCount > 0L && (video.likeCount > 0L || video.commentCount > 0L)) {
                appendLine("Taxa de engajamento (likes+comentários/views): ${Formatters.percent(video.engagementRatePercent)}")
            }
            if (video.viewsPerHour > 0L) appendLine("Velocidade estimada: ${Formatters.compactNumber(video.viewsPerHour)} views/hora")
            val duration = Formatters.formatDuration(video.durationIso)
            if (duration.isNotBlank()) appendLine("Duração: $duration (${if (video.isShort) "Formato Short/curto" else "Vídeo longo"})")
            val published = Formatters.relativeTimePt(video.publishedAtIso)
            if (published.isNotBlank()) appendLine("Publicado: $published (${video.publishedAtIso})")
            if (video.tags.isNotEmpty()) appendLine("Tags: ${video.tags.joinToString(", ")}")
            if (video.description.isNotBlank()) appendLine("Trecho da descrição: ${video.description.take(700)}")
            if (targetUserNiche.isNotBlank()) {
                appendLine("Nicho que o usuário quer adaptar (preencha customNicheTip focado nisso): $targetUserNiche")
            } else {
                appendLine("Nenhum nicho específico informado pelo usuário; em customNicheTip sugira como adaptar essa fórmula para outro nicho forte.")
            }
        }

        val promptText = buildString {
            appendLine("Faça uma autópsia viral COMPLETA e RICA EM DETALHES deste vídeo do YouTube.")
            appendLine("Não importa o nicho — identifique os mecanismos invisíveis de atenção, psicologia, retenção e distribuição algorítmica.")
            appendLine("OBRIGATÓRIO em brazilBlueprint: imagine que este vídeo veio do país de origem (${video.regionCode}) e o usuário quer fazer uma versão para o BRASIL com um CANAL DE 0 INSCRITOS. Explique como adaptar culturalmente para o Brasil, exatamente 3 formas concretas de fazer um vídeo MELHOR que o original, 3 títulos prontos em PT-BR para quem não tem fama, conceito visual de thumbnail, roteiro dos primeiros 15 segundos, estratégia de lançamento para 0 inscritos (focado em 3 a 20 min) e o maior erro a evitar.")
            if (thumbnailBitmap != null) {
                appendLine("A imagem anexada é a thumbnail REAL do vídeo: analise cores, contraste, texto, expressão facial, foco visual e composição com detalhes concretos.")
            } else {
                appendLine("A thumbnail não pôde ser baixada; avalie no campo thumbnailVisualAnalysis os elementos visuais mais críticos que sustentariam esse título no feed e deixe claro que a imagem não foi recebida.")
            }
            appendLine()
            appendLine("DADOS DO VÍDEO:")
            append(metricsBlock)
        }

        val safeBitmap = thumbnailBitmap?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
        val inputContent = content {
            if (safeBitmap != null) {
                image(safeBitmap)
            }
            text(promptText)
        }

        return withContext(Dispatchers.IO) {
            try {
                val jsonString = if (AiProviderRuntime.isExternalActive()) {
                    AiProviderRuntime.client.generateJson(
                        systemInstruction = AiSchemaHints.ANALYSIS_SYSTEM,
                        prompt = promptText,
                        schemaHint = AiSchemaHints.ANALYSIS_JSON,
                        maxTokens = 6144,
                        onProgressChars = onProgressChars,
                    )
                } else {
                    try {
                        runWithFallback(
                            primary = primaryAnalysisModel,
                            fallback = fallbackAnalysisModel,
                        ) { model ->
                            val buffer = StringBuilder()
                            model.generateContentStream(inputContent).collect { chunk ->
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
                        Log.w(
                            TAG,
                            "Streaming returned UnknownException (${fullCauseChainMessage(streamError)}); retrying unary request",
                            streamError
                        )
                        withTimeout(FALLBACK_TIMEOUT_MS) {
                            fallbackAnalysisModel.generateContent(inputContent).text.orEmpty()
                        }
                    }
                }

                if (jsonString.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("A IA retornou uma resposta vazia. Tente novamente."))
                }

                Result.success(parseAnalysisJson(video.videoId, jsonString))
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Video analysis timed out after fallback", e)
                Result.failure(Exception("A análise demorou mais que o esperado. Verifique sua conexão e tente novamente."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to analyze video ${video.videoId}: ${fullCauseChainMessage(e)}", e)
                Result.failure(Exception(userFacingError(e, "Falha ao analisar o vídeo com IA.")))
            }
        }
    }

    suspend fun analyzeNichePatterns(nicheName: String): Result<NicheRadarResult> {
        val prompt = """
            Você está analisando o nicho "$nicheName" no YouTube.
            Explique as 3 fórmulas virais mais poderosas que funcionam hoje nesse nicho (ângulos, psicologia, modelos de título e gatilho emocional principal).
            Seja específico, evitando conselhos genéricos como "faça boa thumbnail".
        """.trimIndent()

        return try {
            val jsonString = if (AiProviderRuntime.isExternalActive()) {
                AiProviderRuntime.client.generateJson(
                    systemInstruction = AiSchemaHints.ANALYSIS_SYSTEM,
                    prompt = prompt,
                    schemaHint = AiSchemaHints.NICHE_RADAR_JSON,
                    maxTokens = 2048,
                )
            } else {
                runWithFallback(
                    primary = primaryRadarModel,
                    fallback = fallbackRadarModel,
                ) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        buffer.append(chunk.text.orEmpty())
                    }
                    buffer.toString()
                }
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Resposta vazia ao diagnosticar nicho."))
            }
            val json = JSONObject(jsonString)
            val formulasArr = json.optJSONArray("formulas")
            val formulas = mutableListOf<NicheFormula>()
            if (formulasArr != null) {
                for (i in 0 until formulasArr.length()) {
                    val obj = formulasArr.optJSONObject(i) ?: continue
                    formulas.add(
                        NicheFormula(
                            formulaName = obj.optString("formulaName", ""),
                            whyItWorks = obj.optString("whyItWorks", ""),
                            titleTemplate = obj.optString("titleTemplate", ""),
                            emotionalHook = obj.optString("emotionalHook", ""),
                        )
                    )
                }
            }
            Result.success(
                NicheRadarResult(
                    niche = nicheName,
                    headline = json.optString("headline", ""),
                    formulas = formulas,
                    goldenRule = json.optString("goldenRule", ""),
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Niche radar timed out", e)
            Result.failure(Exception("O diagnóstico do nicho expirou. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Niche radar failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Falha ao analisar fórmulas do nicho."))
        }
    }

    suspend fun streamFollowUp(
        video: ViralVideo,
        analysis: ViralAnalysis,
        history: List<ChatMessage>,
        userQuestion: String,
        onDelta: (String) -> Unit,
    ): Result<String> {
        val contextContent = content("user") {
            text(
                "Contexto do vídeo analisado:\n" +
                    "Título: ${video.title}\n" +
                    "Canal: ${video.channelTitle}\n" +
                    "Nicho: ${analysis.detectedNiche}\n" +
                    "Score viral: ${analysis.overallViralScore}/100 (${analysis.classification})\n" +
                    "Resumo da análise: ${analysis.executiveSummary}\n" +
                    "Título psicologia: ${analysis.titlePsychology}\n" +
                    "Thumbnail: ${analysis.thumbnailVisualAnalysis}\n" +
                    "Gancho 30s: ${analysis.hookFirst30Seconds}\n" +
                    "Responda às próximas perguntas usando este vídeo como referência."
            )
        }
        val ackContent = content("model") {
            text("Perfeito! Tenho toda a autópsia viral de \"${video.title}\" em mãos. O que você quer explorar ou adaptar?")
        }
        val chatHistory = buildList {
            add(contextContent)
            add(ackContent)
            history.forEach { msg ->
                if (msg.text.isNotBlank()) {
                    add(content(if (msg.isUser) "user" else "model") { text(msg.text) })
                }
            }
        }

        return try {
            val reply = if (AiProviderRuntime.isExternalActive()) {
                val contextIntro = "Contexto do vídeo analisado:\n" +
                    "Título: ${video.title}\n" +
                    "Canal: ${video.channelTitle}\n" +
                    "Nicho: ${analysis.detectedNiche}\n" +
                    "Score viral: ${analysis.overallViralScore}/100 (${analysis.classification})\n" +
                    "Resumo da análise: ${analysis.executiveSummary}\n" +
                    "Título psicologia: ${analysis.titlePsychology}\n" +
                    "Thumbnail: ${analysis.thumbnailVisualAnalysis}\n" +
                    "Gancho 30s: ${analysis.hookFirst30Seconds}"
                AiProviderRuntime.client.generateChatReply(
                    systemInstruction = AiSchemaHints.ANALYSIS_SYSTEM,
                    contextIntro = contextIntro,
                    history = history,
                    userQuestion = userQuestion,
                    maxTokens = 2048,
                    onDelta = onDelta,
                )
            } else {
                runWithFallback(
                    primary = primaryChatModel,
                    fallback = fallbackChatModel,
                ) { model ->
                    val chat = model.startChat(history = chatHistory)
                    val acc = StringBuilder()
                    chat.sendMessageStream(userQuestion).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            acc.append(delta)
                            onDelta(acc.toString())
                        }
                    }
                    acc.toString()
                }
            }
            if (reply.isBlank()) {
                Result.failure(IllegalStateException("A IA não retornou resposta."))
            } else {
                Result.success(reply)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Follow-up chat timed out", e)
            Result.failure(Exception("Tempo esgotado. Tente enviar sua pergunta novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Follow-up chat failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Falha no chat estratégico."))
        }
    }

    suspend fun generateAnglePivotPlan(
        video: ViralVideo,
        analysis: ViralAnalysis,
        angleHint: String,
        onProgressChars: (Int) -> Unit = {},
    ): Result<AnglePivotMasterplan> {
        val originLabel = analysis.originCountry.ifBlank { video.effectiveCountryName }
        val cleanHint = angleHint.trim()
        val promptText = buildString {
            appendLine("Monte um MANUAL COMPLETO E DIDÁTICO para o usuário pegar este vídeo viral de referência e MUDAR O ÂNGULO para viralizar no Brasil (incluindo se estiver começando com poucos ou 0 inscritos).")
            appendLine("O usuário pediu: \"quero tudo, preciso entender de tudo\" — explique o porquê de cada decisão de forma prática e fácil de executar.")
            appendLine()
            if (cleanHint.isNotBlank()) {
                appendLine("DIREÇÃO DE NOVO ÂNGULO ESCOLHIDA PELO USUÁRIO: $cleanHint")
            } else {
                appendLine("NENHUM ÂNGULO INFORMADO: invente e desenvolva o novo ângulo com MAIOR chance de viralização no Brasil que diferencie totalmente do original.")
            }
            appendLine()
            appendLine("VÍDEO ORIGINAL:")
            appendLine("- Título: ${video.title}")
            appendLine("- Canal: ${video.channelTitle} (${video.channelTier.label})")
            appendLine("- País de origem: $originLabel")
            appendLine("- Nicho: ${analysis.detectedNiche}")
            val duration = Formatters.formatDuration(video.durationIso)
            if (duration.isNotBlank()) appendLine("- Duração original: $duration")
            if (video.viewCount > 0L) appendLine("- Views: ${Formatters.compactNumber(video.viewCount)}")
            if (video.outlierRatio > 0.0) appendLine("- Multiplicador Outlier: ${Formatters.formatMultiplier(video.outlierRatio)}")
            appendLine("- Por que viralizou (resumo): ${analysis.executiveSummary}")
            appendLine("- Psicologia do título original: ${analysis.titlePsychology}")
            appendLine("- Gancho original: ${analysis.hookFirst30Seconds}")
            appendLine("- Retenção original: ${analysis.retentionStructure}")
            appendLine()
            appendLine("Entregue todos os campos preenchidos com máxima clareza, exemplos prontos em PT-BR e 6 blocos cronológicos do roteiro (cobrindo de 0:00 até o encerramento de um vídeo entre 3 e 20 min).")
        }

        return withContext(Dispatchers.IO) {
            try {
                val jsonString = if (AiProviderRuntime.isExternalActive()) {
                    AiProviderRuntime.client.generateJson(
                        systemInstruction = AiSchemaHints.ANALYSIS_SYSTEM,
                        prompt = promptText,
                        schemaHint = AiSchemaHints.ANGLE_PIVOT_JSON,
                        maxTokens = 6144,
                        onProgressChars = onProgressChars,
                    )
                } else {
                    try {
                        runWithFallback(
                            primary = primaryAnglePivotModel,
                            fallback = fallbackAnglePivotModel,
                        ) { model ->
                            val buffer = StringBuilder()
                            model.generateContentStream(promptText).collect { chunk ->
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
                        Log.w(
                            TAG,
                            "Angle pivot streaming hit UnknownException (${fullCauseChainMessage(streamError)}); retrying unary",
                            streamError
                        )
                        withTimeout(FALLBACK_TIMEOUT_MS) {
                            fallbackAnglePivotModel.generateContent(promptText).text.orEmpty()
                        }
                    }
                }

                if (jsonString.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("A IA retornou um plano vazio. Tente novamente."))
                }
                Result.success(parseAnglePivotJson(jsonString, cleanHint))
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Angle pivot generation timed out", e)
                Result.failure(Exception("A geração do plano demorou mais que o esperado. Tente novamente."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate angle pivot plan for ${video.videoId}: ${fullCauseChainMessage(e)}", e)
                Result.failure(Exception(userFacingError(e, "Falha ao gerar o plano de novo ângulo.")))
            }
        }
    }

    suspend fun regenerateBrazilBlueprintForNiche(
        video: ViralVideo,
        analysis: ViralAnalysis,
        targetNiche: String,
        onProgressChars: (Int) -> Unit = {},
    ): Result<BrazilZeroSubBlueprint> {
        val originLabel = analysis.originCountry.ifBlank { video.effectiveCountryName }
        val cleanNiche = targetNiche.trim()
        val promptText = buildString {
            appendLine("Reescreva o PLANO BRASIL • CANAL 0 INSCRITOS deste vídeo viral adaptando 100% para o nicho desejado pelo usuário.")
            appendLine("País de origem do vídeo original: $originLabel")
            appendLine("Nicho original do vídeo: ${analysis.detectedNiche}")
            if (cleanNiche.isNotBlank()) {
                appendLine("NICHO ESCOLHIDO PELO USUÁRIO (OBRIGATÓRIO adaptar tudo para ele): $cleanNiche")
            } else {
                appendLine("Nenhum nicho específico informado — adapte para o Brasil no nicho mais promissor e sugira 4 nichos extras em adaptableNiches.")
            }
            appendLine("Título original: ${video.title}")
            appendLine("Canal original: ${video.channelTitle} (${video.channelTier.label})")
            appendLine("Por que viralizou: ${analysis.executiveSummary}")
            appendLine("Psicologia do título: ${analysis.titlePsychology}")
            appendLine()
            appendLine("Entregue títulos prontos, thumbnail, gancho dos primeiros 15 segundos, 3 melhorias e estratégia de lançamento 100% focados no nicho alvo no Brasil (canal com 0 inscritos, vídeos de 3 a 20 min).")
        }

        return withContext(Dispatchers.IO) {
            try {
                val jsonString = if (AiProviderRuntime.isExternalActive()) {
                    AiProviderRuntime.client.generateJson(
                        systemInstruction = AiSchemaHints.ANALYSIS_SYSTEM,
                        prompt = promptText,
                        schemaHint = AiSchemaHints.BRAZIL_BLUEPRINT_JSON,
                        maxTokens = 3072,
                        onProgressChars = onProgressChars,
                    )
                } else {
                    try {
                        runWithFallback(
                            primary = primaryBrazilModel,
                            fallback = fallbackBrazilModel,
                        ) { model ->
                            val buffer = StringBuilder()
                            model.generateContentStream(promptText).collect { chunk ->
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
                        Log.w(
                            TAG,
                            "Brazil blueprint streaming hit UnknownException (${fullCauseChainMessage(streamError)}); retrying unary",
                            streamError
                        )
                        withTimeout(FALLBACK_TIMEOUT_MS) {
                            fallbackBrazilModel.generateContent(promptText).text.orEmpty()
                        }
                    }
                }

                if (jsonString.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("A IA retornou um plano vazio. Tente novamente."))
                }
                val bpObj = JSONObject(jsonString)
                Result.success(parseBrazilBlueprintObject(bpObj, targetNicheApplied = cleanNiche))
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Brazil blueprint regeneration timed out", e)
                Result.failure(Exception("A adaptação demorou mais que o esperado. Tente novamente."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to adapt Brazil blueprint for ${video.videoId}: ${fullCauseChainMessage(e)}", e)
                Result.failure(Exception(userFacingError(e, "Falha ao adaptar o Plano Brasil para esse nicho.")))
            }
        }
    }

    private fun parseBrazilBlueprintObject(
        bpObj: JSONObject,
        targetNicheApplied: String = "",
    ): BrazilZeroSubBlueprint {
        fun strList(key: String): List<String> {
            val arr = bpObj.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        }
        return BrazilZeroSubBlueprint(
            targetNicheApplied = targetNicheApplied.ifBlank { bpObj.optString("targetNicheApplied", "") },
            adaptableNiches = strList("adaptableNiches"),
            culturalBridge = bpObj.optString("culturalBridge", ""),
            howToMakeItBetter = strList("howToMakeItBetter"),
            zeroSubTitleSuggestions = strList("zeroSubTitleSuggestions"),
            zeroSubThumbnailConcept = bpObj.optString("zeroSubThumbnailConcept", ""),
            zeroSubFirst15Seconds = bpObj.optString("zeroSubFirst15Seconds", ""),
            zeroSubLaunchStrategy = bpObj.optString("zeroSubLaunchStrategy", ""),
            biggestMistakeToAvoid = bpObj.optString("biggestMistakeToAvoid", ""),
        )
    }

    private fun parseAnalysisJson(videoId: String, jsonString: String): ViralAnalysis {
        val obj = JSONObject(jsonString)
        val triggersArr = obj.optJSONArray("emotionalTriggers")
        val triggers = mutableListOf<EmotionalTrigger>()
        if (triggersArr != null) {
            for (i in 0 until triggersArr.length()) {
                val t = triggersArr.optJSONObject(i) ?: continue
                triggers.add(
                    EmotionalTrigger(
                        name = t.optString("name", "Curiosidade"),
                        intensity = t.optInt("intensity", 75).coerceIn(0, 100),
                        explanation = t.optString("explanation", ""),
                    )
                )
            }
        }

        val playbookArr = obj.optJSONArray("replicablePlaybook")
        val playbook = mutableListOf<PlaybookStep>()
        if (playbookArr != null) {
            for (i in 0 until playbookArr.length()) {
                val s = playbookArr.optJSONObject(i) ?: continue
                playbook.add(
                    PlaybookStep(
                        stepNumber = s.optInt("stepNumber", i + 1),
                        title = s.optString("title", "Passo ${i + 1}"),
                        action = s.optString("action", ""),
                    )
                )
            }
        }

        val scoresObj = obj.optJSONObject("scores") ?: JSONObject()
        val bpObj = obj.optJSONObject("brazilBlueprint")
        val blueprint = if (bpObj != null) {
            parseBrazilBlueprintObject(bpObj, targetNicheApplied = "")
        } else {
            BrazilZeroSubBlueprint()
        }
        val scores = ViralPillarScores(
            hookScore = scoresObj.optInt("hookScore", 70).coerceIn(0, 100),
            thumbnailScore = scoresObj.optInt("thumbnailScore", 70).coerceIn(0, 100),
            titleScore = scoresObj.optInt("titleScore", 70).coerceIn(0, 100),
            emotionScore = scoresObj.optInt("emotionScore", 70).coerceIn(0, 100),
            retentionScore = scoresObj.optInt("retentionScore", 70).coerceIn(0, 100),
            shareabilityScore = scoresObj.optInt("shareabilityScore", 70).coerceIn(0, 100),
        )
        // Always derive headline score & classification mathematically from the 6 pillar scores
        val deterministicScore = ScoringMath.computeOverallViralScore(scores)
        val deterministicClassification = ScoringMath.classifyViralScore(deterministicScore)
        return ViralAnalysis(
            videoId = videoId,
            overallViralScore = deterministicScore,
            classification = deterministicClassification,
            detectedNiche = obj.optString("detectedNiche", "Geral"),
            originCountry = obj.optString("originCountry", ""),
            executiveSummary = obj.optString("executiveSummary", ""),
            subscriberFactorAnalysis = obj.optString("subscriberFactorAnalysis", ""),
            thumbnailVisualAnalysis = obj.optString("thumbnailVisualAnalysis", ""),
            titlePsychology = obj.optString("titlePsychology", ""),
            clickSynergy = obj.optString("clickSynergy", ""),
            emotionalTriggers = triggers,
            hookFirst30Seconds = obj.optString("hookFirst30Seconds", ""),
            retentionStructure = obj.optString("retentionStructure", ""),
            algorithmSignals = obj.optString("algorithmSignals", ""),
            commentAndShareDrivers = obj.optString("commentAndShareDrivers", ""),
            replicablePlaybook = playbook,
            saturationAndAdaptation = obj.optString("saturationAndAdaptation", ""),
            customNicheTip = obj.optString("customNicheTip", ""),
            keyTakeawayQuote = obj.optString("keyTakeawayQuote", ""),
            scores = scores,
            brazilBlueprint = blueprint,
            analyzedAtMillis = System.currentTimeMillis(),
        )
    }

    private fun parseAnglePivotJson(jsonString: String, angleHint: String): AnglePivotMasterplan {
        val obj = JSONObject(jsonString)
        fun strList(key: String): List<String> {
            val arr = obj.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        }
        val titleArr = obj.optJSONArray("titleOptions")
        val titles = mutableListOf<AngleTitleOption>()
        if (titleArr != null) {
            for (i in 0 until titleArr.length()) {
                val t = titleArr.optJSONObject(i) ?: continue
                val titleText = t.optString("title", "")
                if (titleText.isNotBlank()) {
                    titles.add(
                        AngleTitleOption(
                            title = titleText,
                            clickLogic = t.optString("clickLogic", ""),
                        )
                    )
                }
            }
        }
        val blockArr = obj.optJSONArray("scriptBlocks")
        val blocks = mutableListOf<ScriptBlockGuide>()
        if (blockArr != null) {
            for (i in 0 until blockArr.length()) {
                val b = blockArr.optJSONObject(i) ?: continue
                val phase = b.optString("phaseLabel", "")
                if (phase.isNotBlank()) {
                    blocks.add(
                        ScriptBlockGuide(
                            phaseLabel = phase,
                            goal = b.optString("goal", ""),
                            scriptAndDirection = b.optString("scriptAndDirection", ""),
                            retentionTrick = b.optString("retentionTrick", ""),
                        )
                    )
                }
            }
        }
        return AnglePivotMasterplan(
            originalAngle = obj.optString("originalAngle", ""),
            newAngleName = obj.optString("newAngleName", "Novo Ângulo Viral"),
            angleDirectionHint = angleHint,
            whyNewAngleWins = obj.optString("whyNewAngleWins", ""),
            whatToKeep = strList("whatToKeep"),
            whatToChange = strList("whatToChange"),
            titleOptions = titles,
            thumbnailMasterplan = obj.optString("thumbnailMasterplan", ""),
            scriptBlocks = blocks,
            editingAndPacing = obj.optString("editingAndPacing", ""),
            commentPromptInVideo = obj.optString("commentPromptInVideo", ""),
            pinnedCommentTemplate = obj.optString("pinnedCommentTemplate", ""),
            publishingPlan = obj.optString("publishingPlan", ""),
            executionChecklist = strList("executionChecklist"),
            commonTraps = strList("commonTraps"),
            metricsToWatch = obj.optString("metricsToWatch", ""),
            generatedAtMillis = System.currentTimeMillis(),
        )
    }
}
