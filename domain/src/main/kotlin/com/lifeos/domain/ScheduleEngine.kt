package com.lifeos.domain

import java.time.LocalDate
import java.time.LocalTime

data class PrepBlock(val key: String, val title: String, val subtitle: String, val minutes: Int)

data class DayInput(
    val date: LocalDate,
    val classes: List<ClassSlot>,
    val routines: List<Routine>,
    val focusSubjects: List<String>,
    val prayers: Map<Prayer, LocalTime>? = null,
    val examPrep: List<PrepBlock> = emptyList(),
    val edits: List<DayEdit> = emptyList()
)

/** Rule-based and deterministic. Times are minutes of one calendar day; nothing wraps past midnight. */
object ScheduleEngine {
    const val LECTURE_KEY = "lectures"
    private const val DAY_END = 23 * 60 + 30
    private val LONG_DAY_END: LocalTime = LocalTime.of(16, 0)

    private data class Request(
        val key: String, val title: String, val subtitle: String, val category: Category,
        val priority: Priority, val from: Int, val to: Int, val minutes: Int, val minMinutes: Int
    )

    fun build(input: DayInput): DaySchedule {
        val edits = input.edits.filter { it.date == input.date }.associateBy { it.itemKey }
        val todays = input.classes.filter { it.day == input.date.dayOfWeek }
        val placed = mutableListOf<ScheduledItem>()
        val requests = mutableListOf<Request>()

        todays.forEach {
            placed += ScheduledItem(
                "class:${it.id}", "${it.courseCode} ${it.courseName}".trim(), it.detail,
                Category.UNIVERSITY, Priority.UNIVERSITY, it.start, it.end
            )
        }

        input.routines.filter { it.enabled && input.date.dayOfWeek in it.days }.forEach { r ->
            val key = "routine:${r.id}"
            val from = r.windowStart.resolve(input.prayers).minuteOfDay()
            if (r.priority == Priority.FIXED) {
                placed += item(key, r.title, "", r.category, r.priority, from, r.minutes)
            } else {
                val to = r.windowEnd.resolve(input.prayers).minuteOfDay()
                requests += Request(key, r.title, "", r.category, r.priority, from, to, r.minutes, r.minMinutes)
            }
        }

        val maghrib = Anchor.Relative(Prayer.MAGHRIB, 15, LocalTime.of(18, 0))
            .resolve(input.prayers).minuteOfDay()
        val longDay = todays.any { it.end >= LONG_DAY_END }

        // Generated from the timetable, so no routine or weekly-focus edit can remove it.
        if (todays.isNotEmpty()) {
            val codes = todays.map { it.courseCode }.distinct()
            val wanted = (codes.size * 30).coerceIn(45, 120)
            requests += Request(
                LECTURE_KEY, "Complete today's lectures", codes.joinToString(), Category.LECTURE_COMPLETION,
                Priority.LECTURE, maghrib, DAY_END, wanted, 45
            )
        }

        input.examPrep.forEach {
            requests += Request(
                it.key, it.title, it.subtitle, Category.CT_PREPARATION, Priority.EXAM,
                if (todays.isEmpty()) 9 * 60 else maghrib, DAY_END, it.minutes, minOf(30, it.minutes)
            )
        }

        input.focusSubjects.forEach { subject ->
            val minutes = if (longDay) 60 else 90
            requests += Request(
                "focus:$subject", subject, "Weekly focus", Category.STUDY, Priority.WEEKLY_FOCUS,
                if (todays.isEmpty()) 9 * 60 else maghrib, DAY_END, minutes, 45
            )
        }

        val unplaced = mutableListOf<Unplaced>()

        // Skips and manual moves are applied before automatic placement.
        placed.removeAll { edits[it.key]?.skip == true }
        placed.replaceAll { apply(it, edits[it.key]) }
        val automatic = requests.filter { edits[it.key]?.skip != true }.filter { r ->
            val edit = edits[r.key]
            val start = edit?.newStart ?: return@filter true
            placed += item(r.key, r.title, r.subtitle, r.category, r.priority, start.minuteOfDay(), edit.newMinutes ?: r.minutes)
            false
        }

        // Stable sort keeps insertion order inside one priority level.
        automatic.sortedBy { it.priority }.forEach { r ->
            val wanted = edits[r.key]?.newMinutes ?: r.minutes
            val slot = if (r.priority == Priority.LECTURE) {
                // Takes the earliest usable gap after Maghrib, even if shorter than ideal, and may
                // leave that window rather than disappear.
                earliest(placed, r.from, r.to, wanted, r.minMinutes)
                    ?: earliest(placed, 6 * 60, DAY_END, wanted, r.minMinutes)
            } else {
                firstFit(placed, r.from, r.to, wanted, minOf(r.minMinutes, wanted))
            }
            if (slot != null) {
                placed += item(r.key, r.title, r.subtitle, r.category, r.priority, slot.first, slot.second)
            } else {
                val suggestions = gaps(placed, 6 * 60, DAY_END)
                    .filter { it.last - it.first >= r.minMinutes }.take(3).map { time(it.first) }
                unplaced += Unplaced(r.key, r.title, wanted, suggestions)
            }
        }

        val sorted = placed.sortedWith(compareBy({ it.start }, { it.priority }))
        val conflicts = sorted.indices.flatMap { i ->
            sorted.drop(i + 1).filter { it.start < sorted[i].end && sorted[i].start < it.end }
                .map { Conflict(sorted[i], it) }
        }
        return DaySchedule(input.date, sorted, conflicts, unplaced)
    }

    private fun apply(i: ScheduledItem, edit: DayEdit?): ScheduledItem {
        if (edit == null) return i
        val start = (edit.newStart ?: i.start).minuteOfDay()
        val length = edit.newMinutes ?: (i.end.minuteOfDay() - i.start.minuteOfDay())
        return i.copy(start = time(start), end = time(start + length))
    }

    private fun item(
        key: String, title: String, subtitle: String, category: Category, priority: Priority, start: Int, minutes: Int
    ) = ScheduledItem(key, title, subtitle, category, priority, time(start), time(start + minutes))

    /** Free ranges as first..last where `last` is the exclusive end minute. */
    private fun gaps(placed: List<ScheduledItem>, from: Int, to: Int): List<IntRange> {
        val result = mutableListOf<IntRange>()
        var cursor = from
        placed.sortedBy { it.start }.forEach {
            val start = it.start.minuteOfDay()
            if (start > cursor && cursor < to) result += cursor..minOf(start, to)
            cursor = maxOf(cursor, it.end.minuteOfDay())
        }
        if (cursor < to) result += cursor..to
        return result
    }

    private fun firstFit(placed: List<ScheduledItem>, from: Int, to: Int, wanted: Int, minimum: Int): Pair<Int, Int>? {
        val free = gaps(placed, from, to)
        free.firstOrNull { it.last - it.first >= wanted }?.let { return it.first to wanted }
        return free.firstOrNull { it.last - it.first >= minimum }?.let { it.first to (it.last - it.first) }
    }

    private fun earliest(placed: List<ScheduledItem>, from: Int, to: Int, wanted: Int, minimum: Int): Pair<Int, Int>? =
        gaps(placed, from, to).firstOrNull { it.last - it.first >= minimum }
            ?.let { it.first to minOf(wanted, it.last - it.first) }

    private fun LocalTime.minuteOfDay() = hour * 60 + minute
    private fun time(minute: Int): LocalTime =
        minute.coerceIn(0, 24 * 60 - 1).let { LocalTime.of(it / 60, it % 60) }
}
