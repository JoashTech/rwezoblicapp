package com.example.playback

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.model.Song
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUiState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Int = 0,
    val durationMs: Int = 0,
    val isShuffle: Boolean = false,
    val isRepeat: Boolean = false,
    val errorMessage: String? = null
)

class AudioPlayerManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private var exoPlayer: ExoPlayer? = null
    private var progressJob: Job? = null
    private var playlist: List<Song> = emptyList()

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    init {
        initExoPlayer()
    }

    private fun initExoPlayer() {
        val player = ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) {
                    startProgressTracker()
                } else {
                    stopProgressTracker()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        _uiState.update { it.copy(isBuffering = true) }
                    }
                    Player.STATE_READY -> {
                        val duration = player.duration.coerceAtLeast(0L).toInt()
                        _uiState.update {
                            it.copy(
                                isBuffering = false,
                                durationMs = duration
                            )
                        }
                    }
                    Player.STATE_ENDED -> {
                        if (_uiState.value.isRepeat) {
                            player.seekTo(0)
                            player.play()
                        } else {
                            playNext()
                        }
                    }
                    Player.STATE_IDLE -> {
                        _uiState.update { it.copy(isBuffering = false) }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e("AudioPlayerManager", "ExoPlayer error: ${error.message}", error)
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = "Unable to stream audio. Connect to internet or download for offline play."
                    )
                }
            }
        })

        exoPlayer = player
    }

    fun setPlaylist(songs: List<Song>) {
        playlist = songs
    }

    fun playSong(song: Song, newPlaylist: List<Song>? = null) {
        if (newPlaylist != null) {
            playlist = newPlaylist
        }

        val player = exoPlayer ?: return

        _uiState.update {
            it.copy(
                currentSong = song,
                isBuffering = true,
                isPlaying = false,
                currentPositionMs = 0,
                durationMs = 0,
                errorMessage = null
            )
        }

        try {
            val localFile = song.localFilePath?.let { File(it) }
            val isOfflinePlayback = localFile != null && localFile.exists() && localFile.length() > 0
            val uriToPlay = if (isOfflinePlayback) {
                Log.d("AudioPlayerManager", "Playing from offline storage: ${localFile!!.absolutePath}")
                Uri.fromFile(localFile)
            } else {
                Log.d("AudioPlayerManager", "Streaming audio online from: ${song.audioUrl}")
                Uri.parse(song.audioUrl)
            }

            val mediaItem = MediaItem.fromUri(uriToPlay)
            player.setMediaItem(mediaItem)
            player.prepare()
            player.playWhenReady = true
        } catch (e: Exception) {
            Log.e("AudioPlayerManager", "Error setting up ExoPlayer", e)
            _uiState.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = "Error opening track: ${e.localizedMessage}"
                )
            }
        }
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        val currentSong = _uiState.value.currentSong

        if (currentSong == null) {
            if (playlist.isNotEmpty()) {
                playSong(playlist.first())
            }
            return
        }

        if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun playNext() {
        val current = _uiState.value.currentSong ?: return
        if (playlist.isEmpty()) return

        val currentIndex = playlist.indexOfFirst { it.id == current.id }
        val nextSong = if (_uiState.value.isShuffle) {
            playlist.random()
        } else if (currentIndex in 0 until playlist.lastIndex) {
            playlist[currentIndex + 1]
        } else {
            playlist.first()
        }
        playSong(nextSong)
    }

    fun playPrevious() {
        val current = _uiState.value.currentSong ?: return
        if (playlist.isEmpty()) return

        val currentIndex = playlist.indexOfFirst { it.id == current.id }
        val prevSong = if (currentIndex > 0) {
            playlist[currentIndex - 1]
        } else {
            playlist.last()
        }
        playSong(prevSong)
    }

    fun seekTo(positionMs: Int) {
        exoPlayer?.seekTo(positionMs.toLong())
        _uiState.update { it.copy(currentPositionMs = positionMs) }
    }

    fun toggleShuffle() {
        _uiState.update { it.copy(isShuffle = !it.isShuffle) }
    }

    fun toggleRepeat() {
        _uiState.update { it.copy(isRepeat = !it.isRepeat) }
    }

    private fun startProgressTracker() {
        stopProgressTracker()
        progressJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                exoPlayer?.let { player ->
                    if (player.isPlaying) {
                        _uiState.update {
                            it.copy(
                                currentPositionMs = player.currentPosition.coerceAtLeast(0L).toInt(),
                                durationMs = if (player.duration > 0) player.duration.toInt() else it.durationMs
                            )
                        }
                    }
                }
                delay(500)
            }
        }
    }

    private fun stopProgressTracker() {
        progressJob?.cancel()
        progressJob = null
    }

    fun release() {
        stopProgressTracker()
        exoPlayer?.release()
        exoPlayer = null
    }
}
