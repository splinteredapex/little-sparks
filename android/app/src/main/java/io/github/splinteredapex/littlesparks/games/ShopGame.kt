package io.github.splinteredapex.littlesparks.games

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.ui.T
import io.github.splinteredapex.littlesparks.ui.Txt
import io.github.splinteredapex.littlesparks.ui.body
import io.github.splinteredapex.littlesparks.ui.display
import io.github.splinteredapex.littlesparks.ui.tsp
import io.github.splinteredapex.littlesparks.ui.vmin

/**
 * Toy shop: price tags in pennies. Count the coins, add two prices, work out change, and spot
 * what she can afford. Money makes adding and taking away feel real.
 */
object ShopGame : GameDef("shop", "Toy shop", "orange") {
    private val ITEMS = listOf("🧸" to "teddy", "🍭" to "lolly", "🎈" to "balloon", "🍪" to "biscuit", "🍎" to "apple", "🚗" to "toy car",
        "⚽" to "ball", "🖍️" to "crayon", "🍌" to "banana", "🦆" to "duck", "🍩" to "doughnut", "🧁" to "cupcake", "🎁" to "present", "🦖" to "dinosaur")
    private val MIX = mapOf(
        1 to listOf("coins"), 2 to listOf("coins", "two", "more"), 3 to listOf("two", "change10", "more", "two"),
        4 to listOf("change10", "two", "afford", "change10"), 5 to listOf("change20", "afford", "two3", "change20"),
    )
    private var lastAns = -1
    override fun rounds(level: Int) = 6

    /** Four numbers near the answer, never below zero. */
    private fun nums(n: Int, near: List<Int> = emptyList()): List<Opt> {
        val c = linkedSetOf<Int>()
        (near + listOf(n - 1, n + 1, n - 2, n + 2, n + 3)).shuffled().forEach { if (it >= 0 && it != n && c.size < 3) c.add(it) }
        var d = 4; while (c.size < 3) { if (n + d != n) c.add(n + d); d++ }
        return (c + n).sorted().map { numOpt(it, it == n) }
    }

    @Composable
    private fun Coins(n: Int, sz: Dp) {
        val gold = Color(0xffe8b13f); val ink = Color(0xff6b4a10)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            for (r in 0 until (n + 4) / 5) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in 0 until minOf(5, n - r * 5)) Box(Modifier.size(sz).clip(CircleShape).background(gold), contentAlignment = Alignment.Center) {
                    Txt("1p", body((sz * .38f).tsp(), FontWeight.Bold, ink), maxLines = 1)
                }
            }
        }
    }

    /** A toy with its price tag. [price] null shows a "?" tag. */
    @Composable
    private fun Item(it: Pair<String, String>, price: Int?, big: Boolean = true) {
        val pal = T.pal
        val e = if (big) minOf(vmin(17f), 120.dp) else minOf(vmin(9f), 60.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Txt(it.first, body(e.tsp()).copy(lineHeight = (e * 1.1f).tsp()), maxLines = 1)
            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xfff6e7b8)).padding(horizontal = 10.dp, vertical = 2.dp)) {
                Txt(if (price == null) "?" else "${price}p", display((if (big) minOf(vmin(6f), 36.dp) else minOf(vmin(4.4f), 26.dp)).tsp(), FontWeight.SemiBold, Color(0xff7a4b12)), maxLines = 1)
            }
            @Suppress("UNUSED_EXPRESSION") pal
        }
    }

    private fun itemOpt(it: Pair<String, String>, price: Int, ok: Boolean) = Opt("${it.second} ${price}p", ok) { Item(it, price, big = false) }

    private fun fresh(make: () -> IntArray): IntArray { var v: IntArray; var i = 0; do { v = make() } while (v[0] == lastAns && ++i < 8); lastAns = v[0]; return v }

    private fun question(t: String): ChoiceSpec {
        when (t) {
            "coins" -> {
                val it = ITEMS.pick(); val v = fresh { intArrayOf(between(2, 10)) }; val n = v[0]
                return ChoiceSpec("How much is the ${it.second}? Count the coins.", nums(n),
                    show = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(vmin(4f))) { Item(it, null); Coins(n, minOf(vmin(8f), 52.dp)) } },
                    fact = "${it.first} The ${it.second} costs ${n}p.")
            }
            "two", "two3" -> {
                val k = if (t == "two3") 3 else 2; val its = ITEMS.sample(k)
                val hi = if (t == "two3") 6 else 5
                val ps = List(k) { between(1, hi) }; val sum = ps.sum(); lastAns = sum
                val names = its.map { it.second }
                return ChoiceSpec("How much for " + (if (k == 2) "both?" else "all three?"), nums(sum, listOf(ps.max())),
                    spoken = "How much for the " + names.dropLast(1).joinToString(", the ") + " and the ${names.last()} together?",
                    show = { Row(horizontalArrangement = Arrangement.spacedBy(vmin(5f))) { its.forEachIndexed { i, x -> Item(x, ps[i]) } } },
                    fact = ps.joinToString("p + ") + "p = ${sum}p")
            }
            "change10", "change20" -> {
                val have = if (t == "change10") 10 else 20
                val it = ITEMS.pick(); val v = fresh { val p = between(if (have == 10) 2 else 6, have - 1); intArrayOf(have - p, p) }
                val ch = v[0]; val p = v[1]
                return ChoiceSpec("You have ${have}p. How much change?", nums(ch, listOf(p)),
                    spoken = "You have ${have}p. You buy the ${it.second} for ${p}p. How much change do you get?",
                    show = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(vmin(5f))) {
                        Item(it, p)
                        Txt("You have ${have}p", display(minOf(vmin(6f), 36.dp).tsp(), FontWeight.SemiBold), maxLines = 1)
                    } },
                    fact = "${have}p − ${p}p = ${ch}p change")
            }
            "more" -> {
                val its = ITEMS.sample(2); val a = between(2, 10); var b: Int; do { b = between(2, 10) } while (b == a)
                val ps = listOf(a, b)
                return ChoiceSpec("Which costs more?", its.mapIndexed { i, x -> itemOpt(x, ps[i], ps[i] == maxOf(a, b)) },
                    spoken = "Which costs more? The ${its[0].second} or the ${its[1].second}?",
                    fact = "${maxOf(a, b)}p is more than ${minOf(a, b)}p.")
            }
            else -> { // afford: exactly one thing costs no more than her money
                val have = between(5, 12); val its = ITEMS.sample(4)
                val ok = between(2, have)
                val ps = listOf(ok) + List(3) { between(have + 1, have + 8) }
                val all = its.zip(ps).shuffled()
                return ChoiceSpec("You have ${have}p. What can you buy?", all.map { itemOpt(it.first, it.second, it.second <= have) },
                    spoken = "You have ${have}p. Which one can you buy?",
                    fact = "${ok}p is not more than ${have}p, so you can buy it.")
            }
        }
    }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val q = remember { question(s.fromMix(MIX.getValue(s.level))) }
        ChoiceQ(s, q, done)
    }
}
