package com.example.data

import com.example.data.local.RoutineDao
import com.example.data.local.SettingsDataStore
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.local.toStepEntities
import com.example.data.model.AppLanguage
import com.example.data.model.AppSettings
import com.example.data.model.CompletionRecord
import com.example.data.model.Routine
import com.example.data.model.RoutineCatalog
import com.example.data.model.RoutineStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class RoutineRepository(
    private val dao: RoutineDao,
    private val settingsStore: SettingsDataStore
) {
    val routinesFlow: Flow<List<Routine>> = dao.observeRoutinesWithSteps().map { list ->
        list.map { it.toDomain() }
    }

    val historyFlow: Flow<List<CompletionRecord>> = dao.observeHistory().map { list ->
        list.map { it.toDomain() }
    }

    val settingsFlow: Flow<AppSettings> = settingsStore.settingsFlow

    suspend fun ensureSeededDefaults() {
        if (!settingsStore.hasSeededDefaults()) {
            if (dao.getRoutineCount() == 0) {
                val settings = settingsStore.getSettingsSnapshot()
                val starters = RoutineCatalog.starterRoutines(settings.language)
                starters.forEach { routine ->
                    dao.saveRoutineWithSteps(routine.toEntity(), routine.toStepEntities())
                }
            }
            settingsStore.markSeededDefaults()
        }
    }

    suspend fun saveRoutine(routine: Routine) {
        dao.saveRoutineWithSteps(routine.toEntity(), routine.toStepEntities())
    }

    suspend fun deleteRoutine(routineId: String) {
        dao.deleteRoutineById(routineId)
    }

    suspend fun recordCompletion(record: CompletionRecord) {
        dao.insertHistory(record.toEntity())
    }

    suspend fun setDarkMode(enabled: Boolean) = settingsStore.setDarkMode(enabled)
    suspend fun setSoundEnabled(enabled: Boolean) = settingsStore.setSoundEnabled(enabled)
    suspend fun setAutoAdvance(enabled: Boolean) = settingsStore.setAutoAdvance(enabled)
    suspend fun setLanguage(language: AppLanguage) = settingsStore.setLanguage(language)

    suspend fun resetToDefaults() {
        val currentSettings = settingsStore.getSettingsSnapshot()
        val defaults = AppSettings(
            isDarkMode = true,
            soundEnabled = true,
            autoAdvance = false,
            language = currentSettings.language
        )
        settingsStore.applySettings(defaults)
        val starters = RoutineCatalog.starterRoutines(defaults.language)
        dao.replaceAllData(
            routines = starters.map { it.toEntity() to it.toStepEntities() },
            history = emptyList()
        )
        settingsStore.markSeededDefaults()
    }

    suspend fun exportBackupJson(): String {
        val settings = settingsStore.getSettingsSnapshot()
        val routines = dao.getRoutinesWithStepsSnapshot().map { it.toDomain() }
        val history = dao.getHistorySnapshot().map { it.toDomain() }

        val root = JSONObject()
        root.put(
            "settings",
            JSONObject().apply {
                put("dark", settings.isDarkMode)
                put("sound", settings.soundEnabled)
                put("autoAdvance", settings.autoAdvance)
                put("lang", settings.language.code)
            }
        )

        val routinesArr = JSONArray()
        routines.forEach { r ->
            routinesArr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("name", r.name)
                    put("emoji", r.emoji)
                    put("color", r.colorHex)
                    put("time", r.time)
                    put("days", JSONArray(r.days))
                    val stepsArr = JSONArray()
                    r.steps.forEach { s ->
                        stepsArr.put(
                            JSONObject().apply {
                                put("id", s.id)
                                put("emoji", s.emoji)
                                put("title", s.title)
                                put("minutes", s.minutes)
                            }
                        )
                    }
                    put("steps", stepsArr)
                }
            )
        }
        root.put("routines", routinesArr)

        val historyArr = JSONArray()
        history.forEach { h ->
            historyArr.put(
                JSONObject().apply {
                    put("id", h.id)
                    put("routineId", h.routineId)
                    put("routineName", h.routineName)
                    put("emoji", h.emoji)
                    put("dateKey", h.dateKey)
                    put("plannedMinutes", h.plannedMinutes)
                    put("actualMinutes", h.actualMinutes)
                    put("completedAt", h.completedAt)
                }
            )
        }
        root.put("history", historyArr)

        return root.toString(2)
    }

    suspend fun importBackupJson(json: String): Boolean {
        return try {
            val root = JSONObject(json)
            if (!root.has("routines")) return false

            val routinesJson = root.getJSONArray("routines")
            val parsedRoutines = mutableListOf<Routine>()
            val baseOrder = System.currentTimeMillis()

            for (i in 0 until routinesJson.length()) {
                val obj = routinesJson.getJSONObject(i)
                val id = obj.optString("id").ifBlank { "r_${UUID.randomUUID().toString().take(8)}" }
                val name = obj.optString("name").trim()
                if (name.isEmpty()) continue
                val emoji = obj.optString("emoji", "⚡").ifBlank { "⚡" }
                val color = obj.optString("color", "#6366F1").ifBlank { "#6366F1" }
                val time = obj.optString("time", "08:00").ifBlank { "08:00" }

                val daysJson = obj.optJSONArray("days")
                val days = mutableListOf<Int>()
                if (daysJson != null) {
                    for (d in 0 until daysJson.length()) {
                        val dayVal = daysJson.optInt(d, -1)
                        if (dayVal in 0..6) days.add(dayVal)
                    }
                }
                val finalDays = if (days.isEmpty()) listOf(0, 1, 2, 3, 4, 5, 6) else days.distinct().sorted()

                val stepsJson = obj.optJSONArray("steps")
                val steps = mutableListOf<RoutineStep>()
                if (stepsJson != null) {
                    for (s in 0 until stepsJson.length()) {
                        val stepObj = stepsJson.getJSONObject(s)
                        val title = stepObj.optString("title").trim()
                        if (title.isEmpty()) continue
                        val stepId = stepObj.optString("id").ifBlank { "s_${UUID.randomUUID().toString().take(8)}" }
                        steps.add(
                            RoutineStep(
                                id = "${id}_${stepId}_$s",
                                emoji = stepObj.optString("emoji", "✅").ifBlank { "✅" },
                                title = title,
                                minutes = stepObj.optInt("minutes", 5).coerceIn(1, 300)
                            )
                        )
                    }
                }
                if (steps.isEmpty()) continue

                parsedRoutines.add(
                    Routine(
                        id = id,
                        name = name,
                        emoji = emoji,
                        colorHex = color,
                        time = time,
                        days = finalDays,
                        steps = steps,
                        sortOrder = baseOrder + (routinesJson.length() - i) * 10L
                    )
                )
            }

            val parsedHistory = mutableListOf<CompletionRecord>()
            val historyJson = root.optJSONArray("history")
            if (historyJson != null) {
                for (i in 0 until historyJson.length()) {
                    val obj = historyJson.getJSONObject(i)
                    val dateKey = obj.optString("dateKey").trim()
                    val routineName = obj.optString("routineName").trim()
                    if (dateKey.isEmpty() || routineName.isEmpty()) continue
                    parsedHistory.add(
                        CompletionRecord(
                            id = obj.optString("id").ifBlank { "h_${UUID.randomUUID().toString().take(8)}_$i" },
                            routineId = obj.optString("routineId", ""),
                            routineName = routineName,
                            emoji = obj.optString("emoji", "⚡").ifBlank { "⚡" },
                            dateKey = dateKey,
                            plannedMinutes = obj.optInt("plannedMinutes", 1).coerceAtLeast(1),
                            actualMinutes = obj.optInt("actualMinutes", 1).coerceAtLeast(1),
                            completedAt = obj.optLong("completedAt", baseOrder - i * 1000L)
                        )
                    )
                }
            }

            val settingsObj = root.optJSONObject("settings")
            if (settingsObj != null) {
                settingsStore.applySettings(
                    AppSettings(
                        isDarkMode = settingsObj.optBoolean("dark", true),
                        soundEnabled = settingsObj.optBoolean("sound", true),
                        autoAdvance = settingsObj.optBoolean("autoAdvance", false),
                        language = AppLanguage.fromCode(settingsObj.optString("lang", "ar"))
                    )
                )
            }

            dao.replaceAllData(
                routines = parsedRoutines.map { it.toEntity() to it.toStepEntities() },
                history = parsedHistory.map { it.toEntity() }
            )
            settingsStore.markSeededDefaults()
            true
        } catch (_: Exception) {
            false
        }
    }
}
