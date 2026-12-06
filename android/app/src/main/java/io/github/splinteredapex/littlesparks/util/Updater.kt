package io.github.splinteredapex.littlesparks.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import io.github.splinteredapex.littlesparks.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class UpdateInfo(val versionCode: Int, val versionName: String, val apkUrl: String, val notes: String)

/**
 * Self-update from the public GitHub repo splinteredapex/Little-sparks-release (the Podhaven pattern):
 * main holds update.json ({"versionCode", "versionName", "apk", "notes"}) and LittleSparks.apk.
 * Android itself refuses an update signed with a different key, so a tampered APK can't replace the app.
 */
object Updater {
    const val MANIFEST_URL = "https://raw.githubusercontent.com/splinteredapex/Little-sparks-release/main/update.json"
    private val quick = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS).build()
    
    suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            // Cache-buster: GitHub's CDN otherwise serves a copy up to 5 minutes old.
            val url = "$MANIFEST_URL?t=${System.currentTimeMillis() / 60_000}"
            quick.newCall(Request.Builder().url(url).header("Cache-Control", "no-cache").build()).execute().use { r ->
                if (!r.isSuccessful) return@withContext null
                val o = JSONObject(r.body!!.string())
                val info = UpdateInfo(o.getInt("versionCode"), o.getString("versionName"), o.getString("apk"), o.optString("notes"))
                info.takeIf { it.versionCode > BuildConfig.VERSION_CODE }
            }
        } catch (e: Exception) { null }
    }

    /**
     * Opens the new APK in the browser; Android's own installer takes it from there. The app itself
     * never downloads or installs anything, so it needs no install permission.
     */
    fun open(context: Context, info: UpdateInfo) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.apkUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
