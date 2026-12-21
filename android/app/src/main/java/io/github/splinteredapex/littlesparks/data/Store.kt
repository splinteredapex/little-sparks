package io.github.splinteredapex.littlesparks.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Settings and progress, kept on this device only. Same JSON shape as the web app's
 * localStorage key "littlesparks.v2", so her progress carries straight over.
 */
object Store {
    const val KEY = "littlesparks.v2"
    private lateinit var prefs: SharedPreferences
    var s: JSONObject = JSONObject(); private set

    /** Bumped on every change, so screens that show settings redraw. */
    var rev by mutableIntStateOf(0); private set

    fun init(ctx: Context) {
        prefs = ctx.getSharedPreferences("sparks", Context.MODE_PRIVATE)
        load(prefs.getString(KEY, null))
    }

    val hasSaved: Boolean get() = prefs.contains(KEY)
    var migrated: Boolean
        get() = prefs.getBoolean("migrated", false)
        set(v) { prefs.edit().putBoolean("migrated", v).apply() }

    /** Replace everything with settings brought over from the old app. */
    fun importJson(json: String) { load(json); save() }

    private fun load(json: String?) {
        val d = JSONObject("""{"diff":3,"adapt":true,"off":{},"streak":{},"voice":true,"sfx":true,"limit":20,"day":"","used":0,"bonus":0,"theme":"dark","warm":true}""")
        if (json != null) runCatching {
            val r = JSONObject(json)
            r.keys().forEach { k -> d.put(k, r.get(k)) }
        }
        // 2.0.46: the cap moved to 5 goes a day; switch it on once, in case it had been turned off
        if (!d.has("cap5")) { d.put("rotate", true); d.put("cap5", true) }
        s = d
        rev++
    }

    fun save() {
        prefs.edit().putString(KEY, s.toString()).apply()
        rev++
    }

    // ---- simple settings ----
    var diff: Int get() = s.optInt("diff", 3).coerceIn(1, 5); set(v) { s.put("diff", v) }
    var voice: Boolean get() = s.optBoolean("voice", true); set(v) { s.put("voice", v) }
    var sfx: Boolean get() = s.optBoolean("sfx", true); set(v) { s.put("sfx", v) }
    var limit: Int get() = s.optInt("limit", 20); set(v) { s.put("limit", v) }
    var used: Int get() = s.optInt("used", 0); set(v) { s.put("used", v) }
    var bonus: Int get() = s.optInt("bonus", 0); set(v) { s.put("bonus", v) }
    var theme: String get() = s.optString("theme", "dark"); set(v) { s.put("theme", v) }
    var warm: Boolean get() = s.optBoolean("warm", true); set(v) { s.put("warm", v) }
    var voiceName: String get() = s.optString("voiceName", ""); set(v) { s.put("voiceName", v) }
    var rate: Double get() = s.optDouble("rate", 0.95); set(v) { s.put("rate", v) }
    /** Goes per game per day while the cap is on. */
    const val MAX_PLAYS = 5
    /** "Each game 5 times a day" (the web app's S.rotate; missing means on). */
    var rotate: Boolean get() = s.opt("rotate") != false; set(v) { s.put("rotate", v) }

    fun obj(key: String): JSONObject = s.optJSONObject(key) ?: JSONObject().also { s.put(key, it) }
    fun prog(key: String): Int = obj("prog").optInt(key, 0)

    /** Adds one to a progress counter and saves; returns the new count. */
    fun bump(key: String): Int { val p = obj("prog"); val n = p.optInt(key, 0) + 1; p.put(key, n); save(); return n }

    /** Walks a list one step each time it is used (the web app's nextOf). */
    fun <T> nextOf(list: List<T>, key: String): T {
        val p = obj("prog"); val n = p.optInt(key, 0) + 1; p.put(key, n)
        return list[n % list.size]
    }

    // ---- days ----
    private val dateFmt = SimpleDateFormat("EEE MMM dd yyyy", Locale.US)
    fun today(): String = dateFmt.format(Date())
    /** Days since 1970 in local time (the web app's dayNum). */
    fun dayNum(): Long {
        val now = System.currentTimeMillis()
        val t = now + TimeZone.getDefault().getOffset(now)
        return if (t >= 0) t / 86_400_000L else (t - 86_399_999L) / 86_400_000L
    }

    fun rollDay() {
        if (s.optString("day") != today()) {
            s.put("day", today()); used = 0; bonus = 0; save()
        }
    }

    fun limitReached(): Boolean { rollDay(); return limit > 0 && used >= limit * 60 + bonus }

    // ---- two goes a day per game ----
    fun playsToday(id: String): Int {
        val p = s.optJSONObject("plays") ?: return 0
        return if (p.optLong("day") == dayNum()) p.optInt(id, 0) else 0
    }
    fun canPlay(id: String): Boolean = !rotate || playsToday(id) < MAX_PLAYS
    fun countPlay(id: String) {
        var p = s.optJSONObject("plays")
        if (p == null || p.optLong("day") != dayNum()) { p = JSONObject().put("day", dayNum()); s.put("plays", p) }
        p.put(id, p.optInt(id, 0) + 1); save()
    }
    fun clearPlays() { s.remove("plays") }

    // ---- puzzles ----
    fun solvedToday(id: String): Int {
        val t = s.optJSONObject("solved") ?: return 0
        return if (t.optLong("day") == dayNum()) t.optInt(id, 0) else 0
    }
    fun markSolved(id: String) {
        var t = s.optJSONObject("solved")
        if (t == null || t.optLong("day") != dayNum()) { t = JSONObject().put("day", dayNum()); s.put("solved", t) }
        t.put(id, t.optInt(id, 0) + 1)
    }
    /** Each puzzle type walks its own counter; a finished puzzle, or yesterday's, moves on to the next. */
    fun puz(id: String): JSONObject {
        val all = obj("puz")
        val d = dayNum()
        val p = all.optJSONObject(id) ?: JSONObject().put("n", 0).put("day", d).also { all.put(id, it) }
        val st = p.optJSONObject("st")
        if (st != null && (st.optBoolean("done") || p.optLong("day") != d)) { p.put("n", p.optInt("n") + 1); p.remove("st") }
        p.put("day", d)
        return p
    }

    // ---- best scores ----
    fun best(key: String, level: Int): Int = s.optJSONObject(key)?.optInt(level.toString(), 0) ?: 0
    fun setBest(key: String, level: Int, v: Int) { obj(key).put(level.toString(), v) }
}

fun JSONArray.strings(): MutableList<String> = (0 until length()).map { getString(it) }.toMutableList()
fun JSONArray.ints(): MutableList<Int> = (0 until length()).map { getInt(it) }.toMutableList()
