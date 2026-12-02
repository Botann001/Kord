package com.example.musikku.ui.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import com.example.musikku.ui.common.SongAlbumArt
import com.example.musikku.ui.common.LiveEqualizerIndicator
import com.example.musikku.ui.common.rememberSheetScrollBlocker
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.musikku.R
import com.example.musikku.data.local.dao.PlaylistWithCount
import com.example.musikku.data.local.entity.SongEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailSheet(
    playlist: PlaylistWithCount,
    songs: List<SongEntity>,
    currentSongId: Long?,
    onDismiss: () -> Unit,
    onPlayAll: (songs: List<SongEntity>, startIndex: Int) -> Unit,
    onRemoveSong: (songId: Long) -> Unit,
    onDeletePlaylist: () -> Unit,
    onRenamePlaylist: (newName: String) -> Unit = {},
    downloadingIds: Set<Long> = emptySet(),
    downloadProgress: Map<Long, Int> = emptyMap(),
    onPlayNext: (SongEntity) -> Unit = {},
    onAddToQueue: (SongEntity) -> Unit = {},
    onDownloadSong: (SongEntity) -> Unit = {},
    onDownloadAllOffline: (List<SongEntity>) -> Unit = {},
    onCancelDownloadSong: (SongEntity) -> Unit = {},
    onCancelAllDownloads: (List<SongEntity>) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showRenameDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredSongs = remember(songs, searchQuery) {
        if (searchQuery.isBlank()) songs
        else {
            val q = searchQuery.trim().lowercase()
            songs.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q)
            }
        }
    }
    val onlineSongs = remember(songs) {
        songs.filter { it.source != "LOCAL" && it.source != "DOWNLOADED" }
    }
    val activeDownloadCount = remember(onlineSongs, downloadingIds) {
        onlineSongs.count { downloadingIds.contains(it.id) }
    }

    if (showRenameDialog) {
        RenamePlaylistDialog(
            initialName = playlist.name,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                onRenamePlaylist(newName)
                showRenameDialog = false
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 20.dp)
        ) {
            // Header Playlist
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.playlist_song_count, songs.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = { showRenameDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = stringResource(R.string.playlist_rename),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = onDeletePlaylist) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(R.string.playlist_delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }

                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.settings_close)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Pencarian dalam Playlist + Tombol Putar / Acak / Unduh Semua Offline
            if (songs.isNotEmpty()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.playlist_search_hint)) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.playlist_clear_search))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                val playTargets = filteredSongs.ifEmpty { songs }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onPlayAll(playTargets, 0) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_play_all))
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    OutlinedButton(
                        onClick = {
                            val shuffled = playTargets.shuffled()
                            onPlayAll(shuffled, 0)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Shuffle, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_shuffle))
                    }
                }

                if (onlineSongs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    if (activeDownloadCount > 0) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { onDownloadAllOffline(onlineSongs) },
                                enabled = activeDownloadCount < onlineSongs.size,
                                modifier = Modifier.weight(1f)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.playlist_downloading_progress, activeDownloadCount, onlineSongs.size),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = { onCancelAllDownloads(onlineSongs) }
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = stringResource(R.string.menu_cancel_download),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.playlist_cancel_all_downloads, activeDownloadCount))
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onDownloadAllOffline(onlineSongs) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.playlist_download_all_offline, onlineSongs.size))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Daftar Lagu dalam Playlist
            if (songs.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.playlist_empty_songs),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (filteredSongs.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.search_no_matching_songs, searchQuery),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val sheetScrollBlocker = rememberSheetScrollBlocker()
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .nestedScroll(sheetScrollBlocker)
                ) {
                    itemsIndexed(items = filteredSongs, key = { index, song -> "${song.id}_$index" }) { index, song ->
                        val isPlaying = song.id == currentSongId
                        val isDownloading = downloadingIds.contains(song.id)
                        val progress = downloadProgress[song.id]
                        val isOffline = song.source == "LOCAL" || song.source == "DOWNLOADED"
                        var showMenu by remember { mutableStateOf(false) }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isPlaying) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    else MaterialTheme.colorScheme.surface
                                )
                                .clickable { onPlayAll(filteredSongs, index) }
                                .padding(vertical = 8.dp, horizontal = 8.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                SongAlbumArt(
                                    albumArtUri = song.albumArtUri,
                                    title = song.title,
                                    modifier = Modifier.matchParentSize(),
                                    iconSize = 20.dp
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = song.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (song.source == "DOWNLOADED") {
                                        Text(
                                            text = stringResource(R.string.badge_offline),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFF3F4F6)
                                        )
                                    } else if (song.source == "YOUTUBE") {
                                        Text(
                                            text = stringResource(R.string.badge_online),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (isPlaying) {
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    LiveEqualizerIndicator(
                                        isPlaying = true,
                                        tint = MaterialTheme.colorScheme.primary,
                                        maxHeight = 14.dp,
                                        barWidth = 2.5.dp,
                                        spacing = 2.dp
                                    )
                                }
                            }

                            if (isDownloading) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .clip(CircleShape)
                                        .clickable { onCancelDownloadSong(song) }
                                        .padding(6.dp)
                                ) {
                                    if (progress != null && progress > 0) {
                                        CircularProgressIndicator(
                                            progress = { (progress / 100f).coerceIn(0f, 1f) },
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.dp
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.menu_cancel_download),
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }

                            Box {
                                IconButton(onClick = { showMenu = true }) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = stringResource(R.string.song_options),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.menu_play_next)) },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null)
                                        },
                                        onClick = {
                                            showMenu = false
                                            onPlayNext(song)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.menu_add_to_queue)) },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null)
                                        },
                                        onClick = {
                                            showMenu = false
                                            onAddToQueue(song)
                                        }
                                    )
                                    if (isDownloading) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.menu_cancel_download)) },
                                            leadingIcon = {
                                                Icon(Icons.Default.Close, contentDescription = null)
                                            },
                                            onClick = {
                                                showMenu = false
                                                onCancelDownloadSong(song)
                                            }
                                        )
                                    } else if (!isOffline) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.menu_download_offline)) },
                                            leadingIcon = {
                                                Icon(Icons.Default.Download, contentDescription = null)
                                            },
                                            onClick = {
                                                showMenu = false
                                                onDownloadSong(song)
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.menu_remove_from_playlist)) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            showMenu = false
                                            onRemoveSong(song.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
