package sk.vespal.voltc8

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.tan

fun worldX(lon: Double): Double = lon / 360 + 0.5
fun worldY(lat: Double): Double = 0.5 - ln(tan(PI / 4 + lat * PI / 360)) / (2 * PI)

/** Jedna značka na mape: samostatná nabíjačka alebo krúžok s počtom. */
class Mark(first: Station) {
    val items = mutableListOf(first)
    /** Kotva pre zoskupovanie sa nehýbe, inak by sa krúžky mohli prekryť. */
    val ax = worldX(first.pos.lon)
    val ay = worldY(first.pos.lat)
    val pos: Pos by lazy { Pos(items.sumOf { it.pos.lat } / items.size, items.sumOf { it.pos.lon } / items.size) }
    val free: Float by lazy { items.count { it.cost == Cost.FREE || it.cost == Cost.MAYBE_FREE } / items.size.toFloat() }
    val fast: Float by lazy { items.count { it.cost != Cost.FREE && it.cost != Cost.MAYBE_FREE && it.fast } / items.size.toFloat() }
}

/** Spojí nabíjačky bližšie ako [radius] (v jednotkách mapy 0..1). Mriežka drží počítanie rýchle aj pri tisícoch miest. */
fun cluster(list: List<Station>, radius: Double): List<Mark> {
    if (radius <= 0) return list.map { Mark(it) }
    val grid = HashMap<Long, MutableList<Mark>>()
    val out = ArrayList<Mark>()
    for (s in list) {
        val x = worldX(s.pos.lon)
        val y = worldY(s.pos.lat)
        val gx = floor(x / radius).toLong()
        val gy = floor(y / radius).toLong()
        var best: Mark? = null
        var bestD = radius
        for (dx in -1..1) for (dy in -1..1) {
            for (m in grid[(gx + dx) * 100_000_007L + gy + dy] ?: continue) {
                val d = hypot(m.ax - x, m.ay - y)
                if (d < bestD) { bestD = d; best = m }
            }
        }
        if (best != null) best.items += s
        else {
            val m = Mark(s)
            grid.getOrPut(gx * 100_000_007L + gy) { mutableListOf() } += m
            out += m
        }
    }
    return out
}
