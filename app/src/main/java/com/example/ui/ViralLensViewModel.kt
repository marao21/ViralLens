package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiModelOption
import com.example.data.ai.AiProviderConfig
import com.example.data.ai.AiProviderId
import com.example.data.ai.AiProviderRuntime
import com.example.data.ai.CoverStudioGenerator
import com.example.data.ai.StudioScreenshotAnalyzer
import com.example.data.ai.ThumbnailAbTestAnalyzer
import com.example.data.ai.ThumbnailAuditAnalyzer
import com.example.data.ai.UploadedVideoAnalyzer
import com.example.data.ai.ViralAiAnalyzer
import com.example.data.local.AiProviderConfigStore
import com.example.data.local.AppDatabase
import com.example.data.local.ChannelBrandStore
import com.example.data.local.ChannelProfileStore
import com.example.data.local.YouTubeApiKeyStore
import com.example.data.model.AbThumbnailSlot
import com.example.data.model.ChannelBrandKit
import com.example.data.model.ChannelDiagnosticReport
import com.example.data.model.ChannelFilterMode
import com.example.data.model.ChannelMatchProfile
import com.example.data.model.ChannelTier
import com.example.data.model.ChatMessage
import com.example.data.model.DurationFilterMode
import com.example.data.model.ExploreSortMode
import com.example.data.model.MinViewsFilterMode
import com.example.data.model.NicheCategory
import com.example.data.model.NicheRadarResult
import com.example.data.model.RecreationRankingResult
import com.example.data.model.RecreationScoreCalculator
import com.example.data.model.SavedAnalysisItem
import com.example.data.model.SavedSearchItem
import com.example.data.model.SavedSortMode
import com.example.data.model.ScoringMath
import com.example.data.model.ShortsClipPlanReport
import com.example.data.model.TitleCtrEvaluation
import com.example.data.model.StudioScreenshotReport
import com.example.data.model.ThumbnailAbTestReport
import com.example.data.model.ThumbnailAuditReport
import com.example.data.model.UploadedThumbnailMetadata
import com.example.data.model.UploadedVideoAuditReport
import com.example.data.model.UploadedVideoMetadata
import com.example.data.model.ViralAnalysis
import com.example.data.model.ViralRegion
import com.example.data.model.ViralVideo
import com.example.data.remote.ViralFeedCursor
import com.example.data.remote.YouTubeRepository
import com.example.data.remote.YouTubeUrlParser
import com.example.data.repository.ViralLensRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface TrendingUiState {
    data object Idle : TrendingUiState
    data object MissingApiKey : TrendingUiState
    data object Loading : TrendingUiState
    data class Success(val videos: List<ViralVideo>) : TrendingUiState
    data class Error(val message: String) : TrendingUiState
}

sealed interface PreviewUiState {
    data object Idle : PreviewUiState
    data object Loading : PreviewUiState
    data class Loaded(val video: ViralVideo) : PreviewUiState
    data class Error(val message: String) : PreviewUiState
}

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data class Loading(
        val video: ViralVideo,
        val generatedChars: Int = 0,
    ) : AnalysisUiState
    data class Success(
        val video: ViralVideo,
        val analysis: ViralAnalysis,
    ) : AnalysisUiState
    data class Error(
        val video: ViralVideo,
        val message: String,
    ) : AnalysisUiState
}

sealed interface NicheRadarUiState {
    data object Idle : NicheRadarUiState
    data class Loading(val niche: String) : NicheRadarUiState
    data class Success(val result: NicheRadarResult) : NicheRadarUiState
    data class Error(val niche: String, val message: String) : NicheRadarUiState
}

sealed interface AnglePivotUiState {
    data object Idle : AnglePivotUiState
    data class Loading(val angleHint: String, val generatedChars: Int = 0) : AnglePivotUiState
    data class Error(val message: String) : AnglePivotUiState
}

sealed interface BrazilAdaptUiState {
    data object Idle : BrazilAdaptUiState
    data class Loading(val targetNiche: String, val generatedChars: Int = 0) : BrazilAdaptUiState
    data class Error(val message: String) : BrazilAdaptUiState
}

sealed interface DeepIntelUiState {
    data object Idle : DeepIntelUiState
    data class Loading(val stageMessage: String, val generatedChars: Int = 0) : DeepIntelUiState
    data class Error(val message: String) : DeepIntelUiState
}

sealed interface CtrEvalUiState {
    data object Idle : CtrEvalUiState
    data object Loading : CtrEvalUiState
    data class Error(val message: String) : CtrEvalUiState
}

sealed interface RecreationRankUiState {
    data object Idle : RecreationRankUiState
    data object Loading : RecreationRankUiState
    data class Success(val result: RecreationRankingResult) : RecreationRankUiState
    data class Error(val message: String) : RecreationRankUiState
}

sealed interface CoverStudioUiState {
    data object Idle : CoverStudioUiState
    data object Loading : CoverStudioUiState
    data class Error(val message: String) : CoverStudioUiState
}

sealed interface ProductionProjectUiState {
    data object Idle : ProductionProjectUiState
    data class Loading(val generatedChars: Int = 0, val stageMessage: String = "") : ProductionProjectUiState
    data class Error(val message: String) : ProductionProjectUiState
}

sealed interface PrePublishAuditUiState {
    data object Idle : PrePublishAuditUiState
    data object Loading : PrePublishAuditUiState
    data class Error(val message: String) : PrePublishAuditUiState
}

sealed interface UploadedVideoAuditUiState {
    data object Idle : UploadedVideoAuditUiState
    data object ReadingMetadata : UploadedVideoAuditUiState
    data class Analyzing(val stageMessage: String) : UploadedVideoAuditUiState
    data class Success(val report: UploadedVideoAuditReport) : UploadedVideoAuditUiState
    data class Error(val message: String) : UploadedVideoAuditUiState
}

sealed interface ThumbnailAuditUiState {
    data object Idle : ThumbnailAuditUiState
    data object ReadingImage : ThumbnailAuditUiState
    data object Analyzing : ThumbnailAuditUiState
    data class Success(val report: ThumbnailAuditReport) : ThumbnailAuditUiState
    data class Error(val message: String) : ThumbnailAuditUiState
}

sealed interface StudioAuditUiState {
    data object Idle : StudioAuditUiState
    data object ReadingImages : StudioAuditUiState
    data object Analyzing : StudioAuditUiState
    data class Success(val report: StudioScreenshotReport) : StudioAuditUiState
    data class Error(val message: String) : StudioAuditUiState
}

sealed interface ThumbnailAbTestUiState {
    data object Idle : ThumbnailAbTestUiState
    data object LoadingImage : ThumbnailAbTestUiState
    data object Comparing : ThumbnailAbTestUiState
    data class Success(val report: ThumbnailAbTestReport) : ThumbnailAbTestUiState
    data class Error(val message: String) : ThumbnailAbTestUiState
}

sealed interface PublishKitUiState {
    data object Idle : PublishKitUiState
    data object Loading : PublishKitUiState
    data class Error(val message: String) : PublishKitUiState
}

sealed interface ChannelMatchUiState {
    data object Idle : ChannelMatchUiState
    data class Loading(val stageMessage: String) : ChannelMatchUiState
    data class Error(val message: String) : ChannelMatchUiState
}

sealed interface ChannelDiagnosticUiState {
    data object Idle : ChannelDiagnosticUiState
    data class Loading(val stageMessage: String) : ChannelDiagnosticUiState
    data class Success(val report: ChannelDiagnosticReport) : ChannelDiagnosticUiState
    data class Error(val message: String) : ChannelDiagnosticUiState
}

sealed interface ShortsClipUiState {
    data object Idle : ShortsClipUiState
    data class Loading(val stageMessage: String) : ShortsClipUiState
    data class Success(val report: ShortsClipPlanReport) : ShortsClipUiState
    data class Error(val message: String) : ShortsClipUiState
}

sealed interface ApiKeyUiState {
    data object Idle : ApiKeyUiState
    data object Testing : ApiKeyUiState
    data class Success(val message: String) : ApiKeyUiState
    data class Error(val message: String) : ApiKeyUiState
}

sealed interface AiProviderActionState {
    data object Idle : AiProviderActionState
    data object Testing : AiProviderActionState
    data class Success(val message: String) : AiProviderActionState
    data class Error(val message: String) : AiProviderActionState
}

sealed interface AiModelsUiState {
    data object Idle : AiModelsUiState
    data object Loading : AiModelsUiState
    data class Loaded(val models: List<AiModelOption>) : AiModelsUiState
    data class Error(val message: String) : AiModelsUiState
}

class ViralLensViewModel(application: Application) : AndroidViewModel(application) {
    private val channelProfileStore = ChannelProfileStore(application)
    private val apiKeyStore = YouTubeApiKeyStore(application)
    private val aiProviderStore = AiProviderConfigStore(application)
    private val youTubeRepository = YouTubeRepository(
        customKeyProvider = { apiKeyStore.loadCustomKey() },
    )
    private val repository = ViralLensRepository(
        youTubeRepository = youTubeRepository,
        aiAnalyzer = ViralAiAnalyzer(),
        savedDao = AppDatabase.getInstance(application).savedAnalysisDao(),
        savedSearchDao = AppDatabase.getInstance(application).savedSearchDao(),
    )

    private val _activeAiConfig = MutableStateFlow(aiProviderStore.loadActiveConfig().also {
        AiProviderRuntime.activeConfig = it
    })
    val activeAiConfig: StateFlow<AiProviderConfig> = _activeAiConfig.asStateFlow()

    private val _configuredAiProviders = MutableStateFlow(aiProviderStore.loadConfiguredProviderIds())
    val configuredAiProviders: StateFlow<Set<AiProviderId>> = _configuredAiProviders.asStateFlow()

    private val _aiActionState = MutableStateFlow<AiProviderActionState>(AiProviderActionState.Idle)
    val aiActionState: StateFlow<AiProviderActionState> = _aiActionState.asStateFlow()

    private val _aiModelsState = MutableStateFlow<AiModelsUiState>(AiModelsUiState.Idle)
    val aiModelsState: StateFlow<AiModelsUiState> = _aiModelsState.asStateFlow()

    val isYouTubeApiConfigured: Boolean
        get() = repository.isYouTubeApiConfigured

    val isDefaultYouTubeKeyConfigured: Boolean = youTubeRepository.isDefaultKeyConfigured

    private val _isUsingCustomKey = MutableStateFlow(youTubeRepository.isUsingCustomKey)
    val isUsingCustomKey: StateFlow<Boolean> = _isUsingCustomKey.asStateFlow()

    private val _apiKeyInput = MutableStateFlow(apiKeyStore.loadCustomKey())
    val apiKeyInput: StateFlow<String> = _apiKeyInput.asStateFlow()

    private val _apiKeyUiState = MutableStateFlow<ApiKeyUiState>(ApiKeyUiState.Idle)
    val apiKeyUiState: StateFlow<ApiKeyUiState> = _apiKeyUiState.asStateFlow()

    private val _selectedRegion = MutableStateFlow(ViralRegion.GLOBAL_CODE)
    val selectedRegion: StateFlow<String> = _selectedRegion.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow("0")
    val selectedCategoryId: StateFlow<String> = _selectedCategoryId.asStateFlow()

    // Personalized "My Channel" matching
    private val _matchedChannelProfile = MutableStateFlow<ChannelMatchProfile?>(channelProfileStore.load())
    val matchedChannelProfile: StateFlow<ChannelMatchProfile?> = _matchedChannelProfile.asStateFlow()

    private val _myChannelInput = MutableStateFlow(_matchedChannelProfile.value?.inputRaw.orEmpty())
    val myChannelInput: StateFlow<String> = _myChannelInput.asStateFlow()

    private val _channelMatchState = MutableStateFlow<ChannelMatchUiState>(ChannelMatchUiState.Idle)
    val channelMatchState: StateFlow<ChannelMatchUiState> = _channelMatchState.asStateFlow()

    private val _selectedChannelFilter = MutableStateFlow(ChannelFilterMode.ALL)
    val selectedChannelFilter: StateFlow<ChannelFilterMode> = _selectedChannelFilter.asStateFlow()

    private val _selectedDurationFilter = MutableStateFlow(DurationFilterMode.MID_3_20)
    val selectedDurationFilter: StateFlow<DurationFilterMode> = _selectedDurationFilter.asStateFlow()

    private val _selectedMinViewsFilter = MutableStateFlow(MinViewsFilterMode.ALL)
    val selectedMinViewsFilter: StateFlow<MinViewsFilterMode> = _selectedMinViewsFilter.asStateFlow()

    private val _exploreSort = MutableStateFlow(ExploreSortMode.OUTLIER)
    val exploreSort: StateFlow<ExploreSortMode> = _exploreSort.asStateFlow()

    private val _rawTrendingState = MutableStateFlow<TrendingUiState>(
        if (repository.isYouTubeApiConfigured) TrendingUiState.Idle else TrendingUiState.MissingApiKey
    )

    private var feedCursor = ViralFeedCursor()
    private var outlierQuerySlot = 0
    private var feedJob: Job? = null
    private var loadMoreJob: Job? = null
    private var filterSearchJob: Job? = null

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _canLoadMore = MutableStateFlow(true)
    val canLoadMore: StateFlow<Boolean> = _canLoadMore.asStateFlow()

    private val _loadMoreNotice = MutableStateFlow<String?>(null)
    val loadMoreNotice: StateFlow<String?> = _loadMoreNotice.asStateFlow()

    val trendingUiState: StateFlow<TrendingUiState> = combine(
        _rawTrendingState,
        _exploreSort,
        _selectedChannelFilter,
        _selectedDurationFilter,
        _selectedMinViewsFilter,
    ) { state, sortMode, channelFilter, durationFilter, minViewsFilter ->
        if (state is TrendingUiState.Success) {
            val filteredByViews = state.videos.filter { video ->
                video.categoryId != NicheCategory.MUSIC_CATEGORY_ID &&
                    video.viewCount >= minViewsFilter.minViews
            }
            val filteredByDuration = filteredByViews.filter { video ->
                val secs = video.durationSeconds
                when (durationFilter) {
                    DurationFilterMode.MID_3_20 -> secs in 180..1200
                    DurationFilterMode.SHORT_UNDER_3 -> secs in 1..179
                    DurationFilterMode.LONG_OVER_20 -> secs > 1200
                    DurationFilterMode.ALL -> true
                }
            }
            val filteredByChannel = filteredByDuration.filter { video ->
                when (channelFilter) {
                    ChannelFilterMode.ALL -> true
                    ChannelFilterMode.SMALL -> video.channelTier == ChannelTier.SMALL
                    ChannelFilterMode.MEDIUM -> video.channelTier == ChannelTier.MEDIUM
                    ChannelFilterMode.LARGE -> video.channelTier == ChannelTier.LARGE
                }
            }
            val sorted = when (sortMode) {
                ExploreSortMode.OUTLIER -> filteredByChannel.sortedWith(
                    compareByDescending<ViralVideo> { it.outlierRatio }
                        .thenByDescending { it.viewsPerHour }
                )
                ExploreSortMode.RECREATION -> filteredByChannel.sortedWith(
                    compareByDescending<ViralVideo> { RecreationScoreCalculator.calculate(it) }
                        .thenByDescending { it.outlierRatio }
                )
                ExploreSortMode.VIRALITY -> filteredByChannel.sortedByDescending { it.viewsPerHour }
                ExploreSortMode.VIEWS -> filteredByChannel.sortedByDescending { it.viewCount }
                ExploreSortMode.ENGAGEMENT -> filteredByChannel.sortedByDescending { it.engagementRatePercent }
            }
            TrendingUiState.Success(sorted.take(MAX_FEED_VIDEOS))
        } else {
            state
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = if (repository.isYouTubeApiConfigured) TrendingUiState.Idle else TrendingUiState.MissingApiKey
    )

    // Analyzer input & preview
    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _targetNicheInput = MutableStateFlow("")
    val targetNicheInput: StateFlow<String> = _targetNicheInput.asStateFlow()

    private val _previewState = MutableStateFlow<PreviewUiState>(PreviewUiState.Idle)
    val previewState: StateFlow<PreviewUiState> = _previewState.asStateFlow()

    // Detail analysis state
    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    // Follow-up strategist chat inside Detail screen
    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatSending = MutableStateFlow(false)
    val isChatSending: StateFlow<Boolean> = _isChatSending.asStateFlow()

    // Angle pivot masterplan generator inside Detail screen
    private val _anglePivotInput = MutableStateFlow("")
    val anglePivotInput: StateFlow<String> = _anglePivotInput.asStateFlow()

    private val _anglePivotState = MutableStateFlow<AnglePivotUiState>(AnglePivotUiState.Idle)
    val anglePivotState: StateFlow<AnglePivotUiState> = _anglePivotState.asStateFlow()

    // Plano Brasil niche adaptation state inside Detail screen
    private val _brazilNicheInput = MutableStateFlow("")
    val brazilNicheInput: StateFlow<String> = _brazilNicheInput.asStateFlow()

    private val _brazilAdaptState = MutableStateFlow<BrazilAdaptUiState>(BrazilAdaptUiState.Idle)
    val brazilAdaptState: StateFlow<BrazilAdaptUiState> = _brazilAdaptState.asStateFlow()

    // Deep Intelligence (Real outlier median, comment mining, Brazil blue ocean, channel spy)
    private val _deepIntelState = MutableStateFlow<DeepIntelUiState>(DeepIntelUiState.Idle)
    val deepIntelState: StateFlow<DeepIntelUiState> = _deepIntelState.asStateFlow()

    // CTR Feed Simulator
    private val _ctrTitleInput = MutableStateFlow("")
    val ctrTitleInput: StateFlow<String> = _ctrTitleInput.asStateFlow()

    private val _ctrEvalState = MutableStateFlow<CtrEvalUiState>(CtrEvalUiState.Idle)
    val ctrEvalState: StateFlow<CtrEvalUiState> = _ctrEvalState.asStateFlow()

    // Per-(videoId + normalized title) cache so re-testing the exact same title never fluctuates
    private val ctrEvalCache = mutableMapOf<String, TitleCtrEvaluation>()

    // Cover Studio (16:9 custom thumbnail with user's character)
    private val _characterRefBitmap = MutableStateFlow<Bitmap?>(null)
    val characterRefBitmap: StateFlow<Bitmap?> = _characterRefBitmap.asStateFlow()

    private val _characterDescription = MutableStateFlow("")
    val characterDescription: StateFlow<String> = _characterDescription.asStateFlow()

    private val _coverHeadlineInput = MutableStateFlow("")
    val coverHeadlineInput: StateFlow<String> = _coverHeadlineInput.asStateFlow()

    private val _generatedCoverBitmap = MutableStateFlow<Bitmap?>(null)
    val generatedCoverBitmap: StateFlow<Bitmap?> = _generatedCoverBitmap.asStateFlow()

    private val _coverStudioState = MutableStateFlow<CoverStudioUiState>(CoverStudioUiState.Idle)
    val coverStudioState: StateFlow<CoverStudioUiState> = _coverStudioState.asStateFlow()

    // Full AI Production Project (VIDEO.md)
    private val _productionProjectState = MutableStateFlow<ProductionProjectUiState>(ProductionProjectUiState.Idle)
    val productionProjectState: StateFlow<ProductionProjectUiState> = _productionProjectState.asStateFlow()

    // Pre-Publish Viral Audit (my modified video evaluation)
    private val _prePublishAuditState = MutableStateFlow<PrePublishAuditUiState>(PrePublishAuditUiState.Idle)
    val prePublishAuditState: StateFlow<PrePublishAuditUiState> = _prePublishAuditState.asStateFlow()

    // Uploaded Local Video AI Audit (Photo Picker -> real video/frames analysis)
    private val uploadedVideoAnalyzer = UploadedVideoAnalyzer()
    private val _uploadedVideoMetadata = MutableStateFlow<UploadedVideoMetadata?>(null)
    val uploadedVideoMetadata: StateFlow<UploadedVideoMetadata?> = _uploadedVideoMetadata.asStateFlow()
    private val _vlcCapturedFrames = MutableStateFlow<List<Pair<Long, Bitmap>>>(emptyList())
    val vlcCapturedFrames: StateFlow<List<Pair<Long, Bitmap>>> = _vlcCapturedFrames.asStateFlow()
    private val _uploadedVideoAuditState = MutableStateFlow<UploadedVideoAuditUiState>(UploadedVideoAuditUiState.Idle)
    val uploadedVideoAuditState: StateFlow<UploadedVideoAuditUiState> = _uploadedVideoAuditState.asStateFlow()
    private val uploadedVideoAuditCache = mutableMapOf<String, UploadedVideoAuditReport>()

    // Uploaded Thumbnail / Cover AI Audit (OpenDocument -> real image multimodal analysis)
    private val thumbnailAuditAnalyzer = ThumbnailAuditAnalyzer()
    private val _uploadedThumbnailMetadata = MutableStateFlow<UploadedThumbnailMetadata?>(null)
    val uploadedThumbnailMetadata: StateFlow<UploadedThumbnailMetadata?> = _uploadedThumbnailMetadata.asStateFlow()
    private val _thumbnailAuditState = MutableStateFlow<ThumbnailAuditUiState>(ThumbnailAuditUiState.Idle)
    val thumbnailAuditState: StateFlow<ThumbnailAuditUiState> = _thumbnailAuditState.asStateFlow()

    // Fixed Channel Brand Kit (persisted locally via SharedPreferences JSON)
    private val channelBrandStore = ChannelBrandStore(application)
    private val _channelBrandKit = MutableStateFlow(channelBrandStore.load())
    val channelBrandKit: StateFlow<ChannelBrandKit> = _channelBrandKit.asStateFlow()

    // Post-Publish YouTube Studio Screenshot Analyzer
    private val studioScreenshotAnalyzer = StudioScreenshotAnalyzer()
    private val _studioScreenshots = MutableStateFlow<List<Bitmap>>(emptyList())
    val studioScreenshots: StateFlow<List<Bitmap>> = _studioScreenshots.asStateFlow()
    private val _studioAuditState = MutableStateFlow<StudioAuditUiState>(StudioAuditUiState.Idle)
    val studioAuditState: StateFlow<StudioAuditUiState> = _studioAuditState.asStateFlow()

    // A/B Thumbnail & Title Test
    private val thumbnailAbTestAnalyzer = ThumbnailAbTestAnalyzer()
    private val _abSlotA = MutableStateFlow<AbThumbnailSlot?>(null)
    val abSlotA: StateFlow<AbThumbnailSlot?> = _abSlotA.asStateFlow()
    private val _abSlotB = MutableStateFlow<AbThumbnailSlot?>(null)
    val abSlotB: StateFlow<AbThumbnailSlot?> = _abSlotB.asStateFlow()
    private val _abTestState = MutableStateFlow<ThumbnailAbTestUiState>(ThumbnailAbTestUiState.Idle)
    val abTestState: StateFlow<ThumbnailAbTestUiState> = _abTestState.asStateFlow()

    // Ready-to-Publish Kit + Open Loops + Hook Variants
    private val _publishKitState = MutableStateFlow<PublishKitUiState>(PublishKitUiState.Idle)
    val publishKitState: StateFlow<PublishKitUiState> = _publishKitState.asStateFlow()

    // Full Channel Diagnostic Analyzer (URL of channel, @handle, or any posted video URL)
    private val _channelDiagnosticInput = MutableStateFlow("")
    val channelDiagnosticInput: StateFlow<String> = _channelDiagnosticInput.asStateFlow()
    private val _channelDiagnosticState = MutableStateFlow<ChannelDiagnosticUiState>(ChannelDiagnosticUiState.Idle)
    val channelDiagnosticState: StateFlow<ChannelDiagnosticUiState> = _channelDiagnosticState.asStateFlow()

    // Shorts Clip Extractor (2 to 5 cuts from any YouTube video URL)
    private val _shortsClipUrlInput = MutableStateFlow("")
    val shortsClipUrlInput: StateFlow<String> = _shortsClipUrlInput.asStateFlow()
    private val _shortsClipState = MutableStateFlow<ShortsClipUiState>(ShortsClipUiState.Idle)
    val shortsClipState: StateFlow<ShortsClipUiState> = _shortsClipState.asStateFlow()
    private val shortsClipCache = mutableMapOf<String, ShortsClipPlanReport>()

    // Saved analyses search & sort
    private val _savedSearchQuery = MutableStateFlow("")
    val savedSearchQuery: StateFlow<String> = _savedSearchQuery.asStateFlow()

    private val _savedSortMode = MutableStateFlow(SavedSortMode.RECENT)
    val savedSortMode: StateFlow<SavedSortMode> = _savedSortMode.asStateFlow()

    val savedAnalyses: StateFlow<List<SavedAnalysisItem>> = combine(
        repository.savedAnalyses,
        _savedSearchQuery,
        _savedSortMode,
    ) { items, query, sortMode ->
        val filtered = if (query.isBlank()) {
            items
        } else {
            val q = query.trim().lowercase()
            items.filter { item ->
                item.video.title.lowercase().contains(q) ||
                    item.video.channelTitle.lowercase().contains(q) ||
                    item.analysis.detectedNiche.lowercase().contains(q) ||
                    item.analysis.classification.lowercase().contains(q)
            }
        }
        when (sortMode) {
            SavedSortMode.RECENT -> filtered.sortedByDescending { it.analysis.analyzedAtMillis }
            SavedSortMode.SCORE -> filtered.sortedByDescending { it.analysis.overallViralScore }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val savedSearches: StateFlow<List<SavedSearchItem>> = repository.savedSearches
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    private val _pendingNavigateToExplore = MutableStateFlow(false)
    val pendingNavigateToExplore: StateFlow<Boolean> = _pendingNavigateToExplore.asStateFlow()

    // Niche Pattern Radar
    private val _nicheRadarState = MutableStateFlow<NicheRadarUiState>(NicheRadarUiState.Idle)
    val nicheRadarState: StateFlow<NicheRadarUiState> = _nicheRadarState.asStateFlow()

    // Recreation Winner & Winning Angle Ranking
    private val _recreationRankState = MutableStateFlow<RecreationRankUiState>(RecreationRankUiState.Idle)
    val recreationRankState: StateFlow<RecreationRankUiState> = _recreationRankState.asStateFlow()
    private var recreationRankJob: Job? = null

    private val _pendingNavigateToDetail = MutableStateFlow(false)
    val pendingNavigateToDetail: StateFlow<Boolean> = _pendingNavigateToDetail.asStateFlow()

    private val _pendingSharedUrl = MutableStateFlow<String?>(null)
    val pendingSharedUrl: StateFlow<String?> = _pendingSharedUrl.asStateFlow()

    init {
        if (repository.isYouTubeApiConfigured) {
            refreshTrending()
        }
    }

    fun selectRegion(regionCode: String) {
        if (_selectedRegion.value == regionCode) return
        _selectedRegion.value = regionCode
        if (repository.isYouTubeApiConfigured) refreshTrending()
    }

    fun selectCategory(categoryId: String) {
        if (_selectedCategoryId.value == categoryId) return
        _selectedCategoryId.value = categoryId
        if (repository.isYouTubeApiConfigured) refreshTrending()
    }

    fun selectExploreSort(mode: ExploreSortMode) {
        _exploreSort.value = mode
    }

    fun selectDurationFilter(mode: DurationFilterMode) {
        if (_selectedDurationFilter.value == mode) return
        _selectedDurationFilter.value = mode
        onTightFilterSelectionChanged()
    }

    fun selectChannelFilter(mode: ChannelFilterMode) {
        if (_selectedChannelFilter.value == mode) return
        _selectedChannelFilter.value = mode
        onTightFilterSelectionChanged()
    }

    fun selectMinViewsFilter(mode: MinViewsFilterMode) {
        if (_selectedMinViewsFilter.value == mode) return
        _selectedMinViewsFilter.value = mode
        onTightFilterSelectionChanged()
    }

    private fun onTightFilterSelectionChanged() {
        filterSearchJob?.cancel()
        loadMoreJob?.cancel()
        _isLoadingMore.value = false
        updateCanLoadMoreFromCurrent()
        ensureMatchesForActiveFilters()
    }

    private fun isTightFilterActive(): Boolean {
        val channel = _selectedChannelFilter.value
        val minViews = _selectedMinViewsFilter.value
        val duration = _selectedDurationFilter.value
        return channel == ChannelFilterMode.SMALL ||
            channel == ChannelFilterMode.MEDIUM ||
            minViews == MinViewsFilterMode.ONE_M ||
            minViews == MinViewsFilterMode.TEN_M ||
            duration == DurationFilterMode.SHORT_UNDER_3 ||
            duration == DurationFilterMode.LONG_OVER_20
    }

    private fun outlierWindowForSlot(slot: Int): Int = when {
        slot < 6 -> 1 // 90-day rolling window catches real small-channel 1M+ breakouts
        slot < 12 -> 2 // 180-day window
        else -> 3 // 365-day window
    }

    private fun updateCanLoadMoreFromCurrent() {
        val current = _rawTrendingState.value as? TrendingUiState.Success ?: return
        val matchCount = current.videos.count(::matchesActiveFilters)
        val hasMoreSource = isTightFilterActive() || feedCursor.hasMore
        _canLoadMore.value = hasMoreSource && !feedCursor.searchQuotaHit && matchCount < MAX_FEED_VIDEOS
    }

    private fun matchesActiveFilters(video: ViralVideo): Boolean {
        if (video.categoryId == NicheCategory.MUSIC_CATEGORY_ID) return false
        val minViews = _selectedMinViewsFilter.value.minViews
        if (video.viewCount < minViews) return false
        val secs = video.durationSeconds
        val durationOk = when (_selectedDurationFilter.value) {
            DurationFilterMode.MID_3_20 -> secs in 180..1200
            DurationFilterMode.SHORT_UNDER_3 -> secs in 1..179
            DurationFilterMode.LONG_OVER_20 -> secs > 1200
            DurationFilterMode.ALL -> true
        }
        if (!durationOk) return false
        return when (_selectedChannelFilter.value) {
            ChannelFilterMode.ALL -> true
            ChannelFilterMode.SMALL -> video.channelTier == ChannelTier.SMALL
            ChannelFilterMode.MEDIUM -> video.channelTier == ChannelTier.MEDIUM
            ChannelFilterMode.LARGE -> video.channelTier == ChannelTier.LARGE
        }
    }

    private suspend fun fetchOutlierMatchesInto(
        accumulated: LinkedHashMap<String, ViralVideo>,
        region: String,
        category: String,
        duration: DurationFilterMode,
        maxCalls: Int,
        minTargetMatches: Int = MIN_FILTER_MATCHES,
    ) {
        var calls = 0
        while (
            calls < maxCalls &&
            !feedCursor.searchQuotaHit &&
            accumulated.values.count(::matchesActiveFilters) < minTargetMatches
        ) {
            val slot = outlierQuerySlot++
            val windowIndex = outlierWindowForSlot(slot)
            calls++
            val result = repository.fetchOutlierSearchBatch(
                regionCode = region,
                categoryId = category,
                durationFilter = duration,
                querySlot = slot,
                windowIndex = windowIndex,
            )
            result.fold(
                onSuccess = { page ->
                    if (page.nextCursor.searchQuotaHit) {
                        feedCursor = feedCursor.copy(searchQuotaHit = true, hasMore = false)
                        page.warningMessage?.let { _loadMoreNotice.value = it }
                        return
                    }
                    page.warningMessage?.let { _loadMoreNotice.value = it }
                    var added = 0
                    page.videos.forEach { video ->
                        if (accumulated.putIfAbsent(video.videoId, video) == null) {
                            added++
                        }
                    }
                    if (added > 0) {
                        _rawTrendingState.value = TrendingUiState.Success(accumulated.values.toList())
                    }
                },
                onFailure = { err ->
                    val errMsg = err.localizedMessage.orEmpty()
                    val isQuotaErr = errMsg.contains("403") || errMsg.contains("429") ||
                        errMsg.contains("Cota", ignoreCase = true) ||
                        errMsg.contains("quota", ignoreCase = true)
                    if (isQuotaErr) {
                        feedCursor = feedCursor.copy(searchQuotaHit = true, hasMore = false)
                    }
                    _loadMoreNotice.value = errMsg.ifBlank { "Falha ao buscar outliers para este filtro." }
                    return
                }
            )
        }
    }

    private fun ensureMatchesForActiveFilters(maxCalls: Int = 2) {
        if (!repository.isYouTubeApiConfigured) return
        if (!isTightFilterActive()) return
        if (feedCursor.searchQuotaHit) return
        if (feedJob?.isActive == true || filterSearchJob?.isActive == true) return

        val currentSuccess = _rawTrendingState.value as? TrendingUiState.Success ?: return
        if (currentSuccess.videos.count(::matchesActiveFilters) >= MIN_FILTER_MATCHES) return

        val region = _selectedRegion.value
        val category = _selectedCategoryId.value
        val duration = _selectedDurationFilter.value

        filterSearchJob = viewModelScope.launch {
            _isLoadingMore.value = true
            _loadMoreNotice.value = null
            try {
                val accumulated = LinkedHashMap<String, ViralVideo>(currentSuccess.videos.size + 60)
                currentSuccess.videos.forEach { accumulated[it.videoId] = it }
                fetchOutlierMatchesInto(
                    accumulated = accumulated,
                    region = region,
                    category = category,
                    duration = duration,
                    maxCalls = maxCalls,
                )
                updateCanLoadMoreFromCurrent()
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    fun refreshTrending() {
        if (!repository.isYouTubeApiConfigured) {
            _rawTrendingState.value = TrendingUiState.MissingApiKey
            return
        }
        feedJob?.cancel()
        loadMoreJob?.cancel()
        filterSearchJob?.cancel()
        _isLoadingMore.value = false
        _loadMoreNotice.value = null
        val isCustomNiche = NicheCategory.isCustomNiche(_selectedCategoryId.value)
        feedCursor = ViralFeedCursor(
            trendingExhausted = isCustomNiche,
            searchWindowIndex = if (isCustomNiche) 1 else 0,
        )
        outlierQuerySlot = 0
        _canLoadMore.value = true

        val region = _selectedRegion.value
        val category = _selectedCategoryId.value
        val duration = _selectedDurationFilter.value
        val activeChannel = _matchedChannelProfile.value

        feedJob = viewModelScope.launch {
            _rawTrendingState.value = TrendingUiState.Loading
            val accumulated = linkedMapOf<String, ViralVideo>()

            // Route to channel-matched virals when the user linked their channel
            val firstResult = if (activeChannel != null) {
                repository.fetchChannelMatchedVirals(
                    profile = activeChannel,
                    regionCode = region,
                    durationFilter = duration,
                )
            } else {
                repository.fetchViralFeedPage(
                    regionCode = region,
                    categoryId = category,
                    durationFilter = duration,
                    cursor = feedCursor,
                    forceSearch = false,
                )
            }

            firstResult.fold(
                onSuccess = { page ->
                    feedCursor = page.nextCursor
                    page.warningMessage?.let { _loadMoreNotice.value = it }
                    page.videos.forEach { video ->
                        accumulated.putIfAbsent(video.videoId, video)
                    }
                    _rawTrendingState.value = TrendingUiState.Success(accumulated.values.toList())
                    if (
                        isTightFilterActive() &&
                        !feedCursor.searchQuotaHit &&
                        accumulated.values.count(::matchesActiveFilters) < MIN_FILTER_MATCHES
                    ) {
                        _isLoadingMore.value = true
                        try {
                            fetchOutlierMatchesInto(
                                accumulated = accumulated,
                                region = region,
                                category = category,
                                duration = duration,
                                maxCalls = 2,
                            )
                        } finally {
                            _isLoadingMore.value = false
                        }
                    }
                    val matchCount = accumulated.values.count(::matchesActiveFilters)
                    val hasMoreSource = isTightFilterActive() || feedCursor.hasMore
                    _canLoadMore.value = hasMoreSource && !feedCursor.searchQuotaHit && matchCount < MAX_FEED_VIDEOS
                },
                onFailure = { error ->
                    val errMsg = error.localizedMessage.orEmpty()
                    val isQuotaErr = errMsg.contains("403") || errMsg.contains("429") ||
                        errMsg.contains("Cota", ignoreCase = true) ||
                        errMsg.contains("quota", ignoreCase = true)
                    if (isQuotaErr) {
                        _rawTrendingState.value = TrendingUiState.Error(
                            errMsg.ifBlank { "Cota temporária da YouTube API atingida." }
                        )
                        return@launch
                    }
                    // If chart=mostPopular fails for a specific category/region, try search fallback once
                    val fallbackSearch = repository.fetchViralFeedPage(
                        regionCode = region,
                        categoryId = category,
                        durationFilter = duration,
                        cursor = ViralFeedCursor(trendingExhausted = true),
                        forceSearch = true,
                    )
                    fallbackSearch.fold(
                        onSuccess = { page ->
                            feedCursor = page.nextCursor
                            page.warningMessage?.let { _loadMoreNotice.value = it }
                            page.videos.forEach { video ->
                                accumulated.putIfAbsent(video.videoId, video)
                            }
                            _rawTrendingState.value = TrendingUiState.Success(accumulated.values.toList())
                            val matchCount = accumulated.values.count(::matchesActiveFilters)
                            val hasMoreSource = isTightFilterActive() || feedCursor.hasMore
                            _canLoadMore.value = hasMoreSource && !feedCursor.searchQuotaHit && matchCount < MAX_FEED_VIDEOS
                        },
                        onFailure = {
                            _rawTrendingState.value = TrendingUiState.Error(
                                errMsg.ifBlank { "Não foi possível carregar os vídeos em alta." }
                            )
                            return@launch
                        }
                    )
                }
            )

            _isLoadingMore.value = false
        }
    }

    fun loadMoreTrending() {
        if (!repository.isYouTubeApiConfigured) return
        if (_isLoadingMore.value || feedJob?.isActive == true || filterSearchJob?.isActive == true) return
        if (feedCursor.searchQuotaHit) return
        val tightMode = isTightFilterActive()
        if (!tightMode && !feedCursor.hasMore) return

        val currentSuccess = _rawTrendingState.value as? TrendingUiState.Success ?: return
        if (currentSuccess.videos.count(::matchesActiveFilters) >= MAX_FEED_VIDEOS) {
            _canLoadMore.value = false
            return
        }
        val region = _selectedRegion.value
        val category = _selectedCategoryId.value
        val duration = _selectedDurationFilter.value

        loadMoreJob = viewModelScope.launch {
            _isLoadingMore.value = true
            _loadMoreNotice.value = null
            try {
                val accumulated = LinkedHashMap<String, ViralVideo>(currentSuccess.videos.size + 40)
                currentSuccess.videos.forEach { accumulated[it.videoId] = it }

                val pageResult = if (tightMode) {
                    val slot = outlierQuerySlot++
                    repository.fetchOutlierSearchBatch(
                        regionCode = region,
                        categoryId = category,
                        durationFilter = duration,
                        querySlot = slot,
                        windowIndex = outlierWindowForSlot(slot),
                    )
                } else {
                    repository.fetchViralFeedPage(
                        regionCode = region,
                        categoryId = category,
                        durationFilter = duration,
                        cursor = feedCursor,
                        forceSearch = feedCursor.trendingExhausted,
                    )
                }
                pageResult.fold(
                    onSuccess = { page ->
                        if (tightMode) {
                            if (page.nextCursor.searchQuotaHit) {
                                feedCursor = feedCursor.copy(searchQuotaHit = true, hasMore = false)
                            }
                        } else {
                            feedCursor = page.nextCursor
                        }
                        page.warningMessage?.let { _loadMoreNotice.value = it }
                        var added = 0
                        page.videos.forEach { video ->
                            if (accumulated.putIfAbsent(video.videoId, video) == null) {
                                added++
                            }
                        }
                        if (added > 0) {
                            _rawTrendingState.value = TrendingUiState.Success(accumulated.values.toList())
                        }
                        val matchCount = accumulated.values.count(::matchesActiveFilters)
                        val hasMoreSource = tightMode || feedCursor.hasMore
                        _canLoadMore.value = hasMoreSource && !feedCursor.searchQuotaHit && matchCount < MAX_FEED_VIDEOS
                    },
                    onFailure = { err ->
                        val errMsg = err.localizedMessage.orEmpty()
                        val isQuotaErr = errMsg.contains("403") || errMsg.contains("429") ||
                            errMsg.contains("Cota", ignoreCase = true) ||
                            errMsg.contains("quota", ignoreCase = true)
                        if (isQuotaErr) {
                            feedCursor = feedCursor.copy(searchQuotaHit = true, hasMore = false)
                            _canLoadMore.value = false
                        }
                        _loadMoreNotice.value = errMsg.ifBlank { "Falha temporária ao carregar mais vídeos." }
                    }
                )
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    companion object {
        const val MAX_FEED_VIDEOS = 50
        private const val MIN_FILTER_MATCHES = 5
    }

    fun updateUrlInput(value: String) {
        _urlInput.value = value
        if (value.isBlank()) {
            _previewState.value = PreviewUiState.Idle
        }
    }

    fun updateTargetNicheInput(value: String) {
        _targetNicheInput.value = value
    }

    fun clearAnalyzer() {
        _urlInput.value = ""
        _previewState.value = PreviewUiState.Idle
    }

    fun handleSharedText(sharedText: String) {
        val extracted = YouTubeUrlParser.extractUrlFromSharedText(sharedText) ?: return
        _urlInput.value = extracted
        _pendingSharedUrl.value = extracted
        fetchPreviewForInput(extracted)
    }

    fun consumePendingSharedUrl() {
        _pendingSharedUrl.value = null
    }

    fun fetchPreviewForInput(rawInput: String = _urlInput.value) {
        val trimmed = rawInput.trim()
        if (YouTubeUrlParser.extractVideoId(trimmed) == null) {
            _previewState.value = PreviewUiState.Error(
                "Cole um link válido do YouTube (watch, youtu.be ou shorts)."
            )
            return
        }
        viewModelScope.launch {
            _previewState.value = PreviewUiState.Loading
            val result = repository.resolveVideoFromUrl(trimmed)
            result.fold(
                onSuccess = { video ->
                    _previewState.value = PreviewUiState.Loaded(video)
                },
                onFailure = { error ->
                    _previewState.value = PreviewUiState.Error(
                        error.localizedMessage ?: "Falha ao buscar metadados do vídeo."
                    )
                }
            )
        }
    }

    fun analyzeVideoWithAngleSeed(video: ViralVideo, angleSeed: String) {
        analyzeVideo(video = video, forceRefresh = false, targetNiche = "")
        _anglePivotInput.value = angleSeed.trim()
    }

    fun rankCurrentVideosForRecreation() {
        val currentPool = (trendingUiState.value as? TrendingUiState.Success)?.videos.orEmpty()
        if (currentPool.isEmpty()) return
        val poolLabel = "${NicheCategory.labelForId(_selectedCategoryId.value)} • " +
            "${ViralRegion.labelForCode(_selectedRegion.value)} • " +
            "${_selectedDurationFilter.value.label} • ${_selectedMinViewsFilter.value.label}"

        recreationRankJob?.cancel()
        recreationRankJob = viewModelScope.launch {
            _recreationRankState.value = RecreationRankUiState.Loading
            val result = repository.rankVideosForRecreation(
                candidates = currentPool,
                poolLabel = poolLabel,
            )
            result.fold(
                onSuccess = { ranking ->
                    _recreationRankState.value = RecreationRankUiState.Success(ranking)
                },
                onFailure = { error ->
                    _recreationRankState.value = RecreationRankUiState.Error(
                        error.localizedMessage ?: "Não foi possível eleger o vídeo vencedor agora."
                    )
                }
            )
        }
    }

    fun analyzeVideo(video: ViralVideo, forceRefresh: Boolean = false, targetNiche: String = _targetNicheInput.value.trim()) {
        _chatMessages.value = emptyList()
        _anglePivotState.value = AnglePivotUiState.Idle
        _anglePivotInput.value = ""
        _brazilAdaptState.value = BrazilAdaptUiState.Idle
        _brazilNicheInput.value = targetNiche
        _deepIntelState.value = DeepIntelUiState.Idle
        _ctrEvalState.value = CtrEvalUiState.Idle
        _ctrTitleInput.value = ""
        _generatedCoverBitmap.value = null
        _coverStudioState.value = CoverStudioUiState.Idle
        _coverHeadlineInput.value = ""
        _productionProjectState.value = ProductionProjectUiState.Idle
        _prePublishAuditState.value = PrePublishAuditUiState.Idle
        _publishKitState.value = PublishKitUiState.Idle
        _pendingNavigateToDetail.value = true

        viewModelScope.launch {
            if (!forceRefresh && targetNiche.isBlank()) {
                val cached = repository.getCachedAnalysis(video.videoId)
                if (cached != null) {
                    _analysisState.value = AnalysisUiState.Success(cached.video, cached.analysis)
                    return@launch
                }
            }

            _analysisState.value = AnalysisUiState.Loading(video, generatedChars = 0)
            val result = repository.analyzeAndCacheVideo(
                video = video,
                targetUserNiche = targetNiche,
                onProgressChars = { chars ->
                    _analysisState.update { current ->
                        if (current is AnalysisUiState.Loading && current.video.videoId == video.videoId) {
                            current.copy(generatedChars = chars)
                        } else {
                            current
                        }
                    }
                }
            )
            result.fold(
                onSuccess = { analysis ->
                    _analysisState.value = AnalysisUiState.Success(video, analysis)
                },
                onFailure = { error ->
                    _analysisState.value = AnalysisUiState.Error(
                        video = video,
                        message = error.localizedMessage ?: "Não foi possível gerar a análise viral."
                    )
                }
            )
        }
    }

    fun openSavedAnalysis(item: SavedAnalysisItem) {
        _chatMessages.value = emptyList()
        _anglePivotState.value = AnglePivotUiState.Idle
        _anglePivotInput.value = item.analysis.anglePivotPlan.angleDirectionHint
        _brazilAdaptState.value = BrazilAdaptUiState.Idle
        _brazilNicheInput.value = item.analysis.brazilBlueprint.targetNicheApplied
        _deepIntelState.value = DeepIntelUiState.Idle
        _ctrEvalState.value = CtrEvalUiState.Idle
        _ctrTitleInput.value = item.analysis.lastCtrEvaluation.testedTitle
        _generatedCoverBitmap.value = null
        _coverStudioState.value = CoverStudioUiState.Idle
        _coverHeadlineInput.value = ""
        _productionProjectState.value = ProductionProjectUiState.Idle
        _prePublishAuditState.value = PrePublishAuditUiState.Idle
        _publishKitState.value = PublishKitUiState.Idle
        _analysisState.value = AnalysisUiState.Success(item.video, item.analysis)
        _pendingNavigateToDetail.value = true
    }

    fun consumePendingNavigateToDetail() {
        _pendingNavigateToDetail.value = false
    }

    fun sendFollowUpQuestion(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _isChatSending.value) return
        val currentState = _analysisState.value as? AnalysisUiState.Success ?: return

        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = trimmed,
        )
        val assistantId = UUID.randomUUID().toString()
        val historySnapshot = _chatMessages.value.filter { !it.isStreaming }

        _chatMessages.value = historySnapshot + userMsg + ChatMessage(
            id = assistantId,
            isUser = false,
            text = "",
            isStreaming = true,
        )
        _isChatSending.value = true

        viewModelScope.launch {
            val result = repository.sendFollowUp(
                video = currentState.video,
                analysis = currentState.analysis,
                history = historySnapshot,
                question = trimmed,
                onDelta = { partial ->
                    _chatMessages.update { list ->
                        list.map { msg ->
                            if (msg.id == assistantId) msg.copy(text = partial, isStreaming = true) else msg
                        }
                    }
                }
            )
            result.fold(
                onSuccess = { fullReply ->
                    _chatMessages.update { list ->
                        list.map { msg ->
                            if (msg.id == assistantId) msg.copy(text = fullReply, isStreaming = false) else msg
                        }
                    }
                },
                onFailure = { error ->
                    _chatMessages.update { list ->
                        list.map { msg ->
                            if (msg.id == assistantId) {
                                msg.copy(
                                    text = "Erro ao responder: ${error.localizedMessage ?: "tente novamente."}",
                                    isStreaming = false,
                                )
                            } else {
                                msg
                            }
                        }
                    }
                }
            )
            _isChatSending.value = false
        }
    }

    fun updateSavedSearchQuery(query: String) {
        _savedSearchQuery.value = query
    }

    fun updateSavedSortMode(mode: SavedSortMode) {
        _savedSortMode.value = mode
    }

    fun deleteSaved(videoId: String) {
        viewModelScope.launch {
            repository.deleteSaved(videoId)
        }
    }

    fun diagnoseNiche(nicheName: String) {
        val trimmed = nicheName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            _nicheRadarState.value = NicheRadarUiState.Loading(trimmed)
            val result = repository.analyzeNichePatterns(trimmed)
            result.fold(
                onSuccess = { radar ->
                    _nicheRadarState.value = NicheRadarUiState.Success(radar)
                },
                onFailure = { error ->
                    _nicheRadarState.value = NicheRadarUiState.Error(
                        niche = trimmed,
                        message = error.localizedMessage ?: "Falha ao analisar o nicho."
                    )
                }
            )
        }
    }

    fun resetNicheRadar() {
        _nicheRadarState.value = NicheRadarUiState.Idle
    }

    fun updateAnglePivotInput(value: String) {
        _anglePivotInput.value = value
    }

    fun generateAnglePivotPlan(angleHint: String = _anglePivotInput.value) {
        val current = _analysisState.value as? AnalysisUiState.Success ?: return
        if (_anglePivotState.value is AnglePivotUiState.Loading) return
        val cleanHint = angleHint.trim()
        _anglePivotInput.value = cleanHint
        viewModelScope.launch {
            _anglePivotState.value = AnglePivotUiState.Loading(angleHint = cleanHint, generatedChars = 0)
            val result = repository.generateAndSaveAnglePivot(
                video = current.video,
                analysis = current.analysis,
                angleHint = cleanHint,
                onProgressChars = { chars ->
                    _anglePivotState.update { state ->
                        if (state is AnglePivotUiState.Loading) state.copy(generatedChars = chars) else state
                    }
                }
            )
            result.fold(
                onSuccess = { updatedAnalysis ->
                    _analysisState.update { state ->
                        if (state is AnalysisUiState.Success && state.video.videoId == current.video.videoId) {
                            AnalysisUiState.Success(current.video, updatedAnalysis)
                        } else {
                            state
                        }
                    }
                    _anglePivotState.value = AnglePivotUiState.Idle
                },
                onFailure = { error ->
                    _anglePivotState.value = AnglePivotUiState.Error(
                        error.localizedMessage ?: "Não foi possível gerar o manual de novo ângulo."
                    )
                }
            )
        }
    }

    fun updateBrazilNicheInput(value: String) {
        _brazilNicheInput.value = value
    }

    fun adaptBrazilBlueprintForNiche(targetNiche: String = _brazilNicheInput.value) {
        val current = _analysisState.value as? AnalysisUiState.Success ?: return
        if (_brazilAdaptState.value is BrazilAdaptUiState.Loading) return
        val cleanNiche = targetNiche.trim()
        _brazilNicheInput.value = cleanNiche
        viewModelScope.launch {
            _brazilAdaptState.value = BrazilAdaptUiState.Loading(targetNiche = cleanNiche, generatedChars = 0)
            val result = repository.adaptAndSaveBrazilBlueprint(
                video = current.video,
                analysis = current.analysis,
                targetNiche = cleanNiche,
                onProgressChars = { chars ->
                    _brazilAdaptState.update { state ->
                        if (state is BrazilAdaptUiState.Loading) state.copy(generatedChars = chars) else state
                    }
                }
            )
            result.fold(
                onSuccess = { updatedAnalysis ->
                    _analysisState.update { state ->
                        if (state is AnalysisUiState.Success && state.video.videoId == current.video.videoId) {
                            AnalysisUiState.Success(current.video, updatedAnalysis)
                        } else {
                            state
                        }
                    }
                    _brazilAdaptState.value = BrazilAdaptUiState.Idle
                },
                onFailure = { error ->
                    _brazilAdaptState.value = BrazilAdaptUiState.Error(
                        error.localizedMessage ?: "Não foi possível adaptar o Plano Brasil para esse nicho."
                    )
                }
            )
        }
    }

    fun runDeepIntelligence() {
        val current = _analysisState.value as? AnalysisUiState.Success ?: return
        if (_deepIntelState.value is DeepIntelUiState.Loading) return
        viewModelScope.launch {
            _deepIntelState.value = DeepIntelUiState.Loading("Iniciando investigação real…", 0)
            val result = repository.runAndSaveDeepIntelligence(
                video = current.video,
                analysis = current.analysis,
                onStageUpdate = { stage ->
                    _deepIntelState.update { state ->
                        if (state is DeepIntelUiState.Loading) state.copy(stageMessage = stage) else state
                    }
                },
                onProgressChars = { chars ->
                    _deepIntelState.update { state ->
                        if (state is DeepIntelUiState.Loading) state.copy(generatedChars = chars) else state
                    }
                },
            )
            result.fold(
                onSuccess = { updatedAnalysis ->
                    _analysisState.update { state ->
                        if (state is AnalysisUiState.Success && state.video.videoId == current.video.videoId) {
                            AnalysisUiState.Success(current.video, updatedAnalysis)
                        } else {
                            state
                        }
                    }
                    _deepIntelState.value = DeepIntelUiState.Idle
                },
                onFailure = { error ->
                    _deepIntelState.value = DeepIntelUiState.Error(
                        error.localizedMessage ?: "Não foi possível concluir a investigação profunda."
                    )
                }
            )
        }
    }

    fun updateCtrTitleInput(value: String) {
        _ctrTitleInput.value = value
    }

    private fun normalizeTitleKey(videoId: String, title: String): String =
        ScoringMath.normalizeTitleKey(videoId, title)

    fun evaluateCtrTitle(candidateTitle: String = _ctrTitleInput.value) {
        val current = _analysisState.value as? AnalysisUiState.Success ?: return
        if (_ctrEvalState.value is CtrEvalUiState.Loading) return
        val clean = candidateTitle.trim()
        if (clean.isEmpty()) return
        _ctrTitleInput.value = clean

        val cacheKey = normalizeTitleKey(current.video.videoId, clean)
        val savedLast = current.analysis.lastCtrEvaluation
        val cachedHit = ctrEvalCache[cacheKey]
            ?: savedLast.takeIf {
                it.isPopulated && normalizeTitleKey(current.video.videoId, it.testedTitle) == cacheKey
            }
        if (cachedHit != null) {
            ctrEvalCache[cacheKey] = cachedHit
            val updated = current.analysis.copy(lastCtrEvaluation = cachedHit)
            _analysisState.value = AnalysisUiState.Success(current.video, updated)
            _ctrEvalState.value = CtrEvalUiState.Idle
            return
        }

        val competitorTitles = current.analysis.deepIntelligence.brazilSaturation.competitors.map { it.title }
        viewModelScope.launch {
            _ctrEvalState.value = CtrEvalUiState.Loading
            val result = repository.evaluateAndSaveCtr(
                video = current.video,
                analysis = current.analysis,
                candidateTitle = clean,
                competitors = competitorTitles,
            )
            result.fold(
                onSuccess = { updatedAnalysis ->
                    ctrEvalCache[cacheKey] = updatedAnalysis.lastCtrEvaluation
                    _analysisState.update { state ->
                        if (state is AnalysisUiState.Success && state.video.videoId == current.video.videoId) {
                            AnalysisUiState.Success(current.video, updatedAnalysis)
                        } else {
                            state
                        }
                    }
                    _ctrEvalState.value = CtrEvalUiState.Idle
                },
                onFailure = { error ->
                    _ctrEvalState.value = CtrEvalUiState.Error(
                        error.localizedMessage ?: "Não foi possível avaliar o título."
                    )
                }
            )
        }
    }

    fun updateCharacterDescription(value: String) {
        _characterDescription.value = value
    }

    fun updateCoverHeadlineInput(value: String) {
        _coverHeadlineInput.value = value
    }

    fun pickCharacterReferenceUri(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val decoded = CoverStudioGenerator.decodeUriBitmap(getApplication(), uri)
            if (decoded != null) {
                _characterRefBitmap.value = decoded
                _coverStudioState.value = CoverStudioUiState.Idle
            } else {
                _coverStudioState.value = CoverStudioUiState.Error(
                    "Não foi possível carregar essa foto. Tente outra imagem."
                )
            }
        }
    }

    fun clearCharacterReferencePhoto() {
        _characterRefBitmap.value = null
    }

    fun generateCustomCover() {
        val current = _analysisState.value as? AnalysisUiState.Success ?: return
        if (_coverStudioState.value is CoverStudioUiState.Loading) return
        viewModelScope.launch {
            _coverStudioState.value = CoverStudioUiState.Loading
            val result = repository.generateCustomCover(
                video = current.video,
                analysis = current.analysis,
                characterRefBitmap = _characterRefBitmap.value,
                characterDescription = _characterDescription.value,
                headlineTextPt = _coverHeadlineInput.value,
                chosenAngleHint = _anglePivotInput.value,
            )
            result.fold(
                onSuccess = { bitmap ->
                    if ((_analysisState.value as? AnalysisUiState.Success)?.video?.videoId == current.video.videoId) {
                        _generatedCoverBitmap.value = bitmap
                    }
                    _coverStudioState.value = CoverStudioUiState.Idle
                },
                onFailure = { error ->
                    _coverStudioState.value = CoverStudioUiState.Error(
                        error.localizedMessage ?: "Falha ao gerar capa personalizada."
                    )
                }
            )
        }
    }

    fun generateProductionProject() {
        val current = _analysisState.value as? AnalysisUiState.Success ?: return
        if (_productionProjectState.value is ProductionProjectUiState.Loading) return
        viewModelScope.launch {
            _productionProjectState.value = ProductionProjectUiState.Loading(generatedChars = 0)
            val result = repository.generateAndSaveProductionProject(
                video = current.video,
                analysis = current.analysis,
                characterDescription = _characterDescription.value,
                angleOverride = _anglePivotInput.value,
                headlineOverride = _ctrTitleInput.value.ifBlank { _coverHeadlineInput.value },
                onStageUpdate = { stage ->
                    _productionProjectState.update { state ->
                        if (state is ProductionProjectUiState.Loading) {
                            state.copy(stageMessage = stage)
                        } else {
                            state
                        }
                    }
                },
                onProgressChars = { chars ->
                    _productionProjectState.update { state ->
                        if (state is ProductionProjectUiState.Loading) {
                            state.copy(generatedChars = chars)
                        } else {
                            state
                        }
                    }
                },
            )
            result.fold(
                onSuccess = { updatedAnalysis ->
                    _analysisState.update { state ->
                        if (state is AnalysisUiState.Success && state.video.videoId == current.video.videoId) {
                            AnalysisUiState.Success(current.video, updatedAnalysis)
                        } else {
                            state
                        }
                    }
                    _productionProjectState.value = ProductionProjectUiState.Idle
                },
                onFailure = { error ->
                    _productionProjectState.value = ProductionProjectUiState.Error(
                        error.localizedMessage ?: "Não foi possível gerar o projeto completo IA."
                    )
                }
            )
        }
    }

    fun runPrePublishAudit(
        myTitle: String,
        myChanges: String,
        myHook15s: String,
        myCoverIdea: String,
        plannedDuration: String,
    ) {
        val current = _analysisState.value as? AnalysisUiState.Success ?: return
        if (_prePublishAuditState.value is PrePublishAuditUiState.Loading) return
        viewModelScope.launch {
            _prePublishAuditState.value = PrePublishAuditUiState.Loading
            val result = repository.runAndSavePrePublishAudit(
                video = current.video,
                analysis = current.analysis,
                myTitle = myTitle,
                myChanges = myChanges,
                myHook15s = myHook15s,
                myCoverIdea = myCoverIdea,
                plannedDuration = plannedDuration,
            )
            result.fold(
                onSuccess = { updatedAnalysis ->
                    _analysisState.update { state ->
                        if (state is AnalysisUiState.Success && state.video.videoId == current.video.videoId) {
                            AnalysisUiState.Success(current.video, updatedAnalysis)
                        } else {
                            state
                        }
                    }
                    _prePublishAuditState.value = PrePublishAuditUiState.Idle
                },
                onFailure = { error ->
                    _prePublishAuditState.value = PrePublishAuditUiState.Error(
                        error.localizedMessage ?: "Não foi possível avaliar seu novo vídeo."
                    )
                }
            )
        }
    }

    fun pickUploadedVideoUri(uri: Uri?) {
        if (uri == null) return
        runCatching {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        viewModelScope.launch {
            _vlcCapturedFrames.value = emptyList()
            _uploadedVideoAuditState.value = UploadedVideoAuditUiState.ReadingMetadata
            val result = uploadedVideoAnalyzer.extractMetadata(getApplication(), uri)
            result.fold(
                onSuccess = { meta ->
                    _uploadedVideoMetadata.value = meta
                    _uploadedVideoAuditState.value = UploadedVideoAuditUiState.Idle
                },
                onFailure = { error ->
                    _uploadedVideoMetadata.value = null
                    _uploadedVideoAuditState.value = UploadedVideoAuditUiState.Error(
                        error.localizedMessage ?: "Não foi possível ler o vídeo selecionado."
                    )
                }
            )
        }
    }

    fun saveVlcCapturedFrames(
        frames: List<Pair<Long, Bitmap>>,
        detectedDurationMs: Long,
        preview: Bitmap?,
    ) {
        if (frames.isEmpty()) return
        val existing = if (frames.size == 1) {
            (_vlcCapturedFrames.value + frames).sortedBy { it.first }.takeLast(12)
        } else {
            frames.sortedBy { it.first }.take(12)
        }
        _vlcCapturedFrames.value = existing
        _uploadedVideoMetadata.update { current ->
            current?.copy(
                durationMs = if (detectedDurationMs > current.durationMs) detectedDurationMs else current.durationMs,
                previewThumbnail = preview ?: current.previewThumbnail,
                metadataDecoded = true,
                decodedByVlc = true,
            )
        }
        if (_uploadedVideoAuditState.value is UploadedVideoAuditUiState.Error) {
            _uploadedVideoAuditState.value = UploadedVideoAuditUiState.Idle
        }
    }

    fun clearUploadedVideo() {
        _uploadedVideoMetadata.value = null
        _vlcCapturedFrames.value = emptyList()
        _uploadedVideoAuditState.value = UploadedVideoAuditUiState.Idle
    }

    fun analyzeUploadedVideo(
        plannedTitle: String,
        targetNiche: String,
        compareWithActiveReference: Boolean,
        spokenTranscript: String = "",
        usedChannelsRaw: String = "",
        forceRefresh: Boolean = false,
    ) {
        val meta = _uploadedVideoMetadata.value ?: return
        val currentState = _uploadedVideoAuditState.value
        if (currentState is UploadedVideoAuditUiState.Analyzing || currentState is UploadedVideoAuditUiState.ReadingMetadata) {
            return
        }
        val activeSuccess = if (compareWithActiveReference) {
            _analysisState.value as? AnalysisUiState.Success
        } else {
            null
        }
        val vlcFrames = _vlcCapturedFrames.value
        val cacheKey = listOf(
            meta.displayName,
            meta.fileSizeBytes.toString(),
            meta.durationMs.toString(),
            plannedTitle.trim().lowercase(),
            targetNiche.trim().lowercase(),
            activeSuccess?.video?.videoId.orEmpty(),
            spokenTranscript.trim().hashCode().toString(),
            usedChannelsRaw.trim().lowercase(),
            vlcFrames.size.toString(),
        ).joinToString("|")

        if (!forceRefresh) {
            val cached = uploadedVideoAuditCache[cacheKey]
            if (cached != null) {
                _uploadedVideoAuditState.value = UploadedVideoAuditUiState.Success(
                    cached.copy(fromCache = true)
                )
                return
            }
        }

        viewModelScope.launch {
            _uploadedVideoAuditState.value = UploadedVideoAuditUiState.Analyzing(
                "Preparando análise do vídeo..."
            )
            val result = uploadedVideoAnalyzer.analyzeUploadedVideo(
                context = getApplication(),
                metadata = meta,
                plannedTitle = plannedTitle,
                targetNiche = targetNiche,
                referenceVideo = activeSuccess?.video,
                referenceAnalysis = activeSuccess?.analysis,
                spokenTranscript = spokenTranscript,
                usedChannelsRaw = usedChannelsRaw,
                preCapturedVlcFrames = vlcFrames,
                onStageChange = { stage ->
                    _uploadedVideoAuditState.value = UploadedVideoAuditUiState.Analyzing(stage)
                },
            )
            result.fold(
                onSuccess = { report ->
                    uploadedVideoAuditCache[cacheKey] = report.copy(fromCache = false)
                    _uploadedVideoAuditState.value = UploadedVideoAuditUiState.Success(
                        report.copy(fromCache = false)
                    )
                },
                onFailure = { error ->
                    _uploadedVideoAuditState.value = UploadedVideoAuditUiState.Error(
                        error.localizedMessage ?: "Não foi possível analisar o vídeo enviado."
                    )
                }
            )
        }
    }

    fun pickThumbnailAuditUri(uri: Uri?) {
        if (uri == null) return
        runCatching {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        viewModelScope.launch {
            _thumbnailAuditState.value = ThumbnailAuditUiState.ReadingImage
            val result = thumbnailAuditAnalyzer.extractMetadata(getApplication(), uri)
            result.fold(
                onSuccess = { meta ->
                    _uploadedThumbnailMetadata.value = meta
                    _thumbnailAuditState.value = ThumbnailAuditUiState.Idle
                },
                onFailure = { error ->
                    _uploadedThumbnailMetadata.value = null
                    _thumbnailAuditState.value = ThumbnailAuditUiState.Error(
                        error.localizedMessage ?: "Não foi possível ler esta imagem de capa."
                    )
                }
            )
        }
    }

    fun clearThumbnailAudit() {
        _uploadedThumbnailMetadata.value = null
        _thumbnailAuditState.value = ThumbnailAuditUiState.Idle
    }

    fun analyzeUploadedThumbnail(
        videoTitle: String,
        targetNiche: String,
        compareWithActiveReference: Boolean,
    ) {
        val meta = _uploadedThumbnailMetadata.value ?: return
        val current = _thumbnailAuditState.value
        if (current is ThumbnailAuditUiState.Analyzing || current is ThumbnailAuditUiState.ReadingImage) return

        val activeSuccess = if (compareWithActiveReference) {
            _analysisState.value as? AnalysisUiState.Success
        } else {
            null
        }

        viewModelScope.launch {
            _thumbnailAuditState.value = ThumbnailAuditUiState.Analyzing
            val result = thumbnailAuditAnalyzer.evaluateThumbnail(
                metadata = meta,
                videoTitle = videoTitle,
                targetNiche = targetNiche,
                referenceVideo = activeSuccess?.video,
            )
            result.fold(
                onSuccess = { report ->
                    _thumbnailAuditState.value = ThumbnailAuditUiState.Success(report)
                },
                onFailure = { error ->
                    _thumbnailAuditState.value = ThumbnailAuditUiState.Error(
                        error.localizedMessage ?: "Não foi possível analisar esta capa."
                    )
                }
            )
        }
    }

    fun saveChannelBrandKit(kit: ChannelBrandKit) {
        channelBrandStore.save(kit)
        _channelBrandKit.value = kit.copy(updatedAtMillis = System.currentTimeMillis())
    }

    fun pickStudioScreenshots(uris: List<Uri>) {
        if (uris.isEmpty()) return
        uris.forEach { uri ->
            runCatching {
                getApplication<Application>().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }
        viewModelScope.launch {
            _studioAuditState.value = StudioAuditUiState.ReadingImages
            val bitmaps = studioScreenshotAnalyzer.decodeScreenshots(getApplication(), uris)
            if (bitmaps.isEmpty()) {
                _studioAuditState.value = StudioAuditUiState.Error(
                    "Não foi possível abrir os prints selecionados."
                )
            } else {
                _studioScreenshots.value = bitmaps
                _studioAuditState.value = StudioAuditUiState.Idle
            }
        }
    }

    fun clearStudioScreenshots() {
        _studioScreenshots.value = emptyList()
        _studioAuditState.value = StudioAuditUiState.Idle
    }

    fun analyzeStudioScreenshots(contextHint: String) {
        val list = _studioScreenshots.value
        if (list.isEmpty()) return
        if (_studioAuditState.value is StudioAuditUiState.Analyzing) return
        viewModelScope.launch {
            _studioAuditState.value = StudioAuditUiState.Analyzing
            val result = studioScreenshotAnalyzer.analyzeScreenshots(list, contextHint.trim())
            result.fold(
                onSuccess = { report -> _studioAuditState.value = StudioAuditUiState.Success(report) },
                onFailure = { error ->
                    _studioAuditState.value = StudioAuditUiState.Error(
                        error.localizedMessage ?: "Não foi possível analisar os prints."
                    )
                }
            )
        }
    }

    fun pickAbThumbnail(isSlotA: Boolean, uri: Uri?) {
        if (uri == null) return
        runCatching {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        viewModelScope.launch {
            _abTestState.value = ThumbnailAbTestUiState.LoadingImage
            val result = thumbnailAuditAnalyzer.extractMetadata(getApplication(), uri)
            result.fold(
                onSuccess = { meta ->
                    val bmp = meta.previewBitmap
                    if (bmp != null) {
                        val slot = AbThumbnailSlot(
                            uriString = meta.uriString,
                            displayName = meta.displayName,
                            bitmap = bmp,
                        )
                        if (isSlotA) _abSlotA.value = slot else _abSlotB.value = slot
                        _abTestState.value = ThumbnailAbTestUiState.Idle
                    } else {
                        _abTestState.value = ThumbnailAbTestUiState.Error("Imagem inválida para comparação.")
                    }
                },
                onFailure = { error ->
                    _abTestState.value = ThumbnailAbTestUiState.Error(
                        error.localizedMessage ?: "Não foi possível ler a imagem."
                    )
                }
            )
        }
    }

    fun clearAbTest() {
        _abSlotA.value = null
        _abSlotB.value = null
        _abTestState.value = ThumbnailAbTestUiState.Idle
    }

    fun runThumbnailAbTest(titleA: String, titleB: String, nicheHint: String) {
        val a = _abSlotA.value ?: return
        val b = _abSlotB.value ?: return
        if (_abTestState.value is ThumbnailAbTestUiState.Comparing) return
        viewModelScope.launch {
            _abTestState.value = ThumbnailAbTestUiState.Comparing
            val result = thumbnailAbTestAnalyzer.compareOptions(
                slotA = a,
                titleA = titleA,
                slotB = b,
                titleB = titleB,
                nicheHint = nicheHint.ifBlank { _channelBrandKit.value.niche },
            )
            result.fold(
                onSuccess = { report -> _abTestState.value = ThumbnailAbTestUiState.Success(report) },
                onFailure = { error ->
                    _abTestState.value = ThumbnailAbTestUiState.Error(
                        error.localizedMessage ?: "Não foi possível comparar as duas capas."
                    )
                }
            )
        }
    }

    fun generatePublishKit(sourceChannelsRaw: String = "") {
        val current = _analysisState.value as? AnalysisUiState.Success ?: return
        if (_publishKitState.value is PublishKitUiState.Loading) return
        viewModelScope.launch {
            _publishKitState.value = PublishKitUiState.Loading
            val result = repository.generateAndSavePublishKit(
                video = current.video,
                analysis = current.analysis,
                brandKit = _channelBrandKit.value,
                sourceChannelsRaw = sourceChannelsRaw,
            )
            result.fold(
                onSuccess = { updatedAnalysis ->
                    _analysisState.update { state ->
                        if (state is AnalysisUiState.Success && state.video.videoId == current.video.videoId) {
                            AnalysisUiState.Success(current.video, updatedAnalysis)
                        } else {
                            state
                        }
                    }
                    _publishKitState.value = PublishKitUiState.Idle
                },
                onFailure = { error ->
                    _publishKitState.value = PublishKitUiState.Error(
                        error.localizedMessage ?: "Não foi possível gerar o Kit de Publicação."
                    )
                }
            )
        }
    }

    fun updateMyChannelInput(value: String) {
        _myChannelInput.value = value
        if (_channelMatchState.value is ChannelMatchUiState.Error) {
            _channelMatchState.value = ChannelMatchUiState.Idle
        }
    }

    fun linkMyChannel(rawInput: String = _myChannelInput.value) {
        val cleaned = rawInput.trim()
        if (cleaned.isBlank()) {
            _channelMatchState.value = ChannelMatchUiState.Error("Cole o @handle, nome ou link do seu canal.")
            return
        }
        if (_channelMatchState.value is ChannelMatchUiState.Loading) return
        viewModelScope.launch {
            _channelMatchState.value = ChannelMatchUiState.Loading("Lendo dados reais do seu canal…")
            val result = repository.analyzeAndMatchChannel(
                rawInput = cleaned,
                onStage = { stage ->
                    _channelMatchState.value = ChannelMatchUiState.Loading(stage)
                },
            )
            result.fold(
                onSuccess = { profile ->
                    channelProfileStore.save(profile)
                    _matchedChannelProfile.value = profile
                    _myChannelInput.value = profile.inputRaw
                    _selectedCategoryId.value = profile.primaryCategoryId
                    _channelMatchState.value = ChannelMatchUiState.Idle
                    refreshTrending()
                },
                onFailure = { err ->
                    _channelMatchState.value = ChannelMatchUiState.Error(
                        err.localizedMessage ?: "Não foi possível analisar o canal informado."
                    )
                }
            )
        }
    }

    fun clearMatchedChannel() {
        channelProfileStore.save(null)
        _matchedChannelProfile.value = null
        _channelMatchState.value = ChannelMatchUiState.Idle
        _selectedCategoryId.value = "0"
        if (repository.isYouTubeApiConfigured) refreshTrending()
    }

    fun updateChannelDiagnosticInput(value: String) {
        _channelDiagnosticInput.value = value
        if (_channelDiagnosticState.value is ChannelDiagnosticUiState.Error) {
            _channelDiagnosticState.value = ChannelDiagnosticUiState.Idle
        }
    }

    fun runChannelDiagnostic(rawInput: String = _channelDiagnosticInput.value) {
        val clean = rawInput.trim()
        if (clean.isBlank()) {
            _channelDiagnosticState.value = ChannelDiagnosticUiState.Error(
                "Cole o link de um vídeo postado, @handle ou link do seu canal."
            )
            return
        }
        if (_channelDiagnosticState.value is ChannelDiagnosticUiState.Loading) return
        _channelDiagnosticInput.value = clean
        viewModelScope.launch {
            _channelDiagnosticState.value = ChannelDiagnosticUiState.Loading(
                "Conectando ao canal..."
            )
            val result = repository.diagnoseChannel(
                rawInput = clean,
                onStageChange = { stage ->
                    _channelDiagnosticState.value = ChannelDiagnosticUiState.Loading(stage)
                },
            )
            result.fold(
                onSuccess = { report ->
                    _channelDiagnosticState.value = ChannelDiagnosticUiState.Success(report)
                },
                onFailure = { error ->
                    _channelDiagnosticState.value = ChannelDiagnosticUiState.Error(
                        error.localizedMessage ?: "Não foi possível diagnosticar este canal."
                    )
                }
            )
        }
    }

    fun updateShortsClipUrlInput(value: String) {
        _shortsClipUrlInput.value = value
        if (_shortsClipState.value is ShortsClipUiState.Error) {
            _shortsClipState.value = ShortsClipUiState.Idle
        }
    }

    fun generateShortsClips(
        rawUrl: String,
        optionalTranscript: String = "",
        desiredCount: Int = 4,
    ) {
        val clean = rawUrl.trim()
        if (clean.isBlank()) {
            _shortsClipState.value = ShortsClipUiState.Error("Cole o link do vídeo do YouTube.")
            return
        }
        if (_shortsClipState.value is ShortsClipUiState.Loading) return
        _shortsClipUrlInput.value = clean
        val cacheKey = "${clean.lowercase()}|${optionalTranscript.trim().hashCode()}|$desiredCount"
        shortsClipCache[cacheKey]?.let { cached ->
            _shortsClipState.value = ShortsClipUiState.Success(cached.copy(fromCache = true))
            return
        }
        viewModelScope.launch {
            _shortsClipState.value = ShortsClipUiState.Loading("Preparando análise para Shorts...")
            val result = repository.suggestShortsClipsForUrl(
                rawUrl = clean,
                optionalTranscript = optionalTranscript,
                desiredCount = desiredCount,
                onStageChange = { stage ->
                    _shortsClipState.value = ShortsClipUiState.Loading(stage)
                },
            )
            result.fold(
                onSuccess = { report ->
                    shortsClipCache[cacheKey] = report.copy(fromCache = false)
                    _shortsClipState.value = ShortsClipUiState.Success(report.copy(fromCache = false))
                },
                onFailure = { error ->
                    _shortsClipState.value = ShortsClipUiState.Error(
                        error.localizedMessage ?: "Não foi possível gerar cortes para Shorts."
                    )
                }
            )
        }
    }

    fun updateApiKeyInput(value: String) {
        _apiKeyInput.value = value
        if (_apiKeyUiState.value is ApiKeyUiState.Error || _apiKeyUiState.value is ApiKeyUiState.Success) {
            _apiKeyUiState.value = ApiKeyUiState.Idle
        }
    }

    fun resetApiKeyFeedback() {
        if (_apiKeyUiState.value !is ApiKeyUiState.Testing) {
            _apiKeyUiState.value = ApiKeyUiState.Idle
        }
    }

    // Saved full searches (no API quota spent when reopening!)
    fun saveCurrentExploreSearch(customLabel: String = "", note: String = "") {
        val visible = (trendingUiState.value as? TrendingUiState.Success)?.videos.orEmpty()
        if (visible.isEmpty()) return
        val region = _selectedRegion.value
        val category = _selectedCategoryId.value
        val channel = _selectedChannelFilter.value
        val duration = _selectedDurationFilter.value
        val minViews = _selectedMinViewsFilter.value
        val sort = _exploreSort.value
        val temp = SavedSearchItem(
            id = UUID.randomUUID().toString(),
            label = customLabel.trim(),
            regionCode = region,
            categoryId = category,
            channelFilter = channel,
            durationFilter = duration,
            minViewsFilter = minViews,
            sortMode = sort,
            videos = visible,
            savedAtMillis = System.currentTimeMillis(),
            note = note.trim(),
        )
        val finalItem = temp.copy(
            label = customLabel.trim().ifBlank { temp.filterSummary }
        )
        viewModelScope.launch {
            repository.saveSearchSnapshot(finalItem)
        }
    }

    fun openSavedSearch(item: SavedSearchItem) {
        feedJob?.cancel()
        loadMoreJob?.cancel()
        filterSearchJob?.cancel()
        _isLoadingMore.value = false
        _loadMoreNotice.value = "Pesquisa salva aberta (${item.videos.size} vídeos, sem gastar cota da API)."
        _selectedRegion.value = item.regionCode
        _selectedCategoryId.value = item.categoryId
        _selectedChannelFilter.value = item.channelFilter
        _selectedDurationFilter.value = item.durationFilter
        _selectedMinViewsFilter.value = item.minViewsFilter
        _exploreSort.value = item.sortMode
        _rawTrendingState.value = TrendingUiState.Success(item.videos)
        _canLoadMore.value = item.videos.size < MAX_FEED_VIDEOS
        _pendingNavigateToExplore.value = true
    }

    fun consumePendingNavigateToExplore() {
        _pendingNavigateToExplore.value = false
    }

    fun deleteSavedSearch(id: String) {
        viewModelScope.launch {
            repository.deleteSavedSearch(id)
        }
    }

    // Multi-AI Provider manager actions
    fun loadAiProviderConfig(providerId: AiProviderId): AiProviderConfig =
        aiProviderStore.loadConfig(providerId)

    fun saveAndActivateAiProvider(config: AiProviderConfig) {
        aiProviderStore.saveConfig(config, makeActive = true)
        AiProviderRuntime.activeConfig = config
        _activeAiConfig.value = config
        _configuredAiProviders.value = aiProviderStore.loadConfiguredProviderIds()
        _aiActionState.value = AiProviderActionState.Success(
            "Ativado: ${config.providerId.displayName} (${config.model.ifBlank { "padrão" }})"
        )
    }

    fun testAiProvider(config: AiProviderConfig) {
        if (_aiActionState.value is AiProviderActionState.Testing) return
        viewModelScope.launch {
            _aiActionState.value = AiProviderActionState.Testing
            val res = AiProviderRuntime.client.testConnection(config)
            res.fold(
                onSuccess = { msg ->
                    aiProviderStore.saveConfig(config, makeActive = false)
                    _configuredAiProviders.value = aiProviderStore.loadConfiguredProviderIds()
                    _aiActionState.value = AiProviderActionState.Success(msg)
                },
                onFailure = { err ->
                    _aiActionState.value = AiProviderActionState.Error(
                        err.localizedMessage ?: "Falha ao testar conexão com a IA."
                    )
                }
            )
        }
    }

    fun fetchAiModels(config: AiProviderConfig) {
        if (_aiModelsState.value is AiModelsUiState.Loading) return
        viewModelScope.launch {
            _aiModelsState.value = AiModelsUiState.Loading
            val res = AiProviderRuntime.client.listModels(config)
            res.fold(
                onSuccess = { list ->
                    _aiModelsState.value = AiModelsUiState.Loaded(list)
                },
                onFailure = { err ->
                    _aiModelsState.value = AiModelsUiState.Error(
                        err.localizedMessage ?: "Não foi possível listar modelos desse provedor."
                    )
                }
            )
        }
    }

    fun resetAiProviderFeedback() {
        if (_aiActionState.value !is AiProviderActionState.Testing) {
            _aiActionState.value = AiProviderActionState.Idle
        }
    }

    fun resetAiModelsState() {
        _aiModelsState.value = AiModelsUiState.Idle
    }

    fun testAndSaveYouTubeApiKey() {
        val candidate = _apiKeyInput.value.trim()
        if (candidate.isBlank()) {
            _apiKeyUiState.value = ApiKeyUiState.Error("Cole uma chave válida do YouTube Data API v3.")
            return
        }
        if (_apiKeyUiState.value is ApiKeyUiState.Testing) return
        viewModelScope.launch {
            _apiKeyUiState.value = ApiKeyUiState.Testing
            val testResult = youTubeRepository.testApiKey(candidate)
            testResult.fold(
                onSuccess = {
                    apiKeyStore.saveCustomKey(candidate)
                    youTubeRepository.clearCaches()
                    _isUsingCustomKey.value = true
                    _apiKeyUiState.value = ApiKeyUiState.Success("Chave validada e salva! Atualizando vídeos…")
                    refreshTrending()
                },
                onFailure = { err ->
                    _apiKeyUiState.value = ApiKeyUiState.Error(
                        err.localizedMessage ?: "Não foi possível validar essa chave."
                    )
                }
            )
        }
    }

    fun restoreDefaultYouTubeApiKey() {
        apiKeyStore.clearCustomKey()
        youTubeRepository.clearCaches()
        _apiKeyInput.value = ""
        _isUsingCustomKey.value = false
        _apiKeyUiState.value = ApiKeyUiState.Success("Voltou para a chave padrão do app.")
        if (youTubeRepository.isDefaultKeyConfigured) {
            refreshTrending()
        } else {
            _rawTrendingState.value = TrendingUiState.MissingApiKey
        }
    }
}
