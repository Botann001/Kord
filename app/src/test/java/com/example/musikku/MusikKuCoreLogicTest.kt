package com.example.musikku

import com.example.musikku.data.local.entity.SongEntity
import com.example.musikku.data.preferences.SettingsRepository
import com.example.musikku.data.repository.SpotifyLinkType
import com.example.musikku.data.repository.SpotifyRepository
import com.example.musikku.data.worker.DownloadSongWorker
import com.example.musikku.ui.library.AppBottomTab
import com.example.musikku.ui.library.LibraryViewModel
import com.example.musikku.ui.library.TabBackStackHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit test deterministik (tanpa ketergantungan jaringan / Android Context)
 * untuk logika inti parsing Spotify, riwayat Baru Diputar, navigasi backstack tab,
 * dan manajemen status unduhan.
 */
class MusikKuCoreLogicTest {

    @Test
    fun parseSpotifyLink_validUrlsAndUris_returnsExpectedTypeAndId() {
        assertEquals(
            Pair(SpotifyLinkType.TRACK, "4uLU6hMCjMI75M1A2tKUQC"),
            SpotifyRepository.parseSpotifyLink("https://open.spotify.com/track/4uLU6hMCjMI75M1A2tKUQC?si=abc123")
        )
        assertEquals(
            Pair(SpotifyLinkType.PLAYLIST, "37i9dQZF1DXcBWIGoYBM5M"),
            SpotifyRepository.parseSpotifyLink("https://open.spotify.com/intl-id/playlist/37i9dQZF1DXcBWIGoYBM5M")
        )
        assertEquals(
            Pair(SpotifyLinkType.PLAYLIST, "37i9dQZF1DX0XUsuxWHRQd"),
            SpotifyRepository.parseSpotifyLink("https://open.spotify.com/user/spotify/playlist/37i9dQZF1DX0XUsuxWHRQd")
        )
        assertEquals(
            Pair(SpotifyLinkType.ALBUM, "1ATL5GLyefJaxhQzSPVrLX"),
            SpotifyRepository.parseSpotifyLink("https://play.spotify.com/album/1ATL5GLyefJaxhQzSPVrLX")
        )
        assertEquals(
            Pair(SpotifyLinkType.TRACK, "6habFhsOp2NvshLv26DqMb"),
            SpotifyRepository.parseSpotifyLink("spotify:track:6habFhsOp2NvshLv26DqMb")
        )
    }

    @Test
    fun parseSpotifyLink_invalidInput_returnsNullAndFalse() {
        assertFalse(SpotifyRepository.isSpotifyLink(""))
        assertFalse(SpotifyRepository.isSpotifyLink("https://music.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertNull(SpotifyRepository.parseSpotifyLink("not a link"))
        assertTrue(SpotifyRepository.isSpotifyLink("  https://open.spotify.com/album/123ABC  "))
    }

    @Test
    fun recentlyPlayedIds_deduplicatesMovesToFrontAndCapsAtLimit() {
        var raw = ""
        for (id in 1L..35L) {
            raw = SettingsRepository.prependRecentId(raw, id)
        }
        val parsed = SettingsRepository.parseRecentIds(raw)
        assertEquals(30, parsed.size)
        assertEquals(35L, parsed.first())
        assertEquals(6L, parsed.last())

        // Putar ulang lagu ID 10 harus memindahkannya ke paling depan tanpa duplikasi
        val replayed = SettingsRepository.parseRecentIds(SettingsRepository.prependRecentId(raw, 10L))
        assertEquals(30, replayed.size)
        assertEquals(10L, replayed.first())
        assertEquals(1, replayed.count { it == 10L })
    }

    @Test
    fun tabBackStackHelper_navigatesAndPopsInReverseOrder() {
        val stack = mutableListOf<AppBottomTab>()
        var current = AppBottomTab.BERANDA

        // Beranda -> Pustaka -> Search
        current = TabBackStackHelper.navigate(current, AppBottomTab.PUSTAKA, stack)
        assertEquals(AppBottomTab.PUSTAKA, current)
        assertEquals(listOf(AppBottomTab.BERANDA), stack)

        current = TabBackStackHelper.navigate(current, AppBottomTab.SEARCH, stack)
        assertEquals(AppBottomTab.SEARCH, current)
        assertEquals(listOf(AppBottomTab.BERANDA, AppBottomTab.PUSTAKA), stack)

        // Back dari Search harus kembali ke Pustaka, lalu ke Beranda
        current = TabBackStackHelper.pop(stack)
        assertEquals(AppBottomTab.PUSTAKA, current)
        current = TabBackStackHelper.pop(stack)
        assertEquals(AppBottomTab.BERANDA, current)
        assertTrue(stack.isEmpty())

        // Navigasi ke Beranda langsung membersihkan stack
        current = TabBackStackHelper.navigate(current, AppBottomTab.SEARCH, stack)
        current = TabBackStackHelper.navigate(current, AppBottomTab.BERANDA, stack)
        assertEquals(AppBottomTab.BERANDA, current)
        assertTrue(stack.isEmpty())
    }

    @Test
    fun filterOfflineDownloadTargets_skipsLocalDownloadedAndActiveDownloads() {
        val local = fakeSong(1L, "LOCAL")
        val downloaded = fakeSong(2L, "DOWNLOADED")
        val onlineActive = fakeSong(3L, "YOUTUBE")
        val onlinePending = fakeSong(4L, "YOUTUBE")

        val targets = LibraryViewModel.filterOfflineDownloadTargets(
            songs = listOf(local, downloaded, onlineActive, onlinePending),
            downloadingIds = setOf(3L)
        )
        assertEquals(listOf(4L), targets.map { it.id })
    }

    @Test
    fun clearFinishedDownloads_removesCompletedIdsFromDownloadingSet() {
        val currentDownloading = setOf(10L, 20L, 30L)
        val previousActive = setOf(10L, 20L)
        val activeNow = mapOf(20L to 65) // 10L baru selesai & hilang dari active map

        val updated = LibraryViewModel.clearFinishedDownloads(
            currentDownloadingIds = currentDownloading,
            previousActiveIds = previousActive,
            activeProgressMap = activeNow
        )
        assertEquals(setOf(20L, 30L), updated)
    }

    @Test
    fun cancelPendingDownloads_removesTargetedIdsAndProgressEntries() {
        val (ids, progress) = LibraryViewModel.cancelPendingDownloads(
            currentDownloadingIds = setOf(10L, 20L, 30L),
            currentProgressMap = mapOf(10L to 40, 20L to 75, 30L to 5),
            targetSongIds = setOf(10L, 30L)
        )
        assertEquals(setOf(20L), ids)
        assertEquals(mapOf(20L to 75), progress)
    }

    @Test
    fun notificationIdForSong_returnsNonZeroPositiveInt() {
        assertEquals(1001, DownloadSongWorker.notificationIdForSong(0L))
        assertTrue(DownloadSongWorker.notificationIdForSong(-987654321L) > 0)
        assertTrue(DownloadSongWorker.notificationIdForSong(Long.MIN_VALUE) > 0)
    }

    private fun fakeSong(id: Long, source: String) = SongEntity(
        id = id,
        title = "Song $id",
        artist = "Artist $id",
        album = "Album $id",
        duration = 180_000L,
        contentUri = "https://example.com/$id",
        albumArtUri = "",
        dateAdded = 1_700_000_000L,
        size = 1024L,
        source = source
    )
}
