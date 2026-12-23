package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.AiBadgeTier
import com.example.data.ai.AiModelOption
import com.example.data.ai.AiProviderConfig
import com.example.data.ai.AiProviderId
import com.example.ui.AiModelsUiState
import com.example.ui.AiProviderActionState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiProviderManagerSheet(
    activeConfig: AiProviderConfig,
    configuredProviders: Set<AiProviderId>,
    actionState: AiProviderActionState,
    modelsState: AiModelsUiState,
    loadProviderConfig: (AiProviderId) -> AiProviderConfig,
    onSaveAndActivate: (AiProviderConfig) -> Unit,
    onTestProvider: (AiProviderConfig) -> Unit,
    onFetchModels: (AiProviderConfig) -> Unit,
    onResetFeedback: () -> Unit,
    onResetModelsState: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedId by remember { mutableStateOf(activeConfig.providerId) }
    var draftConfig by remember(selectedId) { mutableStateOf(loadProviderConfig(selectedId)) }
    var showKey by remember { mutableStateOf(false) }
    var showGuide by remember(selectedId) { mutableStateOf(false) }
    var showModelsDialog by remember { mutableStateOf(false) }

    val isTesting = actionState is AiProviderActionState.Testing
    val isLoadingModels = modelsState is AiModelsUiState.Loading

    ModalBottomSheet(
        onDismissRequest = {
            onResetFeedback()
            onResetModelsState()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = Obsidian,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = SignalCyan,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "Inteligência artificial",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = WarmWhite,
                    )
                }
                IconButton(onClick = {
                    onResetFeedback()
                    onResetModelsState()
                    onDismiss()
                }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Fechar",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = "Escolha qual IA o app usa nas análises, roteiros VIDEO.md, Radar e Match do Canal. Tem grátis de verdade: Gemini, Groq e Cerebras têm camada gratuita, o OpenRouter tem modelos :free e Ollama/LM Studio rodam no seu PC.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Active status pill
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SignalMint.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SignalMint.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = SignalMint,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Ativa agora: ${activeConfig.providerId.displayName} • ${activeConfig.model.ifBlank { activeConfig.providerId.defaultModel }}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = SignalMint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 2-column provider grid matching user's screenshot
            val rows = remember { AiProviderId.entries.chunked(2) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowItems.forEach { provider ->
                            ProviderChoiceCard(
                                provider = provider,
                                isSelected = provider == selectedId,
                                isConfigured = provider in configuredProviders,
                                onClick = {
                                    selectedId = provider
                                    onResetFeedback()
                                    onResetModelsState()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // Selected provider configuration section
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = selectedId.displayName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = WarmWhite,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "como pegar",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = SignalMint,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showGuide = !showGuide }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("ai_how_to_get_button"),
                        )
                    }

                    Text(
                        text = selectedId.helperTip,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    AnimatedVisibility(visible = showGuide) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SignalCyan.copy(alpha = 0.08f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, SignalCyan.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Passo a passo (${selectedId.shortName}):",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = SignalCyan,
                                )
                                selectedId.howToGetSteps.forEachIndexed { idx, step ->
                                    Text(
                                        text = "${idx + 1}. $step",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WarmWhite.copy(alpha = 0.9f),
                                    )
                                }
                                if (selectedId.consoleUrl.isNotBlank()) {
                                    TextButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(selectedId.consoleUrl))
                                                )
                                            }
                                        },
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = SignalCyan,
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Abrir página de chaves",
                                            color = SignalCyan,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (selectedId != AiProviderId.GEMINI) {
                        if (selectedId.needsBaseUrl) {
                            OutlinedTextField(
                                value = draftConfig.baseUrl,
                                onValueChange = { draftConfig = draftConfig.copy(baseUrl = it) },
                                label = { Text("URL base da API") },
                                placeholder = { Text(selectedId.defaultBaseUrl.ifBlank { "https://meu-servidor.com/v1" }) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_base_url_input"),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = SignalCyan,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                ),
                            )
                        }

                        if (selectedId.needsKey || selectedId == AiProviderId.OLLAMA || selectedId == AiProviderId.LM_STUDIO) {
                            OutlinedTextField(
                                value = draftConfig.apiKey,
                                onValueChange = { draftConfig = draftConfig.copy(apiKey = it) },
                                label = {
                                    Text(
                                        if (selectedId.needsKey) "Chave do ${selectedId.shortName}"
                                        else "Chave (opcional para servidor local)"
                                    )
                                },
                                placeholder = { Text("Cole sua chave aqui…") },
                                singleLine = true,
                                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showKey = !showKey }) {
                                        Icon(
                                            imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showKey) "Ocultar chave" else "Mostrar chave",
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_api_key_input"),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = SignalCoral,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                ),
                            )
                        }

                        OutlinedTextField(
                            value = draftConfig.model,
                            onValueChange = { draftConfig = draftConfig.copy(model = it) },
                            label = { Text("Modelo") },
                            placeholder = { Text(selectedId.defaultModel.ifBlank { "ex.: meta-llama/llama-3.3-70b-instruct:free" }) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_model_input"),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SignalCyan,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            ),
                        )

                        if (selectedId.suggestedModels.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Modelos prontos (${selectedId.suggestedModels.size}):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    items(selectedId.suggestedModels, key = { it.id }) { opt ->
                                        val isChosen = draftConfig.model == opt.id
                                        FilterChip(
                                            selected = isChosen,
                                            onClick = { draftConfig = draftConfig.copy(model = opt.id) },
                                            label = {
                                                Text(
                                                    text = if (opt.isFree) "${opt.label} • grátis" else opt.label,
                                                    maxLines = 1,
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = if (opt.isFree) SignalMint.copy(alpha = 0.22f) else SignalCyan.copy(alpha = 0.22f),
                                                selectedLabelColor = if (opt.isFree) SignalMint else SignalCyan,
                                            ),
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    showModelsDialog = true
                                    onFetchModels(draftConfig)
                                },
                                enabled = !isLoadingModels && !isTesting,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ai_list_models_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = if (isLoadingModels) "Buscando…" else "Ver todos (${selectedId.suggestedModels.size}+)",
                                    maxLines = 1,
                                )
                            }
                            OutlinedButton(
                                onClick = { onTestProvider(draftConfig) },
                                enabled = !isTesting,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ai_test_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = SignalCyan,
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Testando…", maxLines = 1)
                                } else {
                                    Text("Testar", maxLines = 1)
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Modelos Gemini disponíveis (${selectedId.suggestedModels.size}):",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(selectedId.suggestedModels, key = { it.id }) { opt ->
                                    val isChosen = draftConfig.model == opt.id
                                    FilterChip(
                                        selected = isChosen,
                                        onClick = { draftConfig = draftConfig.copy(model = opt.id) },
                                        label = {
                                            Text(
                                                text = "${opt.label} • grátis",
                                                maxLines = 1,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SignalMint.copy(alpha = 0.22f),
                                            selectedLabelColor = SignalMint,
                                        ),
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    showModelsDialog = true
                                    onFetchModels(draftConfig)
                                },
                                enabled = !isLoadingModels,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("ai_gemini_list_models_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Ver modelos do Gemini (${draftConfig.model})")
                            }
                        }
                    }

                    // Action feedback banner
                    when (actionState) {
                        is AiProviderActionState.Success -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SignalMint.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = actionState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SignalMint,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                        is AiProviderActionState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SignalCoral.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = actionState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SignalCoral,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                        else -> Unit
                    }

                    Button(
                        onClick = { onSaveAndActivate(draftConfig) },
                        enabled = !isTesting && (selectedId == AiProviderId.GEMINI || draftConfig.isReady),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ai_activate_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCoral,
                            contentColor = WarmWhite,
                        ),
                    ) {
                        Text(
                            text = if (selectedId == activeConfig.providerId && selectedId == AiProviderId.GEMINI) {
                                "Gemini já está ativo (grátis)"
                            } else {
                                "Usar ${selectedId.shortName}"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
    }

    if (showModelsDialog) {
        ModelsPickerDialog(
            providerName = selectedId.displayName,
            modelsState = modelsState,
            onSelectModel = { chosen ->
                draftConfig = draftConfig.copy(model = chosen.id)
                showModelsDialog = false
                onResetModelsState()
            },
            onDismiss = {
                showModelsDialog = false
                onResetModelsState()
            },
        )
    }
}

@Composable
private fun ProviderChoiceCard(
    provider: AiProviderId,
    isSelected: Boolean,
    isConfigured: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val badgeColor = when (provider.badgeTier) {
        AiBadgeTier.FREE -> SignalMint
        AiBadgeTier.HYBRID -> SignalAmber
        AiBadgeTier.PAID -> Color(0xFF9AA3B2)
        AiBadgeTier.DEPENDS -> SignalCyan
    }
    val borderColor = if (isSelected) SignalCoral else MaterialTheme.colorScheme.outline
    val bgColor = if (isSelected) SignalCoral.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        modifier = modifier
            .heightIn(min = 68.dp)
            .border(if (isSelected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .testTag("ai_provider_card_${provider.name}"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = provider.displayName,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = WarmWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isConfigured) {
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(SignalMint)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = badgeColor.copy(alpha = 0.12f),
                modifier = Modifier.border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp)),
            ) {
                Text(
                    text = provider.badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ModelsPickerDialog(
    providerName: String,
    modelsState: AiModelsUiState,
    onSelectModel: (AiModelOption) -> Unit,
    onDismiss: () -> Unit,
) {
    var filter by remember { mutableStateOf("") }
    var onlyFree by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Obsidian,
        title = {
            Text(
                text = "Modelos • $providerName",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = WarmWhite,
            )
        },
        text = {
            when (modelsState) {
                AiModelsUiState.Idle, AiModelsUiState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 16.dp),
                    ) {
                        CircularProgressIndicator(color = SignalCyan, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text("Buscando lista real de modelos…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                is AiModelsUiState.Error -> {
                    Text(modelsState.message, color = SignalCoral, style = MaterialTheme.typography.bodySmall)
                }
                is AiModelsUiState.Loaded -> {
                    val freeCount = remember(modelsState.models) {
                        modelsState.models.count { it.isFree }
                    }
                    val filtered = remember(modelsState.models, filter, onlyFree) {
                        val q = filter.trim().lowercase()
                        modelsState.models.filter { option ->
                            val matchesFree = !onlyFree || option.isFree
                            val matchesQuery = q.isBlank() ||
                                option.id.lowercase().contains(q) ||
                                option.label.lowercase().contains(q)
                            matchesFree && matchesQuery
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${filtered.size} de ${modelsState.models.size} modelos" +
                                if (freeCount > 0) " • $freeCount grátis" else "",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (freeCount > 0) SignalMint else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (freeCount > 0) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !onlyFree,
                                    onClick = { onlyFree = false },
                                    label = { Text("Todos (${modelsState.models.size})") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SignalCyan.copy(alpha = 0.2f),
                                        selectedLabelColor = SignalCyan,
                                    ),
                                )
                                FilterChip(
                                    selected = onlyFree,
                                    onClick = { onlyFree = true },
                                    label = { Text("Só grátis ($freeCount)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SignalMint.copy(alpha = 0.2f),
                                        selectedLabelColor = SignalMint,
                                    ),
                                )
                            }
                        }
                        OutlinedTextField(
                            value = filter,
                            onValueChange = { filter = it },
                            placeholder = { Text("Filtrar (ex.: free, llama, gpt, glm)…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 340.dp),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(filtered, key = { it.id }) { option ->
                                Surface(
                                    onClick = { onSelectModel(option) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = option.id,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = WarmWhite,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (option.isFree) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = SignalMint.copy(alpha = 0.14f),
                                            ) {
                                                Text(
                                                    text = "grátis",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    color = SignalMint,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar", color = WarmWhite)
            }
        },
    )
}
