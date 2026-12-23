package com.example.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class CharacterSheet(
    val name: String = "",
    val appearance: String = "",
    val outfit: String = "",
    val expressionStyle: String = "",
    val negativePrompt: String = "",
)

@Immutable
data class ProductionScene(
    val sceneNumber: Int,
    val timeRange: String,
    val shotType: String,
    val voiceScriptPt: String,
    val aiVideoPrompt: String,
    val sfxAndTransition: String,
    val onScreenText: String = "",
    val brollKeywordsEn: String = "",
    val aiImagePrompt: String = "",
) {
    val effectiveBrollKeywords: String
        get() = BrollFinderHelper.resolveKeywords(this)

    val effectiveImagePrompt: String
        get() = aiImagePrompt.ifBlank { aiVideoPrompt }
}

data class SceneTimeSlot(
    val sceneNumber: Int,
    val startSec: Int,
    val endSec: Int,
) {
    val timeRangeLabel: String
        get() = "${ScenePlanHelper.formatMmSs(startSec)}–${ScenePlanHelper.formatMmSs(endSec)}"
}

object ScenePlanHelper {
    const val BATCH_SIZE = 8

    fun formatMmSs(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
    }

    /**
     * Computes realistic sequential scene count covering 100% of the video's duration:
     * - Short (< 60s): 6–8 scenes
     * - 1–3 min: ~10s per scene
     * - 3–7 min (e.g., 5 min = 300s): ~12s per scene (5 min -> 25 scenes)
     * - 7–12 min (e.g., 8 min = 480s): ~15s per scene (8 min -> 32 scenes)
     * - > 12 min: capped at 40 sequential scenes covering start to finish
     */
    fun computeSlots(durationSeconds: Int): List<SceneTimeSlot> {
        val safeDuration = durationSeconds.takeIf { it > 0 } ?: 180
        val targetCount = when {
            safeDuration <= 60 -> (safeDuration / 8).coerceIn(6, 8)
            safeDuration <= 180 -> (safeDuration / 10).coerceIn(10, 18)
            safeDuration <= 420 -> (safeDuration / 12).coerceIn(16, 32)
            safeDuration <= 720 -> (safeDuration / 15).coerceIn(28, 40)
            else -> 40
        }
        val slots = ArrayList<SceneTimeSlot>(targetCount)
        for (i in 0 until targetCount) {
            val start = (i * safeDuration) / targetCount
            val end = ((i + 1) * safeDuration) / targetCount
            slots.add(
                SceneTimeSlot(
                    sceneNumber = i + 1,
                    startSec = start,
                    endSec = end.coerceAtLeast(start + 1),
                )
            )
        }
        return slots
    }
}

object BrollFinderHelper {
    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "that", "this", "from", "into", "over", "under",
        "your", "his", "her", "their", "our", "its", "are", "was", "were", "has", "have",
        "wearing", "same", "consistent", "identical", "exact", "style", "locked", "fixed",
        "cinematic", "photorealistic", "hyperrealistic", "realistic", "ultra", "detailed",
        "high", "quality", "resolution", "sharp", "focus", "bokeh", "depth", "field",
        "lighting", "light", "lit", "dramatic", "moody", "soft", "warm", "cool", "dark",
        "bright", "contrast", "shadows", "highlights", "glow", "glowing", "neon", "hdr",
        "color", "colors", "grading", "graded", "palette", "aesthetic", "look", "film",
        "grain", "lens", "mm", "camera", "shot", "shots", "close", "closeup", "medium",
        "wide", "extreme", "angle", "view", "frame", "framing", "composition", "aspect",
        "ratio", "vertical", "horizontal", "motion", "slow", "fast", "zoom", "pan", "tilt",
        "dolly", "tracking", "handheld", "static", "smooth", "push", "pull", "cut",
        "render", "rendered", "unreal", "engine", "octane", "pixar", "anime", "cartoon",
        "illustration", "character", "protagonist", "subject", "background", "foreground",
        "scene", "video", "clip", "image", "frame", "seconds", "second", "transition",
        "subtle", "slight", "slightly", "very", "more", "most", "like", "near", "next",
        "while", "then", "also", "only", "both", "each", "every", "other", "another",
        "appears", "looking", "shows", "showing", "visible", "keeps", "holding", "moves",
    )

    private val NON_ALNUM_SPLIT = Regex("[^a-zA-Z0-9]+")

    fun resolveKeywords(scene: ProductionScene): String {
        val explicit = scene.brollKeywordsEn
            .replace(',', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
        if (explicit.isNotBlank()) return explicit.take(60)

        val promptWords = scene.aiVideoPrompt
            .lowercase()
            .split(NON_ALNUM_SPLIT)
            .filter { token ->
                token.length >= 3 &&
                    token !in STOP_WORDS &&
                    !token.endsWith("k") &&
                    !token.all(Char::isDigit)
            }
            .distinct()
            .take(3)
        if (promptWords.isNotEmpty()) return promptWords.joinToString(" ")

        return scene.onScreenText.ifBlank { scene.voiceScriptPt }
            .split(Regex("\\s+"))
            .filter { it.length >= 3 }
            .take(3)
            .joinToString(" ")
            .trim()
            .ifBlank { "youtube background" }
    }

    private fun encodeQuery(query: String): String =
        java.net.URLEncoder.encode(query.trim().ifBlank { "youtube" }, "UTF-8")
            .replace("+", "%20")

    fun pexelsVideoUrl(keywords: String): String =
        "https://www.pexels.com/search/videos/${encodeQuery(keywords)}/"

    fun pixabayVideoUrl(keywords: String): String =
        "https://pixabay.com/videos/search/${encodeQuery(keywords)}/"

    fun mixkitVideoUrl(keywords: String): String {
        val primaryWord = keywords
            .lowercase()
            .split(NON_ALNUM_SPLIT)
            .firstOrNull { it.length >= 3 && it !in STOP_WORDS }
        return if (primaryWord != null) {
            "https://mixkit.co/free-stock-videos/$primaryWord/"
        } else {
            "https://mixkit.co/free-stock-videos/"
        }
    }

    val capcutMontageSteps: List<String> = listOf(
        "Grave ou gere a narração primeiro (a voz define o tempo exato de cada cena).",
        "Importe o áudio no CapCut ou VN e corte todos os silêncios.",
        "Para cada frase (a cada 3–5s), adicione 1 clipe (Pexels/Pixabay/Mixkit) ou imagem com zoom lento.",
        "Use os prompts IA copiados só nos momentos mais fortes do vídeo (gancho e virada).",
        "Ative legendas automáticas e mantenha a música de fundo bem abaixo da voz.",
        "Exporte em MP4 · 1080p · 30fps (sem marca d'água).",
    )
}

@Immutable
data class ProductionProjectPack(
    val projectTitle: String = "",
    val basedOnAngle: String = "",
    val targetDuration: String = "",
    val masterAiInstruction: String = "",
    val whatMadeItViral: List<String> = emptyList(),
    val keepVsChangeSummary: String = "",
    val titleOptions: List<String> = emptyList(),
    val visualStyleLock: String = "",
    val characterSheet: CharacterSheet = CharacterSheet(),
    val thumbnailPrompt: String = "",
    val voiceDirection: String = "",
    val editingAndPacingGuide: String = "",
    val scenes: List<ProductionScene> = emptyList(),
    val errorPreventionChecklist: List<String> = emptyList(),
    val targetSceneCount: Int = 0,
    val generatedAtMillis: Long = System.currentTimeMillis(),
) {
    val isPopulated: Boolean
        get() = projectTitle.isNotBlank() ||
            scenes.isNotEmpty() ||
            visualStyleLock.isNotBlank() ||
            masterAiInstruction.isNotBlank()

    fun suggestedMarkdownFileName(video: ViralVideo): String {
        val rawTitle = projectTitle.ifBlank { video.title }.ifBlank { "projeto" }
        val normalized = java.text.Normalizer.normalize(rawTitle, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(java.util.Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(42)
            .trimEnd('-')
            .ifBlank { "projeto" }
        return "virallens-$normalized.md"
    }

    fun toFullVoiceScript(): String = buildString {
        if (projectTitle.isNotBlank()) {
            appendLine("ROTEIRO DE ÁUDIO COMPLETO — $projectTitle")
            if (targetDuration.isNotBlank()) appendLine("Duração alvo: $targetDuration | Cenas: ${scenes.size}")
            appendLine()
        }
        scenes.forEach { scene ->
            val speech = scene.voiceScriptPt.trim()
            if (speech.isNotBlank()) {
                appendLine("[Cena ${scene.sceneNumber} | ${scene.timeRange}]")
                appendLine(speech)
                appendLine()
            }
        }
    }.trimEnd()

    fun toAllImagePrompts(): String = buildString {
        if (projectTitle.isNotBlank()) {
            appendLine("TODOS OS PROMPTS DE IMAGEM — $projectTitle")
            if (visualStyleLock.isNotBlank()) {
                appendLine("Trava visual fixa: $visualStyleLock")
            }
            if (characterSheet.negativePrompt.isNotBlank()) {
                appendLine("Negative prompt: ${characterSheet.negativePrompt}")
            }
            appendLine()
        }
        scenes.forEach { scene ->
            val prompt = scene.effectiveImagePrompt.trim()
            if (prompt.isNotBlank()) {
                appendLine("CENA ${scene.sceneNumber} (${scene.timeRange} — ${scene.shotType}):")
                appendLine(prompt)
                appendLine()
            }
        }
    }.trimEnd()

    /**
     * Formats the complete project blueprint as a self-contained `VIDEO.md` specification
     * combining real YouTube API proof, viral DNA, audience comment insights, Brazil Blue
     * Ocean data, our chosen angle, locked character sheet, sequential AI scene prompts,
     * and master execution instructions for PC AI agents, rea-video, Flow, Veo, or Kling.
     */
    fun toVideoMarkdown(video: ViralVideo, analysis: ViralAnalysis): String = buildString {
        appendLine("# VIDEO.md — ${projectTitle.ifBlank { video.title }}")
        appendLine()

        if (masterAiInstruction.isNotBlank()) {
            appendLine("## 0. Instrução Master para a IA (colar no seu agente de vídeo)")
            appendLine(masterAiInstruction)
            appendLine()
        }

        appendLine("## 1. Base Real da API do YouTube (Evidência Viral)")
        appendLine("- **Referência viral:** ${video.title} (${video.youtubeUrl})")
        appendLine("- **Canal ref.:** ${video.channelTitle} (${video.channelTier.label}) | País: ${video.effectiveCountryName}")
        appendLine("- **Métricas reais:** ${Formatters.compactNumber(video.viewCount)} views | ${Formatters.compactNumber(video.likeCount)} likes | ${Formatters.compactNumber(video.commentCount)} comentários | Engajamento: ${String.format(java.util.Locale.US, "%.2f", video.engagementRatePercent)}%")
        if (video.viewsPerHour > 0L) {
            appendLine("- **Velocidade:** ${Formatters.compactNumber(video.viewsPerHour)} views/hora | Sinal: ${video.viralSignalReason}")
        }
        if (video.hasSubscriberCount && video.subscriberCount > 0L) {
            appendLine("- **Outlier (views / inscritos):** ${String.format(java.util.Locale.US, "%.1f", video.outlierRatio)}x (${Formatters.compactNumber(video.subscriberCount)} inscritos)")
        }
        val channelOutlier = analysis.deepIntelligence.channelOutlier
        if (channelOutlier.hasData) {
            appendLine("- **Outlier vs mediana do canal:** ${String.format(java.util.Locale.US, "%.1f", channelOutlier.trueOutlierMultiplier)}x (mediana: ${Formatters.compactNumber(channelOutlier.channelMedianViews)} views em ${channelOutlier.sampleSize} vídeos)")
        }
        val brSat = analysis.deepIntelligence.brazilSaturation
        if (brSat.isPopulated) {
            appendLine("- **Mercado Brasil (Oceano Azul):** ${brSat.blueOceanScore}/100 — ${brSat.verdictLabel} (${brSat.similarVideosFound} concorrentes encontrados)")
        }
        val globalPresence = analysis.deepIntelligence.globalPresence
        if (globalPresence.isNotEmpty()) {
            appendLine("- **Presença em 5 países (tema central, mesmo em ângulos diferentes):**")
            globalPresence.forEach { cp ->
                val topViewsStr = if (cp.topViews > 0L) " | maior: ${Formatters.compactNumber(cp.topViews)} views" else ""
                appendLine("  - ${cp.countryName}: **${cp.statusLabel}** (busca: \"${cp.searchQuery}\" | ${cp.similarVideosFound} parecidos$topViewsStr)")
            }
        }
        if (video.tags.isNotEmpty()) {
            appendLine("- **Tags originais:** ${video.tags.take(10).joinToString(", ")}")
        }
        appendLine("- **Nicho:** ${analysis.detectedNiche.ifBlank { video.nicheLabel }} | Score Viral: ${analysis.overallViralScore}/100 (${analysis.classification})")
        if (basedOnAngle.isNotBlank()) {
            appendLine("- **Nosso ângulo escolhido:** $basedOnAngle")
        }
        if (targetDuration.isNotBlank()) {
            appendLine("- **Duração alvo:** $targetDuration")
        }
        appendLine()

        appendLine("## 2. O Que Fez Este Vídeo Viralizar")
        if (whatMadeItViral.isNotEmpty()) {
            whatMadeItViral.forEach { appendLine("- $it") }
        }
        if (analysis.hookFirst30Seconds.isNotBlank()) {
            appendLine("- **Gancho original:** ${analysis.hookFirst30Seconds}")
        }
        if (analysis.retentionStructure.isNotBlank()) {
            appendLine("- **Retenção original:** ${analysis.retentionStructure}")
        }
        if (analysis.thumbnailVisualAnalysis.isNotBlank()) {
            appendLine("- **Capa original:** ${analysis.thumbnailVisualAnalysis}")
        }
        if (analysis.titlePsychology.isNotBlank()) {
            appendLine("- **Psicologia do título:** ${analysis.titlePsychology}")
        }
        if (analysis.emotionalTriggers.isNotEmpty()) {
            val triggers = analysis.emotionalTriggers.take(4)
                .joinToString(" | ") { "${it.name} (${it.intensity}/100)" }
            appendLine("- **Gatilhos emocionais:** $triggers")
        }
        val cm = analysis.deepIntelligence.commentMining
        if (cm.whatAudienceLoved.isNotEmpty()) {
            appendLine("- **O que o público AMOU (comentários reais):** ${cm.whatAudienceLoved.take(4).joinToString("; ")}")
        }
        if (cm.unansweredGaps.isNotEmpty()) {
            appendLine("- **Lacunas/pedidos reais do público (explorar no nosso vídeo):** ${cm.unansweredGaps.take(4).joinToString("; ")}")
        }
        appendLine()

        val hasAngleDiff = keepVsChangeSummary.isNotBlank() ||
            analysis.anglePivotPlan.whatToKeep.isNotEmpty() ||
            analysis.anglePivotPlan.whatToChange.isNotEmpty()
        if (hasAngleDiff) {
            appendLine("## 3. Nosso Ângulo — O Que Manter vs O Que Mudar")
            if (keepVsChangeSummary.isNotBlank()) {
                appendLine(keepVsChangeSummary)
            }
            if (analysis.anglePivotPlan.whatToKeep.isNotEmpty()) {
                appendLine("- **MANTER do original:** ${analysis.anglePivotPlan.whatToKeep.joinToString("; ")}")
            }
            if (analysis.anglePivotPlan.whatToChange.isNotEmpty()) {
                appendLine("- **MUDAR para o nosso ângulo:** ${analysis.anglePivotPlan.whatToChange.joinToString("; ")}")
            }
            if (analysis.brazilBlueprint.biggestMistakeToAvoid.isNotBlank()) {
                appendLine("- **Erro fatal a evitar:** ${analysis.brazilBlueprint.biggestMistakeToAvoid}")
            }
            appendLine()
        }

        if (titleOptions.isNotEmpty()) {
            appendLine("## 4. Títulos Recomendados (Nosso Ângulo)")
            titleOptions.forEachIndexed { idx, title ->
                appendLine("${idx + 1}. $title")
            }
            appendLine()
        }

        if (visualStyleLock.isNotBlank()) {
            appendLine("## 5. Trava de Estilo Visual (Visual Style Lock)")
            appendLine(visualStyleLock)
            appendLine()
        }

        if (characterSheet.name.isNotBlank() || characterSheet.appearance.isNotBlank() || characterSheet.negativePrompt.isNotBlank()) {
            appendLine("## 6. Ficha Fixa de Personagem (Character Lock)")
            if (characterSheet.name.isNotBlank()) appendLine("- **Nome/Papel:** ${characterSheet.name}")
            if (characterSheet.appearance.isNotBlank()) appendLine("- **Aparência:** ${characterSheet.appearance}")
            if (characterSheet.outfit.isNotBlank()) appendLine("- **Roupa fixa:** ${characterSheet.outfit}")
            if (characterSheet.expressionStyle.isNotBlank()) appendLine("- **Estilo de expressão:** ${characterSheet.expressionStyle}")
            if (characterSheet.negativePrompt.isNotBlank()) appendLine("- **Negative Prompt (evitar erros):** ${characterSheet.negativePrompt}")
            appendLine()
        }

        if (thumbnailPrompt.isNotBlank()) {
            appendLine("## 7. Prompt da Capa (16:9)")
            appendLine(thumbnailPrompt)
            appendLine()
        }

        if (voiceDirection.isNotBlank() || editingAndPacingGuide.isNotBlank()) {
            appendLine("## 8. Direção de Voz, Edição & Ritmo")
            if (voiceDirection.isNotBlank()) appendLine("- **Voz & Trilha:** $voiceDirection")
            if (editingAndPacingGuide.isNotBlank()) appendLine("- **Edição & Ritmo:** $editingAndPacingGuide")
            if (analysis.anglePivotPlan.pinnedCommentTemplate.isNotBlank()) {
                appendLine("- **Comentário fixado sugerido:** ${analysis.anglePivotPlan.pinnedCommentTemplate}")
            }
            appendLine()
        }

        if (scenes.isNotEmpty()) {
            appendLine("## 9. Roteiro Completo de Áudio (Narração PT-BR)")
            scenes.forEach { scene ->
                if (scene.voiceScriptPt.isNotBlank()) {
                    appendLine("**[${scene.sceneNumber} | ${scene.timeRange}]** ${scene.voiceScriptPt}")
                }
            }
            appendLine()

            appendLine("## 10. Cenas Sequenciais (${scenes.size} cenas — Imagem + Vídeo + B-roll)")
            scenes.forEach { scene ->
                appendLine("### Cena ${scene.sceneNumber} — ${scene.timeRange} (${scene.shotType})")
                if (scene.voiceScriptPt.isNotBlank()) {
                    appendLine("- **Locução (PT-BR):** ${scene.voiceScriptPt}")
                }
                if (scene.onScreenText.isNotBlank()) {
                    appendLine("- **Texto na tela:** ${scene.onScreenText}")
                }
                val imgPrompt = scene.effectiveImagePrompt
                if (imgPrompt.isNotBlank()) {
                    appendLine("- **Prompt de Imagem (EN):** `$imgPrompt`")
                }
                if (scene.aiVideoPrompt.isNotBlank()) {
                    appendLine("- **Prompt de Vídeo IA (EN):** `${scene.aiVideoPrompt}`")
                }
                appendLine("- **Busca B-roll grátis (EN):** `${scene.effectiveBrollKeywords}` (Pexels: ${BrollFinderHelper.pexelsVideoUrl(scene.effectiveBrollKeywords)})")
                if (scene.sfxAndTransition.isNotBlank()) {
                    appendLine("- **SFX / Transição:** ${scene.sfxAndTransition}")
                }
                appendLine()
            }
        }

        if (errorPreventionChecklist.isNotEmpty()) {
            appendLine("## 10. Checklist Anti-Erro (Pré-Render)")
            errorPreventionChecklist.forEach { item ->
                appendLine("- [ ] $item")
            }
            appendLine()
        }
    }.trimEnd()
}
