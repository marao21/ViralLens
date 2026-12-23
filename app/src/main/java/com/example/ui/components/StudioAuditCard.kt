package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.StudioActionItem
import com.example.data.model.StudioScreenshotReport
import com.example.ui.StudioAuditUiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@Composable
fun StudioAuditCard(
    screenshots: List<Bitmap>,
    uiState: StudioAuditUiState,
    defaultContextHint: String = "",
    onPickScreenshots: (List<Uri>) -> Unit,
    onClearScreenshots: () -> Unit,
    onAnalyzeScreenshots: (contextHint: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var contextHint by remember(defaultContextHint) { mutableStateOf(defaultContextHint) }

    val multiPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                onPickScreenshots(uris.take(3))
            }
        },
    )

    val isReading = uiState is StudioAuditUiState.ReadingImages
    val isAnalyzing = uiState is StudioAuditUiState.Analyzing
    val report = (uiState as? StudioAuditUiState.Success)?.report

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.5.dp, SignalMint.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .testTag("studio_audit_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SignalMint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Insights,
                        contentDescription = null,
                        tint = SignalMint,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Analisador de Prints do YouTube Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        NewFeatureBadge()
                    }
                    Text(
                        text = "Pós-postagem: envie 1 a 3 prints (Impressões/CTR, Retenção, Views) dos arquivos do celular.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (screenshots.isEmpty()) {
                Surface(
                    onClick = { multiPickerLauncher.launch(arrayOf("image/*")) },
                    enabled = !isReading,
                    shape = RoundedCornerShape(16.dp),
                    color = SignalMint.copy(alpha = 0.08f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SignalMint.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .testTag("pick_studio_screenshots_button"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (isReading) {
                            CircularProgressIndicator(
                                color = SignalMint,
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.5.dp,
                            )
                            Text(
                                text = "Carregando prints...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SignalMint,
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                tint = SignalMint,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = "Selecionar 1 a 3 prints do Studio",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = WarmWhite,
                            )
                            Text(
                                text = "Métricas ideais: Alcance/CTR • Gráfico de Retenção • Visão Geral",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    itemsIndexed(screenshots) { idx, bmp ->
                        Box(
                            modifier = Modifier
                                .width(126.dp)
                                .aspectRatio(9f / 16f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Obsidian)
                                .border(1.dp, SignalMint.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                        ) {
                            if (!bmp.isRecycled) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Print ${idx + 1} do YouTube Studio",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.matchParentSize(),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Obsidian.copy(alpha = 0.8f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp),
                            ) {
                                Text(
                                    text = "Print ${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmWhite,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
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
                        onClick = { multiPickerLauncher.launch(arrayOf("image/*")) },
                        enabled = !isAnalyzing,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Trocar prints", maxLines = 1)
                    }
                    TextButton(
                        onClick = onClearScreenshots,
                        enabled = !isAnalyzing,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("clear_studio_screenshots_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Limpar prints",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Limpar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                OutlinedTextField(
                    value = contextHint,
                    onValueChange = { contextHint = it },
                    label = { Text("Contexto opcional (título, tempo no ar, nicho)") },
                    placeholder = { Text("Ex.: Vídeo de mistério postado há 48h, canal novo") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_context_input"),
                )

                Button(
                    onClick = { onAnalyzeScreenshots(contextHint.trim()) },
                    enabled = !isAnalyzing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("analyze_studio_screenshots_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalMint,
                        contentColor = Obsidian,
                    ),
                ) {
                    if (isAnalyzing) {
                        CircularProgressIndicator(
                            color = Obsidian,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Lendo métricas e retenção...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (report != null) "Reanalisar prints" else "Analisar prints do YouTube Studio",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (uiState is StudioAuditUiState.Error) {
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
                StudioReportBody(report = report)
            }
        }
    }
}

@Composable
private fun StudioReportBody(report: StudioScreenshotReport) {
    val accent = when {
        report.overallScore >= 75 -> SignalMint
        report.overallScore >= 52 -> SignalCyan
        report.overallScore >= 32 -> SignalAmber
        else -> SignalCoral
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = accent.copy(alpha = 0.12f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .testTag("studio_audit_result_hero"),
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
                            text = "NOTA REAL DOS PRINTS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${report.overallScore}/100",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent.copy(alpha = 0.2f),
                    ) {
                        Text(
                            text = report.verdictLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { (report.overallScore / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                if (report.bottleneckLabel.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TrendingDown,
                            contentDescription = null,
                            tint = SignalCoral,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Gargalo principal: ${report.bottleneckLabel}" +
                                if (report.dropOffTimestamp.isNotBlank()) " (queda em ${report.dropOffTimestamp})" else "",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = WarmWhite,
                        )
                    }
                }
                if (report.detectedMetricsSummary.isNotBlank()) {
                    Text(
                        text = "Métricas lidas: ${report.detectedMetricsSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCyan,
                    )
                }
                if (report.honestDiagnosis.isNotBlank()) {
                    Text(
                        text = report.honestDiagnosis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        val markdown = remember(report) { report.toNextVideoMarkdown() }
        CorrectionMarkdownActionCard(
            title = "Plano do Próximo Vídeo (.md)",
            subtitle = "Diagnóstico real dos prints + correções para anexar no Claude, ChatGPT ou Gemini.",
            fileName = "PLANO_PROXIMO_VIDEO.md",
            markdown = markdown,
            testTagPrefix = "studio_audit",
        )

        if (report.whatIsWorking.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SignalMint.copy(alpha = 0.09f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SignalMint.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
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
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = SignalMint,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "O que já funcionou (manter)",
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

        report.actionPlan.forEach { action ->
            StudioActionCard(action = action)
        }

        if (report.retitleSuggestion.isNotBlank() || report.newCoverAngleSuggestion.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SignalAmber.copy(alpha = 0.09f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SignalAmber.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Teste rápido para salvar este vídeo",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = SignalAmber,
                    )
                    if (report.retitleSuggestion.isNotBlank()) {
                        Text(
                            text = "Novo título: ${report.retitleSuggestion}",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmWhite,
                        )
                    }
                    if (report.newCoverAngleSuggestion.isNotBlank()) {
                        Text(
                            text = "Novo ângulo de capa: ${report.newCoverAngleSuggestion}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioActionCard(action: StudioActionItem) {
    val p = action.priority.trim().uppercase()
    val pColor: Color = when {
        p.startsWith("ALTA") -> SignalCoral
        p.startsWith("BAIXA") -> SignalCyan
        else -> SignalAmber
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, pColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = pColor.copy(alpha = 0.18f),
                    ) {
                        Text(
                            text = p.ifBlank { "MÉDIA" },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = pColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (action.area.isNotBlank()) {
                        Text(
                            text = action.area,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = WarmWhite,
                        )
                    }
                }
                if (action.expectedImpact.isNotBlank()) {
                    Text(
                        text = action.expectedImpact,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = SignalMint,
                    )
                }
            }
            if (action.finding.isNotBlank()) {
                Text(
                    text = "Print mostrou: ${action.finding}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (action.nextVideoChange.isNotBlank()) {
                Text(
                    text = "No próximo vídeo: ${action.nextVideoChange}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = WarmWhite,
                )
            }
        }
    }
}
