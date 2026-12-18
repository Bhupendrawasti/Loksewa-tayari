package com.example.data.sync

import com.example.data.local.AppDatabase
import com.example.data.local.RemoteSourceEntity
import com.example.data.local.SourceSyncStatusEntity
import com.example.data.local.SubjectEntity
import com.example.data.model.SyncState
import com.example.data.remote.ContentSourceConfig
import com.example.data.remote.ContentSourceId
import com.example.data.remote.NetworkErrorFormatter
import com.example.data.repository.CurrentAffairsRepository
import com.example.data.repository.GaukhaneKathaRepository
import com.example.data.repository.GorkhapatraRepository
import com.example.data.repository.IQNotesRepository
import com.example.data.repository.McqRepository
import com.example.data.repository.ObjectiveNotesRepository
import com.example.data.repository.OldQuestionPapersRepository
import com.example.data.repository.SubjectiveNotesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class SyncProgressSnapshot(
    val isSyncing: Boolean = false,
    val currentSourceName: String? = null,
    val totalDownloaded: Int = 0,
    val newlyAdded: Int = 0,
    val failedSources: List<String> = emptyList(),
    val lastSuccessTimestamp: Long = 0L
)

class ContentSyncManager(
    private val db: AppDatabase,
    private val objectiveRepo: ObjectiveNotesRepository,
    private val iqRepo: IQNotesRepository,
    private val currentAffairsRepo: CurrentAffairsRepository,
    private val gorkhapatraRepo: GorkhapatraRepository,
    private val oldQuestionsRepo: OldQuestionPapersRepository,
    private val subjectiveRepo: SubjectiveNotesRepository,
    private val mcqRepo: McqRepository,
    private val gaukhaneRepo: GaukhaneKathaRepository,
    private val preferences: com.example.data.PreferencesStore
) {
    private val syncMutex = Mutex()

    private val _progress = MutableStateFlow(SyncProgressSnapshot())
    val progress: StateFlow<SyncProgressSnapshot> = _progress.asStateFlow()

    val sourceStatuses: Flow<List<SourceSyncStatusEntity>> = db.syncStatusDao().observeAll()

    suspend fun ensureSourceMetadataSeeded() = withContext(Dispatchers.IO) {
        val sources = ContentSourceId.entries.map { src ->
            RemoteSourceEntity(
                sourceId = src.id,
                displayName = src.displayName,
                baseUrl = src.baseUrl,
                sourceKind = src.sourceKind.name
            )
        }
        val subjects = ContentSourceConfig.objectiveSubjects.mapIndexed { idx, spec ->
            SubjectEntity(
                subjectId = spec.id,
                sourceId = ContentSourceId.OBJECTIVE_NOTES.id,
                bloggerLabel = spec.bloggerLabel,
                englishTitle = spec.englishTitle,
                feedUrl = ContentSourceConfig.bloggerFeedUrl(
                    baseUrl = ContentSourceId.OBJECTIVE_NOTES.baseUrl,
                    label = spec.bloggerLabel
                ),
                displayOrder = idx
            )
        }
        db.sourceAndSubjectDao().upsertSources(sources)
        db.sourceAndSubjectDao().upsertSubjects(subjects)

        for (src in ContentSourceId.entries) {
            if (db.syncStatusDao().get(src.id) == null) {
                db.syncStatusDao().upsert(
                    SourceSyncStatusEntity(
                        sourceId = src.id,
                        displayName = src.displayName,
                        state = SyncState.IDLE.name
                    )
                )
            }
        }
    }

    suspend fun syncAll(): SyncProgressSnapshot = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            ensureSourceMetadataSeeded()
            var downloadedSum = 0
            var newSum = 0
            val failedList = mutableListOf<String>()
            var anySuccess = false

            _progress.value = _progress.value.copy(
                isSyncing = true,
                currentSourceName = "Starting sync…",
                totalDownloaded = 0,
                newlyAdded = 0,
                failedSources = emptyList()
            )

            for (source in ContentSourceId.entries) {
                _progress.value = _progress.value.copy(currentSourceName = source.displayName)
                val outcome = runSingleSourceInternal(source)
                if (outcome.isSuccess) {
                    anySuccess = true
                    val (dl, added) = outcome.getOrDefault(0 to 0)
                    downloadedSum += dl
                    newSum += added
                } else {
                    failedList.add(source.displayName)
                }
                _progress.value = _progress.value.copy(
                    totalDownloaded = downloadedSum,
                    newlyAdded = newSum,
                    failedSources = failedList.toList()
                )
            }

            val finalSuccessTs = if (anySuccess) {
                val now = System.currentTimeMillis()
                preferences.recordSync(now)
                now
            } else {
                _progress.value.lastSuccessTimestamp
            }

            val snapshot = SyncProgressSnapshot(
                isSyncing = false,
                currentSourceName = null,
                totalDownloaded = downloadedSum,
                newlyAdded = newSum,
                failedSources = failedList.toList(),
                lastSuccessTimestamp = finalSuccessTs
            )
            _progress.value = snapshot
            snapshot
        }
    }

    suspend fun syncSource(source: ContentSourceId): Result<Pair<Int, Int>> = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            ensureSourceMetadataSeeded()
            _progress.value = _progress.value.copy(
                isSyncing = true,
                currentSourceName = source.displayName
            )
            val result = runSingleSourceInternal(source)
            val now = System.currentTimeMillis()
            if (result.isSuccess) {
                preferences.recordSync(now)
            }
            val prev = _progress.value
            _progress.value = prev.copy(
                isSyncing = false,
                currentSourceName = null,
                failedSources = if (result.isSuccess) {
                    prev.failedSources - source.displayName
                } else {
                    (prev.failedSources + source.displayName).distinct()
                },
                lastSuccessTimestamp = if (result.isSuccess) now else prev.lastSuccessTimestamp
            )
            result
        }
    }

    suspend fun syncObjectiveSubject(subjectId: String): Result<Int> = withContext(Dispatchers.IO) {
        ensureSourceMetadataSeeded()
        objectiveRepo.refreshSubject(subjectId).map { it.newlyAddedCount }
    }

    suspend fun retryFailedSources(): SyncProgressSnapshot = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            ensureSourceMetadataSeeded()
            val failedNames = _progress.value.failedSources
            val targets = ContentSourceId.entries.filter { it.displayName in failedNames }
                .ifEmpty { ContentSourceId.entries }

            var downloadedSum = 0
            var newSum = 0
            val stillFailed = mutableListOf<String>()

            _progress.value = _progress.value.copy(isSyncing = true)
            for (source in targets) {
                _progress.value = _progress.value.copy(currentSourceName = source.displayName)
                val res = runSingleSourceInternal(source)
                if (res.isSuccess) {
                    val (dl, added) = res.getOrDefault(0 to 0)
                    downloadedSum += dl
                    newSum += added
                } else {
                    stillFailed.add(source.displayName)
                }
            }
            val now = if (stillFailed.size < targets.size) {
                System.currentTimeMillis().also { preferences.recordSync(it) }
            } else {
                _progress.value.lastSuccessTimestamp
            }
            val snap = SyncProgressSnapshot(
                isSyncing = false,
                currentSourceName = null,
                totalDownloaded = downloadedSum,
                newlyAdded = newSum,
                failedSources = stillFailed,
                lastSuccessTimestamp = now
            )
            _progress.value = snap
            snap
        }
    }

    private suspend fun runSingleSourceInternal(source: ContentSourceId): Result<Pair<Int, Int>> {
        val attemptTime = System.currentTimeMillis()
        val prev = db.syncStatusDao().get(source.id)
        db.syncStatusDao().upsert(
            (prev ?: SourceSyncStatusEntity(source.id, source.displayName)).copy(
                state = SyncState.SYNCING.name,
                lastAttemptAt = attemptTime,
                errorMessage = null
            )
        )

        return try {
            val (downloaded, newlyAdded, warningMsg) = when (source) {
                ContentSourceId.OBJECTIVE_NOTES -> {
                    val res = objectiveRepo.syncAllSubjects().getOrThrow()
                    Triple(res.downloadedCount, res.newlyAddedCount, null)
                }
                ContentSourceId.IQ_NOTES -> {
                    val res = iqRepo.refresh().getOrThrow()
                    Triple(res.downloadedCount, res.newlyAddedCount, null)
                }
                ContentSourceId.CURRENT_AFFAIRS -> {
                    val res = currentAffairsRepo.refresh().getOrThrow()
                    Triple(res.downloadedCount, res.newlyAddedCount, null)
                }
                ContentSourceId.GORKHAPATRA_DIGEST -> {
                    val res = gorkhapatraRepo.refresh().getOrThrow()
                    Triple(res.downloadedCount, res.newlyAddedCount, null)
                }
                ContentSourceId.OLD_QUESTION_PAPERS -> {
                    val res = oldQuestionsRepo.refresh().getOrThrow()
                    Triple(res.downloadedCount, res.newlyAddedCount, null)
                }
                ContentSourceId.SUBJECTIVE_NOTES -> {
                    val res = subjectiveRepo.refresh().getOrThrow()
                    Triple(res.downloadedCount, res.newlyAddedCount, null)
                }
                ContentSourceId.MCQ_PRACTICE -> {
                    val summary = mcqRepo.syncAllRegisteredSubjects()
                    if (summary.loadedSubjects.isEmpty() && summary.failedSubjects.isNotEmpty()) {
                        throw IllegalStateException("Unable to reach MCQ server")
                    }
                    Triple(summary.totalImported, summary.newlyAdded, null)
                }
                ContentSourceId.GAUKHANE_KATHA -> {
                    val res = gaukhaneRepo.sync().getOrThrow()
                    Triple(res.downloadedCount, res.newlyAddedCount, null)
                }
            }

            db.syncStatusDao().upsert(
                SourceSyncStatusEntity(
                    sourceId = source.id,
                    displayName = source.displayName,
                    state = SyncState.SUCCESS.name,
                    lastAttemptAt = attemptTime,
                    lastSuccessAt = System.currentTimeMillis(),
                    downloadedCount = downloaded,
                    newlyAddedCount = newlyAdded,
                    errorMessage = warningMsg
                )
            )
            Result.success(downloaded to newlyAdded)
        } catch (t: Throwable) {
            db.syncStatusDao().upsert(
                (prev ?: SourceSyncStatusEntity(source.id, source.displayName)).copy(
                    state = SyncState.FAILED.name,
                    lastAttemptAt = attemptTime,
                    errorMessage = NetworkErrorFormatter.userMessage(t)
                )
            )
            Result.failure(t)
        }
    }
}
