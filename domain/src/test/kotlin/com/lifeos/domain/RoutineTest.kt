package com.lifeos.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class RoutineTest {
    private val saturday: LocalDate = LocalDate.of(2027, 1, 2)
    private fun at(h: Int, m: Int): LocalDateTime = saturday.atTime(h, m)

    @Test fun seedHasNoOverlapsOrBackwardTimes() {
        Seed.entries.forEach {
            assertTrue(it.title, it.start < it.end)
            assertNull("${it.title} ${it.days}", Routine.overlapping(Seed.entries, it))
        }
        assertEquals(Seed.entries.size, Seed.entries.map { it.id }.toSet().size)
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
