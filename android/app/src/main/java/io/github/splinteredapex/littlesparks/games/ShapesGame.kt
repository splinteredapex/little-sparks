package io.github.splinteredapex.littlesparks.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.ui.COLS
import io.github.splinteredapex.littlesparks.ui.T
import io.github.splinteredapex.littlesparks.ui.Txt
import io.github.splinteredapex.littlesparks.ui.display
import io.github.splinteredapex.littlesparks.ui.tsp
import io.github.splinteredapex.littlesparks.ui.vmin

/** 3. Shapes */
object ShapesGame : GameDef("shapes", "Shapes", "yellow") {
    private var lastShape = ""
    private val MIX = mapOf(1 to listOf("n1"), 2 to listOf("n2", "n2", "both"), 3 to listOf("n3", "sides", "odd", "d3a", "both", "n3"),
        4 to listOf("n3", "d3b", "sides", "odd", "most", "curvy"), 5 to listOf("all", "sides", "most", "odd", "curvy", "d3b"))
    override fun rounds(level: Int) = 6

    private fun nameQ(pool: List<String>, k: Int, level: Int): ChoiceSpec {
        var opts: List<String>; var target: String; var i = 0; val cols = COLS.shuffled()
        do { opts = pool.sample(k); target = opts.pick() } while (target == lastShape && ++i < 8)
        val sp = pool.filter { it !in opts }.shuffled().take(5).map { shapeOpt(it, COLS.pick(), level) }
        lastShape = target
        return ChoiceSpec("Tap the $target", opts.mapIndexed { j, sh -> shapeOpt(sh, cols[j % cols.size], level, sh == target) }, spare = sp, fact = Data.SHAPEFACT[target])
    }
    private data class Side(val n: Int, val s: String)
    private fun sidesSet() = listOf(3, 4, 5, 6, 8).sample(4).map { Side(it, Data.BYSIDES.getValue(it).pick()) }

    private fun question(t: String, l: Int): ChoiceSpec = when (t) {
        "n1" -> nameQ(Data.S1, 4, l)
        "n2" -> nameQ(Data.S2, 4, l)
        "n3" -> nameQ(Data.S3, if (l >= 4) 6 else 4, l)
        "d3a" -> nameQ(Data.D3A, 4, l)
        "d3b" -> nameQ(Data.D3B, if (l >= 4) 6 else 4, l)
        "all" -> nameQ(Data.S3 + Data.D3B, 6, l)
        "both" -> {
            val ss = Data.S1.sample(2); val cs = COLS.sample(2)
            var opts = ss.flatMap { s -> cs.map { c -> s to c } }
            val target = opts[rnd(4)]; opts = opts.shuffled()
            val sp = mutableListOf<Pair<String, String>>(); var tries = 0
            while (sp.size < 5 && tries++ < 60) { val p = Data.S1.pick() to COLS.pick(); if (p == target || p in opts || p in sp) continue; sp.add(p) }
            ChoiceSpec("Tap the ${target.second} ${target.first}", opts.map { o -> Opt("${o.second} ${o.first}", o == target) { ShapeView(o.first, o.second, 0, Modifier.fillMaxSize(.78f)) } },
                spare = sp.map { o -> Opt("${o.second} ${o.first}") { ShapeView(o.first, o.second, 0, Modifier.fillMaxSize(.78f)) } }, fact = Data.SHAPEFACT[target.first])
        }
        "sides" -> {
            val set = sidesSet(); val target = set.pick(); val cols = COLS.shuffled(); val word = if (l >= 4 && rnd(2) == 1) "corners" else "sides"
            val names = set.map { it.s }; val sp = mutableListOf<String>()
            Data.BYSIDES.forEach { (k, v) -> if (k != target.n) v.forEach { if (it !in names) sp.add(it) } }
            sp.add("circle"); sp.add("oval")
            ChoiceSpec("Which shape has ${target.n} $word?", set.mapIndexed { j, o -> shapeOpt(o.s, cols[j], l, o == target) },
                spare = sp.shuffled().take(5).map { shapeOpt(it, COLS.pick(), l) }, fact = Data.SHAPEFACT[target.s])
        }
        "most" -> {
            val set = sidesSet(); val most = l < 5 || rnd(2) == 0; val cols = COLS.shuffled()
            val target = set.reduce { a, b -> if (if (most) b.n > a.n else b.n < a.n) b else a }
            val names = set.map { it.s }; val sp = mutableListOf<String>()
            Data.BYSIDES.forEach { (k, v) -> if (if (most) k < target.n else k > target.n) v.forEach { if (it !in names) sp.add(it) } }
            ChoiceSpec(if (most) "Which shape has the most sides?" else "Which shape has the fewest sides?", set.mapIndexed { j, o -> shapeOpt(o.s, cols[j], l, o == target) },
                spare = sp.shuffled().take(5).map { shapeOpt(it, COLS.pick(), l) }, fact = Data.SHAPEFACT[target.s])
        }
        "curvy" -> {
            val good = listOf("circle", "oval").pick(); val cols = COLS.shuffled()
            val corner = listOf("square", "triangle", "rectangle", "pentagon", "hexagon", "diamond", "star", "trapezium").shuffled()
            val opts = (corner.take(3) + good).shuffled()
            ChoiceSpec("Which shape has no corners?", opts.mapIndexed { j, sh -> Opt(sh, sh == good) { ShapeView(sh, cols[j], 0, Modifier.fillMaxSize(.78f)) } },
                spare = corner.drop(3).map { shapeOpt(it, COLS.pick(), 1) }, fact = Data.SHAPEFACT[good])
        }
        else -> { // odd one out
            val pool = if (l >= 4) Data.S3 else Data.S2; val pair = pool.sample(2); val k = if (l >= 4) 6 else 4; val cols = COLS.shuffled()
            val opts = (List(k - 1) { pair[0] to false } + (pair[1] to true)).shuffled()
            ChoiceSpec("Which is the odd one out?", opts.mapIndexed { j, o -> shapeOpt(o.first, cols[j % cols.size], l, o.second) },
                spare = List(4) { shapeOpt(pair[0], COLS.pick(), l) }, fact = Data.SHAPEFACT[pair[1]])
        }
    }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val q = remember { question(s.fromMix(MIX.getValue(s.level)), s.level) }
        ChoiceQ(s, q, done)
    }
}

/** 4. What's next? */
object NextGame : GameDef("next", "What's next?", "green") {
    data class Item(val s: String, val c: String, val r: Int = 0) { val key get() = "$s|$c|$r" }
    private val MIX = mapOf(1 to listOf("letters"), 2 to listOf("letters"), 3 to listOf("letters", "letters", "two"), 4 to listOf("two", "turn", "letters"), 5 to listOf("two", "turn", "two"))
    override fun rounds(level: Int) = 6

    private fun itemOpt(it: Item, ok: Boolean = false) = Opt("${it.c} ${it.s}", ok) { ShapeView(it.s, it.c, it.r, Modifier.fillMaxSize(.78f)) }

    private class Pat(val items: List<Item>, val hide: Int, val spec: ChoiceSpec)

    private fun patQ(items: List<Item>, hide: Int, opts: List<Item>, fact: String, spare: List<Item>, filled: () -> Unit): ChoiceSpec {
        val ans = items[hide]
        return ChoiceSpec(if (hide == items.size - 1) "What comes next?" else "What is missing?",
            opts.shuffled().map { itemOpt(it, it.key == ans.key) }, fact = fact,
            spare = spare.filter { o -> o.key != ans.key && opts.none { it.key == o.key } }.map { itemOpt(it) },
            after = filled)
    }

    private fun build(t: String, level: Int, filled: () -> Unit): Pair<Pair<List<Item>, Int>, ChoiceSpec> {
        when (t) {
            "letters" -> {
                val T = mapOf(1 to listOf("ABABAB", "AABAAB", "ABBABB", "ABCABC"), 2 to listOf("AABBAABB", "ABCBABCB", "ABCABCAB", "AABAAB", "ABCABC"),
                    3 to listOf("ABCDABCD", "AABCAABC", "ABBCABBC", "ABACABAC"), 4 to listOf("ABCDABCD", "ABCDDCBA", "AABCAABC"))
                val tt = T.getValue(minOf(level, 4)).pick(); val bits = Data.BITS.shuffled()
                val map = "ABCD".mapIndexed { i, k -> k to Item(bits[i][0], bits[i][1]) }.toMap()
                val used = mutableListOf<Char>(); tt.forEach { if (it !in used) used.add(it) }
                if (used.size < 3) used.add('C')
                val hide = if (level >= 2 && rnd(2) == 1) tt.length - 1 - between(1, 3) else tt.length - 1
                var unit = tt
                for (u in 1 until tt.length) { if (tt.indices.all { tt[it] == tt[it % u] }) { unit = tt.substring(0, u); break } }
                val pf = if (unit == tt) "This pattern went forwards, then backwards."
                    else "This pattern went " + unit.map { "${map.getValue(it).c} ${map.getValue(it).s}" }.joinToString(", ") + ", then started again."
                val items = tt.map { map.getValue(it) }
                val spare = "ABCD".filter { it !in used }.map { map.getValue(it) } + listOf(Item(bits[4][0], bits[4][1]), Item(bits[5][0], bits[5][1]))
                return (items to hide) to patQ(items, hide, used.map { map.getValue(it) }, pf, spare, filled)
            }
            "two" -> {
                val flip = rnd(2) == 1; val ps = if (flip) 3 else 2; val pc = if (flip) 2 else 3
                val sh = listOf("circle", "square", "triangle", "star", "heart", "diamond").sample(ps); val co = io.github.splinteredapex.littlesparks.ui.COLS.sample(pc)
                val items = List(8) { Item(sh[it % ps], co[it % pc]) }
                val hide = if (level >= 5 || (level == 4 && rnd(2) == 1)) between(3, 6) else 7
                val a = items[hide]
                val os = sh[(sh.indexOf(a.s) + 1) % ps]; val oc = co[(co.indexOf(a.c) + 1) % pc]
                return (items to hide) to patQ(items, hide, listOf(a, Item(a.s, oc), Item(os, a.c), Item(os, oc)),
                    "The shapes repeated every $ps and the colours repeated every $pc.", sh.flatMap { x -> co.map { y -> Item(x, y) } }, filled)
            }
            else -> {
                val step = if (level >= 5) listOf(45, -45, -90, 135).pick() else listOf(90, -90).pick()
                val start = rnd(4) * 90; val c = io.github.splinteredapex.littlesparks.ui.COLS.pick()
                fun norm(r: Int) = ((r % 360) + 360) % 360
                val items = List(6) { Item("arrow", c, norm(start + it * step)) }
                val hide = if (level >= 5 && rnd(2) == 1) between(2, 4) else 5
                val a = items[hide]
                val offs = if (kotlin.math.abs(step) == 90) listOf(90, 180, 270) else listOf(45, -45, 180)
                return (items to hide) to patQ(items, hide, listOf(a) + offs.map { Item("arrow", c, norm(a.r + it)) },
                    if (kotlin.math.abs(step) == 90) "The arrow turned a quarter turn each time." else "The arrow turned the same amount each time.",
                    listOf(0, 45, 90, 135, 180, 225, 270, 315).map { Item("arrow", c, it) }, filled)
            }
        }
    }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        var filled by remember { mutableStateOf(false) }
        val q = remember { build(s.fromMix(MIX.getValue(s.level)), s.level) { filled = true } }
        val (items, hide) = q.first
        val spec = remember {
            ChoiceSpec(q.second.prompt, q.second.choices, show = { PatternRow(items, hide, filled) }, spare = q.second.spare, fact = q.second.fact, after = q.second.after)
        }
        ChoiceQ(s, spec, done)
    }

    @Composable
    private fun PatternRow(items: List<Item>, hide: Int, filled: Boolean) {
        val pal = T.pal
        val sz = minOf(vmin(10f), 84.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(vmin(1.6f)), verticalAlignment = Alignment.CenterVertically) {
            items.forEachIndexed { i, it ->
                if (i == hide && !filled) Box(Modifier.size(sz).dashed(pal.muted, 16.dp), contentAlignment = Alignment.Center) {
                    Txt("?", display(minOf(vmin(7f), 54.dp).tsp(), color = pal.muted))
                } else Box(Modifier.size(sz)) { ShapeView(it.s, it.c, it.r, Modifier.fillMaxSize()) }
            }
        }
    }
}
