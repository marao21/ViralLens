package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ViralPillarScores
import com.example.ui.theme.HairlineDark
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun scoreAccentColor(score: Int): Color = when {
    score >= 88 -> SignalCoral
    score >= 74 -> SignalAmber
    score >= 58 -> SignalCyan
    else -> SignalMint
}

/** Semantic color ramp for CTR / quality ratings (high = green, low = red/coral). */
fun ctrScoreAccentColor(score: Int): Color = when {
    score >= 82 -> SignalMint
    score >= 68 -> SignalCyan
    score >= 50 -> SignalAmber
    else -> SignalCoral
}

@Composable
fun ViralScoreGauge(
    score: Int,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    strokeWidth: Dp = 7.dp,
    showLabel: Boolean = true,
) {
    var animated by remember(score) { mutableStateOf(false) }
    LaunchedEffect(score) { animated = true }
    val progress by animateFloatAsState(
        targetValue = if (animated) (score.coerceIn(0, 100) / 100f) else 0f,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "viral_gauge_progress",
    )

    val primaryAccent = scoreAccentColor(score)
    val trackColor = MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(SignalAmber, primaryAccent, SignalCoral, SignalAmber),
                ),
                startAngle = 135f,
                sweepAngle = 270f * progress,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = score.toString(),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = if (size >= 84.dp) 26.sp else 18.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (showLabel) {
                Text(
                    text = "SCORE",
                    style = MaterialTheme.typography.labelSmall,
                    color = primaryAccent,
                )
            }
        }
    }
}

@Composable
fun ViralRadarChart(
    scores: ViralPillarScores,
    modifier: Modifier = Modifier,
) {
    val entries = remember(scores) {
        listOf(
            "Gancho" to scores.hookScore,
            "Thumb" to scores.thumbnailScore,
            "Título" to scores.titleScore,
            "Emoção" to scores.emotionScore,
            "Retenção" to scores.retentionScore,
            "Viral/Share" to scores.shareabilityScore,
        )
    }

    var animated by remember(scores) { mutableStateOf(false) }
    LaunchedEffect(scores) { animated = true }
    val scale by animateFloatAsState(
        targetValue = if (animated) 1f else 0.25f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "radar_scale",
    )

    val gridColor = HairlineDark
    val fillBrush = Brush.radialGradient(
        colors = listOf(SignalCoral.copy(alpha = 0.42f), SignalAmber.copy(alpha = 0.14f))
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .size(186.dp)
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = size.minDimension * 0.44f
                val count = entries.size

                fun vertex(index: Int, radiusFraction: Float): Offset {
                    val angle = (-PI / 2.0) + (2.0 * PI * index / count)
                    return Offset(
                        x = center.x + (cos(angle) * maxRadius * radiusFraction).toFloat(),
                        y = center.y + (sin(angle) * maxRadius * radiusFraction).toFloat(),
                    )
                }

                // Concentric hexagonal grid rings
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { ring ->
                    val ringPath = Path().apply {
                        for (i in 0 until count) {
                            val pt = vertex(i, ring)
                            if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                        }
                        close()
                    }
                    drawPath(ringPath, color = gridColor, style = Stroke(width = 1.dp.toPx()))
                }

                // Radial spokes
                for (i in 0 until count) {
                    val outer = vertex(i, 1f)
                    drawLine(
                        color = gridColor.copy(alpha = 0.7f),
                        start = center,
                        end = outer,
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                // Data polygon
                val dataPath = Path().apply {
                    entries.forEachIndexed { idx, (_, value) ->
                        val frac = ((value.coerceIn(0, 100) / 100f) * scale).coerceAtLeast(0.08f)
                        val pt = vertex(idx, frac)
                        if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                    }
                    close()
                }
                drawPath(dataPath, brush = fillBrush)
                drawPath(
                    dataPath,
                    color = SignalCoral,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )

                // Vertex dots
                entries.forEachIndexed { idx, (_, value) ->
                    val frac = ((value.coerceIn(0, 100) / 100f) * scale).coerceAtLeast(0.08f)
                    val pt = vertex(idx, frac)
                    drawCircle(color = SignalAmber, radius = 4.dp.toPx(), center = pt)
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Compact crisp pillar bars underneath
        entries.chunked(2).forEach { rowPair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowPair.forEach { (label, value) ->
                    PillarBarItem(
                        label = label,
                        score = value,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun PillarBarItem(
    label: String,
    score: Int,
    modifier: Modifier = Modifier,
) {
    val accent = scoreAccentColor(score)
    var animated by remember(score) { mutableStateOf(false) }
    LaunchedEffect(score) { animated = true }
    val progress by animateFloatAsState(
        targetValue = if (animated) (score.coerceIn(0, 100) / 100f) else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "pillar_bar",
    )

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "$score",
                style = MaterialTheme.typography.labelMedium,
                color = accent,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.outlineVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(accent.copy(alpha = 0.7f), accent)
                        )
                    ),
            )
        }
    }
}

@Composable
fun SignalBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
fun MetricChipBox(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = accent,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
