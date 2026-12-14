package io.github.splinteredapex.littlesparks.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.games.Daily
import io.github.splinteredapex.littlesparks.games.GameDef
import kotlin.math.ceil

/**
 * Everything done for today: a pop-out offers one bonus game, picked from every game there is.
 * [onLater] hides it until she next comes back to the home screen.
 */
@Composable
fun BonusPop(onLater: () -> Unit) {
    val pal = T.pal
    val pop = remember { Animatable(.6f) }
    LaunchedEffect(Unit) {
        Sound.sfx("win")
        Speech.say("Bonus game! You finished all of today’s games. Pick any game you like!")
        pop.animateTo(1f, spring(dampingRatio = .55f, stiffness = Spring.StiffnessLow))
    }
    // the scrim swallows taps so nothing underneath opens by accident
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .55f)).pointerInput(Unit) { detectTapGestures { } }, contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(16.dp).widthIn(max = 900.dp).fillMaxWidth().fillMaxHeight(.94f)
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .clip(RoundedCornerShape(26.dp)).background(pal.paper).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Txt("⭐ Bonus Game! ⭐", display(clampDp(24.dp, vmin(6.5f), 44.dp).tsp(), FontWeight.SemiBold, pal.c("red")), maxLines = 1)
            Txt("You did all of today’s games. Pick any game you like!", body(clampDp(14.dp, vmin(3.2f), 20.dp).tsp(), color = pal.muted))
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val list = Daily.everyGame
                val n = list.size; val gap = 10.dp
                val W = maxWidth; val H = maxHeight
                var best = 1; var bs = 0f
                for (c in 1..n) {
                    val rows = ceil(n / c.toFloat()).toInt()
                    val w = (W - gap * (c - 1)) / c; val hh = (H - gap * (rows - 1)) / rows
                    val sz = minOf(w.value, hh.value * 1.25f)
                    if (sz > bs + 1) { bs = sz; best = c }
                }
                val cols = best; val rows = ceil(n / cols.toFloat()).toInt()
                val th = minOf((H - gap * (rows - 1)) / rows, (W - gap * (cols - 1)) / cols * .8f)
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    for (rI in 0 until rows) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        for (cI in 0 until cols) {
                            val k = rI * cols + cI
                            if (k < n) BonusTile(list[k], th, Modifier.weight(1f).fillMaxHeight()) else Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            Txt("Not now", body(clampDp(14.dp, vmin(3f), 18.dp).tsp(), FontWeight.Bold, pal.muted),
                Modifier.clip(RoundedCornerShape(999.dp)).tap { Sound.sfx("tick"); onLater() }.padding(horizontal = 18.dp, vertical = 8.dp), maxLines = 1)
        }
    }
}

@Composable
private fun BonusTile(d: GameDef, th: Dp, modifier: Modifier) {
    val pal = T.pal
    val ok = Store.canPlay(d.id)
    var shake by remember { mutableIntStateOf(0) }
    Box(modifier.shake(shake).graphicsLayer { alpha = if (ok) 1f else .38f }) {
        Block(Modifier.fillMaxSize(), color = if (ok) pal.c(d.color) else Color(0xff8a8f98), edge = if (ok) pal.d(d.color) else Color(0xff5c6068), radius = 16.dp, depth = 5.dp, once = true, onClick = {
            if (!Store.canPlay(d.id)) { shake++; Nav.nudge() }
            else { Sound.sfx("tick"); Daily.chooseBonus(d.id); Nav.start(d, fromHome = true) }
        }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                TileIcon(d.id, th * .36f, th * .26f)
                Txt(d.name, display(clampDp(10.dp, th * .13f, 20.dp).tsp(), color = Color.White), Modifier.padding(horizontal = 4.dp), maxLines = 2)
            }
        }
    }
}

/** After the pick: a small button to play the bonus game again. */
@Composable
fun BonusChip(d: GameDef) {
    val pal = T.pal
    Block(color = pal.c(d.color), edge = pal.d(d.color), radius = 999.dp, depth = 4.dp, once = true, onClick = {
        Sound.sfx("tick"); Nav.start(d, fromHome = true)
    }) {
        Txt("⭐ Bonus: ${d.name}", display(clampDp(13.dp, vmin(3f), 19.dp).tsp(), color = Color.White),
            Modifier.padding(horizontal = 14.dp, vertical = 6.dp), maxLines = 1)
    }
}
