package com.lifeos

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.lifeos.domain.Routine
import java.time.LocalDateTime
import java.time.ZoneId

/** Brings alarms and the wallpaper in line with the routine. Safe to call at any time. */
object Sync {
    val zone: ZoneId = ZoneId.of("Asia/Dhaka")

    fun run(context: Context): String? {
        schedule(context)
        return if (Store(context).autoWallpaper) Wallpaper.update(context) else null
    }

    @Synchronized
    fun schedule(context: Context, now: LocalDateTime = LocalDateTime.now(zone)) {
        val store = Store(context)
        val manager = context.getSystemService(AlarmManager::class.java)
        val entries = store.entries()
        val keys = mutableSetOf<String>()

        // One PendingIntent per key, so a reminder is replaced and never duplicated.
        fun pending(key: String, title: String? = null, body: String? = null) = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, AlarmReceiver::class.java).setData(Uri.parse("lifeos://alarm/${Uri.encode(key)}"))
                .putExtra("title", title).putExtra("body", body),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        fun set(key: String, at: LocalDateTime, title: String? = null, body: String? = null) {
            keys += key
            val millis = at.atZone(zone).toInstant().toEpochMilli()
            val target = pending(key, title, body)
            if (Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, target)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, target)
            }
        }

        // Alarms due in the last few minutes may not have been delivered yet. Their keys stay
        // listed, so they are not cancelled, but they are not set again.
        val since = now.minusMinutes(5)
        Routine.alerts(entries, since, 3).forEach {
            if (it.at > now) set(it.key, it.at, it.title, it.body) else keys += it.key
        }
        Routine.changes(entries, since, 3).forEach {
            if (it > now) set("refresh:$it", it) else keys += "refresh:$it"
        }
        (store.alarmKeys - keys).forEach { manager.cancel(pending(it)) }
        store.alarmKeys = keys
    }
}
