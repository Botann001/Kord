package com.example.musikku

import com.example.musikku.data.local.entity.SongEntity
import com.example.musikku.data.preferences.AudioQuality
import com.example.musikku.data.preferences.SettingsRepository
import com.example.musikku.data.remote.youtube.YouTubeSearchItemDto
import com.example.musikku.data.remote.youtube.YouTubeThumbnailDto
import com.example.musikku.data.repository.SpotifyLinkType
import com.example.musikku.data.repository.SpotifyRepository
import com.example.musikku.data.repository.YouTubeAudioCandidate
import com.example.musikku.data.repository.YouTubeMusicRepository
import com.example.musikku.data.worker.DownloadSongWorker
import com.example.musikku.playback.QueueShuffleHelper
import com.example.musikku.ui.library.AppBottomTab
import com.example.musikku.ui.library.LibraryViewModel
import com.example.musikku.ui.library.TabBackStackHelper
import com.example.musikku.ui.player.NowPlayingUiHelper
import com.example.musikku.ui.player.QueueReorderHelper
import com.example.musikku.util.YouTubeArtworkUtils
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

    @Test
    fun youtubeArtwork_extractVideoId_parsesSupportedFormatsAndIgnoresOtherUrls() {
        assertEquals(
            "dQw4w9WgXcQ",
            YouTubeArtworkUtils.extractVideoId("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg")
        )
        assertEquals(
            "abc_123-XYZ",
            YouTubeArtworkUtils.extractVideoId("https://i9.ytimg.com/vi_webp/abc_123-XYZ/maxresdefault.webp?sqp=123")
        )
        assertEquals(
            "9bZkp7q19f0",
            YouTubeArtworkUtils.extractVideoId("https://img.youtube.com/vi/9bZkp7q19f0/sddefault.jpg")
        )
        assertNull(YouTubeArtworkUtils.extractVideoId("https://lh3.googleusercontent.com/cover.jpg"))
        assertNull(YouTubeArtworkUtils.extractVideoId("https://img.jamendo.com/albums/s123/covers/1.500.jpg"))
        assertNull(YouTubeArtworkUtils.extractVideoId(null))
    }

    @Test
    fun youtubeArtwork_letterboxCrop_trimsSymmetric4x3BlackBars() {
        val width = 480
        val height = 360
        val barHeight = 45
        val rect = YouTubeArtworkUtils.calculateLetterboxCropRect(width, height) { _, y ->
            if (y < barHeight || y >= height - barHeight) 0xFF000000.toInt() else 0xFFD03030.toInt()
        }
        assertTrue(rect != null)
        assertEquals(0, rect!!.left)
        assertEquals(width, rect.width)
        assertTrue(rect.top >= barHeight)
        assertTrue(rect.height <= height - barHeight * 2)
    }

    @Test
    fun youtubeArtwork_letterboxCrop_keepsClean16x9AsymmetricAndAllBlackImages() {
        // 1. Clean 16:9 image with bright content edge-to-edge -> no crop
        val clean = YouTubeArtworkUtils.calculateLetterboxCropRect(1280, 720) { _, _ -> 0xFF336699.toInt() }
        assertNull(clean)

        // 2. Dark sky on top only (asymmetric) -> no crop
        val asymmetric = YouTubeArtworkUtils.calculateLetterboxCropRect(480, 360) { _, y ->
            if (y < 50) 0xFF050505.toInt() else 0xFFCCCCCC.toInt()
        }
        assertNull(asymmetric)

        // 3. All-black album cover -> guard keeps it untouched
        val allBlack = YouTubeArtworkUtils.calculateLetterboxCropRect(480, 360) { _, _ -> 0xFF020202.toInt() }
        assertNull(allBlack)
    }

    @Test
    fun youtubeSearchItem_thumbnailUrl_prefersSquareArtworkElseMaxRes() {
        val squareItem = YouTubeSearchItemDto(
            videoId = "dQw4w9WgXcQ",
            videoThumbnails = listOf(
                YouTubeThumbnailDto(url = "https://lh3.googleusercontent.com/square544", width = 544, height = 544)
            )
        )
        assertEquals("https://lh3.googleusercontent.com/square544", squareItem.thumbnailUrl)

        val fallbackItem = YouTubeSearchItemDto(
            videoId = "dQw4w9WgXcQ",
            videoThumbnails = listOf(
                YouTubeThumbnailDto(url = "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", width = 480, height = 360)
            )
        )
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg", fallbackItem.thumbnailUrl)
    }

    @Test
    fun sanitizeSearchSuggestions_trimsDeduplicatesCaseInsensitivelyAndCaps() {
        val raw = listOf(
            "  clairo ",
            "",
            "Clairo",
            "clairo playlist <3",
            "   ",
            "clairo mf doom",
            "clairo sofia",
            "clairo bags",
            "clairo amoeba"
        )
        val cleaned = LibraryViewModel.sanitizeSearchSuggestions(raw, maxCount = 5)
        assertEquals(
            listOf(
                "clairo",
                "clairo playlist <3",
                "clairo mf doom",
                "clairo sofia",
                "clairo bags"
            ),
            cleaned
        )
    }

    @Test
    fun selectBestAudioStream_streamingPrioritizesOpusForHigh_aacForStandard_lowForSaver() {
        val aac140 = YouTubeAudioCandidate(140, 128, "audio/mp4", isOpus = false, isM4a = true, url = "https://cdn/140")
        val opus251 = YouTubeAudioCandidate(251, 160, "audio/webm", isOpus = true, isM4a = false, url = "https://cdn/251")
        val opus250 = YouTubeAudioCandidate(250, 70, "audio/webm", isOpus = true, isM4a = false, url = "https://cdn/250")
        val opus249 = YouTubeAudioCandidate(249, 50, "audio/webm", isOpus = true, isM4a = false, url = "https://cdn/249")
        val aac139 = YouTubeAudioCandidate(139, 48, "audio/mp4", isOpus = false, isM4a = true, url = "https://cdn/139")
        val blankUrl = YouTubeAudioCandidate(251, 999, "audio/webm", isOpus = true, isM4a = false, url = "")

        val candidates = listOf(blankUrl, aac139, aac140, opus250, opus251, opus249)

        assertEquals(251, YouTubeMusicRepository.selectBestAudioStream(candidates, AudioQuality.HIGH, forDownload = false)?.itag)
        assertEquals(140, YouTubeMusicRepository.selectBestAudioStream(candidates, AudioQuality.STANDARD, forDownload = false)?.itag)
        assertEquals(249, YouTubeMusicRepository.selectBestAudioStream(candidates, AudioQuality.SAVER, forDownload = false)?.itag)
        assertNull(YouTubeMusicRepository.selectBestAudioStream(listOf(blankUrl), AudioQuality.HIGH, forDownload = false))
    }

    @Test
    fun selectBestAudioStream_forDownloadKeepsM4aCompatibilityAndFallsBackCleanly() {
        val opus251 = YouTubeAudioCandidate(251, 160, "audio/webm", isOpus = true, isM4a = false, url = "https://cdn/251")
        val aac140 = YouTubeAudioCandidate(140, 128, "audio/mp4", isOpus = false, isM4a = true, url = "https://cdn/140")
        val aac139 = YouTubeAudioCandidate(139, 48, "audio/mp4", isOpus = false, isM4a = true, url = "https://cdn/139")

        assertEquals(
            140,
            YouTubeMusicRepository.selectBestAudioStream(listOf(opus251, aac140, aac139), AudioQuality.HIGH, forDownload = true)?.itag
        )
        assertEquals(
            139,
            YouTubeMusicRepository.selectBestAudioStream(listOf(opus251, aac140, aac139), AudioQuality.SAVER, forDownload = true)?.itag
        )
        // Fallback to Opus 251 if no m4a candidate is returned
        assertEquals(
            251,
            YouTubeMusicRepository.selectBestAudioStream(listOf(opus251), AudioQuality.HIGH, forDownload = true)?.itag
        )
    }

    @Test
    fun detectAudioExtension_identifiesWebmOpusM4aAndMp3() {
        assertEquals("webm", DownloadSongWorker.detectAudioExtension("https://rr1.googlevideo.com/videoplayback?itag=251&mime=audio%2Fwebm"))
        assertEquals("webm", DownloadSongWorker.detectAudioExtension("https://inv.example/videoplayback?mime=audio/webm&itag=249"))
        assertEquals("m4a", DownloadSongWorker.detectAudioExtension("https://rr1.googlevideo.com/videoplayback?itag=140&mime=audio%2Fmp4"))
        assertEquals("mp3", DownloadSongWorker.detectAudioExtension("https://prod-1.storage.jamendo.com/?trackid=123&format=mp32"))
    }

    @Test
    fun queueReorderHelper_buildUpcomingEntries_excludesCurrentAndEarlierAndDeduplicatesKeys() {
        val queue = listOf(
            fakeSong(1L, "DOWNLOADED"),
            fakeSong(2L, "DOWNLOADED"),
            fakeSong(3L, "DOWNLOADED"),
            fakeSong(2L, "DOWNLOADED")
        )
        val upcoming = QueueReorderHelper.buildUpcomingEntries(queue, currentIndex = 1)
        assertEquals(2, upcoming.size)
        assertEquals("up_3_0", upcoming[0].stableKey)
        assertEquals(3L, upcoming[0].song.id)
        assertEquals("up_2_0", upcoming[1].stableKey)
        assertEquals(2L, upcoming[1].song.id)

        // Duplicate IDs within upcoming section still get unique stable keys
        val upcomingFromStart = QueueReorderHelper.buildUpcomingEntries(queue, currentIndex = 0)
        assertEquals(listOf("up_2_0", "up_3_0", "up_2_1"), upcomingFromStart.map { it.stableKey })
        assertTrue(QueueReorderHelper.buildUpcomingEntries(queue, currentIndex = 3).isEmpty())
    }

    @Test
    fun queueReorderHelper_reorderList_movesItemUpAndDownAndIgnoresInvalidIndices() {
        val items = listOf("Clairo", "Transform", "boy_pablo", "Jacquees")
        assertEquals(
            listOf("boy_pablo", "Clairo", "Transform", "Jacquees"),
            QueueReorderHelper.reorderList(items, fromIndex = 2, toIndex = 0)
        )
        assertEquals(
            listOf("Transform", "boy_pablo", "Clairo", "Jacquees"),
            QueueReorderHelper.reorderList(items, fromIndex = 0, toIndex = 2)
        )
        assertEquals(items, QueueReorderHelper.reorderList(items, fromIndex = -1, toIndex = 1))
        assertEquals(items, QueueReorderHelper.reorderList(items, fromIndex = 1, toIndex = 99))
        assertEquals(items, QueueReorderHelper.reorderList(items, fromIndex = 1, toIndex = 1))
    }

    @Test
    fun queueReorderHelper_upcomingToQueueIndex_mapsAfterCurrentIndex() {
        // currentIndex = 2, queueSize = 6 -> upcoming[0] is queue[3], upcoming[2] is queue[5]
        assertEquals(3, QueueReorderHelper.upcomingToQueueIndex(0, currentIndex = 2, queueSize = 6))
        assertEquals(5, QueueReorderHelper.upcomingToQueueIndex(2, currentIndex = 2, queueSize = 6))
        assertNull(QueueReorderHelper.upcomingToQueueIndex(3, currentIndex = 2, queueSize = 6))
        assertNull(QueueReorderHelper.upcomingToQueueIndex(-1, currentIndex = 2, queueSize = 6))
    }

    @Test
    fun nowPlayingUiHelper_calculateSeekFraction_clampsAndHandlesZeroWidth() {
        assertEquals(0f, NowPlayingUiHelper.calculateSeekFraction(50f, 0f), 0.0001f)
        assertEquals(0f, NowPlayingUiHelper.calculateSeekFraction(-25f, 200f), 0.0001f)
        assertEquals(1f, NowPlayingUiHelper.calculateSeekFraction(250f, 200f), 0.0001f)
        assertEquals(0.25f, NowPlayingUiHelper.calculateSeekFraction(50f, 200f), 0.0001f)
    }

    @Test
    fun nowPlayingUiHelper_formatSleepTimerPillLabel_formatsIdleMinutesAndCountdown() {
        assertEquals("Timer", NowPlayingUiHelper.formatSleepTimerPillLabel(0L))
        assertEquals("Timer", NowPlayingUiHelper.formatSleepTimerPillLabel(-5L))
        assertEquals("4:32", NowPlayingUiHelper.formatSleepTimerPillLabel(272L))
        assertEquals("15m", NowPlayingUiHelper.formatSleepTimerPillLabel(900L))
    }

    @Test
    fun queueShuffleHelper_shuffleKeepingCurrentFirst_putsCurrentAtZeroAndIncludesAllEarlierTracks() {
        val queue = listOf(
            fakeSong(1L, "DOWNLOADED"),
            fakeSong(2L, "DOWNLOADED"),
            fakeSong(3L, "DOWNLOADED"),
            fakeSong(4L, "DOWNLOADED")
        )
        // Memutar indeks ke-2 (lagu #3) lalu menekan Shuffle
        val (shuffled, newIdx) = QueueShuffleHelper.shuffleKeepingCurrentFirst(
            queue = queue,
            currentIndex = 2,
            random = kotlin.random.Random(42)
        )
        assertEquals(0, newIdx)
        assertEquals(3L, shuffled[0].id)
        assertEquals(4, shuffled.size)
        // Semua 3 lagu lain (termasuk lagu #1 dan #2 sebelumnya) kini masuk ke BERIKUTNYA
        assertEquals(setOf(1L, 2L, 4L), shuffled.drop(1).map { it.id }.toSet())
    }

    @Test
    fun queueShuffleHelper_restoreOriginalOrder_restoresSequencePreservingCurrentAndEdits() {
        val original = listOf(
            fakeSong(1L, "DOWNLOADED"),
            fakeSong(2L, "DOWNLOADED"),
            fakeSong(3L, "DOWNLOADED"),
            fakeSong(4L, "DOWNLOADED")
        )
        // Selama shuffle: lagu #3 aktif di index 0, lagu #1 dihapus, lagu #5 ditambahkan ke antrean
        val shuffledWithEdits = listOf(
            fakeSong(3L, "DOWNLOADED"),
            fakeSong(4L, "DOWNLOADED"),
            fakeSong(2L, "DOWNLOADED"),
            fakeSong(5L, "YOUTUBE")
        )
        val (restored, restoredIdx) = QueueShuffleHelper.restoreOriginalOrder(
            currentQueue = shuffledWithEdits,
            currentIndex = 0,
            originalQueue = original
        )
        assertEquals(listOf(2L, 3L, 4L, 5L), restored.map { it.id })
        assertEquals(1, restoredIdx)
        assertEquals(3L, restored[restoredIdx].id)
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
