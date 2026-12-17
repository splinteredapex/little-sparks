package io.github.splinteredapex.littlesparks.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import io.github.splinteredapex.littlesparks.ui.Txt
import io.github.splinteredapex.littlesparks.ui.body
import io.github.splinteredapex.littlesparks.ui.tsp
import io.github.splinteredapex.littlesparks.ui.vmin
import androidx.compose.ui.unit.dp

/**
 * Rhyme time: hear a word, find the one that rhymes. Every word has a picture and is read aloud,
 * so she doesn't need to read yet. Harder levels add "which one doesn't rhyme?" and words that
 * start with the same sound, so she has to listen to the end of the word.
 */
object RhymeGame : GameDef("rhyme", "Rhyme time", "pink") {
    private val FAM: List<List<Pair<String, String>>> = listOf(
        listOf("🐱" to "cat", "🎩" to "hat", "🦇" to "bat", "🐀" to "rat"),
        listOf("🐶" to "dog", "🐸" to "frog"),
        listOf("🐝" to "bee", "🌳" to "tree", "🔑" to "key"),
        listOf("🚗" to "car", "⭐" to "star"),
        listOf("🌙" to "moon", "🥄" to "spoon", "🎈" to "balloon"),
        listOf("🐻" to "bear", "🍐" to "pear"),
        listOf("⛵" to "boat", "🐐" to "goat", "🧥" to "coat"),
        listOf("🧦" to "sock", "🕰️" to "clock", "🔒" to "lock"),
        listOf("🐭" to "mouse", "🏠" to "house"),
        listOf("💍" to "ring", "🤴" to "king"),
        listOf("📦" to "box", "🦊" to "fox"),
        listOf("🎂" to "cake", "🐍" to "snake"),
        listOf("🚂" to "train", "🌧️" to "rain"),
        listOf("🐛" to "bug", "☕" to "mug"),
        listOf("🐟" to "fish", "🍽️" to "dish"),
        listOf("🐌" to "snail", "🐋" to "whale"),
    )
    private val MIX = mapOf(
        1 to listOf("match"), 2 to listOf("match"), 3 to listOf("match", "match", "odd"),
        4 to listOf("match", "odd", "tricky"), 5 to listOf("tricky", "odd", "tricky"),
    )
    private var last = ""
    override fun rounds(level: Int) = 6

    private fun opt(w: Pair<String, String>, ok: Boolean) = Opt(w.second, ok) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val e = minOf(vmin(9f), 60.dp)
            Txt(w.first, body(e.tsp()).copy(lineHeight = (e * 1.1f).tsp()), maxLines = 1)
            Txt(w.second, body(minOf(vmin(4.2f), 26.dp).tsp(), FontWeight.Bold), maxLines = 1)
        }
    }
    private fun list(ws: List<String>) = if (ws.size == 1) ws[0] else ws.dropLast(1).joinToString(", ") + " or " + ws.last()

    private fun question(t: String, level: Int): ChoiceSpec {
        if (t == "odd") {
            val fam = FAM.filter { it.size >= 3 && it[0].second != last }.pick(); last = fam[0].second
            val same = fam.sample(3); val other = FAM.filter { it !== fam }.pick().pick()
            val all = (same.map { it to false } + (other to true)).shuffled()
            return ChoiceSpec("Which one does not rhyme?", all.map { opt(it.first, it.second) },
                spoken = "Which one does not rhyme? " + list(all.map { it.first.second }) + "?",
                fact = "${list(same.map { it.second })} rhyme. ${other.second.replaceFirstChar { it.uppercase() }} doesn't.")
        }
        val fam = FAM.filter { it[0].second != last }.pick(); last = fam[0].second
        val pair = fam.sample(2); val word = pair[0]; val good = pair[1]
        val k = if (level == 1) 3 else 4
        val others = FAM.filter { it !== fam }.flatten().shuffled()
        // tricky: wrong answers that start like the word, so only the ending gives it away
        val pool = if (t == "tricky") others.sortedBy { if (it.second[0] == word.second[0]) 0 else 1 } else others
        val wrong = pool.take(k - 1)
        val all = (wrong.map { it to false } + (good to true)).shuffled()
        return ChoiceSpec("Which one rhymes with ${word.second}?", all.map { opt(it.first, it.second) },
            spoken = "Which one rhymes with ${word.second}? " + list(all.map { it.first.second }) + "?",
            show = { Pic(word.first, word.second) },
            fact = "${word.first} ${word.second} and ${good.first} ${good.second} rhyme. They end with the same sound.")
    }

    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        val q = remember { question(s.fromMix(MIX.getValue(s.level)), s.level) }
        ChoiceQ(s, q, done)
    }
}
