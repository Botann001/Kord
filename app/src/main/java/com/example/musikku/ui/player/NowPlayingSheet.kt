package com.example.musikku.ui.player

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.example.musikku.data.local.entity.SongEntity
import com.example.musikku.playback.PlaybackState
import com.example.musikku.ui.common.AlbumArtPlaceholder
import com.example.musikku.ui.theme.FavoriteRed
import com.example.musikku.ui.theme.TextMuted

object NowPlayingUiHelper {
    fun calculateSeekFraction(touchX: Float, widthPx: Float): Float {
        if (widthPx <= 0f) return 0f
        return (touchX / widthPx).coerceIn(0f, 1f)
    }

    fun formatSleepTimerPillLabel(remainingSeconds: Long): String {
        if (remainingSeconds <= 0L) return "Timer"
        val mins = remainingSeconds / 60L
        val secs = remainingSeconds % 60L
        return if (mins >= 10L) "${mins}m" else "%d:%02d".format(mins, secs)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingSheet(
    playbackState: PlaybackState,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onPlayQueueItem: (Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onSetSleepTimer: (Int) -> Unit = {},
    onCancelSleepTimer: () -> Unit = {},
    onUpdateAlbumCover: (Long, Uri) -> Unit = { _, _ -> },
    onRemoveAlbumCover: (Long) -> Unit = {},
    onDeleteSong: (SongEntity) -> Unit = {},
    isDownloading: Boolean = false,
    downloadProgress: Int = 0,
    onDownload: () -> Unit = {},
    onCancelDownload: () -> Unit = {},
    lyricsState: com.example.musikku.data.remote.lyrics.LyricsUiState = com.example.musikku.data.remote.lyrics.LyricsUiState.Idle,
    onRetryLyrics: () -> Unit = {},
    isFullScreenCover: Boolean = true,
    onToggleFullScreenCover: (Boolean) -> Unit = {},
    onShuffleQueue: () -> Unit = onToggleShuffle
) {
    val song = playbackState.currentSong ?: return
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 140.dp.toPx() }
    val sheetOffsetY = remember { Animatable(0f) }
    var showQueue by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showCoverOptionsDialog by remember { mutableStateOf(false) }
    var showLyricsDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var isImageError by remember(song.albumArtUri) { mutableStateOf(false) }

    val hasCustomCover = song.albumArtUri.startsWith("file://")
    val isBlankOrError = song.albumArtUri.isBlank() || isImageError
    val showFullBackdrop = isFullScreenCover && !isBlankOrError

    BackHandler(enabled = showLyricsDialog) {
        showLyricsDialog = false
    }
    BackHandler(enabled = !showLyricsDialog && !showQueue) {
        onDismiss()
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onUpdateAlbumCover(song.id, uri)
        }
    }

    var isDraggingSlider by remember { mutableStateOf(false) }
    var draggedPosition by remember { mutableFloatStateOf(0f) }

    val currentPosition = if (isDraggingSlider) {
        draggedPosition.toLong()
    } else {
        playbackState.currentPosition
    }

    val duration = playbackState.duration.coerceAtLeast(1L)
    val sliderValue = (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    val meshPalette = rememberArtworkMeshPalette(song.albumArtUri)
    val ambientCoverColor = remember(meshPalette) {
        meshPalette.colors.firstOrNull()?.tuned() ?: Color(0xFF8E8E93)
    }

    val latestOnDismiss by rememberUpdatedState(onDismiss)

    // Render langsung di dalam Activity window (bukan Dialog ModalBottomSheet) agar 100% full edge-to-edge
    // tanpa celah hitam di sisi kiri & ikon status bar tetap putih tajam.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = sheetOffsetY.value
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .pointerInput(showLyricsDialog) {
                if (showLyricsDialog) return@pointerInput
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        val next = (sheetOffsetY.value + dragAmount).coerceAtLeast(0f)
                        coroutineScope.launch {
                            sheetOffsetY.snapTo(next)
                        }
                    },
                    onDragEnd = {
                        coroutineScope.launch {
                            if (sheetOffsetY.value >= dismissThresholdPx) {
                                latestOnDismiss()
                            } else {
                                sheetOffsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f)
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        coroutineScope.launch {
                            sheetOffsetY.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f)
                            )
                        }
                    }
                )
            }
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            // Layer 1: Ambient Mesh Gradient Background full edge-to-edge (tanpa garis kapsul saat Full Cover)
            MeshGradientBackground(
                palette = meshPalette,
                trackKey = song.id,
                showGlassCapsules = !showFullBackdrop
            )

            // Layer 1b: Full-Width Edge-to-Edge Album Art mulai langsung dari tepi atas (y=0), rasio 1:1 utuh
            androidx.compose.animation.AnimatedVisibility(
                visible = showFullBackdrop,
                enter = fadeIn(tween(320)),
                exit = fadeOut(tween(260)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = song.albumArtUri,
                        contentDescription = "Cover Album ${song.album}",
                        contentScale = ContentScale.Crop,
                        onError = { isImageError = true },
                        onSuccess = { isImageError = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0.00f to Color.Black,
                                        0.68f to Color.Black,
                                        0.86f to Color.Black.copy(alpha = 0.35f),
                                        1.00f to Color.Transparent
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                    )
                }
            }

            // Layer 2: Scrim adaptif agar status bar, tombol atas, dan kontrol bawah selalu tajam terbaca
            val scrimBrush = if (showFullBackdrop) {
                Brush.verticalGradient(
                    0.00f to Color.Black.copy(alpha = 0.34f),
                    0.16f to Color.Black.copy(alpha = 0.04f),
                    0.46f to Color.Transparent,
                    0.66f to Color.Black.copy(alpha = 0.45f),
                    0.86f to Color.Black.copy(alpha = 0.72f),
                    1.00f to Color.Black.copy(alpha = 0.82f)
                )
            } else {
                Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = 0.14f),
                    0.42f to Color.Black.copy(alpha = 0.08f),
                    0.72f to Color.Black.copy(alpha = 0.42f),
                    1.0f to Color.Black.copy(alpha = 0.68f)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimBrush)
            )

            // Layer 3: Konten Pemutar Full-Bleed Glass Minimalis atau Lirik Berjalan
            if (!showLyricsDialog) {
                val coverScale by animateFloatAsState(
                    targetValue = if (playbackState.isPlaying) 1.0f else 0.90f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
                    label = "nowPlayingCoverScale"
                )
                val coverElevation by animateDpAsState(
                    targetValue = if (playbackState.isPlaying) 28.dp else 10.dp,
                    label = "nowPlayingCoverElevation"
                )
                val favScale by animateFloatAsState(
                    targetValue = if (isFavorite) 1.10f else 1.0f,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
                    label = "nowPlayingFavScale"
                )
                val headerGlassColor = if (showFullBackdrop) {
                    Color.Black.copy(alpha = 0.28f)
                } else {
                    Color.White.copy(alpha = 0.10f)
                }
                val headerGlassBorder = if (showFullBackdrop) {
                    Color.White.copy(alpha = 0.18f)
                } else {
                    Color.White.copy(alpha = 0.14f)
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp)
                        .padding(top = 8.dp, bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top grabber pill
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.30f))
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // ─── 1. Header: Close, Switch Cover Mode, Queue & More ─────────
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = headerGlassColor,
                            border = BorderStroke(1.dp, headerGlassBorder),
                            modifier = Modifier.size(40.dp)
                        ) {
                            IconButton(onClick = onDismiss, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Tutup Layar Pemutar",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        NowPlayingCoverModeToggle(
                            isFullScreen = isFullScreenCover,
                            onSelectFullScreen = onToggleFullScreenCover
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = headerGlassColor,
                                border = BorderStroke(1.dp, headerGlassBorder),
                                modifier = Modifier.size(40.dp)
                            ) {
                                IconButton(onClick = { showQueue = true }, modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                        contentDescription = "Buka Antrean",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Box {
                                Surface(
                                    shape = CircleShape,
                                    color = headerGlassColor,
                                    border = BorderStroke(1.dp, headerGlassBorder),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.fillMaxSize()) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = "Opsi Lainnya",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Ganti sampul album") },
                                        leadingIcon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null) },
                                        onClick = {
                                            showMoreMenu = false
                                            pickImageLauncher.launch("image/*")
                                        }
                                    )
                                    if (hasCustomCover) {
                                        DropdownMenuItem(
                                            text = { Text("Hapus sampul kustom") },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.DeleteOutline,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                showMoreMenu = false
                                                onRemoveAlbumCover(song.id)
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(if (isFullScreenCover) "Tampilan Cover Kotak" else "Tampilan Cover Penuh")
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isFullScreenCover) Icons.Default.CropSquare else Icons.Default.Fullscreen,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onToggleFullScreenCover(!isFullScreenCover)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // ─── 2. Area Tengah: Ruang Bebas untuk Full Cover atau Square Hero Cover ───
                    if (isFullScreenCover) {
                        if (!isBlankOrError) {
                            Spacer(modifier = Modifier.weight(1f))
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(vertical = 12.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth(0.76f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(24.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                                        .clickable {
                                            if (hasCustomCover) showCoverOptionsDialog = true
                                            else pickImageLauncher.launch("image/*")
                                        }
                                ) {
                                    AlbumArtPlaceholder(
                                        seed = song.title,
                                        modifier = Modifier.fillMaxSize(),
                                        iconSize = 84.dp,
                                        showConcentricRings = true
                                    )
                                }
                            }
                        }
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.78f)
                                    .aspectRatio(1f)
                                    .background(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                ambientCoverColor.copy(alpha = if (playbackState.isPlaying) 0.40f else 0.18f),
                                                Color.Transparent
                                            )
                                        ),
                                        shape = RoundedCornerShape(28.dp)
                                    )
                            )

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth(0.86f)
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        scaleX = coverScale
                                        scaleY = coverScale
                                    }
                                    .shadow(
                                        elevation = coverElevation,
                                        shape = RoundedCornerShape(24.dp),
                                        ambientColor = ambientCoverColor,
                                        spotColor = Color.Black.copy(alpha = 0.65f)
                                    )
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(
                                        brush = Brush.verticalGradient(
                                            listOf(Color(0xFF23252C), Color(0xFF121318))
                                        )
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(24.dp)
                                    )
                                    .clickable {
                                        if (hasCustomCover) showCoverOptionsDialog = true
                                        else pickImageLauncher.launch("image/*")
                                    }
                            ) {
                                if (!isBlankOrError) {
                                    AsyncImage(
                                        model = song.albumArtUri,
                                        contentDescription = "Cover Album ${song.album}",
                                        contentScale = ContentScale.Crop,
                                        onError = { isImageError = true },
                                        onSuccess = { isImageError = false },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    AlbumArtPlaceholder(
                                        seed = song.title,
                                        modifier = Modifier.fillMaxSize(),
                                        iconSize = 88.dp,
                                        showConcentricRings = true
                                    )
                                }
                            }
                        }
                    }

                    // ─── 3. Judul, Glass Pills, Seekbar Tipis & Kontrol (Urutan Referensi) ──
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    modifier = Modifier.basicMarquee()
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                val sourceBadge = when (song.source) {
                                    "YOUTUBE" -> "YouTube Music"
                                    "DOWNLOADED" -> "Terunduh"
                                    "JAMENDO" -> "Jamendo"
                                    else -> "Lokal"
                                }
                                Text(
                                    text = "${song.artist} · $sourceBadge",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Surface(
                                shape = CircleShape,
                                color = if (showFullBackdrop) {
                                    Color.Black.copy(alpha = if (isFavorite) 0.38f else 0.26f)
                                } else {
                                    Color.White.copy(alpha = if (isFavorite) 0.16f else 0.10f)
                                },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier
                                    .size(44.dp)
                                    .graphicsLayer {
                                        scaleX = favScale
                                        scaleY = favScale
                                    }
                            ) {
                                IconButton(onClick = onToggleFavorite, modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = if (isFavorite) "Hapus dari Favorit" else "Tambah ke Favorit",
                                        tint = if (isFavorite) FavoriteRed else Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Baris Tiga Tombol Pill Kaca Frosted (Timer, Lirik, Offline/Unduh)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NowPlayingActionPill(
                                icon = Icons.Default.Bedtime,
                                label = NowPlayingUiHelper.formatSleepTimerPillLabel(playbackState.sleepTimerRemainingSeconds),
                                isActive = playbackState.sleepTimerRemainingSeconds > 0,
                                isFullBackdrop = showFullBackdrop,
                                onClick = { showSleepTimerDialog = true },
                                modifier = Modifier.weight(1f)
                            )

                            val hasLyrics = (lyricsState as? com.example.musikku.data.remote.lyrics.LyricsUiState.Success) != null
                            NowPlayingActionPill(
                                icon = Icons.Default.GraphicEq,
                                label = "Lirik",
                                isActive = hasLyrics,
                                isFullBackdrop = showFullBackdrop,
                                onClick = { showLyricsDialog = true },
                                modifier = Modifier.weight(1f)
                            )

                            val isDownloadedOrLocal = song.source == "DOWNLOADED" || song.source == "LOCAL"
                            NowPlayingActionPill(
                                icon = when {
                                    isDownloadedOrLocal -> Icons.Default.DownloadDone
                                    isDownloading -> Icons.Default.Close
                                    else -> Icons.Default.Download
                                },
                                label = when {
                                    isDownloadedOrLocal -> "Offline"
                                    isDownloading -> if (downloadProgress > 0) "Batal $downloadProgress%" else "Batal"
                                    else -> "Unduh"
                                },
                                isActive = isDownloadedOrLocal || isDownloading,
                                isFullBackdrop = showFullBackdrop,
                                onClick = {
                                    when {
                                        isDownloading -> onCancelDownload()
                                        !isDownloadedOrLocal -> onDownload()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Custom Minimalist Seekbar
                        MinimalGlassSeekbar(
                            value = sliderValue,
                            onValueChange = { fraction ->
                                isDraggingSlider = true
                                draggedPosition = fraction * duration
                            },
                            onValueChangeFinished = { fraction ->
                                onSeekTo((fraction * duration).toLong())
                                isDraggingSlider = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatDuration(currentPosition),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                            Text(
                                text = formatDuration(duration),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Kontrol Pemutar Musik (Shuffle + dot, Prev, Hero Play, Next, Repeat + dot)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(44.dp)
                            ) {
                                IconButton(onClick = onToggleShuffle, modifier = Modifier.size(40.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.Shuffle,
                                        contentDescription = "Acak Lagu",
                                        tint = if (playbackState.isShuffleEnabled) Color.White else Color.White.copy(alpha = 0.48f),
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(if (playbackState.isShuffleEnabled) Color.White else Color.Transparent)
                                )
                            }

                            IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    imageVector = Icons.Default.SkipPrevious,
                                    contentDescription = "Lagu Sebelumnya",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFF7F7F8),
                                shadowElevation = 16.dp,
                                modifier = Modifier.size(70.dp)
                            ) {
                                IconButton(onClick = onPlayPause, modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        imageVector = if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (playbackState.isPlaying) "Jeda" else "Putar",
                                        tint = Color.Black,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }

                            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    imageVector = Icons.Default.SkipNext,
                                    contentDescription = "Lagu Berikutnya",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(44.dp)
                            ) {
                                val repeatActive = playbackState.repeatMode != Player.REPEAT_MODE_OFF
                                val repeatIcon = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat
                                IconButton(onClick = onToggleRepeat, modifier = Modifier.size(40.dp)) {
                                    Icon(
                                        imageVector = repeatIcon,
                                        contentDescription = "Ulangi Lagu",
                                        tint = if (repeatActive) Color.White else Color.White.copy(alpha = 0.48f),
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(if (repeatActive) Color.White else Color.Transparent)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Bottom Quick Queue Anchor
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showQueue = true }
                                .padding(vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.35f))
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = "Antrean (${playbackState.queue.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            } else {
                SyncedLyricsSheet(
                    song = song,
                    lyricsState = lyricsState,
                    currentPosition = currentPosition,
                    isPlaying = playbackState.isPlaying,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onSeekTo = onSeekTo,
                    onRetry = onRetryLyrics,
                    onDismiss = { showLyricsDialog = false }
                )
            }
        }
    }

    // ─── Bottom Sheet Antrean Lagu (QueueSheet) ──────────────────────────────
    if (showQueue) {
        QueueSheet(
            queue = playbackState.queue,
            currentIndex = playbackState.currentIndex,
            currentPosition = currentPosition,
            duration = duration,
            onDismiss = { showQueue = false },
            onPlayQueueItem = onPlayQueueItem,
            onRemoveQueueItem = onRemoveQueueItem,
            onMoveQueueItem = onMoveQueueItem,
            onShuffleQueue = onShuffleQueue,
            onClearQueue = {
                for (i in (playbackState.queue.size - 1) downTo (playbackState.currentIndex + 1)) {
                    onRemoveQueueItem(i)
                }
            }
        )
    }

    // ─── Dialog Opsi Sampul Album (Ganti / Hapus) ────────────────────────────
    if (showCoverOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showCoverOptionsDialog = false },
            title = { Text("Sampul Album Kustom", fontWeight = FontWeight.Bold) },
            text = { Text("Pilih tindakan untuk sampul album lagu '${song.title}':") },
            confirmButton = {
                TextButton(onClick = {
                    showCoverOptionsDialog = false
                    pickImageLauncher.launch("image/*")
                }) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ganti Foto")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showCoverOptionsDialog = false
                        onRemoveAlbumCover(song.id)
                    }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(6.dp))
                        Text("Hapus", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { showCoverOptionsDialog = false }) {
                        Text("Batal")
                    }
                }
            }
        )
    }

    // ─── Dialog Pengaturan Sleep Timer ───────────────────────────────────────
    if (showSleepTimerDialog) {
        SleepTimerDialog(
            remainingSeconds = playbackState.sleepTimerRemainingSeconds,
            onDismiss = { showSleepTimerDialog = false },
            onSetTimer = { minutes ->
                onSetSleepTimer(minutes)
                showSleepTimerDialog = false
            },
            onCancelTimer = {
                onCancelSleepTimer()
                showSleepTimerDialog = false
            }
        )
    }
}

@Composable
private fun MinimalGlassSeekbar(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val clampedValue = value.coerceIn(0f, 1f)
    var isInteracting by remember { mutableStateOf(false) }
    var latestFraction by remember { mutableFloatStateOf(clampedValue) }

    LaunchedEffect(clampedValue, isInteracting) {
        if (!isInteracting) {
            latestFraction = clampedValue
        }
    }

    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)

    val trackHeight by animateDpAsState(
        targetValue = if (isInteracting) 6.dp else 4.dp,
        label = "seekbarTrackHeight"
    )
    val thumbRadius by animateDpAsState(
        targetValue = if (isInteracting) 7.5.dp else 5.5.dp,
        label = "seekbarThumbRadius"
    )

    val displayFraction = if (isInteracting) latestFraction else clampedValue

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val f = NowPlayingUiHelper.calculateSeekFraction(offset.x, size.width.toFloat())
                    latestFraction = f
                    latestOnValueChange(f)
                    latestOnValueChangeFinished(f)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isInteracting = true
                        val f = NowPlayingUiHelper.calculateSeekFraction(offset.x, size.width.toFloat())
                        latestFraction = f
                        latestOnValueChange(f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val f = NowPlayingUiHelper.calculateSeekFraction(change.position.x, size.width.toFloat())
                        latestFraction = f
                        latestOnValueChange(f)
                    },
                    onDragEnd = {
                        isInteracting = false
                        latestOnValueChangeFinished(latestFraction)
                    },
                    onDragCancel = {
                        isInteracting = false
                        latestOnValueChangeFinished(latestFraction)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerY = size.height / 2f
            val trackHeightPx = trackHeight.toPx()
            val thumbRadiusPx = thumbRadius.toPx()
            val trackStart = thumbRadiusPx
            val trackWidth = (size.width - thumbRadiusPx * 2f).coerceAtLeast(1f)
            val corner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)
            val trackTop = centerY - trackHeightPx / 2f

            // Inactive frosted track
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(trackStart, trackTop),
                size = Size(trackWidth, trackHeightPx),
                cornerRadius = corner
            )

            val thumbCenterX = trackStart + trackWidth * displayFraction
            val activeWidth = (thumbCenterX - trackStart).coerceAtLeast(0f)

            // Active luminous track
            if (activeWidth > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color.White.copy(alpha = 0.86f), Color.White)
                    ),
                    topLeft = Offset(trackStart, trackTop),
                    size = Size(activeWidth, trackHeightPx),
                    cornerRadius = corner
                )
            }

            if (isInteracting) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.20f),
                    radius = thumbRadiusPx * 1.9f,
                    center = Offset(thumbCenterX, centerY)
                )
            }

            drawCircle(
                color = Color.White,
                radius = thumbRadiusPx,
                center = Offset(thumbCenterX, centerY)
            )
        }
    }
}

@Composable
private fun NowPlayingCoverModeToggle(
    isFullScreen: Boolean,
    onSelectFullScreen: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.Black.copy(alpha = 0.30f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(3.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isFullScreen) Color.White.copy(alpha = 0.24f) else Color.Transparent)
                    .clickable { if (!isFullScreen) onSelectFullScreen(true) }
                    .padding(horizontal = 13.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Fullscreen,
                    contentDescription = "Mode Cover Penuh",
                    tint = if (isFullScreen) Color.White else Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.size(18.dp)
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (!isFullScreen) Color.White.copy(alpha = 0.24f) else Color.Transparent)
                    .clickable { if (isFullScreen) onSelectFullScreen(false) }
                    .padding(horizontal = 13.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CropSquare,
                    contentDescription = "Mode Cover Kotak",
                    tint = if (!isFullScreen) Color.White else Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun NowPlayingActionPill(
    icon: ImageVector,
    label: String,
    isActive: Boolean = false,
    isFullBackdrop: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillContainerColor = if (isFullBackdrop) {
        Color.Black.copy(alpha = if (isActive) 0.42f else 0.28f)
    } else {
        Color.White.copy(alpha = if (isActive) 0.20f else 0.09f)
    }
    val pillBorderColor = if (isFullBackdrop) {
        Color.White.copy(alpha = if (isActive) 0.40f else 0.18f)
    } else {
        Color.White.copy(alpha = if (isActive) 0.42f else 0.14f)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = pillContainerColor,
        border = BorderStroke(1.dp, pillBorderColor),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SleepTimerDialog(
    remainingSeconds: Long,
    onDismiss: () -> Unit,
    onSetTimer: (Int) -> Unit,
    onCancelTimer: () -> Unit
) {
    val options = listOf(15, 30, 45, 60)

    val monoSilver = Color(0xFFF3F4F6)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Bedtime,
                    contentDescription = null,
                    tint = monoSilver,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text("Sleep Timer", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (remainingSeconds > 0) {
                    val min = remainingSeconds / 60
                    val sec = remainingSeconds % 60
                    Text(
                        text = "Timer aktif: %02d:%02d tersisa".format(min, sec),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = monoSilver
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                } else {
                    Text(
                        text = "Pilih durasi waktu sebelum musik berhenti otomatis:",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }

                options.forEach { minutes ->
                    TextButton(
                        onClick = { onSetTimer(minutes) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "$minutes Menit",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Start,
                            color = Color.White
                        )
                    }
                }

                if (remainingSeconds > 0) {
                    TextButton(
                        onClick = onCancelTimer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Matikan Timer",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Start
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = monoSilver)
            }
        }
    )
}

/** Format milidetik ke teks "m:ss" atau "h:mm:ss". */
internal fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0L)
    val hours = totalSec / 3600
    val minutes = (totalSec % 3600) / 60
    val seconds = totalSec % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%d:%02d".format(minutes, seconds)
}
