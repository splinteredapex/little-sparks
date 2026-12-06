package io.github.splinteredapex.littlesparks.games

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import io.github.splinteredapex.littlesparks.ui.Stage
import io.github.splinteredapex.littlesparks.ui.Note

/** Temporary stand-ins while the remaining games are ported. */
open class PendingGame(id: String, name: String, color: String) : GameDef(id, name, color) {
    @Composable
    override fun Round(s: Session, done: (Long) -> Unit) {
        LaunchedEffect(Unit) { s.setPrompt(name) }
        Stage { Note("Coming soon") }
    }
}
object TrolleyGame : PendingGame("trolley", "Shopping trolley", "olive")
object SpotGame : PendingGame("spot", "Spot the difference", "cyan")
object RobotGame : PendingGame("robot", "Robot path", "sky")
object BalloonGame : PendingGame("balloons", "Balloon pop", "magenta")
object BrickGame : PendingGame("bricks", "Brick bash", "indigo")
object RaceGame : PendingGame("race", "Road race", "sky")
object CapyGame : PendingGame("capy", "Capy stack", "brown")
object JigsawGame : PendingGame("jigsaw", "Christmas jigsaw", "red")
