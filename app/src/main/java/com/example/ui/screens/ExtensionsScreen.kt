package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.extension.ExtensionRepo
import com.example.extension.InstalledExtension
import com.example.ui.MovieUiState
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.LiquidViolet
import com.example.ui.theme.MatchEmerald
import com.example.ui.theme.MidnightSurface

@Composable
fun ExtensionsScreen(
    uiState: MovieUiState,
    onInstallUrl: (String, Map<String, String>) -> Unit,
    onInstallRaw: (String, String, Map<String, String>) -> Unit,
    onToggleExtension: (String) -> Unit,
    onSyncExtension: (String) -> Unit,
    onUpdateHeaders: (String, Map<String, String>) -> Unit,
    onRemoveExtension: (String) -> Unit,
    onSyncRepo: (ExtensionRepo) -> Unit,
    onRemoveRepo: (String) -> Unit,
    onSyncAll: () -> Unit,
    onClearMessages: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showSchemaDialog by remember { mutableStateOf(false) }
    var editingHeadersExtension by remember { mutableStateOf<InstalledExtension?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("extensions_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Stats Card
        item(key = "ext_header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "EXTENSIONS",
                        style = MaterialTheme.typography.displayMedium,
                        color = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidGlassSurface(
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("open_schema_guide_button"),
                            shape = CircleShape,
                            onClick = { showSchemaDialog = true }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = Icons.Rounded.Code,
                                    contentDescription = stringResource(R.string.action_schema_guide),
                                    tint = LiquidCyan
                                )
                            }
                        }
                        LiquidGlassSurface(
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("sync_all_extensions_button"),
                            shape = CircleShape,
                            onClick = onSyncAll
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                if (uiState.isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = LiquidCyan
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.action_sync_all),
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Liquid Glass Engine Status Dashboard
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    elevated = true,
                    accentTint = LiquidCyan,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            EngineStatItem(label = "Repos", value = uiState.repos.size.toString())
                            EngineStatItem(
                                label = "Active",
                                value = "${uiState.enabledExtensions.size}/${uiState.extensions.size}"
                            )
                            EngineStatItem(label = "Titles", value = uiState.allLoadedItems.size.toString())
                        }

                        Button(
                            onClick = {
                                onClearMessages()
                                showAddDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("add_repo_extension_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LiquidCyan,
                                contentColor = Color(0xFF04141F)
                            )
                        ) {
                            Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_add_repo),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Install Feedback Banner
        if (uiState.isInstalling) {
            item(key = "installing_banner") {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    accentTint = LiquidCyan,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = LiquidCyan
                        )
                        Text(
                            text = "Fetching manifest & syncing catalogs…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                    }
                }
            }
        }

        uiState.installStatusMessage?.let { msg ->
            item(key = "status_banner") {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    accentTint = MatchEmerald,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MatchEmerald
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        uiState.installErrorMessage?.let { err ->
            item(key = "error_banner") {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    accentTint = CinemaCrimson,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = CinemaCrimson
                        )
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Installed Repositories Section
        if (uiState.repos.isNotEmpty()) {
            item(key = "repos_header") {
                SectionHeader(
                    title = "Repositories",
                    subtitle = "${uiState.repos.size} connected",
                    modifier = Modifier.padding(horizontal = 0.dp)
                )
            }
            items(uiState.repos, key = { "repo_${it.id}" }) { repo ->
                RepoCard(
                    repo = repo,
                    extCount = uiState.extensions.count { it.repoId == repo.id },
                    onSync = { onSyncRepo(repo) },
                    onDelete = { onRemoveRepo(repo.id) }
                )
            }
        }

        // Installed Extensions Section
        item(key = "extensions_list_header") {
            SectionHeader(
                title = "Installed Extensions",
                subtitle = "JSON • Stremio • M3U8",
                modifier = Modifier.padding(horizontal = 0.dp)
            )
        }

        if (uiState.extensions.isEmpty()) {
            item(key = "empty_extensions_info") {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Everything Ready for Your Repo",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "• Multi-extension Repo Index (repo.json)\n• Stremio Addon Protocol (manifest.json, catalog, meta, stream)\n• Direct JSON Catalogs (movies/items with streams & subtitles)\n• M3U / M3U8 Playlists with custom User-Agent & Referer headers\n• Real ExoPlayer HLS / DASH / MP4 playback engine",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = { showSchemaDialog = true },
                            modifier = Modifier.testTag("empty_view_schema_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null,
                                tint = LiquidCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "View & Copy Repo JSON Templates",
                                color = LiquidCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else {
            items(uiState.extensions, key = { it.id }) { ext ->
                ExtensionCard(
                    extension = ext,
                    onToggle = { onToggleExtension(ext.id) },
                    onSync = { onSyncExtension(ext.id) },
                    onEditHeaders = { editingHeadersExtension = ext },
                    onDelete = { onRemoveExtension(ext.id) }
                )
            }
        }
    }

    if (showAddDialog) {
        AddRepoOrExtensionDialog(
            onDismiss = { showAddDialog = false },
            onSubmitUrl = { url, headers ->
                showAddDialog = false
                onInstallUrl(url, headers)
            },
            onSubmitRaw = { name, raw, headers ->
                showAddDialog = false
                onInstallRaw(name, raw, headers)
            }
        )
    }

    if (showSchemaDialog) {
        RepoSchemaGuideDialog(onDismiss = { showSchemaDialog = false })
    }

    editingHeadersExtension?.let { target ->
        EditHeadersDialog(
            extension = target,
            onDismiss = { editingHeadersExtension = null },
            onSave = { headers ->
                onUpdateHeaders(target.id, headers)
                editingHeadersExtension = null
            }
        )
    }
}

@Composable
private fun EngineStatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RepoCard(
    repo: ExtensionRepo,
    extCount: Int,
    onSync: () -> Unit,
    onDelete: () -> Unit
) {
    LiquidGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("repo_card_${repo.id}"),
        shape = RoundedCornerShape(20.dp),
        accentTint = LiquidViolet,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidGlassSurface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(14.dp),
                accentTint = LiquidViolet
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = LiquidViolet
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = repo.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = "$extCount extension(s)" + if (repo.author.isNotBlank()) " • by ${repo.author}" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (repo.url.isNotBlank()) {
                    Text(
                        text = repo.url,
                        style = MaterialTheme.typography.labelSmall,
                        color = LiquidCyan,
                        maxLines = 1
                    )
                }
            }
            IconButton(onClick = onSync, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Sync ${repo.name}",
                    tint = Color.White
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete ${repo.name}",
                    tint = CinemaCrimson
                )
            }
        }
    }
}

@Composable
private fun ExtensionCard(
    extension: InstalledExtension,
    onToggle: () -> Unit,
    onSync: () -> Unit,
    onEditHeaders: () -> Unit,
    onDelete: () -> Unit
) {
    LiquidGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("extension_card_${extension.id}"),
        shape = RoundedCornerShape(22.dp),
        elevated = extension.enabled,
        accentTint = if (extension.lastError != null) CinemaCrimson else Color.Transparent,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassSurface(
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    accentTint = if (extension.enabled) LiquidCyan else Color.Transparent
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Rounded.Extension,
                            contentDescription = null,
                            tint = if (extension.enabled) LiquidCyan else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = extension.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = extension.format.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = LiquidCyan
                        )
                        Text(
                            text = "v${extension.version}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (extension.latencyMs > 0L) {
                            Text(
                                text = "${extension.latencyMs}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = MatchEmerald
                            )
                        }
                    }
                }
                Switch(
                    checked = extension.enabled,
                    onCheckedChange = { onToggle() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = LiquidCyan
                    ),
                    modifier = Modifier.testTag("toggle_ext_${extension.id}")
                )
            }

            if (extension.description.isNotBlank()) {
                Text(
                    text = extension.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (extension.lastError != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = CinemaCrimson,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = extension.lastError,
                        style = MaterialTheme.typography.labelSmall,
                        color = CinemaCrimson
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${extension.itemCount} items",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                    if (extension.customHeaders.isNotEmpty()) {
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(10.dp),
                            accentTint = LiquidViolet,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${extension.customHeaders.size} headers",
                                style = MaterialTheme.typography.labelSmall,
                                color = LiquidViolet
                            )
                        }
                    }
                }

                Row {
                    IconButton(onClick = onEditHeaders, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Edit Headers",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onSync, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sync ${extension.name}",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove ${extension.name}",
                            tint = CinemaCrimson
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddRepoOrExtensionDialog(
    onDismiss: () -> Unit,
    onSubmitUrl: (String, Map<String, String>) -> Unit,
    onSubmitRaw: (String, String, Map<String, String>) -> Unit
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = URL, 1 = Paste JSON/M3U
    var urlInput by remember { mutableStateOf("") }
    var rawName by remember { mutableStateOf("") }
    var rawPayload by remember { mutableStateOf("") }
    var userAgent by remember { mutableStateOf("") }
    var referer by remember { mutableStateOf("") }
    var authHeader by remember { mutableStateOf("") }
    var showHeaders by remember { mutableStateOf(false) }

    fun collectHeaders(): Map<String, String> = buildMap {
        if (userAgent.isNotBlank()) put("User-Agent", userAgent.trim())
        if (referer.isNotBlank()) put("Referer", referer.trim())
        if (authHeader.isNotBlank()) put("Authorization", authHeader.trim())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSurface,
        shape = RoundedCornerShape(26.dp),
        title = {
            Text(
                text = "Add Repository or Extension",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = LiquidCyan,
                            activeContentColor = Color(0xFF04141F)
                        )
                    ) {
                        Text("URL", style = MaterialTheme.typography.labelLarge)
                    }
                    SegmentedButton(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = LiquidCyan,
                            activeContentColor = Color(0xFF04141F)
                        )
                    ) {
                        Text("Paste JSON/M3U", style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (mode == 0) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Repo / Manifest / M3U8 URL") },
                        placeholder = { Text("https://example.com/repo.json or manifest.json") },
                        leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, tint = LiquidCyan) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("repo_url_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LiquidCyan,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    Text(
                        text = "Supports repo.json, Stremio manifest.json (https:// or stremio://), JSON catalogs, and .m3u/.m3u8 playlists.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    OutlinedTextField(
                        value = rawName,
                        onValueChange = { rawName = it },
                        label = { Text("Extension Name") },
                        placeholder = { Text("My Custom Catalog") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LiquidCyan,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    OutlinedTextField(
                        value = rawPayload,
                        onValueChange = { rawPayload = it },
                        label = { Text("Paste JSON or #EXTM3U") },
                        minLines = 5,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("raw_payload_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LiquidCyan,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                }

                TextButton(onClick = { showHeaders = !showHeaders }) {
                    Icon(
                        imageVector = Icons.Rounded.Http,
                        contentDescription = null,
                        tint = LiquidCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showHeaders) "Hide Custom HTTP Headers" else "Custom HTTP Headers (Optional)",
                        color = LiquidCyan
                    )
                }

                if (showHeaders) {
                    OutlinedTextField(
                        value = userAgent,
                        onValueChange = { userAgent = it },
                        label = { Text("User-Agent") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = referer,
                        onValueChange = { referer = it },
                        label = { Text("Referer") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = authHeader,
                        onValueChange = { authHeader = it },
                        label = { Text("Authorization (Bearer ...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val headers = collectHeaders()
                    if (mode == 0) {
                        onSubmitUrl(urlInput, headers)
                    } else {
                        onSubmitRaw(rawName, rawPayload, headers)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LiquidCyan,
                    contentColor = Color(0xFF04141F)
                ),
                modifier = Modifier.testTag("confirm_install_repo_button")
            ) {
                Text("Install", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun EditHeadersDialog(
    extension: InstalledExtension,
    onDismiss: () -> Unit,
    onSave: (Map<String, String>) -> Unit
) {
    var userAgent by remember { mutableStateOf(extension.customHeaders["User-Agent"].orEmpty()) }
    var referer by remember { mutableStateOf(extension.customHeaders["Referer"].orEmpty()) }
    var auth by remember { mutableStateOf(extension.customHeaders["Authorization"].orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSurface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("HTTP Headers • ${extension.name}", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = userAgent,
                    onValueChange = { userAgent = it },
                    label = { Text("User-Agent") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = referer,
                    onValueChange = { referer = it },
                    label = { Text("Referer") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = auth,
                    onValueChange = { auth = it },
                    label = { Text("Authorization") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val map = buildMap {
                        if (userAgent.isNotBlank()) put("User-Agent", userAgent.trim())
                        if (referer.isNotBlank()) put("Referer", referer.trim())
                        if (auth.isNotBlank()) put("Authorization", auth.trim())
                    }
                    onSave(map)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LiquidCyan,
                    contentColor = Color(0xFF04141F)
                )
            ) {
                Text("Save & Sync", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun RepoSchemaGuideDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var copiedLabel by remember { mutableStateOf<String?>(null) }

    val repoTemplate = """
{
  "id": "my-movie-repo",
  "name": "My Cinema Repo",
  "author": "YourName",
  "extensions": [
    {
      "name": "Stremio Addon",
      "manifestUrl": "https://your-addon.example/manifest.json"
    },
    {
      "name": "Direct JSON Feed",
      "url": "https://your-host.example/movies.json",
      "headers": {
        "Referer": "https://your-host.example/"
      }
    }
  ]
}
    """.trimIndent()

    val catalogTemplate = """
{
  "id": "my-json-ext",
  "name": "Custom VOD",
  "items": [
    {
      "id": "movie_1",
      "title": "Movie Title",
      "year": "2026",
      "rating": "8.5",
      "poster": "https://host/poster.jpg",
      "backdrop": "https://host/banner.jpg",
      "overview": "Plot summary...",
      "genres": ["Action", "Sci-Fi"],
      "streams": [
        {
          "name": "Server 1080p",
          "quality": "1080p",
          "url": "https://host/video.m3u8",
          "headers": { "Referer": "https://host/" },
          "subtitles": [
            { "label": "English", "lang": "en", "url": "https://host/en.vtt" }
          ]
        }
      ]
    }
  ]
}
    """.trimIndent()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSurface,
        shape = RoundedCornerShape(26.dp),
        title = {
            Text(
                text = "Supported Repo & Extension Schemas",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "1. Repository Index (repo.json)",
                    style = MaterialTheme.typography.titleSmall,
                    color = LiquidCyan
                )
                SchemaCodeBox(
                    code = repoTemplate,
                    copied = copiedLabel == "repo",
                    onCopy = {
                        copyTextToClipboard(context, "repo.json", repoTemplate)
                        copiedLabel = "repo"
                    }
                )

                Text(
                    text = "2. Direct JSON Catalog (movies.json)",
                    style = MaterialTheme.typography.titleSmall,
                    color = LiquidCyan
                )
                SchemaCodeBox(
                    code = catalogTemplate,
                    copied = copiedLabel == "catalog",
                    onCopy = {
                        copyTextToClipboard(context, "movies.json", catalogTemplate)
                        copiedLabel = "catalog"
                    }
                )

                Text(
                    text = "3. Also Supports Stremio Addons (/manifest.json, /catalog, /meta, /stream) and #EXTM3U / .m3u8 playlists with #EXTVLCOPT headers.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LiquidCyan,
                    contentColor = Color(0xFF04141F)
                )
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun SchemaCodeBox(
    code: String,
    copied: Boolean,
    onCopy: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF070A12))
            .padding(10.dp)
    ) {
        Text(
            text = code,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            color = Color(0xFFD5E4F7)
        )
        Spacer(modifier = Modifier.height(6.dp))
        TextButton(onClick = onCopy, modifier = Modifier.align(Alignment.End)) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = null,
                tint = if (copied) MatchEmerald else LiquidCyan,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = if (copied) "Copied!" else "Copy Template",
                color = if (copied) MatchEmerald else LiquidCyan
            )
        }
    }
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
