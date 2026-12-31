package com.lifeos.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

data class PrepSession(val examId: Long, val topicId: Long?, val label: String, val date: LocalDate, val minutes: Int)
data class PrepPlan(val sessions: List<PrepSession>, val unscheduled: List<PrepSession>)
data class Reminder(val key: String, val examId: Long, val date: LocalDate, val daysBefore: Int)

object ExamPlanner {
    /** Daily CT study minutes: most on free days, least on long university days. */
    fun defaultCapacity(date: LocalDate): Int = when (date.dayOfWeek) {
        DayOfWeek.THURSDAY, DayOfWeek.FRIDAY -> 240
        DayOfWeek.SATURDAY, DayOfWeek.TUESDAY -> 60
        else -> 120
    }

    /**
     * Earliest exam is planned first. Each session goes to the day before the exam with the most
     * free capacity (earliest on ties). The latest possible day keeps a revision session.
     * Recompute after any change; nothing here is stored.
     */
    fun plan(today: LocalDate, exams: List<Exam>, capacity: (LocalDate) -> Int = ::defaultCapacity): PrepPlan {
        val free = mutableMapOf<LocalDate, Int>()
        val sessions = mutableListOf<PrepSession>()
        val unscheduled = mutableListOf<PrepSession>()

        exams.filter { it.date > today }.sortedWith(compareBy({ it.date }, { it.id })).forEach { exam ->
            val days = generateSequence(today) { it.plusDays(1) }.takeWhile { it < exam.date }.toList()
            days.forEach { free.getOrPut(it) { capacity(it) } }
            val left = exam.topics.filterNot { it.done }

            val revision = PrepSession(exam.id, null, "Revision and previous questions", today, 60)
            val revisionDay = days.lastOrNull { free.getValue(it) >= revision.minutes }
            if (revisionDay == null) unscheduled += revision.copy(date = exam.date)
            else {
                sessions += revision.copy(date = revisionDay)
                free[revisionDay] = free.getValue(revisionDay) - revision.minutes
            }

            val topicDays = days.filter { revisionDay == null || it <= revisionDay }
            val chosen = left.mapNotNull { topic ->
                val best = topicDays.filter { free.getValue(it) >= topic.estimatedMinutes }
                    .maxWithOrNull(compareBy<LocalDate> { free.getValue(it) }.thenByDescending { it })
                if (best == null) {
                    unscheduled += PrepSession(exam.id, topic.id, topic.name, exam.date, topic.estimatedMinutes)
                    null
                } else {
                    free[best] = free.getValue(best) - topic.estimatedMinutes
                    best to topic
                }
            }
            // Keep syllabus order across the chosen dates.
            val dates = chosen.map { it.first }.sorted()
            chosen.map { it.second }.zip(dates).forEach { (topic, date) ->
                sessions += PrepSession(exam.id, topic.id, topic.name, date, topic.estimatedMinutes)
            }
        }
        return PrepPlan(sessions.sortedBy { it.date }, unscheduled)
    }

    fun progressPercent(exam: Exam): Int =
        if (exam.topics.isEmpty()) 0 else exam.topics.count { it.done } * 100 / exam.topics.size

    fun daysLeft(today: LocalDate, exam: Exam): Long = ChronoUnit.DAYS.between(today, exam.date)

    /** Exams in the week that starts at the next [weekStart] after [today]. */
    fun nextWeek(today: LocalDate, exams: List<Exam>, weekStart: DayOfWeek = DayOfWeek.SATURDAY): List<Exam> {
        val from = today.with(TemporalAdjusters.next(weekStart))
        return exams.filter { it.date >= from && it.date < from.plusDays(7) }.sortedBy { it.date }
    }

    /** Stable keys let the alarm layer replace a reminder instead of duplicating it. */
    fun reminders(today: LocalDate, exam: Exam, offsets: List<Int> = listOf(7, 3, 1, 0)): List<Reminder> =
        offsets.distinct().map { Reminder("ct:${exam.id}:$it", exam.id, exam.date.minusDays(it.toLong()), it) }
            .filter { it.date >= today }
}
