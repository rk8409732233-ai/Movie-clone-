package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalMovies
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.extension.MediaItemEntry
import com.example.ui.MovieUiState
import com.example.ui.components.GlassContinueWatchingCard
import com.example.ui.components.GlassMediaPosterCard
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.PosterFallbackArtwork
import com.example.ui.components.SectionHeader
import com.example.ui.theme.DisplayCinemaFont
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.LiquidViolet
import com.example.ui.theme.MatchEmerald
import com.example.ui.theme.ObsidianCanvas

@Composable
fun HomeScreen(
    uiState: MovieUiState,
    onSelectExtensionFilter: (String?) -> Unit,
    onOpenMedia: (MediaItemEntry) -> Unit,
    onPlayMedia: (MediaItemEntry) -> Unit,
    onToggleWatchlist: (MediaItemEntry) -> Unit,
    onSyncAll: () -> Unit,
    onOpenExtensions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val heroes = uiState.heroItems
    var heroIndex by rememberSaveable { mutableIntStateOf(0) }

    if (uiState.extensions.isEmpty() || (uiState.catalogSections.isEmpty() && !uiState.isSyncing)) {
        EmptyExtensionsHome(
            hasInstalledExtensions = uiState.extensions.isNotEmpty(),
            onOpenExtensions = onOpenExtensions,
            onSyncAll = onSyncAll,
            modifier = modifier
        )
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_feed_list"),
        contentPadding = PaddingValues(bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Hero Spotlight (or Top Liquid Glass Bar when syncing)
        if (heroes.isNotEmpty()) {
            val activeHero = heroes[heroIndex % heroes.size]
            val isSaved = uiState.watchlist.any { it.uniqueKey == activeHero.uniqueKey }
            item(key = "liquid_hero") {
                LiquidHeroSection(
                    item = activeHero,
                    heroCount = heroes.size,
                    activeIndex = heroIndex % heroes.size,
                    isSaved = isSaved,
                    isSyncing = uiState.isSyncing,
                    onSelectIndex = { heroIndex = it },
                    onPlay = { onPlayMedia(activeHero) },
                    onToggleWatchlist = { onToggleWatchlist(activeHero) },
                    onInfo = { onOpenMedia(activeHero) },
                    onSyncAll = onSyncAll
                )
            }
        } else {
            item(key = "syncing_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    BrandPillHeader()
                    if (uiState.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = LiquidCyan
                        )
                    }
                }
            }
        }

        // Extension Filter Pills
        if (uiState.enabledExtensions.size > 1) {
            item(key = "extension_filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "all_ext") {
                        GlassFilterPill(
                            label = "All Sources (${uiState.enabledExtensions.size})",
                            selected = uiState.selectedExtensionFilterId == null,
                            onClick = { onSelectExtensionFilter(null) }
                        )
                    }
                    items(uiState.enabledExtensions, key = { it.id }) { ext ->
                        GlassFilterPill(
                            label = ext.name,
                            selected = uiState.selectedExtensionFilterId == ext.id,
                            onClick = { onSelectExtensionFilter(ext.id) }
                        )
                    }
                }
            }
        }

        // Continue Watching Row
        if (uiState.continueWatchingItems.isNotEmpty()) {
            item(key = "continue_watching") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = "Continue Watching", subtitle = "Resume")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.continueWatchingItems, key = { it.first.uniqueKey }) { (item, posMs) ->
                            GlassContinueWatchingCard(
                                item = item,
                                positionMs = posMs,
                                onPlayClick = { onPlayMedia(item) },
                                onInfoClick = { onOpenMedia(item) }
                            )
                        }
                    }
                }
            }
        }

        // Dynamic Catalog Rows from Enabled Extensions
        items(uiState.filteredSections, key = { it.key }) { section ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = section.title,
                    subtitle = section.extensionName
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(section.items, key = { "${section.key}_${it.uniqueKey}" }) { item ->
                        GlassMediaPosterCard(
                            item = item,
                            onClick = { onOpenMedia(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyExtensionsHome(
    hasInstalledExtensions: Boolean,
    onOpenExtensions: () -> Unit,
    onSyncAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .padding(bottom = 96.dp)
    ) {
        BrandPillHeader(modifier = Modifier.align(Alignment.TopStart))

        LiquidGlassSurface(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            elevated = true,
            accentTint = LiquidCyan,
            contentPadding = PaddingValues(24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LiquidGlassSurface(
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                    elevated = true,
                    accentTint = LiquidViolet
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Rounded.Extension,
                            contentDescription = null,
                            tint = LiquidCyan,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Text(
                    text = if (hasInstalledExtensions) {
                        "No Active Catalogs"
                    } else {
                        stringResource(R.string.home_no_extensions_title)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = if (hasInstalledExtensions) {
                        "Your extensions are installed, but no catalog items were returned yet. Enable or sync your extensions to load live streams."
                    } else {
                        stringResource(R.string.home_no_extensions_subtitle)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                // Supported formats showcase pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    listOf("repo.json", "Stremio", "JSON", "M3U8").forEach { tag ->
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = LiquidCyan
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onOpenExtensions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("home_connect_extension_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LiquidCyan,
                        contentColor = Color(0xFF04141F)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_add_repo),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (hasInstalledExtensions) {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("home_empty_sync_button"),
                        shape = RoundedCornerShape(16.dp),
                        onClick = onSyncAll
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_sync_all),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidHeroSection(
    item: MediaItemEntry,
    heroCount: Int,
    activeIndex: Int,
    isSaved: Boolean,
    isSyncing: Boolean,
    onSelectIndex: (Int) -> Unit,
    onPlay: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onInfo: () -> Unit,
    onSyncAll: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(460.dp)
            .testTag("featured_hero_banner")
    ) {
        AnimatedContent(
            targetState = item,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "liquid_hero_anim"
        ) { target ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (target.effectiveBackdrop.isNotBlank()) {
                    SubcomposeAsyncImage(
                        model = target.effectiveBackdrop,
                        contentDescription = target.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        error = { PosterFallbackArtwork(title = target.title) },
                        loading = { PosterFallbackArtwork(title = target.title) }
                    )
                } else {
                    PosterFallbackArtwork(title = target.title)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to ObsidianCanvas.copy(alpha = 0.68f),
                                0.30f to Color.Transparent,
                                0.65f to ObsidianCanvas.copy(alpha = 0.55f),
                                1.0f to ObsidianCanvas
                            )
                        )
                )
            }
        }

        // Top Liquid Glass Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            BrandPillHeader()

            LiquidGlassSurface(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_sync_button"),
                shape = CircleShape,
                elevated = true,
                onClick = onSyncAll
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    if (isSyncing) {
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

        // Bottom Liquid Glass Hero Info Panel
        LiquidGlassSurface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(26.dp),
            elevated = true,
            contentPadding = PaddingValues(18.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(10.dp),
                        accentTint = LiquidCyan,
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = item.extensionName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = LiquidCyan
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(heroCount) { idx ->
                            val selected = idx == activeIndex
                            Box(
                                modifier = Modifier
                                    .height(7.dp)
                                    .width(if (selected) 22.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) LiquidCyan else Color.White.copy(alpha = 0.35f))
                                    .clickable { onSelectIndex(idx) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.displayMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val metaText = listOfNotNull(
                    item.year.takeIf { it.isNotBlank() },
                    item.rating.takeIf { it.isNotBlank() }?.let { "★ $it" },
                    item.genres.take(2).joinToString(" • ").takeIf { it.isNotBlank() }
                ).joinToString("  •  ")

                if (metaText.isNotBlank()) {
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onPlay,
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .testTag("hero_play_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = ObsidianCanvas
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_play),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    LiquidGlassSurface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hero_watchlist_button"),
                        shape = RoundedCornerShape(14.dp),
                        accentTint = if (isSaved) MatchEmerald else Color.Transparent,
                        onClick = onToggleWatchlist
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = null,
                                tint = if (isSaved) MatchEmerald else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(if (isSaved) R.string.action_saved else R.string.action_watchlist),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSaved) MatchEmerald else Color.White
                            )
                        }
                    }

                    LiquidGlassSurface(
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("hero_info_button"),
                        shape = RoundedCornerShape(14.dp),
                        onClick = onInfo
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "Details for ${item.title}",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrandPillHeader(modifier: Modifier = Modifier) {
    LiquidGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        elevated = true,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.LocalMovies,
                contentDescription = null,
                tint = LiquidCyan,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "MOVIE CLONE",
                fontFamily = DisplayCinemaFont,
                fontSize = 22.sp,
                letterSpacing = 1.8.sp,
                color = Color.White
            )
        }
    }
}

@Composable
private fun GlassFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    LiquidGlassSurface(
        modifier = Modifier.height(40.dp),
        shape = RoundedCornerShape(16.dp),
        elevated = selected,
        accentTint = if (selected) LiquidCyan else Color.Transparent,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}
