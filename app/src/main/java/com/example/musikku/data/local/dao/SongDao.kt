package com.example.musikku.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.musikku.data.local.entity.SongEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {

    /** Ambil semua lagu lokal dan unduhan di perangkat, urut berdasarkan judul A-Z. */
    @Query("SELECT * FROM songs WHERE source IN ('LOCAL', 'DOWNLOADED') ORDER BY title COLLATE NOCASE ASC")
    fun getAllSongs(): Flow<List<SongEntity>>

    /** Cari lagu lokal dan unduhan berdasarkan judul, artis, atau album. */
    @Query(
        """
        SELECT * FROM songs
        WHERE source IN ('LOCAL', 'DOWNLOADED')
           AND (title LIKE '%' || :query || '%'
           OR artist LIKE '%' || :query || '%'
           OR album LIKE '%' || :query || '%')
        ORDER BY title COLLATE NOCASE ASC
        """
    )
    fun searchSongs(query: String): Flow<List<SongEntity>>

    /**
     * Sisipkan / ganti semua lagu sekaligus.
     * REPLACE strategy agar data selalu up-to-date setelah rescan.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(songs: List<SongEntity>)

    /** Hapus lagu lokal yang ID-nya tidak ada di daftar terbaru (file sudah dihapus dari penyimpanan perangkat). */
    @Query("DELETE FROM songs WHERE source = 'LOCAL' AND id NOT IN (:validIds)")
    suspend fun deleteStale(validIds: List<Long>)

    /** Hapus lagu spesifik berdasarkan ID (misalnya saat pengguna menghapus lagu unduhan). */
    @Query("DELETE FROM songs WHERE id = :songId")
    suspend fun deleteSongById(songId: Long)

    /** Ambil satu entitas lagu berdasarkan ID. */
    @Query("SELECT * FROM songs WHERE id = :songId LIMIT 1")
    suspend fun getSongById(songId: Long): SongEntity?

    /** Ambil daftar lagu berdasarkan sekumpulan ID. */
    @Query("SELECT * FROM songs WHERE id IN (:ids)")
    suspend fun getSongsByIds(ids: List<Long>): List<SongEntity>

    /** Ambil semua lagu hasil unduhan dari Jamendo. */
    @Query("SELECT * FROM songs WHERE source = 'DOWNLOADED' ORDER BY dateAdded DESC")
    fun getDownloadedSongs(): Flow<List<SongEntity>>

    /** Ambil ID semua lagu hasil unduhan dari Jamendo. */
    @Query("SELECT id FROM songs WHERE source = 'DOWNLOADED'")
    fun getDownloadedSongIds(): Flow<List<Long>>

    /** Update flag isFavorite lagu. */
    @Query("UPDATE songs SET isFavorite = :isFavorite WHERE id = :songId")
    suspend fun updateFavorite(songId: Long, isFavorite: Boolean)

    /** Ambil semua lagu favorit (lokal, unduhan, dan YouTube) langsung dari tabel songs berdasarkan flag isFavorite. */
    @Query("SELECT * FROM songs WHERE isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    fun getFavoriteSongs(): Flow<List<SongEntity>>

    /** Ambil semua ID lagu favorit. */
    @Query("SELECT id FROM songs WHERE isFavorite = 1")
    fun getFavoriteSongIds(): Flow<List<Long>>

    /** Cek status favorit lagu. */
    @Query("SELECT isFavorite FROM songs WHERE id = :songId")
    fun isFavorite(songId: Long): Flow<Boolean?>

    /** Update URI cover album lagu. */
    @Query("UPDATE songs SET albumArtUri = :albumArtUri WHERE id = :songId")
    suspend fun updateAlbumArt(songId: Long, albumArtUri: String)

    /** Hapus file audio obrolan seperti WhatsApp yang sebelumnya tersimpan */
    @Query("DELETE FROM songs WHERE source = 'LOCAL' AND (title LIKE 'AUD-%-WA%' OR title LIKE 'PTT-%-WA%' OR title LIKE 'AUD-%' OR title LIKE 'PTT-%' OR (filePath IS NOT NULL AND (filePath LIKE '%WhatsApp%' OR filePath LIKE '%Telegram%')))")
    suspend fun deleteWhatsAppAudios()

    /** Hapus lagu streaming online sementara (YOUTUBE) yang tidak berada di playlist manapun dan bukan favorit. */
    @Query("DELETE FROM songs WHERE source = 'YOUTUBE' AND isFavorite = 0 AND id NOT IN (SELECT songId FROM playlist_songs)")
    suspend fun deleteOrphanOnlineSongs()
}
