package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.TrendingUp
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.ChannelDiagnosticIssue
import com.example.data.model.ChannelDiagnosticReport
import com.example.data.model.Formatters
import com.example.ui.ChannelDiagnosticUiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChannelDiagnosticCard(
    inputValue: String,
    prefillHint: String = "",
    uiState: ChannelDiagnosticUiState,
    onInputChange: (String) -> Unit,
    onRunDiagnostic: (rawInput: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var copiedKey by remember { mutableStateOf<String?>(null) }

    val isLoading = uiState is ChannelDiagnosticUiState.Loading
    val stageMessage = (uiState as? ChannelDiagnosticUiState.Loading)?.stageMessage.orEmpty()
    val report = (uiState as? ChannelDiagnosticUiState.Success)?.report

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.5.dp, SignalAmber.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .testTag("channel_diagnostic_card"),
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
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SignalAmber.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Analytics,
                        contentDescription = null,
                        tint = SignalAmber,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Analisador Completo do Canal",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = WarmWhite,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        NewFeatureBadge(color = SignalAmber)
                    }
                    Text(
                        text = "Cole o @handle, link do canal OU link de qualquer vídeo postado (youtu.be/...) para diagnosticar erros, Shorts vs Longos e plano de 7 dias.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedTextField(
                value = inputValue,
                onValueChange = onInputChange,
                label = { Text("Link de vídeo postado, @handle ou link do canal") },
                placeholder = { Text("Ex.: https://youtu.be/... ou @PontoCegohistorias-b9u") },
                singleLine = true,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("channel_diagnostic_input"),
                shape = RoundedCornerShape(14.dp),
            )

            if (prefillHint.isNotBlank() && inputValue.trim() != prefillHint.trim()) {
                TextButton(
                    onClick = { onInputChange(prefillHint) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("channel_diagnostic_prefill_button"),
                ) {
                    Text(
                        text = "Usar: ${prefillHint.take(44)}${if (prefillHint.length > 44) "…" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCyan,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Button(
                onClick = { onRunDiagnostic(inputValue.trim()) },
                enabled = !isLoading && inputValue.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("run_channel_diagnostic_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalAmber,
                    contentColor = Obsidian,
                ),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Obsidian,
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stageMessage.ifBlank { "Analisando canal..." },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (report != null) "Reanalisar meu canal" else "Diagnosticar meu canal agora",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (uiState is ChannelDiagnosticUiState.Error) {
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

            if (report != null && report.isPopulated) {
                ChannelDiagnosticReportBody(
                    report = report,
                    copiedKey = copiedKey,
                    onCopy = { key, text ->
                        clipboard.setText(AnnotatedString(text))
                        copiedKey = key
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChannelDiagnosticReportBody(
    report: ChannelDiagnosticReport,
    copiedKey: String?,
    onCopy: (key: String, text: String) -> Unit,
) {
    val s = report.snapshot
    val healthColor = when {
        report.healthScore >= 70 -> SignalMint
        report.healthScore >= 48 -> SignalAmber
        else -> SignalCoral
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Channel real identity header
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (s.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = s.thumbnailUrl,
                        contentDescription = "Avatar do canal ${s.title}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, healthColor, CircleShape),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = s.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = WarmWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (s.handle.isNotBlank()) {
                        Text(
                            text = "@${s.handle.removePrefix("@")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalCyan,
                        )
                    }
                    Text(
                        text = "${Formatters.compactNumber(s.subscriberCount)} insc. • ${Formatters.compactNumber(s.totalViewCount)} views • ${s.totalVideoCount} vídeos",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Health score hero
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = healthColor.copy(alpha = 0.12f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, healthColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .testTag("channel_diagnostic_health_hero"),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "SAÚDE DO CANAL",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${report.healthScore}/100",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = healthColor,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = healthColor.copy(alpha = 0.2f),
                        modifier = Modifier.border(1.dp, healthColor.copy(alpha = 0.6f), RoundedCornerShape(999.dp)),
                    ) {
                        Text(
                            text = report.verdictLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = healthColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { (report.healthScore / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = healthColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                if (report.honestSummaryPt.isNotBlank()) {
                    Text(
                        text = report.honestSummaryPt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Real Shorts vs Long-Form comparison
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FormatStatBox(
                title = "Shorts (≤ 60s)",
                countLabel = "${s.shortsCount} vídeos",
                avgLabel = "Média: ${Formatters.compactNumber(s.avgShortsViews)} views",
                accent = SignalCyan,
                modifier = Modifier.weight(1f),
            )
            FormatStatBox(
                title = "Longos (> 1 min)",
                countLabel = "${s.longCount} vídeos",
                avgLabel = "Média: ${Formatters.compactNumber(s.avgLongViews)} views",
                accent = SignalMint,
                modifier = Modifier.weight(1f),
            )
        }

        // Format strategy recommendation
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SignalCyan.copy(alpha = 0.1f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, SignalCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = SignalCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Estratégia recomendada: ${report.formatStrategyVerdict}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = SignalCyan,
                    )
                }
                if (report.formatStrategyReasonPt.isNotBlank()) {
                    Text(
                        text = report.formatStrategyReasonPt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = "Engajamento médio: ${String.format(Locale.US, "%.2f", s.avgEngagementPercent)}% • Sem descrição: ${s.missingDescriptionCount} • Sem tags: ${s.missingTagsCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Export diagnostic .md
        val diagMd = remember(report) { report.toDiagnosticMarkdown() }
        val diagFile = remember(s.title) { MarkdownExportHelper.safeFileName("DIAGNOSTICO_CANAL", s.title) }
        CorrectionMarkdownActionCard(
            title = "Exportar Diagnóstico Completo (.md)",
            subtitle = "Salve ou cole no ChatGPT/Claude/Gemini junto aos dados reais do seu canal.",
            fileName = diagFile,
            markdown = diagMd,
            testTagPrefix = "channel_diag",
        )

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
                            text = "O que já está funcionando",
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

        // Critical issues
        if (report.criticalIssues.isNotEmpty()) {
            Text(
                text = "O que está errado e como corrigir",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            report.criticalIssues.forEach { issue ->
                ChannelIssueCard(issue = issue)
            }
        }

        // 7-day action plan
        if (report.next7DaysPlan.isNotEmpty()) {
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
                        text = "Plano dos próximos 7 dias",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = SignalAmber,
                    )
                    report.next7DaysPlan.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Channel description suggestion
        if (report.suggestedChannelDescriptionPt.isNotBlank()) {
            DiagnosticCopyCard(
                title = "Descrição sugerida para o canal",
                body = report.suggestedChannelDescriptionPt,
                buttonLabel = "Copiar descrição do canal",
                copied = copiedKey == "ch_desc",
                accent = SignalCyan,
                testTag = "channel_diag_copy_desc_button",
                onCopy = { onCopy("ch_desc", report.suggestedChannelDescriptionPt) },
            )
        }

        // Channel comma-separated keywords
        val kwCsv = remember(report.suggestedChannelKeywords) { report.commaSeparatedKeywords }
        if (kwCsv.isNotBlank()) {
            DiagnosticCopyCard(
                title = "Palavras-chave do canal (${kwCsv.length}/500)",
                body = kwCsv,
                buttonLabel = "Copiar palavras-chave (com vírgula)",
                copied = copiedKey == "ch_kw",
                accent = SignalMint,
                testTag = "channel_diag_copy_kw_button",
                onCopy = { onCopy("ch_kw", kwCsv) },
            )
        }
    }
}

@Composable
private fun FormatStatBox(
    title: String,
    countLabel: String,
    avgLabel: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.09f),
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Text(
                text = countLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = WarmWhite,
            )
            Text(
                text = avgLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ChannelIssueCard(issue: ChannelDiagnosticIssue) {
    val accent = when (issue.severity.uppercase()) {
        "ALTA" -> SignalCoral
        "MÉDIA" -> SignalAmber
        else -> SignalCyan
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.18f),
                ) {
                    Text(
                        text = issue.severity.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = issue.area,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = WarmWhite,
                )
            }
            if (issue.problemPt.isNotBlank()) {
                Text(
                    text = "Erro: ${issue.problemPt}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (issue.fixPt.isNotBlank()) {
                Text(
                    text = "Como corrigir: ${issue.fixPt}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = SignalMint,
                )
            }
        }
    }
}

@Composable
private fun DiagnosticCopyCard(
    title: String,
    body: String,
    buttonLabel: String,
    copied: Boolean,
    accent: Color,
    testTag: String,
    onCopy: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(
                onClick = onCopy,
                modifier = Modifier
                    .height(48.dp)
                    .testTag(testTag),
            ) {
                Icon(
                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    tint = if (copied) SignalMint else accent,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (copied) "Copiado!" else buttonLabel,
                    color = if (copied) SignalMint else accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
