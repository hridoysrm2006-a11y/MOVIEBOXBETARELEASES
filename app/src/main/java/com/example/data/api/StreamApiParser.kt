package com.example.data.api

import com.example.data.BannerEntity
import com.example.data.ContentType
import com.example.data.MediaEntity
import org.json.JSONArray
import org.json.JSONObject

data class ApiMediaRef(
    val subjectId: String? = null,
    val detailPath: String? = null,
    val source: String? = null,
    val pageUrl: String? = null,
)

data class StreamSourceOption(
    val label: String,
    val url: String,
    val quality: String? = null,
    val format: String? = null,
    val headers: Map<String, String> = emptyMap(),
)

data class ResolvedStream(
    val url: String,
    val streamId: String? = null,
    val subjectId: String? = null,
    val quality: String? = null,
    val format: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val captions: List<CaptionTrack> = emptyList(),
    val sources: List<StreamSourceOption> = emptyList(),
    val sourceSite: String? = null,
    val details: ParsedDetails? = null,
)

data class ParsedDetails(
    val description: String? = null,
    val totalSeasons: Int = 1,
    val totalEpisodes: Int = 0,
    val episodeCountBySeason: Map<Int, Int> = emptyMap(),
    val sourceSite: String? = null,
)

data class CaptionTrack(
    val label: String,
    val lang: String,
    val url: String,
)

data class ParsedHomePayload(
    val banners: List<BannerEntity>,
    val latest: List<MediaEntity>,
    val movies: List<MediaEntity>,
    val series: List<MediaEntity>,
    val anime: List<MediaEntity>,
    val media: List<MediaEntity>,
    val refs: Map<Int, ApiMediaRef>,
)

data class ParsedMediaListPayload(
    val items: List<MediaEntity>,
    val refs: Map<Int, ApiMediaRef>,
)

object StreamApiParser {
    private val presets = listOf("cyber", "action", "fantasy", "anime")

    fun parseHome(rawJson: String): ParsedHomePayload {
        val root = runCatching { JSONObject(rawJson) }.getOrNull()
            ?: return ParsedHomePayload(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyMap())

        val refs = mutableMapOf<Int, ApiMediaRef>()
        val banners = mutableListOf<BannerEntity>()
        val latest = mutableListOf<MediaEntity>()
        val movies = mutableListOf<MediaEntity>()
        val series = mutableListOf<MediaEntity>()
        val anime = mutableListOf<MediaEntity>()
        val trending = mutableListOf<MediaEntity>()

        // 1. Parse live `moviebox` section
        val moviebox = root.optJSONObject("moviebox")
        if (moviebox != null) {
            moviebox.optJSONArray("heroSlideshow")?.let { arr ->
                banners.addAll(parseBannerArray(arr, refs))
                trending.addAll(parseMediaArray(arr, startIndex = 0, refs = refs))
            }
            moviebox.optJSONArray("trending")?.let { arr ->
                trending.addAll(parseMediaArray(arr, startIndex = trending.size, refs = refs))
            }
            moviebox.optJSONArray("shelves")?.let { shelves ->
                for (i in 0 until shelves.length()) {
                    val shelf = shelves.optJSONObject(i) ?: continue
                    val shelfTitle = shelf.optString("title").lowercase()
                    val arr = shelf.optJSONArray("items") ?: continue
                    val parsed = parseMediaArray(arr, startIndex = trending.size + i * 20, refs = refs)
                    when {
                        shelfTitle.contains("anime") -> anime.addAll(parsed)
                        shelfTitle.contains("series") || shelfTitle.contains("drama") || shelfTitle.contains("western tv") -> series.addAll(parsed)
                        shelfTitle.contains("cinema") || shelfTitle.contains("hollywood") || shelfTitle.contains("bollywood") || shelfTitle.contains("south") -> movies.addAll(parsed)
                        else -> trending.addAll(parsed)
                    }
                }
            }
        }

        // 2. Parse live `movielinkbd` section
        val movielinkbd = root.optJSONObject("movielinkbd")
        if (movielinkbd != null) {
            movielinkbd.optJSONArray("latestUploads")?.let { arr ->
                latest.addAll(parseMediaArray(arr, startIndex = 0, refs = refs))
            }
            movielinkbd.optJSONArray("movies")?.let { arr ->
                movies.addAll(parseMediaArray(arr, startIndex = movies.size, refs = refs, forcedType = ContentType.MOVIE))
            }
            movielinkbd.optJSONArray("series")?.let { arr ->
                series.addAll(parseMediaArray(arr, startIndex = series.size, refs = refs, forcedType = ContentType.SERIES))
            }
            movielinkbd.optJSONArray("drama")?.let { arr ->
                series.addAll(parseMediaArray(arr, startIndex = series.size, refs = refs, forcedType = ContentType.SERIES))
            }
            movielinkbd.optJSONArray("anime")?.let { arr ->
                anime.addAll(parseMediaArray(arr, startIndex = anime.size, refs = refs, forcedType = ContentType.ANIME))
            }
            for (extraKey in listOf("bangla", "bollywood", "south", "items")) {
                movielinkbd.optJSONArray(extraKey)?.let { arr ->
                    trending.addAll(parseMediaArray(arr, startIndex = trending.size, refs = refs))
                }
            }
        }

        // 3. Fallback generic parsing in case upstream returns flat shape
        if (banners.isEmpty() && latest.isEmpty() && movies.isEmpty() && trending.isEmpty()) {
            val data = root.optJSONObject("data") ?: root
            for (key in listOf("banners", "heroSlideshow", "slides", "slider", "hero", "featured")) {
                data.optJSONArray(key)?.let { arr ->
                    banners.addAll(parseBannerArray(arr, refs))
                }
                if (banners.isNotEmpty()) break
            }
            for (key in listOf("items", "movies", "series", "anime", "latest", "trending", "popular", "results")) {
                data.optJSONArray(key)?.let { arr ->
                    trending.addAll(parseMediaArray(arr, startIndex = trending.size, refs = refs))
                }
            }
        }

        // Filter out adult items for clean home feed
        val cleanLatest = latest.distinctBy { it.title.lowercase() }
        val cleanMovies = (movies + trending.filter { it.type == ContentType.MOVIE.name })
            .distinctBy { it.title.lowercase() }
        val cleanSeries = (series + trending.filter { it.type == ContentType.SERIES.name })
            .distinctBy { it.title.lowercase() }
        val cleanAnime = (anime + trending.filter { it.type == ContentType.ANIME.name })
            .distinctBy { it.title.lowercase() }

        val combined = (cleanLatest + trending + cleanMovies + cleanSeries + cleanAnime)
            .distinctBy { "${it.title.lowercase()}_${it.type}" }

        return ParsedHomePayload(
            banners = banners.distinctBy { it.title.lowercase() },
            latest = cleanLatest,
            movies = cleanMovies,
            series = cleanSeries,
            anime = cleanAnime,
            media = combined,
            refs = refs,
        )
    }

    fun parseMediaListWithRefs(rawJson: String): ParsedMediaListPayload {
        val root = runCatching { JSONObject(rawJson) }.getOrNull()
            ?: return ParsedMediaListPayload(emptyList(), emptyMap())
        val refs = mutableMapOf<Int, ApiMediaRef>()
        val out = mutableListOf<MediaEntity>()

        // Dual-site search / catalog shape: { moviebox: { items: [...] }, movielinkbd: { items: [...] } }
        val movieboxObj = root.optJSONObject("moviebox")
        val movielinkbdObj = root.optJSONObject("movielinkbd")
        if (movieboxObj != null || movielinkbdObj != null) {
            movieboxObj?.optJSONArray("items")?.let {
                out.addAll(parseMediaArray(it, startIndex = out.size, refs = refs))
            }
            movielinkbdObj?.optJSONArray("items")?.let {
                out.addAll(parseMediaArray(it, startIndex = out.size, refs = refs))
            }
            return ParsedMediaListPayload(
                items = out.distinctBy { "${it.title.lowercase()}_${it.type}" },
                refs = refs,
            )
        }

        // Standard array shapes (trending, reels, catalog, updates-24h)
        val dataObj = root.optJSONObject("data")
        val arr = root.optJSONArray("items")
            ?: root.optJSONArray("results")
            ?: root.optJSONArray("data")
            ?: dataObj?.optJSONArray("items")
            ?: dataObj?.optJSONArray("results")
            ?: dataObj?.optJSONArray("list")
            ?: dataObj?.optJSONArray("trending")
            ?: dataObj?.optJSONArray("subjectList")

        if (arr != null) {
            out.addAll(parseMediaArray(arr, startIndex = 0, refs = refs))
        }

        return ParsedMediaListPayload(
            items = out.distinctBy { "${it.title.lowercase()}_${it.type}" },
            refs = refs,
        )
    }

    fun parseMediaList(rawJson: String): List<MediaEntity> = parseMediaListWithRefs(rawJson).items

    fun parseStream(rawJson: String): ResolvedStream? {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        if (root.has("ok") && !root.optBoolean("ok", true)) return null
        val data = root.optJSONObject("data") ?: root

        val streamId = data.optString("streamId").ifBlank { data.optString("id") }.ifBlank { null }
        val subjectId = data.optString("subjectId").ifBlank { null }
        val topHeaders = parseStringMap(data.optJSONObject("playbackHeaders"))
            .ifEmpty { parseStringMap(data.optJSONObject("proxyHeaders")) }
        val captions = parseCaptionsArray(data.optJSONArray("captions") ?: data.optJSONArray("subtitles"))

        // Primary live API array: `sources` (with optional per-source headers / format / quality)
        val sources = data.optJSONArray("sources")
            ?: data.optJSONArray("streams")
            ?: data.optJSONArray("links")
            ?: data.optJSONArray("downloads")

        if (sources != null && sources.length() > 0) {
            val sourceOptions = parseSourceOptions(sources, topHeaders)
            val bestOption = pickBestSource(sourceOptions)
            if (bestOption != null) {
                return ResolvedStream(
                    url = bestOption.url,
                    streamId = streamId,
                    subjectId = subjectId,
                    quality = bestOption.quality,
                    format = bestOption.format,
                    headers = bestOption.headers,
                    captions = captions,
                    sources = sourceOptions,
                )
            }
        }

        // Direct fallback fields
        val directUrl = firstValidUrl(
            data,
            listOf("downloadUrl", "download_url", "streamUrl", "stream_url", "url", "hls", "m3u8", "playUrl", "play_url", "src", "file"),
        )
        if (!directUrl.isNullOrBlank()) {
            val q = data.optString("quality").ifBlank { null }
            val single = StreamSourceOption(label = q ?: "Direct Stream", url = directUrl, quality = q, headers = topHeaders)
            return ResolvedStream(
                url = directUrl,
                streamId = streamId,
                subjectId = subjectId,
                quality = q,
                headers = topHeaders,
                captions = captions,
                sources = listOf(single),
            )
        }

        return null
    }

    fun parseDetails(rawJson: String): ParsedDetails? {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val detail = root.optJSONObject("detail") ?: root.optJSONObject("data") ?: root
        val sourceSite = root.optString("source").ifBlank { null }
        val desc = detail.optString("storyline")
            .ifBlank { detail.optString("description") }
            .ifBlank { detail.optString("synopsis") }
            .trim()
            .ifBlank { null }
        val totalSeasons = root.optInt("totalSeasons", 0).let { if (it > 0) it else 1 }
        val episodesArr = detail.optJSONArray("episodes")
        val totalEpisodes = root.optInt("totalEpisodes", episodesArr?.length() ?: 0)
        val epCounts = mutableMapOf<Int, Int>()
        root.optJSONArray("seasons")?.let { seasonsArr ->
            for (i in 0 until seasonsArr.length()) {
                val s = seasonsArr.optJSONObject(i) ?: continue
                val seNum = s.optInt("season", s.optInt("se", i + 1))
                val maxEp = s.optInt("maxEp", s.optInt("episodeCount", s.optJSONArray("episodes")?.length() ?: 0))
                if (maxEp > 0) epCounts[seNum] = maxEp
            }
        }
        if (epCounts.isEmpty() && episodesArr != null) {
            for (i in 0 until episodesArr.length()) {
                val ep = episodesArr.optJSONObject(i) ?: continue
                val se = if (ep.isNull("season")) 1 else ep.optInt("season", 1).coerceAtLeast(1)
                epCounts[se] = (epCounts[se] ?: 0) + 1
            }
        }
        return ParsedDetails(
            description = desc,
            totalSeasons = totalSeasons,
            totalEpisodes = totalEpisodes,
            episodeCountBySeason = epCounts,
            sourceSite = sourceSite,
        )
    }

    /**
     * Extracts a ResolvedStream for a specific (season, episode) directly from a /api/v1/details response.
     * Unlocks full-length streams (300MB–1.5GB) on movielinkbd even when /api/v1/stream returns 404.
     */
    fun extractStreamFromDetails(
        rawJson: String,
        targetSeason: Int = 1,
        targetEpisode: Int = 1,
        expectedTitle: String? = null,
    ): ResolvedStream? {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val detail = root.optJSONObject("detail") ?: root.optJSONObject("data") ?: return null
        val detailTitle = detail.optString("title").ifBlank { root.optString("title") }.trim()
        if (!expectedTitle.isNullOrBlank() && detailTitle.isNotBlank() && !titlesLikelyMatch(expectedTitle, detailTitle)) {
            return null
        }
        val topHeaders = parseStringMap(root.optJSONObject("playbackHeaders"))
            .ifEmpty { parseStringMap(root.optJSONObject("proxyHeaders")) }
        val sourceSite = root.optString("source").ifBlank { null }

        val collected = mutableListOf<StreamSourceOption>()
        val episodesArr = detail.optJSONArray("episodes")
        if (episodesArr != null && episodesArr.length() > 0) {
            var matchedEp: JSONObject? = null
            if (episodesArr.length() == 1) {
                matchedEp = episodesArr.optJSONObject(0)
            } else {
                for (i in 0 until episodesArr.length()) {
                    val ep = episodesArr.optJSONObject(i) ?: continue
                    val se = if (ep.isNull("season")) 1 else ep.optInt("season", 1)
                    val num = ep.optInt("number", i + 1)
                    val start = ep.optInt("rangeStart", num)
                    val end = ep.optInt("rangeEnd", num)
                    if (se == targetSeason && (num == targetEpisode || targetEpisode in start..end)) {
                        matchedEp = ep
                        break
                    }
                }
                if (matchedEp == null) {
                    for (i in 0 until episodesArr.length()) {
                        val ep = episodesArr.optJSONObject(i) ?: continue
                        if (ep.optInt("number", i + 1) == targetEpisode) {
                            matchedEp = ep
                            break
                        }
                    }
                }
                if (matchedEp == null) matchedEp = episodesArr.optJSONObject(0)
            }

            matchedEp?.optJSONArray("sources")?.let { srcArr ->
                collected.addAll(parseSourceOptions(srcArr, topHeaders, sourceSite))
            }
        }

        // Always include API-provided direct download buttons, even when playable stream
        // sources are also present. The downloader can skip HLS/DASH and try these full files.
        (detail.optJSONArray("downloadButtons") ?: root.optJSONArray("downloadButtons"))?.let { dlArr ->
            for (i in 0 until dlArr.length()) {
                val d = dlArr.optJSONObject(i) ?: continue
                val url = firstValidUrl(d, listOf("downloadUrl", "url", "link")) ?: continue
                val path = url.substringBefore('?').lowercase()
                val hasVideoExtension = listOf(".mp4", ".mkv", ".webm", ".mov", ".avi", ".m4v", ".flv")
                    .any { path.endsWith(it) }
                if (!d.optBoolean("isDirectMedia", false) && !hasVideoExtension) continue
                val q = d.optString("quality").ifBlank { null }
                val size = d.optString("size").ifBlank { null }
                val label = listOfNotNull(q, size).joinToString(" • ").ifBlank { "Direct Download ${i + 1}" }
                val hdrs = parseStringMap(d.optJSONObject("headers")).ifEmpty { topHeaders }
                collected.add(StreamSourceOption(label = label, url = url, quality = q, format = "DIRECT", headers = hdrs))
            }
        }

        val uniqueSources = collected.distinctBy { it.url }
        val best = pickBestSource(uniqueSources) ?: return null
        return ResolvedStream(
            url = best.url,
            quality = best.quality,
            format = best.format,
            headers = best.headers,
            sources = uniqueSources,
            sourceSite = sourceSite,
            details = parseDetails(rawJson),
        )
    }

    /**
     * Prevents fuzzy title searches from accidentally playing an unrelated movie.
     */
    fun titlesLikelyMatch(requested: String, candidate: String): Boolean {
        val stopWords = setOf(
            "the", "a", "an", "of", "in", "on", "at", "to", "for", "and", "or",
            "hindi", "bangla", "bengali", "english", "tamil", "telugu", "malayalam",
            "dubbed", "dual", "audio", "org", "full", "movie", "hd", "fhd", "4k",
            "season", "ep", "episode", "series", "cam", "hdtc", "web", "dl", "bluray",
        )
        fun tokens(s: String): Set<String> = s.lowercase()
            .replace(Regex("\\[.*?\\]|\\(\\d{4}\\)"), " ")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in stopWords }
            .toSet()

        val req = tokens(requested)
        val cand = tokens(candidate)
        if (req.isEmpty() || cand.isEmpty()) return true
        val overlap = req.intersect(cand).size
        return if (req.size == 1) {
            // Single-word titles (e.g. "King", "Eetha") must match exact word
            cand.contains(req.first()) && cand.size <= 3
        } else {
            overlap.toFloat() / req.size.toFloat() >= 0.6f
        }
    }

    private fun parseSourceOptions(
        sources: JSONArray,
        topHeaders: Map<String, String>,
        sourceSite: String? = null,
    ): List<StreamSourceOption> {
        val out = mutableListOf<StreamSourceOption>()
        for (i in 0 until sources.length()) {
            val s = sources.optJSONObject(i) ?: continue
            val directUrl = firstValidUrl(s, listOf("url", "src", "file", "link"))
            val dlUrl = firstValidUrl(s, listOf("downloadUrl"))
            val urlLooksBrokenProxy = directUrl != null && (
                directUrl.contains("/api/mb-stream", ignoreCase = true) ||
                    directUrl.contains("/proxy", ignoreCase = true)
                )
            // Prefer downloadUrl (real direct Range-capable CDN stream!) whenever available
            // or when url points to the broken 206 proxy that repeats byte 0 on seeks.
            val candidate = when {
                !dlUrl.isNullOrBlank() && (urlLooksBrokenProxy || directUrl.isNullOrBlank() || dlUrl != directUrl) -> dlUrl
                !directUrl.isNullOrBlank() -> directUrl
                else -> dlUrl
            } ?: continue

            val fmt = s.optString("format").ifBlank { s.optString("type") }.ifBlank { null }?.uppercase()
            val rawQ = s.optString("qualityLabel")
                .ifBlank { s.optString("quality") }
                .ifBlank { s.optString("res") }
                .ifBlank { null }
                ?.let { if (it.all(Char::isDigit)) "${it}p" else it }
            val nameHint = s.optString("name")
            val sizeHint = Regex("\\(([^)]*(?:MB|GB))\\)", RegexOption.IGNORE_CASE)
                .find(nameHint)?.groupValues?.getOrNull(1)
            val provider = s.optString("provider").trim()
            val isPreview = sourceSite.equals("moviebox", ignoreCase = true) && sizeHint == null
            val label = buildList {
                if (!rawQ.isNullOrBlank()) add(rawQ)
                if (!sizeHint.isNullOrBlank()) add(sizeHint)
                else if (provider.contains("Cloud", ignoreCase = true)) add("Cloud ${i + 1}")
                else if (isPreview) add("Preview")
                else if (!fmt.isNullOrBlank()) add(fmt)
            }.joinToString(" • ").ifBlank { "Server ${i + 1}" }
            val srcHeaders = parseStringMap(s.optJSONObject("headers")).ifEmpty { topHeaders }
            out.add(
                StreamSourceOption(
                    label = label,
                    url = candidate,
                    quality = rawQ,
                    format = fmt,
                    headers = srcHeaders,
                ),
            )
            // Keep alternate non-proxy directUrl as a fallback option when different from downloadUrl
            if (!directUrl.isNullOrBlank() && directUrl != candidate && !urlLooksBrokenProxy) {
                out.add(
                    StreamSourceOption(
                        label = "$label • Alt",
                        url = directUrl,
                        quality = rawQ,
                        format = fmt,
                        headers = srcHeaders,
                    ),
                )
            }
        }
        return out
    }

    private fun pickBestSource(options: List<StreamSourceOption>): StreamSourceOption? {
        if (options.isEmpty()) return null
        // Prioritize adaptive HLS first, then fast-starting 720p/480p full-length direct streams
        // (1080p/4K remain selectable under Servers).
        return options.firstOrNull { it.url.contains(".m3u8", ignoreCase = true) || it.format == "HLS" }
            ?: options.firstOrNull {
                (it.quality?.contains("720") == true) &&
                    (it.label.contains("MB", ignoreCase = true) || it.label.contains("GB", ignoreCase = true))
            }
            ?: options.firstOrNull {
                (it.quality?.contains("480") == true) &&
                    (it.label.contains("MB", ignoreCase = true) || it.label.contains("GB", ignoreCase = true))
            }
            ?: options.firstOrNull { it.label.contains("MB", ignoreCase = true) || it.label.contains("GB", ignoreCase = true) }
            ?: options.firstOrNull { it.quality?.contains("720") == true }
            ?: options.first()
    }

    fun parseDetailsDescription(rawJson: String): String? = parseDetails(rawJson)?.description

    fun parseCaptions(rawJson: String): List<CaptionTrack> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val dataObj = root.optJSONObject("data")
        val arr = root.optJSONArray("captions")
            ?: root.optJSONArray("subtitles")
            ?: root.optJSONArray("data")
            ?: dataObj?.optJSONArray("captions")
            ?: dataObj?.optJSONArray("subtitles")
            ?: return emptyList()
        return parseCaptionsArray(arr)
    }

    private fun parseStringMap(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val out = mutableMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optString(k).trim()
            if (k.isNotBlank() && v.isNotBlank()) out[k] = v
        }
        return out
    }

    private fun parseCaptionsArray(arr: JSONArray?): List<CaptionTrack> {
        if (arr == null) return emptyList()
        val out = mutableListOf<CaptionTrack>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val url = firstValidUrl(obj, listOf("url", "src", "file")) ?: continue
            val lang = obj.optString("lang").ifBlank { obj.optString("language", "en") }
            val label = obj.optString("label").ifBlank { obj.optString("lanName").ifBlank { lang.uppercase() } }
            out.add(CaptionTrack(label = label, lang = lang, url = url))
        }
        return out
    }

    private fun parseBannerArray(arr: JSONArray, refs: MutableMap<Int, ApiMediaRef>): List<BannerEntity> {
        val out = mutableListOf<BannerEntity>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (obj.optBoolean("isAdult", false)) continue
            val title = obj.optString("title").ifBlank { obj.optString("name") }.trim()
            if (title.isEmpty()) continue
            val img = firstValidUrl(
                obj,
                listOf("bannerImage", "previewImage", "backdrop", "banner", "image", "cover", "poster", "thumbnail"),
            )
            val type = inferContentType(obj)
            val mediaId = stableIdFor(obj, title)
            refs[mediaId] = ApiMediaRef(
                subjectId = obj.optString("subjectId").ifBlank { null },
                detailPath = obj.optString("detailPath").ifBlank { null },
                source = obj.optString("source").ifBlank { null },
                pageUrl = obj.optString("url").ifBlank { null },
            )
            val quality = obj.optString("quality").ifBlank { "HD" }
            val genre = obj.optString("genre").ifBlank { obj.optString("language").ifBlank { type.label } }
            val year = obj.optString("year").take(4)
            val subtitle = buildList {
                if (quality.isNotBlank()) add(quality)
                if (genre.isNotBlank()) add(genre)
                if (year.isNotBlank()) add(year)
            }.joinToString(" • ").ifBlank { type.label }
            val badge = obj.optString("typeBadge")
                .ifBlank { obj.optString("badge") }
                .ifBlank { type.name }
                .uppercase()
                .take(10)

            out.add(
                BannerEntity(
                    id = 10_000 + i,
                    title = title,
                    subtitle = subtitle,
                    badge = badge,
                    mediaType = type.name,
                    linkedMediaId = mediaId,
                    artPreset = if (type == ContentType.ANIME) "anime" else presets[i % presets.size],
                    customImageUri = img,
                    tintIndex = 0,
                    cropIndex = 0,
                    rating = parseRating(obj),
                    isAdminAdded = false,
                    sortOrder = i,
                ),
            )
        }
        return out
    }

    private fun parseMediaArray(
        arr: JSONArray,
        startIndex: Int,
        refs: MutableMap<Int, ApiMediaRef>,
        forcedType: ContentType? = null,
    ): List<MediaEntity> {
        val out = mutableListOf<MediaEntity>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (obj.optBoolean("isAdult", false)) continue
            val title = obj.optString("title").ifBlank { obj.optString("name") }.trim()
            if (title.isEmpty()) continue
            val idx = startIndex + i
            val type = forcedType ?: inferContentType(obj)
            val poster = firstValidUrl(obj, listOf("poster", "previewImage", "bannerImage", "cover", "thumbnail", "image", "backdrop"))
            val directStream = firstValidUrl(obj, listOf("streamUrl", "stream_url", "hls", "videoUrl", "playUrl"))
            val safeId = stableIdFor(obj, title)

            refs[safeId] = ApiMediaRef(
                subjectId = obj.optString("subjectId").ifBlank { null },
                detailPath = obj.optString("detailPath").ifBlank { null },
                source = obj.optString("source").ifBlank { null },
                pageUrl = obj.optString("url").ifBlank { null },
            )

            val lang = obj.optString("language").trim()
            val episodePill = obj.optString("episodePill").trim()
            val timeAgo = obj.optString("timeAgo").trim()
            val desc = obj.optString("description")
                .ifBlank { obj.optString("storyline") }
                .ifBlank { obj.optString("synopsis") }
                .ifBlank {
                    buildList {
                        if (lang.isNotBlank()) add(lang)
                        if (episodePill.isNotBlank()) add(episodePill)
                        if (timeAgo.isNotBlank()) add("Updated $timeAgo")
                    }.joinToString(" • ").ifBlank { "Stream in HD on MovieBox 2.0" }
                }

            val uploadedMs = obj.optLong("uploadedAtMs", 0L).let {
                if (it > 0L) it else System.currentTimeMillis() - (idx * 60_000L)
            }

            out.add(
                MediaEntity(
                    id = safeId,
                    title = title,
                    type = type.name,
                    year = obj.optString("year").take(4).toIntOrNull()
                        ?: obj.optInt("year", obj.optString("releaseDate").take(4).toIntOrNull() ?: 2025),
                    rating = parseRating(obj),
                    genre = obj.optString("genre")
                        .ifBlank { obj.optJSONArray("genres")?.optString(0).orEmpty() }
                        .ifBlank { lang.ifBlank { type.label } }
                        .split(",", "/")
                        .firstOrNull()
                        ?.trim()
                        .orEmpty()
                        .ifBlank { type.label },
                    duration = obj.optString("duration")
                        .ifBlank { episodePill }
                        .ifBlank { timeAgo }
                        .ifBlank { if (type == ContentType.MOVIE) "HD" else "Series" },
                    quality = obj.optString("quality").ifBlank { "HD" },
                    description = desc,
                    artPreset = if (type == ContentType.ANIME) "anime" else presets[idx % presets.size],
                    customImageUri = poster,
                    tintIndex = 0,
                    cropIndex = 0,
                    sizeMb = if (type == ContentType.MOVIE) 1150f else 620f,
                    streamUrl = directStream.orEmpty(),
                    uploadedAt = uploadedMs,
                ),
            )
        }
        return out
    }

    private fun stableIdFor(obj: JSONObject, title: String): Int {
        val key = obj.optString("subjectId")
            .ifBlank { obj.optString("id") }
            .ifBlank { title.lowercase() }
        return 20_000 + (key.hashCode() and 0x7FFFFF)
    }

    private fun inferContentType(obj: JSONObject): ContentType {
        val raw = listOf(
            obj.optString("typeBadge"),
            obj.optString("type"),
            obj.optString("category"),
            obj.optString("genre"),
            obj.optString("episodePill"),
        ).joinToString(" ").lowercase()
        return when {
            raw.contains("anime") || raw.contains("animation") || raw.contains("donghua") -> ContentType.ANIME
            raw.contains("series") || raw.contains("tv") || raw.contains("drama") ||
                raw.contains("show") || raw.contains("season") || raw.contains("ep ") ||
                raw.contains("episode") -> ContentType.SERIES
            else -> ContentType.MOVIE
        }
    }

    private fun parseRating(obj: JSONObject): Float {
        val rawStr = obj.optString("rating").ifBlank { obj.optString("imdb") }.ifBlank { obj.optString("score") }
        val parsed = rawStr.toDoubleOrNull() ?: obj.optDouble("rating", 8.0)
        return if (parsed.isNaN() || parsed <= 0.0) 8.0f else parsed.toFloat().coerceIn(1f, 10f)
    }

    private fun firstValidUrl(obj: JSONObject, keys: List<String>): String? {
        for (k in keys) {
            val v = obj.optString(k).trim()
            if (v.startsWith("https://") || v.startsWith("http://")) {
                return v
            }
        }
        return null
    }
}
