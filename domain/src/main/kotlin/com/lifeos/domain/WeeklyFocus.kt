package com.lifeos.domain

import java.time.DayOfWeek
import java.time.LocalDate

data class FocusDefault(val day: DayOfWeek, val subjects: List<String>, val enabled: Boolean = true)

/** Replaces the default for exactly one date. An empty list disables focus on that date. */
data class FocusOverride(val date: LocalDate, val subjects: List<String>)

object WeeklyFocusResolver {
    fun subjectsFor(date: LocalDate, defaults: List<FocusDefault>, overrides: List<FocusOverride>): List<String> {
        overrides.firstOrNull { it.date == date }?.let { return it.subjects }
        return defaults.firstOrNull { it.day == date.dayOfWeek && it.enabled }?.subjects.orEmpty()
    }

    /** Swaps two dates for that week only; defaults are untouched. */
    fun swap(
        a: LocalDate, b: LocalDate, defaults: List<FocusDefault>, overrides: List<FocusOverride>
    ): List<FocusOverride> = listOf(
        FocusOverride(a, subjectsFor(b, defaults, overrides)),
        FocusOverride(b, subjectsFor(a, defaults, overrides))
    )
}
