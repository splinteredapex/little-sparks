package io.github.splinteredapex.littlesparks.games

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.data.ints
import io.github.splinteredapex.littlesparks.data.strings
import io.github.splinteredapex.littlesparks.ui.Block
import io.github.splinteredapex.littlesparks.ui.EndButtons
import io.github.splinteredapex.littlesparks.ui.GoButton
import io.github.splinteredapex.littlesparks.ui.Nav
import io.github.splinteredapex.littlesparks.ui.Note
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
import org.json.JSONArray
import org.json.JSONObject

/** Fires as soon as a finger lands (keyboards feel quicker that way). */
fun Modifier.onDown(f: () -> Unit): Modifier = pointerInput(Unit) { awaitEachGesture { awaitFirstDown(); f() } }

/** End buttons for a finished puzzle: "Next puzzle" while it can still be played today. */
@Composable
fun PuzzleEnd(s: Session) {
    if (s.puzzleFinished) EndButtons("Next puzzle", if (Store.canPlay(s.def.id)) ({ Nav.start(s.def) }) else null)
}

/** Colours a scored letter: g = right place, y = in the word, n = not in it. */
fun scoreGuess(guess: String, word: String): List<Char> {
    val res = CharArray(word.length) { 'n' }; val rem = word.toCharArray().map { it as Char? }.toMutableList()
    for (i in word.indices) if (guess[i] == word[i]) { res[i] = 'g'; rem[i] = null }
    for (i in word.indices) if (res[i] != 'g') { val k = rem.indexOf(guess[i]); if (k >= 0) { res[i] = 'y'; rem[k] = null } }
    return res.toList()
}

@Composable
fun SentenceBox(word: String, s: String, fs: Dp = clampDp(17.dp, vmin(3.6f), 26.dp)) {
    val pal = T.pal
    Box(Modifier.clip(RoundedCornerShape(16.dp)).background(pal.paper).padding(horizontal = 16.dp, vertical = 8.dp).pop(Unit, onStart = true)) {
        BasicText(buildAnnotatedString {
            s.split(Regex("(?<=\\s)|(?=\\s)")).forEach { tok ->
                if (tok.lowercase().replace(Regex("[^a-z]"), "") == word) withStyle(SpanStyle(color = pal.c("yellow"), fontWeight = FontWeight.Bold)) { append(tok) } else append(tok)
            }
        }, style = body(fs.tsp()).copy(textAlign = TextAlign.Center))
    }
}

/** A. Guess the word */
object WordPuzzle : GameDef("word", "Guess the word", "teal") {
    override val puzzle = true
    private const val TRIES = 6

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal
        val p = s.puz!!
        val st = remember {
            p.optJSONObject("st") ?: run {
                val list = if (s.level <= 2) Data.W3 else if (s.level <= 4) Data.W4 else Data.W5
                val pm = perm(list.size, 4711 + list.size); val w0 = list[pm[p.optInt("n") % list.size]]
                JSONObject().put("w", w0[0]).put("e", w0[1]).put("clue", if (s.level <= 3) 2 else 3).put("g", JSONArray()).put("done", false).put("won", false).put("shown", false)
                    .also { p.put("st", it); Store.save() }
            }
        }
        val word = st.getString("w"); val L = word.length
        val guesses = remember { mutableStateListOf<String>().apply { addAll(st.getJSONArray("g").strings()) } }
        var cur by remember { mutableStateOf("") }
        var msg by remember { mutableStateOf("") }
        var doneSt by remember { mutableStateOf(st.optBoolean("done")) }
        var shown by remember { mutableStateOf(st.optBoolean("shown")) }
        var rowShake by remember { mutableIntStateOf(0) }
        fun promptText() = if (shown) "Clue: ${st.getString("e")}   Guess the $L letter word." else "Guess the $L letter word."
        fun finish() {
            val won = st.optBoolean("won")
            val t = if (won) "You got it! The word is $word." else "The word was $word."
            s.prompt = t; s.spoken = t; Speech.say(t)
            if (won) Sound.sfx("win")
            Nav.puzzleDone(s)
        }
        LaunchedEffect(Unit) {
            s.setPrompt(promptText(), "Guess the word. It has $L letters.")
            if (doneSt) finish()
        }
        LaunchedEffect(doneSt) { if (doneSt && Data.SENT[word] != null) { delay(1800); if (s.alive) Speech.say(Data.SENT.getValue(word)) } }
        fun submit() {
            if (cur.length < L) { msg = "Type $L letters first."; Sound.sfx("soft"); rowShake++; return }
            if (cur != word && !Dictionary.isWord(cur)) { msg = "That is not a word I know. Try another."; Sound.sfx("soft"); rowShake++; return }
            guesses.add(cur); st.getJSONArray("g").put(cur); cur = ""
            if (guesses.last() == word) { st.put("done", true).put("won", true) } else if (guesses.size >= TRIES) st.put("done", true)
            Store.save()
            if (st.optBoolean("done")) { doneSt = true; finish() } else Sound.sfx("tick")
        }
        fun press(k: String) {
            if (!s.alive || doneSt) return
            when (k) {
                "del" -> { cur = cur.dropLast(1); msg = ""; Sound.sfx("tick") }
                "go" -> submit()
                else -> if (cur.length < L) { cur += k; msg = ""; Sound.sfx("tick") }
            }
        }
        val best = HashMap<Char, Char>()
        guesses.forEach { g -> scoreGuess(g, word).forEachIndexed { i, sc -> val l = g[i]; if (sc == 'g' || (sc == 'y' && best[l] != 'g') || (sc == 'n' && best[l] == null)) best[l] = sc } }

        BoxWithConstraints(Modifier.fillMaxSize().padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)) {
            val mw = maxWidth; val sw = maxWidth.value - 12; val sh = maxHeight.value - 12
            val land = sw > sh * 1.15f
            val gap = 6f; val kg = 5f
            val c: Float; val k: Float
            if (doneSt) { c = minOf(56f, (if (land) sh * .84f else sh * .45f) / TRIES - gap, (if (land) sw * .4f else sw) / L - gap); k = 40f }
            else if (land) {
                c = minOf((sh - gap * (TRIES - 1)) / TRIES, 64f, (sw * .3f - gap * (L - 1)) / L)
                val kw = sw - (c + gap) * L - 28
                k = minOf(84f, (kw - 9 * kg) / 10, (sh - 64 - 14 - 2 * kg - 8) / 3 / 1.42f)
            } else {
                k = minOf(84f, (sw - 9 * kg) / 10)
                c = minOf(64f, (sw - gap * (L - 1)) / L, (sh - k * 1.65f * 3 - kg * 2 - 66 - 14 - gap * (TRIES - 1)) / TRIES)
            }
            val cd = maxOf(22f, c).dp; val kd = maxOf(26f, k).dp; val kh = if (land) 1.42f else 1.65f
            val board = @Composable {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (r in 0 until TRIES) {
                        val g = guesses.getOrNull(r); val sc = g?.let { scoreGuess(it, word) }
                        val live = g == null && r == guesses.size && !doneSt
                        Row(Modifier.then(if (live) Modifier.shake(rowShake) else Modifier), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (ci in 0 until L) {
                                val ch = g?.getOrNull(ci) ?: if (live) cur.getOrNull(ci) else null
                                val (bg, bd, fg) = when (sc?.get(ci)) {
                                    'g' -> Triple(pal.c("green"), pal.d("green"), Color.White)
                                    'y' -> Triple(pal.c("yellow"), pal.d("yellow"), Color(0xff1f2a44))
                                    'n' -> Triple(pal.grey, pal.greyD, Color.White)
                                    else -> Triple(pal.paper, if (live && ci < cur.length) pal.c("blue") else pal.line, pal.ink)
                                }
                                Box(Modifier.size(cd).clip(RoundedCornerShape(cd * .18f)).background(bg).border(3.dp, bd, RoundedCornerShape(cd * .18f)), contentAlignment = Alignment.Center) {
                                    if (ch != null) Txt(ch.toString(), body((cd * .6f).tsp(), FontWeight.Bold, fg).copy(lineHeight = (cd * .7f).tsp()))
                                }
                            }
                        }
                    }
                }
            }
            val side = @Composable {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (doneSt) 14.dp else 10.dp)) {
                    if (doneSt) {
                        Data.SENT[word]?.let { SentenceBox(word, it) }
                        Txt(st.getString("e"), body(minOf(vmin(14f), 96.dp).tsp()))
                        PuzzleEnd(s)
                    } else {
                        Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
                            if (msg.isNotEmpty()) Note(msg)
                            else if (!shown && guesses.size >= st.optInt("clue", 2))
                                GoButton("Show a clue", alt = true, fontSize = clampDp(17.dp, vmin(3.8f), 24.dp), padH = 22.dp, padV = 10.dp) {
                                    shown = true; st.put("shown", true); Store.save(); s.prompt = promptText(); Speech.say("Here is a clue.")
                                }
                        }
                        Keyboard(kd, kh, best, ::press)
                    }
                }
            }
            if (land) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                board(); Box(Modifier.then(if (doneSt) Modifier.widthIn(max = mw / 2) else Modifier)) { side() }
            } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                board(); side()
            }
        }
    }

    @Composable
    private fun Keyboard(k: Dp, kh: Float, best: Map<Char, Char>, press: (String) -> Unit) {
        val pal = T.pal
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("qwertyuiop".map { it.toString() }, "asdfghjkl".map { it.toString() }, listOf("del") + "zxcvbnm".map { it.toString() } + "go").forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    line.forEach { key ->
                        val wide = key.length > 1
                        val sc = if (wide) null else best[key[0]]
                        val bg = when { key == "go" -> pal.c("green"); wide -> pal.act; sc == 'g' -> pal.c("green"); sc == 'y' -> pal.c("yellow"); sc == 'n' -> Color.Transparent; else -> pal.cell }
                        val fg = when { key == "go" -> Color.White; wide -> pal.actInk; sc == 'g' -> Color.White; sc == 'y' -> Color(0xff1f2a44); sc == 'n' -> pal.grey; else -> pal.ink }
                        Block(Modifier.width(if (wide) k * 1.5f else k).height(k * kh).onDown { press(key) }.then(if (sc == 'n') Modifier.border(2.dp, pal.cell, RoundedCornerShape(8.dp)) else Modifier),
                            color = bg, edge = if (sc == 'n') Color.Transparent else pal.edge, radius = 8.dp, depth = 3.dp) {
                            Txt(when (key) { "go" -> "✓"; "del" -> "⌫"; else -> key }, body((k * (if (wide) .55f else .5f)).tsp(), FontWeight.Bold, fg), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

private const val SORT_MISSES = 3

/** B. Sort it: find three (or four) that go together. */
object SortPuzzle : GameDef("sort", "Sort it", "magenta") {
    override val puzzle = true
    private class Tile(val e: String, val c: Int) { var sel by mutableStateOf(false); var gone by mutableStateOf(false); var shakes by mutableIntStateOf(0) }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal; val scr = T.scr
        val p = s.puz!!
        val st = remember {
            p.optJSONObject("st") ?: JSONObject().put("k", if (s.level <= 2) 3 else 4).put("m", if (s.level >= 5) 4 else 3)
                .put("seed", p.optInt("n") * 7919 + 101).put("solved", JSONArray()).put("done", false).also { p.put("st", it); Store.save() }
        }
        val K = st.getInt("k"); val M = st.getInt("m")
        val setup = remember {
            val r = seeded(st.getInt("seed"))
            val cats = Data.CATS.sshuffle(r).take(K)
            val tiles = mutableListOf<Tile>()
            cats.forEachIndexed { ci, c -> c.second.sshuffle(r).take(M).forEach { tiles.add(Tile(it, ci)) } }
            cats to tiles.sshuffle(r)
        }
        val (cats, tiles) = setup
        val solved = remember { mutableStateListOf<Int>().apply { addAll(st.getJSONArray("solved").ints()) } }
        remember { tiles.forEach { if (it.c in solved) it.gone = true }; 0 }
        val sel = remember { mutableStateListOf<Tile>() }
        var busy by remember { mutableStateOf(false) }
        var msg by remember { mutableStateOf("") }
        var finished by remember { mutableStateOf(st.optBoolean("done")) }
        val scope = rememberCoroutineScope()
        fun finish() {
            finished = true; msg = ""
            if (st.optBoolean("shown")) s.setPrompt("Here are the groups.", "Good try! The groups were " + cats.joinToString(", ") { it.first } + ".")
            else s.setPrompt("All sorted!", "All sorted! " + cats.joinToString(", ") { it.first } + ".")
            Sound.sfx("win"); Nav.puzzleDone(s)
        }
        LaunchedEffect(Unit) { if (finished) finish() else s.setPrompt("Find ${if (M == 4) "four" else "three"} that go together") }
        val bands = @Composable {
            Column(Modifier.widthIn(max = 600.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (scr.land) 8.dp else 10.dp)) {
                val emo = minOf(vmin(8f), 50.dp)
                for (b in 0 until K) {
                    val ci = solved.getOrNull(b)
                    val mod = Modifier.fillMaxWidth().heightIn(min = emo + 20.dp)
                    if (ci == null) Box(mod.dashedBand(Color(0x66a7aec2)))
                    else Row(mod.clip(RoundedCornerShape(18.dp)).background(pal.c(Data.BANDCOL[ci])).padding(horizontal = 16.dp, vertical = if (scr.land) 6.dp else 10.dp).pop(Unit, onStart = true),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Txt(cats[ci].first, display(clampDp(18.dp, vmin(4f), 28.dp).tsp(), color = Color.White))
                        Txt(tiles.filter { it.c == ci }.joinToString(" ") { it.e }, body(emo.tsp()))
                    }
                }
            }
        }
        val c4 = K * M > 9
        val lc = if (scr.land) K * M / 2 else if (c4) 4 else 3
        val tsz = if (c4) minOf(vmin(18f), 136.dp, (scr.w - 60.dp) / lc - 12.dp) else minOf(vmin(22f), 160.dp)
        val grid = @Composable {
            if (!finished) Column(verticalArrangement = Arrangement.spacedBy(if (c4) 12.dp else 16.dp)) {
                for (r in 0 until (tiles.size + lc - 1) / lc) Row(horizontalArrangement = Arrangement.spacedBy(if (c4) 12.dp else 16.dp)) {
                    for (cI in 0 until lc) {
                        val t = tiles.getOrNull(r * lc + cI) ?: continue
                        Box(Modifier.size(tsz).alpha(if (t.gone) 0f else 1f).shake(t.shakes)) {
                            Block(Modifier.fillMaxSize(), color = if (t.sel) pal.selBg else pal.paper, edge = if (t.sel) pal.c("blue") else pal.edge, enabled = !t.gone, onClick = {
                                if (!s.alive || busy || finished || t.gone) return@Block
                                if (t.sel) { t.sel = false; sel.remove(t); return@Block }
                                if (sel.size >= M) return@Block
                                t.sel = true; sel.add(t); Sound.sfx("tick"); msg = ""
                                if (sel.size < M) return@Block
                                busy = true
                                scope.launch {
                                    delay(450)
                                    if (!s.alive) return@launch
                                    val ci = sel[0].c
                                    if (sel.all { it.c == ci }) {
                                        sel.forEach { it.sel = false; it.gone = true }
                                        solved.add(ci); st.getJSONArray("solved").put(ci); Sound.sfx("good"); Speech.say(cats[ci].first)
                                        if (solved.size == K) { st.put("done", true); scope.launch { delay(1200); if (s.alive) finish() } }
                                        Store.save()
                                    } else {
                                        val counts = sel.groupingBy { it.c }.eachCount()
                                        val miss = st.optInt("miss") + 1; st.put("miss", miss); s.mistakes++
                                        Sound.sfx("soft")
                                        sel.forEach { it.sel = false; it.shakes++ }
                                        if (miss >= SORT_MISSES) {
                                            // out of tries: show every group, so she sees what went together
                                            msg = "Out of tries. Here are the groups."
                                            for (c in cats.indices) if (c !in solved) { solved.add(c); st.getJSONArray("solved").put(c) }
                                            tiles.forEach { it.gone = true }
                                            st.put("done", true).put("shown", true); Store.save()
                                            scope.launch { delay(2200); if (s.alive) finish() }
                                        } else msg = (if (counts.values.any { it == M - 1 }) "Nearly. Just one of those is in the wrong group." else "Not a group.") +
                                            " " + (SORT_MISSES - miss).let { if (it == 1) "1 try left." else "$it tries left." }
                                    }
                                    sel.clear(); busy = false
                                }
                            }) { Txt(t.e, body((if (c4) minOf(vmin(11f), 80.dp) else minOf(vmin(13f), 96.dp)).tsp())) }
                        }
                    }
                }
            }
        }
        if (scr.land) Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            grid()
            Column(Modifier.widthIn(max = 440.dp).weight(1f, fill = false), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                bands(); Note(msg, lines = 2.8f); PuzzleEnd(s)
            }
        } else Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
            bands(); Note(msg, lines = 2.8f); grid(); PuzzleEnd(s)
        }
    }

    private fun Modifier.dashedBand(c: Color) = this.dashed(c, 18.dp, 3.dp)
}

/** C. Word garden: common words set the goal; any real word is accepted. */
object GardenPuzzle : GameDef("garden", "Word garden", "forest") {
    override val puzzle = true

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val pal = T.pal; val scr = T.scr
        val p = s.puz!!
        val sets = remember { Dictionary.garden.keys().asSequence().toList().sorted() }
        val st = remember {
            p.optJSONObject("st") ?: run {
                val key = sets[perm(sets.size, 1234)[p.optInt("n") % sets.size]]
                val cm = Dictionary.garden.getString(key).split("|")[0].split(" ")
                JSONObject().put("set", key).put("goal", minOf(listOf(0, 3, 3, 4, 5, 6)[s.level], cm.size - 1)).put("found", JSONArray()).put("done", false)
                    .also { p.put("st", it); Store.save() }
            }
        }
        val set = st.getString("set"); val mid = set[0].toString()
        val parts = Dictionary.garden.getString(set).split("|")
        val common = parts[0].split(" "); val words = common + (parts.getOrNull(1)?.split(" ") ?: emptyList())
        val GOAL = st.getInt("goal")
        val found = remember { mutableStateListOf<String>().apply { addAll(st.getJSONArray("found").strings()) } }
        var cur by remember { mutableStateOf("") }
        var msg by remember { mutableStateOf("") }
        var finished by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        fun finish() {
            finished = true
            val more = common.filter { it !in found }.take(6)
            msg = if (more.isNotEmpty()) "Other words you could make: ${more.joinToString(", ")}." else ""
            s.setPrompt("Brilliant! You made $GOAL words."); Sound.sfx("win"); Nav.puzzleDone(s)
        }
        LaunchedEffect(Unit) { if (st.optBoolean("done")) finish() else s.setPrompt("Make $GOAL words. Always use $mid.") }
        fun check() {
            if (!s.alive || finished || st.optBoolean("done")) return
            val bad = when {
                cur.length < 3 -> "Make it three letters or more."
                !cur.contains(mid) -> "Use the yellow letter too."
                cur in found -> "You have that one already."
                cur !in words && !Dictionary.isWord(cur) -> "That is not a word I know."
                else -> ""
            }
            if (bad.isNotEmpty()) { msg = bad; Sound.sfx("soft"); cur = ""; return }
            found.add(cur); st.getJSONArray("found").put(cur)
            msg = Data.SENT[cur] ?: ""; Speech.say(Data.SENT[cur]?.let { "$cur. $it" } ?: cur); cur = ""
            if (found.size >= GOAL) st.put("done", true)
            Store.save()
            if (st.optBoolean("done")) scope.launch { delay(1100); if (s.alive) finish() } else Sound.sfx("good")
        }
        val order = remember { set.substring(1).map { it.toString() }.sshuffle(seeded(p.optInt("n") + 7)) }
        val letters = listOf(order[0], order[1], mid, order[2], order[3])
        val small = scr.h < 460.dp
        val lsz = if (small) minOf(vmin(13f), 64.dp) else minOf(vmin(15.5f), 120.dp)
        val left = @Composable {
            Column(Modifier.widthIn(min = minOf(scr.w - 32.dp, 340.dp)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.widthIn(max = 440.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val shownList = found.toList() + List(maxOf(0, GOAL - found.size)) { "" }
                    for (r in 0 until (shownList.size + 2) / 3) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (cI in 0 until 3) {
                            val w = shownList.getOrNull(r * 3 + cI)
                            if (w == null) { Box(Modifier.weight(1f)); continue }
                            val fs = clampDp(16.dp, vmin(3.6f), 23.dp)
                            Box(Modifier.weight(1f).heightIn(min = fs * 1.2f + 12.dp).clip(RoundedCornerShape(999.dp))
                                .then(if (w.isEmpty()) Modifier.dashed(pal.muted, 999.dp, 2.dp) else Modifier.background(pal.goodBg).border(2.dp, pal.c("green"), RoundedCornerShape(999.dp)))
                                .padding(horizontal = 6.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                                if (w.isNotEmpty()) BasicText(w, style = body(fs.tsp(), FontWeight.Bold).copy(textAlign = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (!finished) {
                    val es = minOf(vmin(12f), 88.dp)
                    Box(Modifier.widthIn(min = minOf(vmin(60f), 420.dp)).heightIn(min = minOf(vmin(15f), 104.dp)).drawBehind {
                        drawLine(pal.ink, Offset(0f, size.height - 2.5.dp.toPx()), Offset(size.width, size.height - 2.5.dp.toPx()), 5.dp.toPx())
                    }, contentAlignment = Alignment.BottomCenter) {
                        Txt(cur, body(es.tsp(), FontWeight.Bold).copy(letterSpacing = (es * .06f).tsp()))
                    }
                }
                Note(msg, lines = 2.8f)
                PuzzleEnd(s)
            }
        }
        val right = @Composable {
            if (!finished) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    letters.forEach { l ->
                        val isMid = l == mid
                        Block(Modifier.size(lsz), color = if (isMid) pal.c("yellow") else pal.paper, edge = if (isMid) pal.d("yellow") else pal.edge, onClick = {
                            if (!s.alive || finished || cur.length >= 8) return@Block
                            cur += l; msg = ""; Sound.sfx("tick")
                        }) { Txt(l, body((if (small) minOf(vmin(9f), 40.dp) else minOf(vmin(10f), 80.dp)).tsp(), FontWeight.Bold, if (isMid) Color(0xff1f2a44) else pal.ink)) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    ActKey("←") { if (s.alive && !finished) cur = cur.dropLast(1) }
                    ActKey("✓") { check() }
                }
            }
        }
        val tight = Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)
        if (scr.land && scr.w > 700.dp) Row(tight, horizontalArrangement = Arrangement.spacedBy(vmin(4f), Alignment.CenterHorizontally), verticalAlignment = Alignment.Top) { left(); right() }
        else Column(tight, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) { left(); right() }
    }

    @Composable
    private fun ActKey(t: String, onClick: () -> Unit) {
        val pal = T.pal
        Block(Modifier.width(minOf(vmin(24f), 170.dp)).height(minOf(vmin(10f), 70.dp)), color = pal.act, radius = 12.dp, depth = 4.dp, onClick = onClick) {
            Txt(t, display(minOf(vmin(4.4f), 28.dp).tsp(), color = pal.actInk))
        }
    }
}

@Suppress("unused") private val keep = Modifier.graphicsLayer { }
