package io.github.splinteredapex.littlesparks.games

import android.graphics.Paint
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Tone
import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.ui.Pal
import io.github.splinteredapex.littlesparks.ui.Stage
import io.github.splinteredapex.littlesparks.ui.T
import io.github.splinteredapex.littlesparks.ui.placeValueText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val BRICK_SMALL = listOf(
    listOf("##########", "..........", "##########"),
    listOf("..##..##..", "..##..##..", "..........", ".#......#.", "..######.."),
    listOf("....##....", "...####...", "..######..", ".########."),
    listOf("#.#.#.#.#.", ".#.#.#.#.#", "#.#.#.#.#.", ".#.#.#.#.#"),
    listOf(".##....##.", "####..####", "##########", ".########.", "...####...", "....##...."),
    listOf("....##....", "...####...", "..######..", "..##..##..", "..##..##.."),
    listOf("....##....", "..######..", "##########", "..######..", "....##...."),
    listOf("...####...", "..#....#..", "..#.##.#..", "..#....#..", "...####..."),
    listOf("#.#.#.#.#.", "#.#.#.#.#.", "#.#.#.#.#."),
    listOf("##......##", ".##....##.", "..##..##..", "...####..."),
)
private val BRICK_BIG = listOf(
    listOf("@@@@@@@@@@", "##########", "##########", "##########", "##########", "##########"),
    listOf("#.#.##.#.#", "##########", "#@#@##@#@#", "##########", "###....###", "###....###"),
    listOf("@@@@@@@@@@", "@........@", "@.######.@", "@.#@@@@#.@", "@.######.@", "@........@"),
    listOf("##......##", ".##....##.", "..##..##..", "...@@@@...", "..##..##..", ".##....##."),
    listOf(".@@....@@.", "@##@..@##@", "##########", ".########.", "...####...", "....@@...."),
    listOf("....##....", "...####...", "...#@@#...", "...####...", "..######..", ".##.##.##."),
    listOf("@#@#@#@#@#", "#@#@#@#@#@", "@#@#@#@#@#", "#@#@#@#@#@", "..........", "##########"),
    listOf("##########", "#........#", "#.@@@@@@.#", "#.@....@.#", "#.@@@@@@.#", "#........#"),
    listOf("#........#", "##......##", "###....###", "####..####", "##########", "@@@@@@@@@@"),
    listOf(".########.", "#@######@#", "##########", "##.####.##", "###....###", ".########."),
)

private class Power(val label: String, val col: Int, val sym: String)
private val POWERS = mapOf(
    "multi" to Power("3 balls", 0xFF3EA567.toInt(), "●●●"),
    "wide" to Power("Big paddle", 0xFF3F86D4.toInt(), "⟷"),
    "slow" to Power("Slow ball", 0xFF8461C9.toInt(), "🐢"),
    "life" to Power("Extra life", 0xFFE0584B.toInt(), "♥"),
    "sticky" to Power("Sticky paddle", 0xFFE8B13F.toInt(), "✋"),
)

object BrickGame : GameDef("bricks", "Brick bash", "indigo") {
    override fun lesson(s: Session): Lesson? {
        val b = s.num("broken"); if (b == 0) return null
        @Suppress("UNCHECKED_CAST") val pw = s.stats["powers"] as? List<String> ?: emptyList()
        return Lesson(listOf("You broke $b bricks.", placeValueText(b)) + (if (pw.isNotEmpty()) listOf("Power-ups you caught: ${pw.joinToString(", ")}.") else emptyList()), b)
    }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal
        val scope = rememberCoroutineScope()
        val world = remember { BrickWorld(s, pal, scope, done) }
        LaunchedEffect(Unit) { s.setPrompt("Move the paddle. Break all the bricks! Catch the falling power-ups.") }
        Stage(top = true) { Arena(s, world, Modifier.weight(1f).fillMaxWidth(), walled = true) }
    }
}

private class BrickWorld(val s: Session, pal: Pal, val scope: CoroutineScope, val done: (Long) -> Unit) : World() {
    class Brick(val r: Int, val c: Int, var hp: Int, val max: Int, val col: Int) { var x = 0f; var y = 0f; var w = 0f; var h = 0f }
    class Ball(var x: Float, var y: Float, var vx: Float = 0f, var vy: Float = 0f, var held: Boolean = false, var off: Float = 0f) { var dead = false }
    class Part(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val col: Int)
    class Cap(var x: Float, var y: Float, val kind: String) { var t = 0f; var got = false }
    class Banner(val text: String, val col: Int, var t: Float)

    val level = s.level
    val ink = pal.ink.argb(); val padCol = pal.c("blue").argb(); val muted = pal.muted.argb()
    val ROWC = listOf("red", "orange", "yellow", "green", "teal", "blue", "purple").map { pal.c(it).argb() }
    var lives = listOf(0, 5, 5, 4, 3, 3)[level]
    val speedK = listOf(0f, .5f, .58f, .66f, .74f, .82f)[level]
    val padK = listOf(0f, .3f, .25f, .21f, .18f, .16f)[level]
    val toughP = listOf(0f, 0f, 0f, 0f, .12f, .25f)[level]
    val dropP = listOf(0f, .22f, .2f, .18f, .16f, .14f)[level]
    val bricks = mutableListOf<Brick>()
    var balls = mutableListOf<Ball>()
    var R = 8f
    var padX = 0f; var padW = 0f; var padH = 0f; var padY = 0f; var padTx = 0f
    var parts = mutableListOf<Part>()
    var caps = mutableListOf<Cap>()
    val fx = mutableMapOf("wide" to 0f, "slow" to 0f, "sticky" to 0f)
    val lv = mutableMapOf("wide" to 0, "slow" to 0, "sticky" to 0)
    var banner: Banner? = null
    var broken = 0; var alive = true; var speed = 0f
    val cols = 10
    val caught = mutableListOf<String>()
    val total: Int

    init {
        val k = Store.bump("bricks")
        val pool = if (level <= 2) BRICK_SMALL else BRICK_BIG
        val pm = perm(pool.size, 99); val pat = pool[pm[k % pool.size]]; val flip = (k / pool.size) % 2 == 1
        pat.forEachIndexed { r, row ->
            row.forEachIndexed { c, ch ->
                if (ch == '.') return@forEachIndexed
                val tough = ch == '@' || rndF() < toughP
                bricks.add(Brick(r, if (flip) cols - 1 - c else c, if (tough) 2 else 1, if (tough) 2 else 1, ROWC[r % ROWC.size]))
            }
        }
        total = bricks.size
    }

    fun pw(): Float = min(W * .72f, W * padK * (1 + .45f * lv["wide"]!!))
    fun spd(): Float = speed * listOf(1f, .7f, .56f, .46f)[lv["slow"]!!]
    fun newBall(held: Boolean) { balls.add(Ball(padX, padY - R - 1, held = held)) }

    override fun layout(oldW: Float, oldH: Float) {
        val m = W * .04f; val gp = max(3f, W * .008f); val bw = (W - 2 * m - gp * (cols - 1)) / cols; val bh = min(H * .055f, bw * .55f); val top = H * .1f
        bricks.forEach { it.x = m + it.c * (bw + gp); it.y = top + it.r * (bh + gp); it.w = bw; it.h = bh }
        R = max(7f, min(W, H) * .018f)
        padH = max(12f, H * .024f); padY = H - H * .08f
        if (oldW == 0f) { padX = W / 2; padTx = W / 2 } else {
            padX *= W / oldW; padTx *= W / oldW
            balls.forEach { it.x *= W / oldW; it.y *= H / oldH }; caps.forEach { it.x *= W / oldW; it.y *= H / oldH }
        }
        val ns = (H * .7f + W * .3f) * speedK
        balls.forEach { if (!it.held && speed > 0) { it.vx *= ns / speed; it.vy *= ns / speed } }
        speed = ns
        if (balls.isEmpty()) newBall(true)
    }

    fun launch() {
        if (!alive) return
        balls.forEach { b ->
            if (!b.held) return@forEach
            b.held = false
            val a = if (b.off != 0f) clampF(b.off / (pw() / 2), -1f, 1f) * .9f else rndF() * .6f - .3f
            b.vx = spd() * sin(a); b.vy = -spd() * cos(a)
        }
    }
    override fun down(x: Float, y: Float) { padTx = x }
    override fun move(x: Float, y: Float) { padTx = x }
    override fun up(x: Float, y: Float) { launch() }

    fun burst(b: Brick) { repeat(7) { parts.add(Part(b.x + b.w / 2, b.y + b.h / 2, (rndF() - .5f) * W * .5f, (rndF() - .8f) * H * .4f, .6f, b.col)) } }
    fun maybeDrop(b: Brick) {
        if (rndF() > dropP || caps.size >= 3) return
        val kinds = mutableListOf("multi", "wide", "slow", "sticky"); if (lives < 5) kinds.add("life")
        caps.add(Cap(b.x + b.w / 2, b.y + b.h / 2, kinds.pick()))
    }
    fun hit(b: Brick) {
        b.hp--
        if (b.hp <= 0) {
            broken++; burst(b); maybeDrop(b)
            if (Store.sfx) Sound.ping(min(7, 7 - (b.r % 8)))
            if (alive && bricks.none { it.hp > 0 }) win()
        } else Sound.sfx("tick")
    }
    fun power(kind: String) {
        val p = POWERS[kind]!!; val again = (lv[kind] ?: 0) > 0
        banner = Banner((if (kind == "multi") "More balls" else p.label) + (if (again) " x" + min(3, lv[kind]!! + 1) else "") + "!", p.col, 1.6f)
        if (p.label !in caught) caught.add(p.label)
        Sound.sfx("good")
        when (kind) {
            "multi" -> {
                val src = balls.firstOrNull { !it.held } ?: balls.firstOrNull() ?: return
                for (da in listOf(-.5f, .5f)) {
                    if (balls.size >= 9) break
                    val ang = atan2(src.vx, if (src.vy != 0f) -src.vy else -1f) + da
                    balls.add(Ball(src.x, src.y, spd() * sin(ang), -spd() * abs(cos(ang))))
                }
            }
            "life" -> lives++
            else -> { lv[kind] = min(3, lv[kind]!! + 1); fx[kind] = min(45f, max(0f, fx[kind]!!) + 12f) }
        }
    }
    fun finish(ms: Long) {
        s.stats["broken"] = broken; s.stats["powers"] = caught.toList()
        scope.launch { delay(ms); if (s.alive) done(300) }
    }
    fun win() {
        alive = false; s.endIcon = "🧱"; s.endTitle = "You broke every brick!"; Sound.sfx("win"); finish(1200)
    }
    fun lose() {
        lives--; s.mistakes++; Sound.buzz(); caps.clear()
        if (lives <= 0) {
            alive = false; s.endIcon = "⭐"; s.endTitle = "Good try!"; s.endNote = "You broke $broken of $total bricks."; finish(900)
        } else { balls = mutableListOf(); newBall(true) }
    }

    override fun step(dt: Float) {
        if (alive) play(dt)
        parts.forEach { it.x += it.vx * dt; it.y += it.vy * dt; it.vy += H * 1.2f * dt; it.life -= dt }
        parts.removeAll { it.life <= 0 }
    }

    private fun play(dt: Float) {
        for (k in listOf("wide", "slow", "sticky")) if (fx[k]!! > 0) { fx[k] = fx[k]!! - dt; if (fx[k]!! <= 0) { fx[k] = 0f; lv[k] = 0 } }
        banner?.let { it.t -= dt; if (it.t <= 0) banner = null }
        padW = pw()
        padX += (padTx - padX) * min(1f, dt * 18)
        padX = clampF(padX, padW / 2, W - padW / 2)
        caps.forEach { c ->
            c.y += H * .28f * dt; c.t += dt
            if (c.y >= padY - 10 && c.y <= padY + padH + 10 && abs(c.x - padX) <= padW / 2 + 14) { c.got = true; power(c.kind) }
        }
        caps.removeAll { it.got || it.y >= H + 20 }
        val sp = spd()
        var bi = 0
        while (bi < balls.size) {
            val ball = balls[bi]; bi++
            if (ball.held) { ball.x = padX + ball.off; ball.y = padY - R - 1; continue }
            val cur = hypot(ball.vx, ball.vy).let { if (it == 0f) 1f else it }; ball.vx *= sp / cur; ball.vy *= sp / cur
            val n = max(1, ceil(sp * dt / (R * .5f)).toInt()); val sdt = dt / n
            for (i in 0 until n) {
                ball.x += ball.vx * sdt; ball.y += ball.vy * sdt
                if (ball.x < R) { ball.x = R; ball.vx = abs(ball.vx) }
                if (ball.x > W - R) { ball.x = W - R; ball.vx = -abs(ball.vx) }
                if (ball.y < R) { ball.y = R; ball.vy = abs(ball.vy) }
                if (ball.vy > 0 && ball.y + R >= padY && ball.y - R <= padY + padH && ball.x >= padX - padW / 2 - R && ball.x <= padX + padW / 2 + R) {
                    if (fx["sticky"]!! > 0) { ball.held = true; ball.off = ball.x - padX; ball.y = padY - R - 1; break }
                    val a = clampF((ball.x - padX) / (padW / 2), -1f, 1f) * 1.05f
                    ball.vx = sp * sin(a); ball.vy = -sp * cos(a); ball.y = padY - R
                    Sound.play("brick-pad", listOf(Tone(196.0, 0.0, .15, .12, .01, 's')), honourSfx = true)
                }
                if (ball.y - R > H) { ball.dead = true; break }
                for (b in bricks) {
                    if (b.hp <= 0) continue
                    val cx = clampF(ball.x, b.x, b.x + b.w); val cy = clampF(ball.y, b.y, b.y + b.h); val dx = ball.x - cx; val dy = ball.y - cy
                    if (dx * dx + dy * dy > R * R) continue
                    if (ball.x >= b.x && ball.x <= b.x + b.w) {
                        if (ball.y < b.y + b.h / 2) { ball.vy = -abs(ball.vy); ball.y = b.y - R } else { ball.vy = abs(ball.vy); ball.y = b.y + b.h + R }
                    } else if (ball.y >= b.y && ball.y <= b.y + b.h) {
                        if (ball.x < b.x + b.w / 2) { ball.vx = -abs(ball.vx); ball.x = b.x - R } else { ball.vx = abs(ball.vx); ball.x = b.x + b.w + R }
                    } else if (abs(dx) > abs(dy)) ball.vx = if (dx < 0) -abs(ball.vx) else abs(ball.vx)
                    else ball.vy = if (dy < 0) -abs(ball.vy) else abs(ball.vy)
                    hit(b); break
                }
                if (!alive) return
            }
        }
        balls.removeAll { it.dead }
        if (balls.isEmpty()) lose()
    }

    override fun draw(g: Ctx) {
        val white = 0xFFFFFFFF.toInt()
        bricks.forEach { b ->
            if (b.hp <= 0) return@forEach
            g.fillRR(b.x, b.y, b.w, b.h, min(8f, b.h * .3f), b.col)
            g.fillRR(b.x + 3, b.y + 3, b.w - 6, b.h * .28f, 3f, white.withA(.25f))
            if (b.max == 2) {
                if (b.hp == 2) g.stroke(g.rr(b.x + 2, b.y + 2, b.w - 4, b.h - 4, 6f), white.withA(.85f), 3f)
                else g.line(floatArrayOf(b.x + b.w * .3f, b.y + 2, b.x + b.w * .45f, b.y + b.h * .55f, b.x + b.w * .62f, b.y + b.h * .35f, b.x + b.w * .75f, b.y + b.h - 2), 0.withA(.45f), 3f)
            }
        }
        parts.forEach { g.alpha = max(0f, it.life / .6f); g.rect(it.x - 3, it.y - 3, 6f, 6f, it.col) }
        g.alpha = 1f
        val cw = max(40f, W * .07f); val ch = max(22f, cw * .5f)
        caps.forEach { c ->
            val p = POWERS[c.kind]!!; val wob = sin(c.t * 6) * 2
            val path = g.rr(c.x - cw / 2, c.y - ch / 2 + wob, cw, ch, ch / 2)
            g.fill(path, p.col); g.stroke(path, white.withA(.85f), 2f)
            g.text(p.sym, c.x, c.y + wob + 1, Math.round(ch * .6f).toFloat(), white, 700, base = 'm')
        }
        val pp = g.rr(padX - padW / 2, padY, padW, padH, padH / 2)
        g.fill(pp, if (fx["wide"]!! > 0) POWERS["wide"]!!.col else padCol)
        if (fx["wide"]!! > 0) g.stroke(g.rr(padX - padW / 2, padY, padW, padH, padH / 2), white.withA(.8f), 2f)
        if (fx["sticky"]!! > 0) g.fillRR(padX - padW / 2, padY - 3, padW, max(5f, padH * .4f), 3f, POWERS["sticky"]!!.col)
        balls.forEach { g.circle(it.x, it.y, R, if (fx["slow"]!! > 0) POWERS["slow"]!!.col else ink) }
        var tx = W - 10
        for ((k, name) in listOf("wide" to "Big", "slow" to "Slow", "sticky" to "Sticky")) {
            if (fx[k]!! <= 0) continue
            val txt = name + (if (lv[k]!! > 1) " x" + lv[k] else "") + " " + ceil(fx[k]!!).toInt()
            val w = g.measure(txt, 14f) + 16
            g.fillRR(tx - w, 8f, w, 22f, 11f, POWERS[k]!!.col)
            g.text(txt, tx - w / 2, 19.5f, 14f, white, 600, base = 'm'); tx -= w + 6
        }
        if (18 + lives * 22 > tx - 4) {
            g.circle(18f, 19f, 7f, muted); g.text("x $lives", 30f, 20f, 15f, muted, 600, Paint.Align.LEFT, 'm')
        } else for (i in 0 until lives) g.circle(18f + i * 22, 19f, 7f, muted)
        banner?.let { b ->
            g.alpha = min(1f, b.t * 1.5f)
            g.text(b.text, W / 2, H * .55f, Math.round(max(24f, min(W, H) * .08f)).toFloat(), b.col, 700)
            g.alpha = 1f
        }
        if (balls.any { it.held } && alive && banner == null)
            g.text("Tap to launch the ball", W / 2, H * .62f, Math.round(max(18f, min(W, H) * .05f)).toFloat(), muted, 600)
    }
}
