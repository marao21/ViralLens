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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeOff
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
import com.example.data.model.ChannelMentionHelper
import com.example.data.model.UploadedVideoAuditReport
import com.example.data.model.UploadedVideoMetadata
import com.example.data.model.VideoTimestampFix
import com.example.ui.UploadedVideoAuditUiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UploadedVideoAuditCard(
    metadata: UploadedVideoMetadata?,
    uiState: UploadedVideoAuditUiState,
    defaultTitle: String = "",
    defaultNiche: String = "",
    compareWithRefLabel: String = "",
    compareWithRefChannel: String = "",
    vlcFrameCount: Int = 0,
    onSaveVlcFrames: (frames: List<Pair<Long, Bitmap>>, detectedDurationMs: Long, preview: Bitmap?) -> Unit = { _, _, _ -> },
    onPickVideoUri: (Uri?) -> Unit,
    onClearVideo: () -> Unit,
    onAnalyzeVideo: (plannedTitle: String, targetNiche: String, spokenTranscript: String, usedChannelsRaw: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var copiedKey by remember { mutableStateOf<String?>(null) }
    var plannedTitle by remember(defaultTitle) { mutableStateOf(defaultTitle) }
    var targetNiche by remember(defaultNiche) { mutableStateOf(defaultNiche) }
    var spokenTranscript by remember { mutableStateOf("") }
    var usedChannelsRaw by remember { mutableStateOf("") }
    val suggestedRefHandle = remember(compareWithRefChannel) {
        ChannelMentionHelper.suggestHandleFromChannelName(compareWithRefChannel)
    }
    val liveMentions = remember(usedChannelsRaw) {
        ChannelMentionHelper.parseMentions(usedChannelsRaw)
    }
    var showVlcDialog by remember { mutableStateOf(false) }
    var autoExtractVlcOnOpen by remember { mutableStateOf(false) }

    val videoFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> onPickVideoUri(uri) },
    )

    val isReading = uiState is UploadedVideoAuditUiState.ReadingMetadata
    val isAnalyzing = uiState is UploadedVideoAuditUiState.Analyzing
    val stageMessage = (uiState as? UploadedVideoAuditUiState.Analyzing)?.stageMessage.orEmpty()
    val report = (uiState as? UploadedVideoAuditUiState.Success)?.report

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.5.dp, SignalCyan.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
            .testTag("uploaded_video_audit_card"),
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
                        .background(SignalCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = null,
                        tint = SignalCyan,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Subir Meu Vídeo para a IA Analisar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (compareWithRefLabel.isNotBlank()) {
                            "A IA assiste ao seu arquivo e compara com \"$compareWithRefLabel\"."
                        } else {
                            "Escolha qualquer vídeo do celular (MP4, MOV, MKV, AVI, WebM, TS, FLV, WMV). Até 14 MB a IA lê o arquivo direto; acima disso extrai 12 frames reais."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Pick / Selected video preview
            if (metadata == null) {
                Surface(
                    onClick = {
                        videoFileLauncher.launch(arrayOf("*/*"))
                    },
                    enabled = !isReading,
                    shape = RoundedCornerShape(16.dp),
                    color = SignalCyan.copy(alpha = 0.08f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SignalCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .testTag("pick_uploaded_video_button"),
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
                                color = SignalCyan,
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.5.dp,
                            )
                            Text(
                                text = "Lendo dados do vídeo...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SignalCyan,
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.UploadFile,
                                contentDescription = null,
                                tint = SignalCyan,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = "Toque para escolher dos arquivos do telefone",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = WarmWhite,
                            )
                            Text(
                                text = "Abre qualquer pasta (Downloads, CapCut, VN, DCIM) • aceita também MKV, AVI, TS, FLV, WMV e arquivos que só abrem no VLC",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                // Real selected video card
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(88.dp)
                                    .aspectRatio(16f / 10f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Obsidian),
                                contentAlignment = Alignment.Center,
                            ) {
                                val thumb = metadata.previewThumbnail
                                if (thumb != null && !thumb.isRecycled) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = "Prévia de ${metadata.displayName}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.VideoLibrary,
                                        contentDescription = null,
                                        tint = SignalCyan,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = metadata.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${metadata.durationLabel} • ${metadata.resolutionLabel} • ${metadata.fileSizeLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = metadata.aspectLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalCyan,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            IconButton(
                                onClick = onClearVideo,
                                enabled = !isAnalyzing,
                                modifier = Modifier.testTag("clear_uploaded_video_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remover vídeo",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (metadata.metadataDecoded) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (metadata.hasAudio) {
                                        SignalMint.copy(alpha = 0.14f)
                                    } else {
                                        SignalCoral.copy(alpha = 0.16f)
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (metadata.hasAudio) Icons.Rounded.GraphicEq else Icons.Rounded.VolumeOff,
                                            contentDescription = null,
                                            tint = if (metadata.hasAudio) SignalMint else SignalCoral,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = if (metadata.hasAudio) "Com áudio" else "Sem áudio!",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (metadata.hasAudio) SignalMint else SignalCoral,
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SignalCyan.copy(alpha = 0.14f),
                            ) {
                                Text(
                                    text = if (metadata.usesFullVideoMode) {
                                        "Modo: Arquivo direto p/ IA"
                                    } else {
                                        "Modo: 12 frames reais (> 14 MB)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SignalCyan,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }

                            if (metadata.formatBadgeLabel.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (metadata.metadataDecoded) {
                                        SignalAmber.copy(alpha = 0.14f)
                                    } else {
                                        SignalCoral.copy(alpha = 0.18f)
                                    },
                                ) {
                                    Text(
                                        text = metadata.formatBadgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (metadata.metadataDecoded) SignalAmber else SignalCoral,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            if (metadata.decodedByVlc || vlcFrameCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = SignalMint.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = if (vlcFrameCount > 0) {
                                            "✓ $vlcFrameCount frames via VLC prontos"
                                        } else {
                                            "Motor VLC ativo"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SignalMint,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }

                        if (metadata.compatibilityNote.isNotBlank() || !metadata.metadataDecoded) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SignalAmber.copy(alpha = 0.11f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, SignalAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "Motor VLC embutido pronto para abrir este arquivo",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = SignalAmber,
                                    )
                                    Text(
                                        text = metadata.compatibilityNote.ifBlank {
                                            "Use o botão abaixo para assistir e extrair os 12 frames reais direto pelo motor do VLC — sem precisar converter!"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    autoExtractVlcOnOpen = false
                                    showVlcDialog = true
                                },
                                enabled = !isAnalyzing,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_vlc_player_button"),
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
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Abrir no VLC",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    autoExtractVlcOnOpen = true
                                    showVlcDialog = true
                                },
                                enabled = !isAnalyzing,
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(48.dp)
                                    .testTag("extract_vlc_frames_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = if (vlcFrameCount > 0) "Recapturar 12 frames" else "Extrair 12 frames VLC",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                videoFileLauncher.launch(arrayOf("*/*"))
                            },
                            enabled = !isAnalyzing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Trocar vídeo (qualquer formato)")
                        }
                    }
                }

                // Optional context inputs
                OutlinedTextField(
                    value = plannedTitle,
                    onValueChange = { plannedTitle = it },
                    label = { Text("Título que você pretende usar (opcional)") },
                    placeholder = { Text("Ex.: O Mistério que Ninguém Explicou no Brasil") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("uploaded_video_title_input"),
                    shape = RoundedCornerShape(14.dp),
                )

                OutlinedTextField(
                    value = targetNiche,
                    onValueChange = { targetNiche = it },
                    label = { Text("Nicho / objetivo (opcional)") },
                    placeholder = { Text("Ex.: Histórias & Mistérios • Canal novo") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("uploaded_video_niche_input"),
                    shape = RoundedCornerShape(14.dp),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NewFeatureBadge(label = "NOVO", color = SignalCyan)
                    Text(
                        text = "Campo opcional de fala / roteiro para vídeos > 14 MB",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCyan,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                OutlinedTextField(
                    value = spokenTranscript,
                    onValueChange = { spokenTranscript = it },
                    label = {
                        Text(
                            if (metadata.usesFullVideoMode) {
                                "Fala / roteiro (opcional)"
                            } else {
                                "Cole sua fala dos primeiros 30–60s (recomendado > 14 MB)"
                            }
                        )
                    },
                    placeholder = {
                        Text(
                            if (metadata.usesFullVideoMode) {
                                "A IA já ouve o áudio, mas você pode reforçar o roteiro aqui"
                            } else {
                                "Como vídeos > 14 MB enviam 12 frames sem áudio, colar a fala deixa a análise exata!"
                            }
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("uploaded_video_transcript_input"),
                    shape = RoundedCornerShape(14.dp),
                )

                OutlinedTextField(
                    value = usedChannelsRaw,
                    onValueChange = { usedChannelsRaw = it },
                    label = { Text("Canais usados / mencionados com @ (entra na descrição)") },
                    placeholder = { Text("Ex.: @CanalFonte, @ArquivoX") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("uploaded_video_mentions_input"),
                    shape = RoundedCornerShape(14.dp),
                )

                if (suggestedRefHandle.isNotBlank() &&
                    liveMentions.none { it.equals(suggestedRefHandle, ignoreCase = true) }
                ) {
                    TextButton(
                        onClick = {
                            usedChannelsRaw = if (usedChannelsRaw.isBlank()) {
                                suggestedRefHandle
                            } else {
                                "${usedChannelsRaw.trim().trimEnd(',')}, $suggestedRefHandle"
                            }
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("uploaded_video_add_ref_mention_button"),
                    ) {
                        Text(
                            text = "+ Mencionar $suggestedRefHandle (confira o @ exato no YouTube)",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalCyan,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                // Analyze CTA
                Button(
                    onClick = {
                        onAnalyzeVideo(
                            plannedTitle.trim(),
                            targetNiche.trim(),
                            spokenTranscript.trim(),
                            usedChannelsRaw.trim(),
                        )
                    },
                    enabled = !isAnalyzing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("analyze_uploaded_video_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalCyan,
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
                            text = stageMessage.ifBlank { "Analisando vídeo..." },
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
                            text = if (report != null) "Reanalisar meu vídeo" else "Analisar vídeo agora",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (isAnalyzing && stageMessage.isNotBlank()) {
                Text(
                    text = stageMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalCyan,
                )
            }

            if (uiState is UploadedVideoAuditUiState.Error) {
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

            // Analysis Result
            if (report != null && report.isPopulated) {
                UploadedVideoReportBody(
                    report = report,
                    liveMentions = liveMentions,
                    copiedKey = copiedKey,
                    onCopy = { key, text ->
                        clipboard.setText(AnnotatedString(text))
                        copiedKey = key
                    },
                    onApplyTitle = { plannedTitle = it },
                )
            }
        }
    }

    if (showVlcDialog && metadata != null) {
        VlcVideoPlayerDialog(
            metadata = metadata,
            autoExtractFramesOnOpen = autoExtractVlcOnOpen,
            onDismiss = { showVlcDialog = false },
            onFramesExtracted = { frames, detectedDurationMs, preview ->
                onSaveVlcFrames(
                    frames.map { it.timeMs to it.bitmap },
                    detectedDurationMs,
                    preview,
                )
            },
        )
    }
}

@Composable
private fun UploadedVideoReportBody(
    report: UploadedVideoAuditReport,
    liveMentions: List<String>,
    copiedKey: String?,
    onCopy: (key: String, text: String) -> Unit,
    onApplyTitle: (String) -> Unit,
) {
    val verdictAccent = uploadedVerdictColor(report.verdictLabel, report.viralChancePercent)
    val checklistChecked = remember(report.generatedAtMillis) {
        mutableStateMapOf<Int, Boolean>()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Hero probability card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = verdictAccent.copy(alpha = 0.12f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, verdictAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .testTag("uploaded_video_result_hero"),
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
                Text(
                    text = "Análise real via: ${report.analysisModeLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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

        // Go / No-Go publish decision banner
        val decisionColor = when {
            report.isReadyToPost -> SignalMint
            report.isQuickTweak -> SignalAmber
            else -> SignalCoral
        }
        val decisionIcon = when {
            report.isReadyToPost -> Icons.Rounded.CheckCircle
            report.isQuickTweak -> Icons.Rounded.Schedule
            else -> Icons.Rounded.WarningAmber
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = decisionColor.copy(alpha = 0.14f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, decisionColor.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                .testTag("uploaded_video_decision_banner"),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = decisionIcon,
                        contentDescription = null,
                        tint = decisionColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = report.publishDecisionTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = decisionColor,
                    )
                }
                Text(
                    text = report.publishDecisionSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (report.fromCache) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.testTag("uploaded_video_stable_badge"),
                    ) {
                        Text(
                            text = "Resultado estável (mesmo vídeo = mesma nota)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = SignalMint,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Ready-to-paste YouTube Studio description with @ channel mentions
        val readyYoutubeDesc = remember(report, liveMentions) {
            report.formattedYoutubeDescription(extraMentions = liveMentions)
        }
        if (readyYoutubeDesc.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SignalCyan.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .testTag("uploaded_video_ready_description_card"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Descrição pronta para o YouTube Studio (+ @menções)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = SignalCyan,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        NewFeatureBadge(color = SignalMint)
                    }
                    Text(
                        text = readyYoutubeDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(
                        onClick = { onCopy("up_desc", readyYoutubeDesc) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("uploaded_audit_copy_desc_button"),
                    ) {
                        Icon(
                            imageVector = if (copiedKey == "up_desc") Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = if (copiedKey == "up_desc") SignalMint else SignalCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (copiedKey == "up_desc") "Descrição copiada!" else "Copiar descrição pronta",
                            color = if (copiedKey == "up_desc") SignalMint else SignalCyan,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        // Comma-separated YouTube Studio tags
        val commaTags = remember(report.videoTags) { report.commaSeparatedTags }
        if (commaTags.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SignalMint.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .testTag("uploaded_video_tags_card"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Tags separadas por vírgula",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = SignalMint,
                        )
                        Text(
                            text = "${commaTags.length}/500",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = commaTags,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(
                        onClick = { onCopy("up_tags", commaTags) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("uploaded_audit_copy_tags_button"),
                    ) {
                        Icon(
                            imageVector = if (copiedKey == "up_tags") Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = if (copiedKey == "up_tags") SignalMint else SignalCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (copiedKey == "up_tags") "Tags copiadas!" else "Copiar tags (com vírgula)",
                            color = if (copiedKey == "up_tags") SignalMint else SignalCyan,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        // Complete AI Correction Prompt (.md)
        val correctionMarkdown = remember(report) { report.toCorrectionPromptMarkdown() }
        val correctionFileName = remember(report.fileName) {
            MarkdownExportHelper.safeFileName("CORRECAO_VIDEO", report.fileName)
        }
        CorrectionMarkdownActionCard(
            title = "Prompt de Correção para IA (.md)",
            subtitle = "Inclui tudo o que mudar, timestamp, como executar no editor e pedido pronto para Claude/ChatGPT/Gemini.",
            fileName = correctionFileName,
            markdown = correctionMarkdown,
            testTagPrefix = "uploaded_audit",
        )

        // What AI saw / heard
        if (report.detectedTopic.isNotBlank() || report.hookObservation.isNotBlank()) {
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
                            tint = SignalCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "O que a IA identificou no seu vídeo",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = SignalCyan,
                        )
                    }
                    if (report.detectedTopic.isNotBlank()) {
                        Text(
                            text = "Tema detectado: ${report.detectedTopic}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (report.hookObservation.isNotBlank()) {
                        Text(
                            text = "Primeiros 0–15s: ${report.hookObservation}",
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
                    text = "Nota por Pilar do Vídeo",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VideoScoreBar(label = "Gancho 0–15s", score = report.hookScore, modifier = Modifier.weight(1f))
                    VideoScoreBar(label = "Ritmo & Edição", score = report.pacingScore, modifier = Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VideoScoreBar(label = "Visual & Áudio", score = report.visualAudioScore, modifier = Modifier.weight(1f))
                    VideoScoreBar(label = "Clareza", score = report.promiseClarityScore, modifier = Modifier.weight(1f))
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
                            text = "Pontos fortes reais",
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

        // Timestamped fixes
        if (report.timestampedFixes.isNotEmpty()) {
            val fixesHeaderColor = when {
                report.isReadyToPost -> SignalMint
                report.isQuickTweak -> SignalAmber
                else -> SignalCoral
            }
            val fixesHeaderLabel = when {
                report.isReadyToPost -> "Ajustes opcionais (não precisa refazer tudo!)"
                report.isQuickTweak -> "Ajustes rápidos (sem refazer o vídeo inteiro)"
                else -> "O que corrigir antes de postar (por minuto/segundo)"
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = fixesHeaderColor,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = fixesHeaderLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            report.timestampedFixes.forEach { fix ->
                TimestampFixItemCard(fix = fix)
            }
        }

        // Copyable improved title & hook
        if (report.improvedTitleSuggestion.isNotBlank()) {
            UploadedCopyBox(
                label = "Título melhorado sugerido",
                content = report.improvedTitleSuggestion,
                accent = SignalCyan,
                copied = copiedKey == "up_title",
                onCopy = { onCopy("up_title", report.improvedTitleSuggestion) },
                onApply = { onApplyTitle(report.improvedTitleSuggestion) },
            )
        }
        if (report.improvedHookSuggestion.isNotBlank()) {
            UploadedCopyBox(
                label = "Abertura (0–15s) melhorada sugerida",
                content = report.improvedHookSuggestion,
                accent = SignalMint,
                copied = copiedKey == "up_hook",
                onCopy = { onCopy("up_hook", report.improvedHookSuggestion) },
                onApply = null,
            )
        }

        // Final checklist
        if (report.publishChecklist.isNotEmpty()) {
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
                        text = "Checklist antes de subir no YouTube",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    report.publishChecklist.forEachIndexed { idx, item ->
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
private fun VideoScoreBar(label: String, score: Int, modifier: Modifier = Modifier) {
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
private fun TimestampFixItemCard(fix: VideoTimestampFix) {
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
            .border(1.dp, pColor.copy(alpha = 0.42f), RoundedCornerShape(14.dp)),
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
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Text(
                            text = fix.timestamp,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = WarmWhite,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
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
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun UploadedCopyBox(
    label: String,
    content: String,
    accent: Color,
    copied: Boolean,
    onCopy: () -> Unit,
    onApply: (() -> Unit)?,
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
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
                if (onApply != null) {
                    TextButton(
                        onClick = onApply,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text(
                            text = "Usar como título",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

private fun uploadedVerdictColor(label: String, percent: Int): Color {
    val norm = label.lowercase()
    return when {
        norm.contains("alto") || percent >= 68 -> SignalMint
        norm.contains("bom") || percent >= 48 -> SignalCyan
        norm.contains("arriscado") || percent >= 30 -> SignalAmber
        else -> SignalCoral
    }
}
