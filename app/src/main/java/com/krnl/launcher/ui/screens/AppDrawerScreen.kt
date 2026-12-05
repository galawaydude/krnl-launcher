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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.domain.CliResult
import com.krnl.launcher.ui.LauncherUiState
import com.krnl.launcher.ui.components.KrnlChipButton
import com.krnl.launcher.ui.components.SectionHeader
import com.krnl.launcher.ui.theme.LocalKrnlColors
import com.krnl.launcher.util.Haptics
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AppDrawerScreen(
    state: LauncherUiState,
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
    val haptics = state.settings.hapticsEnabled
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val alphabetIndex = remember(state.filteredApps, state.settings.aliases) {
        val map = linkedMapOf<Char, Int>()
        state.filteredApps.forEachIndexed { idx, app ->
            val first = app.displayLabel(state.settings.aliases)
                .trim()
                .firstOrNull()
                ?.uppercaseChar()
                ?.let { if (it in 'A'..'Z') it else '#' }
                ?: '#'
            if (!map.containsKey(first)) {
                map[first] = idx
            }
        }
        map
    }

    val sharedLabels = remember(state.allApps, state.settings.aliases) {
        state.allApps.groupingBy { it.displayLabel(state.settings.aliases).lowercase(Locale.US) }
            .eachCount().filterValues { it > 1 }.keys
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
                    state.showHiddenVault -> "VAULT"
                    else -> "APPS"
                },
                title = when {
                    pickingSlot != null -> "CHOOSE AN APP"
                    state.showHiddenVault -> "HIDDEN APPS"
                    else -> "ALL APPS"
                },
                trailing = "${state.filteredApps.size}",
                activeLed = state.showHiddenVault,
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
            Text(
                text = ">",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.accent
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (state.query.isEmpty()) {
                    Text(
                        text = "search apps, =24*7, or >help",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                }
                BasicTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        Haptics.click(context, haptics)
                        onSubmitQuery()
                    }),
                    modifier = Modifier.fillMaxWidth().focusRequester(searchFocus)
                )
            }
            if (state.query.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "[CLR]",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    modifier = Modifier.clickable {
                        Haptics.tick(context, haptics)
                        onClearQuery()
                    }
                )
            } else if (state.showHiddenVault) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "[EXIT]",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent,
                    modifier = Modifier.clickable {
                        Haptics.tick(context, haptics)
                        onToggleHiddenVault()
                    }
                )
            }
        }

        if (state.cliResult !is CliResult.None) {
            Spacer(Modifier.height(10.dp))
            CliResultCard(
                result = state.cliResult,
                onExecute = {
                    Haptics.click(context, haptics)
                    onSubmitQuery()
                }
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.weight(1f)) {
            if (state.filteredApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (state.showHiddenVault) {
                            "Vault is empty.\nLong-press any app to hide it."
                        } else {
                            "No matching process.\nTry > help for shell commands."
                        },
                        style = MaterialTheme.typography.bodyMedium,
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
                        items = state.filteredApps,
                        key = { it.key }
                    ) { app ->
                        val displayName = app.displayLabel(state.settings.aliases)
                        val isPinned = state.settings.pinnedKeys.contains(app.key)
                        val isGuarded = state.settings.guardedKeys.contains(app.key)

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
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (isPinned) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (displayName.lowercase(Locale.US) in sharedLabels && !app.isWorkProfile) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = app.vendor,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                            }
                            if (app.isWorkProfile) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "WRK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                            }
                            if (isGuarded) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "GRD",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accent
                                )
                            }
                            if (isPinned) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "PIN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (state.query.isBlank() && alphabetIndex.size > 4) {
                Spacer(Modifier.width(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    alphabetIndex.entries.forEach { (letter, targetIndex) ->
                        Text(
                            text = letter.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                            modifier = Modifier
                                .clickable {
                                    Haptics.tick(context, haptics)
                                    coroutineScope.launch {
                                        listState.scrollToItem(targetIndex)
                                    }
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
                Text(
                    text = "RESULT",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${result.expression} = ${result.formattedResult}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
            }
            is CliResult.InfoMessage -> {
                Text(
                    text = result.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent
                )
                Spacer(Modifier.height(6.dp))
                result.lines.forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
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
                    Text(
                        text = label.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    KrnlChipButton(
                        label = "EXEC ↵",
                        highlighted = true,
                        onClick = onExecute
                    )
                }
            }
        }
    }
}
