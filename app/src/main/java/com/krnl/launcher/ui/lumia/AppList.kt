package com.krnl.launcher.ui.lumia

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.data.repository.TileIcon
import com.krnl.launcher.domain.AppGroups
import com.krnl.launcher.domain.FuzzyMatcher
import kotlinx.coroutines.launch

private sealed interface ListRow {
    val id: String
    data class Header(val letter: String) : ListRow { override val id = "h:$letter" }
    data class App(val app: AppEntry) : ListRow { override val id = "a:${app.key}" }
}

@Composable
fun AppListScreen(
    groups: List<Pair<String, List<AppEntry>>>,
    pinned: Set<String>,
    topInset: Dp,
    bottomInset: Dp,
    iconFor: suspend (AppEntry) -> TileIcon?,
    peekIcon: (AppEntry) -> TileIcon?,
    onLaunch: (AppEntry) -> Unit,
    onPin: (AppEntry) -> Unit,
    onUnpin: (AppEntry) -> Unit,
    onUninstall: (AppEntry) -> Unit,
    onInfo: (AppEntry) -> Unit,
    onOpenSettings: () -> Unit,
    resetKey: Int,
    searchNow: Boolean = false,
    onSearchOpened: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val metro = LocalMetro.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var jump by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    androidx.activity.compose.BackHandler(enabled = menuFor != null || jump || searching) {
        when {
            menuFor != null -> menuFor = null
            jump -> jump = false
            else -> {
                searching = false
                query = ""
            }
        }
    }

    LaunchedEffect(resetKey) {
        jump = false
        searching = false
        query = ""
        menuFor = null
        listState.scrollToItem(0)
    }
    LaunchedEffect(searchNow) {
        if (searchNow) {
            searching = true
            onSearchOpened()
        }
    }

    val rows = remember(groups, query) {
        if (query.isBlank()) {
            buildList<ListRow> {
                groups.forEach { (letter, apps) ->
                    add(ListRow.Header(letter))
                    apps.forEach { add(ListRow.App(it)) }
                }
            }
        } else {
            val all = groups.flatMap { it.second }
            all.map { a -> a to FuzzyMatcher.score(query, a.label) }
                .filter { it.second > 0 }
                .sortedByDescending { it.second }
                .map { ListRow.App(it.first) }
        }
    }
    val headerIndex = remember(rows) {
        rows.withIndex().filter { it.value is ListRow.Header }.associate { (it.value as ListRow.Header).letter to it.index }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val tile = (maxWidth * 0.128f).coerceIn(44.dp, 64.dp)
        val side = maxWidth * 0.05f
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(topInset + side * 0.6f))
            Row(Modifier.padding(horizontal = side), verticalAlignment = Alignment.CenterVertically) {
                if (searching) {
                    SearchBox(query, { query = it }, onDone = {
                        (rows.firstOrNull() as? ListRow.App)?.let { onLaunch(it.app) }
                    }, onClose = {
                        searching = false
                        query = ""
                    })
                } else {
                    RoundGlyph(
                        Glyph.SEARCH, metro.fg, metro.bg, tile * 0.78f,
                        Modifier.tilt().pointerInput(Unit) { detectTapGestures { searching = true } }
                    )
                }
            }
            Spacer(Modifier.height(side * 0.6f))
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = side, end = side, bottom = bottomInset + side * 2),
                modifier = Modifier.weight(1f)
            ) {
                items(rows, key = { it.id }, contentType = { if (it is ListRow.Header) 0 else 1 }) { row ->
                    when (row) {
                        is ListRow.Header -> LetterTile(
                            row.letter, tile, metro.accent, filled = false,
                            modifier = Modifier
                                .padding(top = tile * 0.22f, bottom = tile * 0.14f)
                                .tilt()
                                .pointerInput(Unit) { detectTapGestures { jump = true } }
                        )
                        is ListRow.App -> AppRow(
                            app = row.app,
                            tile = tile,
                            dimmed = menuFor != null && menuFor?.key != row.app.key,
                            iconFor = iconFor,
                            peekIcon = peekIcon,
                            onTap = { if (menuFor != null) menuFor = null else onLaunch(row.app) },
                            onLongPress = { menuFor = row.app }
                        )
                    }
                }
                if (query.isBlank()) {
                    item(key = "krnl-settings") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = tile * 0.5f)
                                .tilt()
                                .pointerInput(Unit) { detectTapGestures { onOpenSettings() } },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(tile).background(metro.accent), contentAlignment = Alignment.Center) {
                                GlyphIcon(Glyph.SETTINGS, Color.White, tile * 0.6f)
                            }
                            Spacer(Modifier.width(tile * 0.24f))
                            BasicText("start+theme", style = MetroType.AppName.copy(color = metro.fg))
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = jump,
            enter = fadeIn(tween(120)) + scaleIn(tween(260, easing = MetroEase), initialScale = 1.15f),
            exit = fadeOut(tween(120)) + scaleOut(tween(160), targetScale = 1.1f)
        ) {
            JumpList(
                available = headerIndex.keys,
                topInset = topInset,
                onPick = { letter ->
                    jump = false
                    headerIndex[letter]?.let { scope.launch { listState.scrollToItem(it) } }
                },
                onDismiss = { jump = false }
            )
        }

        val menuApp = menuFor
        if (menuApp != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures { menuFor = null } }
            )
            ContextMenu(
                items = buildList {
                    if (menuApp.key in pinned) add("unpin from start" to { onUnpin(menuApp) }) else add("pin to start" to { onPin(menuApp) })
                    add("app info" to { onInfo(menuApp) })
                    add("uninstall" to { onUninstall(menuApp) })
                },
                onDismiss = { menuFor = null },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset)
            )
        }
    }
}

@Composable
private fun AppRow(
    app: AppEntry,
    tile: Dp,
    dimmed: Boolean,
    iconFor: suspend (AppEntry) -> TileIcon?,
    peekIcon: (AppEntry) -> TileIcon?,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val metro = LocalMetro.current
    val icon by produceState(peekIcon(app), app.key) { value = peekIcon(app) ?: iconFor(app) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = tile * 0.08f)
            .tilt()
            .pointerInput(app.key) { detectTapGestures(onTap = { onTap() }, onLongPress = { onLongPress() }) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(tile).background(metro.tileFor(icon)), contentAlignment = Alignment.Center) {
            icon?.let {
                Image(it.image, null, contentScale = ContentScale.Fit, modifier = Modifier.size(if (it.glyph) tile * 0.72f else tile * 0.62f))
            }
        }
        Spacer(Modifier.width(tile * 0.24f))
        BasicText(
            text = app.label,
            style = MetroType.AppName.copy(color = if (dimmed) metro.disabled else metro.fg),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LetterTile(letter: String, size: Dp, accent: Color, filled: Boolean, enabled: Boolean = true, modifier: Modifier = Modifier) {
    val metro = LocalMetro.current
    val ink = when {
        !enabled -> metro.disabled
        filled -> Color.White
        else -> accent
    }
    Box(
        modifier
            .size(size)
            .then(if (filled) Modifier.background(if (enabled) accent else metro.chrome) else Modifier.border(2.dp, if (enabled) accent else metro.disabled)),
    ) {
        if (letter == AppGroups.OTHER) {
            GlyphIcon(Glyph.GLOBE, ink, size * 0.5f, Modifier.align(Alignment.BottomStart).padding(start = size * 0.1f, bottom = size * 0.1f))
        } else {
            BasicText(
                letter,
                style = MetroType.Letter.copy(color = ink, fontSize = MetroType.Letter.fontSize * (size.value / 50f)),
                modifier = Modifier.align(Alignment.BottomStart).padding(start = size * 0.12f, bottom = size * 0.02f)
            )
        }
    }
}

@Composable
private fun JumpList(available: Set<String>, topInset: Dp, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val metro = LocalMetro.current
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(metro.bg.copy(alpha = 0.92f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
    ) {
        val side = maxWidth * 0.05f
        val gap = maxWidth * 0.025f
        val cell = (maxWidth - side * 2 - gap * 3) / 4
        Column(
            Modifier.padding(start = side, end = side, top = topInset + side),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            AppGroups.JUMP_KEYS.chunked(4).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    line.forEach { key ->
                        val on = key in available
                        LetterTile(
                            key, cell, metro.accent, filled = true, enabled = on,
                            modifier = Modifier
                                .then(if (on) Modifier.tilt() else Modifier)
                                .pointerInput(key, on) { detectTapGestures { if (on) onPick(key) } }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchBox(query: String, onChange: (String) -> Unit, onDone: () -> Unit, onClose: () -> Unit) {
    val metro = LocalMetro.current
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .weight(1f)
                .background(Color.White)
                .border(2.dp, metro.accent)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MetroType.ListTitle.copy(color = Color.Black),
                cursorBrush = SolidColor(metro.accent),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone() }, onGo = { onDone() }, onSearch = { onDone() }),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Go),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
        }
        Spacer(Modifier.width(10.dp))
        RoundGlyph(Glyph.BACK, metro.fg, metro.bg, 36.dp, Modifier.pointerInput(Unit) { detectTapGestures { onClose() } })
    }
}

@Composable
fun ContextMenu(items: List<Pair<String, () -> Unit>>, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val metro = LocalMetro.current
    val menuBg = if (metro.light) Color(0xFF1F1F1F) else Color.White
    val menuFg = if (metro.light) Color.White else Color.Black
    Column(
        modifier
            .fillMaxWidth()
            .background(menuBg)
            .padding(vertical = 14.dp)
    ) {
        items.forEach { (label, action) ->
            BasicText(
                label,
                style = MetroType.Menu.copy(color = menuFg),
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(label) {
                        detectTapGestures {
                            onDismiss()
                            action()
                        }
                    }
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            )
        }
    }
}
