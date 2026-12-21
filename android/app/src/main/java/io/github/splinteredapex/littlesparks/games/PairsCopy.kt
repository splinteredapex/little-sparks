package io.github.splinteredapex.littlesparks.games

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.ui.Block
import io.github.splinteredapex.littlesparks.ui.COL
import io.github.splinteredapex.littlesparks.ui.Stage
import io.github.splinteredapex.littlesparks.ui.Svg
import io.github.splinteredapex.littlesparks.ui.T
import io.github.splinteredapex.littlesparks.ui.Txt
import io.github.splinteredapex.littlesparks.ui.body
import io.github.splinteredapex.littlesparks.ui.clampDp
import io.github.splinteredapex.littlesparks.ui.display
import io.github.splinteredapex.littlesparks.ui.pop
import io.github.splinteredapex.littlesparks.ui.tap
import io.github.splinteredapex.littlesparks.ui.tsp
import io.github.splinteredapex.littlesparks.ui.vmin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.floor

/** 5. Pairs: five kinds of matching. */
object PairsGame : GameDef("pairs", "Pairs", "purple") {
    private val MODES = mapOf(1 to listOf("pics"), 2 to listOf("pics", "dots"), 3 to listOf("pics", "words", "dots"), 4 to listOf("case", "words", "dots"), 5 to listOf("sums", "case", "words"))
    private val PROMPT = mapOf("pics" to "Find the pairs", "dots" to "Match each number to its dots", "words" to "Match each picture to its word", "case" to "Match big letters to small letters", "sums" to "Match each sum to its answer")
    val NUMWORD = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve")

    class Card(val k: String, val t: String = "", val z: Float, val say: String? = null, val fact: String? = null, val dots: Int = 0) {
        var up by mutableStateOf(false)
        var gone by mutableStateOf(false)
    }

    fun dotsSvg(n: Int): String {
        val r = if (n <= 6) 12.0 else if (n <= 9) 10.5 else 9.0
        return "<svg viewBox=\"0 0 100 100\">" + Data.DICE.getValue(n).joinToString("") { "<circle fill=\"#f6b93b\" stroke=\"#1f2a44\" stroke-width=\"2.5\" cx=\"${it[0]}\" cy=\"${it[1]}\" r=\"$r\"/>" } + "</svg>"
    }

    private fun deck(level: Int, mode: String): List<Card> {
        val np = listOf(0, 3, 6, 8, 10, 10)[level]
        val d = mutableListOf<Card>()
        when (mode) {
            "pics" -> Data.FACES.sample(np).forEach { f -> val nm = Data.FACENAME.getValue(f); d.add(Card(f, f, .56f, nm, "$f $nm")); d.add(Card(f, f, .56f)) }
            "dots" -> for (n in 1..minOf(np, 8)) { d.add(Card("$n", "$n", .5f, NUMWORD[n], "$n is ${NUMWORD[n]}.")); d.add(Card("$n", z = .2f, dots = n)) }
            "words" -> (if (level >= 5) Data.W4 else Data.W3).sample(np).forEach { w -> d.add(Card(w[0], w[1], .5f, w[0], "${w[1]} ${w[0]}")); d.add(Card(w[0], w[0], if (w[0].length > 3) .24f else .3f)) }
            "case" -> "abdeghmnqrt".map { it.toString() }.sample(np).forEach { l -> d.add(Card(l, l.uppercase(), .6f, l, "${l.uppercase()} $l")); d.add(Card(l, l, .6f)) }
            else -> listOf(3, 4, 5, 6, 7, 8, 9, 10, 11, 12).sample(np).forEach { n -> val a = between(1, n - 1); d.add(Card("$n", "$a+${n - a}", .3f, "$a plus ${n - a} is $n", "$a + ${n - a} = $n")); d.add(Card("$n", "$n", .5f)) }
        }
        return d.shuffled()
    }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal; val scr = T.scr
        val mode = remember { Store.nextOf(MODES.getValue(s.level), "pairs${s.level}") }
        val cards = remember { deck(s.level, mode) }
        val info = remember { cards.filter { it.fact != null }.associateBy { it.k } }
        val n = cards.size; val pairs = n / 2
        var cols = 2; var cs = 0f
        for (c2 in 2..n) {
            if (n % c2 != 0) continue
            val r2 = n / c2
            val sz = floor(minOf((scr.w.value - 40 - (c2 - 1) * 12) / c2, (scr.h.value - 210 - (r2 - 1) * 12) / r2 - 6, 150f))
            if (sz > cs) { cs = sz; cols = c2 }
        }
        val scope = rememberCoroutineScope()
        val open = remember { mutableListOf<Card>() }
        var found by remember { mutableIntStateOf(0) }
        var miss by remember { mutableIntStateOf(0) }
        var busy by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { s.setPrompt(PROMPT.getValue(mode)) }
        Stage {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (r in 0 until n / cols) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (c in 0 until cols) {
                        val card = cards[r * cols + c]
                        val bg = when { card.gone -> pal.goodBg; card.up -> pal.paper; else -> pal.c("purple") }
                        val edge = when { card.gone -> pal.c("green"); card.up -> pal.edge; else -> pal.d("purple") }
                        Block(Modifier.size(cs.dp).pop(card.gone), color = bg, edge = edge, radius = 16.dp, depth = 6.dp, enabled = !card.gone, onClick = {
                            if (!s.alive || busy || card.up) return@Block
                            card.up = true; Sound.sfx("tick"); open.add(card)
                            if (open.size < 2) return@Block
                            val x = open[0]; val y = open[1]; open.clear()
                            if (x.k == y.k) {
                                x.gone = true; y.gone = true; found++; Sound.sfx("good")
                                info[x.k]?.let { m -> Speech.say(m.say!!); s.addFact(m.fact) }
                                if (found == pairs) { if (miss > pairs * 2) s.mistakes += 2; done(1600) }
                            } else {
                                miss++; busy = true
                                scope.launch { delay(1000); x.up = false; y.up = false; busy = false }
                            }
                        }) {
                            if (card.up || card.gone) {
                                if (card.dots > 0) Svg(dotsSvg(card.dots), Modifier.fillMaxSize(.86f))
                                else Txt(card.t, body((cs * card.z).dp.tsp(), FontWeight.Bold).copy(lineHeight = (cs * card.z).dp.tsp()), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 6. Copy it */
object CopyGame : GameDef("copy", "Copy it", "pink") {
    private class Cfg(val n: Int, val p: Int, val lo: Int, val hi: Int, val mirror: Boolean = false)
    private val CFG = mapOf(1 to Cfg(3, 1, 4, 5), 2 to Cfg(4, 1, 6, 8), 3 to Cfg(4, 2, 7, 9), 4 to Cfg(5, 3, 10, 13), 5 to Cfg(5, 2, 9, 12))
    /** Expert's last picture is a small, simple mirror; everything else is a straight copy. */
    private val MIRROR = Cfg(3, 1, 3, 4, true)
    override fun rounds(level: Int) = 3

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal; val scr = T.scr
        val cfg = if (s.level >= 5 && s.round == rounds(s.level) - 1) MIRROR else CFG.getValue(s.level); val n = cfg.n
        val paints = listOf("blue", "red", "yellow").take(cfg.p)
        val many = paints.size > 1
        // fit two pictures side by side, or one above the other on an upright screen
        val W = scr.w.value - 24; val H = scr.h.value - 160
        val landP = many && W > H * 1.3f
        val side = minOf((W - 70 - (if (landP) 96 else 0)) / (2 * n) - 5, (H - (if (many && !landP) 84 else 0) - 44) / n - 7)
        val stackd = minOf((W - 30) / n - 7, (H - (if (many) 84 else 0) - 110) / (2 * n) - 7)
        // a mirror always sits side by side: left and right swap, like a real mirror
        val stacked = !cfg.mirror && stackd > side
        val cell = floor(minOf(if (stacked) stackd else side, 74f)).dp
        val flipV = cfg.mirror && stacked
        fun mirrorOf(k: Int): Int { val r = k / n; val c = k % n; return if (flipV) (n - 1 - r) * n + c else r * n + (n - 1 - c) }
        val count = remember { between(cfg.lo, cfg.hi) }
        val pics = remember {
            var shown = IntArray(n * n); var want = IntArray(n * n)
            for (tries in 0 until 30) {
                shown = IntArray(n * n)
                (0 until n * n).toList().sample(count).forEach { shown[it] = 1 + rnd(paints.size) }
                want = IntArray(n * n) { if (cfg.mirror) shown[mirrorOf(it)] else shown[it] }
                if (!cfg.mirror || !want.contentEquals(shown)) break
            }
            shown to want
        }
        val (shown, want) = pics
        val mine = remember { mutableStateListOf<Int>().apply { repeat(n * n) { add(0) } } }
        var sel by remember { mutableIntStateOf(1) }
        var taps by remember { mutableIntStateOf(0) }
        var locked by remember { mutableStateOf(false) }
        var ghost by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { s.setPrompt(if (cfg.mirror) "Make the mirror picture. Left and right swap over!" else "Copy the picture") }
        fun fill(v: Int): Color? = if (v > 0) COL.getValue(paints[v - 1]) else null

        @Composable fun Grid(vals: List<Int>, mineGrid: Boolean, finished: Boolean) {
            Box(Modifier.pop(finished)) {
                Block(Modifier, edge = if (finished) pal.c("green") else pal.edge, radius = 20.dp) {
                    Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (r in 0 until n) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            for (c in 0 until n) {
                                val k = r * n + c
                                Box(Modifier.size(cell).clip(RoundedCornerShape(9.dp)).background(fill(vals[k]) ?: pal.cell)
                                    .then(if (mineGrid && ghost && vals[k] != want[k] && want[k] > 0) Modifier.border(3.dp, fill(want[k])!!.copy(alpha = .7f), RoundedCornerShape(9.dp)) else Modifier)
                                    .then(if (mineGrid) Modifier.tap {
                                        if (!s.alive || locked) return@tap
                                        mine[k] = if (mine[k] == sel) 0 else sel; taps++; Sound.sfx("tick")
                                        // copied it straight, or stuck: show faint squares where the mirror picture goes
                                        if (cfg.mirror && !ghost && ((0 until n * n).all { mine[it] == shown[it] } || taps > count * 2)) {
                                            ghost = true; Speech.say("Nearly! In a mirror, left and right swap over. Fill the faint squares.", true)
                                        }
                                        if ((0 until n * n).all { mine[it] == want[it] }) {
                                            locked = true; Sound.sfx("good")
                                            if (taps > count * 2) s.mistakes++
                                            val cnt = linkedMapOf<String, Int>()
                                            want.forEach { v -> if (v > 0) cnt[paints[v - 1]] = (cnt[paints[v - 1]] ?: 0) + 1 }
                                            s.addFact("Picture ${s.i + 1}: " + cnt.entries.joinToString(", ") { "${it.value} ${it.key}" } + " square" + (if (count > 1) "s" else "") + ".")
                                            if (cfg.mirror) s.addFact(if (flipV) "In this mirror picture, top and bottom swap over." else "In a mirror picture, left and right swap over.")
                                            done(1300)
                                        }
                                    } else Modifier))
                            }
                        }
                    }
                }
            }
        }
        @Composable fun Box1(vals: List<Int>, cap: String, mineGrid: Boolean) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Grid(vals, mineGrid, mineGrid && locked)
                Txt(cap, display(clampDp(16.dp, vmin(3.2f), 24.dp).tsp(), color = pal.muted))
            }
        }
        @Composable fun Paints(col: Boolean) {
            val content = @Composable {
                paints.forEachIndexed { idx, p ->
                    val on = sel == idx + 1; val ring = if (on) 5.dp else 3.dp
                    Box(Modifier.size(64.dp + ring * 2).tap { sel = idx + 1 }.clip(CircleShape).background(if (on) pal.ink else pal.line).padding(ring)
                        .clip(CircleShape).background(pal.paper).padding(5.dp).clip(CircleShape).background(COL.getValue(p)))
                }
            }
            if (col) Column(Modifier.padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { content() }
            else Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { content() }
        }
        Stage {
            val pictures = @Composable {
                Box1(shown.toList(), "Look", false)
                if (cfg.mirror) MirrorLine(stacked, cell * n)
                Box1(mine, "Your turn", true)
            }
            if (stacked) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) { pictures() }
            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (cfg.mirror) vmin(2f) else vmin(4f))) {
                pictures(); if (many && landP) Paints(true)
            }
            if (many && !(landP && !stacked)) Paints(false)
        }
    }

    @Composable
    private fun MirrorLine(flat: Boolean, len: Dp) {
        val c = T.pal.muted
        Box((if (flat) Modifier.width(len + 40.dp).height(5.dp) else Modifier.width(5.dp).height(len + 40.dp)).drawBehind {
            val w = 5.dp.toPx()
            if (flat) drawLine(c, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
            else drawLine(c, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        })
    }
}

@Suppress("unused") private val keep = listOf(Modifier.fillMaxWidth(), Modifier.fillMaxHeight())
