package sk.vespal.voltc8.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EuroSymbol
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sk.vespal.voltc8.*

fun km(d: Double): String = if (d < 10) "%.1f km".format(Lang.locale, d) else "%.0f km".format(Lang.locale, d)

/** „2026-10-14“ → „10/2026“. */
fun month(d: String): String = if (d.length >= 7) "${d.substring(5, 7).trimStart('0')}/${d.take(4)}" else ""

fun time(min: Int): String = if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min"

/** „DC 150 kW · CCS, Type 2 · 4 miesta“ */
fun Station.info(): String = listOf(
    if (kw > 0) (if (kw >= 25) "DC " else "AC ") + power(kw) + " kW" else "",
    plugs.joinToString(", "),
    if (points > 0) places(points) else ""
).filter { it.isNotEmpty() }.joinToString(" · ").ifEmpty { tr("Výkon neuvedený", "Power not listed") }

fun places(n: Int): String = if (Lang.isEn) "$n ${if (n == 1) "point" else "points"}"
else "$n ${if (n == 1) "miesto" else if (n in 2..4) "miesta" else "miest"}"

/** Jedna veta o tom, nakoľko sa dá údaju veriť. */
fun Station.trust(): Pair<String, Color> = when {
    cost == Cost.FREE -> tr("Zadarmo, overené ", "Free, checked ") + month(date) to C.GreenText
    cost == Cost.MAYBE_FREE -> tr("Možno zadarmo, neoverené", "Maybe free, not checked") to C.Warn
    unsure -> tr("Neoverená nabíjačka", "Unverified charger") to C.Warn
    price > 0 -> tr("Cena podľa registra ", "Price from registry ") + month(date) to C.Muted
    cost == Cost.PAID -> tr("Platená, cenu nepoznáme", "Paid, price unknown") to C.Muted
    else -> tr("Cena neznáma", "Price unknown") to C.Muted
}

@Composable
fun Badge(s: Station, width: Dp = 68.dp) {
    val l = s.look()
    val (top, sub) = when {
        s.cost == Cost.FREE -> "0 €" to tr("zadarmo", "free")
        s.cost == Cost.MAYBE_FREE -> "0 €?" to tr("overiť", "check")
        s.price > 0 -> money(s.price) to "€/kWh"
        s.kw > 0 -> power(s.kw) to "kW"
        else -> "?" to tr("bez údajov", "no data")
    }
    Column(
        Modifier
            .width(width)
            .background(l.bg, RoundedCornerShape(13.dp))
            .then(if (l.dashed) Modifier.border(1.5.dp, l.border, RoundedCornerShape(13.dp)) else Modifier)
            .heightIn(min = 48.dp)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text(top, color = l.fg, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(sub, color = l.fg, fontSize = 11.5.sp, maxLines = 1, softWrap = false)
    }
}

@Composable
fun Btn(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, filled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(15.dp)
    Row(
        modifier
            .clip(shape)
            .background(if (filled) C.Navy else C.Surface)
            .then(if (filled) Modifier else Modifier.border(2.dp, C.Navy, shape))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 50.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        val c = if (filled) Color.White else C.Navy
        if (icon != null) {
            Icon(icon, null, tint = c, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = c, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun RoundBtn(icon: ImageVector, label: String, onClick: () -> Unit) = Box(
    Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
    contentAlignment = Alignment.Center
) { Icon(icon, label, tint = C.Ink, modifier = Modifier.size(24.dp)) }

/** Všetky / Zadarmo / Rýchle s počtami za celé Slovensko. */
@Composable
fun FilterChips(modifier: Modifier = Modifier) {
    val all = App.stations
    val counts = remember(all) { Filter.entries.associateWith { f -> all.count { App.matches(it, f) } } }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (f in Filter.entries) {
            val on = App.filter == f
            val color = when (f) { Filter.ALL -> C.Navy; Filter.FREE -> C.Green; Filter.FAST -> C.Fast }
            val fg = if (on && f == Filter.ALL) Color.White else C.Ink
            Row(
                Modifier
                    .weight(if (f == Filter.ALL) 1.05f else 1f)
                    .shadow(2.dp, CircleShape)
                    .background(if (on) color else C.Surface, CircleShape)
                    .clip(CircleShape)
                    .selectable(on, role = Role.RadioButton) { App.filter = f; App.selected = null }
                    .height(44.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
            ) {
                if (!on) {
                    Box(Modifier.size(8.dp).background(color, CircleShape))
                    Spacer(Modifier.width(5.dp))
                }
                val name = when (f) { Filter.ALL -> tr("Všetky", "All"); Filter.FREE -> tr("Zadarmo", "Free"); Filter.FAST -> tr("Rýchle", "Fast") }
                Text(name, color = fg, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                Text(" ${counts[f]}", color = fg, fontSize = 13.sp, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
fun StationRow(s: Station) {
    Row(
        Modifier.fillMaxWidth().clickable { App.detail = s }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Badge(s)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(s.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOf(s.city, s.info()).joinToString(" · "), color = C.Muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            s.trust().let { (t, c) -> Text(t, color = c, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        App.dist(s)?.let { Text(km(it), fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
    }
}

@Composable
fun H1(text: String) = Text(text, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp)

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().background(C.Surface, RoundedCornerShape(18.dp)).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(9.dp), content = content
)
