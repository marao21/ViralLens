package com.example.data.ai

object AiSchemaHints {
    const val ANALYSIS_SYSTEM =
        "Você é um estrategista sênior de crescimento no YouTube e analista forense de viralização. " +
            "Responda sempre em Português do Brasil com profundidade real, linguagem clara e zero clichês vagos. " +
            "Conecte cada afirmação aos dados reais do vídeo (título, canal, views, curtidas, comentários, duração, descrição e tags)."

    val ANALYSIS_JSON = """
        {
          "overallViralScore": 0-100,
          "classification": "Fenômeno Viral | Explosão de Alcance | Alta Tração | Crescimento Sólido",
          "detectedNiche": "string",
          "originCountry": "string em PT-BR",
          "executiveSummary": "string (3-4 frases)",
          "subscriberFactorAnalysis": "string",
          "thumbnailVisualAnalysis": "string",
          "titlePsychology": "string",
          "clickSynergy": "string",
          "emotionalTriggers": [{"name":"string","intensity":0-100,"explanation":"string"}],
          "hookFirst30Seconds": "string",
          "retentionStructure": "string",
          "algorithmSignals": "string",
          "commentAndShareDrivers": "string",
          "replicablePlaybook": [{"stepNumber":1,"title":"string","action":"string"}],
          "saturationAndAdaptation": "string",
          "customNicheTip": "string",
          "keyTakeawayQuote": "string",
          "scores": {"hookScore":0-100,"thumbnailScore":0-100,"titleScore":0-100,"emotionScore":0-100,"retentionScore":0-100,"shareabilityScore":0-100},
          "brazilBlueprint": {
            "adaptableNiches": ["string","string","string","string"],
            "culturalBridge": "string",
            "howToMakeItBetter": ["string","string","string"],
            "zeroSubTitleSuggestions": ["string","string","string"],
            "zeroSubThumbnailConcept": "string",
            "zeroSubFirst15Seconds": "string",
            "zeroSubLaunchStrategy": "string",
            "biggestMistakeToAvoid": "string"
          }
        }
    """.trimIndent()

    val NICHE_RADAR_JSON = """
        {
          "headline": "string",
          "formulas": [{"formulaName":"string","whyItWorks":"string","titleTemplate":"string","emotionalHook":"string"}],
          "goldenRule": "string"
        }
    """.trimIndent()

    val BRAZIL_BLUEPRINT_JSON = """
        {
          "adaptableNiches": ["string","string","string","string"],
          "culturalBridge": "string",
          "howToMakeItBetter": ["string","string","string"],
          "zeroSubTitleSuggestions": ["string","string","string"],
          "zeroSubThumbnailConcept": "string",
          "zeroSubFirst15Seconds": "string",
          "zeroSubLaunchStrategy": "string",
          "biggestMistakeToAvoid": "string"
        }
    """.trimIndent()

    val ANGLE_PIVOT_JSON = """
        {
          "originalAngle": "string",
          "newAngleName": "string",
          "whyNewAngleWins": "string",
          "whatToKeep": ["string"],
          "whatToChange": ["string"],
          "titleOptions": [{"title":"string","clickLogic":"string"}],
          "thumbnailMasterplan": "string",
          "scriptBlocks": [{"phaseLabel":"string","goal":"string","scriptAndDirection":"string","retentionTrick":"string"}],
          "editingAndPacing": "string",
          "commentPromptInVideo": "string",
          "pinnedCommentTemplate": "string",
          "publishingPlan": "string",
          "executionChecklist": ["string"],
          "commonTraps": ["string"],
          "metricsToWatch": "string"
        }
    """.trimIndent()

    val DEEP_INTEL_JSON = """
        {
          "commentSentimentSummary": "string",
          "whatAudienceLoved": ["string"],
          "unansweredGaps": ["string"],
          "recurringPhrases": ["string"],
          "blueOceanScore": 0-100,
          "saturationAdvice": "string",
          "channelPatternSummary": "string",
          "repeatableFormat": "string",
          "bestDurationSweetSpot": "string"
        }
    """.trimIndent()

    val CTR_EVAL_JSON = """
        {
          "curiosityScore": 0-100,
          "clarityScore": 0-100,
          "emotionScore": 0-100,
          "diagnosis": "string",
          "upgradedTitles": ["string","string","string"]
        }
    """.trimIndent()

    val CHANNEL_MATCH_JSON = """
        {
          "detectedNiche": "string",
          "primaryCategoryId": "24|23|20|28|17|27|25|26|22|1",
          "secondaryCategoryIds": ["string"],
          "searchKeywords": ["string","string","string","string"],
          "contentTone": "string",
          "audienceProfile": "string",
          "whyTheseMatch": "string"
        }
    """.trimIndent()

    val RECREATION_RANK_JSON = """
        {
          "winnerVideoId": "EXATO videoId da lista",
          "winnerChancePercent": 40-98,
          "winnerHeadline": "string",
          "whyWinnerBeatsOthers": "string",
          "winningAngleName": "string",
          "winningAnglePitch": "string",
          "readyTitlePt": "string",
          "first15SecHook": "string",
          "effortLevel": "Baixo|Médio|Alto",
          "contenders": [{"videoId":"string","rank":1,"chancePercent":30-98,"viralAngleName":"string","readyTitlePt":"string","oneLineReason":"string","effortLevel":"Baixo|Médio|Alto"}]
        }
    """.trimIndent()

    val PRODUCTION_PROJECT_JSON = """
        {
          "projectTitle": "string",
          "targetAngle": "string",
          "masterAiInstruction": "string completa pronta para colar em outra IA/agente de vídeo",
          "whatMadeItViral": ["string"],
          "keepVsChangeSummary": "string",
          "titleOptions": ["string","string","string"],
          "editingAndPacingGuide": "string",
          "visualStyleLock": "string",
          "narrationToneGuide": "string",
          "coverPromptEn": "string em inglês",
          "coverHeadlinePt": "string curta máx 3 palavras",
          "musicMood": "string",
          "exportChecklist": ["string"],
          "characterSheet": {"name":"string","appearance":"string","outfit":"string","expressionStyle":"string","negativePrompt":"string"},
          "scenes": [{"sceneNumber":1,"timeRange":"00:00–00:12","shotType":"string","voiceScriptPt":"string completa em PT-BR (22-38 palavras)","aiImagePrompt":"string em inglês para gerar IMAGEM estática","aiVideoPrompt":"string em inglês para animar/gerar VÍDEO IA","sfxAndTransition":"string","onScreenText":"string","brollKeywordsEn":"2-4 palavras curtas em inglês p/ Pexels/Pixabay"}]
        }
    """.trimIndent()

    val SCENES_BATCH_JSON = """
        {
          "scenes": [{"sceneNumber":9,"timeRange":"01:36–01:48","shotType":"string","voiceScriptPt":"string completa em PT-BR (22-38 palavras)","aiImagePrompt":"string em inglês para gerar IMAGEM estática","aiVideoPrompt":"string em inglês para animar/gerar VÍDEO IA","sfxAndTransition":"string","onScreenText":"string","brollKeywordsEn":"2-4 palavras curtas em inglês p/ Pexels/Pixabay"}]
        }
    """.trimIndent()

    val PRE_PUBLISH_AUDIT_JSON = """
        {
          "viralChancePercent": 5-88,
          "verdictLabel": "Alto potencial|Bom potencial (ajustar)|Arriscado|Baixo potencial",
          "honestSummary": "string (2-3 frases diretas)",
          "differentiationScore": 0-100,
          "clickPowerScore": 0-100,
          "retentionHookScore": 0-100,
          "marketTimingScore": 0-100,
          "whatIsWorking": ["string"],
          "criticalFixes": [{"priority":"ALTA|MÉDIA|BAIXA","area":"string","problem":"string","howToFix":"string","estimatedGain":"+8% a +12%"}],
          "improvedTitleSuggestion": "string",
          "improvedHookSuggestion": "string",
          "publishReadyChecklist": ["string","string","string"]
        }
    """.trimIndent()
}
