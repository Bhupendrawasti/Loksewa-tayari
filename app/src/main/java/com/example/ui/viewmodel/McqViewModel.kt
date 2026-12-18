package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.McqQuizHistoryEntity
import com.example.data.model.McqQuestionItem
import com.example.data.remote.ContentSourceConfig
import com.example.data.remote.McqSubjectSpec
import com.example.data.remote.NetworkErrorFormatter
import com.example.data.repository.McqRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

enum class QuizMode(val label: String) {
    PRACTICE("Practice Mode"),
    EXAM("Exam Mode")
}

sealed interface QuizScope {
    val key: String
    val title: String

    data class Subject(val spec: McqSubjectSpec) : QuizScope {
        override val key: String get() = spec.subjectId
        override val title: String get() = spec.displayTitle
    }

    data object AllSubjects : QuizScope {
        override val key: String get() = "all"
        override val title: String get() = "All Subjects"
    }

    data object Bookmarked : QuizScope {
        override val key: String get() = "bookmarked"
        override val title: String get() = "Bookmarked MCQs"
    }
}

data class QuizLaunchConfig(
    val scope: QuizScope,
    val mode: QuizMode = QuizMode.PRACTICE,
    val questionLimit: Int? = 20,
    val randomSelection: Boolean = true,
    val timerEnabled: Boolean = true,
    val secondsPerQuestion: Int = 30
)

data class AnsweredMcq(
    val mcq: McqQuestionItem,
    val selectedOptionIndex: Int?,
    val timedOut: Boolean
) {
    val isAttempted: Boolean get() = selectedOptionIndex != null
    val isCorrect: Boolean get() = selectedOptionIndex == mcq.answerIndex
}

sealed interface McqQuizUiState {
    data object SubjectSelection : McqQuizUiState
    data class LoadingQuiz(val scope: QuizScope) : McqQuizUiState
    data class QuizError(val scope: QuizScope, val message: String) : McqQuizUiState

    data class ActiveQuiz(
        val config: QuizLaunchConfig,
        val questions: List<McqQuestionItem>,
        val currentIndex: Int,
        val selectedOptions: Map<Int, Int> = emptyMap(),
        val lockedIndices: Set<Int> = emptySet(),
        val timedOutIndices: Set<Int> = emptySet(),
        val remainingSeconds: Int = 30,
        val showTimeoutDialog: Boolean = false,
        val startedAtMillis: Long = System.currentTimeMillis()
    ) : McqQuizUiState {
        val currentQuestion: McqQuestionItem get() = questions[currentIndex]
        val currentSelection: Int? get() = selectedOptions[currentIndex]
        val isCurrentLocked: Boolean get() = lockedIndices.contains(currentIndex)
        val attemptedCount: Int get() = selectedOptions.size
    }

    data class Summary(
        val config: QuizLaunchConfig,
        val answers: List<AnsweredMcq>,
        val durationSeconds: Int
    ) : McqQuizUiState {
        val total: Int get() = answers.size
        val attemptedCount: Int get() = answers.count { it.isAttempted }
        val correctCount: Int get() = answers.count { it.isCorrect }
        val incorrectCount: Int get() = answers.count { it.isAttempted && !it.isCorrect }
        val skippedCount: Int get() = answers.count { !it.isAttempted }
    }
}

class McqViewModel(
    private val mcqRepository: McqRepository
) : ViewModel() {

    val subjectCounts: StateFlow<Map<String, Int>> = mcqRepository.observeCountsBySubject()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val totalCachedCount: StateFlow<Int> = mcqRepository.observeTotalCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val bookmarkedCount: StateFlow<Int> = mcqRepository.observeBookmarkedCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val quizHistory: StateFlow<List<McqQuizHistoryEntity>> = mcqRepository.observeQuizHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow<McqQuizUiState>(McqQuizUiState.SubjectSelection)
    val uiState: StateFlow<McqQuizUiState> = _uiState.asStateFlow()

    private val _isSyncingAll = MutableStateFlow(false)
    val isSyncingAll: StateFlow<Boolean> = _isSyncingAll.asStateFlow()

    private val _syncNotice = MutableStateFlow<String?>(null)
    val syncNotice: StateFlow<String?> = _syncNotice.asStateFlow()

    private var timerJob: Job? = null

    fun clearSyncNotice() {
        _syncNotice.value = null
    }

    fun syncAllMcqSubjects() {
        if (_isSyncingAll.value) return
        viewModelScope.launch {
            _isSyncingAll.value = true
            val summary = mcqRepository.syncAllRegisteredSubjects()
            _syncNotice.value = if (summary.loadedSubjects.isNotEmpty()) {
                "Synced ${summary.totalImported} questions across ${summary.loadedSubjects.size} subject(s)"
            } else {
                NetworkErrorFormatter.CONNECT_TO_NETWORK_MESSAGE
            }
            _isSyncingAll.value = false
        }
    }

    fun startQuiz(config: QuizLaunchConfig) {
        viewModelScope.launch {
            _uiState.value = McqQuizUiState.LoadingQuiz(config.scope)

            val rawPool = when (val scope = config.scope) {
                is QuizScope.Subject -> {
                    var cached = mcqRepository.getQuestionsForSubject(scope.spec.subjectId)
                    if (cached.isEmpty()) {
                        val syncRes = mcqRepository.syncSubject(scope.spec)
                        if (syncRes.isFailure) {
                            val err = NetworkErrorFormatter.userMessage(
                                throwable = syncRes.exceptionOrNull(),
                                fallback = "Unable to load ${scope.spec.displayTitle} right now."
                            )
                            _uiState.value = McqQuizUiState.QuizError(scope, err)
                            return@launch
                        }
                        cached = mcqRepository.getQuestionsForSubject(scope.spec.subjectId)
                    }
                    cached
                }
                QuizScope.AllSubjects -> {
                    var all = mcqRepository.getAllQuestions()
                    if (all.isEmpty()) {
                        mcqRepository.syncAllRegisteredSubjects()
                        all = mcqRepository.getAllQuestions()
                    }
                    all
                }
                QuizScope.Bookmarked -> mcqRepository.getBookmarkedQuestions()
            }

            if (rawPool.isEmpty()) {
                val msg = when (config.scope) {
                    QuizScope.Bookmarked -> "No bookmarked MCQs yet. Bookmark questions during practice or review."
                    QuizScope.AllSubjects -> "No cached MCQ questions available yet. Sync an active endpoint first."
                    is QuizScope.Subject -> "No valid questions found for ${config.scope.title}."
                }
                _uiState.value = McqQuizUiState.QuizError(config.scope, msg)
                return@launch
            }

            val ordered = if (config.randomSelection) rawPool.shuffled() else rawPool
            val selected = if (config.questionLimit != null && config.questionLimit > 0) {
                ordered.take(config.questionLimit)
            } else {
                ordered
            }

            _uiState.value = McqQuizUiState.ActiveQuiz(
                config = config,
                questions = selected,
                currentIndex = 0,
                remainingSeconds = config.secondsPerQuestion,
                startedAtMillis = System.currentTimeMillis()
            )
            if (config.timerEnabled) {
                startTimer()
            }
        }
    }

    fun retryLoad(scope: QuizScope, lastConfig: QuizLaunchConfig? = null) {
        viewModelScope.launch {
            _uiState.value = McqQuizUiState.LoadingQuiz(scope)
            if (scope is QuizScope.Subject) {
                val res = mcqRepository.syncSubject(scope.spec)
                if (res.isFailure) {
                    _uiState.value = McqQuizUiState.QuizError(
                        scope,
                        NetworkErrorFormatter.userMessage(
                            throwable = res.exceptionOrNull(),
                            fallback = "Unable to load ${scope.spec.displayTitle} right now."
                        )
                    )
                    return@launch
                }
            } else if (scope is QuizScope.AllSubjects) {
                mcqRepository.syncAllRegisteredSubjects()
            }
            startQuiz(lastConfig ?: QuizLaunchConfig(scope = scope))
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        val activeState = _uiState.value as? McqQuizUiState.ActiveQuiz ?: return
        if (!activeState.config.timerEnabled) return

        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val state = _uiState.value as? McqQuizUiState.ActiveQuiz ?: break
                if (!state.config.timerEnabled || state.showTimeoutDialog) break
                if (state.config.mode == QuizMode.PRACTICE && state.isCurrentLocked) break

                val next = state.remainingSeconds - 1
                if (next <= 0) {
                    if (state.config.mode == QuizMode.PRACTICE) {
                        _uiState.value = state.copy(
                            remainingSeconds = 0,
                            lockedIndices = state.lockedIndices + state.currentIndex,
                            timedOutIndices = state.timedOutIndices + state.currentIndex,
                            showTimeoutDialog = true
                        )
                    } else {
                        // In Exam mode, record timeout for current question and prompt/advance
                        _uiState.value = state.copy(
                            remainingSeconds = 0,
                            timedOutIndices = state.timedOutIndices + state.currentIndex,
                            showTimeoutDialog = true
                        )
                    }
                    break
                } else {
                    _uiState.value = state.copy(remainingSeconds = next)
                }
            }
        }
    }

    fun selectOption(optionIndex: Int) {
        val state = _uiState.value as? McqQuizUiState.ActiveQuiz ?: return
        val idx = state.currentIndex

        if (state.config.mode == QuizMode.PRACTICE) {
            if (state.lockedIndices.contains(idx)) return
            timerJob?.cancel()
            val q = state.questions[idx]
            val isCorrect = optionIndex == q.answerIndex

            _uiState.value = state.copy(
                selectedOptions = state.selectedOptions + (idx to optionIndex),
                lockedIndices = state.lockedIndices + idx
            )
            viewModelScope.launch {
                mcqRepository.recordQuestionResult(q.id, isCorrect)
            }
        } else {
            // Exam mode: allow changing selection before submitting
            _uiState.value = state.copy(
                selectedOptions = state.selectedOptions + (idx to optionIndex)
            )
        }
    }

    fun goToPreviousQuestion() {
        val state = _uiState.value as? McqQuizUiState.ActiveQuiz ?: return
        if (state.currentIndex <= 0) return
        timerJob?.cancel()
        val prevIdx = state.currentIndex - 1
        _uiState.value = state.copy(
            currentIndex = prevIdx,
            remainingSeconds = state.config.secondsPerQuestion,
            showTimeoutDialog = false
        )
        val shouldStartTimer = state.config.timerEnabled &&
            !(state.config.mode == QuizMode.PRACTICE && state.lockedIndices.contains(prevIdx))
        if (shouldStartTimer) startTimer()
    }

    fun goToNextQuestion() {
        val state = _uiState.value as? McqQuizUiState.ActiveQuiz ?: return
        if (state.currentIndex >= state.questions.lastIndex) {
            finalizeQuiz(state)
            return
        }
        timerJob?.cancel()
        val nextIdx = state.currentIndex + 1
        _uiState.value = state.copy(
            currentIndex = nextIdx,
            remainingSeconds = state.config.secondsPerQuestion,
            showTimeoutDialog = false
        )
        val shouldStartTimer = state.config.timerEnabled &&
            !(state.config.mode == QuizMode.PRACTICE && state.lockedIndices.contains(nextIdx))
        if (shouldStartTimer) startTimer()
    }

    fun dismissTimeoutDialogAndAdvance() {
        val state = _uiState.value as? McqQuizUiState.ActiveQuiz ?: return
        _uiState.value = state.copy(showTimeoutDialog = false)
        goToNextQuestion()
    }

    fun submitExam() {
        val state = _uiState.value as? McqQuizUiState.ActiveQuiz ?: return
        finalizeQuiz(state)
    }

    private fun finalizeQuiz(state: McqQuizUiState.ActiveQuiz) {
        timerJob?.cancel()
        val durationSec = ((System.currentTimeMillis() - state.startedAtMillis) / 1000L)
            .toInt()
            .coerceAtLeast(1)

        val answers = state.questions.mapIndexed { idx, q ->
            val selected = state.selectedOptions[idx]
            val timedOut = state.timedOutIndices.contains(idx)
            AnsweredMcq(
                mcq = q,
                selectedOptionIndex = selected,
                timedOut = timedOut
            )
        }

        // For Exam mode, record per-question outcomes on submission
        if (state.config.mode == QuizMode.EXAM) {
            viewModelScope.launch {
                answers.forEach { ans ->
                    if (ans.isAttempted) {
                        mcqRepository.recordQuestionResult(ans.mcq.id, ans.isCorrect)
                    }
                }
            }
        }

        val summary = McqQuizUiState.Summary(
            config = state.config,
            answers = answers,
            durationSeconds = durationSec
        )
        _uiState.value = summary

        viewModelScope.launch {
            mcqRepository.saveQuizHistory(
                McqQuizHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    mode = state.config.mode.name,
                    subjectKey = state.config.scope.key,
                    subjectTitle = state.config.scope.title,
                    totalQuestions = summary.total,
                    attemptedCount = summary.attemptedCount,
                    correctCount = summary.correctCount,
                    incorrectCount = summary.incorrectCount,
                    skippedCount = summary.skippedCount,
                    durationSeconds = durationSec
                )
            )
        }
    }

    fun toggleBookmarkForQuestion(questionId: String, currentlyBookmarked: Boolean) {
        val newBookmarkState = !currentlyBookmarked
        // Update active state immediately so UI reflects bookmark without losing quiz progress
        when (val s = _uiState.value) {
            is McqQuizUiState.ActiveQuiz -> {
                _uiState.value = s.copy(
                    questions = s.questions.map {
                        if (it.id == questionId) it.copy(isBookmarked = newBookmarkState) else it
                    }
                )
            }
            is McqQuizUiState.Summary -> {
                _uiState.value = s.copy(
                    answers = s.answers.map {
                        if (it.mcq.id == questionId) {
                            it.copy(mcq = it.mcq.copy(isBookmarked = newBookmarkState))
                        } else it
                    }
                )
            }
            else -> Unit
        }
        viewModelScope.launch {
            mcqRepository.toggleBookmark(questionId, currentlyBookmarked)
        }
    }

    fun clearQuizHistory() {
        viewModelScope.launch {
            mcqRepository.clearQuizHistory()
        }
    }

    fun exitToSubjects() {
        timerJob?.cancel()
        _uiState.value = McqQuizUiState.SubjectSelection
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }

    class Factory(
        private val mcqRepository: McqRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return McqViewModel(mcqRepository) as T
        }
    }
}
