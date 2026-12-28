package sk.vespal.voltc8.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import sk.vespal.voltc8.Cost
import sk.vespal.voltc8.Station

object C {
    val Bg = Color(0xFFF4F7FA)
    val Surface = Color.White
    val Soft = Color(0xFFE1E8F0)
    val Divider = Color(0xFFE4E9F0)
    val Line = Color(0xFFD3DBE6)
    val Ink = Color(0xFF17233A)
    val Muted = Color(0xFF505C70)
    val Navy = Color(0xFF2C4A73)
    val Green = Color(0xFF6CCB99)
    val GreenSoft = Color(0xFFD3EFDF)
    val GreenText = Color(0xFF00693D)
    val Slow = Color(0xFF3F73B8)
    val Fast = Color(0xFFA5D3F5)
    val Warn = Color(0xFF8A4B00)
}

/** Farba nabíjačky: zelená zadarmo, bledomodrá rýchla, tmavšia modrá pomalá, biela neoverená. */
class Look(val bg: Color, val fg: Color, val border: Color = Color.White, val dashed: Boolean = false)

private val FREE = Look(C.Green, C.Ink)
private val MAYBE = Look(C.GreenSoft, C.Ink, C.GreenText, true)
private val FAST = Look(C.Fast, C.Ink)
private val SLOW = Look(C.Slow, Color.White)
private val UNSURE = Look(Color.White, C.Ink, C.Muted, true)

fun Station.look(): Look = when {
    cost == Cost.FREE -> FREE
    cost == Cost.MAYBE_FREE -> MAYBE
    unsure -> UNSURE
    fast -> FAST
    else -> SLOW
}

@Composable
fun VoltTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = C.Navy, onPrimary = Color.White, background = C.Bg, surface = C.Surface,
            onSurface = C.Ink, onBackground = C.Ink, outline = C.Line
        ),
    ) {
        CompositionLocalProvider(LocalTextStyle provides TextStyle(fontSize = 16.sp, lineHeight = 1.25.em, letterSpacing = 0.sp, color = C.Ink), content = content)
    }
}
