package com.example.data.ai

import android.util.Log
import com.example.data.model.BestPostingSchedule
import com.example.data.model.Formatters
import com.example.data.model.ShortClipSuggestion
import com.example.data.model.ShortsClipPlanReport
import com.example.data.model.TimestampEvidenceExtractor
import com.example.data.model.VideoComment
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

private const val TAG = "ShortsClipAI"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 30_000L
private const val FALLBACK_TIMEOUT_MS = 40_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
)

class ShortsClipAnalyzer {

    private val schema = Schema.obj(
        properties = mapOf(
            "honestyNotePt" to Schema.string(description = "1 frase transparente explicando qual evidência foi usada (roteiro, capítulos, comentários ou estimativa estrutural pela duração/título) e que a API pública do YouTube não expõe o áudio/retenção segundo a segundo."),
            "clips" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "startTimestamp" to Schema.string(description = "Início do corte em MM:SS (ex.: '00:15', '02:05') dentro da duração real"),
                        "endTimestamp" to Schema.string(description = "Fim do corte em MM:SS (ex.: '00:59', '02:55'), gerando corte de 25 a 59 segundos"),
                        "viralChancePercent" to Schema.integer(description = "Estimativa honesta e realista (15 a 86) do potencial deste trecho como Short"),
                        "suggestedTitlePt" to Schema.string(description = "Título forte e curto para o Short em PT-BR (máx 65 caracteres)"),
                        "hookOpeningPt" to Schema.string(description = "Frase ou texto exato na tela para os primeiros 2–3 segundos do Short"),
                        "whyItWorksPt" to Schema.string(description = "Por que este trecho segura atenção e leva cliques para o vídeo completo"),
                        "editTipPt" to Schema.string(description = "Instrução prática no CapCut/VN (enquadramento 9:16, legenda dinâmica, corte de pausas, zoom)"),
                        "hashtags" to Schema.array(
                            items = Schema.string(),
                            description = "Exatamente 3 hashtags curtas começando com # (ex.: #shorts, #misterio, #historiasreais)",
                        ),
                    )
                ),
                description = "Entre 2 e 5 cortes estratégicos para Shorts, ordenados do maior potencial para o menor",
            ),
            "postingSchedule" to Schema.obj(
                properties = mapOf(
                    "shortsWindowsPt" to Schema.array(
                        items = Schema.string(),
                        description = "2 a 3 melhores janelas de dia e horário (Brasília/BRT) para postar os Shorts deste nicho (ex.: 'Ter/Qui • 18:30–20:30', 'Sáb/Dom • 11:00–13:00')",
                    ),
                    "longVideoWindowPt" to Schema.string(description = "Melhor dia e horário (Brasília/BRT) para publicar o vídeo longo deste nicho"),
                    "spacingTipPt" to Schema.string(description = "Como espaçar os cortes gerados (ex.: soltar 1 Short a cada 24h após o vídeo longo, nunca todos no mesmo minuto)"),
                    "basisNotePt" to Schema.string(description = "Nota transparente dizendo que para canais novos (0 inscritos/poucos dados) estes horários usam o pico padrão do público brasileiro nesse nicho até o YouTube Studio ter dados próprios"),
                ),
                description = "Agenda recomendada de horários de postagem no Brasil (BRT) para o vídeo e seus cortes",
            ),
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um editor especialista em transformar vídeos longos do YouTube em cortes virais de Shorts (25 a 59 segundos). " +
                        "Seja 100% HONESTO: a API pública do YouTube entrega título, duração, descrição/capítulos, views, likes e comentários — ela NÃO entrega o áudio/vídeo bruto nem a curva privada de retenção do YouTube Studio. " +
                        "Use primeiro os timestamps reais encontrados no roteiro, capítulos da descrição ou comentários do público. " +
                        "Quando não houver roteiro/capítulos/comentários com timestamp, sugira janelas estruturais realistas (ex.: gancho/tensão inicial, virada do meio, clímax antes do final) deixando isso claro na nota de transparência. " +
                        "NUNCA ultrapasse a duração real do vídeo, NUNCA dê chance acima de 86%, e responda inteiramente em Português do Brasil."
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

    suspend fun suggestClips(
        video: ViralVideo,
        comments: List<VideoComment>,
        optionalTranscript: String = "",
        desiredClipCount: Int = 4,
    ): Result<ShortsClipPlanReport> = withContext(Dispatchers.IO) {
        val totalSeconds = video.durationSeconds.coerceAtLeast(30)
        val clampedCount = desiredClipCount.coerceIn(2, 5)
        val chapters = TimestampEvidenceExtractor.extractChaptersFromDescription(video.description)
        val commentHighlights = TimestampEvidenceExtractor.extractCommentTimestampHighlights(comments)
        val cleanTranscript = optionalTranscript.trim()

        val evidenceBasis = when {
            cleanTranscript.isNotBlank() && (chapters.isNotEmpty() || commentHighlights.isNotEmpty()) ->
                "Roteiro + Capítulos/Comentários + API real"
            cleanTranscript.isNotBlank() ->
                "Roteiro informado + API real"
            chapters.isNotEmpty() || commentHighlights.isNotEmpty() ->
                "Capítulos/Comentários + API real"
            else ->
                "Estimativa estrutural + API real (cole o roteiro para precisão exata)"
        }

        val prompt = buildString {
            appendLine("Sugira exatamente $clampedCount cortes estratégicos para SHORTS (25 a 59 segundos cada) a partir deste vídeo do YouTube.")
            appendLine()
            appendLine("=== DADOS REAIS DO VÍDEO (API DO YOUTUBE) ===")
            appendLine("Título: ${video.title}")
            appendLine("Canal: ${video.channelTitle}")
            appendLine("Duração real total: ${TimestampEvidenceExtractor.formatSecondsToMmSs(totalSeconds)} ($totalSeconds segundos)")
            appendLine("Views: ${video.viewCount} | Likes: ${video.likeCount} | Comentários: ${video.commentCount}")
            if (video.description.isNotBlank()) {
                appendLine("Descrição (trecho): ${video.description.take(900)}")
            }
            if (chapters.isNotEmpty()) {
                appendLine()
                appendLine("=== CAPÍTULOS REAIS DA DESCRIÇÃO ===")
                chapters.forEach { appendLine("- $it") }
            }
            if (commentHighlights.isNotEmpty()) {
                appendLine()
                appendLine("=== TIMESTAMPS CITADOS PELO PÚBLICO NOS COMENTÁRIOS ===")
                commentHighlights.forEach { appendLine("- $it") }
            }
            if (cleanTranscript.isNotBlank()) {
                appendLine()
                appendLine("=== ROTEIRO / TRANSCRIÇÃO INFORMADA PELO CRIADOR ===")
                appendLine(cleanTranscript.take(6500))
            }
            appendLine()
            appendLine("REGRAS:")
            appendLine("- Todos os tempos devem ficar entre 00:00 e ${TimestampEvidenceExtractor.formatSecondsToMmSs(totalSeconds)}.")
            appendLine("- Cada corte deve ter entre 25 e 59 segundos (ideal para Shorts).")
            appendLine("- Se o vídeo já for curto (<= 65s), proponha 2 cortes mais enxutos (15–40s) ou variação de gancho.")
            appendLine("- Ordene os cortes do MAIOR potencial estimado para o menor.")
            appendLine("- CANAL NOVO / 0 INSCRITOS: se houver 0 comentários ou poucas views, NÃO recuse nem deixe vazio — use a duração real, título, descrição/capítulos e nicho para sugerir cortes estruturais e preencha 'postingSchedule' com os melhores horários de pico no Brasil (BRT) para este tipo de conteúdo.")
            appendLine("- Base de evidência atual: $evidenceBasis.")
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
                return@withContext Result.failure(
                    IllegalStateException("A IA não retornou cortes para este vídeo. Tente novamente.")
                )
            }
            val obj = JSONObject(jsonStr.trim())
            val clipsArr = obj.optJSONArray("clips")
            val parsed = mutableListOf<ShortClipSuggestion>()
            if (clipsArr != null) {
                for (i in 0 until clipsArr.length()) {
                    val c = clipsArr.optJSONObject(i) ?: continue
                    val rawStart = TimestampEvidenceExtractor.parseTimestampToSeconds(c.optString("startTimestamp", "00:00"))
                    val rawEnd = TimestampEvidenceExtractor.parseTimestampToSeconds(c.optString("endTimestamp", "00:45"))
                    val safeStart = rawStart.coerceIn(0, (totalSeconds - 15).coerceAtLeast(0))
                    val maxEnd = minOf(totalSeconds, safeStart + 59)
                    val safeEnd = rawEnd.coerceIn((safeStart + 15).coerceAtMost(maxEnd), maxEnd)
                    val dur = (safeEnd - safeStart).coerceAtLeast(1)

                    val tagsArr = c.optJSONArray("hashtags")
                    val tags = if (tagsArr != null) {
                        (0 until tagsArr.length())
                            .mapNotNull { tagsArr.optString(it).trim().takeIf(String::isNotBlank) }
                            .take(3)
                    } else {
                        listOf("#shorts", "#historia", "#misterio")
                    }

                    parsed.add(
                        ShortClipSuggestion(
                            rank = i + 1,
                            startTimestamp = TimestampEvidenceExtractor.formatSecondsToMmSs(safeStart),
                            endTimestamp = TimestampEvidenceExtractor.formatSecondsToMmSs(safeEnd),
                            durationSeconds = dur,
                            viralChancePercent = c.optInt("viralChancePercent", 55).coerceIn(15, 86),
                            suggestedTitlePt = c.optString("suggestedTitlePt", "").ifBlank { "Corte #${i + 1} do vídeo" },
                            hookOpeningPt = c.optString("hookOpeningPt", ""),
                            whyItWorksPt = c.optString("whyItWorksPt", ""),
                            editTipPt = c.optString("editTipPt", ""),
                            hashtags = tags,
                        )
                    )
                }
            }

            if (parsed.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Não foi possível gerar os cortes agora. Tente novamente.")
                )
            }

            val sortedClips = parsed
                .sortedByDescending { it.viralChancePercent }
                .take(5)
                .mapIndexed { idx, clip -> clip.copy(rank = idx + 1) }

            val schedObj = obj.optJSONObject("postingSchedule")
            val shortsWinArr = schedObj?.optJSONArray("shortsWindowsPt")
            val shortsWindows = if (shortsWinArr != null) {
                (0 until shortsWinArr.length())
                    .mapNotNull { shortsWinArr.optString(it).trim().takeIf(String::isNotBlank) }
                    .take(4)
            } else {
                listOf("Seg a Sex • 18:30–20:30 (BRT)", "Sáb/Dom • 11:00–13:00 (BRT)")
            }
            val postingSchedule = BestPostingSchedule(
                shortsWindowsPt = shortsWindows.ifEmpty { listOf("Seg a Sex • 18:30–20:30 (BRT)") },
                longVideoWindowPt = schedObj?.optString("longVideoWindowPt", "").orEmpty()
                    .ifBlank { "Qua/Sáb/Dom • 19:00–20:00 (BRT)" },
                spacingTipPt = schedObj?.optString("spacingTipPt", "").orEmpty()
                    .ifBlank { "Solte 1 Short a cada 24h após o vídeo longo (nunca poste todos de uma vez)." },
                basisNotePt = schedObj?.optString("basisNotePt", "").orEmpty()
                    .ifBlank { "Horários baseados no pico padrão do público brasileiro nesse nicho (ideal para canal novo até o YouTube Studio gerar dados próprios)." },
            )

            val defaultHonesty = "A API pública do YouTube fornece título, duração, capítulos, views, likes e comentários — ela não entrega áudio nem curva privada de retenção."

            Result.success(
                ShortsClipPlanReport(
                    videoId = video.videoId,
                    videoTitle = video.title,
                    videoDurationLabel = Formatters.formatDuration(video.durationIso)
                        .ifBlank { TimestampEvidenceExtractor.formatSecondsToMmSs(totalSeconds) },
                    totalDurationSeconds = totalSeconds,
                    thumbnailUrl = video.thumbnailUrl,
                    viewCount = video.viewCount,
                    likeCount = video.likeCount,
                    commentCount = video.commentCount,
                    evidenceBasisLabel = evidenceBasis,
                    honestyNotePt = obj.optString("honestyNotePt", defaultHonesty).ifBlank { defaultHonesty },
                    detectedChaptersCount = chapters.size,
                    detectedCommentTimestampsCount = commentHighlights.size,
                    clips = sortedClips,
                    postingSchedule = postingSchedule,
                    fromCache = false,
                    generatedAtMillis = System.currentTimeMillis(),
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Shorts clip analysis timed out", e)
            Result.failure(Exception("A geração de cortes demorou demais. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Shorts clip analysis failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Não foi possível gerar cortes para Shorts."))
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
            Log.w(TAG, "Primary shorts clip model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary shorts clip model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }
}
