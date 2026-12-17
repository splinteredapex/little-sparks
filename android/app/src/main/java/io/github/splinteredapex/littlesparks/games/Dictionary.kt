package io.github.splinteredapex.littlesparks.games

import android.content.Context
import org.json.JSONObject

/** The real-word list (3, 4 and 5 letters, packed and sorted) and the word-garden letter sets. */
object Dictionary {
    private val words = HashMap<Int, String>()
    lateinit var garden: JSONObject; private set

    fun init(ctx: Context) {
        for (l in 3..5) words[l] = ctx.assets.open("words$l.txt").bufferedReader().use { it.readText().trim() }
        garden = JSONObject(ctx.assets.open("garden.json").bufferedReader().use { it.readText() })
    }

    fun isWord(w: String): Boolean {
        val d = words[w.length] ?: return false
        val L = w.length
        var lo = 0; var hi = d.length / L - 1
        while (lo <= hi) {
            val m = (lo + hi) ushr 1; val x = d.substring(m * L, m * L + L)
            if (x == w) return true
            if (x < w) lo = m + 1 else hi = m - 1
        }
        return false
    }
}

/** The web app's seeded random numbers (mulberry32), so puzzles come out the same as before. */
fun seeded(seed0: Int): () -> Double {
    var seed = seed0
    return {
        seed += 0x6D2B79F5
        var t = (seed xor (seed ushr 15)) * (1 or seed)
        t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
        ((t xor (t ushr 14)).toLong() and 0xffffffffL) / 4294967296.0
    }
}
fun <T> List<T>.sshuffle(r: () -> Double): List<T> {
    val a = toMutableList()
    for (i in a.size - 1 downTo 1) { val j = (r() * (i + 1)).toInt(); val t = a[i]; a[i] = a[j]; a[j] = t }
    return a
}
fun perm(n: Int, salt: Int): List<Int> = (0 until n).toList().sshuffle(seeded(salt))
