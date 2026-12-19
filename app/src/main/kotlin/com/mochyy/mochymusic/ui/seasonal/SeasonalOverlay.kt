// the holiday animation over the whole app: snow, lights, confetti, fireworks, hearts, bats, stars.
// every particle is a plain function of the clock, so nothing is stored and nothing is allocated per frame, and the layer only draws, so touches go straight through it

package com.mochyy.mochymusic.ui.seasonal

import android.content.Context
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import com.mochyy.mochymusic.constants.SeasonalThemeKey
import com.mochyy.mochymusic.ui.utils.AppMotion
import com.mochyy.mochymusic.utils.Season
import com.mochyy.mochymusic.utils.Seasons
import com.mochyy.mochymusic.utils.rememberPreference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

fun Modifier.seasonalOverlay(): Modifier = composed {
    val (enabled) = rememberPreference(SeasonalThemeKey, defaultValue = true)
    val season = remember { Seasons.today() }
    if (!enabled || season == null) return@composed this

    val context = LocalContext.current
    val seconds = remember { mutableFloatStateOf(0f) }
    // with animations off, or on battery saver, the scene is drawn once and held still
    val still = !AppMotion.enabled || (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    LaunchedEffect(season, still) {
        if (still) {
            seconds.floatValue = 7f
            return@LaunchedEffect
        }
        val start = withFrameNanos { it }
        while (true) withFrameNanos { seconds.floatValue = (it - start) / 1_000_000_000f }
    }
    drawWithContent {
        drawContent()
        drawSeason(season, seconds.floatValue)
    }
}

// a repeatable "random" number in 0..1 for particle [i] and trait [k]
private fun rnd(i: Int, k: Int): Float {
    var h = i * 374761393 + k * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0xFFFFFF) / 16777216f
}

private fun DrawScope.drawSeason(season: Season, t: Float) {
    when (season) {
        Season.Christmas -> { snow(t, 70); lights(t) }
        Season.NewYear -> { confetti(t, 46, listOf(Gold, Pink, Cyan, White)); fireworks(t) }
        Season.Valentine -> hearts(t, 22)
        Season.Halloween -> { embers(t, 26); bats(t, 6) }
        Season.Ramadan -> { stars(t, 34); hangingMoon(t) }
        Season.Eid -> { confetti(t, 36, listOf(Gold, Orange, Cyan, White)); stars(t, 22) }
    }
}

private val White = Color.White
private val Gold = Color(0xFFFFD54F)
private val Pink = Color(0xFFFF80AB)
private val Cyan = Color(0xFF4DD0E1)
private val Orange = Color(0xFFFF8A65)

// ---- shapes, built once, drawn at any size from a unit square ----
private val HeartPath = Path().apply {
    moveTo(0f, 0.9f)
    cubicTo(-1.6f, -0.1f, -0.9f, -1.1f, 0f, -0.35f)
    cubicTo(0.9f, -1.1f, 1.6f, -0.1f, 0f, 0.9f)
    close()
}
private val BatPath = Path().apply {
    moveTo(-14f, -4f); quadraticTo(-9f, -10f, -3f, -3f); quadraticTo(0f, -6f, 3f, -3f); quadraticTo(9f, -10f, 14f, -4f)
    quadraticTo(11f, 1f, 8f, 1f); quadraticTo(5f, -1f, 3f, 3f); lineTo(0f, 6f); lineTo(-3f, 3f)
    quadraticTo(-5f, -1f, -8f, 1f); quadraticTo(-11f, 1f, -14f, -4f); close()
}
// a full moon with a second one cut out of it, opening to the right
private val CrescentPath = Path.combine(
    PathOperation.Difference,
    Path().apply { addOval(Rect(-1f, -1f, 1f, 1f)) },
    Path().apply { addOval(Rect(-0.5f, -1.05f, 1.5f, 0.95f)) },
)

private fun DrawScope.sparkle(c: Offset, r: Float, color: Color) {
    val k = r * 0.25f
    val p = Path().apply {
        moveTo(c.x, c.y - r); lineTo(c.x + k, c.y - k); lineTo(c.x + r, c.y); lineTo(c.x + k, c.y + k)
        lineTo(c.x, c.y + r); lineTo(c.x - k, c.y + k); lineTo(c.x - r, c.y); lineTo(c.x - k, c.y - k); close()
    }
    drawPath(p, color)
}

// ---- Christmas ----
private fun DrawScope.snow(t: Float, n: Int) {
    val d = density
    val w = size.width
    val h = size.height
    for (i in 0 until n) {
        val r = (1.2f + rnd(i, 1) * 3.2f) * d
        val speed = (18f + r / d * 9f + rnd(i, 2) * 14f) * d
        val loop = h + 24 * d
        val y = (rnd(i, 3) * loop + t * speed) % loop - 12 * d
        val x = rnd(i, 4) * w + sin(t * (0.5f + rnd(i, 5)) + rnd(i, 6) * 6.28f) * 14f * d
        drawCircle(White.copy(alpha = 0.45f + rnd(i, 7) * 0.45f), r, Offset(x, y))
    }
}

private fun DrawScope.lights(t: Float) {
    val d = density
    val w = size.width
    val colors = listOf(Color(0xFFFF5252), Color(0xFF69F0AE), Color(0xFFFFD740), Color(0xFF40C4FF))
    val bulbs = (w / (34 * d)).toInt().coerceAtLeast(6)
    val wire = Path()
    fun sag(u: Float) = 3f * d + 9f * d * sin(u * PI.toFloat() * (bulbs / 2f)).let { abs(it) }
    wire.moveTo(0f, sag(0f))
    for (i in 1..bulbs * 4) { val u = i / (bulbs * 4f); wire.lineTo(u * w, sag(u)) }
    drawPath(wire, Color.Black.copy(alpha = 0.35f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f * d))
    for (i in 0 until bulbs) {
        val u = (i + 0.5f) / bulbs
        val c = Offset(u * w, sag(u) + 4f * d)
        val glow = 0.45f + 0.55f * (0.5f + 0.5f * sin(t * 2.2f + i * 1.3f))
        val col = colors[i % colors.size]
        drawCircle(col.copy(alpha = 0.18f * glow), 8f * d, c)
        drawCircle(col.copy(alpha = 0.55f + 0.45f * glow), 3.2f * d, c)
    }
}

// ---- New Year / Eid ----
private fun DrawScope.confetti(t: Float, n: Int, palette: List<Color>) {
    val d = density
    val w = size.width
    val h = size.height
    for (i in 0 until n) {
        val speed = (40f + rnd(i, 2) * 60f) * d
        val loop = h + 40 * d
        val y = (rnd(i, 3) * loop + t * speed) % loop - 20 * d
        val x = rnd(i, 4) * w + sin(t * (0.8f + rnd(i, 5)) + rnd(i, 6) * 6.28f) * 18f * d
        val flip = abs(cos(t * (2f + rnd(i, 8) * 3f) + i))
        rotate(degrees = t * (60f + rnd(i, 9) * 120f), pivot = Offset(x, y)) {
            drawRect(
                palette[i % palette.size].copy(alpha = 0.9f),
                topLeft = Offset(x - 3f * d, y - 2f * d * flip),
                size = Size(6f * d, 4f * d * flip + 0.5f),
            )
        }
    }
}

private fun DrawScope.fireworks(t: Float) {
    val d = density
    val palette = listOf(Gold, Pink, Cyan, Orange)
    for (slot in 0 until 3) {
        val period = 4.2f
        val local = t + slot * 1.4f
        val cycle = (local / period).toInt()
        val p = (local % period) / 1.8f
        if (p > 1f) continue
        val cx = (0.15f + rnd(cycle * 3 + slot, 11) * 0.7f) * size.width
        val cy = (0.1f + rnd(cycle * 3 + slot, 12) * 0.35f) * size.height
        val col = palette[(cycle + slot) % palette.size]
        val ease = 1f - (1f - p) * (1f - p)
        for (j in 0 until 16) {
            val a = j / 16f * 2f * PI.toFloat()
            val rr = ease * 70f * d
            val c = Offset(cx + cos(a) * rr, cy + sin(a) * rr + p * p * 18f * d)
            drawCircle(col.copy(alpha = (1f - p) * 0.9f), 2.2f * d * (1f - p * 0.5f), c)
        }
    }
}

// ---- Valentine ----
private fun DrawScope.hearts(t: Float, n: Int) {
    val d = density
    val w = size.width
    val h = size.height
    val tints = listOf(Color(0xFFFF4081), Color(0xFFFF80AB), Color(0xFFF8BBD0), Color(0xFFE91E63))
    for (i in 0 until n) {
        val s = (5f + rnd(i, 1) * 8f) * d
        val speed = (22f + rnd(i, 2) * 30f) * d
        val loop = h + 60 * d
        val y = h + 30 * d - (rnd(i, 3) * loop + t * speed) % loop
        val x = rnd(i, 4) * w + sin(t * (0.6f + rnd(i, 5)) + rnd(i, 6) * 6.28f) * 16f * d
        val fade = (1f - ((h - y) / h).coerceIn(0f, 1f) * 0.6f)
        translate(x, y) { scale(s, s, Offset.Zero) { drawPath(HeartPath, tints[i % tints.size].copy(alpha = 0.7f * fade)) } }
    }
}

// ---- Halloween ----
private fun DrawScope.bats(t: Float, n: Int) {
    val d = density
    val w = size.width
    for (i in 0 until n) {
        val speed = (40f + rnd(i, 2) * 50f) * d
        val span = w + 120 * d
        val dir = if (i % 2 == 0) 1f else -1f
        val raw = (rnd(i, 3) * span + t * speed) % span
        val x = if (dir > 0) raw - 60 * d else w + 60 * d - raw
        val y = (0.06f + rnd(i, 4) * 0.5f) * size.height + sin(t * 1.6f + i) * 14f * d
        val flap = 0.55f + 0.45f * abs(sin(t * 7f + i * 2f))
        val s = (0.8f + rnd(i, 5) * 0.7f) * d
        translate(x, y) { scale(s, s * flap, Offset.Zero) { drawPath(BatPath, Color(0xFF111111).copy(alpha = 0.78f)) } }
    }
}

private fun DrawScope.embers(t: Float, n: Int) {
    val d = density
    val h = size.height
    for (i in 0 until n) {
        val loop = h + 30 * d
        val y = h + 15 * d - (rnd(i, 3) * loop + t * (24f + rnd(i, 2) * 30f) * d) % loop
        val x = rnd(i, 4) * size.width + sin(t * (0.7f + rnd(i, 5)) + i) * 12f * d
        val a = 0.35f + 0.5f * (0.5f + 0.5f * sin(t * 3f + i))
        drawCircle(Color(0xFFFF9800).copy(alpha = a * 0.3f), 5f * d, Offset(x, y))
        drawCircle(Color(0xFFFFB74D).copy(alpha = a), 1.8f * d, Offset(x, y))
    }
}

// ---- Ramadan ----
private fun DrawScope.stars(t: Float, n: Int) {
    val d = density
    for (i in 0 until n) {
        val c = Offset(rnd(i, 1) * size.width, rnd(i, 2) * size.height * 0.85f)
        val tw = 0.5f + 0.5f * sin(t * (0.8f + rnd(i, 3) * 1.6f) + rnd(i, 4) * 6.28f)
        sparkle(c, (2f + rnd(i, 5) * 3.5f) * d * (0.6f + 0.4f * tw), Color(0xFFFFF59D).copy(alpha = 0.25f + 0.65f * tw))
    }
}

private fun DrawScope.hangingMoon(t: Float) {
    val d = density
    val anchor = Offset(size.width - 44 * d, 0f)
    val swing = sin(t * 1.1f) * 7f
    rotate(swing, anchor) {
        val len = 70 * d
        drawLine(Gold.copy(alpha = 0.7f), anchor, Offset(anchor.x, anchor.y + len), strokeWidth = 1.2f * d)
        val c = Offset(anchor.x, anchor.y + len + 14 * d)
        translate(c.x, c.y) { scale(14 * d, 14 * d, Offset.Zero) { drawPath(CrescentPath, Gold) } }
        sparkle(Offset(c.x + 6 * d, c.y - 2 * d), 5 * d, Gold)
    }
}
