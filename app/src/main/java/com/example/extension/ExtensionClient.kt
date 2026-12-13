package com.example.extension

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

class ExtensionClient {

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private suspend fun fetchString(
        url: String,
        headers: Map<String, String> = emptyMap()
    ): Pair<String, Long> = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", headers["User-Agent"] ?: "MovieClone/1.0 (Android; ExtensionEngine)")
            .header("Accept", "application/json, application/x-mpegURL, text/plain, */*")
        headers.forEach { (k, v) ->
            if (!k.equals("User-Agent", ignoreCase = true) && v.isNotBlank()) {
                reqBuilder.header(k, v)
            }
        }
        httpClient.newCall(reqBuilder.build()).execute().use { response ->
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}: ${response.message.ifBlank { "Request failed" }}")
            }
            val body = response.body?.string() ?: ""
            body to latency
        }
    }

    /**
     * Auto-detects and installs a Repository Index (repo.json), Stremio Addon (manifest.json),
     * direct JSON Movie Catalog, or M3U/M3U8 Playlist from a remote URL.
     */
    suspend fun installFromUrl(
        rawInputUrl: String,
        customHeaders: Map<String, String> = emptyMap()
    ): RepoInstallResult = withContext(Dispatchers.IO) {
        val normalizedUrl = normalizeUrl(rawInputUrl)
        val (body, latency) = try {
            fetchString(normalizedUrl, customHeaders)
        } catch (firstErr: Exception) {
            // If user entered a Stremio addon root URL without /manifest.json, try appending it
            if (!normalizedUrl.endsWith(".json", ignoreCase = true) &&
                !normalizedUrl.endsWith(".m3u", ignoreCase = true) &&
                !normalizedUrl.endsWith(".m3u8", ignoreCase = true)
            ) {
                fetchString("${normalizedUrl.trimEnd('/')}/manifest.json", customHeaders)
            } else {
                throw firstErr
            }
        }
        parseInstalledPayload(
            sourceUrl = normalizedUrl,
            payload = body,
            latencyMs = latency,
            customHeaders = customHeaders,
            isRawInline = false,
            nameHint = deriveNameFromUrl(normalizedUrl)
        )
    }

    /**
     * Installs directly from pasted JSON (repo.json, manifest.json, catalog.json) or M3U8 text.
     */
    suspend fun installFromRawPayload(
        nameHint: String,
        rawText: String,
        customHeaders: Map<String, String> = emptyMap()
    ): RepoInstallResult = withContext(Dispatchers.IO) {
        parseInstalledPayload(
            sourceUrl = "",
            payload = rawText.trim(),
            latencyMs = 1L,
            customHeaders = customHeaders,
            isRawInline = true,
            nameHint = nameHint.ifBlank { "Custom Extension" }
        )
    }

    private suspend fun parseInstalledPayload(
        sourceUrl: String,
        payload: String,
        latencyMs: Long,
        customHeaders: Map<String, String>,
        isRawInline: Boolean,
        nameHint: String
    ): RepoInstallResult {
        val trimmed = payload.trim()
        require(trimmed.isNotBlank()) { "Response body was empty." }

        // 1. M3U / M3U8 Playlist
        if (trimmed.startsWith("#EXTM3U", ignoreCase = true) || trimmed.contains("#EXTINF:", ignoreCase = true)) {
            val ext = InstalledExtension(
                id = "m3u_${UUID.randomUUID().toString().take(8)}",
                name = nameHint,
                version = "1.0",
                description = "M3U/M3U8 Streaming Playlist Extension",
                sourceUrl = sourceUrl,
                rawPayload = if (isRawInline) trimmed else null,
                format = ExtensionFormat.M3U_PLAYLIST,
                enabled = true,
                supportsStream = true,
                supportsSearch = true,
                customHeaders = customHeaders,
                lastSyncedEpochMs = System.currentTimeMillis(),
                latencyMs = latencyMs
            )
            val items = ExtensionParser.parseM3uPlaylist(trimmed, ext)
            val sections = groupItemsToSections(ext, items)
            return RepoInstallResult(
                repo = null,
                extensions = listOf(ext.copy(itemCount = items.size)),
                initialSections = sections
            )
        }

        // 2. JSON array -> Direct JSON Catalog
        if (trimmed.startsWith("[")) {
            val ext = InstalledExtension(
                id = "json_${UUID.randomUUID().toString().take(8)}",
                name = nameHint,
                version = "1.0",
                description = "Direct JSON Catalog Extension",
                sourceUrl = sourceUrl,
                rawPayload = if (isRawInline) trimmed else null,
                format = ExtensionFormat.JSON_CATALOG,
                enabled = true,
                supportsStream = true,
                supportsSearch = true,
                customHeaders = customHeaders,
                lastSyncedEpochMs = System.currentTimeMillis(),
                latencyMs = latencyMs
            )
            val items = ExtensionParser.parseJsonCatalogItems(trimmed, ext)
            val sections = groupItemsToSections(ext, items)
            return RepoInstallResult(
                repo = null,
                extensions = listOf(ext.copy(itemCount = items.size)),
                initialSections = sections
            )
        }

        // 3. JSON Object -> Detect Repo Index vs Stremio Manifest vs JSON Catalog
        val root = JSONObject(trimmed)

        // 3A. Repository Index (contains extensions / addons / plugins / providers array)
        val repoList = root.optJSONArray("extensions")
            ?: root.optJSONArray("addons")
            ?: root.optJSONArray("plugins")
            ?: root.optJSONArray("providers")

        if (repoList != null && repoList.length() > 0) {
            val repoId = root.optString("id").ifBlank { "repo_${UUID.randomUUID().toString().take(8)}" }
            val repoHeaders = ExtensionParser.parseHeadersObject(root.optJSONObject("headers")) + customHeaders
            val repo = ExtensionRepo(
                id = repoId,
                name = root.optString("name").ifBlank { nameHint },
                url = sourceUrl,
                author = root.optString("author", ""),
                description = root.optString("description", "Extension Repository"),
                iconUrl = root.optString("icon").ifBlank { root.optString("logo") },
                customHeaders = repoHeaders,
                lastSyncedEpochMs = System.currentTimeMillis()
            )
            val installedExtensions = mutableListOf<InstalledExtension>()
            val allSections = mutableListOf<ExtensionCatalogSection>()

            for (i in 0 until repoList.length()) {
                val entry = repoList.opt(i)
                when (entry) {
                    is String -> {
                        // Remote URL listed inside repo.json
                        runCatching {
                            val sub = installFromUrl(entry, repoHeaders)
                            installedExtensions.addAll(sub.extensions.map { it.copy(repoId = repoId) })
                            allSections.addAll(sub.initialSections)
                        }
                    }
                    is JSONObject -> {
                        val remoteUrl = entry.optString("manifestUrl")
                            .ifBlank { entry.optString("url") }
                            .ifBlank { entry.optString("sourceUrl") }
                        val entryHeaders = repoHeaders + ExtensionParser.parseHeadersObject(entry.optJSONObject("headers"))
                        if (remoteUrl.isNotBlank() && !entry.has("items") && !entry.has("movies")) {
                            runCatching {
                                val sub = installFromUrl(remoteUrl, entryHeaders)
                                installedExtensions.addAll(sub.extensions.map { it.copy(repoId = repoId) })
                                allSections.addAll(sub.initialSections)
                            }.onFailure { err ->
                                installedExtensions.add(
                                    InstalledExtension(
                                        id = entry.optString("id").ifBlank { "ext_${repoId}_$i" },
                                        repoId = repoId,
                                        name = entry.optString("name").ifBlank { "Extension ${i + 1}" },
                                        version = entry.optString("version", "1.0"),
                                        description = entry.optString("description"),
                                        iconUrl = entry.optString("icon").ifBlank { entry.optString("logo") },
                                        sourceUrl = remoteUrl,
                                        format = ExtensionFormat.JSON_CATALOG,
                                        enabled = true,
                                        customHeaders = entryHeaders,
                                        lastError = err.message
                                    )
                                )
                            }
                        } else {
                            // Inline extension inside repo.json
                            val inlineResult = parseInstalledPayload(
                                sourceUrl = remoteUrl,
                                payload = entry.toString(),
                                latencyMs = latencyMs,
                                customHeaders = entryHeaders,
                                isRawInline = remoteUrl.isBlank(),
                                nameHint = entry.optString("name").ifBlank { "Extension ${i + 1}" }
                            )
                            installedExtensions.addAll(inlineResult.extensions.map { it.copy(repoId = repoId) })
                            allSections.addAll(inlineResult.initialSections)
                        }
                    }
                }
            }

            return RepoInstallResult(
                repo = repo,
                extensions = installedExtensions,
                initialSections = allSections
            )
        }

        // 3B. Stremio Addon Manifest (has resources or catalogs + name/id)
        if (root.has("resources") || root.has("catalogs")) {
            val stremioExt = ExtensionParser.parseStremioManifest(
                rawJson = trimmed,
                sourceUrl = sourceUrl,
                repoId = null,
                customHeaders = customHeaders
            ).copy(latencyMs = latencyMs)
            val (updatedExt, sections) = syncExtensionCatalog(stremioExt)
            return RepoInstallResult(
                repo = null,
                extensions = listOf(updatedExt),
                initialSections = sections
            )
        }

        // 3C. Standard JSON Catalog Object (items / movies / catalog / metas / data)
        val mergedHeaders = ExtensionParser.parseHeadersObject(root.optJSONObject("headers")) + customHeaders
        val jsonExt = InstalledExtension(
            id = root.optString("id").ifBlank { "json_${UUID.randomUUID().toString().take(8)}" },
            name = root.optString("name").ifBlank { nameHint },
            version = root.optString("version", "1.0"),
            description = root.optString("description", "JSON Movie Catalog Extension"),
            iconUrl = root.optString("icon").ifBlank { root.optString("logo") },
            sourceUrl = sourceUrl,
            rawPayload = if (isRawInline) trimmed else null,
            format = ExtensionFormat.JSON_CATALOG,
            enabled = true,
            supportsStream = true,
            supportsSearch = true,
            customHeaders = mergedHeaders,
            lastSyncedEpochMs = System.currentTimeMillis(),
            latencyMs = latencyMs
        )
        val items = ExtensionParser.parseJsonCatalogItems(trimmed, jsonExt)
        val sections = groupItemsToSections(jsonExt, items)
        return RepoInstallResult(
            repo = null,
            extensions = listOf(jsonExt.copy(itemCount = items.size)),
            initialSections = sections
        )
    }

    suspend fun syncExtensionCatalog(
        extension: InstalledExtension
    ): Pair<InstalledExtension, List<ExtensionCatalogSection>> = withContext(Dispatchers.IO) {
        if (!extension.enabled) return@withContext extension to emptyList()
        val start = System.currentTimeMillis()
        try {
            when (extension.format) {
                ExtensionFormat.STREMIO_ADDON -> {
                    val base = extension.baseUrl
                    if (base.isBlank() || extension.catalogs.isEmpty()) {
                        return@withContext extension.copy(
                            lastSyncedEpochMs = System.currentTimeMillis(),
                            lastError = null
                        ) to emptyList()
                    }
                    val sections = coroutineScope {
                        extension.catalogs.take(4).map { cat ->
                            async {
                                runCatching {
                                    val url = "$base/catalog/${cat.type}/${cat.id}.json"
                                    val (body, _) = fetchString(url, extension.customHeaders)
                                    val items = ExtensionParser.parseJsonCatalogItems(body, extension)
                                        .map { it.copy(catalogGroup = cat.name) }
                                    if (items.isNotEmpty()) {
                                        ExtensionCatalogSection(
                                            key = "${extension.id}_${cat.type}_${cat.id}",
                                            extensionId = extension.id,
                                            extensionName = extension.name,
                                            title = cat.name,
                                            items = items
                                        )
                                    } else {
                                        null
                                    }
                                }.getOrNull()
                            }
                        }.awaitAll().filterNotNull()
                    }
                    val count = sections.sumOf { it.items.size }
                    extension.copy(
                        itemCount = count,
                        lastSyncedEpochMs = System.currentTimeMillis(),
                        latencyMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
                        lastError = null
                    ) to sections
                }

                ExtensionFormat.JSON_CATALOG -> {
                    val (body, latency) = if (!extension.rawPayload.isNullOrBlank()) {
                        extension.rawPayload to 1L
                    } else {
                        fetchString(extension.sourceUrl, extension.customHeaders)
                    }
                    val items = ExtensionParser.parseJsonCatalogItems(body, extension)
                    val sections = groupItemsToSections(extension, items)
                    extension.copy(
                        itemCount = items.size,
                        lastSyncedEpochMs = System.currentTimeMillis(),
                        latencyMs = latency,
                        lastError = null
                    ) to sections
                }

                ExtensionFormat.M3U_PLAYLIST -> {
                    val (body, latency) = if (!extension.rawPayload.isNullOrBlank()) {
                        extension.rawPayload to 1L
                    } else {
                        fetchString(extension.sourceUrl, extension.customHeaders)
                    }
                    val items = ExtensionParser.parseM3uPlaylist(body, extension)
                    val sections = groupItemsToSections(extension, items)
                    extension.copy(
                        itemCount = items.size,
                        lastSyncedEpochMs = System.currentTimeMillis(),
                        latencyMs = latency,
                        lastError = null
                    ) to sections
                }

                ExtensionFormat.REPO_INDEX -> extension to emptyList()
            }
        } catch (e: Exception) {
            extension.copy(
                lastSyncedEpochMs = System.currentTimeMillis(),
                lastError = e.message ?: "Sync failed"
            ) to emptyList()
        }
    }

    suspend fun searchAcrossExtensions(
        extensions: List<InstalledExtension>,
        loadedItems: List<MediaItemEntry>,
        query: String
    ): List<MediaItemEntry> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext emptyList()
        val lower = q.lowercase()

        val localMatches = loadedItems.filter { item ->
            item.title.lowercase().contains(lower) ||
                item.overview.lowercase().contains(lower) ||
                item.genres.any { it.lowercase().contains(lower) } ||
                item.director.lowercase().contains(lower) ||
                item.cast.any { it.lowercase().contains(lower) } ||
                item.extensionName.lowercase().contains(lower)
        }

        val encoded = URLEncoder.encode(q, "UTF-8").replace("+", "%20")
        val remoteMatches = coroutineScope {
            extensions
                .filter { it.enabled && it.format == ExtensionFormat.STREMIO_ADDON && it.baseUrl.isNotBlank() }
                .flatMap { ext ->
                    ext.catalogs.filter { it.supportsSearch }.take(2).map { cat ->
                        async {
                            runCatching {
                                val url = "${ext.baseUrl}/catalog/${cat.type}/${cat.id}/search=$encoded.json"
                                val (body, _) = fetchString(url, ext.customHeaders)
                                ExtensionParser.parseJsonCatalogItems(body, ext)
                            }.getOrDefault(emptyList())
                        }
                    }
                }
                .awaitAll()
                .flatten()
        }

        (localMatches + remoteMatches).distinctBy { it.uniqueKey }
    }

    suspend fun fetchFullMeta(
        item: MediaItemEntry,
        extensions: List<InstalledExtension>
    ): MediaItemEntry = withContext(Dispatchers.IO) {
        val ownerExt = extensions.find { it.id == item.extensionId && it.enabled }
        val metaCandidates = buildList {
            if (ownerExt != null && ownerExt.supportsMeta && ownerExt.format == ExtensionFormat.STREMIO_ADDON) {
                add(ownerExt)
            }
            extensions.filter {
                it.enabled && it.supportsMeta && it.format == ExtensionFormat.STREMIO_ADDON && it.id != ownerExt?.id
            }.forEach { add(it) }
        }
        for (ext in metaCandidates) {
            val base = ext.baseUrl
            if (base.isBlank()) continue
            val resolved = runCatching {
                val url = "$base/meta/${item.type}/${URLEncoder.encode(item.id, "UTF-8")}.json"
                val (body, _) = fetchString(url, ext.customHeaders)
                ExtensionParser.parseStremioMeta(body, item, ext)
            }.getOrNull()
            if (resolved != null) return@withContext resolved
        }
        item
    }

    suspend fun resolveStreams(
        item: MediaItemEntry,
        episode: EpisodeEntry?,
        extensions: List<InstalledExtension>
    ): List<StreamSource> = withContext(Dispatchers.IO) {
        val inlineStreams = buildList {
            if (episode != null) addAll(episode.streams)
            addAll(item.streams)
        }

        val targetId = episode?.id ?: item.id
        val streamAddons = extensions.filter {
            it.enabled && it.supportsStream && it.format == ExtensionFormat.STREMIO_ADDON && it.baseUrl.isNotBlank()
        }

        val remoteStreams = coroutineScope {
            streamAddons.map { ext ->
                async {
                    runCatching {
                        val url = "${ext.baseUrl}/stream/${item.type}/${URLEncoder.encode(targetId, "UTF-8")}.json"
                        val (body, _) = fetchString(url, ext.customHeaders)
                        ExtensionParser.parseStremioStreams(body, ext)
                    }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten()
        }

        (inlineStreams + remoteStreams).distinctBy { it.url }
    }

    private fun groupItemsToSections(
        extension: InstalledExtension,
        items: List<MediaItemEntry>
    ): List<ExtensionCatalogSection> {
        if (items.isEmpty()) return emptyList()
        val grouped = items.groupBy { it.catalogGroup.ifBlank { extension.name } }
        return if (grouped.size <= 1) {
            listOf(
                ExtensionCatalogSection(
                    key = "${extension.id}_main",
                    extensionId = extension.id,
                    extensionName = extension.name,
                    title = extension.name,
                    items = items
                )
            )
        } else {
            grouped.entries.take(8).map { (groupTitle, groupItems) ->
                ExtensionCatalogSection(
                    key = "${extension.id}_${groupTitle.hashCode()}",
                    extensionId = extension.id,
                    extensionName = extension.name,
                    title = groupTitle,
                    items = groupItems
                )
            }
        }
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        return when {
            trimmed.startsWith("stremio://", ignoreCase = true) ->
                "https://" + trimmed.removePrefix("stremio://")
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            else -> "https://$trimmed"
        }
    }

    private fun deriveNameFromUrl(url: String): String {
        val cleaned = url.substringAfter("://").substringBefore("?")
        val last = cleaned.substringAfterLast("/").substringBefore(".")
        val host = cleaned.substringBefore("/")
        return (if (last.isNotBlank() && last != "manifest" && last != "repo") last else host)
            .replace("-", " ")
            .replace("_", " ")
            .replaceFirstChar { it.uppercase() }
    }
}
