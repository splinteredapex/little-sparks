package io.github.splinteredapex.littlesparks.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.splinteredapex.littlesparks.data.Store
import java.util.Locale

data class VoiceOpt(val name: String, val label: String)

/** Questions are read aloud with the tablet's own voice. */
object Speech {
    private var tts: TextToSpeech? = null
    @Volatile var ready = false; private set
    /** True while speaking, so the speaker button can pulse. */
    var talking by mutableStateOf(false); private set
    /** Set when a tapped "say it again" can't speak; the prompt flashes instead. */
    var noVoiceFlash by mutableStateOf(0); private set
    private val main = Handler(Looper.getMainLooper())

    fun init(ctx: Context) {
        tts = TextToSpeech(ctx.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val t = tts ?: return@TextToSpeech
                val r = t.setLanguage(Locale.UK)
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) t.setLanguage(Locale.US)
                t.setPitch(1f)
                t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) { main.post { talking = true } }
                    override fun onDone(id: String?) { main.post { talking = false } }
                    @Deprecated("old API") override fun onError(id: String?) { main.post { talking = false } }
                })
                ready = true
                apply()
            }
        }
    }

    /** Apply the grown-ups' choice of voice and speed. */
    fun apply() {
        val t = tts ?: return
        if (!ready) return
        t.setSpeechRate(Store.rate.toFloat().coerceIn(.5f, 1.5f))
        useVoice(Store.voiceName)
    }

    /** Reads text aloud. Without [tapped], it stays quiet when reading aloud is turned off. */
    fun say(text: String, tapped: Boolean = false) {
        if (!Store.voice && !tapped) return
        val t = tts
        if (t == null || !ready) { if (tapped) noVoiceFlash++; return }
        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "q")
    }

    fun hush() { runCatching { tts?.stop() }; talking = false }

    fun status(): String {
        if (!ready) return "The tablet’s voice is still starting. Tap Test voice in a moment."
        val vn = runCatching { tts?.voice?.name }.getOrNull()
        return "Using the tablet’s own voice" + (if (!vn.isNullOrEmpty()) " ($vn)" else "") + "."
    }

    /** How natural a voice is likely to sound: higher quality first, British English preferred, offline preferred. */
    private fun score(v: Voice): Int {
        val l = v.locale ?: return -1
        if (l.language != "en") return -1
        if (v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true) return -1
        var s = v.quality
        if (l.country == "GB") s += 60
        if (!v.isNetworkConnectionRequired) s += 20
        return s
    }

    private fun ranked(): List<Voice> = runCatching { tts?.voices?.filter { score(it) >= 0 }?.sortedByDescending { score(it) } }
        .getOrNull() ?: emptyList()

    private fun useVoice(name: String) {
        runCatching {
            val vs = ranked(); if (vs.isEmpty()) return
            tts?.voice = vs.firstOrNull { it.name == name && name.isNotEmpty() } ?: vs[0]
        }
    }

    fun voices(): List<VoiceOpt> {
        if (!ready) return emptyList()
        return ranked().take(8).mapIndexed { i, v ->
            val l = v.locale
            val c = when (l.country) { "GB" -> "British"; "US" -> "American"; else -> l.getDisplayCountry(Locale.UK) }
            VoiceOpt(v.name, "$c ${i + 1}" + (if (v.quality >= 400) " (clear)" else "") + (if (v.isNetworkConnectionRequired) " (online)" else ""))
        }
    }

    /** Speech for sums: "3 + 4 = 7" is read as "3 plus 4 is 7". */
    fun spoken(s: String) = s.replace(" − ", " take away ").replace(" + ", " plus ").replace(" = ", " is ")
}
