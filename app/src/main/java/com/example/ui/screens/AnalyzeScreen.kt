package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import android.graphics.Bitmap
import com.example.data.model.AbThumbnailSlot
import com.example.data.model.ChannelBrandKit
import com.example.data.model.Formatters
import com.example.data.model.UploadedThumbnailMetadata
import com.example.data.model.UploadedVideoMetadata
import com.example.data.model.ViralVideo
import com.example.ui.ChannelDiagnosticUiState
import com.example.ui.PreviewUiState
import com.example.ui.ShortsClipUiState
import com.example.ui.StudioAuditUiState
import com.example.ui.ThumbnailAbTestUiState
import com.example.ui.ThumbnailAuditUiState
import com.example.ui.UploadedVideoAuditUiState
import com.example.ui.components.ChannelBrandKitCard
import com.example.ui.components.ChannelDiagnosticCard
import com.example.ui.components.InAppVideoPlayerDialog
import com.example.ui.components.ShortsClipExtractorCard
import com.example.ui.components.SignalBadge
import com.example.ui.components.StudioAuditCard
import com.example.ui.components.ThumbnailAbTestCard
import com.example.ui.components.ThumbnailAuditCard
import com.example.ui.components.UploadedVideoAuditCard
import com.example.ui.components.WhatsNewGuideCard
import com.example.ui.components.defaultNewFeatureShortcuts
import kotlinx.coroutines.launch
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@Composable
fun AnalyzeScreen(
    urlInput: String,
    targetNicheInput: String,
    previewState: PreviewUiState,
    onUrlChange: (String) -> Unit,
    onTargetNicheChange: (String) -> Unit,
    onClear: () -> Unit,
    onFetchPreview: () -> Unit,
    onStartAnalysis: (ViralVideo) -> Unit,
    uploadedVideoMetadata: UploadedVideoMetadata?,
    uploadedVideoAuditState: UploadedVideoAuditUiState,
    vlcFrameCount: Int,
    onSaveVlcFrames: (frames: List<Pair<Long, Bitmap>>, detectedDurationMs: Long, preview: Bitmap?) -> Unit,
    onPickUploadedVideoUri: (Uri?) -> Unit,
    onClearUploadedVideo: () -> Unit,
    onAnalyzeUploadedVideo: (plannedTitle: String, targetNiche: String, spokenTranscript: String, usedChannelsRaw: String) -> Unit,
    uploadedThumbnailMetadata: UploadedThumbnailMetadata?,
    thumbnailAuditState: ThumbnailAuditUiState,
    onPickThumbnailAuditUri: (Uri?) -> Unit,
    onClearThumbnailAudit: () -> Unit,
    onAnalyzeThumbnailAudit: (videoTitle: String, targetNiche: String) -> Unit,
    channelBrandKit: ChannelBrandKit,
    onSaveChannelBrandKit: (ChannelBrandKit) -> Unit,
    abSlotA: AbThumbnailSlot?,
    abSlotB: AbThumbnailSlot?,
    abTestState: ThumbnailAbTestUiState,
    onPickAbThumbnail: (isSlotA: Boolean, Uri?) -> Unit,
    onClearAbTest: () -> Unit,
    onRunThumbnailAbTest: (titleA: String, titleB: String, nicheHint: String) -> Unit,
    studioScreenshots: List<Bitmap>,
    studioAuditState: StudioAuditUiState,
    onPickStudioScreenshots: (List<Uri>) -> Unit,
    onClearStudioScreenshots: () -> Unit,
    onAnalyzeStudioScreenshots: (contextHint: String) -> Unit,
    channelDiagnosticInput: String,
    channelDiagnosticState: ChannelDiagnosticUiState,
    onChannelDiagnosticInputChange: (String) -> Unit,
    onRunChannelDiagnostic: (String) -> Unit,
    shortsClipUrlInput: String,
    shortsClipState: ShortsClipUiState,
    onShortsClipUrlChange: (String) -> Unit,
    onGenerateShortsClips: (rawUrl: String, optionalTranscript: String, desiredCount: Int) -> Unit,
    contentPadding: PaddingValues,
) {
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    var playingVideo by remember { mutableStateOf<ViralVideo?>(null) }

    var brandKitY by remember { mutableIntStateOf(0) }
    var videoAuditY by remember { mutableIntStateOf(0) }
    var abTestY by remember { mutableIntStateOf(0) }
    var studioAuditY by remember { mutableIntStateOf(0) }

    val shortcuts = remember {
        defaultNewFeatureShortcuts(
            onGoBrandKit = {
                coroutineScope.launch { scrollState.animateScrollTo(brandKitY.coerceAtLeast(0)) }
            },
            onGoVideoTranscript = {
                coroutineScope.launch { scrollState.animateScrollTo(videoAuditY.coerceAtLeast(0)) }
            },
            onGoAbTest = {
                coroutineScope.launch { scrollState.animateScrollTo(abTestY.coerceAtLeast(0)) }
            },
            onGoStudioAudit = {
                coroutineScope.launch { scrollState.animateScrollTo(studioAuditY.coerceAtLeast(0)) }
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(scrollState)
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 14.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.analyze_title),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.analyze_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Visual quick index identifying all 6 newly added features
        WhatsNewGuideCard(shortcuts = shortcuts)

        // Fixed Channel Brand Kit (collapsible, saved once locally)
        ChannelBrandKitCard(
            brandKit = channelBrandKit,
            onSave = onSaveChannelBrandKit,
            modifier = Modifier.onGloballyPositioned { brandKitY = it.positionInParent().y.toInt() },
        )

        // Full Real Channel Diagnostic Analyzer (accepts channel link/@handle OR any posted video URL)
        ChannelDiagnosticCard(
            inputValue = channelDiagnosticInput,
            prefillHint = urlInput.trim().ifBlank { channelBrandKit.channelName },
            uiState = channelDiagnosticState,
            onInputChange = onChannelDiagnosticInputChange,
            onRunDiagnostic = onRunChannelDiagnostic,
        )

        // Shorts Clip Extractor (2 to 5 timestamped Short cuts from any YouTube video URL)
        ShortsClipExtractorCard(
            urlInput = shortsClipUrlInput,
            prefillUrlHint = urlInput.trim().ifBlank { channelDiagnosticInput.trim() },
            uiState = shortsClipState,
            onUrlChange = onShortsClipUrlChange,
            onGenerateClips = onGenerateShortsClips,
        )

        // URL Input Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = onUrlChange,
                    label = { Text(stringResource(R.string.analyze_url_label)) },
                    placeholder = { Text(stringResource(R.string.analyze_url_placeholder)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = SignalCoral,
                        )
                    },
                    trailingIcon = {
                        if (urlInput.isNotEmpty()) {
                            IconButton(
                                onClick = onClear,
                                modifier = Modifier.testTag("clear_url_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = stringResource(R.string.analyze_clear),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Search,
                    ),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            onFetchPreview()
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SignalCoral,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("youtube_url_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val text = clipboard.getText()?.text.orEmpty()
                            if (text.isNotBlank()) {
                                onUrlChange(text)
                                focusManager.clearFocus()
                                onFetchPreview()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("paste_url_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.analyze_paste))
                    }

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            onFetchPreview()
                        },
                        enabled = urlInput.isNotBlank() && previewState !is PreviewUiState.Loading,
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .testTag("fetch_video_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = WarmWhite,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.analyze_fetch_preview))
                    }
                }

                OutlinedTextField(
                    value = targetNicheInput,
                    onValueChange = onTargetNicheChange,
                    label = { Text(stringResource(R.string.analyze_my_niche_label)) },
                    placeholder = { Text(stringResource(R.string.analyze_my_niche_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SignalAmber,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("target_niche_input"),
                )
            }
        }

        // Tip pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SignalCyan.copy(alpha = 0.08f))
                .border(1.dp, SignalCyan.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = SignalCyan,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.analyze_share_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Preview States
        AnimatedVisibility(visible = previewState is PreviewUiState.Loading) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Row(
                    modifier = Modifier.padding(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(
                        color = SignalCoral,
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.5.dp,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Carregando metadados reais do vídeo…",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        if (previewState is PreviewUiState.Error) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SignalCoral.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp),
                color = SignalCoral.copy(alpha = 0.08f),
            ) {
                Text(
                    text = previewState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SignalCoral,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        if (previewState is PreviewUiState.Loaded) {
            val video = previewState.video
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, SignalMint.copy(alpha = 0.35f), RoundedCornerShape(22.dp)),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        AsyncImage(
                            model = video.highResThumbnailUrl.ifBlank { video.thumbnailUrl },
                            contentDescription = "Thumbnail de ${video.title}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Surface(
                            onClick = { playingVideo = video },
                            shape = CircleShape,
                            color = Obsidian.copy(alpha = 0.72f),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .border(1.5.dp, WarmWhite.copy(alpha = 0.85f), CircleShape)
                                .testTag("analyze_preview_play_button"),
                        ) {
                            Box(
                                modifier = Modifier.size(54.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Assistir vídeo no app",
                                    tint = WarmWhite,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                                text = if (video.hasFullStats) {
                                    stringResource(R.string.analyze_preview_ready)
                                } else {
                                    stringResource(R.string.analyze_oembed_limited)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (video.hasFullStats) SignalMint else SignalAmber,
                            )
                        }

                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = video.channelTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (video.viewCount > 0L) {
                                SignalBadge(
                                    text = "${Formatters.compactNumber(video.viewCount)} views",
                                    color = SignalAmber,
                                )
                            }
                            if (video.nicheLabel.isNotBlank() && video.nicheLabel != "Geral") {
                                SignalBadge(text = video.nicheLabel, color = SignalCyan)
                            }
                            val dur = Formatters.formatDuration(video.durationIso)
                            if (dur.isNotBlank()) {
                                SignalBadge(text = dur, color = WarmWhite)
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = { onStartAnalysis(video) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("start_viral_autopsy_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SignalCoral,
                                contentColor = WarmWhite,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.analyze_generate_cta),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }

        // Upload a real video file from device for honest AI audit
        UploadedVideoAuditCard(
            metadata = uploadedVideoMetadata,
            uiState = uploadedVideoAuditState,
            defaultNiche = targetNicheInput,
            vlcFrameCount = vlcFrameCount,
            onSaveVlcFrames = onSaveVlcFrames,
            onPickVideoUri = onPickUploadedVideoUri,
            onClearVideo = onClearUploadedVideo,
            onAnalyzeVideo = onAnalyzeUploadedVideo,
            modifier = Modifier.onGloballyPositioned { videoAuditY = it.positionInParent().y.toInt() },
        )

        // Upload a real thumbnail/cover image from device for CTR & visual AI audit
        ThumbnailAuditCard(
            metadata = uploadedThumbnailMetadata,
            uiState = thumbnailAuditState,
            defaultNiche = targetNicheInput,
            onPickImageUri = onPickThumbnailAuditUri,
            onClearImage = onClearThumbnailAudit,
            onAnalyzeThumbnail = onAnalyzeThumbnailAudit,
        )

        // Side-by-side A/B Test for 2 Covers + 2 Titles (Dark/Light YouTube Feed Preview)
        ThumbnailAbTestCard(
            slotA = abSlotA,
            slotB = abSlotB,
            uiState = abTestState,
            defaultNiche = targetNicheInput.ifBlank { channelBrandKit.niche },
            onPickThumbnail = onPickAbThumbnail,
            onClear = onClearAbTest,
            onCompare = onRunThumbnailAbTest,
            modifier = Modifier.onGloballyPositioned { abTestY = it.positionInParent().y.toInt() },
        )

        // Post-Publish YouTube Studio Screenshot Analyzer
        StudioAuditCard(
            screenshots = studioScreenshots,
            uiState = studioAuditState,
            defaultContextHint = targetNicheInput.ifBlank { channelBrandKit.niche },
            onPickScreenshots = onPickStudioScreenshots,
            onClearScreenshots = onClearStudioScreenshots,
            onAnalyzeScreenshots = onAnalyzeStudioScreenshots,
            modifier = Modifier.onGloballyPositioned { studioAuditY = it.positionInParent().y.toInt() },
        )
    }

    playingVideo?.let { videoToWatch ->
        InAppVideoPlayerDialog(
            video = videoToWatch,
            onDismiss = { playingVideo = null },
            onAnalyzeClick = { onStartAnalysis(videoToWatch) },
        )
    }
}
