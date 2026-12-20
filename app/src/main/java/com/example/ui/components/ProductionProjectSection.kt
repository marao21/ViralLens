package com.example.ui.components

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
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
import com.example.data.model.ProductionProjectPack
import com.example.data.model.ProductionScene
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
                        text = "A IA vê a capa e o vídeo de referência e monta cenas, trava de personagem e prompts prontos sem erro",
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
                        text = if (generatedChars > 0) {
                            "Montando cenas… ($generatedChars chars)"
                        } else {
                            "Analisando visual e criando projeto…"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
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

                // Quick export actions for PC / Flow / rea-video
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(markdown))
                            copiedKey = "video_md"
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("project_copy_md_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp),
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
                            text = if (copiedKey == "video_md") "Copiado!" else "Copiar VIDEO.md",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                    Button(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "VIDEO.md — ${project.projectTitle}")
                                putExtra(Intent.EXTRA_TEXT, markdown)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(sendIntent, "Enviar VIDEO.md"))
                            }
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
                            text = "Enviar VIDEO.md",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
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

                // Voice Direction
                if (project.voiceDirection.isNotBlank()) {
                    InfoLockCard(
                        title = "Direção de Voz & Trilha",
                        body = project.voiceDirection,
                        accent = SignalCyan,
                    )
                }

                // Scene-by-Scene Cards
                if (project.scenes.isNotEmpty()) {
                    Text(
                        text = "Cenas Sequenciais (prontas para Flow / Veo / Kling)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = WarmWhite,
                    )
                    project.scenes.forEach { scene ->
                        val sceneKey = "scene_${scene.sceneNumber}"
                        SceneCard(
                            scene = scene,
                            isCopied = copiedKey == sceneKey,
                            onCopyPrompt = {
                                clipboard.setText(AnnotatedString(scene.aiVideoPrompt))
                                copiedKey = sceneKey
                            },
                        )
                    }
                }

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

@Composable
private fun SceneCard(
    scene: ProductionScene,
    isCopied: Boolean,
    onCopyPrompt: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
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
                if (scene.aiVideoPrompt.isNotBlank()) {
                    IconButton(onClick = onCopyPrompt) {
                        Icon(
                            imageVector = if (isCopied) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                            contentDescription = "Copiar prompt da cena ${scene.sceneNumber}",
                            tint = if (isCopied) SignalMint else SignalCyan,
                            modifier = Modifier.size(18.dp),
                        )
                    }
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
            if (scene.aiVideoPrompt.isNotBlank()) {
                Text(
                    text = "Prompt IA: ${scene.aiVideoPrompt}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
