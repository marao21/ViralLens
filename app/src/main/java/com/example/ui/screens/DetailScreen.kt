package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ChannelBrandKit
import com.example.data.model.ChatMessage
import com.example.data.model.EmotionalTrigger
import com.example.data.model.Formatters
import com.example.data.model.UploadedThumbnailMetadata
import com.example.data.model.UploadedVideoMetadata
import com.example.data.model.ViralAnalysis
import com.example.data.model.ViralVideo
import com.example.ui.AnalysisUiState
import com.example.ui.AnglePivotUiState
import com.example.ui.BrazilAdaptUiState
import com.example.ui.CoverStudioUiState
import com.example.ui.CtrEvalUiState
import com.example.ui.DeepIntelUiState
import com.example.ui.PrePublishAuditUiState
import com.example.ui.ProductionProjectUiState
import com.example.ui.PublishKitUiState
import com.example.ui.ThumbnailAuditUiState
import com.example.ui.UploadedVideoAuditUiState
import com.example.ui.components.AnglePivotSection
import com.example.ui.components.BrazilBlueprintSection
import com.example.ui.components.CoverStudioSection
import com.example.ui.components.CtrFeedSimulatorSection
import com.example.ui.components.DeepIntelligenceSection
import com.example.ui.components.EmbeddedYouTubePlayer
import com.example.ui.components.InAppVideoPlayerDialog
import com.example.ui.components.MetricChipBox
import com.example.ui.components.PrePublishAuditSection
import com.example.ui.components.ProductionProjectSection
import com.example.ui.components.PublishKitSection
import com.example.ui.components.SignalBadge
import com.example.ui.components.ThumbnailAuditCard
import com.example.ui.components.UploadedVideoAuditCard
import com.example.ui.components.ViralRadarChart
import com.example.ui.components.ViralScoreGauge
import com.example.ui.components.scoreAccentColor
import kotlinx.coroutines.launch
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@Composable
fun DetailScreen(
    analysisState: AnalysisUiState,
    chatMessages: List<ChatMessage>,
    isChatSending: Boolean,
    anglePivotInput: String,
    anglePivotState: AnglePivotUiState,
    brazilNicheInput: String,
    brazilAdaptState: BrazilAdaptUiState,
    deepIntelState: DeepIntelUiState,
    ctrTitleInput: String,
    ctrEvalState: CtrEvalUiState,
    characterRefBitmap: Bitmap?,
    characterDescription: String,
    coverHeadlineInput: String,
    generatedCoverBitmap: Bitmap?,
    coverStudioState: CoverStudioUiState,
    productionProjectState: ProductionProjectUiState,
    prePublishAuditState: PrePublishAuditUiState,
    uploadedVideoMetadata: UploadedVideoMetadata?,
    uploadedVideoAuditState: UploadedVideoAuditUiState,
    vlcFrameCount: Int,
    onSaveVlcFrames: (frames: List<Pair<Long, Bitmap>>, detectedDurationMs: Long, preview: Bitmap?) -> Unit,
    uploadedThumbnailMetadata: UploadedThumbnailMetadata?,
    thumbnailAuditState: ThumbnailAuditUiState,
    channelBrandKit: ChannelBrandKit,
    publishKitState: PublishKitUiState,
    onBack: () -> Unit,
    onReanalyze: (ViralVideo) -> Unit,
    onSendQuestion: (String) -> Unit,
    onAngleInputChange: (String) -> Unit,
    onGenerateAnglePlan: (String) -> Unit,
    onBrazilNicheInputChange: (String) -> Unit,
    onAdaptBrazilBlueprint: (String) -> Unit,
    onRunDeepIntelligence: () -> Unit,
    onCtrTitleChange: (String) -> Unit,
    onEvaluateCtr: (String) -> Unit,
    onPickCharacterUri: (Uri?) -> Unit,
    onClearCharacterPhoto: () -> Unit,
    onCharacterDescriptionChange: (String) -> Unit,
    onCoverHeadlineChange: (String) -> Unit,
    onGenerateCover: () -> Unit,
    onGenerateProductionProject: () -> Unit,
    onGeneratePublishKit: (sourceChannelsRaw: String) -> Unit,
    onRunPrePublishAudit: (String, String, String, String, String) -> Unit,
    onPickUploadedVideoUri: (Uri?) -> Unit,
    onClearUploadedVideo: () -> Unit,
    onAnalyzeUploadedVideo: (plannedTitle: String, targetNiche: String, spokenTranscript: String, usedChannelsRaw: String) -> Unit,
    onPickThumbnailAuditUri: (Uri?) -> Unit,
    onClearThumbnailAudit: () -> Unit,
    onAnalyzeThumbnailAudit: (videoTitle: String, targetNiche: String) -> Unit,
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var chatInput by remember { mutableStateOf("") }
    var isPlayingInApp by remember { mutableStateOf(false) }
    var dialogVideo by remember { mutableStateOf<ViralVideo?>(null) }

    BackHandler(enabled = isPlayingInApp) {
        isPlayingInApp = false
    }

    val activeVideo = when (analysisState) {
        is AnalysisUiState.Loading -> analysisState.video
        is AnalysisUiState.Success -> analysisState.video
        is AnalysisUiState.Error -> analysisState.video
        AnalysisUiState.Idle -> null
    }

    val quickPrompts = remember {
        listOf(
            "Me dê mais 3 variações de ângulo para viralizar",
            "Crie 3 títulos usando essa mesma fórmula",
            "Escreva o gancho dos primeiros 15 segundos",
            "Qual seria a thumbnail ideal para replicar?",
            "Como adaptar isso sem parecer cópia?",
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        if (activeVideo == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Selecione um vídeo para ver a autópsia completa.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onBack) { Text("Voltar") }
            }
            return@Box
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Pinned in-app YouTube player so user can watch while reading the autopsy below
            if (isPlayingInApp) {
                Surface(
                    color = Obsidian,
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { isPlayingInApp = false },
                                modifier = Modifier.testTag("detail_close_player_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Fechar player de vídeo",
                                    tint = WarmWhite,
                                )
                            }
                            Text(
                                text = "Assistindo no ViralLens",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = WarmWhite,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(activeVideo.youtubeUrl))
                                    runCatching { context.startActivity(intent) }
                                },
                                modifier = Modifier.testTag("detail_player_open_yt_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInNew,
                                    contentDescription = stringResource(R.string.detail_open_yt),
                                    tint = WarmWhite,
                                )
                            }
                        }
                        EmbeddedYouTubePlayer(
                            videoId = activeVideo.videoId,
                            autoplay = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f),
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Hero Thumbnail with overlay top bar
                item(key = "hero_thumb") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 10f)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        AsyncImage(
                            model = activeVideo.highResThumbnailUrl.ifBlank { activeVideo.thumbnailUrl },
                            contentDescription = "Thumbnail de ${activeVideo.title}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Obsidian.copy(alpha = 0.78f),
                                            Color.Transparent,
                                            Obsidian.copy(alpha = 0.96f),
                                        )
                                    )
                                )
                        )

                        // Center Play button to watch right inside ViralLens
                        if (!isPlayingInApp) {
                            Surface(
                                onClick = { isPlayingInApp = true },
                                shape = CircleShape,
                                color = SignalCoral.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .border(2.dp, WarmWhite.copy(alpha = 0.9f), CircleShape)
                                    .testTag("detail_play_in_app_button"),
                            ) {
                                Box(
                                    modifier = Modifier.size(62.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Assistir vídeo dentro do app",
                                        tint = WarmWhite,
                                        modifier = Modifier.size(36.dp),
                                    )
                                }
                            }
                        }

                    // Top Navigation Overlay
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Obsidian.copy(alpha = 0.68f),
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("detail_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.detail_back_cd),
                                    tint = WarmWhite,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (analysisState is AnalysisUiState.Success) {
                                Surface(
                                    shape = CircleShape,
                                    color = Obsidian.copy(alpha = 0.68f),
                                ) {
                                    IconButton(
                                        onClick = {
                                            shareReport(context, analysisState.video, analysisState.analysis)
                                        },
                                        modifier = Modifier.testTag("detail_share_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = stringResource(R.string.detail_share_cd),
                                            tint = WarmWhite,
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = Obsidian.copy(alpha = 0.68f),
                            ) {
                                IconButton(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(activeVideo.youtubeUrl))
                                        runCatching { context.startActivity(intent) }
                                    },
                                    modifier = Modifier.testTag("detail_open_youtube_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInNew,
                                        contentDescription = stringResource(R.string.detail_open_yt),
                                        tint = WarmWhite,
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Title overlay inside hero
                    val originCountryLabel = (analysisState as? AnalysisUiState.Success)
                        ?.analysis?.originCountry?.takeIf(String::isNotBlank)
                        ?: activeVideo.effectiveCountryName
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SignalBadge(
                                text = "🌍 $originCountryLabel",
                                color = SignalMint,
                            )
                            SignalBadge(
                                text = (analysisState as? AnalysisUiState.Success)?.analysis?.detectedNiche
                                    ?: activeVideo.nicheLabel,
                                color = SignalAmber,
                            )
                        }
                        Text(
                            text = activeVideo.title,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = WarmWhite,
                        )
                        Text(
                            text = buildString {
                                append(activeVideo.channelTitle)
                                val rel = Formatters.relativeTimePt(activeVideo.publishedAtIso)
                                if (rel.isNotBlank()) append(" • $rel")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Metrics Row (real numbers when present)
            if (activeVideo.viewCount > 0L || activeVideo.hasSubscriberCount) {
                item(key = "metrics_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (activeVideo.viewCount > 0L) {
                            MetricChipBox(
                                label = stringResource(R.string.detail_metric_views),
                                value = Formatters.compactNumber(activeVideo.viewCount),
                                accent = WarmWhite,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (activeVideo.hasSubscriberCount) {
                            MetricChipBox(
                                label = "Inscritos",
                                value = Formatters.compactNumber(activeVideo.subscriberCount),
                                accent = SignalMint,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (activeVideo.outlierRatio > 0.0) {
                            MetricChipBox(
                                label = "Outlier",
                                value = Formatters.formatMultiplier(activeVideo.outlierRatio),
                                accent = SignalCoral,
                                modifier = Modifier.weight(1f),
                            )
                        } else if (activeVideo.likeCount > 0L) {
                            MetricChipBox(
                                label = stringResource(R.string.detail_metric_likes),
                                value = Formatters.compactNumber(activeVideo.likeCount),
                                accent = SignalCoral,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (activeVideo.engagementRatePercent > 0.0) {
                            MetricChipBox(
                                label = stringResource(R.string.detail_metric_engagement),
                                value = Formatters.percent(activeVideo.engagementRatePercent),
                                accent = SignalCyan,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            when (analysisState) {
                is AnalysisUiState.Loading -> {
                    item(key = "loading_card") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .border(1.dp, SignalCoral.copy(alpha = 0.35f), RoundedCornerShape(22.dp)),
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = SignalCoral,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(44.dp),
                                )
                                Text(
                                    text = stringResource(R.string.detail_loading_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.detail_loading_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (analysisState.generatedChars > 0) {
                                    SignalBadge(
                                        text = "Escrevendo relatório • ${analysisState.generatedChars} caracteres",
                                        color = SignalAmber,
                                    )
                                }
                            }
                        }
                    }
                }

                is AnalysisUiState.Error -> {
                    item(key = "error_card") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .border(1.dp, SignalCoral.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
                            shape = RoundedCornerShape(20.dp),
                            color = SignalCoral.copy(alpha = 0.08f),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Não foi possível concluir a análise",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = SignalCoral,
                                )
                                Text(
                                    text = analysisState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Button(
                                    onClick = { onReanalyze(analysisState.video) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("detail_retry_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SignalCoral),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.explore_retry))
                                }
                            }
                        }
                    }
                }

                is AnalysisUiState.Success -> {
                    val analysis = analysisState.analysis
                    val scoreColor = scoreAccentColor(analysis.overallViralScore)

                    // Viral Score + Quote Card
                    item(key = "score_hero") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .border(1.dp, scoreColor.copy(alpha = 0.35f), RoundedCornerShape(22.dp)),
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    ViralScoreGauge(
                                        score = analysis.overallViralScore,
                                        size = 94.dp,
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.detail_viral_score_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = analysis.classification,
                                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                            color = scoreColor,
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { onReanalyze(analysisState.video) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("detail_reanalyze_button"),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.detail_reanalyze),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val v = analysisState.video
                                            val a = analysisState.analysis
                                            val targetIndex = 1 +
                                                (if (v.viewCount > 0L || v.hasSubscriberCount) 1 else 0) +
                                                4 +
                                                (if (a.subscriberFactorAnalysis.isNotBlank()) 1 else 0) +
                                                1 + // deep_intelligence section
                                                (if (a.emotionalTriggers.isNotEmpty()) 1 else 0) +
                                                4 +
                                                (if (a.replicablePlaybook.isNotEmpty()) 1 else 0) +
                                                (if (a.brazilBlueprint.isPopulated) 1 else 0)
                                            coroutineScope.launch {
                                                listState.animateScrollToItem(targetIndex)
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("detail_jump_angle_button"),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = SignalCyan,
                                            contentColor = Obsidian,
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SwapHoriz,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Novo ângulo",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                        )
                                    }
                                }

                                if (analysis.keyTakeawayQuote.isNotBlank()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(scoreColor.copy(alpha = 0.09f))
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.FormatQuote,
                                            contentDescription = null,
                                            tint = scoreColor,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = analysis.keyTakeawayQuote,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontStyle = FontStyle.Italic,
                                                fontWeight = FontWeight.Medium,
                                            ),
                                            color = WarmWhite,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 6-Pillar Radar Chart
                    item(key = "pillars") {
                        ForensicSectionCard(
                            title = stringResource(R.string.detail_section_pillars),
                            icon = Icons.Rounded.TrendingUp,
                            accent = SignalCoral,
                        ) {
                            ViralRadarChart(scores = analysis.scores)
                        }
                    }

                    // Executive Summary
                    item(key = "summary") {
                        ForensicSectionCard(
                            title = stringResource(R.string.detail_section_summary),
                            icon = Icons.Rounded.AutoAwesome,
                            accent = SignalAmber,
                        ) {
                            Text(
                                text = analysis.executiveSummary,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    // Channel Size vs True Virality Effect
                    if (analysis.subscriberFactorAnalysis.isNotBlank()) {
                        item(key = "subscriber_factor") {
                            ForensicSectionCard(
                                title = "Efeito tamanho do canal",
                                icon = Icons.Rounded.Bolt,
                                accent = SignalMint,
                            ) {
                                if (analysisState.video.hasSubscriberCount) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SignalBadge(
                                            text = "${analysisState.video.channelTier.label} • ${Formatters.compactNumber(analysisState.video.subscriberCount)} insc.",
                                            color = SignalMint,
                                        )
                                        if (analysisState.video.outlierRatio > 0.0) {
                                            SignalBadge(
                                                text = "${Formatters.formatMultiplier(analysisState.video.outlierRatio)} da base",
                                                color = SignalCoral,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                                Text(
                                    text = analysis.subscriberFactorAnalysis,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    // Deep Intelligence Pack: Real Outlier vs Median + Channel Spy + Comments + Blue Ocean BR
                    item(key = "deep_intelligence") {
                        DeepIntelligenceSection(
                            pack = analysis.deepIntelligence,
                            uiState = deepIntelState,
                            onRunInvestigation = onRunDeepIntelligence,
                            onWatchVideo = { target -> dialogVideo = target },
                        )
                    }

                    // Click Engineering: Thumbnail + Title + Synergy
                    item(key = "click_engineering") {
                        ForensicSectionCard(
                            title = stringResource(R.string.detail_section_click),
                            icon = Icons.Rounded.TouchApp,
                            accent = SignalCyan,
                        ) {
                            SubInsightBlock(
                                icon = Icons.Rounded.ImageSearch,
                                label = stringResource(R.string.detail_thumb_label),
                                body = analysis.thumbnailVisualAnalysis,
                                accent = SignalCyan,
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 10.dp),
                                color = MaterialTheme.colorScheme.outline,
                            )
                            SubInsightBlock(
                                icon = Icons.Rounded.Psychology,
                                label = stringResource(R.string.detail_title_label),
                                body = analysis.titlePsychology,
                                accent = SignalAmber,
                            )
                            if (analysis.clickSynergy.isNotBlank()) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    color = MaterialTheme.colorScheme.outline,
                                )
                                SubInsightBlock(
                                    icon = Icons.Rounded.Bolt,
                                    label = "Sinergia Título × Thumbnail",
                                    body = analysis.clickSynergy,
                                    accent = SignalCoral,
                                )
                            }
                        }
                    }

                    // Psychological Triggers
                    if (analysis.emotionalTriggers.isNotEmpty()) {
                        item(key = "triggers") {
                            ForensicSectionCard(
                                title = stringResource(R.string.detail_section_triggers),
                                icon = Icons.Rounded.Psychology,
                                accent = SignalCoral,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    analysis.emotionalTriggers.forEach { trigger ->
                                        TriggerRow(trigger = trigger)
                                    }
                                }
                            }
                        }
                    }

                    // Hook 30s & Retention
                    item(key = "hook") {
                        ForensicSectionCard(
                            title = stringResource(R.string.detail_section_hook),
                            icon = Icons.Rounded.Bolt,
                            accent = SignalAmber,
                        ) {
                            Text(
                                text = analysis.hookFirst30Seconds,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    item(key = "retention") {
                        ForensicSectionCard(
                            title = stringResource(R.string.detail_section_retention),
                            icon = Icons.Rounded.Timeline,
                            accent = SignalCyan,
                        ) {
                            Text(
                                text = analysis.retentionStructure,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    item(key = "algorithm") {
                        ForensicSectionCard(
                            title = stringResource(R.string.detail_section_algorithm),
                            icon = Icons.Rounded.TrendingUp,
                            accent = SignalMint,
                        ) {
                            Text(
                                text = analysis.algorithmSignals,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    item(key = "comments_share") {
                        ForensicSectionCard(
                            title = stringResource(R.string.detail_section_comments),
                            icon = Icons.Rounded.ChatBubbleOutline,
                            accent = SignalAmber,
                        ) {
                            Text(
                                text = analysis.commentAndShareDrivers,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    // Replicable Playbook
                    if (analysis.replicablePlaybook.isNotEmpty()) {
                        item(key = "playbook") {
                            ForensicSectionCard(
                                title = stringResource(R.string.detail_section_playbook),
                                icon = Icons.Rounded.RocketLaunch,
                                accent = SignalCoral,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    analysis.replicablePlaybook.forEach { step ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.surface)
                                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(SignalCoral.copy(alpha = 0.18f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = step.stepNumber.toString().padStart(2, '0'),
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = SignalCoral,
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = step.title,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = step.action,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Brazil Adaptation Blueprint for 0-Subscriber Channels (with adaptable & custom niches)
                    if (analysis.brazilBlueprint.isPopulated) {
                        item(key = "brazil_blueprint") {
                            val originLabel = analysis.originCountry.ifBlank { analysisState.video.effectiveCountryName }
                            BrazilBlueprintSection(
                                blueprint = analysis.brazilBlueprint,
                                originCountryLabel = originLabel,
                                nicheInput = brazilNicheInput,
                                uiState = brazilAdaptState,
                                onNicheInputChange = onBrazilNicheInputChange,
                                onAdaptForNiche = onAdaptBrazilBlueprint,
                            )
                        }
                    }

                    // Complete Angle-Pivot Masterplan Studio
                    item(key = "angle_pivot") {
                        AnglePivotSection(
                            plan = analysis.anglePivotPlan,
                            uiState = anglePivotState,
                            angleInput = anglePivotInput,
                            onAngleInputChange = onAngleInputChange,
                            onGeneratePlan = onGenerateAnglePlan,
                        )
                    }

                    // Pre-publication Feed Simulator & CTR Score
                    item(key = "ctr_simulator") {
                        val suggestedTitles = remember(
                            analysis.brazilBlueprint.zeroSubTitleSuggestions,
                            analysis.anglePivotPlan.titleOptions,
                        ) {
                            buildList {
                                addAll(analysis.brazilBlueprint.zeroSubTitleSuggestions)
                                addAll(analysis.anglePivotPlan.titleOptions.map { it.title })
                            }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                        }
                        CtrFeedSimulatorSection(
                            referenceVideo = analysisState.video,
                            competitors = analysis.deepIntelligence.brazilSaturation.competitors,
                            suggestedTitles = suggestedTitles,
                            titleInput = ctrTitleInput,
                            evaluation = analysis.lastCtrEvaluation,
                            uiState = ctrEvalState,
                            onTitleInputChange = onCtrTitleChange,
                            onEvaluateClick = onEvaluateCtr,
                            customThumbnailBitmap = generatedCoverBitmap,
                        )
                    }

                    // Custom 16:9 Cover Studio with user's own character
                    item(key = "cover_studio") {
                        CoverStudioSection(
                            video = analysisState.video,
                            analysis = analysis,
                            characterRefBitmap = characterRefBitmap,
                            characterDescription = characterDescription,
                            headlineInput = coverHeadlineInput,
                            generatedCoverBitmap = generatedCoverBitmap,
                            uiState = coverStudioState,
                            onPickCharacterUri = onPickCharacterUri,
                            onClearCharacterPhoto = onClearCharacterPhoto,
                            onCharacterDescriptionChange = onCharacterDescriptionChange,
                            onHeadlineChange = onCoverHeadlineChange,
                            onGenerateCover = onGenerateCover,
                        )
                    }

                    // Zero-Error Full AI Production Project (VIDEO.md)
                    item(key = "production_project") {
                        ProductionProjectSection(
                            video = analysisState.video,
                            analysis = analysis,
                            project = analysis.productionProject,
                            characterDescription = characterDescription,
                            uiState = productionProjectState,
                            onCharacterDescriptionChange = onCharacterDescriptionChange,
                            onGenerateProject = onGenerateProductionProject,
                        )
                    }

                    // Ready-to-Publish Kit + 3 Hooks + Open Loops + .SRT Captions
                    item(key = "publish_kit") {
                        PublishKitSection(
                            video = analysisState.video,
                            analysis = analysis,
                            pack = analysis.publishKit,
                            brandKit = channelBrandKit,
                            uiState = publishKitState,
                            onGenerateKit = onGeneratePublishKit,
                        )
                    }

                    // Pre-Publish Viral Audit (Honest Evaluation of Modified Video)
                    item(key = "pre_publish_audit") {
                        PrePublishAuditSection(
                            video = analysisState.video,
                            analysis = analysis,
                            report = analysis.prePublishAudit,
                            ctrTitleInput = ctrTitleInput,
                            coverHeadlineInput = coverHeadlineInput,
                            uiState = prePublishAuditState,
                            onRunAudit = onRunPrePublishAudit,
                        )
                    }

                    // Upload Real Video File to Compare Against This Viral Reference
                    item(key = "uploaded_video_audit") {
                        UploadedVideoAuditCard(
                            metadata = uploadedVideoMetadata,
                            uiState = uploadedVideoAuditState,
                            defaultTitle = ctrTitleInput.ifBlank {
                                analysis.productionProject.titleOptions.firstOrNull().orEmpty()
                            },
                            defaultNiche = analysis.detectedNiche.ifBlank { analysisState.video.nicheLabel },
                            compareWithRefLabel = analysisState.video.title,
                            compareWithRefChannel = analysisState.video.channelTitle,
                            vlcFrameCount = vlcFrameCount,
                            onSaveVlcFrames = onSaveVlcFrames,
                            onPickVideoUri = onPickUploadedVideoUri,
                            onClearVideo = onClearUploadedVideo,
                            onAnalyzeVideo = onAnalyzeUploadedVideo,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }

                    // Upload Real Thumbnail / Cover Image to Test CTR vs Viral Reference
                    item(key = "thumbnail_audit") {
                        ThumbnailAuditCard(
                            metadata = uploadedThumbnailMetadata,
                            uiState = thumbnailAuditState,
                            defaultTitle = ctrTitleInput.ifBlank {
                                analysis.productionProject.titleOptions.firstOrNull().orEmpty()
                            },
                            defaultNiche = analysis.detectedNiche.ifBlank { analysisState.video.nicheLabel },
                            compareWithRefLabel = analysisState.video.title,
                            onPickImageUri = onPickThumbnailAuditUri,
                            onClearImage = onClearThumbnailAudit,
                            onAnalyzeThumbnail = onAnalyzeThumbnailAudit,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }

                    // Saturation & Adaptation
                    item(key = "adaptation") {
                        ForensicSectionCard(
                            title = stringResource(R.string.detail_section_adaptation),
                            icon = Icons.Rounded.Shield,
                            accent = SignalMint,
                        ) {
                            Text(
                                text = analysis.saturationAndAdaptation,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (analysis.customNicheTip.isNotBlank()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = SignalMint.copy(alpha = 0.1f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, SignalMint.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "Adaptação estratégica",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SignalMint,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = analysis.customNicheTip,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = WarmWhite,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Follow-up Strategist Chat
                    item(key = "chat_section") {
                        ForensicSectionCard(
                            title = stringResource(R.string.detail_section_chat),
                            icon = Icons.Rounded.AutoAwesome,
                            accent = SignalCyan,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(quickPrompts) { prompt ->
                                        FilterChip(
                                            selected = false,
                                            onClick = { onSendQuestion(prompt) },
                                            label = {
                                                Text(
                                                    text = prompt,
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                            },
                                        )
                                    }
                                }

                                chatMessages.forEach { msg ->
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = if (msg.isUser) Alignment.CenterEnd else Alignment.CenterStart,
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (msg.isUser) {
                                                SignalCoral.copy(alpha = 0.22f)
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth(0.92f)
                                                .border(
                                                    1.dp,
                                                    if (msg.isUser) SignalCoral.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline,
                                                    RoundedCornerShape(16.dp),
                                                ),
                                        ) {
                                            Text(
                                                text = if (msg.text.isBlank() && msg.isStreaming) "Pensando…" else msg.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(12.dp),
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .navigationBarsPadding(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = chatInput,
                                        onValueChange = { chatInput = it },
                                        placeholder = { Text(stringResource(R.string.detail_chat_hint)) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("detail_chat_input"),
                                        shape = RoundedCornerShape(14.dp),
                                        maxLines = 3,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = SignalCyan,
                                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                        ),
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = if (chatInput.isNotBlank() && !isChatSending) SignalCyan else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    ) {
                                        IconButton(
                                            onClick = {
                                                val q = chatInput.trim()
                                                if (q.isNotEmpty() && !isChatSending) {
                                                    chatInput = ""
                                                    onSendQuestion(q)
                                                }
                                            },
                                            enabled = chatInput.isNotBlank() && !isChatSending,
                                            modifier = Modifier.testTag("detail_chat_send_button"),
                                        ) {
                                            if (isChatSending) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = Obsidian,
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                                    contentDescription = stringResource(R.string.detail_chat_send_cd),
                                                    tint = if (chatInput.isNotBlank()) Obsidian else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AnalysisUiState.Idle -> Unit
            }
        }
        }
    }

    dialogVideo?.let { target ->
        InAppVideoPlayerDialog(
            video = target,
            onDismiss = { dialogVideo = null },
            onAnalyzeClick = null,
        )
    }
}

@Composable
private fun ForensicSectionCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            content()
        }
    }
}

@Composable
private fun SubInsightBlock(
    icon: ImageVector,
    label: String,
    body: String,
    accent: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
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

@Composable
private fun TriggerRow(trigger: EmotionalTrigger) {
    val accent = scoreAccentColor(trigger.intensity)
    val progress by animateFloatAsState(
        targetValue = (trigger.intensity.coerceIn(0, 100) / 100f),
        animationSpec = tween(600),
        label = "trigger_bar",
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = trigger.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${trigger.intensity}%",
                style = MaterialTheme.typography.labelMedium,
                color = accent,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.outlineVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(accent),
            )
        }
        Text(
            text = trigger.explanation,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun shareReport(context: android.content.Context, video: ViralVideo, analysis: ViralAnalysis) {
    val text = buildString {
        appendLine("AUTÓPSIA VIRAL — ${video.title}")
        appendLine("Canal: ${video.channelTitle}")
        appendLine("País de origem: ${analysis.originCountry.ifBlank { video.effectiveCountryName }}")
        appendLine("Índice Viral: ${analysis.overallViralScore}/100 (${analysis.classification})")
        appendLine("Nicho: ${analysis.detectedNiche}")
        appendLine()
        appendLine("Resumo Executivo:")
        appendLine(analysis.executiveSummary)
        if (analysis.subscriberFactorAnalysis.isNotBlank()) {
            appendLine()
            appendLine("Efeito Tamanho do Canal:")
            appendLine(analysis.subscriberFactorAnalysis)
        }
        appendLine()
        appendLine("Frase-chave: \"${analysis.keyTakeawayQuote}\"")
        appendLine()
        appendLine("Playbook Replicável:")
        analysis.replicablePlaybook.forEach { step ->
            appendLine("${step.stepNumber}. ${step.title}: ${step.action}")
        }
        if (analysis.brazilBlueprint.isPopulated) {
            val bp = analysis.brazilBlueprint
            appendLine()
            appendLine("PLANO BRASIL — CANAL 0 INSCRITOS:")
            if (bp.targetNicheApplied.isNotBlank()) appendLine("Nicho adaptado: ${bp.targetNicheApplied}")
            if (bp.adaptableNiches.isNotEmpty()) appendLine("Nichos sugeridos: ${bp.adaptableNiches.joinToString(", ")}")
            if (bp.culturalBridge.isNotBlank()) appendLine("Adaptação: ${bp.culturalBridge}")
            if (bp.howToMakeItBetter.isNotEmpty()) {
                appendLine("Como superar o original:")
                bp.howToMakeItBetter.forEachIndexed { idx, item -> appendLine("${idx + 1}. $item") }
            }
            if (bp.zeroSubTitleSuggestions.isNotEmpty()) {
                appendLine("Títulos PT-BR:")
                bp.zeroSubTitleSuggestions.forEach { t -> appendLine("• $t") }
            }
            if (bp.zeroSubFirst15Seconds.isNotBlank()) appendLine("Gancho 15s: ${bp.zeroSubFirst15Seconds}")
            if (bp.zeroSubLaunchStrategy.isNotBlank()) appendLine("Lançamento: ${bp.zeroSubLaunchStrategy}")
        }
        if (analysis.anglePivotPlan.isPopulated) {
            val ap = analysis.anglePivotPlan
            appendLine()
            appendLine("MANUAL COMPLETO DE NOVO ÂNGULO:")
            if (ap.originalAngle.isNotBlank()) appendLine("Ângulo original: ${ap.originalAngle}")
            if (ap.newAngleName.isNotBlank()) appendLine("Novo ângulo: ${ap.newAngleName}")
            if (ap.whyNewAngleWins.isNotBlank()) appendLine("Por que vence: ${ap.whyNewAngleWins}")
            if (ap.whatToKeep.isNotEmpty()) {
                appendLine("Manter:")
                ap.whatToKeep.forEach { appendLine("• $it") }
            }
            if (ap.whatToChange.isNotEmpty()) {
                appendLine("Mudar:")
                ap.whatToChange.forEach { appendLine("• $it") }
            }
            if (ap.titleOptions.isNotEmpty()) {
                appendLine("Títulos prontos:")
                ap.titleOptions.forEach { appendLine("• ${it.title} (${it.clickLogic})") }
            }
            if (ap.thumbnailMasterplan.isNotBlank()) appendLine("Thumbnail: ${ap.thumbnailMasterplan}")
            if (ap.scriptBlocks.isNotEmpty()) {
                appendLine("Roteiro bloco a bloco:")
                ap.scriptBlocks.forEach { b ->
                    appendLine("[${b.phaseLabel}] ${b.goal} — ${b.scriptAndDirection} (Retenção: ${b.retentionTrick})")
                }
            }
            if (ap.editingAndPacing.isNotBlank()) appendLine("Edição/ritmo: ${ap.editingAndPacing}")
            if (ap.pinnedCommentTemplate.isNotBlank()) appendLine("Comentário fixado: ${ap.pinnedCommentTemplate}")
            if (ap.publishingPlan.isNotBlank()) appendLine("Publicação/SEO: ${ap.publishingPlan}")
            if (ap.metricsToWatch.isNotBlank()) appendLine("Métricas: ${ap.metricsToWatch}")
        }
        val intel = analysis.deepIntelligence
        if (intel.isPopulated) {
            appendLine()
            appendLine("INTELIGÊNCIA PROFUNDA (DADOS REAIS):")
            val out = intel.channelOutlier
            if (out.hasData) {
                appendLine("Outlier vs mediana do canal: ${Formatters.formatMultiplier(out.trueOutlierMultiplier)} (mediana ${Formatters.compactNumber(out.channelMedianViews)} views em ${out.sampleSize} vídeos)")
            }
            if (intel.channelSpy.patternSummary.isNotBlank()) {
                appendLine("Espião do canal: ${intel.channelSpy.patternSummary}")
            }
            if (intel.commentMining.sentimentSummary.isNotBlank()) {
                appendLine("Comentários reais: ${intel.commentMining.sentimentSummary}")
            }
            if (intel.brazilSaturation.isPopulated) {
                appendLine("Oceano Azul BR: ${intel.brazilSaturation.blueOceanScore}/100 (${intel.brazilSaturation.verdictLabel}) — ${intel.brazilSaturation.strategicAdvice}")
            }
        }
        val ctr = analysis.lastCtrEvaluation
        if (ctr.isPopulated) {
            appendLine()
            appendLine("SIMULADOR DE CTR: \"${ctr.testedTitle}\" — Nota ${ctr.ctrScore}/100")
            if (ctr.diagnosis.isNotBlank()) appendLine(ctr.diagnosis)
        }
        if (analysis.productionProject.isPopulated) {
            appendLine()
            appendLine(analysis.productionProject.toVideoMarkdown(video, analysis))
        }
        appendLine()
        appendLine("Vídeo: ${video.youtubeUrl}")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Compartilhar autópsia viral"))
    }
}
