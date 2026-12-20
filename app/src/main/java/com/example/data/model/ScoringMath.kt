package com.example.data.model

import kotlin.math.roundToInt

/**
 * Deterministic scoring formulas shared across analyzers, UI, and tests so
 * headline scores and verdict labels never contradict sub-pillar ratings.
 */
object ScoringMath {

    fun computeOverallViralScore(scores: ViralPillarScores): Int {
        val hook = scores.hookScore.coerceIn(0, 100)
        val thumb = scores.thumbnailScore.coerceIn(0, 100)
        val title = scores.titleScore.coerceIn(0, 100)
        val emotion = scores.emotionScore.coerceIn(0, 100)
        val retention = scores.retentionScore.coerceIn(0, 100)
        val share = scores.shareabilityScore.coerceIn(0, 100)
        return (
            hook * 0.20 +
                thumb * 0.18 +
                title * 0.17 +
                emotion * 0.15 +
                retention * 0.18 +
                share * 0.12
            ).roundToInt().coerceIn(0, 100)
    }

    fun classifyViralScore(score: Int): String = when {
        score >= 88 -> "Fenômeno Viral"
        score >= 74 -> "Explosão de Alcance"
        score >= 58 -> "Alta Tração"
        else -> "Crescimento Sólido"
    }

    fun computeCtrScore(curiosity: Int, clarity: Int, emotion: Int): Int {
        val c = curiosity.coerceIn(0, 100)
        val cl = clarity.coerceIn(0, 100)
        val e = emotion.coerceIn(0, 100)
        return (c * 0.35 + cl * 0.40 + e * 0.25).roundToInt().coerceIn(0, 100)
    }

    fun classifyCtrScore(score: Int): String = when {
        score >= 82 -> "Clique Magnético"
        score >= 68 -> "Bom Potencial"
        score >= 50 -> "Mediano"
        else -> "Fraco no Feed"
    }

    fun classifyBlueOceanScore(score: Int): String = when {
        score >= 70 -> "Oceano Azul"
        score >= 40 -> "Espaço Aberto"
        else -> "Mercado Saturado"
    }

    fun normalizeTitleKey(videoId: String, title: String): String {
        val normalized = title.trim().lowercase().replace(Regex("\\s+"), " ")
        return "$videoId::$normalized"
    }
}
