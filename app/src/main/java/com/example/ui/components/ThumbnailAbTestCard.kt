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
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AbThumbnailSlot
import com.example.data.model.ThumbnailAbTestReport
import com.example.ui.ThumbnailAbTestUiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@Composable
fun ThumbnailAbTestCard(
    slotA: AbThumbnailSlot?,
    slotB: AbThumbnailSlot?,
    uiState: ThumbnailAbTestUiState,
    defaultNiche: String = "",
    onPickThumbnail: (isSlotA: Boolean, Uri?) -> Unit,
    onClear: () -> Unit,
    onCompare: (titleA: String, titleB: String, nicheHint: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var titleA by remember { mutableStateOf("") }
    var titleB by remember { mutableStateOf("") }
    var darkFeedPreview by remember { mutableStateOf(true) }

    val pickALauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> onPickThumbnail(true, uri) },
    )
    val pickBLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> onPickThumbnail(false, uri) },
    )

    val isLoadingImage = uiState is ThumbnailAbTestUiState.LoadingImage
    val isComparing = uiState is ThumbnailAbTestUiState.Comparing
    val report = (uiState as? ThumbnailAbTestUiState.Success)?.report

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.5.dp, SignalAmber.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .testTag("thumbnail_ab_test_card"),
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
                        .background(SignalAmber.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Compare,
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
                            text = "Teste A/B de 2 Capas + Títulos",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        NewFeatureBadge(color = SignalAmber)
                    }
                    Text(
                        text = "Compare lado a lado no feed real (escuro/claro) qual para o dedo e gera mais cliques.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Two picker slots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AbSlotPicker(
                    label = "CAPA A",
                    slot = slotA,
                    enabled = !isLoadingImage && !isComparing,
                    onClick = { pickALauncher.launch(arrayOf("image/*")) },
                    testTag = "ab_pick_a_button",
                    modifier = Modifier.weight(1f),
                )
                AbSlotPicker(
                    label = "CAPA B",
                    slot = slotB,
                    enabled = !isLoadingImage && !isComparing,
                    onClick = { pickBLauncher.launch(arrayOf("image/*")) },
                    testTag = "ab_pick_b_button",
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = titleA,
                onValueChange = { titleA = it },
                label = { Text("Título A") },
                placeholder = { Text("Ex.: O Caso Que Ninguém Explicou") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ab_title_a_input"),
            )

            OutlinedTextField(
                value = titleB,
                onValueChange = { titleB = it },
                label = { Text("Título B") },
                placeholder = { Text("Ex.: Por Que Essa Cidade Apagou o Vídeo?") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ab_title_b_input"),
            )

            // Dark/Light YouTube Feed Preview Toggle
            if (slotA != null || slotB != null) {
                val feedBg = if (darkFeedPreview) Color(0xFF0F0F0F) else Color(0xFFF9F9F9)
                val feedTitleColor = if (darkFeedPreview) Color(0xFFF1F1F1) else Color(0xFF0F0F0F)
                val feedMetaColor = if (darkFeedPreview) Color(0xFFAAAAAA) else Color(0xFF606060)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Simulação no feed do celular",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = darkFeedPreview,
                            onClick = { darkFeedPreview = true },
                            label = { Text("Escuro") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.DarkMode,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            modifier = Modifier.testTag("ab_feed_dark_chip"),
                        )
                        FilterChip(
                            selected = !darkFeedPreview,
                            onClick = { darkFeedPreview = false },
                            label = { Text("Claro") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.LightMode,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            modifier = Modifier.testTag("ab_feed_light_chip"),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = feedBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AbFeedRowPreview(
                            badge = "A",
                            slot = slotA,
                            title = titleA.ifBlank { "Seu título da opção A" },
                            titleColor = feedTitleColor,
                            metaColor = feedMetaColor,
                        )
                        AbFeedRowPreview(
                            badge = "B",
                            slot = slotB,
                            title = titleB.ifBlank { "Seu título da opção B" },
                            titleColor = feedTitleColor,
                            metaColor = feedMetaColor,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { onCompare(titleA.trim(), titleB.trim(), defaultNiche.trim()) },
                    enabled = slotA != null && slotB != null && !isComparing && !isLoadingImage,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("ab_compare_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalAmber,
                        contentColor = Obsidian,
                    ),
                ) {
                    if (isComparing) {
                        CircularProgressIndicator(
                            color = Obsidian,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Comparando A vs B...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Comparar A vs B com IA", fontWeight = FontWeight.Bold)
                    }
                }

                if (slotA != null || slotB != null) {
                    TextButton(
                        onClick = onClear,
                        enabled = !isComparing,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Limpar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (uiState is ThumbnailAbTestUiState.Error) {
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
                AbTestReportBody(report = report)
            }
        }
    }
}

@Composable
private fun AbSlotPicker(
    label: String,
    slot: AbThumbnailSlot?,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = SignalAmber.copy(alpha = 0.08f),
        modifier = modifier
            .aspectRatio(16f / 10f)
            .border(
                1.dp,
                if (slot != null) SignalMint.copy(alpha = 0.65f) else SignalAmber.copy(alpha = 0.45f),
                RoundedCornerShape(14.dp),
            )
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (slot != null && !slot.bitmap.isRecycled) {
                Image(
                    bitmap = slot.bitmap.asImageBitmap(),
                    contentDescription = "Prévia da $label",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Obsidian.copy(alpha = 0.82f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = SignalMint,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        tint = SignalAmber,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = WarmWhite,
                    )
                    Text(
                        text = "Escolher",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AbFeedRowPreview(
    badge: String,
    slot: AbThumbnailSlot?,
    title: String,
    titleColor: Color,
    metaColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(126.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF222222)),
            contentAlignment = Alignment.Center,
        ) {
            if (slot != null && !slot.bitmap.isRecycled) {
                Image(
                    bitmap = slot.bitmap.asImageBitmap(),
                    contentDescription = "Simulação capa $badge",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            } else {
                Text(
                    text = "Capa $badge",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.LightGray,
                )
            }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = Color.Black.copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp),
            ) {
                Text(
                    text = "08:42",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = "Opção $badge • $title",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Seu Canal • há 2 horas",
                style = MaterialTheme.typography.labelSmall,
                color = metaColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AbTestReportBody(report: ThumbnailAbTestReport) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SignalMint.copy(alpha = 0.12f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SignalMint.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .testTag("ab_test_result_hero"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = SignalMint,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "VENCEDORA: ${report.winnerLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = SignalMint,
                    )
                    Text(
                        text = "Opção A: ${report.scoreA}/100  •  Opção B: ${report.scoreB}/100" +
                            if (report.predictedCtrEdge.isNotBlank()) "  •  Vantagem: ${report.predictedCtrEdge}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmWhite,
                    )
                }
            }
            if (report.summary.isNotBlank()) {
                Text(
                    text = report.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (report.whyWinnerWins.isNotEmpty()) {
                Text(
                    text = "Por que ela ganha o clique:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = SignalMint,
                )
                report.whyWinnerWins.forEach { item ->
                    Text("• $item", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            if (report.winnerTweaks.isNotEmpty()) {
                Text(
                    text = "Ajustes finais para deixar imbatível:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = SignalCyan,
                )
                report.winnerTweaks.forEach { item ->
                    Text("• $item", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            if (report.loserMistakes.isNotEmpty()) {
                Text(
                    text = "Por que a outra perdeu:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = SignalCoral,
                )
                report.loserMistakes.forEach { item ->
                    Text("• $item", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
