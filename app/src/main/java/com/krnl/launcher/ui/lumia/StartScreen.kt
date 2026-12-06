package com.krnl.launcher.ui.lumia

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.data.repository.TileIcon
import com.krnl.launcher.domain.StartLayout
import com.krnl.launcher.domain.StartTile
import com.krnl.launcher.domain.TileSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class StartGeometry(width: Dp, val columns: Int) {
    val margin: Dp = width * 0.0458f
    val unit: Dp = (width - margin * 2) / (columns + GAP_RATIO * (columns - 1))
    val gap: Dp = unit * GAP_RATIO
    fun span(cells: Int): Dp = unit * cells + gap * (cells - 1)
    fun at(cell: Int): Dp = (unit + gap) * cell

    private companion object {
        const val GAP_RATIO = 0.12f
    }
}

@Composable
fun StartScreen(
    tiles: List<Pair<StartTile, AppEntry>>,
    columns: Int,
    editKey: String?,
    exiting: Boolean,
    entering: Int,
    topInset: Dp,
    bottomInset: Dp,
    iconFor: suspend (AppEntry) -> TileIcon?,
    peekIcon: (AppEntry) -> TileIcon?,
    onTap: (AppEntry, StartTile) -> Unit,
    onEdit: (String?) -> Unit,
    onUnpin: (String) -> Unit,
    onResize: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    onBackgroundLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metro = LocalMetro.current
    val density = LocalDensity.current
    val grid = remember(tiles, columns) { StartLayout.place(tiles.map { it.first }, columns) }
    val apps = remember(tiles) { tiles.associate { it.first.key to it.second } }
    val scroll = rememberScrollState()
    var dragKey by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var held by remember { mutableStateOf(false) }
    val editing = editKey != null
    val currentEdit by rememberUpdatedState(editKey)

    BoxWithConstraints(modifier.fillMaxSize()) {
        val g = remember(maxWidth, columns) { StartGeometry(maxWidth, columns) }
        val unitPx = with(density) { (g.unit + g.gap).toPx() }
        val marginPx = with(density) { g.margin.toPx() }
        val topPx = with(density) { (topInset + g.margin).toPx() }
        val gridBottom = topInset + g.margin + (if (grid.rows > 0) g.span(grid.rows) else 0.dp)
        val contentHeight = gridBottom + bottomInset + g.margin * 2

        Box(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll, enabled = dragKey == null)
                .pointerInput(editing) {
                    detectTapGestures(
                        onTap = { if (currentEdit != null) onEdit(null) },
                        onLongPress = { if (currentEdit == null) onBackgroundLongPress() }
                    )
                }
        ) {
            Box(Modifier.fillMaxWidth().height(contentHeight)) {
                grid.placed.forEachIndexed { index, placed ->
                    val tile = placed.tile
                    val app = apps[tile.key] ?: return@forEachIndexed
                    androidx.compose.runtime.key(tile.key) {
                    val selected = editKey == tile.key
                    val dragging = dragKey == tile.key
                    val order = placed.row * columns + placed.col
                    val targetScale = when {
                        !editing -> 1f
                        selected -> 1.04f
                        else -> 0.9f
                    }
                    val scale by animateFloatAsState(targetScale, tween(220, easing = MetroEase), label = "s")
                    val alpha by animateFloatAsState(if (editing && !selected) 0.55f else 1f, tween(220), label = "a")
                    val turn = remember(tile.key) { Animatable(0f) }
                    LaunchedEffect(exiting, entering) {
                        if (exiting) {
                            delay((order * 14L).coerceAtMost(220L))
                            turn.animateTo(1f, tween(170, easing = MetroExit))
                        } else {
                            if (turn.value > 0f || entering > 0) {
                                turn.snapTo(1f)
                                delay((order * 14L).coerceAtMost(220L))
                            }
                            turn.animateTo(0f, tween(260, easing = MetroEase))
                        }
                    }
                    val x = g.margin + g.at(placed.col)
                    val y = topInset + g.margin + g.at(placed.row)
                    val w = g.span(tile.size.w)
                    val h = g.span(tile.size.h)
                    Box(
                        Modifier
                            .offset { IntOffset(x.roundToPx(), y.roundToPx()) + if (dragging) IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt()) else IntOffset.Zero }
                            .size(w, h)
                            .zIndex(if (dragging) 2f else if (selected) 1f else 0f)
                            .turnstile(-82f * turn.value, 1f - turn.value * turn.value)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                this.alpha = alpha
                            }
                    ) {
                        Tile(
                            app = app,
                            size = tile.size,
                            width = w,
                            accent = metro.accent,
                            iconFor = iconFor,
                            peekIcon = peekIcon,
                            modifier = Modifier
                                .fillMaxSize()
                                .tilt(enabled = !editing)
                                .pointerInput(tile.key, editing) {
                                    detectTapGestures(
                                        onPress = { held = false },
                                        onTap = {
                                            if (held) return@detectTapGestures
                                            when {
                                                !editing -> onTap(app, tile)
                                                selected -> onEdit(null)
                                                else -> onEdit(tile.key)
                                            }
                                        }
                                    )
                                }
                                .pointerInput(tile.key, grid) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            held = true
                                            onEdit(tile.key)
                                            dragKey = tile.key
                                            dragOffset = Offset.Zero
                                        },
                                        onDrag = { change, delta ->
                                            change.consume()
                                            dragOffset += delta
                                        },
                                        onDragEnd = {
                                            val cx = with(density) { x.toPx() } + dragOffset.x + with(density) { w.toPx() } / 2f
                                            val cy = with(density) { y.toPx() } + dragOffset.y + with(density) { h.toPx() } / 4f
                                            val col = ((cx - marginPx) / unitPx).toInt().coerceIn(0, columns - 1)
                                            val row = ((cy - topPx) / unitPx).toInt().coerceAtLeast(0)
                                            val target = StartLayout.indexAt(grid, col, row)
                                            if (dragOffset.getDistance() > unitPx * 0.4f && target != null && target != index) {
                                                onMove(tile.key, target)
                                            }
                                            dragKey = null
                                            dragOffset = Offset.Zero
                                        },
                                        onDragCancel = {
                                            dragKey = null
                                            dragOffset = Offset.Zero
                                        }
                                    )
                                }
                        )
                        if (selected && !dragging) {
                            RoundGlyph(
                                Glyph.UNPIN, metro.fg, metro.bg, 30.dp,
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(12.dp, (-12).dp)
                                    .pointerInput(tile.key) { detectTapGestures { onUnpin(tile.key) } }
                            )
                            RoundGlyph(
                                Glyph.RESIZE, metro.fg, metro.bg, 30.dp,
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(12.dp, 12.dp)
                                    .graphicsLayer { rotationZ = if (tile.size == TileSize.SMALL) 0f else 180f }
                                    .pointerInput(tile.key) { detectTapGestures { onResize(tile.key) } }
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
fun Tile(
    app: AppEntry,
    size: TileSize,
    width: Dp,
    accent: Color,
    iconFor: suspend (AppEntry) -> TileIcon?,
    peekIcon: (AppEntry) -> TileIcon?,
    modifier: Modifier = Modifier
) {
    val icon by produceState(peekIcon(app), app.key) { value = peekIcon(app) ?: iconFor(app) }
    val medium = if (size == TileSize.WIDE) width / 2 else width
    val iconSize = when (size) {
        TileSize.SMALL -> width * 0.62f
        else -> medium * 0.44f
    }
    Box(modifier.background(LocalMetro.current.tileFor(icon))) {
        val current = icon
        if (current != null) {
            Image(
                bitmap = current.image,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(if (size == TileSize.SMALL) Alignment.Center else Alignment.Center)
                    .offset(y = if (size == TileSize.SMALL) 0.dp else -(medium * 0.04f))
                    .size(if (current.glyph) iconSize else iconSize * 0.9f)
            )
        }
        if (size != TileSize.SMALL) {
            BasicText(
                text = app.label,
                style = MetroType.TileLabel.copy(color = Color.White, fontSize = (medium.value * 0.092f).sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = medium * 0.065f, end = medium * 0.065f, bottom = medium * 0.05f)
            )
        }
    }
}
