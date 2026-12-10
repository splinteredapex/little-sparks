package io.github.splinteredapex.littlesparks.games

import android.content.Context
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import io.github.splinteredapex.littlesparks.R
import io.github.splinteredapex.littlesparks.ui.T

/** Fredoka for canvas text, loaded once. */
object CanvasFonts {
    var medium: Typeface = Typeface.DEFAULT; private set
    var semi: Typeface = Typeface.DEFAULT_BOLD; private set
    var bold: Typeface = Typeface.DEFAULT_BOLD; private set
    fun init(ctx: Context) {
        runCatching { ResourcesCompat.getFont(ctx, R.font.fredoka_medium) }.getOrNull()?.let { medium = it }
        runCatching { ResourcesCompat.getFont(ctx, R.font.fredoka_semibold) }.getOrNull()?.let { semi = it; bold = Typeface.create(it, Typeface.BOLD) }
    }
}

/** A thin, canvas-2D-like wrapper over Android's canvas, so the web app's drawing code ports line for line. Units are dp. */
class Ctx(val c: android.graphics.Canvas) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rf = RectF()
    var alpha = 1f

    private fun paint(col: Int, stroke: Float = 0f): Paint {
        p.reset(); p.isAntiAlias = true
        val a = ((col ushr 24) * alpha.coerceIn(0f, 1f)).toInt()
        p.color = (col and 0xFFFFFF) or (a shl 24)
        if (stroke > 0f) { p.style = Paint.Style.STROKE; p.strokeWidth = stroke; p.strokeJoin = Paint.Join.ROUND; p.strokeCap = Paint.Cap.ROUND } else p.style = Paint.Style.FILL
        return p
    }
    fun rr(x: Float, y: Float, w: Float, h: Float, r0: Float): Path {
        val r = minOf(r0, w / 2, h / 2).coerceAtLeast(0f)
        path.reset(); rf.set(x, y, x + w, y + h); path.addRoundRect(rf, r, r, Path.Direction.CW); return path
    }
    fun fill(pth: Path, col: Int) = c.drawPath(pth, paint(col))
    fun stroke(pth: Path, col: Int, w: Float) = c.drawPath(pth, paint(col, w))
    fun fillRR(x: Float, y: Float, w: Float, h: Float, r: Float, col: Int) = fill(rr(x, y, w, h, r), col)
    fun rect(x: Float, y: Float, w: Float, h: Float, col: Int) = c.drawRect(x, y, x + w, y + h, paint(col))
    fun circle(x: Float, y: Float, r: Float, col: Int) = c.drawCircle(x, y, r, paint(col))
    fun ring(x: Float, y: Float, r: Float, col: Int, w: Float) = c.drawCircle(x, y, r, paint(col, w))
    fun oval(cx: Float, cy: Float, rx: Float, ry: Float, col: Int) { rf.set(cx - rx, cy - ry, cx + rx, cy + ry); c.drawOval(rf, paint(col)) }
    /** Rotated ellipse; [rot] in radians, like ctx.ellipse. */
    fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, rot: Float, col: Int) {
        c.save(); c.translate(cx, cy); if (rot != 0f) c.rotate(Math.toDegrees(rot.toDouble()).toFloat())
        rf.set(-rx, -ry, rx, ry); c.drawOval(rf, paint(col)); c.restore()
    }
    /** Stroked arc; angles in radians, clockwise from 3 o'clock, like ctx.arc. */
    fun arc(cx: Float, cy: Float, r: Float, a0: Float, a1: Float, col: Int, w: Float) {
        rf.set(cx - r, cy - r, cx + r, cy + r)
        c.drawArc(rf, Math.toDegrees(a0.toDouble()).toFloat(), Math.toDegrees((a1 - a0).toDouble()).toFloat(), false, paint(col, w))
    }
    fun path(build: Path.() -> Unit): Path { path.reset(); path.build(); return path }
    fun gradient(x: Float, y: Float, w: Float, h: Float, top: Int, bottom: Int) {
        val q = paint(0xFF000000.toInt()); q.shader = android.graphics.LinearGradient(0f, y, 0f, y + h, top, bottom, android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(x, y, x + w, y + h, q); q.shader = null
    }
    fun line(pts: FloatArray, col: Int, w: Float) {
        path.reset(); path.moveTo(pts[0], pts[1]); var i = 2
        while (i + 1 < pts.size) { path.lineTo(pts[i], pts[i + 1]); i += 2 }
        c.drawPath(path, paint(col, w))
    }
    fun poly(pts: FloatArray, col: Int) {
        path.reset(); path.moveTo(pts[0], pts[1]); var i = 2
        while (i + 1 < pts.size) { path.lineTo(pts[i], pts[i + 1]); i += 2 }
        path.close(); c.drawPath(path, paint(col))
    }
    private fun tp(size: Float, weight: Int, col: Int, align: Paint.Align): Paint {
        val q = paint(col); q.textSize = size; q.textAlign = align
        q.typeface = when { weight >= 700 -> CanvasFonts.bold; weight >= 600 -> CanvasFonts.semi; else -> CanvasFonts.medium }
        return q
    }
    /** [base] 'm' = middle, 'a' = alphabetic. */
    fun text(t: String, x: Float, y: Float, size: Float, col: Int, weight: Int = 600, align: Paint.Align = Paint.Align.CENTER, base: Char = 'a') {
        val q = tp(size, weight, col, align)
        val yy = if (base == 'm') y - (q.descent() + q.ascent()) / 2 else y
        c.drawText(t, x, yy, q)
    }
    fun measure(t: String, size: Float, weight: Int = 600): Float = tp(size, weight, 0, Paint.Align.LEFT).measureText(t)
    fun save() = c.save()
    fun restore() = c.restore()
    fun translate(x: Float, y: Float) = c.translate(x, y)
    fun rotate(deg: Float) = c.rotate(deg)
    fun scale(sx: Float, sy: Float) = c.scale(sx, sy)
    fun dashed(x0: Float, y0: Float, x1: Float, y1: Float, col: Int, w: Float, on: Float, off: Float) {
        val q = paint(col, w); q.pathEffect = DashPathEffect(floatArrayOf(on, off), 0f); q.strokeCap = Paint.Cap.BUTT
        c.drawLine(x0, y0, x1, y1, q)
    }
}

fun Color.argb(): Int = toArgb()
fun Int.withA(a: Float): Int = (this and 0xFFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)

/** A real-time game's world: the web app's step() and draw() and pointer handlers. Sizes in dp. */
abstract class World {
    var W = 0f; protected set
    var H = 0f; protected set
    /** Called when the arena gets (or changes) its size; old sizes are 0 the first time. */
    open fun layout(oldW: Float, oldH: Float) {}
    fun resize(w: Float, h: Float) { if (w < 10 || h < 10 || (w == W && h == H)) return; val ow = W; val oh = H; W = w; H = h; layout(ow, oh) }
    abstract fun step(dt: Float)
    abstract fun draw(g: Ctx)
    open fun down(x: Float, y: Float) {}
    open fun move(x: Float, y: Float) {}
    open fun up(x: Float, y: Float) {}
}

/** The web app's .arena: a rounded panel with a canvas that runs [world] every frame while [s] is on screen. */
@Composable
fun Arena(
    s: Session, world: World, modifier: Modifier = Modifier, walled: Boolean = false, bg: Brush? = null,
    maxW: androidx.compose.ui.unit.Dp = 1000.dp, plain: Boolean = false, overlay: @Composable BoxScope.() -> Unit = {},
) {
    val pal = T.pal
    val dens = LocalDensity.current.density
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(world) {
        var last = 0L
        while (s.alive) {
            withFrameNanos { t ->
                val dt = if (last == 0L) 0f else minOf(.033f, (t - last) / 1e9f); last = t
                if (world.W > 0) world.step(dt)
                tick = t
            }
        }
    }
    val shape = RoundedCornerShape(if (walled) 12.dp else 24.dp)
    val sky = pal.c("sky"); val red = Color(0x8CE0584B); val edge = pal.edge
    Box(
        modifier.widthIn(max = maxW).fillMaxWidth().heightIn(min = 240.dp)
            .then(if (walled || plain) Modifier else Modifier.drawBehind { drawRoundRect(edge, topLeft = Offset(0f, 8.dp.toPx()), size = size, cornerRadius = CornerRadius(24.dp.toPx())) })
            .then(if (plain) Modifier else Modifier.clip(shape).then(if (bg != null) Modifier.background(bg) else Modifier.background(pal.paper)))
    ) {
        Canvas(
            Modifier.fillMaxSize()
                .onSizeChanged { world.resize(it.width / dens, it.height / dens) }
                .pointerInput(world) {
                    awaitEachGesture {
                        val d = awaitFirstDown(requireUnconsumed = false)
                        d.consume(); world.down(d.position.x / dens, d.position.y / dens)
                        var id = d.id
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == id } ?: ev.changes.firstOrNull() ?: break
                            id = ch.id
                            if (!ch.pressed) { world.up(ch.position.x / dens, ch.position.y / dens); break }
                            if (ch.positionChange() != Offset.Zero) { ch.consume(); world.move(ch.position.x / dens, ch.position.y / dens) }
                        }
                    }
                }
        ) {
            @Suppress("UNUSED_EXPRESSION") tick
            if (world.W <= 0) return@Canvas
            drawIntoCanvas { cv ->
                val nc = cv.nativeCanvas
                nc.save(); nc.scale(dens, dens)
                world.draw(Ctx(nc))
                nc.restore()
            }
            if (walled) {
                val w3 = 3.dp.toPx(); val r = 12.dp.toPx()
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w3 / 2, size.height); lineTo(w3 / 2, r); quadraticTo(w3 / 2, w3 / 2, r, w3 / 2)
                    lineTo(size.width - r, w3 / 2); quadraticTo(size.width - w3 / 2, w3 / 2, size.width - w3 / 2, r); lineTo(size.width - w3 / 2, size.height)
                }
                drawPath(p, sky, style = androidx.compose.ui.graphics.drawscope.Stroke(w3))
                drawLine(red, Offset(0f, size.height - w3 / 2), Offset(size.width, size.height - w3 / 2), w3,
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(w3 * 3, w3 * 3)))
            }
        }
        overlay()
    }
}

fun clampF(v: Float, a: Float, b: Float): Float = if (v < a) a else if (v > b) b else v
fun rndF(): Float = kotlin.random.Random.nextFloat()
