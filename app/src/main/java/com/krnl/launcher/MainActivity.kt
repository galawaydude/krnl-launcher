package com.krnl.launcher

import android.app.WallpaperManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.krnl.launcher.ui.lumia.Glyph
import com.krnl.launcher.ui.lumia.GlyphIcon
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.krnl.launcher.ui.StartViewModel
import com.krnl.launcher.ui.lumia.AppListScreen
import com.krnl.launcher.ui.lumia.LocalMetro
import com.krnl.launcher.ui.lumia.MetroEase
import com.krnl.launcher.ui.lumia.MetroTheme
import com.krnl.launcher.ui.lumia.MetroType
import com.krnl.launcher.ui.lumia.SettingsScreen
import com.krnl.launcher.ui.lumia.StartScreen
import com.krnl.launcher.ui.lumia.metroFor
import com.krnl.launcher.util.Haptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val viewModel: StartViewModel by viewModels()
    private val homePresses = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            homePresses.tryEmit(Unit)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val ui by viewModel.ui.collectAsStateWithLifecycle()
            val metro = remember(ui.prefs.accent, ui.prefs.light, ui.prefs.appColors) { metroFor(ui.prefs.accent, ui.prefs.light, ui.prefs.appColors) }

            LaunchedEffect(metro.light) {
                val style = if (metro.light) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT) else SystemBarStyle.dark(Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            LaunchedEffect(metro.bg) {
                val argb = metro.bg.toArgb()
                window.setBackgroundDrawable(ColorDrawable(argb))
                if (viewModel.lastWallpaperArgb() != argb) {
                    withContext(Dispatchers.IO) {
                        val ok = runCatching {
                            val bmp = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(argb)
                            WallpaperManager.getInstance(applicationContext)
                                .setBitmap(bmp, null, false, WallpaperManager.FLAG_SYSTEM)
                            bmp.recycle()
                            true
                        }.getOrDefault(false)
                        if (ok) viewModel.setLastWallpaperArgb(argb)
                    }
                }
            }

            MetroTheme(metro) {
                Root(viewModel, homePresses)
            }
        }
    }
}

@Composable
private fun Root(vm: StartViewModel, homePresses: MutableSharedFlow<Unit>) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val metro = LocalMetro.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val lifecycle = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(pageCount = { 2 })
    val insets = WindowInsets.safeDrawing
    val top = with(density) { insets.getTop(this).toDp() }
    val systemBottom = with(density) { insets.getBottom(this).toDp() }
    val bottom = systemBottom + NAV_BAR

    var editKey by remember { mutableStateOf<String?>(null) }
    var settings by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var exiting by remember { mutableStateOf(false) }
    var entering by remember { mutableIntStateOf(0) }
    var listReset by remember { mutableIntStateOf(0) }
    var toast by remember { mutableStateOf<String?>(null) }
    var searchNow by remember { mutableStateOf(false) }

    fun closeAll() {
        picking = false
        settings = false
        editKey = null
    }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> if (exiting) {
                    exiting = false
                    entering++
                }
                Lifecycle.Event.ON_STOP -> {
                    editKey = null
                    picking = false
                    if (pager.currentPage != 0) scope.launch { pager.scrollToPage(0) }
                }
                else -> Unit
            }
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        homePresses.collect {
            closeAll()
            listReset++
            if (pager.currentPage != 0) pager.animateScrollToPage(0)
        }
    }

    LaunchedEffect(Unit) {
        vm.messages.collect { toast = it }
    }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2200)
            toast = null
        }
    }

    LaunchedEffect(pager.currentPage) {
        if (pager.currentPage == 1) vm.resolveAllLabels() else listReset++
    }

    BackHandler(enabled = true) {
        when {
            picking -> picking = false
            settings -> settings = false
            editKey != null -> editKey = null
            pager.currentPage != 0 -> scope.launch { pager.animateScrollToPage(0) }
            else -> Unit
        }
    }

    Box(Modifier.fillMaxSize().background(metro.bg)) {
        HorizontalPager(
            state = pager,
            userScrollEnabled = editKey == null && !settings,
            beyondViewportPageCount = 0,
            key = { it }
        ) { page ->
            if (page == 0) {
                StartScreen(
                    tiles = ui.tiles,
                    columns = if (ui.prefs.moreTiles) 6 else 4,
                    editKey = editKey,
                    exiting = exiting,
                    entering = entering,
                    topInset = top,
                    bottomInset = bottom,
                    iconFor = vm::icon,
                    peekIcon = vm::peekIcon,
                    onTap = { app, _ ->
                        if (ui.prefs.haptics) Haptics.tick(context, true)
                        if (!exiting) {
                            exiting = true
                            scope.launch {
                                delay(300)
                                vm.launch(app)
                                delay(1200)
                                if (exiting && lifecycle.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                                    exiting = false
                                    entering++
                                }
                            }
                        }
                    },
                    onEdit = {
                        if (it != null && editKey == null && ui.prefs.haptics) Haptics.heavy(context, true)
                        editKey = it
                    },
                    onUnpin = {
                        vm.unpin(it)
                        editKey = null
                    },
                    onResize = vm::resize,
                    onMove = vm::move,
                    onBackgroundLongPress = { settings = true }
                )
            } else {
                AppListScreen(
                    groups = ui.groups,
                    pinned = ui.pinned,
                    topInset = top,
                    bottomInset = bottom,
                    iconFor = vm::icon,
                    peekIcon = vm::peekIcon,
                    onLaunch = vm::launch,
                    onPin = {
                        vm.pin(it)
                        scope.launch { pager.animateScrollToPage(0) }
                    },
                    onUnpin = { vm.unpin(it.key) },
                    onUninstall = vm::uninstall,
                    onInfo = vm::appInfo,
                    onOpenSettings = { settings = true },
                    resetKey = listReset,
                    searchNow = searchNow,
                    onSearchOpened = { searchNow = false }
                )
            }
        }

        NavBar(
            bottomInset = systemBottom,
            modifier = Modifier.align(Alignment.BottomCenter),
            onStart = {
                when {
                    editKey != null -> editKey = null
                    pager.currentPage == 0 -> scope.launch { pager.animateScrollToPage(1) }
                    else -> scope.launch { pager.animateScrollToPage(0) }
                }
            },
            onSearch = {
                editKey = null
                searchNow = true
                scope.launch { pager.animateScrollToPage(1) }
            }
        )

        AnimatedVisibility(
            visible = settings,
            enter = fadeIn(tween(120)) + slideInHorizontally(tween(320, easing = MetroEase)) { it / 5 },
            exit = fadeOut(tween(140)) + slideOutHorizontally(tween(160)) { it / 8 }
        ) {
            SettingsScreen(
                prefs = ui.prefs,
                topInset = top,
                bottomInset = bottom,
                picking = picking,
                onPicking = { picking = it },
                onAccent = vm::setAccent,
                onLight = vm::setLight,
                onMoreTiles = vm::setMoreTiles,
                onHaptics = vm::setHaptics,
                onAppColors = vm::setAppColors,
                onDefaultHome = vm::openHomeSettings
            )
        }

        toast?.let {
            BasicText(
                it,
                style = MetroType.ListSub.copy(color = metro.bg),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottom + 24.dp)
                    .background(metro.fg)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}

private val NAV_BAR = 48.dp

@Composable
private fun NavBar(bottomInset: androidx.compose.ui.unit.Dp, onStart: () -> Unit, onSearch: () -> Unit, modifier: Modifier = Modifier) {
    val metro = LocalMetro.current
    Box(
        modifier
            .fillMaxWidth()
            .background(metro.bg)
            .padding(bottom = bottomInset)
            .height(NAV_BAR)
    ) {
        Box(
            Modifier
                .align(Alignment.Center)
                .size(NAV_BAR * 1.6f, NAV_BAR)
                .pointerInput(Unit) { detectTapGestures { onStart() } },
            contentAlignment = Alignment.Center
        ) {
            GlyphIcon(Glyph.LIST, metro.fg, 26.dp, weight = 0.09f)
        }
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 28.dp)
                .size(NAV_BAR * 1.6f, NAV_BAR)
                .pointerInput(Unit) { detectTapGestures { onSearch() } },
            contentAlignment = Alignment.Center
        ) {
            GlyphIcon(Glyph.SEARCH, metro.fg, 26.dp, weight = 0.09f)
        }
    }
}
