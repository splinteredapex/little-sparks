package io.github.splinteredapex.littlesparks.games

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.ui.GoButton
import io.github.splinteredapex.littlesparks.ui.Stage
import io.github.splinteredapex.littlesparks.ui.T
import io.github.splinteredapex.littlesparks.ui.Txt
import io.github.splinteredapex.littlesparks.ui.body
import io.github.splinteredapex.littlesparks.ui.clampDp
import io.github.splinteredapex.littlesparks.ui.display
import io.github.splinteredapex.littlesparks.ui.placeValueText
import io.github.splinteredapex.littlesparks.ui.pulse
import io.github.splinteredapex.littlesparks.ui.tsp
import io.github.splinteredapex.littlesparks.ui.vmin
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private class BCol(val n: String, val c: Int, val d: Int)
private val BALLOONCOL = listOf(
    BCol("red", 0xFFE5483D.toInt(), 0xFFA92F27.toInt()), BCol("blue", 0xFF3F86D4.toInt(), 0xFF295F9C.toInt()), BCol("yellow", 0xFFF3C43B.toInt(), 0xFFB58D1C.toInt()),
    BCol("green", 0xFF3EA567.toInt(), 0xFF277447.toInt()), BCol("purple", 0xFF8A63D2.toInt(), 0xFF5C4196.toInt()), BCol("orange", 0xFFF0893C.toInt(), 0xFFB35F21.toInt()),
    BCol("pink", 0xFFEE6FA0.toInt(), 0xFFB04772.toInt()),
)

object BalloonGame : GameDef("balloons", "Balloon pop", "magenta") {
    override fun lesson(s: Session): Lesson? {
        val sc = s.stats["score"] as? Int ?: return null
        val wp = s.num("wrongPops")
        val l = mutableListOf("You popped $sc balloon" + (if (sc == 1) "" else "s") + ".")
        if (sc > 0) l.add(placeValueText(sc))
        l.add(if (wp > 0) "$wp pop" + (if (wp == 1) " was" else "s were") + " the wrong colour. Look before you tap!" else "Every pop was the right colour. Great looking!")
        return Lesson(l, if (sc > 0) sc else null)
    }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal
        val level = s.level; val DUR = 40_000L
        val swap = listOf(0L, 0L, 0L, 14000L, 12000L, 10000L)[level]
        val scope = rememberCoroutineScope()
        val world = remember { BalloonWorld(s, pal.dark) }
        val best = remember { Store.best("bestB", level) }
        var left by remember { mutableFloatStateOf(1f) }
        var leftMs by remember { mutableFloatStateOf(DUR.toFloat()) }
        var swapPulse by remember { mutableIntStateOf(0) }
        var pulsing by remember { mutableStateOf(false) }
        val jobs = remember { mutableListOf<Job>() }
        DisposableEffect(Unit) { onDispose { jobs.forEach { it.cancel() } } }
        LaunchedEffect(Unit) { s.setPrompt("Pop the ${world.target.n} balloons!") }
        LaunchedEffect(swapPulse) { if (swapPulse > 0) { pulsing = true; delay(1500); pulsing = false } }

        fun finish() {
            world.running = false
            val score = world.score
            s.stats["score"] = score; s.stats["wrongPops"] = world.wrong
            val nb = score > best
            if (nb) { Store.setBest("bestB", level, score); Store.save() }
            s.endIcon = if (nb) "🏆" else "🎈"
            s.endTitle = if (nb) "New best score: $score!" else "You scored $score!"
            s.endNote = if (nb) (if (best > 0) "Your old best was $best." else "That is your first best score.") else "Your best is $best. Can you beat it?"
            s.prompt = "Time is up!"; Sound.sfx("win")
            jobs.add(scope.launch { delay(1300); if (s.alive) done(300) })
        }
        fun begin() {
            if (world.running || world.started) return
            world.running = true; world.started = true; world.spawnT = .2f; Sound.sfx("tick")
            val endAt = System.currentTimeMillis() + DUR
            var nextSwap = if (swap > 0) System.currentTimeMillis() + swap else 0L
            var swapAt = 0L
            jobs.add(scope.launch {
                while (isActive && s.alive) {
                    val now = System.currentTimeMillis(); val l = max(0L, endAt - now)
                    left = l / DUR.toFloat(); leftMs = l.toFloat()
                    if (nextSwap > 0 && now >= nextSwap && l > 4000) {
                        nextSwap = now + swap; swapAt = now; world.newTarget(); world.grace = true
                        s.prompt = "Now pop the ${world.target.n} balloons!"; Speech.say("Now pop the ${world.target.n} ones!")
                        swapPulse++
                    }
                    // the new colour comes at the end of the sentence: no penalties until it has been said
                    if (world.grace) {
                        val t = now - swapAt
                        if (t > 6000 || (t > 1800 && !Speech.talking)) world.grace = false
                    }
                    if (l <= 0) { finish(); break }
                    delay(100)
                }
            })
        }

        val tgt = world.target
        val bg = if (pal.dark) Brush.verticalGradient(listOf(Color(0xFF1D2A4A), Color(0xFF2B3B63))) else Brush.verticalGradient(listOf(Color(0xFFBFE3FF), Color(0xFFE9F6FF)))
        Stage(top = true) {
            Row(Modifier.widthIn(max = minOf(vmin(92f), 640.dp)).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Txt("${world.score}", display(clampDp(28.dp, vmin(6f), 48.dp).tsp(), FontWeight.SemiBold), Modifier.widthIn(min = 56.dp))
                Row(Modifier.pulse(pulsing, 500).clip(RoundedCornerShape(999.dp)).background(pal.cell).padding(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(26.dp, 30.dp).clip(RoundedCornerShape(50)).background(Color(tgt.c)))
                    Txt(tgt.n, body(clampDp(16.dp, vmin(3.6f), 22.dp).tsp(), FontWeight.Bold))
                }
                Box(Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(9.dp)).background(pal.cell)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(left).background(if (world.started && leftMs < 6000) pal.c("red") else pal.c("green")))
                }
                Txt(if (best > 0) "Best $best" else "No best yet", body(clampDp(15.dp, vmin(3f), 22.dp).tsp(), color = pal.muted), maxLines = 1)
            }
            Arena(s, world, Modifier.weight(1f).fillMaxWidth(), bg = bg) {
                if (!world.started) Box(Modifier.align(Alignment.Center)) { GoButton("Start") { begin() } }
            }
        }
    }
}

private class BalloonWorld(val s: Session, val dark: Boolean) : World() {
    class Ball(var x: Float, val x0: Float, var y: Float, val r: Float, val col: BCol, val v: Float, var ph: Float, val sw: Float)
    class Bit(var x: Float, var y: Float, val vx: Float, var vy: Float, var life: Float, val c: Int)
    class FloatTxt(val x: Float, var y: Float, val t: String, var life: Float, val c: Int)

    val level = s.level
    val nCol = listOf(0, 3, 4, 5, 6, 7)[level]
    val speed = listOf(0f, .11f, .15f, .2f, .26f, .32f)[level]
    val every = listOf(0f, 1.05f, .8f, .6f, .46f, .36f)[level]
    val wrongCost = if (level >= 3) 1 else 0
    val sizeK = listOf(0f, .1f, .092f, .084f, .076f, .07f)[level]
    val cols = BALLOONCOL.sample(nCol)
    var target by mutableStateOf(cols.pick())
    var score by mutableIntStateOf(0)
    var started by mutableStateOf(false)
    @Volatile var running = false
    var wrong = 0
    var base = 30f; var spawnT = 0f
    val balls = mutableListOf<Ball>(); val bits = mutableListOf<Bit>(); val texts = mutableListOf<FloatTxt>()

    override fun layout(oldW: Float, oldH: Float) { base = max(22f, min(W * 1.15f, H) * sizeK) }
    /** The colour before the latest change; still fine to pop while the change is being announced. */
    var prev: BCol? = null
    @Volatile var grace = false
    fun newTarget() { val old = target; prev = old; target = cols.filter { it != old }.pick() }

    fun spawn() {
        val k = .7f + rndF() * .6f; val r = base * k
        val col = if (rndF() < .4f) target else cols.filter { it != target }.pick()
        var x = r + rndF() * (W - 2 * r)
        for (t in 0 until 4) { if (balls.none { it.y > H - it.r * 3 && kotlin.math.abs(it.x - x) < it.r + r }) break; x = r + rndF() * (W - 2 * r) }
        balls.add(Ball(x, x, H + r * 2.2f, r, col, H * speed * (1.25f - k * .35f) * (.85f + rndF() * .3f), rndF() * 6, r * (.2f + rndF() * .3f)))
    }
    fun hitAt(px: Float, py: Float): Int {
        for (i in balls.indices.reversed()) { val b = balls[i]; val dx = (px - b.x) / (b.r * 1.18f); val dy = (py - b.y) / (b.r * 1.35f); if (dx * dx + dy * dy <= 1) return i }
        return -1
    }
    fun pop(i: Int) {
        val b = balls.removeAt(i)
        for (k in 0 until 10) { val a = (PI * 2 * k / 10).toFloat() + rndF() * .4f; bits.add(Bit(b.x, b.y, cos(a) * b.r * 4, sin(a) * b.r * 4, .45f, b.col.c)) }
        if (b.col == target || (grace && b.col == prev)) {
            score++; Sound.ping(min(7, score % 8))
            texts.add(FloatTxt(b.x, b.y, "+1", .8f, if (dark) 0xFFFFFFFF.toInt() else 0xFF1F2A44.toInt()))
        } else if (grace) {
            texts.add(FloatTxt(b.x, b.y, "Oops", .9f, 0xFFE5483D.toInt()))
        } else {
            wrong++; s.mistakes++; score = max(0, score - wrongCost); Sound.buzz()
            texts.add(FloatTxt(b.x, b.y, if (wrongCost > 0) "-1" else "Oops", .9f, 0xFFE5483D.toInt()))
        }
    }
    override fun down(x: Float, y: Float) { if (!running) return; val i = hitAt(x, y); if (i >= 0) pop(i) }

    override fun step(dt0: Float) {
        val dt = min(dt0, .05f)
        if (running) {
            spawnT -= dt
            if (spawnT <= 0) { spawn(); if (level >= 4 && rndF() < .35f) spawn(); spawnT = every * (.7f + rndF() * .6f) }
        }
        balls.forEach { it.y -= it.v * dt; it.ph += dt * 1.6f; it.x = it.x0 + sin(it.ph) * it.sw }
        balls.removeAll { it.y < -it.r * 3 }
        bits.forEach { it.x += it.vx * dt; it.y += it.vy * dt; it.vy += H * .8f * dt; it.life -= dt }
        bits.removeAll { it.life <= 0 }
        texts.forEach { it.y -= 40 * dt; it.life -= dt }; texts.removeAll { it.life <= 0 }
    }

    override fun draw(g: Ctx) {
        val str = if (dark) 0xFFFFFFFF.toInt().withA(.55f) else 0xFF1F2A44.toInt().withA(.45f)
        for (b in balls) {
            val r = b.r; val x = b.x; val y = b.y
            val pts = FloatArray(14); pts[0] = x; pts[1] = y + r * 1.25f
            for (k in 1..6) { pts[k * 2] = x + sin(b.ph * 2 + k) * r * .12f; pts[k * 2 + 1] = y + r * 1.25f + k * r * .32f }
            g.line(pts, str, 1.5f)
            g.poly(floatArrayOf(x, y + r * 1.08f, x - r * .16f, y + r * 1.3f, x + r * .16f, y + r * 1.3f), b.col.d)
            g.ellipse(x, y, r, r * 1.15f, 0f, b.col.c)
            g.stroke(g.path { addOval(android.graphics.RectF(x - r, y - r * 1.15f, x + r, y + r * 1.15f), android.graphics.Path.Direction.CW) }, b.col.d, 2f)
            g.ellipse(x - r * .38f, y - r * .45f, r * .18f, r * .3f, -.5f, 0xFFFFFFFF.toInt().withA(.45f))
        }
        bits.forEach { g.alpha = max(0f, it.life / .45f); g.rect(it.x - 3, it.y - 3, 6f, 6f, it.c) }
        g.alpha = 1f
        texts.forEach { g.alpha = min(1f, it.life * 2); g.text(it.t, it.x, it.y, (base * .8f).roundToInt().toFloat(), it.c, 700) }
        g.alpha = 1f
    }
}
