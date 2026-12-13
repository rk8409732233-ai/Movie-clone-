package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.UserPreferencesRepository
import com.example.extension.EpisodeEntry
import com.example.extension.ExtensionCatalogSection
import com.example.extension.ExtensionClient
import com.example.extension.ExtensionRepo
import com.example.extension.InstalledExtension
import com.example.extension.MediaItemEntry
import com.example.extension.StreamSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab {
    HOME,
    SEARCH,
    EXTENSIONS,
    LIBRARY
}

data class PlaybackSession(
    val mediaItem: MediaItemEntry,
    val episode: EpisodeEntry? = null,
    val streams: List<StreamSource> = emptyList(),
    val activeStreamIndex: Int = 0,
    val isResolvingStreams: Boolean = false,
    val errorMessage: String? = null
) {
    val activeStream: StreamSource? get() = streams.getOrNull(activeStreamIndex)
    val playbackKey: String get() = episode?.let { "${mediaItem.uniqueKey}::${it.id}" } ?: mediaItem.uniqueKey
    val displayTitle: String
        get() = if (episode != null) {
            "${mediaItem.title} • S${episode.season}E${episode.episode}"
        } else {
            mediaItem.title
        }
}

data class MovieUiState(
    val selectedTab: AppTab = AppTab.HOME,
    val selectedExtensionFilterId: String? = null,
    val repos: List<ExtensionRepo> = emptyList(),
    val extensions: List<InstalledExtension> = emptyList(),
    val catalogSections: List<ExtensionCatalogSection> = emptyList(),
    val watchlist: List<MediaItemEntry> = emptyList(),
    val watchProgressMs: Map<String, Long> = emptyMap(),
    val isSyncing: Boolean = false,
    val isInstalling: Boolean = false,
    val installStatusMessage: String? = null,
    val installErrorMessage: String? = null,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchResults: List<MediaItemEntry> = emptyList(),
    val detailMedia: MediaItemEntry? = null,
    val isLoadingDetailMeta: Boolean = false,
    val resolvedDetailStreams: List<StreamSource> = emptyList(),
    val isResolvingDetailStreams: Boolean = false,
    val playbackSession: PlaybackSession? = null
) {
    val enabledExtensions: List<InstalledExtension>
        get() = extensions.filter { it.enabled }

    val allLoadedItems: List<MediaItemEntry>
        get() = catalogSections.flatMap { it.items }.distinctBy { it.uniqueKey }

    val filteredSections: List<ExtensionCatalogSection>
        get() = if (selectedExtensionFilterId == null) {
            catalogSections
        } else {
            catalogSections.filter { it.extensionId == selectedExtensionFilterId }
        }

    val heroItems: List<MediaItemEntry>
        get() = filteredSections
            .flatMap { it.items }
            .distinctBy { it.uniqueKey }
            .take(5)

    val continueWatchingItems: List<Pair<MediaItemEntry, Long>>
        get() {
            val lookup = (allLoadedItems + watchlist).associateBy { it.uniqueKey }
            return watchProgressMs.entries
                .mapNotNull { (key, posMs) ->
                    val baseKey = key.substringBefore("::ep_").let { k ->
                        if (lookup.containsKey(k)) k else key.split("::").take(2).joinToString("::")
                    }
                    val item = lookup[key] ?: lookup[baseKey]
                    if (item != null && posMs >= 3_000L) item to posMs else null
                }
                .distinctBy { it.first.uniqueKey }
        }
}

class MovieViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesRepository = UserPreferencesRepository(application.applicationContext)
    val extensionClient = ExtensionClient()

    private val _uiState = MutableStateFlow(MovieUiState())
    val uiState: StateFlow<MovieUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            val initial = preferencesRepository.persistedDataFlow.first()
            _uiState.update {
                it.copy(
                    repos = initial.repos,
                    extensions = initial.extensions,
                    watchlist = initial.watchlist,
                    watchProgressMs = initial.watchProgressMs
                )
            }
            if (initial.extensions.any { it.enabled }) {
                syncAllExtensions()
            }
        }

        // Keep watchlist & progress reactive
        viewModelScope.launch {
            preferencesRepository.persistedDataFlow.collect { persisted ->
                _uiState.update {
                    it.copy(
                        watchlist = persisted.watchlist,
                        watchProgressMs = persisted.watchProgressMs
                    )
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab, detailMedia = null) }
    }

    fun selectExtensionFilter(extensionId: String?) {
        _uiState.update { it.copy(selectedExtensionFilterId = extensionId) }
    }

    fun clearInstallMessages() {
        _uiState.update { it.copy(installErrorMessage = null, installStatusMessage = null) }
    }

    fun installFromUrl(url: String, customHeaders: Map<String, String>) {
        if (url.isBlank()) {
            _uiState.update { it.copy(installErrorMessage = "Please enter a valid repository or extension URL.") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(isInstalling = true, installErrorMessage = null, installStatusMessage = null)
            }
            runCatching {
                extensionClient.installFromUrl(url, customHeaders)
            }.onSuccess { result ->
                applyInstallResult(result)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isInstalling = false,
                        installErrorMessage = err.message ?: "Failed to fetch repository or extension."
                    )
                }
            }
        }
    }

    fun installFromRawText(name: String, rawText: String, customHeaders: Map<String, String>) {
        if (rawText.isBlank()) {
            _uiState.update { it.copy(installErrorMessage = "Please paste valid JSON or M3U playlist content.") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(isInstalling = true, installErrorMessage = null, installStatusMessage = null)
            }
            runCatching {
                extensionClient.installFromRawPayload(name, rawText, customHeaders)
            }.onSuccess { result ->
                applyInstallResult(result)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isInstalling = false,
                        installErrorMessage = err.message ?: "Could not parse JSON or M3U content."
                    )
                }
            }
        }
    }

    private suspend fun applyInstallResult(result: com.example.extension.RepoInstallResult) {
        val current = _uiState.value
        val updatedRepos = if (result.repo != null) {
            (current.repos.filterNot { it.id == result.repo.id } + result.repo)
        } else {
            current.repos
        }

        val incomingIds = result.extensions.map { it.id }.toSet()
        val updatedExtensions = current.extensions.filterNot { it.id in incomingIds } + result.extensions

        val updatedSections = current.catalogSections.filterNot { it.extensionId in incomingIds } +
            result.initialSections

        preferencesRepository.saveReposAndExtensions(updatedRepos, updatedExtensions)

        val itemTotal = result.initialSections.sumOf { it.items.size }
        val statusMsg = buildString {
            if (result.repo != null) {
                append("Added repo \"${result.repo.name}\" with ${result.extensions.size} extension(s)")
            } else {
                append("Installed ${result.extensions.size} extension(s)")
            }
            if (itemTotal > 0) append(" • $itemTotal titles loaded")
        }

        _uiState.update {
            it.copy(
                repos = updatedRepos,
                extensions = updatedExtensions,
                catalogSections = updatedSections,
                isInstalling = false,
                installErrorMessage = null,
                installStatusMessage = statusMsg
            )
        }
    }

    fun toggleExtensionEnabled(extensionId: String) {
        viewModelScope.launch {
            val updated = _uiState.value.extensions.map { ext ->
                if (ext.id == extensionId) ext.copy(enabled = !ext.enabled) else ext
            }
            preferencesRepository.saveReposAndExtensions(_uiState.value.repos, updated)
            val target = updated.find { it.id == extensionId }
            if (target != null && !target.enabled) {
                _uiState.update { state ->
                    state.copy(
                        extensions = updated,
                        catalogSections = state.catalogSections.filterNot { it.extensionId == extensionId },
                        selectedExtensionFilterId = if (state.selectedExtensionFilterId == extensionId) {
                            null
                        } else {
                            state.selectedExtensionFilterId
                        }
                    )
                }
            } else {
                _uiState.update { it.copy(extensions = updated) }
                if (target != null) syncSingleExtension(target.id)
            }
        }
    }

    fun updateExtensionHeaders(extensionId: String, headers: Map<String, String>) {
        viewModelScope.launch {
            val updated = _uiState.value.extensions.map { ext ->
                if (ext.id == extensionId) ext.copy(customHeaders = headers) else ext
            }
            preferencesRepository.saveReposAndExtensions(_uiState.value.repos, updated)
            _uiState.update { it.copy(extensions = updated) }
            syncSingleExtension(extensionId)
        }
    }

    fun removeExtension(extensionId: String) {
        viewModelScope.launch {
            val updatedExtensions = _uiState.value.extensions.filterNot { it.id == extensionId }
            preferencesRepository.saveReposAndExtensions(_uiState.value.repos, updatedExtensions)
            _uiState.update { state ->
                state.copy(
                    extensions = updatedExtensions,
                    catalogSections = state.catalogSections.filterNot { it.extensionId == extensionId },
                    selectedExtensionFilterId = if (state.selectedExtensionFilterId == extensionId) {
                        null
                    } else {
                        state.selectedExtensionFilterId
                    }
                )
            }
        }
    }

    fun removeRepo(repoId: String) {
        viewModelScope.launch {
            val removedExtIds = _uiState.value.extensions.filter { it.repoId == repoId }.map { it.id }.toSet()
            val updatedRepos = _uiState.value.repos.filterNot { it.id == repoId }
            val updatedExtensions = _uiState.value.extensions.filterNot { it.repoId == repoId }
            preferencesRepository.saveReposAndExtensions(updatedRepos, updatedExtensions)
            _uiState.update { state ->
                state.copy(
                    repos = updatedRepos,
                    extensions = updatedExtensions,
                    catalogSections = state.catalogSections.filterNot { it.extensionId in removedExtIds }
                )
            }
        }
    }

    fun syncRepo(repo: ExtensionRepo) {
        if (repo.url.isNotBlank()) {
            installFromUrl(repo.url, repo.customHeaders)
        } else {
            syncAllExtensions()
        }
    }

    fun syncSingleExtension(extensionId: String) {
        viewModelScope.launch {
            val ext = _uiState.value.extensions.find { it.id == extensionId } ?: return@launch
            _uiState.update { it.copy(isSyncing = true) }
            val (updatedExt, sections) = extensionClient.syncExtensionCatalog(ext)
            val allExt = _uiState.value.extensions.map { if (it.id == extensionId) updatedExt else it }
            val allSections = _uiState.value.catalogSections.filterNot { it.extensionId == extensionId } + sections
            preferencesRepository.saveReposAndExtensions(_uiState.value.repos, allExt)
            _uiState.update {
                it.copy(
                    extensions = allExt,
                    catalogSections = allSections,
                    isSyncing = false
                )
            }
        }
    }

    fun syncAllExtensions() {
        viewModelScope.launch {
            val currentExts = _uiState.value.extensions
            if (currentExts.isEmpty()) return@launch
            _uiState.update { it.copy(isSyncing = true) }

            val results = coroutineScope {
                currentExts.map { ext ->
                    async {
                        if (ext.enabled) {
                            extensionClient.syncExtensionCatalog(ext)
                        } else {
                            ext to emptyList()
                        }
                    }
                }.awaitAll()
            }

            val updatedExts = results.map { it.first }
            val updatedSections = results.flatMap { it.second }
            preferencesRepository.saveReposAndExtensions(_uiState.value.repos, updatedExts)
            _uiState.update {
                it.copy(
                    extensions = updatedExts,
                    catalogSections = updatedSections,
                    isSyncing = false
                )
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true) }
            delay(250L)
            val results = extensionClient.searchAcrossExtensions(
                extensions = _uiState.value.extensions,
                loadedItems = _uiState.value.allLoadedItems,
                query = query
            )
            _uiState.update { it.copy(searchResults = results, isSearching = false) }
        }
    }

    fun openMediaDetail(item: MediaItemEntry) {
        _uiState.update {
            it.copy(
                detailMedia = item,
                isLoadingDetailMeta = true,
                resolvedDetailStreams = item.streams,
                isResolvingDetailStreams = true
            )
        }
        viewModelScope.launch {
            val activeExts = _uiState.value.extensions
            val enriched = extensionClient.fetchFullMeta(item, activeExts)
            _uiState.update { state ->
                if (state.detailMedia?.uniqueKey == item.uniqueKey) {
                    state.copy(detailMedia = enriched, isLoadingDetailMeta = false)
                } else {
                    state
                }
            }
            val streams = extensionClient.resolveStreams(enriched, episode = null, extensions = activeExts)
            _uiState.update { state ->
                if (state.detailMedia?.uniqueKey == item.uniqueKey) {
                    state.copy(
                        resolvedDetailStreams = streams,
                        isResolvingDetailStreams = false
                    )
                } else {
                    state
                }
            }
        }
    }

    fun closeMediaDetail() {
        _uiState.update {
            it.copy(
                detailMedia = null,
                isLoadingDetailMeta = false,
                resolvedDetailStreams = emptyList(),
                isResolvingDetailStreams = false
            )
        }
    }

    fun playMedia(item: MediaItemEntry, episode: EpisodeEntry? = null, preferredStreamIndex: Int = 0) {
        val initialStreams = buildList {
            if (episode != null) addAll(episode.streams)
            if (_uiState.value.detailMedia?.uniqueKey == item.uniqueKey && episode == null) {
                addAll(_uiState.value.resolvedDetailStreams)
            }
            addAll(item.streams)
        }.distinctBy { it.url }

        _uiState.update {
            it.copy(
                playbackSession = PlaybackSession(
                    mediaItem = item,
                    episode = episode,
                    streams = initialStreams,
                    activeStreamIndex = preferredStreamIndex.coerceIn(0, (initialStreams.size - 1).coerceAtLeast(0)),
                    isResolvingStreams = initialStreams.isEmpty()
                )
            )
        }

        // Resolve additional stream providers in parallel
        viewModelScope.launch {
            val resolved = extensionClient.resolveStreams(item, episode, _uiState.value.extensions)
            _uiState.update { state ->
                val session = state.playbackSession ?: return@update state
                if (session.mediaItem.uniqueKey != item.uniqueKey || session.episode?.id != episode?.id) {
                    return@update state
                }
                val merged = (session.streams + resolved).distinctBy { it.url }
                state.copy(
                    playbackSession = session.copy(
                        streams = merged,
                        isResolvingStreams = false,
                        errorMessage = if (merged.isEmpty()) {
                            "No playable streams returned by your active extensions for this title."
                        } else {
                            null
                        }
                    )
                )
            }
        }
    }

    fun selectPlaybackStream(index: Int) {
        _uiState.update { state ->
            val session = state.playbackSession ?: return@update state
            if (index !in session.streams.indices) return@update state
            state.copy(
                playbackSession = session.copy(
                    activeStreamIndex = index,
                    errorMessage = null
                )
            )
        }
    }

    fun saveWatchProgress(playbackKey: String, positionMs: Long) {
        viewModelScope.launch {
            preferencesRepository.saveWatchProgressMs(playbackKey, positionMs)
        }
    }

    fun closePlayer(playbackKey: String, finalPositionMs: Long) {
        viewModelScope.launch {
            preferencesRepository.saveWatchProgressMs(playbackKey, finalPositionMs)
        }
        _uiState.update { it.copy(playbackSession = null) }
    }

    fun toggleWatchlist(item: MediaItemEntry) {
        viewModelScope.launch {
            preferencesRepository.toggleWatchlistItem(item)
        }
    }
}
