package com.lifeos.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface PlannerDao {
    @Query("SELECT * FROM class_slot ORDER BY day, start") fun classes(): Flow<List<ClassSlotEntity>>
    @Query("SELECT * FROM course") fun courses(): Flow<List<CourseEntity>>
    @Query("SELECT * FROM routine") fun routines(): Flow<List<RoutineEntity>>
    @Query("SELECT * FROM weekly_focus") fun focus(): Flow<List<WeeklyFocusEntity>>
    @Query("SELECT * FROM weekly_override") fun overrides(): Flow<List<WeeklyOverrideEntity>>
    @Query("SELECT * FROM exam ORDER BY date") fun exams(): Flow<List<ExamEntity>>
    @Query("SELECT * FROM exam_topic ORDER BY id") fun topics(): Flow<List<ExamTopicEntity>>
    @Query("SELECT * FROM day_edit") fun edits(): Flow<List<DayEditEntity>>
    @Query("SELECT * FROM completion WHERE date = :date") fun completions(date: Long): Flow<List<CompletionEntity>>

    @Query("SELECT COUNT(*) FROM routine") suspend fun routineCount(): Int
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertCourses(rows: List<CourseEntity>)
    @Insert suspend fun insertClasses(rows: List<ClassSlotEntity>)
    @Insert suspend fun insertRoutines(rows: List<RoutineEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertFocus(rows: List<WeeklyFocusEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putEdit(row: DayEditEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putCompletion(row: CompletionEntity)
    @Query("DELETE FROM completion WHERE itemKey = :key AND date = :date") suspend fun clearCompletion(key: String, date: Long)
}

@Database(
    entities = [
        CourseEntity::class, ClassSlotEntity::class, RoutineEntity::class, WeeklyFocusEntity::class,
        WeeklyOverrideEntity::class, ExamEntity::class, ExamTopicEntity::class,
        DayEditEntity::class, CompletionEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class LifeOsDatabase : RoomDatabase() {
    abstract fun planner(): PlannerDao
}
