package io.github.splinteredapex.littlesparks.games

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.ui.Block
import io.github.splinteredapex.littlesparks.ui.Note
import io.github.splinteredapex.littlesparks.ui.Stage
import io.github.splinteredapex.littlesparks.ui.Svg
import io.github.splinteredapex.littlesparks.ui.T
import io.github.splinteredapex.littlesparks.ui.Txt
import io.github.splinteredapex.littlesparks.ui.body
import io.github.splinteredapex.littlesparks.ui.clampDp
import io.github.splinteredapex.littlesparks.ui.display
import io.github.splinteredapex.littlesparks.ui.pop
import io.github.splinteredapex.littlesparks.ui.shake
import io.github.splinteredapex.littlesparks.ui.tsp
import io.github.splinteredapex.littlesparks.ui.vmin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.floor

private const val ROBOTSVG = """<svg viewBox="0 0 100 100"><rect x="9" y="38" width="12" height="36" rx="5" fill="#2b2f3a"/><rect x="79" y="38" width="12" height="36" rx="5" fill="#2b2f3a"/><rect x="20" y="28" width="60" height="58" rx="12" fill="#e6ecf7" stroke="#8b93a8" stroke-width="3"/><rect x="26" y="10" width="48" height="26" rx="10" fill="#4c97e6" stroke="#2f6fb5" stroke-width="3"/><circle cx="40" cy="22" r="6.5" fill="#fff"/><circle cx="60" cy="22" r="6.5" fill="#fff"/><circle cx="40" cy="20" r="3" fill="#1f2a44"/><circle cx="60" cy="20" r="3" fill="#1f2a44"/><path d="M50 42 l15 17 h-9 v17 h-12 v-17 h-9z" fill="#3ea567"/></svg>"""
private class RCmd(val name: String, val say: String, val col: String, val svg: String)
private val RCMD = mapOf(
    'F' to RCmd("Forward", "forward", "blue", """<svg viewBox="0 0 40 40"><path d="M20 5 L33 21 H25 V35 H15 V21 H7Z" fill="#fff"/></svg>"""),
    'L' to RCmd("Turn left", "turn left", "orange", """<svg viewBox="0 0 40 40"><path d="M30 34 V22 Q30 14 22 14 H15" fill="none" stroke="#fff" stroke-width="6" stroke-linecap="round"/><path d="M17 5 L5 14 L17 23Z" fill="#fff"/></svg>"""),
    'R' to RCmd("Turn right", "turn right", "purple", """<svg viewBox="0 0 40 40"><path d="M10 34 V22 Q10 14 18 14 H25" fill="none" stroke="#fff" stroke-width="6" stroke-linecap="round"/><path d="M23 5 L35 14 L23 23Z" fill="#fff"/></svg>"""),
)
private val RDX = intArrayOf(0, 1, 0, -1)
private val RDY = intArrayOf(-1, 0, 1, 0)

private class Maze(val n: Int, val rock: Set<Int>, val sx: Int, val sy: Int, val sd: Int, val gx: Int, val gy: Int, val bat: Pair<Int, Int>?, var sol: String = "")
private class Sim(var x: Int, var y: Int, var d: Int, var ang: Int, var bat: Boolean) { var ok = true; var at = -1; val trail = mutableListOf<Int>() }

private fun solve(m: Maze): String? {
    val n = m.n; val need = if (m.bat != null) 1 else 0
    fun key(x: Int, y: Int, d: Int, b: Int) = ((y * n + x) * 4 + d) * 2 + b
    data class Q(val x: Int, val y: Int, val d: Int, val b: Int, val p: String)
    val seen = HashSet<Int>(); val q = ArrayList<Q>(); q.add(Q(m.sx, m.sy, m.sd, 0, "")); seen.add(key(m.sx, m.sy, m.sd, 0)); var qi = 0
    while (qi < q.size) {
        val s = q[qi++]
        if (s.x == m.gx && s.y == m.gy && s.b == need) return s.p
        if (s.p.length >= 18) continue
        val nx = s.x + RDX[s.d]; val ny = s.y + RDY[s.d]; val opts = ArrayList<Q>()
        if (nx in 0 until n && ny in 0 until n && (ny * n + nx) !in m.rock) opts.add(Q(nx, ny, s.d, if (m.bat != null && nx == m.bat.first && ny == m.bat.second) 1 else s.b, s.p + "F"))
        opts.add(Q(s.x, s.y, (s.d + 3) % 4, s.b, s.p + "L")); opts.add(Q(s.x, s.y, (s.d + 1) % 4, s.b, s.p + "R"))
        for (o in opts) { val k = key(o.x, o.y, o.d, o.b); if (seen.add(k)) q.add(o) }
    }
    return null
}

private fun maze(level: Int): Maze {
    val n = listOf(0, 4, 4, 5, 5, 6)[level]; val rocksN = listOf(0, 0, 2, 4, 6, 8)[level]; val lo = listOf(0, 2, 4, 5, 7, 9)[level]; val hi = listOf(0, 4, 6, 8, 10, 14)[level]
    val tLo = listOf(0, 0, 1, 2, 2, 2)[level]; val tHi = listOf(0, 1, 2, 3, 5, 7)[level]
    var best: Maze? = null
    repeat(500) {
        val sx = rnd(n); val sy = rnd(n); val sd = rnd(4)
        val cells = (0 until n * n).shuffled().filter { it != sy * n + sx }
        val rock = cells.take(rocksN).toSet()
        val gi = cells[rocksN]
        val bat = if (level >= 5) cells[rocksN + 1].let { it % n to it / n } else null
        val m = Maze(n, rock, sx, sy, sd, gi % n, gi / n, bat)
        val sol = solve(m) ?: return@repeat
        val turns = sol.replace("F", "").length
        if (sol[0] != 'F' && level <= 2) return@repeat
        if ((sol.contains("LL") || sol.contains("RR")) && level <= 3) return@repeat
        m.sol = sol
        if (sol.length in lo..hi && turns in tLo..tHi) return m
        if (best == null && sol.length >= 2 && sol.length <= hi) best = m
    }
    return best ?: Maze(4, emptySet(), 0, 3, 0, 0, 1, null, "FF")
}

object RobotGame : GameDef("robot", "Robot path", "sky") {
    override fun rounds(level: Int) = 3

    override fun lesson(s: Session): Lesson? {
        @Suppress("UNCHECKED_CAST") val a = s.stats["rsteps"] as? List<Int> ?: return null
        if (a.isEmpty()) return null
        val sh = s.num("rshort")
        val l = mutableListOf("You wrote ${a.size} program" + (if (a.size == 1) "" else "s") + " for the robot.", "A program is a list of steps in the right order.", "Your longest program had ${a.max()} steps.")
        if (sh > 0) l.add("You found the shortest way $sh time" + (if (sh == 1) "" else "s") + "!")
        l.add("Left and right are the robot’s left and right, not yours.")
        return Lesson(l)
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal; val level = s.level
        val m = remember { maze(level) }; val n = m.n
        val stepMode = level <= 2; val preview = level <= 2
        val scope = rememberCoroutineScope()
        val prog = remember { mutableStateListOf<Char>() }
        var ran by remember { mutableIntStateOf(0) }
        var busy by remember { mutableStateOf(false) }
        var fails by remember { mutableIntStateOf(0) }
        var msg by remember { mutableStateOf("") }
        var badAt by remember { mutableIntStateOf(-1) }
        var badShake by remember { mutableIntStateOf(0) }
        var nowAt by remember { mutableIntStateOf(-1) }
        var won by remember { mutableStateOf(false) }
        var hint by remember { mutableStateOf<Set<Int>>(emptySet()) }
        // where the robot is drawn: cell position (may be part way, for a bump) and angle
        var botX by remember { mutableStateOf(m.sx.toFloat()) }; var botY by remember { mutableStateOf(m.sy.toFloat()) }; var bang by remember { mutableStateOf(m.sd * 90f) }
        var batGot by remember { mutableStateOf(false) }
        val st = remember { Sim(m.sx, m.sy, m.sd, m.sd * 90, false) }

        LaunchedEffect(Unit) {
            s.setPrompt(if (m.bat != null) "Pick up the battery, then get to the star!" else "Get the robot to the star!",
                (if (m.bat != null) "Pick up the battery, then get the robot to the star." else "Get the robot to the star.") + (if (s.i > 0) "" else " Line up the steps, then press go."))
        }
        fun sim(list: List<Char>): Sim {
            val s2 = Sim(m.sx, m.sy, m.sd, m.sd * 90, false)
            for ((j, c) in list.withIndex()) {
                when (c) {
                    'L' -> { s2.d = (s2.d + 3) % 4; s2.ang -= 90 }
                    'R' -> { s2.d = (s2.d + 1) % 4; s2.ang += 90 }
                    else -> {
                        val nx = s2.x + RDX[s2.d]; val ny = s2.y + RDY[s2.d]
                        if (nx < 0 || ny < 0 || nx >= n || ny >= n || (ny * n + nx) in m.rock) { s2.ok = false; s2.at = j; break }
                        s2.x = nx; s2.y = ny; s2.trail.add(ny * n + nx)
                        if (m.bat != null && nx == m.bat.first && ny == m.bat.second) s2.bat = true
                    }
                }
            }
            return s2
        }
        fun put() { botX = st.x.toFloat(); botY = st.y.toFloat(); bang = st.ang.toFloat() }
        fun placeBot() { val s2 = sim(prog.take(ran)); st.x = s2.x; st.y = s2.y; st.d = s2.d; st.ang = s2.ang; st.bat = s2.bat; put(); batGot = s2.bat }
        fun cut(j: Int) { while (prog.size > j) prog.removeAt(prog.size - 1); if (ran > j) { ran = j; placeBot() }; msg = ""; badAt = -1 }
        fun later(ms: Long, f: () -> Unit) { scope.launch { delay(ms); if (s.alive) f() } }
        fun fail(text: String, bad: Int = -1) {
            s.mistakes++; fails++; msg = text; Speech.say(text, true)
            later(1300) {
                if (!stepMode) { ran = 0; placeBot() }
                busy = false; badAt = bad; if (bad >= 0) badShake++
                if (fails >= 3) hint = sim(m.sol.toList()).trail.toSet()
            }
        }
        fun keepGoing(text: String) { msg = text; Speech.say(text, true); later(500) { busy = false } }
        fun finish(bat: Boolean) {
            if (st.x == m.gx && st.y == m.gy && (m.bat == null || bat)) {
                val N = prog.size; val shortest = N <= m.sol.length
                @Suppress("UNCHECKED_CAST") val rs = (s.stats["rsteps"] as? MutableList<Int>) ?: mutableListOf<Int>().also { s.stats["rsteps"] = it }
                rs.add(N); if (shortest) s.stats["rshort"] = s.num("rshort") + 1
                won = true; Sound.sfx("good")
                val line = "You did it in $N step" + (if (N == 1) "" else "s") + "!" + (if (shortest) " That is the shortest way." else "")
                msg = line; Speech.say(line)
                s.addFact("Program ${s.i + 1}: " + prog.joinToString(", ") { RCMD[it]!!.say } + ".")
                done(2600); return
            }
            if (stepMode) { keepGoing(if (st.x == m.gx && st.y == m.gy) "The robot needs the battery first." else "Good! What comes next?"); return }
            if (st.x == m.gx && st.y == m.gy) fail("The robot needs the battery first.") else fail("The robot stopped before the star. Try again.")
        }
        fun run() {
            if (busy || !s.alive) return
            if (prog.size <= ran) { msg = if (prog.isNotEmpty()) "Add some more steps first." else "Add some steps first."; Sound.sfx("soft"); return }
            busy = true; hint = emptySet(); msg = ""; badAt = -1
            if (!stepMode) { ran = 0; placeBot() }
            var j = ran; var bat = st.bat
            fun step() {
                nowAt = -1
                if (j >= prog.size) { ran = prog.size; finish(bat); return }
                val c = prog[j]; nowAt = j
                when (c) {
                    'L' -> { st.d = (st.d + 3) % 4; st.ang -= 90; Sound.sfx("tick") }
                    'R' -> { st.d = (st.d + 1) % 4; st.ang += 90; Sound.sfx("tick") }
                    else -> {
                        val nx = st.x + RDX[st.d]; val ny = st.y + RDY[st.d]; val inside = nx in 0 until n && ny in 0 until n
                        if (!inside || (ny * n + nx) in m.rock) {
                            botX = st.x + RDX[st.d] * .28f; botY = st.y + RDY[st.d] * .28f
                            Sound.buzz(); nowAt = -1
                            val jj = j
                            if (stepMode) {
                                ran = jj
                                later(260) { put(); while (prog.size > jj) prog.removeAt(prog.size - 1); fail("Bump! That way is blocked by " + (if (inside) "a tree" else "the wall") + ". Try a different step.") }
                                return
                            }
                            later(260) { put(); fail("Bump! Step ${jj + 1} hit " + (if (inside) "a tree" else "the wall") + ". Tap that step to change it.", jj) }
                            return
                        }
                        st.x = nx; st.y = ny; Sound.ping(minOf(7, j % 8))
                        if (m.bat != null && nx == m.bat.first && ny == m.bat.second && !bat) { bat = true; st.bat = true; batGot = true }
                    }
                }
                put(); j++; ran = maxOf(ran, if (stepMode) j else 0); later(470) { step() }
            }
            later(250) { step() }
        }

        // ---- drawing ----
        val ghost = if (preview && prog.size > ran && !busy) sim(prog) else null
        val ghostShow = ghost != null && !(ghost.x == st.x && ghost.y == st.y && ghost.d == st.d)
        val trail = ghost?.trail?.toSet() ?: emptySet()
        val did = if (busy) (if (stepMode) ran else maxOf(0, nowAt)) else ran

        Stage(top = true, gap = 10.dp) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val W = maxWidth - 20.dp; val H = maxHeight - 8.dp
                val land = W > H * 1.2f
                val sideW = if (land) null else minOf(W, 560.dp)
                val sideEst = 300.dp
                var B = if (land) minOf(H, W * .5f) else minOf(W, H - sideEst - 12.dp)
                B = (floor(maxOf(170.dp, B).value / n) * n).dp
                val cell = B / n
                val board = @Composable {
                    Box(Modifier.size(B).border(3.dp, pal.c("sky"), RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp))) {
                        for (i in 0 until n * n) {
                            val x = i % n; val y = i / n
                            Box(Modifier.offset(cell * x, cell * y).size(cell).background(if ((x + y) % 2 == 1) Color(0xFFCFE2BD) else Color(0xFFDFECCF))
                                .then(if (i in hint) Modifier.border(4.dp, Color(0xFFFFD94A)) else Modifier)
                                .drawBehind {
                                    if (x == m.sx && y == m.sy) drawCircle(Color(0x591F2A44), size.minDimension * .38f, style = Stroke(3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
                                    if (i in trail) drawCircle(Color(0xBF4C97E6), size.minDimension * .11f)
                                }, contentAlignment = Alignment.Center) {
                                val fs = (cell * .62f).tsp()
                                if (i in m.rock) Txt("🌳", body(fs))
                                if (x == m.gx && y == m.gy) Box(Modifier.pop(if (won) 1 else 0)) { Txt("⭐", body(fs)) }
                                if (m.bat != null && x == m.bat.first && y == m.bat.second) Txt("🔋", body(fs), Modifier.alpha(if (batGot) .15f else 1f))
                            }
                        }
                        val gx by animateFloatAsState(ghost?.x?.toFloat() ?: botX, tween(200), label = "gx")
                        val gy by animateFloatAsState(ghost?.y?.toFloat() ?: botY, tween(200), label = "gy")
                        val ga by animateFloatAsState(ghost?.ang?.toFloat() ?: bang, tween(200), label = "ga")
                        val gal by animateFloatAsState(if (ghostShow) .45f else 0f, tween(200), label = "gal")
                        Svg(ROBOTSVG, Modifier.size(cell).graphicsLayer { translationX = gx * cell.toPx(); translationY = gy * cell.toPx(); rotationZ = ga; alpha = gal }.padding(cell * .07f))
                        val ax by animateFloatAsState(botX, tween(380), label = "botX")
                        val ay by animateFloatAsState(botY, tween(380), label = "by")
                        val aa by animateFloatAsState(bang, tween(380), label = "ba")
                        Svg(ROBOTSVG, Modifier.size(cell).graphicsLayer { translationX = ax * cell.toPx(); translationY = ay * cell.toPx(); rotationZ = aa }.padding(cell * .07f))
                    }
                }
                val side = @Composable { mod: Modifier ->
                    Column(mod, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val cs = clampDp(34.dp, vmin(9.6f), 58.dp)
                        FlowRow(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(pal.paper).padding(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            prog.forEachIndexed { j, k ->
                                val now = busy && j == nowAt; val bad = j == badAt
                                Box(Modifier.size(cs).graphicsLayer { val sc = if (now) 1.14f else 1f; scaleX = sc; scaleY = sc }.shake(if (bad) badShake else 0, 2)
                                    .then(if (now) Modifier.border(4.dp, Color.White, RoundedCornerShape(9.dp)) else if (bad) Modifier.border(4.dp, pal.c("red"), RoundedCornerShape(9.dp)) else Modifier)
                                    .clip(RoundedCornerShape(9.dp)).background(pal.c(RCMD[k]!!.col)).alpha(if (j < did && !now) 1f else 1f)
                                    .then(if (!busy) Modifier.onDown { Sound.sfx("tick"); cut(j) } else Modifier).padding(5.dp)) {
                                    Svg(RCMD[k]!!.svg, Modifier.fillMaxSize())
                                }
                            }
                            Box(Modifier.size(cs).drawBehind {
                                drawRoundRect(Color(0x73A7AEC2), cornerRadius = androidx.compose.ui.geometry.CornerRadius(9.dp.toPx()), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
                            })
                        }
                        Note(msg, lines = 1.3f)
                        Row(Modifier.fillMaxWidth().alpha(if (busy) .45f else 1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (k in listOf('L', 'F', 'R')) {
                                val c = RCMD[k]!!
                                Block(Modifier.weight(1f), color = pal.c(c.col), edge = pal.d(c.col), depth = 7.dp, enabled = !busy, onClick = { if (!busy && s.alive) { prog.add(k); Sound.sfx("tick"); msg = ""; badAt = -1 } }) {
                                    Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        val isz = clampDp(34.dp, vmin(10f), 70.dp)
                                        Svg(c.svg, Modifier.size(isz))
                                        Txt(c.name, display(clampDp(14.dp, vmin(3.4f), 24.dp).tsp(), color = Color.White), maxLines = 1)
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth().alpha(if (busy) .45f else 1f), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            val fs = clampDp(20.dp, vmin(4.6f), 28.dp)
                            Block(Modifier.heightIn(min = 56.dp), enabled = !busy, onClick = { if (!busy && prog.isNotEmpty()) { cut(prog.size - 1); Sound.sfx("tick") } }) {
                                Txt("⌫", display(fs.tsp()), Modifier.padding(horizontal = 22.dp, vertical = 12.dp))
                            }
                            Block(Modifier.heightIn(min = 56.dp), color = pal.c("green"), edge = pal.d("green"), enabled = !busy, onClick = { run() }) {
                                Txt("Go ▶", display(fs.tsp(), color = Color.White), Modifier.padding(horizontal = 34.dp, vertical = 12.dp))
                            }
                        }
                    }
                }
                if (land) Row(horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    board(); side(Modifier.width(minOf(W - B - 20.dp, 600.dp)))
                } else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    board(); side(Modifier.width(sideW!!))
                }
            }
        }
    }
}
