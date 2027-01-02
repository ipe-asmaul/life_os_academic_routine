package com.lifeos

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.lifeos.domain.Prayer
import com.lifeos.domain.Seed
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class AppTest {
    private val context: Context = ApplicationProvider.getApplicationContext<Application>()
    private val alarms get() = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms

    @Test fun editsSurviveReload() {
        val changed = Seed.entries.take(2).map { it.copy(title = "Edited ${it.id}", remindBefore = 5) }
        Store(context).save(changed)
        assertEquals(changed, Store(context).entries())
    }

    @Test fun prayerTimesAreSavedAndMoveTheRoutine() {
        val store = Store(context)
        store.savePrayerTimes(store.prayerTimes() + (Prayer.FAJR to LocalTime.of(5, 30)))
        assertEquals(LocalTime.of(5, 30), Store(context).prayerTimes()[Prayer.FAJR])
        assertEquals(LocalTime.of(5, 50), Store(context).entries().first { it.title == "Quran recitation" }.start)
    }

    @Test fun routineSavedByVersionOneIsUpgraded() {
        context.getSharedPreferences("lifeos", Context.MODE_PRIVATE).edit().putString(
            "entries",
            """[{"id":1,"title":"Tahajjud","detail":"","start":"04:35","end":"05:05","days":[6],"notify":true,"before":0}]"""
        ).commit()
        assertEquals("Prayer - I", Store(context).entries().single().title)
    }

    @Test fun schedulingTwiceDoesNotDuplicate() {
        val morning = LocalDate.of(2027, 1, 2).atTime(0, 30)
        Sync.schedule(context, morning)
        val first = alarms.size
        assertTrue(first > 20)
        Sync.schedule(context, morning)
        assertEquals(first, alarms.size)
    }

    @Test fun deletingEverythingCancelsReminders() {
        val morning = LocalDate.of(2027, 1, 2).atTime(0, 30)
        Sync.schedule(context, morning)
        Store(context).save(emptyList())
        Sync.schedule(context, morning)
        // Only the after-midnight wallpaper refreshes remain.
        assertEquals(3, alarms.size)
    }

    @Test fun alarmPostsNotification() {
        AlarmReceiver().onReceive(context, Intent().putExtra("title", "ME 243").putExtra("body", "Starting now"))
        assertEquals(1, shadowOf(context.getSystemService(NotificationManager::class.java)).size())
    }

    @Test fun wallpaperRendersAtScreenSize() {
        val bitmap = Wallpaper.render(Seed.entries, LocalDate.of(2027, 1, 2).atTime(9, 10), 1080, 2400)
        assertEquals(1080, bitmap.width)
        assertEquals(2400, bitmap.height)
    }
}
