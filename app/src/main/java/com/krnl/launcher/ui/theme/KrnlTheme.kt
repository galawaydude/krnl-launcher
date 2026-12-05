package com.krnl.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.krnl.launcher.data.model.KrnlThemeId

@Immutable
data class KrnlColors(
    val bg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentDim: Color,
    val danger: Color,
    val isLight: Boolean
)

fun paletteFor(themeId: KrnlThemeId): KrnlColors = when (themeId) {
    KrnlThemeId.TOKYO_NIGHT -> KrnlColors(
        bg = Color(0xFF13141E),
        surface = Color(0xFF1A1B26),
        surfaceElevated = Color(0xFF24283B),
        border = Color(0xFF2F354D),
        borderStrong = Color(0xFF414868),
        textPrimary = Color(0xFFC0CAF5),
        textSecondary = Color(0xFF9AA5CE),
        textMuted = Color(0xFF565F89),
        accent = Color(0xFF7AA2F7),
        accentDim = Color(0x2E7AA2F7),
        danger = Color(0xFFF7768E),
        isLight = false
    )
    KrnlThemeId.MONO -> KrnlColors(
        bg = Color(0xFF000000),
        surface = Color(0xFF0A0A0C),
        surfaceElevated = Color(0xFF121316),
        border = Color(0xFF1F2127),
        borderStrong = Color(0xFF343842),
        textPrimary = Color(0xFFF3F3EE),
        textSecondary = Color(0xFFA0A3AC),
        textMuted = Color(0xFF5A5E68),
        accent = Color(0xFFFF5500),
        accentDim = Color(0x33FF5500),
        danger = Color(0xFFFF3B30),
        isLight = false
    )
    KrnlThemeId.CATPPUCCIN -> KrnlColors(
        bg = Color(0xFF11111B),
        surface = Color(0xFF1E1E2E),
        surfaceElevated = Color(0xFF28283D),
        border = Color(0xFF313244),
        borderStrong = Color(0xFF45475A),
        textPrimary = Color(0xFFCDD6F4),
        textSecondary = Color(0xFFA6ADC8),
        textMuted = Color(0xFF6C7086),
        accent = Color(0xFFCBA6F7),
        accentDim = Color(0x2ECBA6F7),
        danger = Color(0xFFF38BA8),
        isLight = false
    )
    KrnlThemeId.DRACULA -> KrnlColors(
        bg = Color(0xFF191A24),
        surface = Color(0xFF282A36),
        surfaceElevated = Color(0xFF313444),
        border = Color(0xFF44475A),
        borderStrong = Color(0xFF6272A4),
        textPrimary = Color(0xFFF8F8F2),
        textSecondary = Color(0xFFBDBFD6),
        textMuted = Color(0xFF6272A4),
        accent = Color(0xFFFF79C6),
        accentDim = Color(0x2EFF79C6),
        danger = Color(0xFFFF5555),
        isLight = false
    )
    KrnlThemeId.GRUVBOX -> KrnlColors(
        bg = Color(0xFF1D2021),
        surface = Color(0xFF282828),
        surfaceElevated = Color(0xFF32302F),
        border = Color(0xFF3C3836),
        borderStrong = Color(0xFF504945),
        textPrimary = Color(0xFFEBDBB2),
        textSecondary = Color(0xFFBDAE93),
        textMuted = Color(0xFF7C6F64),
        accent = Color(0xFFFE8019),
        accentDim = Color(0x2EFE8019),
        danger = Color(0xFFFB4934),
        isLight = false
    )
    KrnlThemeId.NORD -> KrnlColors(
        bg = Color(0xFF242933),
        surface = Color(0xFF2E3440),
        surfaceElevated = Color(0xFF3B4252),
        border = Color(0xFF434C5E),
        borderStrong = Color(0xFF4C566A),
        textPrimary = Color(0xFFECEFF4),
        textSecondary = Color(0xFFD8DEE9),
        textMuted = Color(0xFF7B88A1),
        accent = Color(0xFF88C0D0),
        accentDim = Color(0x2E88C0D0),
        danger = Color(0xFFBF616A),
        isLight = false
    )
    KrnlThemeId.PHOSPHOR -> KrnlColors(
        bg = Color(0xFF060A08),
        surface = Color(0xFF0B120E),
        surfaceElevated = Color(0xFF101B15),
        border = Color(0xFF183024),
        borderStrong = Color(0xFF28543D),
        textPrimary = Color(0xFFD8FFE7),
        textSecondary = Color(0xFF7BB894),
        textMuted = Color(0xFF3E6B52),
        accent = Color(0xFF39FF88),
        accentDim = Color(0x2B39FF88),
        danger = Color(0xFFFF4D6D),
        isLight = false
    )
    KrnlThemeId.AMBER -> KrnlColors(
        bg = Color(0xFF0B0804),
        surface = Color(0xFF130E08),
        surfaceElevated = Color(0xFF1C140B),
        border = Color(0xFF332412),
        borderStrong = Color(0xFF573C1C),
        textPrimary = Color(0xFFFFE6BF),
        textSecondary = Color(0xFFC2975E),
        textMuted = Color(0xFF6E5330),
        accent = Color(0xFFFFB000),
        accentDim = Color(0x2BFFB000),
        danger = Color(0xFFFF5238),
        isLight = false
    )
    KrnlThemeId.CYBER -> KrnlColors(
        bg = Color(0xFF060810),
        surface = Color(0xFF0B101E),
        surfaceElevated = Color(0xFF11182C),
        border = Color(0xFF1C2947),
        borderStrong = Color(0xFF2E4475),
        textPrimary = Color(0xFFE6F6FF),
        textSecondary = Color(0xFF7FA2C7),
        textMuted = Color(0xFF425978),
        accent = Color(0xFF00F0FF),
        accentDim = Color(0x2800F0FF),
        danger = Color(0xFFFF2A6D),
        isLight = false
    )
    KrnlThemeId.PAPER -> KrnlColors(
        bg = Color(0xFFECEAE2),
        surface = Color(0xFFE3E0D6),
        surfaceElevated = Color(0xFFDAD6CA),
        border = Color(0xFFC4BFB2),
        borderStrong = Color(0xFF8C877A),
        textPrimary = Color(0xFF141413),
        textSecondary = Color(0xFF4B4A45),
        textMuted = Color(0xFF7D7A71),
        accent = Color(0xFFD9381E),
        accentDim = Color(0x22D9381E),
        danger = Color(0xFFB81D13),
        isLight = true
    )
}

val LocalKrnlColors = staticCompositionLocalOf { paletteFor(KrnlThemeId.TOKYO_NIGHT) }

val KrnlTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 54.sp,
        lineHeight = 58.sp,
        letterSpacing = (-1.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.5.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.4.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.8.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.2.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 1.1.sp
    )
)

@Composable
fun KrnlTheme(
    themeId: KrnlThemeId,
    content: @Composable () -> Unit
) {
    val palette = paletteFor(themeId)
    val colorScheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accent,
            background = palette.bg,
            surface = palette.surface,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.danger
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            background = palette.bg,
            surface = palette.surface,
            onPrimary = palette.bg,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.danger
        )
    }

    CompositionLocalProvider(LocalKrnlColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KrnlTypography,
            content = content
        )
    }
}
