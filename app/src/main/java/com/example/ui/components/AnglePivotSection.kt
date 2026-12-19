package com.example.ui.components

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AnglePivotMasterplan
import com.example.ui.AnglePivotUiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@Composable
fun AnglePivotSection(
    plan: AnglePivotMasterplan,
    uiState: AnglePivotUiState,
    angleInput: String,
    onAngleInputChange: (String) -> Unit,
    onGeneratePlan: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var copiedValue by remember { mutableStateOf<String?>(null) }
    val checkedIndices = remember(plan.generatedAtMillis) { mutableStateListOf<Int>() }
    val isLoading = uiState is AnglePivotUiState.Loading

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    colors = listOf(SignalCyan.copy(alpha = 0.65f), SignalCoral.copy(alpha = 0.55f))
                ),
                shape = RoundedCornerShape(22.dp),
            )
            .testTag("angle_pivot_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(SignalCyan.copy(alpha = 0.24f), SignalCoral.copy(alpha = 0.22f))
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = SignalCyan,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mudar o Ângulo • Guia Completo",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = WarmWhite,
                    )
                    Text(
                        text = "Passo a passo completo para recriar este viral com outro ângulo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Preset Angle Chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Escolha um ângulo pronto ou escreva o seu (opcional)",
                    style = MaterialTheme.typography.labelLarge,
                    color = SignalCyan,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 4.dp),
                ) {
                    items(AnglePivotMasterplan.ANGLE_PRESETS) { preset ->
                        val selected = angleInput.equals(preset, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { onAngleInputChange(if (selected) "" else preset) },
                            label = {
                                Text(
                                    text = preset,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalCyan.copy(alpha = 0.22f),
                                selectedLabelColor = SignalCyan,
                            ),
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = angleInput,
                onValueChange = onAngleInputChange,
                placeholder = {
                    Text("Ex.: mostrar o lado oposto, foco em quem tem pouco dinheiro…")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("angle_pivot_input"),
                shape = RoundedCornerShape(14.dp),
                maxLines = 2,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SignalCyan,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
            )

            Button(
                onClick = { onGeneratePlan(angleInput.trim()) },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("angle_pivot_generate_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalCyan,
                    contentColor = Obsidian,
                ),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Obsidian,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Montando manual completo…",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                } else {
                    Icon(
                        imageVector = if (plan.isPopulated) Icons.Rounded.Refresh else Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (plan.isPopulated) {
                            "Gerar outro manual de ângulo"
                        } else {
                            "Gerar manual completo de novo ângulo"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            // Streaming progress indicator
            AnimatedVisibility(visible = uiState is AnglePivotUiState.Loading) {
                val chars = (uiState as? AnglePivotUiState.Loading)?.generatedChars ?: 0
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SignalCyan.copy(alpha = 0.09f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = SignalCyan,
                        )
                        Text(
                            text = if (chars > 0) {
                                "Escrevendo roteiro, títulos, edição e checklist • $chars caracteres"
                            } else {
                                "Analisando o vídeo original para criar o novo ângulo…"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmWhite,
                        )
                    }
                }
            }

            // Error state
            AnimatedVisibility(visible = uiState is AnglePivotUiState.Error) {
                val errorMsg = (uiState as? AnglePivotUiState.Error)?.message.orEmpty()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SignalCoral.copy(alpha = 0.1f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SignalCoral.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = SignalCoral,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmWhite,
                        )
                    }
                }
            }

            // Full Masterplan Content
            if (plan.isPopulated) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                // 1. Original vs New Angle Transformation
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "1. Transformação de Ângulo (De → Para)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = SignalCyan,
                    )
                    if (plan.originalAngle.isNotBlank()) {
                        AngleComparisonBox(
                            badge = "ÂNGULO ORIGINAL",
                            body = plan.originalAngle,
                            accent = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (plan.newAngleName.isNotBlank()) {
                        AngleComparisonBox(
                            badge = "NOVO ÂNGULO: ${plan.newAngleName.uppercase()}",
                            body = plan.whyNewAngleWins,
                            accent = SignalMint,
                        )
                    }
                }

                // 2. Keep vs Change (80/20 rule)
                if (plan.whatToKeep.isNotEmpty() || plan.whatToChange.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Text(
                        text = "2. Regra 80/20: O que manter vs. o que mudar",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = WarmWhite,
                    )
                    if (plan.whatToKeep.isNotEmpty()) {
                        BulletBlock(
                            title = "MANTENHA (o DNA que fez viralizar)",
                            items = plan.whatToKeep,
                            accent = SignalMint,
                        )
                    }
                    if (plan.whatToChange.isNotEmpty()) {
                        BulletBlock(
                            title = "MUDE (para ser original e mais forte)",
                            items = plan.whatToChange,
                            accent = SignalCoral,
                        )
                    }
                }

                // 3. Ready Title Options + Click Logic
                if (plan.titleOptions.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "3. 4 Títulos prontos + por que geram clique",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = SignalAmber,
                        )
                        plan.titleOptions.forEach { option ->
                            val isCopied = copiedValue == option.title
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (isCopied) SignalMint else MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(14.dp),
                                    ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = option.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = WarmWhite,
                                        )
                                        if (option.clickLogic.isNotBlank()) {
                                            Text(
                                                text = "Por que clica: ${option.clickLogic}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SignalAmber.copy(alpha = 0.9f),
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(option.title))
                                            copiedValue = option.title
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copiar título",
                                            tint = if (isCopied) SignalMint else SignalCyan,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Thumbnail Masterplan
                if (plan.thumbnailMasterplan.isNotBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SectionDetailRow(
                        icon = Icons.Rounded.ImageSearch,
                        title = "4. Direção visual da thumbnail",
                        body = plan.thumbnailMasterplan,
                        accent = SignalCyan,
                    )
                }

                // 5. Block-by-block Script Map
                if (plan.scriptBlocks.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                tint = SignalCoral,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "5. Roteiro completo bloco a bloco",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = SignalCoral,
                            )
                        }
                        plan.scriptBlocks.forEach { block ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    SignalBadge(
                                        text = block.phaseLabel,
                                        color = SignalCoral,
                                    )
                                    if (block.goal.isNotBlank()) {
                                        Text(
                                            text = "Objetivo: ${block.goal}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SignalAmber,
                                        )
                                    }
                                    Text(
                                        text = block.scriptAndDirection,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                        color = WarmWhite,
                                    )
                                    if (block.retentionTrick.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = SignalMint.copy(alpha = 0.1f),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "Segura atenção: ${block.retentionTrick}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SignalMint,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. Editing, Pacing & Audio
                if (plan.editingAndPacing.isNotBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SectionDetailRow(
                        icon = Icons.Rounded.ContentCut,
                        title = "6. Edição, ritmo e áudio",
                        body = plan.editingAndPacing,
                        accent = SignalAmber,
                    )
                }

                // 7. Comment & Share Engineering
                if (plan.commentPromptInVideo.isNotBlank() || plan.pinnedCommentTemplate.isNotBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forum,
                                contentDescription = null,
                                tint = SignalMint,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "7. Engenharia de comentários e envio",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = SignalMint,
                            )
                        }
                        if (plan.commentPromptInVideo.isNotBlank()) {
                            Text(
                                text = "Pergunta para fazer no vídeo:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = plan.commentPromptInVideo,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WarmWhite,
                            )
                        }
                        if (plan.pinnedCommentTemplate.isNotBlank()) {
                            val isCopied = copiedValue == plan.pinnedCommentTemplate
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SignalMint.copy(alpha = 0.08f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (isCopied) SignalMint else SignalMint.copy(alpha = 0.35f),
                                        RoundedCornerShape(12.dp),
                                    ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = "Comentário fixado pronto:",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SignalMint,
                                        )
                                        Text(
                                            text = plan.pinnedCommentTemplate,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = WarmWhite,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(plan.pinnedCommentTemplate))
                                            copiedValue = plan.pinnedCommentTemplate
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copiar comentário fixado",
                                            tint = if (isCopied) SignalMint else SignalCyan,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 8. Publishing & 0-Sub Plan
                if (plan.publishingPlan.isNotBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SectionDetailRow(
                        icon = Icons.Rounded.RocketLaunch,
                        title = "8. Publicação & SEO (canal pequeno / 0 inscritos)",
                        body = plan.publishingPlan,
                        accent = SignalCyan,
                    )
                }

                // 9. Interactive Pre-Publish Checklist
                if (plan.executionChecklist.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TaskAlt,
                                    contentDescription = null,
                                    tint = SignalMint,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "9. Checklist antes de postar",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = SignalMint,
                                )
                            }
                            SignalBadge(
                                text = "${checkedIndices.size}/${plan.executionChecklist.size}",
                                color = SignalMint,
                            )
                        }
                        plan.executionChecklist.forEachIndexed { idx, item ->
                            val isChecked = idx in checkedIndices
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isChecked) {
                                    SignalMint.copy(alpha = 0.1f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        1.dp,
                                        if (isChecked) SignalMint.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(12.dp),
                                    )
                                    .clickable {
                                        if (isChecked) checkedIndices.remove(idx) else checkedIndices.add(idx)
                                    },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (isChecked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = if (isChecked) "Concluído" else "Marcar como concluído",
                                        tint = if (isChecked) SignalMint else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = item,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isChecked) WarmWhite.copy(alpha = 0.72f) else WarmWhite,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

                // 10. Common Traps
                if (plan.commonTraps.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SignalAmber.copy(alpha = 0.09f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SignalAmber.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = SignalAmber,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "10. 3 Erros fatais ao mudar o ângulo",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SignalAmber,
                                )
                            }
                            plan.commonTraps.forEachIndexed { idx, trap ->
                                Text(
                                    text = "${idx + 1}. $trap",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarmWhite,
                                )
                            }
                        }
                    }
                }

                // 11. Metrics Diagnostics
                if (plan.metricsToWatch.isNotBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SectionDetailRow(
                        icon = Icons.Rounded.Insights,
                        title = "11. Métricas para acompanhar e o que ajustar",
                        body = plan.metricsToWatch,
                        accent = SignalCyan,
                    )
                }
            }
        }
    }
}

@Composable
private fun AngleComparisonBox(
    badge: String,
    body: String,
    accent: Color,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.09f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
            )
            if (body.isNotBlank()) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmWhite,
                )
            }
        }
    }
}

@Composable
private fun BulletBlock(
    title: String,
    items: List<String>,
    accent: Color,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.08f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
            )
            items.forEach { item ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                    )
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmWhite,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionDetailRow(
    icon: ImageVector,
    title: String,
    body: String,
    accent: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(19.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
            )
        }
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
