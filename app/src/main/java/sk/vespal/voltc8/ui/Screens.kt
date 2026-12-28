package sk.vespal.voltc8.ui

import androidx.activity.compose.BackHandler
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

@Composable
fun ListScreen() {
    val all = App.stations
    val filter = App.filter
    val center = App.center
    val list = remember(all, filter, center) { App.sorted(all.filter { App.matches(it, filter) }) }
    val locate = rememberLocate()
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            H1(tr("Nabíjačky", "Chargers"))
            FilterChips()
            Text(
                when {
                    center == null -> tr("Zoradené podľa mesta. Ťukni sem pre najbližšie.", "Sorted by city. Tap here for the nearest.")
                    App.centerName.isNotEmpty() -> tr("Od miesta: ", "From: ") + App.centerName
                    else -> tr("Najbližšie k tebe", "Nearest to you")
                },
                color = if (center == null) C.Navy else C.Muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = if (center == null) Modifier.clickable { locate() }.padding(vertical = 6.dp) else Modifier
            )
            if (filter == Filter.FREE) {
                val ok = list.count { it.cost == Cost.FREE }
                Text(
                    tr("Overených zadarmo: $ok. Ostatné sú zadarmo podľa registra, pred cestou si to over.",
                        "Checked as free: $ok. The rest are free according to the registry, check before you go."),
                    color = C.Warn, fontSize = 14.sp
                )
            }
        }
        LazyColumn(Modifier.fillMaxSize().background(C.Surface)) {
            items(list, key = { it.id }) { s ->
                StationRow(s)
                HorizontalDivider(color = C.Divider)
            }
        }
    }
}

@Composable
fun DetailScreen(s: Station, onMap: () -> Unit) {
    val ctx = LocalContext.current
    BackHandler { App.detail = null }
    val l = s.look()
    Column(Modifier.fillMaxSize().background(C.Bg).pointerInput(Unit) {}) {
        Column(
            Modifier.fillMaxWidth().background(if (l.bg == Color.White) C.Soft else l.bg).statusBarsPadding().padding(start = 6.dp, end = 18.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val fg = l.fg
            Row(Modifier.clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button) { App.detail = null }.height(48.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = fg)
                Spacer(Modifier.width(8.dp))
                Text(tr("Späť", "Back"), color = fg, fontWeight = FontWeight.SemiBold)
            }
            Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    val big = when {
                        s.cost == Cost.FREE -> "0 €"
                        s.cost == Cost.MAYBE_FREE -> "0 €?"
                        s.price > 0 -> money(s.price)
                        s.kw > 0 -> power(s.kw)
                        else -> "?"
                    }
                    Text(big, color = fg, fontSize = 56.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.5).sp)
                    val unit = when { s.cost == Cost.FREE || s.cost == Cost.MAYBE_FREE -> ""; s.price > 0 -> "€/kWh"; s.kw > 0 -> "kW"; else -> "" }
                    Text(" $unit", color = fg, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 9.dp))
                }
                Text(s.name, color = fg, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(listOfNotNull(s.place, App.dist(s)?.let { km(it) }).joinToString(" · "), color = fg, fontSize = 15.sp)
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (s.cost == Cost.MAYBE_FREE || s.unsure) Panel {
                Text(
                    if (s.cost == Cost.MAYBE_FREE) tr("Pred cestou si over cenu", "Check the price before you go") else tr("Neoverená nabíjačka", "Unverified charger"),
                    color = C.Warn, fontWeight = FontWeight.Bold, fontSize = 17.sp
                )
                Text(
                    if (s.cost == Cost.MAYBE_FREE) tr("Register uvádza nabíjanie zadarmo, zatiaľ to však nikto nepotvrdil.", "The registry says charging is free, but nobody has confirmed it yet.")
                    else tr("Miesto je v otvorenom registri, ale nevieme naisto, či je určené pre autá.", "It is in an open registry, but we are not sure it is meant for cars."),
                    fontSize = 15.sp
                )
            }
            Panel {
                Text(tr("Nabíjanie", "Charging"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Line(tr("Výkon", "Power"), if (s.kw > 0) tr("do ", "up to ") + power(s.kw) + " kW" else tr("neuvedený", "not listed"))
                Line(tr("Konektory", "Connectors"), s.plugs.joinToString(", ").ifEmpty { tr("neuvedené", "not listed") })
                if (s.points > 0) Line(tr("Počet miest", "Charging points"), s.points.toString())
                Line(tr("Prevádzkovateľ", "Operator"), s.net.ifEmpty { tr("neuvedený", "not listed") })
                if (s.hours.isNotEmpty()) Line(tr("Otvorené", "Open"), if (s.hours == "24/7") "nonstop" else s.hours)
            }
            Panel {
                Text(tr("Cena", "Price"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                s.trust().let { (t, c) -> Text(t, color = c, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
                if (s.price > 0 && s.cost != Cost.FREE) Line(tr("Dobitie 30 kWh", "Charging 30 kWh"), tr("asi ", "about ") + money(s.price * 30) + " €")
                if (s.kw > 0) Line(tr("Čas na 30 kWh", "Time for 30 kWh"), tr("asi ", "about ") + time(minutes(30, s.kw)))
                Text(tr("Či je práve voľno, zatiaľ nevieme. Údaj z ", "We do not know yet if it is free right now. Data from ") + month(s.date) + ".", color = C.Muted, fontSize = 14.sp)
            }
            Btn(tr("Ukázať na mape", "Show on map"), Modifier.fillMaxWidth(), Icons.Rounded.Map, false, onMap)
            if (App.contact.isNotEmpty()) Btn(tr("Nahlásiť zmenu", "Report a change"), Modifier.fillMaxWidth(), filled = false) { Device.report(ctx, s) }
        }
        Row(Modifier.fillMaxWidth().background(C.Surface).navigationBarsPadding().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (s.phone.isNotEmpty()) Btn(tr("Volať", "Call"), Modifier.weight(1f), Icons.Rounded.Call, false) { Device.call(ctx, s) }
            Btn(tr("Trasa", "Route"), Modifier.weight(1f), Icons.Rounded.NearMe) { Device.navigate(ctx, s) }
        }
    }
}

@Composable
private fun Line(label: String, value: String) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
    Text(label, color = C.Muted, fontSize = 15.sp)
    Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
}

/** Kde sa mi oplatí nabiť: celková cena a čas pre zvolené množstvo energie. */
@Composable
fun CompareScreen() {
    var kwh by rememberSaveable { mutableIntStateOf(30) }
    var fast by rememberSaveable { mutableStateOf(false) }
    val center = App.center
    val all = App.stations
    val locate = rememberLocate()
    val near = remember(all, center) {
        if (center == null) emptyList()
        else all.filter { (it.price > 0 || it.cost == Cost.FREE || it.cost == Cost.MAYBE_FREE) && distKm(center, it.pos) <= 50 }
    }
    val list = remember(near, kwh, fast) {
        fun cost(s: Station) = if (s.cost == Cost.FREE || s.cost == Cost.MAYBE_FREE) 0.0 else s.price * kwh
        fun mins(s: Station) = if (s.kw > 0) minutes(kwh, s.kw) else Int.MAX_VALUE
        near.sortedWith(if (fast) compareBy<Station>({ mins(it) }, { App.dist(it) }) else compareBy<Station>({ cost(it) }, { App.dist(it) })).take(60)
    }
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(top = 14.dp, bottom = 20.dp)) {
        item {
            Column(Modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                H1(tr("Kde sa mi oplatí nabiť?", "Where should I charge?"))
                Text(tr("Koľko chceš dobiť", "How much to charge"), fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (v in listOf(15, 30, 45)) Choice(kwh == v, "$v kWh", tr("asi ", "about ") + "${(v / 0.18 / 10).toInt() * 10} km", Modifier.weight(1f)) { kwh = v }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice(!fast, tr("Najlacnejšie", "Cheapest"), null, Modifier.weight(1f)) { fast = false }
                    Choice(fast, tr("Najrýchlejšie", "Fastest"), null, Modifier.weight(1f)) { fast = true }
                }
                Spacer(Modifier.height(2.dp))
            }
        }
        if (center == null) item {
            Panel(Modifier.padding(14.dp)) {
                Text(tr("Najprv potrebujem vedieť, odkiaľ ideš.", "First I need to know where you are."), fontSize = 16.sp)
                Btn(tr("Použiť moju polohu", "Use my location"), Modifier.fillMaxWidth(), Icons.Rounded.MyLocation) { locate() }
            }
        } else if (list.isEmpty()) item {
            Panel(Modifier.padding(14.dp)) {
                Text(tr("Do 50 km nemáme nabíjačku so známou cenou.", "No charger with a known price within 50 km."), fontSize = 16.sp)
            }
        }
        items(list, key = { it.id }) { s ->
            Row(
                Modifier.fillMaxWidth().background(C.Surface).clickable { App.detail = s }.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(s.name, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(App.dist(s)?.let { km(it) }, if (s.kw > 0) power(s.kw) + " kW" else null).joinToString(" · "), color = C.Muted, fontSize = 14.sp)
                    if (s.cost == Cost.MAYBE_FREE) Text(tr("neoverené", "not checked"), color = C.Warn, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                if (s.kw > 0) Text(time(minutes(kwh, s.kw)), color = C.Muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                val l = s.look()
                Text(
                    when (s.cost) { Cost.FREE -> "0 €"; Cost.MAYBE_FREE -> "0 €?"; else -> money(s.price * kwh) + " €" },
                    color = l.fg, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, maxLines = 1,
                    modifier = Modifier.width(88.dp).background(l.bg, RoundedCornerShape(12.dp)).padding(vertical = 9.dp)
                )
            }
            HorizontalDivider(color = C.Divider)
        }
        item {
            Text(
                tr("Ukazujeme len miesta so známou cenou do 50 km. Čas a cena sú odhad pre auto, ktoré berie 11 kW z AC a v priemere 100 kW z DC.",
                    "Only places with a known price within 50 km. Time and price are estimates for a car taking 11 kW AC and 100 kW DC on average."),
                color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Composable
private fun Choice(on: Boolean, title: String, sub: String?, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(15.dp)
    Column(
        modifier.clip(shape).background(if (on) C.Navy else C.Surface).border(2.dp, if (on) C.Navy else C.Line, shape)
            .selectable(on, role = Role.RadioButton, onClick = onClick).heightIn(min = 48.dp).padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        val c = if (on) Color.White else C.Ink
        Text(title, color = c, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        if (sub != null) Text(sub, color = c, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
fun InfoScreen() {
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row {
            H1("Volt")
            Text("C8", color = Color(0xFF1E7F50), fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
        }
        Panel {
            Text(tr("Farby na mape", "Map colours"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Legend(C.Green, null, tr("Zadarmo, overené", "Free, checked"))
            Legend(C.GreenSoft, C.GreenText, tr("Možno zadarmo, treba overiť", "Maybe free, needs checking"))
            Legend(C.Fast, null, tr("Rýchla, 50 kW a viac", "Fast, 50 kW and more"))
            Legend(C.Slow, null, tr("Pomalšia alebo neznámy výkon", "Slower or unknown power"))
            Legend(C.Surface, C.Muted, tr("Neoverená nabíjačka", "Unverified charger"))
        }
        Panel {
            Text(tr("Zoznam nabíjačiek", "Charger list"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Line(tr("Miest na Slovensku", "Places in Slovakia"), App.stations.size.toString())
            Line(tr("So známou cenou", "With a known price"), App.stations.count { it.price > 0 }.toString())
            Line(tr("Zoznam z", "List from"), App.updated.split('-').reversed().joinToString(". ") { it.trimStart('0') })
            Text(tr("Zoznam nie je úplný a ceny sa môžu zmeniť. Platí cena na nabíjačke.", "The list is not complete and prices may change. The price at the charger applies."), color = C.Muted, fontSize = 14.sp)
        }
        Panel {
            Text(tr("Jazyk", "Language"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice(!Lang.isEn, "Slovenčina", null, Modifier.weight(1f)) { Lang.set(ctx, "sk") }
                Choice(Lang.isEn, "English", null, Modifier.weight(1f)) { Lang.set(ctx, "en") }
            }
        }
        Panel {
            Text(tr("Zdroje údajov", "Data sources"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Source(tr("© prispievatelia OpenStreetMap (ODbL)", "© OpenStreetMap contributors (ODbL)"), "https://www.openstreetmap.org/copyright")
            Source("Open Charge Map (CC BY 4.0)", "https://openchargemap.org")
            Source("Overture Maps Foundation", "https://overturemaps.org")
            Source(tr("Mapa: OpenFreeMap, OpenMapTiles", "Map: OpenFreeMap, OpenMapTiles"), "https://openfreemap.org")
            Source(tr("Spojená databáza nabíjačiek (ODbL)", "Combined charger database (ODbL)"), "https://github.com/sevcikjaroslav1-commits/VoltC8")
        }
        Panel {
            Text(tr("Súkromie", "Privacy"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(tr("Poloha sa používa len v telefóne na výpočet vzdialenosti. Apka ju nikam neposiela a nemá reklamy ani prihlásenie.",
                "Your location is only used on the phone to calculate distance. The app sends it nowhere and has no ads or login."), fontSize = 15.sp)
        }
        Text("VESPAL s. r. o.", color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(4.dp))
    }
}

@Composable
private fun Legend(bg: Color, border: Color?, text: String) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Box(Modifier.size(34.dp, 20.dp).background(bg, CircleShape).then(if (border != null) Modifier.border(1.5.dp, border, CircleShape) else Modifier))
    Text(text, fontSize = 15.sp)
}

@Composable
private fun Source(text: String, url: String) {
    val ctx = LocalContext.current
    Text(text, color = C.Navy, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clickable { Device.web(ctx, url) }.padding(vertical = 5.dp))
}
