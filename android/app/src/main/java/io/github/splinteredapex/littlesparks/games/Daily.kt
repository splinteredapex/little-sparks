package io.github.splinteredapex.littlesparks.games

import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.data.strings
import org.json.JSONArray
import org.json.JSONObject

/**
 * Today's four games: one from each kind of game, so a day is always a mix. Within each kind the
 * game that was featured longest ago comes next, so every game gets its turn and none come round
 * too often. The set is kept under the ice until she smashes it.
 */
object Daily {
    private val all: List<GameDef> get() = Games.cats.flatMap { it.items }

    private fun state(): JSONObject {
        val d = Store.dayNum()
        var o = Store.s.optJSONObject("daily")
        if (o == null || o.optLong("day") != d) {
            val last = Store.obj("dailyLast")
            val picks = Games.cats.map { cat ->
                // never featured counts as longest ago; ties broken at random
                cat.items.shuffled().minBy { last.optLong(it.id, Long.MIN_VALUE / 2) }
            }
            picks.forEach { last.put(it.id, d) }
            o = JSONObject().put("day", d).put("ids", JSONArray(picks.map { it.id })).put("done", JSONArray()).put("ice", false)
            Store.s.put("daily", o)
            Store.save()
        }
        return o
    }

    val games: List<GameDef> get() { val ids = state().getJSONArray("ids").strings(); return ids.mapNotNull { id -> all.firstOrNull { it.id == id } } }
    val smashed: Boolean get() = state().optBoolean("ice")
    fun smash() { state().put("ice", true); Store.save() }
    fun isDone(id: String): Boolean = id in state().getJSONArray("done").strings()
    fun markDone(id: String) {
        val o = state()
        if (id == "jigsaw" && !o.optBoolean("jig")) { o.put("jig", true); Store.save() }
        if (id !in o.getJSONArray("ids").strings() || isDone(id)) return
        o.getJSONArray("done").put(id); Store.save()
    }
    val doneCount: Int get() = games.count { isDone(it.id) }

    /** Today's four are finished, and the Christmas jigsaw too when it is out. Earns one bonus game. */
    val allDone: Boolean get() = doneCount == games.size && (!Games.isXmas() || state().optBoolean("jig"))
    /** Every game there is, for the bonus pick. */
    val everyGame: List<GameDef> get() = all
    /** The bonus game she picked today, if she has. */
    val bonus: GameDef? get() { val id = state().optString("bonus"); return all.firstOrNull { it.id == id } }
    fun chooseBonus(id: String) { state().put("bonus", id); Store.save() }

}
