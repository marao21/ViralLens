package com.example.ui.components

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BrollFinderHelper
import com.example.data.model.ProductionProjectPack
import com.example.data.model.ProductionScene
import com.example.data.model.ScenePlanHelper
import com.example.data.model.ViralAnalysis
import com.example.data.model.ViralVideo
import com.example.ui.ProductionProjectUiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@Composable
fun ProductionProjectSection(
    video: ViralVideo,
    analysis: ViralAnalysis,
    project: ProductionProjectPack,
    characterDescription: String,
    uiState: ProductionProjectUiState,
    onCharacterDescriptionChange: (String) -> Unit,
    onGenerateProject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var copiedKey by remember { mutableStateOf<String?>(null) }
    val isLoading = uiState is ProductionProjectUiState.Loading
    val generatedChars = (uiState as? ProductionProjectUiState.Loading)?.generatedChars ?: 0
    val stageMessage = (uiState as? ProductionProjectUiState.Loading)?.stageMessage.orEmpty()
    val plannedSceneCount = remember(video.durationSeconds) {
        ScenePlanHelper.computeSlots(video.durationSeconds).size
    }
    val plannedDurationLabel = remember(video.durationIso, video.durationSeconds) {
        ScenePlanHelper.formatMmSs(video.durationSeconds.takeIf { it > 0 } ?: 180)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .border(1.5.dp, SignalCyan.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .testTag("production_project_card"),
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
                        .background(SignalCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = SignalCyan,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Projeto Completo IA (VIDEO.md)",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = WarmWhite,
                    )
                    Text(
                        text = "Junta todos os dados reais da API, o que fez viralizar, comentários, nosso ângulo e trava do personagem em uma instrução master + cenas sem erro",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedTextField(
                value = characterDescription,
                onValueChange = onCharacterDescriptionChange,
                label = { Text("Personagem principal do seu vídeo (opcional)") },
                placeholder = { Text("Ex.: apresentador jovem de moletom azul em estúdio neon") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("project_character_input"),
                shape = RoundedCornerShape(14.dp),
                maxLines = 2,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SignalCyan,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
            )

            Text(
                text = "Para este vídeo ($plannedDurationLabel), o app gera $plannedSceneCount cenas completas com todo o áudio em PT-BR + todos os prompts de imagem e vídeo.",
                style = MaterialTheme.typography.labelSmall,
                color = SignalMint,
            )

            Button(
                onClick = onGenerateProject,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("project_generate_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalCyan,
                    contentColor = Obsidian,
                ),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Obsidian,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stageMessage.ifBlank {
                            if (generatedChars > 0) {
                                "Montando cenas… ($generatedChars chars)"
                            } else {
                                "Analisando visual e criando projeto…"
                            }
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (project.isPopulated) {
                            "Regerar Projeto IA (VIDEO.md)"
                        } else {
                            "Gerar Projeto Completo IA"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            AnimatedVisibility(visible = uiState is ProductionProjectUiState.Error) {
                Text(
                    text = (uiState as? ProductionProjectUiState.Error)?.message.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = SignalCoral,
                )
            }

            if (project.isPopulated) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                val markdown = remember(project, video, analysis) {
                    project.toVideoMarkdown(video, analysis)
                }
                val suggestedFileName = remember(project.projectTitle, video.title) {
                    project.suggestedMarkdownFileName(video)
                }
                val saveMarkdownLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("text/markdown"),
                ) { targetUri ->
                    if (targetUri == null) return@rememberLauncherForActivityResult
                    val saved = runCatching {
                        context.contentResolver.openOutputStream(targetUri)?.use { out ->
                            out.write(markdown.toByteArray(Charsets.UTF_8))
                            out.flush()
                        } ?: error("Não foi possível abrir o arquivo.")
                    }
                    if (saved.isSuccess) {
                        Toast.makeText(
                            context,
                            "Arquivo salvo: $suggestedFileName",
                            Toast.LENGTH_SHORT,
                        ).show()
                    } else {
                        Toast.makeText(
                            context,
                            "Não foi possível salvar o arquivo .md.",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }

                // Real .md File Export Actions (Save file + Share file attachment for Claude/PC/Drive)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            runCatching { saveMarkdownLauncher.launch(suggestedFileName) }
                                .onFailure {
                                    Toast.makeText(
                                        context,
                                        "Nenhum gerenciador de arquivos disponível.",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("project_save_md_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCyan,
                            contentColor = Obsidian,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SaveAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Salvar .md",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
                    }
                    Button(
                        onClick = {
                            writeAndShareMarkdownFile(
                                context = context,
                                fileName = suggestedFileName,
                                markdown = markdown,
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("project_share_md_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalMint,
                            contentColor = Obsidian,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Enviar .md",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(markdown))
                        copiedKey = "video_md"
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("project_copy_md_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = if (copiedKey == "video_md") Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (copiedKey == "video_md") SignalMint else SignalCyan,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (copiedKey == "video_md") "Texto copiado!" else "Copiar texto completo ($suggestedFileName)",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (copiedKey == "video_md") SignalMint else WarmWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // 1-tap Copy All Audio Script + All Image Prompts
                if (project.scenes.isNotEmpty()) {
                    val allAudioScript = remember(project) { project.toFullVoiceScript() }
                    val allImagePrompts = remember(project) { project.toAllImagePrompts() }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(allAudioScript))
                                copiedKey = "all_audio"
                                Toast.makeText(
                                    context,
                                    "Áudio completo copiado (${project.scenes.size} cenas)!",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("project_copy_all_audio_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = if (copiedKey == "all_audio") Icons.Rounded.CheckCircle else Icons.Rounded.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (copiedKey == "all_audio") SignalMint else SignalCyan,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (copiedKey == "all_audio") "Áudio copiado!" else "Copiar TODO Áudio",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (copiedKey == "all_audio") SignalMint else WarmWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(allImagePrompts))
                                copiedKey = "all_images"
                                Toast.makeText(
                                    context,
                                    "Todos os prompts de imagem copiados (${project.scenes.size})!",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("project_copy_all_images_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = if (copiedKey == "all_images") Icons.Rounded.CheckCircle else Icons.Rounded.Image,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (copiedKey == "all_images") SignalMint else SignalAmber,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (copiedKey == "all_images") "Imagens copiadas!" else "Copiar TODAS Imagens",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (copiedKey == "all_images") SignalMint else WarmWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Header summary
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (project.projectTitle.isNotBlank()) {
                        Text(
                            text = project.projectTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = WarmWhite,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (project.targetDuration.isNotBlank()) {
                            SignalBadge(text = project.targetDuration, color = SignalCyan)
                        }
                        if (project.scenes.isNotEmpty()) {
                            SignalBadge(text = "${project.scenes.size} cenas", color = SignalAmber)
                        }
                    }
                    if (project.basedOnAngle.isNotBlank()) {
                        Text(
                            text = "Ângulo: ${project.basedOnAngle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SignalMint,
                        )
                    }
                }

                // Master AI Instruction (1-tap copy for PC AI agents / rea-video / Flow)
                if (project.masterAiInstruction.isNotBlank()) {
                    CopyablePromptBox(
                        label = "Instrução Master para a IA (colar no seu agente)",
                        promptText = project.masterAiInstruction,
                        isCopied = copiedKey == "master_instruction",
                        onCopy = {
                            clipboard.setText(AnnotatedString(project.masterAiInstruction))
                            copiedKey = "master_instruction"
                        },
                    )
                }

                // What Made It Viral (real API + analysis factors)
                if (project.whatMadeItViral.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SignalAmber.copy(alpha = 0.08f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SignalAmber.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = "O que fez viralizar (base real da API)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = SignalAmber,
                            )
                            project.whatMadeItViral.forEach { factor ->
                                Text(
                                    text = "• $factor",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarmWhite,
                                )
                            }
                        }
                    }
                }

                // Keep vs Change summary for our angle
                if (project.keepVsChangeSummary.isNotBlank()) {
                    InfoLockCard(
                        title = "Nosso Ângulo: O que Manter vs Mudar",
                        body = project.keepVsChangeSummary,
                        accent = SignalMint,
                    )
                }

                // Recommended titles
                if (project.titleOptions.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Obsidian,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SignalCyan.copy(alpha = 0.38f), RoundedCornerShape(14.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Títulos recomendados (nosso ângulo)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = SignalCyan,
                            )
                            project.titleOptions.forEachIndexed { idx, title ->
                                Text(
                                    text = "${idx + 1}. $title",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarmWhite,
                                )
                            }
                        }
                    }
                }

                // Visual Style Lock
                if (project.visualStyleLock.isNotBlank()) {
                    InfoLockCard(
                        title = "Trava Visual (igual em todas as cenas)",
                        body = project.visualStyleLock,
                        accent = SignalAmber,
                    )
                }

                // Character Sheet Lock
                val cs = project.characterSheet
                if (cs.name.isNotBlank() || cs.appearance.isNotBlank() || cs.negativePrompt.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Obsidian,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SignalMint.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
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
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = SignalMint,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Ficha Fixa do Personagem${if (cs.name.isNotBlank()) " • ${cs.name}" else ""}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = SignalMint,
                                )
                            }
                            if (cs.appearance.isNotBlank()) {
                                Text("Aparência: ${cs.appearance}", style = MaterialTheme.typography.bodySmall, color = WarmWhite)
                            }
                            if (cs.outfit.isNotBlank()) {
                                Text("Roupa fixa: ${cs.outfit}", style = MaterialTheme.typography.bodySmall, color = WarmWhite)
                            }
                            if (cs.expressionStyle.isNotBlank()) {
                                Text("Expressão: ${cs.expressionStyle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (cs.negativePrompt.isNotBlank()) {
                                Text(
                                    "Negative prompt: ${cs.negativePrompt}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalCoral,
                                )
                            }
                        }
                    }
                }

                // Thumbnail Prompt
                if (project.thumbnailPrompt.isNotBlank()) {
                    CopyablePromptBox(
                        label = "Prompt da Capa 16:9",
                        promptText = project.thumbnailPrompt,
                        isCopied = copiedKey == "thumb_prompt",
                        onCopy = {
                            clipboard.setText(AnnotatedString(project.thumbnailPrompt))
                            copiedKey = "thumb_prompt"
                        },
                    )
                }

                // Voice Direction & Editing Pacing
                if (project.voiceDirection.isNotBlank()) {
                    InfoLockCard(
                        title = "Direção de Voz & Trilha",
                        body = project.voiceDirection,
                        accent = SignalCyan,
                    )
                }
                if (project.editingAndPacingGuide.isNotBlank()) {
                    InfoLockCard(
                        title = "Edição & Ritmo de Retenção",
                        body = project.editingAndPacingGuide,
                        accent = SignalAmber,
                    )
                }

                // Scene-by-Scene Cards
                if (project.scenes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Todas as Cenas (${project.scenes.size}${if (project.targetSceneCount > project.scenes.size) "/${project.targetSceneCount}" else ""}) — Áudio + Imagem + Vídeo",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = WarmWhite,
                        )
                        Text(
                            text = "Cada cena traz locução completa, prompt de imagem, prompt de vídeo IA e busca grátis no Pexels/Pixabay/Mixkit.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    project.scenes.forEach { scene ->
                        val imageKey = "img_${scene.sceneNumber}"
                        val videoKey = "vid_${scene.sceneNumber}"
                        val brollKey = "broll_${scene.sceneNumber}"
                        SceneCard(
                            scene = scene,
                            isImagePromptCopied = copiedKey == imageKey,
                            isVideoPromptCopied = copiedKey == videoKey,
                            isBrollCopied = copiedKey == brollKey,
                            onCopyImagePrompt = {
                                clipboard.setText(AnnotatedString(scene.effectiveImagePrompt))
                                copiedKey = imageKey
                            },
                            onCopyVideoPrompt = {
                                clipboard.setText(AnnotatedString(scene.aiVideoPrompt))
                                copiedKey = videoKey
                            },
                            onCopyBrollKeywords = { keywords ->
                                clipboard.setText(AnnotatedString(keywords))
                                copiedKey = brollKey
                                Toast.makeText(
                                    context,
                                    "Busca copiada: $keywords",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                            onOpenBrollUrl = { url -> openExternalUrl(context, url) },
                        )
                    }
                }

                // Interactive CapCut / VN Montage Checklist
                MontageChecklistCard(projectKey = project.generatedAtMillis.toString())

                // Error Prevention Checklist
                if (project.errorPreventionChecklist.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SignalMint.copy(alpha = 0.08f),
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
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = SignalMint,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Checklist Anti-Erro (antes de gerar)",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = SignalMint,
                                )
                            }
                            project.errorPreventionChecklist.forEach { check ->
                                Text(
                                    text = "✓ $check",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarmWhite,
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
private fun InfoLockCard(
    title: String,
    body: String,
    accent: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Obsidian,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(14.dp)),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = WarmWhite,
            )
        }
    }
}

@Composable
private fun CopyablePromptBox(
    label: String,
    promptText: String,
    isCopied: Boolean,
    onCopy: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Obsidian,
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
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = SignalAmber,
                )
                Text(
                    text = promptText,
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmWhite,
                )
            }
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = if (isCopied) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                    contentDescription = "Copiar prompt",
                    tint = if (isCopied) SignalMint else SignalCyan,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun writeAndShareMarkdownFile(
    context: Context,
    fileName: String,
    markdown: String,
) {
    runCatching {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        // Keep cache directory tidy by keeping only the latest 10 exported files
        exportsDir.listFiles()
            ?.sortedByDescending { it.lastModified() }
            ?.drop(10)
            ?.forEach { it.delete() }

        val safeName = if (fileName.endsWith(".md")) fileName else "$fileName.md"
        val outFile = File(exportsDir, safeName)
        outFile.writeText(markdown, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, safeName)
            putExtra(Intent.EXTRA_TITLE, safeName)
            clipData = ClipData.newRawUri(safeName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Enviar arquivo .md").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }.onFailure {
        Toast.makeText(
            context,
            "Não foi possível gerar o arquivo .md para envio.",
            Toast.LENGTH_SHORT,
        ).show()
    }
}

private fun openExternalUrl(context: Context, url: String) {
    if (!url.startsWith("https://")) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        Toast.makeText(
            context,
            "Não foi possível abrir o navegador neste aparelho.",
            Toast.LENGTH_SHORT,
        ).show()
    }
}

@Composable
private fun MontageChecklistCard(projectKey: String) {
    val steps = BrollFinderHelper.capcutMontageSteps
    var checkedIndicesRaw by rememberSaveable(projectKey) { mutableStateOf("") }
    val checkedIndices = remember(checkedIndicesRaw) {
        checkedIndicesRaw
            .split(',')
            .mapNotNull { it.toIntOrNull() }
            .toSet()
    }
    val doneCount = checkedIndices.size

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SignalCyan.copy(alpha = 0.07f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SignalCyan.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
            .testTag("capcut_montage_checklist"),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlaylistAddCheck,
                        contentDescription = null,
                        tint = SignalCyan,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Checklist de Montagem (CapCut / VN)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = SignalCyan,
                    )
                }
                SignalBadge(
                    text = "$doneCount/${steps.size}",
                    color = if (doneCount == steps.size) SignalMint else SignalAmber,
                )
            }

            Text(
                text = "Marque cada passo conforme monta e renderiza seu vídeo:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            steps.forEachIndexed { index, stepText ->
                val isDone = index in checkedIndices
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isDone) SignalMint.copy(alpha = 0.1f) else Obsidian.copy(alpha = 0.55f)
                        )
                        .border(
                            1.dp,
                            if (isDone) SignalMint.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                            RoundedCornerShape(10.dp),
                        )
                        .clickable {
                            val next = checkedIndices.toMutableSet()
                            if (isDone) next.remove(index) else next.add(index)
                            checkedIndicesRaw = next.sorted().joinToString(",")
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("montage_step_$index"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (isDone) "Passo concluído" else "Marcar passo como concluído",
                        tint = if (isDone) SignalMint else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "${index + 1}. $stepText",
                        style = MaterialTheme.typography.bodySmall.copy(
                            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                        ),
                        color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else WarmWhite,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SceneCard(
    scene: ProductionScene,
    isImagePromptCopied: Boolean,
    isVideoPromptCopied: Boolean,
    isBrollCopied: Boolean,
    onCopyImagePrompt: () -> Unit,
    onCopyVideoPrompt: () -> Unit,
    onCopyBrollKeywords: (String) -> Unit,
    onOpenBrollUrl: (String) -> Unit,
) {
    val brollKeywords = remember(scene.brollKeywordsEn, scene.aiVideoPrompt, scene.onScreenText, scene.voiceScriptPt) {
        scene.effectiveBrollKeywords
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .testTag("scene_card_${scene.sceneNumber}"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SignalCyan.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = scene.sceneNumber.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = SignalCyan,
                        )
                    }
                    Text(
                        text = "${scene.timeRange} • ${scene.shotType}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = WarmWhite,
                    )
                }
            }
            if (scene.voiceScriptPt.isNotBlank()) {
                Text(
                    text = "Locução: \"${scene.voiceScriptPt}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmWhite,
                )
            }
            if (scene.onScreenText.isNotBlank()) {
                Text(
                    text = "Texto na tela: ${scene.onScreenText}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalAmber,
                )
            }
            val imagePrompt = scene.effectiveImagePrompt
            if (imagePrompt.isNotBlank()) {
                Text(
                    text = "Prompt de Imagem (EN): $imagePrompt",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (scene.aiVideoPrompt.isNotBlank() && scene.aiImagePrompt.isNotBlank()) {
                Text(
                    text = "Prompt de Vídeo IA (EN): ${scene.aiVideoPrompt}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                )
            }
            if (imagePrompt.isNotBlank() || scene.aiVideoPrompt.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (imagePrompt.isNotBlank()) {
                        OutlinedButton(
                            onClick = onCopyImagePrompt,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("scene_copy_image_${scene.sceneNumber}"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Icon(
                                imageVector = if (isImagePromptCopied) Icons.Rounded.CheckCircle else Icons.Rounded.Image,
                                contentDescription = null,
                                tint = if (isImagePromptCopied) SignalMint else SignalAmber,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (isImagePromptCopied) "Copiada!" else "Copiar Imagem",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isImagePromptCopied) SignalMint else WarmWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (scene.aiVideoPrompt.isNotBlank()) {
                        OutlinedButton(
                            onClick = onCopyVideoPrompt,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("scene_copy_prompt_${scene.sceneNumber}"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Icon(
                                imageVector = if (isVideoPromptCopied) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = if (isVideoPromptCopied) SignalMint else SignalCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (isVideoPromptCopied) "Copiado!" else "Copiar Vídeo IA",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isVideoPromptCopied) SignalMint else WarmWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Free Stock B-roll Finder Box (Pexels, Pixabay, Mixkit)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Obsidian,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SignalAmber.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = SignalAmber,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Achar vídeo grátis (B-roll em inglês)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = SignalAmber,
                            )
                            Text(
                                text = brollKeywords,
                                style = MaterialTheme.typography.bodySmall,
                                color = WarmWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { onCopyBrollKeywords(brollKeywords) },
                            modifier = Modifier.testTag("scene_copy_broll_${scene.sceneNumber}"),
                        ) {
                            Icon(
                                imageVector = if (isBrollCopied) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                                contentDescription = "Copiar busca em inglês da cena ${scene.sceneNumber}",
                                tint = if (isBrollCopied) SignalMint else SignalCyan,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BrollSourceButton(
                            label = "Pexels",
                            accent = SignalMint,
                            testTag = "scene_pexels_${scene.sceneNumber}",
                            onClick = { onOpenBrollUrl(BrollFinderHelper.pexelsVideoUrl(brollKeywords)) },
                            modifier = Modifier.weight(1f),
                        )
                        BrollSourceButton(
                            label = "Pixabay",
                            accent = SignalCyan,
                            testTag = "scene_pixabay_${scene.sceneNumber}",
                            onClick = { onOpenBrollUrl(BrollFinderHelper.pixabayVideoUrl(brollKeywords)) },
                            modifier = Modifier.weight(1f),
                        )
                        BrollSourceButton(
                            label = "Mixkit",
                            accent = SignalAmber,
                            testTag = "scene_mixkit_${scene.sceneNumber}",
                            onClick = { onOpenBrollUrl(BrollFinderHelper.mixkitVideoUrl(brollKeywords)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (scene.sfxAndTransition.isNotBlank()) {
                Text(
                    text = "SFX / Transição: ${scene.sfxAndTransition}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalMint,
                )
            }
        }
    }
}

@Composable
private fun BrollSourceButton(
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.14f),
        modifier = modifier
            .height(48.dp)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(3.dp))
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = "Abrir $label",
                tint = accent,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}
