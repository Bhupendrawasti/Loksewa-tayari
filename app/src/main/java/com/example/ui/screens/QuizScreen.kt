package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.McqQuizHistoryEntity
import com.example.data.remote.ContentSourceConfig
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudyCard
import com.example.ui.components.subjectVisualFor
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ErrorRedContainer
import com.example.ui.theme.ErrorRedDarkContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.SuccessGreenDarkContainer
import com.example.ui.viewmodel.McqQuizUiState
import com.example.ui.viewmodel.McqViewModel
import com.example.ui.viewmodel.QuizLaunchConfig
import com.example.ui.viewmodel.QuizMode
import com.example.ui.viewmodel.QuizScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ReviewFilter(val label: String) {
    ALL("All"),
    INCORRECT("Incorrect"),
    BOOKMARKED("Bookmarked")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    viewModel: McqViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val subjectCounts by viewModel.subjectCounts.collectAsStateWithLifecycle()
    val totalCachedCount by viewModel.totalCachedCount.collectAsStateWithLifecycle()
    val bookmarkedCount by viewModel.bookmarkedCount.collectAsStateWithLifecycle()
    val quizHistory by viewModel.quizHistory.collectAsStateWithLifecycle()
    val isSyncingAll by viewModel.isSyncingAll.collectAsStateWithLifecycle()
    val syncNotice by viewModel.syncNotice.collectAsStateWithLifecycle()

    var pendingConfigScope by remember { mutableStateOf<QuizScope?>(null) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(syncNotice) {
        val msg = syncNotice
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSyncNotice()
        }
    }

    BackHandler(enabled = uiState !is McqQuizUiState.SubjectSelection) {
        viewModel.exitToSubjects()
    }

    if (pendingConfigScope != null) {
        QuizConfigDialog(
            scope = pendingConfigScope!!,
            onDismiss = { pendingConfigScope = null },
            onStart = { config ->
                pendingConfigScope = null
                viewModel.startQuiz(config)
            }
        )
    }

    if (showHistoryDialog) {
        QuizHistoryDialog(
            history = quizHistory,
            onClear = viewModel::clearQuizHistory,
            onDismiss = { showHistoryDialog = false }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (uiState is McqQuizUiState.SubjectSelection) {
                                onBack()
                            } else {
                                viewModel.exitToSubjects()
                            }
                        },
                        modifier = Modifier.testTag("quiz_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    val title = when (val s = uiState) {
                        McqQuizUiState.SubjectSelection -> "MCQ Practice"
                        is McqQuizUiState.LoadingQuiz -> s.scope.title
                        is McqQuizUiState.QuizError -> s.scope.title
                        is McqQuizUiState.ActiveQuiz -> "${s.config.scope.title} • ${s.config.mode.label}"
                        is McqQuizUiState.Summary -> "Quiz Results & Review"
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    if (uiState is McqQuizUiState.SubjectSelection) {
                        IconButton(
                            onClick = { showHistoryDialog = true },
                            modifier = Modifier.testTag("quiz_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "Offline quiz history"
                            )
                        }
                        IconButton(
                            onClick = { viewModel.syncAllMcqSubjects() },
                            enabled = !isSyncingAll,
                            modifier = Modifier.testTag("quiz_sync_all_button")
                        ) {
                            if (isSyncingAll) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = "Sync MCQ endpoints"
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val state = uiState) {
                McqQuizUiState.SubjectSelection -> {
                    LazyVerticalGrid(
                        modifier = Modifier.fillMaxSize(),
                        columns = GridCells.Adaptive(minSize = 160.dp),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            McqQuickModesCard(
                                totalCached = totalCachedCount,
                                bookmarkedCount = bookmarkedCount,
                                historyCount = quizHistory.size,
                                onStartAllSubjects = { pendingConfigScope = QuizScope.AllSubjects },
                                onStartBookmarked = { pendingConfigScope = QuizScope.Bookmarked },
                                onOpenHistory = { showHistoryDialog = true }
                            )
                        }

                        items(ContentSourceConfig.mcqSubjectRegistry, key = { it.subjectId }) { spec ->
                            val visual = subjectVisualFor(spec.subjectId)
                            val cachedCount = subjectCounts[spec.subjectId] ?: 0
                            StudyCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quiz_subject_${spec.subjectId}"),
                                onClick = { pendingConfigScope = QuizScope.Subject(spec) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(visual.pastelContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = visual.icon,
                                        contentDescription = spec.displayTitle,
                                        tint = visual.tintColor,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = spec.displayTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = spec.subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                CategoryBadge(
                                    text = if (cachedCount > 0) "$cachedCount Cached" else "Tap to Fetch",
                                    containerColor = visual.pastelContainer,
                                    contentColor = visual.tintColor
                                )
                            }
                        }
                    }
                }

                is McqQuizUiState.LoadingQuiz -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Preparing ${state.scope.title}…")
                        }
                    }
                }

                is McqQuizUiState.QuizError -> {
                    Box(modifier = Modifier.padding(16.dp)) {
                        val friendlyMessage = if (state.message.contains("404", ignoreCase = true) ||
                            state.message.contains("http", ignoreCase = true)
                        ) {
                            "Questions for ${state.scope.title} are not available yet. Please try another subject or check back later."
                        } else {
                            state.message
                        }
                        EmptyStateCard(
                            icon = Icons.Default.CloudOff,
                            title = "Question Set Unavailable",
                            subtitle = friendlyMessage,
                            action = {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { viewModel.exitToSubjects() }) {
                                        Text("Back")
                                    }
                                    if (state.scope !is QuizScope.Bookmarked) {
                                        Button(onClick = { viewModel.retryLoad(state.scope) }) {
                                            Text("Retry")
                                        }
                                    }
                                }
                            }
                        )
                    }
                }

                is McqQuizUiState.ActiveQuiz -> {
                    ActiveQuizView(
                        state = state,
                        onSelectOption = viewModel::selectOption,
                        onPrevious = viewModel::goToPreviousQuestion,
                        onNext = viewModel::goToNextQuestion,
                        onSubmitExam = viewModel::submitExam,
                        onToggleBookmark = {
                            val q = state.currentQuestion
                            viewModel.toggleBookmarkForQuestion(q.id, q.isBookmarked)
                        },
                        onDismissTimeout = viewModel::dismissTimeoutDialogAndAdvance
                    )
                }

                is McqQuizUiState.Summary -> {
                    QuizSummaryView(
                        state = state,
                        onToggleBookmark = viewModel::toggleBookmarkForQuestion,
                        onRetry = { viewModel.startQuiz(state.config) },
                        onBackToSubjects = viewModel::exitToSubjects
                    )
                }
            }
        }
    }
}

@Composable
private fun McqQuickModesCard(
    totalCached: Int,
    bookmarkedCount: Int,
    historyCount: Int,
    onStartAllSubjects: () -> Unit,
    onStartBookmarked: () -> Unit,
    onOpenHistory: () -> Unit
) {
    StudyCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Practice & Exam Hub",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$totalCached offline MCQs • $bookmarkedCount saved • $historyCount attempt(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onOpenHistory) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("History")
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onStartAllSubjects,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quiz_all_subjects_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AllInclusive,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("All Subjects", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onStartBookmarked,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quiz_bookmarked_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Bookmark,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Saved ($bookmarkedCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun QuizConfigDialog(
    scope: QuizScope,
    onDismiss: () -> Unit,
    onStart: (QuizLaunchConfig) -> Unit
) {
    var mode by remember { mutableStateOf(QuizMode.PRACTICE) }
    var questionLimit by remember { mutableStateOf<Int?>(20) }
    var randomSelection by remember { mutableStateOf(true) }
    var timerEnabled by remember { mutableStateOf(true) }

    val countOptions: List<Int?> = listOf(10, 20, 30, 50, null)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = scope.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Quiz Mode",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuizMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.label) }
                        )
                    }
                }
                Text(
                    text = if (mode == QuizMode.PRACTICE) {
                        "Immediate feedback with correct answer & explanation after each question."
                    } else {
                        "Navigate freely across questions and submit at the end to view results."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Number of Questions",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    countOptions.forEach { limit ->
                        FilterChip(
                            selected = questionLimit == limit,
                            onClick = { questionLimit = limit },
                            label = { Text(limit?.toString() ?: "All") }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Randomize Questions", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = randomSelection,
                        onCheckedChange = { randomSelection = it }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Countdown Timer (30s/q)", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = timerEnabled,
                        onCheckedChange = { timerEnabled = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onStart(
                        QuizLaunchConfig(
                            scope = scope,
                            mode = mode,
                            questionLimit = questionLimit,
                            randomSelection = randomSelection,
                            timerEnabled = timerEnabled
                        )
                    )
                },
                modifier = Modifier.testTag("quiz_start_button")
            ) {
                Text("Start")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun QuizHistoryDialog(
    history: List<McqQuizHistoryEntity>,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Offline Quiz History") },
        text = {
            if (history.isEmpty()) {
                Text("No quiz attempts recorded yet. Complete a practice or exam session to track your progress.")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(history, key = { it.id }) { item ->
                        val pct = if (item.totalQuestions > 0) (item.correctCount * 100) / item.totalQuestions else 0
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = item.subjectTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    CategoryBadge(text = item.mode)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Score: ${item.correctCount}/${item.totalQuestions} ($pct%) • Wrong: ${item.incorrectCount} • Skipped: ${item.skippedCount}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${dateFormat.format(Date(item.completedAt))} • ${item.durationSeconds}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
        dismissButton = {
            if (history.isNotEmpty()) {
                TextButton(onClick = onClear) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    )
}

@Composable
private fun ActiveQuizView(
    state: McqQuizUiState.ActiveQuiz,
    onSelectOption: (Int) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSubmitExam: () -> Unit,
    onToggleBookmark: () -> Unit,
    onDismissTimeout: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background == Color(0xFF121212) || isSystemInDarkTheme()
    val animatedProgress by animateFloatAsState(
        targetValue = (state.currentIndex + 1f) / state.questions.size.toFloat(),
        label = "quiz_progress"
    )
    val currentQuestion = state.currentQuestion
    val isPractice = state.config.mode == QuizMode.PRACTICE
    val showFeedback = isPractice && state.isCurrentLocked
    val selectedOption = state.currentSelection

    if (state.showTimeoutDialog) {
        AlertDialog(
            onDismissRequest = onDismissTimeout,
            title = { Text("Time Expired!") },
            text = {
                Text(
                    if (isPractice) {
                        "The timer ended. Correct answer: ${
                            currentQuestion.options.getOrElse(currentQuestion.answerIndex) { currentQuestion.answerText }
                        }"
                    } else {
                        "The timer for this question ended. Continue to the next question."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onDismissTimeout,
                    modifier = Modifier.testTag("quiz_timeout_continue")
                ) {
                    Text(if (state.currentIndex == state.questions.lastIndex) "Finish" else "Next Question")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Question ${state.currentIndex + 1} of ${state.questions.size}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Attempted: ${state.attemptedCount}/${state.questions.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (state.config.timerEnabled) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (state.remainingSeconds <= 10) {
                            ErrorRedContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = "Remaining time",
                                tint = if (state.remainingSeconds <= 10) {
                                    ErrorRed
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${state.remainingSeconds}s",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (state.remainingSeconds <= 10) {
                                    ErrorRed
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.testTag("quiz_bookmark_button")
                ) {
                    Icon(
                        imageVector = if (currentQuestion.isBookmarked) {
                            Icons.Default.Bookmark
                        } else {
                            Icons.Default.BookmarkBorder
                        },
                        contentDescription = "Bookmark question",
                        tint = if (currentQuestion.isBookmarked) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }

        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(8.dp))
        )

        Crossfade(
            targetState = state.currentIndex,
            label = "quiz_question_crossfade"
        ) { idx ->
            val q = state.questions.getOrNull(idx) ?: return@Crossfade
            val selectedOptionForIdx = state.selectedOptions[idx]
            val showFeedbackForIdx = isPractice && state.lockedIndices.contains(idx)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudyCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryBadge(text = q.subjectLabel)
                        if (q.attemptsCount > 0) {
                            Text(
                                text = "Accuracy: ${q.correctCount}/${q.attemptsCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = q.question,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (q.imageUrl.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        AsyncImage(
                            model = q.imageUrl,
                            contentDescription = q.question,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                }

                q.options.forEachIndexed { optionIdx, optionText ->
                    val isSelected = selectedOptionForIdx == optionIdx
                    val isCorrect = optionIdx == q.answerIndex

                    val targetBg = when {
                        showFeedbackForIdx && isCorrect ->
                            if (isDark) SuccessGreenDarkContainer else SuccessGreenContainer
                        showFeedbackForIdx && isSelected && !isCorrect ->
                            if (isDark) ErrorRedDarkContainer else ErrorRedContainer
                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val targetBorder = when {
                        showFeedbackForIdx && isCorrect -> SuccessGreen
                        showFeedbackForIdx && isSelected && !isCorrect -> ErrorRed
                        isSelected -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }

                    val bgColor by animateColorAsState(targetValue = targetBg, label = "opt_bg_$optionIdx")
                    val borderColor by animateColorAsState(targetValue = targetBorder, label = "opt_bd_$optionIdx")

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !showFeedbackForIdx) {
                                onSelectOption(optionIdx)
                            }
                            .testTag("quiz_option_$optionIdx"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = bgColor),
                        border = BorderStroke(
                            if ((showFeedback && (isCorrect || isSelected)) || isSelected) 2.dp else 1.dp,
                            borderColor
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = ('A' + optionIdx).toString(),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = optionText,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected || (showFeedbackForIdx && isCorrect)) {
                                    FontWeight.SemiBold
                                } else {
                                    FontWeight.Normal
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (showFeedbackForIdx && isCorrect) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Correct",
                                    tint = SuccessGreen
                                )
                            } else if (showFeedbackForIdx && isSelected && !isCorrect) {
                                Icon(
                                    imageVector = Icons.Default.Cancel,
                                    contentDescription = "Incorrect",
                                    tint = ErrorRed
                                )
                            }
                        }
                    }
                }

                if (showFeedbackForIdx) {
                    StudyCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Correct Answer: ${q.answerText}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        if (q.explanation.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = q.explanation,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onPrevious,
                enabled = state.currentIndex > 0,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("quiz_prev_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Previous")
            }

            if (state.config.mode == QuizMode.EXAM && state.currentIndex == state.questions.lastIndex) {
                Button(
                    onClick = onSubmitExam,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quiz_submit_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DoneAll,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Submit Exam")
                }
            } else {
                Button(
                    onClick = onNext,
                    enabled = if (isPractice) state.isCurrentLocked else true,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quiz_next_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        if (state.currentIndex == state.questions.lastIndex) "View Results" else "Next"
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (state.config.mode == QuizMode.EXAM && state.currentIndex < state.questions.lastIndex) {
            OutlinedButton(
                onClick = onSubmitExam,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("quiz_submit_early_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Submit Exam (${state.attemptedCount}/${state.questions.size} Answered)")
            }
        }
    }
}

@Composable
private fun QuizSummaryView(
    state: McqQuizUiState.Summary,
    onToggleBookmark: (String, Boolean) -> Unit,
    onRetry: () -> Unit,
    onBackToSubjects: () -> Unit
) {
    val percentage = if (state.total > 0) (state.correctCount * 100) / state.total else 0
    var reviewFilter by rememberSaveable { mutableStateOf(ReviewFilter.ALL) }

    val filteredAnswers = remember(state.answers, reviewFilter) {
        when (reviewFilter) {
            ReviewFilter.ALL -> state.answers
            ReviewFilter.INCORRECT -> state.answers.filter { !it.isCorrect }
            ReviewFilter.BOOKMARKED -> state.answers.filter { it.mcq.isBookmarked }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            StudyCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "Quiz completed",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "${state.correctCount} / ${state.total} Correct ($percentage%)",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${state.config.scope.title} • ${state.config.mode.label} • ${state.durationSeconds}s",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatBadge("Attempted", "${state.attemptedCount}", MaterialTheme.colorScheme.primary)
                        StatBadge("Correct", "${state.correctCount}", SuccessGreen)
                        StatBadge("Incorrect", "${state.incorrectCount}", ErrorRed)
                        StatBadge("Skipped", "${state.skippedCount}", MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onBackToSubjects,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quiz_summary_subjects"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Subjects")
                        }
                        Button(
                            onClick = onRetry,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quiz_summary_retry"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Answer Review",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReviewFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = reviewFilter == filter,
                        onClick = { reviewFilter = filter },
                        label = { Text(filter.label) }
                    )
                }
            }
        }

        itemsIndexed(filteredAnswers, key = { idx, it -> "${it.mcq.id}_$idx" }) { index, item ->
            val userChoice = item.selectedOptionIndex?.let { item.mcq.options.getOrNull(it) }
                ?: if (item.timedOut) "Timed out" else "Skipped"
            val correctChoice = item.mcq.options.getOrElse(item.mcq.answerIndex) { item.mcq.answerText }

            StudyCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (item.isCorrect) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            contentDescription = null,
                            tint = if (item.isCorrect) SuccessGreen else ErrorRed,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Q${index + 1}. ${item.mcq.question}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = { onToggleBookmark(item.mcq.id, item.mcq.isBookmarked) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (item.mcq.isBookmarked) {
                                Icons.Default.Bookmark
                            } else {
                                Icons.Default.BookmarkBorder
                            },
                            contentDescription = "Bookmark question",
                            tint = if (item.mcq.isBookmarked) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Your answer: $userChoice",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (item.isCorrect) SuccessGreen else ErrorRed
                )
                Text(
                    text = "Correct answer: $correctChoice",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (item.mcq.explanation.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.mcq.explanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBadge(
    label: String,
    value: String,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
