package com.krnl.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.data.model.KrnlSettings
import com.krnl.launcher.domain.CliResult
import com.krnl.launcher.ui.DrawerUiState
import com.krnl.launcher.ui.components.KrnlChipButton
import com.krnl.launcher.ui.components.SectionHeader
import com.krnl.launcher.ui.theme.KrnlText
import com.krnl.launcher.ui.theme.KrnlType
import com.krnl.launcher.ui.theme.LocalKrnlColors
import com.krnl.launcher.util.Haptics
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AppDrawerScreen(
    drawer: DrawerUiState,
    settings: KrnlSettings,
    onClose: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmitQuery: () -> Unit,
    onClearQuery: () -> Unit,
    onToggleHiddenVault: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
    autoFocusSearch: Boolean = false,
    pickingSlot: Int? = null
) {
    val searchFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(autoFocusSearch) {
        if (autoFocusSearch) {
            withFrameNanos { }
            runCatching { searchFocus.requestFocus() }
            keyboard?.show()
        }
    }
    val colors = LocalKrnlColors.current
    val context = LocalContext.current
    val haptics = settings.hapticsEnabled
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val alphabetIndex = remember(drawer.filteredApps, settings.aliases) {
        val map = linkedMapOf<Char, Int>()
        drawer.filteredApps.forEachIndexed { idx, app ->
            val first = app.displayLabel(settings.aliases)
                .trim()
                .firstOrNull()
                ?.uppercaseChar()
                ?.let { if (it in 'A'..'Z') it else '#' }
                ?: '#'
            if (!map.containsKey(first)) map[first] = idx
        }
        map
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SectionHeader(
                tag = when {
                    pickingSlot != null -> "TILE ${pickingSlot + 1}"
                    drawer.showHiddenVault -> "VAULT"
                    else -> "APPS"
                },
                title = when {
                    pickingSlot != null -> "CHOOSE AN APP"
                    drawer.showHiddenVault -> "HIDDEN APPS"
                    else -> "ALL APPS"
                },
                trailing = "${drawer.filteredApps.size}",
                activeLed = drawer.showHiddenVault,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            KrnlChipButton(
                label = "[×]",
                onClick = {
                    Haptics.tick(context, haptics)
                    onClose()
                }
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(colors.surfaceElevated)
                .border(1.dp, colors.borderStrong, RoundedCornerShape(3.dp))
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KrnlText(
                text = ">",
                style = KrnlType.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.accent
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (drawer.query.isEmpty()) {
                    KrnlText(
                        text = "search apps, =24*7, or >help",
                        style = KrnlType.bodyMedium,
                        color = colors.textMuted
                    )
                }
                BasicTextField(
                    value = drawer.query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = KrnlType.bodyLarge.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        Haptics.click(context, haptics)
                        onSubmitQuery()
                    }),
                    modifier = Modifier.fillMaxWidth().focusRequester(searchFocus)
                )
            }
            if (drawer.query.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                KrnlText(
                    text = "[CLR]",
                    style = KrnlType.labelSmall,
                    color = colors.textSecondary,
                    modifier = Modifier.clickable {
                        Haptics.tick(context, haptics)
                        onClearQuery()
                    }
                )
            } else if (drawer.showHiddenVault) {
                Spacer(Modifier.width(8.dp))
                KrnlText(
                    text = "[EXIT]",
                    style = KrnlType.labelSmall,
                    color = colors.accent,
                    modifier = Modifier.clickable {
                        Haptics.tick(context, haptics)
                        onToggleHiddenVault()
                    }
                )
            }
        }

        if (drawer.cliResult !is CliResult.None) {
            Spacer(Modifier.height(10.dp))
            CliResultCard(
                result = drawer.cliResult,
                onExecute = {
                    Haptics.click(context, haptics)
                    onSubmitQuery()
                }
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.weight(1f)) {
            if (drawer.filteredApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    KrnlText(
                        text = if (drawer.showHiddenVault) {
                            "Vault is empty.\nLong-press any app to hide it."
                        } else {
                            "No matching apps.\nTry > help for commands."
                        },
                        style = KrnlType.bodyMedium,
                        color = colors.textMuted
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(
                        items = drawer.filteredApps,
                        key = { it.key }
                    ) { app ->
                        val displayName = app.displayLabel(settings.aliases)
                        val isPinned = settings.pinnedKeys.contains(app.key)
                        val isGuarded = settings.guardedKeys.contains(app.key)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(3.dp))
                                .combinedClickable(
                                    onClick = {
                                        Haptics.click(context, haptics)
                                        onLaunchApp(app)
                                    },
                                    onLongClick = {
                                        Haptics.heavy(context, haptics)
                                        onLongPressApp(app)
                                    }
                                )
                                .padding(vertical = 11.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KrnlText(
                                text = displayName,
                                style = KrnlType.bodyLarge.copy(
                                    fontWeight = if (isPinned) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (displayName.lowercase(Locale.US) in drawer.sharedLabels && !app.isWorkProfile) {
                                Spacer(Modifier.width(6.dp))
                                KrnlText(text = app.vendor, style = KrnlType.labelSmall, color = colors.textMuted)
                            }
                            if (app.isWorkProfile) {
                                Spacer(Modifier.width(6.dp))
                                KrnlText(text = "WRK", style = KrnlType.labelSmall, color = colors.textMuted)
                            }
                            if (isGuarded) {
                                Spacer(Modifier.width(6.dp))
                                KrnlText(text = "GRD", style = KrnlType.labelSmall, color = colors.accent)
                            }
                            if (isPinned) {
                                Spacer(Modifier.width(6.dp))
                                KrnlText(text = "PIN", style = KrnlType.labelSmall, color = colors.textSecondary)
                            }
                        }
                    }
                }
            }

            if (drawer.query.isBlank() && alphabetIndex.size > 4) {
                Spacer(Modifier.width(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    alphabetIndex.entries.forEach { (letter, targetIndex) ->
                        KrnlText(
                            text = letter.toString(),
                            style = KrnlType.labelSmall,
                            color = colors.textMuted,
                            modifier = Modifier
                                .clickable {
                                    Haptics.tick(context, haptics)
                                    coroutineScope.launch { listState.scrollToItem(targetIndex) }
                                }
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CliResultCard(
    result: CliResult,
    onExecute: () -> Unit
) {
    val colors = LocalKrnlColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(colors.surface)
            .border(1.dp, colors.accent, RoundedCornerShape(3.dp))
            .padding(12.dp)
    ) {
        when (result) {
            is CliResult.CalcOutput -> {
                KrnlText(text = "RESULT", style = KrnlType.labelSmall, color = colors.accent)
                Spacer(Modifier.height(4.dp))
                KrnlText(
                    text = "${result.expression} = ${result.formattedResult}",
                    style = KrnlType.headlineMedium,
                    color = colors.textPrimary
                )
            }
            is CliResult.InfoMessage -> {
                KrnlText(text = result.title, style = KrnlType.labelSmall, color = colors.accent)
                Spacer(Modifier.height(6.dp))
                result.lines.forEach { line ->
                    KrnlText(text = line, style = KrnlType.bodyMedium, color = colors.textSecondary)
                }
            }
            else -> {
                val label = when (result) {
                    is CliResult.SwitchTheme -> "SWITCH THEME -> ${result.themeId.displayName}"
                    is CliResult.ToggleHiddenVault -> "TOGGLE HIDDEN APPS VAULT"
                    is CliResult.OpenSystemDeck -> "OPEN SCREEN TIME"
                    is CliResult.OpenSettings -> "OPEN SETTINGS"
                    else -> "EXECUTE"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    KrnlText(
                        text = label.uppercase(Locale.US),
                        style = KrnlType.labelMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    KrnlChipButton(label = "EXEC ↵", highlighted = true, onClick = onExecute)
                }
            }
        }
    }
}
