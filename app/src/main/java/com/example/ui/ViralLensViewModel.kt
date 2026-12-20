package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.CoverStudioGenerator
import com.example.data.ai.ViralAiAnalyzer
import com.example.data.local.AppDatabase
import com.example.data.model.ChannelFilterMode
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
import com.example.data.model.SavedSortMode
import com.example.data.model.ScoringMath
import com.example.data.model.TitleCtrEvaluation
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
    data class Loading(val generatedChars: Int = 0) : ProductionProjectUiState
    data class Error(val message: String) : ProductionProjectUiState
}

class ViralLensViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ViralLensRepository(
        youTubeRepository = YouTubeRepository(),
        aiAnalyzer = ViralAiAnalyzer(),
        savedDao = AppDatabase.getInstance(application).savedAnalysisDao(),
    )

    val isYouTubeApiConfigured: Boolean = repository.isYouTubeApiConfigured

    private val _selectedRegion = MutableStateFlow(ViralRegion.GLOBAL_CODE)
    val selectedRegion: StateFlow<String> = _selectedRegion.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow("0")
    val selectedCategoryId: StateFlow<String> = _selectedCategoryId.asStateFlow()

    private val _selectedChannelFilter = MutableStateFlow(ChannelFilterMode.ALL)
    val selectedChannelFilter: StateFlow<ChannelFilterMode> = _selectedChannelFilter.asStateFlow()

    private val _selectedDurationFilter = MutableStateFlow(DurationFilterMode.MID_3_20)
    val selectedDurationFilter: StateFlow<DurationFilterMode> = _selectedDurationFilter.asStateFlow()

    private val _selectedMinViewsFilter = MutableStateFlow(MinViewsFilterMode.ONE_M)
    val selectedMinViewsFilter: StateFlow<MinViewsFilterMode> = _selectedMinViewsFilter.asStateFlow()

    private val _exploreSort = MutableStateFlow(ExploreSortMode.OUTLIER)
    val exploreSort: StateFlow<ExploreSortMode> = _exploreSort.asStateFlow()

    private val _rawTrendingState = MutableStateFlow<TrendingUiState>(
        if (repository.isYouTubeApiConfigured) TrendingUiState.Idle else TrendingUiState.MissingApiKey
    )

    private var feedCursor = ViralFeedCursor()
    private var feedJob: Job? = null
    private var loadMoreJob: Job? = null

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
            TrendingUiState.Success(sorted)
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
        if (repository.isYouTubeApiConfigured) {
            // Reset search cursor when duration changes so search API uses the exact new videoDuration
            refreshTrending()
        }
    }

    fun selectChannelFilter(mode: ChannelFilterMode) {
        _selectedChannelFilter.value = mode
        maybeTopUpIfLow()
    }

    fun selectMinViewsFilter(mode: MinViewsFilterMode) {
        _selectedMinViewsFilter.value = mode
        maybeTopUpIfLow()
    }

    private fun maybeTopUpIfLow() {
        val current = _rawTrendingState.value as? TrendingUiState.Success ?: return
        val matchCount = current.videos.count(::matchesActiveFilters)
        if (
            matchCount < 8 &&
            !feedCursor.trendingExhausted &&
            !feedCursor.searchQuotaHit &&
            feedCursor.hasMore &&
            !_isLoadingMore.value &&
            feedJob?.isActive != true
        ) {
            loadMoreTrending()
        }
    }

    private fun matchesActiveFilters(video: ViralVideo): Boolean {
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

    fun refreshTrending() {
        if (!repository.isYouTubeApiConfigured) {
            _rawTrendingState.value = TrendingUiState.MissingApiKey
            return
        }
        feedJob?.cancel()
        loadMoreJob?.cancel()
        _isLoadingMore.value = false
        _loadMoreNotice.value = null
        feedCursor = ViralFeedCursor()
        _canLoadMore.value = true

        val region = _selectedRegion.value
        val category = _selectedCategoryId.value
        val duration = _selectedDurationFilter.value

        feedJob = viewModelScope.launch {
            _rawTrendingState.value = TrendingUiState.Loading
            val accumulated = linkedMapOf<String, ViralVideo>()

            // Step 1: Fast trending page (chart=mostPopular)
            val firstResult = repository.fetchViralFeedPage(
                regionCode = region,
                categoryId = category,
                durationFilter = duration,
                cursor = feedCursor,
                forceSearch = false,
            )

            firstResult.fold(
                onSuccess = { page ->
                    feedCursor = page.nextCursor
                    _canLoadMore.value = page.nextCursor.hasMore
                    page.warningMessage?.let { _loadMoreNotice.value = it }
                    page.videos.forEach { accumulated.putIfAbsent(it.videoId, it) }
                    _rawTrendingState.value = TrendingUiState.Success(accumulated.values.toList())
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
                            _canLoadMore.value = page.nextCursor.hasMore
                            page.warningMessage?.let { _loadMoreNotice.value = it }
                            page.videos.forEach { accumulated.putIfAbsent(it.videoId, it) }
                            _rawTrendingState.value = TrendingUiState.Success(accumulated.values.toList())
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

            // Only paginate cheap chart=mostPopular automatically; save expensive search.list (100 units) for user taps
            if (
                accumulated.values.count(::matchesActiveFilters) < 8 &&
                !feedCursor.trendingExhausted &&
                feedCursor.hasMore &&
                !feedCursor.searchQuotaHit
            ) {
                _isLoadingMore.value = true
                val nextPage = repository.fetchViralFeedPage(
                    regionCode = region,
                    categoryId = category,
                    durationFilter = duration,
                    cursor = feedCursor,
                    forceSearch = false,
                ).getOrNull()
                if (nextPage != null) {
                    feedCursor = nextPage.nextCursor
                    _canLoadMore.value = nextPage.nextCursor.hasMore
                    nextPage.warningMessage?.let { _loadMoreNotice.value = it }
                    nextPage.videos.forEach { video -> accumulated.putIfAbsent(video.videoId, video) }
                    _rawTrendingState.value = TrendingUiState.Success(accumulated.values.toList())
                }
            }
            _isLoadingMore.value = false
        }
    }

    fun loadMoreTrending() {
        if (!repository.isYouTubeApiConfigured) return
        if (_isLoadingMore.value || feedJob?.isActive == true) return
        if (!feedCursor.hasMore) return

        val currentSuccess = _rawTrendingState.value as? TrendingUiState.Success ?: return
        val region = _selectedRegion.value
        val category = _selectedCategoryId.value
        val duration = _selectedDurationFilter.value

        loadMoreJob = viewModelScope.launch {
            _isLoadingMore.value = true
            _loadMoreNotice.value = null
            val accumulated = LinkedHashMap<String, ViralVideo>(currentSuccess.videos.size + 60)
            currentSuccess.videos.forEach { accumulated[it.videoId] = it }

            val initialMatchCount = accumulated.values.count(::matchesActiveFilters)
            var attempts = 0
            val maxAttempts = 3

            while (
                attempts < maxAttempts &&
                feedCursor.hasMore &&
                !feedCursor.searchQuotaHit &&
                (accumulated.values.count(::matchesActiveFilters) - initialMatchCount) < 5
            ) {
                attempts++
                val pageResult = repository.fetchViralFeedPage(
                    regionCode = region,
                    categoryId = category,
                    durationFilter = duration,
                    cursor = feedCursor,
                    forceSearch = feedCursor.trendingExhausted,
                )
                val page = pageResult.getOrElse { err ->
                    _loadMoreNotice.value = err.localizedMessage ?: "Falha temporária ao carregar mais vídeos."
                    break
                }
                feedCursor = page.nextCursor
                _canLoadMore.value = page.nextCursor.hasMore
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
            }
            _isLoadingMore.value = false
        }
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
}
