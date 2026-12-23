package com.example.data.remote

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.BrCompetitorVideo
import com.example.data.model.ChannelDiagnosticSnapshot
import com.example.data.model.ChannelIdentifier
import com.example.data.model.ChannelMatchProfile
import com.example.data.model.ChannelMiniVideo
import com.example.data.model.ChannelOutlierReport
import com.example.data.model.ChannelRawInfo
import com.example.data.model.ChannelUploadedVideoSnapshot
import com.example.data.model.DurationFilterMode
import com.example.data.model.Formatters
import com.example.data.model.NicheCategory
import com.example.data.model.VideoComment
import com.example.data.model.ViralRegion
import com.example.data.model.ViralVideo
import com.example.data.model.YouTubeChannelParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.max

private const val TAG = "YouTubeRepository"
private const val PLACEHOLDER_KEY = "MY_YOUTUBE_API_KEY"
private const val YOUTUBE_CACHE_TTL_MS = 6 * 60 * 60 * 1000L
private val GLOBAL_FAST_CODES = listOf("BR", "US", "ES", "GB", "JP", "HK")

class YouTubeRepository(
    private val customKeyProvider: () -> String = { "" },
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // 6-hour in-memory caches minimize YouTube API quota burn across refreshes & revisits
    private val channelMetaCache = ConcurrentHashMap<String, Pair<Long, String>>()
    private val trendingPageCache = ConcurrentHashMap<String, Pair<Long, Pair<List<ViralVideo>, String?>>>()
    private val searchBatchCache = ConcurrentHashMap<String, Pair<Long, SearchBatchResult.Success>>()
    private val channelOutlierCache = ConcurrentHashMap<String, Pair<Long, ChannelOutlierReport>>()
    private val commentsCache = ConcurrentHashMap<String, Pair<Long, List<VideoComment>>>()
    private val brazilCompetitorsCache = ConcurrentHashMap<String, Pair<Long, List<BrCompetitorVideo>>>()
    private val channelProfileCache = ConcurrentHashMap<String, Pair<Long, ChannelRawInfo>>()

    private fun isQuotaOrRateLimit(code: Int, body: String): Boolean {
        if (code == 429) return true
        return code == 403 && (
            body.contains("quotaExceeded", ignoreCase = true) ||
                body.contains("dailyLimitExceeded", ignoreCase = true) ||
                body.contains("rateLimitExceeded", ignoreCase = true) ||
                body.contains("userRateLimitExceeded", ignoreCase = true)
            )
    }

    private val defaultApiKey: String
        get() {
            val raw = try {
                BuildConfig.YOUTUBE_API_KEY
            } catch (_: Throwable) {
                ""
            }
            return if (raw.isBlank() || raw == PLACEHOLDER_KEY) "" else raw.trim()
        }

    private val apiKey: String
        get() = customKeyProvider().trim().ifBlank { defaultApiKey }

    val isDefaultKeyConfigured: Boolean
        get() = defaultApiKey.isNotEmpty()

    val isUsingCustomKey: Boolean
        get() = customKeyProvider().trim().isNotEmpty()

    val isApiKeyConfigured: Boolean
        get() = apiKey.isNotEmpty()

    fun clearCaches() {
        channelMetaCache.clear()
        trendingPageCache.clear()
        searchBatchCache.clear()
        channelOutlierCache.clear()
        commentsCache.clear()
        brazilCompetitorsCache.clear()
        channelProfileCache.clear()
    }

    /**
     * Tests a candidate YouTube Data API v3 key using a minimal 1-quota-unit request.
     */
    suspend fun testApiKey(candidateKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleaned = candidateKey.trim()
        if (cleaned.length < 20) {
            return@withContext Result.failure(IllegalArgumentException("Chave inválida. Ela normalmente começa com AIza e tem cerca de 39 caracteres."))
        }
        try {
            val url = "https://www.googleapis.com/youtube/v3/videos"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("part", "id")
                .addQueryParameter("chart", "mostPopular")
                .addQueryParameter("regionCode", "BR")
                .addQueryParameter("maxResults", "1")
                .addQueryParameter("key", cleaned)
                .build()
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    return@withContext Result.success(Unit)
                }
                if (isQuotaOrRateLimit(resp.code, body)) {
                    return@withContext Result.failure(
                        IOException("Esta chave é válida, mas atingiu a cota diária do Google (HTTP ${resp.code}). Crie um projeto novo no Google Cloud ou aguarde a renovação.")
                    )
                }
                val msg = parseYouTubeErrorMessage(body)
                Result.failure(IOException("Chave recusada (HTTP ${resp.code}): $msg"))
            }
        } catch (e: IOException) {
            Result.failure(IOException("Erro de rede ao testar a chave: ${e.localizedMessage.orEmpty()}"))
        }
    }

    suspend fun fetchTrendingVideos(
        regionCode: String = ViralRegion.GLOBAL_CODE,
        categoryId: String = "0",
        maxResultsPerRegion: Int = 50,
    ): Result<List<ViralVideo>> = fetchViralFeedPage(
        regionCode = regionCode,
        categoryId = categoryId,
        durationFilter = DurationFilterMode.MID_3_20,
        cursor = ViralFeedCursor(),
        forceSearch = false,
    ).map { it.videos }

    /**
     * Fetches a fresh batch of viral videos using:
     * 1) `videos?chart=mostPopular` with `nextPageToken` (fast, 1 quota unit per 50 videos)
     * 2) `search?type=video&order=viewCount&videoDuration=...` across rolling time windows
     *    and localized category seed queries (virtually infinite supply for any country/category).
     */
    suspend fun fetchViralFeedPage(
        regionCode: String = ViralRegion.GLOBAL_CODE,
        categoryId: String = "0",
        durationFilter: DurationFilterMode = DurationFilterMode.MID_3_20,
        cursor: ViralFeedCursor = ViralFeedCursor(),
        forceSearch: Boolean = false,
    ): Result<ViralFeedPage> = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured) {
            return@withContext Result.failure(
                IllegalStateException("YOUTUBE_API_KEY não configurada.")
            )
        }
        try {
            val isGlobal = regionCode == ViralRegion.GLOBAL_CODE
            val isCustomNiche = NicheCategory.isCustomNiche(categoryId)
            val shouldUseTrending = !forceSearch && !isCustomNiche && !cursor.trendingExhausted

            if (shouldUseTrending) {
                if (isGlobal) {
                    val fetched = fetchGlobalTrendingPage(
                        categoryId = categoryId,
                        maxResultsPerRegion = 40,
                    )
                    val enriched = enrichVideosWithChannelMeta(fetched)
                    return@withContext Result.success(
                        ViralFeedPage(
                            videos = enriched,
                            nextCursor = cursor.copy(
                                trendingPageToken = null,
                                trendingExhausted = true,
                                hasMore = !cursor.searchQuotaHit,
                            ),
                        )
                    )
                } else {
                    val pageResult = fetchRegionTrendingPage(
                        regionCode = regionCode,
                        categoryId = categoryId,
                        maxResults = 50,
                        pageToken = cursor.trendingPageToken,
                    )
                    val (rawVideos, nextToken) = pageResult.getOrThrow()
                    val enriched = enrichVideosWithChannelMeta(rawVideos)
                    val exhausted = nextToken.isNullOrBlank() || rawVideos.isEmpty()
                    return@withContext Result.success(
                        ViralFeedPage(
                            videos = enriched,
                            nextCursor = cursor.copy(
                                trendingPageToken = nextToken,
                                trendingExhausted = exhausted,
                                hasMore = !exhausted || !cursor.searchQuotaHit,
                            ),
                        )
                    )
                }
            }

            // Phase 2: Infinite viral catalog search (respects country, category, duration & time windows)
            if (cursor.searchQuotaHit) {
                return@withContext Result.success(
                    ViralFeedPage(
                        videos = emptyList(),
                        nextCursor = cursor.copy(hasMore = false),
                        warningMessage = "Limite temporário de buscas da API do YouTube atingido hoje.",
                    )
                )
            }

            val searchOutcome = if (isGlobal) {
                fetchGlobalSearchViralBatch(
                    categoryId = categoryId,
                    durationFilter = durationFilter,
                    cursor = cursor,
                )
            } else {
                fetchRegionSearchViralBatch(
                    regionCode = regionCode,
                    categoryId = categoryId,
                    durationFilter = durationFilter,
                    cursor = cursor,
                )
            }

            val enriched = enrichVideosWithChannelMeta(searchOutcome.videos)
            Result.success(
                searchOutcome.copy(videos = enriched)
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch viral feed page", e)
            Result.failure(e)
        }
    }

    private suspend fun enrichVideosWithChannelMeta(videos: List<ViralVideo>): List<ViralVideo> {
        if (videos.isEmpty()) return emptyList()
        val channelMeta = fetchChannelMeta(videos.map { it.channelId })
        return videos.map { video ->
            val meta = channelMeta[video.channelId]
            if (meta != null) {
                video.copy(
                    subscriberCount = meta.first,
                    hasSubscriberCount = meta.first > 0L,
                    channelCountryCode = meta.second.ifBlank { video.channelCountryCode },
                )
            } else {
                video
            }
        }
    }

    private suspend fun fetchGlobalTrendingPage(
        categoryId: String,
        maxResultsPerRegion: Int,
    ): List<ViralVideo> = coroutineScope {
        val results = GLOBAL_FAST_CODES.map { code ->
            async(Dispatchers.IO) {
                fetchRegionTrendingPage(
                    regionCode = code,
                    categoryId = categoryId,
                    maxResults = maxResultsPerRegion,
                    pageToken = null,
                ).getOrElse { emptyList<ViralVideo>() to null }.first
            }
        }.awaitAll()

        val seenIds = HashSet<String>()
        val combined = mutableListOf<ViralVideo>()
        for (list in results) {
            for (video in list) {
                if (seenIds.add(video.videoId)) {
                    combined.add(video)
                }
            }
        }
        if (combined.isEmpty()) {
            return@coroutineScope fetchRegionTrendingPage("BR", categoryId, 50, null)
                .getOrThrow().first
        }
        combined
    }

    private fun fetchRegionTrendingPage(
        regionCode: String,
        categoryId: String,
        maxResults: Int,
        pageToken: String?,
    ): Result<Pair<List<ViralVideo>, String?>> {
        val cacheKey = "$regionCode::$categoryId::${pageToken.orEmpty()}::$maxResults"
        val now = System.currentTimeMillis()
        trendingPageCache[cacheKey]?.let { (cachedAt, payload) ->
            if (now - cachedAt < YOUTUBE_CACHE_TTL_MS && payload.first.isNotEmpty()) {
                return Result.success(payload)
            }
        }

        val urlBuilder = "https://www.googleapis.com/youtube/v3/videos"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("part", "snippet,statistics,contentDetails")
            .addQueryParameter("chart", "mostPopular")
            .addQueryParameter("regionCode", regionCode)
            .addQueryParameter("maxResults", maxResults.coerceIn(1, 50).toString())
            .addQueryParameter("key", apiKey)

        NicheCategory.apiCategoryIdOrNull(categoryId)?.let { apiCat ->
            urlBuilder.addQueryParameter("videoCategoryId", apiCat)
        }
        if (!pageToken.isNullOrBlank()) {
            urlBuilder.addQueryParameter("pageToken", pageToken)
        }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("Accept", "application/json")
            .build()

        return client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val apiMessage = if (isQuotaOrRateLimit(response.code, body)) {
                    "Cota temporária da YouTube API atingida. Aguarde a renovação ou troque a chave."
                } else {
                    parseYouTubeErrorMessage(body)
                }
                return@use Result.failure(
                    IOException("Erro YouTube API (${response.code}): $apiMessage")
                )
            }
            val json = JSONObject(body)
            val items = json.optJSONArray("items")
            val videos = mutableListOf<ViralVideo>()
            if (items != null) {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    parseVideoApiItem(item, regionCode)
                        ?.takeIf { it.categoryId != NicheCategory.MUSIC_CATEGORY_ID }
                        ?.let { videos.add(it) }
                }
            }
            val nextToken = json.optString("nextPageToken", "").takeIf(String::isNotBlank)
            val pair = videos to nextToken
            if (videos.isNotEmpty()) {
                trendingPageCache[cacheKey] = now to pair
            }
            Result.success(pair)
        }
    }

    private suspend fun fetchGlobalSearchViralBatch(
        categoryId: String,
        durationFilter: DurationFilterMode,
        cursor: ViralFeedCursor,
    ): ViralFeedPage = coroutineScope {
        val codes = ViralRegion.GLOBAL_SAMPLE_CODES
        val idx1 = cursor.globalCountryCursor % codes.size
        val idx2 = (cursor.globalCountryCursor + 1) % codes.size
        val pair = listOf(codes[idx1], codes[idx2]).distinct()

        val windowIdx = cursor.searchWindowIndex % ViralSearchSeeds.TIME_WINDOWS_DAYS.size
        val windowAdvanced = if (cursor.globalCountryCursor + 2 >= codes.size) {
            cursor.searchWindowIndex + 1
        } else {
            cursor.searchWindowIndex
        }
        val nextQueryIdx = if (windowAdvanced >= ViralSearchSeeds.TIME_WINDOWS_DAYS.size) {
            cursor.queryIndex + 1
        } else {
            cursor.queryIndex
        }

        var quotaHit = false
        var warning: String? = null
        val batchResults = pair.map { code ->
            async(Dispatchers.IO) {
                val seeds = ViralSearchSeeds.seedsFor(code, categoryId)
                val seed = seeds[cursor.queryIndex % seeds.size]
                executeSearchVideos(
                    regionCode = code,
                    categoryId = categoryId,
                    durationFilter = durationFilter,
                    query = seed,
                    windowIndex = windowIdx,
                    pageToken = null,
                    maxResults = 35,
                )
            }
        }.awaitAll()

        val seen = HashSet<String>()
        val combined = mutableListOf<ViralVideo>()
        for (res in batchResults) {
            when (res) {
                is SearchBatchResult.Success -> {
                    res.videos.forEach { v -> if (seen.add(v.videoId)) combined.add(v) }
                }
                is SearchBatchResult.QuotaExceeded -> {
                    quotaHit = true
                    warning = res.message
                }
                is SearchBatchResult.Error -> {
                    Log.w(TAG, "Global search chunk warning: ${res.message}")
                }
            }
        }

        val nextCursor = cursor.copy(
            trendingExhausted = true,
            searchPageToken = null,
            globalCountryCursor = (cursor.globalCountryCursor + 2) % codes.size,
            searchWindowIndex = windowAdvanced % ViralSearchSeeds.TIME_WINDOWS_DAYS.size,
            queryIndex = nextQueryIdx,
            searchQuotaHit = quotaHit,
            hasMore = !quotaHit,
        )
        ViralFeedPage(videos = combined, nextCursor = nextCursor, warningMessage = warning)
    }

    private fun fetchRegionSearchViralBatch(
        regionCode: String,
        categoryId: String,
        durationFilter: DurationFilterMode,
        cursor: ViralFeedCursor,
    ): ViralFeedPage {
        val seeds = ViralSearchSeeds.seedsFor(regionCode, categoryId)
        val totalWindows = ViralSearchSeeds.TIME_WINDOWS_DAYS.size
        val safeQueryIndex = cursor.queryIndex % seeds.size
        val safeWindowIndex = cursor.searchWindowIndex % totalWindows
        val seed = seeds[safeQueryIndex]

        return when (
            val res = executeSearchVideos(
                regionCode = regionCode,
                categoryId = categoryId,
                durationFilter = durationFilter,
                query = seed,
                windowIndex = safeWindowIndex,
                pageToken = cursor.searchPageToken,
                maxResults = 50,
            )
        ) {
            is SearchBatchResult.QuotaExceeded -> ViralFeedPage(
                videos = emptyList(),
                nextCursor = cursor.copy(searchQuotaHit = true, hasMore = false, trendingExhausted = true),
                warningMessage = res.message,
            )
            is SearchBatchResult.Error -> {
                // Advance to next window/seed so a single awkward combo never stalls the infinite feed
                val nextWin = (safeWindowIndex + 1) % totalWindows
                val nextQuery = if (nextWin == 0) cursor.queryIndex + 1 else cursor.queryIndex
                ViralFeedPage(
                    videos = emptyList(),
                    nextCursor = cursor.copy(
                        trendingExhausted = true,
                        searchPageToken = null,
                        searchWindowIndex = nextWin,
                        queryIndex = nextQuery,
                        hasMore = true,
                    ),
                    warningMessage = null,
                )
            }
            is SearchBatchResult.Success -> {
                val nextToken = res.nextPageToken
                val nextCursor = if (!nextToken.isNullOrBlank() && res.videos.isNotEmpty()) {
                    cursor.copy(
                        trendingExhausted = true,
                        searchPageToken = nextToken,
                        hasMore = true,
                    )
                } else {
                    val nextWin = (safeWindowIndex + 1) % totalWindows
                    val nextQuery = if (nextWin == 0) cursor.queryIndex + 1 else cursor.queryIndex
                    cursor.copy(
                        trendingExhausted = true,
                        searchPageToken = null,
                        searchWindowIndex = nextWin,
                        queryIndex = nextQuery,
                        hasMore = nextQuery < seeds.size * 2,
                    )
                }
                ViralFeedPage(videos = res.videos, nextCursor = nextCursor)
            }
        }
    }

    private sealed interface SearchBatchResult {
        data class Success(val videos: List<ViralVideo>, val nextPageToken: String?) : SearchBatchResult
        data class QuotaExceeded(val message: String) : SearchBatchResult
        data class Error(val message: String) : SearchBatchResult
    }

    private fun executeSearchVideos(
        regionCode: String,
        categoryId: String,
        durationFilter: DurationFilterMode,
        query: String,
        windowIndex: Int,
        pageToken: String?,
        maxResults: Int,
    ): SearchBatchResult {
        val searchCacheKey = "$regionCode::$categoryId::${durationFilter.name}::$query::$windowIndex::${pageToken.orEmpty()}::$maxResults"
        val now = System.currentTimeMillis()
        searchBatchCache[searchCacheKey]?.let { (cachedAt, payload) ->
            if (now - cachedAt < YOUTUBE_CACHE_TTL_MS && payload.videos.isNotEmpty()) {
                return payload
            }
        }
        val urlBuilder = "https://www.googleapis.com/youtube/v3/search"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("part", "id")
            .addQueryParameter("type", "video")
            .addQueryParameter("order", "viewCount")
            .addQueryParameter("regionCode", regionCode)
            .addQueryParameter("maxResults", maxResults.coerceIn(1, 50).toString())
            .addQueryParameter("key", apiKey)

        if (query.isNotBlank()) {
            urlBuilder.addQueryParameter("q", query)
        }
        ViralSearchSeeds.relevanceLanguageFor(regionCode)?.let { lang ->
            urlBuilder.addQueryParameter("relevanceLanguage", lang)
        }
        NicheCategory.apiCategoryIdOrNull(categoryId)?.let { apiCat ->
            urlBuilder.addQueryParameter("videoCategoryId", apiCat)
        }
        when (durationFilter) {
            DurationFilterMode.MID_3_20 -> urlBuilder.addQueryParameter("videoDuration", "medium")
            DurationFilterMode.SHORT_UNDER_3 -> urlBuilder.addQueryParameter("videoDuration", "short")
            DurationFilterMode.LONG_OVER_20 -> urlBuilder.addQueryParameter("videoDuration", "long")
            DurationFilterMode.ALL -> Unit
        }
        ViralSearchSeeds.publishedAfterIso(windowIndex)?.let { iso ->
            urlBuilder.addQueryParameter("publishedAfter", iso)
        }
        if (!pageToken.isNullOrBlank()) {
            urlBuilder.addQueryParameter("pageToken", pageToken)
        }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("Accept", "application/json")
            .build()

        val (ids, nextToken) = client.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = parseYouTubeErrorMessage(body)
                if (isQuotaOrRateLimit(resp.code, body)) {
                    return SearchBatchResult.QuotaExceeded(
                        "Limite temporário ou cota diária da YouTube API atingida. Mostrando os vídeos já carregados (a cota renova à meia-noite do Pacífico)."
                    )
                }
                return SearchBatchResult.Error("HTTP ${resp.code}: $msg")
            }
            val json = JSONObject(body)
            val items = json.optJSONArray("items")
            val foundIds = mutableListOf<String>()
            if (items != null) {
                for (i in 0 until items.length()) {
                    val id = items.optJSONObject(i)
                        ?.optJSONObject("id")
                        ?.optString("videoId", "")
                        .orEmpty()
                    if (id.isNotBlank()) foundIds.add(id)
                }
            }
            val next = json.optString("nextPageToken", "").takeIf(String::isNotBlank)
            foundIds.distinct() to next
        }

        if (ids.isEmpty()) {
            return SearchBatchResult.Success(emptyList(), nextToken)
        }

        // Batch hydrate full snippet + statistics + contentDetails (only 1 quota unit per 50 videos!)
        val videos = fetchVideosByIds(ids, fallbackRegionCode = regionCode)
            .filter { it.categoryId != NicheCategory.MUSIC_CATEGORY_ID }
        val success = SearchBatchResult.Success(videos, nextToken)
        if (videos.isNotEmpty()) {
            searchBatchCache[searchCacheKey] = now to success
        }
        return success
    }

    /**
     * Targeted, 6-hour-cached search using high-yield outlier keywords so tight filters
     * like Small Channel (<100K subs) + 1M+ views return real breakout videos instead of 0.
     */
    suspend fun fetchOutlierSearchBatch(
        regionCode: String,
        categoryId: String,
        durationFilter: DurationFilterMode,
        querySlot: Int,
        windowIndex: Int = 1, // 90-day rolling window catches real small-channel 1M+ breakouts
    ): Result<ViralFeedPage> = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured) {
            return@withContext Result.failure(IllegalStateException("YOUTUBE_API_KEY não configurada."))
        }
        val targetRegion = if (regionCode == ViralRegion.GLOBAL_CODE) {
            if (querySlot % 2 == 0) "US" else "BR"
        } else {
            regionCode
        }
        val seeds = ViralSearchSeeds.outlierSeedsFor(targetRegion, categoryId)
        val seed = seeds[querySlot.coerceAtLeast(0) % seeds.size]
        val safeWindow = windowIndex % ViralSearchSeeds.TIME_WINDOWS_DAYS.size

        when (
            val sr = executeSearchVideos(
                regionCode = targetRegion,
                categoryId = categoryId,
                durationFilter = durationFilter,
                query = seed,
                windowIndex = safeWindow,
                pageToken = null,
                maxResults = 50,
            )
        ) {
            is SearchBatchResult.Success -> {
                val enriched = enrichVideosWithChannelMeta(sr.videos)
                Result.success(
                    ViralFeedPage(
                        videos = enriched,
                        nextCursor = ViralFeedCursor(
                            trendingExhausted = true,
                            searchWindowIndex = safeWindow,
                            queryIndex = querySlot + 1,
                            hasMore = true,
                        ),
                    )
                )
            }
            is SearchBatchResult.QuotaExceeded -> {
                Result.success(
                    ViralFeedPage(
                        videos = emptyList(),
                        nextCursor = ViralFeedCursor(
                            trendingExhausted = true,
                            searchQuotaHit = true,
                            hasMore = false,
                        ),
                        warningMessage = sr.message,
                    )
                )
            }
            is SearchBatchResult.Error -> {
                Result.failure(IOException(sr.message))
            }
        }
    }

    private fun fetchVideosByIds(ids: List<String>, fallbackRegionCode: String): List<ViralVideo> {
        val result = mutableListOf<ViralVideo>()
        for (chunk in ids.distinct().chunked(50)) {
            try {
                val url = "https://www.googleapis.com/youtube/v3/videos"
                    .toHttpUrl()
                    .newBuilder()
                    .addQueryParameter("part", "snippet,statistics,contentDetails")
                    .addQueryParameter("id", chunk.joinToString(","))
                    .addQueryParameter("key", apiKey)
                    .build()
                val req = Request.Builder().url(url).header("Accept", "application/json").build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use
                    for (i in 0 until items.length()) {
                        val item = items.optJSONObject(i) ?: continue
                        parseVideoApiItem(item, fallbackRegionCode)?.let { result.add(it) }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Batch video hydration failed", e)
            }
        }
        return result
    }

    private suspend fun fetchChannelMeta(channelIds: List<String>): Map<String, Pair<Long, String>> =
        coroutineScope {
            val unique = channelIds.filter { it.isNotBlank() }.distinct()
            if (unique.isEmpty() || !isApiKeyConfigured) return@coroutineScope emptyMap()

            val uncached = unique.filter { !channelMetaCache.containsKey(it) }
            if (uncached.isNotEmpty()) {
                val chunks = uncached.chunked(50)
                chunks.map { batch ->
                    async(Dispatchers.IO) {
                        try {
                            val url = "https://www.googleapis.com/youtube/v3/channels"
                                .toHttpUrl()
                                .newBuilder()
                                .addQueryParameter("part", "statistics,snippet")
                                .addQueryParameter("id", batch.joinToString(","))
                                .addQueryParameter("key", apiKey)
                                .build()
                            val request = Request.Builder().url(url).build()
                            client.newCall(request).execute().use { response ->
                                if (!response.isSuccessful) {
                                    Log.w(TAG, "channels HTTP ${response.code} (quota/rate limit possible)")
                                    return@use
                                }
                                val body = response.body?.string().orEmpty()
                                val items = JSONObject(body).optJSONArray("items") ?: return@use
                                for (i in 0 until items.length()) {
                                    val item = items.optJSONObject(i) ?: continue
                                    val cid = item.optString("id", "").ifBlank { continue }
                                    val stats = item.optJSONObject("statistics") ?: JSONObject()
                                    val snippet = item.optJSONObject("snippet") ?: JSONObject()
                                    val hidden = stats.optBoolean("hiddenSubscriberCount", false)
                                    val subs = if (!hidden) {
                                        stats.optString("subscriberCount", "0").toLongOrNull() ?: 0L
                                    } else {
                                        0L
                                    }
                                    val country = snippet.optString("country", "").trim().uppercase()
                                    if (subs > 0L || country.isNotBlank()) {
                                        channelMetaCache[cid] = subs to country
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to batch fetch channel stats/country", e)
                        }
                    }
                }.awaitAll()
            }

            buildMap {
                unique.forEach { cid ->
                    channelMetaCache[cid]?.let { put(cid, it) }
                }
            }
        }

    suspend fun fetchVideoByUrlOrId(input: String): Result<ViralVideo> = withContext(Dispatchers.IO) {
        val videoId = YouTubeUrlParser.extractVideoId(input)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Link do YouTube inválido. Use watch, youtu.be ou shorts.")
            )

        // 1. Try YouTube Data API v3 for complete live stats + subscriber count if key is configured
        if (isApiKeyConfigured) {
            val apiResult = fetchVideoFromDataApi(videoId)
            if (apiResult != null) {
                val metaMap = fetchChannelMeta(listOf(apiResult.channelId))
                val meta = metaMap[apiResult.channelId]
                val enriched = if (meta != null) {
                    apiResult.copy(
                        subscriberCount = meta.first,
                        hasSubscriberCount = meta.first > 0L,
                        channelCountryCode = meta.second.ifBlank { apiResult.channelCountryCode },
                    )
                } else {
                    apiResult
                }
                return@withContext Result.success(enriched)
            }
        }

        // 2. Fallback to YouTube's official keyless oEmbed + public meta enrichment
        try {
            val watchUrl = "https://www.youtube.com/watch?v=$videoId"
            val oembedUrl = "https://www.youtube.com/oembed"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("url", watchUrl)
                .addQueryParameter("format", "json")
                .build()

            val request = Request.Builder()
                .url(oembedUrl)
                .header("Accept", "application/json")
                .build()

            val baseVideo = client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("Não foi possível acessar esse vídeo (HTTP ${response.code}). Verifique se ele é público.")
                    )
                }
                val json = JSONObject(body)
                val title = json.optString("title", "").ifBlank { "Vídeo $videoId" }
                val author = json.optString("author_name", "Canal do YouTube")
                val thumb = json.optString(
                    "thumbnail_url",
                    "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                )
                ViralVideo(
                    videoId = videoId,
                    title = title,
                    channelTitle = author,
                    thumbnailUrl = thumb,
                    highResThumbnailUrl = "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg",
                    hasFullStats = false,
                    sourceType = "oembed",
                )
            }

            val enriched = enrichFromWatchPageHtml(baseVideo)
            Result.success(enriched)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch video metadata for $videoId", e)
            Result.failure(e)
        }
    }

    private fun fetchVideoFromDataApi(videoId: String): ViralVideo? {
        return try {
            val url = "https://www.googleapis.com/youtube/v3/videos"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("part", "snippet,statistics,contentDetails")
                .addQueryParameter("id", videoId)
                .addQueryParameter("key", apiKey)
                .build()
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                val items = JSONObject(body).optJSONArray("items") ?: return null
                val item = items.optJSONObject(0) ?: return null
                parseVideoApiItem(item, "BR")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Data API single-video lookup failed, falling back to oEmbed", e)
            null
        }
    }

    private fun enrichFromWatchPageHtml(video: ViralVideo): ViralVideo {
        return try {
            val request = Request.Builder()
                .url(video.youtubeUrl)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
                )
                .header("Accept-Language", "pt-BR,pt;q=0.9,en-US;q=0.8")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return video
                val html = response.body?.string().orEmpty()
                if (html.isBlank()) return video

                val viewMatch = Regex(""""viewCount"\s*:\s*"(\d+)"""").find(html)
                    ?: Regex("""interactionCount"\s+content="(\d+)"""").find(html)
                val views = viewMatch?.groupValues?.get(1)?.toLongOrNull() ?: 0L

                val dateMatch = Regex("""itemprop="datePublished"\s+content="([^"]+)"""").find(html)
                    ?: Regex(""""publishDate"\s*:\s*"([^"]+)"""").find(html)
                val published = dateMatch?.groupValues?.get(1).orEmpty()

                val descMatch = Regex("""<meta\s+name="description"\s+content="([^"]*)"""").find(html)
                val desc = descMatch?.groupValues?.get(1)?.let(::unescapeHtml).orEmpty()

                val keywordsMatch = Regex("""<meta\s+name="keywords"\s+content="([^"]*)"""").find(html)
                val tags = keywordsMatch?.groupValues?.get(1)
                    ?.split(",")
                    ?.map { unescapeHtml(it.trim()) }
                    ?.filter { it.isNotBlank() }
                    ?.take(12)
                    .orEmpty()

                val categoryMatch = Regex(""""category"\s*:\s*"([^"]+)"""").find(html)
                val niche = categoryMatch?.groupValues?.get(1)?.let(::unescapeHtml).orEmpty()
                    .ifBlank { video.nicheLabel }

                val lengthMatch = Regex(""""lengthSeconds"\s*:\s*"(\d+)"""").find(html)
                val secs = lengthMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
                val durationIso = if (secs > 0) "PT${secs}S" else video.durationIso

                val channelIdMatch = Regex(""""channelId"\s*:\s*"(UC[\w-]+)"""").find(html)
                val channelId = channelIdMatch?.groupValues?.get(1).orEmpty()

                video.copy(
                    channelId = channelId.ifBlank { video.channelId },
                    viewCount = if (views > 0L) views else video.viewCount,
                    publishedAtIso = published.ifBlank { video.publishedAtIso },
                    description = desc.ifBlank { video.description },
                    tags = if (tags.isNotEmpty()) tags else video.tags,
                    nicheLabel = niche,
                    durationIso = durationIso,
                    hasFullStats = views > 0L,
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Best-effort HTML enrichment skipped", e)
            video
        }
    }

    suspend fun downloadThumbnailBitmap(video: ViralVideo): Bitmap? = withContext(Dispatchers.IO) {
        val candidates = listOf(
            video.highResThumbnailUrl,
            "https://i.ytimg.com/vi/${video.videoId}/sddefault.jpg",
            video.thumbnailUrl,
            "https://i.ytimg.com/vi/${video.videoId}/hqdefault.jpg",
        ).distinct().filter { it.isNotBlank() }

        for (url in candidates) {
            try {
                val request = Request.Builder().url(url).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val bytes = response.body?.bytes() ?: return@use
                    if (bytes.size < 2048) return@use
                    val decodeOpts = BitmapFactory.Options().apply {
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return@use
                    return@withContext downscaleBitmap(raw, maxSide = 640)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Thumbnail download failed for $url", e)
            }
        }
        null
    }

    private fun downscaleBitmap(src: Bitmap, maxSide: Int): Bitmap {
        val longest = max(src.width, src.height)
        val scaled = if (longest <= maxSide) {
            src
        } else {
            val scale = maxSide.toFloat() / longest.toFloat()
            val w = (src.width * scale).toInt().coerceAtLeast(1)
            val h = (src.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(src, w, h, true)
        }
        return if (scaled.config == Bitmap.Config.ARGB_8888) {
            scaled
        } else {
            scaled.copy(Bitmap.Config.ARGB_8888, false)
        }
    }

    private fun parseVideoApiItem(item: JSONObject, regionCode: String): ViralVideo? {
        val id = item.optString("id", "").ifBlank { return null }
        val snippet = item.optJSONObject("snippet") ?: return null
        val stats = item.optJSONObject("statistics") ?: JSONObject()
        val details = item.optJSONObject("contentDetails") ?: JSONObject()
        val thumbs = snippet.optJSONObject("thumbnails") ?: JSONObject()

        val standardThumb = thumbs.optJSONObject("high")?.optString("url")
            ?: thumbs.optJSONObject("medium")?.optString("url")
            ?: thumbs.optJSONObject("default")?.optString("url")
            ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
        val maxThumb = thumbs.optJSONObject("maxres")?.optString("url")
            ?: thumbs.optJSONObject("standard")?.optString("url")
            ?: standardThumb

        val categoryId = snippet.optString("categoryId", "0")
        val tagsArr = snippet.optJSONArray("tags")
        val tags = if (tagsArr != null) {
            (0 until tagsArr.length()).mapNotNull { tagsArr.optString(it).takeIf(String::isNotBlank) }.take(12)
        } else {
            emptyList()
        }

        return ViralVideo(
            videoId = id,
            title = snippet.optString("title", ""),
            channelId = snippet.optString("channelId", ""),
            channelTitle = snippet.optString("channelTitle", ""),
            description = snippet.optString("description", "").take(900),
            thumbnailUrl = standardThumb,
            highResThumbnailUrl = maxThumb,
            publishedAtIso = snippet.optString("publishedAt", ""),
            durationIso = details.optString("duration", ""),
            categoryId = categoryId,
            nicheLabel = NicheCategory.labelForId(categoryId),
            viewCount = stats.optLong("viewCount", 0L),
            likeCount = stats.optLong("likeCount", 0L),
            commentCount = stats.optLong("commentCount", 0L),
            tags = tags,
            regionCode = regionCode,
            hasFullStats = true,
            sourceType = "youtube_api",
        )
    }

    suspend fun fetchChannelOutlierReport(
        channelId: String,
        currentVideoId: String,
        currentViewCount: Long,
    ): ChannelOutlierReport = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured || channelId.isBlank()) return@withContext ChannelOutlierReport()
        val cacheKey = "$channelId::$currentVideoId"
        val now = System.currentTimeMillis()
        channelOutlierCache[cacheKey]?.let { (cachedAt, report) ->
            if (now - cachedAt < YOUTUBE_CACHE_TTL_MS && report.sampleSize > 0) {
                return@withContext report
            }
        }
        try {
            // 1. Resolve uploads playlist ID (1 quota unit)
            val channelUrl = "https://www.googleapis.com/youtube/v3/channels"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("part", "contentDetails")
                .addQueryParameter("id", channelId)
                .addQueryParameter("key", apiKey)
                .build()
            val uploadsPlaylistId = client.newCall(Request.Builder().url(channelUrl).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use ""
                val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use ""
                items.optJSONObject(0)
                    ?.optJSONObject("contentDetails")
                    ?.optJSONObject("relatedPlaylists")
                    ?.optString("uploads", "")
                    .orEmpty()
            }
            if (uploadsPlaylistId.isBlank()) return@withContext ChannelOutlierReport()

            // 2. Fetch last 20 video IDs from uploads playlist (1 quota unit)
            val playlistUrl = "https://www.googleapis.com/youtube/v3/playlistItems"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("part", "contentDetails")
                .addQueryParameter("playlistId", uploadsPlaylistId)
                .addQueryParameter("maxResults", "20")
                .addQueryParameter("key", apiKey)
                .build()
            val videoIds = client.newCall(Request.Builder().url(playlistUrl).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use emptyList()
                (0 until items.length()).mapNotNull { i ->
                    items.optJSONObject(i)
                        ?.optJSONObject("contentDetails")
                        ?.optString("videoId", "")
                        ?.takeIf(String::isNotBlank)
                }.distinct()
            }
            if (videoIds.isEmpty()) return@withContext ChannelOutlierReport()

            // 3. Batch fetch stats & durations (1 quota unit)
            val videosUrl = "https://www.googleapis.com/youtube/v3/videos"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("part", "snippet,statistics,contentDetails")
                .addQueryParameter("id", videoIds.joinToString(","))
                .addQueryParameter("key", apiKey)
                .build()
            val rawVideos = client.newCall(Request.Builder().url(videosUrl).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use emptyList()
                (0 until items.length()).mapNotNull { i ->
                    val item = items.optJSONObject(i) ?: return@mapNotNull null
                    val id = item.optString("id", "").ifBlank { return@mapNotNull null }
                    val snippet = item.optJSONObject("snippet") ?: return@mapNotNull null
                    val stats = item.optJSONObject("statistics") ?: JSONObject()
                    val details = item.optJSONObject("contentDetails") ?: JSONObject()
                    val thumbs = snippet.optJSONObject("thumbnails") ?: JSONObject()
                    val thumb = thumbs.optJSONObject("medium")?.optString("url")
                        ?: thumbs.optJSONObject("high")?.optString("url")
                        ?: thumbs.optJSONObject("default")?.optString("url")
                        ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
                    ChannelMiniVideo(
                        videoId = id,
                        title = snippet.optString("title", ""),
                        viewCount = stats.optLong("viewCount", 0L),
                        durationIso = details.optString("duration", ""),
                        thumbnailUrl = thumb,
                    )
                }
            }
            if (rawVideos.isEmpty()) return@withContext ChannelOutlierReport()

            // Exclude current video when computing baseline median so a single viral doesn't distort itself
            val baselineViews = rawVideos
                .filter { it.videoId != currentVideoId && it.viewCount > 0L }
                .map { it.viewCount }
                .ifEmpty { rawVideos.filter { it.viewCount > 0L }.map { it.viewCount } }
                .sorted()
            if (baselineViews.isEmpty()) return@withContext ChannelOutlierReport()

            val mid = baselineViews.size / 2
            val median = if (baselineViews.size % 2 == 0) {
                (baselineViews[mid - 1] + baselineViews[mid]) / 2L
            } else {
                baselineViews[mid]
            }.coerceAtLeast(1L)
            val avg = baselineViews.average().toLong()
            val trueOutlier = if (currentViewCount > 0L) {
                currentViewCount.toDouble() / median.toDouble()
            } else {
                0.0
            }
            val viralCount = rawVideos.count { it.viewCount >= median * 2L }
            val topWithOutlier = rawVideos
                .sortedByDescending { it.viewCount }
                .take(4)
                .map { it.copy(outlierVsMedian = it.viewCount.toDouble() / median.toDouble()) }

            val report = ChannelOutlierReport(
                channelMedianViews = median,
                channelAvgViews = avg,
                sampleSize = rawVideos.size,
                trueOutlierMultiplier = trueOutlier,
                recentViralCount = viralCount,
                topRecentVideos = topWithOutlier,
            )
            channelOutlierCache[cacheKey] = now to report
            report
        } catch (e: Exception) {
            Log.w(TAG, "Channel outlier report failed for $channelId", e)
            ChannelOutlierReport()
        }
    }

    suspend fun fetchTopComments(
        videoId: String,
        maxResults: Int = 35,
    ): List<VideoComment> = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured || videoId.isBlank()) return@withContext emptyList()
        val cacheKey = "$videoId::$maxResults"
        val now = System.currentTimeMillis()
        commentsCache[cacheKey]?.let { (cachedAt, list) ->
            if (now - cachedAt < YOUTUBE_CACHE_TTL_MS && list.isNotEmpty()) {
                return@withContext list
            }
        }
        try {
            val url = "https://www.googleapis.com/youtube/v3/commentThreads"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("part", "snippet")
                .addQueryParameter("videoId", videoId)
                .addQueryParameter("order", "relevance")
                .addQueryParameter("textFormat", "plainText")
                .addQueryParameter("maxResults", maxResults.coerceIn(1, 50).toString())
                .addQueryParameter("key", apiKey)
                .build()
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "commentThreads HTTP ${resp.code} for $videoId (comments may be disabled)")
                    return@use emptyList()
                }
                val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use emptyList()
                val list = (0 until items.length()).mapNotNull { i ->
                    val top = items.optJSONObject(i)
                        ?.optJSONObject("snippet")
                        ?.optJSONObject("topLevelComment")
                        ?.optJSONObject("snippet")
                        ?: return@mapNotNull null
                    val text = top.optString("textDisplay", "").trim()
                    if (text.isBlank()) null else VideoComment(
                        author = top.optString("authorDisplayName", "Espectador"),
                        text = text.take(280),
                        likeCount = top.optLong("likeCount", 0L),
                    )
                }
                if (list.isNotEmpty()) {
                    commentsCache[cacheKey] = now to list
                }
                list
            }
        } catch (e: Exception) {
            Log.w(TAG, "Top comments fetch failed for $videoId", e)
            emptyList()
        }
    }

    suspend fun searchBrazilCompetitors(
        queryPt: String,
        maxResults: Int = 8,
    ): List<BrCompetitorVideo> = searchCountryCompetitors(
        regionCode = "BR",
        languageCode = "pt",
        query = queryPt,
        maxResults = maxResults,
    )

    suspend fun searchCountryCompetitors(
        regionCode: String,
        languageCode: String,
        query: String,
        excludeVideoId: String = "",
        maxResults: Int = 8,
    ): List<BrCompetitorVideo> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (!isApiKeyConfigured || cleanQuery.isBlank()) return@withContext emptyList()
        val cacheKey = "${regionCode.uppercase()}::${languageCode.lowercase()}::${cleanQuery.lowercase()}::$maxResults"
        val now = System.currentTimeMillis()
        brazilCompetitorsCache[cacheKey]?.let { (cachedAt, list) ->
            if (now - cachedAt < YOUTUBE_CACHE_TTL_MS && list.isNotEmpty()) {
                return@withContext list.filter { it.videoId != excludeVideoId }
            }
        }
        try {
            val searchUrl = "https://www.googleapis.com/youtube/v3/search"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("part", "snippet")
                .addQueryParameter("type", "video")
                .addQueryParameter("q", cleanQuery)
                .addQueryParameter("regionCode", regionCode.uppercase())
                .addQueryParameter("relevanceLanguage", languageCode.lowercase())
                .addQueryParameter("order", "viewCount")
                .addQueryParameter("maxResults", maxResults.coerceIn(1, 15).toString())
                .addQueryParameter("key", apiKey)
                .build()

            val partials = client.newCall(Request.Builder().url(searchUrl).build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "$regionCode search HTTP ${resp.code} for '$cleanQuery'")
                    return@use emptyList()
                }
                val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use emptyList()
                (0 until items.length()).mapNotNull { i ->
                    val item = items.optJSONObject(i) ?: return@mapNotNull null
                    val id = item.optJSONObject("id")?.optString("videoId", "").orEmpty()
                    val snippet = item.optJSONObject("snippet") ?: return@mapNotNull null
                    if (id.isBlank()) return@mapNotNull null
                    val thumbs = snippet.optJSONObject("thumbnails") ?: JSONObject()
                    val thumb = thumbs.optJSONObject("medium")?.optString("url")
                        ?: thumbs.optJSONObject("high")?.optString("url")
                        ?: thumbs.optJSONObject("default")?.optString("url")
                        ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
                    BrCompetitorVideo(
                        videoId = id,
                        title = unescapeHtml(snippet.optString("title", "")),
                        channelTitle = unescapeHtml(snippet.optString("channelTitle", "")),
                        viewCount = 0L,
                        thumbnailUrl = thumb,
                    )
                }
            }
            if (partials.isEmpty()) return@withContext emptyList()

            // Enrich exact view counts (1 quota unit)
            val statsUrl = "https://www.googleapis.com/youtube/v3/videos"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("part", "statistics")
                .addQueryParameter("id", partials.joinToString(",") { it.videoId })
                .addQueryParameter("key", apiKey)
                .build()
            val viewsById = client.newCall(Request.Builder().url(statsUrl).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyMap()
                val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use emptyMap()
                buildMap {
                    for (i in 0 until items.length()) {
                        val it = items.optJSONObject(i) ?: continue
                        val id = it.optString("id", "").ifBlank { continue }
                        val views = it.optJSONObject("statistics")?.optLong("viewCount", 0L) ?: 0L
                        put(id, views)
                    }
                }
            }
            val sorted = partials
                .map { it.copy(viewCount = viewsById[it.videoId] ?: 0L) }
                .sortedByDescending { it.viewCount }
            if (sorted.isNotEmpty()) {
                brazilCompetitorsCache[cacheKey] = now to sorted
            }
            sorted.filter { it.videoId != excludeVideoId }
        } catch (e: Exception) {
            Log.w(TAG, "$regionCode competitor search failed for '$cleanQuery'", e)
            emptyList()
        }
    }

    /**
     * Resolves a YouTube channel from URL, @handle, channel ID, or plain name using the
     * YouTube Data API v3, fetching metadata + last 12 video titles (typically 2 quota units).
     */
    suspend fun resolveChannelInfo(rawInput: String): Result<ChannelRawInfo> = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured) {
            return@withContext Result.failure(IllegalStateException("Chave da YouTube API não configurada."))
        }
        val identifier = YouTubeChannelParser.parse(rawInput)
            ?: return@withContext Result.failure(IllegalArgumentException("Cole o @handle, nome ou link do seu canal do YouTube."))

        val cacheKey = rawInput.trim().lowercase()
        val now = System.currentTimeMillis()
        channelProfileCache[cacheKey]?.let { (cachedAt, cached) ->
            if (now - cachedAt < YOUTUBE_CACHE_TTL_MS) {
                return@withContext Result.success(cached)
            }
        }

        try {
            // Step 1: Lookup channel snippet, statistics & uploads playlist ID
            val channelJson = when (identifier) {
                is ChannelIdentifier.ChannelId -> queryChannelItem("id", identifier.id)
                is ChannelIdentifier.Handle -> queryChannelItem("forHandle", identifier.handle)
                is ChannelIdentifier.LegacyUsername -> queryChannelItem("forUsername", identifier.username)
                is ChannelIdentifier.SearchQuery -> {
                    // Try handle lookup first (1 quota unit) before falling back to search (100 units)
                    val compactHandle = identifier.query.replace(" ", "")
                    val byHandle = if (compactHandle.length in 3..30) queryChannelItem("forHandle", compactHandle) else null
                    byHandle ?: searchChannelByName(identifier.query)
                }
            } ?: return@withContext Result.failure(
                IllegalArgumentException("Canal não encontrado. Tente colar o link completo ou @handle do YouTube.")
            )

            val channelId = channelJson.optString("id", "").ifBlank {
                return@withContext Result.failure(IllegalStateException("Resposta inválida da API para este canal."))
            }
            val snippet = channelJson.optJSONObject("snippet") ?: JSONObject()
            val stats = channelJson.optJSONObject("statistics") ?: JSONObject()
            val thumbs = snippet.optJSONObject("thumbnails") ?: JSONObject()
            val thumb = thumbs.optJSONObject("medium")?.optString("url")
                ?: thumbs.optJSONObject("high")?.optString("url")
                ?: thumbs.optJSONObject("default")?.optString("url")
                .orEmpty()
            val uploadsPlaylist = channelJson.optJSONObject("contentDetails")
                ?.optJSONObject("relatedPlaylists")
                ?.optString("uploads", "")
                .orEmpty()

            // Step 2: Fetch up to 12 recent video titles (1 quota unit)
            val recentTitles = if (uploadsPlaylist.isNotBlank()) {
                val plUrl = "https://www.googleapis.com/youtube/v3/playlistItems"
                    .toHttpUrl()
                    .newBuilder()
                    .addQueryParameter("part", "snippet")
                    .addQueryParameter("playlistId", uploadsPlaylist)
                    .addQueryParameter("maxResults", "12")
                    .addQueryParameter("key", apiKey)
                    .build()
                client.newCall(Request.Builder().url(plUrl).build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use emptyList()
                    (0 until items.length()).mapNotNull { i ->
                        items.optJSONObject(i)
                            ?.optJSONObject("snippet")
                            ?.optString("title", "")
                            ?.trim()
                            ?.takeIf { it.isNotBlank() && !it.equals("Private video", ignoreCase = true) }
                    }
                }
            } else emptyList()

            val info = ChannelRawInfo(
                channelId = channelId,
                title = unescapeHtml(snippet.optString("title", "").ifBlank { rawInput.trim() }),
                handle = snippet.optString("customUrl", "").removePrefix("@"),
                description = snippet.optString("description", ""),
                countryCode = snippet.optString("country", "").uppercase(),
                subscriberCount = stats.optLong("subscriberCount", 0L),
                thumbnailUrl = thumb,
                recentVideoTitles = recentTitles,
            )
            channelProfileCache[cacheKey] = now to info
            Result.success(info)
        } catch (e: IOException) {
            Log.e(TAG, "Network error resolving channel", e)
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Failed resolving channel", e)
            Result.failure(e)
        }
    }

    private fun queryChannelItem(paramName: String, value: String): JSONObject? {
        val url = "https://www.googleapis.com/youtube/v3/channels"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("part", "snippet,statistics,contentDetails")
            .addQueryParameter(paramName, value)
            .addQueryParameter("key", apiKey)
            .build()
        return client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                if (isQuotaOrRateLimit(resp.code, body)) {
                    throw IOException("Cota diária da YouTube API atingida. Tente novamente mais tarde (renova à meia-noite do Pacífico).")
                }
                return@use null
            }
            JSONObject(body).optJSONArray("items")?.optJSONObject(0)
        }
    }

    private fun searchChannelByName(query: String): JSONObject? {
        val searchUrl = "https://www.googleapis.com/youtube/v3/search"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("part", "id")
            .addQueryParameter("type", "channel")
            .addQueryParameter("q", query)
            .addQueryParameter("maxResults", "1")
            .addQueryParameter("key", apiKey)
            .build()
        val foundId = client.newCall(Request.Builder().url(searchUrl).build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                if (isQuotaOrRateLimit(resp.code, body)) {
                    throw IOException("Cota diária da YouTube API atingida. Tente colar o @handle do canal para economizar cota.")
                }
                return@use ""
            }
            JSONObject(body).optJSONArray("items")
                ?.optJSONObject(0)
                ?.optJSONObject("id")
                ?.optString("channelId", "")
                .orEmpty()
        }
        if (foundId.isBlank()) return null
        return queryChannelItem("id", foundId)
    }

    /**
     * Fetches viral videos tailored specifically to a user's channel niche profile:
     * 1) Cheap `chart=mostPopular` across the channel's matched YouTube categories (1 unit/call)
     * 2) At most 1 targeted 6-hour-cached `search.list` using the AI-picked niche keywords
     */
    suspend fun fetchChannelMatchedVirals(
        profile: ChannelMatchProfile,
        regionCode: String,
        durationFilter: DurationFilterMode,
    ): Result<ViralFeedPage> = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured) {
            return@withContext Result.failure(IllegalStateException("Chave da YouTube API não configurada."))
        }
        val categories = profile.allCategoryIds.ifEmpty { listOf("24") }.take(2)
        val regions = if (regionCode == ViralRegion.GLOBAL_CODE) listOf("BR", "US", "ES") else listOf(regionCode)
        val combined = mutableListOf<ViralVideo>()
        val seenIds = mutableSetOf<String>()
        var warning: String? = null
        var quotaHit = false

        // 1. Cheap category trending (cached 6h)
        coroutineScope {
            val jobs = categories.flatMap { cat ->
                regions.map { reg ->
                    async { fetchRegionTrendingPage(reg, cat, 25, null) }
                }
            }
            jobs.awaitAll().forEach { res ->
                res.onSuccess { (list, _) ->
                    list.filter { it.channelId != profile.channelId }.forEach { v ->
                        if (seenIds.add(v.videoId)) combined.add(v)
                    }
                }.onFailure { err ->
                    val msg = err.message.orEmpty()
                    if (msg.contains("cota", ignoreCase = true) || msg.contains("limite", ignoreCase = true)) {
                        quotaHit = true
                    }
                    if (warning == null) warning = msg
                }
            }
        }

        // 2. One targeted sub-niche search (cached 6h) for true channel vibe matching
        if (!quotaHit && profile.searchKeywords.isNotEmpty()) {
            val query = profile.searchKeywords.take(2).joinToString(" OR ")
            val searchRegion = if (regionCode == ViralRegion.GLOBAL_CODE) "BR" else regionCode
            when (
                val sr = executeSearchVideos(
                    regionCode = searchRegion,
                    categoryId = profile.primaryCategoryId,
                    durationFilter = durationFilter,
                    query = query,
                    windowIndex = 1, // recent 30 days for fresh virals
                    pageToken = null,
                    maxResults = 30,
                )
            ) {
                is SearchBatchResult.Success -> {
                    sr.videos.filter { it.channelId != profile.channelId }.forEach { v ->
                        if (seenIds.add(v.videoId)) combined.add(v)
                    }
                }
                is SearchBatchResult.QuotaExceeded -> {
                    quotaHit = true
                    if (warning == null) warning = sr.message
                }
                is SearchBatchResult.Error -> {
                    Log.w(TAG, "Channel tailored search warning: ${sr.message}")
                }
            }
        }

        if (combined.isEmpty() && warning != null) {
            return@withContext Result.failure(IOException(warning))
        }

        val enriched = enrichVideosWithChannelMeta(combined)
        Result.success(
            ViralFeedPage(
                videos = enriched,
                nextCursor = ViralFeedCursor(
                    trendingExhausted = true,
                    searchQuotaHit = quotaHit,
                    hasMore = false,
                ),
                warningMessage = warning,
            )
        )
    }

    /**
     * Fetches real channel stats + up to 25 recent videos (with real views, likes, comments,
     * durations, tags count and description lengths) for deep channel diagnostics.
     * Accepts either a channel URL/@handle/ID/name OR any published video URL (youtu.be, watch, shorts).
     */
    suspend fun fetchChannelDiagnosticSnapshot(rawInput: String): Result<ChannelDiagnosticSnapshot> =
        withContext(Dispatchers.IO) {
            if (!isApiKeyConfigured) {
                return@withContext Result.failure(
                    IllegalStateException("Chave da YouTube API não configurada.")
                )
            }
            val trimmed = rawInput.trim()
            if (trimmed.isBlank()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Cole o link de um vídeo postado, @handle ou link do seu canal.")
                )
            }

            try {
                // 1) If user pasted a video link (e.g. https://youtu.be/XXXX), resolve owning channelId first
                val maybeVideoId = YouTubeUrlParser.extractVideoId(trimmed)
                val channelJson: JSONObject = if (maybeVideoId != null) {
                    val vUrl = "https://www.googleapis.com/youtube/v3/videos"
                        .toHttpUrl()
                        .newBuilder()
                        .addQueryParameter("part", "snippet")
                        .addQueryParameter("id", maybeVideoId)
                        .addQueryParameter("key", apiKey)
                        .build()
                    val ownerChannelId = client.newCall(Request.Builder().url(vUrl).build()).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            if (isQuotaOrRateLimit(resp.code, body)) {
                                throw IOException("Cota diária da YouTube API atingida. Tente novamente mais tarde.")
                            }
                            return@use ""
                        }
                        JSONObject(body).optJSONArray("items")
                            ?.optJSONObject(0)
                            ?.optJSONObject("snippet")
                            ?.optString("channelId", "")
                            .orEmpty()
                    }
                    if (ownerChannelId.isBlank()) {
                        return@withContext Result.failure(
                            IllegalArgumentException("Não foi possível encontrar o canal desse vídeo. Verifique se ele é público.")
                        )
                    }
                    queryChannelItem("id", ownerChannelId)
                } else {
                    val identifier = YouTubeChannelParser.parse(trimmed)
                        ?: return@withContext Result.failure(
                            IllegalArgumentException("Link inválido. Use o link de um vídeo, @handle ou URL do canal.")
                        )
                    when (identifier) {
                        is ChannelIdentifier.ChannelId -> queryChannelItem("id", identifier.id)
                        is ChannelIdentifier.Handle -> queryChannelItem("forHandle", identifier.handle)
                        is ChannelIdentifier.LegacyUsername -> queryChannelItem("forUsername", identifier.username)
                        is ChannelIdentifier.SearchQuery -> {
                            val compact = identifier.query.replace(" ", "")
                            val byHandle = if (compact.length in 3..30) queryChannelItem("forHandle", compact) else null
                            byHandle ?: searchChannelByName(identifier.query)
                        }
                    }
                } ?: return@withContext Result.failure(
                    IllegalArgumentException("Canal não encontrado. Tente colar o link de um vídeo público ou @handle exato.")
                )

                val channelId = channelJson.optString("id", "").ifBlank {
                    return@withContext Result.failure(IllegalStateException("Resposta inválida para este canal."))
                }
                val snippet = channelJson.optJSONObject("snippet") ?: JSONObject()
                val stats = channelJson.optJSONObject("statistics") ?: JSONObject()
                val thumbs = snippet.optJSONObject("thumbnails") ?: JSONObject()
                val thumb = thumbs.optJSONObject("medium")?.optString("url")
                    ?: thumbs.optJSONObject("high")?.optString("url")
                    ?: thumbs.optJSONObject("default")?.optString("url")
                    .orEmpty()
                val uploadsPlaylist = channelJson.optJSONObject("contentDetails")
                    ?.optJSONObject("relatedPlaylists")
                    ?.optString("uploads", "")
                    .orEmpty()

                val recentVideos = if (uploadsPlaylist.isNotBlank()) {
                    val plUrl = "https://www.googleapis.com/youtube/v3/playlistItems"
                        .toHttpUrl()
                        .newBuilder()
                        .addQueryParameter("part", "contentDetails")
                        .addQueryParameter("playlistId", uploadsPlaylist)
                        .addQueryParameter("maxResults", "25")
                        .addQueryParameter("key", apiKey)
                        .build()
                    val ids = client.newCall(Request.Builder().url(plUrl).build()).execute().use { resp ->
                        if (!resp.isSuccessful) return@use emptyList()
                        val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use emptyList()
                        (0 until items.length()).mapNotNull { i ->
                            items.optJSONObject(i)
                                ?.optJSONObject("contentDetails")
                                ?.optString("videoId", "")
                                ?.takeIf(String::isNotBlank)
                        }.distinct()
                    }
                    if (ids.isEmpty()) {
                        emptyList()
                    } else {
                        val videosUrl = "https://www.googleapis.com/youtube/v3/videos"
                            .toHttpUrl()
                            .newBuilder()
                            .addQueryParameter("part", "snippet,statistics,contentDetails")
                            .addQueryParameter("id", ids.joinToString(","))
                            .addQueryParameter("key", apiKey)
                            .build()
                        client.newCall(Request.Builder().url(videosUrl).build()).execute().use { resp ->
                            if (!resp.isSuccessful) return@use emptyList()
                            val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use emptyList()
                            (0 until items.length()).mapNotNull { i ->
                                val item = items.optJSONObject(i) ?: return@mapNotNull null
                                val vid = item.optString("id", "").ifBlank { return@mapNotNull null }
                                val vSnip = item.optJSONObject("snippet") ?: return@mapNotNull null
                                val vStats = item.optJSONObject("statistics") ?: JSONObject()
                                val vDetails = item.optJSONObject("contentDetails") ?: JSONObject()
                                val vThumbs = vSnip.optJSONObject("thumbnails") ?: JSONObject()
                                val vThumb = vThumbs.optJSONObject("medium")?.optString("url")
                                    ?: vThumbs.optJSONObject("default")?.optString("url")
                                    ?: "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
                                val isoDur = vDetails.optString("duration", "")
                                val tagsCount = vSnip.optJSONArray("tags")?.length() ?: 0
                                val descLen = vSnip.optString("description", "").trim().length
                                ChannelUploadedVideoSnapshot(
                                    videoId = vid,
                                    title = unescapeHtml(vSnip.optString("title", "")),
                                    viewCount = vStats.optLong("viewCount", 0L),
                                    likeCount = vStats.optLong("likeCount", 0L),
                                    commentCount = vStats.optLong("commentCount", 0L),
                                    durationSeconds = Formatters.parseIsoDurationSeconds(isoDur),
                                    publishedAtIso = vSnip.optString("publishedAt", ""),
                                    thumbnailUrl = vThumb,
                                    tagsCount = tagsCount,
                                    descriptionLength = descLen,
                                )
                            }.sortedByDescending { it.publishedAtIso }
                        }
                    }
                } else {
                    emptyList()
                }

                Result.success(
                    ChannelDiagnosticSnapshot(
                        channelId = channelId,
                        title = unescapeHtml(snippet.optString("title", "")),
                        handle = snippet.optString("customUrl", "").removePrefix("@"),
                        description = snippet.optString("description", ""),
                        countryCode = snippet.optString("country", "").uppercase(),
                        subscriberCount = stats.optLong("subscriberCount", 0L),
                        totalViewCount = stats.optLong("viewCount", 0L),
                        totalVideoCount = stats.optLong("videoCount", 0L),
                        thumbnailUrl = thumb,
                        recentVideos = recentVideos,
                    )
                )
            } catch (e: IOException) {
                Log.e(TAG, "Network error in channel diagnostic", e)
                Result.failure(e)
            } catch (e: Exception) {
                Log.e(TAG, "Failed channel diagnostic lookup", e)
                Result.failure(e)
            }
        }

    private fun parseYouTubeErrorMessage(body: String): String {
        return try {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
                .ifBlank { "Falha ao consultar o YouTube." }
        } catch (_: Exception) {
            "Falha ao consultar o YouTube."
        }
    }

    private fun unescapeHtml(text: String): String {
        return text
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }
}
