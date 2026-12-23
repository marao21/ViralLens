package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ai.CoverStudioGenerator
import com.example.data.model.ViralAnalysis
import com.example.data.model.ViralVideo
import com.example.ui.CoverStudioUiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CoverStudioSection(
    video: ViralVideo,
    analysis: ViralAnalysis,
    characterRefBitmap: Bitmap?,
    characterDescription: String,
    headlineInput: String,
    generatedCoverBitmap: Bitmap?,
    uiState: CoverStudioUiState,
    onPickCharacterUri: (Uri?) -> Unit,
    onClearCharacterPhoto: () -> Unit,
    onCharacterDescriptionChange: (String) -> Unit,
    onHeadlineChange: (String) -> Unit,
    onGenerateCover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var savedUri by remember(generatedCoverBitmap) { mutableStateOf<Uri?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onPickCharacterUri(uri)
    }

    val isLoading = uiState is CoverStudioUiState.Loading

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .border(1.5.dp, SignalAmber.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
            .testTag("cover_studio_card"),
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
                        .background(SignalAmber.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = SignalAmber,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Estúdio de Capa 16:9 (Gemini)",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = WarmWhite,
                    )
                    Text(
                        text = "Motor: Gemini Nano Banana 2.1 (exige plano Blaze no Firebase) • Mantém a composição viral e já atualiza a prévia VOCÊ no Simulador de CTR",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Optional user character reference photo picker (zero permissions)
            if (characterRefBitmap != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Obsidian)
                        .border(1.dp, SignalMint.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Image(
                        bitmap = characterRefBitmap.asImageBitmap(),
                        contentDescription = "Foto do personagem selecionado",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Personagem carregado",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = SignalMint,
                        )
                        Text(
                            text = "A IA vai manter rosto/estilo na capa 16:9",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onClearCharacterPhoto,
                        modifier = Modifier.testTag("cover_clear_character_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remover foto do personagem",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cover_pick_character_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = SignalAmber,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Enviar foto do meu personagem (opcional)",
                        style = MaterialTheme.typography.labelLarge,
                        color = WarmWhite,
                    )
                }
            }

            OutlinedTextField(
                value = characterDescription,
                onValueChange = onCharacterDescriptionChange,
                label = { Text("Descreva seu personagem / estilo (opcional)") },
                placeholder = { Text("Ex.: homem 30 anos, jaqueta preta, barba curta, estilo cinematográfico") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cover_character_desc_input"),
                shape = RoundedCornerShape(14.dp),
                maxLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SignalAmber,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
            )

            OutlinedTextField(
                value = headlineInput,
                onValueChange = onHeadlineChange,
                label = { Text("Texto curto na capa (máx. 3 palavras, opcional)") },
                placeholder = { Text("Ex.: NÃO FAÇA ISSO") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cover_headline_input"),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SignalAmber,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
            )

            Button(
                onClick = onGenerateCover,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("cover_generate_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalAmber,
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
                        text = "Gerando capa 16:9… (até 60s)",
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
                        text = if (generatedCoverBitmap != null) {
                            "Gerar outra variação de capa"
                        } else {
                            "Gerar Capa 16:9 parecida"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            val copyPromptToClipboard = {
                val prompt = CoverStudioGenerator.buildCoverPrompt(
                    video = video,
                    analysis = analysis,
                    hasReferenceThumb = true,
                    hasCharacterPhoto = characterRefBitmap != null,
                    characterDescription = characterDescription,
                    headlineTextPt = headlineInput,
                )
                clipboard.setText(AnnotatedString(prompt))
                Toast.makeText(
                    context,
                    "Prompt mestre copiado! Cole no Gemini/Midjourney junto com a capa do concorrente.",
                    Toast.LENGTH_LONG,
                ).show()
            }

            OutlinedButton(
                onClick = copyPromptToClipboard,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("cover_copy_gemini_prompt_button"),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = SignalCyan,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Copiar prompt mestre da capa",
                    style = MaterialTheme.typography.labelLarge,
                    color = WarmWhite,
                )
            }

            // Full THUMBNAIL_MASTER.md uniting ALL analysis + competitor's cover breakdown
            val masterThumbMd = remember(
                video.videoId,
                analysis.thumbnailVisualAnalysis,
                analysis.anglePivotPlan.newAngleName,
                analysis.productionProject.thumbnailPrompt,
                analysis.prePublishAudit.generatedAtMillis,
                characterRefBitmap != null,
                characterDescription,
                headlineInput,
            ) {
                CoverStudioGenerator.buildMasterThumbnailMarkdown(
                    video = video,
                    analysis = analysis,
                    hasCharacterPhoto = characterRefBitmap != null,
                    characterDescription = characterDescription,
                    headlineTextPt = headlineInput,
                )
            }
            val masterThumbFileName = remember(video.title) {
                MarkdownExportHelper.safeFileName("THUMBNAIL_MASTER", video.title)
            }
            CorrectionMarkdownActionCard(
                title = "Prompt Mestre da Capa (.md)",
                subtitle = "Junta TUDO da análise + capa do concorrente para gerar uma capa superior em qualquer IA.",
                fileName = masterThumbFileName,
                markdown = masterThumbMd,
                testTagPrefix = "cover_master",
            )

            val competitorThumbUrl = video.highResThumbnailUrl.ifBlank { video.thumbnailUrl }
            if (competitorThumbUrl.startsWith("https://")) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(competitorThumbUrl)))
                        }.onFailure {
                            Toast.makeText(context, "Não foi possível abrir a imagem do concorrente.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cover_open_competitor_thumb_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = SignalAmber,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Abrir capa do concorrente (para salvar/anexar)",
                        style = MaterialTheme.typography.labelLarge,
                        color = WarmWhite,
                        maxLines = 1,
                    )
                }
            }

            AnimatedVisibility(visible = uiState is CoverStudioUiState.Error) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SignalCoral.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SignalCoral.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                ) {
                    Text(
                        text = (uiState as? CoverStudioUiState.Error)?.message.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = SignalCoral,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (generatedCoverBitmap != null) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.5.dp, SignalMint.copy(alpha = 0.7f), RoundedCornerShape(14.dp)),
                    ) {
                        Image(
                            bitmap = generatedCoverBitmap.asImageBitmap(),
                            contentDescription = "Capa personalizada 16:9 gerada",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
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
                            text = "Aplicada na prévia VOCÊ do Simulador de CTR acima!",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = SignalMint,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (isSaving) return@OutlinedButton
                                scope.launch {
                                    isSaving = true
                                    val uri = savedUri ?: saveBitmapToGallery(context, generatedCoverBitmap)
                                    isSaving = false
                                    if (uri != null) {
                                        savedUri = uri
                                        Toast.makeText(context, "Capa salva na galeria (Pictures/ViralLens).", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Não foi possível salvar a capa.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("cover_save_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = SignalCyan,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isSaving) "Salvando…" else "Salvar na galeria",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    val uri = savedUri ?: saveBitmapToGallery(context, generatedCoverBitmap)
                                    if (uri != null) {
                                        savedUri = uri
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/png"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        runCatching {
                                            context.startActivity(Intent.createChooser(shareIntent, "Compartilhar capa"))
                                        }
                                    } else {
                                        Toast.makeText(context, "Erro ao preparar imagem para compartilhar.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("cover_share_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SignalCyan,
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
                                text = "Compartilhar",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

private suspend fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Uri? =
    withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "virallens_capa_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ViralLens")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching null
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            } ?: return@runCatching null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val complete = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, complete, null, null)
            }
            uri
        }.getOrNull()
    }
