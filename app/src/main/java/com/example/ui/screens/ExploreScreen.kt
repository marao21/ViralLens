package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AiProviderConfig
import com.example.data.ai.AiProviderId
import com.example.data.model.ChannelFilterMode
import com.example.data.model.ChannelMatchProfile
import com.example.data.model.DurationFilterMode
import com.example.data.model.ExploreSortMode
import com.example.data.model.MinViewsFilterMode
import com.example.data.model.NicheCategory
import com.example.data.model.ViralRegion
import com.example.data.model.ViralVideo
import com.example.ui.AiModelsUiState
import com.example.ui.AiProviderActionState
import com.example.ui.ApiKeyUiState
import com.example.ui.ChannelMatchUiState
import com.example.ui.NicheRadarUiState
import com.example.ui.RecreationRankUiState
import com.example.ui.TrendingUiState
import com.example.ui.components.AiProviderManagerSheet
import com.example.ui.components.ApiKeyManagerSheet
import com.example.ui.components.InAppVideoPlayerDialog
import com.example.ui.components.MyChannelMatchCard
import com.example.ui.components.RecreationWinnerCard
import com.example.ui.components.SignalBadge
import com.example.ui.components.ViralVideoCard
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(
    trendingState: TrendingUiState,
    selectedRegion: String,
    selectedCategoryId: String,
    selectedChannelFilter: ChannelFilterMode,
    selectedDurationFilter: DurationFilterMode,
    selectedMinViewsFilter: MinViewsFilterMode,
    selectedSort: ExploreSortMode,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    loadMoreNotice: String?,
    nicheRadarState: NicheRadarUiState,
    recreationRankState: RecreationRankUiState,
    myChannelInput: String,
    matchedChannelProfile: ChannelMatchProfile?,
    channelMatchState: ChannelMatchUiState,
    onMyChannelInputChange: (String) -> Unit,
    onLinkMyChannel: () -> Unit,
    onClearMatchedChannel: () -> Unit,
    apiKeyInput: String,
    isUsingCustomKey: Boolean,
    isDefaultKeyConfigured: Boolean,
    apiKeyUiState: ApiKeyUiState,
    onApiKeyInputChange: (String) -> Unit,
    onTestAndSaveApiKey: () -> Unit,
    onRestoreDefaultApiKey: () -> Unit,
    onResetApiKeyFeedback: () -> Unit,
    activeAiConfig: AiProviderConfig,
    configuredAiProviders: Set<AiProviderId>,
    aiActionState: AiProviderActionState,
    aiModelsState: AiModelsUiState,
    loadAiProviderConfig: (AiProviderId) -> AiProviderConfig,
    onSaveAndActivateAiProvider: (AiProviderConfig) -> Unit,
    onTestAiProvider: (AiProviderConfig) -> Unit,
    onFetchAiModels: (AiProviderConfig) -> Unit,
    onResetAiProviderFeedback: () -> Unit,
    onResetAiModelsState: () -> Unit,
    onSaveCurrentSearch: (String, String) -> Unit,
    onSelectRegion: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectChannelFilter: (ChannelFilterMode) -> Unit,
    onSelectDurationFilter: (DurationFilterMode) -> Unit,
    onSelectMinViewsFilter: (MinViewsFilterMode) -> Unit,
    onSelectSort: (ExploreSortMode) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenAnalyzeTab: () -> Unit,
    onAnalyzeVideo: (ViralVideo) -> Unit,
    onAnalyzeWithAngle: (ViralVideo, String) -> Unit,
    onRankForRecreation: () -> Unit,
    onDiagnoseNiche: (String) -> Unit,
    onDismissRadar: () -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var showRegionMenu by remember { mutableStateOf(false) }
    var showRadarSheet by remember { mutableStateOf(false) }
    var showApiKeySheet by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    var showSaveSearchDialog by remember { mutableStateOf(false) }
    var saveSearchLabel by remember { mutableStateOf("") }
    var saveSearchNote by remember { mutableStateOf("") }
    var playingVideo by remember { mutableStateOf<ViralVideo?>(null) }
    var customRadarNiche by remember { mutableStateOf("") }

    // Manual pagination only: user taps "Carregar mais" (hard cap of 50 videos) to preserve API quota.

    val quickNiches = remember {
        listOf("Games", "Finanças", "Culinária", "Humor", "Tecnologia", "Fitness", "Curiosidades", "Educação")
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Editorial Atmospheric Hero Banner
        item(key = "hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_radar),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Obsidian.copy(alpha = 0.94f),
                                    Obsidian.copy(alpha = 0.72f),
                                    Obsidian.copy(alpha = 0.30f),
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // AI Provider + Region + API Key Controls
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Surface(
                                onClick = { showAiSheet = true },
                                shape = RoundedCornerShape(10.dp),
                                color = Obsidian.copy(alpha = 0.78f),
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (activeAiConfig.providerId != AiProviderId.GEMINI) SignalMint.copy(alpha = 0.7f) else SignalCyan.copy(alpha = 0.55f),
                                        RoundedCornerShape(10.dp),
                                    )
                                    .testTag("hero_ai_provider_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "Escolher provedor de IA",
                                        tint = if (activeAiConfig.providerId != AiProviderId.GEMINI) SignalMint else SignalCyan,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = activeAiConfig.providerId.shortName,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = WarmWhite,
                                        maxLines = 1,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showApiKeySheet = true },
                                modifier = Modifier.testTag("hero_api_key_button"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Obsidian.copy(alpha = 0.78f))
                                        .border(
                                            1.dp,
                                            if (isUsingCustomKey) SignalMint.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(10.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = "Trocar chave da API do YouTube",
                                        tint = if (isUsingCustomKey) SignalMint else SignalAmber,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Box {
                            Surface(
                                onClick = { showRegionMenu = true },
                                shape = RoundedCornerShape(12.dp),
                                color = Obsidian.copy(alpha = 0.78f),
                                modifier = Modifier
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                    .testTag("region_selector_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Public,
                                        contentDescription = stringResource(R.string.explore_region_label),
                                        tint = SignalAmber,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = if (selectedRegion == ViralRegion.GLOBAL_CODE) "Todos" else selectedRegion,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = WarmWhite,
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showRegionMenu,
                                onDismissRequest = { showRegionMenu = false },
                            ) {
                                ViralRegion.ALL.forEach { region ->
                                    DropdownMenuItem(
                                        text = { Text("${region.flag}  ${region.label}") },
                                        onClick = {
                                            showRegionMenu = false
                                            onSelectRegion(region.code)
                                        },
                                    )
                                }
                            }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.explore_hero_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = WarmWhite,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.explore_hero_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onOpenAnalyzeTab,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("hero_analyze_link_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCoral,
                            contentColor = WarmWhite,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.explore_quick_analyze_cta),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }

        // Personalized "My Channel" Matching Card
        item(key = "my_channel_match_card") {
            MyChannelMatchCard(
                inputValue = myChannelInput,
                activeProfile = matchedChannelProfile,
                uiState = channelMatchState,
                onInputChange = onMyChannelInputChange,
                onSubmitChannel = onLinkMyChannel,
                onClearProfile = onClearMatchedChannel,
            )
        }

        // Niche Pattern Radar Card (Live AI formulas for ANY niche)
        item(key = "niche_radar_card") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, SignalAmber.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
                    .clickable { showRadarSheet = true }
                    .testTag("niche_radar_card"),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SignalAmber.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Radar,
                            contentDescription = null,
                            tint = SignalAmber,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.radar_patterns_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.radar_patterns_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = SignalAmber,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Section Header: Em alta agora + Refresh
        item(key = "trending_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (matchedChannelProfile != null) {
                            "Virais para ${matchedChannelProfile.channelTitle}"
                        } else {
                            stringResource(R.string.explore_trending_title)
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val countSuffix = if (trendingState is TrendingUiState.Success) {
                        " • ${trendingState.videos.size} virais"
                    } else ""
                    val nichePrefix = matchedChannelProfile?.detectedNiche
                        ?: NicheCategory.labelForId(selectedCategoryId)
                    Text(
                        text = "$nichePrefix • ${ViralRegion.labelForCode(selectedRegion)} • ${selectedDurationFilter.label} • ${selectedMinViewsFilter.label}$countSuffix",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (trendingState !is TrendingUiState.MissingApiKey) {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("refresh_trending_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.explore_refresh),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Niche Categories horizontal chips
        item(key = "category_chips") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(NicheCategory.ALL, key = { it.id }) { category ->
                    val selected = category.id == selectedCategoryId
                    val isTopNiche = category.isCustomViralNiche
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(category.id) },
                        label = {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (isTopNiche) SignalAmber else SignalCoral,
                            selectedLabelColor = if (isTopNiche) Obsidian else WarmWhite,
                            containerColor = if (isTopNiche) {
                                SignalAmber.copy(alpha = 0.08f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            labelColor = if (isTopNiche) WarmWhite else MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = if (isTopNiche) {
                                SignalAmber.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                            selectedBorderColor = if (isTopNiche) SignalAmber else SignalCoral,
                        ),
                        modifier = Modifier.testTag("category_chip_${category.id}"),
                    )
                }
            }
        }

        // Duration Filter Chips (default: 3–20 min)
        item(key = "duration_chips") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(DurationFilterMode.entries) { mode ->
                    val selected = mode == selectedDurationFilter
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectDurationFilter(mode) },
                        label = {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SignalAmber.copy(alpha = 0.2f),
                            selectedLabelColor = SignalAmber,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline,
                            selectedBorderColor = SignalAmber,
                        ),
                        modifier = Modifier.testTag("duration_chip_${mode.name}"),
                    )
                }
            }
        }

        // Channel Size Filter Chips (Small vs Medium vs Large)
        item(key = "channel_chips") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(ChannelFilterMode.entries) { mode ->
                    val selected = mode == selectedChannelFilter
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectChannelFilter(mode) },
                        label = {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SignalMint.copy(alpha = 0.2f),
                            selectedLabelColor = SignalMint,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline,
                            selectedBorderColor = SignalMint,
                        ),
                        modifier = Modifier.testTag("channel_chip_${mode.name}"),
                    )
                }
            }
        }

        // Minimum Views Filter Chips (default: 1M+ views)
        item(key = "min_views_chips") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(MinViewsFilterMode.entries) { mode ->
                    val selected = mode == selectedMinViewsFilter
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectMinViewsFilter(mode) },
                        label = {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SignalCoral.copy(alpha = 0.22f),
                            selectedLabelColor = SignalCoral,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline,
                            selectedBorderColor = SignalCoral,
                        ),
                        modifier = Modifier.testTag("min_views_chip_${mode.name}"),
                    )
                }
            }
        }

        // Sort mode chips (when feed is available)
        if (trendingState is TrendingUiState.Success) {
            item(key = "sort_chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(ExploreSortMode.entries) { mode ->
                        val selected = mode == selectedSort
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSort(mode) },
                            label = {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalCyan.copy(alpha = 0.2f),
                                selectedLabelColor = SignalCyan,
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MaterialTheme.colorScheme.outline,
                                selectedBorderColor = SignalCyan,
                            ),
                            modifier = Modifier.testTag("sort_chip_${mode.name}"),
                        )
                    }
                }
            }
        }

        // Save entire search snapshot button (reopen later in "Salvos" without spending YouTube quota)
        if (trendingState is TrendingUiState.Success && trendingState.videos.isNotEmpty()) {
            item(key = "save_search_bar") {
                val defaultLabel = buildList {
                    add(ViralRegion.labelForCode(selectedRegion))
                    if (selectedCategoryId != "0") add(NicheCategory.labelForId(selectedCategoryId))
                    if (selectedChannelFilter != ChannelFilterMode.ALL) add(selectedChannelFilter.label)
                    if (selectedDurationFilter != DurationFilterMode.ALL) add(selectedDurationFilter.label)
                    if (selectedMinViewsFilter != MinViewsFilterMode.ALL) add(selectedMinViewsFilter.label)
                }.joinToString(" • ")

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${trendingState.videos.size} vídeos encontrados",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            saveSearchLabel = defaultLabel
                            saveSearchNote = ""
                            showSaveSearchDialog = true
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("save_current_search_button"),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            tint = SignalAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Salvar pesquisa",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = WarmWhite,
                        )
                    }
                }
            }

            item(key = "recreation_winner") {
                val currentPoolLabel = "${NicheCategory.labelForId(selectedCategoryId)} • " +
                    "${ViralRegion.labelForCode(selectedRegion)} • " +
                    "${selectedDurationFilter.label} • ${selectedMinViewsFilter.label}"
                RecreationWinnerCard(
                    videos = trendingState.videos,
                    rankState = recreationRankState,
                    currentPoolLabel = currentPoolLabel,
                    onCalculateClick = onRankForRecreation,
                    onWatchVideo = { playingVideo = it },
                    onAnalyzeWithAngle = onAnalyzeWithAngle,
                )
            }
        }

        // Trending Feed States
        when (trendingState) {
            TrendingUiState.Idle, TrendingUiState.Loading -> {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = SignalCoral)
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.explore_loading),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            TrendingUiState.MissingApiKey -> {
                item(key = "missing_key") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SignalCyan.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        tint = SignalCyan,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.explore_missing_key_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.explore_missing_key_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = { showApiKeySheet = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("missing_key_open_guide"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SignalAmber,
                                    contentColor = Obsidian,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Trocar chave API + Passo a passo",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onOpenAnalyzeTab,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("missing_key_open_analyzer"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = stringResource(R.string.explore_open_analyzer))
                            }
                        }
                    }
                }
            }

            is TrendingUiState.Error -> {
                item(key = "error") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, SignalCoral.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                text = stringResource(R.string.explore_error_prefix),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = SignalCoral,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = trendingState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Button(
                                    onClick = onRefresh,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("retry_trending_button"),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text(stringResource(R.string.explore_retry))
                                }
                                OutlinedButton(
                                    onClick = { showApiKeySheet = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("error_change_api_key_button"),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = SignalAmber,
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Trocar chave")
                                }
                            }
                        }
                    }
                }
            }

            is TrendingUiState.Success -> {
                if (trendingState.videos.isEmpty()) {
                    item(key = "empty") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp)),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = if (isLoadingMore) {
                                        "Buscando virais que batem com este filtro…"
                                    } else {
                                        "Nenhum vídeo encontrado com esses filtros agora."
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (isLoadingMore) {
                                        "Varrendo outliers reais dos últimos 90 dias no YouTube (${ViralRegion.labelForCode(selectedRegion)})…"
                                    } else if (!loadMoreNotice.isNullOrBlank()) {
                                        loadMoreNotice
                                    } else {
                                        "Toque em \"Buscar mais virais (API)\" para procurar novos outliers ou relaxe um dos filtros abaixo."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (!isLoadingMore && !loadMoreNotice.isNullOrBlank()) {
                                        SignalAmber
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                if (isLoadingMore) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            color = SignalCoral,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = "Consultando YouTube Data API (cache de 6h)…",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SignalAmber,
                                        )
                                    }
                                } else {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (canLoadMore) {
                                            Button(
                                                onClick = onLoadMore,
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("empty_load_more_button"),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = SignalCoral,
                                                    contentColor = WarmWhite,
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Text("Buscar mais virais (API)")
                                            }
                                        }
                                        if (selectedRegion != ViralRegion.GLOBAL_CODE) {
                                            OutlinedButton(
                                                onClick = { onSelectRegion(ViralRegion.GLOBAL_CODE) },
                                                modifier = Modifier.height(48.dp),
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Text("Todos países")
                                            }
                                        }
                                        if (selectedChannelFilter != ChannelFilterMode.ALL) {
                                            OutlinedButton(
                                                onClick = { onSelectChannelFilter(ChannelFilterMode.ALL) },
                                                modifier = Modifier.height(48.dp),
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Text("Todos canais")
                                            }
                                        }
                                        if (selectedMinViewsFilter != MinViewsFilterMode.ALL) {
                                            OutlinedButton(
                                                onClick = { onSelectMinViewsFilter(MinViewsFilterMode.ALL) },
                                                modifier = Modifier.height(48.dp),
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Text("Qualquer views")
                                            }
                                        }
                                        if (selectedDurationFilter != DurationFilterMode.ALL) {
                                            OutlinedButton(
                                                onClick = { onSelectDurationFilter(DurationFilterMode.ALL) },
                                                modifier = Modifier.height(48.dp),
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Text("Qualquer duração")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (isLoadingMore) {
                        item(key = "filter_searching_banner") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = SignalCoral,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Buscando mais outliers para completar este filtro…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SignalAmber,
                                )
                            }
                        }
                    }
                    itemsIndexed(
                        items = trendingState.videos,
                        key = { _, v -> v.videoId },
                    ) { index, video ->
                        ViralVideoCard(
                            video = video,
                            rank = index + 1,
                            onAnalyzeClick = { onAnalyzeVideo(video) },
                            onWatchClick = { playingVideo = video },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }

                    // Infinite feed footer: live loading indicator, manual button, or quota notice
                    item(key = "infinite_footer") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (!loadMoreNotice.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = SignalAmber.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, SignalAmber.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                                ) {
                                    Text(
                                        text = loadMoreNotice,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SignalAmber,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                            }
                            if (isLoadingMore) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = SignalCoral,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = "Buscando mais virais em ${ViralRegion.labelForCode(selectedRegion)}…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else if (canLoadMore && trendingState.videos.size < 50) {
                                OutlinedButton(
                                    onClick = onLoadMore,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("load_more_virals_button"),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Carregar mais (${trendingState.videos.size}/50)",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            } else if (trendingState.videos.size >= 50) {
                                Text(
                                    text = "Limite de 50 vídeos atingido (economia de cota).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Text(
                                    text = "Fim dos lotes disponíveis para este filtro.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    playingVideo?.let { videoToWatch ->
        InAppVideoPlayerDialog(
            video = videoToWatch,
            onDismiss = { playingVideo = null },
            onAnalyzeClick = { onAnalyzeVideo(videoToWatch) },
        )
    }

    if (showRadarSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                showRadarSheet = false
                onDismissRadar()
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.radar_patterns_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(onClick = {
                        showRadarSheet = false
                        onDismissRadar()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fechar",
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickNiches) { niche ->
                        FilterChip(
                            selected = customRadarNiche.equals(niche, ignoreCase = true),
                            onClick = {
                                customRadarNiche = niche
                                onDiagnoseNiche(niche)
                            },
                            label = { Text(niche) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = customRadarNiche,
                        onValueChange = { customRadarNiche = it },
                        placeholder = { Text("Ou digite qualquer nicho…") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("radar_niche_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SignalAmber,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        ),
                    )
                    Button(
                        onClick = { onDiagnoseNiche(customRadarNiche) },
                        enabled = customRadarNiche.isNotBlank() && nicheRadarState !is NicheRadarUiState.Loading,
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("radar_diagnose_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalAmber,
                            contentColor = Obsidian,
                        ),
                    ) {
                        Text(stringResource(R.string.radar_patterns_cta))
                    }
                }

                AnimatedVisibility(visible = nicheRadarState is NicheRadarUiState.Loading) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            color = SignalAmber,
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Mapeando fórmulas vencedoras…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                if (nicheRadarState is NicheRadarUiState.Error) {
                    Text(
                        text = nicheRadarState.message,
                        color = SignalCoral,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                if (nicheRadarState is NicheRadarUiState.Success) {
                    val radar = nicheRadarState.result
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Text(
                                text = radar.headline,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = SignalAmber,
                            )
                        }
                        items(radar.formulas) { formula ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = formula.formulaName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        SignalBadge(text = formula.emotionalHook, color = SignalCoral)
                                    }
                                    Text(
                                        text = formula.whyItWorks,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color.Black.copy(alpha = 0.25f))
                                            .padding(10.dp),
                                    ) {
                                        Text(
                                            text = "Modelo: ${formula.titleTemplate}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SignalCyan,
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = SignalAmber.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Regra de ouro: ${radar.goldenRule}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = SignalAmber,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showApiKeySheet) {
        ApiKeyManagerSheet(
            apiKeyInput = apiKeyInput,
            isUsingCustomKey = isUsingCustomKey,
            isDefaultKeyConfigured = isDefaultKeyConfigured,
            uiState = apiKeyUiState,
            onInputChange = onApiKeyInputChange,
            onTestAndSave = onTestAndSaveApiKey,
            onRestoreDefault = onRestoreDefaultApiKey,
            onDismiss = {
                showApiKeySheet = false
                onResetApiKeyFeedback()
            },
        )
    }

    if (showAiSheet) {
        AiProviderManagerSheet(
            activeConfig = activeAiConfig,
            configuredProviders = configuredAiProviders,
            actionState = aiActionState,
            modelsState = aiModelsState,
            loadProviderConfig = loadAiProviderConfig,
            onSaveAndActivate = onSaveAndActivateAiProvider,
            onTestProvider = onTestAiProvider,
            onFetchModels = onFetchAiModels,
            onResetFeedback = onResetAiProviderFeedback,
            onResetModelsState = onResetAiModelsState,
            onDismiss = { showAiSheet = false },
        )
    }

    if (showSaveSearchDialog) {
        AlertDialog(
            onDismissRequest = { showSaveSearchDialog = false },
            containerColor = Obsidian,
            title = {
                Text(
                    text = "Salvar pesquisa completa",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = WarmWhite,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Todos os vídeos e filtros atuais ficam guardados na aba Salvos → Pesquisas para você reabrir sem gastar cota da API.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = saveSearchLabel,
                        onValueChange = { saveSearchLabel = it },
                        label = { Text("Nome da pesquisa") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_search_name_input"),
                    )
                    OutlinedTextField(
                        value = saveSearchNote,
                        onValueChange = { saveSearchNote = it },
                        label = { Text("Anotação (opcional)") },
                        placeholder = { Text("Ex.: Ideias para canal de humor") },
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCurrentSearch(saveSearchLabel, saveSearchNote)
                        showSaveSearchDialog = false
                        Toast.makeText(
                            context,
                            "Pesquisa salva em Salvos → Pesquisas!",
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalAmber,
                        contentColor = Obsidian,
                    ),
                    modifier = Modifier.testTag("confirm_save_search_button"),
                ) {
                    Text("Salvar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveSearchDialog = false }) {
                    Text("Cancelar", color = WarmWhite)
                }
            },
        )
    }
}
