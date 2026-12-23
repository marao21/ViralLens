package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.ai.ChannelDiagnosticAnalyzer
import com.example.data.ai.ChannelMatchAnalyzer
import com.example.data.ai.CoverStudioGenerator
import com.example.data.ai.DeepIntelligenceAnalyzer
import com.example.data.ai.PrePublishAuditAnalyzer
import com.example.data.ai.ProductionProjectAnalyzer
import com.example.data.ai.PublishKitAnalyzer
import com.example.data.ai.RecreationRankAnalyzer
import com.example.data.ai.ShortsClipAnalyzer
import com.example.data.ai.ViralAiAnalyzer
import com.example.data.local.AnalysisJsonCodec
import com.example.data.local.SavedAnalysisDao
import com.example.data.local.SavedAnalysisEntity
import com.example.data.local.SavedSearchDao
import com.example.data.local.SavedSearchEntity
import com.example.data.model.ChannelBrandKit
import com.example.data.model.ChannelDiagnosticReport
import com.example.data.model.ChannelFilterMode
import com.example.data.model.ChannelMatchProfile
import com.example.data.model.ChatMessage
import com.example.data.model.DurationFilterMode
import com.example.data.model.ExploreSortMode
import com.example.data.model.MinViewsFilterMode
import com.example.data.model.NicheRadarResult
import com.example.data.model.RecreationRankingResult
import com.example.data.model.SavedAnalysisItem
import com.example.data.model.SavedSearchItem
import com.example.data.model.ShortsClipPlanReport
import com.example.data.model.ViralAnalysis
import com.example.data.model.ViralVideo
import com.example.data.remote.ViralFeedCursor
import com.example.data.remote.ViralFeedPage
import com.example.data.remote.YouTubeRepository
import kotlinx.coroutines.flow.flowOf
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val TAG = "ViralLensRepository"

class ViralLensRepository(
    private val youTubeRepository: YouTubeRepository,
    private val aiAnalyzer: ViralAiAnalyzer,
    private val savedDao: SavedAnalysisDao,
    private val savedSearchDao: SavedSearchDao? = null,
    private val deepIntelAnalyzer: DeepIntelligenceAnalyzer = DeepIntelligenceAnalyzer(),
    private val recreationRankAnalyzer: RecreationRankAnalyzer = RecreationRankAnalyzer(),
    private val coverStudioGenerator: CoverStudioGenerator = CoverStudioGenerator(),
    private val productionProjectAnalyzer: ProductionProjectAnalyzer = ProductionProjectAnalyzer(),
    private val prePublishAuditAnalyzer: PrePublishAuditAnalyzer = PrePublishAuditAnalyzer(),
    private val publishKitAnalyzer: PublishKitAnalyzer = PublishKitAnalyzer(),
    private val channelMatchAnalyzer: ChannelMatchAnalyzer = ChannelMatchAnalyzer(),
    private val channelDiagnosticAnalyzer: ChannelDiagnosticAnalyzer = ChannelDiagnosticAnalyzer(),
    private val shortsClipAnalyzer: ShortsClipAnalyzer = ShortsClipAnalyzer(),
) {
    val isYouTubeApiConfigured: Boolean
        get() = youTubeRepository.isApiKeyConfigured

    val savedAnalyses: Flow<List<SavedAnalysisItem>> = savedDao.observeAllByRecent()
        .map { entities ->
            entities.mapNotNull { entity ->
                try {
                    SavedAnalysisItem(
                        video = AnalysisJsonCodec.decodeVideo(entity.videoJson),
                        analysis = AnalysisJsonCodec.decodeAnalysis(entity.analysisJson, entity.videoId),
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Skipping malformed cached entity ${entity.videoId}", e)
                    null
                }
            }
        }

    val savedSearches: Flow<List<SavedSearchItem>> = (savedSearchDao?.observeAllByRecent() ?: flowOf(emptyList()))
        .map { entities ->
            entities.mapNotNull { entity ->
                try {
                    val arr = JSONArray(entity.videosJson)
                    val videos = (0 until arr.length()).mapNotNull { idx ->
                        val str = arr.optString(idx, "")
                        if (str.isNotBlank()) AnalysisJsonCodec.decodeVideo(str) else null
                    }
                    SavedSearchItem(
                        id = entity.id,
                        label = entity.label,
                        regionCode = entity.regionCode,
                        categoryId = entity.categoryId,
                        channelFilter = ChannelFilterMode.entries.firstOrNull { it.name == entity.channelFilterName }
                            ?: ChannelFilterMode.ALL,
                        durationFilter = DurationFilterMode.entries.firstOrNull { it.name == entity.durationFilterName }
                            ?: DurationFilterMode.ALL,
                        minViewsFilter = MinViewsFilterMode.entries.firstOrNull { it.name == entity.minViewsFilterName }
                            ?: MinViewsFilterMode.ALL,
                        sortMode = ExploreSortMode.entries.firstOrNull { it.name == entity.sortModeName }
                            ?: ExploreSortMode.OUTLIER,
                        videos = videos,
                        savedAtMillis = entity.savedAtMillis,
                        note = entity.note,
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Skipping malformed saved search ${entity.id}", e)
                    null
                }
            }
        }

    suspend fun fetchTrendingVideos(regionCode: String, categoryId: String): Result<List<ViralVideo>> =
        youTubeRepository.fetchTrendingVideos(regionCode = regionCode, categoryId = categoryId)

    suspend fun fetchViralFeedPage(
        regionCode: String,
        categoryId: String,
        durationFilter: DurationFilterMode,
        cursor: ViralFeedCursor,
        forceSearch: Boolean = false,
    ): Result<ViralFeedPage> = youTubeRepository.fetchViralFeedPage(
        regionCode = regionCode,
        categoryId = categoryId,
        durationFilter = durationFilter,
        cursor = cursor,
        forceSearch = forceSearch,
    )

    suspend fun fetchOutlierSearchBatch(
        regionCode: String,
        categoryId: String,
        durationFilter: DurationFilterMode,
        querySlot: Int,
        windowIndex: Int = 1,
    ): Result<ViralFeedPage> = youTubeRepository.fetchOutlierSearchBatch(
        regionCode = regionCode,
        categoryId = categoryId,
        durationFilter = durationFilter,
        querySlot = querySlot,
        windowIndex = windowIndex,
    )

    suspend fun resolveVideoFromUrl(url: String): Result<ViralVideo> =
        youTubeRepository.fetchVideoByUrlOrId(url)

    suspend fun analyzeAndMatchChannel(
        rawInput: String,
        onStage: (String) -> Unit = {},
    ): Result<ChannelMatchProfile> {
        onStage("Lendo dados reais do seu canal…")
        val infoResult = youTubeRepository.resolveChannelInfo(rawInput)
        val info = infoResult.getOrElse { return Result.failure(it) }
        onStage("Identificando nicho e estilo de ${info.title}…")
        return channelMatchAnalyzer.classifyChannel(rawInput, info)
    }

    suspend fun fetchChannelMatchedVirals(
        profile: ChannelMatchProfile,
        regionCode: String,
        durationFilter: DurationFilterMode,
    ): Result<ViralFeedPage> = youTubeRepository.fetchChannelMatchedVirals(
        profile = profile,
        regionCode = regionCode,
        durationFilter = durationFilter,
    )

    suspend fun getCachedAnalysis(videoId: String): SavedAnalysisItem? {
        val entity = savedDao.getById(videoId) ?: return null
        return try {
            SavedAnalysisItem(
                video = AnalysisJsonCodec.decodeVideo(entity.videoJson),
                analysis = AnalysisJsonCodec.decodeAnalysis(entity.analysisJson, entity.videoId),
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decode cached analysis $videoId", e)
            null
        }
    }

    suspend fun analyzeAndCacheVideo(
        video: ViralVideo,
        targetUserNiche: String = "",
        onProgressChars: (Int) -> Unit = {},
    ): Result<ViralAnalysis> {
        val thumbBitmap = youTubeRepository.downloadThumbnailBitmap(video)
        val result = aiAnalyzer.analyzeVideo(
            video = video,
            thumbnailBitmap = thumbBitmap,
            targetUserNiche = targetUserNiche,
            onProgressChars = onProgressChars,
        )
        result.onSuccess { analysis ->
            val entity = SavedAnalysisEntity(
                videoId = video.videoId,
                title = video.title,
                channelTitle = video.channelTitle,
                nicheLabel = analysis.detectedNiche.ifBlank { video.nicheLabel },
                thumbnailUrl = video.highResThumbnailUrl.ifBlank { video.thumbnailUrl },
                overallViralScore = analysis.overallViralScore,
                classification = analysis.classification,
                videoJson = AnalysisJsonCodec.encodeVideo(video),
                analysisJson = AnalysisJsonCodec.encodeAnalysis(analysis),
                analyzedAtMillis = analysis.analyzedAtMillis,
            )
            savedDao.upsert(entity)
        }
        return result
    }

    suspend fun analyzeNichePatterns(nicheName: String): Result<NicheRadarResult> =
        aiAnalyzer.analyzeNichePatterns(nicheName)

    suspend fun rankVideosForRecreation(
        candidates: List<ViralVideo>,
        poolLabel: String,
    ): Result<RecreationRankingResult> = recreationRankAnalyzer.rankForRecreation(
        candidates = candidates,
        poolLabel = poolLabel,
    )

    suspend fun sendFollowUp(
        video: ViralVideo,
        analysis: ViralAnalysis,
        history: List<ChatMessage>,
        question: String,
        onDelta: (String) -> Unit,
    ): Result<String> = aiAnalyzer.streamFollowUp(
        video = video,
        analysis = analysis,
        history = history,
        userQuestion = question,
        onDelta = onDelta,
    )

    suspend fun generateAndSaveAnglePivot(
        video: ViralVideo,
        analysis: ViralAnalysis,
        angleHint: String,
        onProgressChars: (Int) -> Unit = {},
    ): Result<ViralAnalysis> {
        val planResult = aiAnalyzer.generateAnglePivotPlan(
            video = video,
            analysis = analysis,
            angleHint = angleHint,
            onProgressChars = onProgressChars,
        )
        return planResult.map { plan ->
            val updated = analysis.copy(anglePivotPlan = plan)
            val entity = SavedAnalysisEntity(
                videoId = video.videoId,
                title = video.title,
                channelTitle = video.channelTitle,
                nicheLabel = updated.detectedNiche.ifBlank { video.nicheLabel },
                thumbnailUrl = video.highResThumbnailUrl.ifBlank { video.thumbnailUrl },
                overallViralScore = updated.overallViralScore,
                classification = updated.classification,
                videoJson = AnalysisJsonCodec.encodeVideo(video),
                analysisJson = AnalysisJsonCodec.encodeAnalysis(updated),
                analyzedAtMillis = updated.analyzedAtMillis,
            )
            savedDao.upsert(entity)
            updated
        }
    }

    suspend fun adaptAndSaveBrazilBlueprint(
        video: ViralVideo,
        analysis: ViralAnalysis,
        targetNiche: String,
        onProgressChars: (Int) -> Unit = {},
    ): Result<ViralAnalysis> {
        val bpResult = aiAnalyzer.regenerateBrazilBlueprintForNiche(
            video = video,
            analysis = analysis,
            targetNiche = targetNiche,
            onProgressChars = onProgressChars,
        )
        return bpResult.map { newBp ->
            val preservedNiches = if (newBp.adaptableNiches.isNotEmpty()) {
                newBp.adaptableNiches
            } else {
                analysis.brazilBlueprint.adaptableNiches
            }
            val updated = analysis.copy(
                brazilBlueprint = newBp.copy(adaptableNiches = preservedNiches)
            )
            val entity = SavedAnalysisEntity(
                videoId = video.videoId,
                title = video.title,
                channelTitle = video.channelTitle,
                nicheLabel = updated.detectedNiche.ifBlank { video.nicheLabel },
                thumbnailUrl = video.highResThumbnailUrl.ifBlank { video.thumbnailUrl },
                overallViralScore = updated.overallViralScore,
                classification = updated.classification,
                videoJson = AnalysisJsonCodec.encodeVideo(video),
                analysisJson = AnalysisJsonCodec.encodeAnalysis(updated),
                analyzedAtMillis = updated.analyzedAtMillis,
            )
            savedDao.upsert(entity)
            updated
        }
    }

    suspend fun runAndSaveDeepIntelligence(
        video: ViralVideo,
        analysis: ViralAnalysis,
        onStageUpdate: (String) -> Unit = {},
        onProgressChars: (Int) -> Unit = {},
    ): Result<ViralAnalysis> = coroutineScope {
        onStageUpdate("Checando comentários, canal e presença em 5 países…")
        val queriesDeferred = async { deepIntelAnalyzer.buildGlobalSearchQueries(video, analysis) }
        val outlierDeferred = async {
            youTubeRepository.fetchChannelOutlierReport(
                channelId = video.channelId,
                currentVideoId = video.videoId,
                currentViewCount = video.viewCount,
            )
        }
        val commentsDeferred = async { youTubeRepository.fetchTopComments(video.videoId, maxResults = 35) }

        val queriesByLang = queriesDeferred.await()
        val markets = listOf(
            Triple("BR", "Brasil (PT)", "pt"),
            Triple("US", "EUA / Inglês (EN)", "en"),
            Triple("MX", "Espanhol (ES)", "es"),
            Triple("FR", "França (FR)", "fr"),
            Triple("DE", "Alemanha (DE)", "de"),
        )
        val marketResults = markets.map { (regionCode, label, lang) ->
            async {
                val q = queriesByLang[lang].orEmpty()
                val matches = youTubeRepository.searchCountryCompetitors(
                    regionCode = regionCode,
                    languageCode = lang,
                    query = q,
                    excludeVideoId = video.videoId,
                    maxResults = 8,
                )
                val topViews = matches.maxOfOrNull { it.viewCount } ?: 0L
                val status = when {
                    matches.size <= 1 && topViews < 150_000L -> "Livre / Ouro"
                    matches.size <= 4 && topViews < 600_000L -> "Pouca disputa"
                    topViews < 2_000_000L -> "Moderado"
                    else -> "Saturado"
                }
                Triple(
                    matches,
                    com.example.data.model.CountryPresenceReport(
                        countryCode = regionCode,
                        countryName = label,
                        languageCode = lang,
                        searchQuery = q,
                        similarVideosFound = matches.size,
                        topViews = topViews,
                        statusLabel = status,
                        topMatches = matches.take(2),
                    ),
                    q,
                )
            }
        }.awaitAll()

        val brEntry = marketResults.firstOrNull { it.second.countryCode == "BR" }
        val brQueryPt = brEntry?.third.orEmpty()
        val brCompetitors = brEntry?.first.orEmpty()
        val globalPresence = marketResults.map { it.second }
        val outlierReport = outlierDeferred.await()
        val comments = commentsDeferred.await()

        onStageUpdate("Interpretando ${comments.size} comentários e 5 países…")
        val packResult = deepIntelAnalyzer.analyzeDeepIntelligence(
            video = video,
            analysis = analysis,
            channelOutlier = outlierReport,
            comments = comments,
            brQueryPt = brQueryPt,
            brCompetitors = brCompetitors,
            onProgressChars = onProgressChars,
        )
        packResult.map { pack ->
            val updated = analysis.copy(deepIntelligence = pack.copy(globalPresence = globalPresence))
            persistAnalysis(video, updated)
            updated
        }
    }

    suspend fun evaluateAndSaveCtr(
        video: ViralVideo,
        analysis: ViralAnalysis,
        candidateTitle: String,
        competitors: List<String>,
    ): Result<ViralAnalysis> {
        val evalResult = deepIntelAnalyzer.evaluateTitleCtr(
            video = video,
            analysis = analysis,
            candidateTitle = candidateTitle,
            competitors = competitors,
        )
        return evalResult.map { eval ->
            val updated = analysis.copy(lastCtrEvaluation = eval)
            persistAnalysis(video, updated)
            updated
        }
    }

    suspend fun generateCustomCover(
        video: ViralVideo,
        analysis: ViralAnalysis,
        characterRefBitmap: Bitmap?,
        characterDescription: String,
        headlineTextPt: String,
        chosenAngleHint: String,
    ): Result<Bitmap> {
        val refThumb = youTubeRepository.downloadThumbnailBitmap(video)
        return coverStudioGenerator.generateCustomCover(
            video = video,
            analysis = analysis,
            referenceThumbBitmap = refThumb,
            characterRefBitmap = characterRefBitmap,
            characterDescription = characterDescription,
            headlineTextPt = headlineTextPt,
            chosenAngleHint = chosenAngleHint,
        )
    }

    suspend fun generateAndSaveProductionProject(
        video: ViralVideo,
        analysis: ViralAnalysis,
        characterDescription: String,
        angleOverride: String,
        headlineOverride: String,
        onStageUpdate: (String) -> Unit = {},
        onProgressChars: (Int) -> Unit = {},
    ): Result<ViralAnalysis> {
        val refThumb = youTubeRepository.downloadThumbnailBitmap(video)
        val projectResult = productionProjectAnalyzer.buildProductionProject(
            video = video,
            thumbnailBitmap = refThumb,
            analysis = analysis,
            characterDescription = characterDescription,
            angleOverride = angleOverride,
            headlineOverride = headlineOverride,
            onStageUpdate = onStageUpdate,
            onProgressChars = onProgressChars,
        )
        return projectResult.map { project ->
            val updated = analysis.copy(productionProject = project)
            persistAnalysis(video, updated)
            updated
        }
    }

    suspend fun runAndSavePrePublishAudit(
        video: ViralVideo,
        analysis: ViralAnalysis,
        myTitle: String,
        myChanges: String,
        myHook15s: String,
        myCoverIdea: String,
        plannedDuration: String,
    ): Result<ViralAnalysis> {
        val auditResult = prePublishAuditAnalyzer.evaluatePlan(
            video = video,
            analysis = analysis,
            myTitle = myTitle,
            myChanges = myChanges,
            myHook15s = myHook15s,
            myCoverIdea = myCoverIdea,
            plannedDuration = plannedDuration,
        )
        return auditResult.map { report ->
            val updated = analysis.copy(prePublishAudit = report)
            persistAnalysis(video, updated)
            updated
        }
    }

    suspend fun generateAndSavePublishKit(
        video: ViralVideo,
        analysis: ViralAnalysis,
        brandKit: ChannelBrandKit,
        sourceChannelsRaw: String = "",
    ): Result<ViralAnalysis> {
        val kitResult = publishKitAnalyzer.generatePublishKit(
            video = video,
            analysis = analysis,
            brandKit = brandKit,
            sourceChannelsRaw = sourceChannelsRaw,
        )
        return kitResult.map { pack ->
            val updated = analysis.copy(publishKit = pack)
            persistAnalysis(video, updated)
            updated
        }
    }

    suspend fun diagnoseChannel(
        rawInput: String,
        onStageChange: (String) -> Unit = {},
    ): Result<ChannelDiagnosticReport> {
        onStageChange("Buscando dados reais do canal e vídeos recentes...")
        val snapshotResult = youTubeRepository.fetchChannelDiagnosticSnapshot(rawInput)
        val snapshot = snapshotResult.getOrElse { return Result.failure(it) }
        onStageChange("Diagnosticando ${snapshot.title} (${snapshot.recentVideos.size} vídeos)...")
        return channelDiagnosticAnalyzer.analyzeChannel(snapshot)
    }

    suspend fun suggestShortsClipsForUrl(
        rawUrl: String,
        optionalTranscript: String = "",
        desiredCount: Int = 4,
        onStageChange: (String) -> Unit = {},
    ): Result<ShortsClipPlanReport> {
        onStageChange("Buscando dados reais do vídeo na API do YouTube...")
        val videoResult = youTubeRepository.fetchVideoByUrlOrId(rawUrl)
        val video = videoResult.getOrElse { return Result.failure(it) }
        onStageChange("Lendo comentários em busca de tempos citados...")
        val comments = runCatching { youTubeRepository.fetchTopComments(video.videoId, 35) }.getOrDefault(emptyList())
        onStageChange("Calculando ${desiredCount.coerceIn(2, 5)} cortes ideais para Shorts...")
        return shortsClipAnalyzer.suggestClips(
            video = video,
            comments = comments,
            optionalTranscript = optionalTranscript,
            desiredClipCount = desiredCount,
        )
    }

    private suspend fun persistAnalysis(video: ViralVideo, analysis: ViralAnalysis) {
        val entity = SavedAnalysisEntity(
            videoId = video.videoId,
            title = video.title,
            channelTitle = video.channelTitle,
            nicheLabel = analysis.detectedNiche.ifBlank { video.nicheLabel },
            thumbnailUrl = video.highResThumbnailUrl.ifBlank { video.thumbnailUrl },
            overallViralScore = analysis.overallViralScore,
            classification = analysis.classification,
            videoJson = AnalysisJsonCodec.encodeVideo(video),
            analysisJson = AnalysisJsonCodec.encodeAnalysis(analysis),
            analyzedAtMillis = analysis.analyzedAtMillis,
        )
        savedDao.upsert(entity)
    }

    suspend fun deleteSaved(videoId: String) {
        savedDao.deleteById(videoId)
    }

    suspend fun saveSearchSnapshot(item: SavedSearchItem) {
        val dao = savedSearchDao ?: return
        val videosJson = JSONArray().apply {
            item.videos.forEach { v -> put(AnalysisJsonCodec.encodeVideo(v)) }
        }.toString()
        dao.upsert(
            SavedSearchEntity(
                id = item.id,
                label = item.label.trim().ifBlank { item.filterSummary },
                regionCode = item.regionCode,
                categoryId = item.categoryId,
                channelFilterName = item.channelFilter.name,
                durationFilterName = item.durationFilter.name,
                minViewsFilterName = item.minViewsFilter.name,
                sortModeName = item.sortMode.name,
                videoCount = item.videos.size,
                videosJson = videosJson,
                savedAtMillis = item.savedAtMillis,
                note = item.note.trim(),
            )
        )
    }

    suspend fun deleteSavedSearch(id: String) {
        savedSearchDao?.deleteById(id)
    }
}
