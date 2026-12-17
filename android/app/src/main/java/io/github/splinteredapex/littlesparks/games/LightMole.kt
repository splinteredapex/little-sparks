package io.github.splinteredapex.littlesparks.games

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.audio.Tone
import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.ui.GoButton
import io.github.splinteredapex.littlesparks.ui.Note
import io.github.splinteredapex.littlesparks.ui.Stage
import io.github.splinteredapex.littlesparks.ui.Svg
import io.github.splinteredapex.littlesparks.ui.T
import io.github.splinteredapex.littlesparks.ui.Txt
import io.github.splinteredapex.littlesparks.ui.body
import io.github.splinteredapex.littlesparks.ui.clampDp
import io.github.splinteredapex.littlesparks.ui.display
import io.github.splinteredapex.littlesparks.ui.tsp
import io.github.splinteredapex.littlesparks.ui.vh
import io.github.splinteredapex.littlesparks.ui.vmin
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

/** 9. Light up: watch, remember, repeat. */
object LightGame : GameDef("lights", "Light up", "orange") {
    private val PADS = listOf("green" to 392.0, "red" to 523.25, "yellow" to 659.25, "blue" to 783.99)
    override fun rounds(level: Int) = listOf(0, 4, 5, 5, 6, 7)[level]

    private fun padTone(i: Int, dur: Double) = Sound.play("pad-$i-${(dur * 1000).toInt()}", listOf(Tone(PADS[i].second, 0.0, dur, .34, .015, 't', .7)))

    @Suppress("UNCHECKED_CAST")
    private fun seq(s: Session) = s.stats.getOrPut("seq") { mutableListOf<Int>() } as MutableList<Int>

    override fun lesson(s: Session): Lesson {
        val sq = seq(s); val L = sq.size
        return Lesson(listOfNotNull("You remembered $L lights in a row!", if (L > 0) "The last one went: " + sq.joinToString(", ") { PADS[it].first } + "." else null,
            "Tip: saying the colours out loud helps you remember them."))
    }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal
        val level = s.level
        val ms = listOf(0, 720, 640, 560, 480, 420)[level].toLong()
        val sq = remember {
            val q = seq(s)
            fun add() { var n: Int; var k = 0; do { n = rnd(4) } while (q.size >= 2 && n == q[q.size - 1] && n == q[q.size - 2] && ++k < 9); q.add(n) }
            if (q.isEmpty()) repeat(listOf(0, 1, 1, 2, 3, 4)[level]) { add() } else add()
            q.toList()
        }
        val lit = remember { mutableStateListOf(false, false, false, false) }
        var msg by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(true) }
        var pos by remember { mutableIntStateOf(0) }
        val scope = rememberCoroutineScope()
        fun light(k: Int, dur: Long) { lit[k] = true; padTone(k, dur / 1000.0); scope.launch { delay(dur); lit[k] = false } }
        fun show() {
            busy = true; pos = 0; msg = "Watch..."
            scope.launch {
                for (n in sq) { if (!s.alive) return@launch; light(n, (ms * .72).toLong()); delay(ms) }
                if (s.alive) { busy = false; msg = "Your turn" }
            }
        }
        LaunchedEffect(Unit) {
            if (s.round == 0) s.setPrompt("Watch the lights, then copy them") else s.prompt = "${sq.size} lights. Watch carefully!"
            delay(if (s.round == 0) 2400 else 900)
            if (s.alive) show()
        }
        val sz = minOf(vmin(32f), 220.dp); val big = sz; val small = 22.dp
        val shapes = listOf(RoundedCornerShape(big, small, small, small), RoundedCornerShape(small, big, small, small), RoundedCornerShape(small, small, small, big), RoundedCornerShape(small, small, big, small))
        Stage {
            Column(verticalArrangement = Arrangement.spacedBy(minOf(vmin(4f), 26.dp))) {
                for (r in 0 until 2) Row(horizontalArrangement = Arrangement.spacedBy(minOf(vmin(4f), 26.dp))) {
                    for (c in 0 until 2) {
                        val k = r * 2 + c
                        val on = lit[k]
                        Box(Modifier.size(sz).graphicsLayer { scaleX = if (on) 1.05f else 1f; scaleY = if (on) 1.05f else 1f; alpha = if (on) 1f else .5f }
                            .shadow(0.dp, shapes[k]).clip(shapes[k]).background(if (on) lighten(pal.c(PADS[k].first)) else pal.c(PADS[k].first))
                            .onDown {
                                if (!s.alive || busy) return@onDown
                                light(k, 260)
                                if (k == sq[pos]) {
                                    pos++
                                    if (pos == sq.size) { busy = true; msg = "Brilliant!"; Sound.sfx("good"); done(1200) }
                                } else {
                                    // a slip ends this go: show the right order once, saying the colours, then move on
                                    busy = true; s.mistakes++; Sound.buzz(); msg = "Not quite. It went like this..."
                                    scope.launch {
                                        delay(1100); if (!s.alive) return@launch
                                        Speech.say("Not quite. It went " + sq.joinToString(", ") { PADS[it].first } + ".")
                                        for (n in sq) { if (!s.alive) return@launch; light(n, (ms * 1.1).toLong()); delay((ms * 1.5).toLong()) }
                                        msg = "Tip: say the colours out loud."
                                        done(1800)
                                    }
                                }
                            })
                    }
                }
            }
            Note(msg)
        }
    }

    private fun lighten(c: Color) = Color((c.red * 1.3f).coerceAtMost(1f), (c.green * 1.3f).coerceAtMost(1f), (c.blue * 1.3f).coerceAtMost(1f))
}

/** Mole and hedgehog drawings. */
object MoleArt {
    fun svg(kind: String, hit: Boolean = false): String {
        if (kind == "hog") return """<svg viewBox="0 0 100 100"><polygon points="50,4 58,18 70,8 72,24 86,18 82,34 96,34 88,48 98,58 84,62 90,76 50,90 10,76 16,62 2,58 12,48 4,34 18,34 14,18 28,24 30,8 42,18" fill="#5f3b25"/><ellipse cx="50" cy="62" rx="30" ry="28" fill="#f3dfc0"/><circle cx="40" cy="54" r="4.5" fill="#2b2b33"/><circle cx="60" cy="54" r="4.5" fill="#2b2b33"/><circle cx="41.5" cy="52.5" r="1.5" fill="#fff"/><circle cx="61.5" cy="52.5" r="1.5" fill="#fff"/><ellipse cx="50" cy="68" rx="6" ry="4.5" fill="#2b2b33"/><path d="M43 76 Q50 81 57 76" fill="none" stroke="#2b2b33" stroke-width="2.5" stroke-linecap="round"/><ellipse cx="34" cy="66" rx="5" ry="3" fill="#f2879b" opacity=".6"/><ellipse cx="66" cy="66" rx="5" ry="3" fill="#f2879b" opacity=".6"/></svg>"""
        val eyes = if (hit) """<g fill="none" stroke="#2b2b33" stroke-width="3" stroke-linecap="round"><path d="M33 39 l10 10 M43 39 l-10 10 M57 39 l10 10 M67 39 l-10 10"/></g>"""
            else """<g><circle cx="38" cy="44" r="5" fill="#2b2b33"/><circle cx="62" cy="44" r="5" fill="#2b2b33"/><circle cx="39.6" cy="42.4" r="1.8" fill="#fff"/><circle cx="63.6" cy="42.4" r="1.8" fill="#fff"/></g>"""
        return """<svg viewBox="0 0 100 100"><ellipse cx="50" cy="66" rx="36" ry="40" fill="#8a5a3c"/><ellipse cx="50" cy="62" rx="24" ry="20" fill="#c49a72"/>$eyes<ellipse cx="50" cy="58" rx="10" ry="7" fill="#f2879b"/><ellipse cx="47" cy="56" rx="3" ry="1.6" fill="#fff" opacity=".7"/><path d="M44 68 Q50 73 56 68" fill="none" stroke="#2b2b33" stroke-width="2.5" stroke-linecap="round"/><g stroke="#5f3b25" stroke-width="1.6" stroke-linecap="round"><path d="M36 60 L20 56 M36 63 L20 64 M64 60 L80 56 M64 63 L80 64"/></g><ellipse cx="26" cy="84" rx="12" ry="8" fill="#f2b5a8"/><ellipse cx="74" cy="84" rx="12" ry="8" fill="#f2b5a8"/><g stroke="#c98778" stroke-width="1.6"><path d="M21 80 v6 M26 79 v7 M31 80 v6 M69 80 v6 M74 79 v7 M79 80 v6"/></g></svg>"""
    }
}

/** 10. Mole pop: reaction, 30 seconds, best score kept per level. */
object MoleGame : GameDef("moles", "Mole pop", "lime") {
    private class Hole { var up by mutableStateOf(false); var hit by mutableStateOf(false); var kind by mutableStateOf("mole"); var job: Job? = null; var pow by mutableIntStateOf(0) }

    override fun lesson(s: Session): Lesson? {
        val sc = s.num("score"); if (sc == 0) return null
        return Lesson(listOf("You popped $sc moles.", io.github.splinteredapex.littlesparks.ui.placeValueText(sc)), sc)
    }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal; val scr = T.scr
        val level = s.level; val DUR = 30_000L
        val upT = listOf(0, 1700, 1400, 1150, 950, 800)[level]; val gap = listOf(0, 1000, 850, 700, 580, 480)[level]
        val maxUp = listOf(0, 1, 2, 2, 3, 3)[level]; val hogP = listOf(0.0, 0.0, 0.0, .2, .25, .3)[level]
        val best = remember { Store.best("best", level) }
        var score by remember { mutableIntStateOf(0) }
        var running by remember { mutableStateOf(false) }
        var started by remember { mutableStateOf(false) }
        var left by remember { mutableFloatStateOf(1f) }
        val holes = remember { List(9) { Hole() } }
        val scope = rememberCoroutineScope()
        val jobs = remember { mutableListOf<Job>() }
        DisposableEffect(Unit) { onDispose { jobs.forEach { it.cancel() } } }
        LaunchedEffect(Unit) { s.setPrompt(if (hogP > 0) "Tap the moles. Leave the hedgehogs alone!" else "Tap the moles as fast as you can!") }
        fun later(ms: Long, f: () -> Unit): Job = scope.launch { delay(ms); if (s.alive) f() }.also { jobs.add(it) }
        fun down(h: Hole) { h.up = false; h.hit = false }
        fun spawn() {
            if (!running) return
            if (holes.count { it.up } < maxUp) {
                val h = holes.filter { !it.up }.pick()
                h.kind = if (Random.nextDouble() < hogP) "hog" else "mole"; h.up = true; h.hit = false
                h.job?.cancel(); h.job = later((upT * (.85 + Random.nextDouble() * .3)).toLong()) { down(h) }
            }
            later((gap * (.7 + Random.nextDouble() * .6)).toLong()) { spawn() }
        }
        fun finish() {
            running = false; jobs.forEach { it.cancel() }; holes.forEach { down(it) }
            s.stats["score"] = score
            val nb = score > best
            if (nb) { Store.setBest("best", level, score); Store.save() }
            s.endIcon = if (nb) "🏆" else "⭐"
            s.endTitle = if (nb) "New best score: $score!" else "You scored $score!"
            s.endNote = if (nb) (if (best > 0) "Your old best was $best." else "That is your first best score.") else "Your best is $best. Can you beat it?"
            s.prompt = "Time is up!"; Sound.sfx("win"); done(1400)
        }
        fun begin() {
            if (running || started) return
            running = true; started = true; s.prompt = "Go!"; Sound.sfx("tick")
            val endAt = System.currentTimeMillis() + DUR
            later(400) { spawn() }
            jobs.add(scope.launch {
                while (isActive && s.alive && running) {
                    val l = maxOf(0L, endAt - System.currentTimeMillis()); left = l / DUR.toFloat()
                    if (l <= 0) { finish(); break }
                    delay(100)
                }
            })
        }
        fun whack(h: Hole) {
            if (!running || !h.up || h.hit) return
            h.hit = true; h.job?.cancel()
            if (h.kind == "mole") { score++; Sound.ping(minOf(7, score % 8)) } else { score = maxOf(0, score - 1); s.mistakes++; Sound.buzz() }
            h.pow++
            h.job = later(320) { down(h) }
        }
        val land = scr.land
        val hsz = if (land) minOf(170.dp, (vh(100f) - 230.dp) / 3) else minOf(vmin(24f), 170.dp, (vh(100f) - 330.dp) / 3)
        val barColor = if (left < .2f) pal.c("red") else pal.c("green")
        val scoreTxt = @Composable { Txt("$score", display(clampDp(28.dp, vmin(6f), 48.dp).tsp(), FontWeight.SemiBold), Modifier.widthIn(min = 56.dp)) }
        val bestTxt = @Composable { Txt(if (best > 0) "Best $best" else "No best yet", body(clampDp(15.dp, vmin(3f), 22.dp).tsp(), color = pal.muted), maxLines = 1) }
        val field = @Composable {
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.clip(RoundedCornerShape(28.dp)).background(pal.grass).padding(minOf(vmin(3f), 20.dp))) {
                    Column(verticalArrangement = Arrangement.spacedBy(minOf(vmin(2.5f), 18.dp))) {
                        for (r in 0 until 3) Row(horizontalArrangement = Arrangement.spacedBy(minOf(vmin(2.5f), 18.dp))) {
                            for (c in 0 until 3) HoleView(holes[r * 3 + c], hsz) { whack(holes[r * 3 + c]) }
                        }
                    }
                }
                if (!started) GoButton("Start") { begin() }
            }
        }
        if (land) Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(vmin(5f), Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                scoreTxt()
                Box(Modifier.width(20.dp).height(minOf(vh(42f), 280.dp)).clip(RoundedCornerShape(10.dp)).background(pal.cell)) {
                    Box(Modifier.fillMaxWidth().fillMaxHeight(left).align(Alignment.BottomCenter).background(barColor))
                }
                bestTxt()
            }
            field()
        } else Stage(top = true) {
            Row(Modifier.widthIn(max = minOf(vmin(92f), 640.dp)).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                scoreTxt()
                Box(Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(9.dp)).background(pal.cell)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(left).background(barColor))
                }
                bestTxt()
            }
            field()
        }
    }

    @Composable
    private fun HoleView(h: Hole, sz: Dp, onHit: () -> Unit) {
        val y = remember { Animatable(1.05f) }
        LaunchedEffect(h.up, h.hit) {
            when {
                h.hit -> y.animateTo(.32f, tween(80))
                h.up -> y.animateTo(.06f, tween(120, easing = FastOutSlowInEasing))
                else -> y.animateTo(1.05f, tween(120))
            }
        }
        val pow = remember { Animatable(0f) }
        LaunchedEffect(h.pow) { if (h.pow > 0) { pow.snapTo(0f); pow.animateTo(1f, tween(700, easing = LinearEasing)) } }
        Box(Modifier.size(sz).onDown(onHit)) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val hh = size.height
                drawOval(Color(0xff1d130d), Offset(w * .06f, hh * (1 - .10f - .24f)), Size(w * .88f, hh * .24f))
            }
            // the window the mole pops up through
            Box(Modifier.padding(start = sz * .14f, end = sz * .14f, bottom = sz * .22f).fillMaxSize().clip(RoundedCornerShape(0.dp))) {
                Svg(MoleArt.svg(h.kind, h.hit && h.kind == "mole"), Modifier.fillMaxSize().graphicsLayer {
                    translationY = size.height * y.value; if (h.hit) { scaleY = .85f }
                })
            }
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val hh = size.height
                // lip: the bottom half of an oval
                drawArc(Color(0xff7a4a2a), 0f, 180f, true, Offset(w * .06f, hh * (1 - .10f - .12f) - hh * .12f), Size(w * .88f, hh * .24f))
            }
            if (pow.value in 0.01f..0.99f) {
                val p = pow.value
                Txt(if (h.kind == "hog") "Ouch!" else "+1", display(minOf(vmin(6f), 38.dp).tsp(), FontWeight.SemiBold, if (h.kind == "hog") T.pal.c("red") else T.pal.c("yellow")),
                    Modifier.align(Alignment.TopCenter).graphicsLayer {
                        translationY = (10f - 36f * p) * density
                        alpha = if (p < .25f) p / .25f else 1f - (p - .25f) / .75f
                    })
            }
        }
    }
}
