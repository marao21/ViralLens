package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.ai.CoverStudioGenerator
import com.example.data.ai.DeepIntelligenceAnalyzer
import com.example.data.ai.ProductionProjectAnalyzer
import com.example.data.ai.RecreationRankAnalyzer
import com.example.data.ai.ViralAiAnalyzer
import com.example.data.local.AnalysisJsonCodec
import com.example.data.local.SavedAnalysisDao
import com.example.data.local.SavedAnalysisEntity
import com.example.data.model.ChatMessage
import com.example.data.model.DurationFilterMode
import com.example.data.model.NicheRadarResult
import com.example.data.model.RecreationRankingResult
import com.example.data.model.SavedAnalysisItem
import com.example.data.model.ViralAnalysis
import com.example.data.model.ViralVideo
import com.example.data.remote.ViralFeedCursor
import com.example.data.remote.ViralFeedPage
import com.example.data.remote.YouTubeRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val TAG = "ViralLensRepository"

class ViralLensRepository(
    private val youTubeRepository: YouTubeRepository,
    private val aiAnalyzer: ViralAiAnalyzer,
    private val savedDao: SavedAnalysisDao,
    private val deepIntelAnalyzer: DeepIntelligenceAnalyzer = DeepIntelligenceAnalyzer(),
    private val recreationRankAnalyzer: RecreationRankAnalyzer = RecreationRankAnalyzer(),
    private val coverStudioGenerator: CoverStudioGenerator = CoverStudioGenerator(),
    private val productionProjectAnalyzer: ProductionProjectAnalyzer = ProductionProjectAnalyzer(),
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

    suspend fun resolveVideoFromUrl(url: String): Result<ViralVideo> =
        youTubeRepository.fetchVideoByUrlOrId(url)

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
        onStageUpdate("Coletando vídeos do canal, comentários reais e busca BR…")
        val queryDeferred = async { deepIntelAnalyzer.buildBrazilSearchQueryPt(video, analysis) }
        val outlierDeferred = async {
            youTubeRepository.fetchChannelOutlierReport(
                channelId = video.channelId,
                currentVideoId = video.videoId,
                currentViewCount = video.viewCount,
            )
        }
        val commentsDeferred = async { youTubeRepository.fetchTopComments(video.videoId, maxResults = 35) }

        val brQueryPt = queryDeferred.await()
        val brCompetitors = youTubeRepository.searchBrazilCompetitors(brQueryPt, maxResults = 8)
        val outlierReport = outlierDeferred.await()
        val comments = commentsDeferred.await()

        onStageUpdate("Interpretando ${comments.size} comentários e ${brCompetitors.size} concorrentes BR…")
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
            val updated = analysis.copy(deepIntelligence = pack)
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
            onProgressChars = onProgressChars,
        )
        return projectResult.map { project ->
            val updated = analysis.copy(productionProject = project)
            persistAnalysis(video, updated)
            updated
        }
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
}
