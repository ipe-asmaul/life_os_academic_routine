package com.lifeos.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** One activity that repeats on [days]. [remindBefore] adds an earlier reminder; 0 means none. */
data class Entry(
    val id: Long, val title: String, val detail: String, val start: LocalTime, val end: LocalTime,
    val days: Set<DayOfWeek>, val notify: Boolean = true, val remindBefore: Int = 0
)

data class Alert(val key: String, val at: LocalDateTime, val title: String, val body: String)

object Routine {
    fun forDate(entries: List<Entry>, date: LocalDate): List<Entry> =
        entries.filter { date.dayOfWeek in it.days }.sortedBy { it.start }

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
                val range = "${e.start} – ${e.end}" + if (e.detail.isBlank()) "" else " · ${e.detail}"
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
