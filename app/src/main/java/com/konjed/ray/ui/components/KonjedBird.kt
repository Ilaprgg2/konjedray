package com.konjed.ray.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.konjed.ray.ui.t
import com.konjed.ray.ui.theme.LocalPalette
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

/** Konjed himself: a lutino cockatiel on a branch, with the logo's head. Drawn on a 380×520 canvas (the bird at 2.8×). */
private object Bird {
    val tailBack = path("M7 82L-9 124Q-10 133 -3 131L22 96Z")
    val tail = path("M12 84L-4 128Q-2 134 3 129L26 96Z")
    val branch = path("M-31 101.5Q20 97 82 101Q85 103.5 82 106Q20 109 -31 106.5Q-33 104 -31 101.5Z")
    val grain = path("M-26 104Q8 101.5 44 104")
    val twig = path("M66 101Q72 94 78 92")
    val leaf = path("M77 93Q78 84 86 83Q86 92 77 93Z")
    val body = path("M16 42C7 54 1 72 5 88C10 100 30 103 41 95C57 84 59 60 48 43Z")
    val bibSoft = path("M16 42Q13 46 11.2 50Q15 54 18 52Q21 59 26 55.5Q30 62 35 57Q40 63 44 57Q50 60 54.3 55Q52 48 48 43Z")
    val bib = path("M16 41Q14.5 43 13.2 46Q17 50 20 48Q23 55 28 52Q32 58 37 53Q42 58 45 52Q49 54 52 50Q50.5 46 48 42Z")
    val wing = path("M17 58C8 66 2 82 0 104C17 100 36 89 37 72C37 61 27 53 17 58Z")
    val wingTop = path("M17 58C12 62 8 69 6 77C16 81 28 78 36 68C34 59 25 54 17 58Z")
    val feathers = path("M8 84Q20 87 32 82M5 92Q14 93 23 90")
    val crest1 = path("M23 24Q17 7 29 2Q27 13 31 21Z")
    val crest2 = path("M29 21Q29 5 41 2Q35 12 37 21Z")
    val beakLow = path("M46.5 40.5Q52.5 40 53.5 43.2Q51 46.8 46 45.6Z")
    val beak = path("M45.8 31.2C52.5 29.6 58.6 35 56 45Q53.6 39.6 46.4 40.8Z")
    val toes = path("M26 98V103M30 98V104M34 98V103M40 97V102.5M44 96.5V103.5M48 97.5V102.5")
    val bubbleTail = path("M256 84L258 114L276 84Z")
}

private val Yellow = Color(0xFFF2C230)
private val Dark = Color(0xFF17140F)
private val BubbleColor = Color(0xFFF6F3EC)

/** Value at time [x] of a looping movement given as (time, value) points, eased in between. */
private fun keys(x: Float, vararg k: Pair<Float, Float>): Float {
    val i = k.indexOfLast { it.first <= x }.coerceAtLeast(0)
    if (i == k.lastIndex) return k[i].second
    val (t0, v0) = k[i]; val (t1, v1) = k[i + 1]
    val f = ((x - t0) / (t1 - t0)).coerceIn(0f, 1f)
    return v0 + (v1 - v0) * (f * f * (3 - 2 * f))
}

private fun wave(t: Float, period: Float) = 0.5f - 0.5f * kotlin.math.cos(2 * PI.toFloat() * t / period)

/**
 * The full-body Konjed on a dark tile. He breathes, blinks, tilts his head and sways his tail;
 * tap him and he hops and says hello.
 * @param greet say hello right away (used when he opens from the logo)
 */
@Composable
fun KonjedBird(modifier: Modifier = Modifier, greet: Boolean = false, onTap: () -> Unit = {}, /** screenshots only */ previewAt: Float? = null) {
    val p = LocalPalette.current
    var time by remember { mutableFloatStateOf(previewAt ?: 0f) }
    var hopAt by remember { mutableFloatStateOf(-10f) }
    var hellos by remember { mutableIntStateOf(0) }
    var talking by remember { mutableStateOf(false) }
    LaunchedEffect(previewAt) {
        if (previewAt != null) return@LaunchedEffect
        val start = withInfiniteAnimationFrameNanos { it }
        while (true) withInfiniteAnimationFrameNanos { time = (it - start) / 1_000_000_000f }
    }
    LaunchedEffect(greet) { if (greet) { delay(350); hellos++ } }
    LaunchedEffect(hellos) { if (hellos > 0) { hopAt = time; talking = true; delay(3000); talking = false } }
    val bubble by animateFloatAsState(if (talking) 1f else 0f,
        if (talking) spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow) else spring(stiffness = Spring.StiffnessMedium), label = "bubble")

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier.aspectRatio(380f / 520f).clip(RoundedCornerShape(26.dp)).background(if (p.dark) p.soft else p.ink)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button,
                onClickLabel = t("Say hello")) { onTap(); hellos++ }) {
            val u = maxWidth / 380f
            Canvas(Modifier.fillMaxSize()) { bird(time, time - hopAt) }
            if (bubble > 0.01f) Box(Modifier.fillMaxSize().graphicsLayer {
                val s = 0.3f + 0.7f * bubble
                scaleX = s; scaleY = s; alpha = bubble.coerceIn(0f, 1f); transformOrigin = TransformOrigin(258f / 380f, 114f / 520f)
            }) {
                Canvas(Modifier.fillMaxSize()) { scale(size.width / 380f, size.width / 380f, Offset.Zero) { drawPath(Bird.bubbleTail, BubbleColor) } }
                Box(Modifier.align(Alignment.TopEnd).padding(top = u * 28, end = u * 24).wrapContentWidth(unbounded = true).height(u * 58)
                    .background(BubbleColor, RoundedCornerShape(u * 18)).padding(horizontal = u * 22), contentAlignment = Alignment.Center) {
                    Text(t("Hey! I am konjed!"), color = Dark, fontWeight = FontWeight.SemiBold, fontSize = if (maxOf(u.value, 0f) < 0.72f) 13.sp else 15.sp, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

private fun DrawScope.bird(t: Float, hop: Float) {
    val k = size.width / 380f
    val c = (t % 9f) / 9f
    val head = keys(c, 0f to 0f, .22f to 0f, .30f to 8f, .46f to 8f, .56f to -5f, .74f to -5f, .84f to 0f, 1f to 0f)
    val crest = keys(c, 0f to 0f, .20f to 0f, .29f to -16f, .34f to -11f, .44f to -11f, .58f to 5f, .72f to 5f, 1f to 0f)
    val wing = keys(c, 0f to 0f, .76f to 0f, .79f to 5f, .815f to 1f, .84f to 5f, .87f to 1f, .90f to 0f, 1f to 0f)
    val eye = keys((t % 3.4f) / 3.4f, 0f to 1f, .91f to 1f, .95f to .1f, 1f to 1f)
    val breath = wave(t, 3.2f)
    val tailSwing = -1.5f + 4f * wave(t, 4.5f)
    val lift = when (hop) {
        in 0f..0.32f -> -5f * sin(PI.toFloat() * hop / 0.32f)
        in 0.32f..0.6f -> -2.5f * sin(PI.toFloat() * (hop - 0.32f) / 0.28f)
        else -> 0f
    }
    val line = Stroke(1f, cap = StrokeCap.Round)
    scale(k, k, Offset.Zero) { translate(116f, 106f) { scale(2.8f, 2.8f, Offset.Zero) {
        translate(0f, lift) { rotate(tailSwing, Offset(14f, 88f)) {
            drawPath(Bird.tailBack, Color(0xFFE6D9AE)); drawPath(Bird.tail, Color(0xFFF7EBC0))
            drawLine(Color(0xFFD3C28C), Offset(11f, 98f), Offset(0f, 125f), 1f, StrokeCap.Round)
        } }
        drawPath(Bird.branch, Color(0xFF7A7368)); drawPath(Bird.grain, Color(0xFF655F55), style = line)
        drawPath(Bird.twig, Color(0xFF7A7368), style = Stroke(2.5f, cap = StrokeCap.Round)); drawPath(Bird.leaf, Color(0xFF9AD6A6))
        translate(0f, lift) {
            scale(1f + .018f * breath, 1f + .012f * breath, Offset(30f, 98f)) {
                drawPath(Bird.body, Color(0xFFFBF6E6)); drawPath(Bird.bibSoft, Color(0xFFF8E08A)); drawPath(Bird.bib, Yellow)
                rotate(wing, Offset(22f, 54f)) {
                    drawPath(Bird.wing, Color(0xFFEFE5C6)); drawPath(Bird.wingTop, Color(0xFFFFFDF5))
                    drawPath(Bird.feathers, Color(0xFFD3C28C), style = line)
                }
                rotate(head, Offset(32f, 50f)) {
                    rotate(crest, Offset(32f, 22f)) { drawPath(Bird.crest1, Yellow); drawPath(Bird.crest2, Yellow) }
                    drawCircle(Yellow, 18f, Offset(32f, 37f))
                    drawCircle(Color(0xFFE8663A), 5.5f * (1f + .08f * breath), Offset(38f, 41f))
                    drawOval(Dark, Offset(33.6f, 33f - 2.4f * eye), Size(4.8f, 4.8f * eye))
                    drawPath(Bird.beakLow, Color(0xFF9C917E)); drawPath(Bird.beak, Color(0xFFC2B7A4))
                }
            }
            drawPath(Bird.toes, Color(0xFFD9A79A), style = Stroke(2.8f, cap = StrokeCap.Round))
        }
    } } }
}
