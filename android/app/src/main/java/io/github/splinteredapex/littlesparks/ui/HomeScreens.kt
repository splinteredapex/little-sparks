package io.github.splinteredapex.littlesparks.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.BasicText
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.games.Daily
import io.github.splinteredapex.littlesparks.games.GameDef
import io.github.splinteredapex.littlesparks.games.Games
import io.github.splinteredapex.littlesparks.games.HomeCat
import kotlin.math.ceil
import kotlin.math.roundToInt

val DIFFNAME = listOf("", "Starter", "Easy", "Steady", "Tricky", "Expert")

/** Christmas lights along the bottom of a header, December only. */
@Composable
fun Garland(modifier: Modifier = Modifier) {
    val cols = listOf(Color(0xffe5483d), Color(0xfff3c43b), Color(0xff3ea567), Color(0xff4c97e6))
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        drawRect(Color.White.copy(alpha = .22f), Offset(0f, 3.dp.toPx()), Size(size.width, 2.dp.toPx()))
        val step = 26.dp.toPx(); var x = 0f; var i = 0
        while (x < size.width + step) { drawCircle(cols[i % 4], 4.5.dp.toPx(), Offset(x + 5.dp.toPx(), 7.dp.toPx())); x += step; i++ }
    }
}

@Composable
fun HomeScreen() {
    val xm = Games.isXmas()
    @Suppress("UNUSED_VARIABLE") val r = Store.rev
    // the first visit each day: break the ice to find today's games
    var ice by remember(Store.dayNum()) { mutableStateOf(!Daily.smashed) }
    Box(Modifier.fillMaxSize()) {
        if (ice) IceScreen { ice = false } else DailyHome(xm)
        if (xm) SnowLayer()
        // all of today's games (and the jigsaw) done: one bonus game, any game she likes
        var later by remember { mutableStateOf(false) }
        if (!ice && !later && Daily.allDone && Daily.bonus == null) BonusPop { later = true }
    }
}

/** Today's four games fill the screen; they are the games for today. The seasonal jigsaw is always there too. */
@Composable
private fun DailyHome(xm: Boolean) {
    val pal = T.pal; val scr = T.scr
    val games = Daily.games
    val land = scr.w > scr.h * 1.2f
    val gap = 16.dp
    Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt("❄️ Today’s games", display(clampDp(18.dp, vmin(4.4f), 30.dp).tsp()), align = TextAlign.Start)
            Spacer(Modifier.weight(1f))
            val bonus = Daily.bonus
            if (bonus != null) BonusChip(bonus) else Txt("${Daily.doneCount} of ${games.size} done", body(clampDp(14.dp, vmin(3f), 20.dp).tsp(), color = pal.muted), maxLines = 1)
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val mw = maxWidth; val mh = maxHeight
            if (land) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                val th = minOf((mw - gap * (if (xm) 4 else 3)) / (if (xm) 5 else 4), mh)
                if (xm) XmasDoor(Modifier.weight(1f).fillMaxHeight(), row = false)
                games.forEach { DailyTile(it, th, Modifier.weight(1f).fillMaxHeight(), big = true) }
            } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                if (xm) XmasDoor(Modifier.weight(.45f).fillMaxWidth(), row = true)
                val th = minOf((mw - gap) / 2, (mh - gap * (if (xm) 2 else 1)) / (if (xm) 2.45f else 2f))
                for (r in 0 until 2) Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    games.drop(r * 2).take(2).forEach { DailyTile(it, th, Modifier.weight(1f).fillMaxHeight(), big = true) }
                }
            }
        }
    }
}

@Composable
fun DailyTile(d: GameDef, th: Dp, modifier: Modifier, big: Boolean = false) {
    val pal = T.pal
    val done = Daily.isDone(d.id)
    val ok = Store.canPlay(d.id)
    var shake by remember { mutableIntStateOf(0) }
    // played its two goes today: greyed out so she can see it's resting
    Box(modifier.shake(shake).graphicsLayer { alpha = if (ok) 1f else .5f }) {
        Block(Modifier.fillMaxSize(), color = if (ok) pal.c(d.color) else Color(0xff8a8f98), edge = if (ok) pal.d(d.color) else Color(0xff5c6068), radius = 18.dp, depth = 6.dp, once = true, onClick = {
            if (!Store.canPlay(d.id)) { shake++; Nav.nudge() } else { Sound.sfx("tick"); Nav.start(d, fromHome = true) }
        }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (big) 8.dp else 3.dp, Alignment.CenterVertically)) {
                TileIcon(d.id, th * (if (big) .36f else .4f), th * .26f)
                Txt(d.name, display(clampDp(11.dp, th * (if (big) .12f else .15f), 24.dp).tsp(), color = Color.White), Modifier.padding(horizontal = 4.dp), maxLines = 2)
            }
            if (done) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(th * .26f).clip(androidx.compose.foundation.shape.CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Txt("✓", display((th * .18f).tsp(), color = pal.c("green")))
            }
            if (!ok) Txt("Played twice today", body(clampDp(11.dp, th * .1f, 17.dp).tsp(), FontWeight.Bold, Color.White), Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp, start = 4.dp, end = 4.dp))
        }
    }
}

@Composable
private fun Doors(modifier: Modifier, xm: Boolean) {
    val scr = T.scr
    val land = scr.w > scr.h * 1.2f
    val cats = Games.cats
    val gap = 16.dp
    Column(modifier, verticalArrangement = Arrangement.spacedBy(gap)) {
        if (xm && !land) {
            XmasDoor(Modifier.weight(.5f).fillMaxWidth(), row = true)
        }
        if (land) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
            if (xm) XmasDoor(Modifier.weight(1f).fillMaxHeight(), row = false)
            cats.forEach { CatDoor(it, Modifier.weight(1f).fillMaxHeight()) }
        } else for (r in 0 until 2) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
            for (c in 0 until 2) CatDoor(cats[r * 2 + c], Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun DoorText(icon: String, name: String, sub: String, subColor: Color = Color.White.copy(alpha = .85f), bold: Boolean = false, start: Boolean = false) {
    Txt(icon, body(clampDp(44.dp, vmin(14f), 110.dp).tsp()), maxLines = 1)
    Column(horizontalAlignment = if (start) Alignment.Start else Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Txt(name, display(clampDp(17.dp, vmin(4.4f), 30.dp).tsp(), color = Color.White), align = if (start) TextAlign.Start else TextAlign.Center)
        Txt(sub, body(clampDp(12.dp, vmin(2.8f), 17.dp).tsp(), if (bold) FontWeight.Bold else FontWeight.Normal, subColor), align = if (start) TextAlign.Start else TextAlign.Center)
    }
}

@Composable
private fun CatDoor(cat: HomeCat, modifier: Modifier) {
    val pal = T.pal
    val free = cat.items.count { Store.canPlay(it.id) }
    Box(modifier) {
        Block(Modifier.fillMaxSize(), color = pal.c(cat.c), edge = pal.d(cat.c), once = true, onClick = { Sound.sfx("tick"); Nav.openCategory(cat) }) {
            Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                DoorText(cat.icon, cat.label, "${cat.items.size} games")
            }
            if (free == 0) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = .3f)))
        }
    }
}

@Composable
private fun XmasDoor(modifier: Modifier, row: Boolean) {
    val ok = Store.canPlay("jigsaw")
    var shake by remember { mutableIntStateOf(0) }
    Box(modifier.shake(shake)) {
        Block(Modifier.fillMaxSize(), color = Color(0xffa81c2b), edge = Color(0xff6d0f19), border = 3.dp to Color(0xbff3c43b), once = true,
            onClick = { if (!ok) { shake++; Nav.nudge() } else { Sound.sfx("tick"); Nav.start(io.github.splinteredapex.littlesparks.games.JigsawGame, fromHome = true) } }) {
            // snow on the roof
            Canvas(Modifier.align(Alignment.TopStart).fillMaxWidth().height(16.dp)) {
                val st = 26.dp.toPx(); var x = 13.dp.toPx()
                while (x < size.width + st) { drawCircle(Color.White, 13.dp.toPx(), Offset(x, -3.dp.toPx())); x += st }
            }
            val sub = if (ok) Games.sleepsText() else "Played twice today"
            if (row) Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)) {
                DoorText("🎄", "Christmas jigsaw", sub, Color(0xffffe08a), bold = true, start = true)
            } else Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                DoorText("🎄", "Christmas jigsaw", sub, Color(0xffffe08a), bold = true)
            }
            if (!ok) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = .3f)))
        }
    }
}

/** One global difficulty, 1 to 5, in the header. */
@Composable
fun DiffSlider(modifier: Modifier = Modifier) {
    val pal = T.pal
    @Suppress("UNUSED_VARIABLE") val r = Store.rev
    val v = Store.diff
    fun set(n: Int) {
        if (n == Store.diff) return
        Store.diff = n; Store.s.put("off", org.json.JSONObject()); Store.s.put("streak", org.json.JSONObject()); Store.save()
        Sound.sfx("tick"); Speech.say(DIFFNAME[n], true)
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Txt("Difficulty", display(clampDp(14.dp, vmin(2.6f), 18.dp).tsp(), color = pal.muted), maxLines = 1)
        BoxWithConstraints(Modifier.weight(1f).height(58.dp)) {
            val d = LocalDensity.current
            val pad = 16.dp
            val wPx = with(d) { (maxWidth - pad * 2).toPx() }; val padPx = with(d) { pad.toPx() }
            fun at(x: Float) = (((x - padPx) / wPx) * 4f).roundToInt().coerceIn(0, 4) + 1
            Box(Modifier.fillMaxWidth().height(36.dp).pointerInput(wPx) {
                detectTapGestures { set(at(it.x)) }
            }.pointerInput(wPx) {
                detectDragGestures { ch, _ -> set(at(ch.position.x)) }
            }) {
                Canvas(Modifier.fillMaxSize()) {
                    val y = 20.dp.toPx()
                    drawRoundRect(Brush.horizontalGradient(listOf(pal.c("green"), pal.c("yellow"), pal.c("red"))), Offset(0f, y - 5.dp.toPx()), Size(size.width, 10.dp.toPx()), CornerRadius(5.dp.toPx()))
                    val x = padPx + wPx * (v - 1) / 4f
                    drawCircle(pal.board, 16.dp.toPx(), Offset(x, y)); drawCircle(pal.ink, 12.dp.toPx(), Offset(x, y))
                }
            }
            for (n in 1..5) {
                val x = pad + (maxWidth - pad * 2) * ((n - 1) / 4f)
                Box(Modifier.offset(x = x - 30.dp, y = 34.dp).width(60.dp).tap(once = true) { set(n) }, contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.offset(y = (-3).dp).size(3.dp, 7.dp).background(if (n == v) pal.ink else pal.line, RoundedCornerShape(2.dp)))
                    Txt(DIFFNAME[n], body(clampDp(11.dp, vmin(2.1f), 14.dp).tsp(), if (n == v) FontWeight.Bold else FontWeight.Normal, if (n == v) pal.ink else pal.muted),
                        Modifier.padding(top = 6.dp), maxLines = 1)
                }
            }
        }
    }
}

/** The round home/back/ear buttons. */
@Composable
fun RoundButton(svg: String, modifier: Modifier = Modifier, talking: Boolean = false, onClick: () -> Unit) {
    val pal = T.pal; val scr = T.scr
    val sz = when { scr.h < 460.dp -> 40.dp; scr.h < 760.dp -> 48.dp; else -> 60.dp }
    Block(modifier.size(sz).pulse(talking, 800), color = if (talking) pal.selBg else pal.paper, radius = sz / 2, once = true, onClick = onClick) {
        Svg(svg.tint(pal.ink), Modifier.size(sz / 2))
    }
}

@Composable
fun CategoryScreen(cat: HomeCat) {
    val pal = T.pal
    @Suppress("UNUSED_VARIABLE") val r = Store.rev
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RoundButton(Icons.HOME) { Sound.sfx("tick"); Nav.home() }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    Txt(cat.icon, body(clampDp(25.dp, vmin(6.2f), 40.dp).tsp()))
                    Txt(cat.label, display(clampDp(20.dp, vmin(5f), 32.dp).tsp()))
                }
                Spacer(Modifier.width(56.dp))
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val n = cat.items.size; val gap = 14.dp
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
                            if (k < n) GameTile(cat.items[k], th, Modifier.weight(1f).fillMaxHeight()) else Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        if (Games.isXmas()) SnowLayer()
    }
}

@Composable
private fun GameTile(d: GameDef, th: Dp, modifier: Modifier) {
    val pal = T.pal
    val n = if (d.puzzle) Store.solvedToday(d.id) else 0
    val ok = Store.canPlay(d.id)
    val left = 2 - Store.playsToday(d.id)
    var shake by remember { mutableIntStateOf(0) }
    Box(modifier.shake(shake).graphicsLayer { alpha = if (ok) 1f else .38f }) {
        Block(Modifier.fillMaxSize(), color = pal.c(d.color), edge = pal.d(d.color), once = true, onClick = {
            if (!Store.canPlay(d.id)) { shake++; Nav.nudge() } else { Sound.sfx("tick"); Nav.start(d) }
        }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
                TileIcon(d.id, th * .42f, th * .3f)
                Txt(d.name, display(clampDp(15.dp, th * .13f, 26.dp).tsp(), color = Color.White), Modifier.padding(horizontal = 6.dp))
            }
            if (n > 0) Pill("✓ $n", Modifier.align(Alignment.TopEnd).padding(8.dp, 8.dp))
            if (ok && Store.rotate && left == 1) Pill("1 more go", Modifier.align(Alignment.TopStart).padding(8.dp, 6.dp), small = true)
            if (!ok) Txt("Played twice today", body(clampDp(12.dp, vmin(2.2f), 15.dp).tsp(), color = Color.White), Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
        }
    }
}

@Composable
private fun Pill(text: String, modifier: Modifier, small: Boolean = false) {
    Box(modifier.clip(RoundedCornerShape(999.dp)).background(Color.Black.copy(alpha = .28f)).padding(horizontal = if (small) 8.dp else 10.dp, vertical = if (small) 1.dp else 2.dp)) {
        Txt(text, (if (small) body(clampDp(11.dp, vmin(2.2f), 14.dp).tsp(), color = Color.White) else display(clampDp(13.dp, vmin(2.4f), 18.dp).tsp(), color = Color.White)), maxLines = 1)
    }
}

@Composable
fun TileIcon(id: String, h: Dp, font: Dp) {
    val icons = Games.tileIcon(id)
    Row(Modifier.height(h), horizontalArrangement = Arrangement.spacedBy(h * .15f), verticalAlignment = Alignment.CenterVertically) {
        icons.forEach {
            if (it.startsWith("T:")) Txt(it.drop(2), body(font.tsp(), FontWeight.Bold, Color.White), maxLines = 1)
            else Svg(it, Modifier.size(if (id == "moles") h * 1.15f else h))
        }
    }
}

@Suppress("unused") private val keep = TextAlign.Center

/** The grown-ups button, with a small dot when an app update is ready. */
@Composable
fun GrownUps() {
    androidx.compose.foundation.layout.Box {
        SettingsCog { Nav.parent() }
        if (io.github.splinteredapex.littlesparks.MainActivity.update != null)
            androidx.compose.foundation.layout.Box(
                Modifier.align(Alignment.TopEnd).size(12.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .background(T.pal.c("green"))
            )
    }
}

/**
 * Always at the top: a small logo and the difficulty. A change applies the next time a game
 * starts; a game already going keeps its level.
 */
@Composable
fun TopBar() {
    val pal = T.pal; val scr = T.scr
    @Suppress("UNUSED_VARIABLE") val r = Store.rev
    val xm = Games.isXmas()
    val small = scr.h < 500.dp
    Box(Modifier.fillMaxWidth().background(pal.board)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = if (small) 2.dp else 6.dp, bottom = if (small) 2.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(io.github.splinteredapex.littlesparks.R.mipmap.ic_launcher), "Little Sparks",
                Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { MiniDiff(Modifier.widthIn(max = 520.dp).fillMaxWidth()) }
            if (Nav.scr == Scr.Home) GrownUps()
        }
        if (xm && Nav.scr !is Scr.Play) Garland(Modifier.align(Alignment.BottomStart).offset(y = 8.dp))
    }
}

/** A slim difficulty slider: drag or tap; the level's name shows beside it. */
@Composable
private fun MiniDiff(modifier: Modifier = Modifier) {
    val pal = T.pal
    // The slider keeps its own position as Compose state, read while drawing, so the knob always
    // follows her finger; it re-syncs with the saved level whenever settings change elsewhere.
    val rev = Store.rev
    val pos = remember { mutableIntStateOf(Store.diff) }
    LaunchedEffect(rev) { pos.intValue = Store.diff }
    fun set(n: Int) {
        if (n == pos.intValue) return
        pos.intValue = n
        Store.diff = n; Store.s.put("off", org.json.JSONObject()); Store.s.put("streak", org.json.JSONObject()); Store.save()
        Sound.sfx("tick")
        if (Nav.scr !is Scr.Play) Speech.say(DIFFNAME[n], true)
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Txt(DIFFNAME[pos.intValue], display(clampDp(13.dp, vmin(2.8f), 17.dp).tsp(), color = pal.muted), Modifier.width(clampDp(52.dp, vmin(11f), 70.dp)), maxLines = 1)
        BoxWithConstraints(Modifier.weight(1f).height(40.dp)) {
            val d = LocalDensity.current
            val pad = 12.dp
            val wPx = with(d) { (maxWidth - pad * 2).toPx() }; val padPx = with(d) { pad.toPx() }
            val geo = androidx.compose.runtime.rememberUpdatedState(padPx to wPx)
            fun at(x: Float): Int { val (pp, ww) = geo.value; return (((x - pp) / ww) * 4f).roundToInt().coerceIn(0, 4) + 1 }
            val setter = androidx.compose.runtime.rememberUpdatedState<(Int) -> Unit> { set(it) }
            Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    setter.value(at(down.position.x)); down.consume()
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        setter.value(at(ch.position.x)); ch.consume()
                    }
                }
            }) {
                val y = size.height / 2
                drawRoundRect(Brush.horizontalGradient(listOf(pal.c("green"), pal.c("yellow"), pal.c("red"))), Offset(padPx, y - 4.dp.toPx()), Size(wPx, 8.dp.toPx()), CornerRadius(4.dp.toPx()))
                for (n in 0..4) drawCircle(pal.board.copy(alpha = .6f), 2.5.dp.toPx(), Offset(padPx + wPx * n / 4f, y))
                val x = padPx + wPx * (pos.intValue - 1) / 4f
                drawCircle(pal.board, 12.dp.toPx(), Offset(x, y)); drawCircle(pal.ink, 9.dp.toPx(), Offset(x, y))
            }
        }
    }
}
