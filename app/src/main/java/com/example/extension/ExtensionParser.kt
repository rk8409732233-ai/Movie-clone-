package com.example.extension

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object ExtensionParser {

    fun parseJsonCatalogItems(
        rawJson: String,
        extension: InstalledExtension
    ): List<MediaItemEntry> {
        val trimmed = rawJson.trim()
        val array = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> {
                val root = JSONObject(trimmed)
                root.optJSONArray("items")
                    ?: root.optJSONArray("movies")
                    ?: root.optJSONArray("catalog")
                    ?: root.optJSONArray("metas")
                    ?: root.optJSONArray("videos")
                    ?: root.optJSONArray("data")
                    ?: JSONArray()
            }
            else -> JSONArray()
        }

        val list = mutableListOf<MediaItemEntry>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            parseMediaObject(obj, extension)?.let { list.add(it) }
        }
        return list
    }

    fun parseStremioMeta(
        rawJson: String,
        baseItem: MediaItemEntry,
        extension: InstalledExtension
    ): MediaItemEntry {
        val root = JSONObject(rawJson)
        val meta = root.optJSONObject("meta") ?: root
        val parsed = parseMediaObject(meta, extension, fallbackGroup = baseItem.catalogGroup)
            ?: return baseItem

        val episodes = mutableListOf<EpisodeEntry>()
        val videosArray = meta.optJSONArray("videos")
        if (videosArray != null) {
            for (i in 0 until videosArray.length()) {
                val v = videosArray.optJSONObject(i) ?: continue
                val epId = v.optString("id").ifBlank { "${baseItem.id}_ep_$i" }
                val epStreams = parseStreamsArray(
                    v.optJSONArray("streams"),
                    v.optString("streamUrl").ifBlank { v.optString("url") },
                    extension
                )
                episodes.add(
                    EpisodeEntry(
                        id = epId,
                        season = v.optInt("season", 1),
                        episode = v.optInt("episode", v.optInt("number", i + 1)),
                        title = v.optString("title").ifBlank { v.optString("name", "Episode ${i + 1}") },
                        overview = v.optString("overview").ifBlank { v.optString("description") },
                        thumbnailUrl = v.optString("thumbnail").ifBlank { baseItem.effectiveBackdrop },
                        streams = epStreams
                    )
                )
            }
        }

        return baseItem.copy(
            title = parsed.title.ifBlank { baseItem.title },
            tagline = parsed.tagline.ifBlank { baseItem.tagline },
            overview = parsed.overview.ifBlank { baseItem.overview },
            posterUrl = parsed.posterUrl.ifBlank { baseItem.posterUrl },
            backdropUrl = parsed.backdropUrl.ifBlank { baseItem.backdropUrl },
            year = parsed.year.ifBlank { baseItem.year },
            rating = parsed.rating.ifBlank { baseItem.rating },
            duration = parsed.duration.ifBlank { baseItem.duration },
            genres = parsed.genres.ifEmpty { baseItem.genres },
            director = parsed.director.ifBlank { baseItem.director },
            cast = parsed.cast.ifEmpty { baseItem.cast },
            streams = (baseItem.streams + parsed.streams).distinctBy { it.url },
            episodes = if (episodes.isNotEmpty()) episodes else baseItem.episodes,
            subtitles = (baseItem.subtitles + parsed.subtitles).distinctBy { it.url }
        )
    }

    fun parseStremioStreams(
        rawJson: String,
        extension: InstalledExtension
    ): List<StreamSource> {
        val root = JSONObject(rawJson)
        val streamsArray = root.optJSONArray("streams") ?: return emptyList()
        return parseStreamsArray(streamsArray, directUrl = "", extension = extension)
    }

    fun parseStremioManifest(
        rawJson: String,
        sourceUrl: String,
        repoId: String?,
        customHeaders: Map<String, String>
    ): InstalledExtension {
        val json = JSONObject(rawJson)
        val id = json.optString("id").ifBlank { "stremio_${UUID.randomUUID().toString().take(8)}" }
        val name = json.optString("name").ifBlank { "Stremio Addon" }
        val version = json.optString("version", "1.0.0")
        val description = json.optString("description", "")
        val icon = json.optString("logo").ifBlank { json.optString("icon", "") }

        val catalogs = mutableListOf<CatalogDef>()
        val catalogsArr = json.optJSONArray("catalogs")
        if (catalogsArr != null) {
            for (i in 0 until catalogsArr.length()) {
                val c = catalogsArr.optJSONObject(i) ?: continue
                val type = c.optString("type", "movie")
                val catId = c.optString("id").ifBlank { continue }
                val catName = c.optString("name").ifBlank { "$name • ${type.replaceFirstChar { it.uppercase() }}" }
                var canSearch = false
                val extraArr = c.optJSONArray("extra")
                if (extraArr != null) {
                    for (j in 0 until extraArr.length()) {
                        val ex = extraArr.optJSONObject(j)
                        if (ex?.optString("name") == "search") {
                            canSearch = true
                        }
                    }
                }
                val extraSupported = c.optJSONArray("extraSupported")
                if (extraSupported != null) {
                    for (j in 0 until extraSupported.length()) {
                        if (extraSupported.optString(j) == "search") canSearch = true
                    }
                }
                catalogs.add(CatalogDef(type = type, id = catId, name = catName, supportsSearch = canSearch))
            }
        }

        var supportsMeta = false
        var supportsStream = false
        val resourcesArr = json.optJSONArray("resources")
        if (resourcesArr != null) {
            for (i in 0 until resourcesArr.length()) {
                val entry = resourcesArr.opt(i)
                val resName = when (entry) {
                    is String -> entry
                    is JSONObject -> entry.optString("name")
                    else -> ""
                }
                if (resName == "meta") supportsMeta = true
                if (resName == "stream") supportsStream = true
            }
        }

        val manifestHeaders = parseHeadersObject(json.optJSONObject("headers")) + customHeaders

        return InstalledExtension(
            id = id,
            repoId = repoId,
            name = name,
            version = version,
            description = description,
            iconUrl = icon,
            sourceUrl = sourceUrl,
            format = ExtensionFormat.STREMIO_ADDON,
            enabled = true,
            catalogs = catalogs,
            supportsMeta = supportsMeta,
            supportsStream = supportsStream,
            supportsSearch = catalogs.any { it.supportsSearch } || catalogs.isNotEmpty(),
            customHeaders = manifestHeaders,
            lastSyncedEpochMs = System.currentTimeMillis()
        )
    }

    fun parseM3uPlaylist(
        rawM3u: String,
        extension: InstalledExtension
    ): List<MediaItemEntry> {
        val lines = rawM3u.lines()
        val items = mutableListOf<MediaItemEntry>()

        var currentTitle = ""
        var currentLogo = ""
        var currentGroup = "Playlist"
        val currentHeaders = extension.customHeaders.toMutableMap()

        val logoRegex = Regex("""tvg-logo="([^"]*)"""")
        val groupRegex = Regex("""group-title="([^"]*)"""")
        val nameRegex = Regex("""tvg-name="([^"]*)"""")

        var index = 0
        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            when {
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    currentLogo = logoRegex.find(line)?.groupValues?.getOrNull(1).orEmpty()
                    currentGroup = groupRegex.find(line)?.groupValues?.getOrNull(1)?.ifBlank { "Playlist" } ?: "Playlist"
                    val commaTitle = line.substringAfterLast(",", "").trim()
                    val tvgName = nameRegex.find(line)?.groupValues?.getOrNull(1).orEmpty()
                    currentTitle = commaTitle.ifBlank { tvgName }.ifBlank { "Stream ${index + 1}" }
                }
                line.startsWith("#EXTVLCOPT:http-user-agent=", ignoreCase = true) -> {
                    currentHeaders["User-Agent"] = line.substringAfter("=").trim()
                }
                line.startsWith("#EXTVLCOPT:http-referrer=", ignoreCase = true) -> {
                    currentHeaders["Referer"] = line.substringAfter("=").trim()
                }
                line.startsWith("#") -> Unit
                line.startsWith("http://", ignoreCase = true) || line.startsWith("https://", ignoreCase = true) -> {
                    val title = currentTitle.ifBlank { "Stream ${index + 1}" }
                    val itemId = "m3u_${index}_${title.hashCode()}"
                    val formatHint = detectFormatHint(line)
                    items.add(
                        MediaItemEntry(
                            id = itemId,
                            extensionId = extension.id,
                            extensionName = extension.name,
                            type = if (line.contains(".m3u8", ignoreCase = true)) "tv" else "movie",
                            title = title,
                            posterUrl = currentLogo,
                            backdropUrl = currentLogo,
                            catalogGroup = currentGroup,
                            genres = listOf(currentGroup),
                            streams = listOf(
                                StreamSource(
                                    name = extension.name,
                                    url = line,
                                    quality = formatHint.ifBlank { "Stream" },
                                    formatHint = formatHint,
                                    headers = currentHeaders.toMap(),
                                    extensionName = extension.name
                                )
                            )
                        )
                    )
                    index++
                    currentTitle = ""
                    currentLogo = ""
                }
            }
        }
        return items
    }

    private fun parseMediaObject(
        obj: JSONObject,
        extension: InstalledExtension,
        fallbackGroup: String = ""
    ): MediaItemEntry? {
        val title = obj.optString("title")
            .ifBlank { obj.optString("name") }
            .trim()
        if (title.isBlank()) return null

        val id = obj.optString("id")
            .ifBlank { obj.optString("imdb_id") }
            .ifBlank { "${extension.id}_${title.lowercase().hashCode()}" }

        val poster = obj.optString("poster")
            .ifBlank { obj.optString("posterUrl") }
            .ifBlank { obj.optString("image") }
            .ifBlank { obj.optString("thumbnail") }

        val backdrop = obj.optString("backdrop")
            .ifBlank { obj.optString("background") }
            .ifBlank { obj.optString("backdropUrl") }
            .ifBlank { obj.optString("banner") }

        val year = obj.optString("year")
            .ifBlank { obj.optString("releaseInfo") }
            .take(9)

        val rating = obj.optString("imdbRating")
            .ifBlank { obj.optString("rating") }

        val genres = mutableListOf<String>()
        val genresArr = obj.optJSONArray("genres") ?: obj.optJSONArray("genre")
        if (genresArr != null) {
            for (i in 0 until genresArr.length()) {
                val g = genresArr.optString(i).trim()
                if (g.isNotBlank()) genres.add(g)
            }
        }

        val cast = mutableListOf<String>()
        val castArr = obj.optJSONArray("cast")
        if (castArr != null) {
            for (i in 0 until castArr.length()) {
                val c = castArr.optString(i).trim()
                if (c.isNotBlank()) cast.add(c)
            }
        }

        val director = when (val dir = obj.opt("director")) {
            is String -> dir
            is JSONArray -> (0 until dir.length()).mapNotNull { dir.optString(it).takeIf(String::isNotBlank) }
                .joinToString(", ")
            else -> ""
        }

        val itemHeaders = extension.customHeaders + parseHeadersObject(obj.optJSONObject("headers"))
        val directUrl = obj.optString("streamUrl")
            .ifBlank { obj.optString("videoUrl") }
            .ifBlank { obj.optString("url") }
            .ifBlank { obj.optString("stream") }

        val streams = parseStreamsArray(
            obj.optJSONArray("streams"),
            directUrl = directUrl,
            extension = extension,
            extraHeaders = itemHeaders
        )

        val subtitles = parseSubtitlesArray(obj.optJSONArray("subtitles"))

        val episodes = mutableListOf<EpisodeEntry>()
        val epArr = obj.optJSONArray("episodes")
        if (epArr != null) {
            for (i in 0 until epArr.length()) {
                val ep = epArr.optJSONObject(i) ?: continue
                val epUrl = ep.optString("streamUrl").ifBlank { ep.optString("url") }
                episodes.add(
                    EpisodeEntry(
                        id = ep.optString("id").ifBlank { "${id}_e${i + 1}" },
                        season = ep.optInt("season", 1),
                        episode = ep.optInt("episode", i + 1),
                        title = ep.optString("title").ifBlank { "Episode ${i + 1}" },
                        overview = ep.optString("overview").ifBlank { ep.optString("description") },
                        thumbnailUrl = ep.optString("thumbnail").ifBlank { backdrop.ifBlank { poster } },
                        streams = parseStreamsArray(ep.optJSONArray("streams"), epUrl, extension, itemHeaders)
                    )
                )
            }
        }

        val group = obj.optString("category")
            .ifBlank { obj.optString("group") }
            .ifBlank { fallbackGroup }
            .ifBlank { genres.firstOrNull() ?: extension.name }

        return MediaItemEntry(
            id = id,
            extensionId = extension.id,
            extensionName = extension.name,
            type = obj.optString("type", if (episodes.isNotEmpty()) "series" else "movie"),
            title = title,
            tagline = obj.optString("tagline"),
            overview = obj.optString("overview").ifBlank { obj.optString("description") },
            posterUrl = poster,
            backdropUrl = backdrop,
            year = year,
            rating = rating,
            duration = obj.optString("duration").ifBlank { obj.optString("runtime") },
            genres = genres,
            director = director,
            cast = cast,
            catalogGroup = group,
            streams = streams,
            episodes = episodes,
            subtitles = subtitles
        )
    }

    private fun parseStreamsArray(
        arr: JSONArray?,
        directUrl: String,
        extension: InstalledExtension,
        extraHeaders: Map<String, String> = extension.customHeaders
    ): List<StreamSource> {
        val result = mutableListOf<StreamSource>()
        if (directUrl.startsWith("http://", ignoreCase = true) || directUrl.startsWith("https://", ignoreCase = true)) {
            val hint = detectFormatHint(directUrl)
            result.add(
                StreamSource(
                    name = "${extension.name} Direct",
                    url = directUrl,
                    quality = hint.ifBlank { "HD" },
                    formatHint = hint,
                    headers = extraHeaders,
                    extensionName = extension.name
                )
            )
        }
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val s = arr.optJSONObject(i) ?: continue
                val url = s.optString("url").ifBlank { s.optString("streamUrl") }
                if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
                    continue
                }
                val hints = s.optJSONObject("behaviorHints")
                val proxyHeaders = hints?.optJSONObject("proxyHeaders")?.optJSONObject("request")
                val mergedHeaders = extraHeaders +
                    parseHeadersObject(s.optJSONObject("headers")) +
                    parseHeadersObject(proxyHeaders)
                val name = s.optString("name")
                    .ifBlank { s.optString("title") }
                    .ifBlank { s.optString("label") }
                    .ifBlank { "Source ${i + 1}" }
                val quality = s.optString("quality")
                    .ifBlank { extractQualityBadge(name + " " + s.optString("description")) }
                val subs = parseSubtitlesArray(s.optJSONArray("subtitles"))
                result.add(
                    StreamSource(
                        name = name,
                        url = url,
                        quality = quality,
                        formatHint = detectFormatHint(url),
                        headers = mergedHeaders,
                        subtitles = subs,
                        extensionName = extension.name
                    )
                )
            }
        }
        return result.distinctBy { it.url }
    }

    private fun parseSubtitlesArray(arr: JSONArray?): List<SubtitleTrack> {
        if (arr == null) return emptyList()
        val list = mutableListOf<SubtitleTrack>()
        for (i in 0 until arr.length()) {
            val s = arr.optJSONObject(i) ?: continue
            val url = s.optString("url")
            if (url.isBlank()) continue
            val lang = s.optString("lang").ifBlank { s.optString("language", "en") }
            val label = s.optString("label").ifBlank { lang.uppercase() }
            val mime = if (url.endsWith(".srt", ignoreCase = true)) {
                "application/x-subrip"
            } else {
                "text/vtt"
            }
            list.add(SubtitleTrack(label = label, language = lang, url = url, mimeType = mime))
        }
        return list
    }

    fun parseHeadersObject(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val map = mutableMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optString(k)
            if (v.isNotBlank()) map[k] = v
        }
        return map
    }

    fun detectFormatHint(url: String): String {
        val lower = url.lowercase()
        return when {
            lower.contains(".m3u8") -> "HLS"
            lower.contains(".mpd") -> "DASH"
            lower.contains(".mp4") -> "MP4"
            lower.contains(".mkv") -> "MKV"
            lower.contains(".webm") -> "WebM"
            else -> ""
        }
    }

    private fun extractQualityBadge(text: String): String {
        val upper = text.uppercase()
        return when {
            "2160" in upper || "4K" in upper -> "4K"
            "1080" in upper -> "1080p"
            "720" in upper -> "720p"
            "480" in upper -> "480p"
            else -> "Auto"
        }
    }

    // --- Persistence JSON Codecs ---

    fun encodeRepos(repos: List<ExtensionRepo>): String {
        val arr = JSONArray()
        repos.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("name", r.name)
                    put("url", r.url)
                    put("author", r.author)
                    put("description", r.description)
                    put("iconUrl", r.iconUrl)
                    put("lastSyncedEpochMs", r.lastSyncedEpochMs)
                    put("headers", JSONObject(r.customHeaders))
                }
            )
        }
        return arr.toString()
    }

    fun decodeRepos(raw: String): List<ExtensionRepo> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                ExtensionRepo(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    url = o.optString("url"),
                    author = o.optString("author"),
                    description = o.optString("description"),
                    iconUrl = o.optString("iconUrl"),
                    lastSyncedEpochMs = o.optLong("lastSyncedEpochMs"),
                    customHeaders = parseHeadersObject(o.optJSONObject("headers"))
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeExtensions(extensions: List<InstalledExtension>): String {
        val arr = JSONArray()
        extensions.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("repoId", e.repoId ?: "")
                    put("name", e.name)
                    put("version", e.version)
                    put("description", e.description)
                    put("iconUrl", e.iconUrl)
                    put("sourceUrl", e.sourceUrl)
                    put("rawPayload", e.rawPayload ?: "")
                    put("format", e.format.name)
                    put("enabled", e.enabled)
                    put("supportsMeta", e.supportsMeta)
                    put("supportsStream", e.supportsStream)
                    put("supportsSearch", e.supportsSearch)
                    put("headers", JSONObject(e.customHeaders))
                    put("catalogs", JSONArray().apply {
                        e.catalogs.forEach { c ->
                            put(
                                JSONObject().apply {
                                    put("type", c.type)
                                    put("id", c.id)
                                    put("name", c.name)
                                    put("supportsSearch", c.supportsSearch)
                                }
                            )
                        }
                    })
                }
            )
        }
        return arr.toString()
    }

    fun decodeExtensions(raw: String): List<InstalledExtension> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val catArr = o.optJSONArray("catalogs")
                val catalogs = mutableListOf<CatalogDef>()
                if (catArr != null) {
                    for (j in 0 until catArr.length()) {
                        val c = catArr.optJSONObject(j) ?: continue
                        catalogs.add(
                            CatalogDef(
                                type = c.optString("type", "movie"),
                                id = c.optString("id"),
                                name = c.optString("name"),
                                supportsSearch = c.optBoolean("supportsSearch", false)
                            )
                        )
                    }
                }
                val fmt = runCatching { ExtensionFormat.valueOf(o.optString("format")) }
                    .getOrDefault(ExtensionFormat.JSON_CATALOG)
                InstalledExtension(
                    id = o.optString("id"),
                    repoId = o.optString("repoId").ifBlank { null },
                    name = o.optString("name"),
                    version = o.optString("version", "1.0.0"),
                    description = o.optString("description"),
                    iconUrl = o.optString("iconUrl"),
                    sourceUrl = o.optString("sourceUrl"),
                    rawPayload = o.optString("rawPayload").ifBlank { null },
                    format = fmt,
                    enabled = o.optBoolean("enabled", true),
                    catalogs = catalogs,
                    supportsMeta = o.optBoolean("supportsMeta", false),
                    supportsStream = o.optBoolean("supportsStream", true),
                    supportsSearch = o.optBoolean("supportsSearch", true),
                    customHeaders = parseHeadersObject(o.optJSONObject("headers"))
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeMediaList(items: List<MediaItemEntry>): String {
        val arr = JSONArray()
        items.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("extensionId", m.extensionId)
                    put("extensionName", m.extensionName)
                    put("type", m.type)
                    put("title", m.title)
                    put("tagline", m.tagline)
                    put("overview", m.overview)
                    put("posterUrl", m.posterUrl)
                    put("backdropUrl", m.backdropUrl)
                    put("year", m.year)
                    put("rating", m.rating)
                    put("duration", m.duration)
                    put("genres", JSONArray(m.genres))
                    put("director", m.director)
                    put("cast", JSONArray(m.cast))
                    put("catalogGroup", m.catalogGroup)
                    put("streams", JSONArray().apply {
                        m.streams.forEach { s ->
                            put(
                                JSONObject().apply {
                                    put("name", s.name)
                                    put("url", s.url)
                                    put("quality", s.quality)
                                    put("formatHint", s.formatHint)
                                    put("extensionName", s.extensionName)
                                    put("headers", JSONObject(s.headers))
                                }
                            )
                        }
                    })
                }
            )
        }
        return arr.toString()
    }

    fun decodeMediaList(raw: String): List<MediaItemEntry> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val genres = mutableListOf<String>()
                o.optJSONArray("genres")?.let { g ->
                    for (j in 0 until g.length()) genres.add(g.optString(j))
                }
                val cast = mutableListOf<String>()
                o.optJSONArray("cast")?.let { c ->
                    for (j in 0 until c.length()) cast.add(c.optString(j))
                }
                val streams = mutableListOf<StreamSource>()
                o.optJSONArray("streams")?.let { sArr ->
                    for (j in 0 until sArr.length()) {
                        val s = sArr.optJSONObject(j) ?: continue
                        streams.add(
                            StreamSource(
                                name = s.optString("name"),
                                url = s.optString("url"),
                                quality = s.optString("quality", "Auto"),
                                formatHint = s.optString("formatHint"),
                                headers = parseHeadersObject(s.optJSONObject("headers")),
                                extensionName = s.optString("extensionName")
                            )
                        )
                    }
                }
                MediaItemEntry(
                    id = o.optString("id"),
                    extensionId = o.optString("extensionId"),
                    extensionName = o.optString("extensionName"),
                    type = o.optString("type", "movie"),
                    title = o.optString("title"),
                    tagline = o.optString("tagline"),
                    overview = o.optString("overview"),
                    posterUrl = o.optString("posterUrl"),
                    backdropUrl = o.optString("backdropUrl"),
                    year = o.optString("year"),
                    rating = o.optString("rating"),
                    duration = o.optString("duration"),
                    genres = genres,
                    director = o.optString("director"),
                    cast = cast,
                    catalogGroup = o.optString("catalogGroup"),
                    streams = streams
                )
            }
        }.getOrDefault(emptyList())
    }
}
