package io.github.splinteredapex.littlesparks.games

import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Picture
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.caverock.androidsvg.SVG
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.ui.Pal
import io.github.splinteredapex.littlesparks.ui.Stage
import io.github.splinteredapex.littlesparks.ui.T
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private class JigLevel(val c: Int, val r: Int, val pics: List<String>, val ghost: Float)
private val JIGLEVEL = listOf(
    JigLevel(0, 0, emptyList(), 0f),
    JigLevel(2, 2, listOf("tree", "snowman"), .3f), JigLevel(3, 2, listOf("snowman", "santa"), .26f), JigLevel(3, 3, listOf("santa", "cottage"), .2f),
    JigLevel(4, 3, listOf("cottage", "fireside"), .12f), JigLevel(4, 4, listOf("fireside", "village"), 0f),
)

object JigsawGame : GameDef("jigsaw", "Christmas jigsaw", "red") {
    override fun lesson(s: Session): Lesson? {
        val n = s.num("pieces"); if (n == 0) return null
        val t = s.num("turns")
        val l = mutableListOf("You fitted $n pieces together.", "${s.num("rows")} rows of ${s.num("cols")} make $n pieces.")
        if (t > 0) l.add("You turned the pieces $t time" + (if (t == 1) "" else "s") + " to make them fit.")
        l.add("Tip: start with the corners and the edges.")
        return Lesson(l)
    }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal
        val scope = rememberCoroutineScope()
        val world = remember { JigWorld(s, pal, scope, done) }
        LaunchedEffect(Unit) { s.setPrompt(if (world.turnOn) "Drag each piece into the picture. Tap a piece to turn it." else "Drag each piece into the picture.") }
        Stage(top = true) { Arena(s, world, Modifier.weight(1f).fillMaxWidth(), plain = true) }
    }
}

private class JigWorld(val s: Session, val pal: Pal, val scope: CoroutineScope, val done: (Long) -> Unit) : World() {
    class Piece(val i: Int, val r: Int, val c: Int, var rot: Int, val slot: Int) {
        var ang = 0f; var done = false
        var x = 0f; var y = 0f; var k = 1f          // where it should be
        var dx = 0f; var dy = 0f; var dk = 1f; var da = 0f  // where it is drawn (glides toward x, y, k, ang)
        var glide = false; var wig = 0f
        lateinit var path: Path
    }
    class Drag(val p: Piece, val sx: Float, val sy: Float, val ox: Float, val oy: Float) { var moved = false }

    val level = s.level
    val cfg = JIGLEVEL[level]; val C = cfg.c; val R = cfg.r; val N = C * R
    val turnOn = level >= 2
    val pw = 400f / C; val hh = 400f / R; val K = min(pw, hh) * .2f; val MG = K * 1.15f
    val pic: Picture
    val pieces = mutableListOf<Piece>()
    var placed = 0; var turns = 0
    var sc = 1f; var bx = 0f; var by = 0f; var B = 0f; var ks = 1f
    var tx = 0f; var ty = 0f; var tw = 0f; var th = 0f
    val slots = mutableListOf<Pair<Float, Float>>()
    var drag: Drag? = null
    var msg = ""; var lastSay = 0L
    var finished = false; var fade = 0f
    val outlines = Path()

    init {
        val kq = Store.bump("jig")
        val name = cfg.pics[kq % cfg.pics.size]
        pic = runCatching { SVG.getFromString(JigData.PICS[name]).renderToPicture(400, 400) }.getOrElse { Picture() }
        val vs = List(R) { List(C) { if (rndF() < .5f) 1 else -1 } }
        val hs = List(R) { List(C) { if (rndF() < .5f) 1 else -1 } }
        fun edge(p: Path, ax: Float, ay: Float, bx: Float, by: Float, s: Int) {
            if (s == 0) { p.lineTo(bx, by); return }
            val L = hypot(bx - ax, by - ay); val tx = (bx - ax) / L; val ty = (by - ay) / L; val nx = ty; val ny = -tx; val m = L / 2
            fun px(u: Float, v: Float) = ax + tx * u + nx * v * s
            fun py(u: Float, v: Float) = ay + ty * u + ny * v * s
            p.lineTo(px(m - .38f * K, 0f), py(m - .38f * K, 0f))
            p.cubicTo(px(m - .22f * K, .1f * K), py(m - .22f * K, .1f * K), px(m - .9f * K, .95f * K), py(m - .9f * K, .95f * K), px(m, K), py(m, K))
            p.cubicTo(px(m + .9f * K, .95f * K), py(m + .9f * K, .95f * K), px(m + .22f * K, .1f * K), py(m + .22f * K, .1f * K), px(m + .38f * K, 0f), py(m + .38f * K, 0f))
            p.lineTo(bx, by)
        }
        fun piecePath(r: Int, c: Int): Path {
            val x0 = c * pw; val y0 = r * hh; val x1 = x0 + pw; val y1 = y0 + hh
            return Path().apply {
                moveTo(x0, y0)
                edge(this, x0, y0, x1, y0, if (r > 0) -hs[r - 1][c] else 0)
                edge(this, x1, y0, x1, y1, if (c < C - 1) vs[r][c] else 0)
                edge(this, x1, y1, x0, y1, if (r < R - 1) hs[r][c] else 0)
                edge(this, x0, y1, x0, y0, if (c > 0) -vs[r][c - 1] else 0)
                close()
            }
        }
        val order = (0 until N).shuffled()
        for (r in 0 until R) for (c in 0 until C) {
            val i = r * C + c
            val p = Piece(i, r, c, if (turnOn) rnd(4) else 0, order.indexOf(i))
            if (turnOn && N <= 4 && p.rot == 0 && i == 0) p.rot = 1
            p.ang = p.rot * 90f; p.da = p.ang
            p.path = piecePath(r, c); outlines.addPath(p.path)
            pieces.add(p)
        }
    }

    fun cellXY(p: Piece) = (bx + (p.c + .5f) * pw * sc) to (by + (p.r + .5f) * hh * sc)
    fun home(p: Piece) { val sl = slots[p.slot]; p.x = sl.first; p.y = sl.second; p.k = ks }

    override fun layout(oldW: Float, oldH: Float) {
        val land = W > H * 1.15f
        if (land) { B = floor(min(H, W * .56f)); bx = 0f; by = (H - B) / 2; tx = B + 14; ty = 0f; tw = W - B - 14; th = H }
        else { B = floor(min(W, H * .56f)); bx = (W - B) / 2; by = 0f; tx = 0f; ty = B + 14; tw = W; th = H - B - 14 }
        sc = B / 400f
        var best = 1; var bs = 0f
        for (cc in 1..N) { val rr = ceil(N / cc.toFloat()).toInt(); val sz = min(tw / cc, (th - 6) / rr); if (sz > bs) { bs = sz; best = cc } }
        val rr = ceil(N / best.toFloat()).toInt(); val big = max(pw, hh) * sc * 1.28f
        ks = min(1f, bs * .94f / big)
        slots.clear()
        for (q in 0 until N) slots.add((tx + (tw / best) * ((q % best) + .5f)) to (ty + ((th - 6) / rr) * (q / best + .5f)))
        pieces.forEach { p ->
            if (p.done) { val xy = cellXY(p); p.x = xy.first; p.y = xy.second; p.k = 1f } else home(p)
            p.dx = p.x; p.dy = p.y; p.dk = p.k; p.da = p.ang; p.glide = false
        }
    }

    /** The topmost piece under a point, or null. */
    fun pieceAt(x: Float, y: Float): Piece? {
        val order = pieces.filter { it.done } + pieces.filter { !it.done }
        for (p in order.reversed()) {
            if (p.done) continue
            val ddx = x - p.dx; val ddy = y - p.dy
            val a = Math.toRadians(-p.da.toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val lx = (ddx * ca - ddy * sa) / (p.dk * sc); val ly = (ddx * sa + ddy * ca) / (p.dk * sc)
            if (kotlin.math.abs(lx) <= pw / 2 + K * .6f && kotlin.math.abs(ly) <= hh / 2 + K * .6f) return p
        }
        return null
    }

    override fun down(x: Float, y: Float) {
        if (!s.alive || drag != null || placed == N) return
        val p = pieceAt(x, y) ?: return
        drag = Drag(p, x, y, p.x - x, p.y - y)
        pieces.remove(p); pieces.add(p) // on top
    }
    override fun move(x: Float, y: Float) {
        val d = drag ?: return
        if (!d.moved && hypot(x - d.sx, y - d.sy) > 9) { d.moved = true; d.p.k = 1f; d.p.glide = false; msg = "" }
        if (d.moved) { d.p.x = x + d.ox * .4f; d.p.y = y + d.oy * .4f - B * .03f; d.p.dx = d.p.x; d.p.dy = d.p.y; d.p.dk = d.p.k }
    }
    override fun up(x: Float, y: Float) {
        val d = drag ?: return; drag = null
        val p = d.p
        if (!d.moved) { turn(p); return }
        val xy = cellXY(p)
        val near = hypot(p.x - xy.first, p.y - xy.second) < min(pw, hh) * sc * .62f
        val onBoard = p.x > bx && p.x < bx + B && p.y > by && p.y < by + B
        if (near && p.rot == 0) { place(p); return }
        p.glide = true; home(p)
        if (near) { Sound.sfx("soft"); say2("Nearly! Tap the piece to turn it round.") }
        else if (onBoard) { s.mistakes++; Sound.sfx("soft"); say2("Not there. Try another place.") }
    }
    fun say2(t: String) { msg = t; if (System.currentTimeMillis() - lastSay > 9000) { lastSay = System.currentTimeMillis(); Speech.say(t, true) } }
    fun turn(p: Piece) {
        if (!turnOn) { p.wig = .3f; return }
        p.rot = (p.rot + 1) % 4; p.ang += 90; turns++; Sound.sfx("tick"); p.glide = true
    }
    fun place(p: Piece) {
        val xy = cellXY(p); p.done = true; p.x = xy.first; p.y = xy.second; p.k = 1f; p.ang = (p.ang / 360f).roundToInt() * 360f; p.glide = true
        pieces.remove(p); pieces.add(0, p)
        placed++; Sound.ping(min(7, placed % 8)); msg = ""
        if (placed == N) {
            s.stats["pieces"] = N; s.stats["rows"] = R; s.stats["cols"] = C; s.stats["turns"] = turns
            s.endIcon = "🧩"; s.endTitle = "You finished the jigsaw!"
            scope.launch {
                delay(450); if (!s.alive) return@launch
                finished = true; Sound.sfx("win"); s.prompt = "You finished the jigsaw!"
                done(2800)
            }
        }
    }

    override fun step(dt: Float) {
        val f = min(1f, dt * 14)
        for (p in pieces) {
            if (p.glide) { p.dx += (p.x - p.dx) * f; p.dy += (p.y - p.dy) * f; p.dk += (p.k - p.dk) * f; p.da += (p.ang - p.da) * f }
            else { p.dx = p.x; p.dy = p.y; p.dk = p.k; p.da = p.ang }
            if (p.wig > 0) p.wig = max(0f, p.wig - dt)
        }
        if (finished && fade < 1) fade = min(1f, fade + dt / .6f)
    }

    private val pnt = Paint(Paint.ANTI_ALIAS_FLAG)
    private fun stroke(col: Int, width: Float, dash: Boolean = false): Paint {
        pnt.reset(); pnt.isAntiAlias = true; pnt.style = Paint.Style.STROKE; pnt.color = col; pnt.strokeWidth = width; pnt.strokeJoin = Paint.Join.ROUND
        if (dash) pnt.pathEffect = DashPathEffect(floatArrayOf(6f, 5f), 0f)
        return pnt
    }

    override fun draw(g: Ctx) {
        val cv = g.c
        // tray
        g.stroke(g.rr(tx + 1, ty + 1, tw - 2, th - 2, 14f), 0xFFA7AEC2.toInt().withA(.35f), 2f)
        // board
        if (finished) {
            val glow = 0xFFFFD94A.toInt()
            for (i in 3 downTo 1) g.stroke(g.rr(bx - 4 - i * 4, by - 4 - i * 4, B + 8 + i * 8, B + 8 + i * 8, 12f + i * 4), glow.withA(.12f * fade), 8f)
            g.fillRR(bx - 4, by - 4, B + 8, B + 8, 12f, glow)
        } else g.fillRR(bx - 3, by - 3, B + 6, B + 6, 11f, pal.c("sky").argb())
        cv.save()
        cv.clipPath(g.rr(bx, by, B, B, 8f))
        g.rect(bx, by, B, B, pal.paper.argb())
        cv.translate(bx, by); cv.scale(sc, sc)
        g.rect(0f, 0f, 400f, 400f, 0xFF0B1230.toInt().withA(.5f))
        if (cfg.ghost > 0) { cv.saveLayerAlpha(0f, 0f, 400f, 400f, (cfg.ghost * 255).toInt()); cv.drawPicture(pic); cv.restore() }
        cv.drawPath(outlines, stroke(0xFFFFFFFF.toInt().withA(.5f), 2f, true))
        if (fade > 0) { cv.saveLayerAlpha(0f, 0f, 400f, 400f, (fade * 255).toInt()); cv.drawPicture(pic); cv.restore() }
        cv.restore()
        // pieces
        val pieceAlpha = 1f - fade
        if (pieceAlpha > 0) for (p in pieces) {
            val dragging = drag?.p == p && drag?.moved == true
            cv.save()
            val wig = if (p.wig > 0) sin(p.wig * 60) * 4 else 0f
            cv.translate(p.dx + wig, p.dy); cv.rotate(p.da); cv.scale(p.dk * sc, p.dk * sc)
            cv.translate(-(p.c + .5f) * pw, -(p.r + .5f) * hh)
            if (pieceAlpha < 1) cv.saveLayerAlpha(p.c * pw - MG, p.r * hh - MG, (p.c + 1) * pw + MG, (p.r + 1) * hh + MG, (pieceAlpha * 255).toInt())
            if (dragging) {
                cv.save(); cv.translate(0f, 8f / (p.dk * sc)); pnt.reset(); pnt.isAntiAlias = true; pnt.color = 0xFF000000.toInt().withA(.3f); cv.drawPath(p.path, pnt); cv.restore()
            }
            cv.save(); cv.clipPath(p.path); cv.drawPicture(pic); cv.restore()
            val ol = if (p.done) .3f else 1f
            cv.drawPath(p.path, stroke(0xFF0B1230.toInt().withA(.55f * ol), 5f))
            cv.drawPath(p.path, stroke(0xFFFFFFFF.toInt().withA(ol), 2f))
            if (pieceAlpha < 1) cv.restore()
            cv.restore()
        }
        if (msg.isNotEmpty()) g.text(msg, tx + tw / 2, ty + th - 10, 17f, pal.muted.argb(), 500)
    }
}
