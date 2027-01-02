package com.lifeos.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val twelveHour = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

/** 12-hour text with AM or PM. Times are still stored in 24-hour form. */
fun LocalTime.pretty(): String = format(twelveHour)

/** Prayer times the user sets. Linked activities move when these change. */
enum class Prayer(val label: String, val default: LocalTime) {
    PRAYER_I("Prayer - I", LocalTime.of(4, 35)), FAJR("Fajr", LocalTime.of(5, 20)),
    DHUHR("Dhuhr", LocalTime.of(12, 15)), ASR("Asr", LocalTime.of(15, 50)),
    MAGHRIB("Maghrib", LocalTime.of(17, 25)), ISHA("Isha", LocalTime.of(18, 45))
}

/** Classes never move. Prayers only move for classes. Activities also make room for prayers. */
enum class Kind { CLASS, PRAYER, ACTIVITY }

/** One activity that repeats on [days]. [remindBefore] adds an earlier reminder; 0 means none. */
data class Entry(
    val id: Long, val title: String, val detail: String, val start: LocalTime, val end: LocalTime,
    val days: Set<DayOfWeek>, val notify: Boolean = true, val remindBefore: Int = 0,
    val kind: Kind = Kind.ACTIVITY, val follows: Prayer? = null
)

data class Alert(val key: String, val at: LocalDateTime, val title: String, val body: String)

object Routine {
    private const val LAST_MINUTE = 23 * 60 + 59
    private const val SHORTEST = 45

    /** The day as it will actually happen: clashes are resolved by moving the lower-ranked item later. */
    fun forDate(entries: List<Entry>, date: LocalDate): List<Entry> {
        val today = entries.filter { date.dayOfWeek in it.days }
        val placed = today.filter { it.kind == Kind.CLASS }.toMutableList()
        today.filter { it.kind != Kind.CLASS }
            .sortedWith(compareBy({ it.kind }, { it.start }, { it.id }))
            .forEach { placed += place(it, placed) }
        return placed.sortedBy { it.start }
    }

    private fun place(entry: Entry, placed: List<Entry>): Entry {
        var start = entry.start.minutes()
        var length = entry.end.minutes() - start
        while (true) {
            val block = placed.filter { it.start.minutes() < start + length && start < it.end.minutes() }
                .minByOrNull { it.start } ?: break
            val room = block.start.minutes() - start
            // A long activity is shortened to fit before the next block when enough of it remains.
            if (entry.kind == Kind.ACTIVITY && room >= minOf(length, SHORTEST)) length = room
            else start = block.end.minutes()
            if (start + length > LAST_MINUTE) return entry
        }
        return entry.copy(start = time(start), end = time(start + length))
    }

    /** Moves every linked activity by as much as its prayer moved, keeping its gap and length. */
    fun applyPrayerTimes(entries: List<Entry>, old: Map<Prayer, LocalTime>, new: Map<Prayer, LocalTime>): List<Entry> =
        entries.map { e ->
            val prayer = e.follows ?: return@map e
            val delta = new.getValue(prayer).minutes() - old.getValue(prayer).minutes()
            if (delta == 0) return@map e
            val length = e.end.minutes() - e.start.minutes()
            val start = (e.start.minutes() + delta).coerceIn(0, LAST_MINUTE - length)
            e.copy(start = time(start), end = time(start + length))
        }

    fun inOrder(times: Map<Prayer, LocalTime>): Boolean =
        Prayer.values().map { times.getValue(it) }.zipWithNext().all { it.first < it.second }

    private fun LocalTime.minutes() = hour * 60 + minute
    private fun time(minutes: Int) = LocalTime.of(minutes / 60, minutes % 60)

    fun current(entries: List<Entry>, now: LocalDateTime): Entry? =
        forDate(entries, now.toLocalDate()).lastOrNull { now.toLocalTime() >= it.start && now.toLocalTime() < it.end }

    fun overlapping(entries: List<Entry>, candidate: Entry): Entry? = entries.firstOrNull {
        it.id != candidate.id && it.days.any(candidate.days::contains) &&
            it.start < candidate.end && candidate.start < it.end
    }

    /** Notifications due after [now], for today and the next [days] - 1 days. */
    fun alerts(entries: List<Entry>, now: LocalDateTime, days: Int = 2): List<Alert> =
        (0 until days).flatMap { offset ->
            val date = now.toLocalDate().plusDays(offset.toLong())
            forDate(entries, date).filter { it.notify }.flatMap { e ->
                val range = "${e.start.pretty()} – ${e.end.pretty()}" + if (e.detail.isBlank()) "" else " · ${e.detail}"
                val start = Alert("start:$date:${e.id}", date.atTime(e.start), e.title, "Starting now · $range")
                if (e.remindBefore <= 0) listOf(start) else listOf(
                    Alert("soon:$date:${e.id}", date.atTime(e.start).minusMinutes(e.remindBefore.toLong()),
                        e.title, "Starts in ${e.remindBefore} minutes · $range"),
                    start
                )
            }
        }.filter { it.at > now }.sortedBy { it.at }

    /** Moments when the wallpaper must be redrawn: every start and end, and just after midnight. */
    fun changes(entries: List<Entry>, now: LocalDateTime, days: Int = 2): List<LocalDateTime> =
        (0 until days).flatMap { offset ->
            val date = now.toLocalDate().plusDays(offset.toLong())
            forDate(entries, date).flatMap { listOf(date.atTime(it.start), date.atTime(it.end)) } +
                date.plusDays(1).atTime(0, 1)
        }.filter { it > now }.distinct().sorted()
}

/** Fills in the fields that routines saved by version 1.0.0 do not have. */
object Upgrade {
    private val course = Regex("^[A-Z]{2,4} ?\\d{3}.*")

    fun from1(e: Entry): Entry {
        if (course.matches(e.title)) return e.copy(kind = Kind.CLASS)
        val seed = Seed.entries.firstOrNull { it.title == (if (e.title == "Tahajjud") "Prayer - I" else e.title) }
        // Version 1.0.0 stored these already pushed past class. Restore the prayer's own time.
        val pushed = setOf("Dhuhr 13:30", "Dhuhr 12:50", "Asr 17:00")
        val start = if (seed?.follows != null && "${e.title} ${e.start}" in pushed) seed.follows.default else e.start
        val length = java.time.Duration.between(e.start, e.end)
        return e.copy(
            start = start, end = start.plus(length),
            title = if (e.title == "Tahajjud") "Prayer - I" else e.title,
            kind = seed?.kind ?: Kind.ACTIVITY, follows = seed?.follows
        )
    }
}
