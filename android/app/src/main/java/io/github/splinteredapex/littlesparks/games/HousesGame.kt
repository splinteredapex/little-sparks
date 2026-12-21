package io.github.splinteredapex.littlesparks.games

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.ui.GoButton
import io.github.splinteredapex.littlesparks.ui.Note
import io.github.splinteredapex.littlesparks.ui.Stage
import io.github.splinteredapex.littlesparks.ui.T
import io.github.splinteredapex.littlesparks.ui.Txt
import io.github.splinteredapex.littlesparks.ui.body
import io.github.splinteredapex.littlesparks.ui.clampDp
import io.github.splinteredapex.littlesparks.ui.display
import io.github.splinteredapex.littlesparks.ui.growIn
import io.github.splinteredapex.littlesparks.ui.pulse
import io.github.splinteredapex.littlesparks.ui.shake
import io.github.splinteredapex.littlesparks.ui.tap
import io.github.splinteredapex.littlesparks.ui.tsp
import io.github.splinteredapex.littlesparks.ui.vmin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Animal houses: a row of coloured houses and a few animals. Picture clues ("the cat lives next to
 * the dog", "the frog is not in the blue house") point to exactly one answer, and she works it out.
 * Every puzzle is checked by the computer to have one answer only, and every clue is needed.
 */
object HousesGame : GameDef("houses", "Animal houses", "purple") {
    override fun rounds(level: Int) = 3

    private val ANIMALS = listOf("🐱" to "cat", "🐶" to "dog", "🐰" to "rabbit", "🐸" to "frog", "🦊" to "fox", "🐻" to "bear", "🐷" to "pig", "🐵" to "monkey", "🦉" to "owl", "🐔" to "hen")
    private val HOUSECOLS = listOf("red", "yellow", "green", "blue")

    /** One clue. [ok] checks it against where each animal lives (animal index -> house index). */
    private class Clue(val kind: Char, val a: Int, val b: Int) {
        fun ok(p: IntArray, n: Int): Boolean = when (kind) {
            'I' -> p[a] == b
            'N' -> p[a] != b
            'X' -> abs(p[a] - p[b]) == 1
            'F' -> abs(p[a] - p[b]) != 1
            'L' -> p[a] < p[b]
            'E' -> p[a] == 0 || p[a] == n - 1
            else -> true
        }
        /** Weaker clues come first, so the puzzle has to be reasoned out rather than read off. */
        val weight get() = when (kind) { 'N' -> 0; 'X' -> 1; 'F' -> 2; 'L' -> 2; 'E' -> 3; else -> 5 }
    }

    private class Puz(val n: Int, val who: List<Pair<String, String>>, val cols: List<String>, val sol: IntArray, val clues: List<Clue>)

    private fun perms(n: Int): List<IntArray> {
        val out = mutableListOf<IntArray>()
        fun go(cur: MutableList<Int>) {
            if (cur.size == n) { out.add(cur.toIntArray()); return }
            for (i in 0 until n) if (i !in cur) { cur.add(i); go(cur); cur.removeAt(cur.size - 1) }
        }
        go(mutableListOf()); return out
    }

    private fun make(level: Int): Puz {
        val n = if (level <= 2) 3 else 4
        val kinds = when (level) { 1 -> "IN"; 2 -> "NXI"; 3 -> "NXEI"; 4 -> "NXLEF"; else -> "NXLFE" }
        val maxClues = listOf(0, 3, 3, 4, 5, 5)[level]
        val all = perms(n)
        repeat(200) {
            val sol = all.random()
            val cands = mutableListOf<Clue>()
            for (a in 0 until n) {
                for (h in 0 until n) { if ('I' in kinds && sol[a] == h) cands.add(Clue('I', a, h)); if ('N' in kinds && sol[a] != h) cands.add(Clue('N', a, h)) }
                if ('E' in kinds && (sol[a] == 0 || sol[a] == n - 1)) cands.add(Clue('E', a, 0))
                for (b in 0 until n) if (a != b) {
                    if ('X' in kinds && a < b && abs(sol[a] - sol[b]) == 1) cands.add(Clue('X', a, b))
                    if ('F' in kinds && a < b && abs(sol[a] - sol[b]) != 1) cands.add(Clue('F', a, b))
                    if ('L' in kinds && sol[a] < sol[b]) cands.add(Clue('L', a, b))
                }
            }
            // the easiest level leads with one "lives in" clue, so there's a firm place to start
            val order = cands.shuffled().sortedBy { (if (level == 1 && it.kind == 'I') -1 else it.weight) + kotlin.random.Random.nextFloat() * 2.5f }
            val used = mutableListOf<Clue>()
            var left = all
            for (c in order) {
                val nx = left.filter { c.ok(it, n) }
                if (nx.size < left.size) { used.add(c); left = nx }
                if (left.size == 1) break
            }
            if (left.size != 1) return@repeat
            // drop any clue that isn't needed
            for (c in used.shuffled()) {
                val rest = used - c
                if (all.count { p -> rest.all { it.ok(p, n) } } == 1) used.remove(c)
            }
            if (used.size > maxClues || used.size < 2) return@repeat
            // at most one "lives in" clue, so it never gives too much away
            if (used.count { it.kind == 'I' } > 1) return@repeat
            return Puz(n, ANIMALS.sample(n), HOUSECOLS.shuffled().take(n), sol, used.sortedBy { if (it.kind == 'I') 0 else 1 })
        }
        // a safe fallback: direct clues
        val sol = all.random()
        return Puz(n, ANIMALS.sample(n), HOUSECOLS.shuffled().take(n), sol, (0 until n - 1).map { Clue('I', it, sol[it]) })
    }

    private fun Puz.say(c: Clue): String {
        val a = who[c.a].second
        return when (c.kind) {
            'I' -> "The $a lives in the ${cols[c.b]} house."
            'N' -> "The $a does not live in the ${cols[c.b]} house."
            'X' -> "The $a lives next door to the ${who[c.b].second}."
            'F' -> "The $a does not live next door to the ${who[c.b].second}."
            'L' -> "The $a lives somewhere to the left of the ${who[c.b].second}."
            'E' -> "The $a lives in a house at one of the ends."
            else -> ""
        }
    }

    override fun lesson(s: Session): Lesson = Lesson(listOf(
        "Each clue rules some houses out. Put together, only one answer fits.",
        "Tip: start with the clue that tells you the most, then see what's left.",
    ))

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal; val scr = T.scr
        val p = remember { make(s.level) }
        val n = p.n
        // where each animal is: house index, or -1 in the tray
        val at = remember { mutableStateListOf<Int>().apply { repeat(n) { add(-1) } } }
        var sel by remember { mutableIntStateOf(-1) }
        var busy by remember { mutableStateOf(false) }
        var msg by remember { mutableStateOf("") }
        val bad = remember { mutableStateListOf<Int>() }
        var solved by remember { mutableStateOf(false) }
        var shake by remember { mutableIntStateOf(0) }
        val scope = rememberCoroutineScope()

        LaunchedEffect(Unit) {
            val intro = if (s.round == 0) "Put each animal in the right house. Use the clues! " else "New street! "
            s.setPrompt("Who lives where? Use the clues.", intro + p.clues.joinToString(" ") { p.say(it) })
        }
        fun place(h: Int) {
            if (busy || sel < 0) return
            val other = at.indexOfFirst { it == h }
            if (other >= 0 && other != sel) at[other] = at[sel].let { if (it >= 0) it else -1 }
            at[sel] = h; sel = -1; Sound.sfx("tick"); msg = ""; bad.clear()
        }
        fun check() {
            if (busy || at.any { it < 0 }) return
            busy = true
            val pos = at.toIntArray()
            val wrong = p.clues.indices.filter { !p.clues[it].ok(pos, n) }
            if (wrong.isEmpty()) {
                solved = true; Sound.sfx("good"); msg = "Everyone is home!"
                s.setPrompt("You worked it out!")
                s.addFact(p.who.indices.joinToString(", ") { "${p.who[it].first} ${p.cols[p.sol[it]]}" })
                done(2400)
            } else {
                // one go only: show which clue doesn't fit, then the answer, and say why
                s.mistakes++; Sound.sfx("soft"); shake++
                bad.addAll(wrong)
                val c = p.clues[wrong[0]]
                msg = "That clue isn't true yet."
                Speech.say("Not quite. Look at this clue. ${p.say(c)}")
                scope.launch {
                    delay(3200); if (!s.alive) return@launch
                    for (i in 0 until n) at[i] = p.sol[i]
                    bad.clear(); solved = true
                    msg = "Here's where everyone lives."
                    s.setPrompt("Here's the answer.", "Here's where everyone lives. Every clue is true now.")
                    done(4200)
                }
            }
        }

        val land = scr.land
        val hs = if (land) minOf(scr.w * .5f / n - 14.dp, scr.h * .3f, 150.dp) else minOf((scr.w - 40.dp) / n - 12.dp, scr.h * .19f, 150.dp)
        val emo = hs * .42f
        val clueBox = @Composable {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                p.clues.forEachIndexed { i, c ->
                    val isBad = i in bad
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (isBad) pal.badBg else if (solved) pal.goodBg else pal.paper)
                        .border(2.dp, if (isBad) pal.c("red") else pal.edge, RoundedCornerShape(14.dp))
                        .tap { Speech.say(p.say(c), true) }.padding(horizontal = 12.dp, vertical = 6.dp).shake(if (isBad) shake else 0),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ClueIcon(p, c, clampDp(26.dp, vmin(6f), 40.dp))
                        Txt(p.say(c), body(clampDp(13.dp, vmin(3f), 19.dp).tsp()), Modifier.weight(1f), align = TextAlign.Start)
                    }
                }
            }
        }
        val street = @Composable {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                for (h in 0 until n) {
                    val who = at.indexOfFirst { it == h }
                    Box(Modifier.size(hs, hs * 1.05f).pulse(sel >= 0 && who < 0 && !busy).tap(!busy) {
                        if (sel >= 0) place(h) else if (who >= 0) { sel = who; at[who] = -1; Sound.sfx("tick") }
                    }, contentAlignment = Alignment.BottomCenter) {
                        House(pal.c(p.cols[h]), pal.d(p.cols[h]), Modifier.fillMaxSize())
                        if (who >= 0) Box(Modifier.padding(bottom = hs * .1f).growIn(true), contentAlignment = Alignment.Center) {
                            Txt(p.who[who].first, body(emo.tsp()).copy(lineHeight = (emo * 1.1f).tsp()), maxLines = 1)
                        }
                    }
                }
            }
        }
        val tray = @Composable {
            Row(Modifier.heightIn(min = emo * 1.6f), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                for (a in 0 until n) {
                    val home = at[a] >= 0
                    Box(Modifier.size(emo * 1.6f).alpha(if (home) 0f else 1f).clip(RoundedCornerShape(16.dp))
                        .background(if (sel == a) pal.selBg else pal.paper).border(if (sel == a) 3.dp else 2.dp, if (sel == a) pal.c("blue") else pal.edge, RoundedCornerShape(16.dp))
                        .tap(!home && !busy) { sel = if (sel == a) -1 else a; Sound.sfx("tick"); Speech.say(p.who[a].second) },
                        contentAlignment = Alignment.Center) {
                        Txt(p.who[a].first, body(emo.tsp()).copy(lineHeight = (emo * 1.1f).tsp()), maxLines = 1)
                    }
                }
            }
        }
        val bottom = @Composable {
            if (at.all { it >= 0 } && !busy) GoButton("Check", fontSize = clampDp(18.dp, vmin(4f), 26.dp), padH = 30.dp, padV = 12.dp) { check() }
            else Note(if (msg.isNotEmpty()) msg else if (sel >= 0) "Now tap a house" else "Tap an animal, then a house")
        }
        Stage(top = true, gap = 12.dp) {
            if (land) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { clueBox() }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) { street(); tray(); bottom() }
            } else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                clueBox(); street(); tray(); bottom()
            }
        }
    }

    /** A small picture of the clue, for a reader who can't read the words yet. */
    @Composable
    private fun ClueIcon(p: Puz, c: Clue, sz: Dp) {
        val pal = T.pal
        val st = body(sz.tsp()).copy(lineHeight = (sz * 1.1f).tsp())
        val sym = display((sz * .8f).tsp(), FontWeight.Bold, pal.muted)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Txt(p.who[c.a].first, st, maxLines = 1)
            when (c.kind) {
                'I' -> { Txt("→", sym); House(pal.c(p.cols[c.b]), pal.d(p.cols[c.b]), Modifier.size(sz)) }
                'N' -> { Txt("✗", display((sz * .8f).tsp(), FontWeight.Bold, pal.c("red"))); House(pal.c(p.cols[c.b]), pal.d(p.cols[c.b]), Modifier.size(sz)) }
                'X' -> { Txt("↔", sym); Txt(p.who[c.b].first, st, maxLines = 1) }
                'F' -> { Txt("✗", display((sz * .8f).tsp(), FontWeight.Bold, pal.c("red"))); Txt(p.who[c.b].first, st, maxLines = 1) }
                'L' -> { Txt("…", sym); Txt(p.who[c.b].first, st, maxLines = 1) }
                'E' -> Txt("⇤⇥", sym)
            }
        }
    }

    @Composable
    private fun House(c: Color, d: Color, modifier: Modifier) {
        Canvas(modifier) {
            val w = size.width; val h = size.height
            val roofH = h * .38f
            val roof = Path().apply { moveTo(w * .02f, roofH); lineTo(w / 2, h * .02f); lineTo(w * .98f, roofH); close() }
            drawPath(roof, d)
            drawRect(c, Offset(w * .1f, roofH), Size(w * .8f, h - roofH))
            drawRect(Color.White.copy(alpha = .25f), Offset(w * .1f, roofH), Size(w * .8f, h * .05f))
        }
    }
}
