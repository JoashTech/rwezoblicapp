package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.download.DownloadProgress
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.playback.PlayerUiState
import com.rwezoblic.ui.components.CategoryDropdownBar
import com.example.ui.components.SearchNotFoundBanner
import com.example.ui.components.SongListItem
import com.example.ui.theme.LightGreenHeader
import com.example.ui.theme.LightGreenHeaderDark
import com.example.ui.theme.PinkAccent

@Composable
fun SongsScreen(
    songs: List<Song>,
    searchResults: List<Song>,
    isSearchActive: Boolean,
    searchQuery: String,
    isSearching: Boolean,
    searchNotFound: Boolean,
    hasSearched: Boolean,
    playerState: PlayerUiState,
    selectedPlaylistFilter: Playlist?,
    selectedCategoryFilter: String? = null,
    onClearPlaylistFilter: () -> Unit,
    onSelectCategoryFilter: (String?) -> Unit = {},
    onSongClick: (Song, List<Song>) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    onClearSearch: () -> Unit,
    onRefreshFromSite: () -> Unit,
    downloadStates: Map<String, DownloadProgress> = emptyMap(),
    onDownloadSong: ((Song) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val categoryFiltered = if (selectedCategoryFilter != null) {
        songs.filter { it.category.equals(selectedCategoryFilter, ignoreCase = true) }
    } else {
        songs
    }

    val displayList = when {
        selectedPlaylistFilter != null -> selectedPlaylistFilter.songs
        hasSearched && searchQuery.isNotBlank() -> searchResults
        else -> categoryFiltered
    }

    val categoryCounts = remember(songs) {
        songs.groupingBy { it.category }.eachCount()
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Category Dropdown Filter Bar (Dancehall, Gospel, Western, etc.)
        CategoryDropdownBar(
            selectedCategory = selectedCategoryFilter,
            onSelectCategory = onSelectCategoryFilter,
            categoryCounts = categoryCounts
        )

        // Active Filter Banner if a playlist is selected
        if (selectedPlaylistFilter != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                color = LightGreenHeader.copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Playlist: ${selectedPlaylistFilter.name}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = LightGreenHeaderDark
                        )
                        Text(
                            text = "${selectedPlaylistFilter.itemCount} songs",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(onClick = onClearPlaylistFilter) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Show all songs",
                            tint = LightGreenHeaderDark
                        )
                    }
                }
            }
        }

        // Live searching progress indicator
        if (isSearching) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = PinkAccent
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Searching rwezoblic.com for \"$searchQuery\"...",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Search Not Found Banner
        if (hasSearched && searchNotFound && !isSearching) {
            SearchNotFoundBanner(
                query = searchQuery,
                onClearSearch = onClearSearch,
                onRefreshFromSite = onRefreshFromSite
            )
        }

        // Songs list
        if (displayList.isEmpty() && !searchNotFound && !isSearching) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No songs found",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("songs_lazy_column"),
                contentPadding = PaddingValues(bottom = 88.dp)
            ) {
                items(displayList, key = { it.id }) { song ->
                    val isCurrent = playerState.currentSong?.id == song.id
                    SongListItem(
                        song = song,
                        isCurrentTrack = isCurrent,
                        isPlaying = isCurrent && playerState.isPlaying,
                        downloadProgress = downloadStates[song.id],
                        onDownloadClick = { onDownloadSong?.invoke(song) },
                        onClick = { onSongClick(song, displayList) },
                        onMoreClick = { onSongMoreClick(song) }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 82.dp, end = 16.dp),
                        thickness = 0.6.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                    )
                }
            }
        }
    }
}
