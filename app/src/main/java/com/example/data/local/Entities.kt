package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.data.model.CompletionRecord
import com.example.data.model.Routine
import com.example.data.model.RoutineStep

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val emoji: String,
    val colorHex: String,
    val time: String,
    val daysCsv: String,
    val sortOrder: Long
)

@Entity(
    tableName = "routine_steps",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["routineId"])]
)
data class StepEntity(
    @PrimaryKey val id: String,
    val routineId: String,
    val emoji: String,
    val title: String,
    val minutes: Int,
    val position: Int
)

@Entity(tableName = "completion_history")
data class CompletionHistoryEntity(
    @PrimaryKey val id: String,
    val routineId: String,
    val routineName: String,
    val emoji: String,
    val dateKey: String,
    val plannedMinutes: Int,
    val actualMinutes: Int,
    val completedAt: Long
)

data class RoutineWithSteps(
    @Embedded val routine: RoutineEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "routineId"
    )
    val steps: List<StepEntity>
) {
    fun toDomain(): Routine = Routine(
        id = routine.id,
        name = routine.name,
        emoji = routine.emoji,
        colorHex = routine.colorHex,
        time = routine.time,
        days = routine.daysCsv
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 0..6 }
            .distinct()
            .sorted(),
        sortOrder = routine.sortOrder,
        steps = steps
            .sortedBy { it.position }
            .map { step ->
                RoutineStep(
                    id = step.id,
                    emoji = step.emoji,
                    title = step.title,
                    minutes = step.minutes.coerceAtLeast(1)
                )
            }
    )
}

fun Routine.toEntity(): RoutineEntity = RoutineEntity(
    id = id,
    name = name,
    emoji = emoji,
    colorHex = colorHex,
    time = time,
    daysCsv = days.distinct().sorted().joinToString(","),
    sortOrder = sortOrder
)

fun Routine.toStepEntities(): List<StepEntity> = steps.mapIndexed { index, step ->
    StepEntity(
        id = step.id,
        routineId = id,
        emoji = step.emoji,
        title = step.title,
        minutes = step.minutes.coerceAtLeast(1),
        position = index
    )
}

fun CompletionHistoryEntity.toDomain(): CompletionRecord = CompletionRecord(
    id = id,
    routineId = routineId,
    routineName = routineName,
    emoji = emoji,
    dateKey = dateKey,
    plannedMinutes = plannedMinutes,
    actualMinutes = actualMinutes,
    completedAt = completedAt
)

fun CompletionRecord.toEntity(): CompletionHistoryEntity = CompletionHistoryEntity(
    id = id,
    routineId = routineId,
    routineName = routineName,
    emoji = emoji,
    dateKey = dateKey,
    plannedMinutes = plannedMinutes,
    actualMinutes = actualMinutes,
    completedAt = completedAt
)
