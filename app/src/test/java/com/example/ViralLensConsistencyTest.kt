package com.example

import com.example.data.local.AnalysisJsonCodec
import com.example.data.local.ChannelProfileStore
import com.example.data.model.ChannelIdentifier
import com.example.data.model.ChannelMatchProfile
import com.example.data.model.CharacterSheet
import com.example.data.model.EmotionalTrigger
import com.example.data.model.PlaybookStep
import com.example.data.model.ProductionProjectPack
import com.example.data.model.ProductionScene
import com.example.data.model.RecreationScoreCalculator
import com.example.data.model.ScoringMath
import com.example.data.model.TitleCtrEvaluation
import com.example.data.model.ViralAnalysis
import com.example.data.model.ViralPillarScores
import com.example.data.model.ViralVideo
import com.example.data.model.YouTubeChannelParser
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ViralLensConsistencyTest {

    @Test
    fun `ctr score matches deterministic formula and screenshot cases`() {
        // Screenshot 1: curiosity=80, clarity=30, emotion=60 -> 28 + 12 + 15 = 55 -> Mediano
        val score1 = ScoringMath.computeCtrScore(curiosity = 80, clarity = 30, emotion = 60)
        assertEquals(55, score1)
        assertEquals("Mediano", ScoringMath.classifyCtrScore(score1))

        // Screenshot 2: curiosity=40, clarity=20, emotion=30 -> 14 + 8 + 7.5 = 30 -> Fraco no Feed
        val score2 = ScoringMath.computeCtrScore(curiosity = 40, clarity = 20, emotion = 30)
        assertEquals(30, score2)
        assertEquals("Fraco no Feed", ScoringMath.classifyCtrScore(score2))

        // High CTR case
        val scoreHigh = ScoringMath.computeCtrScore(curiosity = 90, clarity = 85, emotion = 80)
        assertEquals(86, scoreHigh)
        assertEquals("Clique Magnético", ScoringMath.classifyCtrScore(scoreHigh))

        // Bounds clamping
        assertEquals(100, ScoringMath.computeCtrScore(150, 120, 200))
        assertEquals(0, ScoringMath.computeCtrScore(-10, -5, -1))
    }

    @Test
    fun `viral overall score and classification derive deterministically from pillars`() {
        val high = ViralPillarScores(90, 92, 88, 86, 90, 84)
        val highTotal = ScoringMath.computeOverallViralScore(high)
        assertEquals(89, highTotal)
        assertEquals("Fenômeno Viral", ScoringMath.classifyViralScore(highTotal))

        val mid = ViralPillarScores(65, 62, 60, 58, 64, 55)
        val midTotal = ScoringMath.computeOverallViralScore(mid)
        assertEquals(61, midTotal)
        assertEquals("Alta Tração", ScoringMath.classifyViralScore(midTotal))

        val low = ViralPillarScores(40, 45, 38, 42, 44, 35)
        val lowTotal = ScoringMath.computeOverallViralScore(low)
        assertEquals("Crescimento Sólido", ScoringMath.classifyViralScore(lowTotal))
    }

    @Test
    fun `normalizeTitleKey ignores casing and extra spaces while scoping by videoId`() {
        val keyA = ScoringMath.normalizeTitleKey("vid1", "  Eles   Gravaram   Isso  ")
        val keyB = ScoringMath.normalizeTitleKey("vid1", "eles gravaram isso")
        val keyOtherVideo = ScoringMath.normalizeTitleKey("vid2", "eles gravaram isso")
        assertEquals(keyA, keyB)
        assertTrue(keyA != keyOtherVideo)
    }

    @Test
    fun `blue ocean verdicts match thresholds`() {
        assertEquals("Oceano Azul", ScoringMath.classifyBlueOceanScore(70))
        assertEquals("Espaço Aberto", ScoringMath.classifyBlueOceanScore(55))
        assertEquals("Mercado Saturado", ScoringMath.classifyBlueOceanScore(25))
    }

    @Test
    fun `recreation calculator rewards small foreign outlier over giant domestic video`() {
        val smallForeignOutlier = ViralVideo(
            videoId = "outlier1",
            title = "Secret Experiment",
            channelTitle = "SmallLab",
            channelCountryCode = "US",
            subscriberCount = 25_000L,
            hasSubscriberCount = true,
            thumbnailUrl = "https://img.youtube.com/vi/outlier1/hqdefault.jpg",
            publishedAtIso = "2026-12-19T00:00:00Z",
            durationIso = "PT8M30S",
            viewCount = 1_200_000L,
            likeCount = 72_000L,
            commentCount = 4_500L,
            regionCode = "US",
        )
        val giantDomestic = ViralVideo(
            videoId = "giant1",
            title = "Mega Vlog",
            channelTitle = "MegaStar",
            channelCountryCode = "BR",
            subscriberCount = 15_000_000L,
            hasSubscriberCount = true,
            thumbnailUrl = "https://img.youtube.com/vi/giant1/hqdefault.jpg",
            publishedAtIso = "2026-12-19T00:00:00Z",
            durationIso = "PT35M",
            viewCount = 1_200_000L,
            likeCount = 15_000L,
            commentCount = 500L,
            regionCode = "BR",
        )
        val zeroViews = smallForeignOutlier.copy(viewCount = 0L)

        val outlierScore = RecreationScoreCalculator.calculate(smallForeignOutlier)
        val giantScore = RecreationScoreCalculator.calculate(giantDomestic)
        assertEquals(0, RecreationScoreCalculator.calculate(zeroViews))
        assertTrue("Expected outlier ($outlierScore) > giant ($giantScore)", outlierScore > giantScore)
        assertTrue(outlierScore in 20..99)
        assertTrue(giantScore in 20..99)
    }

    @Test
    fun `codec round-trips production project and decodes legacy json safely`() {
        val video = ViralVideo(
            videoId = "abc123",
            title = "Experimento Viral",
            channelTitle = "Canal Teste",
            thumbnailUrl = "https://img.youtube.com/vi/abc123/hqdefault.jpg",
            viewCount = 500_000L,
            regionCode = "US",
        )
        val project = ProductionProjectPack(
            projectTitle = "O Teste Real Que Ninguém Fez no Brasil",
            basedOnAngle = "Comparativo prático Brasil vs Gringa",
            targetDuration = "8 min",
            masterAiInstruction = "Refaça o vídeo mantendo o gancho de contraste em 3s, usando o personagem Lucas com jaqueta preta fixa e nosso ângulo Brasil vs Gringa.",
            whatMadeItViral = listOf("Outlier alto de visualizações vs inscritos", "Contraste imediato no gancho inicial"),
            keepVsChangeSummary = "Manter: ritmo de revelação. Mudar: trazer exemplos reais do Brasil.",
            titleOptions = listOf("Testei por 24h no Brasil e deu nisso", "Gringa vs Brasil: quem venceu?"),
            visualStyleLock = "35mm cinematic, teal and amber rim light, shallow depth of field",
            characterSheet = CharacterSheet(
                name = "Lucas",
                appearance = "30yo Brazilian man, short dark beard, athletic build",
                outfit = "black matte bomber jacket over white tee",
                expressionStyle = "curious, focused, expressive eyes",
                negativePrompt = "changing outfit, distorted hands, extra fingers, watermark",
            ),
            thumbnailPrompt = "Close-up shocked 30yo Brazilian man in black bomber jacket, split teal-amber glow, 16:9",
            voiceDirection = "Tom firme e conversado, pausas antes das revelações.",
            editingAndPacingGuide = "Cortes secos a cada 2,5s com zoom suave e legenda destacada.",
            scenes = listOf(
                ProductionScene(
                    sceneNumber = 1,
                    timeRange = "0:00–0:05",
                    shotType = "Close-up dramático",
                    voiceScriptPt = "Eu testei isso por 24 horas e o resultado me assustou.",
                    aiVideoPrompt = "Close-up 30yo Brazilian man in black matte bomber jacket, teal-amber cinematic light, slow push-in",
                    sfxAndTransition = "Sub-bass riser -> hard cut",
                    onScreenText = "24 HORAS DEPOIS",
                ),
            ),
            errorPreventionChecklist = listOf(
                "Verificar se a jaqueta preta permanece idêntica nas cenas 1 a 6",
            ),
        )
        val analysis = ViralAnalysis(
            videoId = video.videoId,
            overallViralScore = 82,
            classification = "Explosão de Alcance",
            detectedNiche = "Ciência & Tech",
            executiveSummary = "Resumo teste",
            thumbnailVisualAnalysis = "Thumb forte",
            titlePsychology = "Lacuna clara",
            clickSynergy = "Complementar",
            emotionalTriggers = listOf(EmotionalTrigger("Curiosidade", 88, "Pergunta direta")),
            hookFirst30Seconds = "Gancho forte",
            retentionStructure = "Escalada",
            algorithmSignals = "CTR alto",
            commentAndShareDrivers = "Debate",
            replicablePlaybook = listOf(PlaybookStep(1, "Abrir com contraste", "Mostrar resultado parcial")),
            saturationAndAdaptation = "Baixa no BR",
            customNicheTip = "Trazer para o BR",
            keyTakeawayQuote = "Clareza vende o clique",
            scores = ViralPillarScores(85, 80, 82, 80, 84, 78),
            lastCtrEvaluation = TitleCtrEvaluation("Teste", 75, 80, 72, 74, "Bom Potencial", "Ok", listOf("T1")),
            productionProject = project,
        )

        val encoded = AnalysisJsonCodec.encodeAnalysis(analysis)
        val decoded = AnalysisJsonCodec.decodeAnalysis(encoded, video.videoId)
        assertTrue(decoded.productionProject.isPopulated)
        assertEquals(project.projectTitle, decoded.productionProject.projectTitle)
        assertEquals("black matte bomber jacket over white tee", decoded.productionProject.characterSheet.outfit)
        assertEquals(project.masterAiInstruction, decoded.productionProject.masterAiInstruction)
        assertEquals(2, decoded.productionProject.whatMadeItViral.size)
        assertEquals(2, decoded.productionProject.titleOptions.size)
        assertEquals(project.editingAndPacingGuide, decoded.productionProject.editingAndPacingGuide)
        assertEquals(1, decoded.productionProject.scenes.size)
        assertEquals("24 HORAS DEPOIS", decoded.productionProject.scenes.first().onScreenText)

        // Backwards compatibility: legacy cached JSON without productionProject
        val legacyJson = JSONObject(encoded).apply { remove("productionProject") }.toString()
        val legacyDecoded = AnalysisJsonCodec.decodeAnalysis(legacyJson, video.videoId)
        assertFalse(legacyDecoded.productionProject.isPopulated)

        // Markdown export check
        val md = decoded.productionProject.toVideoMarkdown(video, decoded)
        assertTrue(md.contains("# VIDEO.md — O Teste Real Que Ninguém Fez no Brasil"))
        assertTrue(md.contains("Instrução Master para a IA"))
        assertTrue(md.contains("Base Real da API do YouTube"))
        assertTrue(md.contains("O Que Fez Este Vídeo Viralizar"))
        assertTrue(md.contains("Manter vs O Que Mudar"))
        assertTrue(md.contains("Títulos Recomendados"))
        assertTrue(md.contains("Trava de Estilo Visual"))
        assertTrue(md.contains("Negative Prompt"))
        assertTrue(md.contains("Edição & Ritmo"))
        assertTrue(md.contains("Cena 1 — 0:00–0:05"))
        assertTrue(md.contains("Checklist Anti-Erro"))
    }

    @Test
    fun channelParserHandlesAllCommonFormatsAndProfileRoundTrips() {
        val handle = YouTubeChannelParser.parse("https://www.youtube.com/@MeuCanalHumor/videos")
        assertTrue(handle is ChannelIdentifier.Handle)
        assertEquals("MeuCanalHumor", (handle as ChannelIdentifier.Handle).handle)

        val bareHandle = YouTubeChannelParser.parse("@humorbrasil")
        assertTrue(bareHandle is ChannelIdentifier.Handle)
        assertEquals("humorbrasil", (bareHandle as ChannelIdentifier.Handle).handle)

        val idUrl = YouTubeChannelParser.parse("https://youtube.com/channel/UC_x5XG1OV2P6uZZ5FSM9Ttw")
        assertTrue(idUrl is ChannelIdentifier.ChannelId)
        assertEquals("UC_x5XG1OV2P6uZZ5FSM9Ttw", (idUrl as ChannelIdentifier.ChannelId).id)

        val name = YouTubeChannelParser.parse("Canal de Comédia")
        assertTrue(name is ChannelIdentifier.SearchQuery)

        val profile = ChannelMatchProfile(
            inputRaw = "@humorbrasil",
            channelId = "UC_x5XG1OV2P6uZZ5FSM9Ttw",
            channelTitle = "Humor Brasil",
            detectedNiche = "Entretenimento com Humor",
            primaryCategoryId = "23",
            secondaryCategoryIds = listOf("24"),
            searchKeywords = listOf("esquete humor", "pegadinha engraçada"),
            contentTone = "Leve e irônico",
            whyTheseMatch = "Prioriza virais de comédia e entretenimento rápido.",
        )
        val decoded = ChannelProfileStore.decodeProfile(ChannelProfileStore.encodeProfile(profile))
        assertEquals(profile.channelTitle, decoded.channelTitle)
        assertEquals(profile.detectedNiche, decoded.detectedNiche)
        assertEquals(listOf("23", "24"), decoded.allCategoryIds)
        assertEquals(2, decoded.searchKeywords.size)
    }
}
