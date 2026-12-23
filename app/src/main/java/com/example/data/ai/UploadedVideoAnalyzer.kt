package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.model.ChannelMentionHelper
import com.example.data.model.Formatters
import com.example.data.model.UploadedVideoAuditReport
import com.example.data.model.UploadedVideoMetadata
import com.example.data.model.VideoTimestampFix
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "UploadedVideoAI"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 38_000L
private const val FALLBACK_TIMEOUT_MS = 45_000L
private const val MAX_FRAME_WIDTH = 640
private const val STORYBOARD_FRAME_COUNT = 12
private const val SNIFF_BYTES_LIMIT = 96 * 1024
private const val MAX_TEMP_COPY_BYTES = 250L * 1024L * 1024L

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

private val VIDEO_EXTENSIONS = setOf(
    "mp4", "mov", "m4v", "mkv", "webm", "avi", "flv", "wmv", "ts", "m2ts",
    "3gp", "3g2", "ogv", "mpg", "mpeg", "vob", "asf", "f4v",
)

private data class SampledFrame(
    val timeMs: Long,
    val timestampLabel: String,
    val bitmap: Bitmap,
)

private data class SniffedVideoFormat(
    val container: String,
    val codec: String,
    val mimeType: String,
    val isVlcOnlyLikely: Boolean,
    val note: String,
)

class UploadedVideoAnalyzer {

    private val reportSchema = Schema.obj(
        properties = mapOf(
            "detectedTopic" to Schema.string(description = "O que o vídeo realmente mostra/fala em 1 frase curta"),
            "hookObservation" to Schema.string(description = "Descrição honesta do que acontece visualmente/no áudio nos primeiros 0–15 segundos"),
            "viralChancePercent" to Schema.integer(description = "Chance PLAUSÍVEL e realista (5 a 88) para um canal pequeno/novo viralizar com ESTE vídeo. Seja rigoroso e honesto: amador/lento/confuso = 10–35; bom mas com ajustes = 40–64; forte execução/gancho/ritmo = 65–88."),
            "verdictLabel" to Schema.string(description = "Exatamente um: 'Alto potencial', 'Bom potencial (ajustar)', 'Arriscado' ou 'Baixo potencial'"),
            "honestSummary" to Schema.string(description = "Veredito direto em PT-BR (2–3 frases) baseado no que você realmente viu/ouviu/leu."),
            "hookScore" to Schema.integer(description = "Nota 0–100 da força dos primeiros 0–15s para segurar o público"),
            "pacingScore" to Schema.integer(description = "Nota 0–100 do ritmo de cortes, variedade visual e progressão"),
            "visualAudioScore" to Schema.integer(description = "Nota 0–100 da qualidade de imagem, enquadramento, iluminação, legibilidade de textos e áudio"),
            "promiseClarityScore" to Schema.integer(description = "Nota 0–100 do quanto o vídeo entrega claramente o título/promessa e gera vontade de assistir até o fim"),
            "whatIsWorking" to Schema.array(
                items = Schema.string(),
                description = "3 a 4 pontos fortes reais observados neste vídeo",
            ),
            "timestampedFixes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "timestamp" to Schema.string(description = "Trecho exato observado (ex.: '00:00–00:08', '00:45', 'Final')"),
                        "priority" to Schema.string(description = "ALTA, MÉDIA ou BAIXA"),
                        "area" to Schema.string(description = "Ex.: Gancho, Ritmo, Visual, Legendas, Áudio, Retenção ou Final"),
                        "problem" to Schema.string(description = "O erro exato observado nesse momento do vídeo"),
                        "howToFix" to Schema.string(description = "Instrução prática de correção no editor (CapCut/VN)"),
                        "estimatedGain" to Schema.string(description = "Ganho realista estimado (ex.: '+8% a +14%')"),
                    )
                ),
                description = "3 a 6 correções priorizadas com timestamp real",
            ),
            "improvedTitleSuggestion" to Schema.string(description = "1 título mais forte e clicável em PT-BR para este vídeo (máx 70 caracteres)"),
            "improvedHookSuggestion" to Schema.string(description = "1 abertura pronta para os primeiros 15 segundos em PT-BR, direta ao ponto, sem 'oi gente'"),
            "readyYoutubeDescription" to Schema.string(description = "Descrição pronta para colar no YouTube Studio (3 a 5 linhas naturais em PT-BR despertando curiosidade sem entregar o final, baseada no vídeo real; NUNCA invente @handles)"),
            "suggestedHashtags" to Schema.array(
                items = Schema.string(),
                description = "EXATAMENTE 3 hashtags relevantes começando com # para o final da descrição",
            ),
            "videoTags" to Schema.array(
                items = Schema.string(),
                description = "12 a 18 tags de busca para o campo 'Tags' do YouTube Studio (sem #, curtas e naturais em PT-BR, somando até 500 caracteres)",
            ),
            "publishChecklist" to Schema.array(
                items = Schema.string(),
                description = "Exatamente 3 conferências finais antes de publicar este arquivo",
            ),
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um editor sênior e auditor HONESTO de retenção e viralização do YouTube para canais novos/pequenos. " +
                        "Você está analisando UM VÍDEO REAL enviado pelo criador (vídeo completo com áudio, storyboard de frames reais com timestamps, ou roteiro/fala quando o codec bloquear frames). " +
                        "Avalie com sinceridade apenas o que realmente recebeu — nunca invente cenas ou qualidades inexistentes, nunca dê chance acima de 88%, " +
                        "e sempre diga exatamente EM QUAL SEGUNDO/MINUTO está o problema e como corrigir no editor (CapCut/VN). " +
                        "REGRA DE PARADA: se o vídeo já estiver forte (>= 65%), dê sinal verde claro para postar sem refazer e trate sugestões como opcionais. Não invente erros para forçar o criador a refazer vídeo bom. " +
                        "Responda inteiramente em Português do Brasil."
                )
            },
            generationConfig = generationConfig {
                temperature = 0.0f
                responseMimeType = "application/json"
                responseSchema = reportSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackModel by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun extractMetadata(
        context: Context,
        uri: Uri,
    ): Result<UploadedVideoMetadata> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName = "video.mp4"
        var fileSizeBytes = 0L

        runCatching {
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx).ifBlank { displayName }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        fileSizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    }
                }
            }
        }

        if (fileSizeBytes <= 0L) {
            runCatching {
                resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length > 0L) fileSizeBytes = afd.length
                }
            }
        }

        val rawMime = resolver.getType(uri).orEmpty()
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
        val sniffed = sniffVideoFormat(context, uri, displayName, rawMime)

        // Reject obviously non-video files (PDF, JPG, TXT, etc.) while allowing any video container/octet-stream
        val looksLikeVideo = rawMime.startsWith("video/") ||
            ext in VIDEO_EXTENSIONS ||
            sniffed.container.isNotBlank()
        if (!looksLikeVideo) {
            return@withContext Result.failure(
                Exception("O arquivo \"$displayName\" não parece ser um vídeo. Escolha um arquivo de vídeo (.mp4, .mov, .mkv, .avi, .webm, .ts, .flv ou .wmv).")
            )
        }

        // Try 3 resilient retriever strategies: URI -> FileDescriptor -> local temp copy
        var durationMs = 0L
        var width = 0
        var height = 0
        var hasAudio = false
        var previewThumb: Bitmap? = null
        var decoded = false
        var decodedByVlc = false
        var vlcCodecOverride = ""

        val decodeAttempt = decodeMetadataResilient(context, uri, displayName, fileSizeBytes)
        if (decodeAttempt != null) {
            durationMs = decodeAttempt.durationMs
            width = decodeAttempt.width
            height = decodeAttempt.height
            hasAudio = decodeAttempt.hasAudio
            previewThumb = decodeAttempt.previewThumbnail
            decoded = decodeAttempt.decoded
        }

        // Fallback to LibVLC engine for MKV / AVI / FLV / WMV / TS / HEVC / AV1 files
        if (!decoded || durationMs <= 0L || width <= 0) {
            val vlcMeta = VlcVideoEngine.parseMetadata(
                context = context,
                uri = uri,
                displayName = displayName,
                fileSizeBytes = fileSizeBytes,
            )
            if (vlcMeta != null) {
                if (durationMs <= 0L && vlcMeta.durationMs > 0L) durationMs = vlcMeta.durationMs
                if (width <= 0 && vlcMeta.width > 0) width = vlcMeta.width
                if (height <= 0 && vlcMeta.height > 0) height = vlcMeta.height
                if (!hasAudio && vlcMeta.hasAudio) hasAudio = true
                if (vlcMeta.codec.isNotBlank()) vlcCodecOverride = vlcMeta.codec
                decoded = decoded || vlcMeta.durationMs > 0L || vlcMeta.width > 0
                decodedByVlc = true
            }
        }

        val finalCodec = vlcCodecOverride.ifBlank { sniffed.codec }
        val compatNote = if (decodedByVlc && previewThumb == null) {
            "Lido com sucesso pelo motor VLC (${sniffed.container.ifBlank { "vídeo" }}${if (finalCodec.isNotBlank()) " • $finalCodec" else ""})! " +
                if (fileSizeBytes in 1L..UploadedVideoMetadata.MAX_INLINE_VIDEO_BYTES) {
                    "Toque em 'Assistir com VLC' ou 'Analisar vídeo agora'."
                } else {
                    "Toque em 'Extrair 12 frames com VLC' antes de analisar para a IA ver o vídeo completo."
                }
        } else {
            buildCompatibilityNote(
                sniffed = sniffed,
                decoded = decoded,
                fileSizeBytes = fileSizeBytes,
            )
        }

        Result.success(
            UploadedVideoMetadata(
                uriString = uri.toString(),
                displayName = displayName,
                mimeType = sniffed.mimeType,
                fileSizeBytes = fileSizeBytes,
                durationMs = durationMs,
                width = width,
                height = height,
                hasAudio = hasAudio,
                previewThumbnail = previewThumb,
                detectedContainer = sniffed.container,
                detectedCodec = finalCodec,
                metadataDecoded = decoded,
                decodedByVlc = decodedByVlc,
                compatibilityNote = compatNote,
            )
        )
    }

    suspend fun analyzeUploadedVideo(
        context: Context,
        metadata: UploadedVideoMetadata,
        plannedTitle: String,
        targetNiche: String,
        referenceVideo: ViralVideo? = null,
        referenceAnalysis: ViralAnalysis? = null,
        spokenTranscript: String = "",
        usedChannelsRaw: String = "",
        preCapturedVlcFrames: List<Pair<Long, Bitmap>> = emptyList(),
        onStageChange: (String) -> Unit = {},
    ): Result<UploadedVideoAuditReport> = withContext(Dispatchers.IO) {
        val uri = Uri.parse(metadata.uriString)
        val cleanTitle = plannedTitle.trim()
        val cleanNiche = targetNiche.trim()
        val cleanTranscript = spokenTranscript.trim()
        val parsedCredits = ChannelMentionHelper.parseMentions(usedChannelsRaw)
        val hasPreCapturedVlc = preCapturedVlcFrames.isNotEmpty()
        val useInlineFullVideo = metadata.usesFullVideoMode && !hasPreCapturedVlc

        var sampledFrames: List<SampledFrame> = emptyList()
        var analysisModeLabel = "Storyboard 12 frames + Metadados"

        try {
            val promptHeader = buildPromptHeader(
                metadata = metadata,
                plannedTitle = cleanTitle,
                targetNiche = cleanNiche,
                referenceVideo = referenceVideo,
                referenceAnalysis = referenceAnalysis,
                fullVideoMode = useInlineFullVideo,
                spokenTranscript = cleanTranscript,
                visualsUnavailable = false,
            )

            val jsonStr: String = if (useInlineFullVideo) {
                onStageChange("Carregando vídeo completo (${metadata.fileSizeLabel})...")
                val videoBytes = readBytesBounded(context, uri, UploadedVideoMetadata.MAX_INLINE_VIDEO_BYTES)
                var inlineResult: String? = null
                if (videoBytes != null && videoBytes.isNotEmpty()) {
                    onStageChange("Enviando vídeo direto para a IA (aceita codecs do VLC)...")
                    val inlinePayload = content {
                        text(promptHeader)
                        inlineData(videoBytes, normalizeGeminiVideoMime(metadata.mimeType, metadata.detectedContainer))
                    }
                    try {
                        inlineResult = runWithFallback { model -> collectStream(model, inlinePayload) }
                        analysisModeLabel = "Vídeo completo + Áudio (${metadata.formatBadgeLabel.ifBlank { "direto" }})"
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Direct inline video failed (${e.message}); trying storyboard/transcript fallback")
                    }
                }

                if (!inlineResult.isNullOrBlank()) {
                    inlineResult
                } else {
                    onStageChange("Formato especial detectado — extraindo frames alternativos...")
                    sampledFrames = extractStoryboardFramesResilient(
                        context = context,
                        uri = uri,
                        displayName = metadata.displayName,
                        fileSizeBytes = metadata.fileSizeBytes,
                        knownDurationMs = metadata.durationMs,
                    )
                    if (sampledFrames.isNotEmpty()) {
                        analysisModeLabel = "Storyboard ${sampledFrames.size} frames + Metadados"
                        onStageChange("Enviando ${sampledFrames.size} frames reais para a IA avaliar...")
                        val framesPayload = buildFramesContent(promptHeader, sampledFrames)
                        runWithFallback { model -> collectStream(model, framesPayload) }
                    } else if (cleanTranscript.isNotBlank()) {
                        analysisModeLabel = "Roteiro + Título (codec ${metadata.formatBadgeLabel.ifBlank { "exótico" }} bloqueou frames)"
                        onStageChange("Analisando roteiro e estrutura (codec só abre no VLC)...")
                        val textOnlyPayload = content {
                            text(
                                buildPromptHeader(
                                    metadata = metadata,
                                    plannedTitle = cleanTitle,
                                    targetNiche = cleanNiche,
                                    referenceVideo = referenceVideo,
                                    referenceAnalysis = referenceAnalysis,
                                    fullVideoMode = false,
                                    spokenTranscript = cleanTranscript,
                                    visualsUnavailable = true,
                                )
                            )
                        }
                        runWithFallback { model -> collectStream(model, textOnlyPayload) }
                    } else {
                        return@withContext Result.failure(
                            Exception(buildUnreadableVideoError(metadata))
                        )
                    }
                }
            } else if (hasPreCapturedVlc) {
                val vlcSamples = preCapturedVlcFrames.mapNotNull { (ms, bmp) ->
                    if (bmp.isRecycled) null else SampledFrame(
                        timeMs = ms,
                        timestampLabel = formatMsToMmSs(ms),
                        bitmap = bmp,
                    )
                }
                analysisModeLabel = "Motor VLC (${vlcSamples.size} frames reais)"
                onStageChange("IA analisando ${vlcSamples.size} frames reais capturados pelo VLC...")
                val framesPayload = buildFramesContent(promptHeader, vlcSamples)
                runWithFallback { model -> collectStream(model, framesPayload) }
            } else {
                onStageChange("Extraindo ${STORYBOARD_FRAME_COUNT} frames reais (inclusive modo VLC/arquivo local)...")
                sampledFrames = extractStoryboardFramesResilient(
                    context = context,
                    uri = uri,
                    displayName = metadata.displayName,
                    fileSizeBytes = metadata.fileSizeBytes,
                    knownDurationMs = metadata.durationMs,
                )
                if (sampledFrames.isNotEmpty()) {
                    analysisModeLabel = "Storyboard ${sampledFrames.size} frames + Metadados"
                    onStageChange("IA analisando ritmo, visual e gancho de ${metadata.durationLabel}...")
                    val framesPayload = buildFramesContent(promptHeader, sampledFrames)
                    runWithFallback { model -> collectStream(model, framesPayload) }
                } else if (cleanTranscript.isNotBlank()) {
                    analysisModeLabel = "Roteiro + Título (codec ${metadata.formatBadgeLabel.ifBlank { "exótico" }} bloqueou frames)"
                    onStageChange("Codec não nativo — analisando roteiro e gancho informados...")
                    val textOnlyPayload = content {
                        text(
                            buildPromptHeader(
                                metadata = metadata,
                                plannedTitle = cleanTitle,
                                targetNiche = cleanNiche,
                                referenceVideo = referenceVideo,
                                referenceAnalysis = referenceAnalysis,
                                fullVideoMode = false,
                                spokenTranscript = cleanTranscript,
                                visualsUnavailable = true,
                            )
                        )
                    }
                    runWithFallback { model -> collectStream(model, textOnlyPayload) }
                } else {
                    return@withContext Result.failure(
                        Exception(buildUnreadableVideoError(metadata))
                    )
                }
            }

            if (jsonStr.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("A IA retornou uma análise vazia. Tente novamente.")
                )
            }

            val obj = JSONObject(jsonStr.trim())
            val chance = obj.optInt("viralChancePercent", 42).coerceIn(5, 88)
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

            val fixesArr = obj.optJSONArray("timestampedFixes")
            val fixes = mutableListOf<VideoTimestampFix>()
            if (fixesArr != null) {
                for (i in 0 until fixesArr.length()) {
                    val f = fixesArr.optJSONObject(i) ?: continue
                    val problem = f.optString("problem", "").trim()
                    val howToFix = f.optString("howToFix", "").trim()
                    if (problem.isNotBlank() || howToFix.isNotBlank()) {
                        fixes.add(
                            VideoTimestampFix(
                                timestamp = f.optString("timestamp", "Geral").ifBlank { "Geral" },
                                priority = f.optString("priority", "MÉDIA").uppercase().ifBlank { "MÉDIA" },
                                area = f.optString("area", "Geral").ifBlank { "Geral" },
                                problem = problem,
                                howToFix = howToFix,
                                estimatedGain = f.optString("estimatedGain", ""),
                            )
                        )
                    }
                }
            }

            val checkArr = obj.optJSONArray("publishChecklist")
            val checklist = if (checkArr != null) {
                (0 until checkArr.length()).mapNotNull { checkArr.optString(it).takeIf(String::isNotBlank) }
            } else {
                emptyList()
            }
            val tagsArr = obj.optJSONArray("suggestedHashtags")
            val suggestedTags = if (tagsArr != null) {
                (0 until tagsArr.length())
                    .mapNotNull { tagsArr.optString(it).trim().takeIf(String::isNotBlank) }
                    .take(3)
            } else {
                emptyList()
            }
            val vTagsArr = obj.optJSONArray("videoTags")
            val videoTags = if (vTagsArr != null) {
                (0 until vTagsArr.length())
                    .mapNotNull { vTagsArr.optString(it).trim().removePrefix("#").trim().takeIf(String::isNotBlank) }
            } else {
                emptyList()
            }

            Result.success(
                UploadedVideoAuditReport(
                    fileName = metadata.displayName,
                    durationLabel = metadata.durationLabel,
                    resolutionLabel = metadata.resolutionLabel,
                    aspectLabel = metadata.aspectLabel,
                    fileSizeLabel = metadata.fileSizeLabel,
                    analysisModeLabel = analysisModeLabel,
                    analyzedAgainstRefTitle = referenceVideo?.title.orEmpty(),
                    detectedTopic = obj.optString("detectedTopic", ""),
                    hookObservation = obj.optString("hookObservation", ""),
                    viralChancePercent = chance,
                    verdictLabel = obj.optString("verdictLabel", fallbackVerdict).ifBlank { fallbackVerdict },
                    honestSummary = obj.optString("honestSummary", ""),
                    hookScore = obj.optInt("hookScore", 50).coerceIn(0, 100),
                    pacingScore = obj.optInt("pacingScore", 50).coerceIn(0, 100),
                    visualAudioScore = obj.optInt("visualAudioScore", 50).coerceIn(0, 100),
                    promiseClarityScore = obj.optInt("promiseClarityScore", 50).coerceIn(0, 100),
                    whatIsWorking = whatIsWorking,
                    timestampedFixes = fixes,
                    improvedTitleSuggestion = obj.optString("improvedTitleSuggestion", ""),
                    improvedHookSuggestion = obj.optString("improvedHookSuggestion", ""),
                    readyYoutubeDescription = obj.optString("readyYoutubeDescription", ""),
                    suggestedHashtags = suggestedTags,
                    videoTags = videoTags,
                    creditedChannels = parsedCredits,
                    publishChecklist = checklist,
                    generatedAtMillis = System.currentTimeMillis(),
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Uploaded video analysis timed out", e)
            Result.failure(
                Exception("A análise demorou demais. Tente novamente ou converta o vídeo para MP4 (H.264).")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Uploaded video analysis failed", e)
            Result.failure(
                Exception(e.localizedMessage ?: "Não foi possível analisar o vídeo enviado.")
            )
        } finally {
            sampledFrames.forEach { frame ->
                if (!frame.bitmap.isRecycled && frame.bitmap !== metadata.previewThumbnail) {
                    runCatching { frame.bitmap.recycle() }
                }
            }
        }
    }

    private suspend fun collectStream(
        model: GenerativeModel,
        payload: com.google.firebase.ai.type.Content,
    ): String {
        val buffer = StringBuilder()
        model.generateContentStream(payload).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        return buffer.toString()
    }

    private data class DecodedMetaResult(
        val durationMs: Long,
        val width: Int,
        val height: Int,
        val hasAudio: Boolean,
        val previewThumbnail: Bitmap?,
        val decoded: Boolean,
    )

    private fun decodeMetadataResilient(
        context: Context,
        uri: Uri,
        displayName: String,
        fileSizeBytes: Long,
    ): DecodedMetaResult? {
        var tempFile: File? = null
        try {
            val retriever = openRetrieverWithFallback(
                context = context,
                uri = uri,
                displayName = displayName,
                fileSizeBytes = fileSizeBytes,
                onTempFileCreated = { tempFile = it },
            ) ?: return null

            try {
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
                val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull() ?: 0
                val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
                    .equals("yes", ignoreCase = true)

                val (width, height) = if (rotation == 90 || rotation == 270) {
                    rawHeight to rawWidth
                } else {
                    rawWidth to rawHeight
                }

                val previewTimeUs = when {
                    durationMs > 2_000L -> 1_000_000L
                    durationMs > 400L -> durationMs * 500L
                    else -> 0L
                }
                val rawThumb = runCatching {
                    retriever.getFrameAtTime(previewTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST)
                }.getOrNull()
                val previewThumb = rawThumb?.let { scaleDownBitmap(it, 480) }
                val decoded = durationMs > 0L || width > 0 || previewThumb != null

                return DecodedMetaResult(
                    durationMs = durationMs,
                    width = width,
                    height = height,
                    hasAudio = hasAudio,
                    previewThumbnail = previewThumb,
                    decoded = decoded,
                )
            } finally {
                runCatching { retriever.release() }
            }
        } finally {
            runCatching { tempFile?.delete() }
        }
    }

    private fun openRetrieverWithFallback(
        context: Context,
        uri: Uri,
        displayName: String,
        fileSizeBytes: Long,
        onTempFileCreated: (File) -> Unit,
    ): MediaMetadataRetriever? {
        // 1) Direct URI
        runCatching {
            val r = MediaMetadataRetriever()
            r.setDataSource(context, uri)
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            if (dur > 0L || w > 0) return r
            runCatching { r.release() }
        }

        // 2) FileDescriptor (bypasses some SAF/Downloads content:// restrictions)
        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val r = MediaMetadataRetriever()
                r.setDataSource(pfd.fileDescriptor)
                val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                if (dur > 0L || w > 0) return r
                runCatching { r.release() }
            }
        }

        // 3) Copy to local cache temp file (fixes non-seekable PC/cloud/USB transfers)
        if (fileSizeBytes in 1L..MAX_TEMP_COPY_BYTES) {
            val tmp = copyUriToTempFile(context, uri, displayName)
            if (tmp != null) {
                onTempFileCreated(tmp)
                runCatching {
                    val r = MediaMetadataRetriever()
                    r.setDataSource(tmp.absolutePath)
                    val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    if (dur > 0L || w > 0) return r
                    runCatching { r.release() }
                }
            }
        }

        return null
    }

    private fun copyUriToTempFile(
        context: Context,
        uri: Uri,
        displayName: String,
    ): File? = runCatching {
        val dir = File(context.cacheDir, "video_audit_tmp").apply { mkdirs() }
        dir.listFiles()?.forEach { old -> runCatching { old.delete() } }
        val ext = displayName.substringAfterLast('.', "mp4").lowercase(Locale.US)
            .takeIf { it in VIDEO_EXTENSIONS } ?: "mp4"
        val outFile = File(dir, "audit_input_${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                val buf = ByteArray(32 * 1024)
                var copied = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    copied += read
                    if (copied > MAX_TEMP_COPY_BYTES) {
                        outFile.delete()
                        return@runCatching null
                    }
                    output.write(buf, 0, read)
                }
                output.flush()
            }
        } ?: return@runCatching null
        if (outFile.length() > 0L) outFile else null
    }.getOrNull()

    private fun sniffVideoFormat(
        context: Context,
        uri: Uri,
        displayName: String,
        rawMime: String,
    ): SniffedVideoFormat {
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
        val header = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buf = ByteArray(SNIFF_BYTES_LIMIT)
                var total = 0
                while (total < buf.size) {
                    val r = input.read(buf, total, buf.size - total)
                    if (r <= 0) break
                    total += r
                }
                buf.copyOf(total)
            }
        }.getOrNull() ?: ByteArray(0)

        val asciiHeader = String(header, Charsets.ISO_8859_1)

        val container = when {
            header.size >= 4 && header[0] == 0x1A.toByte() && header[1] == 0x45.toByte() &&
                header[2] == 0xDF.toByte() && header[3] == 0xA3.toByte() ->
                if (asciiHeader.contains("webm", ignoreCase = true)) "WebM" else "MKV"
            header.size >= 12 && asciiHeader.substring(4, 8) == "ftyp" -> {
                val brand = asciiHeader.substring(8, 12).lowercase(Locale.US)
                when {
                    brand.startsWith("qt") -> "MOV"
                    brand.startsWith("m4v") -> "M4V"
                    else -> "MP4"
                }
            }
            header.size >= 12 && asciiHeader.startsWith("RIFF") && asciiHeader.substring(8, 12) == "AVI " -> "AVI"
            header.size >= 4 && asciiHeader.startsWith("FLV") -> "FLV"
            header.size >= 4 && header[0] == 0x30.toByte() && header[1] == 0x26.toByte() &&
                header[2] == 0xB2.toByte() && header[3] == 0x75.toByte() -> "WMV"
            isMpegTs(header) -> "MPEG-TS"
            ext == "mkv" -> "MKV"
            ext == "webm" -> "WebM"
            ext == "avi" -> "AVI"
            ext == "flv" -> "FLV"
            ext == "wmv" -> "WMV"
            ext == "ts" || ext == "m2ts" -> "MPEG-TS"
            ext == "mov" -> "MOV"
            ext == "m4v" -> "M4V"
            ext == "mp4" -> "MP4"
            rawMime.startsWith("video/") -> ext.uppercase(Locale.US).ifBlank { "VIDEO" }
            else -> ""
        }

        val codec = when {
            asciiHeader.contains("av01") || asciiHeader.contains("V_AV1") -> "AV1"
            asciiHeader.contains("hvc1") || asciiHeader.contains("hev1") ||
                asciiHeader.contains("V_MPEGH/ISO/HEVC") -> "H.265 / HEVC"
            asciiHeader.contains("vp09") || asciiHeader.contains("V_VP9") -> "VP9"
            asciiHeader.contains("vp08") || asciiHeader.contains("V_VP8") -> "VP8"
            asciiHeader.contains("apch") || asciiHeader.contains("apcn") ||
                asciiHeader.contains("apcs") -> "ProRes"
            asciiHeader.contains("avc1") || asciiHeader.contains("avc3") ||
                asciiHeader.contains("V_MPEG4/ISO/AVC") -> "H.264"
            asciiHeader.contains("XVID") || asciiHeader.contains("DIVX") -> "Xvid / DivX"
            asciiHeader.contains("mp4v") -> "MPEG-4 Part 2"
            else -> ""
        }

        val mimeType = when (container) {
            "MKV" -> "video/x-matroska"
            "WebM" -> "video/webm"
            "MOV" -> "video/quicktime"
            "AVI" -> "video/x-msvideo"
            "FLV" -> "video/x-flv"
            "WMV" -> "video/x-ms-wmv"
            "MPEG-TS" -> "video/mp2t"
            "MP4", "M4V" -> "video/mp4"
            else -> rawMime.takeIf { it.startsWith("video/") } ?: "video/mp4"
        }

        val isVlcOnly = container in setOf("MKV", "AVI", "FLV", "WMV", "MPEG-TS") ||
            codec in setOf("AV1", "H.265 / HEVC", "ProRes", "Xvid / DivX")

        val note = if (isVlcOnly) {
            val label = listOf(container, codec).filter { it.isNotBlank() }.joinToString(" • ")
            "Detectado formato $label (comum em arquivos que só abrem no VLC)."
        } else {
            ""
        }

        return SniffedVideoFormat(container, codec, mimeType, isVlcOnly, note)
    }

    private fun isMpegTs(bytes: ByteArray): Boolean {
        if (bytes.size < 188 * 3) return false
        return bytes[0] == 0x47.toByte() &&
            bytes[188] == 0x47.toByte() &&
            bytes[188 * 2] == 0x47.toByte()
    }

    private fun normalizeGeminiVideoMime(mimeType: String, container: String): String {
        return when (container) {
            "MKV" -> "video/x-matroska"
            "WebM" -> "video/webm"
            "MOV" -> "video/quicktime"
            "AVI" -> "video/x-msvideo"
            "FLV" -> "video/x-flv"
            "WMV" -> "video/x-ms-wmv"
            "MPEG-TS" -> "video/mp2t"
            else -> mimeType.takeIf { it.startsWith("video/") } ?: "video/mp4"
        }
    }

    private fun buildCompatibilityNote(
        sniffed: SniffedVideoFormat,
        decoded: Boolean,
        fileSizeBytes: Long,
    ): String = when {
        !decoded && fileSizeBytes in 1L..UploadedVideoMetadata.MAX_INLINE_VIDEO_BYTES -> {
            "Codec/formato especial (${sniffed.container.ifBlank { "VLC" }}${if (sniffed.codec.isNotBlank()) " • ${sniffed.codec}" else ""}): " +
                "o leitor do celular não exibiu prévia, mas como tem menos de 14 MB o app vai enviar o arquivo DIRETO para a IA tentar analisar!"
        }
        !decoded -> {
            "O celular não conseguiu ler frames desse formato (${sniffed.container.ifBlank { "desconhecido" }}${if (sniffed.codec.isNotBlank()) " • ${sniffed.codec}" else ""}). " +
                "Você pode: (1) converter em 30s para MP4 (H.264) no VLC ou CapCut, OU (2) colar sua fala abaixo para analisar o roteiro e gancho agora."
        }
        sniffed.isVlcOnlyLikely -> sniffed.note
        else -> ""
    }

    private fun buildUnreadableVideoError(metadata: UploadedVideoMetadata): String {
        val fmt = metadata.formatBadgeLabel.ifBlank { "codec incompatível" }
        return "Este arquivo ($fmt, ${metadata.fileSizeLabel}) usa um formato que só players como o VLC abrem.\n\n" +
            "Como resolver em 30 segundos:\n" +
            "• No PC (VLC): Mídia → Converter/Salvar → selecione o vídeo → Perfil \"Video - H.264 + MP3 (MP4)\" → Iniciar.\n" +
            "• No celular (CapCut): importe e exporte em MP4 (H.264, desative HEVC/Smart HDR).\n" +
            "• Ou cole a fala do vídeo no campo abaixo para a IA analisar título, gancho e retenção agora mesmo!"
    }

    private fun buildPromptHeader(
        metadata: UploadedVideoMetadata,
        plannedTitle: String,
        targetNiche: String,
        referenceVideo: ViralVideo?,
        referenceAnalysis: ViralAnalysis?,
        fullVideoMode: Boolean,
        spokenTranscript: String = "",
        visualsUnavailable: Boolean = false,
    ): String = buildString {
        appendLine("Analise este VÍDEO REAL enviado pelo criador antes de publicar no YouTube.")
        appendLine()
        appendLine("=== DADOS TÉCNICOS REAIS DO ARQUIVO ===")
        appendLine("Arquivo: ${metadata.displayName}")
        if (metadata.formatBadgeLabel.isNotBlank()) {
            appendLine("Formato / Codec detectado: ${metadata.formatBadgeLabel}")
        }
        appendLine("Duração real: ${metadata.durationLabel}")
        appendLine("Resolução / Formato: ${metadata.resolutionLabel} (${metadata.aspectLabel})")
        appendLine("Tamanho: ${metadata.fileSizeLabel}")
        if (metadata.metadataDecoded) {
            appendLine("Possui faixa de áudio: ${if (metadata.hasAudio) "SIM" else "NÃO (ATENÇÃO: vídeo mudo!)"}")
        }
        appendLine(
            "Modo de leitura: " + when {
                visualsUnavailable -> "APENAS ROTEIRO/FALA + TÍTULO (codec só abre no VLC; NÃO invente detalhes visuais — foque 100% no texto, gancho 0–15s, ritmo falado e open loops)."
                fullVideoMode -> "Arquivo de vídeo completo com áudio original — avalie imagem, cortes, voz, música, SFX e retenção real."
                else -> "Storyboard com frames reais distribuídos ao longo do vídeo (foco denso no gancho inicial 0–15s + meio + final)."
            }
        )
        if (spokenTranscript.isNotBlank()) {
            appendLine()
            appendLine("=== TRANSCRIÇÃO / FALA INFORMADA PELO CRIADOR ===")
            appendLine(spokenTranscript.take(6000))
            appendLine("Avalie TAMBÉM o texto falado: detecte 'oi gente', enrolação nos 15s iniciais, falta de open loops e ritmo da narrativa.")
        }

        if (plannedTitle.isNotBlank()) {
            appendLine()
            appendLine("Título pretendido pelo criador: \"$plannedTitle\"")
        }
        if (targetNiche.isNotBlank()) {
            appendLine("Nicho / objetivo do canal: $targetNiche")
        }

        if (referenceVideo != null) {
            appendLine()
            appendLine("=== VÍDEO VIRAL DE REFERÊNCIA PARA COMPARAÇÃO ===")
            appendLine("Título referência: ${referenceVideo.title}")
            appendLine(
                "Views: ${Formatters.compactNumber(referenceVideo.viewCount)} | " +
                    "Outlier: ${String.format(Locale.US, "%.1f", referenceVideo.outlierRatio)}x | " +
                    "Duração original: ${Formatters.formatDuration(referenceVideo.durationIso).ifBlank { "—" }}"
            )
            if (referenceAnalysis != null) {
                appendLine("Score viral do original: ${referenceAnalysis.overallViralScore}/100")
                val deep = referenceAnalysis.deepIntelligence
                if (deep.brazilSaturation.isPopulated) {
                    appendLine("Oceano Azul Brasil: ${deep.brazilSaturation.blueOceanScore}/100 (${deep.brazilSaturation.verdictLabel})")
                }
            }
            appendLine("Compare diretamente se o vídeo enviado está no mesmo nível ou superior ao viral de referência e se tem diferenciação suficiente.")
        }

        appendLine()
        appendLine("REGRAS DE HONESTIDADE:")
        appendLine("- Seja sincero e direto. Canal novo/pequeno NUNCA tem chance acima de 88%.")
        if (visualsUnavailable) {
            appendLine("- Como o codec impediu ler frames, deixe claro no resumo que avaliou o roteiro/título e dê nota visualAudioScore neutra (50) avisando para converter para MP4 (H.264).")
        } else {
            appendLine("- Se o formato (16:9 vs 9:16), a falta de áudio, textos ilegíveis, início lento ou imagem genérica atrapalharem, penalize e aponte o timestamp exato.")
        }
        appendLine("- Cada correção deve dizer O QUE ESTÁ ERRADO e COMO CORRIGIR no CapCut/VN.")
        appendLine("- DESCRIÇÃO PRONTA E TAGS: sempre preencha 'readyYoutubeDescription' (3 a 5 linhas naturais em PT-BR prontas para colar no YouTube Studio), 'suggestedHashtags' (exatamente 3 #hashtags) e 'videoTags' (12 a 18 tags de busca curtas em PT-BR sem #, somando até 500 caracteres). NUNCA invente @canais que não foram informados (os créditos @ são inseridos automaticamente pelo app).")
        appendLine("- REGRA DE CONSISTÊNCIA E SINAL VERDE: avalie de forma estável e justa. Se o vídeo já tiver bom gancho, ritmo e clareza (chance >= 65%), NÃO mande refazer — escreva claramente no resumo que está PRONTO PARA POSTAR e liste apenas polimentos opcionais (prioridade BAIXA/MÉDIA).")
        appendLine("- Se a chance ficar entre 48% e 64%, indique apenas ajustes rápidos sem refazer o vídeo inteiro. Só recomende refazer se estiver abaixo de 48%.")
    }

    private fun buildFramesContent(
        header: String,
        frames: List<SampledFrame>,
    ) = content {
        text(header)
        text("Abaixo estão os ${frames.size} frames reais extraídos em ordem cronológica do vídeo:")
        frames.forEachIndexed { idx, frame ->
            text("Frame ${idx + 1}/${frames.size} — Tempo: ${frame.timestampLabel}")
            image(frame.bitmap)
        }
    }

    private fun extractStoryboardFramesResilient(
        context: Context,
        uri: Uri,
        displayName: String,
        fileSizeBytes: Long,
        knownDurationMs: Long,
    ): List<SampledFrame> {
        var tempFile: File? = null
        val result = mutableListOf<SampledFrame>()
        try {
            val retriever = openRetrieverWithFallback(
                context = context,
                uri = uri,
                displayName = displayName,
                fileSizeBytes = fileSizeBytes,
                onTempFileCreated = { tempFile = it },
            ) ?: return emptyList()

            try {
                val detectedDuration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                val safeDuration = max(knownDurationMs, detectedDuration).coerceAtLeast(1_000L)
                val timestampsMs = buildSmartSampleTimestamps(safeDuration, STORYBOARD_FRAME_COUNT)
                for (ms in timestampsMs) {
                    val frame = runCatching {
                        retriever.getFrameAtTime(ms * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            ?: retriever.getFrameAtTime(ms * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                    }.getOrNull() ?: continue
                    val scaled = scaleDownBitmap(frame, MAX_FRAME_WIDTH)
                    result.add(
                        SampledFrame(
                            timeMs = ms,
                            timestampLabel = formatMsToMmSs(ms),
                            bitmap = scaled,
                        )
                    )
                }
            } finally {
                runCatching { retriever.release() }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Storyboard extraction failed", e)
        } finally {
            runCatching { tempFile?.delete() }
        }
        return result
    }

    private fun buildSmartSampleTimestamps(durationMs: Long, targetCount: Int): List<Long> {
        if (durationMs <= 12_000L) {
            val steps = minOf(targetCount, max(4, (durationMs / 1_500L).toInt()))
            return (0 until steps).map { idx ->
                ((durationMs * idx) / steps.toFloat()).roundToInt().toLong().coerceIn(0L, durationMs - 200L)
            }.distinct()
        }
        val hookPoints = listOf(500L, 4_000L, 10_000L).filter { it < durationMs }
        val bodyCount = (targetCount - hookPoints.size).coerceAtLeast(4)
        val startBody = 15_000L.coerceAtMost(durationMs / 4L)
        val endBody = (durationMs - 1_500L).coerceAtLeast(startBody + 1_000L)
        val step = (endBody - startBody).toDouble() / (bodyCount - 1).coerceAtLeast(1)
        val bodyPoints = (0 until bodyCount).map { i ->
            (startBody + step * i).toLong().coerceIn(0L, durationMs - 200L)
        }
        return (hookPoints + bodyPoints).distinct().sorted()
    }

    private fun scaleDownBitmap(source: Bitmap, maxWidth: Int): Bitmap {
        if (source.width <= maxWidth) return source
        val ratio = maxWidth.toFloat() / source.width.toFloat()
        val newHeight = (source.height * ratio).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, maxWidth, newHeight, true)
        if (scaled !== source && !source.isRecycled) {
            runCatching { source.recycle() }
        }
        return scaled
    }

    private fun readBytesBounded(
        context: Context,
        uri: Uri,
        maxBytes: Long,
    ): ByteArray? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > maxBytes) return@runCatching null
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        }
    }.getOrNull()

    private fun formatMsToMmSs(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        return String.format(Locale.US, "%02d:%02d", totalSec / 60L, totalSec % 60L)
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

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary video audit model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary video audit model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }
}
