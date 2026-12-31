package com.lifeos.data.repository

import androidx.room.withTransaction
import com.lifeos.data.local.*
import com.lifeos.domain.*
import com.lifeos.domain.repository.PlanData
import com.lifeos.domain.repository.PlannerRepository
import com.lifeos.domain.repository.Status
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class RoomPlannerRepository @Inject constructor(private val db: LifeOsDatabase) : PlannerRepository {
    private val dao = db.planner()

    override fun plan(): Flow<PlanData> {
        val timetable = combine(dao.classes(), dao.courses()) { slots, courses ->
            val names = courses.associate { it.code to it.name }
            slots.map {
                ClassSlot(it.id, it.courseCode, names[it.courseCode].orEmpty(), it.detail,
                    DayOfWeek.of(it.day), time(it.start), time(it.end))
            }
        }
        val focus = combine(dao.focus(), dao.overrides()) { defaults, overrides ->
            defaults.map { FocusDefault(DayOfWeek.of(it.day), split(it.subjects), it.enabled) } to
                overrides.map { FocusOverride(LocalDate.ofEpochDay(it.date), split(it.subjects)) }
        }
        val exams = combine(dao.exams(), dao.topics()) { exams, topics ->
            val byExam = topics.groupBy { it.examId }
            exams.map { e ->
                Exam(e.id, e.subject, e.title, LocalDate.ofEpochDay(e.date),
                    byExam[e.id].orEmpty().map { Topic(it.id, it.name, it.done, it.estimatedMinutes) },
                    e.startMinute?.let(::time), e.durationMinutes, e.location, e.notes)
            }
        }
        val edits = dao.edits().map { rows ->
            rows.map { DayEdit(it.itemKey, LocalDate.ofEpochDay(it.date), it.skip, it.newStart?.let(::time), it.newMinutes) }
        }
        return combine(timetable, dao.routines(), focus, exams, edits) { classes, routines, f, e, d ->
            PlanData(classes, routines.map { it.toDomain() }, f.first, f.second, e, d)
        }
    }

    override fun statuses(date: LocalDate): Flow<Map<String, Status>> =
        dao.completions(date.toEpochDay()).map { rows -> rows.associate { it.itemKey to Status.valueOf(it.status) } }

    override suspend fun setStatus(key: String, date: LocalDate, status: Status?) {
        if (status == null) dao.clearCompletion(key, date.toEpochDay())
        else dao.putCompletion(CompletionEntity(key, date.toEpochDay(), status.name))
    }

    override suspend fun saveEdit(edit: DayEdit) = dao.putEdit(
        DayEditEntity(edit.itemKey, edit.date.toEpochDay(), edit.skip, edit.newStart?.let(::minutes), edit.newMinutes)
    )

    override suspend fun seedIfEmpty() = db.withTransaction {
        // Courses are never deleted, so this stays true after the user removes routines or classes.
        if (dao.courseCount() > 0) return@withTransaction
        dao.insertCourses(SeedData.classes.map { it.courseCode }.distinct().map { CourseEntity(it, "") })
        dao.insertClasses(SeedData.classes.map {
            ClassSlotEntity(it.id, it.courseCode, it.detail, it.day.value, minutes(it.start), minutes(it.end))
        })
        dao.insertRoutines(SeedData.routines.map { it.toEntity() })
        dao.insertFocus(SeedData.focus.map { WeeklyFocusEntity(it.day.value, it.subjects.joinToString("\n"), it.enabled) })
    }

    override suspend fun saveClass(slot: ClassSlot) = db.withTransaction {
        dao.insertCourses(listOf(CourseEntity(slot.courseCode, slot.courseName)))
        dao.putClass(ClassSlotEntity(slot.id, slot.courseCode, slot.detail, slot.day.value, minutes(slot.start), minutes(slot.end)))
    }

    override suspend fun deleteClass(id: Long) = dao.deleteClass(id)
    override suspend fun saveRoutine(routine: Routine) = dao.putRoutine(routine.toEntity())
    override suspend fun deleteRoutine(id: Long) = dao.deleteRoutine(id)
    override suspend fun saveFocus(focus: FocusDefault) =
        dao.insertFocus(listOf(WeeklyFocusEntity(focus.day.value, focus.subjects.joinToString("\n"), focus.enabled)))
    override suspend fun saveOverride(override: FocusOverride) =
        dao.putOverride(WeeklyOverrideEntity(override.date.toEpochDay(), override.subjects.joinToString("\n")))
    override suspend fun deleteOverride(date: LocalDate) = dao.deleteOverride(date.toEpochDay())

    override suspend fun addExam(exam: Exam) = db.withTransaction {
        val id = dao.insertExam(
            ExamEntity(0, exam.subject, exam.title, exam.date.toEpochDay(), exam.start?.let(::minutes),
                exam.durationMinutes, exam.location, exam.notes)
        )
        dao.insertTopics(exam.topics.map { ExamTopicEntity(0, id, it.name, it.done, it.estimatedMinutes) })
    }

    override suspend fun moveExam(id: Long, date: LocalDate) = dao.moveExam(id, date.toEpochDay())
    override suspend fun deleteExam(id: Long) = dao.deleteExam(id)
    override suspend fun setTopicDone(id: Long, done: Boolean) = dao.setTopicDone(id, done)

    private fun split(value: String) = value.lines().filter { it.isNotBlank() }
    private fun time(minute: Int): LocalTime = LocalTime.of(minute / 60, minute % 60)
    private fun minutes(time: LocalTime) = time.hour * 60 + time.minute

    private fun anchor(prayer: String?, offset: Int, clock: Int): Anchor =
        if (prayer == null) Anchor.Clock(time(clock))
        else Anchor.Relative(Prayer.valueOf(prayer), offset, time(clock))

    private fun RoutineEntity.toDomain() = Routine(
        id, title, Category.valueOf(category), Priority.valueOf(priority),
        DayOfWeek.entries.filter { daysMask and (1 shl (it.value - 1)) != 0 }.toSet(),
        anchor(fromPrayer, fromOffset, fromClock), anchor(toPrayer, toOffset, toClock),
        minutes, minMinutes, enabled
    )

    private fun Routine.toEntity(): RoutineEntity {
        fun parts(a: Anchor) = when (a) {
            is Anchor.Clock -> Triple<String?, Int, Int>(null, 0, minutes(a.time))
            is Anchor.Relative -> Triple<String?, Int, Int>(a.prayer.name, a.offsetMinutes, minutes(a.fallback))
        }
        val from = parts(windowStart)
        val to = parts(windowEnd)
        return RoutineEntity(
            id, title, category.name, priority.name, days.fold(0) { m, d -> m or (1 shl (d.value - 1)) },
            from.first, from.second, from.third, to.first, to.second, to.third, minutes, minMinutes, enabled
        )
    }
}
