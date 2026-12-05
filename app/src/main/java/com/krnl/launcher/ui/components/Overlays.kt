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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.data.model.KrnlSettings
import com.krnl.launcher.ui.theme.KrnlText
import com.krnl.launcher.ui.theme.KrnlType
import com.krnl.launcher.ui.theme.LocalKrnlColors
import com.krnl.launcher.util.Haptics
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun SectionHeader(
    tag: String,
    title: String,
    trailing: String? = null,
    activeLed: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (activeLed) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(colors.accent, RoundedCornerShape(1.dp))
            )
            Spacer(Modifier.width(8.dp))
        }
        KrnlText(
            text = tag,
            style = KrnlType.labelMedium,
            color = colors.accent
        )
        Spacer(Modifier.width(8.dp))
        KrnlText(
            text = title,
            style = KrnlType.labelMedium,
            color = colors.textSecondary
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(colors.border)
        )
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            KrnlText(
                text = trailing,
                style = KrnlType.labelSmall,
                color = colors.textMuted
            )
        }
    }
}

@Composable
fun SegmentedBar(
    progress: Float,
    segments: Int = 20,
    activeColor: Color = LocalKrnlColors.current.accent,
    inactiveColor: Color = LocalKrnlColors.current.border,
    height: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val filled = (progress.coerceIn(0f, 1f) * segments).toInt()
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        for (i in 0 until segments) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(height)
                    .background(
                        color = if (i < filled) activeColor else inactiveColor,
                        shape = RoundedCornerShape(1.dp)
                    )
            )
        }
    }
}

@Composable
fun KrnlChipButton(
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    val borderColor = when {
        !enabled -> colors.border
        danger -> colors.danger
        highlighted -> colors.accent
        else -> colors.borderStrong
    }
    val bgColor = when {
        !enabled -> colors.surface
        danger -> colors.danger.copy(alpha = 0.14f)
        highlighted -> colors.accentDim
        else -> colors.surfaceElevated
    }
    val textColor = when {
        !enabled -> colors.textMuted
        danger -> colors.danger
        highlighted -> colors.accent
        else -> colors.textPrimary
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(3.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        KrnlText(
            text = label,
            style = KrnlType.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = textColor
        )
    }
}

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
                tag = "APP",
                title = app.label.uppercase(Locale.US),
                trailing = if (isPinned) "PINNED" else null,
                activeLed = isPinned || isGuarded
            )

            KrnlText(
                text = app.packageName,
                style = KrnlType.labelSmall,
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
                        KrnlText(
                            text = "Custom alias (e.g. 'comms')",
                            style = KrnlType.bodyMedium,
                            color = colors.textMuted
                        )
                    }
                    BasicTextField(
                        value = aliasInput,
                        onValueChange = { aliasInput = it.take(28) },
                        singleLine = true,
                        textStyle = KrnlType.bodyMedium.copy(color = colors.textPrimary),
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
                KrnlText(
                    text = "CLOSE",
                    style = KrnlType.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textMuted
                )
            }
        }
    }
}

@Composable
fun GuardedPauseOverlay(
    app: AppEntry,
    displayName: String,
    delaySeconds: Int,
    hapticsEnabled: Boolean,
    onAbort: () -> Unit,
    onProceed: () -> Unit
) {
    val colors = LocalKrnlColors.current
    val context = LocalContext.current
    val totalMs = delaySeconds * 1000
    var elapsedMs by remember(app.key) { mutableIntStateOf(0) }

    LaunchedEffect(app.key, totalMs) {
        val step = 100
        while (elapsedMs < totalMs) {
            delay(step.toLong())
            elapsedMs = (elapsedMs + step).coerceAtMost(totalMs)
        }
        Haptics.tick(context, hapticsEnabled)
    }

    val remainingSec = ((totalMs - elapsedMs) + 999) / 1000
    val progress = if (totalMs > 0) elapsedMs.toFloat() / totalMs.toFloat() else 1f
    val unlocked = elapsedMs >= totalMs

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg.copy(alpha = 0.94f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(colors.surface)
                .border(1.dp, colors.accent, RoundedCornerShape(4.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHeader(
                tag = "PAUSE",
                title = "MINDFUL PAUSE",
                trailing = if (unlocked) "READY" else "${remainingSec}S",
                activeLed = true
            )

            KrnlText(
                text = displayName.uppercase(Locale.US),
                style = KrnlType.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary
            )

            KrnlText(
                text = "Take one slow breath.\nDo you mean to open this right now?",
                style = KrnlType.bodyMedium,
                color = colors.textSecondary
            )

            SegmentedBar(
                progress = progress,
                segments = 20,
                height = 8.dp,
                activeColor = colors.accent,
                inactiveColor = colors.border
            )

            Spacer(Modifier.height(4.dp))

            KrnlChipButton(
                label = "SKIP",
                highlighted = true,
                onClick = {
                    Haptics.click(context, hapticsEnabled)
                    onAbort()
                },
                modifier = Modifier.fillMaxWidth()
            )

            KrnlChipButton(
                label = if (unlocked) "PROCEED ANYWAY" else "WAIT ${remainingSec}S...",
                enabled = unlocked,
                onClick = {
                    Haptics.tick(context, hapticsEnabled)
                    onProceed()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
