package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ChannelBrandKit
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@Composable
fun ChannelBrandKitCard(
    brandKit: ChannelBrandKit,
    onSave: (ChannelBrandKit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(!brandKit.isConfigured) }

    var channelName by remember(brandKit.updatedAtMillis) { mutableStateOf(brandKit.channelName) }
    var niche by remember(brandKit.updatedAtMillis) { mutableStateOf(brandKit.niche) }
    var visualStyleLock by remember(brandKit.updatedAtMillis) { mutableStateOf(brandKit.visualStyleLock) }
    var colorPalette by remember(brandKit.updatedAtMillis) { mutableStateOf(brandKit.colorPalette) }
    var voiceTone by remember(brandKit.updatedAtMillis) { mutableStateOf(brandKit.voiceTone) }
    var masterCharactersPrompt by remember(brandKit.updatedAtMillis) { mutableStateOf(brandKit.masterCharactersPrompt) }
    var endScreenSignature by remember(brandKit.updatedAtMillis) { mutableStateOf(brandKit.endScreenSignature) }

    LaunchedEffect(brandKit.updatedAtMillis) {
        if (brandKit.updatedAtMillis > 0L) {
            channelName = brandKit.channelName
            niche = brandKit.niche
            visualStyleLock = brandKit.visualStyleLock
            colorPalette = brandKit.colorPalette
            voiceTone = brandKit.voiceTone
            masterCharactersPrompt = brandKit.masterCharactersPrompt
            endScreenSignature = brandKit.endScreenSignature
        }
    }

    val accent = if (brandKit.isConfigured) SignalMint else SignalAmber

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.25.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .testTag("channel_brand_kit_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                onClick = { expanded = !expanded },
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.08f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("channel_brand_kit_toggle"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (brandKit.isConfigured) Icons.Rounded.CheckCircle else Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Identidade Fixa do Canal",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = WarmWhite,
                            )
                            NewFeatureBadge()
                        }
                        Text(
                            text = if (brandKit.isConfigured) {
                                "Ativa: ${brandKit.channelName.ifBlank { "Personalizada" }} • reutilizada nos Kits"
                            } else {
                                "Configure 1x para manter estilo, paleta e personagens iguais"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (brandKit.isConfigured) SignalMint else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Recolher identidade" else "Expandir identidade",
                        tint = accent,
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Salve a identidade visual e o tom do seu canal uma única vez. Ela é usada automaticamente no Kit de Publicação, Capítulos e Prompts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = channelName,
                            onValueChange = { channelName = it },
                            label = { Text("Nome do canal") },
                            placeholder = { Text("Ex.: Ponto Cego") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("brand_kit_name_input"),
                        )
                        OutlinedTextField(
                            value = niche,
                            onValueChange = { niche = it },
                            label = { Text("Nicho") },
                            placeholder = { Text("Ex.: Mistérios") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("brand_kit_niche_input"),
                        )
                    }

                    OutlinedTextField(
                        value = visualStyleLock,
                        onValueChange = { visualStyleLock = it },
                        label = { Text("Estilo visual fixo (em inglês para IA de imagem)") },
                        placeholder = { Text("Ex.: dark cinematic documentary, volumetric lighting, high contrast") },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("brand_kit_style_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = colorPalette,
                            onValueChange = { colorPalette = it },
                            label = { Text("Paleta fixa") },
                            placeholder = { Text("Preto, âmbar, ciano") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("brand_kit_palette_input"),
                        )
                        OutlinedTextField(
                            value = voiceTone,
                            onValueChange = { voiceTone = it },
                            label = { Text("Tom da narração") },
                            placeholder = { Text("Sério, misterioso") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("brand_kit_voice_input"),
                        )
                    }

                    OutlinedTextField(
                        value = masterCharactersPrompt,
                        onValueChange = { masterCharactersPrompt = it },
                        label = { Text("Personagens fixos (consistência em inglês, opcional)") },
                        placeholder = { Text("Ex.: narrator silhouette in dark trench coat, glowing amber rim light") },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("brand_kit_characters_input"),
                    )

                    OutlinedTextField(
                        value = endScreenSignature,
                        onValueChange = { endScreenSignature = it },
                        label = { Text("Frase de assinatura / tela final (opcional)") },
                        placeholder = { Text("Ex.: Mas o pior ficou fora das câmeras... clica aqui do lado.") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("brand_kit_endscreen_input"),
                    )

                    Button(
                        onClick = {
                            onSave(
                                ChannelBrandKit(
                                    channelName = channelName.trim(),
                                    niche = niche.trim(),
                                    visualStyleLock = visualStyleLock.trim(),
                                    colorPalette = colorPalette.trim(),
                                    voiceTone = voiceTone.trim(),
                                    masterCharactersPrompt = masterCharactersPrompt.trim(),
                                    endScreenSignature = endScreenSignature.trim(),
                                )
                            )
                            expanded = false
                            Toast.makeText(
                                context,
                                "Identidade fixa do canal salva!",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("brand_kit_save_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalMint,
                            contentColor = Obsidian,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Salvar Identidade Fixa",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
