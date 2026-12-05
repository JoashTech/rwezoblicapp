package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.joshtechapps.rwezoblicapp.data.api.WordPressRepository
import com.example.data.download.DownloadedMediaItem
import com.example.data.download.DownloadFileManager
import com.example.data.download.DownloadProgress
import com.example.data.model.Album
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.model.VideoItem
import com.example.playback.AudioPlayerManager
import com.example.playback.PlayerUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    HOME("HOME"),
    PLAYLISTS("PLAYLISTS"),
    SONGS("SONGS"),
    VIDEOS("VIDEOS"),
    ALBUMS("ALBUMS"),
    FOLDERS("FOLDERS")
}

enum class SortOption(val title: String) {
    DEFAULT("Default"),
    NAME_ASC("Title (A-Z)"),
    NAME_DESC("Title (Z-A)"),
    DURATION("Duration"),
    NEWEST("Newest Uploads"),
    MOST_PLAYED("Most Played")
}

data class MusicUiState(
    val selectedTab: AppTab = AppTab.HOME,
    val songs: List<Song> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val videos: List<VideoItem> = emptyList(),
    val albums: List<Album> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isSearching: Boolean = false,
    val searchResults: List<Song> = emptyList(),
    val hasSearched: Boolean = false,
    val searchNotFound: Boolean = false,
    val isDarkTheme: Boolean = false,
    val showNowPlayingSheet: Boolean = false,
    val showVipDialog: Boolean = false,
    val showCreatePlaylistDialog: Boolean = false,
    val showSortDialog: Boolean = false,
    val selectedSongForMenu: Song? = null,
    val sortOption: SortOption = SortOption.DEFAULT,
    val selectedPlaylistFilter: Playlist? = null,
    val selectedCategoryFilter: String? = null,
    val downloadedItems: List<DownloadedMediaItem> = emptyList(),
    val downloadStates: Map<String, DownloadProgress> = emptyMap(),
    val rwezoblicFolderPath: String = "",
    val snackbarMessage: String? = null
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = WordPressRepository(application.applicationContext)
    val audioPlayerManager = AudioPlayerManager(application.applicationContext, viewModelScope)
    val downloadFileManager = DownloadFileManager(application.applicationContext)

    private val _uiState = MutableStateFlow(
        MusicUiState(
            songs = repository.loadCachedSongs(),
            playlists = repository.getPlaylistsForSongs(repository.loadCachedSongs()),
            videos = repository.loadCachedVideos(),
            albums = repository.getAlbumsForSongs(repository.loadCachedSongs()),
            isLoading = false
        )
    )
    val uiState: StateFlow<MusicUiState> = _uiState.asStateFlow()

    val playerState: StateFlow<PlayerUiState> = audioPlayerManager.uiState

    private var searchJob: Job? = null

    init {
        audioPlayerManager.setPlaylist(_uiState.value.songs)
        refreshDownloads()
        viewModelScope.launch {
            downloadFileManager.downloadStates.collect { states ->
                _uiState.update { it.copy(downloadStates = states) }
            }
        }
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val downloadedItems = downloadFileManager.getAllDownloadedItems()

            // Fetch latest songs from website (falls back to cached website songs if offline)
            val songsResult = repository.fetchLatestSongs()
            val websiteSongs = songsResult.getOrDefault(repository.loadCachedSongs())
            val mergedSongs = mergeSongsWithDownloads(websiteSongs, downloadedItems)

            // Fetch latest videos from website (falls back to cached website videos if offline)
            val videosResult = repository.fetchLatestVideos()
            val websiteVideos = videosResult.getOrDefault(repository.loadCachedVideos())
            val mergedVideos = mergeVideosWithDownloads(websiteVideos, downloadedItems)

            val dynamicPlaylists = repository.getPlaylistsForSongs(mergedSongs)
            val dynamicAlbums = repository.getAlbumsForSongs(mergedSongs)

            _uiState.update {
                it.copy(
                    songs = mergedSongs,
                    videos = mergedVideos,
                    playlists = dynamicPlaylists,
                    albums = dynamicAlbums,
                    isLoading = false
                )
            }
            audioPlayerManager.setPlaylist(mergedSongs)
        }
    }

    private fun mergeSongsWithDownloads(
        websiteSongs: List<Song>,
        downloadedItems: List<DownloadedMediaItem>
    ): List<Song> {
        val downloadedMap = downloadedItems.associateBy { it.id }

        val updatedWebsiteSongs = websiteSongs.map { song ->
            val match = downloadedMap[song.id]
            if (match != null) {
                song.copy(isDownloaded = true, localFilePath = match.localFilePath)
            } else {
                song
            }
        }

        val existingIds = updatedWebsiteSongs.map { it.id }.toSet()
        val extraDownloadedSongs = downloadedItems
            .filter { !it.isVideo && !existingIds.contains(it.id) }
            .map { item ->
                Song(
                    id = item.id,
                    title = item.title,
                    artist = item.artist,
                    duration = item.duration,
                    fileSize = item.fileSize,
                    audioUrl = item.originalUrl,
                    artworkUrl = item.artworkUrl,
                    isDownloaded = true,
                    localFilePath = item.localFilePath
                )
            }

        return updatedWebsiteSongs + extraDownloadedSongs
    }

    private fun mergeVideosWithDownloads(
        websiteVideos: List<VideoItem>,
        downloadedItems: List<DownloadedMediaItem>
    ): List<VideoItem> {
        val downloadedMap = downloadedItems.associateBy { it.id }

        val updatedWebsiteVideos = websiteVideos.map { video ->
            val match = downloadedMap[video.id]
            if (match != null) {
                video.copy(isDownloaded = true, localFilePath = match.localFilePath)
            } else {
                video
            }
        }

        val existingIds = updatedWebsiteVideos.map { it.id }.toSet()
        val extraDownloadedVideos = downloadedItems
            .filter { it.isVideo && !existingIds.contains(it.id) }
            .map { item ->
                VideoItem(
                    id = item.id,
                    title = item.title,
                    artist = item.artist,
                    videoUrl = item.originalUrl,
                    thumbnailUrl = item.artworkUrl,
                    duration = item.duration,
                    fileSize = item.fileSize,
                    isDownloaded = true,
                    localFilePath = item.localFilePath
                )
            }

        return updatedWebsiteVideos + extraDownloadedVideos
    }

    fun selectTab(tab: AppTab) {
        _uiState.update {
            it.copy(
                selectedTab = tab,
                selectedPlaylistFilter = null
            )
        }
    }

    fun toggleSearchActive() {
        _uiState.update {
            val nextState = !it.isSearchActive
            if (!nextState) {
                it.copy(
                    isSearchActive = false,
                    searchQuery = "",
                    searchResults = emptyList(),
                    hasSearched = false,
                    searchNotFound = false
                )
            } else {
                it.copy(isSearchActive = true)
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()

        if (query.isBlank()) {
            _uiState.update {
                it.copy(
                    searchResults = emptyList(),
                    hasSearched = false,
                    searchNotFound = false,
                    isSearching = false
                )
            }
            return
        }

        searchJob = viewModelScope.launch {
            delay(350) // debounce
            performSearch(query)
        }
    }

    fun performSearch(query: String = _uiState.value.searchQuery) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true, hasSearched = true) }
            val result = repository.searchSongs(trimmed)
            val list = result.getOrElse { emptyList() }

            _uiState.update {
                it.copy(
                    isSearching = false,
                    searchResults = list,
                    searchNotFound = list.isEmpty(),
                    hasSearched = true
                )
            }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                searchQuery = "",
                searchResults = emptyList(),
                hasSearched = false,
                searchNotFound = false,
                isSearching = false
            )
        }
    }

    fun refreshFromRwezoblic() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val downloadedItems = downloadFileManager.getAllDownloadedItems()

            val songsResult = repository.fetchLatestSongs()
            val fetchedSongs = songsResult.getOrDefault(repository.loadCachedSongs())
            val mergedSongs = mergeSongsWithDownloads(fetchedSongs, downloadedItems)

            val videosResult = repository.fetchLatestVideos()
            val fetchedVideos = videosResult.getOrDefault(repository.loadCachedVideos())
            val mergedVideos = mergeVideosWithDownloads(fetchedVideos, downloadedItems)

            val dynamicPlaylists = repository.getPlaylistsForSongs(mergedSongs)
            val dynamicAlbums = repository.getAlbumsForSongs(mergedSongs)

            _uiState.update {
                it.copy(
                    songs = mergedSongs,
                    videos = mergedVideos,
                    playlists = dynamicPlaylists,
                    albums = dynamicAlbums,
                    isRefreshing = false,
                    snackbarMessage = if (mergedSongs.isNotEmpty() || mergedVideos.isNotEmpty()) {
                        "Synced from rwezoblic.com (${mergedSongs.size} songs, ${mergedVideos.size} videos)"
                    } else {
                        "Could not reach rwezoblic.com. Showing local downloads."
                    }
                )
            }
            audioPlayerManager.setPlaylist(mergedSongs)
        }
    }

    fun toggleDarkTheme() {
        _uiState.update { it.copy(isDarkTheme = !it.isDarkTheme) }
    }

    fun playSong(song: Song, contextList: List<Song>? = null) {
        val list = contextList ?: run {
            if (_uiState.value.hasSearched && _uiState.value.searchResults.isNotEmpty()) {
                _uiState.value.searchResults
            } else {
                _uiState.value.songs
            }
        }
        audioPlayerManager.playSong(song, list)

        // Increment play count for this song
        _uiState.update { state ->
            val updatedSongs = state.songs.map {
                if (it.id == song.id) it.copy(playCount = it.playCount + 1) else it
            }
            state.copy(songs = updatedSongs)
        }

        // Track in Recently Played playlist
        updateRecentlyPlayed(song)
    }

    fun recordVideoPlay(videoId: String) {
        _uiState.update { state ->
            val updatedVideos = state.videos.map {
                if (it.id == videoId) it.copy(playCount = it.playCount + 1) else it
            }
            state.copy(videos = updatedVideos)
        }
    }

    private fun updateRecentlyPlayed(song: Song) {
        _uiState.update { state ->
            val updatedPlaylists = state.playlists.map { pl ->
                if (pl.id == "pl_recent") {
                    val filtered = pl.songs.filter { it.id != song.id }
                    pl.copy(songs = listOf(song) + filtered.take(9))
                } else {
                    pl
                }
            }
            state.copy(playlists = updatedPlaylists)
        }
    }

    fun toggleFavorite(song: Song) {
        val updatedSongs = _uiState.value.songs.map {
            if (it.id == song.id) it.copy(isFavorite = !it.isFavorite) else it
        }

        val targetSong = updatedSongs.firstOrNull { it.id == song.id } ?: song
        val updatedPlaylists = _uiState.value.playlists.map { pl ->
            if (pl.id == "pl_fav") {
                val exists = pl.songs.any { it.id == song.id }
                val newSongs = if (exists) {
                    pl.songs.filter { it.id != song.id }
                } else {
                    listOf(targetSong.copy(isFavorite = true)) + pl.songs
                }
                pl.copy(songs = newSongs)
            } else {
                pl
            }
        }

        _uiState.update {
            it.copy(
                songs = updatedSongs,
                playlists = updatedPlaylists,
                snackbarMessage = if (targetSong.isFavorite) "Added to Favorites" else "Removed from Favorites"
            )
        }
    }

    fun createPlaylist(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return

        val newPlaylist = Playlist(
            id = "pl_custom_${System.currentTimeMillis()}",
            name = trimmed,
            songs = emptyList(),
            isCustom = true
        )

        _uiState.update {
            it.copy(
                playlists = it.playlists + newPlaylist,
                showCreatePlaylistDialog = false,
                snackbarMessage = "Playlist '$trimmed' created"
            )
        }
    }

    fun addSongToPlaylist(song: Song, playlistId: String) {
        _uiState.update { state ->
            var targetPlName = ""
            val updated = state.playlists.map { pl ->
                if (pl.id == playlistId) {
                    targetPlName = pl.name
                    if (!pl.songs.any { it.id == song.id }) {
                        pl.copy(songs = pl.songs + song)
                    } else {
                        pl
                    }
                } else {
                    pl
                }
            }
            state.copy(
                playlists = updated,
                selectedSongForMenu = null,
                snackbarMessage = "Added to '$targetPlName'"
            )
        }
    }

    fun setSortOption(option: SortOption) {
        val sorted = when (option) {
            SortOption.DEFAULT -> _uiState.value.songs
            SortOption.NAME_ASC -> _uiState.value.songs.sortedBy { it.title.lowercase() }
            SortOption.NAME_DESC -> _uiState.value.songs.sortedByDescending { it.title.lowercase() }
            SortOption.DURATION -> _uiState.value.songs.sortedByDescending { it.duration }
            SortOption.NEWEST -> _uiState.value.songs.reversed()
            SortOption.MOST_PLAYED -> _uiState.value.songs.sortedByDescending { it.playCount }
        }
        _uiState.update {
            it.copy(
                sortOption = option,
                songs = sorted,
                showSortDialog = false
            )
        }
    }

    fun filterByPlaylist(playlist: Playlist?) {
        _uiState.update { it.copy(selectedPlaylistFilter = playlist) }
    }

    fun filterByCategory(category: String?) {
        _uiState.update { it.copy(selectedCategoryFilter = category) }
    }

    fun openSongMenu(song: Song) {
        _uiState.update { it.copy(selectedSongForMenu = song) }
    }

    fun closeSongMenu() {
        _uiState.update { it.copy(selectedSongForMenu = null) }
    }

    fun setShowNowPlayingSheet(show: Boolean) {
        _uiState.update { it.copy(showNowPlayingSheet = show) }
    }

    fun setShowVipDialog(show: Boolean) {
        _uiState.update { it.copy(showVipDialog = show) }
    }

    fun setShowCreatePlaylistDialog(show: Boolean) {
        _uiState.update { it.copy(showCreatePlaylistDialog = show) }
    }

    fun setShowSortDialog(show: Boolean) {
        _uiState.update { it.copy(showSortDialog = show) }
    }

    fun refreshDownloads() {
        viewModelScope.launch(Dispatchers.IO) {
            val downloads = downloadFileManager.getAllDownloadedItems()
            val downloadedMap = downloads.associateBy { it.id }
            val folderPath = runCatching { downloadFileManager.getRwezoblicFolder().absolutePath }.getOrDefault("")

            _uiState.update { state ->
                val updatedSongs = state.songs.map { s ->
                    val match = downloadedMap[s.id]
                    if (match != null) {
                        s.copy(isDownloaded = true, localFilePath = match.localFilePath)
                    } else {
                        s
                    }
                }
                val updatedVideos = state.videos.map { v ->
                    val match = downloadedMap[v.id]
                    if (match != null) {
                        v.copy(isDownloaded = true, localFilePath = match.localFilePath)
                    } else {
                        v
                    }
                }
                state.copy(
                    downloadedItems = downloads,
                    rwezoblicFolderPath = folderPath,
                    songs = updatedSongs,
                    videos = updatedVideos
                )
            }
        }
    }

    fun downloadSong(song: Song) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(snackbarMessage = "Downloading '${song.title}' to Download/rwezoblic...")
            }
            val result = downloadFileManager.downloadSong(song)
            result.onSuccess { file ->
                refreshDownloads()
                _uiState.update {
                    it.copy(snackbarMessage = "Saved to Download/rwezoblic (${file.name})")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(snackbarMessage = "Download failed: ${err.localizedMessage ?: "Network error"}")
                }
            }
        }
    }

    fun downloadVideo(video: VideoItem) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(snackbarMessage = "Downloading video '${video.title}' to Download/rwezoblic...")
            }
            val result = downloadFileManager.downloadVideo(video)
            result.onSuccess { file ->
                refreshDownloads()
                _uiState.update {
                    it.copy(snackbarMessage = "Saved video to Download/rwezoblic (${file.name})")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(snackbarMessage = "Video download failed: ${err.localizedMessage ?: "Network error"}")
                }
            }
        }
    }

    fun deleteDownloadedItem(itemId: String) {
        viewModelScope.launch {
            downloadFileManager.deleteDownloadedItem(itemId)
            refreshDownloads()
            _uiState.update {
                it.copy(snackbarMessage = "Deleted from Download/rwezoblic")
            }
        }
    }

    fun playDownloadedItem(item: DownloadedMediaItem) {
        if (!item.isVideo) {
            val song = Song(
                id = item.id,
                title = item.title,
                artist = item.artist,
                duration = item.duration,
                fileSize = item.fileSize,
                audioUrl = item.originalUrl,
                artworkUrl = item.artworkUrl,
                isDownloaded = true,
                localFilePath = item.localFilePath
            )
            playSong(song)
        }
    }

    fun openRwezoblicFolder() {
        downloadFileManager.openRwezoblicFolder(getApplication<Application>().applicationContext)
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        audioPlayerManager.release()
    }
}
