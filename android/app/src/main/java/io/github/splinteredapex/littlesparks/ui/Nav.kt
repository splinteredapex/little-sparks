package io.github.splinteredapex.littlesparks.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.games.GameDef
import io.github.splinteredapex.littlesparks.games.Games
import io.github.splinteredapex.littlesparks.games.HomeCat
import io.github.splinteredapex.littlesparks.games.Session

sealed interface Scr {
    data object Home : Scr
    data class Cat(val cat: HomeCat) : Scr
    data class Play(val s: Session) : Scr
    data class End(val s: Session) : Scr
    data object Done : Scr
    data object Parent : Scr
}

/** Which screen is showing, and every way of moving between them. */
object Nav {
    var scr by mutableStateOf<Scr>(Scr.Home); private set
    private var openCat: HomeCat? = null
    /** Shakes the tile that was tapped when a game has had its two goes. */
    var nudged by mutableStateOf(0)

    private fun show(s: Scr) {
        (scr as? Scr.Play)?.s?.alive = false
        TapGuard.stamp()
        scr = s
    }

    val inGame: Boolean get() = scr is Scr.Play

    fun home() {
        val from = scr
        if (from is Scr.Play) {
            val g = from.s
            if (System.currentTimeMillis() - g.t0 >= 45_000) countPlay(g)
        }
        Speech.hush()
        // back from a game goes to the category it came from
        val c = openCat
        if (c != null && from is Scr.Play) { show(Scr.Cat(c)); return }
        openCat = null
        show(Scr.Home)
    }

    fun openCategory(cat: HomeCat) { Speech.hush(); openCat = cat; show(Scr.Cat(cat)) }

    /** After two goes in a row on one game, she picks a different one. */
    fun nudge() {
        nudged++
        Sound.sfx("soft")
        Speech.say("You have played that one twice today. Let’s try a different game!", true)
    }

    fun countPlay(g: Session) {
        if (g.counted) return
        g.counted = true
        Store.countPlay(g.def.id)
    }

    fun start(def: GameDef, fromHome: Boolean = false) {
        if (fromHome) openCat = null
        if (Store.limitReached()) return allDone()
        if (!Store.canPlay(def.id)) { home(); return nudge() }
        val lvl = Store.diff
        val s = Session(def, lvl, if (def.puzzle) 1 else def.rounds(lvl))
        if (def.puzzle) {
            s.puz = Store.puz(def.id)
            Store.save()
        }
        show(Scr.Play(s))
    }

    /** A question was answered: move on, or finish. */
    fun advance(s: Session) {
        if (!s.alive) return
        s.round = s.i
        if (s.round >= s.total) roundEnd(s)
    }

    fun roundEnd(g: Session) {
        countPlay(g)
        io.github.splinteredapex.littlesparks.games.Daily.markDone(g.def.id)
        Store.save()
        if (Store.limitReached()) return allDone()
        show(Scr.End(g))
    }

    /** A puzzle is solved: count it; its own screen shows the end buttons. */
    fun puzzleDone(g: Session) {
        Store.markSolved(g.def.id)
        countPlay(g)
        io.github.splinteredapex.littlesparks.games.Daily.markDone(g.def.id)
        Store.save()
        g.puzzleFinished = true
    }

    fun allDone() {
        Store.save()
        show(Scr.Done)
        Speech.say("All done for today. Time to play something else.")
    }

    fun parent() { Store.rollDay(); Speech.hush(); show(Scr.Parent) }
}
