package com.example.musikku.ui.player

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Palet warna fallback ketika artwork tidak tersedia atau gagal dimuat.
 * Nuansa Monochrome Glassmorphism (obsidian & perak lembut, saturasi nol).
 */
private val FallbackColors = listOf(
    Color(0xFF101010), // Pure obsidian black (saturation == 0)
    Color(0xFF2C2C2C), // Smoked silver highlight
    Color(0xFF181818), // Deep monochrome slate
    Color(0xFF3A3A3A), // Frosted steel shimmer
)

private val meshPaletteCache = android.util.LruCache<String, List<Color>>(64)

@Immutable
data class MeshPalette(val colors: List<Color>)

/**
 * Mengambil 4 warna dinamis dari artwork album menggunakan Coil dan AndroidX Palette.
 */
@Composable
fun rememberArtworkMeshPalette(imageUrl: String?): MeshPalette {
    val context = LocalContext.current
    val cached = remember(imageUrl) { imageUrl?.let(meshPaletteCache::get) }
    var palette by remember(imageUrl) {
        mutableStateOf(MeshPalette(cached ?: FallbackColors))
    }

    LaunchedEffect(imageUrl) {
        if (imageUrl.isNullOrBlank()) {
            palette = MeshPalette(FallbackColors)
            return@LaunchedEffect
        }
        if (cached != null) {
            palette = MeshPalette(cached)
            return@LaunchedEffect
        }
        try {
            val request = ImageRequest.Builder(context)
                .data(imageUrl)
                .size(128)
                .allowHardware(false)
                .build()
            val result = withContext(Dispatchers.IO) {
                Coil.imageLoader(context).execute(request)
            }
            val bitmap = (result as? SuccessResult)?.drawable?.toBitmap()
            if (bitmap != null) {
                val extracted = withContext(Dispatchers.Default) { paletteOf(bitmap) }
                meshPaletteCache.put(imageUrl, extracted)
                palette = MeshPalette(extracted)
            }
        } catch (_: Exception) {
            // Gunakan fallback
        }
    }

    return palette
}

/**
 * Background animated mesh gradient layaknya Apple Music dan Convx.
 * Menggambar 4 gumpalan warna (blobs) dinamis yang bergeser perlahan (drift)
 * dan bertransisi halus saat lagu berganti.
 */
@Composable
fun MeshGradientBackground(
    palette: MeshPalette,
    modifier: Modifier = Modifier,
    trackKey: Any? = null,
    driftMillis: Int = 8_000,
    transitionMillis: Int = 1_200,
    showGlassCapsules: Boolean = true
) {
    val tuned = remember(palette.colors) {
        (palette.colors.ifEmpty { FallbackColors } + FallbackColors)
            .take(4)
            .map { it.tuned() }
    }

    val colorSpec = tween<Color>(transitionMillis, easing = FastOutSlowInEasing)
    val animatedColors = tuned.mapIndexed { index, color ->
        animateColorAsState(color, colorSpec, label = "meshColor$index")
    }
    val baseColor = animateColorAsState(
        tuned.first().dimmed(),
        colorSpec,
        label = "meshBase"
    )

    val phase = remember { Animatable(0f) }
    LaunchedEffect(trackKey) {
        phase.animateTo(
            targetValue = phase.value + DriftRadians,
            animationSpec = tween(driftMillis, easing = FastOutSlowInEasing)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.35f
                    scaleY = 1.35f
                }
                .blur(64.dp)
        ) {
            val drift = phase.value
            drawRect(baseColor.value)

            animatedColors.forEachIndexed { index, colorState ->
                val color = colorState.value
                val anchor = BlobAnchors[index]
                val speed = BlobSpeeds[index]
                val center = Offset(
                    x = (anchor.x + 0.16f * cos(drift * speed + index * 1.7f)) * size.width,
                    y = (anchor.y + 0.16f * sin(drift * speed * 0.9f + index * 2.3f)) * size.height
                )
                val radius = size.maxDimension * 0.65f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = 0.85f), color.copy(alpha = 0f)),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }
        }

        // Lapisan kapsul kaca vertikal halus (Monochrome Glassmorphism) + scrim keterbacaan
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.22f),
                        Color.Black.copy(alpha = 0.64f)
                    )
                )
            )

            if (showGlassCapsules) {
                val strokeWidth = 1.dp.toPx()
                GlassCapsules.forEach { capsule ->
                    val left = size.width * capsule.xFraction
                    val top = size.height * capsule.topFraction
                    val width = size.width * capsule.widthFraction
                    val height = size.height * capsule.heightFraction
                    val radius = CornerRadius(width / 2f, width / 2f)
                    val fillColors = if (capsule.glowAtBottom) {
                        listOf(Color.White.copy(alpha = 0.01f), Color.White.copy(alpha = capsule.peakAlpha))
                    } else {
                        listOf(Color.White.copy(alpha = capsule.peakAlpha), Color.White.copy(alpha = 0.01f))
                    }
                    val strokeColors = if (capsule.glowAtBottom) {
                        listOf(Color.White.copy(alpha = 0.02f), Color.White.copy(alpha = capsule.borderAlpha))
                    } else {
                        listOf(Color.White.copy(alpha = capsule.borderAlpha), Color.White.copy(alpha = 0.02f))
                    }

                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = fillColors,
                            startY = top,
                            endY = top + height
                        ),
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        cornerRadius = radius
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = strokeColors,
                            startY = top,
                            endY = top + height
                        ),
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        cornerRadius = radius,
                        style = Stroke(width = strokeWidth)
                    )
                }
            }
        }
    }
}

private data class GlassCapsuleSpec(
    val xFraction: Float,
    val topFraction: Float,
    val widthFraction: Float,
    val heightFraction: Float,
    val peakAlpha: Float,
    val borderAlpha: Float,
    val glowAtBottom: Boolean
)

private val GlassCapsules = listOf(
    GlassCapsuleSpec(0.05f, -0.06f, 0.16f, 0.56f, 0.055f, 0.12f, glowAtBottom = true),
    GlassCapsuleSpec(0.27f, 0.02f, 0.14f, 0.34f, 0.045f, 0.11f, glowAtBottom = true),
    GlassCapsuleSpec(0.49f, -0.08f, 0.14f, 0.62f, 0.065f, 0.14f, glowAtBottom = true),
    GlassCapsuleSpec(0.57f, 0.18f, 0.14f, 0.48f, 0.05f, 0.11f, glowAtBottom = false),
    GlassCapsuleSpec(0.77f, -0.05f, 0.15f, 0.38f, 0.06f, 0.13f, glowAtBottom = true),
    GlassCapsuleSpec(0.35f, 0.42f, 0.15f, 0.54f, 0.05f, 0.11f, glowAtBottom = false),
    GlassCapsuleSpec(0.64f, 0.68f, 0.14f, 0.38f, 0.06f, 0.13f, glowAtBottom = false),
)

private const val DriftRadians = (PI * 0.45f).toFloat()

private val BlobAnchors = listOf(
    Offset(0.20f, 0.25f),
    Offset(0.80f, 0.20f),
    Offset(0.75f, 0.80f),
    Offset(0.25f, 0.75f)
)

private val BlobSpeeds = listOf(1f, -0.7f, 0.85f, -1.15f)

private fun paletteOf(bitmap: Bitmap): List<Color> {
    fun swatchesOf(builder: Palette.Builder): List<Color> =
        builder.maximumColorCount(24).generate().swatches
            .sortedByDescending { it.population }
            .map { Color(it.rgb) }

    val found = swatchesOf(Palette.from(bitmap)).ifEmpty {
        swatchesOf(Palette.from(bitmap).clearFilters())
    }

    val distinct = found.distinctEnough()
    return when {
        distinct.isEmpty() -> FallbackColors
        distinct.size >= 4 -> distinct.take(4)
        else -> distinct.expandedToFour()
    }
}

private fun List<Color>.distinctEnough(): List<Color> {
    val kept = mutableListOf<Color>()
    forEach { color -> if (kept.none { it.isCloseTo(color) }) kept += color }
    return kept
}

private fun Color.isCloseTo(other: Color): Boolean {
    val a = hsl()
    val b = other.hsl()
    val hueGap = abs(a[0] - b[0]).let { min(it, 360f - it) }
    return hueGap < 15f && abs(a[2] - b[2]) < 0.12f
}

private fun List<Color>.expandedToFour(): List<Color> {
    val out = toMutableList()
    var step = 1
    while (out.size < 4) {
        out += this[(out.size - size) % size].shifted(24f * step, 0.12f * step)
        step++
    }
    return out
}

private fun Color.shifted(hue: Float, lightness: Float): Color {
    val hsl = hsl()
    hsl[0] = (hsl[0] + hue) % 360f
    hsl[2] = (hsl[2] + lightness).coerceIn(0.2f, 0.7f)
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun Color.hsl(): FloatArray =
    FloatArray(3).also { ColorUtils.colorToHSL(toArgb(), it) }

internal fun Color.tuned(): Color {
    val hsl = hsl()
    hsl[1] = (hsl[1] * 1.35f).coerceAtMost(1f)
    hsl[2] = hsl[2].coerceIn(0.28f, 0.58f)
    return Color(ColorUtils.HSLToColor(hsl))
}

internal fun Color.dimmed(): Color {
    val hsl = hsl()
    hsl[2] = 0.12f
    return Color(ColorUtils.HSLToColor(hsl))
}
