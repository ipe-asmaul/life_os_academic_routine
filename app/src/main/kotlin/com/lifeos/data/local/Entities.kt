package com.lifeos.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Dates are epoch days, times are minutes after midnight, days are ISO 1..7.

@Entity(tableName = "course")
data class CourseEntity(@PrimaryKey val code: String, val name: String)

@Entity(
    tableName = "class_slot",
    foreignKeys = [ForeignKey(entity = CourseEntity::class, parentColumns = ["code"], childColumns = ["courseCode"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("courseCode"), Index("day")]
)
data class ClassSlotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseCode: String, val detail: String, val day: Int, val start: Int, val end: Int
)

@Entity(tableName = "routine")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String, val category: String, val priority: String, val daysMask: Int,
    val fromPrayer: String?, val fromOffset: Int, val fromClock: Int,
    val toPrayer: String?, val toOffset: Int, val toClock: Int,
    val minutes: Int, val minMinutes: Int, val enabled: Boolean
)

@Entity(tableName = "weekly_focus")
data class WeeklyFocusEntity(@PrimaryKey val day: Int, val subjects: String, val enabled: Boolean)

@Entity(tableName = "weekly_override")
data class WeeklyOverrideEntity(@PrimaryKey val date: Long, val subjects: String)

@Entity(tableName = "exam", indices = [Index("date")])
data class ExamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subject: String, val title: String, val date: Long,
    val startMinute: Int?, val durationMinutes: Int?, val location: String, val notes: String
)

@Entity(
    tableName = "exam_topic",
    foreignKeys = [ForeignKey(entity = ExamEntity::class, parentColumns = ["id"], childColumns = ["examId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("examId")]
)
data class ExamTopicEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val examId: Long, val name: String, val done: Boolean, val estimatedMinutes: Int
)

@Entity(tableName = "day_edit", primaryKeys = ["itemKey", "date"], indices = [Index("date")])
data class DayEditEntity(val itemKey: String, val date: Long, val skip: Boolean, val newStart: Int?, val newMinutes: Int?)

@Entity(tableName = "completion", primaryKeys = ["itemKey", "date"], indices = [Index("date")])
data class CompletionEntity(val itemKey: String, val date: Long, val status: String)
