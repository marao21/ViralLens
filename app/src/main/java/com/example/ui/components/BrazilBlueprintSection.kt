package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BrazilZeroSubBlueprint
import com.example.ui.BrazilAdaptUiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@Composable
fun BrazilBlueprintSection(
    blueprint: BrazilZeroSubBlueprint,
    originCountryLabel: String,
    nicheInput: String,
    uiState: BrazilAdaptUiState,
    onNicheInputChange: (String) -> Unit,
    onAdaptForNiche: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var copiedTitle by remember { mutableStateOf<String?>(null) }
    val isLoading = uiState is BrazilAdaptUiState.Loading

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .border(1.5.dp, SignalAmber.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .testTag("brazil_blueprint_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SignalAmber.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = SignalAmber,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Plano Brasil • Canal 0 Inscritos",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = SignalAmber,
                    )
                    Text(
                        text = "Como adaptar de $originCountryLabel e superar o original do zero",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (blueprint.targetNicheApplied.isNotBlank()) {
                SignalBadge(
                    text = "Adaptado para o nicho: ${blueprint.targetNicheApplied}",
                    color = SignalMint,
                )
            }

            // Niche selector: system suggestions + custom user niche input
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (blueprint.adaptableNiches.isNotEmpty()) {
                        Text(
                            text = "Nichos sugeridos que combinam com este viral:",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = SignalAmber,
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(end = 4.dp),
                        ) {
                            items(blueprint.adaptableNiches) { niche ->
                                val selected = nicheInput.equals(niche, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { onNicheInputChange(niche) },
                                    label = {
                                        Text(
                                            text = niche,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SignalAmber.copy(alpha = 0.24f),
                                        selectedLabelColor = SignalAmber,
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Quer adaptar para o seu nicho específico?",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = SignalAmber,
                        )
                    }

                    OutlinedTextField(
                        value = nicheInput,
                        onValueChange = onNicheInputChange,
                        placeholder = {
                            Text("Digite o seu nicho (ex.: finanças, fitness, culinária…)")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("brazil_niche_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SignalAmber,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        ),
                    )

                    Button(
                        onClick = { onAdaptForNiche(nicheInput.trim()) },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("brazil_adapt_niche_button"),
                        shape = RoundedCornerShape(12.dp),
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
                                text = "Adaptando plano…",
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
                                text = if (nicheInput.isNotBlank()) {
                                    "Adaptar Plano Brasil para \"${nicheInput.trim()}\""
                                } else {
                                    "Sugerir nichos e atualizar Plano Brasil"
                                },
                                maxLines = 1,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }

                    AnimatedVisibility(visible = uiState is BrazilAdaptUiState.Loading) {
                        val chars = (uiState as? BrazilAdaptUiState.Loading)?.generatedChars ?: 0
                        Text(
                            text = if (chars > 0) {
                                "Gerando títulos, gancho e estratégia • $chars caracteres"
                            } else {
                                "Personalizando o plano para o Brasil…"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    AnimatedVisibility(visible = uiState is BrazilAdaptUiState.Error) {
                        val msg = (uiState as? BrazilAdaptUiState.Error)?.message.orEmpty()
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = SignalCoral,
                        )
                    }
                }
            }

            if (blueprint.culturalBridge.isNotBlank()) {
                BrazilSubInsight(
                    icon = Icons.Rounded.Public,
                    label = "Adaptação cultural ($originCountryLabel → Brasil)",
                    body = blueprint.culturalBridge,
                    accent = SignalAmber,
                )
            }

            if (blueprint.howToMakeItBetter.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Como fazer MELHOR que o original",
                        style = MaterialTheme.typography.labelLarge,
                        color = SignalMint,
                    )
                    blueprint.howToMakeItBetter.forEachIndexed { idx, improvement ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = "${idx + 1}.",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = SignalMint,
                            )
                            Text(
                                text = improvement,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            if (blueprint.zeroSubTitleSuggestions.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "3 títulos prontos em PT-BR (para 0 inscritos)",
                        style = MaterialTheme.typography.labelLarge,
                        color = SignalCyan,
                    )
                    blueprint.zeroSubTitleSuggestions.forEach { titleOption ->
                        val isCopied = copiedTitle == titleOption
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
                                    text = titleOption,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = WarmWhite,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(titleOption))
                                        copiedTitle = titleOption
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

            if (blueprint.zeroSubThumbnailConcept.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                BrazilSubInsight(
                    icon = Icons.Rounded.ImageSearch,
                    label = "Thumbnail ideal sem rosto famoso",
                    body = blueprint.zeroSubThumbnailConcept,
                    accent = SignalCyan,
                )
            }

            if (blueprint.zeroSubFirst15Seconds.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SignalCoral.copy(alpha = 0.09f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SignalCoral.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Roteiro pronto: primeiros 15 segundos",
                            style = MaterialTheme.typography.labelLarge,
                            color = SignalCoral,
                        )
                        Text(
                            text = blueprint.zeroSubFirst15Seconds,
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = WarmWhite,
                        )
                    }
                }
            }

            if (blueprint.zeroSubLaunchStrategy.isNotBlank()) {
                BrazilSubInsight(
                    icon = Icons.Rounded.RocketLaunch,
                    label = "Estratégia de lançamento (0 inscritos)",
                    body = blueprint.zeroSubLaunchStrategy,
                    accent = SignalMint,
                )
            }

            if (blueprint.biggestMistakeToAvoid.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SignalAmber.copy(alpha = 0.1f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SignalAmber.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = SignalAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Erro nº 1 a evitar",
                                style = MaterialTheme.typography.labelMedium,
                                color = SignalAmber,
                            )
                            Text(
                                text = blueprint.biggestMistakeToAvoid,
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

@Composable
private fun BrazilSubInsight(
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
