package io.github.splinteredapex.littlesparks.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.splinteredapex.littlesparks.BuildConfig
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.util.UpdateInfo
import io.github.splinteredapex.littlesparks.util.Updater
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <V> SegRow(label: String, opts: List<Pair<V, String>>, current: V, onPick: (V) -> Unit) {
    val pal = T.pal
    FlowRow(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.paper).padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Txt(label, body(17.sp, FontWeight.Bold), Modifier.padding(end = 12.dp), align = TextAlign.Start)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            opts.forEach { (v, t) -> SegButton(t, v == current) { onPick(v); Store.save() } }
        }
    }
}

@Composable
private fun SegButton(text: String, on: Boolean, onClick: () -> Unit) {
    val pal = T.pal
    val shape = RoundedCornerShape(12.dp)
    Box(Modifier.clip(shape).background(if (on) pal.ink else pal.paper).border(2.dp, if (on) pal.ink else pal.line, shape)
        .tap(onTap = onClick).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Txt(text, body(15.sp, color = if (on) pal.board else pal.ink))
    }
}

@Composable private fun H3(t: String) = Txt(t, display(20.sp), Modifier.padding(top = 10.dp), align = TextAlign.Start)
@Composable private fun P(t: String) = Txt(t, body(17.sp, color = T.pal.muted), align = TextAlign.Start)

@Composable
fun ParentScreen(onUpdate: (UpdateInfo) -> Unit) {
    val pal = T.pal
    @Suppress("UNUSED_VARIABLE") val r = Store.rev
    var vstat by remember { mutableStateOf(Speech.status()) }
    var ustat by remember { mutableStateOf("Version ${BuildConfig.VERSION_NAME}") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().background(pal.board).padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt("Grown-ups", display(30.sp, FontWeight.SemiBold), Modifier.weight(1f), align = TextAlign.Start)
            GoButton("Back to the games", fontSize = 20.dp, padH = 24.dp, padV = 12.dp) { Nav.home() }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp).widthIn(max = 760.dp).align(Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            H3("App updates")
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.paper).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Txt(ustat, body(17.sp, FontWeight.Bold), Modifier.weight(1f), align = TextAlign.Start)
                SegButton("Check for update", false) {
                    ustat = "Checking…"
                    scope.launch {
                        val u = Updater.check()
                        if (u != null) { ustat = "Version ${BuildConfig.VERSION_NAME}"; onUpdate(u) }
                        else ustat = "Version ${BuildConfig.VERSION_NAME}: up to date"
                    }
                }
            }
            H3("Play time")
            P("Played today: ${Store.used / 60} min. Every game and puzzle can be played as often as she likes until the limit. Then the current round finishes and everything closes for the day.")
            SegRow("Daily limit", listOf(0 to "Off", 10 to "10 min", 15 to "15 min", 20 to "20 min", 30 to "30 min", 45 to "45 min"), Store.limit) { Store.limit = it }
            SegRow("Extra time today", listOf(Store.bonus to "${Store.bonus / 60} min added", Store.bonus + 600 to "Add 10 min"), Store.bonus) {
                if (it > Store.bonus) Store.clearPlays(); Store.bonus = it
            }
            SegRow("Each game ${Store.MAX_PLAYS} times a day", listOf(true to "On", false to "Off"), Store.rotate) { Store.rotate = it }
            H3("Screen")
            SegRow("Colours", listOf("dark" to "Dark", "light" to "Light"), Store.theme) { Store.theme = it }
            SegRow("Warm night light", listOf(true to "On", false to "Off"), Store.warm) { Store.warm = it }
            H3("Sound")
            SegRow("Read questions aloud", listOf(true to "On", false to "Off"), Store.voice) { Store.voice = it }
            val vl = Speech.voices()
            if (vl.size > 1) SegRow("Voice", listOf("" to "Most natural") + vl.map { it.name to it.label }, Store.voiceName) {
                Store.voiceName = it; Speech.apply(); scope.launch { delay(150); Speech.say("Hello! This is how I sound.", true) }
            }
            SegRow("Speaking speed", listOf(.8 to "Slower", .95 to "Normal", 1.1 to "Faster"), Store.rate) { Store.rate = it; Speech.apply() }
            SegRow("Sound effects", listOf(true to "On", false to "Off"), Store.sfx) { Store.sfx = it }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.paper).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Txt("Voice check", body(17.sp, FontWeight.Bold))
                SegButton("Test voice", false) {
                    Speech.say("Hello! I will read the questions out loud.", true)
                    scope.launch { delay(3200); vstat = Speech.status() }
                }
                Txt(vstat, body(15.sp, color = pal.muted), Modifier.weight(1f), align = TextAlign.Start)
            }
            P("The speaker button in every game reads the question again, even when reading aloud is off. Voices come from the tablet. On a Fire tablet, a better voice can be downloaded in the tablet’s text-to-speech settings, then chosen here.")
            H3("Mole pop best scores")
            val bl = (1..5).filter { Store.best("best", it) > 0 }.map { "level $it: ${Store.best("best", it)}" }
            P(if (bl.isNotEmpty()) bl.joinToString(", ") + "." else "No scores yet.")
        }
    }
}
