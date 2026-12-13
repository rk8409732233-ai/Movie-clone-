package com.example.extension

enum class ExtensionFormat(val label: String) {
    STREMIO_ADDON("Stremio Addon"),
    JSON_CATALOG("JSON Catalog"),
    M3U_PLAYLIST("M3U Playlist"),
    REPO_INDEX("Repository")
}

data class CatalogDef(
    val type: String,
    val id: String,
    val name: String,
    val supportsSearch: Boolean = false
)

data class ExtensionRepo(
    val id: String,
    val name: String,
    val url: String,
    val author: String = "",
    val description: String = "",
    val iconUrl: String = "",
    val customHeaders: Map<String, String> = emptyMap(),
    val lastSyncedEpochMs: Long = 0L,
    val lastError: String? = null
)

data class InstalledExtension(
    val id: String,
    val repoId: String? = null,
    val name: String,
    val version: String = "1.0.0",
    val description: String = "",
    val iconUrl: String = "",
    val sourceUrl: String = "",
    val rawPayload: String? = null,
    val format: ExtensionFormat,
    val enabled: Boolean = true,
    val catalogs: List<CatalogDef> = emptyList(),
    val supportsMeta: Boolean = false,
    val supportsStream: Boolean = true,
    val supportsSearch: Boolean = true,
    val customHeaders: Map<String, String> = emptyMap(),
    val lastSyncedEpochMs: Long = 0L,
    val latencyMs: Long = 0L,
    val itemCount: Int = 0,
    val lastError: String? = null
) {
    val baseUrl: String
        get() = sourceUrl
            .removeSuffix("/manifest.json")
            .removeSuffix("manifest.json")
            .trimEnd('/')
}

data class SubtitleTrack(
    val label: String,
    val language: String = "en",
    val url: String,
    val mimeType: String = "text/vtt"
)

data class StreamSource(
    val name: String,
    val url: String,
    val quality: String = "Auto",
    val formatHint: String = "",
    val headers: Map<String, String> = emptyMap(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val extensionName: String = ""
)

data class EpisodeEntry(
    val id: String,
    val season: Int = 1,
    val episode: Int = 1,
    val title: String,
    val overview: String = "",
    val thumbnailUrl: String = "",
    val streams: List<StreamSource> = emptyList()
)

data class MediaItemEntry(
    val id: String,
    val extensionId: String,
    val extensionName: String,
    val type: String = "movie",
    val title: String,
    val tagline: String = "",
    val overview: String = "",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val year: String = "",
    val rating: String = "",
    val duration: String = "",
    val genres: List<String> = emptyList(),
    val director: String = "",
    val cast: List<String> = emptyList(),
    val catalogGroup: String = "Catalog",
    val streams: List<StreamSource> = emptyList(),
    val episodes: List<EpisodeEntry> = emptyList(),
    val subtitles: List<SubtitleTrack> = emptyList()
) {
    val uniqueKey: String get() = "$extensionId::$id"
    val effectiveBackdrop: String get() = backdropUrl.ifBlank { posterUrl }
}

data class ExtensionCatalogSection(
    val key: String,
    val extensionId: String,
    val extensionName: String,
    val title: String,
    val items: List<MediaItemEntry>
)

data class RepoInstallResult(
    val repo: ExtensionRepo?,
    val extensions: List<InstalledExtension>,
    val initialSections: List<ExtensionCatalogSection>
)
