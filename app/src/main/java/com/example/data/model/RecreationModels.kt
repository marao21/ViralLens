package com.example.data.model

import androidx.compose.runtime.Immutable
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Computes a transparent, real-data Recreation Opportunity Score (0–99)
 * strictly from live YouTube video & channel metrics — prioritizing ideas
 * proven by small/medium channels (high outlier ratio), active velocity,
 * strong engagement, 3–20 min sweet-spot format, and foreign-to-BR arbitrage.
 */
object RecreationScoreCalculator {

    fun calculate(video: ViralVideo): Int {
        if (video.viewCount <= 0L) return 0

        // 1. Outlier Power (max 34 pts): high views relative to subscribers proves the IDEA wins, not fame.
        val outlierPts = if (video.hasSubscriberCount && video.subscriberCount > 0L) {
            val ratio = video.outlierRatio
            when {
                ratio >= 10.0 -> 34.0
                ratio >= 5.0 -> 28.0 + ((ratio - 5.0) / 5.0) * 6.0
                ratio >= 2.0 -> 20.0 + ((ratio - 2.0) / 3.0) * 8.0
                ratio >= 1.0 -> 13.0 + (ratio - 1.0) * 7.0
                ratio >= 0.4 -> 7.0 + ((ratio - 0.4) / 0.6) * 6.0
                else -> (ratio / 0.4) * 7.0
            }
        } else {
            // Neutral baseline if subscriber count is hidden
            14.0
        }

        // 2. Momentum / Velocity (max 22 pts): log-scaled views/hour
        val vph = video.viewsPerHour.toDouble()
        val velocityPts = if (vph > 0.0) {
            ((ln(vph + 1.0) / ln(250_000.0)) * 22.0).coerceIn(0.0, 22.0)
        } else {
            8.0
        }

        // 3. Emotional Engagement Rate (max 16 pts)
        val eng = video.engagementRatePercent
        val engagementPts = when {
            eng >= 6.0 -> 16.0
            eng >= 4.0 -> 12.0 + ((eng - 4.0) / 2.0) * 4.0
            eng >= 2.0 -> 7.0 + ((eng - 2.0) / 2.0) * 5.0
            eng >= 0.8 -> 3.0 + ((eng - 0.8) / 1.2) * 4.0
            else -> (eng / 0.8).coerceIn(0.0, 1.0) * 3.0
        }

        // 4. Recreation Format Sweet Spot (max 14 pts): 3–20 min is ideal for retention + solo/AI recreation
        val secs = video.durationSeconds
        val durationPts = when {
            secs in 300..900 -> 14.0 // 5–15 min gold zone
            secs in 180..1200 -> 11.0 // 3–20 min strong
            secs in 60..179 -> 7.0
            secs in 1201..1800 -> 8.0
            secs > 1800 -> 4.0
            else -> 7.0
        }

        // 5. Market Arbitrage Bonus (max 9 pts): proven foreign hits are less saturated in BR
        val country = video.effectiveCountryCode
        val arbitragePts = when {
            country == "BR" -> 3.0
            country == "PT" -> 5.0
            country.isNotBlank() && country != ViralRegion.GLOBAL_CODE -> 9.0
            else -> 4.0
        }

        // 6. Small/Medium Channel Proof Bonus (max 4 pts)
        val sizeBonus = when (video.channelTier) {
            ChannelTier.SMALL -> 4.0
            ChannelTier.MEDIUM -> 2.5
            ChannelTier.LARGE -> 0.5
            ChannelTier.UNKNOWN -> 1.5
        }

        val raw = outlierPts + velocityPts + engagementPts + durationPts + arbitragePts + sizeBonus
        return raw.roundToInt().coerceIn(20, 99)
    }

    fun labelFor(score: Int): String = when {
        score >= 82 -> "Aposta #1"
        score >= 70 -> "Alta chance"
        score >= 55 -> "Bom potencial"
        else -> "Moderado"
    }
}

@Immutable
data class RecreationContender(
    val videoId: String,
    val rank: Int,
    val chancePercent: Int,
    val viralAngleName: String,
    val readyTitlePt: String,
    val oneLineReason: String,
    val effortLevel: String,
)

@Immutable
data class RecreationRankingResult(
    val winnerVideoId: String,
    val winnerChancePercent: Int,
    val winnerHeadline: String,
    val whyWinnerBeatsOthers: String,
    val winningAngleName: String,
    val winningAnglePitch: String,
    val readyTitlePt: String,
    val first15SecHook: String,
    val effortLevel: String,
    val contenders: List<RecreationContender>,
    val evaluatedPoolLabel: String,
    val generatedAtMillis: Long = System.currentTimeMillis(),
)
