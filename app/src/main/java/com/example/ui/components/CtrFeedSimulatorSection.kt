package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.BrCompetitorVideo
import com.example.data.model.Formatters
import com.example.data.model.TitleCtrEvaluation
import com.example.data.model.ViralVideo
import com.example.ui.CtrEvalUiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@Composable
fun CtrFeedSimulatorSection(
    referenceVideo: ViralVideo,
    competitors: List<BrCompetitorVideo>,
    suggestedTitles: List<String>,
    titleInput: String,
    evaluation: TitleCtrEvaluation,
    uiState: CtrEvalUiState,
    onTitleInputChange: (String) -> Unit,
    onEvaluateClick: (String) -> Unit,
    customThumbnailBitmap: Bitmap? = null,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var copiedTitle by remember { mutableStateOf<String?>(null) }
    val isLoading = uiState is CtrEvalUiState.Loading
    val previewTitle = titleInput.trim().ifBlank { "Seu título adaptado aparecerá aqui no feed" }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .border(1.5.dp, SignalCoral.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .testTag("ctr_simulator_card"),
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
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SignalCoral.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Compare,
                        contentDescription = null,
                        tint = SignalCoral,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Simulador de Feed & Nota de CTR",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = WarmWhite,
                    )
                    Text(
                        text = "Teste seu título competindo com virais reais antes de gravar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (suggestedTitles.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 4.dp),
                ) {
                    items(suggestedTitles.take(5)) { suggestion ->
                        FilterChip(
                            selected = titleInput == suggestion,
                            onClick = { onTitleInputChange(suggestion) },
                            label = {
                                Text(
                                    text = suggestion,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = titleInput,
                onValueChange = onTitleInputChange,
                placeholder = { Text("Escreva o título da sua versão brasileira…") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ctr_title_input"),
                shape = RoundedCornerShape(14.dp),
                maxLines = 2,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SignalCoral,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
            )

            // Side-by-side Feed Competition Preview
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Obsidian,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "PRÉVIA NO FEED DO YOUTUBE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // User's candidate card (shows generated custom cover when ready!)
                    FeedMockRow(
                        title = previewTitle,
                        meta = if (customThumbnailBitmap != null) {
                            "SEU CANAL • 0 inscritos • Capa própria"
                        } else {
                            "SEU CANAL • 0 inscritos • Use o Estúdio de Capa abaixo"
                        },
                        thumbnailUrl = referenceVideo.thumbnailUrl,
                        overrideBitmap = customThumbnailBitmap,
                        highlightBadge = if (customThumbnailBitmap != null) "VOCÊ • NOVA" else "VOCÊ",
                        highlightColor = if (customThumbnailBitmap != null) SignalMint else SignalCoral,
                    )
                    // Real competitor cards
                    if (competitors.isNotEmpty()) {
                        competitors.take(2).forEach { comp ->
                            FeedMockRow(
                                title = comp.title,
                                meta = "${comp.channelTitle} • ${Formatters.compactNumber(comp.viewCount)} views",
                                thumbnailUrl = comp.thumbnailUrl,
                                highlightBadge = "BR",
                                highlightColor = SignalCyan,
                            )
                        }
                    } else {
                        FeedMockRow(
                            title = referenceVideo.title,
                            meta = "${referenceVideo.channelTitle} • ${Formatters.compactNumber(referenceVideo.viewCount)} views",
                            thumbnailUrl = referenceVideo.thumbnailUrl,
                            highlightBadge = "REF",
                            highlightColor = SignalAmber,
                        )
                    }
                }
            }

            Button(
                onClick = { onEvaluateClick(titleInput.trim()) },
                enabled = titleInput.isNotBlank() && !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("ctr_evaluate_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalCoral,
                    contentColor = WarmWhite,
                ),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = WarmWhite,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Comparando no feed…")
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Avaliar meu título (Nota de CTR)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            AnimatedVisibility(visible = uiState is CtrEvalUiState.Error) {
                Text(
                    text = (uiState as? CtrEvalUiState.Error)?.message.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = SignalCoral,
                )
            }

            if (evaluation.isPopulated) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                val accent = ctrScoreAccentColor(evaluation.ctrScore)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nota de CTR estimada • Clareza 40% · Curiosidade 35% · Emoção 25%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${evaluation.ctrScore}/100 • ${evaluation.verdict}",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                            )
                        }
                    }

                    ScoreBarRow("Curiosidade", evaluation.curiosityScore, SignalAmber)
                    ScoreBarRow("Clareza em 1s", evaluation.clarityScore, SignalCyan)
                    ScoreBarRow("Impacto emocional", evaluation.emotionScore, SignalCoral)

                    Text(
                        text = evaluation.diagnosis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = WarmWhite,
                    )

                    if (evaluation.upgradedTitles.isNotEmpty()) {
                        Text(
                            text = "3 versões mais agressivas prontas:",
                            style = MaterialTheme.typography.labelLarge,
                            color = SignalMint,
                        )
                        evaluation.upgradedTitles.forEach { upgraded ->
                            val isCopied = copiedTitle == upgraded
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (isCopied) SignalMint else MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(12.dp),
                                    ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = upgraded,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = WarmWhite,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(upgraded))
                                            copiedTitle = upgraded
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
            }
        }
    }
}

@Composable
private fun FeedMockRow(
    title: String,
    meta: String,
    thumbnailUrl: String,
    highlightBadge: String,
    highlightColor: Color,
    overrideBitmap: Bitmap? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(104.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .border(1.5.dp, highlightColor.copy(alpha = 0.7f), RoundedCornerShape(8.dp)),
        ) {
            if (overrideBitmap != null && !overrideBitmap.isRecycled) {
                Image(
                    bitmap = overrideBitmap.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(highlightColor)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
                Text(
                    text = highlightBadge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Obsidian,
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = WarmWhite,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ScoreBarRow(label: String, value: Int, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(110.dp),
        )
        LinearProgressIndicator(
            progress = { (value.coerceIn(0, 100) / 100f) },
            color = color,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
        Text(
            text = "$value",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier.width(28.dp),
        )
    }
}
