package com.example.musikku.ui.library

import com.example.musikku.data.local.dao.PlaylistWithCount
import com.example.musikku.data.local.entity.SongEntity
import com.example.musikku.data.preferences.AppLanguage
import com.example.musikku.data.preferences.AudioQuality
import com.example.musikku.data.preferences.ThemeMode
import com.example.musikku.data.remote.dto.JamendoTrackDto

enum class LibraryTab {
    SONGS,
    FAVORITES,
    PLAYLISTS,
    JAMENDO
}

enum class SongSortOrder(val label: String) {
    TITLE_AZ("Sesuai A-Z"),
    DATE_ADDED("Baru Ditambah"),
    TITLE_ZA("Nama (Z-A)"),
    ARTIST("Artis")
}

enum class ExploreSourceTab {
    YOUTUBE,
    JAMENDO
}

data class YouTubeSearchState(
    val query: String = "",
    val liveQuery: String = "",
    val suggestions: List<String> = emptyList(),
    val instantResults: List<com.example.musikku.data.remote.youtube.YouTubeSearchItemDto> = emptyList(),
    val isLoadingInstant: Boolean = false,
    val results: List<com.example.musikku.data.remote.youtube.YouTubeSearchItemDto> = emptyList(),
    val trendingTracks: List<com.example.musikku.data.remote.youtube.YouTubeSearchItemDto> = emptyList(),
    val isSearching: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMoreResults: Boolean = true,
    val isLoadingStreamId: String? = null,
    val errorMessage: String? = null,
    val downloadingIds: Set<Long> = emptySet(),
    val downloadProgress: Map<Long, Int> = emptyMap(),
    val downloadedIds: Set<Long> = emptySet()
)

data class JamendoSearchState(
    val query: String = "",
    val results: List<JamendoTrackDto> = emptyList(),
    val popularTracks: List<JamendoTrackDto> = emptyList(),
    val isSearching: Boolean = false,
    val errorMessage: String? = null,
    val downloadingIds: Set<Long> = emptySet(),
    val downloadProgress: Map<Long, Int> = emptyMap(),
    val downloadedIds: Set<Long> = emptySet()
)

data class SpotifyImportState(
    val isImporting: Boolean = false,
    val result: com.example.musikku.data.repository.SpotifyImportResult? = null,
    val errorMessage: String? = null,
    val isLoadingTrackId: String? = null
)

/** State untuk akun Spotify pengguna yang tersinkronisasi (Tahap 3). */
data class SpotifyAccountState(
    val isConnected: Boolean = false,
    val isLoading: Boolean = false,
    val profile: com.example.musikku.data.repository.SpotifyUserProfile? = null,
    val userPlaylists: List<com.example.musikku.data.repository.SpotifyUserPlaylist> = emptyList(),
    val isSyncingLikedSongs: Boolean = false,
    val syncingPlaylistId: String? = null,
    val likedSongsCount: Int = 0,
    val errorMessage: String? = null
)

/** State untuk LibraryScreen mencakup Semua Lagu, Favorit, Playlist, YouTube Music, dan Jamendo. */
data class LibraryUiState(
    val songs: List<SongEntity> = emptyList(),
    val favoriteSongs: List<SongEntity> = emptyList(),
    val favoriteSongIds: Set<Long> = emptySet(),
    val playlists: List<PlaylistWithCount> = emptyList(),
    val selectedTab: LibraryTab = LibraryTab.SONGS,
    val searchQuery: String = "",
    val exploreSourceTab: ExploreSourceTab = ExploreSourceTab.YOUTUBE,
    val youTubeState: YouTubeSearchState = YouTubeSearchState(),
    val jamendoState: JamendoSearchState = JamendoSearchState(),
    val spotifyImportState: SpotifyImportState = SpotifyImportState(),
    val spotifyAccountState: SpotifyAccountState = SpotifyAccountState(),
    val isOnline: Boolean = true,
    val downloadOnlyWifi: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val audioQuality: AudioQuality = AudioQuality.HIGH,
    val sortOrder: SongSortOrder = SongSortOrder.TITLE_AZ,
    val recentSearches: List<String> = emptyList(),
    val recentlyPlayedSongs: List<SongEntity> = emptyList(),
    val userName: String = "",
    val userAvatarUri: String = "",
    val userBio: String = "",
    val listeningStats: com.example.musikku.data.repository.ListeningTimeStats = com.example.musikku.data.repository.ListeningTimeStats(),
    val isLoading: Boolean = true,
    val isEmpty: Boolean = false
)
