package com.example.data.model

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val duration: String,
    val fileSize: String,
    val audioUrl: String,
    val artworkUrl: String? = null,
    val postUrl: String = "https://rwezoblic.com",
    val uploadDate: String = "Recently Uploaded",
    val category: String = "All",
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val isDownloaded: Boolean = false,
    val localFilePath: String? = null
)

data class Playlist(
    val id: String,
    val name: String,
    val songs: List<Song> = emptyList(),
    val coverUrl: String? = null,
    val isCustom: Boolean = false
) {
    val itemCount: Int get() = songs.size
}

data class VideoItem(
    val id: String,
    val title: String,
    val artist: String,
    val videoUrl: String,
    val thumbnailUrl: String? = null,
    val duration: String = "03:45",
    val date: String = "2024",
    val isDownloaded: Boolean = false,
    val localFilePath: String? = null,
    val fileSize: String = "18.4 MB",
    val playCount: Int = 0,
    val uploadDate: String = "Recently Added",
    val category: String = "All"
)

data class Album(
    val id: String,
    val title: String,
    val artist: String,
    val songsCount: Int,
    val coverUrl: String? = null
)
