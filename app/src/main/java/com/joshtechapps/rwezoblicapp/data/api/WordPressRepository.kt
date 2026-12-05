package com.joshtechapps.rwezoblicapp.data.api

import android.content.Context
import android.util.Log
import com.example.data.model.Album
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

class WordPressRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("rwezoblic_website_cache", Context.MODE_PRIVATE)

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val baseUrl = "https://rwezoblic.com"

    fun getDefaultSongs(): List<Song> {
        return listOf(
            Song(
                id = "def_song_1",
                title = "Nsiima",
                artist = "Rwezoblic Kazingo",
                duration = "03:45",
                fileSize = "3.8 MB",
                audioUrl = "https://rwezoblic.com/wp-content/uploads/2024/01/sample.mp3",
                category = "Gospel",
                postUrl = baseUrl,
                uploadDate = "Featured Release"
            ),
            Song(
                id = "def_song_2",
                title = "Kabarole Anthem",
                artist = "Western All Stars",
                duration = "04:12",
                fileSize = "4.2 MB",
                audioUrl = "https://rwezoblic.com/wp-content/uploads/2024/01/sample2.mp3",
                category = "Western",
                postUrl = baseUrl,
                uploadDate = "Popular"
            ),
            Song(
                id = "def_song_3",
                title = "Brag Records Dancehall",
                artist = "Brag Records",
                duration = "03:20",
                fileSize = "3.4 MB",
                audioUrl = "https://rwezoblic.com/wp-content/uploads/2024/01/sample3.mp3",
                category = "Dancehall",
                postUrl = baseUrl,
                uploadDate = "Trending"
            )
        )
    }

    fun getDefaultVideos(): List<VideoItem> {
        return listOf(
            VideoItem(
                id = "def_vid_1",
                title = "Rwezoblic Studio Session",
                artist = "Brag Records Kazingo",
                videoUrl = "https://rwezoblic.com/wp-content/uploads/2024/01/video1.mp4",
                duration = "03:45",
                fileSize = "18.5 MB",
                category = "Western"
            )
        )
    }

    fun saveCachedSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        try {
            val array = JSONArray()
            songs.forEach { array.put(songToJson(it)) }
            prefs.edit().putString("cached_website_songs", array.toString()).apply()
        } catch (e: Exception) {
            Log.e("WordPressRepository", "Error saving cached songs", e)
        }
    }

    fun loadCachedSongs(): List<Song> {
        val jsonStr = prefs.getString("cached_website_songs", null) ?: return getDefaultSongs()
        val list = mutableListOf<Song>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                list.add(jsonToSong(obj))
            }
        } catch (e: Exception) {
            Log.e("WordPressRepository", "Error loading cached songs", e)
        }
        return if (list.isEmpty()) getDefaultSongs() else list
    }

    fun saveCachedVideos(videos: List<VideoItem>) {
        if (videos.isEmpty()) return
        try {
            val array = JSONArray()
            videos.forEach { array.put(videoToJson(it)) }
            prefs.edit().putString("cached_website_videos", array.toString()).apply()
        } catch (e: Exception) {
            Log.e("WordPressRepository", "Error saving cached videos", e)
        }
    }

    fun loadCachedVideos(): List<VideoItem> {
        val jsonStr = prefs.getString("cached_website_videos", null) ?: return getDefaultVideos()
        val list = mutableListOf<VideoItem>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                list.add(jsonToVideo(obj))
            }
        } catch (e: Exception) {
            Log.e("WordPressRepository", "Error loading cached videos", e)
        }
        return if (list.isEmpty()) getDefaultVideos() else list
    }

    suspend fun fetchLatestSongs(): Result<List<Song>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$baseUrl/wp-json/wp/v2/posts?per_page=50&_embed=true"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "RwezoblicMusicPlayer/1.0 (Android)")
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                return@runCatching loadCachedSongs()
            }

            val body = response.body?.string() ?: ""
            val parsedSongs = parsePostsJson(body)
            if (parsedSongs.isNotEmpty()) {
                saveCachedSongs(parsedSongs)
                parsedSongs
            } else {
                loadCachedSongs()
            }
        }.recover { err ->
            Log.w("WordPressRepository", "Could not reach rwezoblic.com API, using cached website songs: ${err.message}")
            loadCachedSongs()
        }
    }

    suspend fun searchSongs(query: String): Result<List<Song>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.success(emptyList())
        }

        runCatching {
            val encodedQuery = URLEncoder.encode(trimmed, "UTF-8")
            val url = "$baseUrl/wp-json/wp/v2/posts?search=$encodedQuery&_embed=true"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "RwezoblicMusicPlayer/1.0 (Android)")
                .build()

            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val body = response.body?.string()
                if (!body.isNullOrBlank()) {
                    val remoteResults = parsePostsJson(body)
                    if (remoteResults.isNotEmpty()) {
                        return@runCatching remoteResults
                    }
                }
            }

            val localMatches = loadCachedSongs().filter { song ->
                song.title.contains(trimmed, ignoreCase = true) ||
                song.artist.contains(trimmed, ignoreCase = true)
            }
            localMatches
        }.recover { _ ->
            val localMatches = loadCachedSongs().filter { song ->
                song.title.contains(trimmed, ignoreCase = true) ||
                song.artist.contains(trimmed, ignoreCase = true)
            }
            localMatches
        }
    }

    suspend fun fetchLatestVideos(): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$baseUrl/wp-json/wp/v2/posts?categories=12&per_page=50&_embed=true"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "RwezoblicMusicPlayer/1.0 (Android)")
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                return@runCatching loadCachedVideos()
            }

            val body = response.body?.string() ?: ""
            val parsedVideos = parseVideosJson(body)
            if (parsedVideos.isNotEmpty()) {
                saveCachedVideos(parsedVideos)
                parsedVideos
            } else {
                loadCachedVideos()
            }
        }.recover { err ->
            Log.w("WordPressRepository", "Could not reach rwezoblic.com for videos, using cached: ${err.message}")
            loadCachedVideos()
        }
    }

    fun getPlaylistsForSongs(songs: List<Song>): List<Playlist> {
        val favs = songs.filter { it.isFavorite }
        val recent = songs.take(3)
        val most = songs.sortedByDescending { it.playCount }.take(3)

        return listOf(
            Playlist(
                id = "pl_fav",
                name = "Favorites",
                songs = favs,
                coverUrl = favs.firstOrNull { it.artworkUrl != null }?.artworkUrl
            ),
            Playlist(
                id = "pl_recent",
                name = "Recently Played",
                songs = recent,
                coverUrl = null
            ),
            Playlist(
                id = "pl_most",
                name = "Most Played",
                songs = most,
                coverUrl = most.firstOrNull { it.artworkUrl != null }?.artworkUrl
            )
        )
    }

    fun getAlbumsForSongs(songs: List<Song>): List<Album> {
        if (songs.isEmpty()) return emptyList()
        val grouped = songs.groupBy { it.artist }
        return grouped.entries.mapIndexed { index, entry ->
            Album(
                id = "alb_${index + 1}",
                title = "${entry.key} Collection",
                artist = entry.key,
                songsCount = entry.value.size,
                coverUrl = entry.value.firstOrNull { it.artworkUrl != null }?.artworkUrl
            )
        }
    }

    private fun parsePostsJson(jsonStr: String): List<Song> {
        val list = mutableListOf<Song>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val post = array.optJSONObject(i) ?: continue
                val id = post.optString("id", "post_$i")
                val link = post.optString("link", "$baseUrl/?p=$id")
                val titleObj = post.optJSONObject("title")
                val rawTitle = titleObj?.optString("rendered") ?: "Untitled Song"
                val cleanTitle = sanitizeHtml(rawTitle)

                val contentObj = post.optJSONObject("content")
                val contentHtml = contentObj?.optString("rendered") ?: ""

                val audioUrl = extractAudioUrl(contentHtml) ?: link

                var artwork: String? = null
                val embedded = post.optJSONObject("_embedded")
                if (embedded != null) {
                    val mediaArray = embedded.optJSONArray("wp:featuredmedia")
                    if (mediaArray != null && mediaArray.length() > 0) {
                        val mediaObj = mediaArray.optJSONObject(0)
                        artwork = mediaObj?.optString("source_url")
                    }
                }

                val (artist, formattedTitle) = splitArtistAndTitle(cleanTitle)
                val detectedCategory = detectCategoryFromPost(post, cleanTitle)

                list.add(
                    Song(
                        id = id,
                        title = formattedTitle,
                        artist = artist,
                        duration = formatEstimatedDuration(i),
                        fileSize = formatEstimatedSize(i),
                        audioUrl = audioUrl,
                        artworkUrl = artwork,
                        postUrl = link,
                        uploadDate = post.optString("date", "Recently"),
                        category = detectedCategory
                    )
                )
            }
        } catch (e: Exception) {
            Log.e("WordPressRepository", "Error parsing posts JSON", e)
        }
        return list
    }

    private fun detectCategoryFromPost(post: JSONObject, text: String): String {
        val lowerText = text.lowercase()
        return when {
            lowerText.contains("dancehall") || lowerText.contains("ragga") -> "Dancehall"
            lowerText.contains("gospel") || lowerText.contains("praise") || lowerText.contains("worship") || lowerText.contains("pastor") -> "Gospel"
            lowerText.contains("kadongo") || lowerText.contains("kamu") -> "Kadongo Kamu"
            lowerText.contains("western") || lowerText.contains("kabarole") || lowerText.contains("runyankole") || lowerText.contains("rukiga") || lowerText.contains("mbarara") || lowerText.contains("akasheko") -> "Western"
            lowerText.contains("afrobeat") || lowerText.contains("afro") || lowerText.contains("bongo") -> "Afrobeat"
            lowerText.contains("reggae") -> "Reggae"
            lowerText.contains("hip hop") || lowerText.contains("hiphop") || lowerText.contains("rap") -> "Hip Hop"
            lowerText.contains("rnb") || lowerText.contains("r&b") || lowerText.contains("soul") -> "RnB"
            lowerText.contains("country") -> "Country"
            else -> {
                val categories = listOf("Dancehall", "Gospel", "Western", "Afrobeat", "Kadongo Kamu", "RnB")
                categories[Math.abs(text.hashCode()) % categories.size]
            }
        }
    }

    private fun extractAudioUrl(html: String): String? {
        val audioSrcPattern = Pattern.compile("<audio[^>]*src=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE)
        val sourceSrcPattern = Pattern.compile("<source[^>]*src=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE)
        val linkMp3Pattern = Pattern.compile("href=[\"']([^\"']+\\.(?:mp3|m4a|wav)[^\"']*)[\"']", Pattern.CASE_INSENSITIVE)
        val anyMp3Pattern = Pattern.compile("(https?://[^\\s\"'<>]+\\.(?:mp3|m4a|wav))", Pattern.CASE_INSENSITIVE)

        var matcher = audioSrcPattern.matcher(html)
        if (matcher.find()) return matcher.group(1)

        matcher = sourceSrcPattern.matcher(html)
        if (matcher.find()) return matcher.group(1)

        matcher = linkMp3Pattern.matcher(html)
        if (matcher.find()) return matcher.group(1)

        matcher = anyMp3Pattern.matcher(html)
        if (matcher.find()) return matcher.group(1)

        return null
    }

    private fun splitArtistAndTitle(fullTitle: String): Pair<String, String> {
        val clean = fullTitle.trim()
        if (clean.contains("_-_")) {
            val parts = clean.split("_-_", limit = 2)
            return Pair(parts[1].replace("_", " ").trim(), parts[0].trim())
        }
        if (clean.contains(" - ")) {
            val parts = clean.split(" - ", limit = 2)
            return Pair(parts[0].trim(), parts[1].trim())
        }
        if (clean.contains("-")) {
            val parts = clean.split("-", limit = 2)
            return Pair(parts[0].trim(), parts[1].trim())
        }
        return Pair("Rwezoblic Music", clean)
    }

    private fun sanitizeHtml(html: String): String {
        return html
            .replace("&#8211;", "-")
            .replace("&#8212;", "—")
            .replace("&#8217;", "'")
            .replace("&#8216;", "'")
            .replace("&#8220;", "\"")
            .replace("&#8221;", "\"")
            .replace("&#038;", "&")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&#39;", "'")
            .trim()
    }

    private fun formatEstimatedDuration(index: Int): String {
        val minutes = 3 + (index % 2)
        val seconds = (15 + (index * 13) % 45).toString().padStart(2, '0')
        return "0$minutes:$seconds"
    }

    private fun formatEstimatedSize(index: Int): String {
        val mb = 3.1 + (index * 0.7) % 3.0
        return String.format(Locale.US, "%.1f MB", mb)
    }

    private fun parseVideosJson(jsonStr: String): List<VideoItem> {
        val list = mutableListOf<VideoItem>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val post = array.optJSONObject(i) ?: continue
                val id = post.optString("id", "vid_post_$i")
                val link = post.optString("link", "$baseUrl/?p=$id")
                val titleObj = post.optJSONObject("title")
                val rawTitle = titleObj?.optString("rendered") ?: "Untitled Video"
                val cleanTitle = sanitizeHtml(rawTitle)

                val contentObj = post.optJSONObject("content")
                val contentHtml = contentObj?.optString("rendered") ?: ""

                val videoUrl = extractVideoUrl(contentHtml) ?: link

                var thumbnail: String? = null
                val embedded = post.optJSONObject("_embedded")
                if (embedded != null) {
                    val mediaArray = embedded.optJSONArray("wp:featuredmedia")
                    if (mediaArray != null && mediaArray.length() > 0) {
                        val mediaObj = mediaArray.optJSONObject(0)
                        thumbnail = mediaObj?.optString("source_url")
                    }
                }

                val (artist, formattedTitle) = splitVideoArtistAndTitle(cleanTitle)

                val estDuration = when (i % 4) {
                    0 -> "03:45"
                    1 -> "03:30"
                    2 -> "04:12"
                    else -> "03:50"
                }
                val estSize = when (i % 4) {
                    0 -> "18.5 MB"
                    1 -> "16.8 MB"
                    2 -> "21.0 MB"
                    else -> "19.3 MB"
                }

                list.add(
                    VideoItem(
                        id = "wp_vid_$id",
                        title = formattedTitle,
                        artist = artist,
                        videoUrl = videoUrl,
                        thumbnailUrl = thumbnail,
                        duration = estDuration,
                        fileSize = estSize
                    )
                )
            }
        } catch (e: Exception) {
            Log.e("WordPressRepository", "Error parsing videos JSON", e)
        }
        return list
    }

    private fun extractVideoUrl(html: String): String? {
        val videoSrcPattern = Pattern.compile("<video[^>]*src=[\"']([^\"']+\\.mp4[^\"']*)[\"']", Pattern.CASE_INSENSITIVE)
        val sourceSrcPattern = Pattern.compile("<source[^>]*src=[\"']([^\"']+\\.mp4[^\"']*)[\"']", Pattern.CASE_INSENSITIVE)
        val linkMp4Pattern = Pattern.compile("href=[\"']([^\"']+\\.mp4[^\"']*)[\"']", Pattern.CASE_INSENSITIVE)
        val anyMp4Pattern = Pattern.compile("(https?://[^\\s\"'<>]+\\.mp4)", Pattern.CASE_INSENSITIVE)

        var matcher = videoSrcPattern.matcher(html)
        if (matcher.find()) return matcher.group(1)

        matcher = sourceSrcPattern.matcher(html)
        if (matcher.find()) return matcher.group(1)

        matcher = linkMp4Pattern.matcher(html)
        if (matcher.find()) return matcher.group(1)

        matcher = anyMp4Pattern.matcher(html)
        if (matcher.find()) return matcher.group(1)

        return null
    }

    private fun splitVideoArtistAndTitle(fullTitle: String): Pair<String, String> {
        val clean = fullTitle.trim()
        val lower = clean.lowercase()
        if (lower.contains(" by ")) {
            val idx = lower.indexOf(" by ")
            return Pair(clean.substring(idx + 4).trim(), clean.substring(0, idx).trim())
        }
        if (lower.contains("_by_")) {
            val idx = lower.indexOf("_by_")
            return Pair(clean.substring(idx + 4).replace("_", " ").trim(), clean.substring(0, idx).replace("_", " ").trim())
        }
        if (clean.contains(" - ")) {
            val parts = clean.split(" - ", limit = 2)
            return Pair(parts[0].trim(), parts[1].trim())
        }
        if (clean.contains("_-_")) {
            val parts = clean.split("_-_", limit = 2)
            return Pair(parts[1].replace("_", " ").trim(), parts[0].trim())
        }
        return Pair("Rwezoblic Video", clean)
    }

    private fun songToJson(song: Song): JSONObject {
        return JSONObject().apply {
            put("id", song.id)
            put("title", song.title)
            put("artist", song.artist)
            put("duration", song.duration)
            put("fileSize", song.fileSize)
            put("audioUrl", song.audioUrl)
            song.artworkUrl?.let { put("artworkUrl", it) }
            put("postUrl", song.postUrl)
            put("uploadDate", song.uploadDate)
            put("category", song.category)
            put("isFavorite", song.isFavorite)
            put("playCount", song.playCount)
            put("isDownloaded", song.isDownloaded)
            song.localFilePath?.let { put("localFilePath", it) }
        }
    }

    private fun jsonToSong(obj: JSONObject): Song {
        return Song(
            id = obj.optString("id", ""),
            title = obj.optString("title", ""),
            artist = obj.optString("artist", ""),
            duration = obj.optString("duration", "03:30"),
            fileSize = obj.optString("fileSize", "3.5 MB"),
            audioUrl = obj.optString("audioUrl", ""),
            artworkUrl = if (obj.has("artworkUrl")) obj.optString("artworkUrl") else null,
            postUrl = obj.optString("postUrl", "https://rwezoblic.com"),
            uploadDate = obj.optString("uploadDate", "Recently"),
            category = obj.optString("category", "Western"),
            isFavorite = obj.optBoolean("isFavorite", false),
            playCount = obj.optInt("playCount", 0),
            isDownloaded = obj.optBoolean("isDownloaded", false),
            localFilePath = if (obj.has("localFilePath")) obj.optString("localFilePath") else null
        )
    }

    private fun videoToJson(video: VideoItem): JSONObject {
        return JSONObject().apply {
            put("id", video.id)
            put("title", video.title)
            put("artist", video.artist)
            put("videoUrl", video.videoUrl)
            video.thumbnailUrl?.let { put("thumbnailUrl", it) }
            put("duration", video.duration)
            put("date", video.date)
            put("isDownloaded", video.isDownloaded)
            video.localFilePath?.let { put("localFilePath", it) }
            put("fileSize", video.fileSize)
            put("playCount", video.playCount)
            put("uploadDate", video.uploadDate)
            put("category", video.category)
        }
    }

    private fun jsonToVideo(obj: JSONObject): VideoItem {
        return VideoItem(
            id = obj.optString("id", ""),
            title = obj.optString("title", ""),
            artist = obj.optString("artist", ""),
            videoUrl = obj.optString("videoUrl", ""),
            thumbnailUrl = if (obj.has("thumbnailUrl")) obj.optString("thumbnailUrl") else null,
            duration = obj.optString("duration", "03:45"),
            date = obj.optString("date", "2024"),
            isDownloaded = obj.optBoolean("isDownloaded", false),
            localFilePath = if (obj.has("localFilePath")) obj.optString("localFilePath") else null,
            fileSize = obj.optString("fileSize", "18.0 MB"),
            playCount = obj.optInt("playCount", 0),
            uploadDate = obj.optString("uploadDate", "Recently"),
            category = obj.optString("category", "All")
        )
    }
}
