package com.example.data.local

import com.example.data.model.AnglePivotMasterplan
import com.example.data.model.AngleTitleOption
import com.example.data.model.BrCompetitorVideo
import com.example.data.model.BrazilSaturationReport
import com.example.data.model.BrazilZeroSubBlueprint
import com.example.data.model.ChannelMiniVideo
import com.example.data.model.ChannelOutlierReport
import com.example.data.model.ChannelSpyReport
import com.example.data.model.CharacterSheet
import com.example.data.model.CommentMiningReport
import com.example.data.model.DeepIntelligencePack
import com.example.data.model.EmotionalTrigger
import com.example.data.model.PlaybookStep
import com.example.data.model.ProductionProjectPack
import com.example.data.model.ProductionScene
import com.example.data.model.ScriptBlockGuide
import com.example.data.model.TitleCtrEvaluation
import com.example.data.model.ViralAnalysis
import com.example.data.model.ViralPillarScores
import com.example.data.model.ViralVideo
import org.json.JSONArray
import org.json.JSONObject

object AnalysisJsonCodec {
    fun encodeVideo(video: ViralVideo): String = JSONObject().apply {
        put("videoId", video.videoId)
        put("title", video.title)
        put("channelId", video.channelId)
        put("channelTitle", video.channelTitle)
        put("channelCountryCode", video.channelCountryCode)
        put("subscriberCount", video.subscriberCount)
        put("hasSubscriberCount", video.hasSubscriberCount)
        put("description", video.description)
        put("thumbnailUrl", video.thumbnailUrl)
        put("highResThumbnailUrl", video.highResThumbnailUrl)
        put("publishedAtIso", video.publishedAtIso)
        put("durationIso", video.durationIso)
        put("categoryId", video.categoryId)
        put("nicheLabel", video.nicheLabel)
        put("viewCount", video.viewCount)
        put("likeCount", video.likeCount)
        put("commentCount", video.commentCount)
        put("tags", JSONArray(video.tags))
        put("regionCode", video.regionCode)
        put("hasFullStats", video.hasFullStats)
        put("sourceType", video.sourceType)
    }.toString()

    fun decodeVideo(jsonStr: String): ViralVideo {
        val obj = JSONObject(jsonStr)
        val tagsArray = obj.optJSONArray("tags") ?: JSONArray()
        val tags = (0 until tagsArray.length()).mapNotNull { tagsArray.optString(it).takeIf(String::isNotBlank) }
        return ViralVideo(
            videoId = obj.getString("videoId"),
            title = obj.optString("title", ""),
            channelId = obj.optString("channelId", ""),
            channelTitle = obj.optString("channelTitle", ""),
            channelCountryCode = obj.optString("channelCountryCode", ""),
            subscriberCount = obj.optLong("subscriberCount", 0L),
            hasSubscriberCount = obj.optBoolean("hasSubscriberCount", false),
            description = obj.optString("description", ""),
            thumbnailUrl = obj.optString("thumbnailUrl", ""),
            highResThumbnailUrl = obj.optString("highResThumbnailUrl", obj.optString("thumbnailUrl", "")),
            publishedAtIso = obj.optString("publishedAtIso", ""),
            durationIso = obj.optString("durationIso", ""),
            categoryId = obj.optString("categoryId", "0"),
            nicheLabel = obj.optString("nicheLabel", "Geral"),
            viewCount = obj.optLong("viewCount", 0L),
            likeCount = obj.optLong("likeCount", 0L),
            commentCount = obj.optLong("commentCount", 0L),
            tags = tags,
            regionCode = obj.optString("regionCode", "BR"),
            hasFullStats = obj.optBoolean("hasFullStats", false),
            sourceType = obj.optString("sourceType", "oembed"),
        )
    }

    fun encodeAnalysis(analysis: ViralAnalysis): String = JSONObject().apply {
        put("videoId", analysis.videoId)
        put("overallViralScore", analysis.overallViralScore)
        put("classification", analysis.classification)
        put("detectedNiche", analysis.detectedNiche)
        put("originCountry", analysis.originCountry)
        put("executiveSummary", analysis.executiveSummary)
        put("subscriberFactorAnalysis", analysis.subscriberFactorAnalysis)
        put("thumbnailVisualAnalysis", analysis.thumbnailVisualAnalysis)
        put("titlePsychology", analysis.titlePsychology)
        put("clickSynergy", analysis.clickSynergy)
        put("emotionalTriggers", JSONArray().apply {
            analysis.emotionalTriggers.forEach { t ->
                put(JSONObject().apply {
                    put("name", t.name)
                    put("intensity", t.intensity)
                    put("explanation", t.explanation)
                })
            }
        })
        put("hookFirst30Seconds", analysis.hookFirst30Seconds)
        put("retentionStructure", analysis.retentionStructure)
        put("algorithmSignals", analysis.algorithmSignals)
        put("commentAndShareDrivers", analysis.commentAndShareDrivers)
        put("replicablePlaybook", JSONArray().apply {
            analysis.replicablePlaybook.forEach { step ->
                put(JSONObject().apply {
                    put("stepNumber", step.stepNumber)
                    put("title", step.title)
                    put("action", step.action)
                })
            }
        })
        put("saturationAndAdaptation", analysis.saturationAndAdaptation)
        put("customNicheTip", analysis.customNicheTip)
        put("keyTakeawayQuote", analysis.keyTakeawayQuote)
        put("scores", JSONObject().apply {
            put("hookScore", analysis.scores.hookScore)
            put("thumbnailScore", analysis.scores.thumbnailScore)
            put("titleScore", analysis.scores.titleScore)
            put("emotionScore", analysis.scores.emotionScore)
            put("retentionScore", analysis.scores.retentionScore)
            put("shareabilityScore", analysis.scores.shareabilityScore)
        })
        put("brazilBlueprint", JSONObject().apply {
            val bp = analysis.brazilBlueprint
            put("targetNicheApplied", bp.targetNicheApplied)
            put("adaptableNiches", JSONArray(bp.adaptableNiches))
            put("culturalBridge", bp.culturalBridge)
            put("howToMakeItBetter", JSONArray(bp.howToMakeItBetter))
            put("zeroSubTitleSuggestions", JSONArray(bp.zeroSubTitleSuggestions))
            put("zeroSubThumbnailConcept", bp.zeroSubThumbnailConcept)
            put("zeroSubFirst15Seconds", bp.zeroSubFirst15Seconds)
            put("zeroSubLaunchStrategy", bp.zeroSubLaunchStrategy)
            put("biggestMistakeToAvoid", bp.biggestMistakeToAvoid)
        })
        if (analysis.anglePivotPlan.isPopulated) {
            put("anglePivotPlan", encodeAnglePivot(analysis.anglePivotPlan))
        }
        if (analysis.deepIntelligence.isPopulated) {
            put("deepIntelligence", encodeDeepIntelligence(analysis.deepIntelligence))
        }
        if (analysis.lastCtrEvaluation.isPopulated) {
            put("lastCtrEvaluation", encodeCtrEvaluation(analysis.lastCtrEvaluation))
        }
        if (analysis.productionProject.isPopulated) {
            put("productionProject", encodeProductionProject(analysis.productionProject))
        }
        put("analyzedAtMillis", analysis.analyzedAtMillis)
    }.toString()

    fun decodeAnalysis(jsonStr: String, fallbackVideoId: String = ""): ViralAnalysis {
        val obj = JSONObject(jsonStr)
        val triggersArr = obj.optJSONArray("emotionalTriggers") ?: JSONArray()
        val triggers = (0 until triggersArr.length()).mapNotNull { i ->
            triggersArr.optJSONObject(i)?.let { t ->
                EmotionalTrigger(
                    name = t.optString("name", "Curiosidade"),
                    intensity = t.optInt("intensity", 70).coerceIn(0, 100),
                    explanation = t.optString("explanation", ""),
                )
            }
        }
        val playbookArr = obj.optJSONArray("replicablePlaybook") ?: JSONArray()
        val playbook = (0 until playbookArr.length()).mapNotNull { i ->
            playbookArr.optJSONObject(i)?.let { p ->
                PlaybookStep(
                    stepNumber = p.optInt("stepNumber", i + 1),
                    title = p.optString("title", "Passo ${i + 1}"),
                    action = p.optString("action", ""),
                )
            }
        }
        val scoresObj = obj.optJSONObject("scores") ?: JSONObject()
        val bpObj = obj.optJSONObject("brazilBlueprint")
        val bp = if (bpObj != null) {
            val nichesArr = bpObj.optJSONArray("adaptableNiches") ?: JSONArray()
            val niches = (0 until nichesArr.length()).mapNotNull { nichesArr.optString(it).takeIf(String::isNotBlank) }
            val betterArr = bpObj.optJSONArray("howToMakeItBetter") ?: JSONArray()
            val better = (0 until betterArr.length()).mapNotNull { betterArr.optString(it).takeIf(String::isNotBlank) }
            val titlesArr = bpObj.optJSONArray("zeroSubTitleSuggestions") ?: JSONArray()
            val titles = (0 until titlesArr.length()).mapNotNull { titlesArr.optString(it).takeIf(String::isNotBlank) }
            BrazilZeroSubBlueprint(
                targetNicheApplied = bpObj.optString("targetNicheApplied", ""),
                adaptableNiches = niches,
                culturalBridge = bpObj.optString("culturalBridge", ""),
                howToMakeItBetter = better,
                zeroSubTitleSuggestions = titles,
                zeroSubThumbnailConcept = bpObj.optString("zeroSubThumbnailConcept", ""),
                zeroSubFirst15Seconds = bpObj.optString("zeroSubFirst15Seconds", ""),
                zeroSubLaunchStrategy = bpObj.optString("zeroSubLaunchStrategy", ""),
                biggestMistakeToAvoid = bpObj.optString("biggestMistakeToAvoid", ""),
            )
        } else {
            BrazilZeroSubBlueprint()
        }
        return ViralAnalysis(
            videoId = obj.optString("videoId", fallbackVideoId).ifBlank { fallbackVideoId },
            overallViralScore = obj.optInt("overallViralScore", 75).coerceIn(0, 100),
            classification = obj.optString("classification", "Alta Tração"),
            detectedNiche = obj.optString("detectedNiche", "Geral"),
            originCountry = obj.optString("originCountry", ""),
            executiveSummary = obj.optString("executiveSummary", ""),
            subscriberFactorAnalysis = obj.optString("subscriberFactorAnalysis", ""),
            thumbnailVisualAnalysis = obj.optString("thumbnailVisualAnalysis", ""),
            titlePsychology = obj.optString("titlePsychology", ""),
            clickSynergy = obj.optString("clickSynergy", ""),
            emotionalTriggers = triggers,
            hookFirst30Seconds = obj.optString("hookFirst30Seconds", ""),
            retentionStructure = obj.optString("retentionStructure", ""),
            algorithmSignals = obj.optString("algorithmSignals", ""),
            commentAndShareDrivers = obj.optString("commentAndShareDrivers", ""),
            replicablePlaybook = playbook,
            saturationAndAdaptation = obj.optString("saturationAndAdaptation", ""),
            customNicheTip = obj.optString("customNicheTip", ""),
            keyTakeawayQuote = obj.optString("keyTakeawayQuote", ""),
            scores = ViralPillarScores(
                hookScore = scoresObj.optInt("hookScore", 75).coerceIn(0, 100),
                thumbnailScore = scoresObj.optInt("thumbnailScore", 75).coerceIn(0, 100),
                titleScore = scoresObj.optInt("titleScore", 75).coerceIn(0, 100),
                emotionScore = scoresObj.optInt("emotionScore", 75).coerceIn(0, 100),
                retentionScore = scoresObj.optInt("retentionScore", 75).coerceIn(0, 100),
                shareabilityScore = scoresObj.optInt("shareabilityScore", 75).coerceIn(0, 100),
            ),
            brazilBlueprint = bp,
            anglePivotPlan = decodeAnglePivot(obj.optJSONObject("anglePivotPlan")),
            deepIntelligence = decodeDeepIntelligence(obj.optJSONObject("deepIntelligence")),
            lastCtrEvaluation = decodeCtrEvaluation(obj.optJSONObject("lastCtrEvaluation")),
            productionProject = decodeProductionProject(obj.optJSONObject("productionProject")),
            analyzedAtMillis = obj.optLong("analyzedAtMillis", System.currentTimeMillis()),
        )
    }

    private fun encodeAnglePivot(plan: AnglePivotMasterplan): JSONObject = JSONObject().apply {
        put("originalAngle", plan.originalAngle)
        put("newAngleName", plan.newAngleName)
        put("angleDirectionHint", plan.angleDirectionHint)
        put("whyNewAngleWins", plan.whyNewAngleWins)
        put("whatToKeep", JSONArray(plan.whatToKeep))
        put("whatToChange", JSONArray(plan.whatToChange))
        put("titleOptions", JSONArray().apply {
            plan.titleOptions.forEach { opt ->
                put(JSONObject().apply {
                    put("title", opt.title)
                    put("clickLogic", opt.clickLogic)
                })
            }
        })
        put("thumbnailMasterplan", plan.thumbnailMasterplan)
        put("scriptBlocks", JSONArray().apply {
            plan.scriptBlocks.forEach { block ->
                put(JSONObject().apply {
                    put("phaseLabel", block.phaseLabel)
                    put("goal", block.goal)
                    put("scriptAndDirection", block.scriptAndDirection)
                    put("retentionTrick", block.retentionTrick)
                })
            }
        })
        put("editingAndPacing", plan.editingAndPacing)
        put("commentPromptInVideo", plan.commentPromptInVideo)
        put("pinnedCommentTemplate", plan.pinnedCommentTemplate)
        put("publishingPlan", plan.publishingPlan)
        put("executionChecklist", JSONArray(plan.executionChecklist))
        put("commonTraps", JSONArray(plan.commonTraps))
        put("metricsToWatch", plan.metricsToWatch)
        put("generatedAtMillis", plan.generatedAtMillis)
    }

    private fun decodeAnglePivot(obj: JSONObject?): AnglePivotMasterplan {
        if (obj == null) return AnglePivotMasterplan()
        fun strList(key: String): List<String> {
            val arr = obj.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        }
        val titleArr = obj.optJSONArray("titleOptions") ?: JSONArray()
        val titles = (0 until titleArr.length()).mapNotNull { i ->
            titleArr.optJSONObject(i)?.let { t ->
                val titleText = t.optString("title", "")
                if (titleText.isBlank()) null else AngleTitleOption(
                    title = titleText,
                    clickLogic = t.optString("clickLogic", ""),
                )
            }
        }
        val blockArr = obj.optJSONArray("scriptBlocks") ?: JSONArray()
        val blocks = (0 until blockArr.length()).mapNotNull { i ->
            blockArr.optJSONObject(i)?.let { b ->
                val phase = b.optString("phaseLabel", "")
                if (phase.isBlank()) null else ScriptBlockGuide(
                    phaseLabel = phase,
                    goal = b.optString("goal", ""),
                    scriptAndDirection = b.optString("scriptAndDirection", ""),
                    retentionTrick = b.optString("retentionTrick", ""),
                )
            }
        }
        return AnglePivotMasterplan(
            originalAngle = obj.optString("originalAngle", ""),
            newAngleName = obj.optString("newAngleName", ""),
            angleDirectionHint = obj.optString("angleDirectionHint", ""),
            whyNewAngleWins = obj.optString("whyNewAngleWins", ""),
            whatToKeep = strList("whatToKeep"),
            whatToChange = strList("whatToChange"),
            titleOptions = titles,
            thumbnailMasterplan = obj.optString("thumbnailMasterplan", ""),
            scriptBlocks = blocks,
            editingAndPacing = obj.optString("editingAndPacing", ""),
            commentPromptInVideo = obj.optString("commentPromptInVideo", ""),
            pinnedCommentTemplate = obj.optString("pinnedCommentTemplate", ""),
            publishingPlan = obj.optString("publishingPlan", ""),
            executionChecklist = strList("executionChecklist"),
            commonTraps = strList("commonTraps"),
            metricsToWatch = obj.optString("metricsToWatch", ""),
            generatedAtMillis = obj.optLong("generatedAtMillis", System.currentTimeMillis()),
        )
    }

    private fun encodeDeepIntelligence(pack: DeepIntelligencePack): JSONObject = JSONObject().apply {
        val out = pack.channelOutlier
        put("channelOutlier", JSONObject().apply {
            put("channelMedianViews", out.channelMedianViews)
            put("channelAvgViews", out.channelAvgViews)
            put("sampleSize", out.sampleSize)
            put("trueOutlierMultiplier", out.trueOutlierMultiplier)
            put("recentViralCount", out.recentViralCount)
            put("topRecentVideos", JSONArray().apply {
                out.topRecentVideos.forEach { v ->
                    put(JSONObject().apply {
                        put("videoId", v.videoId)
                        put("title", v.title)
                        put("viewCount", v.viewCount)
                        put("durationIso", v.durationIso)
                        put("thumbnailUrl", v.thumbnailUrl)
                        put("outlierVsMedian", v.outlierVsMedian)
                    })
                }
            })
        })
        val cm = pack.commentMining
        put("commentMining", JSONObject().apply {
            put("commentsAnalyzed", cm.commentsAnalyzed)
            put("sentimentSummary", cm.sentimentSummary)
            put("whatAudienceLoved", JSONArray(cm.whatAudienceLoved))
            put("unansweredGaps", JSONArray(cm.unansweredGaps))
            put("recurringPhrases", JSONArray(cm.recurringPhrases))
        })
        val sat = pack.brazilSaturation
        put("brazilSaturation", JSONObject().apply {
            put("searchQueryPt", sat.searchQueryPt)
            put("similarVideosFound", sat.similarVideosFound)
            put("topBrViews", sat.topBrViews)
            put("avgBrViews", sat.avgBrViews)
            put("blueOceanScore", sat.blueOceanScore)
            put("verdictLabel", sat.verdictLabel)
            put("strategicAdvice", sat.strategicAdvice)
            put("competitors", JSONArray().apply {
                sat.competitors.forEach { c ->
                    put(JSONObject().apply {
                        put("videoId", c.videoId)
                        put("title", c.title)
                        put("channelTitle", c.channelTitle)
                        put("viewCount", c.viewCount)
                        put("thumbnailUrl", c.thumbnailUrl)
                    })
                }
            })
        })
        val spy = pack.channelSpy
        put("channelSpy", JSONObject().apply {
            put("isRepeatableChannel", spy.isRepeatableChannel)
            put("patternSummary", spy.patternSummary)
            put("repeatableFormat", spy.repeatableFormat)
            put("bestDurationSweetSpot", spy.bestDurationSweetSpot)
        })
        put("generatedAtMillis", pack.generatedAtMillis)
    }

    private fun decodeDeepIntelligence(obj: JSONObject?): DeepIntelligencePack {
        if (obj == null) return DeepIntelligencePack()
        fun strList(parent: JSONObject, key: String): List<String> {
            val arr = parent.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        }
        val outObj = obj.optJSONObject("channelOutlier")
        val out = if (outObj != null) {
            val vidsArr = outObj.optJSONArray("topRecentVideos") ?: JSONArray()
            val vids = (0 until vidsArr.length()).mapNotNull { i ->
                vidsArr.optJSONObject(i)?.let { v ->
                    val id = v.optString("videoId", "")
                    if (id.isBlank()) null else ChannelMiniVideo(
                        videoId = id,
                        title = v.optString("title", ""),
                        viewCount = v.optLong("viewCount", 0L),
                        durationIso = v.optString("durationIso", ""),
                        thumbnailUrl = v.optString("thumbnailUrl", ""),
                        outlierVsMedian = v.optDouble("outlierVsMedian", 0.0),
                    )
                }
            }
            ChannelOutlierReport(
                channelMedianViews = outObj.optLong("channelMedianViews", 0L),
                channelAvgViews = outObj.optLong("channelAvgViews", 0L),
                sampleSize = outObj.optInt("sampleSize", 0),
                trueOutlierMultiplier = outObj.optDouble("trueOutlierMultiplier", 0.0),
                recentViralCount = outObj.optInt("recentViralCount", 0),
                topRecentVideos = vids,
            )
        } else {
            ChannelOutlierReport()
        }
        val cmObj = obj.optJSONObject("commentMining")
        val cm = if (cmObj != null) {
            CommentMiningReport(
                commentsAnalyzed = cmObj.optInt("commentsAnalyzed", 0),
                sentimentSummary = cmObj.optString("sentimentSummary", ""),
                whatAudienceLoved = strList(cmObj, "whatAudienceLoved"),
                unansweredGaps = strList(cmObj, "unansweredGaps"),
                recurringPhrases = strList(cmObj, "recurringPhrases"),
            )
        } else {
            CommentMiningReport()
        }
        val satObj = obj.optJSONObject("brazilSaturation")
        val sat = if (satObj != null) {
            val compArr = satObj.optJSONArray("competitors") ?: JSONArray()
            val comps = (0 until compArr.length()).mapNotNull { i ->
                compArr.optJSONObject(i)?.let { c ->
                    val id = c.optString("videoId", "")
                    if (id.isBlank()) null else BrCompetitorVideo(
                        videoId = id,
                        title = c.optString("title", ""),
                        channelTitle = c.optString("channelTitle", ""),
                        viewCount = c.optLong("viewCount", 0L),
                        thumbnailUrl = c.optString("thumbnailUrl", ""),
                    )
                }
            }
            BrazilSaturationReport(
                searchQueryPt = satObj.optString("searchQueryPt", ""),
                similarVideosFound = satObj.optInt("similarVideosFound", 0),
                topBrViews = satObj.optLong("topBrViews", 0L),
                avgBrViews = satObj.optLong("avgBrViews", 0L),
                blueOceanScore = satObj.optInt("blueOceanScore", 0),
                verdictLabel = satObj.optString("verdictLabel", ""),
                strategicAdvice = satObj.optString("strategicAdvice", ""),
                competitors = comps,
            )
        } else {
            BrazilSaturationReport()
        }
        val spyObj = obj.optJSONObject("channelSpy")
        val spy = if (spyObj != null) {
            ChannelSpyReport(
                isRepeatableChannel = spyObj.optBoolean("isRepeatableChannel", false),
                patternSummary = spyObj.optString("patternSummary", ""),
                repeatableFormat = spyObj.optString("repeatableFormat", ""),
                bestDurationSweetSpot = spyObj.optString("bestDurationSweetSpot", ""),
            )
        } else {
            ChannelSpyReport()
        }
        return DeepIntelligencePack(
            channelOutlier = out,
            commentMining = cm,
            brazilSaturation = sat,
            channelSpy = spy,
            generatedAtMillis = obj.optLong("generatedAtMillis", System.currentTimeMillis()),
        )
    }

    private fun encodeCtrEvaluation(eval: TitleCtrEvaluation): JSONObject = JSONObject().apply {
        put("testedTitle", eval.testedTitle)
        put("ctrScore", eval.ctrScore)
        put("curiosityScore", eval.curiosityScore)
        put("clarityScore", eval.clarityScore)
        put("emotionScore", eval.emotionScore)
        put("verdict", eval.verdict)
        put("diagnosis", eval.diagnosis)
        put("upgradedTitles", JSONArray(eval.upgradedTitles))
        put("evaluatedAtMillis", eval.evaluatedAtMillis)
    }

    private fun decodeCtrEvaluation(obj: JSONObject?): TitleCtrEvaluation {
        if (obj == null) return TitleCtrEvaluation()
        val arr = obj.optJSONArray("upgradedTitles") ?: JSONArray()
        val upgraded = (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        return TitleCtrEvaluation(
            testedTitle = obj.optString("testedTitle", ""),
            ctrScore = obj.optInt("ctrScore", 0),
            curiosityScore = obj.optInt("curiosityScore", 0),
            clarityScore = obj.optInt("clarityScore", 0),
            emotionScore = obj.optInt("emotionScore", 0),
            verdict = obj.optString("verdict", ""),
            diagnosis = obj.optString("diagnosis", ""),
            upgradedTitles = upgraded,
            evaluatedAtMillis = obj.optLong("evaluatedAtMillis", System.currentTimeMillis()),
        )
    }

    private fun encodeProductionProject(project: ProductionProjectPack): JSONObject = JSONObject().apply {
        put("projectTitle", project.projectTitle)
        put("basedOnAngle", project.basedOnAngle)
        put("targetDuration", project.targetDuration)
        put("visualStyleLock", project.visualStyleLock)
        put("characterSheet", JSONObject().apply {
            val cs = project.characterSheet
            put("name", cs.name)
            put("appearance", cs.appearance)
            put("outfit", cs.outfit)
            put("expressionStyle", cs.expressionStyle)
            put("negativePrompt", cs.negativePrompt)
        })
        put("thumbnailPrompt", project.thumbnailPrompt)
        put("voiceDirection", project.voiceDirection)
        put("scenes", JSONArray().apply {
            project.scenes.forEach { s ->
                put(JSONObject().apply {
                    put("sceneNumber", s.sceneNumber)
                    put("timeRange", s.timeRange)
                    put("shotType", s.shotType)
                    put("voiceScriptPt", s.voiceScriptPt)
                    put("aiVideoPrompt", s.aiVideoPrompt)
                    put("sfxAndTransition", s.sfxAndTransition)
                    put("onScreenText", s.onScreenText)
                })
            }
        })
        put("errorPreventionChecklist", JSONArray(project.errorPreventionChecklist))
        put("generatedAtMillis", project.generatedAtMillis)
    }

    private fun decodeProductionProject(obj: JSONObject?): ProductionProjectPack {
        if (obj == null) return ProductionProjectPack()
        val csObj = obj.optJSONObject("characterSheet")
        val cs = if (csObj != null) {
            CharacterSheet(
                name = csObj.optString("name", ""),
                appearance = csObj.optString("appearance", ""),
                outfit = csObj.optString("outfit", ""),
                expressionStyle = csObj.optString("expressionStyle", ""),
                negativePrompt = csObj.optString("negativePrompt", ""),
            )
        } else {
            CharacterSheet()
        }
        val scenesArr = obj.optJSONArray("scenes") ?: JSONArray()
        val scenes = (0 until scenesArr.length()).mapNotNull { i ->
            scenesArr.optJSONObject(i)?.let { s ->
                ProductionScene(
                    sceneNumber = s.optInt("sceneNumber", i + 1),
                    timeRange = s.optString("timeRange", ""),
                    shotType = s.optString("shotType", ""),
                    voiceScriptPt = s.optString("voiceScriptPt", ""),
                    aiVideoPrompt = s.optString("aiVideoPrompt", ""),
                    sfxAndTransition = s.optString("sfxAndTransition", ""),
                    onScreenText = s.optString("onScreenText", ""),
                )
            }
        }
        val checklistArr = obj.optJSONArray("errorPreventionChecklist") ?: JSONArray()
        val checklist = (0 until checklistArr.length()).mapNotNull {
            checklistArr.optString(it).takeIf(String::isNotBlank)
        }
        return ProductionProjectPack(
            projectTitle = obj.optString("projectTitle", ""),
            basedOnAngle = obj.optString("basedOnAngle", ""),
            targetDuration = obj.optString("targetDuration", ""),
            visualStyleLock = obj.optString("visualStyleLock", ""),
            characterSheet = cs,
            thumbnailPrompt = obj.optString("thumbnailPrompt", ""),
            voiceDirection = obj.optString("voiceDirection", ""),
            scenes = scenes,
            errorPreventionChecklist = checklist,
            generatedAtMillis = obj.optLong("generatedAtMillis", System.currentTimeMillis()),
        )
    }
}
