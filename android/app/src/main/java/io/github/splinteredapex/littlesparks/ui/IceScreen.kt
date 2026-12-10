package io.github.splinteredapex.littlesparks.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.audio.Tone
import io.github.splinteredapex.littlesparks.games.Daily
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private const val HITS = 5

private class Crack(val pts: List<Offset>)
private class Shard(val pts: List<Offset>, val c: Offset, val vx: Float, val vy: Float, val spin: Float)

/** First visit of the day: today's games are frozen in a block of ice. Tap it with the pickaxe until it breaks. */
@Composable
fun IceScreen(onDone: () -> Unit) {
    val pal = T.pal; val scr = T.scr
    val games = remember { Daily.games }
    val scope = rememberCoroutineScope()
    var hits by remember { mutableIntStateOf(0) }
    var broken by remember { mutableStateOf(false) }
    val cracks = remember { mutableStateListOf<Crack>() }
    var shards by remember { mutableStateOf<List<Shard>>(emptyList()) }
    var fall by remember { mutableFloatStateOf(0f) }
    var axe by remember { mutableStateOf<Offset?>(null) }
    /** After the ice breaks the games stay asleep for a few seconds, so a last swing can't open one by accident. */
    var asleep by remember { mutableStateOf(false) }
    val swing = remember { Animatable(0f) }
    val shake = remember { Animatable(0f) }

    LaunchedEffect(Unit) { Speech.say("Today’s games are frozen in the ice! Tap the ice with the pickaxe to break it.") }

    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Txt(if (broken) "Here are today’s games!" else "Break the ice!", display(clampDp(22.dp, vmin(5.4f), 40.dp).tsp()))
        Txt(if (broken && asleep) "Get ready…" else if (broken) "Tap one to play." else "Tap the ice with the pickaxe to find today’s games.", body(clampDp(15.dp, vmin(3.2f), 22.dp).tsp(), color = pal.muted))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val land = maxWidth > maxHeight * 1.1f
            val gap = 14.dp
            val tile: Dp = if (land) minOf((maxWidth - gap * 3 - 40.dp) / 4, maxHeight - 60.dp, 220.dp) else minOf((maxWidth - gap - 40.dp) / 2, (maxHeight - gap - 60.dp) / 2, 220.dp)
            val bw = if (land) tile * 4 + gap * 3 else tile * 2 + gap
            val bh = if (land) tile else tile * 2 + gap
            val pad = 18.dp
            val d = LocalDensity.current
            Box(Modifier.size(bw + pad * 2, bh + pad * 2).graphicsLayer { translationX = shake.value }) {
                // the games, waiting underneath
                Box(Modifier.padding(pad).graphicsLayer { alpha = if (asleep) .55f else 1f }) {
                    if (land) Row(horizontalArrangement = Arrangement.spacedBy(gap)) { games.forEach { DailyTile(it, tile, Modifier.size(tile), big = true) } }
                    else Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                        for (r in 0 until 2) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            games.drop(r * 2).take(2).forEach { DailyTile(it, tile, Modifier.size(tile), big = true) }
                        }
                    }
                }
                // the ice on top, until it breaks; then its pieces fall away
                if (!broken || fall < 1f) Canvas(Modifier.fillMaxSize().then(if (broken) Modifier else Modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        val p = awaitFirstDown().position
                        if (broken) return@awaitEachGesture
                        axe = p
                        hits++
                        val n = hits
                        // cracks spread from where she hit, longer each time
                        val len = size.width.coerceAtMost(size.height) * (.18f + .09f * n)
                        repeat(4 + n) {
                            val a0 = Random.nextFloat() * 6.283f
                            val pts = mutableListOf(p); var cur = p; var a = a0
                            repeat(4) { k ->
                                a += (Random.nextFloat() - .5f) * .9f
                                val step = len / 4 * (.7f + Random.nextFloat() * .6f)
                                cur = Offset(cur.x + cos(a) * step, cur.y + sin(a) * step); pts.add(cur)
                                @Suppress("UNUSED_EXPRESSION") k
                            }
                            cracks.add(Crack(pts))
                        }
                        Sound.play("ice-hit", listOf(Tone(1760.0, 0.0, .06, .14, .002, 'q'), Tone(880.0, 0.0, .12, .12, .002, 't'), Tone(220.0, 0.0, .1, .08, .002, 'w')), honourSfx = true)
                        scope.launch { swing.snapTo(-55f); swing.animateTo(18f, tween(110)); swing.animateTo(0f, tween(160)) }
                        scope.launch { shake.snapTo(0f); for (x in listOf(8f, -7f, 5f, -3f, 0f)) shake.animateTo(x, tween(35)) }
                        if (n >= HITS) {
                            // shatter into pieces that tumble away
                            val w = size.width.toFloat(); val h = size.height.toFloat(); val cols = 6; val rows = 5
                            val jit = { v: Float, m: Float -> v + (Random.nextFloat() - .5f) * m }
                            val grid = Array(rows + 1) { r -> Array(cols + 1) { c ->
                                val x = w * c / cols; val y = h * r / rows
                                Offset(if (c in 1 until cols) jit(x, w / cols * .5f) else x, if (r in 1 until rows) jit(y, h / rows * .5f) else y)
                            } }
                            val list = mutableListOf<Shard>()
                            for (r in 0 until rows) for (c in 0 until cols) {
                                val a = grid[r][c]; val b = grid[r][c + 1]; val e = grid[r + 1][c + 1]; val f = grid[r + 1][c]
                                for (tri in listOf(listOf(a, b, e), listOf(a, e, f))) {
                                    val cx = tri.sumOf { it.x.toDouble() }.toFloat() / 3; val cy = tri.sumOf { it.y.toDouble() }.toFloat() / 3
                                    val dx = cx - p.x; val dy = cy - p.y; val dl = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                                    val pw = 900f / (dl / 200f + 1f)
                                    list.add(Shard(tri, Offset(cx, cy), dx / dl * pw * (.6f + Random.nextFloat() * .6f), dy / dl * pw * .6f - 600f * Random.nextFloat(), (Random.nextFloat() - .5f) * 720f))
                                }
                            }
                            shards = list; broken = true; axe = null; asleep = true
                            scope.launch { kotlinx.coroutines.delay(5000); asleep = false; Speech.say("Tap a game to play!") }
                            Daily.smash()
                            Sound.play("ice-break", (0 until 7).map { k -> Tone(1400.0 - k * 140, k * .05, .14, .1, .002, if (k % 2 == 0) 'q' else 't') }, honourSfx = true)
                            Sound.sfx("win")
                            scope.launch {
                                var t0 = 0L
                                while (fall < 1f) withFrameNanos { t -> if (t0 == 0L) t0 = t; fall = ((t - t0) / 1.3e9f).coerceAtMost(1f) }
                                Speech.say("Here are today’s games!")
                            }
                        }
                    }
                })) {
                    val r = CornerRadius(26.dp.toPx())
                    if (!broken) {
                        drawRoundRect(Brush.linearGradient(listOf(Color(0xF2E6F7FF), Color(0xEBA8DCF5), Color(0xF2D4F0FF)), Offset.Zero, Offset(size.width, size.height)), cornerRadius = r)
                        // frosty streaks
                        for (k in 0 until 7) {
                            val x = size.width * (.08f + k * .14f)
                            drawLine(Color.White.copy(alpha = .45f), Offset(x, size.height * .1f), Offset(x + size.width * .12f, size.height * .3f), 6.dp.toPx(), StrokeCap.Round)
                        }
                        drawRoundRect(Color.White.copy(alpha = .8f), cornerRadius = r, style = Stroke(3.dp.toPx()))
                        cracks.forEach { cr ->
                            val path = Path().apply { moveTo(cr.pts[0].x, cr.pts[0].y); cr.pts.drop(1).forEach { lineTo(it.x, it.y) } }
                            drawPath(path, Color(0xFF3F7FA8).copy(alpha = .75f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                            drawPath(path, Color.White, style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round))
                        }
                    } else {
                        val t = fall; val g = 2600f
                        shards.forEach { s ->
                            val ox = s.vx * t; val oy = s.vy * t + g * t * t
                            translate(ox, oy) {
                                rotate(s.spin * t, s.c) {
                                    val path = Path().apply { moveTo(s.pts[0].x, s.pts[0].y); lineTo(s.pts[1].x, s.pts[1].y); lineTo(s.pts[2].x, s.pts[2].y); close() }
                                    drawPath(path, Color(0xFFBFE6FA).copy(alpha = (1f - t) * .95f))
                                    drawPath(path, Color.White.copy(alpha = (1f - t) * .8f), style = Stroke(1.5.dp.toPx()))
                                }
                            }
                        }
                    }
                }
                // taps do nothing while the games are waking up
                if (asleep) Box(Modifier.fillMaxSize().pointerInput(Unit) {
                    awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume(); do { val e = awaitPointerEvent(); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed }) }
                })
                // the pickaxe: resting on the ice, or swinging where she tapped
                if (!broken) {
                    val sz = clampDp(56.dp, vmin(12f), 96.dp)
                    val at = axe
                    val pos = if (at != null) IntOffset((at.x - with(d) { sz.toPx() } * .2f).roundToInt(), (at.y - with(d) { sz.toPx() } * .85f).roundToInt())
                    else with(d) { IntOffset((bw + pad * 2 - sz * 1.1f).roundToPx(), (bh + pad * 2 - sz * 1.05f).roundToPx()) }
                    Box(Modifier.offset { pos }.size(sz).graphicsLayer { rotationZ = swing.value - (if (at == null) 15f else 0f); transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.15f, .85f) }) {
                        Txt("⛏️", body(sz.tsp()))
                    }
                }
            }
        }
        Box(Modifier.height(64.dp), contentAlignment = Alignment.Center) {
            if (broken && !asleep) GoButton("All the games", alt = true, fontSize = clampDp(17.dp, vmin(3.6f), 24.dp), padH = 26.dp, padV = 12.dp) { Sound.sfx("tick"); onDone() }
            else if (!broken) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (k in 0 until HITS) Box(Modifier.size(14.dp).graphicsLayer { alpha = if (k < hits) 1f else .3f }) {
                    Canvas(Modifier.fillMaxSize()) { drawCircle(if (k < hits) Color(0xFF7FC8EE) else pal.cell) }
                }
            }
        }
    }
    @Suppress("UNUSED_EXPRESSION") scr; @Suppress("UNUSED_EXPRESSION") FastOutSlowInEasing; @Suppress("UNUSED_EXPRESSION") Size.Zero
    @Suppress("unused") val k2 = Modifier.width(1.dp)
}
