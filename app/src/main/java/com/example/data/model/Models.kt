package com.example.data.model

import androidx.compose.runtime.Immutable

enum class ChannelTier(val label: String, val shortLabel: String) {
    SMALL("Canal Pequeno", "Pequeno"),
    MEDIUM("Canal Médio", "Médio"),
    LARGE("Canal Grande", "Grande"),
    UNKNOWN("Canal", "—"),
}

enum class ChannelFilterMode(val label: String) {
    ALL("Todos canais"),
    SMALL("Pequenos (<100K)"),
    MEDIUM("Médios (100K–1M)"),
    LARGE("Grandes (1M+)"),
}

enum class DurationFilterMode(val label: String) {
    MID_3_20("3–20 min"),
    ALL("Qualquer"),
    SHORT_UNDER_3("< 3 min"),
    LONG_OVER_20("> 20 min"),
}

enum class MinViewsFilterMode(val label: String, val minViews: Long) {
    ONE_M("1M+ views", 1_000_000L),
    FIVE_HUNDRED_K("500K+ views", 500_000L),
    TEN_M("10M+ views", 10_000_000L),
    ALL("Qualquer views", 0L),
}

@Immutable
data class ViralVideo(
    val videoId: String,
    val title: String,
    val channelId: String = "",
    val channelTitle: String,
    val channelCountryCode: String = "",
    val subscriberCount: Long = 0L,
    val hasSubscriberCount: Boolean = false,
    val description: String = "",
    val thumbnailUrl: String,
    val highResThumbnailUrl: String = thumbnailUrl,
    val publishedAtIso: String = "",
    val durationIso: String = "",
    val categoryId: String = "0",
    val nicheLabel: String = "Geral",
    val viewCount: Long = 0L,
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val tags: List<String> = emptyList(),
    val regionCode: String = "BR",
    val hasFullStats: Boolean = false,
    val sourceType: String = "youtube_api",
) {
    val youtubeUrl: String
        get() = "https://www.youtube.com/watch?v=$videoId"

    val effectiveCountryCode: String
        get() = channelCountryCode.ifBlank { regionCode }.uppercase()

    val effectiveCountryName: String
        get() = ViralRegion.fullCountryNamePt(effectiveCountryCode)

    val durationSeconds: Int
        get() = Formatters.parseIsoDurationSeconds(durationIso)

    val engagementRatePercent: Double
        get() = if (viewCount > 0L) {
            ((likeCount + commentCount).toDouble() / viewCount.toDouble()) * 100.0
        } else {
            0.0
        }

    val ageHours: Double
        get() = Formatters.hoursSinceIso(publishedAtIso)

    val viewsPerHour: Long
        get() {
            val hours = ageHours.coerceAtLeast(1.0)
            return if (viewCount > 0L && publishedAtIso.isNotBlank()) {
                (viewCount / hours).toLong()
            } else {
                0L
            }
        }

    val channelTier: ChannelTier
        get() = when {
            !hasSubscriberCount || subscriberCount <= 0L -> ChannelTier.UNKNOWN
            subscriberCount < 100_000L -> ChannelTier.SMALL
            subscriberCount < 1_000_000L -> ChannelTier.MEDIUM
            else -> ChannelTier.LARGE
        }

    val outlierRatio: Double
        get() = if (hasSubscriberCount && subscriberCount > 0L && viewCount > 0L) {
            viewCount.toDouble() / subscriberCount.toDouble()
        } else {
            0.0
        }

    val isStrongOutlier: Boolean
        get() = when (channelTier) {
            ChannelTier.SMALL -> outlierRatio >= 2.0
            ChannelTier.MEDIUM -> outlierRatio >= 1.5
            ChannelTier.LARGE -> outlierRatio >= 0.8
            ChannelTier.UNKNOWN -> false
        }

    val viralSignalReason: String
        get() = when {
            channelTier == ChannelTier.SMALL && outlierRatio >= 5.0 -> "Explosão fora da bolha"
            channelTier == ChannelTier.SMALL && outlierRatio >= 2.0 -> "Outlier de canal pequeno"
            channelTier == ChannelTier.MEDIUM && outlierRatio >= 2.5 -> "Acima da base média"
            engagementRatePercent >= 6.0 -> "Engajamento extraordinário"
            channelTier == ChannelTier.LARGE && outlierRatio >= 1.0 -> "Superou toda a base"
            channelTier == ChannelTier.LARGE && viewCount >= 500_000L -> "Impulso de base grande"
            viewsPerHour >= 50_000L -> "Velocidade de pico"
            else -> "Alta tração orgânica"
        }

    val isShort: Boolean
        get() = durationSeconds in 1..62
}

@Immutable
data class EmotionalTrigger(
    val name: String,
    val intensity: Int,
    val explanation: String,
)

@Immutable
data class PlaybookStep(
    val stepNumber: Int,
    val title: String,
    val action: String,
)

@Immutable
data class ViralPillarScores(
    val hookScore: Int,
    val thumbnailScore: Int,
    val titleScore: Int,
    val emotionScore: Int,
    val retentionScore: Int,
    val shareabilityScore: Int,
)

@Immutable
data class BrazilZeroSubBlueprint(
    val targetNicheApplied: String = "",
    val adaptableNiches: List<String> = emptyList(),
    val culturalBridge: String = "",
    val howToMakeItBetter: List<String> = emptyList(),
    val zeroSubTitleSuggestions: List<String> = emptyList(),
    val zeroSubThumbnailConcept: String = "",
    val zeroSubFirst15Seconds: String = "",
    val zeroSubLaunchStrategy: String = "",
    val biggestMistakeToAvoid: String = "",
) {
    val isPopulated: Boolean
        get() = culturalBridge.isNotBlank() || zeroSubTitleSuggestions.isNotEmpty() || zeroSubFirst15Seconds.isNotBlank()
}

@Immutable
data class ScriptBlockGuide(
    val phaseLabel: String,
    val goal: String,
    val scriptAndDirection: String,
    val retentionTrick: String,
)

@Immutable
data class AngleTitleOption(
    val title: String,
    val clickLogic: String,
)

@Immutable
data class AnglePivotMasterplan(
    val originalAngle: String = "",
    val newAngleName: String = "",
    val angleDirectionHint: String = "",
    val whyNewAngleWins: String = "",
    val whatToKeep: List<String> = emptyList(),
    val whatToChange: List<String> = emptyList(),
    val titleOptions: List<AngleTitleOption> = emptyList(),
    val thumbnailMasterplan: String = "",
    val scriptBlocks: List<ScriptBlockGuide> = emptyList(),
    val editingAndPacing: String = "",
    val commentPromptInVideo: String = "",
    val pinnedCommentTemplate: String = "",
    val publishingPlan: String = "",
    val executionChecklist: List<String> = emptyList(),
    val commonTraps: List<String> = emptyList(),
    val metricsToWatch: String = "",
    val generatedAtMillis: Long = System.currentTimeMillis(),
) {
    val isPopulated: Boolean
        get() = newAngleName.isNotBlank() || scriptBlocks.isNotEmpty() || titleOptions.isNotEmpty()

    companion object {
        val ANGLE_PRESETS = listOf(
            "Inversão (fazer o oposto)",
            "Para iniciantes (do zero)",
            "História pessoal / bastidores",
            "Teste real / desafio prático",
            "A verdade que ninguém conta",
            "Comparativo Brasil vs Gringa",
        )
    }
}

@Immutable
data class ChannelMiniVideo(
    val videoId: String,
    val title: String,
    val viewCount: Long,
    val durationIso: String,
    val thumbnailUrl: String,
    val outlierVsMedian: Double = 0.0,
)

@Immutable
data class ChannelOutlierReport(
    val channelMedianViews: Long = 0L,
    val channelAvgViews: Long = 0L,
    val sampleSize: Int = 0,
    val trueOutlierMultiplier: Double = 0.0,
    val recentViralCount: Int = 0,
    val topRecentVideos: List<ChannelMiniVideo> = emptyList(),
) {
    val hasData: Boolean get() = sampleSize > 0 && channelMedianViews > 0L
}

@Immutable
data class VideoComment(
    val author: String,
    val text: String,
    val likeCount: Long,
)

@Immutable
data class BrCompetitorVideo(
    val videoId: String,
    val title: String,
    val channelTitle: String,
    val viewCount: Long,
    val thumbnailUrl: String,
)

@Immutable
data class BrazilSaturationReport(
    val searchQueryPt: String = "",
    val similarVideosFound: Int = 0,
    val topBrViews: Long = 0L,
    val avgBrViews: Long = 0L,
    val blueOceanScore: Int = 0,
    val verdictLabel: String = "",
    val strategicAdvice: String = "",
    val competitors: List<BrCompetitorVideo> = emptyList(),
) {
    val isPopulated: Boolean get() = verdictLabel.isNotBlank() || competitors.isNotEmpty()
}

@Immutable
data class CommentMiningReport(
    val commentsAnalyzed: Int = 0,
    val sentimentSummary: String = "",
    val whatAudienceLoved: List<String> = emptyList(),
    val unansweredGaps: List<String> = emptyList(),
    val recurringPhrases: List<String> = emptyList(),
) {
    val isPopulated: Boolean get() = sentimentSummary.isNotBlank() || whatAudienceLoved.isNotEmpty() || unansweredGaps.isNotEmpty()
}

@Immutable
data class ChannelSpyReport(
    val isRepeatableChannel: Boolean = false,
    val patternSummary: String = "",
    val repeatableFormat: String = "",
    val bestDurationSweetSpot: String = "",
) {
    val isPopulated: Boolean get() = patternSummary.isNotBlank()
}

@Immutable
data class CountryPresenceReport(
    val countryCode: String = "",
    val countryName: String = "",
    val languageCode: String = "",
    val searchQuery: String = "",
    val similarVideosFound: Int = 0,
    val topViews: Long = 0L,
    val statusLabel: String = "",
    val topMatches: List<BrCompetitorVideo> = emptyList(),
) {
    val isAvailableToMake: Boolean
        get() = statusLabel.startsWith("Livre") || statusLabel.startsWith("Pouca")
}

@Immutable
data class DeepIntelligencePack(
    val channelOutlier: ChannelOutlierReport = ChannelOutlierReport(),
    val commentMining: CommentMiningReport = CommentMiningReport(),
    val brazilSaturation: BrazilSaturationReport = BrazilSaturationReport(),
    val channelSpy: ChannelSpyReport = ChannelSpyReport(),
    val globalPresence: List<CountryPresenceReport> = emptyList(),
    val generatedAtMillis: Long = System.currentTimeMillis(),
) {
    val isPopulated: Boolean
        get() = channelOutlier.hasData ||
            commentMining.isPopulated ||
            brazilSaturation.isPopulated ||
            channelSpy.isPopulated ||
            globalPresence.isNotEmpty()
}

@Immutable
data class TitleCtrEvaluation(
    val testedTitle: String = "",
    val ctrScore: Int = 0,
    val curiosityScore: Int = 0,
    val clarityScore: Int = 0,
    val emotionScore: Int = 0,
    val verdict: String = "",
    val diagnosis: String = "",
    val upgradedTitles: List<String> = emptyList(),
    val evaluatedAtMillis: Long = System.currentTimeMillis(),
) {
    val isPopulated: Boolean get() = testedTitle.isNotBlank() && ctrScore > 0
}

@Immutable
data class AuditFixItem(
    val priority: String = "MÉDIA",
    val area: String = "",
    val problem: String = "",
    val howToFix: String = "",
    val estimatedGain: String = "",
)

@Immutable
data class PrePublishAuditReport(
    val auditedTitle: String = "",
    val auditedChanges: String = "",
    val auditedHook: String = "",
    val auditedCover: String = "",
    val plannedDuration: String = "",
    val viralChancePercent: Int = 0,
    val verdictLabel: String = "",
    val honestSummary: String = "",
    val differentiationScore: Int = 0,
    val clickPowerScore: Int = 0,
    val retentionHookScore: Int = 0,
    val marketTimingScore: Int = 0,
    val whatIsWorking: List<String> = emptyList(),
    val criticalFixes: List<AuditFixItem> = emptyList(),
    val improvedTitleSuggestion: String = "",
    val improvedHookSuggestion: String = "",
    val publishReadyChecklist: List<String> = emptyList(),
    val generatedAtMillis: Long = System.currentTimeMillis(),
) {
    val isPopulated: Boolean
        get() = verdictLabel.isNotBlank() && viralChancePercent > 0

    fun toCorrectionPromptMarkdown(
        video: ViralVideo,
        analysis: ViralAnalysis,
    ): String = buildString {
        appendLine("# CORRECAO_PLANO.md — Correção do Meu Novo Vídeo com IA")
        appendLine()
        appendLine("> Cole ou anexe este arquivo no **Claude, ChatGPT ou Gemini** (de preferência junto com o `VIDEO.md`) para aplicar todas as correções antes de gravar/publicar.")
        appendLine()
        appendLine("## 1. Instrução Mestre para a IA")
        appendLine("Você é um estrategista e roteirista sênior de YouTube para canais novos/pequenos.")
        appendLine("Use o diagnóstico honesto abaixo para **corrigir cada ponto fraco do meu plano**, diferenciando o vídeo o suficiente da referência viral para maximizar cliques (CTR) e retenção.")
        appendLine("Entregue mudanças concretas, falas prontas para gravar, estrutura de edição e novos prompts visuais onde necessário.")
        appendLine()
        appendLine("## 2. Vídeo Viral de Referência (Dados Reais)")
        appendLine("- **Título original:** ${video.title}")
        appendLine("- **Canal:** ${video.channelTitle} (${video.channelTier.label}) | **País:** ${video.effectiveCountryName}")
        appendLine("- **Métricas reais:** ${Formatters.compactNumber(video.viewCount)} views | Outlier: ${String.format(java.util.Locale.US, "%.1f", video.outlierRatio)}x | Duração: ${Formatters.formatDuration(video.durationIso).ifBlank { "—" }}")
        appendLine("- **Nicho:** ${analysis.detectedNiche.ifBlank { video.nicheLabel }} | **Score original:** ${analysis.overallViralScore}/100")
        val deep = analysis.deepIntelligence
        if (deep.brazilSaturation.isPopulated) {
            appendLine("- **Oceano Azul Brasil:** ${deep.brazilSaturation.blueOceanScore}/100 (${deep.brazilSaturation.verdictLabel})")
        }
        if (deep.globalPresence.isNotEmpty()) {
            appendLine("- **Presença nos 5 países:** ${deep.globalPresence.joinToString(" | ") { "${it.countryCode}=${it.statusLabel}" }}")
        }
        appendLine()
        appendLine("## 3. Meu Plano Atual (O que Eu Mudei)")
        appendLine("- **Título atual:** ${auditedTitle.ifBlank { "(não definido)" }}")
        appendLine("- **Mudanças / novo ângulo:** ${auditedChanges.ifBlank { "(não informado)" }}")
        appendLine("- **Gancho atual (0–15s):** ${auditedHook.ifBlank { "(não definido)" }}")
        appendLine("- **Ideia de capa:** ${auditedCover.ifBlank { "(não informada)" }}")
        appendLine("- **Duração planejada:** ${plannedDuration.ifBlank { "—" }}")
        appendLine()
        appendLine("## 4. Diagnóstico Honesto")
        appendLine("- **Chance plausível de viralizar:** **${viralChancePercent}%** ($verdictLabel)")
        if (honestSummary.isNotBlank()) appendLine("- **Resumo:** $honestSummary")
        appendLine("- **Pilares (0–100):** Diferenciação: `$differentiationScore` | Clique: `$clickPowerScore` | Gancho 15s: `$retentionHookScore` | Mercado: `$marketTimingScore`")
        appendLine()
        if (whatIsWorking.isNotEmpty()) {
            appendLine("## 5. O que MANTER")
            whatIsWorking.forEach { appendLine("- $it") }
            appendLine()
        }
        appendLine("## 6. Tudo o que Vamos Mudar e Como Será Feito")
        if (criticalFixes.isEmpty()) {
            appendLine("- Nenhuma correção crítica listada; refine título, capa e os primeiros 15 segundos.")
        } else {
            criticalFixes.forEachIndexed { idx, fix ->
                appendLine("${idx + 1}. **${fix.area} (Prioridade ${fix.priority}${if (fix.estimatedGain.isNotBlank()) " • ${fix.estimatedGain}" else ""})**")
                if (fix.problem.isNotBlank()) appendLine("   - **O que mudar:** ${fix.problem}")
                if (fix.howToFix.isNotBlank()) appendLine("   - **Como será feito:** ${fix.howToFix}")
            }
        }
        appendLine()
        appendLine("## 7. Sugestões Prontas")
        if (improvedTitleSuggestion.isNotBlank()) {
            appendLine("- **Título melhorado:** $improvedTitleSuggestion")
        }
        if (improvedHookSuggestion.isNotBlank()) {
            appendLine("- **Gancho 0–15s melhorado:**")
            appendLine("  > $improvedHookSuggestion")
        }
        appendLine()
        if (publishReadyChecklist.isNotEmpty()) {
            appendLine("## 8. Checklist Final Antes de Publicar")
            publishReadyChecklist.forEach { appendLine("- [ ] $it") }
            appendLine()
        }
        appendLine("## 9. Pedido Final à IA")
        appendLine("Aplique todas as correções da Seção 6 e me devolva:")
        appendLine("1. **5 títulos finais** mais clicáveis e diferenciados do original.")
        appendLine("2. **Prompt completo da capa (thumbnail)** em inglês + texto curto (máx. 4 palavras) em PT-BR.")
        appendLine("3. **Abertura exata dos primeiros 30 segundos** (fala + cortes + texto na tela + SFX).")
        appendLine("4. **Plano de execução do roteiro** ajustado para $plannedDuration com retenção máxima.")
    }
}

@Immutable
data class ViralAnalysis(
    val videoId: String,
    val overallViralScore: Int,
    val classification: String,
    val detectedNiche: String,
    val originCountry: String = "",
    val executiveSummary: String,
    val subscriberFactorAnalysis: String = "",
    val thumbnailVisualAnalysis: String,
    val titlePsychology: String,
    val clickSynergy: String,
    val emotionalTriggers: List<EmotionalTrigger>,
    val hookFirst30Seconds: String,
    val retentionStructure: String,
    val algorithmSignals: String,
    val commentAndShareDrivers: String,
    val replicablePlaybook: List<PlaybookStep>,
    val saturationAndAdaptation: String,
    val customNicheTip: String,
    val keyTakeawayQuote: String,
    val scores: ViralPillarScores,
    val brazilBlueprint: BrazilZeroSubBlueprint = BrazilZeroSubBlueprint(),
    val anglePivotPlan: AnglePivotMasterplan = AnglePivotMasterplan(),
    val deepIntelligence: DeepIntelligencePack = DeepIntelligencePack(),
    val lastCtrEvaluation: TitleCtrEvaluation = TitleCtrEvaluation(),
    val productionProject: ProductionProjectPack = ProductionProjectPack(),
    val prePublishAudit: PrePublishAuditReport = PrePublishAuditReport(),
    val publishKit: PublishKitPack = PublishKitPack(),
    val analyzedAtMillis: Long = System.currentTimeMillis(),
)

@Immutable
data class NicheFormula(
    val formulaName: String,
    val whyItWorks: String,
    val titleTemplate: String,
    val emotionalHook: String,
)

@Immutable
data class NicheRadarResult(
    val niche: String,
    val headline: String,
    val formulas: List<NicheFormula>,
    val goldenRule: String,
    val generatedAtMillis: Long = System.currentTimeMillis(),
)

@Immutable
data class SavedAnalysisItem(
    val video: ViralVideo,
    val analysis: ViralAnalysis,
)

@Immutable
data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
)

enum class ExploreSortMode(val label: String) {
    OUTLIER("Outlier (Views/Insc.)"),
    RECREATION("Chance ao recriar"),
    VIRALITY("Velocidade"),
    VIEWS("Mais views"),
    ENGAGEMENT("Engajamento"),
}

enum class SavedSortMode(val label: String) {
    RECENT("Recentes"),
    SCORE("Maior score"),
}

data class NicheCategory(
    val id: String,
    val label: String,
    val isCustomViralNiche: Boolean = false,
) {
    companion object {
        const val MUSIC_CATEGORY_ID = "10"
        const val NICHE_STORIES = "niche_stories"
        const val NICHE_PSYCHOLOGY = "niche_psychology"
        const val NICHE_HABITS = "niche_habits"
        const val NICHE_FINANCE = "niche_finance"
        const val NICHE_TECH_AI = "niche_tech_ai"

        val ALL = listOf(
            NicheCategory("0", "Todos"),
            NicheCategory(NICHE_STORIES, "Histórias & Mistérios", isCustomViralNiche = true),
            NicheCategory(NICHE_PSYCHOLOGY, "Psicologia", isCustomViralNiche = true),
            NicheCategory(NICHE_HABITS, "Hábitos & Foco", isCustomViralNiche = true),
            NicheCategory(NICHE_FINANCE, "Finanças", isCustomViralNiche = true),
            NicheCategory(NICHE_TECH_AI, "Tech & IA", isCustomViralNiche = true),
            NicheCategory("24", "Entretenimento"),
            NicheCategory("20", "Games"),
            NicheCategory("28", "Ciência & Tech"),
            NicheCategory("23", "Comédia"),
            NicheCategory("17", "Esportes"),
            NicheCategory("27", "Educação"),
            NicheCategory("25", "Notícias"),
            NicheCategory("26", "Estilo & Dicas"),
            NicheCategory("22", "Pessoas & Blogs"),
            NicheCategory("1", "Filmes"),
        )

        fun isCustomNiche(id: String): Boolean = id.startsWith("niche_")

        fun apiCategoryIdOrNull(id: String): String? =
            id.takeIf { it.isNotBlank() && it != "0" && !isCustomNiche(it) }

        fun labelForId(id: String): String =
            ALL.firstOrNull { it.id == id }?.label ?: "Geral"
    }
}

data class ViralRegion(
    val code: String,
    val label: String,
    val flag: String,
) {
    companion object {
        const val GLOBAL_CODE = "GLOBAL"

        // Countries sampled in parallel when GLOBAL is selected (diverse continents & languages)
        val GLOBAL_SAMPLE_CODES = listOf("BR", "US", "GB", "ES", "MX", "FR", "DE", "JP", "KR", "HK", "IN")

        val ALL = listOf(
            ViralRegion(GLOBAL_CODE, "Todos os países", "🌍"),
            ViralRegion("BR", "Brasil", "BR"),
            ViralRegion("US", "EUA", "US"),
            ViralRegion("HK", "Hong Kong", "HK"),
            ViralRegion("PT", "Portugal", "PT"),
            ViralRegion("MX", "México", "MX"),
            ViralRegion("ES", "Espanha", "ES"),
            ViralRegion("AR", "Argentina", "AR"),
            ViralRegion("GB", "Reino Unido", "GB"),
            ViralRegion("CA", "Canadá", "CA"),
            ViralRegion("FR", "França", "FR"),
            ViralRegion("DE", "Alemanha", "DE"),
            ViralRegion("IT", "Itália", "IT"),
            ViralRegion("JP", "Japão", "JP"),
            ViralRegion("KR", "Coreia do Sul", "KR"),
            ViralRegion("TW", "Taiwan", "TW"),
            ViralRegion("IN", "Índia", "IN"),
            ViralRegion("AU", "Austrália", "AU"),
        )

        fun labelForCode(code: String): String =
            ALL.firstOrNull { it.code == code }?.label ?: fullCountryNamePt(code)

        fun fullCountryNamePt(code: String): String = when (code.trim().uppercase()) {
            GLOBAL_CODE -> "Todos os países"
            "BR" -> "Brasil"
            "US" -> "Estados Unidos"
            "HK" -> "Hong Kong"
            "PT" -> "Portugal"
            "MX" -> "México"
            "ES" -> "Espanha"
            "AR" -> "Argentina"
            "CO" -> "Colômbia"
            "CL" -> "Chile"
            "PE" -> "Peru"
            "GB", "UK" -> "Reino Unido"
            "CA" -> "Canadá"
            "FR" -> "França"
            "DE" -> "Alemanha"
            "IT" -> "Itália"
            "NL" -> "Holanda"
            "BE" -> "Bélgica"
            "CH" -> "Suíça"
            "SE" -> "Suécia"
            "NO" -> "Noruega"
            "PL" -> "Polônia"
            "RU" -> "Rússia"
            "UA" -> "Ucrânia"
            "TR" -> "Turquia"
            "JP" -> "Japão"
            "KR" -> "Coreia do Sul"
            "TW" -> "Taiwan"
            "CN" -> "China"
            "SG" -> "Singapura"
            "TH" -> "Tailândia"
            "VN" -> "Vietnã"
            "ID" -> "Indonésia"
            "PH" -> "Filipinas"
            "MY" -> "Malásia"
            "IN" -> "Índia"
            "PK" -> "Paquistão"
            "AE" -> "Emirados Árabes"
            "SA" -> "Arábia Saudita"
            "IL" -> "Israel"
            "EG" -> "Egito"
            "ZA" -> "África do Sul"
            "NG" -> "Nigéria"
            "AU" -> "Austrália"
            "NZ" -> "Nova Zelândia"
            else -> code.uppercase().ifBlank { "Global" }
        }
    }
}
