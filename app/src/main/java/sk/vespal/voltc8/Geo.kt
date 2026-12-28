package sk.vespal.voltc8

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class Pos(val lat: Double, val lon: Double)

private const val RAD = PI / 180

/** Vzdušná vzdialenosť v km. */
fun distKm(a: Pos, b: Pos): Double {
    val h = sin((b.lat - a.lat) * RAD / 2).pow(2) +
        cos(a.lat * RAD) * cos(b.lat * RAD) * sin((b.lon - a.lon) * RAD / 2).pow(2)
    return 12742 * asin(sqrt(h.coerceIn(0.0, 1.0)))
}


fun fold(s: String): String =
    java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
