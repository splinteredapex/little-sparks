package io.github.splinteredapex.littlesparks.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.splinteredapex.littlesparks.R

/** Look: chunky wooden blocks on a board. Dark is the default; light is a grown-ups option. */
data class Pal(
    val board: Color, val paper: Color, val ink: Color, val muted: Color, val edge: Color, val line: Color,
    val goodBg: Color, val selBg: Color, val litBg: Color, val cell: Color, val grey: Color, val greyD: Color,
    val act: Color, val actInk: Color, val grass: Color, val badBg: Color, val dark: Boolean,
    private val hues: Map<String, Pair<Color, Color>>,
) {
    /** A named colour and its darker edge, e.g. "red" -> (red, red-d). */
    fun c(name: String): Color = hues[name]?.first ?: Color(0xFF888888)
    fun d(name: String): Color = hues[name]?.second ?: Color(0xFF555555)
}

private fun hex(v: Long) = Color(0xFF000000 or v)

val DarkPal = Pal(
    board = hex(0x151b2b), paper = hex(0x252e45), ink = hex(0xf2e9d6), muted = hex(0xa7aec2), edge = hex(0x0b0f1a), line = hex(0x3a4562),
    goodBg = hex(0x1d4a33), selBg = hex(0x1e3a5f), litBg = hex(0x5a4716), cell = hex(0x323c57), grey = hex(0x5d6782), greyD = hex(0x454e66),
    act = hex(0xf2e9d6), actInk = hex(0x151b2b), grass = hex(0x22402c), badBg = hex(0x4a2430), dark = true,
    hues = mapOf(
        "red" to (hex(0xe0584b) to hex(0xa93a2f)), "yellow" to (hex(0xe8b13f) to hex(0xa8781a)),
        "green" to (hex(0x3ea567) to hex(0x277447)), "blue" to (hex(0x3f86d4) to hex(0x295f9c)),
        "purple" to (hex(0x8461c9) to hex(0x5c4196)), "pink" to (hex(0xdc6896) to hex(0xa7466d)),
        "orange" to (hex(0xe2843e) to hex(0xa95e22)), "teal" to (hex(0x24a09b) to hex(0x167370)),
        "indigo" to (hex(0x5d6fd9) to hex(0x3f4fa6)), "lime" to (hex(0x7aa83a) to hex(0x557724)),
        "sky" to (hex(0x2f95cc) to hex(0x1f6c96)), "brown" to (hex(0x9a6a3c) to hex(0x6c4823)),
        "magenta" to (hex(0xb9548f) to hex(0x863a66)), "olive" to (hex(0x8d8a2f) to hex(0x646220)),
        "cyan" to (hex(0x2a8fa8) to hex(0x1d6577)), "forest" to (hex(0x4f8f45) to hex(0x35662e)),
    ),
)

val LightPal = Pal(
    board = hex(0xe4f1ee), paper = hex(0xffffff), ink = hex(0x1f2a44), muted = hex(0x5d6b85), edge = hex(0xc3d3d6), line = hex(0xc3d3d6),
    goodBg = hex(0xd5f2df), selBg = hex(0xd6e7fa), litBg = hex(0xfbe7b5), cell = hex(0xdfe8ee), grey = hex(0x9aa7b8), greyD = hex(0x7c8a9c),
    act = hex(0x1f2a44), actInk = hex(0xffffff), grass = hex(0xa8d8a0), badBg = hex(0xfbd9d4), dark = false,
    hues = mapOf(
        "red" to (hex(0xef5b4c) to hex(0xb93c30)), "yellow" to (hex(0xf6b93b) to hex(0xc28a14)),
        "green" to (hex(0x3fae6a) to hex(0x2a7f4a)), "blue" to (hex(0x3d8fe0) to hex(0x2867ab)),
        "purple" to (hex(0x8a63d2) to hex(0x6243a3)), "pink" to (hex(0xee6fa0) to hex(0xbd4675)),
        "orange" to (hex(0xf08a3c) to hex(0xb9621f)), "teal" to (hex(0x22a6a1) to hex(0x14787a)),
        "indigo" to (hex(0x5b6ee1) to hex(0x3f4fb0)), "lime" to (hex(0x86b83f) to hex(0x5d8327)),
        "sky" to (hex(0x37a6e0) to hex(0x2479a8)), "brown" to (hex(0xa8743f) to hex(0x7a5226)),
        "magenta" to (hex(0xc45a98) to hex(0x913f6f)), "olive" to (hex(0x9b9833) to hex(0x6e6c23)),
        "cyan" to (hex(0x2e9ab5) to hex(0x206d80)), "forest" to (hex(0x56994a) to hex(0x3a6d32)),
    ),
)

/** Shape colours, fixed in both modes (the web app's COL). */
val COL = mapOf(
    "red" to hex(0xef5b4c), "yellow" to hex(0xf6b93b), "green" to hex(0x3fae6a),
    "blue" to hex(0x3d8fe0), "purple" to hex(0x8a63d2), "pink" to hex(0xee6fa0),
)
val COLHEX = mapOf("red" to "#ef5b4c", "yellow" to "#f6b93b", "green" to "#3fae6a", "blue" to "#3d8fe0", "purple" to "#8a63d2", "pink" to "#ee6fa0")
val COLS = listOf("red", "yellow", "green", "blue", "purple", "pink")

/** Infant letterforms (single-storey a and g) for reading; rounded Fredoka for headings. */
val Body = FontFamily(Font(R.font.andika_regular, FontWeight.Normal), Font(R.font.andika_bold, FontWeight.Bold))
val Display = FontFamily(Font(R.font.fredoka_medium, FontWeight.Medium), Font(R.font.fredoka_semibold, FontWeight.SemiBold))

/** Screen size, so sizes can follow the web app's vmin/vw/vh rules. */
data class Screen(val w: Dp, val h: Dp) {
    val vmin: Dp get() = minOf(w, h) / 100f
    val land: Boolean get() = w > h
}

val LocalPal = staticCompositionLocalOf { DarkPal }
val LocalScreen = staticCompositionLocalOf { Screen(800.dp, 1200.dp) }

object T {
    val pal: Pal @Composable @ReadOnlyComposable get() = LocalPal.current
    val scr: Screen @Composable @ReadOnlyComposable get() = LocalScreen.current
}

/** x vmin, as Dp. */
@Composable @ReadOnlyComposable fun vmin(x: Float): Dp = LocalScreen.current.vmin * x
@Composable @ReadOnlyComposable fun vw(x: Float): Dp = LocalScreen.current.w / 100f * x
@Composable @ReadOnlyComposable fun vh(x: Float): Dp = LocalScreen.current.h / 100f * x
/** CSS clamp(lo, pref, hi). */
fun clampDp(lo: Dp, pref: Dp, hi: Dp): Dp = pref.coerceIn(lo, hi)
/** Dp to sp at a fixed 1:1 (text sizes in the web app are px). */
@Composable fun Dp.tsp(): TextUnit = with(androidx.compose.ui.platform.LocalDensity.current) { this@tsp.toSp() }

@Composable
fun display(size: TextUnit, weight: FontWeight = FontWeight.Medium, color: Color = LocalPal.current.ink) =
    TextStyle(fontFamily = Display, fontWeight = weight, fontSize = size, color = color, lineHeight = size * 1.15f)

@Composable
fun body(size: TextUnit, weight: FontWeight = FontWeight.Normal, color: Color = LocalPal.current.ink) =
    TextStyle(fontFamily = Body, fontWeight = weight, fontSize = size, color = color, lineHeight = size * 1.2f)

@Composable
fun SparksTheme(pal: Pal, screen: Screen, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPal provides pal, LocalScreen provides screen, content = content)
}

@Suppress("unused") private val ensureSp = 1.sp
