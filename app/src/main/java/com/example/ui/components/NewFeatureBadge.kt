package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@Composable
fun NewFeatureBadge(
    label: String = "NOVO",
    color: Color = SignalMint,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color,
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Obsidian,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

data class NewFeatureShortcut(
    val number: String,
    val title: String,
    val locationLabel: String,
    val accent: Color,
    val onTap: (() -> Unit)? = null,
)

@Composable
fun WhatsNewGuideCard(
    shortcuts: List<NewFeatureShortcut>,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(true) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SignalMint.copy(alpha = 0.08f),
        modifier = modifier
            .fillMaxWidth()
            .border(1.5.dp, SignalMint.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            .testTag("whats_new_guide_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                onClick = { expanded = !expanded },
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("whats_new_guide_toggle"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(SignalMint.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = SignalMint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "6 Funções Novas Adicionadas",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = WarmWhite,
                            )
                            NewFeatureBadge(label = "NOVO")
                        }
                        Text(
                            text = "Toque em um item abaixo para ir direto ou veja onde fica.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Recolher novidades" else "Mostrar novidades",
                        tint = SignalMint,
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    shortcuts.forEach { item ->
                        Surface(
                            onClick = { item.onTap?.invoke() },
                            enabled = item.onTap != null,
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, item.accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(item.accent.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = item.number,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = item.accent,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = WarmWhite,
                                    )
                                    Text(
                                        text = item.locationLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = item.accent,
                                    )
                                }
                                if (item.onTap != null) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Ir para ${item.title}",
                                        tint = item.accent,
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

fun defaultNewFeatureShortcuts(
    onGoBrandKit: () -> Unit,
    onGoVideoTranscript: () -> Unit,
    onGoAbTest: () -> Unit,
    onGoStudioAudit: () -> Unit,
): List<NewFeatureShortcut> = listOf(
    NewFeatureShortcut(
        number = "1",
        title = "Identidade Fixa do Canal",
        locationLabel = "Aqui nesta tela • toque para ir",
        accent = SignalMint,
        onTap = onGoBrandKit,
    ),
    NewFeatureShortcut(
        number = "2",
        title = "Fala / roteiro opcional (> 14 MB)",
        locationLabel = "Aqui • em Subir Meu Vídeo • toque para ir",
        accent = SignalCyan,
        onTap = onGoVideoTranscript,
    ),
    NewFeatureShortcut(
        number = "3",
        title = "Teste A/B de 2 Capas + Títulos",
        locationLabel = "Aqui nesta tela • toque para ir",
        accent = SignalAmber,
        onTap = onGoAbTest,
    ),
    NewFeatureShortcut(
        number = "4",
        title = "Analisador de Prints do YouTube Studio",
        locationLabel = "Aqui no final • toque para ir",
        accent = SignalMint,
        onTap = onGoStudioAudit,
    ),
    NewFeatureShortcut(
        number = "5",
        title = "Kit de Publicação + Open Loops + .SRT",
        locationLabel = "Abra qualquer vídeo → Detalhes do vídeo",
        accent = SignalCyan,
        onTap = null,
    ),
    NewFeatureShortcut(
        number = "6",
        title = "Validador Rápido de Gancho (0–15s)",
        locationLabel = "Abra qualquer vídeo → Avaliador Pré-Publicação",
        accent = SignalAmber,
        onTap = null,
    ),
)
