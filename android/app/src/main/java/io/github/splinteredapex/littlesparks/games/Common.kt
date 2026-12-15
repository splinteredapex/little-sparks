package io.github.splinteredapex.littlesparks.games

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.ui.Block
import io.github.splinteredapex.littlesparks.ui.COLHEX
import io.github.splinteredapex.littlesparks.ui.Svg
import io.github.splinteredapex.littlesparks.ui.T
import io.github.splinteredapex.littlesparks.ui.Txt
import io.github.splinteredapex.littlesparks.ui.body
import io.github.splinteredapex.littlesparks.ui.clampDp
import io.github.splinteredapex.littlesparks.ui.display
import io.github.splinteredapex.littlesparks.ui.growIn
import io.github.splinteredapex.littlesparks.ui.pop
import io.github.splinteredapex.littlesparks.ui.pulse
import io.github.splinteredapex.littlesparks.ui.shake
import io.github.splinteredapex.littlesparks.ui.tap
import io.github.splinteredapex.littlesparks.ui.tsp
import io.github.splinteredapex.littlesparks.ui.vmin
import io.github.splinteredapex.littlesparks.ui.vw
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ---------- shapes ----------

fun shapeSvg(name: String, colour: String, rot: Int = 0): String {
    val fill = COLHEX[colour] ?: colour
    val tr = if (rot != 0) " transform=\"rotate($rot 50 50)\"" else ""
    return "<svg viewBox=\"0 0 100 100\"><g fill=\"$fill\" stroke=\"#1f2a44\" stroke-opacity=\".28\" stroke-width=\"2\" stroke-linejoin=\"round\"$tr>${Data.SHAPE[name]}</g></svg>"
}

fun rotFor(name: String, level: Int): Int = if (level >= 2) Data.ROT[name]?.pick() ?: 0 else 0

@Composable
fun ShapeView(name: String, colour: String, rot: Int = 0, modifier: Modifier = Modifier) = Svg(shapeSvg(name, colour, rot), modifier)

// ---------- tap-one-answer question, used by several games ----------

/** One answer button. [content] gets the size it is drawn at. */
class Opt(val label: String, val ok: Boolean = false, val wide: Boolean = false, val content: @Composable () -> Unit)

fun numOpt(v: Int, ok: Boolean = false) = Opt(v.toString(), ok) { BigText(v.toString()) }
fun ltrOpt(x: String, ok: Boolean = false) = Opt(x, ok) { BigText(x) }
fun shapeOpt(sh: String, c: String, level: Int = 1, ok: Boolean = false) = Opt(sh, ok) { ShapeView(sh, c, rotFor(sh, level), Modifier.fillMaxSize(.78f)) }
fun wordOpt(w: String, ok: Boolean = false) = Opt(w, ok, wide = true) { WordText(w) }

@Composable fun BigText(t: String) {
    val sz = if (T.scr.land) minOf(vmin(12f), 96.dp) else minOf(vw(13f), vmin(12f).coerceAtLeast(vw(13f)), 96.dp)
    Txt(t, body(sz.tsp(), FontWeight.Bold), maxLines = 1)
}
@Composable fun WordText(t: String) = Txt(t, body(minOf(vmin(9f), 64.dp).tsp(), FontWeight.Bold), maxLines = 1)

class ChoiceSpec(
    val prompt: String,
    val choices: List<Opt>,
    val spoken: String = prompt,
    val show: (@Composable () -> Unit)? = null,
    val spare: List<Opt> = emptyList(),
    val fact: String? = null,
    val word: String? = null,
    val wait: Long = 900,
    val after: (() -> Unit)? = null,
)

internal class Slot(val opt: Opt, val fresh: Boolean) {
    var right by mutableStateOf(false)
    var wrong by mutableStateOf(false)
    var nope by mutableStateOf(false)
    var hint by mutableStateOf(false)
    var shakes by mutableIntStateOf(0)
}

/** Choice button size: min(21vmin,170px); upright screens use min(24vw,170px). */
@Composable fun choiceSize(): Dp = if (T.scr.land) minOf(vmin(21f), 170.dp) else minOf(vw(24f), 170.dp)

@Composable
fun ChoiceQ(s: Session, o: ChoiceSpec, done: (Long) -> Unit) {
    val scope = rememberCoroutineScope()
    val slots = remember { mutableStateListOf<Slot>().apply { addAll(o.choices.map { Slot(it, false) }) } }
    var locked by remember { mutableStateOf(false) }
    var sentence by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { s.setPrompt(o.prompt, o.spoken) }
    fun tapped(sl: Slot) {
        if (locked || !s.alive || sl.nope) return
        if (sl.opt.ok) {
            locked = true; sl.hint = false; sl.right = true; Sound.sfx("good")
            o.after?.invoke(); s.addFact(o.fact)
            done(if (o.word != null) example(o.word) { sentence = true } else o.wait)
        } else {
            // A wrong answer ends the question: no guessing through every button. Show the right
            // one and say why, so a miss still teaches something.
            s.mistakes++; Sound.sfx("soft"); locked = true
            sl.wrong = true; sl.shakes++
            val good = slots.firstOrNull { it.opt.ok }
            scope.launch {
                delay(700)
                if (!s.alive) return@launch
                good?.right = true; good?.hint = true; o.after?.invoke()
                val why = o.fact ?: good?.let { "The answer was ${it.opt.label}." } ?: ""
                s.setPrompt("Not quite. This is the one.", "Not quite. This is the one. $why")
                s.addFact(o.fact)
                done(3600)
            }
        }
    }
    io.github.splinteredapex.littlesparks.ui.Stage {
        o.show?.let { FitIn(it) }
        if (o.word != null && Data.SENT.containsKey(o.word)) SentenceSlot(o.word, sentence)
        val cs = choiceSize()
        val wide = o.choices.any { it.wide }
        val cols = if (slots.size == 6) 3 else 0
        EqualFlow(slots.size, gap = 18.dp, cols = cols, cell = if (wide) null else cs, probe = if (wide) (o.choices + o.spare) else emptyList()) { i, size ->
            val sl = slots[i]
            androidx.compose.runtime.key(sl) { ChoiceButton(sl, size) { tapped(sl) } }
        }
    }
}

@Composable
internal fun ChoiceButton(sl: Slot, size: Pair<Dp, Dp>, onTap: () -> Unit) {
    val pal = T.pal
    val color = when { sl.right -> pal.goodBg; sl.wrong -> pal.badBg; else -> pal.paper }
    val edge = when { sl.right -> pal.c("green"); sl.wrong -> pal.d("red"); else -> pal.edge }
    Box(Modifier.size(size.first, size.second).growIn(sl.fresh).shake(sl.shakes, if (sl.wrong) 2 else 1).pop(sl.right).pulse(sl.hint).alpha(if (sl.nope) .3f else 1f)) {
        Block(Modifier.fillMaxSize(), color = color, edge = edge, once = true, enabled = !sl.nope, onClick = onTap) {
            Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) { sl.opt.content() }
            if (sl.wrong) Txt("✗", display(minOf(vmin(6f), 32.dp).tsp(), FontWeight.SemiBold, pal.c("red")), Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 8.dp))
        }
    }
}

/**
 * Lays out [n] equal buttons, wrapping onto centred lines. Square [cell] buttons, or (for wide
 * options) every button as big as the biggest of [probe], so nothing jumps when one is swapped.
 */
@Composable
fun EqualFlow(n: Int, gap: Dp, cols: Int = 0, cell: Dp?, probe: List<Opt> = emptyList(), item: @Composable (Int, Pair<Dp, Dp>) -> Unit) {
    val minW = minOf(vmin(34f), 240.dp)
    SubcomposeLayout(Modifier.fillMaxWidth()) { cons ->
        val maxW = cons.maxWidth
        val (w, h) = if (cell != null) cell.roundToPx() to cell.roundToPx() else {
            var mw = minW.roundToPx(); var mh = 0
            probe.forEachIndexed { k, o ->
                subcompose("probe$k") { Box(Modifier.padding(horizontal = 22.dp, vertical = 14.dp)) { o.content() } }.forEach {
                    val p = it.measure(Constraints()); mw = maxOf(mw, p.width); mh = maxOf(mh, p.height)
                }
            }
            minOf(mw, maxW) to mh
        }
        val g = gap.roundToPx()
        val perLine = if (cols > 0) cols else maxOf(1, (maxW + g) / (w + g))
        val placeables = (0 until n).map { i ->
            subcompose("item$i") { item(i, w.toDp() to h.toDp()) }.first().measure(Constraints.fixed(w, h))
        }
        val lines = (n + perLine - 1) / perLine
        val totalH = lines * h + (lines - 1) * g
        layout(maxW, totalH) {
            for (l in 0 until lines) {
                val from = l * perLine; val cnt = minOf(perLine, n - from)
                val lw = cnt * w + (cnt - 1) * g
                var x = (maxW - lw) / 2
                for (k in 0 until cnt) { placeables[from + k].place(x, l * (h + g)); x += w + g }
            }
        }
    }
}

// ---------- pictures and groups ----------

/** A big picture; tap it to hear the word. */
@Composable
fun Pic(emoji: String, word: String? = null) {
    val sz = minOf(vmin(24f), 170.dp)
    Box(Modifier.then(if (word != null) Modifier.tap { Speech.say(word, true) } else Modifier)) {
        Txt(emoji, body(sz.tsp()).copy(lineHeight = (sz * 1.1f).tsp()))
    }
}

/** A group of the same picture, up to 5 to a row; the last [gone] are crossed out. */
@Composable
fun Group(emojis: List<String>, gone: Int = 0, small: Boolean = false) = FitIn { GroupBody(emojis, gone, small) }

/**
 * Draws [content] at its natural size, shrinking it evenly when it would not fit the space it is
 * given, so pictures never squash together or overlap, whatever the screen width.
 */
@Composable
fun FitIn(content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content = { Box { content() } }) { ms, c ->
        val p = ms.first().measure(androidx.compose.ui.unit.Constraints())
        var k = 1f
        if (c.hasBoundedWidth && p.width > c.maxWidth) k = minOf(k, c.maxWidth / p.width.toFloat())
        if (c.hasBoundedHeight && p.height > c.maxHeight) k = minOf(k, c.maxHeight / p.height.toFloat())
        layout((p.width * k).toInt(), (p.height * k).toInt()) {
            p.placeWithLayer(0, 0) { scaleX = k; scaleY = k; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f) }
        }
    }
}

@Composable
private fun GroupBody(emojis: List<String>, gone: Int, small: Boolean) {
    val n = emojis.size
    val many = n > 10
    val sz = when { small -> minOf(vmin(6f), 44.dp); many -> minOf(vmin(6.6f), 48.dp); else -> minOf(vmin(9f), 66.dp) }
    val cols = minOf(n, 5)
    val pal = T.pal
    Column(verticalArrangement = Arrangement.spacedBy(if (many) vmin(.4f) else vmin(1f))) {
        for (r in 0 until (n + cols - 1) / cols) Row(horizontalArrangement = Arrangement.spacedBy(if (many) vmin(1.4f) else vmin(1.6f))) {
            for (c in 0 until cols) {
                val i = r * cols + c
                if (i >= n) { Box(Modifier.size(sz)) ; continue }
                val isGone = gone > 0 && i >= n - gone
                Box(Modifier.alpha(if (isGone) .22f else 1f).drawWithContent {
                    drawContent()
                    if (isGone) rotate(-35f) { drawLine(pal.c("red"), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 5.dp.toPx()) }
                }) { Txt(emojis[i], body(sz.tsp()).copy(lineHeight = (sz * 1.15f).tsp())) }
            }
        }
    }
}

fun rep(e: String, n: Int) = List(n) { e }

// ---------- example sentences: shown and read aloud after a word is answered ----------

/** Shows the sentence (the slot is already on screen), reads it aloud, and returns how long to wait. */
fun example(word: String, show: () -> Unit): Long {
    val s = Data.SENT[word] ?: return 1700
    show()
    Speech.say("$word. $s")
    return minOf(6500L, 1900L + s.length * 70L)
}

/** The sentence's place is kept from the start, so nothing moves when it appears. */
@Composable
fun SentenceSlot(word: String, shown: Boolean) {
    val pal = T.pal
    val s = Data.SENT[word] ?: return
    val fs = clampDp(17.dp, vmin(3.6f), 26.dp)
    val minH = if (T.scr.land) fs * 1.35f + 16.dp else fs * 2.7f + 16.dp
    Box(Modifier.fillMaxWidth().heightIn(min = minH), contentAlignment = Alignment.Center) {
        if (shown) Box(Modifier.widthIn(max = fs * 34 * .55f).clip(RoundedCornerShape(16.dp)).background(pal.paper).padding(horizontal = 16.dp, vertical = 8.dp).pop(Unit, onStart = true)) {
            BasicText(buildAnnotatedString {
                s.split(Regex("(?<=\\s)|(?=\\s)")).forEach { tok ->
                    val bare = tok.lowercase().replace(Regex("[^a-z]"), "")
                    if (bare == word) withStyle(SpanStyle(color = pal.c("yellow"), fontWeight = FontWeight.Bold)) { append(tok) } else append(tok)
                }
            }, style = body(fs.tsp()).copy(textAlign = TextAlign.Center, lineHeight = (fs * 1.35f).tsp()))
        }
    }
}

@Suppress("unused") private val keep = listOf(Color.Red, Modifier.wrapContentSize())
