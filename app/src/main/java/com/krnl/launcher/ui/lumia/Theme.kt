package com.krnl.launcher.ui.lumia

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.krnl.launcher.R

@Immutable
data class Accent(val name: String, val color: Color)

val Accents: List<Accent> = listOf(
    Accent("lime", Color(0xFFA4C400)),
    Accent("green", Color(0xFF60A917)),
    Accent("emerald", Color(0xFF008A00)),
    Accent("teal", Color(0xFF00ABA9)),
    Accent("cyan", Color(0xFF1BA1E2)),
    Accent("cobalt", Color(0xFF3E65FF)),
    Accent("indigo", Color(0xFF6A00FF)),
    Accent("violet", Color(0xFFAA00FF)),
    Accent("pink", Color(0xFFF472D0)),
    Accent("magenta", Color(0xFFD80073)),
    Accent("crimson", Color(0xFFA20025)),
    Accent("red", Color(0xFFE51400)),
    Accent("orange", Color(0xFFFA6800)),
    Accent("amber", Color(0xFFF0A30A)),
    Accent("yellow", Color(0xFFE3C800)),
    Accent("brown", Color(0xFF825A2C)),
    Accent("olive", Color(0xFF6D8764)),
    Accent("steel", Color(0xFF647687)),
    Accent("mauve", Color(0xFF76608A)),
    Accent("taupe", Color(0xFF87794E))
)

fun accentFor(name: String): Accent = Accents.firstOrNull { it.name == name } ?: Accents[5]

@Immutable
data class Metro(
    val accent: Color,
    val accentName: String,
    val light: Boolean,
    val bg: Color,
    val fg: Color,
    val subtle: Color,
    val chrome: Color,
    val disabled: Color,
    val appColors: Boolean = true
)

fun Metro.tileFor(icon: com.krnl.launcher.data.repository.TileIcon?): Color =
    if (appColors && icon != null && icon.color != 0) Color(icon.color) else accent

fun metroFor(accentName: String, light: Boolean, appColors: Boolean = true): Metro {
    val a = accentFor(accentName)
    return if (light) {
        Metro(a.color, a.name, true, Color.White, Color.Black, Color(0xFF666666), Color(0xFFDDDDDD), Color(0xFFCCCCCC), appColors)
    } else {
        Metro(a.color, a.name, false, Color.Black, Color.White, Color(0xFF999999), Color(0xFF1F1F1F), Color(0xFF333333), appColors)
    }
}

val LocalMetro = staticCompositionLocalOf { metroFor("cobalt", false) }

val Segoe = FontFamily(
    Font(R.font.selawik_light, FontWeight.Light),
    Font(R.font.selawik_semilight, FontWeight.ExtraLight),
    Font(R.font.selawik_regular, FontWeight.Normal),
    Font(R.font.selawik_semibold, FontWeight.SemiBold)
)

object MetroType {
    val PageTitle = TextStyle(fontFamily = Segoe, fontWeight = FontWeight.Light, fontSize = 56.sp, lineHeight = 60.sp, letterSpacing = (-1).sp)
    val Pivot = TextStyle(fontFamily = Segoe, fontWeight = FontWeight.Light, fontSize = 40.sp, lineHeight = 46.sp, letterSpacing = (-0.5).sp)
    val AppHeader = TextStyle(fontFamily = Segoe, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp)
    val ListTitle = TextStyle(fontFamily = Segoe, fontWeight = FontWeight.ExtraLight, fontSize = 24.sp, lineHeight = 30.sp)
    val ListSub = TextStyle(fontFamily = Segoe, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 19.sp)
    val AppName = TextStyle(fontFamily = Segoe, fontWeight = FontWeight.ExtraLight, fontSize = 21.sp, lineHeight = 26.sp)
    val TileLabel = TextStyle(fontFamily = Segoe, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 15.sp)
    val Letter = TextStyle(fontFamily = Segoe, fontWeight = FontWeight.Light, fontSize = 30.sp, lineHeight = 32.sp)
    val JumpLetter = TextStyle(fontFamily = Segoe, fontWeight = FontWeight.Light, fontSize = 40.sp, lineHeight = 44.sp)
    val Menu = TextStyle(fontFamily = Segoe, fontWeight = FontWeight.Normal, fontSize = 22.sp, lineHeight = 28.sp)
}

@Composable
fun MetroTheme(metro: Metro, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMetro provides metro, content = content)
}
