package io.github.splinteredapex.littlesparks.games

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.ui.Block
import io.github.splinteredapex.littlesparks.ui.Stage
import io.github.splinteredapex.littlesparks.ui.T
import io.github.splinteredapex.littlesparks.ui.Txt
import io.github.splinteredapex.littlesparks.ui.body
import io.github.splinteredapex.littlesparks.ui.display
import io.github.splinteredapex.littlesparks.ui.growIn
import io.github.splinteredapex.littlesparks.ui.shake
import io.github.splinteredapex.littlesparks.ui.tsp
import io.github.splinteredapex.littlesparks.ui.vmin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 2. Letters */
object LettersGame : GameDef("letters", "Letters", "blue") {
    var lastWord = ""
    fun freshWord(list: List<List<String>>): List<String> { var w: List<String>; var i = 0; do { w = list.pick() } while (w[0] == lastWord && ++i < 8); lastWord = w[0]; return w }
    private val MIX = mapOf(1 to listOf("first"), 2 to listOf("build", "build", "middle"), 3 to listOf("build", "read", "middle", "build"), 4 to listOf("build", "read", "build"), 5 to listOf("build", "read", "build"))
    override fun rounds(level: Int) = if (level == 1) 6 else 5

    private fun first(): ChoiceSpec {
        var w: List<String>; var i = 0; do { w = Data.FIRST.pick() } while (w[1] == lastWord && ++i < 8); lastWord = w[1]
        val bad = when (w[0]) { "c" -> "k"; "k" -> "c"; else -> "" }
        val pool = Data.ABC.filter { it != w[0] && it != bad }.shuffled()
        return ChoiceSpec("What sound does this start with?", (pool.take(3) + w[0]).shuffled().map { ltrOpt(it, it == w[0]) },
            spoken = "What sound does ${w[1]} start with?", show = { Pic(w[2], w[1]) }, spare = pool.subList(3, 8).map { ltrOpt(it) },
            fact = "${w[2]} ${w[1]} starts with ${w[0]}.", word = w[1])
    }

    private fun middle(): ChoiceSpec {
        val w = freshWord(Data.CVC); val v = w[0][1].toString()
        val pool = "aeiou".map { it.toString() }.filter { it != v }.shuffled()
        return ChoiceSpec("What sound is in the middle?", (pool.take(3) + v).shuffled().map { ltrOpt(it, it == v) },
            spoken = "What sound is in the middle of ${w[0]}?", show = { Pic(w[1], w[0]) }, spare = pool.drop(3).map { ltrOpt(it) },
            fact = "${w[1]} ${w[0]} has $v in the middle.", word = w[0])
    }

    private fun read(list: List<List<String>>): ChoiceSpec {
        val w = freshWord(list)
        val same = list.filter { it[0] != w[0] && it[0][0] == w[0][0] }
        val rest = list.filter { it[0] != w[0] && it[0][0] != w[0][0] }
        val all = same.shuffled() + rest.shuffled()
        return ChoiceSpec("Which word matches the picture?", (all.take(3) + listOf(w)).shuffled().map { wordOpt(it[0], it[0] == w[0]) },
            show = { Pic(w[1]) }, spare = all.subList(3, 8).map { wordOpt(it[0]) }, fact = "${w[1]} ${w[0]}", word = w[0])
    }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val plan = remember {
            val t = s.fromMix(MIX.getValue(s.level))
            val list = when (s.level) { 2 -> Data.CVC; 3 -> if (t == "read") Data.W3 else Data.W4; 4 -> Data.W4; else -> Data.W5 }
            when (t) {
                "first" -> first()
                "middle" -> middle()
                "read" -> read(list)
                else -> freshWord(list) to (if (s.level == 3) 0 else 2)
            }
        }
        if (plan is ChoiceSpec) ChoiceQ(s, plan, done)
        else { @Suppress("UNCHECKED_CAST") val p = plan as Pair<List<String>, Int>; SpellQ(s, p.first, p.second, done) }
    }
}

private class LTile(val ch: String, val fresh: Boolean) {
    var used by mutableStateOf(false)
    var wrong by mutableStateOf(false)
    var shakes by mutableIntStateOf(0)
}

/** "What is this? Spell it." Tap the letters in order. */
@Composable
fun SpellQ(s: Session, w: List<String>, extra: Int, done: (Long) -> Unit) {
    val pal = T.pal
    val word = w[0]; val letters = word.map { it.toString() }
    val five = letters.size + extra > 5
    val scope = rememberCoroutineScope()
    val tiles = remember {
        var t = letters + Data.ABC.filter { it !in letters }.sample(extra)
        do { t = t.shuffled() } while (t.take(letters.size).joinToString("") == word)
        mutableStateListOf<LTile>().apply { addAll(t.map { LTile(it, false) }) }
    }
    var pos by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var sentence by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { s.setPrompt("What is this? Spell it.", "What is this? Spell it. Tap the picture to hear the word.") }
    val sz = if (five) minOf(vmin(14.5f), 112.dp) else minOf(vmin(17f), 130.dp)
    val fs = if (five) minOf(vmin(9.5f), 74.dp) else minOf(vmin(11f), 88.dp)
    Stage {
        Pic(w[1], word)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            letters.forEachIndexed { i, ch ->
                val filled = i < pos
                Box(Modifier.size(sz).clip(RoundedCornerShape(18.dp)).then(if (filled) Modifier.background(pal.goodBg).border(4.dp, pal.c("green"), RoundedCornerShape(18.dp)) else Modifier.dashed(pal.muted, 18.dp)),
                    contentAlignment = Alignment.Center) { if (filled) Txt(ch, body(fs.tsp(), FontWeight.Bold)) }
            }
        }
        if (Data.SENT.containsKey(word)) SentenceSlot(word, sentence)
        EqualFlow(tiles.size, 18.dp, cell = sz) { idx, _ ->
            val t = tiles[idx]
            run {
                androidx.compose.runtime.key(t) {
                    Box(Modifier.size(sz).growIn(t.fresh).shake(t.shakes, 2).alpha(if (t.used) .15f else 1f)) {
                        Block(Modifier.fillMaxSize(), color = if (t.wrong) pal.badBg else pal.paper, edge = if (t.wrong) pal.d("red") else pal.edge, enabled = !t.used, onClick = {
                            if (!s.alive || failed || t.used || pos >= letters.size || t.wrong) return@Block
                            if (t.ch == letters[pos]) {
                                t.used = true; pos++
                                if (pos == letters.size) { Sound.sfx("good"); s.addFact("${w[1]} $word"); done(example(word) { sentence = true }) } else Sound.sfx("tick")
                            } else {
                                // a wrong letter ends this word: show the spelling and say it, then move on
                                s.mistakes++; Sound.sfx("soft"); t.wrong = true; t.shakes++; failed = true
                                scope.launch {
                                    delay(800)
                                    if (!s.alive) return@launch
                                    while (pos < letters.size) { val need = letters[pos]; tiles.firstOrNull { !it.used && it.ch == need }?.used = true; pos++; delay(350) }
                                    val spelt = letters.joinToString(", ") { it.uppercase() }
                                    s.setPrompt("Not quite. This is how it's spelt.", "Not quite. $word is spelt $spelt.")
                                    s.addFact("${w[1]} $word")
                                    done(3800)
                                }
                            }
                        }) {
                            Txt(t.ch, body(fs.tsp(), FontWeight.Bold))
                            if (t.wrong) Txt("✗", display(minOf(vmin(6f), 32.dp).tsp(), FontWeight.SemiBold, pal.c("red")), Modifier.align(Alignment.TopEnd))
                        }
                    }
                }
            }
        }
    }
}
