package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ContentRepository
import com.example.data.PreferencesStore
import com.example.data.ThemeMode
import com.example.data.local.BookmarkEntity
import com.example.data.local.GaukhaneKathaEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.PaginationStateEntity
import com.example.data.local.SourceSyncStatusEntity
import com.example.data.model.ContentArticle
import com.example.data.model.SubjectFeedSnapshot
import com.example.data.remote.ContentSourceId
import com.example.data.remote.NetworkErrorFormatter
import com.example.data.repository.CurrentAffairsRepository
import com.example.data.repository.GaukhaneKathaRepository
import com.example.data.repository.GorkhapatraRepository
import com.example.data.repository.IQNotesRepository
import com.example.data.repository.ObjectiveNotesRepository
import com.example.data.repository.OldQuestionPapersRepository
import com.example.data.repository.SubjectiveNotesRepository
import com.example.data.sync.ContentSyncManager
import com.example.data.sync.SyncProgressSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: ContentRepository,
    private val objectiveRepo: ObjectiveNotesRepository,
    private val iqRepo: IQNotesRepository,
    private val currentAffairsRepo: CurrentAffairsRepository,
    private val gorkhapatraRepo: GorkhapatraRepository,
    private val oldQuestionsRepo: OldQuestionPapersRepository,
    private val subjectiveRepo: SubjectiveNotesRepository,
    private val gaukhaneRepo: GaukhaneKathaRepository,
    private val syncManager: ContentSyncManager,
    private val preferences: PreferencesStore
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = preferences.theme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val fontSize: StateFlow<Int> = preferences.fontSize
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 16)

    val lastSyncTimestamp: StateFlow<Long> = preferences.lastSyncTimestamp
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val syncProgress: StateFlow<SyncProgressSnapshot> = syncManager.progress
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SyncProgressSnapshot())

    val sourceStatuses: StateFlow<List<SourceSyncStatusEntity>> = syncManager.sourceStatuses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val objectiveSubjects: StateFlow<List<SubjectFeedSnapshot>> = objectiveRepo.observeSubjectSnapshots()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allArticles: StateFlow<List<ContentArticle>> = repository.allArticles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentAffairs: StateFlow<List<ContentArticle>> = currentAffairsRepo.observeArticles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val gorkhapatraArticles: StateFlow<List<ContentArticle>> = gorkhapatraRepo.observeArticles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val iqArticles: StateFlow<List<ContentArticle>> = iqRepo.observeArticles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val oldQuestionArticles: StateFlow<List<ContentArticle>> = oldQuestionsRepo.observeArticles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subjectiveArticles: StateFlow<List<ContentArticle>> = subjectiveRepo.observeArticles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val riddles: StateFlow<List<GaukhaneKathaEntity>> = gaukhaneRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentHistory: StateFlow<List<HistoryEntity>> = repository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val searchResults: StateFlow<List<ContentArticle>> = _searchQuery
        .flatMapLatest { q ->
            if (q.isBlank()) repository.allArticles else repository.searchArticles(q.trim())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _randomRiddle = MutableStateFlow<GaukhaneKathaEntity?>(null)
    val randomRiddle: StateFlow<GaukhaneKathaEntity?> = _randomRiddle.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun observeObjectiveSubjectArticles(subjectId: String): Flow<List<ContentArticle>> =
        objectiveRepo.observeBySubject(subjectId)

    fun observeObjectiveSubjectPagination(subjectId: String): Flow<PaginationStateEntity?> =
        objectiveRepo.subjectFeedRepository.observeSubjectPagination(subjectId)

    fun observeSourceArticles(sourceId: String): Flow<List<ContentArticle>> = when (sourceId) {
        ContentSourceId.IQ_NOTES.id -> iqRepo.observeArticles()
        ContentSourceId.CURRENT_AFFAIRS.id -> currentAffairsRepo.observeArticles()
        ContentSourceId.GORKHAPATRA_DIGEST.id -> gorkhapatraRepo.observeArticles()
        ContentSourceId.OLD_QUESTION_PAPERS.id -> oldQuestionsRepo.observeArticles()
        ContentSourceId.SUBJECTIVE_NOTES.id -> subjectiveRepo.observeArticles()
        ContentSourceId.OBJECTIVE_NOTES.id -> objectiveRepo.observeAll()
        else -> flowOf(emptyList())
    }

    fun observeSourcePagination(sourceId: String): Flow<PaginationStateEntity?> = when (sourceId) {
        ContentSourceId.IQ_NOTES.id -> iqRepo.observePagination()
        ContentSourceId.CURRENT_AFFAIRS.id -> currentAffairsRepo.observePagination()
        ContentSourceId.GORKHAPATRA_DIGEST.id -> gorkhapatraRepo.observePagination()
        ContentSourceId.OLD_QUESTION_PAPERS.id -> oldQuestionsRepo.observePagination()
        ContentSourceId.SUBJECTIVE_NOTES.id -> subjectiveRepo.observePagination()
        else -> flowOf(null)
    }

    fun triggerSyncAll() {
        viewModelScope.launch {
            val result = syncManager.syncAll()
            _statusBanner.value = when {
                result.failedSources.isEmpty() ->
                    "Synced ${result.totalDownloaded} items (${result.newlyAdded} new)"
                result.totalDownloaded == 0 ->
                    NetworkErrorFormatter.CONNECT_TO_NETWORK_MESSAGE
                else ->
                    "Synced ${result.totalDownloaded} items; some sources need a network connection."
            }
        }
    }

    fun retryFailedSources() {
        viewModelScope.launch {
            val result = syncManager.retryFailedSources()
            _statusBanner.value = when {
                result.failedSources.isEmpty() ->
                    "Retry completed: ${result.totalDownloaded} items synced"
                result.totalDownloaded == 0 ->
                    NetworkErrorFormatter.CONNECT_TO_NETWORK_MESSAGE
                else ->
                    "Synced ${result.totalDownloaded} items; ${NetworkErrorFormatter.CONNECT_TO_NETWORK_MESSAGE}"
            }
        }
    }

    fun syncSingleSource(sourceId: String) {
        val source = ContentSourceId.entries.firstOrNull { it.id == sourceId } ?: return
        viewModelScope.launch {
            syncManager.syncSource(source).fold(
                onSuccess = { (dl, added) ->
                    _statusBanner.value = "${source.displayName}: $dl fetched ($added new)"
                },
                onFailure = { err ->
                    _statusBanner.value = NetworkErrorFormatter.userMessage(err)
                }
            )
        }
    }

    fun refreshObjectiveSubject(subjectId: String) {
        viewModelScope.launch {
            objectiveRepo.refreshSubject(subjectId)
        }
    }

    fun loadNextObjectivePage(subjectId: String) {
        viewModelScope.launch {
            objectiveRepo.loadNextSubjectPage(subjectId)
        }
    }

    fun refreshSourceFeed(sourceId: String) {
        viewModelScope.launch {
            when (sourceId) {
                ContentSourceId.IQ_NOTES.id -> iqRepo.refresh()
                ContentSourceId.CURRENT_AFFAIRS.id -> currentAffairsRepo.refresh()
                ContentSourceId.GORKHAPATRA_DIGEST.id -> gorkhapatraRepo.refresh()
                ContentSourceId.OLD_QUESTION_PAPERS.id -> oldQuestionsRepo.refresh()
                ContentSourceId.SUBJECTIVE_NOTES.id -> subjectiveRepo.refresh()
                else -> Unit
            }
        }
    }

    fun loadNextSourcePage(sourceId: String) {
        viewModelScope.launch {
            when (sourceId) {
                ContentSourceId.IQ_NOTES.id -> iqRepo.loadNextPage()
                ContentSourceId.CURRENT_AFFAIRS.id -> currentAffairsRepo.loadNextPage()
                ContentSourceId.GORKHAPATRA_DIGEST.id -> gorkhapatraRepo.loadNextPage()
                ContentSourceId.OLD_QUESTION_PAPERS.id -> oldQuestionsRepo.loadNextPage()
                ContentSourceId.SUBJECTIVE_NOTES.id -> subjectiveRepo.loadNextPage()
                else -> Unit
            }
        }
    }

    fun refreshGaukhaneKatha() {
        viewModelScope.launch {
            gaukhaneRepo.sync().fold(
                onSuccess = { res ->
                    _statusBanner.value = "Loaded ${res.downloadedCount} Gaukhane Katha riddles"
                },
                onFailure = { err ->
                    _statusBanner.value = NetworkErrorFormatter.userMessage(err)
                }
            )
        }
    }

    fun toggleRiddleBookmark(riddle: GaukhaneKathaEntity) {
        viewModelScope.launch {
            gaukhaneRepo.toggleBookmark(riddle)
        }
    }

    fun pickRandomRiddle() {
        viewModelScope.launch {
            _randomRiddle.value = gaukhaneRepo.getRandom()
        }
    }

    fun clearRandomRiddle() {
        _randomRiddle.value = null
    }

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { preferences.setTheme(mode) }
    }

    fun setFontSize(size: Int) {
        viewModelScope.launch { preferences.setFontSize(size) }
    }

    fun removeBookmark(contentId: String) {
        viewModelScope.launch { repository.removeBookmark(contentId) }
    }

    class Factory(
        private val repository: ContentRepository,
        private val objectiveRepo: ObjectiveNotesRepository,
        private val iqRepo: IQNotesRepository,
        private val currentAffairsRepo: CurrentAffairsRepository,
        private val gorkhapatraRepo: GorkhapatraRepository,
        private val oldQuestionsRepo: OldQuestionPapersRepository,
        private val subjectiveRepo: SubjectiveNotesRepository,
        private val gaukhaneRepo: GaukhaneKathaRepository,
        private val syncManager: ContentSyncManager,
        private val preferences: PreferencesStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                repository = repository,
                objectiveRepo = objectiveRepo,
                iqRepo = iqRepo,
                currentAffairsRepo = currentAffairsRepo,
                gorkhapatraRepo = gorkhapatraRepo,
                oldQuestionsRepo = oldQuestionsRepo,
                subjectiveRepo = subjectiveRepo,
                gaukhaneRepo = gaukhaneRepo,
                syncManager = syncManager,
                preferences = preferences
            ) as T
        }
    }
}
