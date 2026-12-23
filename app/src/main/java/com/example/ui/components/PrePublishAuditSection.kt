package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditFixItem
import com.example.data.model.Formatters
import com.example.data.model.HookTimingValidator
import com.example.data.model.PrePublishAuditReport
import com.example.data.model.ViralAnalysis
import com.example.data.model.ViralVideo
import com.example.ui.PrePublishAuditUiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@Composable
fun PrePublishAuditSection(
    video: ViralVideo,
    analysis: ViralAnalysis,
    report: PrePublishAuditReport,
    ctrTitleInput: String,
    coverHeadlineInput: String,
    uiState: PrePublishAuditUiState,
    onRunAudit: (
        myTitle: String,
        myChanges: String,
        myHook15s: String,
        myCoverIdea: String,
        plannedDuration: String,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var copiedKey by remember { mutableStateOf<String?>(null) }
    val checklistChecked = remember(video.videoId, report.generatedAtMillis) {
        mutableStateMapOf<Int, Boolean>()
    }

    var myTitle by remember(video.videoId) {
        mutableStateOf(
            report.auditedTitle
                .ifBlank { ctrTitleInput }
                .ifBlank { analysis.productionProject.titleOptions.firstOrNull().orEmpty() }
                .ifBlank { analysis.anglePivotPlan.titleOptions.firstOrNull()?.title.orEmpty() }
        )
    }
    var myChanges by remember(video.videoId) {
        mutableStateOf(
            report.auditedChanges
                .ifBlank { analysis.productionProject.basedOnAngle }
                .ifBlank { analysis.anglePivotPlan.newAngleName }
        )
    }
    var myHook15s by remember(video.videoId) {
        mutableStateOf(
            report.auditedHook
                .ifBlank { analysis.productionProject.scenes.firstOrNull()?.voiceScriptPt.orEmpty() }
                .ifBlank { analysis.brazilBlueprint.zeroSubFirst15Seconds }
        )
    }
    var myCoverIdea by remember(video.videoId) {
        mutableStateOf(
            report.auditedCover
                .ifBlank { coverHeadlineInput }
                .ifBlank { analysis.brazilBlueprint.zeroSubThumbnailConcept }
        )
    }
    var plannedDuration by remember(video.videoId) {
        mutableStateOf(
            report.plannedDuration
                .ifBlank { analysis.productionProject.targetDuration }
                .ifBlank { Formatters.formatDuration(video.durationIso).ifBlank { "8–12 min" } }
        )
    }

    // Keep pre-filled fields fresh if user hasn't edited them and a new production/audit finishes
    LaunchedEffect(report.generatedAtMillis) {
        if (report.isPopulated) {
            if (myTitle.isBlank()) myTitle = report.auditedTitle
            if (myChanges.isBlank()) myChanges = report.auditedChanges
            if (myHook15s.isBlank()) myHook15s = report.auditedHook
            if (myCoverIdea.isBlank()) myCoverIdea = report.auditedCover
            if (plannedDuration.isBlank()) plannedDuration = report.plannedDuration
        }
    }

    val isLoading = uiState is PrePublishAuditUiState.Loading
    val verdictAccent = verdictColor(report.verdictLabel, report.viralChancePercent)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .border(1.5.dp, SignalAmber.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .testTag("pre_publish_audit_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(SignalAmber.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FactCheck,
                        contentDescription = null,
                        tint = SignalAmber,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Avaliador do Meu Vídeo (Pré-Publicação)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Analisa o que você mudou e calcula chance plausível (5–88%) + o que corrigir antes de postar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Inputs
            OutlinedTextField(
                value = myTitle,
                onValueChange = { myTitle = it },
                label = { Text("Meu novo título") },
                placeholder = { Text("Ex.: O Erro Silencioso que Fez esse Mistério Sumir") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("audit_title_input"),
                shape = RoundedCornerShape(14.dp),
            )

            OutlinedTextField(
                value = myChanges,
                onValueChange = { myChanges = it },
                label = { Text("O que mudei em relação ao original (ângulo, nicho, estilo)") },
                placeholder = { Text("Ex.: Adaptei para mistérios reais do Brasil em primeira pessoa, ritmo mais rápido") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("audit_changes_input"),
                shape = RoundedCornerShape(14.dp),
            )

            OutlinedTextField(
                value = myHook15s,
                onValueChange = { myHook15s = it },
                label = { Text("Meu gancho dos primeiros 15 segundos") },
                placeholder = { Text("Escreva a abertura falada exata para os primeiros 15s...") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("audit_hook_input"),
                shape = RoundedCornerShape(14.dp),
            )

            val hookCheck = remember(myHook15s) { HookTimingValidator.evaluate(myHook15s) }
            val hookBadgeColor = when {
                myHook15s.isBlank() -> MaterialTheme.colorScheme.onSurfaceVariant
                hookCheck.detectedFillers.isNotEmpty() -> SignalCoral
                hookCheck.isIdeal -> SignalMint
                else -> SignalAmber
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = hookBadgeColor.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, hookBadgeColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .testTag("audit_hook_timing_badge"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NewFeatureBadge(label = "NOVO", color = SignalAmber)
                    Text(
                        text = hookCheck.verdict,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = hookBadgeColor,
                        modifier = Modifier.weight(1f),
                    )
                    if (hookCheck.wordCount > 0) {
                        Text(
                            text = "${hookCheck.wordCount} pal. • ~${hookCheck.estimatedSeconds}s",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = hookBadgeColor,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = myCoverIdea,
                    onValueChange = { myCoverIdea = it },
                    label = { Text("Ideia da capa") },
                    placeholder = { Text("Texto curto + imagem") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("audit_cover_input"),
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = plannedDuration,
                    onValueChange = { plannedDuration = it },
                    label = { Text("Duração") },
                    placeholder = { Text("Ex.: 8 min") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("audit_duration_input"),
                    shape = RoundedCornerShape(14.dp),
                )
            }

            // Action button
            Button(
                onClick = {
                    onRunAudit(
                        myTitle.trim(),
                        myChanges.trim(),
                        myHook15s.trim(),
                        myCoverIdea.trim(),
                        plannedDuration.trim(),
                    )
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("audit_run_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalAmber,
                    contentColor = Obsidian,
                ),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Obsidian,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Avaliando potencial realista...",
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (report.isPopulated) "Reavaliar com minhas mudanças" else "Avaliar chance plausível",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (uiState is PrePublishAuditUiState.Error) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SignalCoral.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = SignalCoral,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = uiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = SignalCoral,
                        )
                    }
                }
            }

            // Report display
            if (report.isPopulated) {
                Spacer(modifier = Modifier.height(2.dp))

                // Big calibrated probability hero
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = verdictAccent.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, verdictAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .testTag("audit_result_hero"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "CHANCE PLAUSÍVEL DE VIRALIZAR",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${report.viralChancePercent}%",
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = verdictAccent,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = verdictAccent.copy(alpha = 0.2f),
                                modifier = Modifier.border(
                                    1.dp,
                                    verdictAccent.copy(alpha = 0.6f),
                                    RoundedCornerShape(999.dp),
                                ),
                            ) {
                                Text(
                                    text = report.verdictLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = verdictAccent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { (report.viralChancePercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = verdictAccent,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        )

                        if (report.honestSummary.isNotBlank()) {
                            Text(
                                text = report.honestSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                // Complete AI Correction Prompt (.md)
                val correctionPlanMarkdown = remember(report, video.videoId, analysis.overallViralScore) {
                    report.toCorrectionPromptMarkdown(video = video, analysis = analysis)
                }
                val correctionPlanFileName = remember(report.auditedTitle, video.title) {
                    MarkdownExportHelper.safeFileName(
                        "CORRECAO_PLANO",
                        report.auditedTitle.ifBlank { video.title },
                    )
                }
                CorrectionMarkdownActionCard(
                    title = "Prompt de Correção para IA (.md)",
                    subtitle = "Tudo o que mudar e como será feito, pronto para anexar no Claude, ChatGPT ou Gemini.",
                    fileName = correctionPlanFileName,
                    markdown = correctionPlanMarkdown,
                    testTagPrefix = "prepublish_audit",
                )

                // 4 Sub-scores
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Diagnóstico por Pilar",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AuditSubScoreBar(
                                label = "Diferenciação",
                                score = report.differentiationScore,
                                modifier = Modifier.weight(1f),
                            )
                            AuditSubScoreBar(
                                label = "Clique (Título/Capa)",
                                score = report.clickPowerScore,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AuditSubScoreBar(
                                label = "Gancho 15s",
                                score = report.retentionHookScore,
                                modifier = Modifier.weight(1f),
                            )
                            AuditSubScoreBar(
                                label = "Mercado",
                                score = report.marketTimingScore,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // What is working
                if (report.whatIsWorking.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SignalMint.copy(alpha = 0.09f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SignalMint.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = SignalMint,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "O que já está forte",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = SignalMint,
                                )
                            }
                            report.whatIsWorking.forEach { item ->
                                Text(
                                    text = "• $item",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                // Prioritized fixes
                if (report.criticalFixes.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = null,
                            tint = SignalCoral,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "O que corrigir antes de publicar",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    report.criticalFixes.forEach { fix ->
                        AuditFixCard(fix = fix)
                    }
                }

                // Improved copyable title & hook
                if (report.improvedTitleSuggestion.isNotBlank()) {
                    CopyableUpgradeBox(
                        label = "Título sugerido melhorado",
                        content = report.improvedTitleSuggestion,
                        accent = SignalCyan,
                        copied = copiedKey == "title",
                        testTag = "audit_copy_title_button",
                        onCopy = {
                            clipboard.setText(AnnotatedString(report.improvedTitleSuggestion))
                            copiedKey = "title"
                        },
                        onApply = { myTitle = report.improvedTitleSuggestion },
                    )
                }

                if (report.improvedHookSuggestion.isNotBlank()) {
                    CopyableUpgradeBox(
                        label = "Gancho 15s sugerido melhorado",
                        content = report.improvedHookSuggestion,
                        accent = SignalMint,
                        copied = copiedKey == "hook",
                        testTag = "audit_copy_hook_button",
                        onCopy = {
                            clipboard.setText(AnnotatedString(report.improvedHookSuggestion))
                            copiedKey = "hook"
                        },
                        onApply = { myHook15s = report.improvedHookSuggestion },
                    )
                }

                // 3-item publish checklist
                if (report.publishReadyChecklist.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Checklist final antes de publicar",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            report.publishReadyChecklist.forEachIndexed { index, item ->
                                val isChecked = checklistChecked[index] == true
                                Surface(
                                    onClick = { checklistChecked[index] = !isChecked },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isChecked) {
                                        SignalMint.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("audit_checklist_item_$index"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isChecked) SignalMint else Color.Transparent
                                                )
                                                .border(
                                                    1.5.dp,
                                                    if (isChecked) SignalMint else MaterialTheme.colorScheme.outline,
                                                    CircleShape,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (isChecked) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = Obsidian,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = item,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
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
}

@Composable
private fun AuditSubScoreBar(
    label: String,
    score: Int,
    modifier: Modifier = Modifier,
) {
    val clamped = score.coerceIn(0, 100)
    val accent = when {
        clamped >= 75 -> SignalMint
        clamped >= 55 -> SignalCyan
        clamped >= 35 -> SignalAmber
        else -> SignalCoral
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = "$clamped",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
        LinearProgressIndicator(
            progress = { clamped / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = accent,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }
}

@Composable
private fun AuditFixCard(fix: AuditFixItem) {
    val priorityUpper = fix.priority.trim().uppercase()
    val priorityColor = when {
        priorityUpper.startsWith("ALTA") -> SignalCoral
        priorityUpper.startsWith("BAIXA") -> SignalCyan
        else -> SignalAmber
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, priorityColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = priorityColor.copy(alpha = 0.18f),
                    ) {
                        Text(
                            text = priorityUpper.ifBlank { "MÉDIA" },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = priorityColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (fix.area.isNotBlank()) {
                        Text(
                            text = fix.area,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                if (fix.estimatedGain.isNotBlank()) {
                    Text(
                        text = fix.estimatedGain,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = SignalMint,
                    )
                }
            }
            if (fix.problem.isNotBlank()) {
                Text(
                    text = "Problema: ${fix.problem}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (fix.howToFix.isNotBlank()) {
                Text(
                    text = "Como corrigir: ${fix.howToFix}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = WarmWhite,
                )
            }
        }
    }
}

@Composable
private fun CopyableUpgradeBox(
    label: String,
    content: String,
    accent: Color,
    copied: Boolean,
    testTag: String,
    onCopy: () -> Unit,
    onApply: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.09f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Text(
                text = content,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onCopy,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag(testTag),
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (copied) "Copiado!" else "Copiar",
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                TextButton(
                    onClick = onApply,
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(
                        text = "Usar no campo acima",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

private fun verdictColor(label: String, percent: Int): Color {
    val norm = label.lowercase()
    return when {
        norm.contains("alto") || percent >= 68 -> SignalMint
        norm.contains("bom") || percent >= 48 -> SignalCyan
        norm.contains("arriscado") || percent >= 30 -> SignalAmber
        else -> SignalCoral
    }
}
