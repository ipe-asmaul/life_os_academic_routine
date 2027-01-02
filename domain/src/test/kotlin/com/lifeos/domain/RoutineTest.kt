package com.lifeos.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class RoutineTest {
    private val saturday: LocalDate = LocalDate.of(2027, 1, 2)
    private fun at(h: Int, m: Int): LocalDateTime = saturday.atTime(h, m)

    private val week = (0L..6L).map { saturday.plusDays(it) }
    private val defaults = Prayer.values().associateWith { it.default }

    private fun noOverlaps(entries: List<Entry>) = week.forEach { date ->
        Routine.forDate(entries, date).zipWithNext().forEach { (a, b) ->
            assertTrue("$date: ${a.title} ${a.end} / ${b.title} ${b.start}", a.end <= b.start)
        }
    }

    private fun on(date: LocalDate, title: String, entries: List<Entry> = Seed.entries) =
        Routine.forDate(entries, date).first { it.title == title }

    @Test fun builtWeekHasNoOverlaps() {
        Seed.entries.forEach { assertTrue(it.title, it.start < it.end) }
        assertEquals(Seed.entries.size, Seed.entries.map { it.id }.toSet().size)
        noOverlaps(Seed.entries)
        assertTrue(Seed.entries.none { it.title == "Tahajjud" })
    }

    @Test fun prayersWaitForClasses() {
        assertEquals(LocalTime.of(13, 30), on(saturday, "Dhuhr").start)
        assertEquals(LocalTime.of(17, 0), on(saturday, "Asr").start)
        assertEquals(LocalTime.of(15, 50), on(saturday.plusDays(1), "Asr").start)
    }

    @Test fun activitiesMoveWithPrayersAndClassesStay() {
        val later = defaults + (Prayer.MAGHRIB to LocalTime.of(18, 5)) + (Prayer.ISHA to LocalTime.of(19, 30))
        val moved = Routine.applyPrayerTimes(Seed.entries, defaults, later)
        assertEquals(LocalTime.of(18, 20), on(saturday, "Complete today's lectures", moved).start)
        assertEquals(LocalTime.of(20, 20), on(saturday, "Solid Mechanics", moved).start)
        assertEquals(on(saturday, "ME 243"), on(saturday, "ME 243", moved))
        noOverlaps(moved)
    }

    @Test fun changingBackRestoresTheRoutine() {
        val later = defaults + (Prayer.FAJR to LocalTime.of(5, 45))
        val there = Routine.applyPrayerTimes(Seed.entries, defaults, later)
        assertEquals(Seed.entries, Routine.applyPrayerTimes(there, later, defaults))
    }

    @Test fun lecturesShortenInsteadOfJumpingPastIsha() {
        val later = defaults + (Prayer.MAGHRIB to LocalTime.of(17, 35))
        val lectures = on(saturday, "Complete today's lectures", Routine.applyPrayerTimes(Seed.entries, defaults, later))
        assertEquals(LocalTime.of(17, 50), lectures.start)
        assertEquals(LocalTime.of(18, 45), lectures.end)
    }

    @Test fun timesReadAsTwelveHour() {
        assertEquals("12:00 AM", LocalTime.MIDNIGHT.pretty())
        assertEquals("12:15 PM", LocalTime.of(12, 15).pretty())
        assertEquals("5:25 PM", LocalTime.of(17, 25).pretty())
        assertTrue(Routine.alerts(Seed.entries, at(8, 0)).first().body.contains("9:00 AM – 9:50 AM"))
    }

    @Test fun oldSavedRoutineIsUpgraded() {
        fun old(title: String) = Upgrade.from1(Seed.entries.first().copy(title = title, kind = Kind.ACTIVITY, follows = null))
        assertEquals("Prayer - I", old("Tahajjud").title)
        assertEquals(Prayer.PRAYER_I, old("Tahajjud").follows)
        assertEquals(Kind.CLASS, old("ME 243").kind)
        assertEquals(Prayer.ISHA, old("Statistics").follows)
        val asr = Upgrade.from1(
            Seed.entries.first { it.title == "Asr" }.copy(start = LocalTime.of(17, 0), end = LocalTime.of(17, 20), follows = null)
        )
        assertEquals(LocalTime.of(15, 50), asr.start)
        assertEquals(LocalTime.of(16, 10), asr.end)
    }

    @Test fun currentFollowsTheClock() {
        assertEquals("ME 243", Routine.current(Seed.entries, at(9, 10))?.title)
        assertNull(Routine.current(Seed.entries, at(7, 30)))
    }

    @Test fun alertsIncludeEarlyReminderAndOnlyFutureTimes() {
        val alerts = Routine.alerts(Seed.entries, at(8, 55))
        assertTrue(alerts.all { it.at > at(8, 55) })
        assertEquals(at(9, 0), alerts.first().at)
        assertTrue(alerts.any { it.at == at(9, 50) && it.title == "ME 265" })
        assertEquals(alerts.size, alerts.map { it.key }.toSet().size)
    }

    @Test fun mutedEntriesDoNotAlert() {
        val muted = Seed.entries.map { it.copy(notify = false) }
        assertTrue(Routine.alerts(muted, at(0, 0)).isEmpty())
    }

    @Test fun wallpaperChangesAtBoundariesAndMidnight() {
        val changes = Routine.changes(Seed.entries, at(9, 10))
        assertEquals(at(9, 50), changes.first())
        assertTrue(saturday.plusDays(1).atTime(LocalTime.of(0, 1)) in changes)
    }
}
