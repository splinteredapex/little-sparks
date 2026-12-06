package io.github.splinteredapex.littlesparks

import android.app.Application
import io.github.splinteredapex.littlesparks.audio.Sound
import io.github.splinteredapex.littlesparks.audio.Speech
import io.github.splinteredapex.littlesparks.data.Store

/** Holds the few app-wide objects: settings, sound and the tablet's voice. */
class SparksApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        io.github.splinteredapex.littlesparks.games.Dictionary.init(this)
        Sound.init(this)
        io.github.splinteredapex.littlesparks.games.CanvasFonts.init(this)
        Speech.init(this)
    }
}
