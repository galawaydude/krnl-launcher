package com.krnl.launcher.ui.lumia

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.krnl.launcher.data.repository.StartPrefs

@Composable
fun SettingsScreen(
    prefs: StartPrefs,
    topInset: Dp,
    bottomInset: Dp,
    picking: Boolean,
    onPicking: (Boolean) -> Unit,
    onAccent: (String) -> Unit,
    onLight: (Boolean) -> Unit,
    onMoreTiles: (Boolean) -> Unit,
    onHaptics: (Boolean) -> Unit,
    onAppColors: (Boolean) -> Unit,
    onDefaultHome: () -> Unit
) {
    val metro = LocalMetro.current
    BoxWithConstraints(Modifier.fillMaxSize().background(metro.bg).pointerInput(Unit) { detectTapGestures { } }) {
        val side = maxWidth * 0.05f
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = side, end = side, top = topInset + side * 0.8f, bottom = bottomInset + side * 2)
        ) {
            BasicText("SETTINGS", style = MetroType.AppHeader.copy(color = metro.fg))
            BasicText("start+theme", style = MetroType.PageTitle.copy(color = metro.fg), modifier = Modifier.offset(x = (-2).dp).padding(top = 2.dp, bottom = side))

            Item("background", if (prefs.light) "light" else "dark", accentSub = false) { onLight(!prefs.light) }
            Item("accent colour", prefs.accent, accentSub = true) { onPicking(true) }
            Toggle("app colours", "let apps paint their tiles in their own colour", prefs.appColors) { onAppColors(it) }
            Toggle("show more tiles", "fit three medium tiles across Start", prefs.moreTiles) { onMoreTiles(it) }
            Toggle("vibrate on touch", "a short tick when tiles are pressed", prefs.haptics) { onHaptics(it) }
            Item("default home", "make krnl your start screen", accentSub = false) { onDefaultHome() }
            Spacer(Modifier.height(side))
            BasicText(
                "Selawik font © Microsoft, SIL Open Font License 1.1",
                style = MetroType.ListSub.copy(color = metro.subtle)
            )
        }

        AnimatedVisibility(
            visible = picking,
            enter = fadeIn(tween(120)) + slideInVertically(tween(300, easing = MetroEase)) { it / 6 },
            exit = fadeOut(tween(120))
        ) {
            AccentPicker(prefs.accent, topInset, bottomInset, onPick = {
                onAccent(it)
                onPicking(false)
            })
        }
    }
}

@Composable
private fun Item(title: String, sub: String, accentSub: Boolean, onTap: () -> Unit) {
    val metro = LocalMetro.current
    Column(
        Modifier
            .fillMaxWidth()
            .tilt()
            .pointerInput(title) { detectTapGestures { onTap() } }
            .padding(vertical = 10.dp)
    ) {
        BasicText(title, style = MetroType.ListTitle.copy(color = metro.fg))
        BasicText(sub, style = MetroType.ListSub.copy(color = if (accentSub) metro.accent else metro.subtle))
    }
}

@Composable
private fun Toggle(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val metro = LocalMetro.current
    Column(
        Modifier
            .fillMaxWidth()
            .pointerInput(title, on) { detectTapGestures { onChange(!on) } }
            .padding(vertical = 10.dp)
    ) {
        BasicText(title, style = MetroType.ListTitle.copy(color = metro.fg))
        BasicText(sub, style = MetroType.ListSub.copy(color = metro.subtle))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(if (on) "On" else "Off", style = MetroType.ListTitle.copy(color = metro.fg), modifier = Modifier.weight(1f))
            MetroSwitch(on)
        }
    }
}

@Composable
private fun MetroSwitch(on: Boolean) {
    val metro = LocalMetro.current
    val thumb by animateDpAsState(if (on) 52.dp else 0.dp, tween(160, easing = MetroEase), label = "t")
    Box(
        Modifier
            .size(width = 72.dp, height = 30.dp)
            .border(2.dp, metro.fg)
            .padding(4.dp)
    ) {
        Box(Modifier.fillMaxSize().background(if (on) metro.accent else Color.Transparent))
        Box(
            Modifier
                .offset(x = thumb - 4.dp, y = (-4).dp)
                .size(width = 16.dp, height = 30.dp)
                .background(metro.fg)
        )
    }
}

@Composable
private fun AccentPicker(current: String, topInset: Dp, bottomInset: Dp, onPick: (String) -> Unit) {
    val metro = LocalMetro.current
    BoxWithConstraints(Modifier.fillMaxSize().background(metro.bg).pointerInput(Unit) { detectTapGestures { } }) {
        val side = maxWidth * 0.05f
        val gap = maxWidth * 0.025f
        val cell = (maxWidth - side * 2 - gap * 3) / 4
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = side, end = side, top = topInset + side, bottom = bottomInset + side)
        ) {
            BasicText("ACCENTS", style = MetroType.AppHeader.copy(color = metro.fg))
            Spacer(Modifier.height(side))
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                Accents.chunked(4).forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        line.forEach { a ->
                            Box(
                                Modifier
                                    .size(cell)
                                    .tilt()
                                    .then(if (a.name == current) Modifier.border(3.dp, metro.fg) else Modifier)
                                    .padding(if (a.name == current) 5.dp else 0.dp)
                                    .background(a.color)
                                    .pointerInput(a.name) { detectTapGestures { onPick(a.name) } }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(side))
            BasicText(current, style = MetroType.ListTitle.copy(color = metro.fg))
        }
    }
}
