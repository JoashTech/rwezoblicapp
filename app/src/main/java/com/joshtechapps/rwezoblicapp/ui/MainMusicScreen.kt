package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rwezoblic.ui.components.MiniPlayerBar
import com.example.ui.components.MusicNoteBadge
import com.example.ui.components.NowPlayingSheet
import com.example.ui.components.SubHeaderBar
import com.example.ui.components.TabsRow
import com.example.ui.components.TopHeaderBar
import com.example.ui.dialogs.CreatePlaylistDialog
import com.example.ui.dialogs.SongOptionsDialog
import com.example.ui.dialogs.SortDialog
import com.example.ui.dialogs.VipDialog
import com.example.ui.screens.AlbumsScreen
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SongsScreen
import com.example.ui.screens.VideosScreen
import com.example.ui.theme.LightGreenHeader
import com.example.ui.theme.PinkAccent
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MusicViewModel
import kotlinx.coroutines.launch

@Composable
fun MainMusicScreen(
    viewModel: MusicViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val playerState by viewModel.playerState.collectAsState()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val shareApp = {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_SUBJECT,
                "Rwezoblic Music Player"
            )
            putExtra(
                Intent.EXTRA_TEXT,
                "Check out Rwezoblic Music App! Stream and download the latest Ugandan hit songs, dancehall, gospel, western tunes and music videos directly on your phone: https://rwezoblic.com"
            )
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Rwezoblic App via"))
    }

    // Show snackbars when message changes
    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
            viewModel.clearSnackbar()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.testTag("app_navigation_drawer")
            ) {
                // Drawer Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LightGreenHeader)
                        .padding(horizontal = 20.dp, vertical = 28.dp)
                ) {
                    Column {
                        MusicNoteBadge(size = 56.dp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Rwezoblic",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "rwezoblic.com (Brag Records Kazingo)",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                NavigationDrawerItem(
                    label = { Text("Home (Latest Releases)") },
                    icon = { Icon(Icons.Default.Home, contentDescription = null, tint = LightGreenHeader) },
                    selected = uiState.selectedTab == AppTab.HOME,
                    onClick = {
                        viewModel.selectTab(AppTab.HOME)
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                NavigationDrawerItem(
                    label = { Text("Songs") },
                    icon = { Icon(Icons.Default.MusicNote, contentDescription = null, tint = PinkAccent) },
                    selected = uiState.selectedTab == AppTab.SONGS,
                    onClick = {
                        viewModel.selectTab(AppTab.SONGS)
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                NavigationDrawerItem(
                    label = { Text("Playlists") },
                    icon = { Icon(Icons.Default.PlaylistPlay, contentDescription = null, tint = PinkAccent) },
                    selected = uiState.selectedTab == AppTab.PLAYLISTS,
                    onClick = {
                        viewModel.selectTab(AppTab.PLAYLISTS)
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                NavigationDrawerItem(
                    label = { Text("Videos") },
                    icon = { Icon(Icons.Default.PlayCircle, contentDescription = null, tint = PinkAccent) },
                    selected = uiState.selectedTab == AppTab.VIDEOS,
                    onClick = {
                        viewModel.selectTab(AppTab.VIDEOS)
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                NavigationDrawerItem(
                    label = { Text("Albums") },
                    icon = { Icon(Icons.Default.Album, contentDescription = null, tint = PinkAccent) },
                    selected = uiState.selectedTab == AppTab.ALBUMS,
                    onClick = {
                        viewModel.selectTab(AppTab.ALBUMS)
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                NavigationDrawerItem(
                    label = { Text("Offline (Download/rwezoblic)") },
                    icon = { Icon(Icons.Default.Folder, contentDescription = null, tint = LightGreenHeader) },
                    selected = uiState.selectedTab == AppTab.FOLDERS,
                    badge = {
                        if (uiState.downloadedItems.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = LightGreenHeader,
                                modifier = Modifier.padding(end = 6.dp)
                            ) {
                                Text(
                                    text = "${uiState.downloadedItems.size}",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    },
                    onClick = {
                        viewModel.selectTab(AppTab.FOLDERS)
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp))

                NavigationDrawerItem(
                    label = { Text("Sync from rwezoblic.com") },
                    icon = { Icon(Icons.Default.Refresh, contentDescription = null, tint = LightGreenHeader) },
                    selected = false,
                    onClick = {
                        viewModel.refreshFromRwezoblic()
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                NavigationDrawerItem(
                    label = { Text("VIP & DirectAdmin Info") },
                    icon = { Icon(Icons.Default.Star, contentDescription = null, tint = PinkAccent) },
                    selected = false,
                    onClick = {
                        viewModel.setShowVipDialog(true)
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                NavigationDrawerItem(
                    label = { Text("Share App") },
                    icon = { Icon(Icons.Default.Share, contentDescription = null, tint = PinkAccent) },
                    selected = false,
                    onClick = {
                        shareApp()
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                NavigationDrawerItem(
                    label = { Text("Open rwezoblic.com") },
                    icon = { Icon(Icons.Default.Language, contentDescription = null, tint = LightGreenHeader) },
                    selected = false,
                    onClick = {
                        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://rwezoblic.com"))
                        context.startActivity(browserIntent)
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
            }
        }
    ) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column {
                    TopHeaderBar(
                        isDarkTheme = uiState.isDarkTheme,
                        isSearchActive = uiState.isSearchActive,
                        searchQuery = uiState.searchQuery,
                        onSearchToggle = { viewModel.toggleSearchActive() },
                        onSearchQueryChange = { viewModel.onSearchQueryChanged(it) },
                        onSearchSubmit = { viewModel.performSearch() },
                        onClearSearch = { viewModel.clearSearch() },
                        onThemeToggle = { viewModel.toggleDarkTheme() },
                        onMenuClick = { scope.launch { drawerState.open() } },
                        onVipClick = { viewModel.setShowVipDialog(true) },
                        onShareClick = { shareApp() }
                    )

                    TabsRow(
                        selectedTab = uiState.selectedTab,
                        onTabSelected = { viewModel.selectTab(it) }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Subheader bar (e.g. "891 songs" on Songs, "4 playlists" on Playlists)
                    val itemCount = when (uiState.selectedTab) {
                        AppTab.HOME -> uiState.songs.size + uiState.videos.size
                        AppTab.SONGS -> uiState.songs.size
                        AppTab.PLAYLISTS -> uiState.playlists.size
                        AppTab.VIDEOS -> uiState.videos.size
                        AppTab.ALBUMS -> uiState.albums.size
                        AppTab.FOLDERS -> uiState.downloadedItems.size
                    }

                    SubHeaderBar(
                        selectedTab = uiState.selectedTab,
                        itemCount = itemCount,
                        onSortClick = { viewModel.setShowSortDialog(true) },
                        onAddClick = { viewModel.setShowCreatePlaylistDialog(true) }
                    )

                    // Tab Views
                    when (uiState.selectedTab) {
                        AppTab.HOME -> {
                            HomeScreen(
                                songs = uiState.songs,
                                videos = uiState.videos,
                                playerState = playerState,
                                downloadStates = uiState.downloadStates,
                                onSongClick = { song, list -> viewModel.playSong(song, list) },
                                onSongMoreClick = { viewModel.openSongMenu(it) },
                                onDownloadSong = { viewModel.downloadSong(it) },
                                onDownloadVideo = { viewModel.downloadVideo(it) },
                                onVideoClick = { video ->
                                    viewModel.recordVideoPlay(video.id)
                                }
                            )
                        }

                        AppTab.SONGS -> {
                            SongsScreen(
                                songs = uiState.songs,
                                searchResults = uiState.searchResults,
                                isSearchActive = uiState.isSearchActive,
                                searchQuery = uiState.searchQuery,
                                isSearching = uiState.isSearching,
                                searchNotFound = uiState.searchNotFound,
                                hasSearched = uiState.hasSearched,
                                playerState = playerState,
                                selectedPlaylistFilter = uiState.selectedPlaylistFilter,
                                selectedCategoryFilter = uiState.selectedCategoryFilter,
                                onClearPlaylistFilter = { viewModel.filterByPlaylist(null) },
                                onSelectCategoryFilter = { viewModel.filterByCategory(it) },
                                onSongClick = { song, list -> viewModel.playSong(song, list) },
                                onSongMoreClick = { viewModel.openSongMenu(it) },
                                onClearSearch = { viewModel.clearSearch() },
                                onRefreshFromSite = { viewModel.refreshFromRwezoblic() },
                                downloadStates = uiState.downloadStates,
                                onDownloadSong = { viewModel.downloadSong(it) }
                            )
                        }

                        AppTab.PLAYLISTS -> {
                            PlaylistsScreen(
                                playlists = uiState.playlists,
                                onPlaylistClick = { pl ->
                                    viewModel.filterByPlaylist(pl)
                                    viewModel.selectTab(AppTab.SONGS)
                                }
                            )
                        }

                        AppTab.VIDEOS -> {
                            VideosScreen(
                                videos = uiState.videos,
                                downloadStates = uiState.downloadStates,
                                onDownloadVideo = { viewModel.downloadVideo(it) }
                            )
                        }

                        AppTab.ALBUMS -> {
                            AlbumsScreen(
                                albums = uiState.albums,
                                isFolderMode = false,
                                onAlbumClick = { album ->
                                    viewModel.selectTab(AppTab.SONGS)
                                }
                            )
                        }

                        AppTab.FOLDERS -> {
                            FoldersScreen(
                                downloadedItems = uiState.downloadedItems,
                                folderPath = uiState.rwezoblicFolderPath,
                                onPlaySong = { viewModel.playDownloadedItem(it) },
                                onDelete = { viewModel.deleteDownloadedItem(it) },
                                onOpenFolder = { viewModel.openRwezoblicFolder() },
                                onNavigateToSongs = { viewModel.selectTab(AppTab.SONGS) }
                            )
                        }
                    }
                }

                // Persistent Mini Player at Bottom
                MiniPlayerBar(
                    currentSong = playerState.currentSong,
                    isPlaying = playerState.isPlaying,
                    isBuffering = playerState.isBuffering,
                    progressMs = playerState.currentPositionMs,
                    durationMs = playerState.durationMs,
                    onPlayPauseClick = { viewModel.audioPlayerManager.togglePlayPause() },
                    onNextClick = { viewModel.audioPlayerManager.playNext() },
                    onOpenPlayer = { viewModel.setShowNowPlayingSheet(true) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        // Full Now Playing Sheet
        if (uiState.showNowPlayingSheet && playerState.currentSong != null) {
            NowPlayingSheet(
                playerState = playerState,
                onDismiss = { viewModel.setShowNowPlayingSheet(false) },
                onPlayPause = { viewModel.audioPlayerManager.togglePlayPause() },
                onNext = { viewModel.audioPlayerManager.playNext() },
                onPrevious = { viewModel.audioPlayerManager.playPrevious() },
                onSeek = { viewModel.audioPlayerManager.seekTo(it) },
                onToggleShuffle = { viewModel.audioPlayerManager.toggleShuffle() },
                onToggleRepeat = { viewModel.audioPlayerManager.toggleRepeat() },
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                onDownload = { viewModel.downloadSong(it) },
                downloadProgress = uiState.downloadStates[playerState.currentSong?.id ?: ""]
            )
        }

        // Song Context Menu Dialog
        uiState.selectedSongForMenu?.let { song ->
            SongOptionsDialog(
                song = song,
                playlists = uiState.playlists,
                onDismiss = { viewModel.closeSongMenu() },
                onPlay = {
                    viewModel.playSong(song)
                    viewModel.closeSongMenu()
                },
                onToggleFavorite = {
                    viewModel.toggleFavorite(song)
                    viewModel.closeSongMenu()
                },
                onAddToPlaylist = { playlistId ->
                    viewModel.addSongToPlaylist(song, playlistId)
                },
                onDownload = {
                    viewModel.downloadSong(song)
                    viewModel.closeSongMenu()
                },
                onDeleteDownload = {
                    viewModel.deleteDownloadedItem(song.id)
                    viewModel.closeSongMenu()
                }
            )
        }

        // VIP / DirectAdmin explanation Dialog
        if (uiState.showVipDialog) {
            VipDialog(onDismiss = { viewModel.setShowVipDialog(false) })
        }

        // Create Playlist Dialog
        if (uiState.showCreatePlaylistDialog) {
            CreatePlaylistDialog(
                onDismiss = { viewModel.setShowCreatePlaylistDialog(false) },
                onCreate = { viewModel.createPlaylist(it) }
            )
        }

        // Sort Dialog
        if (uiState.showSortDialog) {
            SortDialog(
                currentSort = uiState.sortOption,
                onSortSelected = { viewModel.setSortOption(it) },
                onDismiss = { viewModel.setShowSortDialog(false) }
            )
        }
    }
}
