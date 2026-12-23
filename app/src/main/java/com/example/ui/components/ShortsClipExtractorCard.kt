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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Formatters
import com.example.data.model.ShortClipSuggestion
import com.example.data.model.ShortsClipPlanReport
import com.example.ui.ShortsClipUiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShortsClipExtractorCard(
    urlInput: String,
    prefillUrlHint: String = "",
    uiState: ShortsClipUiState,
    onUrlChange: (String) -> Unit,
    onGenerateClips: (rawUrl: String, optionalTranscript: String, desiredCount: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var copiedKey by remember { mutableStateOf<String?>(null) }
    var transcriptInput by remember { mutableStateOf("") }
    var desiredCount by remember { mutableIntStateOf(4) }

    val isLoading = uiState is ShortsClipUiState.Loading
    val stageMessage = (uiState as? ShortsClipUiState.Loading)?.stageMessage.orEmpty()
    val report = (uiState as? ShortsClipUiState.Success)?.report

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.5.dp, SignalMint.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .testTag("shorts_clip_extractor_card"),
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
                        imageVector = Icons.Rounded.ContentCut,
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
                            text = "Cortes Ideais para Shorts (2 a 5)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = WarmWhite,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        NewFeatureBadge(color = SignalMint)
                    }
                    Text(
                        text = "Cole o link de qualquer vídeo do YouTube para receber 2 a 5 trechos com minuto/segundo, gancho, título e % estimado.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedTextField(
                value = urlInput,
                onValueChange = onUrlChange,
                label = { Text("Link do vídeo do YouTube") },
                placeholder = { Text("Ex.: https://youtu.be/... ou watch?v=...") },
                singleLine = true,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shorts_clip_url_input"),
                shape = RoundedCornerShape(14.dp),
            )

            if (prefillUrlHint.isNotBlank() && urlInput.trim() != prefillUrlHint.trim()) {
                TextButton(
                    onClick = { onUrlChange(prefillUrlHint) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("shorts_clip_prefill_button"),
                ) {
                    Text(
                        text = "Usar link: ${prefillUrlHint.take(42)}${if (prefillUrlHint.length > 42) "…" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCyan,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            OutlinedTextField(
                value = transcriptInput,
                onValueChange = { transcriptInput = it },
                label = { Text("Roteiro / legenda com tempos (opcional — deixa exato!)") },
                placeholder = { Text("A API do YouTube não entrega o áudio. Se colar seu roteiro aqui, a precisão dos cortes sobe muito.") },
                minLines = 2,
                maxLines = 4,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shorts_clip_transcript_input"),
                shape = RoundedCornerShape(14.dp),
            )

            // Desired clip count (2 to 5)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Quantos cortes sugerir:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(2, 3, 4, 5).forEach { count ->
                        FilterChip(
                            selected = desiredCount == count,
                            onClick = { desiredCount = count },
                            label = { Text("$count cortes") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalMint.copy(alpha = 0.22f),
                                selectedLabelColor = SignalMint,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("shorts_clip_count_$count"),
                        )
                    }
                }
            }

            Button(
                onClick = { onGenerateClips(urlInput.trim(), transcriptInput.trim(), desiredCount) },
                enabled = !isLoading && urlInput.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_shorts_clips_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalMint,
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
                        text = stageMessage.ifBlank { "Encontrando melhores trechos..." },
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
                        text = if (report != null) "Atualizar cortes para Shorts" else "Gerar $desiredCount cortes para Shorts",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (uiState is ShortsClipUiState.Error) {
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
                ShortsClipReportBody(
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
private fun ShortsClipReportBody(
    report: ShortsClipPlanReport,
    copiedKey: String?,
    onCopy: (key: String, text: String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Real evidence & transparency card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, SignalCyan.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = report.videoTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = WarmWhite,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Duração: ${report.videoDurationLabel} • ${Formatters.compactNumber(report.viewCount)} views • ${report.detectedChaptersCount} capítulos • ${report.detectedCommentTimestampsCount} tempos nos comentários",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Base: ${report.evidenceBasisLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = SignalCyan,
                )
                if (report.honestyNotePt.isNotBlank()) {
                    Text(
                        text = report.honestyNotePt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (report.fromCache) {
                    Text(
                        text = "Resultado estável (mesmo vídeo = mesmos cortes e notas)",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalMint,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Best posting windows (BRT) — works even for 0-subscriber channels
        val schedule = report.postingSchedule
        if (schedule.isPopulated) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SignalAmber.copy(alpha = 0.1f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.2.dp, SignalAmber.copy(alpha = 0.48f), RoundedCornerShape(14.dp))
                    .testTag("shorts_clip_schedule_card"),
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
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = SignalAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Melhores horários para postar (Brasília)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = SignalAmber,
                        )
                    }
                    if (schedule.longVideoWindowPt.isNotBlank()) {
                        Text(
                            text = "Vídeo longo: ${schedule.longVideoWindowPt}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = WarmWhite,
                        )
                    }
                    if (schedule.shortsWindowsPt.isNotEmpty()) {
                        Text(
                            text = "Shorts: ${schedule.shortsWindowsPt.joinToString(" • ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmWhite,
                        )
                    }
                    if (schedule.spacingTipPt.isNotBlank()) {
                        Text(
                            text = "Espaçamento: ${schedule.spacingTipPt}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SignalMint,
                        )
                    }
                    if (schedule.basisNotePt.isNotBlank()) {
                        Text(
                            text = schedule.basisNotePt,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Export all cuts as markdown
        val md = remember(report) { report.toMarkdown() }
        val fileName = remember(report.videoTitle) { MarkdownExportHelper.safeFileName("CORTES_SHORTS", report.videoTitle) }
        CorrectionMarkdownActionCard(
            title = "Exportar Plano de Cortes (.md)",
            subtitle = "Salve os ${report.clips.size} cortes com tempos, ganchos, títulos e dicas de CapCut/VN.",
            fileName = fileName,
            markdown = md,
            testTagPrefix = "shorts_clips",
        )

        // Each clip card
        report.clips.forEach { clip ->
            ShortClipItemCard(
                clip = clip,
                copied = copiedKey == "clip_${clip.rank}",
                onCopy = { onCopy("clip_${clip.rank}", clip.toCopyText()) },
            )
        }
    }
}

@Composable
private fun ShortClipItemCard(
    clip: ShortClipSuggestion,
    copied: Boolean,
    onCopy: () -> Unit,
) {
    val accent = when {
        clip.viralChancePercent >= 68 -> SignalMint
        clip.viralChancePercent >= 50 -> SignalAmber
        else -> SignalCyan
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.08f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.2.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .testTag("shorts_clip_item_${clip.rank}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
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
                        color = accent.copy(alpha = 0.2f),
                    ) {
                        Text(
                            text = "CORTE #${clip.rank}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Text(
                        text = clip.rangeLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = WarmWhite,
                    )
                }
                Text(
                    text = "${clip.viralChancePercent}%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent,
                )
            }
            LinearProgressIndicator(
                progress = { (clip.viralChancePercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            Text(
                text = "Título: ${clip.suggestedTitlePt}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = WarmWhite,
            )
            if (clip.hookOpeningPt.isNotBlank()) {
                Text(
                    text = "Gancho (0–3s): ${clip.hookOpeningPt}",
                    style = MaterialTheme.typography.bodySmall,
                    color = accent,
                )
            }
            if (clip.whyItWorksPt.isNotBlank()) {
                Text(
                    text = "Por que funciona: ${clip.whyItWorksPt}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (clip.editTipPt.isNotBlank()) {
                Text(
                    text = "CapCut/VN: ${clip.editTipPt}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (clip.readyTagsLine.isNotBlank()) {
                Text(
                    text = clip.readyTagsLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalCyan,
                    fontWeight = FontWeight.Medium,
                )
            }
            TextButton(
                onClick = onCopy,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("shorts_clip_copy_${clip.rank}"),
            ) {
                Icon(
                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    tint = if (copied) SignalMint else accent,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (copied) "Corte copiado!" else "Copiar este corte",
                    color = if (copied) SignalMint else accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
