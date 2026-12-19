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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChannelFilterMode
import com.example.data.model.DurationFilterMode
import com.example.data.model.ExploreSortMode
import com.example.data.model.MinViewsFilterMode
import com.example.data.model.NicheCategory
import com.example.data.model.ViralRegion
import com.example.data.model.ViralVideo
import com.example.ui.NicheRadarUiState
import com.example.ui.RecreationRankUiState
import com.example.ui.TrendingUiState
import com.example.ui.components.InAppVideoPlayerDialog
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
    val listState = rememberLazyListState()
    var showRegionMenu by remember { mutableStateOf(false) }
    var showRadarSheet by remember { mutableStateOf(false) }
    var playingVideo by remember { mutableStateOf<ViralVideo?>(null) }
    var customRadarNiche by remember { mutableStateOf("") }

    // Infinite scroll: automatically pull the next viral batch when the user scrolls near the bottom
    LaunchedEffect(listState, trendingState, canLoadMore, isLoadingMore) {
        snapshotFlow {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            Triple(lastVisible, total, listState.firstVisibleItemIndex)
        }.collect { (lastVisible, total, firstVisible) ->
            if (
                trendingState is TrendingUiState.Success &&
                trendingState.videos.isNotEmpty() &&
                canLoadMore &&
                !isLoadingMore &&
                total > 0 &&
                firstVisible > 0 &&
                lastVisible >= total - 4
            ) {
                onLoadMore()
            }
        }
    }

    val quickNiches = remember {
        listOf("Games", "Finanças", "Culinária", "Humor", "Tecnologia", "Fitness", "Curiosidades", "Música")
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(SignalCoral.copy(alpha = 0.18f))
                                .border(1.dp, SignalCoral.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = SignalCoral,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(R.string.explore_eyebrow),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = WarmWhite,
                            )
                        }

                        // Region Selector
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
                Column {
                    Text(
                        text = stringResource(R.string.explore_trending_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val countSuffix = if (trendingState is TrendingUiState.Success) {
                        " • ${trendingState.videos.size} virais"
                    } else ""
                    Text(
                        text = "${NicheCategory.labelForId(selectedCategoryId)} • ${ViralRegion.labelForCode(selectedRegion)} • ${selectedDurationFilter.label} • ${selectedMinViewsFilter.label}$countSuffix",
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
                            selectedContainerColor = SignalCoral,
                            selectedLabelColor = WarmWhite,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline,
                            selectedBorderColor = SignalCoral,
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

        // Winner / Recreation Ranker Card (visible whenever videos are loaded)
        if (trendingState is TrendingUiState.Success && trendingState.videos.isNotEmpty()) {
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
                            Button(
                                onClick = onRefresh,
                                modifier = Modifier.height(48.dp).testTag("retry_trending_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(stringResource(R.string.explore_retry))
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
                                    text = "Nenhum vídeo encontrado com esses filtros agora.",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (isLoadingMore) {
                                        "Buscando mais vídeos virais em ${ViralRegion.labelForCode(selectedRegion)}…"
                                    } else {
                                        "Você pode buscar mais lotes antigos, selecionar \"Todos os países\" ou ampliar a duração."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                            text = "Varrendo catálogo viral do YouTube…",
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
                                                Text("Buscar mais")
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
                                    }
                                }
                            }
                        }
                    }
                } else {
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
                            } else if (canLoadMore) {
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
                                        text = "Carregar mais virais (${trendingState.videos.size} carregados)",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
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
}
