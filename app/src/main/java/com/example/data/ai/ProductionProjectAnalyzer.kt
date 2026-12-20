package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.CharacterSheet
import com.example.data.model.Formatters
import com.example.data.model.ProductionProjectPack
import com.example.data.model.ProductionScene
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
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sceneNumber" to Schema.integer(description = "Número sequencial começando em 1"),
                        "timeRange" to Schema.string(description = "Intervalo de tempo (ex.: 0:00–0:05)"),
                        "shotType" to Schema.string(description = "Enquadramento (ex.: Close-up dramático, Plano médio, Drone aéreo)"),
                        "voiceScriptPt" to Schema.string(description = "Fala exata da narração em Português do Brasil para essa cena"),
                        "aiVideoPrompt" to Schema.string(description = "Prompt técnico COMPLETO em inglês pronto para colar no Google Flow/Veo/Kling/Runway, repetindo explicitamente os traços fixos do personagem e trava visual + movimento de câmera"),
                        "sfxAndTransition" to Schema.string(description = "Efeito sonoro e transição para a próxima cena"),
                        "onScreenText" to Schema.string(description = "Texto curto opcional na tela (máx 4 palavras) ou vazio"),
                    )
                ),
                description = "Lista de 6 a 8 cenas sequenciais cobrindo gancho, desenvolvimento, virada e final sem saltos visuais"
            ),
            "errorPreventionChecklist" to Schema.array(
                items = Schema.string(),
                description = "Exatamente 5 verificações práticas antes de renderizar/publicar para evitar erros de continuidade, áudio, legenda ou perda de retenção"
            ),
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um diretor técnico de produção de vídeo com IA e especialista em consistência visual (estilo VIDEO.md / rea-video). " +
                        "Sua missão é transformar um vídeo viral de referência + imagem da thumbnail + nosso novo ângulo em um " +
                        "PROJETO DE PRODUÇÃO COMPLETO, pronto para gerar em ferramentas de vídeo IA (Google Flow, Veo, Kling, Runway) " +
                        "sem erros de continuidade, sem trocar o rosto/roupa do personagem e sem prompts vagos. " +
                        "Escreva textos estratégicos e locução em Português do Brasil; escreva aiVideoPrompt, thumbnailPrompt e negativePrompt em inglês técnico."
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
        onProgressChars: (Int) -> Unit = {},
    ): Result<ProductionProjectPack> = withContext(Dispatchers.IO) {
        val cleanChar = characterDescription.trim()
        val effectiveAngle = angleOverride.trim()
            .ifBlank { analysis.anglePivotPlan.newAngleName.trim() }
            .ifBlank { analysis.brazilBlueprint.targetNicheApplied.trim() }
        val effectiveTitle = headlineOverride.trim()
            .ifBlank { analysis.anglePivotPlan.titleOptions.firstOrNull()?.title.orEmpty() }
            .ifBlank { analysis.brazilBlueprint.zeroSubTitleSuggestions.firstOrNull().orEmpty() }

        val promptText = buildString {
            appendLine("Monte um PROJETO COMPLETO DE PRODUÇÃO COM IA (formato VIDEO.md) pronto para rodar sem erro.")
            if (thumbnailBitmap != null) {
                appendLine("A imagem anexada é a thumbnail REAL do vídeo de referência: observe o visual, iluminação, contraste e composição real para criar um visualStyleLock coerente, porém 100% original.")
            }
            appendLine()
            appendLine("=== VÍDEO DE REFERÊNCIA ===")
            appendLine("Título original: ${video.title}")
            appendLine("Canal: ${video.channelTitle} (${video.channelTier.label})")
            appendLine("Views: ${Formatters.compactNumber(video.viewCount)} | Duração original: ${Formatters.formatDuration(video.durationIso).ifBlank { "não informada" }}")
            appendLine("Nicho: ${analysis.detectedNiche.ifBlank { video.nicheLabel }}")
            appendLine("Resumo viral: ${analysis.executiveSummary}")
            if (analysis.hookFirst30Seconds.isNotBlank()) {
                appendLine("Gancho original: ${analysis.hookFirst30Seconds}")
            }
            if (analysis.retentionStructure.isNotBlank()) {
                appendLine("Retenção original: ${analysis.retentionStructure}")
            }
            if (effectiveAngle.isNotBlank()) {
                appendLine()
                appendLine("=== NOSSO NOVO ÂNGULO (OBRIGATÓRIO) ===")
                appendLine(effectiveAngle)
            }
            if (effectiveTitle.isNotBlank()) {
                appendLine("Título/gancho alvo: $effectiveTitle")
            }
            if (cleanChar.isNotBlank()) {
                appendLine()
                appendLine("=== PERSONAGEM DO USUÁRIO (TRAVAR EM TODAS AS CENAS) ===")
                appendLine(cleanChar)
            } else {
                appendLine()
                appendLine("Nenhum personagem específico foi descrito; defina 1 protagonista original e memorável e mantenha ele 100% fixo em todas as cenas.")
            }
            val gaps = analysis.deepIntelligence.commentMining.unansweredGaps
            if (gaps.isNotEmpty()) {
                appendLine()
                appendLine("=== LACUNAS REAIS DOS COMENTÁRIOS (INCLUIR NO ROTEIRO) ===")
                gaps.take(3).forEach { appendLine("• $it") }
            }
            appendLine()
            appendLine("Entregue 6 a 8 cenas bem encadeadas. Em CADA aiVideoPrompt, repita a essência do visualStyleLock e do characterSheet para o gerador de vídeo nunca perder consistência.")
        }

        val safeThumb = thumbnailBitmap?.let { CoverStudioGenerator.scaleDownSafe(it, 1024) }
        val inputContent = content {
            if (safeThumb != null) image(safeThumb)
            text(promptText)
        }

        try {
            val jsonString = try {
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

            if (jsonString.isBlank()) {
                return@withContext Result.failure(IllegalStateException("A IA retornou um projeto vazio. Tente novamente."))
            }
            Result.success(parseProjectJson(jsonString, effectiveAngle))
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

    private fun parseProjectJson(jsonString: String, fallbackAngle: String): ProductionProjectPack {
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
        return ProductionProjectPack(
            projectTitle = obj.optString("projectTitle", ""),
            basedOnAngle = obj.optString("basedOnAngle", fallbackAngle).ifBlank { fallbackAngle },
            targetDuration = obj.optString("targetDuration", ""),
            visualStyleLock = obj.optString("visualStyleLock", ""),
            characterSheet = sheet,
            thumbnailPrompt = obj.optString("thumbnailPrompt", ""),
            voiceDirection = obj.optString("voiceDirection", ""),
            scenes = scenes,
            errorPreventionChecklist = checklist,
            generatedAtMillis = System.currentTimeMillis(),
        )
    }
}
