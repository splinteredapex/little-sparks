package io.github.splinteredapex.littlesparks.games

import android.graphics.Paint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.ui.Block
import io.github.splinteredapex.littlesparks.ui.Icons
import io.github.splinteredapex.littlesparks.ui.Stage
import io.github.splinteredapex.littlesparks.ui.Svg
import io.github.splinteredapex.littlesparks.ui.T
import io.github.splinteredapex.littlesparks.ui.tint
import io.github.splinteredapex.littlesparks.ui.vmin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** A car seen from above (the web app's carTop). */
fun carTop(g: Ctx, x: Float, y: Float, w: Float, hh: Float, body: Int, stripe: Int? = null) {
    val r = w * .3f
    g.fillRR(x - w / 2 + 3, y - hh / 2 + 6, w, hh, r, 0.withA(.28f))
    for ((a, b) in listOf(-1f to -.28f, 1f to -.28f, -1f to .3f, 1f to .3f)) g.fillRR(x + a * w * .46f - w * .1f, y + b * hh - hh * .11f, w * .2f, hh * .22f, 3f, 0xFF16161C.toInt())
    g.fillRR(x - w / 2, y - hh / 2, w, hh, r, body)
    if (stripe != null) g.rect(x - w * .09f, y - hh / 2 + 3, w * .18f, hh - 6, stripe)
    val glass = 0xFF121A2C.toInt().withA(.85f)
    g.fillRR(x - w * .36f, y - hh * .22f, w * .72f, hh * .2f, 6f, glass)
    g.fillRR(x - w * .32f, y + hh * .17f, w * .64f, hh * .13f, 6f, glass)
    val lamp = 0xFFFFF3B0.toInt()
    g.fillRR(x - w * .4f, y - hh / 2 + 2, w * .2f, hh * .05f, 3f, lamp); g.fillRR(x + w * .2f, y - hh / 2 + 2, w * .2f, hh * .05f, 3f, lamp)
}

object RaceGame : GameDef("race", "Road race", "sky") {
    override fun lesson(s: Session): Lesson {
        val st = s.num("stars")
        return Lesson(listOf(if (st > 0) "You collected $st star" + (if (st > 1) "s" else "") + "." else "You drove the whole way!", "Road safety: " + Store.nextOf(Data.SAFETY, "tip")))
    }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal; val scr = T.scr
        val scope = rememberCoroutineScope()
        val world = remember { RaceWorld(s, pal.dark, scope, done) }
        LaunchedEffect(Unit) { s.setPrompt("Steer with the arrows. Dodge the cones and cars! Stars give you more time.") }
        val arrow = @Composable { d: Int ->
            val sz = minOf(vmin(18f), 104.dp)
            Block(Modifier.size(sz).onDown { world.steer(d) }, color = pal.c("sky"), edge = pal.d("sky"), radius = sz / 2) {
                Svg((if (d < 0) Icons.LEFT else Icons.RIGHT).tint(Color.White), Modifier.size(sz * .55f))
            }
        }
        Stage(top = true) {
            Box(Modifier.weight(1f).widthIn(max = 1000.dp).fillMaxWidth()) {
                if (scr.land) {
                    Arena(s, world, Modifier.fillMaxSize())
                    Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 18.dp), horizontalArrangement = Arrangement.SpaceBetween) { arrow(-1); arrow(1) }
                } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Arena(s, world, Modifier.weight(1f).fillMaxWidth())
                    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) { arrow(-1); arrow(1) }
                }
            }
        }
    }
}

private class RaceWorld(val s: Session, val dark: Boolean, val scope: CoroutineScope, val done: (Long) -> Unit) : World() {
    class Thing(val kind: String, val l: Int, var x: Float, var y: Float, val slow: Float, val col: Int) { var gone = false }

    val level = s.level
    val lanes = listOf(0, 3, 3, 4, 4, 5)[level]
    var lives = listOf(0, 5, 4, 4, 3, 3)[level]
    val speedK = listOf(0f, .3f, .38f, .46f, .54f, .62f)[level]
    val gapK = listOf(0f, 1.9f, 1.6f, 1.35f, 1.15f, 1.0f)[level]
    val carP = listOf(0f, .2f, .35f, .5f, .6f, .7f)[level]
    val RACE = 40
    /** Seconds of road each star adds to the race. */
    val STAR_TIME = 2f
    var extra = 0f; var bonusT = 0f
    /** Seconds of driving so far: the road gets faster and busier as it goes. */
    var raceT = 0f
    fun ramp() = 1f + min(1f, raceT / 75f)
    var roadX = 0f; var roadW = 0f; var laneW = 0f; var total = 1f
    var lane = lanes / 2; var px = 0f
    var things = mutableListOf<Thing>()
    var scroll = 0f; var dist = 0f; var stars = 0; var inv = 0f; var spawnIn = 1.4f
    var state = "count"; var cd = 3.6f; var said = 4
    val CC = listOf(0xFF3F86D4, 0xFF3EA567, 0xFF8461C9, 0xFFE8B13F, 0xFFDC6896, 0xFF24A09B, 0xFFF2E9D6).map { it.toInt() }
    val CREAM = 0xFFF2E9D6.toInt(); val RED = 0xFFE0584B.toInt()

    fun laneX(i: Int) = roadX + laneW * (i + .5f)
    override fun layout(oldW: Float, oldH: Float) {
        roadW = min(W * .86f, lanes * min(H * .2f, 150f)); roadX = (W - roadW) / 2; laneW = roadW / lanes
        px = laneX(lane); things.forEach { it.x = laneX(it.l) }
        total = H * speedK * 1.15f * (RACE + extra)
    }
    fun speed() = H * speedK * ramp()
    fun cw() = laneW * .52f
    fun steer(d: Int) { if (state == "done") return; lane = (lane + d).coerceIn(0, lanes - 1); Sound.sfx("tick") }
    override fun down(x: Float, y: Float) = steer(if (x < W / 2) -1 else 1)

    fun spawn(): Boolean {
        val cl = cw() * 1.7f
        fun blocked(l: Int) = things.any { it.l == l && it.kind != "star" && !it.gone && it.y < cl * 2.6f }
        val open = (0 until lanes).filter { !blocked(it) }.shuffled()
        if (open.size < 2) return false
        val crowd = ramp() - 1f  // 0 at the start, 1 after a minute and a bit
        var n = 1 + (if (lanes > 3 && rndF() < .5f + .3f * crowd) 1 else 0) + (if (lanes > 4 && rndF() < .35f + .3f * crowd) 1 else 0) + (if (lanes == 3 && rndF() < .4f * crowd) 1 else 0)
        n = minOf(n, open.size - 1, if (lanes - 2 > 0) lanes - 2 else 1)
        open.take(n).forEach { l ->
            val busy = things.any { it.l == l && it.kind == "car" && it.y < H * .35f }
            val car = !busy && rndF() < carP
            things.add(Thing(if (car) "car" else if (rndF() < .6f) "cone" else "puddle", l, laneX(l), -H * .12f, if (car) .3f else 0f, CC.pick()))
        }
        val rest = open.drop(n)
        if (rest.isNotEmpty() && rndF() < .5f) things.add(Thing("star", rest[0], laneX(rest[0]), -H * .12f, 0f, 0))
        return true
    }
    fun box(t: Thing): Pair<Float, Float> {
        val w = cw()
        return when (t.kind) { "car" -> w * .4f to w * .75f; "cone" -> laneW * .17f to laneW * .17f; "puddle" -> laneW * .26f to laneW * .15f; else -> laneW * .2f to laneW * .2f }
    }
    fun finish(win: Boolean) {
        state = "done"; s.stats["stars"] = stars
        if (win) { s.endIcon = "🏁"; s.endTitle = "You finished the race!"; s.endNote = if (stars > 0) "You collected $stars star" + (if (stars > 1) "s" else "") + "." else "Well driven!"; Sound.sfx("win") }
        else { s.endIcon = "⭐"; s.endTitle = "Good try!"; s.endNote = "You drove " + (min(1f, dist / total) * 100).roundToInt() + "% of the race." }
        scope.launch { delay(if (win) 1500 else 900); if (s.alive) done(300) }
    }

    override fun step(dt: Float) {
        px += (laneX(lane) - px) * min(1f, dt * 14)
        if (state == "count") {
            cd -= dt; val n = ceil(cd - .6f).toInt()
            if (n < said && n >= 1) { said = n; Speech.say(n.toString()); Sound.sfx("tick") }
            if (cd <= .6f && said > 0) { said = 0; Speech.say("Go!"); Sound.ping(4) }
            if (cd <= 0) state = "race"
            return
        }
        if (state != "race") return
        raceT += dt
        val v = speed(); scroll += v * dt; dist += v * dt
        if (inv > 0) inv -= dt
        if (bonusT > 0) bonusT -= dt
        spawnIn -= dt; if (spawnIn <= 0 && dist < total - H) spawnIn = if (!spawn()) .25f else gapK * (.8f + rndF() * .4f) / (1f + .5f * (ramp() - 1f))
        val py = H * .8f; val w = cw(); val ph = w * 1.7f
        for (t in things) {
            t.y += v * (1 - t.slow) * dt
            if (t.gone) continue
            val b = box(t)
            if (abs(t.x - px) < b.first + w * .38f && abs(t.y - py) < b.second + ph * .4f) {
                if (t.kind == "star") {
                    t.gone = true; stars++; Sound.ping(min(7, stars % 8))
                    // every star makes the race a little longer
                    extra += STAR_TIME; total = H * speedK * 1.15f * (RACE + extra); bonusT = 1f
                }
                else if (inv <= 0) { t.gone = true; lives--; s.mistakes++; inv = 1.6f; Sound.buzz(); if (lives <= 0) { finish(false); break } }
            }
        }
        things.removeAll { it.y >= H + H * .2f || (it.gone && it.kind == "star") }
        if (state == "race" && dist >= total) finish(true)
    }

    override fun draw(g: Ctx) {
        g.rect(0f, 0f, W, H, if (dark) 0xFF1D3826.toInt() else 0xFF86C77C.toInt())
        for (k in 0 until 14) {
            val side = k % 2
            val ty = ((k * 137 + scroll * .98f) % (H + 160)) - 80
            val tx = if (side == 1) roadX + roadW + 12 + ((k * 53) % max(20f, W - roadX - roadW - 40)) else roadX - 12 - ((k * 71) % max(20f, roadX - 30))
            if (tx < 4 || tx > W - 4) continue
            g.circle(tx, ty, 14f + (k % 3) * 5, if (dark) 0xFF2F5C3A.toInt() else 0xFF5AA85A.toInt())
        }
        g.rect(roadX, 0f, roadW, H, if (dark) 0xFF383D4A.toInt() else 0xFF5C6170.toInt())
        val kh = 26f; val off = scroll % (kh * 2)
        var y = -kh * 2 + off
        while (y < H) {
            g.rect(roadX - 8, y, 8f, kh, RED); g.rect(roadX + roadW, y, 8f, kh, RED)
            g.rect(roadX - 8, y + kh, 8f, kh, CREAM); g.rect(roadX + roadW, y + kh, 8f, kh, CREAM)
            y += kh * 2
        }
        val dl = 34f; val dp = dl * 2.2f; val doff = scroll % dp
        for (l in 1 until lanes) { var y2 = -dp + doff; while (y2 < H) { g.rect(roadX + laneW * l - 2, y2, 4f, dl, CREAM.withA(.7f)); y2 += dp } }
        if (dist > total - H * .85f && state != "count") {
            val fy = H * .8f - (total - dist) - H * .05f; val sq = max(8f, laneW / 6)
            var i = 0
            while (i * sq < roadW) { for (j in 0..1) g.rect(roadX + i * sq, fy + j * sq, sq, sq, if ((i + j) % 2 == 1) 0xFF151B2B.toInt() else CREAM); i++ }
        }
        for (t in things) {
            if (t.gone && t.kind != "star") g.alpha = .35f
            val w = cw()
            when (t.kind) {
                "car" -> carTop(g, t.x, t.y, w, w * 1.7f, t.col)
                "cone" -> { val r = laneW * .17f; val o = 0xFFE2843E.toInt(); g.circle(t.x, t.y, r, o); g.circle(t.x, t.y, r * .62f, CREAM); g.circle(t.x, t.y, r * .34f, o) }
                "puddle" -> { g.oval(t.x, t.y, laneW * .28f, laneW * .16f, 0xFF3F86D4.toInt().withA(.75f)); g.oval(t.x - laneW * .08f, t.y - laneW * .04f, laneW * .08f, laneW * .03f, 0xFFFFFFFF.toInt().withA(.35f)) }
                else -> {
                    val sz = laneW * .2f; val pts = FloatArray(20)
                    for (q in 0 until 10) { val a = -PI / 2 + q * PI / 5; val r2 = if (q % 2 == 1) sz * .45f else sz; pts[q * 2] = t.x + r2 * cos(a).toFloat(); pts[q * 2 + 1] = t.y + r2 * sin(a).toFloat() }
                    g.poly(pts, 0xFFE8B13F.toInt())
                }
            }
            g.alpha = 1f
        }
        val w = cw()
        if (!(inv > 0 && floor(inv * 8).toInt() % 2 == 1)) carTop(g, px, H * .8f, w, w * 1.7f, RED, CREAM)
        val pw = min(W * .5f, 320f); val pxl = (W - pw) / 2
        g.fillRR(pxl, 10f, pw, 10f, 5f, 0.withA(.35f))
        g.fillRR(pxl, 10f, max(10f, pw * min(1f, dist / total)), 10f, 5f, 0xFF3EA567.toInt())
        for (i in 0 until lives) g.circle(18f + i * 22, 36f, 8f, RED)
        g.text("★ $stars", W - 14, 42f, 20f, CREAM, 600, Paint.Align.RIGHT)
        if (bonusT > 0) { g.alpha = min(1f, bonusT * 2); g.text("+${STAR_TIME.toInt()} seconds!", W / 2, 46f + (1 - bonusT) * -10, 20f, 0xFFE8B13F.toInt(), 700); g.alpha = 1f }
        if (state == "count") {
            val n = ceil(cd - .6f).toInt()
            g.text(if (n >= 1) n.toString() else "Go!", W / 2, H * .45f, (min(W, H) * .22f).roundToInt().toFloat(), CREAM, 600)
        }
    }
}
