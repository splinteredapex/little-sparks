package io.github.splinteredapex.littlesparks.games

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.splinteredapex.littlesparks.audio.Speech
import org.json.JSONObject
import kotlin.random.Random

/** What a finished game shows under "What you learned". [visual]: a place-value picture of this number. */
data class Lesson(val lines: List<String>, val placeValue: Int? = null)

/** A game, puzzle or adventure stop. */
abstract class GameDef(val id: String, val name: String, val color: String) {
    open val puzzle: Boolean = false
    /** Questions in one go. */
    open fun rounds(level: Int): Int = 1
    /** Draws one question (or the whole game, for one-round games). Call [done] with how long to wait before moving on. */
    @Composable abstract fun Round(s: Session, done: (Long) -> Unit)
    /** Real-time games describe their own lesson; quiz games list the facts they collected. */
    open fun lesson(s: Session): Lesson? = null
}

/** A stop on today's adventure. */
data class AdvStop(val area: Int, val def: GameDef, val n: Int)

/** One go at a game: the web app's G. */
class Session(val def: GameDef, val level: Int, val total: Int, val adv: AdvStop? = null) {
    /** Questions answered (the dots). */
    var i by mutableIntStateOf(0)
    /** The question on screen; moves on after the answer's pause. */
    var round by mutableIntStateOf(0)
    var mistakes = 0
    val facts = mutableListOf<String>()
    var mix: List<String>? = null
    var prompt by mutableStateOf("")
    var spoken = ""
    var flash by mutableIntStateOf(0)
    val t0 = System.currentTimeMillis()
    var counted = false
    var alive = true
    /** Puzzle state saved with settings (the web app's p.st). */
    var puz: JSONObject? = null
    /** Puzzles: shown when finished, in place of the stage's own buttons. */
    var puzzleFinished by mutableStateOf(false)
    var endTitle: String? = null
    var endIcon: String? = null
    var endNote: String? = null
    /** Numbers real-time games report for their lesson (score, broken, stars...). */
    val stats = mutableMapOf<String, Any>()

    fun setPrompt(text: String, say: String = text) { prompt = text; spoken = say; Speech.say(say) }
    fun addFact(t: String?) { if (t != null && t !in facts) facts.add(t) }
    /** Each go walks a shuffled list of question types, so a go is always a mix. */
    fun fromMix(list: List<String>): String { val m = mix ?: list.shuffled().also { mix = it }; return m[round % m.size] }
    fun num(k: String): Int = (stats[k] as? Int) ?: 0
}

// ---- the web app's little helpers ----
fun rnd(n: Int): Int = Random.nextInt(n)
fun between(a: Int, b: Int): Int = a + rnd(b - a + 1)
fun <T> List<T>.pick(): T = this[rnd(size)]
fun <T> List<T>.sample(n: Int): List<T> = shuffled().take(n)
