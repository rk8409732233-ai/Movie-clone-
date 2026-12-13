package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppTab
import com.example.ui.MovieUiState
import com.example.ui.MovieViewModel
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.screens.CinemaPlayerScreen
import com.example.ui.screens.ExtensionsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MovieDetailScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.MovieCloneTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            MovieCloneTheme {
                MovieCloneApp()
            }
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NavDestinations = listOf(
    NavDestination(
        tab = AppTab.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    NavDestination(
        tab = AppTab.SEARCH,
        labelRes = R.string.nav_search,
        selectedIcon = Icons.Rounded.Search,
        unselectedIcon = Icons.Outlined.Search,
        testTag = "nav_search"
    ),
    NavDestination(
        tab = AppTab.EXTENSIONS,
        labelRes = R.string.nav_extensions,
        selectedIcon = Icons.Rounded.Extension,
        unselectedIcon = Icons.Outlined.Extension,
        testTag = "nav_extensions"
    ),
    NavDestination(
        tab = AppTab.LIBRARY,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Rounded.Bookmark,
        unselectedIcon = Icons.Outlined.BookmarkBorder,
        testTag = "nav_library"
    )
)

@Composable
fun MovieCloneApp(
    viewModel: MovieViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        // Luminous Prism Backdrop behind all Liquid Glass surfaces
        LiquidGlassBackdrop()

        if (useNavigationRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = Color(0xAA0A0F1D),
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                ) {
                    NavDestinations.forEach { dest ->
                        val selected = uiState.selectedTab == dest.tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(dest.tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(dest.labelRes),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = Color(0xFF04141F),
                                selectedTextColor = LiquidCyan,
                                indicatorColor = LiquidCyan,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag(dest.testTag)
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    MainTabContent(uiState = uiState, viewModel = viewModel)
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                MainTabContent(uiState = uiState, viewModel = viewModel)

                // Floating Liquid Glass Navigation Dock respecting WindowInsets.navigationBars
                FloatingLiquidGlassDock(
                    selectedTab = uiState.selectedTab,
                    onSelectTab = viewModel::selectTab,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }

        // Full-screen Media Detail Overlay
        val detailMedia = uiState.detailMedia
        AnimatedVisibility(
            visible = detailMedia != null,
            enter = fadeIn() + slideInVertically { it / 8 },
            exit = fadeOut() + slideOutVertically { it / 8 }
        ) {
            if (detailMedia != null) {
                MovieDetailScreen(
                    media = detailMedia,
                    isLoadingMeta = uiState.isLoadingDetailMeta,
                    streams = uiState.resolvedDetailStreams,
                    isResolvingStreams = uiState.isResolvingDetailStreams,
                    watchedPositionMs = uiState.watchProgressMs[detailMedia.uniqueKey] ?: 0L,
                    isSaved = uiState.watchlist.any { it.uniqueKey == detailMedia.uniqueKey },
                    onBack = viewModel::closeMediaDetail,
                    onPlayStream = { streamIdx ->
                        viewModel.playMedia(detailMedia, episode = null, preferredStreamIndex = streamIdx)
                    },
                    onPlayEpisode = { episode ->
                        viewModel.playMedia(detailMedia, episode = episode)
                    },
                    onToggleWatchlist = { viewModel.toggleWatchlist(detailMedia) }
                )
            }
        }

        // Full-screen Real Media3 ExoPlayer Overlay
        val session = uiState.playbackSession
        AnimatedVisibility(
            visible = session != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            if (session != null) {
                CinemaPlayerScreen(
                    session = session,
                    initialPositionMs = uiState.watchProgressMs[session.playbackKey] ?: 0L,
                    okHttpClient = viewModel.extensionClient.httpClient,
                    onSelectStream = viewModel::selectPlaybackStream,
                    onSaveProgress = { posMs -> viewModel.saveWatchProgress(session.playbackKey, posMs) },
                    onClose = { finalPos -> viewModel.closePlayer(session.playbackKey, finalPos) }
                )
            }
        }
    }
}

@Composable
private fun FloatingLiquidGlassDock(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp),
        shape = RoundedCornerShape(34.dp),
        elevated = true,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            NavDestinations.forEach { dest ->
                val selected = selectedTab == dest.tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(26.dp))
                        .clickable { onSelectTab(dest.tab) }
                        .testTag(dest.testTag),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(26.dp),
                            accentTint = LiquidCyan
                        ) {}
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = stringResource(dest.labelRes),
                            tint = if (selected) LiquidCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(dest.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainTabContent(
    uiState: MovieUiState,
    viewModel: MovieViewModel
) {
    when (uiState.selectedTab) {
        AppTab.HOME -> HomeScreen(
            uiState = uiState,
            onSelectExtensionFilter = viewModel::selectExtensionFilter,
            onOpenMedia = viewModel::openMediaDetail,
            onPlayMedia = { viewModel.playMedia(it) },
            onToggleWatchlist = viewModel::toggleWatchlist,
            onSyncAll = viewModel::syncAllExtensions,
            onOpenExtensions = { viewModel.selectTab(AppTab.EXTENSIONS) }
        )

        AppTab.SEARCH -> SearchScreen(
            uiState = uiState,
            onQueryChange = viewModel::updateSearchQuery,
            onOpenMedia = viewModel::openMediaDetail,
            onPlayMedia = { viewModel.playMedia(it) },
            onToggleWatchlist = viewModel::toggleWatchlist,
            onOpenExtensions = { viewModel.selectTab(AppTab.EXTENSIONS) }
        )

        AppTab.EXTENSIONS -> ExtensionsScreen(
            uiState = uiState,
            onInstallUrl = viewModel::installFromUrl,
            onInstallRaw = viewModel::installFromRawText,
            onToggleExtension = viewModel::toggleExtensionEnabled,
            onSyncExtension = viewModel::syncSingleExtension,
            onUpdateHeaders = viewModel::updateExtensionHeaders,
            onRemoveExtension = viewModel::removeExtension,
            onSyncRepo = viewModel::syncRepo,
            onRemoveRepo = viewModel::removeRepo,
            onSyncAll = viewModel::syncAllExtensions,
            onClearMessages = viewModel::clearInstallMessages
        )

        AppTab.LIBRARY -> MyListScreen(
            uiState = uiState,
            onOpenMedia = viewModel::openMediaDetail,
            onPlayMedia = { viewModel.playMedia(it) },
            onRemoveWatchlist = viewModel::toggleWatchlist,
            onOpenHome = { viewModel.selectTab(AppTab.HOME) }
        )
    }
}
