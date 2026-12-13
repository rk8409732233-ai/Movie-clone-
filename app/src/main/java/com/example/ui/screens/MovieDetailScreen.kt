package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.extension.EpisodeEntry
import com.example.extension.MediaItemEntry
import com.example.extension.StreamSource
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.PosterFallbackArtwork
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.LiquidViolet
import com.example.ui.theme.MatchEmerald
import com.example.ui.theme.ObsidianCanvas

@Composable
fun MovieDetailScreen(
    media: MediaItemEntry,
    isLoadingMeta: Boolean,
    streams: List<StreamSource>,
    isResolvingStreams: Boolean,
    watchedPositionMs: Long,
    isSaved: Boolean,
    onBack: () -> Unit,
    onPlayStream: (Int) -> Unit,
    onPlayEpisode: (EpisodeEntry) -> Unit,
    onToggleWatchlist: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("movie_detail_screen")
    ) {
        LiquidGlassBackdrop()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 36.dp)
        ) {
            // Backdrop Hero
            item(key = "detail_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    if (media.effectiveBackdrop.isNotBlank()) {
                        SubcomposeAsyncImage(
                            model = media.effectiveBackdrop,
                            contentDescription = media.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            error = { PosterFallbackArtwork(title = media.title) },
                            loading = { PosterFallbackArtwork(title = media.title) }
                        )
                    } else {
                        PosterFallbackArtwork(title = media.title)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to ObsidianCanvas.copy(alpha = 0.65f),
                                    0.35f to Color.Transparent,
                                    0.78f to ObsidianCanvas.copy(alpha = 0.85f),
                                    1.0f to ObsidianCanvas
                                )
                            )
                    )

                    LiquidGlassSurface(
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .size(48.dp)
                            .testTag("detail_back_button"),
                        shape = CircleShape,
                        elevated = true,
                        onClick = onBack
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = Color.White
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(10.dp),
                            accentTint = LiquidCyan,
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = media.extensionName.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = LiquidCyan
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = media.title,
                            style = MaterialTheme.typography.displayLarge,
                            color = Color.White
                        )
                    }
                }
            }

            // Metadata & Primary Controls
            item(key = "detail_controls") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (media.rating.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = AntiqueGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = media.rating,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (media.year.isNotBlank()) {
                            Text(
                                text = media.year,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (media.duration.isNotBlank()) {
                            Text(
                                text = media.duration,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = media.type.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }

                    if (media.genres.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            media.genres.take(4).forEach { genre ->
                                LiquidGlassSurface(
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = genre,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onPlayStream(0) },
                            modifier = Modifier
                                .weight(1.3f)
                                .height(52.dp)
                                .testTag("detail_play_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = ObsidianCanvas
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            val label = if (watchedPositionMs >= 5_000L) {
                                "${stringResource(R.string.action_resume)} • ${watchedPositionMs / 60_000L}m"
                            } else {
                                stringResource(R.string.action_play)
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        LiquidGlassSurface(
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("detail_watchlist_button"),
                            shape = RoundedCornerShape(16.dp),
                            elevated = true,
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
                                    tint = if (isSaved) MatchEmerald else Color.White
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(if (isSaved) R.string.action_saved else R.string.action_watchlist),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSaved) MatchEmerald else Color.White
                                )
                            }
                        }
                    }

                    if (isLoadingMeta) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = LiquidCyan
                            )
                            Text(
                                text = "Fetching full metadata from extension…",
                                style = MaterialTheme.typography.labelMedium,
                                color = LiquidCyan
                            )
                        }
                    }

                    if (media.overview.isNotBlank()) {
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Text(
                                text = media.overview,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    if (media.director.isNotBlank() || media.cast.isNotEmpty()) {
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (media.director.isNotBlank()) {
                                    Text(
                                        text = "Director: ${media.director}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                                if (media.cast.isNotEmpty()) {
                                    Text(
                                        text = "Cast: ${media.cast.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Available Extension Streams Section
            item(key = "streams_header") {
                Spacer(modifier = Modifier.height(22.dp))
                SectionHeader(
                    title = "Extension Streams",
                    subtitle = if (isResolvingStreams) "Resolving…" else "${streams.size} source(s)"
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (isResolvingStreams && streams.isEmpty()) {
                item(key = "streams_loading") {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = LiquidCyan
                            )
                            Text(
                                text = "Querying active extensions for playable streams…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            } else if (streams.isEmpty()) {
                item(key = "streams_empty") {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Text(
                            text = if (media.episodes.isNotEmpty()) {
                                "Select an episode below to resolve and play its extension streams."
                            } else {
                                "No direct streams found yet. Add a stream provider extension (such as a Stremio stream addon or JSON feed with stream URLs)."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                itemsIndexed(streams, key = { idx, s -> "${idx}_${s.url}" }) { index, stream ->
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 5.dp)
                            .testTag("stream_source_$index"),
                        shape = RoundedCornerShape(18.dp),
                        elevated = index == 0,
                        accentTint = if (index == 0) LiquidCyan else Color.Transparent,
                        onClick = { onPlayStream(index) },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassSurface(
                                modifier = Modifier.size(42.dp),
                                shape = CircleShape,
                                accentTint = LiquidCyan
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play ${stream.name}",
                                        tint = Color.White
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stream.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOfNotNull(
                                        stream.quality.takeIf { it.isNotBlank() },
                                        stream.formatHint.takeIf { it.isNotBlank() },
                                        stream.extensionName.takeIf { it.isNotBlank() }
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LiquidCyan
                                )
                            }
                        }
                    }
                }
            }

            // Episodes List (for Series extensions)
            if (media.episodes.isNotEmpty()) {
                item(key = "episodes_header") {
                    Spacer(modifier = Modifier.height(22.dp))
                    SectionHeader(
                        title = "Episodes",
                        subtitle = "${media.episodes.size} total"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
                items(media.episodes, key = { it.id }) { ep ->
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 5.dp)
                            .testTag("episode_${ep.id}"),
                        shape = RoundedCornerShape(18.dp),
                        onClick = { onPlayEpisode(ep) },
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(96.dp)
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                if (ep.thumbnailUrl.isNotBlank()) {
                                    SubcomposeAsyncImage(
                                        model = ep.thumbnailUrl,
                                        contentDescription = ep.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                        error = { PosterFallbackArtwork(title = ep.title) }
                                    )
                                } else {
                                    PosterFallbackArtwork(title = ep.title)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "S${ep.season} E${ep.episode} • ${ep.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (ep.overview.isNotBlank()) {
                                    Text(
                                        text = ep.overview,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.VideoLibrary,
                                contentDescription = "Play episode",
                                tint = LiquidViolet,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
