package com.lifeos.domain.repository

import com.lifeos.domain.ClassSlot
import com.lifeos.domain.DayEdit
import com.lifeos.domain.Exam
import com.lifeos.domain.FocusDefault
import com.lifeos.domain.FocusOverride
import com.lifeos.domain.Routine
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

enum class Status { STARTED, DONE, SKIPPED }

data class PlanData(
    val classes: List<ClassSlot>, val routines: List<Routine>,
    val focus: List<FocusDefault>, val overrides: List<FocusOverride>,
    val exams: List<Exam>, val edits: List<DayEdit>
)

interface PlannerRepository {
    fun plan(): Flow<PlanData>
    fun statuses(date: LocalDate): Flow<Map<String, Status>>
    suspend fun setStatus(key: String, date: LocalDate, status: Status?)
    suspend fun saveEdit(edit: DayEdit)
    suspend fun seedIfEmpty()

    /** An id of 0 creates a new row. */
    suspend fun saveClass(slot: ClassSlot)
    suspend fun deleteClass(id: Long)
    suspend fun saveRoutine(routine: Routine)
    suspend fun deleteRoutine(id: Long)
    suspend fun saveFocus(focus: FocusDefault)
    suspend fun saveOverride(override: FocusOverride)
    suspend fun deleteOverride(date: LocalDate)
    suspend fun addExam(exam: Exam)
    suspend fun moveExam(id: Long, date: LocalDate)
    suspend fun deleteExam(id: Long)
    suspend fun setTopicDone(id: Long, done: Boolean)
}
