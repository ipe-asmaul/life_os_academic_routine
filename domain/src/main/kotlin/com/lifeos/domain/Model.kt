package com.lifeos.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Declaration order is the scheduling priority: earlier wins. */
enum class Priority { UNIVERSITY, FIXED, EXAM, LECTURE, MANDATORY, WEEKLY_FOCUS, FLEXIBLE, OPTIONAL }

enum class Category {
    PRAYER, QURAN, UNIVERSITY, LECTURE_COMPLETION, STUDY, CT_PREPARATION,
    SESSIONAL, REVISION, BREAK, PERSONAL, SLEEP
}

enum class Prayer { FAJR, SUNRISE, DHUHR, ASR, MAGHRIB, ISHA }

/** A time of day, either on the clock or relative to a prayer (with a clock fallback). */
sealed interface Anchor {
    data class Clock(val time: LocalTime) : Anchor
    data class Relative(val prayer: Prayer, val offsetMinutes: Int, val fallback: LocalTime) : Anchor

    fun resolve(prayers: Map<Prayer, LocalTime>?): LocalTime = when (this) {
        is Clock -> time
        is Relative -> prayers?.get(prayer)?.plusMinutes(offsetMinutes.toLong()) ?: fallback
    }
}

data class ClassSlot(
    val id: Long, val courseCode: String, val courseName: String, val detail: String,
    val day: DayOfWeek, val start: LocalTime, val end: LocalTime
)

/**
 * A recurring activity. A [Priority.FIXED] rule starts exactly at [windowStart].
 * Every other rule is placed in the first free gap between [windowStart] and [windowEnd].
 */
data class Routine(
    val id: Long, val title: String, val category: Category, val priority: Priority,
    val days: Set<DayOfWeek>, val windowStart: Anchor, val windowEnd: Anchor,
    val minutes: Int, val minMinutes: Int = minutes, val enabled: Boolean = true
)

/** A one-date change to any scheduled item. */
data class DayEdit(
    val itemKey: String, val date: LocalDate, val skip: Boolean = false,
    val newStart: LocalTime? = null, val newMinutes: Int? = null
)

data class ScheduledItem(
    val key: String, val title: String, val subtitle: String, val category: Category,
    val priority: Priority, val start: LocalTime, val end: LocalTime
)

data class Conflict(val first: ScheduledItem, val second: ScheduledItem)

/** Something that could not be placed. It is reported, never silently dropped. */
data class Unplaced(val key: String, val title: String, val minutes: Int, val suggestions: List<LocalTime>)

data class DaySchedule(
    val date: LocalDate, val items: List<ScheduledItem>,
    val conflicts: List<Conflict>, val unplaced: List<Unplaced>
) {
    fun current(at: LocalTime): ScheduledItem? =
        items.filter { at >= it.start && at < it.end }.minByOrNull { it.priority }

    fun next(at: LocalTime): ScheduledItem? = items.filter { it.start > at }.minByOrNull { it.start }

    fun overdue(at: LocalTime, finishedKeys: Set<String>): List<ScheduledItem> =
        items.filter { it.end <= at && it.key !in finishedKeys }
}

data class Exam(
    val id: Long, val subject: String, val title: String, val date: LocalDate,
    val topics: List<Topic>,
    val start: LocalTime? = null, val durationMinutes: Int? = null,
    val location: String = "", val notes: String = ""
)

data class Topic(val id: Long, val name: String, val done: Boolean = false, val estimatedMinutes: Int = 60)
