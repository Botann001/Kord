package com.example.musikku.util

import android.graphics.Bitmap
import coil.intercept.Interceptor
import coil.network.HttpException
import coil.request.ErrorResult
import coil.request.ImageResult
import coil.request.SuccessResult
import coil.size.Size
import coil.transform.Transformation
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Pure helper utilities for YouTube thumbnail URL parsing and symmetric letterbox detection.
 */
object YouTubeArtworkUtils {

    data class CropRect(
        val left: Int,
        val top: Int,
        val width: Int,
        val height: Int
    )

    private val YT_THUMB_REGEX = Regex(
        """(?:i\d?\.ytimg\.com|img\.youtube\.com)/vi(?:_webp)?/([A-Za-z0-9_-]{6,})/""",
        RegexOption.IGNORE_CASE
    )

    fun extractVideoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return YT_THUMB_REGEX.find(url)?.groupValues?.getOrNull(1)
    }

    fun isYouTubeThumbnailUrl(url: String?): Boolean = extractVideoId(url) != null

    /**
     * Detects symmetric top/bottom near-black letterbox bars baked into 4:3 YouTube thumbnails
     * (such as `hqdefault.jpg`) and returns the clean interior crop rectangle, or `null` if no
     * symmetric letterbox is present or the artwork itself is predominantly dark.
     */
    fun calculateLetterboxCropRect(
        width: Int,
        height: Int,
        getPixel: (x: Int, y: Int) -> Int
    ): CropRect? {
        if (width < 32 || height < 32) return null

        val sampleCount = 16
        val minX = (width * 0.08f).toInt()
        val maxX = (width * 0.92f).toInt().coerceAtLeast(minX + 1)
        val sampleXs = IntArray(sampleCount) { i ->
            minX + ((maxX - minX) * i) / (sampleCount - 1)
        }

        fun isNearBlack(argb: Int): Boolean {
            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF
            return r <= 28 && g <= 28 && b <= 28
        }

        fun isBlackRow(y: Int): Boolean {
            var blackPixels = 0
            for (x in sampleXs) {
                if (isNearBlack(getPixel(x, y))) {
                    blackPixels++
                }
            }
            return blackPixels >= 15
        }

        val maxBar = (height * 0.18f).toInt()

        var topTrim = 0
        while (topTrim < maxBar && isBlackRow(topTrim)) {
            topTrim++
        }

        var bottomTrim = 0
        while (bottomTrim < maxBar && isBlackRow(height - 1 - bottomTrim)) {
            bottomTrim++
        }

        val minBar = (height * 0.06f).toInt()
        if (topTrim < minBar || bottomTrim < minBar) return null

        val maxAsymmetry = (height * 0.04f).toInt().coerceAtLeast(4)
        if (abs(topTrim - bottomTrim) > maxAsymmetry) return null

        // Guard against all-black or ultra-dark album covers by checking interior rows.
        val interiorYs = intArrayOf(
            (height * 0.35f).toInt(),
            (height * 0.50f).toInt(),
            (height * 0.65f).toInt()
        )
        var nonBlackInterior = 0
        for (y in interiorYs) {
            for (x in sampleXs) {
                if (!isNearBlack(getPixel(x, y))) {
                    nonBlackInterior++
                }
            }
        }
        if (nonBlackInterior < 10) return null

        val inset = (height * 0.008f).toInt().coerceAtLeast(2)
        val trim = minOf(topTrim, bottomTrim) + inset
        val croppedHeight = height - trim * 2
        if (croppedHeight < height / 2) return null

        return CropRect(
            left = 0,
            top = trim,
            width = width,
            height = croppedHeight
        )
    }
}

/**
 * Coil [Transformation] that strips symmetric top/bottom black letterbox bars from YouTube thumbnails.
 */
class YouTubeLetterboxCropTransformation : Transformation {

    override val cacheKey: String = "youtube_letterbox_crop_v1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val readableBitmap = if (input.config == Bitmap.Config.HARDWARE) {
            input.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            input
        }

        val rect = YouTubeArtworkUtils.calculateLetterboxCropRect(
            width = readableBitmap.width,
            height = readableBitmap.height
        ) { x, y -> readableBitmap.getPixel(x, y) }

        if (readableBitmap !== input && rect == null) {
            readableBitmap.recycle()
            return input
        }
        if (rect == null) {
            return input
        }

        val cropped = Bitmap.createBitmap(readableBitmap, rect.left, rect.top, rect.width, rect.height)
        if (readableBitmap !== input) {
            readableBitmap.recycle()
        }
        return cropped
    }

    override fun equals(other: Any?): Boolean = other is YouTubeLetterboxCropTransformation

    override fun hashCode(): Int = javaClass.hashCode()
}

/**
 * Coil [Interceptor] that automatically upgrades YouTube thumbnails (`hqdefault.jpg`, etc.) to
 * unletterboxed high-res artwork (`maxresdefault.jpg` / `sddefault.jpg`) with graceful fallback
 * and symmetric black-bar removal.
 */
class YouTubeArtworkInterceptor : Interceptor {

    private val failedMaxResIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val failedSdDefaultIds: MutableSet<String> = ConcurrentHashMap.newKeySet()

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val originalRequest = chain.request
        val rawUrl = originalRequest.data?.toString()
        val videoId = YouTubeArtworkUtils.extractVideoId(rawUrl)
            ?: return chain.proceed(originalRequest)

        val updatedTransformations = if (originalRequest.transformations.any { it is YouTubeLetterboxCropTransformation }) {
            originalRequest.transformations
        } else {
            originalRequest.transformations + YouTubeLetterboxCropTransformation()
        }

        val isOriginalHq = rawUrl?.contains("/hqdefault.", ignoreCase = true) == true

        // 1. Try 16:9 HD unletterboxed maxresdefault.jpg
        if (!failedMaxResIds.contains(videoId)) {
            val maxResRequest = originalRequest.newBuilder()
                .data("https://i.ytimg.com/vi/$videoId/maxresdefault.jpg")
                .transformations(updatedTransformations)
                .build()
            val maxResResult = chain.proceed(maxResRequest)
            if (isUsableSuccess(maxResResult)) {
                return maxResResult
            }
            if (isMissingThumbnail(maxResResult)) {
                failedMaxResIds.add(videoId)
            }
        }

        // 2. Try sddefault.jpg (higher resolution than hqdefault, cropped if letterboxed)
        if (!isOriginalHq && !failedSdDefaultIds.contains(videoId)) {
            val sdRequest = originalRequest.newBuilder()
                .data("https://i.ytimg.com/vi/$videoId/sddefault.jpg")
                .transformations(updatedTransformations)
                .build()
            val sdResult = chain.proceed(sdRequest)
            if (isUsableSuccess(sdResult)) {
                return sdResult
            }
            if (isMissingThumbnail(sdResult)) {
                failedSdDefaultIds.add(videoId)
            }
        }

        // 3. Fallback to hqdefault.jpg (preserve original data when already hqdefault so disk cache hits offline)
        val fallbackData: Any = if (isOriginalHq) {
            originalRequest.data
        } else {
            "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        }
        val fallbackRequest = originalRequest.newBuilder()
            .data(fallbackData)
            .transformations(updatedTransformations)
            .build()
        return chain.proceed(fallbackRequest)
    }

    private fun isUsableSuccess(result: ImageResult): Boolean =
        result is SuccessResult && result.drawable.intrinsicWidth > 120

    private fun isMissingThumbnail(result: ImageResult): Boolean {
        if (result is SuccessResult) {
            return result.drawable.intrinsicWidth <= 120
        }
        val httpError = (result as? ErrorResult)?.throwable as? HttpException
        return httpError?.response?.code == 404
    }
}
