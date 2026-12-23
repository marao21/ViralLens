package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.DeepIntelligencePack
import com.example.data.model.Formatters
import com.example.data.model.ViralVideo
import com.example.ui.DeepIntelUiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeepIntelligenceSection(
    pack: DeepIntelligencePack,
    uiState: DeepIntelUiState,
    onRunInvestigation: () -> Unit,
    onWatchVideo: (ViralVideo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLoading = uiState is DeepIntelUiState.Loading

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    colors = listOf(SignalMint.copy(alpha = 0.7f), SignalAmber.copy(alpha = 0.6f))
                ),
                shape = RoundedCornerShape(22.dp),
            )
            .testTag("deep_intelligence_card"),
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
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SignalMint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Radar,
                        contentDescription = null,
                        tint = SignalMint,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Inteligência Agressiva • Dados Reais",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = SignalMint,
                    )
                    Text(
                        text = "Outlier vs. mediana, comentários, Oceano Azul BR, 5 países e espião do canal",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Button(
                onClick = onRunInvestigation,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("run_deep_intelligence_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalMint,
                    contentColor = Obsidian,
                ),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Obsidian,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Investigando dados reais…",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                } else {
                    Icon(
                        imageVector = if (pack.isPopulated) Icons.Rounded.Refresh else Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (pack.isPopulated) {
                            "Atualizar investigação profunda"
                        } else {
                            "Investigar canal, comentários & Brasil"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                }
            }

            AnimatedVisibility(visible = uiState is DeepIntelUiState.Loading) {
                val stage = (uiState as? DeepIntelUiState.Loading)?.stageMessage.orEmpty()
                val chars = (uiState as? DeepIntelUiState.Loading)?.generatedChars ?: 0
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SignalMint.copy(alpha = 0.09f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stage.ifBlank { "Coletando dados reais no YouTube…" },
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmWhite,
                        )
                        if (chars > 0) {
                            Text(
                                text = "Gerando diagnóstico • $chars caracteres",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalMint,
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = uiState is DeepIntelUiState.Error) {
                val msg = (uiState as? DeepIntelUiState.Error)?.message.orEmpty()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SignalCoral.copy(alpha = 0.1f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SignalCoral.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = SignalCoral,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(text = msg, style = MaterialTheme.typography.bodySmall, color = WarmWhite)
                    }
                }
            }

            if (pack.isPopulated) {
                // A. True Outlier vs Channel Median
                if (pack.channelOutlier.hasData) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    val out = pack.channelOutlier
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoGraph,
                                contentDescription = null,
                                tint = SignalMint,
                                modifier = Modifier.size(19.dp),
                            )
                            Text(
                                text = "1. Outlier Real (vs. mediana do canal)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = SignalMint,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MetricChipBox(
                                label = "Mediana (${out.sampleSize} víd.)",
                                value = Formatters.compactNumber(out.channelMedianViews),
                                accent = WarmWhite,
                                modifier = Modifier.weight(1f),
                            )
                            MetricChipBox(
                                label = "Outlier real",
                                value = Formatters.formatMultiplier(out.trueOutlierMultiplier),
                                accent = if (out.trueOutlierMultiplier >= 3.0) SignalMint else SignalAmber,
                                modifier = Modifier.weight(1f),
                            )
                            MetricChipBox(
                                label = "Hits 2×+",
                                value = "${out.recentViralCount}",
                                accent = if (out.recentViralCount >= 2) SignalCoral else SignalCyan,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // B. Channel Spy Pattern (Repeatable Explosive Channel)
                if (pack.channelSpy.isPopulated) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    val spy = pack.channelSpy
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "2. Espião do Canal",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = SignalCoral,
                            )
                            SignalBadge(
                                text = if (spy.isRepeatableChannel) "PADRÃO REPETÍVEL" else "VIRAL ISOLADO",
                                color = if (spy.isRepeatableChannel) SignalMint else SignalAmber,
                            )
                        }
                        Text(
                            text = spy.patternSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = WarmWhite,
                        )
                        if (spy.repeatableFormat.isNotBlank()) {
                            Text(
                                text = "Fórmula do canal: ${spy.repeatableFormat}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SignalCyan,
                            )
                        }
                        if (spy.bestDurationSweetSpot.isNotBlank()) {
                            SignalBadge(
                                text = "Duração vencedora: ${spy.bestDurationSweetSpot}",
                                color = SignalAmber,
                            )
                        }
                        if (pack.channelOutlier.topRecentVideos.isNotEmpty()) {
                            Text(
                                text = "Top vídeos recentes do canal (toque para assistir):",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            pack.channelOutlier.topRecentVideos.forEach { mv ->
                                MiniVideoRow(
                                    title = mv.title,
                                    subtitle = "${Formatters.compactNumber(mv.viewCount)} views • ${Formatters.formatMultiplier(mv.outlierVsMedian)} da mediana • ${Formatters.formatDuration(mv.durationIso)}",
                                    thumbnailUrl = mv.thumbnailUrl,
                                    badgeColor = if (mv.outlierVsMedian >= 2.0) SignalMint else SignalCyan,
                                    onClick = {
                                        onWatchVideo(
                                            ViralVideo(
                                                videoId = mv.videoId,
                                                title = mv.title,
                                                channelTitle = "Mesmo canal",
                                                thumbnailUrl = mv.thumbnailUrl,
                                                viewCount = mv.viewCount,
                                                durationIso = mv.durationIso,
                                            )
                                        )
                                    },
                                )
                            }
                        }
                    }
                }

                // C. Real Comment Mining
                if (pack.commentMining.isPopulated) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    val cm = pack.commentMining
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forum,
                                contentDescription = null,
                                tint = SignalAmber,
                                modifier = Modifier.size(19.dp),
                            )
                            Text(
                                text = "3. Comentários Reais (${cm.commentsAnalyzed} lidos)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = SignalAmber,
                            )
                        }
                        if (cm.sentimentSummary.isNotBlank()) {
                            Text(
                                text = cm.sentimentSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WarmWhite,
                            )
                        }
                        if (cm.whatAudienceLoved.isNotEmpty()) {
                            IntelListBox(
                                label = "O QUE O PÚBLICO AMOU",
                                items = cm.whatAudienceLoved,
                                accent = SignalMint,
                            )
                        }
                        if (cm.unansweredGaps.isNotEmpty()) {
                            IntelListBox(
                                label = "BRECHAS & PEDIDOS (OURO PARA SUPERAR)",
                                items = cm.unansweredGaps,
                                accent = SignalCoral,
                            )
                        }
                        if (cm.recurringPhrases.isNotEmpty()) {
                            Text(
                                text = "Palavras reais que o público usa:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                cm.recurringPhrases.forEach { phrase ->
                                    SignalBadge(text = "\"$phrase\"", color = SignalAmber)
                                }
                            }
                        }
                    }
                }

                // D. Brazil Blue Ocean Detector
                if (pack.brazilSaturation.isPopulated) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    val sat = pack.brazilSaturation
                    val satColor = when {
                        sat.blueOceanScore >= 75 -> SignalMint
                        sat.blueOceanScore >= 45 -> SignalAmber
                        else -> SignalCoral
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WaterDrop,
                                    contentDescription = null,
                                    tint = satColor,
                                    modifier = Modifier.size(19.dp),
                                )
                                Text(
                                    text = "4. Oceano Azul no Brasil",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = satColor,
                                )
                            }
                            SignalBadge(
                                text = "${sat.blueOceanScore}/100 • ${sat.verdictLabel}",
                                color = satColor,
                            )
                        }
                        if (sat.searchQueryPt.isNotBlank()) {
                            Text(
                                text = "Busca verificada no BR: \"${sat.searchQueryPt}\" (${sat.similarVideosFound} encontrados)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (sat.topBrViews > 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MetricChipBox(
                                    label = "Maior no BR",
                                    value = Formatters.compactNumber(sat.topBrViews),
                                    accent = WarmWhite,
                                    modifier = Modifier.weight(1f),
                                )
                                MetricChipBox(
                                    label = "Média BR",
                                    value = Formatters.compactNumber(sat.avgBrViews),
                                    accent = satColor,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        if (sat.strategicAdvice.isNotBlank()) {
                            Text(
                                text = sat.strategicAdvice,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WarmWhite,
                            )
                        }
                        if (sat.competitors.isNotEmpty()) {
                            Text(
                                text = "Principais concorrentes encontrados no Brasil:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            sat.competitors.take(4).forEach { comp ->
                                MiniVideoRow(
                                    title = comp.title,
                                    subtitle = "${comp.channelTitle} • ${Formatters.compactNumber(comp.viewCount)} views",
                                    thumbnailUrl = comp.thumbnailUrl,
                                    badgeColor = SignalCyan,
                                    onClick = {
                                        onWatchVideo(
                                            ViralVideo(
                                                videoId = comp.videoId,
                                                title = comp.title,
                                                channelTitle = comp.channelTitle,
                                                thumbnailUrl = comp.thumbnailUrl,
                                                viewCount = comp.viewCount,
                                                regionCode = "BR",
                                            )
                                        )
                                    },
                                )
                            }
                        }
                    }
                }

                // E. Multi-Country Presence Check ("Já existe em outros países?")
                if (pack.globalPresence.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    val availableCountries = pack.globalPresence
                        .filter { it.isAvailableToMake }
                        .map { it.countryName.substringBefore(" (") }
                    val strongCountries = pack.globalPresence
                        .filter { !it.isAvailableToMake }
                        .map { it.countryName.substringBefore(" (") }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "5. Já existe em outros países?",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = SignalCyan,
                        )
                        val summaryLine = buildString {
                            if (availableCountries.isNotEmpty()) {
                                append("Mais livre em: ${availableCountries.joinToString(", ")}")
                            }
                            if (strongCountries.isNotEmpty()) {
                                if (isNotEmpty()) append(" • ")
                                append("Já existe forte em: ${strongCountries.joinToString(", ")}")
                            }
                        }
                        if (summaryLine.isNotBlank()) {
                            Text(
                                text = summaryLine,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = if (availableCountries.isNotEmpty()) SignalMint else SignalAmber,
                            )
                        }
                        Text(
                            text = "Verifica o tema central em 5 mercados (mesmo em ângulos diferentes) com dados reais do YouTube.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        pack.globalPresence.forEach { cp ->
                            val badgeColor = when {
                                cp.statusLabel.startsWith("Livre") -> SignalMint
                                cp.statusLabel.startsWith("Pouca") -> SignalCyan
                                cp.statusLabel.startsWith("Moderado") -> SignalAmber
                                else -> SignalCoral
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Obsidian.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, badgeColor.copy(alpha = 0.36f), RoundedCornerShape(12.dp))
                                    .testTag("country_presence_${cp.countryCode}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = cp.countryName,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = WarmWhite,
                                        )
                                        SignalBadge(
                                            text = cp.statusLabel,
                                            color = badgeColor,
                                        )
                                    }
                                    val statsLine = if (cp.topViews > 0L) {
                                        "${cp.similarVideosFound} parecidos • maior: ${Formatters.compactNumber(cp.topViews)} views"
                                    } else {
                                        "${cp.similarVideosFound} parecidos encontrados"
                                    }
                                    Text(
                                        text = "Busca: \"${cp.searchQuery}\" • $statsLine",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    cp.topMatches.forEach { match ->
                                        MiniVideoRow(
                                            title = match.title,
                                            subtitle = "${match.channelTitle} • ${Formatters.compactNumber(match.viewCount)} views",
                                            thumbnailUrl = match.thumbnailUrl,
                                            badgeColor = badgeColor,
                                            onClick = {
                                                onWatchVideo(
                                                    ViralVideo(
                                                        videoId = match.videoId,
                                                        title = match.title,
                                                        channelTitle = match.channelTitle,
                                                        thumbnailUrl = match.thumbnailUrl,
                                                        viewCount = match.viewCount,
                                                        regionCode = cp.countryCode,
                                                    )
                                                )
                                            },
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
private fun IntelListBox(
    label: String,
    items: List<String>,
    accent: Color,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.08f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
            )
            items.forEach { item ->
                Text(
                    text = "• $item",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmWhite,
                )
            }
        }
    }
}

@Composable
private fun MiniVideoRow(
    title: String,
    subtitle: String,
    thumbnailUrl: String,
    badgeColor: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(88.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(26.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Obsidian.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Assistir vídeo",
                        tint = WarmWhite,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = WarmWhite,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
