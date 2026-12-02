package com.example.musikku.data.repository

import com.example.musikku.data.local.dao.FavoriteDao
import com.example.musikku.data.local.dao.PlaylistDao
import com.example.musikku.data.local.dao.PlaylistWithCount
import com.example.musikku.data.local.dao.SongDao
import com.example.musikku.data.local.entity.FavoriteEntity
import com.example.musikku.data.local.entity.PlaylistEntity
import com.example.musikku.data.local.entity.PlaylistSongEntity
import com.example.musikku.data.local.entity.SongEntity
import com.example.musikku.data.scanner.MusicScanner
import com.example.musikku.data.remote.youtube.toSongEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Single source of truth untuk data lagu, favorit, dan playlist.
 * Menggabungkan MusicScanner (MediaStore) → Room (cache).
 */
class MusicRepository(
    private val songDao: SongDao,
    private val favoriteDao: FavoriteDao,
    private val playlistDao: PlaylistDao,
    private val musicScanner: MusicScanner
) {

    /** Reactive stream semua lagu dari Room. */
    val allSongs: Flow<List<SongEntity>> = songDao.getAllSongs()

    /** Cari lagu berdasarkan judul, artis, atau album. */
    fun searchSongs(query: String): Flow<List<SongEntity>> = songDao.searchSongs(query)

    /**
     * Scan MediaStore → simpan ke Room → hapus entri yang sudah tidak ada.
     * Dijalankan di Dispatchers.IO karena query MediaStore bisa lambat.
     */
    suspend fun refreshFromDevice() = withContext(Dispatchers.IO) {
        // Hapus audio obrolan / WhatsApp yang sebelumnya sempat tersimpan
        songDao.deleteWhatsAppAudios()
        // Bersihkan lagu streaming online sementara agar Library tetap bersih
        songDao.deleteOrphanOnlineSongs()

        val scanned = musicScanner.scanAll()
        // Ambil daftar favorit dan custom album art yang ada agar tidak terhapus saat rescan
        val currentFavIds = songDao.getFavoriteSongIds().first().toSet()
        val existingSongs = songDao.getAllSongs().first().associateBy { it.id }
        val songsToInsert = scanned.map { song ->
            val existing = existingSongs[song.id]
            var updated = if (currentFavIds.contains(song.id)) song.copy(isFavorite = true) else song
            if (existing != null && existing.albumArtUri.startsWith("file://")) {
                updated = updated.copy(albumArtUri = existing.albumArtUri)
            }
            updated
        }
        songDao.insertAll(songsToInsert)
        // Hapus baris lama yang file-nya sudah dihapus user
        val validIds = scanned.map { it.id }
        songDao.deleteStale(validIds)
    }

    /** Update URI album cover lagu di database. */
    suspend fun updateSongAlbumArt(songId: Long, albumArtUri: String) = withContext(Dispatchers.IO) {
        songDao.updateAlbumArt(songId, albumArtUri)
    }

    // ─── Favorit ────────────────────────────────────────────────────────────────

    val favoriteSongs: Flow<List<SongEntity>> = songDao.getFavoriteSongs()

    val favoriteSongIds: Flow<List<Long>> = songDao.getFavoriteSongIds()

    private val _cachedFavoriteIds = ConcurrentHashMap.newKeySet<Long>()
    val cachedFavoriteIds: Set<Long> get() = _cachedFavoriteIds

    init {
        CoroutineScope(Dispatchers.IO).launch {
            favoriteSongIds.collect { ids ->
                _cachedFavoriteIds.clear()
                _cachedFavoriteIds.addAll(ids)
            }
        }
    }

    fun isFavoriteCached(songId: Long): Boolean = _cachedFavoriteIds.contains(songId)

    fun isFavorite(songId: Long): Flow<Boolean> =
        songDao.isFavorite(songId).map { it == true }

    suspend fun toggleFavorite(songId: Long, fallbackSong: SongEntity? = null) = withContext(Dispatchers.IO) {
        val existingSong = songDao.getSongById(songId)
        if (existingSong == null && fallbackSong != null) {
            // Lagu online (YouTube/Jamendo) belum tersimpan di database lokal, simpan sebagai favorit
            val favSong = fallbackSong.copy(isFavorite = true)
            songDao.insertAll(listOf(favSong))
            favoriteDao.addFavorite(FavoriteEntity(songId = songId))
            _cachedFavoriteIds.add(songId)
            return@withContext
        }

        val isFav = _cachedFavoriteIds.contains(songId) || songDao.getFavoriteSongIds().first().contains(songId)
        val newStatus = !isFav
        // Perbarui flag favorit di tabel songs
        songDao.updateFavorite(songId, newStatus)
        // Sinkronkan juga ke tabel favorites untuk konsistensi relasional
        if (newStatus) {
            favoriteDao.addFavorite(FavoriteEntity(songId = songId))
            _cachedFavoriteIds.add(songId)
        } else {
            favoriteDao.removeFavorite(songId)
            _cachedFavoriteIds.remove(songId)
            // Bersihkan lagu online yang tidak berada di playlist dan bukan favorit lagi
            if (existingSong?.source == "YOUTUBE") {
                songDao.deleteOrphanOnlineSongs()
            }
        }
    }

    /**
     * Menambahkan atau menghapus lagu dari hasil pencarian YouTube ke daftar Favorit.
     */
    suspend fun toggleYouTubeFavorite(track: com.example.musikku.data.remote.youtube.YouTubeSearchItemDto) = withContext(Dispatchers.IO) {
        val safeId = (track.videoId.hashCode().toLong().let { if (it < 0) -it else it })
        val existing = songDao.getSongById(safeId)
        if (existing == null) {
            val song = track.toSongEntity().copy(isFavorite = true)
            songDao.insertAll(listOf(song))
            favoriteDao.addFavorite(FavoriteEntity(songId = safeId))
        } else {
            toggleFavorite(safeId, existing)
        }
    }

    // ─── Playlist ───────────────────────────────────────────────────────────────

    val playlistsWithCount: Flow<List<PlaylistWithCount>> = playlistDao.getPlaylistsWithCount()

    fun getSongsForPlaylist(playlistId: Long): Flow<List<SongEntity>> =
        playlistDao.getSongsForPlaylist(playlistId)

    suspend fun createPlaylist(name: String): Long = withContext(Dispatchers.IO) {
        playlistDao.insertPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) = withContext(Dispatchers.IO) {
        playlistDao.renamePlaylist(playlistId, newName.trim())
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        playlistDao.deletePlaylistCascade(playlistId)
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) = withContext(Dispatchers.IO) {
        val nextOrder = playlistDao.getNextOrderIndex(playlistId)
        playlistDao.addSongToPlaylist(
            PlaylistSongEntity(
                playlistId = playlistId,
                songId = songId,
                orderIndex = nextOrder
            )
        )
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) = withContext(Dispatchers.IO) {
        playlistDao.removeSongFromPlaylist(playlistId, songId)
    }

    /**
     * Hapus lagu sepenuhnya dari database (tabel songs, favorites, dan playlist_songs).
     */
    suspend fun deleteSong(songId: Long) = withContext(Dispatchers.IO) {
        songDao.deleteSongById(songId)
        favoriteDao.removeFavorite(songId)
        playlistDao.removeSongFromAllPlaylists(songId)
    }

    /** Simpan lagu streaming online agar dapat dimasukkan ke playlist lokal. */
    suspend fun saveOnlineSongForPlaylist(song: SongEntity) = withContext(Dispatchers.IO) {
        songDao.insertAll(listOf(song))
    }

    /** Bersihkan lagu streaming online yang tidak terkait dengan playlist manapun. */
    suspend fun cleanOrphanOnlineSongs() = withContext(Dispatchers.IO) {
        songDao.deleteOrphanOnlineSongs()
    }

    /** Ambil daftar entitas lagu berdasarkan ID. */
    suspend fun getSongsByIds(ids: List<Long>): List<SongEntity> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) emptyList() else songDao.getSongsByIds(ids)
    }
}

/** Alias SongRepository untuk kesesuaian dengan penamaan spesifikasi */
typealias SongRepository = MusicRepository
