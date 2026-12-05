package com.krnl.launcher.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.data.repository.DigitalWellbeingSnapshot
import com.krnl.launcher.data.repository.formatDuration
import com.krnl.launcher.domain.BudgetMath
import com.krnl.launcher.ui.theme.KrnlColors
import com.krnl.launcher.ui.theme.LocalKrnlColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

val TileShape = RoundedCornerShape(3.dp)

private val Mono = FontFamily.Monospace
private val Sans = FontFamily.SansSerif

private val LabelStyle = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, lineHeight = 17.sp)
private val CaptionStyle = TextStyle(fontFamily = Mono, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 2.2.sp)
private val MonoSmall = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 11.sp)

@Composable
fun Tile(
    modifier: Modifier = Modifier,
    color: Color = LocalKrnlColors.current.surface,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val clickMod = if (onClick != null || onLongClick != null) {
        Modifier.combinedClickable(onClick = { onClick?.invoke() }, onLongClick = onLongClick)
    } else Modifier
    Box(
        modifier = modifier
            .clip(TileShape)
            .background(color)
            .then(clickMod),
        content = content
    )
}

@Composable
fun PinTile(
    app: AppEntry?,
    displayName: String,
    accent: Boolean,
    guarded: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onEmptyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    if (app == null) {
        Tile(modifier = modifier, onClick = onEmptyClick) {
            Text(
                text = "+",
                style = LabelStyle.copy(fontFamily = Mono, fontSize = 18.sp),
                color = colors.textMuted,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        return
    }
    val fg = if (accent) colors.onAccent else colors.textPrimary
    Tile(
        modifier = modifier,
        color = if (accent) colors.accent else colors.surface,
        onClick = onClick,
        onLongClick = onLongClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            AppGlyph(app = app, displayName = displayName, color = fg, size = 24.dp)
            Text(
                text = displayName,
                style = LabelStyle,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (guarded) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .size(6.dp)
                    .background(if (accent) colors.onAccent else colors.accent)
            )
        }
    }
}

@Composable
fun DateTile(dayOfWeek: String, monthDay: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalKrnlColors.current
    Tile(modifier = modifier, onClick = onClick) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = colors.textSecondary)) { append(dayOfWeek) }
                withStyle(SpanStyle(color = colors.accent)) { append("  ·  ") }
                withStyle(SpanStyle(color = colors.textPrimary)) { append(monthDay) }
            },
            style = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 0.8.sp),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 14.dp)
        )
    }
}

@Composable
fun NetTile(down: String, up: String, modifier: Modifier = Modifier) {
    val colors = LocalKrnlColors.current
    val style = TextStyle(fontFamily = Mono, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    Tile(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.Bold)) { append("↓ ") }
                    withStyle(SpanStyle(color = colors.textPrimary)) { append(down) }
                },
                style = style
            )
            Text(text = "↑ $up", style = style, color = colors.textMuted)
        }
    }
}

@Composable
fun RailTile(
    text: String,
    accent: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalKrnlColors.current
    Tile(modifier = modifier, color = if (accent) colors.accent else colors.surface, onClick = onClick) {
        Text(
            text = text,
            style = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.8.sp),
            color = if (accent) colors.onAccent else colors.textSecondary,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}

@Composable
fun SearchTile(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalKrnlColors.current
    Tile(modifier = modifier, onClick = onClick) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.Bold)) { append(">  ") }
                withStyle(SpanStyle(color = colors.textMuted)) { append("search or =calc") }
            },
            style = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 13.sp),
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 14.dp)
        )
    }
}

enum class DeckMode { PLAYING, PAUSED_SESSION, PAUSED_MEMORY, NEEDS_ACCESS }

@Composable
fun VinylTile(
    mode: DeckMode,
    title: String,
    artist: String,
    onOpenPlayer: () -> Unit,
    onPrev: () -> Unit,
    onCenter: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    val playing = mode == DeckMode.PLAYING
    val armAngle by animateFloatAsState(
        targetValue = if (playing) 24f else -3f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "arm"
    )
    val labelAlpha by animateFloatAsState(if (playing) 1f else 0.55f, tween(500), label = "labelAlpha")
    var platter by remember { mutableFloatStateOf(0f) }
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { t ->
                if (last != 0L) {
                    val dt = ((t - last) / 1_000_000_000f).coerceAtMost(0.05f)
                    platter = (platter + dt * 198f) % 360f
                    phase += dt
                }
                last = t
            }
        }
    }

    Tile(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(onClick = onOpenPlayer)
            ) {
                drawDeck(colors, platter, armAngle, labelAlpha)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 9.dp)
                    .clickable(onClick = onOpenPlayer),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val (line1, line2) = when (mode) {
                        DeckMode.PLAYING, DeckMode.PAUSED_SESSION -> title.ifBlank { "Unknown track" } to artist
                        DeckMode.PAUSED_MEMORY -> "Nothing playing" to if (title.isNotBlank()) "Last · $title" else "Play something anywhere"
                        DeckMode.NEEDS_ACCESS -> "Player" to "Allow notification access"
                    }
                    Text(
                        text = line1,
                        style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = (-0.1).sp),
                        color = if (mode == DeckMode.PLAYING || mode == DeckMode.PAUSED_SESSION) colors.textPrimary else colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (line2.isNotBlank()) {
                        Text(
                            text = line2,
                            style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 12.5.sp),
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Canvas(modifier = Modifier.size(width = 21.dp, height = 16.dp)) {
                    val barW = 3.dp.toPx()
                    val gap = (size.width - barW * 4) / 3f
                    for (i in 0 until 4) {
                        val hFrac = if (playing) 0.3f + 0.7f * abs(sin(phase * (4.1f + i * 1.7f) + i * 1.3f)) else 0f
                        val barH = maxOf(3.dp.toPx(), size.height * hFrac)
                        drawRect(
                            color = colors.accent,
                            topLeft = Offset(i * (barW + gap), size.height - barH),
                            size = Size(barW, barH)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val sideEnabled = mode == DeckMode.PLAYING || mode == DeckMode.PAUSED_SESSION
                TransportKey("|<", Modifier.weight(1f), enabled = sideEnabled, onClick = onPrev)
                val (centerText, filled) = when (mode) {
                    DeckMode.PLAYING -> "||" to true
                    DeckMode.PAUSED_SESSION -> "▶" to true
                    DeckMode.PAUSED_MEMORY -> "▶  RESUME" to false
                    DeckMode.NEEDS_ACCESS -> "ALLOW" to false
                }
                TransportKey(centerText, Modifier.weight(1.4f), primary = true, filled = filled, onClick = onCenter)
                TransportKey(">|", Modifier.weight(1f), enabled = sideEnabled, onClick = onNext)
            }
        }
    }
}

@Composable
private fun TransportKey(
    text: String,
    modifier: Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    filled: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalKrnlColors.current
    val shape = RoundedCornerShape(2.dp)
    val bg = when {
        primary && filled -> colors.accent
        primary -> Color.Transparent
        else -> colors.surfaceElevated
    }
    val fg = when {
        primary && filled -> colors.onAccent
        primary -> colors.accent
        else -> colors.textSecondary
    }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .background(bg)
            .then(if (primary && !filled) Modifier.border(1.5.dp, colors.accent, shape) else Modifier)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = Mono,
                fontWeight = FontWeight.Bold,
                fontSize = if (text.length > 3) 11.5.sp else 13.sp,
                letterSpacing = if (text.length > 3) 1.4.sp else 0.sp
            ),
            color = fg.copy(alpha = if (enabled) 1f else 0.4f)
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDeck(
    colors: KrnlColors,
    platterDeg: Float,
    armDeg: Float,
    labelAlpha: Float
) {
    val unit = min(size.width / 200f, size.height / 176f)
    val cx = size.width / 2f
    val cy = size.height / 2f
    fun p(x: Float, y: Float) = Offset(cx + x * unit, cy + y * unit)

    val recordColor = if (colors.isLight) Color(0xFF24231F) else Color(0xFF0C0C0E)
    val grooveColor = if (colors.isLight) Color(0xFF3A3833) else colors.border
    val armColor = if (colors.isLight) Color(0xFFC9C3B6) else colors.textPrimary
    val center = p(-14f, 0f)

    drawCircle(colors.surfaceElevated, radius = 78f * unit, center = center)
    drawCircle(recordColor, radius = 74f * unit, center = center)
    var r = 30f
    while (r < 72f) {
        drawCircle(grooveColor, radius = r * unit, center = center, style = Stroke(width = 0.6f * unit), alpha = 0.9f)
        r += 4f
    }
    drawArc(
        color = Color.White,
        startAngle = -90f,
        sweepAngle = 45f,
        useCenter = false,
        topLeft = Offset(center.x - 64f * unit, center.y - 64f * unit),
        size = Size(128f * unit, 128f * unit),
        style = Stroke(width = 10f * unit),
        alpha = 0.06f
    )
    rotate(platterDeg, pivot = center) {
        drawCircle(colors.accent, radius = 24f * unit, center = center, alpha = labelAlpha)
        drawLine(
            color = colors.onAccent,
            start = Offset(center.x - 12f * unit, center.y - 7f * unit),
            end = Offset(center.x + 12f * unit, center.y - 7f * unit),
            strokeWidth = 1.5f * unit,
            alpha = 0.35f
        )
        drawCircle(colors.onAccent, radius = 1.6f * unit, center = Offset(center.x, center.y + 14f * unit), alpha = 0.35f)
    }
    drawCircle(colors.onAccent, radius = 3f * unit, center = center)

    val pivot = p(78f, -64f)
    fun local(x: Float, y: Float) = Offset(pivot.x + x * unit, pivot.y + y * unit)
    rotate(armDeg, pivot = pivot) {
        drawRect(colors.textSecondary, topLeft = local(-4f, -18f), size = Size(8f * unit, 10f * unit))
        val arm = Path().apply {
            moveTo(local(0f, 0f).x, local(0f, 0f).y)
            lineTo(local(0f, 92f).x, local(0f, 92f).y)
            lineTo(local(-12f, 112f).x, local(-12f, 112f).y)
        }
        drawPath(arm, armColor, style = Stroke(width = 3f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
        rotate(30f, pivot = local(-13f, 115f)) {
            drawRoundRect(
                color = armColor,
                topLeft = local(-19f, 108f),
                size = Size(12f * unit, 14f * unit),
                cornerRadius = CornerRadius(1.5f * unit)
            )
        }
    }
    drawCircle(colors.surfaceElevated, radius = 11f * unit, center = pivot)
    drawCircle(colors.border, radius = 11f * unit, center = pivot, style = Stroke(width = 1f * unit))
    drawCircle(colors.textSecondary, radius = 4.5f * unit, center = pivot)
}

@Composable
fun WellbeingTile(
    wellbeing: DigitalWellbeingSnapshot,
    budgetMinutes: Int,
    resistedToday: Int,
    onOpen: () -> Unit,
    onGrant: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    if (!wellbeing.hasPermission) {
        Tile(modifier = modifier, onClick = onGrant) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text("SCREEN TIME", style = CaptionStyle, color = colors.textMuted)
                Column {
                    Text(
                        text = "See where your day goes.",
                        style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.4).sp),
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Hourly use, top apps, unlocks. Read from Android, never leaves this phone.",
                        style = TextStyle(fontFamily = Sans, fontSize = 12.5.sp, lineHeight = 17.sp),
                        color = colors.textSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .border(1.5.dp, colors.accent, RoundedCornerShape(2.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("ALLOW USAGE ACCESS", style = MonoSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp), color = colors.accent)
                }
            }
        }
        return
    }

    val total = wellbeing.totalScreenTimeMs
    val ratio = BudgetMath.ratio(total, budgetMinutes)
    val filled = BudgetMath.filledBlocks(total, budgetMinutes)
    val over = ratio > 1f
    val delta = BudgetMath.deltaLabel(total, wellbeing.avgSoFarMs)
    val top = wellbeing.topApps.take(3)
    val other = (total - top.sumOf { it.durationMs }).coerceAtLeast(0L)

    Tile(modifier = modifier, onClick = onOpen) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 14.dp, top = 13.dp, bottom = 10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("SCREEN TIME", style = CaptionStyle, color = colors.textMuted)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatDuration(total),
                        style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 38.sp, lineHeight = 40.sp, letterSpacing = (-1.4).sp),
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    Canvas(modifier = Modifier.width(196.dp).height(5.dp)) {
                        val gap = 3.dp.toPx()
                        val blockW = (size.width - gap * 11) / 12f
                        for (i in 0 until 12) {
                            val c = when {
                                over -> colors.danger
                                i < filled -> colors.accent
                                else -> colors.border
                            }
                            drawRect(c, topLeft = Offset(i * (blockW + gap), 0f), size = Size(blockW, size.height))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = if (over) colors.danger else colors.textSecondary)) {
                                append("${(ratio * 100).toInt()}% of ${budgetLabel(budgetMinutes)} budget")
                            }
                            if (delta != null) {
                                withStyle(SpanStyle(color = colors.textMuted)) { append("  ·  $delta") }
                            }
                        },
                        style = MonoSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = wellbeing.unlockCount.toString(),
                        style = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 28.sp),
                        color = colors.textPrimary
                    )
                    Text("unlocks", style = MonoSmall, color = colors.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = resistedToday.toString(),
                        style = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 20.sp),
                        color = colors.accent
                    )
                    Text("paused", style = MonoSmall, color = colors.textSecondary)
                }
            }

            if (top.isNotEmpty()) {
                Spacer(Modifier.height(11.dp))
                val alphas = listOf(1f, 0.62f, 0.38f)
                Canvas(modifier = Modifier.fillMaxWidth().height(7.dp)) {
                    val parts = top.map { it.durationMs } + other
                    val sum = parts.sum().coerceAtLeast(1L).toFloat()
                    val gap = 2.dp.toPx()
                    val usable = size.width - gap * (parts.size - 1)
                    var x = 0f
                    parts.forEachIndexed { i, ms ->
                        val w = usable * (ms / sum)
                        if (w > 0f) {
                            val c = if (i < top.size) colors.accent.copy(alpha = alphas[i]) else colors.border
                            drawRect(c, topLeft = Offset(x, 0f), size = Size(w, size.height))
                        }
                        x += w + gap
                    }
                }
                Spacer(Modifier.height(7.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    top.forEachIndexed { i, app ->
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).background(colors.accent.copy(alpha = alphas[i])))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = app.label,
                                style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 11.5.sp),
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(shortMinutes(app.durationMs), style = MonoSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                        }
                    }
                    repeat(3 - top.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            Spacer(Modifier.height(9.dp))
            val hourly = wellbeing.hourlyMs
            val nowHour = wellbeing.currentHour
            Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
                val gap = 2.dp.toPx()
                val barW = (size.width - gap * 23) / 24f
                val peak = (hourly.maxOrNull() ?: 0L).coerceAtLeast(15 * 60_000L).toFloat()
                val minH = 2.dp.toPx()
                for (i in 0 until 24) {
                    val v = hourly.getOrElse(i) { 0L }
                    val h = maxOf(minH, size.height * (v / peak))
                    val c = when {
                        i == nowHour -> colors.accent
                        i < nowHour -> colors.textSecondary
                        else -> colors.border
                    }
                    drawRect(
                        color = c,
                        topLeft = Offset(i * (barW + gap), size.height - h),
                        size = Size(barW, h),
                        alpha = if (i < nowHour) 0.85f else 1f
                    )
                }
                drawLine(colors.border, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            }
            Spacer(Modifier.height(3.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("00", "06", "12", "18", "24").forEach {
                    Text(it, style = MonoSmall.copy(fontSize = 9.sp), color = colors.textMuted)
                }
            }
        }
    }
}

@Composable
fun UsualTile(
    apps: List<AppEntry>,
    labelFor: (AppEntry) -> String,
    hour: Int,
    hasPermission: Boolean,
    onLaunch: (AppEntry) -> Unit,
    onLongPress: (AppEntry) -> Unit,
    onGrant: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    Tile(modifier = modifier, onClick = if (!hasPermission) onGrant else null) {
        Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 3.dp, end = 3.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("usually now", style = CaptionStyle.copy(letterSpacing = 1.4.sp), color = colors.textMuted)
                Text(
                    text = String.format(Locale.US, "%02d–%02dh", hour, (hour + 1) % 24),
                    style = CaptionStyle.copy(letterSpacing = 1.sp),
                    color = colors.textMuted
                )
            }
            if (apps.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                    Text(
                        text = if (hasPermission) "Learning your routine…" else "Learns your routine once usage access is on",
                        style = TextStyle(fontFamily = Sans, fontSize = 12.sp, lineHeight = 16.sp),
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 3.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (i in 0 until 4) {
                        val app = apps.getOrNull(i)
                        UsualCell(
                            app = app,
                            label = app?.let(labelFor).orEmpty(),
                            highlight = i == 0,
                            onClick = { app?.let(onLaunch) },
                            onLongClick = { app?.let(onLongPress) },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UsualCell(
    app: AppEntry?,
    label: String,
    highlight: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier
) {
    val colors = LocalKrnlColors.current
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceElevated)
            .then(if (app != null) Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick) else Modifier)
    ) {
        if (app != null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AppGlyph(app = app, displayName = label, color = colors.textPrimary, size = 22.dp)
                Spacer(Modifier.height(7.dp))
                Text(
                    text = label,
                    style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 10.5.sp),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (highlight) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(colors.accent)
                )
            }
        }
    }
}

fun spanWidth(colW: Dp, gap: Dp, n: Int): Dp = colW * n + gap * (n - 1)

private fun budgetLabel(minutes: Int): String =
    if (minutes % 60 == 0) "${minutes / 60}h" else "${minutes / 60}h ${minutes % 60}m"

private fun shortMinutes(ms: Long): String {
    val m = ms / 60_000L
    return if (m >= 60) "${m / 60}h${m % 60}m" else "${m}m"
}
