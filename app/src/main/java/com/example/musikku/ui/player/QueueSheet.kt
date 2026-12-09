package com.example.musikku.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import com.example.musikku.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.musikku.data.local.entity.SongEntity
import com.example.musikku.ui.common.AlbumArtPlaceholder
import com.example.musikku.ui.common.SongAlbumArt
import com.example.musikku.ui.common.LiveEqualizerIndicator
import com.example.musikku.ui.common.rememberSheetScrollBlocker
import com.example.musikku.ui.theme.MintGreen
import com.example.musikku.ui.theme.TextMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

data class QueueUpcomingEntry(
    val stableKey: String,
    val song: SongEntity
)

object QueueReorderHelper {
    fun upcomingStartIndex(currentIndex: Int, queueSize: Int): Int =
        if (currentIndex in 0 until queueSize) currentIndex + 1 else 0

    fun buildUpcomingEntries(queue: List<SongEntity>, currentIndex: Int): List<QueueUpcomingEntry> {
        val start = upcomingStartIndex(currentIndex, queue.size)
        if (start >= queue.size) return emptyList()
        val counts = HashMap<Long, Int>()
        return queue.subList(start, queue.size).map { song ->
            val occurrence = counts.getOrDefault(song.id, 0)
            counts[song.id] = occurrence + 1
            QueueUpcomingEntry(
                stableKey = "up_${song.id}_$occurrence",
                song = song
            )
        }
    }

    fun <T> reorderList(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) {
            return items
        }
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }

    fun upcomingToQueueIndex(upcomingIndex: Int, currentIndex: Int, queueSize: Int): Int? {
        val start = upcomingStartIndex(currentIndex, queueSize)
        val mapped = start + upcomingIndex
        return if (upcomingIndex >= 0 && mapped in 0 until queueSize) mapped else null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    queue: List<SongEntity>,
    currentIndex: Int,
    currentPosition: Long = 0L,
    duration: Long = 0L,
    onDismiss: () -> Unit,
    onPlayQueueItem: (Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onShuffleQueue: () -> Unit = {},
    onClearQueue: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentSong = queue.getOrNull(currentIndex)
    val meshPalette = rememberArtworkMeshPalette(currentSong?.albumArtUri)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.96f)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
        ) {
            // Layer 1: Ambient Mesh Gradient Background Sesuai Image 2
            MeshGradientBackground(
                palette = meshPalette,
                trackKey = currentSong?.id
            )

            // Scrim lembut
            Surface(
                color = Color.Black.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxSize()
            ) {}

            // Layer 2: Konten Antrean
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                // ─── Header: Tombol Back Bulat, Judul, Tombol Trash Bulat ───────
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    // Tombol Back Lingkaran Glass
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.size(44.dp)
                    ) {
                        IconButton(onClick = onDismiss, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Tutup Antrean",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // Judul Tengah: Antrean & Sumber
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.player_queue),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            fontSize = 24.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val sourceText = if (currentSong?.source == "YOUTUBE") "Dari Jelajah · YouTube Music"
                                         else if (currentSong?.source == "JAMENDO") "Dari Jelajah · Jamendo"
                                         else if (currentSong?.source == "DOWNLOADED") "Dari Library · Terunduh"
                                         else "Dari Library · Semua Lagu"
                        Text(
                            text = sourceText,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted
                        )
                    }

                    // Tombol Hapus Semua / Trash Lingkaran Glass
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.size(44.dp)
                    ) {
                        IconButton(onClick = onClearQueue, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Bersihkan Antrean",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // ─── Info Banner Sesuai Image 2 ──────────────────────────────────
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.08f)),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Tekan lama lagu di bagian Berikutnya lalu seret ke atas/bawah untuk mengubah urutan. Ketuk ikon gagang untuk opsi cepat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                            lineHeight = 16.sp
                        )
                    }
                }

                // ─── List Antrean ────────────────────────────────────────────────
                val sheetScrollBlocker = rememberSheetScrollBlocker()
                val lazyListState = rememberLazyListState()
                val haptic = LocalHapticFeedback.current
                val density = LocalDensity.current

                val upcomingStartIndex = QueueReorderHelper.upcomingStartIndex(currentIndex, queue.size)
                val headerCount = if (currentSong != null) 3 else 1

                var displayUpcoming by remember {
                    mutableStateOf(QueueReorderHelper.buildUpcomingEntries(queue, currentIndex))
                }
                var draggingKey by remember { mutableStateOf<String?>(null) }
                var dragOriginUpcomingIndex by remember { mutableIntStateOf(-1) }
                var dragCurrentUpcomingIndex by remember { mutableIntStateOf(-1) }
                var draggedOffsetY by remember { mutableFloatStateOf(0f) }
                var overscrollSpeed by remember { mutableFloatStateOf(0f) }

                LaunchedEffect(queue, currentIndex, draggingKey) {
                    if (draggingKey == null) {
                        displayUpcoming = QueueReorderHelper.buildUpcomingEntries(queue, currentIndex)
                    }
                }

                val latestHeaderCount by rememberUpdatedState(headerCount)
                val latestQueue by rememberUpdatedState(queue)
                val latestCurrentIndex by rememberUpdatedState(currentIndex)
                val latestOnMoveQueueItem by rememberUpdatedState(onMoveQueueItem)

                fun checkAndPerformSwap() {
                    val activeKey = draggingKey ?: return
                    val draggedInfo = lazyListState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.key == activeKey } ?: return

                    val currentTop = draggedInfo.offset + draggedOffsetY
                    val currentCenter = currentTop + draggedInfo.size / 2f

                    val targetInfo = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull {
                        it.index >= latestHeaderCount &&
                            it.key != activeKey &&
                            currentCenter >= it.offset &&
                            currentCenter <= it.offset + it.size
                    } ?: return

                    val targetUpcomingIdx = targetInfo.index - latestHeaderCount
                    if (
                        targetUpcomingIdx in displayUpcoming.indices &&
                        dragCurrentUpcomingIndex in displayUpcoming.indices &&
                        targetUpcomingIdx != dragCurrentUpcomingIndex
                    ) {
                        val newLayoutOffset = if (targetUpcomingIdx < dragCurrentUpcomingIndex) {
                            targetInfo.offset
                        } else {
                            targetInfo.offset + targetInfo.size - draggedInfo.size
                        }
                        val firstVisibleIndex = lazyListState.firstVisibleItemIndex
                        val firstVisibleOffset = lazyListState.firstVisibleItemScrollOffset

                        displayUpcoming = QueueReorderHelper.reorderList(
                            displayUpcoming,
                            dragCurrentUpcomingIndex,
                            targetUpcomingIdx
                        )
                        dragCurrentUpcomingIndex = targetUpcomingIdx
                        draggedOffsetY = currentTop - newLayoutOffset

                        if (targetUpcomingIdx == 0 || firstVisibleIndex >= latestHeaderCount) {
                            lazyListState.requestScrollToItem(firstVisibleIndex, firstVisibleOffset)
                        }
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }

                LaunchedEffect(draggingKey) {
                    if (draggingKey == null) return@LaunchedEffect
                    while (isActive && draggingKey != null) {
                        val speed = overscrollSpeed
                        if (speed != 0f) {
                            val scrolled = lazyListState.scrollBy(speed)
                            if (scrolled != 0f) {
                                draggedOffsetY += scrolled
                                checkAndPerformSwap()
                            }
                        }
                        delay(16L)
                    }
                }

                LazyColumn(
                    state = lazyListState,
                    userScrollEnabled = draggingKey == null,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .nestedScroll(sheetScrollBlocker)
                        .pointerInput(Unit) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { startOffset ->
                                    val hitItem = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull {
                                        startOffset.y.toInt() in it.offset..(it.offset + it.size)
                                    } ?: return@detectDragGesturesAfterLongPress
                                    if (hitItem.index < latestHeaderCount) return@detectDragGesturesAfterLongPress
                                    val upcomingIdx = hitItem.index - latestHeaderCount
                                    if (upcomingIdx !in displayUpcoming.indices) return@detectDragGesturesAfterLongPress

                                    draggingKey = displayUpcoming[upcomingIdx].stableKey
                                    dragOriginUpcomingIndex = upcomingIdx
                                    dragCurrentUpcomingIndex = upcomingIdx
                                    draggedOffsetY = 0f
                                    overscrollSpeed = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDrag = { change, dragAmount ->
                                    val activeKey = draggingKey ?: return@detectDragGesturesAfterLongPress
                                    change.consume()
                                    draggedOffsetY += dragAmount.y
                                    checkAndPerformSwap()

                                    val draggedInfo = lazyListState.layoutInfo.visibleItemsInfo
                                        .firstOrNull { it.key == activeKey }
                                    if (draggedInfo == null) {
                                        overscrollSpeed = 0f
                                        return@detectDragGesturesAfterLongPress
                                    }

                                    val edgeZonePx = with(density) { 80.dp.toPx() }
                                    val maxSpeedPx = with(density) { 18.dp.toPx() }
                                    val viewportStart = lazyListState.layoutInfo.viewportStartOffset.toFloat()
                                    val viewportEnd = lazyListState.layoutInfo.viewportEndOffset.toFloat()
                                    val visualTop = draggedInfo.offset + draggedOffsetY
                                    val visualBottom = visualTop + draggedInfo.size

                                    overscrollSpeed = when {
                                        visualTop < viewportStart + edgeZonePx &&
                                            (lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset > 0) -> {
                                            val ratio = ((viewportStart + edgeZonePx - visualTop) / edgeZonePx).coerceIn(0f, 1f)
                                            -maxSpeedPx * ratio
                                        }
                                        visualBottom > viewportEnd - edgeZonePx && lazyListState.canScrollForward -> {
                                            val ratio = ((visualBottom - (viewportEnd - edgeZonePx)) / edgeZonePx).coerceIn(0f, 1f)
                                            maxSpeedPx * ratio
                                        }
                                        else -> 0f
                                    }
                                },
                                onDragEnd = {
                                    val fromIdx = dragOriginUpcomingIndex
                                    val toIdx = dragCurrentUpcomingIndex
                                    if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                                        val fromQ = QueueReorderHelper.upcomingToQueueIndex(
                                            fromIdx,
                                            latestCurrentIndex,
                                            latestQueue.size
                                        )
                                        val toQ = QueueReorderHelper.upcomingToQueueIndex(
                                            toIdx,
                                            latestCurrentIndex,
                                            latestQueue.size
                                        )
                                        if (fromQ != null && toQ != null) {
                                            latestOnMoveQueueItem(fromQ, toQ)
                                        }
                                    }
                                    draggingKey = null
                                    dragOriginUpcomingIndex = -1
                                    dragCurrentUpcomingIndex = -1
                                    draggedOffsetY = 0f
                                    overscrollSpeed = 0f
                                },
                                onDragCancel = {
                                    displayUpcoming = QueueReorderHelper.buildUpcomingEntries(
                                        latestQueue,
                                        latestCurrentIndex
                                    )
                                    draggingKey = null
                                    dragOriginUpcomingIndex = -1
                                    dragCurrentUpcomingIndex = -1
                                    draggedOffsetY = 0f
                                    overscrollSpeed = 0f
                                }
                            )
                        },
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // ─── Section 1: SEDANG DIPUTAR ───────────────────────────────
                    if (currentSong != null) {
                        item(key = "now_playing_section_header") {
                            Text(
                                text = "SEDANG DIPUTAR",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = TextMuted,
                                letterSpacing = 1.4.sp,
                                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                            )
                        }

                        item(key = "current_playing_card") {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color(0x26FFFFFF)
                                ),
                                border = BorderStroke(1.5.dp, MintGreen.copy(alpha = 0.85f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    // Artwork Squircle
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF16171B))
                                    ) {
                                        SongAlbumArt(
                                            albumArtUri = currentSong.albumArtUri,
                                            title = currentSong.title,
                                            modifier = Modifier.matchParentSize(),
                                            iconSize = 24.dp
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = currentSong.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MintGreen,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        val timeStr = if (duration > 0) {
                                            "${currentSong.artist} · ${formatDuration(currentPosition)} / ${formatDuration(duration)}"
                                        } else {
                                            "${currentSong.artist} · ${formatDuration(currentSong.duration)}"
                                        }
                                        Text(
                                            text = timeStr,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.75f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Live Equalizer Indicator
                                    Box(modifier = Modifier.padding(end = 4.dp)) {
                                        LiveEqualizerIndicator(
                                            isPlaying = true,
                                            tint = MintGreen,
                                            maxHeight = 18.dp,
                                            barWidth = 3.dp,
                                            spacing = 2.dp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ─── Section 2: BERIKUTNYA ───────────────────────────────────
                    val upcomingCount = displayUpcoming.size
                    item(key = "upcoming_section_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp, bottom = 4.dp)
                        ) {
                            Text(
                                text = "BERIKUTNYA",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = TextMuted,
                                letterSpacing = 1.4.sp
                            )
                            Text(
                                text = "$upcomingCount lagu",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextMuted
                            )
                        }
                    }

                    itemsIndexed(
                        items = displayUpcoming,
                        key = { _, entry -> entry.stableKey }
                    ) { upcomingIdx, entry ->
                        val isDragging = draggingKey == entry.stableKey
                        val queueIndex = upcomingStartIndex + upcomingIdx
                        val liftScale by animateFloatAsState(
                            targetValue = if (isDragging) 1.03f else 1f,
                            label = "queueDragScale"
                        )
                        val itemModifier = if (isDragging) {
                            Modifier
                                .zIndex(1f)
                                .graphicsLayer {
                                    translationY = draggedOffsetY
                                    scaleX = liftScale
                                    scaleY = liftScale
                                    shadowElevation = with(density) { 14.dp.toPx() }
                                }
                        } else {
                            Modifier.animateItem()
                        }

                        QueueSongItemCard(
                            song = entry.song,
                            isDragging = isDragging,
                            canMoveUp = upcomingIdx > 0,
                            canMoveDown = upcomingIdx < displayUpcoming.lastIndex,
                            onClick = {
                                if (draggingKey == null && queueIndex in queue.indices) {
                                    onPlayQueueItem(queueIndex)
                                }
                            },
                            onMoveUp = {
                                if (queueIndex > upcomingStartIndex && queueIndex in queue.indices) {
                                    onMoveQueueItem(queueIndex, queueIndex - 1)
                                }
                            },
                            onMoveDown = {
                                if (queueIndex < queue.lastIndex) {
                                    onMoveQueueItem(queueIndex, queueIndex + 1)
                                }
                            },
                            onRemove = {
                                if (queueIndex in queue.indices) {
                                    onRemoveQueueItem(queueIndex)
                                }
                            },
                            modifier = itemModifier
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // ─── Bottom Floating Action Bar Sesuai Image 2 ───────────────────
                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = Color(0xD90D0E12),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Tombol "Acak antrean" (Lime / Mint Green Capsule)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFFF3F4F6))
                                .clickable(onClick = onShuffleQueue)
                                .padding(vertical = 12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Shuffle,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Acak antrean",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black
                                )
                            }
                        }

                        // Tombol "Simpan jadi playlist" (Dark Glass Capsule)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.12f))
                                .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)), RoundedCornerShape(50))
                                .clickable(onClick = onDismiss)
                                .padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = "Simpan jadi playlist",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueSongItemCard(
    song: SongEntity,
    isDragging: Boolean = false,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDragging) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.07f)
        ),
        border = if (isDragging) {
            BorderStroke(1.5.dp, Color.White.copy(alpha = 0.55f))
        } else {
            BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
        },
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // Squircle Cover
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.10f))
            ) {
                SongAlbumArt(
                    albumArtUri = song.albumArtUri,
                    title = song.title,
                    modifier = Modifier.matchParentSize(),
                    iconSize = 22.dp
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                val durStr = formatDuration(song.duration)
                Text(
                    text = "${song.artist} · $durStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Gagang Pengubah Urutan / Menu Opsi Sesuai Image 2
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(
                        imageVector = Icons.Default.DragHandle,
                        contentDescription = "Ubah Urutan",
                        tint = if (isDragging) Color.White else Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                androidx.compose.material3.DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    if (canMoveUp) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Pindah ke atas") },
                            leadingIcon = { Icon(Icons.Default.KeyboardArrowUp, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onMoveUp()
                            }
                        )
                    }
                    if (canMoveDown) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Pindah ke bawah") },
                            leadingIcon = { Icon(Icons.Default.KeyboardArrowDown, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onMoveDown()
                            }
                        )
                    }
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Hapus dari antrean", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            showMenu = false
                            onRemove()
                        }
                    )
                }
            }
        }
    }
}
