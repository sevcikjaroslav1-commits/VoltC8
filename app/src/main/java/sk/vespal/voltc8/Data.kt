package sk.vespal.voltc8

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** Zoznam nabíjačiek, ktorý GitHub každý týždeň obnoví z otvorených registrov. */
private const val DATA_URL =
    "https://raw.githubusercontent.com/sevcikjaroslav1-commits/VoltC8/main/app/src/main/assets/chargers.json"

enum class Cost { UNKNOWN, PAID, MAYBE_FREE, FREE }

enum class Filter { ALL, FREE, FAST }

class Station(
    val id: String, private val rawName: String, val net: String, val city: String, val street: String, val pos: Pos,
    /** Najvyšší výkon v kW, 0 = neznámy. */
    val kw: Double,
    /** Cena v € za kWh, 0 = neznáma. */
    val price: Double,
    val cost: Cost, val unsure: Boolean, val plugs: List<String>, val points: Int,
    val phone: String, val hours: String, val date: String
) {
    val fast: Boolean get() = kw >= 50
    val name: String
        get() = rawName.ifEmpty { net.ifEmpty { tr("Nabíjačka", "Charger") } + ", " + city }
    val place: String get() = listOf(street, city).filter { it.isNotEmpty() }.joinToString(", ")
    val search: String by lazy { fold("$rawName $net $city $street") }
}

class Town(val name: String, val pos: Pos) {
    val search: String by lazy { fold(name) }
}

/** „0,49“ alebo „0.49“ podľa jazyka. */
fun money(v: Double, loc: Locale = Lang.locale): String = "%.2f".format(loc, v)

fun power(kw: Double): String = if (kw % 1.0 == 0.0) kw.toInt().toString() else "%.1f".format(Lang.locale, kw)

/** Krátky nápis na mape a v zozname. */
fun Station.label(): String = when {
    cost == Cost.FREE -> "0 €"
    cost == Cost.MAYBE_FREE -> "0 €?"
    price > 0 -> money(price) + " €"
    kw > 0 -> power(kw) + " kW"
    else -> "?"
}

/** Odhad pre bežné auto: AC najviac 11 kW, DC v priemere najviac 100 kW. */
fun minutes(kwh: Int, kw: Double): Int = Math.round(kwh / (if (kw >= 25) minOf(kw, 100.0) else minOf(kw, 11.0)) * 60).toInt()

/** Celý stav aplikácie. */
object App {
    var stations by mutableStateOf<List<Station>>(emptyList())
        private set
    var towns by mutableStateOf<List<Town>>(emptyList())
        private set
    var updated by mutableStateOf("")
        private set
    var contact by mutableStateOf("")
        private set

    /** Poloha z GPS. Ostáva v telefóne. */
    var me by mutableStateOf<Pos?>(null)
    var locating by mutableStateOf(false)
    /** Miesto, od ktorého sa meria: GPS alebo zvolené mesto. */
    var center by mutableStateOf<Pos?>(null)
    var centerName by mutableStateOf("")
    var filter by mutableStateOf(Filter.ALL)
    var selected by mutableStateOf<Station?>(null)
    var detail by mutableStateOf<Station?>(null)
    /** Kam má mapa preskočiť; číslo sa zvýši aj pri opakovanom ťuknutí na to isté miesto. */
    var jump by mutableStateOf<Jump?>(null)

    class Jump(val to: Pos, val zoom: Double)

    private fun sp(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun cache(ctx: Context) = File(ctx.filesDir, "chargers.json")

    suspend fun load(ctx: Context) {
        if (stations.isEmpty()) {
            val d = withContext(Dispatchers.IO) {
                val own = runCatching { parse(ctx.assets.open("chargers.json").bufferedReader().use { it.readText() }) }.getOrNull()
                val net = runCatching { cache(ctx).takeIf { it.exists() }?.let { parse(it.readText()) } }.getOrNull()
                if (net != null && (own == null || net.updated > own.updated)) net else own
            }
            if (d != null) show(d)
        }
        refresh(ctx)
    }

    /** Raz denne skúsi stiahnuť novší zoznam; bez internetu ostáva uložený. */
    private suspend fun refresh(ctx: Context) {
        val sp = sp(ctx)
        if (System.currentTimeMillis() - sp.getLong("checked", 0) < 24 * 3600_000L) return
        val fresh = withContext(Dispatchers.IO) {
            runCatching {
                val c = URL(DATA_URL).openConnection() as HttpURLConnection
                c.connectTimeout = 10_000
                c.readTimeout = 20_000
                try {
                    if (c.responseCode != 200) return@runCatching null
                    val text = c.inputStream.bufferedReader().use { it.readText() }
                    val d = parse(text)
                    if (d.stations.size < 600 || d.stations.size < stations.size * 0.8) null
                    else {
                        val tmp = File(ctx.filesDir, "chargers.tmp")
                        tmp.writeText(text)
                        tmp.renameTo(cache(ctx))
                        d
                    }
                } finally {
                    c.disconnect()
                }
            }.getOrNull()
        } ?: return
        sp.edit().putLong("checked", System.currentTimeMillis()).apply()
        if (fresh.updated > updated) show(fresh)
    }

    class Parsed(val contact: String, val updated: String, val towns: List<Town>, val stations: List<Station>)

    private fun show(d: Parsed) {
        updated = d.updated
        contact = d.contact
        towns = d.towns
        stations = d.stations
    }

    fun parse(text: String): Parsed {
        val o = JSONObject(text)
        val items = o.getJSONArray("items")
        val t = o.optJSONArray("towns") ?: JSONArray()
        return Parsed(
            o.optString("contact"), o.optString("updated"),
            (0 until t.length()).map { i -> t.getJSONArray(i).let { Town(it.getString(0), Pos(it.getDouble(1), it.getDouble(2))) } },
            (0 until items.length()).map { i ->
                items.getJSONObject(i).let {
                    val s = it.optJSONArray("s") ?: JSONArray()
                    Station(
                        it.getString("i"), it.optString("n"), it.optString("o"), it.optString("c"), it.optString("a"),
                        Pos(it.getDouble("la"), it.getDouble("lo")), it.optDouble("w", 0.0), it.optDouble("p", 0.0),
                        Cost.entries.getOrElse(it.optInt("f")) { Cost.UNKNOWN }, it.optInt("u") == 1,
                        (0 until s.length()).map { j -> s.getString(j) }, it.optInt("q"),
                        it.optString("t"), it.optString("h"), it.optString("d")
                    )
                }
            }
        )
    }

    fun matches(s: Station, f: Filter): Boolean = when (f) {
        Filter.ALL -> true
        Filter.FREE -> s.cost == Cost.FREE || s.cost == Cost.MAYBE_FREE
        Filter.FAST -> s.fast
    }

    fun dist(s: Station): Double? = center?.let { distKm(it, s.pos) }

    fun sorted(l: List<Station>): List<Station> {
        val c = center
        return if (c != null) l.sortedBy { distKm(c, it.pos) } else l.sortedBy { fold(it.city + " " + it.name) }
    }

    fun located(p: Pos) {
        val first = me == null || center == null
        me = p
        center = p
        centerName = ""
        if (first) jump = Jump(p, 11.0)
    }

    fun goTo(t: Town) {
        center = t.pos
        centerName = t.name
        selected = null
        jump = Jump(t.pos, 12.0)
    }

    fun goTo(s: Station) {
        selected = s
        jump = Jump(s.pos, 15.0)
    }
}
