package io.github.splinteredapex.littlesparks.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.caverock.androidsvg.RenderOptions
import com.caverock.androidsvg.SVG
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Touch health: one press, one action. */
object TapGuard {
    @Volatile var lastStamp = 0L
    /** Called when a new screen appears: a tap that started on the old screen must not land on the new one. */
    fun stamp() { lastStamp = SystemClock.uptimeMillis() }
}

/**
 * A press counts when the finger lifts anywhere on or near the control it went down on
 * (small fingers slide, press for a long time, or land on the edge of a button that moves).
 * [once]: buttons that open something or give an answer count once per 350 ms.
 */
fun Modifier.tap(enabled: Boolean = true, once: Boolean = false, onPress: ((Boolean) -> Unit)? = null, onTap: () -> Unit): Modifier = composed {
    val cb by rememberUpdatedState(onTap)
    val pr by rememberUpdatedState(onPress)
    var last by remember { mutableLongStateOf(0L) }
    val d = LocalDensity.current
    val margin = with(d) { 22.dp.toPx() }; val slide = with(d) { 48.dp.toPx() }
    if (!enabled) this else pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val t0 = SystemClock.uptimeMillis()
            if (t0 - TapGuard.lastStamp < 400) return@awaitEachGesture
            pr?.invoke(true)
            var upPos: Offset? = null
            while (true) {
                val ev = awaitPointerEvent()
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                if (!ch.pressed) { upPos = ch.position; ch.consume(); break }
            }
            pr?.invoke(false)
            val p = upPos ?: return@awaitEachGesture
            val now = SystemClock.uptimeMillis()
            if (p.x < -margin || p.y < -margin || p.x > size.width + margin || p.y > size.height + margin) return@awaitEachGesture
            if (abs(p.x - down.position.x) > slide || abs(p.y - down.position.y) > slide || now - t0 > 3000) return@awaitEachGesture
            if (TapGuard.lastStamp > t0) return@awaitEachGesture
            if (once && now - last < 350) return@awaitEachGesture
            last = now
            cb()
        }
    }
}

/** Instant press feedback that lasts at least 130 ms, even for very quick taps. */
class PressState {
    var down by mutableStateOf(false); private set
    private var t0 = 0L
    fun set(v: Boolean, scope: kotlinx.coroutines.CoroutineScope) {
        if (v) { t0 = SystemClock.uptimeMillis(); down = true }
        else { val left = 130 - (SystemClock.uptimeMillis() - t0); if (left <= 0) down = false else scope.launch { delay(left); down = false } }
    }
}

/**
 * The block: the one bold element everything is built from. A rounded face with a solid
 * edge underneath that it presses down into.
 */
@Composable
fun Block(
    modifier: Modifier = Modifier,
    color: Color = T.pal.paper,
    edge: Color = T.pal.edge,
    radius: Dp = 22.dp,
    depth: Dp = 8.dp,
    enabled: Boolean = true,
    once: Boolean = false,
    border: Pair<Dp, Color>? = null,
    brush: androidx.compose.ui.graphics.Brush? = null,
    contentAlignment: Alignment = Alignment.Center,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val ps = remember { PressState() }
    val d = LocalDensity.current
    val down = ps.down && enabled && onClick != null
    val press = if (down) depth * .75f else 0.dp
    val shadow = depth - press
    val shape = RoundedCornerShape(radius)
    var m = modifier
        .graphicsLayer { translationY = with(d) { press.toPx() } }
        .drawBehind {
            val r = CornerRadius(radius.toPx())
            if (shadow > 0.dp) drawRoundRect(edge, topLeft = Offset(0f, shadow.toPx()), size = size, cornerRadius = r)
        }
        .clip(shape)
        .then(if (brush != null) Modifier.background(brush) else Modifier.background(color))
    if (border != null) m = m.border(border.first, border.second, shape)
    if (onClick != null) m = m.tap(enabled, once, onPress = { ps.set(it, scope) }, onTap = onClick)
    Box(m, contentAlignment = contentAlignment, content = content)
}

/** A plain text label. */
@Composable
fun Txt(text: String, style: TextStyle, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Center, maxLines: Int = Int.MAX_VALUE) {
    BasicText(text, modifier, style = style.copy(textAlign = align), maxLines = maxLines)
}

/** Draws an SVG string, scaled to fit. Used for all the web app's drawings. */
@Composable
fun Svg(svg: String, modifier: Modifier = Modifier) {
    val doc = remember(svg) { runCatching { SVG.getFromString(svg) }.getOrNull() }
    Canvas(modifier) {
        val dd = doc ?: return@Canvas
        drawIntoCanvas { c -> dd.renderToCanvas(c.nativeCanvas, RenderOptions().viewPort(0f, 0f, size.width, size.height)) }
    }
}

// ---------- little animations ----------

/** Wobble left and right whenever [trigger] changes (not on first show). */
fun Modifier.shake(trigger: Int, times: Int = 1): Modifier = composed {
    val x = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        repeat(times) {
            x.animateTo(0f, keyframes { durationMillis = 380; -8f at 95; 8f at 285; 0f at 380 })
        }
    }
    val d = LocalDensity.current
    graphicsLayer { translationX = with(d) { x.value.dp.toPx() } }
}

/** A quick bounce in size whenever [trigger] changes. [onStart]: also on first show. */
fun Modifier.pop(trigger: Any?, onStart: Boolean = false, ms: Int = 450): Modifier = composed {
    val s = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(trigger) {
        if (first && !onStart) { first = false; return@LaunchedEffect }
        first = false
        s.snapTo(.9f); s.animateTo(1f, keyframes { durationMillis = ms; 1.08f at (ms * 55 / 100) })
    }
    graphicsLayer { scaleX = s.value; scaleY = s.value }
}

/** Gentle breathing, to show what to tap next. */
fun Modifier.pulse(on: Boolean, ms: Int = 1000, amount: Float = .07f): Modifier = composed {
    if (!on) this else {
        val t = rememberInfiniteTransition(label = "pulse")
        val s by t.animateFloat(1f, 1f + amount, infiniteRepeatable(tween(ms / 2), RepeatMode.Reverse), label = "p")
        graphicsLayer { scaleX = s; scaleY = s }
    }
}

/** A new option grows in where a wrong one was. */
fun Modifier.growIn(on: Boolean): Modifier = composed {
    val p = remember { Animatable(if (on) 0f else 1f) }
    LaunchedEffect(Unit) { if (on) p.animateTo(1f, tween(500)) }
    graphicsLayer {
        val v = p.value
        val sc = if (v < .7f) .2f + v / .7f * .88f else 1.08f - (v - .7f) / .3f * .08f
        scaleX = sc; scaleY = sc; rotationZ = -10f * (1 - v).coerceAtLeast(0f); alpha = (v / .7f).coerceAtMost(1f)
    }
}

/** Falling snow, December only. */
@Composable
fun SnowLayer(modifier: Modifier = Modifier.fillMaxSize()) {
    val t = rememberInfiniteTransition(label = "snow")
    val clock by t.animateFloat(0f, 1000f, infiniteRepeatable(tween(1_000_000, easing = LinearEasing)), label = "c")
    Canvas(modifier) {
        for (i in 0 until 18) {
            val sz = (4 + (i * 7) % 6).dp.toPx()
            val dur = 9f + (i * 5) % 9
            val ph = (((clock + (i * 13) % 17) / dur) % 1f)
            val x0 = size.width * ((i * 37 + 11) % 100) / 100f
            val dx = if (ph < .5f) 14.dp.toPx() * (ph / .5f) else 14.dp.toPx() - 20.dp.toPx() * ((ph - .5f) / .5f)
            val y = -12.dp.toPx() + (size.height * 1.08f) * ph
            drawCircle(Color.White.copy(alpha = .6f), sz / 2, Offset(x0 + dx, y))
        }
    }
}

/** Hold for 3 seconds to open (grown-ups only). */
@Composable
fun HoldButton(label: String, modifier: Modifier = Modifier, big: Boolean = false, onOpen: () -> Unit) {
    val pal = T.pal
    val prog = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val open by rememberUpdatedState(onOpen)
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier
            .clip(shape)
            .border(if (big) 3.dp else 2.dp, pal.line, shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val job = scope.launch {
                        prog.snapTo(0f)
                        prog.animateTo(1f, tween(3000, easing = LinearEasing))
                        prog.snapTo(0f)
                        open()
                    }
                    while (true) {
                        val ev = awaitPointerEvent()
                        if (ev.changes.none { it.pressed }) break
                    }
                    if (job.isActive) { job.cancel(); scope.launch { prog.snapTo(0f) } }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.matchParentSize().drawBehind { drawRect(pal.cell, size = size.copy(width = size.width * prog.value)) })
        Txt(label, body(if (big) clampDp(16.dp, vmin(3f), 20.dp).tsp() else 15.dp.tsp(), color = if (big) pal.ink else pal.muted),
            Modifier.padding(horizontal = if (big) 22.dp else 16.dp, vertical = if (big) 14.dp else 10.dp))
    }
}

/** Fills the remaining space in a Row/Column. */
@Composable fun Spacer1(modifier: Modifier) = Box(modifier)

@Suppress("unused") private fun unusedKeep() { Modifier.fillMaxWidth().fillMaxHeight(); mutableFloatStateOf(0f) }
