package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.example.ui.theme.SignalMint
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.configureAppCheck
import com.example.ui.ViralLensViewModel
import com.example.ui.screens.AnalyzeScreen
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.SavedScreen
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.ViralLensTheme
import com.example.ui.theme.WarmWhite

private const val ROUTE_EXPLORE = "explore"
private const val ROUTE_ANALYZE = "analyze"
private const val ROUTE_SAVED = "saved"
private const val ROUTE_DETAIL = "detail"

private data class BottomNavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val bottomTabs = listOf(
    BottomNavTab(
        route = ROUTE_EXPLORE,
        labelRes = R.string.nav_explore,
        selectedIcon = Icons.Rounded.Explore,
        unselectedIcon = Icons.Outlined.Explore,
        testTag = "nav_explore",
    ),
    BottomNavTab(
        route = ROUTE_ANALYZE,
        labelRes = R.string.nav_analyze,
        selectedIcon = Icons.Rounded.Psychology,
        unselectedIcon = Icons.Outlined.Psychology,
        testTag = "nav_analyze",
    ),
    BottomNavTab(
        route = ROUTE_SAVED,
        labelRes = R.string.nav_saved,
        selectedIcon = Icons.Rounded.Bookmarks,
        unselectedIcon = Icons.Outlined.Bookmarks,
        testTag = "nav_saved",
    ),
)

class MainActivity : ComponentActivity() {
    private val viewModel: ViralLensViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModel operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        handleShareIntent(intent)

        setContent {
            ViralLensTheme(darkTheme = true) {
                ViralLensApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
            viewModel.handleSharedText(shared)
        }
    }
}

@Composable
private fun ViralLensApp(viewModel: ViralLensViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val trendingState by viewModel.trendingUiState.collectAsStateWithLifecycle()
    val selectedRegion by viewModel.selectedRegion.collectAsStateWithLifecycle()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val selectedChannelFilter by viewModel.selectedChannelFilter.collectAsStateWithLifecycle()
    val selectedDurationFilter by viewModel.selectedDurationFilter.collectAsStateWithLifecycle()
    val selectedMinViewsFilter by viewModel.selectedMinViewsFilter.collectAsStateWithLifecycle()
    val exploreSort by viewModel.exploreSort.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val canLoadMore by viewModel.canLoadMore.collectAsStateWithLifecycle()
    val loadMoreNotice by viewModel.loadMoreNotice.collectAsStateWithLifecycle()
    val nicheRadarState by viewModel.nicheRadarState.collectAsStateWithLifecycle()
    val recreationRankState by viewModel.recreationRankState.collectAsStateWithLifecycle()
    val myChannelInput by viewModel.myChannelInput.collectAsStateWithLifecycle()
    val matchedChannelProfile by viewModel.matchedChannelProfile.collectAsStateWithLifecycle()
    val channelMatchState by viewModel.channelMatchState.collectAsStateWithLifecycle()
    val apiKeyInput by viewModel.apiKeyInput.collectAsStateWithLifecycle()
    val isUsingCustomKey by viewModel.isUsingCustomKey.collectAsStateWithLifecycle()
    val apiKeyUiState by viewModel.apiKeyUiState.collectAsStateWithLifecycle()

    val urlInput by viewModel.urlInput.collectAsStateWithLifecycle()
    val targetNicheInput by viewModel.targetNicheInput.collectAsStateWithLifecycle()
    val previewState by viewModel.previewState.collectAsStateWithLifecycle()

    val savedItems by viewModel.savedAnalyses.collectAsStateWithLifecycle()
    val savedSearches by viewModel.savedSearches.collectAsStateWithLifecycle()
    val savedSearchQuery by viewModel.savedSearchQuery.collectAsStateWithLifecycle()
    val savedSortMode by viewModel.savedSortMode.collectAsStateWithLifecycle()
    val activeAiConfig by viewModel.activeAiConfig.collectAsStateWithLifecycle()
    val configuredAiProviders by viewModel.configuredAiProviders.collectAsStateWithLifecycle()
    val aiActionState by viewModel.aiActionState.collectAsStateWithLifecycle()
    val aiModelsState by viewModel.aiModelsState.collectAsStateWithLifecycle()

    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isChatSending by viewModel.isChatSending.collectAsStateWithLifecycle()
    val anglePivotInput by viewModel.anglePivotInput.collectAsStateWithLifecycle()
    val anglePivotState by viewModel.anglePivotState.collectAsStateWithLifecycle()
    val brazilNicheInput by viewModel.brazilNicheInput.collectAsStateWithLifecycle()
    val brazilAdaptState by viewModel.brazilAdaptState.collectAsStateWithLifecycle()
    val deepIntelState by viewModel.deepIntelState.collectAsStateWithLifecycle()
    val ctrTitleInput by viewModel.ctrTitleInput.collectAsStateWithLifecycle()
    val ctrEvalState by viewModel.ctrEvalState.collectAsStateWithLifecycle()
    val characterRefBitmap by viewModel.characterRefBitmap.collectAsStateWithLifecycle()
    val characterDescription by viewModel.characterDescription.collectAsStateWithLifecycle()
    val coverHeadlineInput by viewModel.coverHeadlineInput.collectAsStateWithLifecycle()
    val generatedCoverBitmap by viewModel.generatedCoverBitmap.collectAsStateWithLifecycle()
    val coverStudioState by viewModel.coverStudioState.collectAsStateWithLifecycle()
    val productionProjectState by viewModel.productionProjectState.collectAsStateWithLifecycle()
    val prePublishAuditState by viewModel.prePublishAuditState.collectAsStateWithLifecycle()
    val uploadedVideoMetadata by viewModel.uploadedVideoMetadata.collectAsStateWithLifecycle()
    val vlcCapturedFrames by viewModel.vlcCapturedFrames.collectAsStateWithLifecycle()
    val uploadedVideoAuditState by viewModel.uploadedVideoAuditState.collectAsStateWithLifecycle()
    val uploadedThumbnailMetadata by viewModel.uploadedThumbnailMetadata.collectAsStateWithLifecycle()
    val thumbnailAuditState by viewModel.thumbnailAuditState.collectAsStateWithLifecycle()
    val channelBrandKit by viewModel.channelBrandKit.collectAsStateWithLifecycle()
    val studioScreenshots by viewModel.studioScreenshots.collectAsStateWithLifecycle()
    val studioAuditState by viewModel.studioAuditState.collectAsStateWithLifecycle()
    val abSlotA by viewModel.abSlotA.collectAsStateWithLifecycle()
    val abSlotB by viewModel.abSlotB.collectAsStateWithLifecycle()
    val abTestState by viewModel.abTestState.collectAsStateWithLifecycle()
    val publishKitState by viewModel.publishKitState.collectAsStateWithLifecycle()
    val channelDiagnosticInput by viewModel.channelDiagnosticInput.collectAsStateWithLifecycle()
    val channelDiagnosticState by viewModel.channelDiagnosticState.collectAsStateWithLifecycle()
    val shortsClipUrlInput by viewModel.shortsClipUrlInput.collectAsStateWithLifecycle()
    val shortsClipState by viewModel.shortsClipState.collectAsStateWithLifecycle()

    val pendingDetail by viewModel.pendingNavigateToDetail.collectAsStateWithLifecycle()
    val pendingSharedUrl by viewModel.pendingSharedUrl.collectAsStateWithLifecycle()
    val pendingExplore by viewModel.pendingNavigateToExplore.collectAsStateWithLifecycle()

    LaunchedEffect(pendingExplore) {
        if (pendingExplore) {
            viewModel.consumePendingNavigateToExplore()
            navController.navigate(ROUTE_EXPLORE) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LaunchedEffect(pendingDetail) {
        if (pendingDetail) {
            viewModel.consumePendingNavigateToDetail()
            navController.navigate(ROUTE_DETAIL) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(pendingSharedUrl) {
        if (!pendingSharedUrl.isNullOrBlank()) {
            viewModel.consumePendingSharedUrl()
            navController.navigate(ROUTE_ANALYZE) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val showBottomBar = currentRoute != ROUTE_DETAIL

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                if (tab.route == ROUTE_ANALYZE && !selected) {
                                    BadgedBox(
                                        badge = {
                                            Badge(containerColor = SignalMint)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = WarmWhite,
                                selectedTextColor = WarmWhite,
                                indicatorColor = SignalCoral,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier.testTag(tab.testTag),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ROUTE_EXPLORE,
        ) {
            composable(ROUTE_EXPLORE) {
                ExploreScreen(
                    trendingState = trendingState,
                    selectedRegion = selectedRegion,
                    selectedCategoryId = selectedCategoryId,
                    selectedChannelFilter = selectedChannelFilter,
                    selectedDurationFilter = selectedDurationFilter,
                    selectedMinViewsFilter = selectedMinViewsFilter,
                    selectedSort = exploreSort,
                    isLoadingMore = isLoadingMore,
                    canLoadMore = canLoadMore,
                    loadMoreNotice = loadMoreNotice,
                    nicheRadarState = nicheRadarState,
                    recreationRankState = recreationRankState,
                    myChannelInput = myChannelInput,
                    matchedChannelProfile = matchedChannelProfile,
                    channelMatchState = channelMatchState,
                    onMyChannelInputChange = viewModel::updateMyChannelInput,
                    onLinkMyChannel = { viewModel.linkMyChannel() },
                    onClearMatchedChannel = viewModel::clearMatchedChannel,
                    apiKeyInput = apiKeyInput,
                    isUsingCustomKey = isUsingCustomKey,
                    isDefaultKeyConfigured = viewModel.isDefaultYouTubeKeyConfigured,
                    apiKeyUiState = apiKeyUiState,
                    onApiKeyInputChange = viewModel::updateApiKeyInput,
                    onTestAndSaveApiKey = viewModel::testAndSaveYouTubeApiKey,
                    onRestoreDefaultApiKey = viewModel::restoreDefaultYouTubeApiKey,
                    onResetApiKeyFeedback = viewModel::resetApiKeyFeedback,
                    activeAiConfig = activeAiConfig,
                    configuredAiProviders = configuredAiProviders,
                    aiActionState = aiActionState,
                    aiModelsState = aiModelsState,
                    loadAiProviderConfig = viewModel::loadAiProviderConfig,
                    onSaveAndActivateAiProvider = viewModel::saveAndActivateAiProvider,
                    onTestAiProvider = viewModel::testAiProvider,
                    onFetchAiModels = viewModel::fetchAiModels,
                    onResetAiProviderFeedback = viewModel::resetAiProviderFeedback,
                    onResetAiModelsState = viewModel::resetAiModelsState,
                    onSaveCurrentSearch = viewModel::saveCurrentExploreSearch,
                    onSelectRegion = viewModel::selectRegion,
                    onSelectCategory = viewModel::selectCategory,
                    onSelectChannelFilter = viewModel::selectChannelFilter,
                    onSelectDurationFilter = viewModel::selectDurationFilter,
                    onSelectMinViewsFilter = viewModel::selectMinViewsFilter,
                    onSelectSort = viewModel::selectExploreSort,
                    onRefresh = viewModel::refreshTrending,
                    onLoadMore = viewModel::loadMoreTrending,
                    onOpenAnalyzeTab = {
                        navController.navigate(ROUTE_ANALYZE) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onAnalyzeVideo = { video -> viewModel.analyzeVideo(video) },
                    onAnalyzeWithAngle = { video, angleSeed ->
                        viewModel.analyzeVideoWithAngleSeed(video, angleSeed)
                    },
                    onRankForRecreation = viewModel::rankCurrentVideosForRecreation,
                    onDiagnoseNiche = viewModel::diagnoseNiche,
                    onDismissRadar = viewModel::resetNicheRadar,
                    contentPadding = innerPadding,
                )
            }

            composable(ROUTE_ANALYZE) {
                AnalyzeScreen(
                    urlInput = urlInput,
                    targetNicheInput = targetNicheInput,
                    previewState = previewState,
                    onUrlChange = viewModel::updateUrlInput,
                    onTargetNicheChange = viewModel::updateTargetNicheInput,
                    onClear = viewModel::clearAnalyzer,
                    onFetchPreview = { viewModel.fetchPreviewForInput() },
                    onStartAnalysis = { video -> viewModel.analyzeVideo(video) },
                    uploadedVideoMetadata = uploadedVideoMetadata,
                    uploadedVideoAuditState = uploadedVideoAuditState,
                    vlcFrameCount = vlcCapturedFrames.size,
                    onSaveVlcFrames = viewModel::saveVlcCapturedFrames,
                    onPickUploadedVideoUri = viewModel::pickUploadedVideoUri,
                    onClearUploadedVideo = viewModel::clearUploadedVideo,
                    onAnalyzeUploadedVideo = { title, niche, transcript, channelsRaw ->
                        viewModel.analyzeUploadedVideo(
                            plannedTitle = title,
                            targetNiche = niche,
                            compareWithActiveReference = false,
                            spokenTranscript = transcript,
                            usedChannelsRaw = channelsRaw,
                        )
                    },
                    uploadedThumbnailMetadata = uploadedThumbnailMetadata,
                    thumbnailAuditState = thumbnailAuditState,
                    onPickThumbnailAuditUri = viewModel::pickThumbnailAuditUri,
                    onClearThumbnailAudit = viewModel::clearThumbnailAudit,
                    onAnalyzeThumbnailAudit = { title, niche ->
                        viewModel.analyzeUploadedThumbnail(
                            videoTitle = title,
                            targetNiche = niche,
                            compareWithActiveReference = false,
                        )
                    },
                    channelBrandKit = channelBrandKit,
                    onSaveChannelBrandKit = viewModel::saveChannelBrandKit,
                    abSlotA = abSlotA,
                    abSlotB = abSlotB,
                    abTestState = abTestState,
                    onPickAbThumbnail = viewModel::pickAbThumbnail,
                    onClearAbTest = viewModel::clearAbTest,
                    onRunThumbnailAbTest = viewModel::runThumbnailAbTest,
                    studioScreenshots = studioScreenshots,
                    studioAuditState = studioAuditState,
                    onPickStudioScreenshots = viewModel::pickStudioScreenshots,
                    onClearStudioScreenshots = viewModel::clearStudioScreenshots,
                    onAnalyzeStudioScreenshots = viewModel::analyzeStudioScreenshots,
                    channelDiagnosticInput = channelDiagnosticInput,
                    channelDiagnosticState = channelDiagnosticState,
                    onChannelDiagnosticInputChange = viewModel::updateChannelDiagnosticInput,
                    onRunChannelDiagnostic = viewModel::runChannelDiagnostic,
                    shortsClipUrlInput = shortsClipUrlInput,
                    shortsClipState = shortsClipState,
                    onShortsClipUrlChange = viewModel::updateShortsClipUrlInput,
                    onGenerateShortsClips = viewModel::generateShortsClips,
                    contentPadding = innerPadding,
                )
            }

            composable(ROUTE_SAVED) {
                SavedScreen(
                    items = savedItems,
                    savedSearches = savedSearches,
                    searchQuery = savedSearchQuery,
                    sortMode = savedSortMode,
                    activeAiConfig = activeAiConfig,
                    configuredAiProviders = configuredAiProviders,
                    aiActionState = aiActionState,
                    aiModelsState = aiModelsState,
                    loadAiProviderConfig = viewModel::loadAiProviderConfig,
                    onSaveAndActivateAiProvider = viewModel::saveAndActivateAiProvider,
                    onTestAiProvider = viewModel::testAiProvider,
                    onFetchAiModels = viewModel::fetchAiModels,
                    onResetAiProviderFeedback = viewModel::resetAiProviderFeedback,
                    onResetAiModelsState = viewModel::resetAiModelsState,
                    onSearchChange = viewModel::updateSavedSearchQuery,
                    onSortChange = viewModel::updateSavedSortMode,
                    onOpenItem = viewModel::openSavedAnalysis,
                    onDeleteItem = viewModel::deleteSaved,
                    onOpenSavedSearch = viewModel::openSavedSearch,
                    onDeleteSavedSearch = viewModel::deleteSavedSearch,
                    onGoExplore = {
                        navController.navigate(ROUTE_EXPLORE) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onGoAnalyze = {
                        navController.navigate(ROUTE_ANALYZE) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    contentPadding = innerPadding,
                )
            }

            composable(ROUTE_DETAIL) {
                DetailScreen(
                    analysisState = analysisState,
                    chatMessages = chatMessages,
                    isChatSending = isChatSending,
                    anglePivotInput = anglePivotInput,
                    anglePivotState = anglePivotState,
                    brazilNicheInput = brazilNicheInput,
                    brazilAdaptState = brazilAdaptState,
                    deepIntelState = deepIntelState,
                    ctrTitleInput = ctrTitleInput,
                    ctrEvalState = ctrEvalState,
                    characterRefBitmap = characterRefBitmap,
                    characterDescription = characterDescription,
                    coverHeadlineInput = coverHeadlineInput,
                    generatedCoverBitmap = generatedCoverBitmap,
                    coverStudioState = coverStudioState,
                    productionProjectState = productionProjectState,
                    prePublishAuditState = prePublishAuditState,
                    uploadedVideoMetadata = uploadedVideoMetadata,
                    uploadedVideoAuditState = uploadedVideoAuditState,
                    vlcFrameCount = vlcCapturedFrames.size,
                    onSaveVlcFrames = viewModel::saveVlcCapturedFrames,
                    uploadedThumbnailMetadata = uploadedThumbnailMetadata,
                    thumbnailAuditState = thumbnailAuditState,
                    channelBrandKit = channelBrandKit,
                    publishKitState = publishKitState,
                    onBack = { navController.popBackStack() },
                    onReanalyze = { video -> viewModel.analyzeVideo(video, forceRefresh = true) },
                    onSendQuestion = viewModel::sendFollowUpQuestion,
                    onAngleInputChange = viewModel::updateAnglePivotInput,
                    onGenerateAnglePlan = viewModel::generateAnglePivotPlan,
                    onBrazilNicheInputChange = viewModel::updateBrazilNicheInput,
                    onAdaptBrazilBlueprint = viewModel::adaptBrazilBlueprintForNiche,
                    onRunDeepIntelligence = viewModel::runDeepIntelligence,
                    onCtrTitleChange = viewModel::updateCtrTitleInput,
                    onEvaluateCtr = viewModel::evaluateCtrTitle,
                    onPickCharacterUri = viewModel::pickCharacterReferenceUri,
                    onClearCharacterPhoto = viewModel::clearCharacterReferencePhoto,
                    onCharacterDescriptionChange = viewModel::updateCharacterDescription,
                    onCoverHeadlineChange = viewModel::updateCoverHeadlineInput,
                    onGenerateCover = viewModel::generateCustomCover,
                    onGenerateProductionProject = viewModel::generateProductionProject,
                    onGeneratePublishKit = viewModel::generatePublishKit,
                    onRunPrePublishAudit = viewModel::runPrePublishAudit,
                    onPickUploadedVideoUri = viewModel::pickUploadedVideoUri,
                    onClearUploadedVideo = viewModel::clearUploadedVideo,
                    onAnalyzeUploadedVideo = { title, niche, transcript, channelsRaw ->
                        viewModel.analyzeUploadedVideo(
                            plannedTitle = title,
                            targetNiche = niche,
                            compareWithActiveReference = true,
                            spokenTranscript = transcript,
                            usedChannelsRaw = channelsRaw,
                        )
                    },
                    onPickThumbnailAuditUri = viewModel::pickThumbnailAuditUri,
                    onClearThumbnailAudit = viewModel::clearThumbnailAudit,
                    onAnalyzeThumbnailAudit = { title, niche ->
                        viewModel.analyzeUploadedThumbnail(
                            videoTitle = title,
                            targetNiche = niche,
                            compareWithActiveReference = true,
                        )
                    },
                )
            }
        }
    }
}
