package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.RoutineRepository
import com.example.data.model.AppLanguage
import com.example.data.model.AppSettings
import com.example.data.model.CompletionRecord
import com.example.data.model.Routine
import com.example.data.model.RoutineCatalog
import com.example.data.model.RoutineStep
import com.example.data.model.RoutineTemplate
import com.example.ui.i18n.Localization
import com.example.util.DateUtils
import com.example.util.FeedbackManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

enum class AppTab {
    ROUTINES,
    TEMPLATES,
    STATS,
    SETTINGS
}

data class HeatmapDay(
    val dateKey: String,
    val dayNumber: String,
    val count: Int,
    val level: Int // 0..3
)

sealed interface RunnerUiState {
    data object Closed : RunnerUiState

    data class Running(
        val routine: Routine,
        val stepIndex: Int,
        val secondsLeft: Int,
        val stepDurationSeconds: Int,
        val isPaused: Boolean,
        val startedAtMillis: Long,
        val overtimeNotified: Boolean
    ) : RunnerUiState {
        val currentStep: RoutineStep
            get() = routine.steps[stepIndex.coerceIn(0, routine.steps.lastIndex)]

        val nextStep: RoutineStep?
            get() = routine.steps.getOrNull(stepIndex + 1)

        val totalSteps: Int
            get() = routine.steps.size

        val overallProgress: Float
            get() = if (totalSteps == 0) 0f else stepIndex.toFloat() / totalSteps.toFloat()

        val ringProgress: Float
            get() = if (stepDurationSeconds <= 0) 0f
            else (secondsLeft.toFloat() / stepDurationSeconds.toFloat()).coerceIn(0f, 1f)

        val isOvertime: Boolean
            get() = secondsLeft <= 0

        val remainingTotalSeconds: Int
            get() {
                var sum = max(0, secondsLeft)
                for (i in (stepIndex + 1) until routine.steps.size) {
                    sum += routine.steps[i].minutes.coerceAtLeast(1) * 60
                }
                return sum
            }

        val remainingMinutesRounded: Int
            get() = max(1, ceil(remainingTotalSeconds / 60.0).toInt())
    }

    data class Completed(
        val routineName: String,
        val routineEmoji: String,
        val plannedMinutes: Int,
        val actualMinutes: Int
    ) : RunnerUiState
}

data class EditorUiState(
    val isOpen: Boolean = false,
    val isEditingExisting: Boolean = false,
    val routineId: String = "",
    val name: String = "",
    val emoji: String = "⚡",
    val colorHex: String = "#6366F1",
    val time: String = "08:00",
    val days: List<Int> = listOf(0, 1, 2, 3, 4, 5, 6),
    val steps: List<RoutineStep> = emptyList(),
    val originalSortOrder: Long = 0L
) {
    val totalMinutes: Int
        get() = steps.sumOf { it.minutes.coerceAtLeast(1) }
}

data class MainUiState(
    val selectedTab: AppTab = AppTab.ROUTINES,
    val selectedDay: Int = DateUtils.currentDayOfWeekZeroBased(),
    val showAllRoutines: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val routines: List<Routine> = emptyList(),
    val history: List<CompletionRecord> = emptyList(),
    val streakCount: Int = 0,
    val doneTodayRoutineIds: Set<String> = emptySet(),
    val doneTodayCount: Int = 0,
    val totalCompletedCount: Int = 0,
    val totalFocusMinutes: Int = 0,
    val heatmapDays: List<HeatmapDay> = emptyList(),
    val isResetDialogVisible: Boolean = false
)

class RoutineViewModel(
    private val repository: RoutineRepository,
    private val feedbackManager: FeedbackManager
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(AppTab.ROUTINES)
    private val _selectedDay = MutableStateFlow(DateUtils.currentDayOfWeekZeroBased())
    private val _showAllRoutines = MutableStateFlow(false)
    private val _isResetDialogVisible = MutableStateFlow(false)

    private val _runnerState = MutableStateFlow<RunnerUiState>(RunnerUiState.Closed)
    val runnerState: StateFlow<RunnerUiState> = _runnerState.asStateFlow()

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private var timerJob: Job? = null

    val uiState: StateFlow<MainUiState> = combine(
        repository.settingsFlow,
        repository.routinesFlow,
        repository.historyFlow,
        combine(_selectedTab, _selectedDay, _showAllRoutines, _isResetDialogVisible) { tab, day, showAll, resetDialog ->
            NavFilterState(tab, day, showAll, resetDialog)
        }
    ) { settings, routines, history, nav ->
        val todayKey = DateUtils.dateKey(0)
        val dateKeysSet = history.map { it.dateKey }.toSet()
        val countsByDate = history.groupingBy { it.dateKey }.eachCount()

        val heatmap = (-27..0).map { offset ->
            val key = DateUtils.dateKey(offset)
            val count = countsByDate[key] ?: 0
            val level = when {
                count >= 3 -> 3
                count == 2 -> 2
                count == 1 -> 1
                else -> 0
            }
            HeatmapDay(
                dateKey = key,
                dayNumber = key.takeLast(2),
                count = count,
                level = level
            )
        }

        val todayHistory = history.filter { it.dateKey == todayKey }
        MainUiState(
            selectedTab = nav.tab,
            selectedDay = nav.day,
            showAllRoutines = nav.showAll,
            settings = settings,
            routines = routines,
            history = history,
            streakCount = DateUtils.computeStreak(dateKeysSet),
            doneTodayRoutineIds = todayHistory.map { it.routineId }.toSet(),
            doneTodayCount = todayHistory.size,
            totalCompletedCount = history.size,
            totalFocusMinutes = history.sumOf { it.actualMinutes },
            heatmapDays = heatmap,
            isResetDialogVisible = nav.resetDialog
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureSeededDefaults()
        }
    }

    private fun currentStrings() = Localization.forLanguage(uiState.value.settings.language)

    private fun emitToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    // ================= NAVIGATION & FILTERS =================
    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun selectDay(dayIndex: Int) {
        _selectedDay.value = dayIndex.coerceIn(0, 6)
        _showAllRoutines.value = false
    }

    fun toggleShowAll() {
        _showAllRoutines.update { !it }
    }

    // ================= TEMPLATES =================
    fun addTemplate(template: RoutineTemplate) {
        viewModelScope.launch {
            val lang = uiState.value.settings.language
            val routine = template.toRoutine(lang = lang, sortOrder = System.currentTimeMillis())
            repository.saveRoutine(routine)
            _selectedTab.value = AppTab.ROUTINES
            _showAllRoutines.value = false
            emitToast(currentStrings().toastAddedTemplate)
        }
    }

    // ================= SETTINGS =================
    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { repository.setDarkMode(enabled) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setSoundEnabled(enabled) }
    }

    fun toggleSound() {
        setSoundEnabled(!uiState.value.settings.soundEnabled)
    }

    fun setAutoAdvance(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoAdvance(enabled) }
    }

    fun toggleLanguage() {
        val nextLang = if (uiState.value.settings.language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
        viewModelScope.launch { repository.setLanguage(nextLang) }
    }

    fun showResetConfirmation() {
        _isResetDialogVisible.value = true
    }

    fun dismissResetConfirmation() {
        _isResetDialogVisible.value = false
    }

    fun confirmResetDefaults() {
        viewModelScope.launch {
            _isResetDialogVisible.value = false
            closeRunner()
            closeEditor()
            repository.resetToDefaults()
            emitToast(currentStrings().toastReset)
        }
    }

    suspend fun generateExportJson(): String = repository.exportBackupJson()

    fun notifyExportResult(success: Boolean) {
        val s = currentStrings()
        emitToast(if (success) s.toastExported else s.toastExportFailed)
    }

    fun importBackupJson(json: String) {
        viewModelScope.launch {
            val ok = repository.importBackupJson(json)
            val s = currentStrings()
            emitToast(if (ok) s.toastImported else s.toastImportFailed)
        }
    }

    // ================= EDITOR =================
    fun openNewRoutineEditor() {
        val s = currentStrings()
        _editorState.value = EditorUiState(
            isOpen = true,
            isEditingExisting = false,
            routineId = "r_${UUID.randomUUID().toString().take(10)}",
            name = "",
            emoji = "⚡",
            colorHex = "#6366F1",
            time = "08:00",
            days = listOf(0, 1, 2, 3, 4, 5, 6),
            steps = listOf(
                RoutineStep(
                    id = "s_${UUID.randomUUID().toString().take(8)}",
                    emoji = "💧",
                    title = s.defaultFirstStep,
                    minutes = 5
                )
            ),
            originalSortOrder = System.currentTimeMillis()
        )
    }

    fun openEditRoutineEditor(routine: Routine) {
        _editorState.value = EditorUiState(
            isOpen = true,
            isEditingExisting = true,
            routineId = routine.id,
            name = routine.name,
            emoji = routine.emoji,
            colorHex = routine.colorHex,
            time = routine.time,
            days = routine.days.toList(),
            steps = routine.steps.map { it.copy() },
            originalSortOrder = routine.sortOrder
        )
    }

    fun closeEditor() {
        _editorState.update { it.copy(isOpen = false) }
    }

    fun updateEditorName(name: String) {
        _editorState.update { it.copy(name = name) }
    }

    fun updateEditorTime(time: String) {
        _editorState.update { it.copy(time = time) }
    }

    fun updateEditorEmoji(emoji: String) {
        _editorState.update { it.copy(emoji = emoji) }
    }

    fun updateEditorColor(colorHex: String) {
        _editorState.update { it.copy(colorHex = colorHex) }
    }

    fun toggleEditorDay(dayIndex: Int) {
        _editorState.update { draft ->
            val updated = if (draft.days.contains(dayIndex)) {
                draft.days - dayIndex
            } else {
                (draft.days + dayIndex).sorted()
            }
            draft.copy(days = updated)
        }
    }

    fun addEditorStep() {
        val s = currentStrings()
        _editorState.update { draft ->
            val emoji = RoutineCatalog.stepEmojis[draft.steps.size % RoutineCatalog.stepEmojis.size]
            draft.copy(
                steps = draft.steps + RoutineStep(
                    id = "s_${UUID.randomUUID().toString().take(8)}",
                    emoji = emoji,
                    title = s.defaultNewStep,
                    minutes = 5
                )
            )
        }
    }

    fun smartSplitLastStep() {
        val s = currentStrings()
        _editorState.update { draft ->
            val last = draft.steps.lastOrNull()
            val baseName = last?.title?.trim().takeUnless { it.isNullOrEmpty() } ?: s.defaultTaskFallback
            val focusMinutes = if (last != null && last.minutes > 15) {
                (last.minutes - 5).coerceAtLeast(5)
            } else {
                10
            }
            val microSteps = listOf(
                RoutineStep(
                    id = "s_${UUID.randomUUID().toString().take(8)}",
                    emoji = "🎯",
                    title = "${s.smartPrepPrefix} $baseName",
                    minutes = 3
                ),
                RoutineStep(
                    id = "s_${UUID.randomUUID().toString().take(8)}",
                    emoji = "⚡",
                    title = "${s.smartFocusPrefix} $baseName",
                    minutes = focusMinutes
                ),
                RoutineStep(
                    id = "s_${UUID.randomUUID().toString().take(8)}",
                    emoji = "✅",
                    title = "${s.smartWrapPrefix} $baseName",
                    minutes = 2
                )
            )
            val prefix = if (draft.steps.isNotEmpty()) draft.steps.dropLast(1) else emptyList()
            draft.copy(steps = prefix + microSteps)
        }
        emitToast(s.toastSplit)
    }

    fun cycleStepEmoji(index: Int) {
        _editorState.update { draft ->
            if (index !in draft.steps.indices) return@update draft
            val current = draft.steps[index]
            val curPos = RoutineCatalog.stepEmojis.indexOf(current.emoji)
            val nextEmoji = RoutineCatalog.stepEmojis[(curPos + 1) % RoutineCatalog.stepEmojis.size]
            val updated = draft.steps.toMutableList().apply {
                this[index] = current.copy(emoji = nextEmoji)
            }
            draft.copy(steps = updated)
        }
    }

    fun updateStepTitle(index: Int, title: String) {
        _editorState.update { draft ->
            if (index !in draft.steps.indices) return@update draft
            val updated = draft.steps.toMutableList().apply {
                this[index] = this[index].copy(title = title)
            }
            draft.copy(steps = updated)
        }
    }

    fun updateStepMinutes(index: Int, minutes: Int) {
        _editorState.update { draft ->
            if (index !in draft.steps.indices) return@update draft
            val clamped = minutes.coerceIn(1, 240)
            val updated = draft.steps.toMutableList().apply {
                this[index] = this[index].copy(minutes = clamped)
            }
            draft.copy(steps = updated)
        }
    }

    fun moveStepUp(index: Int) {
        _editorState.update { draft ->
            if (index <= 0 || index >= draft.steps.size) return@update draft
            val updated = draft.steps.toMutableList()
            val item = updated.removeAt(index)
            updated.add(index - 1, item)
            draft.copy(steps = updated)
        }
    }

    fun moveStepDown(index: Int) {
        _editorState.update { draft ->
            if (index < 0 || index >= draft.steps.lastIndex) return@update draft
            val updated = draft.steps.toMutableList()
            val item = updated.removeAt(index)
            updated.add(index + 1, item)
            draft.copy(steps = updated)
        }
    }

    fun deleteEditorStep(index: Int) {
        _editorState.update { draft ->
            if (draft.steps.size <= 1 || index !in draft.steps.indices) return@update draft
            val updated = draft.steps.toMutableList().apply { removeAt(index) }
            draft.copy(steps = updated)
        }
    }

    fun saveEditorRoutine() {
        val draft = _editorState.value
        val s = currentStrings()
        val trimmedName = draft.name.trim()
        val validSteps = draft.steps
            .map { it.copy(title = it.title.trim(), minutes = it.minutes.coerceIn(1, 240)) }
            .filter { it.title.isNotEmpty() }

        if (trimmedName.isEmpty() || validSteps.isEmpty()) {
            emitToast(s.toastNeedName)
            return
        }

        val finalDays = if (draft.days.isEmpty()) listOf(0, 1, 2, 3, 4, 5, 6) else draft.days.distinct().sorted()
        val routine = Routine(
            id = draft.routineId.ifBlank { "r_${UUID.randomUUID().toString().take(10)}" },
            name = trimmedName,
            emoji = draft.emoji,
            colorHex = draft.colorHex,
            time = draft.time.ifBlank { "08:00" },
            days = finalDays,
            steps = validSteps,
            sortOrder = if (draft.isEditingExisting) draft.originalSortOrder else System.currentTimeMillis()
        )

        viewModelScope.launch {
            repository.saveRoutine(routine)
            _editorState.update { it.copy(isOpen = false) }
            emitToast(s.toastSaved)
        }
    }

    fun deleteEditingRoutine() {
        val draft = _editorState.value
        if (!draft.isEditingExisting || draft.routineId.isBlank()) return
        viewModelScope.launch {
            repository.deleteRoutine(draft.routineId)
            _editorState.update { it.copy(isOpen = false) }
            emitToast(currentStrings().toastDeleted)
        }
    }

    // ================= GUIDED FOCUS RUNNER =================
    fun startRunner(routine: Routine) {
        if (routine.steps.isEmpty()) return
        timerJob?.cancel()
        val firstDuration = routine.steps[0].minutes.coerceAtLeast(1) * 60
        _runnerState.value = RunnerUiState.Running(
            routine = routine,
            stepIndex = 0,
            secondsLeft = firstDuration,
            stepDurationSeconds = firstDuration,
            isPaused = false,
            startedAtMillis = System.currentTimeMillis(),
            overtimeNotified = false
        )
        startTimerLoop()
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val current = _runnerState.value
                if (current !is RunnerUiState.Running) break
                if (current.isPaused) continue

                val nextSeconds = current.secondsLeft - 1
                val settings = uiState.value.settings

                if (nextSeconds <= 0 && !current.overtimeNotified) {
                    feedbackManager.playStepCompleteChime(settings.soundEnabled)
                    if (settings.autoAdvance) {
                        advanceStepInternal(current)
                    } else {
                        _runnerState.value = current.copy(
                            secondsLeft = nextSeconds,
                            overtimeNotified = true
                        )
                    }
                } else {
                    _runnerState.value = current.copy(secondsLeft = nextSeconds)
                }
            }
        }
    }

    fun togglePauseRunner() {
        val current = _runnerState.value as? RunnerUiState.Running ?: return
        _runnerState.value = current.copy(isPaused = !current.isPaused)
    }

    fun addMinutesToCurrentStep(minutesToAdd: Int) {
        val current = _runnerState.value as? RunnerUiState.Running ?: return
        val delta = minutesToAdd * 60
        _runnerState.value = current.copy(
            secondsLeft = current.secondsLeft + delta,
            stepDurationSeconds = max(current.stepDurationSeconds + delta, current.secondsLeft + delta),
            overtimeNotified = false
        )
    }

    fun completeOrSkipStep() {
        val current = _runnerState.value as? RunnerUiState.Running ?: return
        advanceStepInternal(current)
    }

    private fun advanceStepInternal(current: RunnerUiState.Running) {
        val nextIndex = current.stepIndex + 1
        if (nextIndex < current.routine.steps.size) {
            val nextDuration = current.routine.steps[nextIndex].minutes.coerceAtLeast(1) * 60
            _runnerState.value = current.copy(
                stepIndex = nextIndex,
                secondsLeft = nextDuration,
                stepDurationSeconds = nextDuration,
                overtimeNotified = false
            )
        } else {
            finishRoutineInternal(current)
        }
    }

    private fun finishRoutineInternal(current: RunnerUiState.Running) {
        timerJob?.cancel()
        val soundEnabled = uiState.value.settings.soundEnabled
        feedbackManager.playRoutineFinishChime(soundEnabled)

        val planned = current.routine.totalMinutes.coerceAtLeast(1)
        val elapsedMillis = System.currentTimeMillis() - current.startedAtMillis
        val actual = max(1, (elapsedMillis / 60000.0).roundToInt())

        val record = CompletionRecord(
            id = "h_${System.currentTimeMillis()}",
            routineId = current.routine.id,
            routineName = current.routine.name,
            emoji = current.routine.emoji,
            dateKey = DateUtils.dateKey(0),
            plannedMinutes = planned,
            actualMinutes = actual,
            completedAt = System.currentTimeMillis()
        )

        viewModelScope.launch {
            repository.recordCompletion(record)
        }

        _runnerState.value = RunnerUiState.Completed(
            routineName = current.routine.name,
            routineEmoji = current.routine.emoji,
            plannedMinutes = planned,
            actualMinutes = actual
        )
    }

    fun closeRunner() {
        timerJob?.cancel()
        _runnerState.value = RunnerUiState.Closed
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }

    private data class NavFilterState(
        val tab: AppTab,
        val day: Int,
        val showAll: Boolean,
        val resetDialog: Boolean
    )

    class Factory(
        private val repository: RoutineRepository,
        private val feedbackManager: FeedbackManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RoutineViewModel(repository, feedbackManager) as T
        }
    }
}
