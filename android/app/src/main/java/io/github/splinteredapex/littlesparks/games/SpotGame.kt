package io.github.splinteredapex.littlesparks.games

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.ui.Note
import io.github.splinteredapex.littlesparks.ui.Stage
import io.github.splinteredapex.littlesparks.ui.Svg
import io.github.splinteredapex.littlesparks.ui.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

internal class SpotPart(val n: String, val ax: Float, val ay: Float, val r: Float, val cols: List<String>, val d: (String) -> String)
internal class SpotScene(val name: String, val bg: String, val parts: List<SpotPart>, val slots: List<Triple<Float, Float, String>>, val pools: Map<String, List<Pair<String, String>>>)

private class SpotState(val cols: MutableList<String>, val items: MutableMap<Int, Pair<String, String>>, val big: MutableSet<Int> = mutableSetOf()) {
    fun copy() = SpotState(cols.toMutableList(), items.toMutableMap(), big.toMutableSet())
}
private class Diff(val x: Float, val y: Float, val r: Float, val text: String) { var got = false }
private const val MISSES = 3
private class Mark(val x: Float, val y: Float, val r: Float, val kind: Char)

object SpotGame : GameDef("spot", "Spot the difference", "cyan") {

    private fun scene(def: SpotScene): SpotState {
        val st = SpotState(def.parts.map { it.cols.pick() }.toMutableList(), mutableMapOf())
        val used = mutableSetOf<String>()
        def.slots.indices.shuffled().take(kotlin.math.ceil(def.slots.size * .6).toInt()).forEach { i ->
            val pool = def.pools[def.slots[i].third]!!.filter { it.first !in used }; if (pool.isEmpty()) return@forEach
            val it = pool.pick(); used.add(it.first); st.items[i] = it
        }
        return st
    }

    private fun svg(def: SpotScene, st: SpotState): String {
        val o = StringBuilder("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 160 100" preserveAspectRatio="none">""").append(def.bg)
        def.parts.forEachIndexed { i, p -> o.append(p.d(SpotData.COL[st.cols[i]]!!)) }
        for ((k, it) in st.items) {
            val sl = def.slots[k]; val fs = if (k in st.big) 17f else 11f
            val x = min(160 - fs * .6f, max(fs * .6f, sl.first)); val y = min(98 - fs * .4f, max(fs * .66f, sl.second)) + fs * .36f
            o.append("""<text x="$x" y="$y" font-size="$fs" text-anchor="middle">${it.first}</text>""")
        }
        return o.append("</svg>").toString()
    }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal
        val scope = rememberCoroutineScope()
        val setup = remember {
            val kq = Store.bump("spot")
            val def = SpotData.SCENES[perm(SpotData.SCENES.size, 77)[kq % SpotData.SCENES.size]]
            val level = s.level
            val N = listOf(0, 3, 3, 4, 5, 6)[level]
            val kinds = when (level) {
                1 -> listOf("gone", "extra", "colour"); 2 -> listOf("gone", "extra", "swap", "colour")
                3 -> listOf("gone", "extra", "swap", "colour", "colour"); else -> listOf("gone", "extra", "swap", "colour", "colour", "size", "size")
            }
            val A = scene(def); val B = A.copy(); val diffs = mutableListOf<Diff>(); val usedS = mutableSetOf<Int>(); val usedP = mutableSetOf<Int>()
            fun thing(it: Pair<String, String>) = "${it.first} ${it.second}"
            var tries = 0
            while (diffs.size < N && tries++ < 300) {
                val kind = kinds.pick()
                when (kind) {
                    "gone", "swap", "size" -> {
                        val ks = A.items.keys.filter { it !in usedS }; if (ks.isEmpty()) continue
                        val k = ks.pick(); val it = A.items[k]!!; val sl = def.slots[k]
                        val d = when (kind) {
                            "gone" -> { B.items.remove(k); Diff(sl.first, sl.second, 10f, "The ${thing(it)} was missing.") }
                            "size" -> { B.big.add(k); Diff(sl.first, sl.second, 13f, "The ${thing(it)} got bigger.") }
                            else -> {
                                val have = A.items.values.map { v -> v.first }
                                val pool = def.pools[sl.third]!!.filter { p -> p.first !in have }; if (pool.isEmpty()) continue
                                val ni = pool.pick(); B.items[k] = ni; Diff(sl.first, sl.second, 10f, "The ${thing(it)} changed to a ${thing(ni)}.")
                            }
                        }
                        usedS.add(k); diffs.add(d)
                    }
                    "extra" -> {
                        val free = def.slots.indices.filter { it !in A.items && it !in usedS }; if (free.isEmpty()) continue
                        val k = free.pick(); val have2 = B.items.values.map { v -> v.first }
                        val pool2 = def.pools[def.slots[k].third]!!.filter { p -> p.first !in have2 }; if (pool2.isEmpty()) continue
                        val it = pool2.pick(); B.items[k] = it; usedS.add(k)
                        diffs.add(Diff(def.slots[k].first, def.slots[k].second, 10f, "There was an extra ${thing(it)}."))
                    }
                    else -> {
                        val ps = def.parts.indices.filter { it !in usedP }; if (ps.isEmpty()) continue
                        val pi = ps.pick(); val part = def.parts[pi]; val from = A.cols[pi]; val to = part.cols.filter { it != from }.pick()
                        B.cols[pi] = to; usedP.add(pi)
                        diffs.add(Diff(part.ax, part.ay, part.r, "The ${part.n} changed from $from to $to."))
                    }
                }
            }
            Triple(svg(def, A), svg(def, B), diffs.toList())
        }
        val (svgA, svgB, diffs) = setup
        val marks = remember { mutableStateListOf<Mark>() }
        var found by remember { mutableIntStateOf(0) }
        var hintGen by remember { mutableIntStateOf(0) }
        var misses by remember { mutableIntStateOf(0) }
        var over by remember { mutableStateOf(false) }
        var last = remember { longArrayOf(0L) }
        LaunchedEffect(Unit) { s.setPrompt("Find ${diffs.size} differences between the pictures!") }
        LaunchedEffect(hintGen) {
            while (s.alive) {
                delay(25_000); if (over) break
                val d = diffs.firstOrNull { !it.got } ?: break
                val m = Mark(d.x, d.y, d.r + 4, 'h'); marks.add(m)
                scope.launch { delay(3500); marks.remove(m) }
            }
        }
        fun tap(x: Float, y: Float) {
            if (!s.alive || over || found == diffs.size) return
            val now = System.currentTimeMillis(); if (now - last[0] < 350) return; last[0] = now
            var hit: Diff? = null; var best = 1e9f
            for (d in diffs) { if (d.got) continue; val dd = hypot(d.x - x, (d.y - y) * 1.1f); if (dd < d.r + 4 && dd < best) { best = dd; hit = d } }
            if (hit != null) {
                hit.got = true; found++; Sound.sfx("good")
                marks.add(Mark(hit.x, hit.y, hit.r, 'r')); s.addFact(hit.text); hintGen++
                if (found == diffs.size) { s.setPrompt("You found them all!"); done(1800) }
            } else {
                s.mistakes++; misses++; Sound.sfx("soft")
                val m = Mark(x, y, 4f, 'm'); marks.add(m); scope.launch { delay(700); marks.remove(m) }
                // three misses ends the hunt (no tapping everywhere): show the ones left and say what changed
                if (misses >= MISSES) {
                    over = true
                    val left = diffs.filter { !it.got }
                    left.forEach { marks.add(Mark(it.x, it.y, it.r + 4, 'h')); s.addFact(it.text) }
                    s.setPrompt("Here are the ones you didn't find.", "Good try! Here are the ones you didn't find. " + left.joinToString(" ") { it.text })
                    done(4500L + 1800L * left.size)
                }
            }
        }
        val pic = @Composable { svg: String, w: Dp ->
            val edge = pal.edge
            val inf = rememberInfiniteTransition(label = "hint")
            val pulse by inf.animateFloat(1f, 1.07f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "p")
            Box(Modifier.size(w, w / 1.6f).drawBehind { drawRoundRect(edge, Offset(0f, 6.dp.toPx()), size, CornerRadius(14.dp.toPx())) }.clip(RoundedCornerShape(14.dp))
                .pointerInput(Unit) { awaitEachGesture { val d = awaitFirstDown(); d.consume(); tap(d.position.x / size.width * 160f, d.position.y / size.height * 100f) } }) {
                Svg(svg, Modifier.fillMaxSize())
                Canvas(Modifier.fillMaxSize()) {
                    val sx = size.width / 160f; val sy = size.height / 100f
                    for (m in marks) {
                        val c = Offset(m.x * sx, m.y * sy)
                        when (m.kind) {
                            'r' -> drawCircle(Color(0xFFE0584B), m.r * sx, c, style = Stroke(2.2f * sx))
                            'm' -> drawCircle(Color(0x80E0584B), m.r * sx, c)
                            else -> drawCircle(Color.White, m.r * sx * pulse, c, style = Stroke(1.6f * sx, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * sx, 2 * sx))))
                        }
                    }
                }
            }
        }
        Stage(top = true, gap = 10.dp) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val sw = maxWidth - 24.dp; val sh = maxHeight
                val land = sw > sh * 1.1f
                val w = if (land) minOf((sw - 16.dp) / 2, sh * 1.6f) else minOf(sw, (sh - 12.dp) / 2 * 1.6f)
                val wf = floor(w.value).dp
                if (land) Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) { pic(svgA, wf); pic(svgB, wf) }
                else Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) { pic(svgA, wf); pic(svgB, wf) }
            }
            Note("Found $found of ${diffs.size}" + if (misses > 0) "   " + "✗".repeat(misses) + "○".repeat(MISSES - misses) else "")
        }
    }
}
