package com.example.ui.dialogs

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.ui.components.MusicNoteBadge
import com.example.ui.theme.LightGreenHeaderDark
import com.example.ui.theme.PinkAccent

@Composable
fun SongOptionsDialog(
    song: Song,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onDownload: (() -> Unit)? = null,
    onDeleteDownload: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showPlaylistPicker by remember { mutableStateOf(false) }

    if (showPlaylistPicker) {
        AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            title = { Text("Add to Playlist", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(playlists) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAddToPlaylist(pl.id)
                                    showPlaylistPicker = false
                                }
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlaylistAdd,
                                contentDescription = null,
                                tint = PinkAccent,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(text = pl.name, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Text(text = "${pl.itemCount} songs", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistPicker = false }) {
                    Text("Cancel")
                }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                MusicNoteBadge(
                    size = 40.dp,
                    artworkUrl = song.artworkUrl,
                    contentDescription = song.title
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                DialogOptionRow(
                    icon = Icons.Default.PlayArrow,
                    title = "Play Now",
                    onClick = onPlay,
                    testTag = "dialog_opt_play"
                )

                if (song.isDownloaded) {
                    DialogOptionRow(
                        icon = Icons.Default.DownloadDone,
                        iconTint = LightGreenHeaderDark,
                        title = "Saved in Download/rwezoblic (Offline Ready)",
                        onClick = onPlay,
                        testTag = "dialog_opt_downloaded_status"
                    )

                    if (onDeleteDownload != null) {
                        DialogOptionRow(
                            icon = Icons.Default.DeleteOutline,
                            iconTint = MaterialTheme.colorScheme.error,
                            title = "Delete from offline storage",
                            onClick = onDeleteDownload,
                            testTag = "dialog_opt_delete_download"
                        )
                    }
                } else if (onDownload != null) {
                    DialogOptionRow(
                        icon = Icons.Default.Download,
                        iconTint = LightGreenHeaderDark,
                        title = "Download to Download/rwezoblic",
                        onClick = onDownload,
                        testTag = "dialog_opt_download"
                    )
                }

                DialogOptionRow(
                    icon = Icons.Default.PlaylistAdd,
                    title = "Add to Playlist",
                    onClick = { showPlaylistPicker = true },
                    testTag = "dialog_opt_add_playlist"
                )

                DialogOptionRow(
                    icon = if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    iconTint = if (song.isFavorite) Color.Red else PinkAccent,
                    title = if (song.isFavorite) "Remove from Favorites" else "Add to Favorites",
                    onClick = onToggleFavorite,
                    testTag = "dialog_opt_favorite"
                )

                DialogOptionRow(
                    icon = Icons.Default.Share,
                    title = "Share Song",
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, song.title)
                            putExtra(Intent.EXTRA_TEXT, "Listen to ${song.title} on https://rwezoblic.com")
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share"))
                        onDismiss()
                    },
                    testTag = "dialog_opt_share"
                )

                DialogOptionRow(
                    icon = Icons.Default.OpenInBrowser,
                    title = "View on rwezoblic.com",
                    onClick = {
                        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(song.postUrl))
                        context.startActivity(browserIntent)
                        onDismiss()
                    },
                    testTag = "dialog_opt_web"
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.testTag("song_options_dialog")
    )
}

@Composable
private fun DialogOptionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    testTag: String,
    iconTint: Color = PinkAccent
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
