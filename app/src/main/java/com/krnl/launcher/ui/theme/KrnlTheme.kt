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
    val onAccent: Color,
    val accentDim: Color,
    val danger: Color,
    val isLight: Boolean
)

fun paletteFor(themeId: KrnlThemeId): KrnlColors = when (themeId) {
    KrnlThemeId.TOKYO_NIGHT -> KrnlColors(
        bg = Color(0xFF13141E),
        surface = Color(0xFF1B1D2A),
        surfaceElevated = Color(0xFF232638),
        border = Color(0xFF272A3D),
        borderStrong = Color(0xFF3A3F5C),
        textPrimary = Color(0xFFE5E9FF),
        textSecondary = Color(0xFFA9B1D6),
        textMuted = Color(0xFF687096),
        accent = Color(0xFF7AA2F7),
        onAccent = Color(0xFF13141E),
        accentDim = Color(0x287AA2F7),
        danger = Color(0xFFF7768E),
        isLight = false
    )
    KrnlThemeId.BRAUN_STONE -> KrnlColors(
        bg = Color(0xFFDCD8CF),
        surface = Color(0xFFEEEBE5),
        surfaceElevated = Color(0xFFE3DFD7),
        border = Color(0xFFCFCAC0),
        borderStrong = Color(0xFFB5AFA0),
        textPrimary = Color(0xFF171716),
        textSecondary = Color(0xFF4A4842),
        textMuted = Color(0xFF7D7A71),
        accent = Color(0xFFE8501A),
        onAccent = Color(0xFFFFFFFF),
        accentDim = Color(0x22E8501A),
        danger = Color(0xFFC8281D),
        isLight = true
    )
    KrnlThemeId.OBSIDIAN -> KrnlColors(
        bg = Color(0xFF000000),
        surface = Color(0xFF0F0F12),
        surfaceElevated = Color(0xFF18181D),
        border = Color(0xFF202027),
        borderStrong = Color(0xFF343440),
        textPrimary = Color(0xFFF5F5F7),
        textSecondary = Color(0xFFA5A5B2),
        textMuted = Color(0xFF636370),
        accent = Color(0xFFFF5A1F),
        onAccent = Color(0xFF000000),
        accentDim = Color(0x2EFF5500),
        danger = Color(0xFFFF3B30),
        isLight = false
    )
    KrnlThemeId.GRUVBOX -> KrnlColors(
        bg = Color(0xFF1D2021),
        surface = Color(0xFF262626),
        surfaceElevated = Color(0xFF302E2C),
        border = Color(0xFF383432),
        borderStrong = Color(0xFF524B46),
        textPrimary = Color(0xFFEBDBB2),
        textSecondary = Color(0xFFBDAE93),
        textMuted = Color(0xFF7C6F64),
        accent = Color(0xFFFE8019),
        onAccent = Color(0xFF1D2021),
        accentDim = Color(0x2EFE8019),
        danger = Color(0xFFFB4934),
        isLight = false
    )
    KrnlThemeId.DRACULA -> KrnlColors(
        bg = Color(0xFF191A24),
        surface = Color(0xFF232533),
        surfaceElevated = Color(0xFF2D3042),
        border = Color(0xFF383B50),
        borderStrong = Color(0xFF565C7E),
        textPrimary = Color(0xFFF8F8F2),
        textSecondary = Color(0xFFBDBFD6),
        textMuted = Color(0xFF6E77A1),
        accent = Color(0xFFBD93F9),
        onAccent = Color(0xFF191A24),
        accentDim = Color(0x2EBD93F9),
        danger = Color(0xFFFF5555),
        isLight = false
    )
    KrnlThemeId.CATPPUCCIN -> KrnlColors(
        bg = Color(0xFF11111B),
        surface = Color(0xFF1B1B2B),
        surfaceElevated = Color(0xFF252538),
        border = Color(0xFF2E2F42),
        borderStrong = Color(0xFF45475A),
        textPrimary = Color(0xFFCDD6F4),
        textSecondary = Color(0xFFA6ADC8),
        textMuted = Color(0xFF6C7086),
        accent = Color(0xFFCBA6F7),
        onAccent = Color(0xFF11111B),
        accentDim = Color(0x2ECBA6F7),
        danger = Color(0xFFF38BA8),
        isLight = false
    )
    KrnlThemeId.NORD -> KrnlColors(
        bg = Color(0xFF242933),
        surface = Color(0xFF2E3440),
        surfaceElevated = Color(0xFF38404F),
        border = Color(0xFF3F4758),
        borderStrong = Color(0xFF525D73),
        textPrimary = Color(0xFFECEFF4),
        textSecondary = Color(0xFFD8DEE9),
        textMuted = Color(0xFF818EA6),
        accent = Color(0xFF88C0D0),
        onAccent = Color(0xFF242933),
        accentDim = Color(0x2E88C0D0),
        danger = Color(0xFFBF616A),
        isLight = false
    )
    KrnlThemeId.SAGE -> KrnlColors(
        bg = Color(0xFFC2CCB4),
        surface = Color(0xFFB6C1A6),
        surfaceElevated = Color(0xFFAAB699),
        border = Color(0xFF9AA788),
        borderStrong = Color(0xFF7B8869),
        textPrimary = Color(0xFF181E15),
        textSecondary = Color(0xFF3A4435),
        textMuted = Color(0xFF5E6957),
        accent = Color(0xFF26381E),
        onAccent = Color(0xFFC2CCB4),
        accentDim = Color(0x2226381E),
        danger = Color(0xFFA3261B),
        isLight = true
    )
    KrnlThemeId.AMBER -> KrnlColors(
        bg = Color(0xFF120C06),
        surface = Color(0xFF1C140A),
        surfaceElevated = Color(0xFF261B0E),
        border = Color(0xFF332412),
        borderStrong = Color(0xFF543A1C),
        textPrimary = Color(0xFFFFE5BD),
        textSecondary = Color(0xFFC79B5E),
        textMuted = Color(0xFF785A34),
        accent = Color(0xFFEBA238),
        onAccent = Color(0xFF120C06),
        accentDim = Color(0x2BEBA238),
        danger = Color(0xFFFF5238),
        isLight = false
    )
    KrnlThemeId.PAPER -> KrnlColors(
        bg = Color(0xFFF6F6F2),
        surface = Color(0xFFECECE6),
        surfaceElevated = Color(0xFFE2E2DA),
        border = Color(0xFFD8D8CE),
        borderStrong = Color(0xFFB4B4A8),
        textPrimary = Color(0xFF141413),
        textSecondary = Color(0xFF4A4A46),
        textMuted = Color(0xFF82827A),
        accent = Color(0xFF2563EB),
        onAccent = Color(0xFFFFFFFF),
        accentDim = Color(0x202563EB),
        danger = Color(0xFFDC2626),
        isLight = true
    )
}

val LocalKrnlColors = staticCompositionLocalOf { paletteFor(KrnlThemeId.TOKYO_NIGHT) }

val KrnlTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = (-1.0).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.6).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.1.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 1.0.sp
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
            onPrimary = palette.onAccent,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.danger
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            background = palette.bg,
            surface = palette.surface,
            onPrimary = palette.onAccent,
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
