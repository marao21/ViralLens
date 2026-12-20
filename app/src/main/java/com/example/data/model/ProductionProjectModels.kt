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
)

@Immutable
data class ProductionProjectPack(
    val projectTitle: String = "",
    val basedOnAngle: String = "",
    val targetDuration: String = "",
    val visualStyleLock: String = "",
    val characterSheet: CharacterSheet = CharacterSheet(),
    val thumbnailPrompt: String = "",
    val voiceDirection: String = "",
    val scenes: List<ProductionScene> = emptyList(),
    val errorPreventionChecklist: List<String> = emptyList(),
    val generatedAtMillis: Long = System.currentTimeMillis(),
) {
    val isPopulated: Boolean
        get() = projectTitle.isNotBlank() || scenes.isNotEmpty() || visualStyleLock.isNotBlank()

    /**
     * Formats the project blueprint as a clean `VIDEO.md` specification compatible
     * with PC AI video agents, rea-video pipelines, and manual Flow/Veo/Kling production.
     */
    fun toVideoMarkdown(video: ViralVideo, analysis: ViralAnalysis): String = buildString {
        appendLine("# VIDEO.md — ${projectTitle.ifBlank { video.title }}")
        appendLine()
        appendLine("- **Referência viral:** ${video.title} (${video.youtubeUrl})")
        appendLine("- **Canal ref.:** ${video.channelTitle} | ${Formatters.compactNumber(video.viewCount)} views")
        appendLine("- **Nicho:** ${analysis.detectedNiche.ifBlank { video.nicheLabel }}")
        if (basedOnAngle.isNotBlank()) {
            appendLine("- **Ângulo escolhido:** $basedOnAngle")
        }
        if (targetDuration.isNotBlank()) {
            appendLine("- **Duração alvo:** $targetDuration")
        }
        appendLine()
        if (visualStyleLock.isNotBlank()) {
            appendLine("## 1. Trava de Estilo Visual (Visual Style Lock)")
            appendLine(visualStyleLock)
            appendLine()
        }
        if (characterSheet.name.isNotBlank() || characterSheet.appearance.isNotBlank()) {
            appendLine("## 2. Ficha Fixa de Personagem (Character Lock)")
            if (characterSheet.name.isNotBlank()) appendLine("- **Nome/Papel:** ${characterSheet.name}")
            if (characterSheet.appearance.isNotBlank()) appendLine("- **Aparência:** ${characterSheet.appearance}")
            if (characterSheet.outfit.isNotBlank()) appendLine("- **Roupa fixa:** ${characterSheet.outfit}")
            if (characterSheet.expressionStyle.isNotBlank()) appendLine("- **Estilo de expressão:** ${characterSheet.expressionStyle}")
            if (characterSheet.negativePrompt.isNotBlank()) appendLine("- **Negative Prompt (evitar erros):** ${characterSheet.negativePrompt}")
            appendLine()
        }
        if (thumbnailPrompt.isNotBlank()) {
            appendLine("## 3. Prompt da Capa (16:9)")
            appendLine(thumbnailPrompt)
            appendLine()
        }
        if (voiceDirection.isNotBlank()) {
            appendLine("## 4. Direção de Voz & Áudio")
            appendLine(voiceDirection)
            appendLine()
        }
        if (scenes.isNotEmpty()) {
            appendLine("## 5. Cenas Sequenciais (Roteiro + Prompts IA)")
            scenes.forEach { scene ->
                appendLine("### Cena ${scene.sceneNumber} — ${scene.timeRange} (${scene.shotType})")
                if (scene.voiceScriptPt.isNotBlank()) {
                    appendLine("- **Locução (PT-BR):** ${scene.voiceScriptPt}")
                }
                if (scene.onScreenText.isNotBlank()) {
                    appendLine("- **Texto na tela:** ${scene.onScreenText}")
                }
                if (scene.aiVideoPrompt.isNotBlank()) {
                    appendLine("- **Prompt de Vídeo IA:** `${scene.aiVideoPrompt}`")
                }
                if (scene.sfxAndTransition.isNotBlank()) {
                    appendLine("- **SFX / Transição:** ${scene.sfxAndTransition}")
                }
                appendLine()
            }
        }
        if (errorPreventionChecklist.isNotEmpty()) {
            appendLine("## 6. Checklist Anti-Erro (Pré-Render)")
            errorPreventionChecklist.forEach { item ->
                appendLine("- [ ] $item")
            }
            appendLine()
        }
    }.trimEnd()
}
