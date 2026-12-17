package io.github.splinteredapex.littlesparks.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * The grown-ups' way in: a small cog. Tapping it asks for the phone's own unlock (fingerprint,
 * face or PIN, whatever the phone uses). This needs no app permission: the phone's lock screen
 * does the checking. On a phone with no screen lock, holding the cog for 3 seconds opens it.
 */
@Composable
fun SettingsCog(onOpen: () -> Unit) {
    val pal = T.pal
    val ctx = LocalContext.current
    val km = remember { ctx.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager }
    val unlock = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) onOpen()
    }
    val prog = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val sz = 44.dp
    Box(Modifier.size(sz)) {
        Box(
            Modifier.size(sz).clip(CircleShape).border(2.dp, pal.line, CircleShape)
                .drawBehind {
                    if (prog.value > 0f) drawArc(pal.ink, -90f, 360f * prog.value, false, Offset(3.dp.toPx(), 3.dp.toPx()),
                        Size(size.width - 6.dp.toPx(), size.height - 6.dp.toPx()), style = Stroke(3.dp.toPx()))
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        @Suppress("DEPRECATION")
                        val secure = km.isDeviceSecure
                        val job = if (secure) null else scope.launch {
                            prog.snapTo(0f); prog.animateTo(1f, tween(3000, easing = LinearEasing)); prog.snapTo(0f); onOpen()
                        }
                        var up = false
                        while (true) {
                            val ev = awaitPointerEvent()
                            if (ev.changes.none { it.pressed }) { up = true; break }
                        }
                        if (job != null) { if (job.isActive) { job.cancel(); scope.launch { prog.snapTo(0f) } } }
                        else if (up) {
                            @Suppress("DEPRECATION")
                            val i = km.createConfirmDeviceCredentialIntent("Grown-ups", "Unlock to open the grown-ups settings")
                            if (i != null) unlock.launch(i) else onOpen()
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Txt("⚙", body(24.dp.tsp(), color = pal.muted), maxLines = 1)
        }
        if (io.github.splinteredapex.littlesparks.MainActivity.update != null)
            Box(Modifier.align(Alignment.TopEnd).size(12.dp).clip(CircleShape).background(pal.c("green")))
    }
}
