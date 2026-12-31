package com.lifeos.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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

    @Query("SELECT COUNT(*) FROM course") suspend fun courseCount(): Int
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertCourses(rows: List<CourseEntity>)
    @Insert suspend fun insertClasses(rows: List<ClassSlotEntity>)
    @Insert suspend fun insertRoutines(rows: List<RoutineEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertFocus(rows: List<WeeklyFocusEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putClass(row: ClassSlotEntity)
    @Query("DELETE FROM class_slot WHERE id = :id") suspend fun deleteClass(id: Long)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putRoutine(row: RoutineEntity)
    @Query("DELETE FROM routine WHERE id = :id") suspend fun deleteRoutine(id: Long)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putOverride(row: WeeklyOverrideEntity)
    @Query("DELETE FROM weekly_override WHERE date = :date") suspend fun deleteOverride(date: Long)
    @Insert suspend fun insertExam(row: ExamEntity): Long
    @Query("DELETE FROM exam WHERE id = :id") suspend fun deleteExam(id: Long)
    @Insert suspend fun insertTopics(rows: List<ExamTopicEntity>)
    @Query("UPDATE exam_topic SET done = :done WHERE id = :id") suspend fun setTopicDone(id: Long, done: Boolean)
    @Query("UPDATE exam SET date = :date WHERE id = :id") suspend fun moveExam(id: Long, date: Long)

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
    version = 2,
    exportSchema = true
)
abstract class LifeOsDatabase : RoomDatabase() {
    abstract fun planner(): PlannerDao
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE exam ADD COLUMN startMinute INTEGER")
        db.execSQL("ALTER TABLE exam ADD COLUMN durationMinutes INTEGER")
        db.execSQL("ALTER TABLE exam ADD COLUMN location TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE exam ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
    }
}
