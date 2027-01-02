package com.lifeos

import android.content.Context
import com.lifeos.domain.Entry
import com.lifeos.domain.Seed
import java.time.DayOfWeek
import java.time.LocalTime
import org.json.JSONArray
import org.json.JSONObject

/** The routine is a small list, so it is kept as JSON on the phone. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("lifeos", Context.MODE_PRIVATE)

    fun entries(): List<Entry> {
        val text = prefs.getString("entries", null) ?: return Seed.entries
        val array = JSONArray(text)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            val days = o.getJSONArray("days")
            Entry(
                o.getLong("id"), o.getString("title"), o.getString("detail"),
                LocalTime.parse(o.getString("start")), LocalTime.parse(o.getString("end")),
                (0 until days.length()).map { DayOfWeek.of(days.getInt(it)) }.toSet(),
                o.getBoolean("notify"), o.getInt("before")
            )
        }
    }

    fun save(entries: List<Entry>) {
        val array = JSONArray()
        entries.forEach { e ->
            array.put(
                JSONObject().put("id", e.id).put("title", e.title).put("detail", e.detail)
                    .put("start", e.start.toString()).put("end", e.end.toString())
                    .put("days", JSONArray(e.days.map { it.value }))
                    .put("notify", e.notify).put("before", e.remindBefore)
            )
        }
        prefs.edit().putString("entries", array.toString()).apply()
    }

    var autoWallpaper: Boolean
        get() = prefs.getBoolean("auto", true)
        set(value) = prefs.edit().putBoolean("auto", value).apply()

    /** What is currently drawn, to avoid rewriting an identical wallpaper. */
    var applied: String?
        get() = prefs.getString("applied", null)
        set(value) = prefs.edit().putString("applied", value).apply()

    var alarmKeys: Set<String>
        get() = prefs.getStringSet("alarms", emptySet()).orEmpty()
        set(value) = prefs.edit().putStringSet("alarms", value).apply()
}
