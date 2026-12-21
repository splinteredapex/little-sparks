package io.github.splinteredapex.littlesparks.data

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * One-off: the old app was a web page inside a WebView, so her settings and progress live in that
 * page's localStorage. Read them once through a hidden WebView (same app, same storage) and keep them.
 */
object Migration {
    private val ORIGINS = listOf("https://splinteredapex.github.io/little-sparks/", "file:///android_asset/index.html")

    @SuppressLint("SetJavaScriptEnabled")
    fun run(activity: Activity, onDone: () -> Unit) {
        if (Store.migrated || Store.hasSaved) { Store.migrated = true; onDone(); return }
        val main = Handler(Looper.getMainLooper())
        val web = try { WebView(activity) } catch (e: Throwable) { Store.migrated = true; onDone(); return }
        var finished = false
        fun finish(json: String?) {
            if (finished) return
            if (json != null && json != "null" && json.startsWith("{")) Store.importJson(json)
            else if (json == null || json == "null") {
                // Nothing at this origin: try the next one before giving up.
            }
            finished = true
            Store.migrated = true
            runCatching { web.destroy() }
            onDone()
        }
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        var i = 0
        web.addJavascriptInterface(object {
            @JavascriptInterface fun got(v: String?) {
                main.post {
                    if ((v == null || v == "null") && ++i < ORIGINS.size) load(web, ORIGINS[i]) else finish(v)
                }
            }
        }, "LS")
        web.webViewClient = WebViewClient()
        load(web, ORIGINS[0])
        main.postDelayed({ finish(null) }, 4000)
    }

    private fun load(web: WebView, origin: String) {
        web.loadDataWithBaseURL(origin,
            "<html><body><script>try{LS.got(localStorage.getItem('${Store.KEY}'))}catch(e){LS.got(null)}</script></body></html>",
            "text/html", "utf-8", null)
    }
}
