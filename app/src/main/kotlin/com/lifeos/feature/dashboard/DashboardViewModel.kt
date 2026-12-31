package com.lifeos.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.data.repository.SettingsStore
import com.lifeos.domain.*
import com.lifeos.domain.repository.PlannerRepository
import com.lifeos.domain.repository.Status
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class DashboardState(
    val now: LocalDateTime,
    val schedule: DaySchedule,
    val statuses: Map<String, Status>,
    val courses: List<String>,
    val exams: List<Exam>,
    val nextPrayer: Pair<Prayer, java.time.LocalTime>?,
    val hasLocation: Boolean
) {
    private fun lectureKey(code: String) = "lecture:$code"
    fun lectureDone(code: String) = statuses[lectureKey(code)] == Status.DONE
    /** The lecture block's status is derived from the per-course ticks. */
    fun statusOf(item: ScheduledItem): Status? =
        if (item.key == ScheduleEngine.LECTURE_KEY && courses.isNotEmpty() && courses.all(::lectureDone)) Status.DONE
        else statuses[item.key]

    val trackable get() = schedule.items.filter { it.category != Category.BREAK }
    val done get() = trackable.count { statusOf(it) == Status.DONE }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: PlannerRepository,
    settings: SettingsStore
) : ViewModel() {
    private val zone = ZoneId.of("Asia/Dhaka")
    private val clock = flow {
        while (true) {
            emit(LocalDateTime.now(zone).withSecond(0).withNano(0))
            delay(15_000)
        }
    }.distinctUntilChanged()

    private val statuses = clock.map { it.toLocalDate() }.distinctUntilChanged()
        .flatMapLatest { date -> repository.statuses(date).map { date to it } }

    val state: StateFlow<DashboardState?> =
        combine(clock, repository.plan(), statuses, settings.prayer) { now, plan, status, config ->
            val date = now.toLocalDate()
            val prayers = config?.let { PrayerCalculator.calculate(date, it) }
            val prep = ExamPlanner.plan(date, plan.exams).sessions.filter { it.date == date }
                .map { s ->
                    val exam = plan.exams.first { it.id == s.examId }
                    PrepBlock("ct:${s.examId}:${s.topicId ?: "revision"}", "${exam.subject}: ${s.label}", exam.title, s.minutes)
                }
            val schedule = ScheduleEngine.build(
                DayInput(
                    date, plan.classes, plan.routines,
                    WeeklyFocusResolver.subjectsFor(date, plan.focus, plan.overrides),
                    prayers, prep, plan.edits
                )
            )
            DashboardState(
                now, schedule, if (status.first == date) status.second else emptyMap(),
                plan.classes.filter { it.day == date.dayOfWeek }.map { it.courseCode }.distinct(),
                plan.exams.filter { it.date >= date },
                prayers?.entries?.filter { it.key != Prayer.SUNRISE && it.value > now.toLocalTime() }
                    ?.minByOrNull { it.value }?.let { it.key to it.value },
                config != null
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setStatus(item: ScheduledItem, status: Status?) = viewModelScope.launch {
        val current = state.value ?: return@launch
        val date = current.schedule.date
        if (item.key == ScheduleEngine.LECTURE_KEY) {
            current.courses.forEach {
                repository.setStatus("lecture:$it", date, if (status == Status.DONE) Status.DONE else null)
            }
        }
        repository.setStatus(item.key, date, status)
    }

    fun setLecture(code: String, done: Boolean) = viewModelScope.launch {
        val current = state.value ?: return@launch
        val date = current.schedule.date
        repository.setStatus("lecture:$code", date, if (done) Status.DONE else null)
        if (!done) repository.setStatus(ScheduleEngine.LECTURE_KEY, date, null)
    }

    fun snooze(item: ScheduledItem) = viewModelScope.launch {
        val date = state.value?.schedule?.date ?: return@launch
        val length = java.time.Duration.between(item.start, item.end).toMinutes().toInt()
        repository.saveEdit(DayEdit(item.key, date, newStart = item.start.plusMinutes(10), newMinutes = length))
    }
}
