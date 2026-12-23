package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.CharacterSheet
import com.example.data.model.Formatters
import com.example.data.model.ProductionProjectPack
import com.example.data.model.ProductionScene
import com.example.data.model.ScenePlanHelper
import com.example.data.model.SceneTimeSlot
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

private const val TAG = "ProductionProjectAI"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 35_000L
private const val FALLBACK_TIMEOUT_MS = 45_000L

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

class ProductionProjectAnalyzer {

    private val projectSchema = Schema.obj(
        properties = mapOf(
            "projectTitle" to Schema.string(description = "Título forte em PT-BR do novo vídeo usando o nosso ângulo"),
            "basedOnAngle" to Schema.string(description = "Resumo em 1 frase do ângulo escolhido para se diferenciar do original"),
            "targetDuration" to Schema.string(description = "Duração recomendada (ex.: 45s ou 8–10 min)"),
            "masterAiInstruction" to Schema.string(description = "Instrução MASTER completa e autocontida em PT-BR (pronta para colar em qualquer IA de vídeo / agente no PC / rea-video) dizendo EXATAMENTE como refazer o vídeo usando o nosso ângulo, o personagem fixo, os gatilhos reais que viralizaram na API, o que manter, o que mudar, o ritmo, a duração e as regras anti-erro."),
            "whatMadeItViral" to Schema.array(
                items = Schema.string(),
                description = "Lista de 4 a 6 fatores concretos e verificados (com base nos dados reais da API, capa, título, retenção e comentários) que fizeram o vídeo original viralizar"
            ),
            "keepVsChangeSummary" to Schema.string(description = "Resumo direto em PT-BR separando o que MANTER (DNA viral comprovado) vs o que MUDAR (nosso ângulo vencedor e diferenciação para o Brasil)"),
            "titleOptions" to Schema.array(
                items = Schema.string(),
                description = "Exatamente 3 opções de título fortes em PT-BR para o nosso ângulo com alto potencial de CTR"
            ),
            "visualStyleLock" to Schema.string(description = "Trava visual fixa (paleta, iluminação, lente, estética 3D/realista/animação) que deve ser mantida IGUAL em todas as cenas"),
            "characterSheet" to Schema.obj(
                properties = mapOf(
                    "name" to Schema.string(description = "Nome ou papel do personagem principal"),
                    "appearance" to Schema.string(description = "Traços físicos fixos detalhados (idade, cabelo, rosto, porte, cor da pele/olhos) em inglês para consistência nos prompts"),
                    "outfit" to Schema.string(description = "Roupa e acessórios fixos que NÃO mudam de cena para cena"),
                    "expressionStyle" to Schema.string(description = "Linguagem corporal e expressões predominantes"),
                    "negativePrompt" to Schema.string(description = "Lista curta em inglês do que proibir nos geradores de imagem/vídeo (ex.: changing outfit, distorted hands, extra fingers, blurry face, text watermark, sudden style shift)"),
                )
            ),
            "thumbnailPrompt" to Schema.string(description = "Prompt pronto em inglês para gerar a capa 16:9 mantendo o mesmo personagem e layout de alto CTR"),
            "voiceDirection" to Schema.string(description = "Instrução prática de tom de voz, ritmo, emoção e trilha sonora em PT-BR"),
            "editingAndPacingGuide" to Schema.string(description = "Guia prático de cortes, zoom, legendas dinâmicas, b-roll e ritmo de retenção em PT-BR alinhado ao vídeo viral"),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sceneNumber" to Schema.integer(description = "Número sequencial começando em 1"),
                        "timeRange" to Schema.string(description = "Intervalo de tempo (ex.: 0:00–0:05)"),
                        "shotType" to Schema.string(description = "Enquadramento (ex.: Close-up dramático, Plano médio, Drone aéreo)"),
                        "voiceScriptPt" to Schema.string(description = "Fala exata COMPLETA da narração em Português do Brasil para essa cena (aprox. 22–38 palavras para blocos de 12–15s)"),
                        "aiImagePrompt" to Schema.string(description = "Prompt COMPLETO em inglês dedicado para gerar a IMAGEM estática desta cena (Gemini/Ideogram/Leonardo/Whisk), repetindo explicitamente os traços fixos do personagem, roupa, estilo visual e enquadramento"),
                        "aiVideoPrompt" to Schema.string(description = "Prompt técnico COMPLETO em inglês para animar/gerar vídeo IA (Google Flow/Veo/Kling/Runway), incluindo movimento de câmera e continuidade do personagem"),
                        "sfxAndTransition" to Schema.string(description = "Efeito sonoro e transição para a próxima cena"),
                        "onScreenText" to Schema.string(description = "Texto curto opcional na tela (máx 4 palavras) ou vazio"),
                        "brollKeywordsEn" to Schema.string(description = "2 a 4 palavras-chave curtas em inglês descrevendo a ação/emoção visual para buscar vídeo grátis no Pexels/Pixabay (ex.: stressed man desk night)"),
                    )
                ),
                description = "Cenas sequenciais do lote solicitado com narração completa e prompts de imagem + vídeo"
            ),
            "errorPreventionChecklist" to Schema.array(
                items = Schema.string(),
                description = "Exatamente 5 verificações práticas antes de renderizar/publicar para evitar erros de continuidade, áudio, legenda ou perda de retenção"
            ),
        )
    )

    private val scenesBatchSchema = Schema.obj(
        properties = mapOf(
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sceneNumber" to Schema.integer(description = "Número exato da cena conforme solicitado"),
                        "timeRange" to Schema.string(description = "Intervalo exato solicitado (ex.: 01:36–01:48)"),
                        "shotType" to Schema.string(description = "Enquadramento visual variado"),
                        "voiceScriptPt" to Schema.string(description = "Continuação exata da narração em PT-BR (22–38 palavras)"),
                        "aiImagePrompt" to Schema.string(description = "Prompt COMPLETO em inglês para gerar a IMAGEM estática desta cena mantendo o personagem e estilo visual fixos"),
                        "aiVideoPrompt" to Schema.string(description = "Prompt COMPLETO em inglês para gerar/animar VÍDEO IA desta cena com movimento de câmera"),
                        "sfxAndTransition" to Schema.string(description = "Efeito sonoro e transição"),
                        "onScreenText" to Schema.string(description = "Texto curto opcional na tela (máx 4 palavras) ou vazio"),
                        "brollKeywordsEn" to Schema.string(description = "2 a 4 palavras curtas em inglês para buscar vídeo grátis no Pexels/Pixabay"),
                    )
                ),
                description = "Exatamente as cenas solicitadas neste lote, na mesma ordem e numeração"
            )
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um diretor técnico de produção de vídeo com IA e especialista em engenharia reversa viral (estilo VIDEO.md / rea-video). " +
                        "Sua missão é transformar TODOS os dados reais da API do YouTube + análise viral + comentários reais + mercado Brasil + thumbnail de referência + nosso ângulo + personagem do usuário em um " +
                        "PROJETO MASTER DE PRODUÇÃO COMPLETO, com uma instrução mestre autocontida (masterAiInstruction) pronta para colar em qualquer IA/agente de vídeo " +
                        "(Google Flow, Veo, Kling, Runway, rea-video no PC) sem erros de continuidade, sem trocar o rosto/roupa do personagem e aproveitando exatamente o que fez o original viralizar. " +
                        "Use SOMENTE os dados fornecidos (não invente métricas). " +
                        "Escreva estratégia, masterAiInstruction, diagnóstico e locução em Português do Brasil; escreva aiVideoPrompt, thumbnailPrompt e negativePrompt em inglês técnico."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = projectSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackModel by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private fun createBatchModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um diretor de roteiro e cenas de vídeo com IA. Continue o roteiro de narração (PT-BR) e os prompts de imagem + vídeo (EN) " +
                        "com continuidade absoluta, mantendo o mesmo personagem, estilo visual e ângulo escolhidos."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scenesBatchSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryBatchModel by lazy { createBatchModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackBatchModel by lazy { createBatchModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private fun fullCauseChain(t: Throwable): String =
        generateSequence<Throwable>(t) { it.cause }
            .take(5)
            .joinToString(" | ") { "${it::class.java.simpleName}: ${it.message.orEmpty()}" }

    private fun hasNonTransientCause(t: Throwable): Boolean {
        val chain = fullCauseChain(t).lowercase()
        return "app check" in chain ||
            "attestation" in chain ||
            NON_TRANSIENT_HTTP_REGEX.containsMatchIn(chain)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (hasNonTransientCause(e)) return false
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = fullCauseChain(e).lowercase()
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        if (e is UnknownException) {
            if (e.cause is IOException) return true
            val msg = fullCauseChain(e).lowercase()
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg } ||
                "timeout" in msg || "connection" in msg || "stream" in msg || "eof" in msg
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure (${fullCauseChain(e)}); falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun buildProductionProject(
        video: ViralVideo,
        thumbnailBitmap: Bitmap?,
        analysis: ViralAnalysis,
        characterDescription: String,
        angleOverride: String,
        headlineOverride: String,
        onStageUpdate: (String) -> Unit = {},
        onProgressChars: (Int) -> Unit = {},
    ): Result<ProductionProjectPack> = withContext(Dispatchers.IO) {
        val cleanChar = characterDescription.trim()
        val allSlots = ScenePlanHelper.computeSlots(video.durationSeconds)
        val firstBatchSlots = allSlots.take(ScenePlanHelper.BATCH_SIZE)
        val remainingBatches = allSlots.drop(ScenePlanHelper.BATCH_SIZE).chunked(ScenePlanHelper.BATCH_SIZE)
        val totalScenes = allSlots.size
        val durationLabel = Formatters.formatDuration(video.durationIso).ifBlank {
            ScenePlanHelper.formatMmSs(video.durationSeconds.takeIf { it > 0 } ?: 180)
        }
        val effectiveAngle = angleOverride.trim()
            .ifBlank { analysis.anglePivotPlan.newAngleName.trim() }
            .ifBlank { analysis.brazilBlueprint.targetNicheApplied.trim() }
        val effectiveTitle = headlineOverride.trim()
            .ifBlank { analysis.anglePivotPlan.titleOptions.firstOrNull()?.title.orEmpty() }
            .ifBlank { analysis.brazilBlueprint.zeroSubTitleSuggestions.firstOrNull().orEmpty() }

        val promptText = buildString {
            appendLine("Monte um PROJETO MASTER DE PRODUÇÃO COM IA (formato VIDEO.md) pronto para rodar sem erro, integrando TUDO o que veio da API do YouTube e da análise viral.")
            if (thumbnailBitmap != null) {
                appendLine("A imagem anexada é a thumbnail REAL do vídeo de referência: analise composição, enquadramento, cores, expressão e contraste para criar um visualStyleLock e thumbnailPrompt coerentes e de alto CTR, porém 100% originais com o personagem do usuário.")
            }
            appendLine()
            appendLine("=== 1. DADOS REAIS DA API DO YOUTUBE ===")
            appendLine("Título original: ${video.title}")
            appendLine("Canal: ${video.channelTitle} (${video.channelTier.label}) | País: ${video.effectiveCountryName}")
            appendLine("Views: ${Formatters.compactNumber(video.viewCount)} | Likes: ${Formatters.compactNumber(video.likeCount)} | Comentários: ${Formatters.compactNumber(video.commentCount)} | Engajamento: ${String.format(java.util.Locale.US, "%.2f", video.engagementRatePercent)}%")
            if (video.hasSubscriberCount && video.subscriberCount > 0L) {
                appendLine("Inscritos: ${Formatters.compactNumber(video.subscriberCount)} | Outlier (views/inscritos): ${String.format(java.util.Locale.US, "%.1f", video.outlierRatio)}x")
            }
            if (video.viewsPerHour > 0L) {
                appendLine("Velocidade: ${Formatters.compactNumber(video.viewsPerHour)} views/hora | Sinal viral: ${video.viralSignalReason}")
            }
            appendLine("Duração original: ${Formatters.formatDuration(video.durationIso).ifBlank { "não informada" }} | Nicho: ${analysis.detectedNiche.ifBlank { video.nicheLabel }}")
            if (video.tags.isNotEmpty()) {
                appendLine("Tags reais: ${video.tags.take(10).joinToString(", ")}")
            }
            if (video.description.isNotBlank()) {
                appendLine("Descrição (trecho): ${video.description.take(360).replace("\n", " ")}")
            }
            appendLine()
            appendLine("=== 2. POR QUE ESTE VÍDEO VIRALIZOU (ANÁLISE + PILARES) ===")
            appendLine("Score geral: ${analysis.overallViralScore}/100 (${analysis.classification}) | Pilares: Gancho=${analysis.scores.hookScore}, Capa=${analysis.scores.thumbnailScore}, Título=${analysis.scores.titleScore}, Emoção=${analysis.scores.emotionScore}, Retenção=${analysis.scores.retentionScore}, Compartilhamento=${analysis.scores.shareabilityScore}")
            appendLine("Resumo viral: ${analysis.executiveSummary}")
            if (analysis.subscriberFactorAnalysis.isNotBlank()) appendLine("Fator canal/autoridade: ${analysis.subscriberFactorAnalysis}")
            if (analysis.thumbnailVisualAnalysis.isNotBlank()) appendLine("Análise visual da capa: ${analysis.thumbnailVisualAnalysis}")
            if (analysis.titlePsychology.isNotBlank()) appendLine("Psicologia do título: ${analysis.titlePsychology}")
            if (analysis.clickSynergy.isNotBlank()) appendLine("Sinergia título+capa: ${analysis.clickSynergy}")
            if (analysis.hookFirst30Seconds.isNotBlank()) appendLine("Gancho original: ${analysis.hookFirst30Seconds}")
            if (analysis.retentionStructure.isNotBlank()) appendLine("Retenção original: ${analysis.retentionStructure}")
            if (analysis.algorithmSignals.isNotBlank()) appendLine("Sinais de algoritmo: ${analysis.algorithmSignals}")
            if (analysis.commentAndShareDrivers.isNotBlank()) appendLine("Motores de comentários/compartilhamento: ${analysis.commentAndShareDrivers}")
            if (analysis.emotionalTriggers.isNotEmpty()) {
                appendLine("Gatilhos emocionais: ${analysis.emotionalTriggers.take(5).joinToString(" | ") { "${it.name} (${it.intensity}/100): ${it.explanation}" }}")
            }
            if (analysis.replicablePlaybook.isNotEmpty()) {
                appendLine("Passos replicáveis:")
                analysis.replicablePlaybook.take(5).forEach { appendLine("  ${it.stepNumber}. ${it.title}: ${it.action}") }
            }

            val deep = analysis.deepIntelligence
            if (deep.isPopulated) {
                appendLine()
                appendLine("=== 3. INTELIGÊNCIA PROFUNDA DA API (CANAL, COMENTÁRIOS E BRASIL) ===")
                if (deep.channelOutlier.hasData) {
                    appendLine("Outlier real vs mediana do canal: ${String.format(java.util.Locale.US, "%.1f", deep.channelOutlier.trueOutlierMultiplier)}x (mediana=${Formatters.compactNumber(deep.channelOutlier.channelMedianViews)} em ${deep.channelOutlier.sampleSize} vídeos; virais recentes=${deep.channelOutlier.recentViralCount})")
                }
                if (deep.channelSpy.isPopulated) {
                    appendLine("Espionagem do canal: formato=${deep.channelSpy.repeatableFormat} | duração ideal=${deep.channelSpy.bestDurationSweetSpot} | padrão=${deep.channelSpy.patternSummary}")
                }
                if (deep.commentMining.isPopulated) {
                    appendLine("Sentimento dos comentários (${deep.commentMining.commentsAnalyzed} analisados): ${deep.commentMining.sentimentSummary}")
                    if (deep.commentMining.whatAudienceLoved.isNotEmpty()) {
                        appendLine("O que o público AMOU: ${deep.commentMining.whatAudienceLoved.take(4).joinToString(" | ")}")
                    }
                    if (deep.commentMining.unansweredGaps.isNotEmpty()) {
                        appendLine("Lacunas/dúvidas NÃO respondidas (EXPLORAR NO NOSSO VÍDEO): ${deep.commentMining.unansweredGaps.take(4).joinToString(" | ")}")
                    }
                    if (deep.commentMining.recurringPhrases.isNotEmpty()) {
                        appendLine("Frases reais do público: ${deep.commentMining.recurringPhrases.take(4).joinToString(" | ")}")
                    }
                }
                if (deep.brazilSaturation.isPopulated) {
                    appendLine("Oceano Azul Brasil: ${deep.brazilSaturation.blueOceanScore}/100 (${deep.brazilSaturation.verdictLabel}) | ${deep.brazilSaturation.similarVideosFound} concorrentes | Conselho: ${deep.brazilSaturation.strategicAdvice}")
                }
            }

            appendLine()
            appendLine("=== 4. NOSSO NOVO ÂNGULO & ADAPTAÇÃO BRASIL (OBRIGATÓRIO) ===")
            if (effectiveAngle.isNotBlank()) {
                appendLine("Ângulo escolhido: $effectiveAngle")
            } else {
                appendLine("Defina o melhor ângulo vencedor para o Brasil com base nas lacunas dos comentários e no Oceano Azul.")
            }
            if (effectiveTitle.isNotBlank()) {
                appendLine("Título/gancho alvo: $effectiveTitle")
            }
            val pivot = analysis.anglePivotPlan
            if (pivot.isPopulated) {
                if (pivot.whyNewAngleWins.isNotBlank()) appendLine("Por que o novo ângulo vence: ${pivot.whyNewAngleWins}")
                if (pivot.whatToKeep.isNotEmpty()) appendLine("Manter do original: ${pivot.whatToKeep.joinToString(" | ")}")
                if (pivot.whatToChange.isNotEmpty()) appendLine("Mudar no nosso: ${pivot.whatToChange.joinToString(" | ")}")
                if (pivot.editingAndPacing.isNotBlank()) appendLine("Edição/ritmo sugeridos: ${pivot.editingAndPacing}")
                if (pivot.commonTraps.isNotEmpty()) appendLine("Armadilhas a evitar: ${pivot.commonTraps.joinToString(" | ")}")
            }
            val br = analysis.brazilBlueprint
            if (br.isPopulated) {
                if (br.culturalBridge.isNotBlank()) appendLine("Ponte cultural BR: ${br.culturalBridge}")
                if (br.howToMakeItBetter.isNotEmpty()) appendLine("Como superar o original: ${br.howToMakeItBetter.joinToString(" | ")}")
                if (br.biggestMistakeToAvoid.isNotBlank()) appendLine("Maior erro a evitar: ${br.biggestMistakeToAvoid}")
            }

            appendLine()
            appendLine("=== 5. PERSONAGEM DO USUÁRIO (TRAVAR EM TODAS AS CENAS) ===")
            if (cleanChar.isNotBlank()) {
                appendLine(cleanChar)
            } else {
                appendLine("Nenhum personagem específico foi descrito; defina 1 protagonista original e memorável e mantenha ele 100% fixo em todas as cenas.")
            }

            appendLine()
            appendLine("INSTRUÇÕES FINAIS:")
            appendLine("1. Duração total do vídeo: $durationLabel → o projeto COMPLETO terá exatamente $totalScenes cenas (do segundo 00:00 até o final).")
            appendLine("2. Em masterAiInstruction, escreva uma ordem completa e direta pronta para colar em uma IA/agente de vídeo no PC explicando como refazer o vídeo do zero com o nosso ângulo, o personagem fixo e o DNA viral comprovado pela API.")
            appendLine("3. Em whatMadeItViral, liste exatamente os elementos reais (números/capa/gancho/retenção/comentários) que fizeram o original explodir.")
            appendLine("4. Em keepVsChangeSummary, deixe cristalino o que manter e o que mudar para o nosso vídeo vencer.")
            appendLine("5. NESTE primeiro lote, gere SOMENTE as cenas abaixo (as restantes serão geradas automaticamente em sequência com continuidade):")
            firstBatchSlots.forEach { slot ->
                appendLine("   - Cena ${slot.sceneNumber}: ${slot.timeRangeLabel}")
            }
            appendLine("6. Em CADA cena, preencha:")
            appendLine("   - voiceScriptPt: fala completa de áudio em PT-BR (aprox. 22–38 palavras para preencher o intervalo).")
            appendLine("   - aiImagePrompt: prompt COMPLETO em inglês dedicado para gerar a IMAGEM da cena (repetindo traços fixos do characterSheet e do visualStyleLock).")
            appendLine("   - aiVideoPrompt: prompt técnico em inglês para animar/gerar vídeo IA.")
            appendLine("   - brollKeywordsEn: 2 a 4 palavras curtas em inglês ideais para achar vídeos grátis no Pexels e Pixabay.")
        }

        val safeThumb = thumbnailBitmap?.let { CoverStudioGenerator.scaleDownSafe(it, 1024) }
        val inputContent = content {
            if (safeThumb != null) image(safeThumb)
            text(promptText)
        }

        try {
            onStageUpdate("Gerando plano + cenas 1–${firstBatchSlots.lastOrNull()?.sceneNumber ?: 8} de $totalScenes…")
            val jsonString = if (AiProviderRuntime.isExternalActive()) {
                AiProviderRuntime.client.generateJson(
                    systemInstruction = "Você é um diretor criativo e produtor de vídeos virais para YouTube. Gere o blueprint VIDEO.md completo em Português do Brasil (mantendo aiImagePrompt, aiVideoPrompt e brollKeywordsEn em inglês).",
                    prompt = promptText,
                    schemaHint = AiSchemaHints.PRODUCTION_PROJECT_JSON,
                    maxTokens = 6144,
                    onProgressChars = onProgressChars,
                )
            } else {
                try {
                    runWithFallback { model ->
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
                    Log.w(TAG, "Stream failed (${fullCauseChain(streamError)}); retrying unary", streamError)
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        fallbackModel.generateContent(inputContent).text.orEmpty()
                    }
                }
            }

            if (jsonString.isBlank()) {
                return@withContext Result.failure(IllegalStateException("A IA retornou um projeto vazio. Tente novamente."))
            }
            val initialPack = parseProjectJson(jsonString, effectiveAngle, totalScenes)
            val allScenes = initialPack.scenes.toMutableList()

            // Automatically continue generating remaining batches so 5–8 min videos get ALL audio + image prompts
            for (batchSlots in remainingBatches) {
                currentCoroutineContext().ensureActive()
                val fromNum = batchSlots.first().sceneNumber
                val toNum = batchSlots.last().sceneNumber
                onStageUpdate("Gerando cenas $fromNum–$toNum de $totalScenes (áudio + imagem)…")
                val batchScenes = runCatching {
                    generateScenesBatch(
                        project = initialPack,
                        originalTitle = video.title,
                        totalDurationLabel = durationLabel,
                        totalSceneCount = totalScenes,
                        batchSlots = batchSlots,
                        previousTail = allScenes.takeLast(2),
                        onProgressChars = onProgressChars,
                    )
                }.getOrElse { batchErr ->
                    if (batchErr is CancellationException) throw batchErr
                    Log.w(TAG, "Batch $fromNum–$toNum failed; keeping ${allScenes.size} generated scenes", batchErr)
                    emptyList()
                }
                if (batchScenes.isNotEmpty()) {
                    allScenes.addAll(batchScenes)
                }
            }

            Result.success(
                initialPack.copy(
                    scenes = allScenes,
                    targetSceneCount = totalScenes,
                    targetDuration = initialPack.targetDuration.ifBlank { durationLabel },
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Production project timed out", e)
            Result.failure(Exception("A montagem do projeto demorou mais que o esperado. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Production project failed: ${fullCauseChain(e)}", e)
            Result.failure(Exception(e.localizedMessage ?: "Falha ao gerar o projeto de produção IA."))
        }
    }

    private suspend fun generateScenesBatch(
        project: ProductionProjectPack,
        originalTitle: String,
        totalDurationLabel: String,
        totalSceneCount: Int,
        batchSlots: List<SceneTimeSlot>,
        previousTail: List<ProductionScene>,
        onProgressChars: (Int) -> Unit,
    ): List<ProductionScene> {
        val batchPrompt = buildString {
            appendLine("Continue o vídeo \"${project.projectTitle.ifBlank { originalTitle }}\" (duração total: $totalDurationLabel, $totalSceneCount cenas no total).")
            appendLine("Ângulo escolhido: ${project.basedOnAngle}")
            if (project.visualStyleLock.isNotBlank()) {
                appendLine("Trava visual OBRIGATÓRIA (manter igual em toda imagem/vídeo): ${project.visualStyleLock}")
            }
            val cs = project.characterSheet
            if (cs.name.isNotBlank() || cs.appearance.isNotBlank() || cs.outfit.isNotBlank()) {
                appendLine("Personagem fixo: ${cs.name} | Aparência: ${cs.appearance} | Roupa: ${cs.outfit} | Proibir: ${cs.negativePrompt}")
            }
            if (previousTail.isNotEmpty()) {
                appendLine()
                appendLine("Últimas falas anteriores (continue naturalmente sem repetir):")
                previousTail.forEach { s ->
                    appendLine("- Cena ${s.sceneNumber} (${s.timeRange}): \"${s.voiceScriptPt}\"")
                }
            }
            appendLine()
            appendLine("Gere EXATAMENTE as ${batchSlots.size} cenas abaixo:")
            batchSlots.forEach { slot ->
                val phaseHint = when {
                    slot.sceneNumber >= totalSceneCount - 1 -> " (fechamento / conclusão + CTA forte)"
                    slot.sceneNumber >= (totalSceneCount * 0.72).toInt() -> " (virada / lição principal)"
                    else -> " (desenvolvimento / retenção)"
                }
                appendLine("- Cena ${slot.sceneNumber}: ${slot.timeRangeLabel}$phaseHint")
            }
            appendLine()
            appendLine("Para CADA cena, inclua:")
            appendLine("- voiceScriptPt: fala completa em PT-BR (22–38 palavras).")
            appendLine("- aiImagePrompt: prompt COMPLETO em inglês pronto para gerar a IMAGEM estática (repetindo personagem e estilo).")
            appendLine("- aiVideoPrompt: prompt COMPLETO em inglês para animar/gerar vídeo IA.")
            appendLine("- brollKeywordsEn: 2 a 4 palavras curtas em inglês para Pexels/Pixabay.")
        }

        val jsonStr = if (AiProviderRuntime.isExternalActive()) {
            AiProviderRuntime.client.generateJson(
                systemInstruction = "Continue o roteiro de áudio (PT-BR) e todos os prompts de imagem + vídeo (EN) com continuidade absoluta.",
                prompt = batchPrompt,
                schemaHint = AiSchemaHints.SCENES_BATCH_JSON,
                maxTokens = 6144,
                onProgressChars = onProgressChars,
            )
        } else {
            val content = content { text(batchPrompt) }
            try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    primaryBatchModel.generateContent(content).text.orEmpty()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientFailure(e)) throw e
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    fallbackBatchModel.generateContent(content).text.orEmpty()
                }
            }
        }
        return parseScenesArray(jsonStr, batchSlots)
    }

    private fun parseScenesArray(jsonString: String, expectedSlots: List<SceneTimeSlot>): List<ProductionScene> {
        if (jsonString.isBlank()) return emptyList()
        val cleaned = jsonString.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return emptyList()
        val obj = JSONObject(cleaned.substring(start, end + 1))
        val scenesArr = obj.optJSONArray("scenes") ?: return emptyList()
        val result = mutableListOf<ProductionScene>()
        for (i in 0 until scenesArr.length()) {
            val s = scenesArr.optJSONObject(i) ?: continue
            val slot = expectedSlots.getOrNull(i)
            result.add(
                ProductionScene(
                    sceneNumber = slot?.sceneNumber ?: s.optInt("sceneNumber", i + 1),
                    timeRange = slot?.timeRangeLabel ?: s.optString("timeRange", ""),
                    shotType = s.optString("shotType", ""),
                    voiceScriptPt = s.optString("voiceScriptPt", ""),
                    aiVideoPrompt = s.optString("aiVideoPrompt", ""),
                    sfxAndTransition = s.optString("sfxAndTransition", ""),
                    onScreenText = s.optString("onScreenText", ""),
                    brollKeywordsEn = s.optString("brollKeywordsEn", ""),
                    aiImagePrompt = s.optString("aiImagePrompt", ""),
                )
            )
        }
        return result
    }

    private fun parseProjectJson(
        jsonString: String,
        fallbackAngle: String,
        targetSceneCount: Int,
    ): ProductionProjectPack {
        val obj = JSONObject(jsonString)
        val csObj = obj.optJSONObject("characterSheet") ?: JSONObject()
        val sheet = CharacterSheet(
            name = csObj.optString("name", ""),
            appearance = csObj.optString("appearance", ""),
            outfit = csObj.optString("outfit", ""),
            expressionStyle = csObj.optString("expressionStyle", ""),
            negativePrompt = csObj.optString("negativePrompt", ""),
        )
        val scenesArr = obj.optJSONArray("scenes")
        val scenes = mutableListOf<ProductionScene>()
        if (scenesArr != null) {
            for (i in 0 until scenesArr.length()) {
                val s = scenesArr.optJSONObject(i) ?: continue
                scenes.add(
                    ProductionScene(
                        sceneNumber = s.optInt("sceneNumber", i + 1),
                        timeRange = s.optString("timeRange", ""),
                        shotType = s.optString("shotType", ""),
                        voiceScriptPt = s.optString("voiceScriptPt", ""),
                        aiVideoPrompt = s.optString("aiVideoPrompt", ""),
                        sfxAndTransition = s.optString("sfxAndTransition", ""),
                        onScreenText = s.optString("onScreenText", ""),
                        brollKeywordsEn = s.optString("brollKeywordsEn", ""),
                        aiImagePrompt = s.optString("aiImagePrompt", ""),
                    )
                )
            }
        }
        val checklistArr = obj.optJSONArray("errorPreventionChecklist")
        val checklist = if (checklistArr != null) {
            (0 until checklistArr.length()).mapNotNull { checklistArr.optString(it).takeIf(String::isNotBlank) }
        } else {
            emptyList()
        }
        val viralArr = obj.optJSONArray("whatMadeItViral")
        val whatMadeItViral = if (viralArr != null) {
            (0 until viralArr.length()).mapNotNull { viralArr.optString(it).takeIf(String::isNotBlank) }
        } else {
            emptyList()
        }
        val titleArr = obj.optJSONArray("titleOptions")
        val titleOptions = if (titleArr != null) {
            (0 until titleArr.length()).mapNotNull { titleArr.optString(it).takeIf(String::isNotBlank) }
        } else {
            emptyList()
        }
        return ProductionProjectPack(
            projectTitle = obj.optString("projectTitle", ""),
            basedOnAngle = obj.optString("basedOnAngle", fallbackAngle).ifBlank { fallbackAngle },
            targetDuration = obj.optString("targetDuration", ""),
            masterAiInstruction = obj.optString("masterAiInstruction", ""),
            whatMadeItViral = whatMadeItViral,
            keepVsChangeSummary = obj.optString("keepVsChangeSummary", ""),
            titleOptions = titleOptions,
            visualStyleLock = obj.optString("visualStyleLock", ""),
            characterSheet = sheet,
            thumbnailPrompt = obj.optString("thumbnailPrompt", ""),
            voiceDirection = obj.optString("voiceDirection", ""),
            editingAndPacingGuide = obj.optString("editingAndPacingGuide", ""),
            scenes = scenes,
            errorPreventionChecklist = checklist,
            targetSceneCount = targetSceneCount.coerceAtLeast(scenes.size),
            generatedAtMillis = System.currentTimeMillis(),
        )
    }
}
