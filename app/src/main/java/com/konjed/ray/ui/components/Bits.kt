package com.konjed.ray.ui.components

import android.graphics.BlurMaskFilter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.konjed.ray.ui.theme.LocalPalette

enum class BirdMood { Idle, Busy, Happy }

private const val TAU = (2 * PI).toFloat()

private fun blinkAt(t: Float): Float {
    val ms = (t * 1000f) % 3400f
    return when {
        ms < 3100f -> 1f
        ms < 3200f -> 1f - 0.9f * (ms - 3100f) / 100f
        else -> min(1f, 0.1f + 0.9f * (ms - 3200f) / 120f)
    }
}

/**
 * The cockatiel logo, drawn on a 64×64 grid (with a 4-unit margin for the rings) like the design.
 *  - Idle: breathes softly and blinks; when you disconnect the crest droops, then slowly lifts again
 *  - Busy (connecting): bounces hard, crest flaps wide, head shakes, cheeks pulse
 *  - Happy (connected): pops bigger with the crest flared up and two rings rippling out,
 *    then sways its crest, tilts its head, blinks, glows its cheeks and does a little double hop
 */
@Composable
fun Cockatiel(body: Color, modifier: Modifier = Modifier, mood: BirdMood = BirdMood.Idle, rings: Boolean = true,
              /** For screenshots: draw the frame this many seconds after the mood started. */ previewAt: Float? = null) {
    val cheekColor = com.konjed.ray.ui.theme.LocalPalette.current.cheek
    var t by remember { mutableFloatStateOf(previewAt ?: 0f) }
    LaunchedEffect(previewAt) {
        if (previewAt != null) return@LaunchedEffect
        val start = withInfiniteAnimationFrameNanos { it }
        while (true) withInfiniteAnimationFrameNanos { t = (it - start) / 1_000_000_000f }
    }
    var since by remember { mutableFloatStateOf(if (previewAt != null) 0f else -10f) }
    var prev by remember { mutableStateOf(mood) }
    var current by remember { mutableStateOf(mood) }
    LaunchedEffect(mood) {
        if (mood != current) { prev = current; current = mood; since = t }
    }
    Canvas(modifier) {
        val e = t - since
        var crest: Float; var head = 0f; var ty = 0f; var sx = 1f; var sy = 1f; var eye = 1f; var cheek = 5.5f
        var r1 = 0f; var a1 = 0f; var r2 = 0f; var a2 = 0f
        when (mood) {
            BirdMood.Idle -> {
                val br = sin(t * TAU / 3.2f)
                sx = 1f + 0.02f * br; sy = sx; crest = -3f - 3f * br; eye = blinkAt(t + 1.1f)
                if (prev != BirdMood.Idle && e < 1.2f) { val d = exp(-4f * e); crest += 22f * d; ty = 2f * d }
            }
            BirdMood.Busy -> {
                val hh = abs(sin(PI.toFloat() * t / 0.3f))
                crest = -30f * hh; ty = -4f * hh; sy = 1f + 0.06f * hh; sx = 1f - 0.04f * hh
                head = 9f * sin(TAU * t / 0.9f); cheek = 5.5f + 0.8f * hh
            }
            BirdMood.Happy -> {
                val pop = 0.34f * exp(-4.5f * e) * sin(13f * e)
                sx = 1f + pop; sy = sx
                crest = -38f * exp(-3f * e) + 16f * sin(TAU * t / 1.2f)
                head = 10f * sin(TAU * t / 2.4f); eye = blinkAt(t)
                val ph = t % 3.6f
                if (ph < 0.6f) ty = -5f * abs(sin(ph * TAU / 0.6f))
                cheek = 5.5f + 0.9f * (0.5f + 0.5f * sin(TAU * t / 1.8f))
                if (rings && e in 0f..0.9f) { r1 = 8f + 34f * (e / 0.9f); a1 = 1f - e / 0.9f }
                val e2 = e - 0.18f
                if (rings && e2 in 0f..0.9f) { r2 = 8f + 34f * (e2 / 0.9f); a2 = (1f - e2 / 0.9f) * 0.7f }
            }
        }
        val k = size.minDimension / 72f
        translate(4f * k, 4f * k) {
            scale(k, k, pivot = Offset.Zero) {
                if (a1 > 0f) drawCircle(body.copy(alpha = a1), r1, Offset(32f, 37f), style = Stroke(2.5f))
                if (a2 > 0f) drawCircle(body.copy(alpha = a2), r2, Offset(32f, 37f), style = Stroke(1.5f))
                translate(0f, ty) {
                    scale(sx, sy, pivot = Offset(32f, 55f)) {
                        rotate(head, pivot = Offset(32f, 50f)) {
                            rotate(crest, pivot = Offset(32f, 22f)) {
                                drawPath(Path().apply { moveTo(23f, 24f); quadraticTo(17f, 7f, 29f, 2f); quadraticTo(27f, 13f, 31f, 21f); close() }, body)
                                drawPath(Path().apply { moveTo(29f, 21f); quadraticTo(29f, 5f, 41f, 2f); quadraticTo(35f, 12f, 37f, 21f); close() }, body)
                            }
                            drawCircle(body, 18f, Offset(32f, 37f))
                            drawCircle(cheekColor, cheek, Offset(38f, 41f))
                            drawOval(Color(0xFF17140F), topLeft = Offset(33.6f, 33f - 2.4f * eye), size = Size(4.8f, 4.8f * eye))
                            // curved, hooked beak: smaller lower part tucked under the hooked upper part
                            drawPath(Path().apply { moveTo(46.5f, 40.5f); quadraticTo(52.5f, 40f, 53.5f, 43.2f); quadraticTo(51f, 46.8f, 46f, 45.6f); close() }, Color(0xFF9C917E))
                            drawPath(Path().apply { moveTo(45.8f, 31.2f); cubicTo(52.5f, 29.6f, 58.6f, 35f, 56f, 45f); quadraticTo(53.6f, 39.6f, 46.4f, 40.8f); close() }, Color(0xFFC2B7A4))
                        }
                    }
                }
            }
        }
    }
}

/** A round, softly glowing status light with a spreading halo — green tick or red cross. */
@Composable
fun GlowBadge(color: Color, ok: Boolean, modifier: Modifier = Modifier, size: Dp = 46.dp) {
    val t = rememberInfiniteTransition(label = "glow")
    val halo by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "halo")
    val breathe by t.animateFloat(0.92f, 1.04f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathe")
    val pop = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, androidx.compose.animation.core.spring(0.45f, 400f)) }
    val f = size.value / 46f
    Canvas(modifier.size(size)) {
        val c = center
        val R = this.size.minDimension / 2
        // spreading halo
        val hs = 0.55f + 0.8f * halo
        drawCircle(color.copy(alpha = 0.22f * (1f - halo)), R * hs, c)
        // breathing ring
        drawCircle(color.copy(alpha = 0.16f), (R - 6.dp.toPx() * f) * breathe, c)
        val core = 13.dp.toPx() * f * pop.value
        // soft round glow behind the core
        drawIntoCanvas { cv ->
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color.copy(alpha = 0.65f).toArgb()
                maskFilter = BlurMaskFilter(9.dp.toPx() * f, BlurMaskFilter.Blur.NORMAL)
            }
            cv.nativeCanvas.drawCircle(c.x, c.y, core + 2.dp.toPx() * f, paint)
        }
        drawCircle(color.copy(alpha = 0.25f), core + 3.dp.toPx() * f, c)
        drawCircle(color, core, c)
        val w = 2.6.dp.toPx() * f
        if (ok) {
            val p = Path().apply {
                moveTo(c.x - core * 0.42f, c.y + core * 0.02f); lineTo(c.x - core * 0.1f, c.y + core * 0.34f); lineTo(c.x + core * 0.45f, c.y - core * 0.3f)
            }
            drawPath(p, Color.White, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        } else {
            val d = core * 0.34f
            drawLine(Color.White, Offset(c.x - d, c.y - d), Offset(c.x + d, c.y + d), w, StrokeCap.Round)
            drawLine(Color.White, Offset(c.x + d, c.y - d), Offset(c.x - d, c.y + d), w, StrokeCap.Round)
        }
    }
}

@Composable
fun Spinner(track: Color, head: Color, modifier: Modifier = Modifier, size: Dp = 26.dp, stroke: Dp = 3.dp) {
    val t = rememberInfiniteTransition(label = "spin")
    val a by t.animateFloat(0f, 360f, infiniteRepeatable(tween(800, easing = LinearEasing)), label = "a")
    Canvas(modifier.size(size)) {
        val s = stroke.toPx()
        drawCircle(track, this.size.minDimension / 2 - s / 2, style = Stroke(s))
        rotate(a) {
            drawArc(head, -90f, 90f, false, topLeft = Offset(s / 2, s / 2), size = Size(this.size.width - s, this.size.height - s),
                style = Stroke(s, cap = StrokeCap.Round))
        }
    }
}

/** Upload/download chart that draws its lines in when it appears. */
@Composable
fun SpeedChart(history: List<Pair<Long, Long>>, maxValue: Float, modifier: Modifier = Modifier, /** how many readings fill the width */ points: Int = 60) {
    val p = LocalPalette.current
    val draw = remember { Animatable(0f) }
    LaunchedEffect(Unit) { draw.animateTo(1f, tween(1000, 150, FastOutSlowInEasing)) }
    Canvas(modifier) {
        listOf(0.06f, 0.5f, 0.94f).forEach { y ->
            drawLine(p.soft, Offset(0f, size.height * y), Offset(size.width, size.height * y), 1.dp.toPx())
        }
        if (history.size < 2) return@Canvas
        series(history.map { it.second }, maxValue, p.ink, draw.value, points)
        series(history.map { it.first }, maxValue, p.upload, draw.value, points)
    }
}

private fun DrawScope.series(values: List<Long>, maxV: Float, color: Color, progress: Float, n: Int) {
    val step = size.width / (n - 1)
    val pts = values.takeLast(n).let { v -> v.mapIndexed { i, y ->
        Offset((n - v.size + i) * step, size.height * 0.94f - (y / maxV).coerceIn(0f, 1f) * size.height * 0.88f) } }
    val path = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) { val a = pts[i - 1]; val b = pts[i]; val mx = (a.x + b.x) / 2; cubicTo(mx, a.y, mx, b.y, b.x, b.y) }
    }
    val pm = PathMeasure().apply { setPath(path, false) }
    val out = Path()
    pm.getSegment(0f, pm.length * progress, out, true)
    drawPath(out, color, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Splits a leading flag emoji from a name. */
fun splitFlag(name: String): Pair<String?, String> {
    val cps = name.codePoints().toArray()
    if (cps.size >= 2 && cps[0] in 0x1F1E6..0x1F1FF && cps[1] in 0x1F1E6..0x1F1FF) {
        return String(cps, 0, 2) to String(cps, 2, cps.size - 2).trim()
    }
    return null to name
}

@Composable
fun Dot(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) { drawCircle(color) }
    }
}

fun Color.argb() = toArgb()
