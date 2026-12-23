package com.example.data.local

import com.example.data.model.AnglePivotMasterplan
import com.example.data.model.AngleTitleOption
import com.example.data.model.AuditFixItem
import com.example.data.model.BrCompetitorVideo
import com.example.data.model.BrazilSaturationReport
import com.example.data.model.BrazilZeroSubBlueprint
import com.example.data.model.ChannelMiniVideo
import com.example.data.model.ChannelOutlierReport
import com.example.data.model.ChannelSpyReport
import com.example.data.model.ChapterLine
import com.example.data.model.CharacterSheet
import com.example.data.model.CommentMiningReport
import com.example.data.model.CountryPresenceReport
import com.example.data.model.DeepIntelligencePack
import com.example.data.model.EmotionalTrigger
import com.example.data.model.HookVariant
import com.example.data.model.OpenLoopPoint
import com.example.data.model.PlaybookStep
import com.example.data.model.PrePublishAuditReport
import com.example.data.model.ProductionProjectPack
import com.example.data.model.ProductionScene
import com.example.data.model.PublishKitPack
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
        if (analysis.prePublishAudit.isPopulated) {
            put("prePublishAudit", encodePrePublishAudit(analysis.prePublishAudit))
        }
        if (analysis.publishKit.isPopulated) {
            put("publishKit", encodePublishKit(analysis.publishKit))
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
            prePublishAudit = decodePrePublishAudit(obj.optJSONObject("prePublishAudit")),
            publishKit = decodePublishKit(obj.optJSONObject("publishKit")),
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
        put("globalPresence", JSONArray().apply {
            pack.globalPresence.forEach { cp ->
                put(JSONObject().apply {
                    put("countryCode", cp.countryCode)
                    put("countryName", cp.countryName)
                    put("languageCode", cp.languageCode)
                    put("searchQuery", cp.searchQuery)
                    put("similarVideosFound", cp.similarVideosFound)
                    put("topViews", cp.topViews)
                    put("statusLabel", cp.statusLabel)
                    put("topMatches", JSONArray().apply {
                        cp.topMatches.forEach { c ->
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
            }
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
        val globalArr = obj.optJSONArray("globalPresence") ?: JSONArray()
        val globalPresence = (0 until globalArr.length()).mapNotNull { i ->
            globalArr.optJSONObject(i)?.let { cp ->
                val matchesArr = cp.optJSONArray("topMatches") ?: JSONArray()
                val matches = (0 until matchesArr.length()).mapNotNull { j ->
                    matchesArr.optJSONObject(j)?.let { c ->
                        BrCompetitorVideo(
                            videoId = c.optString("videoId", ""),
                            title = c.optString("title", ""),
                            channelTitle = c.optString("channelTitle", ""),
                            viewCount = c.optLong("viewCount", 0L),
                            thumbnailUrl = c.optString("thumbnailUrl", ""),
                        )
                    }
                }
                CountryPresenceReport(
                    countryCode = cp.optString("countryCode", ""),
                    countryName = cp.optString("countryName", ""),
                    languageCode = cp.optString("languageCode", ""),
                    searchQuery = cp.optString("searchQuery", ""),
                    similarVideosFound = cp.optInt("similarVideosFound", 0),
                    topViews = cp.optLong("topViews", 0L),
                    statusLabel = cp.optString("statusLabel", ""),
                    topMatches = matches,
                )
            }
        }
        return DeepIntelligencePack(
            channelOutlier = out,
            commentMining = cm,
            brazilSaturation = sat,
            channelSpy = spy,
            globalPresence = globalPresence,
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
        put("masterAiInstruction", project.masterAiInstruction)
        put("whatMadeItViral", JSONArray(project.whatMadeItViral))
        put("keepVsChangeSummary", project.keepVsChangeSummary)
        put("titleOptions", JSONArray(project.titleOptions))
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
        put("editingAndPacingGuide", project.editingAndPacingGuide)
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
                    put("brollKeywordsEn", s.brollKeywordsEn)
                    put("aiImagePrompt", s.aiImagePrompt)
                })
            }
        })
        put("errorPreventionChecklist", JSONArray(project.errorPreventionChecklist))
        put("targetSceneCount", project.targetSceneCount)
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
                    brollKeywordsEn = s.optString("brollKeywordsEn", ""),
                    aiImagePrompt = s.optString("aiImagePrompt", ""),
                )
            }
        }
        val checklistArr = obj.optJSONArray("errorPreventionChecklist") ?: JSONArray()
        val checklist = (0 until checklistArr.length()).mapNotNull {
            checklistArr.optString(it).takeIf(String::isNotBlank)
        }
        val viralArr = obj.optJSONArray("whatMadeItViral") ?: JSONArray()
        val whatMadeItViral = (0 until viralArr.length()).mapNotNull {
            viralArr.optString(it).takeIf(String::isNotBlank)
        }
        val titleArr = obj.optJSONArray("titleOptions") ?: JSONArray()
        val titleOptions = (0 until titleArr.length()).mapNotNull {
            titleArr.optString(it).takeIf(String::isNotBlank)
        }
        return ProductionProjectPack(
            projectTitle = obj.optString("projectTitle", ""),
            basedOnAngle = obj.optString("basedOnAngle", ""),
            targetDuration = obj.optString("targetDuration", ""),
            masterAiInstruction = obj.optString("masterAiInstruction", ""),
            whatMadeItViral = whatMadeItViral,
            keepVsChangeSummary = obj.optString("keepVsChangeSummary", ""),
            titleOptions = titleOptions,
            visualStyleLock = obj.optString("visualStyleLock", ""),
            characterSheet = cs,
            thumbnailPrompt = obj.optString("thumbnailPrompt", ""),
            voiceDirection = obj.optString("voiceDirection", ""),
            editingAndPacingGuide = obj.optString("editingAndPacingGuide", ""),
            scenes = scenes,
            errorPreventionChecklist = checklist,
            targetSceneCount = obj.optInt("targetSceneCount", scenes.size),
            generatedAtMillis = obj.optLong("generatedAtMillis", System.currentTimeMillis()),
        )
    }

    private fun encodePrePublishAudit(audit: PrePublishAuditReport): JSONObject = JSONObject().apply {
        put("auditedTitle", audit.auditedTitle)
        put("auditedChanges", audit.auditedChanges)
        put("auditedHook", audit.auditedHook)
        put("auditedCover", audit.auditedCover)
        put("plannedDuration", audit.plannedDuration)
        put("viralChancePercent", audit.viralChancePercent)
        put("verdictLabel", audit.verdictLabel)
        put("honestSummary", audit.honestSummary)
        put("differentiationScore", audit.differentiationScore)
        put("clickPowerScore", audit.clickPowerScore)
        put("retentionHookScore", audit.retentionHookScore)
        put("marketTimingScore", audit.marketTimingScore)
        put("whatIsWorking", JSONArray(audit.whatIsWorking))
        put("criticalFixes", JSONArray().apply {
            audit.criticalFixes.forEach { f ->
                put(JSONObject().apply {
                    put("priority", f.priority)
                    put("area", f.area)
                    put("problem", f.problem)
                    put("howToFix", f.howToFix)
                    put("estimatedGain", f.estimatedGain)
                })
            }
        })
        put("improvedTitleSuggestion", audit.improvedTitleSuggestion)
        put("improvedHookSuggestion", audit.improvedHookSuggestion)
        put("publishReadyChecklist", JSONArray(audit.publishReadyChecklist))
        put("generatedAtMillis", audit.generatedAtMillis)
    }

    private fun decodePrePublishAudit(obj: JSONObject?): PrePublishAuditReport {
        if (obj == null) return PrePublishAuditReport()
        val workingArr = obj.optJSONArray("whatIsWorking") ?: JSONArray()
        val working = (0 until workingArr.length()).mapNotNull {
            workingArr.optString(it).takeIf(String::isNotBlank)
        }
        val fixesArr = obj.optJSONArray("criticalFixes") ?: JSONArray()
        val fixes = (0 until fixesArr.length()).mapNotNull { i ->
            fixesArr.optJSONObject(i)?.let { f ->
                AuditFixItem(
                    priority = f.optString("priority", "MÉDIA"),
                    area = f.optString("area", ""),
                    problem = f.optString("problem", ""),
                    howToFix = f.optString("howToFix", ""),
                    estimatedGain = f.optString("estimatedGain", ""),
                )
            }
        }
        val checkArr = obj.optJSONArray("publishReadyChecklist") ?: JSONArray()
        val checklist = (0 until checkArr.length()).mapNotNull {
            checkArr.optString(it).takeIf(String::isNotBlank)
        }
        return PrePublishAuditReport(
            auditedTitle = obj.optString("auditedTitle", ""),
            auditedChanges = obj.optString("auditedChanges", ""),
            auditedHook = obj.optString("auditedHook", ""),
            auditedCover = obj.optString("auditedCover", ""),
            plannedDuration = obj.optString("plannedDuration", ""),
            viralChancePercent = obj.optInt("viralChancePercent", 0),
            verdictLabel = obj.optString("verdictLabel", ""),
            honestSummary = obj.optString("honestSummary", ""),
            differentiationScore = obj.optInt("differentiationScore", 0),
            clickPowerScore = obj.optInt("clickPowerScore", 0),
            retentionHookScore = obj.optInt("retentionHookScore", 0),
            marketTimingScore = obj.optInt("marketTimingScore", 0),
            whatIsWorking = working,
            criticalFixes = fixes,
            improvedTitleSuggestion = obj.optString("improvedTitleSuggestion", ""),
            improvedHookSuggestion = obj.optString("improvedHookSuggestion", ""),
            publishReadyChecklist = checklist,
            generatedAtMillis = obj.optLong("generatedAtMillis", System.currentTimeMillis()),
        )
    }

    private fun encodePublishKit(kit: PublishKitPack): JSONObject = JSONObject().apply {
        put("seoDescriptionPt", kit.seoDescriptionPt)
        put("creditsNotePt", kit.creditsNotePt)
        put("mentionedChannels", JSONArray(kit.mentionedChannels))
        put("chapters", JSONArray().apply {
            kit.chapters.forEach { ch ->
                put(JSONObject().apply {
                    put("timestamp", ch.timestamp)
                    put("titlePt", ch.titlePt)
                })
            }
        })
        put("hashtags", JSONArray(kit.hashtags))
        put("videoTags", JSONArray(kit.videoTags))
        put("pinnedCommentPt", kit.pinnedCommentPt)
        put("endScreenHookPt", kit.endScreenHookPt)
        put("nextEpisodeIdeaPt", kit.nextEpisodeIdeaPt)
        put("hookVariants", JSONArray().apply {
            kit.hookVariants.forEach { h ->
                put(JSONObject().apply {
                    put("style", h.style)
                    put("scriptPt", h.scriptPt)
                })
            }
        })
        put("openLoops", JSONArray().apply {
            kit.openLoops.forEach { l ->
                put(JSONObject().apply {
                    put("timestamp", l.timestamp)
                    put("openQuestionPt", l.openQuestionPt)
                    put("payoffHintPt", l.payoffHintPt)
                })
            }
        })
        put("generatedAtMillis", kit.generatedAtMillis)
    }

    private fun decodePublishKit(obj: JSONObject?): PublishKitPack {
        if (obj == null) return PublishKitPack()
        val chArr = obj.optJSONArray("chapters") ?: JSONArray()
        val chapters = (0 until chArr.length()).mapNotNull { i ->
            chArr.optJSONObject(i)?.let {
                ChapterLine(it.optString("timestamp", "00:00"), it.optString("titlePt", ""))
            }?.takeIf { it.titlePt.isNotBlank() }
        }
        val tagsArr = obj.optJSONArray("hashtags") ?: JSONArray()
        val hashtags = (0 until tagsArr.length()).mapNotNull { tagsArr.optString(it).takeIf(String::isNotBlank) }
        val hArr = obj.optJSONArray("hookVariants") ?: JSONArray()
        val hooks = (0 until hArr.length()).mapNotNull { i ->
            hArr.optJSONObject(i)?.let {
                HookVariant(it.optString("style", "Gancho"), it.optString("scriptPt", ""))
            }?.takeIf { it.scriptPt.isNotBlank() }
        }
        val lArr = obj.optJSONArray("openLoops") ?: JSONArray()
        val loops = (0 until lArr.length()).mapNotNull { i ->
            lArr.optJSONObject(i)?.let {
                OpenLoopPoint(
                    timestamp = it.optString("timestamp", "00:45"),
                    openQuestionPt = it.optString("openQuestionPt", ""),
                    payoffHintPt = it.optString("payoffHintPt", ""),
                )
            }?.takeIf { it.openQuestionPt.isNotBlank() }
        }
        val mentionsArr = obj.optJSONArray("mentionedChannels") ?: JSONArray()
        val mentions = (0 until mentionsArr.length()).mapNotNull { mentionsArr.optString(it).takeIf(String::isNotBlank) }
        val vTagsArr = obj.optJSONArray("videoTags") ?: JSONArray()
        val videoTags = (0 until vTagsArr.length()).mapNotNull { vTagsArr.optString(it).takeIf(String::isNotBlank) }
        return PublishKitPack(
            seoDescriptionPt = obj.optString("seoDescriptionPt", ""),
            creditsNotePt = obj.optString("creditsNotePt", ""),
            mentionedChannels = mentions,
            chapters = chapters,
            hashtags = hashtags,
            videoTags = videoTags,
            pinnedCommentPt = obj.optString("pinnedCommentPt", ""),
            endScreenHookPt = obj.optString("endScreenHookPt", ""),
            nextEpisodeIdeaPt = obj.optString("nextEpisodeIdeaPt", ""),
            hookVariants = hooks,
            openLoops = loops,
            generatedAtMillis = obj.optLong("generatedAtMillis", 0L),
        )
    }
}
