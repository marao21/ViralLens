package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AiModelOption
import com.example.data.ai.AiProviderConfig
import com.example.data.ai.AiProviderId
import com.example.data.model.SavedAnalysisItem
import com.example.data.model.SavedSearchItem
import com.example.data.model.SavedSortMode
import com.example.ui.AiModelsUiState
import com.example.ui.AiProviderActionState
import com.example.ui.components.AiProviderManagerSheet
import com.example.ui.components.SavedAnalysisCard
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SavedScreen(
    items: List<SavedAnalysisItem>,
    savedSearches: List<SavedSearchItem>,
    searchQuery: String,
    sortMode: SavedSortMode,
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
    onSearchChange: (String) -> Unit,
    onSortChange: (SavedSortMode) -> Unit,
    onOpenItem: (SavedAnalysisItem) -> Unit,
    onDeleteItem: (String) -> Unit,
    onOpenSavedSearch: (SavedSearchItem) -> Unit,
    onDeleteSavedSearch: (String) -> Unit,
    onGoExplore: () -> Unit,
    onGoAnalyze: () -> Unit,
    contentPadding: PaddingValues,
) {
    // 0 = Pesquisas salvas, 1 = Análises salvas
    var selectedTab by remember(savedSearches.size, items.size) {
        mutableIntStateOf(if (savedSearches.isNotEmpty() || items.isEmpty()) 0 else 1)
    }
    var showAiSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = contentPadding.calculateTopPadding() + 14.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.saved_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    onClick = { showAiSheet = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .border(1.dp, SignalCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .testTag("saved_open_ai_providers_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Configurar provedor de IA",
                            tint = SignalCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "IA: ${activeAiConfig.providerId.shortName}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = WarmWhite,
                        )
                    }
                }
            }

            // Tab chips: Pesquisas vs Análises
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("Pesquisas (${savedSearches.size})") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SignalAmber.copy(alpha = 0.22f),
                        selectedLabelColor = SignalAmber,
                        selectedLeadingIconColor = SignalAmber,
                    ),
                    modifier = Modifier.testTag("saved_tab_searches"),
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("Análises (${items.size})") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SignalCoral.copy(alpha = 0.22f),
                        selectedLabelColor = SignalCoral,
                        selectedLeadingIconColor = SignalCoral,
                    ),
                    modifier = Modifier.testTag("saved_tab_analyses"),
                )
            }

            if (selectedTab == 1 && (items.isNotEmpty() || searchQuery.isNotBlank())) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(stringResource(R.string.saved_search_placeholder)) },
                    leadingIcon = { Icon(imageVector = Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(imageVector = Icons.Rounded.Clear, contentDescription = "Limpar busca")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SignalCoral,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("saved_search_input"),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SavedSortMode.entries.forEach { mode ->
                        val selected = mode == sortMode
                        FilterChip(
                            selected = selected,
                            onClick = { onSortChange(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalCoral,
                                selectedLabelColor = WarmWhite,
                            ),
                            modifier = Modifier.testTag("saved_sort_${mode.name}"),
                        )
                    }
                }
            }
        }

        if (selectedTab == 0) {
            if (savedSearches.isEmpty()) {
                EmptyVaultView(
                    title = "Nenhuma pesquisa salva ainda",
                    body = "No Explorar, faça sua busca com os filtros desejados e toque em \"Salvar pesquisa\" para guardar todos os vídeos e reabrir depois sem gastar cota da API.",
                    primaryCta = "Ir para Explorar",
                    onPrimary = onGoExplore,
                    secondaryCta = "Analisar link",
                    onSecondary = onGoAnalyze,
                    bottomPadding = contentPadding.calculateBottomPadding(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 12.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = contentPadding.calculateBottomPadding() + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(savedSearches, key = { it.id }) { search ->
                        SavedSearchCard(
                            item = search,
                            onOpen = { onOpenSavedSearch(search) },
                            onDelete = { onDeleteSavedSearch(search.id) },
                        )
                    }
                }
            }
        } else {
            if (items.isEmpty() && searchQuery.isBlank()) {
                EmptyVaultView(
                    title = stringResource(R.string.saved_empty_title),
                    body = stringResource(R.string.saved_empty_body),
                    primaryCta = stringResource(R.string.saved_empty_cta),
                    onPrimary = onGoAnalyze,
                    secondaryCta = "Ir para Explorar",
                    onSecondary = onGoExplore,
                    bottomPadding = contentPadding.calculateBottomPadding(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 12.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = contentPadding.calculateBottomPadding() + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(items, key = { it.video.videoId }) { item ->
                        SavedAnalysisCard(
                            item = item,
                            onClick = { onOpenItem(item) },
                            onDelete = { onDeleteItem(item.video.videoId) },
                        )
                    }
                }
            }
        }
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
}

@Composable
private fun SavedSearchCard(
    item: SavedSearchItem,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateLabel = remember(item.savedAtMillis) {
        SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR")).format(Date(item.savedAtMillis))
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SignalAmber.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .testTag("saved_search_card_${item.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = WarmWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.videos.size} vídeos salvos • $dateLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalMint,
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_saved_search_${item.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Excluir pesquisa salva",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = item.filterSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (item.note.isNotBlank()) {
                Text(
                    text = item.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = SignalAmber,
                )
            }

            if (item.videos.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    item.videos.take(2).forEach { video ->
                        Text(
                            text = "• ${video.title}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmWhite.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Button(
                onClick = onOpen,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_saved_search_${item.id}"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalAmber,
                    contentColor = Obsidian,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Abrir pesquisa (sem gastar API)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@Composable
private fun EmptyVaultView(
    title: String,
    body: String,
    primaryCta: String,
    onPrimary: () -> Unit,
    secondaryCta: String,
    onSecondary: () -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp)
            .padding(bottom = bottomPadding + 36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_vault),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .widthIn(max = 220.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp)),
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("saved_empty_primary_cta"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SignalCoral,
                contentColor = WarmWhite,
            ),
        ) {
            Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(text = primaryCta, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("saved_empty_secondary_cta"),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(text = secondaryCta, style = MaterialTheme.typography.labelLarge)
        }
    }
}
