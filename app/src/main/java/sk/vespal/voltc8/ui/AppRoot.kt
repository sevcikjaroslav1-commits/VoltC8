package sk.vespal.voltc8.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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

enum class Tab { MAP, LIST, COMPARE, INFO }

@Composable
fun AppRoot() {
    var tab by rememberSaveable { mutableStateOf(Tab.MAP) }
    BackHandler(tab != Tab.MAP) { tab = Tab.MAP }
    Box(Modifier.fillMaxSize().background(C.Bg)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                // Mapa ostáva načítaná aj pod ostatnými záložkami.
                Box(if (tab == Tab.MAP) Modifier else Modifier.clearAndSetSemantics {}) { MapScreen() }
                if (tab != Tab.MAP) {
                    Box(Modifier.fillMaxSize().background(C.Bg).pointerInput(Unit) {}) {
                        when (tab) {
                            Tab.LIST -> ListScreen()
                            Tab.COMPARE -> CompareScreen()
                            else -> InfoScreen()
                        }
                    }
                }
            }
            Nav(tab) { tab = it }
        }
        App.detail?.let { s ->
            DetailScreen(s) {
                App.detail = null
                App.goTo(s)
                tab = Tab.MAP
            }
        }
    }
}

@Composable
private fun Nav(tab: Tab, onPick: (Tab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(C.Surface).navigationBarsPadding()) {
        HorizontalDivider(color = C.Divider)
        Row(Modifier.fillMaxWidth().height(60.dp)) {
            NavItem(tab == Tab.MAP, Icons.Rounded.Map, tr("Mapa", "Map")) { onPick(Tab.MAP) }
            NavItem(tab == Tab.LIST, Icons.AutoMirrored.Rounded.FormatListBulleted, tr("Zoznam", "List")) { onPick(Tab.LIST) }
            NavItem(tab == Tab.COMPARE, Icons.Rounded.EuroSymbol, tr("Porovnať", "Compare")) { onPick(Tab.COMPARE) }
            NavItem(tab == Tab.INFO, Icons.Rounded.Info, "Info") { onPick(Tab.INFO) }
        }
    }
}

@Composable
private fun RowScope.NavItem(on: Boolean, icon: ImageVector, text: String, onClick: () -> Unit) = Column(
    Modifier.weight(1f).fillMaxHeight().selectable(on, role = Role.Tab, onClick = onClick),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
) {
    val c = if (on) C.Navy else C.Muted
    Icon(icon, null, tint = c, modifier = Modifier.size(25.dp))
    Text(text, color = c, fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
}

/** Zistí polohu; keď treba, najprv si vypýta povolenie. */
@Composable
fun rememberLocate(): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) Device.locate(ctx.applicationContext) else Device.locationDenied(ctx)
    }
    return {
        if (!Device.hasLocation(ctx)) launcher.launch(LOCATION_PERMISSIONS)
        else if (!Device.locationOn(ctx)) Device.openLocationSettings(ctx)
        else {
            App.me?.let { App.jump = App.Jump(it, 12.0); App.center = it; App.centerName = "" }
            Device.locate(ctx.applicationContext)
        }
    }
}

@Composable
private fun MapScreen() {
    val ctx = LocalContext.current
    val all = App.stations
    val filter = App.filter
    val shown = remember(all, filter) { all.filter { App.matches(it, filter) } }
    val control = remember { MapControl() }
    val locate = rememberLocate()
    var search by rememberSaveable { mutableStateOf(false) }
    val sel = App.selected
    BackHandler(sel != null) { App.selected = null }
    Box(Modifier.fillMaxSize()) {
        MapPane(shown, control, if (sel != null) 150 else 0, Modifier.fillMaxSize())
        Column(Modifier.statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth().shadow(3.dp, RoundedCornerShape(16.dp)).background(C.Surface, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button) { search = true }.height(50.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Search, null, tint = C.Muted, modifier = Modifier.size(22.dp))
                Text(App.centerName.ifEmpty { tr("Mesto alebo nabíjačka", "City or charger") }, color = if (App.centerName.isEmpty()) C.Muted else C.Ink, modifier = Modifier.weight(1f), maxLines = 1)
            }
            FilterChips()
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                if (App.contact.isNotEmpty()) {
                    Btn(tr("Pridať nabíjačku", "Add charger"), icon = Icons.Rounded.Add, filled = false) { Device.report(ctx, null) }
                }
                Spacer(Modifier.weight(1f))
                Column(Modifier.shadow(3.dp, RoundedCornerShape(24.dp)).background(C.Surface, RoundedCornerShape(24.dp))) {
                    RoundBtn(Icons.Rounded.Add, tr("Priblížiť", "Zoom in")) { control.zoom(1.0) }
                    RoundBtn(Icons.Rounded.Remove, tr("Oddialiť", "Zoom out")) { control.zoom(-1.0) }
                    RoundBtn(Icons.Rounded.MyLocation, tr("Moja poloha", "My location")) { locate() }
                }
            }
            if (sel != null) SelectedCard(sel)
        }
        if (search) SearchScreen { search = false }
    }
}

@Composable
private fun SelectedCard(s: Station) {
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxWidth().shadow(6.dp, RoundedCornerShape(22.dp)).background(C.Surface, RoundedCornerShape(22.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Badge(s, 74.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(s.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(App.dist(s)?.let { km(it) }, s.info()).joinToString(" · "), color = C.Muted, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                s.trust().let { (t, c) -> Text(t, color = c, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(tr("Detail", "Details"), Modifier.weight(1f), filled = false) { App.detail = s }
            Btn(tr("Trasa", "Route"), Modifier.weight(1f), Icons.Rounded.NearMe) { Device.navigate(ctx, s) }
        }
    }
}

@Composable
private fun SearchScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var q by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val f = fold(q.trim())
    val towns = remember(f, App.towns) { if (f.isEmpty()) emptyList() else App.towns.filter { it.search.contains(f) }.sortedBy { !it.search.startsWith(f) }.take(6) }
    val found = remember(f, App.stations) {
        if (f.length < 2) emptyList() else f.split(' ').let { w -> App.sorted(App.stations.filter { s -> w.all { it in s.search } }).take(40) }
    }
    Column(Modifier.fillMaxSize().background(C.Bg).pointerInput(Unit) {}.statusBarsPadding().imePadding()) {
        Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundBtn(Icons.AutoMirrored.Rounded.ArrowBack, tr("Späť", "Back"), onClose)
            Row(
                Modifier.weight(1f).background(C.Surface, RoundedCornerShape(16.dp)).border(1.dp, C.Line, RoundedCornerShape(16.dp)).height(50.dp).padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    if (q.isEmpty()) Text(tr("Napíš mesto alebo názov", "Type a city or name"), color = C.Muted)
                    BasicTextField(
                        q, { q = it }, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true,
                        textStyle = TextStyle(fontSize = 16.sp, color = C.Ink), cursorBrush = SolidColor(C.Navy),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
                    )
                }
                if (q.isNotEmpty()) RoundBtn(Icons.Rounded.Close, tr("Vymazať", "Clear")) { q = "" }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(towns) { t ->
                Text(
                    t.name, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().clickable { App.goTo(t); onClose() }.padding(horizontal = 18.dp, vertical = 14.dp)
                )
                HorizontalDivider(color = C.Divider)
            }
            items(found, key = { it.id }) { s ->
                Row(
                    Modifier.fillMaxWidth().clickable { App.filter = Filter.ALL; App.goTo(s); onClose() }.padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Badge(s)
                    Column(Modifier.weight(1f)) {
                        Text(s.name, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(s.place, color = C.Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                HorizontalDivider(color = C.Divider)
            }
            if (f.length >= 2 && towns.isEmpty() && found.isEmpty()) item {
                Text(tr("Nič sa nenašlo. Skús názov väčšieho mesta v okolí.", "Nothing found. Try a larger city nearby."), color = C.Muted, modifier = Modifier.padding(20.dp))
            }
        }
    }
}
