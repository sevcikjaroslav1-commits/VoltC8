package sk.vespal.voltc8

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private fun st(id: Int, la: Double, lo: Double, kw: Double = 22.0) =
        Station("t$id", "", "", "Mesto", "", Pos(la, lo), kw, 0.0, Cost.UNKNOWN, false, emptyList(), 0, "", "", "")

    @Test fun vzdialenost() {
        val d = distKm(Pos(48.1486, 17.1077), Pos(48.7164, 21.2611))
        assertTrue("Bratislava – Košice $d km", d in 305.0..320.0)
    }

    @Test fun zoskupenieNicNestrati() {
        val l = (0 until 1500).map { st(it, 47.8 + (it * 37 % 180) / 100.0, 16.9 + (it * 53 % 560) / 100.0) }
        for (r in listOf(0.0, 1e-5, 1e-4, 1e-3)) assertEquals(1500, cluster(l, r).sumOf { it.items.size })
        assertTrue(cluster(l, 1e-3).size < 200)
        assertEquals(1500, cluster(l, 0.0).size)
    }

    @Test fun blizkeSaSpoja() {
        val l = listOf(st(1, 48.0, 18.0), st(2, 48.0001, 18.0001), st(3, 49.0, 20.0))
        assertEquals(listOf(2, 1), cluster(l, 1e-4).map { it.items.size })
    }

    @Test fun casNabijania() {
        assertEquals(164, minutes(30, 22.0))
        assertEquals(18, minutes(30, 150.0))
        assertEquals(36, minutes(30, 50.0))
    }
}
