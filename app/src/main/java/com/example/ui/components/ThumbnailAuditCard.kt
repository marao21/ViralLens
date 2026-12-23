package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ThumbnailAuditReport
import com.example.data.model.ThumbnailFixItem
import com.example.data.model.UploadedThumbnailMetadata
import com.example.ui.ThumbnailAuditUiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThumbnailAuditCard(
    metadata: UploadedThumbnailMetadata?,
    uiState: ThumbnailAuditUiState,
    defaultTitle: String = "",
    defaultNiche: String = "",
    compareWithRefLabel: String = "",
    onPickImageUri: (Uri?) -> Unit,
    onClearImage: () -> Unit,
    onAnalyzeThumbnail: (videoTitle: String, targetNiche: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var copiedKey by remember { mutableStateOf<String?>(null) }
    var videoTitle by remember(defaultTitle) { mutableStateOf(defaultTitle) }
    var targetNiche by remember(defaultNiche) { mutableStateOf(defaultNiche) }

    val imageFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> onPickImageUri(uri) },
    )

    val isReading = uiState is ThumbnailAuditUiState.ReadingImage
    val isAnalyzing = uiState is ThumbnailAuditUiState.Analyzing
    val report = (uiState as? ThumbnailAuditUiState.Success)?.report

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.5.dp, SignalMint.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .testTag("thumbnail_audit_card"),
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
                        .background(SignalMint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = SignalMint,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Analisador de Capa (Thumbnail)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (compareWithRefLabel.isNotBlank()) {
                            "A IA avalia sua capa e compara o poder de clique com \"$compareWithRefLabel\"."
                        } else {
                            "Suba sua capa dos arquivos do telefone para testar contraste, leitura no celular e chance de clique."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (metadata == null) {
                Surface(
                    onClick = { imageFileLauncher.launch(arrayOf("image/*")) },
                    enabled = !isReading,
                    shape = RoundedCornerShape(16.dp),
                    color = SignalMint.copy(alpha = 0.08f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SignalMint.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .testTag("pick_thumbnail_audit_button"),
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
                                text = "Lendo imagem da capa...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SignalMint,
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.UploadFile,
                                contentDescription = null,
                                tint = SignalMint,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = "Toque para subir a capa do telefone",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = WarmWhite,
                            )
                            Text(
                                text = "Abre suas pastas locais (Downloads, Canva, CapCut) • JPG, PNG, WebP",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                // Realistic YouTube feed thumbnail preview with timestamp corner check
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Prévia no feed do YouTube (com carimbo de tempo)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = onClearImage,
                                enabled = !isAnalyzing,
                                modifier = Modifier.testTag("clear_thumbnail_audit_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remover capa",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(if (metadata.isShortVerticalRatio) 9f / 12f else 16f / 9f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Obsidian),
                        ) {
                            val bmp = metadata.previewBitmap
                            if (bmp != null && !bmp.isRecycled) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Prévia da capa ${metadata.displayName}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.matchParentSize(),
                                )
                            }
                            if (!metadata.isShortVerticalRatio) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = Color.Black.copy(alpha = 0.82f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp),
                                ) {
                                    Text(
                                        text = "08:42",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }

                        if (videoTitle.isNotBlank()) {
                            Text(
                                text = videoTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            ) {
                                Text(
                                    text = "${metadata.resolutionLabel} • ${metadata.fileSizeLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmWhite,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            val ratioColor = when {
                                metadata.isIdealYouTubeRatio -> SignalMint
                                metadata.isShortVerticalRatio -> SignalCyan
                                else -> SignalAmber
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ratioColor.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = metadata.aspectLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ratioColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            if (metadata.exceedsYouTubeLimit) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = SignalCoral.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = "Acima de 2 MB (YouTube rejeita!)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SignalCoral,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { imageFileLauncher.launch(arrayOf("image/*")) },
                            enabled = !isAnalyzing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Trocar capa (arquivos do telefone)")
                        }
                    }
                }

                OutlinedTextField(
                    value = videoTitle,
                    onValueChange = { videoTitle = it },
                    label = { Text("Título que vai acompanhar esta capa (recomendado)") },
                    placeholder = { Text("Para checar se a capa repete ou complementa o título") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("thumbnail_audit_title_input"),
                    shape = RoundedCornerShape(14.dp),
                )

                OutlinedTextField(
                    value = targetNiche,
                    onValueChange = { targetNiche = it },
                    label = { Text("Nicho / público (opcional)") },
                    placeholder = { Text("Ex.: Histórias & Mistérios") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("thumbnail_audit_niche_input"),
                    shape = RoundedCornerShape(14.dp),
                )

                Button(
                    onClick = { onAnalyzeThumbnail(videoTitle.trim(), targetNiche.trim()) },
                    enabled = !isAnalyzing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("analyze_thumbnail_button"),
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
                        Text(
                            text = "Avaliando capa no feed...",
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
                            text = if (report != null) "Reavaliar capa" else "Analisar se a capa está boa",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (uiState is ThumbnailAuditUiState.Error) {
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
                ThumbnailAuditReportBody(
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

@Composable
private fun ThumbnailAuditReportBody(
    report: ThumbnailAuditReport,
    copiedKey: String?,
    onCopy: (key: String, text: String) -> Unit,
) {
    val accent = coverVerdictColor(report.verdictLabel, report.clickScorePercent)
    val checklistChecked = remember(report.generatedAtMillis) {
        mutableStateMapOf<Int, Boolean>()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Big CTR score hero
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = accent.copy(alpha = 0.12f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .testTag("thumbnail_audit_result_hero"),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "FORÇA DE CLIQUE (CTR PLAUSÍVEL)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${report.clickScorePercent}%",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent.copy(alpha = 0.2f),
                        modifier = Modifier.border(
                            1.dp,
                            accent.copy(alpha = 0.6f),
                            RoundedCornerShape(999.dp),
                        ),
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
                    progress = { (report.clickScorePercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = accent,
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

        // Exportable CORRECAO_CAPA.md prompt
        val md = remember(report) { report.toCorrectionPromptMarkdown() }
        val mdFile = remember(report.fileName) {
            MarkdownExportHelper.safeFileName("CORRECAO_CAPA", report.fileName)
        }
        CorrectionMarkdownActionCard(
            title = "Prompt de Correção da Capa (.md)",
            subtitle = "Tudo o que mudar na capa e prompt em inglês para recriar em outra IA.",
            fileName = mdFile,
            markdown = md,
            testTagPrefix = "cover_audit",
        )

        // What AI saw
        if (report.whatAiSees.isNotBlank() || report.detectedTextInCover.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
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
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = SignalMint,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "O que a IA viu na sua capa",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = SignalMint,
                        )
                    }
                    if (report.whatAiSees.isNotBlank()) {
                        Text(
                            text = report.whatAiSees,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (report.detectedTextInCover.isNotBlank()) {
                        Text(
                            text = "Texto lido na capa: \"${report.detectedTextInCover}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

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
                    text = "Diagnóstico Visual por Pilar",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CoverScoreBar("Contraste/Cores", report.contrastColorScore, Modifier.weight(1f))
                    CoverScoreBar("Leitura celular", report.mobileReadabilityScore, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CoverScoreBar("Curiosidade", report.curiosityEmotionScore, Modifier.weight(1f))
                    CoverScoreBar("Composição", report.compositionFocusScore, Modifier.weight(1f))
                }
            }
        }

        // Strengths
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
                            text = "O que já funciona",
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

        // Fixes
        if (report.fixes.isNotEmpty()) {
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
                    text = "O que corrigir na capa",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            report.fixes.forEach { fix ->
                CoverFixItemCard(fix = fix)
            }
        }

        // Copyable short cover text & English regeneration prompt
        if (report.suggestedCoverText.isNotBlank()) {
            CoverCopyBox(
                label = "Texto curto sugerido para a capa (máx. 4 palavras)",
                content = report.suggestedCoverText,
                accent = SignalCyan,
                copied = copiedKey == "cov_text",
                onCopy = { onCopy("cov_text", report.suggestedCoverText) },
            )
        }
        if (report.suggestedImprovedPromptEn.isNotBlank()) {
            CoverCopyBox(
                label = "Prompt em inglês para recriar capa melhorada",
                content = report.suggestedImprovedPromptEn,
                accent = SignalMint,
                copied = copiedKey == "cov_prompt",
                onCopy = { onCopy("cov_prompt", report.suggestedImprovedPromptEn) },
            )
        }

        // Checklist
        if (report.checklist.isNotEmpty()) {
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
                        text = "Checklist da capa antes de postar",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    report.checklist.forEachIndexed { idx, item ->
                        val isChecked = checklistChecked[idx] == true
                        Surface(
                            onClick = { checklistChecked[idx] = !isChecked },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isChecked) {
                                SignalMint.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            modifier = Modifier.fillMaxWidth(),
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
                                        .background(if (isChecked) SignalMint else Color.Transparent)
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

@Composable
private fun CoverScoreBar(label: String, score: Int, modifier: Modifier = Modifier) {
    val clamped = score.coerceIn(0, 100)
    val accent = when {
        clamped >= 75 -> SignalMint
        clamped >= 55 -> SignalCyan
        clamped >= 35 -> SignalAmber
        else -> SignalCoral
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
private fun CoverFixItemCard(fix: ThumbnailFixItem) {
    val p = fix.priority.trim().uppercase()
    val pColor = when {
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
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                    Text(
                        text = fix.area,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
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
                    text = "Erro: ${fix.problem}",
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
private fun CoverCopyBox(
    label: String,
    content: String,
    accent: Color,
    copied: Boolean,
    onCopy: () -> Unit,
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
            TextButton(
                onClick = onCopy,
                modifier = Modifier.height(48.dp),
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
        }
    }
}

private fun coverVerdictColor(label: String, percent: Int): Color {
    val norm = label.lowercase()
    return when {
        norm.contains("forte") || percent >= 72 -> SignalMint
        norm.contains("boa") || percent >= 52 -> SignalCyan
        norm.contains("arriscada") || norm.contains("fraca") || percent >= 32 -> SignalAmber
        else -> SignalCoral
    }
}
