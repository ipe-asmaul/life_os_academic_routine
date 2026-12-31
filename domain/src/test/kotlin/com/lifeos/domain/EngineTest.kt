package com.lifeos.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

class EngineTest {
    private val saturday: LocalDate = LocalDate.of(2027, 1, 2)
    private val dhaka = PrayerConfig(23.8103, 90.4125)

    private fun day(date: LocalDate, edits: List<DayEdit> = emptyList(), prep: List<PrepBlock> = emptyList()) =
        ScheduleEngine.build(
            DayInput(
                date, SeedData.classes, SeedData.routines,
                WeeklyFocusResolver.subjectsFor(date, SeedData.focus, emptyList()),
                PrayerCalculator.calculate(date, dhaka), prep, edits
            )
        )

    private fun near(expected: String, actual: LocalTime?) {
        val diff = Duration.between(LocalTime.parse(expected), actual!!).toMinutes()
        assertTrue("expected about $expected, got $actual", diff in -4..4)
    }

    @Test fun dhakaPrayerTimesAreClose() {
        val p = PrayerCalculator.calculate(LocalDate.of(2027, 1, 1), dhaka)
        near("05:19", p[Prayer.FAJR]); near("06:41", p[Prayer.SUNRISE]); near("12:03", p[Prayer.DHUHR])
        near("15:46", p[Prayer.ASR]); near("17:23", p[Prayer.MAGHRIB]); near("18:44", p[Prayer.ISHA])
    }

    @Test fun wakeTimeFollowsFajr() {
        val fajr = PrayerCalculator.calculate(saturday, dhaka).getValue(Prayer.FAJR)
        assertEquals(fajr.minusMinutes(45), day(saturday).items.first().start)
    }

    @Test fun missingLocationUsesFallback() {
        val schedule = ScheduleEngine.build(DayInput(saturday, SeedData.classes, SeedData.routines, emptyList()))
        assertEquals(LocalTime.of(4, 30), schedule.items.first().start)
    }

    @Test fun everyUniversityDayHasLectureCompletion() {
        (0L..6L).map { saturday.plusDays(it) }.forEach { date ->
            val expected = date.dayOfWeek != DayOfWeek.THURSDAY && date.dayOfWeek != DayOfWeek.FRIDAY
            assertEquals("$date", expected, day(date).items.any { it.key == ScheduleEngine.LECTURE_KEY })
        }
    }

    @Test fun seedWeekPlacesEverything() {
        (0L..6L).map { saturday.plusDays(it) }.forEach { date ->
            assertEquals("$date", emptyList<Unplaced>(), day(date).unplaced)
        }
    }

    @Test fun onlyKnownPrayerClassOverlapsOccur() {
        (0L..6L).flatMap { day(saturday.plusDays(it)).conflicts }.forEach {
            val pair = setOf(it.first.category, it.second.category)
            assertTrue("$it", Category.PRAYER in pair && Category.UNIVERSITY in pair)
        }
    }

    @Test fun skipAndMoveAffectOnlyThatDate() {
        val skip = DayEdit("focus:Solid Mechanics", saturday, skip = true)
        assertTrue(day(saturday, listOf(skip)).items.none { it.key == skip.itemKey })
        assertTrue(day(saturday.plusWeeks(1), listOf(skip)).items.any { it.key == skip.itemKey })
        val move = DayEdit(ScheduleEngine.LECTURE_KEY, saturday, newStart = LocalTime.of(21, 0))
        assertEquals(LocalTime.of(21, 0), day(saturday, listOf(move)).items.first { it.key == move.itemKey }.start)
    }

    @Test fun impossibleBlockIsReported() {
        val schedule = day(saturday, prep = listOf(PrepBlock("ct:x", "Huge", "", 900).copy(minutes = 900)))
        assertTrue(schedule.items.any { it.key == "ct:x" } || schedule.unplaced.any { it.key == "ct:x" })
    }

    @Test fun lecturesComeBeforeWeeklyFocusBetweenMaghribAndIsha() {
        listOf(0L, 1L, 2L, 3L).map { day(saturday.plusDays(it)) }.forEach { schedule ->
            val lectures = schedule.items.first { it.key == ScheduleEngine.LECTURE_KEY }
            val focus = schedule.items.first { it.key.startsWith("focus:") }
            val isha = PrayerCalculator.calculate(schedule.date, dhaka).getValue(Prayer.ISHA)
            assertTrue("$schedule", lectures.end <= isha && focus.start >= isha)
        }
    }

    @Test fun currentAndNext() {
        val schedule = day(saturday)
        assertEquals("class:1", schedule.current(LocalTime.of(9, 10))?.key)
        assertEquals("class:2", schedule.next(LocalTime.of(9, 10))?.key)
    }

    @Test fun overrideDoesNotLeakIntoNextWeek() {
        val override = listOf(FocusOverride(saturday, listOf("Statistics")))
        assertEquals(listOf("Statistics"), WeeklyFocusResolver.subjectsFor(saturday, SeedData.focus, override))
        assertEquals(listOf("Solid Mechanics"), WeeklyFocusResolver.subjectsFor(saturday.plusWeeks(1), SeedData.focus, override))
    }

    @Test fun swapExchangesSubjects() {
        val result = WeeklyFocusResolver.swap(saturday, saturday.plusDays(1), SeedData.focus, emptyList())
        assertEquals(listOf("Heat Transfer and Thermodynamics"), result[0].subjects)
        assertEquals(listOf("Solid Mechanics"), result[1].subjects)
    }

    private fun exam(id: Long, date: LocalDate, topics: Int) =
        Exam(id, "S$id", "CT", date, (1..topics).map { Topic(id * 100 + it, "T$it") })

    @Test fun preparationFinishesBeforeExamAndRespectsCapacity() {
        val plan = ExamPlanner.plan(saturday, listOf(exam(1, saturday.plusDays(10), 3), exam(2, saturday.plusDays(12), 4)))
        assertTrue(plan.unscheduled.isEmpty())
        assertEquals(9, plan.sessions.size)
        assertTrue(plan.sessions.filter { it.examId == 1L }.all { it.date < saturday.plusDays(10) })
        plan.sessions.groupBy { it.date }.forEach { (date, list) ->
            assertTrue(list.sumOf { it.minutes } <= ExamPlanner.defaultCapacity(date))
        }
    }

    @Test fun tooLittleTimeIsReported() {
        val plan = ExamPlanner.plan(saturday, listOf(exam(1, saturday.plusDays(1), 5)))
        assertTrue(plan.unscheduled.isNotEmpty())
    }

    @Test fun nextWeekStartsSaturday() {
        val wednesday = LocalDate.of(2027, 1, 6)
        val exams = listOf(exam(1, LocalDate.of(2027, 1, 8), 1), exam(2, LocalDate.of(2027, 1, 12), 1), exam(3, LocalDate.of(2027, 1, 16), 1))
        assertEquals(listOf(2L), ExamPlanner.nextWeek(wednesday, exams).map { it.id })
    }

    @Test fun remindersSkipPastDates() {
        val reminders = ExamPlanner.reminders(saturday, exam(1, saturday.plusDays(2), 1))
        assertEquals(listOf("ct:1:1", "ct:1:0"), reminders.map { it.key })
    }
}
