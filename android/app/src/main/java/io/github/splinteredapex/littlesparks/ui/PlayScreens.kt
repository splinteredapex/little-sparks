package io.github.splinteredapex.littlesparks.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.games.Games
import io.github.splinteredapex.littlesparks.games.Session
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray

/** The game shell: home, progress dots, say-it-again; the question; the stage. */
@Composable
fun PlayScreen(s: Session) {
    val pal = T.pal; val scr = T.scr
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        Box {
            val p = when { scr.h < 460.dp -> PaddingV(10.dp, 4.dp, 0.dp); scr.h < 760.dp -> PaddingV(12.dp, 8.dp, 2.dp); else -> PaddingV(16.dp, 14.dp, 6.dp) }
            Row(Modifier.fillMaxWidth().padding(start = p.h, end = p.h, top = p.top, bottom = p.bottom), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RoundButton(Icons.HOME) { Nav.home() }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
                    if (scr.h >= 460.dp) for (k in 0 until s.total) Box(Modifier.size(16.dp).clip(CircleShape).background(if (k < s.i) pal.c("green") else pal.cell))
                }
                RoundButton(Icons.EAR, talking = Speech.talking) { Speech.say(s.spoken, true) }
            }
            if (Games.isXmas()) Garland(Modifier.align(Alignment.BottomStart))
        }
        Prompt(s)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            key(s.round) {
                var answered = remember { booleanArrayOf(false) }
                s.def.Round(s) { wait ->
                    if (!s.alive || answered[0]) return@Round
                    answered[0] = true
                    s.i++
                    scope.launch { delay(wait); Nav.advance(s) }
                }
            }
        }
    }
}

private data class PaddingV(val h: Dp, val top: Dp, val bottom: Dp)

@Composable
private fun Prompt(s: Session) {
    val pal = T.pal; val scr = T.scr
    val size = when { scr.h < 460.dp -> 18.dp; scr.h < 760.dp -> clampDp(18.dp, vmin(4.4f), 30.dp); else -> clampDp(22.dp, vmin(5f), 40.dp) }
    val lines = if (scr.land) 1.2f else 2.4f
    val flash = Speech.noVoiceFlash
    val tsize = size.tsp()
    Box(Modifier.fillMaxWidth().heightIn(min = size * lines + 4.dp).padding(horizontal = 16.dp).pop(flash, ms = 500), contentAlignment = Alignment.Center) {
        Txt(s.prompt, display(tsize, color = if (flash > 0 && s.flash != flash) pal.c("yellow") else pal.ink))
    }
    LaunchedEffect(flash) { delay(600); s.flash = flash }
}

/** The usual stage: things spaced evenly down the screen. */
@Composable
fun Stage(modifier: Modifier = Modifier, top: Boolean = false, gap: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    val scr = T.scr
    val pb = if (scr.h < 460.dp) 8.dp else 24.dp
    Column(modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = if (scr.h < 460.dp) 4.dp else 12.dp, bottom = pb),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (top) Arrangement.spacedBy(gap) else Arrangement.SpaceEvenly, content = content)
}

/** A small grey line of text with its place kept, so nothing moves when it appears. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier, lines: Float = 1.4f, color: Color = T.pal.muted) {
    val sz = clampDp(16.dp, vmin(3.4f), 24.dp)
    Box(modifier.heightIn(min = sz * lines * 1.2f), contentAlignment = Alignment.Center) {
        Txt(text, body(sz.tsp(), color = color))
    }
}

/** The "go" button: big, blue, chunky. */
@Composable
fun GoButton(label: String, modifier: Modifier = Modifier, alt: Boolean = false, color: String = "blue", fontSize: Dp = clampDp(20.dp, vmin(4f), 30.dp), padH: Dp = 34.dp, padV: Dp = 18.dp, onClick: () -> Unit) {
    val pal = T.pal
    Block(modifier, color = if (alt) pal.paper else pal.c(color), edge = if (alt) pal.edge else pal.d(color), once = true, onClick = onClick) {
        Txt(label, display(fontSize.tsp(), color = if (alt) pal.ink else Color.White), Modifier.padding(horizontal = padH, vertical = padV))
    }
}

/** Every finished game ends the same way: "Choose a game" on the left, the way onward (green) on the right. */
@Composable
fun EndButtons(label: String, onGo: (() -> Unit)?, modifier: Modifier = Modifier, note: Boolean = true) {
    val fs = clampDp(17.dp, vmin(4.4f), 26.dp)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (onGo == null) {
            if (note) Note("You have played this twice today. Try a different game!")
            GoButton("Choose a game", Modifier.widthIn(max = 280.dp).fillMaxWidth().heightIn(min = 60.dp), fontSize = fs, padH = 8.dp, padV = 10.dp) { Nav.home() }
        } else Row(Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            GoButton("Choose a game", Modifier.weight(1f).heightIn(min = 60.dp), alt = true, fontSize = fs, padH = 8.dp, padV = 10.dp) { Nav.home() }
            GoButton(label, Modifier.weight(1f).heightIn(min = 60.dp), color = "green", fontSize = fs, padH = 8.dp, padV = 10.dp, onClick = onGo)
        }
    }
}

/** 14 -> a picture of 1 ten-stick and 4 ones, plus the words. */
fun placeValueText(n: Int): String {
    val t = n / 10; val o = n % 10
    return if (t > 0) "$n is $t ten" + (if (t > 1) "s" else "") + (if (o > 0) " and $o one" + (if (o > 1) "s" else "") else "") + "."
    else "$n is $o one" + (if (o != 1) "s" else "") + "."
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaceValue(n: Int) {
    val pal = T.pal
    val small = T.scr.h < 640.dp
    val c = if (small) 10.dp else 14.dp
    FlowRow(Modifier.padding(top = 4.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(n / 10) {
            Column(Modifier.clip(RoundedCornerShape(6.dp)).background(pal.cell).padding(3.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(10) { Box(Modifier.size(c).clip(RoundedCornerShape(3.dp)).background(pal.c("blue"))) }
            }
        }
        if (n % 10 > 0) Column(Modifier.padding(3.dp).align(Alignment.Bottom), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val ones = n % 10
            for (r in 0 until (ones + 4) / 5) Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (k in 0 until minOf(5, ones - r * 5)) Box(Modifier.size(c).clip(RoundedCornerShape(3.dp)).background(pal.c("orange")))
            }
        }
    }
}

/** "What you learned": every game ends by showing what she practised. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearnCard(title: String, lines: List<String>, spoken: String, pv: Int? = null) {
    val pal = T.pal
    val fs = clampDp(16.dp, vmin(3.2f), 24.dp)
    Column(Modifier.widthIn(max = minOf(T.scr.w * .92f, 640.dp)).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(pal.paper).padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 16.dp)) {
        Txt(title, display(clampDp(17.dp, vmin(3.2f), 24.dp).tsp(), color = pal.c("yellow")), Modifier.padding(bottom = 6.dp), align = TextAlign.Start)
        if (pv != null) PlaceValue(pv)
        val cols = lines.all { it.length <= 16 }
        if (cols) FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            lines.forEach { Txt("•  $it", body(fs.tsp()), Modifier.width(150.dp), align = TextAlign.Start) }
        } else Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            lines.forEach { Row { Txt("•  ", body(fs.tsp())); Txt(it, body(fs.tsp()), align = TextAlign.Start) } }
        }
        GoButton("Read it to me", Modifier.padding(top = 10.dp), alt = true, fontSize = clampDp(15.dp, vmin(3f), 20.dp), padH = 18.dp, padV = 8.dp) { Speech.say(spoken, true) }
    }
}

@Composable
private fun EndHead(icon: String, title: String, note: String?, withLearn: Boolean) {
    val pal = T.pal
    if (withLearn) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Txt(icon, body(vmin(16f).coerceAtMost(96.dp).tsp()), Modifier.pop(Unit, onStart = true, ms = 600))
        Column {
            Txt(title, display(clampDp(24.dp, vmin(5f), 40.dp).tsp(), FontWeight.SemiBold), align = TextAlign.Start)
            if (note != null) Txt(note, body(clampDp(15.dp, vmin(3f), 22.dp).tsp(), color = pal.muted), align = TextAlign.Start)
        }
    } else {
        Txt(icon, body(vmin(34f).coerceAtMost(220.dp).tsp()), Modifier.pop(Unit, onStart = true, ms = 600))
        Txt(title, display(clampDp(30.dp, vmin(7f), 60.dp).tsp(), FontWeight.SemiBold))
        if (note != null) Txt(note, body(clampDp(18.dp, vmin(3.6f), 28.dp).tsp(), color = pal.muted), Modifier.widthIn(max = 460.dp))
    }
}

@Composable
fun EndScreen(g: Session) {
    val les = g.def.lesson(g)
    val lines = les?.lines ?: g.facts.take(6)
    val title = g.endTitle ?: "Well done!"
    LaunchedEffect(Unit) { Sound.sfx("win"); Speech.say(title) }
    val withLearn = lines.isNotEmpty()
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (withLearn) Arrangement.spacedBy(16.dp) else Arrangement.spacedBy(28.dp, Alignment.CenterVertically)) {
            if (!withLearn) Spacer(Modifier.weight(1f))
            EndHead(g.endIcon ?: "⭐", title, g.endNote, withLearn)
            if (withLearn) LearnCard("What you learned", lines, Speech.spoken(lines.joinToString(" ")), les?.placeValue)
            EndButtons("Play again", if (Store.canPlay(g.def.id)) ({ Nav.start(g.def) }) else null)
            if (!withLearn) Spacer(Modifier.weight(1f))
        }
        if (Games.isXmas()) SnowLayer()
    }
}

@Composable
fun AllDoneScreen() {
    val pal = T.pal
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically)) {
        EndHead("🌙", "All done for today", "Time to play something else.", false)
        Txt("Grown-ups: press and hold to add more time", body(clampDp(14.dp, vmin(2.8f), 18.dp).tsp(), color = pal.muted), Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            listOf(10, 20, 30).forEach { m ->
                HoldButton("+$m minutes", big = true) {
                    Store.rollDay(); Store.bonus = Store.bonus + m * 60; Store.clearPlays(); Store.save(); Sound.sfx("good")
                    Speech.say("$m more minutes. Have fun!", true); Nav.home()
                }
            }
        }
    }
}

// ---------- Today's adventure ----------

@Composable
fun AdvMapScreen(k: Int) {
    val pal = T.pal
    val plan = Games.advPlan()
    val area = Games.ADV_AREAS[plan[k].area]
    LaunchedEffect(Unit) { Speech.say(if (k == 0) "Today’s adventure has 5 stops. Let’s go!" else "Great! Next stop: ${area.first}!") }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 14.dp, 16.dp, 6.dp)) { RoundButton(Icons.HOME) { Nav.home() } }
        Txt(if (k == 0) "Today’s adventure has 5 stops. Let’s go!" else "Great! Next stop: ${area.first}!",
            display(clampDp(22.dp, vmin(5f), 40.dp).tsp()), Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        Stage {
            val st = minOf(vmin(13f), 80.dp)
            Row(Modifier.widthIn(max = 820.dp).fillMaxWidth()) {
                plan.forEachIndexed { i, p ->
                    val a = Games.ADV_AREAS[p.area]
                    val now = i == k; val done = i < k
                    val line = if (done) pal.c("green") else pal.line
                    val last = i == plan.size - 1
                    Column(Modifier.weight(1f).drawBehind {
                        if (!last) {
                            val y = st.toPx() / 2; val x0 = size.width / 2 + st.toPx() / 2 + 4.dp.toPx(); val x1 = size.width * 1.5f - st.toPx() / 2 - 4.dp.toPx()
                            drawLine(line, Offset(x0, y), Offset(x1, y), 5.dp.toPx(), pathEffect = if (done) null else PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 8.dp.toPx())))
                        }
                    }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Block(Modifier.size(st).pulse(now, 1400), color = when { done -> pal.c("green"); now -> pal.selBg; else -> pal.paper }, radius = st / 2, depth = 6.dp,
                            border = if (now) 5.dp to pal.c("yellow") else null) {
                            Txt(if (done) "✓" else a.second, if (done) display(minOf(vmin(7f), 40.dp).tsp(), FontWeight.SemiBold, Color.White) else body(minOf(vmin(7f), 40.dp).tsp(), color = pal.ink.copy(alpha = if (now) 1f else .55f)))
                        }
                        Txt(a.first, display(clampDp(14.dp, vmin(2.8f), 20.dp).tsp(), color = if (i == k) pal.ink else pal.muted))
                    }
                }
            }
            Note("Stop ${k + 1} of ${plan.size}: ${area.second} ${area.first} with ${plan[k].def.name}", color = pal.ink)
            GoButton(if (k == 0) "Let’s go!" else "Go to stop ${k + 1}") { Sound.sfx("tick"); Nav.startStage(plan[k]) }
        }
    }
}

@Composable
fun AdvFinishScreen() {
    val a = Nav.advState()
    val notes = a.optJSONArray("notes") ?: JSONArray()
    val lines = mutableListOf<String>(); val spoken = mutableListOf<String>()
    for (i in 0 until notes.length()) {
        val n = notes.getJSONObject(i); val ar = Games.ADV_AREAS[n.optInt("area")]
        val ls = n.optJSONArray("lines") ?: JSONArray()
        for (j in 0 until ls.length()) lines.add("${ar.second} ${ar.first}: ${ls.getString(j)}")
        if (ls.length() > 0) spoken.add(ls.getString(0))
    }
    LaunchedEffect(Unit) { Sound.sfx("win"); Speech.say("You finished today’s adventure!") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        EndHead("🏅", "Adventure complete!", "Reading, numbers, thinking, memory and making. A new adventure is ready tomorrow.", true)
        LearnCard("What you learned today", lines, Speech.spoken(spoken.joinToString(" ")))
        EndButtons("", null, note = false)
    }
}

@Suppress("unused") private fun keep(b: BoxScope) { Modifier.border(1.dp, Color.Red); LocalDensity }
