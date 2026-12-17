package io.github.splinteredapex.littlesparks.games

import android.graphics.Paint
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.ui.Stage
import io.github.splinteredapex.littlesparks.ui.T
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object CapyGame : GameDef("capy", "Capy stack", "brown") {
    override fun lesson(s: Session): Lesson {
        val n = s.num("stacked")
        return Lesson(listOf("You stacked $n orange" + (if (n == 1) "" else "s") + ".", "Capybara fact: " + Store.nextOf(Data.CAPYFACTS, "capyfact")))
    }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal
        val scope = rememberCoroutineScope()
        val world = remember { CapyWorld(s, pal.dark, scope, done) }
        LaunchedEffect(Unit) { s.setPrompt("Tap to drop an orange on the capybara. Stack ${world.goal}!", "Tap to drop an orange on the capybara. Can you stack ${world.goal}?") }
        Stage(top = true) { Arena(s, world, Modifier.weight(1f).fillMaxWidth()) }
    }
}

private class CapyWorld(val s: Session, val dark: Boolean, val scope: CoroutineScope, val done: (Long) -> Unit) : World() {
    class Orange(var x: Float, var y: Float)
    class Drop(val x: Float, var y: Float, var vy: Float)
    class Fall(var x: Float, var y: Float, val vx: Float, var vy: Float, var a: Float)
    class Steam(val x: Float, var y: Float, var a: Float, var r: Float)

    val level = s.level
    val goal = listOf(0, 5, 6, 8, 10, 12)[level]
    var tries = 5
    val tol = listOf(0f, 1.7f, 1.55f, 1.4f, 1.25f, 1.1f)[level]
    val swing = listOf(0f, .7f, .85f, 1.0f, 1.15f, 1.3f)[level]
    var R = 10f; var HW = 60f; var headTop = 0f; var waterY = 0f; var camY = 0f; var t = 0f; var hx = 0f
    val stack = mutableListOf<Orange>()
    var drop: Drop? = null
    val falls = mutableListOf<Fall>()
    val steam = mutableListOf<Steam>()
    var state = "play"; var happy = false; var wob = 0f

    override fun layout(oldW: Float, oldH: Float) {
        R = min(W, H) * listOf(0f, .062f, .058f, .054f, .05f, .046f)[level]; HW = R * 3.4f
        waterY = H * .86f; headTop = waterY - HW * 1.15f
        if (oldW > 0) stack.forEach { it.x = W / 2 + (it.x - oldW / 2) * (W / oldW) }
    }
    fun topY() = if (stack.isNotEmpty()) stack.last().y - R * 1.84f else headTop - R * .9f
    fun topX() = if (stack.isNotEmpty()) stack.last().x else W / 2
    override fun down(x: Float, y: Float) {
        if (state != "play" || drop != null) return
        drop = Drop(hx, camY + H * .2f, 0f); Sound.sfx("tick")
    }
    fun end(win: Boolean) {
        state = "done"; s.stats["stacked"] = stack.size
        if (win) { happy = true; s.endIcon = "🍊"; s.endTitle = "The capybara is so happy!"; Sound.sfx("win") }
        else { s.endIcon = "⭐"; s.endTitle = "Good try!"; s.endNote = "You stacked ${stack.size} of $goal oranges." }
        scope.launch { delay(if (win) 2200 else 1200); if (s.alive) done(300) }
    }

    override fun step(dt: Float) {
        t += dt
        hx = W / 2 + W * .26f * sin(t * swing)
        val want = min(0f, topY() - H * .5f); camY += (want - camY) * min(1f, dt * 3)
        drop?.let { d ->
            d.vy += H * 2.4f * dt; d.y += d.vy * dt
            val ty = topY()
            if (d.y >= ty) {
                val lim = if (stack.isNotEmpty()) R * tol else HW * .42f * max(.7f, tol)
                if (abs(d.x - topX()) <= lim) {
                    stack.add(Orange(topX() + (d.x - topX()) * .4f, ty)); wob = .25f
                    Sound.ping(min(7, stack.size - 1)); Speech.say(stack.size.toString())
                    if (stack.size >= goal) end(true)
                } else {
                    falls.add(Fall(d.x, d.y, (if (d.x < topX()) -1 else 1) * W * .25f, -H * .25f, 0f))
                    tries--; s.mistakes++; Sound.buzz()
                    if (tries <= 0) end(false)
                }
                drop = null
            }
        }
        falls.forEach { it.vy += H * 2.4f * dt; it.x += it.vx * dt; it.y += it.vy * dt; it.a += dt * 6 }
        falls.removeAll { it.y >= camY + H + R * 2 }
        if (wob > 0) wob -= dt
        if (rndF() < dt * 2) steam.add(Steam(W / 2 + (if (rndF() < .5f) -1 else 1) * W * (.18f + rndF() * .3f), waterY + H * .04f, .4f, R * (.4f + rndF() * .4f)))
        steam.forEach { it.y -= H * .06f * dt; it.a -= dt * .25f; it.r += dt * R * .3f }
        steam.removeAll { it.a <= 0 }
    }

    fun orange(g: Ctx, x: Float, y: Float, a: Float = 0f, r: Float = R) {
        g.save(); g.translate(x, y); if (a != 0f) g.rotate(Math.toDegrees(a.toDouble()).toFloat())
        g.circle(0f, 0f, r, 0xFFF39A2B.toInt())
        g.ellipse(-r * .35f, -r * .35f, r * .28f, r * .16f, -.6f, 0xFFFFFFFF.toInt().withA(.35f))
        g.ellipse(r * .25f, -r * .92f, r * .32f, r * .14f, -.4f, 0xFF3EA567.toInt())
        g.rect(-r * .06f, -r * 1.08f, r * .12f, r * .22f, 0xFF74501F.toInt())
        g.restore()
    }

    fun capy(g: Ctx, cx: Float, y: Float) {
        val w = HW; val hd = w * 1.02f; val C = 0xFFB98552.toInt(); val D = 0xFF8A5D33.toInt(); val M = 0xFFA06E40.toInt(); val ink = 0xFF3B2614.toInt()
        g.ellipse(cx, y + hd * .95f, w * .86f, w * .52f, 0f, C)
        g.ellipse(cx - w * .36f, y + w * .04f, w * .12f, w * .09f, 0f, D)
        g.ellipse(cx + w * .36f, y + w * .04f, w * .12f, w * .09f, 0f, D)
        g.fillRR(cx - w / 2, y, w, hd, w * .36f, C)
        g.fillRR(cx - w * .36f, y + hd * .48f, w * .72f, hd * .46f, w * .24f, M)
        g.ellipse(cx - w * .12f, y + hd * .6f, w * .06f, w * .035f, 0f, ink)
        g.ellipse(cx + w * .12f, y + hd * .6f, w * .06f, w * .035f, 0f, ink)
        val lw = max(2f, w * .025f)
        g.stroke(g.path { moveTo(cx - w * .08f, y + hd * .78f); quadTo(cx, y + hd * .84f, cx + w * .08f, y + hd * .78f) }, ink, lw)
        val ey = y + hd * .3f
        if (happy || state == "play") {
            g.arc(cx - w * .22f, ey, w * .06f, (PI * 1.1).toFloat(), (PI * 1.9).toFloat(), ink, lw)
            g.arc(cx + w * .22f, ey, w * .06f, (PI * 1.1).toFloat(), (PI * 1.9).toFloat(), ink, lw)
        } else {
            g.line(floatArrayOf(cx - w * .28f, ey, cx - w * .16f, ey), ink, lw)
            g.line(floatArrayOf(cx + w * .16f, ey, cx + w * .28f, ey), ink, lw)
        }
        val blush = 0xFFEE6FA0.toInt().withA(.35f)
        g.ellipse(cx - w * .33f, y + hd * .48f, w * .08f, w * .05f, 0f, blush)
        g.ellipse(cx + w * .33f, y + hd * .48f, w * .08f, w * .05f, 0f, blush)
    }

    override fun draw(g: Ctx) {
        if (dark) g.gradient(0f, 0f, W, H, 0xFF1A2140.toInt(), 0xFF3D2F52.toInt()) else g.gradient(0f, 0f, W, H, 0xFFFFE8C9.toInt(), 0xFFFFC9A3.toInt())
        if (dark) for (k in 0 until 18) g.rect((k * 97) % W, ((k * 53) % (H * .5f)) - camY * .2f % H, 2f, 2f, 0xFFF2E9D6.toInt().withA(.6f))
        g.save(); g.translate(0f, -camY)
        g.fill(g.path {
            moveTo(0f, waterY - H * .18f); quadTo(W * .25f, waterY - H * .32f, W * .5f, waterY - H * .2f); quadTo(W * .75f, waterY - H * .1f, W, waterY - H * .24f)
            lineTo(W, waterY + H); lineTo(0f, waterY + H); close()
        }, if (dark) 0xFF2A2238.toInt() else 0xFFE9A58A.toInt())
        val sway = if (wob > 0) sin(wob * 40) * R * .08f else 0f
        capy(g, W / 2, headTop)
        stack.forEachIndexed { i, o -> orange(g, o.x + sway * (i + 1) * .3f, o.y) }
        g.ellipse(W / 2, waterY + H * .08f, W * .62f, H * .13f, 0f, if (dark) 0xFF24A09B.toInt().withA(.82f) else 0xFF22A6A1.toInt().withA(.78f))
        g.ellipse(W / 2 - W * .15f, waterY + H * .02f, W * .12f, H * .012f, 0f, 0xFFFFFFFF.toInt().withA(.25f))
        val stone = if (dark) 0xFF56607A.toInt() else 0xFF9AA7B8.toInt()
        for (s2 in 0 until 11) {
            val a = PI * (s2 / 10.0); val sx = W / 2 - cos(a).toFloat() * W * .62f; val sy = waterY + H * .08f + sin(a).toFloat() * H * .13f * .9f
            g.ellipse(sx, sy, W * .05f, H * .03f, 0f, stone)
        }
        steam.forEach { g.circle(it.x, it.y, it.r, 0xFFFFFFFF.toInt().withA(it.a * .22f)) }
        falls.forEach { orange(g, it.x, it.y, it.a) }
        drop?.let { orange(g, it.x, it.y) }
        g.restore()
        val railY = H * .08f
        g.line(floatArrayOf(W * .12f, railY, W * .88f, railY), if (dark) 0xFFF2E9D6.toInt().withA(.35f) else 0xFF1F2A44.toInt().withA(.35f), 4f)
        if (state == "play") {
            val hc = if (dark) 0xFFA7AEC2.toInt() else 0xFF5D6B85.toInt()
            g.fillRR(hx - R * .7f, railY - R * .35f, R * 1.4f, R * .7f, R * .2f, hc)
            if (drop == null) { g.line(floatArrayOf(hx, railY, hx, H * .2f - R), hc, 2f); orange(g, hx, H * .2f) }
        }
        g.text("${stack.size} / $goal", W - 16, H * .17f + 10, max(22f, min(W, H) * .07f).roundToInt().toFloat(), if (dark) 0xFFF2E9D6.toInt() else 0xFF1F2A44.toInt(), 600, Paint.Align.RIGHT)
        for (i in 0 until tries) orange(g, 22f + i * 26, H * .15f, 0f, 11f)
    }
}
