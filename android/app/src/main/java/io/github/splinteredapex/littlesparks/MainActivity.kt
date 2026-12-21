package io.github.splinteredapex.littlesparks

import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets as CInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.data.Migration
import io.github.splinteredapex.littlesparks.data.Store
import io.github.splinteredapex.littlesparks.ui.AllDoneScreen
import io.github.splinteredapex.littlesparks.ui.CategoryScreen
import io.github.splinteredapex.littlesparks.ui.DarkPal
import io.github.splinteredapex.littlesparks.ui.EndScreen
import io.github.splinteredapex.littlesparks.ui.HomeScreen
import io.github.splinteredapex.littlesparks.ui.TopBar
import io.github.splinteredapex.littlesparks.ui.LightPal
import io.github.splinteredapex.littlesparks.ui.Nav
import io.github.splinteredapex.littlesparks.ui.ParentScreen
import io.github.splinteredapex.littlesparks.ui.PlayScreen
import io.github.splinteredapex.littlesparks.ui.Scr
import io.github.splinteredapex.littlesparks.ui.Screen
import io.github.splinteredapex.littlesparks.ui.SparksTheme
import io.github.splinteredapex.littlesparks.ui.UpdateDialog
import io.github.splinteredapex.littlesparks.util.UpdateInfo
import io.github.splinteredapex.littlesparks.util.Updater
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var resumed by mutableStateOf(false)
    private var ready by mutableStateOf(false)
    private var lastCheck = 0L
    private val scope = MainScope()

    /** Set when a newer version is waiting; the grown-ups panel offers it (never shown to her mid-game). */
    companion object { var update by mutableStateOf<UpdateInfo?>(null) }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        hideBars()
        Migration.run(this) { ready = true }
        setContent {
            val dark = Store.rev.let { Store.theme != "light" }
            val pal = if (dark) DarkPal else LightPal
            var showUpdate by androidx.compose.runtime.remember { mutableStateOf(false) }
            BoxWithConstraints(Modifier.fillMaxSize().background(pal.board)) {
                SparksTheme(pal, Screen(maxWidth, maxHeight)) {
                    if (ready) androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(safeArea())) {
                        TopBar()
                        // games size themselves to the space under the bar
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) { SparksTheme(pal, Screen(maxWidth, maxHeight)) {
                        when (val s = Nav.scr) {
                            Scr.Home -> HomeScreen()
                            is Scr.Cat -> CategoryScreen(s.cat)
                            is Scr.Play -> PlayScreen(s.s)
                            is Scr.End -> EndScreen(s.s)
                            Scr.Done -> AllDoneScreen()
                            Scr.Parent -> ParentScreen { update = it; showUpdate = true }
                        }
                        if (showUpdate && Nav.scr == Scr.Parent) update?.let { UpdateDialog(it) { showUpdate = false } }
                        } }
                    }
                    // warm night light: a faint orange wash over everything
                    if (Store.warm) Canvas(Modifier.fillMaxSize()) { drawRect(Color(0xffff9a3c), alpha = .12f, blendMode = BlendMode.Multiply) }
                }
            }
            /** Back: in a game, back to the games; on the home screen, leave the app. */
            BackHandler(enabled = Nav.scr != Scr.Home) { Nav.home() }
            // play time counts while a game is on screen
            LaunchedEffect(Unit) {
                while (true) {
                    delay(1000)
                    if (resumed && Nav.inGame) { Store.rollDay(); Store.used = Store.used + 1; if (Store.used % 10 == 0) Store.save() }
                }
            }
        }
    }

    /**
     * Keeps everything clear of the strip where the phone's status bar slides down (and any camera
     * notch), even while the bars are hidden, so a tap near the top never pulls the bar down.
     */
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun safeArea(): PaddingValues {
        val d = LocalDensity.current
        val dir = LocalLayoutDirection.current
        val bar = CInsets.statusBarsIgnoringVisibility
        val cut = CInsets.displayCutout
        val top = with(d) { maxOf(bar.getTop(d), cut.getTop(d)).toDp() }.coerceAtLeast(24.dp) + 8.dp
        return PaddingValues(
            start = with(d) { cut.getLeft(d, dir).toDp() }, end = with(d) { cut.getRight(d, dir).toDp() },
            top = top,
        )
    }

    private fun hideBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.let {
                it.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); if (hasFocus) hideBars() }

    override fun onResume() {
        super.onResume()
        resumed = true
        hideBars()
        // Look for a new version now and then (the Podhaven pattern), quietly.
        val now = System.currentTimeMillis()
        if (now - lastCheck > 6 * 3600_000L) {
            lastCheck = now
            scope.launch { Updater.check()?.let { update = it } }
        }
    }

    override fun onPause() {
        super.onPause()
        resumed = false
        Speech.hush()
        Store.save()
    }
}
