package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ChannelBrandKit
import com.example.data.model.ChannelMentionHelper
import com.example.data.model.PublishKitPack
import com.example.data.model.ViralAnalysis
import com.example.data.model.ViralVideo
import com.example.ui.PublishKitUiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@Composable
fun PublishKitSection(
    video: ViralVideo,
    analysis: ViralAnalysis,
    pack: PublishKitPack,
    brandKit: ChannelBrandKit,
    uiState: PublishKitUiState,
    onGenerateKit: (sourceChannelsRaw: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var copiedKey by remember { mutableStateOf<String?>(null) }
    var sourceChannelsInput by remember(video.videoId) {
        mutableStateOf(pack.mentionedChannels.joinToString(", "))
    }
    val suggestedRefHandle = remember(video.channelTitle) {
        ChannelMentionHelper.suggestHandleFromChannelName(video.channelTitle)
    }
    val liveMentions = remember(sourceChannelsInput) {
        ChannelMentionHelper.parseMentions(sourceChannelsInput)
    }

    val srtContent = remember(pack, analysis.productionProject.scenes) {
        pack.toSrtCaptions(analysis.productionProject.scenes)
    }
    val srtFileName = remember(video.title) {
        MarkdownExportHelper.safeFileName("LEGENDAS", video.title).replace(".md", ".srt")
    }
    val saveSrtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip"),
        onResult = { uri ->
            if (uri != null) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(srtContent.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("OutputStream indisponível")
                    Toast.makeText(context, "Legenda $srtFileName salva!", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "Não foi possível salvar o arquivo .srt.", Toast.LENGTH_SHORT).show()
                }
            }
        },
    )

    val isLoading = uiState is PublishKitUiState.Loading

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .border(1.5.dp, SignalCyan.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .testTag("publish_kit_section"),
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
                        .clip(CircleShape)
                        .background(SignalCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RocketLaunch,
                        contentDescription = null,
                        tint = SignalCyan,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Kit de Publicação + Open Loops + .SRT",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        NewFeatureBadge(color = SignalCyan)
                    }
                    Text(
                        text = "Descrição SEO, capítulos, 3 hashtags, comentário fixado, 3 ganchos 0–15s, open loops e legenda .srt." +
                            if (brandKit.isConfigured) " (Usando ${brandKit.channelName})" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedTextField(
                value = sourceChannelsInput,
                onValueChange = { sourceChannelsInput = it },
                label = { Text("Canais usados / mencionados com @ (opcional)") },
                placeholder = { Text("Ex.: @CanalFonte, @ArquivoX") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("publish_kit_mentions_input"),
                shape = RoundedCornerShape(14.dp),
            )

            if (suggestedRefHandle.isNotBlank() &&
                liveMentions.none { it.equals(suggestedRefHandle, ignoreCase = true) }
            ) {
                TextButton(
                    onClick = {
                        sourceChannelsInput = if (sourceChannelsInput.isBlank()) {
                            suggestedRefHandle
                        } else {
                            "${sourceChannelsInput.trim().trimEnd(',')}, $suggestedRefHandle"
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("publish_kit_add_ref_mention_button"),
                ) {
                    Text(
                        text = "+ Mencionar $suggestedRefHandle (confira o @ exato no YouTube)",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCyan,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Button(
                onClick = { onGenerateKit(sourceChannelsInput.trim()) },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("generate_publish_kit_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalCyan,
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
                    Text("Gerando kit de publicação...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (pack.isPopulated) "Regerar Kit de Publicação" else "Gerar Kit de Publicação + Open Loops",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (uiState is PublishKitUiState.Error) {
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

            if (pack.isPopulated) {
                val descriptionBlock = remember(pack, liveMentions) {
                    pack.formattedDescriptionBlock(extraMentions = liveMentions)
                }
                if (descriptionBlock.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Descrição pronta + @menções + Capítulos",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = SignalCyan,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                NewFeatureBadge(color = SignalMint)
                            }
                            Text(
                                text = descriptionBlock,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            TextButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(descriptionBlock))
                                    copiedKey = "desc"
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("publish_kit_copy_desc_button"),
                            ) {
                                Icon(
                                    imageVector = if (copiedKey == "desc") Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    tint = if (copiedKey == "desc") SignalMint else SignalCyan,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (copiedKey == "desc") "Descrição copiada!" else "Copiar descrição pronta",
                                    color = if (copiedKey == "desc") SignalMint else SignalCyan,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                val commaTags = remember(pack.videoTags) { pack.commaSeparatedTags }
                if (commaTags.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SignalMint.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .testTag("publish_kit_tags_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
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
                                onClick = {
                                    clipboard.setText(AnnotatedString(commaTags))
                                    copiedKey = "tags"
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("publish_kit_copy_tags_button"),
                            ) {
                                Icon(
                                    imageVector = if (copiedKey == "tags") Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    tint = if (copiedKey == "tags") SignalMint else SignalCyan,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (copiedKey == "tags") "Tags copiadas!" else "Copiar tags (com vírgula)",
                                    color = if (copiedKey == "tags") SignalMint else SignalCyan,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                if (pack.pinnedCommentPt.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SignalAmber.copy(alpha = 0.09f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SignalAmber.copy(alpha = 0.38f), RoundedCornerShape(14.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Comentário Fixado",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = SignalAmber,
                            )
                            Text(
                                text = pack.pinnedCommentPt,
                                style = MaterialTheme.typography.bodySmall,
                                color = WarmWhite,
                            )
                            TextButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(pack.pinnedCommentPt))
                                    copiedKey = "pin"
                                },
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(
                                    imageVector = if (copiedKey == "pin") Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    tint = SignalAmber,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (copiedKey == "pin") "Copiado!" else "Copiar comentário",
                                    color = SignalAmber,
                                )
                            }
                        }
                    }
                }

                if (pack.endScreenHookPt.isNotBlank() || pack.nextEpisodeIdeaPt.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SignalMint.copy(alpha = 0.09f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SignalMint.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = "Gancho da Tela Final (mais tempo de sessão)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = SignalMint,
                            )
                            if (pack.endScreenHookPt.isNotBlank()) {
                                Text(
                                    text = "\"${pack.endScreenHookPt}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarmWhite,
                                )
                            }
                            if (pack.nextEpisodeIdeaPt.isNotBlank()) {
                                Text(
                                    text = "Próximo episódio: ${pack.nextEpisodeIdeaPt}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // 3 Hook Variants with live word/sec timing badges
                if (pack.hookVariants.isNotEmpty()) {
                    Text(
                        text = "3 Variações de Gancho (0–15 segundos)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    pack.hookVariants.forEachIndexed { idx, variant ->
                        val goodTiming = variant.estimatedSeconds in 7..16
                        val badgeColor = if (goodTiming) SignalMint else SignalAmber
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, badgeColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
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
                                    Text(
                                        text = variant.style.ifBlank { "Gancho ${idx + 1}" },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = WarmWhite,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = badgeColor.copy(alpha = 0.16f),
                                    ) {
                                        Text(
                                            text = "${variant.wordCount} pal. • ~${variant.estimatedSeconds}s",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = variant.scriptPt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                TextButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(variant.scriptPt))
                                        copiedKey = "hook_$idx"
                                    },
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Icon(
                                        imageVector = if (copiedKey == "hook_$idx") Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = SignalCyan,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (copiedKey == "hook_$idx") "Gancho copiado!" else "Copiar gancho",
                                        color = SignalCyan,
                                    )
                                }
                            }
                        }
                    }
                }

                // Open Loops timeline
                if (pack.openLoops.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Loop,
                            contentDescription = null,
                            tint = SignalAmber,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Mapa de Open Loops (segurar retenção no meio)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    pack.openLoops.forEach { loop ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SignalAmber.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = loop.timestamp.ifBlank { "01:00" },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SignalAmber,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = loop.openQuestionPt,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = WarmWhite,
                                    )
                                    if (loop.payoffHintPt.isNotBlank()) {
                                        Text(
                                            text = "Pagar em: ${loop.payoffHintPt}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Export .SRT Captions button
                OutlinedButton(
                    onClick = { saveSrtLauncher.launch(srtFileName) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("publish_kit_save_srt_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Subtitles,
                        contentDescription = null,
                        tint = SignalMint,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Salvar legenda pronta (.SRT)",
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                val kitMd = remember(pack, video.title) { pack.toPublishKitMarkdown(video.title) }
                val kitFileName = remember(video.title) {
                    MarkdownExportHelper.safeFileName("KIT_PUBLICACAO", video.title)
                }
                CorrectionMarkdownActionCard(
                    title = "Exportar Kit de Publicação (.md)",
                    subtitle = "Descrição, capítulos, hashtags, comentário fixado, 3 ganchos e open loops.",
                    fileName = kitFileName,
                    markdown = kitMd,
                    testTagPrefix = "publish_kit",
                )
            }
        }
    }
}
