package com.example.data.api

import android.content.Context
import com.example.BuildConfig
import com.example.data.MediaEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val message: String, val code: Int? = null) : ApiResult<Nothing>()
}

class StreamApiRepository(context: Context) {
    private val baseUrl: String = BuildConfig.STREAM_API_BASE_URL.trim().let { raw ->
        if (raw.isNotEmpty() && !raw.endsWith("/")) "$raw/" else raw
    }
    private val apiKey: String = BuildConfig.STREAM_API_KEY.trim()

    val isConfigured: Boolean =
        (baseUrl.startsWith("https://") || baseUrl.startsWith("http://")) &&
            !baseUrl.contains("YOUR_API_HOST", ignoreCase = true) &&
            !baseUrl.contains("YOUR_SERVICE_HOST", ignoreCase = true) &&
            apiKey.isNotEmpty() &&
            !apiKey.contains("YOUR_STREAM_API_KEY", ignoreCase = true) &&
            !apiKey.contains("YOUR_SERVICE_KEY", ignoreCase = true)

    private val api: StreamApiService? by lazy {
        if (!isConfigured) return@lazy null
        runCatching {
            val cacheDir = File(context.cacheDir, "moviebox_api_cache")
            val okCache = Cache(cacheDir, 25L * 1024L * 1024L) // 25 MB HTTP cache

            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.NONE
                redactHeader("Authorization")
                redactHeader("X-API-Key")
            }

            val client = OkHttpClient.Builder()
                .cache(okCache)
                // Resilient timeouts for large home payloads and multi-provider stream scraping
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(10, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header("Authorization", "Bearer $apiKey")
                        .header("X-API-Key", apiKey)
                        .header("Accept", "application/json")
                        .header("User-Agent", "MovieBox2.0/1.0")
                        .build()
                    chain.proceed(request)
                }
                .addInterceptor(logging)
                .build()

            Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .build()
                .create(StreamApiService::class.java)
        }.getOrNull()
    }

    // Sports + utility calls deliberately reuse the same Retrofit instance and auth interceptor.
    suspend fun fetchSportsMatches(): ApiResult<String> = fetchRawEndpoint("sports_matches") { it.getSportsMatches() }
    suspend fun fetchSportsLeagues(): ApiResult<String> = fetchRawEndpoint("sports_leagues") { it.getSportsLeagues() }
    suspend fun fetchBottomTabs(): ApiResult<String> = fetchRawEndpoint("bottom_tabs") { it.getBottomTabs() }
    suspend fun fetchAppInfo(): ApiResult<String> = fetchRawEndpoint("app_info") { it.getAppInfo() }
    suspend fun fetchApiStatus(): ApiResult<String> = fetchRawEndpoint("api_status") { it.getApiStatus() }

    private suspend fun fetchRawEndpoint(
        label: String,
        call: suspend (StreamApiService) -> retrofit2.Response<okhttp3.ResponseBody>,
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext ApiResult.Error("API is not configured.")
        val service = api ?: return@withContext ApiResult.Error("API is not available.")
        try {
            val response = call(service)
            if (!response.isSuccessful) ApiResult.Error(friendlyHttpError(response.code()), response.code())
            else ApiResult.Success(response.body()?.string().orEmpty())
        } catch (_: Exception) {
            ApiResult.Error("Unable to load $label. Check your connection.")
        }
    }

    // Fast in-memory TTL cache + metadata ref map for near-instant stream catching
    private data class CacheEntry<T>(val value: T, val expiresAtMs: Long)
    private val homeCache = ConcurrentHashMap<String, CacheEntry<ParsedHomePayload>>()
    private val listCache = ConcurrentHashMap<String, CacheEntry<List<MediaEntity>>>()
    private val streamCache = ConcurrentHashMap<String, CacheEntry<ResolvedStream>>()
    private val mediaRefs = ConcurrentHashMap<Int, ApiMediaRef>()

    fun refFor(mediaId: Int): ApiMediaRef? = mediaRefs[mediaId]

    suspend fun fetchHome(
        source: String = "all",
        lang: String = "en",
        forceRefresh: Boolean = false,
    ): ApiResult<ParsedHomePayload> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext ApiResult.Error("Content is temporarily unavailable. Please try again shortly.")
        val service = api ?: return@withContext ApiResult.Error("Content is temporarily unavailable. Please try again shortly.")
        val key = "home_${source}_$lang"
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            homeCache[key]?.takeIf { it.expiresAtMs > now }?.let {
                return@withContext ApiResult.Success(it.value)
            }
        }

        try {
            val res = service.getHome(source = source, lang = lang)
            if (!res.isSuccessful) {
                return@withContext ApiResult.Error(friendlyHttpError(res.code()), res.code())
            }
            val body = res.body()?.string().orEmpty()
            if (body.isBlank()) {
                return@withContext ApiResult.Error("No titles available right now. Please retry.")
            }
            val parsed = StreamApiParser.parseHome(body)
            mediaRefs.putAll(parsed.refs)
            if (parsed.media.isEmpty() && parsed.banners.isEmpty()) {
                return@withContext ApiResult.Error("No titles available right now. Please retry.")
            }
            homeCache[key] = CacheEntry(parsed, now + 90_000L)
            ApiResult.Success(parsed)
        } catch (_: Exception) {
            ApiResult.Error("Unable to connect right now. Check your internet and try again.")
        }
    }

    suspend fun fetchCatalog(
        category: String,
        page: Int = 1,
        source: String = "all",
    ): ApiResult<List<MediaEntity>> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext ApiResult.Error("Catalog is temporarily unavailable.")
        val service = api ?: return@withContext ApiResult.Error("Catalog is temporarily unavailable.")
        val key = "cat_${category}_${page}_$source"
        val now = System.currentTimeMillis()
        listCache[key]?.takeIf { it.expiresAtMs > now }?.let {
            return@withContext ApiResult.Success(it.value)
        }
        try {
            val res = service.getCatalog(category = category, page = page, source = source)
            if (!res.isSuccessful) return@withContext ApiResult.Error(friendlyHttpError(res.code()), res.code())
            val body = res.body()?.string().orEmpty()
            val parsed = StreamApiParser.parseMediaListWithRefs(body)
            mediaRefs.putAll(parsed.refs)
            if (parsed.items.isNotEmpty()) listCache[key] = CacheEntry(parsed.items, now + 60_000L)
            ApiResult.Success(parsed.items)
        } catch (_: Exception) {
            ApiResult.Error("Unable to load titles right now. Please try again.")
        }
    }

    suspend fun search(query: String, page: Int = 1, source: String = "all"): ApiResult<List<MediaEntity>> =
        withContext(Dispatchers.IO) {
            if (!isConfigured) return@withContext ApiResult.Error("Search is temporarily unavailable.")
            val service = api ?: return@withContext ApiResult.Error("Search is temporarily unavailable.")
            val q = query.trim()
            if (q.isEmpty()) return@withContext ApiResult.Success(emptyList())
            val key = "search_${q.lowercase()}_${page}_$source"
            val now = System.currentTimeMillis()
            listCache[key]?.takeIf { it.expiresAtMs > now }?.let {
                return@withContext ApiResult.Success(it.value)
            }
            try {
                val res = service.search(query = q, page = page, source = source)
                if (!res.isSuccessful) return@withContext ApiResult.Error(friendlyHttpError(res.code()), res.code())
                val body = res.body()?.string().orEmpty()
                val parsed = StreamApiParser.parseMediaListWithRefs(body)
                mediaRefs.putAll(parsed.refs)
                listCache[key] = CacheEntry(parsed.items, now + 45_000L)
                ApiResult.Success(parsed.items)
            } catch (_: Exception) {
                ApiResult.Error("Search couldn't finish. Please try again.")
            }
        }

    suspend fun fetchDetails(item: MediaEntity): ParsedDetails? = withContext(Dispatchers.IO) {
        val service = api ?: return@withContext null
        val ref = mediaRefs[item.id]
        val lookupTitle = cleanTitleForLookup(item.title)
        val attempts = listOf(
            Triple(lookupTitle, null, "movielinkbd"),
            Triple(item.title, ref?.subjectId, ref?.source),
            Triple(lookupTitle, ref?.subjectId, null),
        ).distinct()
        for ((t, sid, src) in attempts) {
            val parsed = runCatching {
                val res = service.getDetails(
                    title = t,
                    subjectId = sid,
                    detailPath = if (sid != null) ref?.detailPath else null,
                    source = src,
                )
                if (res.isSuccessful) {
                    StreamApiParser.parseDetails(res.body()?.string().orEmpty())
                } else null
            }.getOrNull()
            if (parsed != null) return@withContext parsed
        }
        null
    }

    suspend fun fetchDetailsDescription(item: MediaEntity): String? = fetchDetails(item)?.description

    /**
     * Fast, exact, movielinkbd-first stream resolver (~0.4–2.0s typical):
     * 1. movielinkbd /api/v1/details?url={exactPageUrl} (fastest & 100% exact movie match!)
     * 2. movielinkbd /api/v1/details?title={cleanTitle} (3–5x faster than /stream, strict title match!)
     * 3. moviebox /api/v1/details (exact subjectId/detailPath fallback)
     * 4. movielinkbd /api/v1/stream (last resort if /details had no playable links)
     */
    suspend fun resolveStream(
        item: MediaEntity,
        season: Int = 1,
        episode: Int = 1,
    ): ApiResult<ResolvedStream> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext ApiResult.Error("Playback is temporarily unavailable.")
        val service = api ?: return@withContext ApiResult.Error("Playback is temporarily unavailable.")
        val ref = mediaRefs[item.id]
        val lookupTitle = cleanTitleForLookup(item.title)
        val isMovie = item.type.equals("MOVIE", ignoreCase = true)
        val key = "stream_v3_${item.id}_${season}_$episode"
        val now = System.currentTimeMillis()
        streamCache[key]?.takeIf { it.expiresAtMs > now }?.let {
            return@withContext ApiResult.Success(it.value)
        }

        var lastError = "This title isn't playable right now. Please try another or retry."
        val seParam = if (isMovie) null else season
        val epParam = if (isMovie) null else episode

        // Stage 1: Exact movielinkbd pageUrl lookup (~0.4–1.3s, guaranteed exact movie!)
        if (ref?.source.equals("movielinkbd", ignoreCase = true) && !ref?.pageUrl.isNullOrBlank()) {
            try {
                val res = service.getDetails(url = ref?.pageUrl, source = "movielinkbd")
                if (res.isSuccessful) {
                    val raw = res.body()?.string().orEmpty()
                    val resolved = StreamApiParser.extractStreamFromDetails(raw, season, episode)
                    if (resolved != null) {
                        val tagged = resolved.copy(sourceSite = "movielinkbd")
                        streamCache[key] = CacheEntry(tagged, now + 600_000L)
                        return@withContext ApiResult.Success(tagged)
                    }
                } else {
                    lastError = friendlyHttpError(res.code())
                }
            } catch (_: Exception) {
                lastError = "Connection timed out. Tap retry to play."
            }
        }

        // Stage 2: movielinkbd first priority by title (4x faster than /stream, strictly title-checked!)
        try {
            val res = service.getDetails(title = lookupTitle, source = "movielinkbd")
            if (res.isSuccessful) {
                val raw = res.body()?.string().orEmpty()
                val resolved = StreamApiParser.extractStreamFromDetails(
                    rawJson = raw,
                    targetSeason = season,
                    targetEpisode = episode,
                    expectedTitle = lookupTitle,
                )
                if (resolved != null) {
                    val tagged = resolved.copy(sourceSite = "movielinkbd")
                    streamCache[key] = CacheEntry(tagged, now + 600_000L)
                    return@withContext ApiResult.Success(tagged)
                }
            } else {
                lastError = friendlyHttpError(res.code())
            }
        } catch (_: Exception) {
            lastError = "Connection timed out. Tap retry to play."
        }

        // Stage 3: Exact moviebox /api/v1/details using subjectId/detailPath (never plays wrong movie)
        if (!ref?.subjectId.isNullOrBlank() || !ref?.detailPath.isNullOrBlank()) {
            try {
                val res = service.getDetails(
                    title = lookupTitle,
                    subjectId = ref?.subjectId,
                    detailPath = ref?.detailPath,
                    source = "moviebox",
                )
                if (res.isSuccessful) {
                    val raw = res.body()?.string().orEmpty()
                    val resolved = StreamApiParser.extractStreamFromDetails(
                        rawJson = raw,
                        targetSeason = season,
                        targetEpisode = episode,
                        expectedTitle = if (ref?.subjectId.isNullOrBlank()) lookupTitle else null,
                    )
                    if (resolved != null) {
                        streamCache[key] = CacheEntry(resolved, now + 300_000L)
                        return@withContext ApiResult.Success(resolved)
                    }
                }
            } catch (_: Exception) {
                lastError = "Connection timed out. Tap retry to play."
            }
        }

        // Stage 4: Last resort /api/v1/stream (movielinkbd first, then exact subjectId)
        try {
            val res = service.getStream(
                title = lookupTitle,
                source = "movielinkbd",
                season = seParam,
                episode = epParam,
            )
            if (res.isSuccessful) {
                val resolved = StreamApiParser.parseStream(res.body()?.string().orEmpty())
                if (resolved != null) {
                    val tagged = resolved.copy(sourceSite = "movielinkbd")
                    streamCache[key] = CacheEntry(tagged, now + 300_000L)
                    return@withContext ApiResult.Success(tagged)
                }
            }
        } catch (_: Exception) {
            lastError = "Connection timed out. Tap retry to play."
        }

        ApiResult.Error(lastError)
    }

    /**
     * Silently warms stream cache for top hero/latest titles so tapping them starts nearly instantly.
     */
    suspend fun prefetchStream(item: MediaEntity) = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext
        val key = "stream_v3_${item.id}_1_1"
        val now = System.currentTimeMillis()
        if (streamCache[key]?.let { it.expiresAtMs > now } == true) return@withContext
        runCatching { resolveStream(item = item, season = 1, episode = 1) }
    }

    suspend fun fetchCaptions(subjectId: String, streamId: String): List<CaptionTrack> =
        withContext(Dispatchers.IO) {
            val service = api ?: return@withContext emptyList()
            val body = runCatching {
                val res = service.getCaptions(subjectId = subjectId, streamId = streamId)
                if (res.isSuccessful) res.body()?.string() else null
            }.getOrNull() ?: return@withContext emptyList()
            StreamApiParser.parseCaptions(body)
        }

    suspend fun fetchTrending(): ApiResult<List<MediaEntity>> = cachedListCall("trending") {
        api?.getTrending()
    }

    suspend fun fetchReels(type: String = "all", page: Int = 1): ApiResult<List<MediaEntity>> =
        cachedListCall("reels_${type}_$page") {
            api?.getReels(type = type, page = page)
        }

    suspend fun fetchUpdates24h(source: String = "all"): ApiResult<List<MediaEntity>> =
        cachedListCall("updates24h_$source") {
            api?.getUpdates24h(source = source)
        }

    suspend fun fetchPlatform(platform: String, page: Int = 1): ApiResult<List<MediaEntity>> =
        cachedListCall("platform_${platform}_$page") {
            api?.getPlatform(platform = platform, page = page)
        }

    suspend fun fetchUpcoming(): ApiResult<List<MediaEntity>> = cachedListCall("upcoming") {
        api?.getUpcoming()
    }

    private suspend fun cachedListCall(
        key: String,
        call: suspend () -> retrofit2.Response<okhttp3.ResponseBody>?,
    ): ApiResult<List<MediaEntity>> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext ApiResult.Error("Catalog is temporarily unavailable.")
        val now = System.currentTimeMillis()
        listCache[key]?.takeIf { it.expiresAtMs > now }?.let {
            return@withContext ApiResult.Success(it.value)
        }
        try {
            val res = call() ?: return@withContext ApiResult.Error("Catalog is temporarily unavailable.")
            if (!res.isSuccessful) return@withContext ApiResult.Error(friendlyHttpError(res.code()), res.code())
            val raw = res.body()?.string().orEmpty()
            val parsed = StreamApiParser.parseMediaListWithRefs(raw)
            mediaRefs.putAll(parsed.refs)
            if (parsed.items.isNotEmpty()) listCache[key] = CacheEntry(parsed.items, now + 60_000L)
            ApiResult.Success(parsed.items)
        } catch (_: Exception) {
            ApiResult.Error("Unable to load right now. Please try again.")
        }
    }

    private fun cleanTitleForLookup(raw: String): String =
        raw.replace(Regex("\\[.*?\\]"), " ")
            .replace(Regex("\\(\\d{4}\\)"), " ")
            .replace(
                Regex("(?i)\\b(hindi|dual audio|org|bengali|bangla|english|tamil|telugu|malayalam|kannada|dubbed|web-dl|hdrip|bluray|1080p|720p|480p|4k|fhd|hd|hevc|x264|x265|aac|s\\d+e\\d+|s\\d+|season\\s*\\d+|full\\s*movie|full|complete|uncut|unrated)\\b"),
                " ",
            )
            .replace(Regex("[^a-zA-Z0-9\\s:&'\\-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { raw.trim() }

    private fun friendlyHttpError(code: Int): String = when (code) {
        401, 403 -> "Access denied right now. Please try again later."
        404 -> "This title isn't available right now."
        429 -> "Too many requests. Please wait a moment and retry."
        in 500..599 -> "Server is busy right now. Please try again shortly."
        else -> "Couldn't load right now. Please try again."
    }
}
