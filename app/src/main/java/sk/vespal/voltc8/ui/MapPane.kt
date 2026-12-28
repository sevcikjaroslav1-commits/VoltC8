package sk.vespal.voltc8.ui

import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import sk.vespal.voltc8.App
import sk.vespal.voltc8.Mark
import sk.vespal.voltc8.Pos
import sk.vespal.voltc8.Station
import sk.vespal.voltc8.cluster
import sk.vespal.voltc8.label
import sk.vespal.voltc8.tr
import sk.vespal.voltc8.worldX
import sk.vespal.voltc8.worldY
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow

private const val STYLE = "https://tiles.openfreemap.org/styles/liberty"
private val SLOVAKIA: LatLngBounds =
    LatLngBounds.Builder().include(LatLng(47.73, 16.83)).include(LatLng(49.62, 22.57)).build()
/** Od tohto priblíženia sa už nič nespája. */
private const val APART = 15.0

/** Povely pre mapu z tlačidiel mimo nej. */
class MapControl {
    var map: MapLibreMap? = null
    fun zoom(by: Double) { map?.animateCamera(CameraUpdateFactory.zoomBy(by), 250) }
}

/** Mapa s cenami nabíjačiek, krúžkami s počtom a mojou polohou. */
@Composable
fun MapPane(stations: List<Station>, control: MapControl, bottom: Int, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var ready by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var step by remember { mutableDoubleStateOf(7.0) }

    val marks = remember(stations, step) { cluster(stations, if (step >= APART) 0.0 else 54.0 / (512.0 * 2.0.pow(step))) }
    val shown by rememberUpdatedState(marks)

    val view = remember {
        MapView(ctx, MapLibreMapOptions.createFromAttributes(ctx).textureMode(true)).also { v ->
            v.onCreate(null)
            v.addOnDidFailLoadingMapListener { failed = true }
            v.addOnDidFinishLoadingStyleListener { failed = false }
            v.getMapAsync { m ->
                val d = ctx.resources.displayMetrics.density
                m.uiSettings.apply {
                    isRotateGesturesEnabled = false
                    isTiltGesturesEnabled = false
                    isCompassEnabled = false
                    isLogoEnabled = false
                    attributionGravity = Gravity.BOTTOM or Gravity.START
                    setAttributionMargins((8 * d).toInt(), 0, 0, (6 * d).toInt())
                }
                m.setMaxZoomPreference(18.5)
                m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(48.7, 19.6), 6.0))
                fun moved() {
                    tick++
                    val s = floor(m.cameraPosition.zoom * 2) / 2
                    if (s != step) step = s
                }
                m.addOnCameraMoveListener { moved() }
                m.addOnCameraIdleListener { moved() }
                m.addOnMapClickListener { at ->
                    val p = m.projection.toScreenLocation(at)
                    val scr = Screen.of(m, d)
                    val hit = scr?.let { q ->
                        shown.map { k -> q.at(k.pos).let { o -> k to hypot(o.x - p.x, o.y - p.y) } }
                            .filter { it.second < 30 * d }.minByOrNull { it.second }?.first
                    }
                    when {
                        hit == null -> App.selected = null
                        hit.items.size == 1 -> App.selected = hit.items[0]
                        else -> open(m, hit, d)
                    }
                    hit != null
                }
                m.setStyle(Style.Builder().fromUri(STYLE)) { ready = true }
                control.map = m
                map = m
            }
        }
    }

    DisposableEffect(owner) {
        var started = false
        var resumed = false
        fun start() { if (!started) { started = true; view.onStart() } }
        fun resume() { if (!resumed) { resumed = true; view.onResume() } }
        fun pause() { if (resumed) { resumed = false; view.onPause() } }
        fun stop() { if (started) { started = false; view.onStop() } }
        val o = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> start()
                Lifecycle.Event.ON_RESUME -> resume()
                Lifecycle.Event.ON_PAUSE -> pause()
                Lifecycle.Event.ON_STOP -> stop()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(o)
        onDispose {
            owner.lifecycle.removeObserver(o)
            pause()
            stop()
            control.map = null
            view.onDestroy()
        }
    }

    val jump = App.jump
    LaunchedEffect(map, jump) {
        val m = map ?: return@LaunchedEffect
        view.post {
            if (view.width <= 0 || view.height <= 0) return@post
            if (jump != null) m.easeCamera(CameraUpdateFactory.newLatLngZoom(LatLng(jump.to.lat, jump.to.lon), jump.zoom), 700)
            else m.moveCamera(CameraUpdateFactory.newLatLngBounds(SLOVAKIA, view.width / 30))
        }
    }

    Box(modifier) {
        AndroidView({ view }, Modifier.matchParentSize())
        val pen = remember { Pen(ctx.resources.displayMetrics.density) }
        val sel = App.selected
        val me = App.me
        Canvas(Modifier.matchParentSize().clipToBounds()) {
            @Suppress("UNUSED_EXPRESSION") tick
            val scr = map?.let { Screen.of(it, density) } ?: return@Canvas
            val c = drawContext.canvas.nativeCanvas
            val pad = 60 * density
            fun visible(o: Offset) = o.x > -pad && o.y > -pad && o.x < size.width + pad && o.y < size.height + pad
            if (me != null) scr.at(me).let { if (visible(it)) pen.me(c, it) }
            for (k in marks) {
                val o = scr.at(k.pos)
                if (!visible(o)) continue
                if (k.items.size > 1) pen.ring(c, o, k) else if (k.items[0] !== sel) pen.pill(c, o, k.items[0], false)
            }
            if (sel != null) scr.at(sel.pos).let { if (visible(it)) pen.pill(c, it, sel, true) }
        }
        if (failed && !ready) {
            Text(
                tr("Mapa potrebuje internet.\nZoznam funguje aj bez neho.", "The map needs internet.\nThe list works offline."),
                fontSize = 15.sp, textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = bottom.dp)
                    .background(C.Surface, RoundedCornerShape(14.dp))
                    .padding(16.dp)
            )
        }
    }
}

/** Ťuknutie na krúžok: priblíži tak, aby sa jeho nabíjačky rozdelili. */
private fun open(m: MapLibreMap, k: Mark, density: Float) {
    val la = k.items.map { it.pos.lat }
    val lo = k.items.map { it.pos.lon }
    val zoom = m.cameraPosition.zoom
    val spread = maxOf(la.max() - la.min(), lo.max() - lo.min())
    if (spread < 0.0015) {
        m.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(k.pos.lat, k.pos.lon), maxOf(APART + 1.5, zoom + 2)), 500)
        return
    }
    val b = LatLngBounds.Builder().include(LatLng(la.min(), lo.min())).include(LatLng(la.max(), lo.max())).build()
    val p = (70 * density).toInt()
    val cam = m.getCameraForLatLngBounds(b, intArrayOf(p, p * 2, p, p * 2))
    val z = (cam?.zoom ?: (zoom + 2)).coerceIn(zoom + 1, 17.0)
    m.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(k.pos.lat, k.pos.lon), z), 500)
}

/** Kreslenie značiek. Štetce sa vytvoria raz, aby bolo posúvanie plynulé. */
private class Pen(private val d: Float) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3317233A }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5 * d }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif", Typeface.BOLD) }
    private val dash = DashPathEffect(floatArrayOf(4 * d, 3 * d), 0f)
    private val r = RectF()

    private fun write(c: android.graphics.Canvas, s: String, o: Offset, size: Float, color: Int) {
        text.textSize = size * d
        text.color = color
        c.drawText(s, o.x, o.y - (text.ascent() + text.descent()) / 2, text)
    }

    fun me(c: android.graphics.Canvas, o: Offset) {
        fill.color = 0x403F73B8
        c.drawCircle(o.x, o.y, 18 * d, fill)
        fill.color = 0xFFFFFFFF.toInt()
        c.drawCircle(o.x, o.y, 9 * d, fill)
        fill.color = 0xFF1F68CF.toInt()
        c.drawCircle(o.x, o.y, 6.5f * d, fill)
    }

    fun ring(c: android.graphics.Canvas, o: Offset, k: Mark) {
        val big = if (k.items.size >= 100) 24 * d else 20 * d
        c.drawCircle(o.x, o.y + 1.5f * d, big + 2 * d, shade)
        fill.color = 0xFFFFFFFF.toInt()
        c.drawCircle(o.x, o.y, big, fill)
        val q = big - 2.5f * d
        r.set(o.x - q, o.y - q, o.x + q, o.y + q)
        var from = -90f
        for ((part, color) in listOf(k.free to C.Green, k.fast to C.Fast, (1 - k.free - k.fast) to C.Slow)) {
            if (part <= 0.001f) continue
            arc.color = color.toArgb()
            c.drawArc(r, from, part * 360, false, arc)
            from += part * 360
        }
        write(c, k.items.size.toString(), o, 14f, C.Ink.toArgb())
    }

    fun pill(c: android.graphics.Canvas, o: Offset, s: Station, on: Boolean) {
        val look = s.look()
        val label = s.label()
        val size = if (on) 15f else 12.5f
        text.textSize = size * d
        val w = maxOf(text.measureText(label) / 2 + 9 * d, 17 * d)
        val h = (if (on) 18 else 14) * d
        r.set(o.x - w, o.y - h + 1.5f * d, o.x + w, o.y + h + 2.5f * d)
        c.drawRoundRect(r, h, h, shade)
        r.set(o.x - w, o.y - h, o.x + w, o.y + h)
        fill.color = look.bg.toArgb()
        c.drawRoundRect(r, h, h, fill)
        line.pathEffect = if (look.dashed && !on) dash else null
        line.color = (if (on) C.Ink else look.border).toArgb()
        line.strokeWidth = (if (on) 3f else 1.8f) * d
        c.drawRoundRect(r, h, h, line)
        write(c, label, o, size, look.fg.toArgb())
    }
}

/** Prepočet zemepisnej polohy na bod obrazovky (mapa sa neotáča ani nenakláňa). */
private class Screen(private val ox: Float, private val oy: Float, private val mx: Double, private val my: Double, private val k: Double) {
    fun at(p: Pos) = Offset((ox + (worldX(p.lon) - mx) * k).toFloat(), (oy + (worldY(p.lat) - my) * k).toFloat())

    companion object {
        fun of(m: MapLibreMap, density: Float): Screen? {
            val c = m.cameraPosition
            val t = c.target ?: return null
            val o = m.projection.toScreenLocation(t)
            return Screen(o.x, o.y, worldX(t.longitude), worldY(t.latitude), 512.0 * 2.0.pow(c.zoom) * density)
        }
    }
}
