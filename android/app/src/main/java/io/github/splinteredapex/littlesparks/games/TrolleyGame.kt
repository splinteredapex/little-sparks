package io.github.splinteredapex.littlesparks.games

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.ui.GoButton
import io.github.splinteredapex.littlesparks.ui.Note
import io.github.splinteredapex.littlesparks.ui.Stage
import io.github.splinteredapex.littlesparks.ui.Svg
import io.github.splinteredapex.littlesparks.ui.T
import io.github.splinteredapex.littlesparks.ui.Txt
import io.github.splinteredapex.littlesparks.ui.body
import io.github.splinteredapex.littlesparks.ui.clampDp
import io.github.splinteredapex.littlesparks.ui.growIn
import io.github.splinteredapex.littlesparks.ui.tsp
import io.github.splinteredapex.littlesparks.ui.vh
import io.github.splinteredapex.littlesparks.ui.vmin
import io.github.splinteredapex.littlesparks.ui.vw
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val FOODS = listOf(
    "🍎" to "apple", "🍌" to "banana", "🥕" to "carrot", "🍞" to "bread", "🧀" to "cheese", "🥛" to "milk", "🍇" to "grapes", "🍓" to "strawberries",
    "🥚" to "eggs", "🍪" to "biscuits", "🥦" to "broccoli", "🍊" to "orange", "🍐" to "pear", "🍅" to "tomato", "🧃" to "juice", "🍕" to "pizza",
    "🌽" to "corn", "🥔" to "potato", "🍉" to "watermelon", "🍯" to "honey", "🧈" to "butter", "🍋" to "lemon", "🥒" to "cucumber", "🍒" to "cherries",
)
private const val CARTSVG = """<svg viewBox="0 0 200 60"><path d="M6 6 H22 L34 40 H176" fill="none" stroke="#a7aec2" stroke-width="6" stroke-linecap="round" stroke-linejoin="round"/><circle cx="52" cy="50" r="8" fill="#5d6782"/><circle cx="160" cy="50" r="8" fill="#5d6782"/><circle cx="52" cy="50" r="3" fill="#a7aec2"/><circle cx="160" cy="50" r="3" fill="#a7aec2"/></svg>"""

object TrolleyGame : GameDef("trolley", "Shopping trolley", "olive") {
    override fun rounds(level: Int) = 3

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal; val scr = T.scr; val level = s.level
        val n = listOf(0, 2, 3, 4, 5, 6)[level]; val opts = listOf(0, 6, 6, 8, 9, 10)[level]; val per = listOf(0L, 1700L, 1500L, 1300L, 1150L, 1000L)[level]
        val pickd = remember { FOODS.sample(opts) }
        val want = remember { pickd.take(n) }
        val scope = rememberCoroutineScope()
        val shown = remember { mutableStateListOf<Boolean>().apply { repeat(n) { add(false) } } }
        var cloth by remember { mutableStateOf(false) }
        var busy by remember { mutableStateOf(true) }
        var msg by remember { mutableStateOf("") }
        var found by remember { mutableIntStateOf(0) }
        var wrong by remember { mutableIntStateOf(0) }
        var peekable by remember { mutableStateOf(false) }
        var peeked by remember { mutableStateOf(false) }
        var shelf by remember { mutableStateOf<List<Slot>?>(null) }

        LaunchedEffect(Unit) {
            s.setPrompt("Watch what goes in the trolley!")
            delay(1500)
            want.forEachIndexed { i, f ->
                if (i > 0) delay(per)
                if (!s.alive) return@LaunchedEffect
                shown[i] = true; Speech.say(f.second); msg = "${f.first} ${f.second}"
            }
            delay(per + 900)
            if (!s.alive) return@LaunchedEffect
            cloth = true; msg = ""
            s.setPrompt(if (n == 2) "Which 2 things went in the trolley?" else "Which $n things went in the trolley? Tap them all.")
            busy = false
            shelf = pickd.shuffled().map { f -> Slot(Opt(f.second, f in want) { Txt(f.first, body(itemSize().tsp()).copy(lineHeight = (itemSize() * 1.05f).tsp())) }, true) }
        }

        fun tapped(sl: Slot) {
            if (!s.alive || busy || sl.nope || sl.right) return
            val f = pickd.first { it.second == sl.opt.label }
            if (sl.opt.ok) {
                sl.right = true; found++; Sound.sfx("good"); Speech.say(f.second)
                msg = "Found $found of $n"
                if (found == n) {
                    busy = true; cloth = false
                    s.addFact("In the trolley: " + want.joinToString(", ") { "${it.first} ${it.second}" } + ".")
                    done(1800)
                }
            } else {
                // A wrong pick ends the round: lift the cloth and show what really went in, so a
                // miss becomes a look-and-learn rather than tapping everything until it's right.
                busy = true; wrong++; s.mistakes++; Sound.sfx("soft"); sl.wrong = true; sl.shakes++; peekable = false
                scope.launch {
                    delay(900); if (!s.alive) return@launch
                    cloth = false
                    shelf?.forEach { if (it.opt.ok && !it.right) { it.right = true; it.hint = true } }
                    val list = want.map { it.second }
                    val said = if (list.size == 1) list[0] else list.dropLast(1).joinToString(", ") + " and " + list.last()
                    msg = "${f.first} ${f.second} wasn't in the trolley"
                    s.setPrompt("Not quite. Here's what went in.", "Not quite. The ${f.second} wasn't in the trolley. In went the $said.")
                    s.addFact("In the trolley: " + want.joinToString(", ") { "${it.first} ${it.second}" } + ".")
                    done(5200)
                }
            }
        }
        fun peek() {
            if (busy) return
            cloth = false; busy = true; peekable = false
            scope.launch { delay(1600); if (s.alive) { cloth = true; busy = false } }
        }

        val land = scr.land
        val cartW = if (land) minOf(scr.w * .4f, 420.dp) else minOf(vw(92f), 440.dp)
        val cart = @Composable {
            Column(Modifier.width(cartW)) {
                Box(Modifier.fillMaxWidth()) {
                    val mutedC = pal.muted
                    FlowRow(
                        Modifier.fillMaxWidth().heightIn(min = minOf(vw(18f), 84.dp)).drawBehind {
                            val w5 = 5.dp.toPx(); val r = 18.dp.toPx()
                            val p = Path().apply {
                                moveTo(w5 / 2, 0f); lineTo(w5 / 2, size.height - r); quadraticTo(w5 / 2, size.height - w5 / 2, r, size.height - w5 / 2)
                                lineTo(size.width - r, size.height - w5 / 2); quadraticTo(size.width - w5 / 2, size.height - w5 / 2, size.width - w5 / 2, size.height - r); lineTo(size.width - w5 / 2, 0f)
                            }
                            var x = 18.dp.toPx(); val st = 21.dp.toPx()
                            while (x < size.width) { drawRect(mutedC.copy(alpha = .18f), Offset(x, 0f), Size(3.dp.toPx(), size.height)); x += st }
                            drawPath(p, mutedC, style = Stroke(w5))
                        }.padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        want.forEachIndexed { i, f ->
                            val sz = minOf(vw(10f), 52.dp)
                            Box(Modifier.alpha(if (shown[i]) 1f else 0f).growIn(shown[i])) { Txt(f.first, body(sz.tsp()).copy(lineHeight = (sz * 1.1f).tsp())) }
                        }
                    }
                    val a by animateFloatAsState(if (cloth) 1f else 0f, tween(350), label = "cloth")
                    val blue = pal.c("blue"); val sky = pal.c("sky")
                    Box(Modifier.matchParentSize().padding(top = 0.dp).graphicsLayer { alpha = a; scaleY = .2f + .8f * a; transformOrigin = TransformOrigin(.5f, 0f) }
                        .clip(RoundedCornerShape(6.dp, 6.dp, 18.dp, 18.dp)).drawBehind {
                            drawRect(sky)
                            val st = 14.dp.toPx()
                            clipRect {
                                var k = -size.height
                                while (k < size.width + size.height) {
                                    val p = Path().apply { moveTo(k, 0f); lineTo(k + st, 0f); lineTo(k + st - size.height, size.height); lineTo(k - size.height, size.height); close() }
                                    drawPath(p, blue); k += st * 2
                                }
                            }
                        })
                }
                Svg(CARTSVG, Modifier.fillMaxWidth().aspectRatio(200f / 60f))
            }
        }
        val trow = @Composable {
            Row(Modifier.fillMaxWidth().heightIn(min = 58.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
                Note(msg, Modifier.weight(1f, fill = false).widthIn(max = 360.dp))
                if (peekable) GoButton("Peek in the trolley", alt = true, fontSize = clampDp(15.dp, vmin(3.4f), 21.dp), padH = 16.dp, padV = 9.dp) { peek() }
            }
        }
        val cell = cellSize(land, opts)
        val shelfV = @Composable {
            val sl = shelf
            EqualFlow(opts, gap = 12.dp, cols = if (land) 5 else 0, cell = cell) { i, size ->
                if (sl == null) Box(Modifier.alpha(0f)) else androidx.compose.runtime.key(sl[i]) { ChoiceButton(sl[i], size) { tapped(sl[i]) } }
            }
        }
        Stage(top = true, gap = 12.dp) {
            if (land) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(cartW), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) { cart(); trow() }
                Box(Modifier.widthIn(max = 560.dp).weight(1f)) { shelfV() }
            } else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                cart(); trow()
                Box(Modifier.widthIn(max = minOf(vw(96f), 620.dp))) { shelfV() }
            }
        }
    }

    @Composable private fun itemSize(): Dp = if (T.scr.land) minOf(vh(9f), 52.dp) else minOf(vw(10f), 52.dp)

    @Composable private fun cellSize(land: Boolean, opts: Int): Dp {
        val scr = T.scr
        return if (land) {
            val w = minOf(560.dp, scr.w * .5f)
            minOf((w - 48.dp) / 5, (scr.h - 200.dp) / 2.2f)
        } else {
            val w = minOf(vw(96f), 620.dp) - 32.dp
            val m = minOf(vw(20f), 96.dp)
            val cols = maxOf(1, ((w + 12.dp) / (m + 12.dp)).toInt())
            (w - 12.dp * (cols - 1)) / cols
        }
    }
}
