package io.github.splinteredapex.littlesparks.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.ui.Block
import io.github.splinteredapex.littlesparks.ui.T
import io.github.splinteredapex.littlesparks.ui.Txt
import io.github.splinteredapex.littlesparks.ui.body
import io.github.splinteredapex.littlesparks.ui.display
import io.github.splinteredapex.littlesparks.ui.tsp
import io.github.splinteredapex.littlesparks.ui.vmin
import kotlin.math.abs

/** 1. Count it */
object CountGame : GameDef("count", "Count it", "red") {
    private var lastN = -1
    private val MIX = mapOf(
        1 to listOf("count10"), 2 to listOf("count20", "kind", "addPic", "seq"), 3 to listOf("kind", "addPic", "subPic", "more", "seq", "seq"),
        4 to listOf("addNum", "subNum", "seq", "diff", "subPic", "seq"), 5 to listOf("missing", "subNum", "seq", "diff", "double", "addNum"),
    )
    override fun rounds(level: Int) = 6

    private fun numChoices(n: Int, cands: List<Int>, k: Int): List<Opt> {
        val seen = mutableSetOf(n); val c = mutableListOf<Int>()
        cands.forEach { if (it >= 0 && seen.add(it)) c.add(it) }
        var d = 1
        while (c.size < k - 1) { listOf(n + d, n - d).forEach { if (it >= 0 && seen.add(it)) c.add(it) }; d++ }
        return (c.sample(k - 1) + n).sorted().map { numOpt(it, it == n) }
    }
    private fun near(n: Int) = listOf(n - 1, n + 1, n - 2, n + 2, n + 3)

    /** A "how many" question with four numbers to pick from. */
    private fun numQ(prompt: String, show: @Composable () -> Unit, n: Int, cands: List<Int>? = null, fact: String? = null): ChoiceSpec {
        lastN = n
        val ch = numChoices(n, cands ?: near(n), 4)
        val seen = ch.map { it.label.toInt() }.toMutableSet(); seen.add(n)
        val sp = mutableListOf<Int>()
        var d = 1
        while (sp.size < 6 && d < 40) { listOf(n + d, n - d).forEach { if (it >= 0 && it !in seen && sp.size < 6) { seen.add(it); sp.add(it) } }; d++ }
        return ChoiceSpec(prompt, ch, show = show, fact = fact, spare = sp.shuffled().map { numOpt(it) })
    }

    private fun fresh(make: () -> IntArray): IntArray { var v: IntArray; var i = 0; do { v = make() } while (v[0] == lastN && ++i < 8); return v }

    @Composable private fun Eq(t: String) = Txt(t, body(minOf(vmin(15f), 110.dp).tsp(), FontWeight.Bold).copy(letterSpacing = (minOf(vmin(15f), 110.dp) * .04f).tsp()))
    @Composable private fun Plus() = Txt("+", display(minOf(vmin(12f), 80.dp).tsp(), color = T.pal.muted))

    private fun question(type: String, level: Int): ChoiceSpec {
        val things = Data.THINGS
        when (type) {
            "count10", "count20" -> {
                val t = things.pick(); val v = fresh { intArrayOf(if (type == "count10") between(3, 10) else between(11, 20)) }
                return numQ("How many ${t[1]}?", { Group(rep(t[0], v[0])) }, v[0], fact = "There were ${v[0]} ${t[1]}. ${t[0]}")
            }
            "kind" -> {
                val ts = things.sample(2); val hi = if (level >= 3) 8 else 6
                val v = fresh { intArrayOf(between(2, hi), between(2, hi)) }
                val mixed = (rep(ts[0][0], v[0]) + rep(ts[1][0], v[1])).shuffled()
                return numQ("How many ${ts[0][1]}?", { Group(mixed) }, v[0], listOf(v[1], v[0] + v[1], v[0] - 1, v[0] + 1), "There were ${v[0]} ${ts[0][1]} and ${v[1]} ${ts[1][1]}.")
            }
            "addPic" -> {
                val t = things.pick(); val v = fresh { val a = between(1, 5); val b = between(1, 5); intArrayOf(a + b, a, b) }
                return numQ("How many ${t[1]} altogether?", {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(vmin(4f))) { Group(rep(t[0], v[1])); Plus(); Group(rep(t[0], v[2])) }
                }, v[0], fact = "${v[1]} + ${v[2]} = ${v[0]}")
            }
            "subPic" -> {
                val t = things.pick(); val v = fresh { val a = between(4, 10); val b = between(1, a - 1); intArrayOf(a - b, a, b) }
                return numQ("${v[1]} ${t[1]}. Take away ${v[2]}. How many are left?", { Group(rep(t[0], v[1]), gone = v[2]) }, v[0], listOf(v[1], v[2], v[0] - 1, v[0] + 1), "${v[1]} − ${v[2]} = ${v[0]}")
            }
            "more" -> {
                val ts = things.sample(2); val a = between(3, 9); var b: Int; do { b = between(3, 9) } while (b == a)
                val more = rnd(2) == 0; val first = if (more) a > b else a < b; val big = maxOf(a, b); val small = minOf(a, b)
                val msp = things.filter { it != ts[0] && it != ts[1] }.sample(3).map { t ->
                    val c = if (more) between(1, big - 1) else between(small + 1, 10)
                    Opt("$c ${t[1]}", false, true) { Group(rep(t[0], c), small = true) }
                }
                return ChoiceSpec(if (more) "Which group has more?" else "Which group has fewer?", listOf(
                    Opt("$a ${ts[0][1]}", first, true) { Group(rep(ts[0][0], a), small = true) },
                    Opt("$b ${ts[1][1]}", !first, true) { Group(rep(ts[1][0], b), small = true) },
                ), fact = "${maxOf(a, b)} is more than ${minOf(a, b)}.", spare = msp)
            }
            "diff" -> {
                val ts = things.sample(2); val v = fresh { val b = between(2, 6); val a = b + between(1, 5); intArrayOf(a - b, a, b) }
                return numQ("How many more ${ts[0][1]} than ${ts[1][1]}?", {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(vmin(2f))) { Group(rep(ts[0][0], v[1])); Group(rep(ts[1][0], v[2])) }
                }, v[0], listOf(v[1], v[2], v[0] + 1, v[0] - 1), "${v[1]} is ${v[0]} more than ${v[2]}.")
            }
            "seq" -> {
                val step = when { level <= 2 -> 1; level == 3 -> listOf(1, -1, 2).pick(); level == 4 -> listOf(2, 5, 10, -1).pick(); else -> listOf(-2, 3, -5, -10, 4).pick() }
                val len = 5
                val start = if (step > 0) (if (abs(step) == 10) between(0, 4) * 10 else if (step == 5) between(0, 4) * 5 else between(1, 10)) else between(5, 12) * abs(step)
                val hide = if (level >= 4 && rnd(2) == 1) between(1, 3) else len - 1
                val vals = List(len) { start + it * step }
                val n = vals[hide]; val s = abs(step)
                return numQ("What number is missing?", { NumRow(vals, hide) }, n, listOf(n + s, n - s, n + 1, n - 1, n + 2 * s),
                    "Counting ${if (step > 0) "on" else "back"} in ${if (s > 1) "${s}s" else "ones"}: ${vals.joinToString(", ")}.")
            }
            "addNum" -> {
                val v = fresh { val a = between(3, 12); val b = between(2, if (20 - a > 9) 9 else 20 - a); intArrayOf(a + b, a, b) }
                return numQ("What is ${v[1]} add ${v[2]}?", { Eq("${v[1]} + ${v[2]} = ?") }, v[0], fact = "${v[1]} + ${v[2]} = ${v[0]}")
            }
            "subNum" -> {
                val hi = if (level >= 5) 20 else 10
                val v = fresh { val a = between(5, hi); val b = between(2, minOf(a - 1, 9)); intArrayOf(a - b, a, b) }
                return numQ("What is ${v[1]} take away ${v[2]}?", { Eq("${v[1]} − ${v[2]} = ?") }, v[0], fact = "${v[1]} − ${v[2]} = ${v[0]}")
            }
            "missing" -> {
                val v = fresh { val a = between(2, 9); val n = between(2, 9); intArrayOf(n, a, a + n) }
                return numQ("What number is missing?", { Eq("${v[1]} + ? = ${v[2]}") }, v[0], listOf(v[2], v[1], v[0] + 1, v[0] - 1), "${v[1]} + ${v[0]} = ${v[2]}")
            }
            else -> { // double or half
                return if (rnd(2) == 1) {
                    val v = fresh { val a = between(2, 10); intArrayOf(a * 2, a) }
                    numQ("What is double ${v[1]}?", { Eq("${v[1]} + ${v[1]} = ?") }, v[0], listOf(v[1], v[0] + 2, v[0] - 2, v[0] + 1), "Double ${v[1]} is ${v[0]}.")
                } else {
                    val v = fresh { val n = between(2, 10); intArrayOf(n, n * 2) }
                    numQ("What is half of ${v[1]}?", { Eq("? + ? = ${v[1]}") }, v[0], listOf(v[1], v[0] + 1, v[0] - 1, v[0] + 2), "Half of ${v[1]} is ${v[0]}.")
                }
            }
        }
    }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val q = remember { question(s.fromMix(MIX.getValue(s.level)), s.level) }
        ChoiceQ(s, q, done)
    }
}

/** A row of numbers with one hidden behind a dashed box. */
@Composable
fun NumRow(vals: List<Int>, hide: Int) {
    val pal = T.pal
    val sz = minOf(vmin(15f), 110.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(vmin(1.6f))) {
        vals.forEachIndexed { k, v ->
            if (k == hide) Box(Modifier.size(sz).dashed(pal.muted, 18.dp), contentAlignment = Alignment.Center) {
                Txt("?", body(minOf(vmin(8f), 58.dp).tsp(), FontWeight.Bold, pal.muted))
            } else Block(Modifier.size(sz), radius = 18.dp, depth = 6.dp) { Txt(v.toString(), body(minOf(vmin(8f), 58.dp).tsp(), FontWeight.Bold)) }
        }
    }
}

/** A dashed outline, for empty places. */
fun Modifier.dashed(color: Color, radius: Dp, width: Dp = 4.dp): Modifier = drawBehind {
    val w = width.toPx()
    drawRoundRect(color, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 2.5f, w * 1.6f))))
}

@Suppress("unused") private val keep = RoundedCornerShape(1.dp)
