package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.Formatters
import com.example.data.model.RecreationRankingResult
import com.example.data.model.RecreationScoreCalculator
import com.example.data.model.ViralVideo
import com.example.ui.RecreationRankUiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecreationWinnerCard(
    videos: List<ViralVideo>,
    rankState: RecreationRankUiState,
    currentPoolLabel: String,
    onCalculateClick: () -> Unit,
    onWatchVideo: (ViralVideo) -> Unit,
    onAnalyzeWithAngle: (ViralVideo, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var copiedLabel by remember { mutableStateOf<String?>(null) }
    var showContenders by remember { mutableStateOf(false) }

    val videosById = remember(videos) { videos.associateBy { it.videoId } }
    val instantTop = remember(videos) {
        videos.maxByOrNull { RecreationScoreCalculator.calculate(it) }
    }
    val instantScore = instantTop?.let(RecreationScoreCalculator::calculate) ?: 0

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    colors = listOf(SignalMint.copy(alpha = 0.78f), SignalCyan.copy(alpha = 0.65f))
                ),
                shape = RoundedCornerShape(22.dp),
            )
            .testTag("recreation_winner_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SignalMint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = SignalMint,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Qual recriar agora?",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = WarmWhite,
                    )
                    Text(
                        text = "Elege o vídeo com maior chance de viralizar e o ângulo vencedor",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Instant mathematical preview before AI verdict is run
            if (rankState is RecreationRankUiState.Idle && instantTop != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Obsidian.copy(alpha = 0.55f))
                        .border(1.dp, SignalMint.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AsyncImage(
                        model = instantTop.thumbnailUrl,
                        contentDescription = "Pré-candidato #1",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(84.dp)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        SignalBadge(
                            text = "Pré-ranking: $instantScore% chance",
                            color = SignalMint,
                        )
                        Text(
                            text = instantTop.title,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = WarmWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Action button when Idle / Error
            when (rankState) {
                is RecreationRankUiState.Idle -> {
                    Button(
                        onClick = onCalculateClick,
                        enabled = videos.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("calculate_winner_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalMint,
                            contentColor = Obsidian,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Descobrir #1 e ângulo vencedor",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
                    }
                }

                is RecreationRankUiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SignalMint.copy(alpha = 0.08f))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            color = SignalMint,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Comparando outliers, velocidade e países para eleger o #1 e o ângulo ideal…",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmWhite,
                        )
                    }
                }

                is RecreationRankUiState.Error -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = rankState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = SignalCoral,
                        )
                        OutlinedButton(
                            onClick = onCalculateClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tentar novamente")
                        }
                    }
                }

                is RecreationRankUiState.Success -> {
                    val result = rankState.result
                    val winnerVideo = videosById[result.winnerVideoId]
                    val staleFilter = result.evaluatedPoolLabel != currentPoolLabel

                    WinnerResultContent(
                        result = result,
                        winnerVideo = winnerVideo,
                        videosById = videosById,
                        staleFilter = staleFilter,
                        showContenders = showContenders,
                        copiedLabel = copiedLabel,
                        onToggleContenders = { showContenders = !showContenders },
                        onCopy = { label, text ->
                            clipboard.setText(AnnotatedString(text))
                            copiedLabel = label
                        },
                        onRecalculate = onCalculateClick,
                        onWatchVideo = onWatchVideo,
                        onAnalyzeWithAngle = onAnalyzeWithAngle,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WinnerResultContent(
    result: RecreationRankingResult,
    winnerVideo: ViralVideo?,
    videosById: Map<String, ViralVideo>,
    staleFilter: Boolean,
    showContenders: Boolean,
    copiedLabel: String?,
    onToggleContenders: () -> Unit,
    onCopy: (String, String) -> Unit,
    onRecalculate: () -> Unit,
    onWatchVideo: (ViralVideo) -> Unit,
    onAnalyzeWithAngle: (ViralVideo, String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Stale filter hint
        if (staleFilter) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SignalAmber.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Ranking do filtro anterior",
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalAmber,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Recalcular",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = WarmWhite,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onRecalculate)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        // #1 Champion Highlight
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Obsidian.copy(alpha = 0.72f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, SignalMint.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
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
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        SignalBadge(text = "🏆 #1 RECOMENDADO", color = SignalMint)
                        SignalBadge(text = "Esforço: ${result.effortLevel}", color = SignalCyan)
                    }
                    Text(
                        text = "${result.winnerChancePercent}%",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = SignalMint,
                    )
                }

                LinearProgressIndicator(
                    progress = { (result.winnerChancePercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    color = SignalMint,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                )

                if (winnerVideo != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(104.dp)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onWatchVideo(winnerVideo) },
                        ) {
                            AsyncImage(
                                model = winnerVideo.highResThumbnailUrl.ifBlank { winnerVideo.thumbnailUrl },
                                contentDescription = winnerVideo.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.28f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Assistir vencedor",
                                    tint = WarmWhite,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = winnerVideo.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = WarmWhite,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "🌍 ${winnerVideo.effectiveCountryName} • ${Formatters.compactNumber(winnerVideo.viewCount)} views" +
                                    if (winnerVideo.outlierRatio > 0.0) " • ${Formatters.formatMultiplier(winnerVideo.outlierRatio)}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Text(
                    text = result.winnerHeadline,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = WarmWhite,
                )
                if (result.whyWinnerBeatsOthers.isNotBlank()) {
                    Text(
                        text = result.whyWinnerBeatsOthers,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                // Winning Viral Angle Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SignalCyan.copy(alpha = 0.09f))
                        .border(1.dp, SignalCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = SignalCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "ÂNGULO VENCEDOR: ${result.winningAngleName}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = SignalCyan,
                        )
                    }
                    Text(
                        text = result.winningAnglePitch,
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmWhite,
                    )
                    if (result.readyTitlePt.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Obsidian.copy(alpha = 0.7f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (copiedLabel == "title") "Título copiado!" else "Título pronto (PT-BR)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (copiedLabel == "title") SignalMint else SignalAmber,
                                )
                                Text(
                                    text = result.readyTitlePt,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = WarmWhite,
                                )
                            }
                            IconButton(
                                onClick = { onCopy("title", result.readyTitlePt) },
                                modifier = Modifier.testTag("winner_copy_title_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copiar título vencedor",
                                    tint = SignalCyan,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    if (result.first15SecHook.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Obsidian.copy(alpha = 0.7f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (copiedLabel == "hook") "Gancho copiado!" else "Gancho dos primeiros 15s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (copiedLabel == "hook") SignalMint else SignalCoral,
                                )
                                Text(
                                    text = result.first15SecHook,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarmWhite,
                                )
                            }
                            IconButton(
                                onClick = { onCopy("hook", result.first15SecHook) },
                                modifier = Modifier.testTag("winner_copy_hook_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copiar gancho",
                                    tint = SignalCoral,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                // Actions
                if (winnerVideo != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onWatchVideo(winnerVideo) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("winner_watch_btn"),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = SignalMint,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Assistir", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                val angleSeed = "${result.winningAngleName}: ${result.readyTitlePt}".trim()
                                onAnalyzeWithAngle(winnerVideo, angleSeed)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("winner_build_plan_btn"),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SignalCoral,
                                contentColor = WarmWhite,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Autópsia + Plano",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }
        }

        // Toggle Top 5 Contenders
        if (result.contenders.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onToggleContenders,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("winner_toggle_top5_btn"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = if (showContenders) "Ocultar Top ${result.contenders.size}" else "Ver Top ${result.contenders.size} + ângulos",
                        maxLines = 1,
                    )
                }
                IconButton(
                    onClick = onRecalculate,
                    modifier = Modifier
                        .size(48.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .testTag("winner_recalculate_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Recalcular ranking",
                        tint = SignalMint,
                    )
                }
            }
        }

        AnimatedVisibility(visible = showContenders) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                result.contenders.drop(1).forEach { c ->
                    val vid = videosById[c.videoId]
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .clickable(enabled = vid != null) {
                                if (vid != null) {
                                    onAnalyzeWithAngle(vid, "${c.viralAngleName}: ${c.readyTitlePt}")
                                }
                            },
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
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    SignalBadge(text = "#${c.rank}", color = SignalAmber)
                                    Text(
                                        text = c.viralAngleName,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = SignalCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = "${c.chancePercent}%",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = SignalMint,
                                )
                            }
                            if (c.readyTitlePt.isNotBlank()) {
                                Text(
                                    text = c.readyTitlePt,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = WarmWhite,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (c.oneLineReason.isNotBlank()) {
                                Text(
                                    text = c.oneLineReason,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
