package com.krnl.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.data.model.KrnlSettings
import com.krnl.launcher.ui.theme.LocalKrnlColors
import com.krnl.launcher.util.Haptics
import java.util.Locale

@Composable
fun AppActionOverlay(
    app: AppEntry,
    settings: KrnlSettings,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onMovePin: (Int) -> Unit,
    onReplace: (Int) -> Unit,
    onToggleGuarded: () -> Unit,
    onToggleHidden: () -> Unit,
    onSaveAlias: (String) -> Unit,
    onOpenInfo: () -> Unit,
    onUninstall: () -> Unit
) {
    val colors = LocalKrnlColors.current
    val context = LocalContext.current
    val haptics = settings.hapticsEnabled
    val isPinned = settings.pinnedKeys.contains(app.key)
    val isGuarded = settings.guardedKeys.contains(app.key)
    val isHidden = settings.hiddenKeys.contains(app.key)
    var aliasInput by remember(app.key) { mutableStateOf(settings.aliases[app.key] ?: "") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg.copy(alpha = 0.80f))
            .clickable(onClick = onDismiss)
            .imePadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.surface)
                .border(1.dp, colors.borderStrong, RoundedCornerShape(4.dp))
                .clickable(enabled = false, onClick = {})
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeader(
                tag = "PROC",
                title = app.label.uppercase(Locale.US),
                trailing = if (isPinned) "PINNED" else "BIN",
                activeLed = isPinned || isGuarded
            )

            Text(
                text = app.packageName,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.bg)
                        .border(1.dp, colors.border, RoundedCornerShape(3.dp))
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    if (aliasInput.isEmpty()) {
                        Text(
                            text = "Custom alias (e.g. 'comms')",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted
                        )
                    }
                    BasicTextField(
                        value = aliasInput,
                        onValueChange = { aliasInput = it.take(28) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                KrnlChipButton(
                    label = "SET",
                    highlighted = aliasInput.isNotBlank(),
                    onClick = {
                        Haptics.click(context, haptics)
                        onSaveAlias(aliasInput)
                        onDismiss()
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isPinned) {
                    KrnlChipButton(
                        label = "REPLACE…",
                        highlighted = true,
                        onClick = {
                            Haptics.click(context, haptics)
                            val slot = settings.pinnedKeys.indexOf(app.key)
                            onDismiss()
                            if (slot >= 0) onReplace(slot)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                KrnlChipButton(
                    label = if (isPinned) "UNPIN" else "PIN TO HOME",
                    highlighted = !isPinned,
                    onClick = {
                        Haptics.click(context, haptics)
                        onTogglePin()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
                if (isPinned) {
                    KrnlChipButton(
                        label = "↑",
                        onClick = {
                            Haptics.tick(context, haptics)
                            onMovePin(-1)
                        }
                    )
                    KrnlChipButton(
                        label = "↓",
                        onClick = {
                            Haptics.tick(context, haptics)
                            onMovePin(1)
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KrnlChipButton(
                    label = if (isGuarded) "REMOVE PAUSE" else "MINDFUL PAUSE",
                    highlighted = isGuarded,
                    onClick = {
                        Haptics.click(context, haptics)
                        onToggleGuarded()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
                KrnlChipButton(
                    label = if (isHidden) "UNHIDE APP" else "HIDE IN VAULT",
                    onClick = {
                        Haptics.click(context, haptics)
                        onToggleHidden()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KrnlChipButton(
                    label = "APP INFO",
                    onClick = {
                        Haptics.tick(context, haptics)
                        onDismiss()
                        onOpenInfo()
                    },
                    modifier = Modifier.weight(1f)
                )
                KrnlChipButton(
                    label = "UNINSTALL",
                    danger = true,
                    onClick = {
                        Haptics.heavy(context, haptics)
                        onDismiss()
                        onUninstall()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "CLOSE",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textMuted
                )
            }
        }
    }
}
