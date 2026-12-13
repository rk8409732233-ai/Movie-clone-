package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.extension.ExtensionParser
import com.example.extension.ExtensionRepo
import com.example.extension.InstalledExtension
import com.example.extension.MediaItemEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.movieExtensionStore: DataStore<Preferences> by preferencesDataStore(name = "movie_clone_ext_store")

data class PersistedAppData(
    val repos: List<ExtensionRepo> = emptyList(),
    val extensions: List<InstalledExtension> = emptyList(),
    val watchlist: List<MediaItemEntry> = emptyList(),
    val watchProgressMs: Map<String, Long> = emptyMap()
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val REPOS_JSON = stringPreferencesKey("installed_repos_json")
        val EXTENSIONS_JSON = stringPreferencesKey("installed_extensions_json")
        val WATCHLIST_JSON = stringPreferencesKey("watchlist_items_json")
        val WATCH_PROGRESS_MS = stringPreferencesKey("watch_progress_ms_map")
    }

    val persistedDataFlow: Flow<PersistedAppData> = context.movieExtensionStore.data.map { prefs ->
        PersistedAppData(
            repos = ExtensionParser.decodeRepos(prefs[Keys.REPOS_JSON].orEmpty()),
            extensions = ExtensionParser.decodeExtensions(prefs[Keys.EXTENSIONS_JSON].orEmpty()),
            watchlist = ExtensionParser.decodeMediaList(prefs[Keys.WATCHLIST_JSON].orEmpty()),
            watchProgressMs = decodeProgressMap(prefs[Keys.WATCH_PROGRESS_MS].orEmpty())
        )
    }

    suspend fun saveReposAndExtensions(
        repos: List<ExtensionRepo>,
        extensions: List<InstalledExtension>
    ) {
        context.movieExtensionStore.edit { prefs ->
            prefs[Keys.REPOS_JSON] = ExtensionParser.encodeRepos(repos)
            prefs[Keys.EXTENSIONS_JSON] = ExtensionParser.encodeExtensions(extensions)
        }
    }

    suspend fun toggleWatchlistItem(item: MediaItemEntry) {
        context.movieExtensionStore.edit { prefs ->
            val current = ExtensionParser.decodeMediaList(prefs[Keys.WATCHLIST_JSON].orEmpty()).toMutableList()
            val existingIdx = current.indexOfFirst { it.uniqueKey == item.uniqueKey }
            if (existingIdx >= 0) {
                current.removeAt(existingIdx)
            } else {
                current.add(0, item)
            }
            prefs[Keys.WATCHLIST_JSON] = ExtensionParser.encodeMediaList(current)
        }
    }

    suspend fun saveWatchProgressMs(mediaKey: String, positionMs: Long) {
        context.movieExtensionStore.edit { prefs ->
            val map = decodeProgressMap(prefs[Keys.WATCH_PROGRESS_MS].orEmpty()).toMutableMap()
            if (positionMs < 3_000L) {
                map.remove(mediaKey)
            } else {
                map[mediaKey] = positionMs
            }
            prefs[Keys.WATCH_PROGRESS_MS] = encodeProgressMap(map)
        }
    }

    private fun encodeProgressMap(map: Map<String, Long>): String {
        return map.entries.joinToString("||") { "${it.key}==${it.value}" }
    }

    private fun decodeProgressMap(raw: String): Map<String, Long> {
        if (raw.isBlank()) return emptyMap()
        return raw.split("||")
            .mapNotNull { entry ->
                val parts = entry.split("==")
                if (parts.size == 2) {
                    val value = parts[1].toLongOrNull()
                    if (value != null) parts[0] to value else null
                } else {
                    null
                }
            }
            .toMap()
    }
}
