package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineDao {
    @Transaction
    @Query("SELECT * FROM routines ORDER BY sortOrder DESC")
    fun observeRoutinesWithSteps(): Flow<List<RoutineWithSteps>>

    @Transaction
    @Query("SELECT * FROM routines ORDER BY sortOrder DESC")
    suspend fun getRoutinesWithStepsSnapshot(): List<RoutineWithSteps>

    @Query("SELECT COUNT(*) FROM routines")
    suspend fun getRoutineCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutine(routine: RoutineEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSteps(steps: List<StepEntity>)

    @Query("DELETE FROM routine_steps WHERE routineId = :routineId")
    suspend fun deleteStepsForRoutine(routineId: String)

    @Query("DELETE FROM routines WHERE id = :routineId")
    suspend fun deleteRoutineById(routineId: String)

    @Query("DELETE FROM routines")
    suspend fun deleteAllRoutines()

    @Transaction
    suspend fun saveRoutineWithSteps(routine: RoutineEntity, steps: List<StepEntity>) {
        upsertRoutine(routine)
        deleteStepsForRoutine(routine.id)
        upsertSteps(steps)
    }

    @Query("SELECT * FROM completion_history ORDER BY completedAt DESC")
    fun observeHistory(): Flow<List<CompletionHistoryEntity>>

    @Query("SELECT * FROM completion_history ORDER BY completedAt DESC")
    suspend fun getHistorySnapshot(): List<CompletionHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(record: CompletionHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoryAll(records: List<CompletionHistoryEntity>)

    @Query("DELETE FROM completion_history")
    suspend fun deleteAllHistory()

    @Transaction
    suspend fun replaceAllData(
        routines: List<Pair<RoutineEntity, List<StepEntity>>>,
        history: List<CompletionHistoryEntity>
    ) {
        deleteAllRoutines()
        deleteAllHistory()
        routines.forEach { (routine, steps) ->
            upsertRoutine(routine)
            upsertSteps(steps)
        }
        if (history.isNotEmpty()) {
            insertHistoryAll(history)
        }
    }
}
