package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.GaukhaneKathaEntity
import com.example.data.local.McqQuizHistoryEntity
import com.example.data.local.PaginationStateEntity
import com.example.data.model.ArticleAttachment
import com.example.data.model.ArticleContentType
import com.example.data.model.ContentArticle
import com.example.data.model.McqQuestionItem
import com.example.data.remote.BloggerFeedParser
import com.example.data.remote.ContentSourceConfig
import com.example.data.remote.ContentSourceId
import com.example.data.remote.ExistingMcqMeta
import com.example.data.remote.GaukhaneJsonParser
import com.example.data.remote.McqJsonParser
import com.example.data.remote.McqRemoteDataSource
import com.example.data.remote.McqSubjectSpec
import com.example.data.remote.NetworkErrorFormatter
import com.example.data.remote.RawFeedApiService
import com.example.data.remote.RemoteNetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File

class BloggerSourceRepository(
    private val db: AppDatabase,
    private val source: ContentSourceId,
    private val contentType: ArticleContentType,
    private val defaultSubjectId: String,
    private val defaultCategoryLabel: String,
    private val api: RawFeedApiService = RemoteNetworkClient.rawApi
) {
    private val feedKey = "source:${source.id}"

    fun observeArticles(): Flow<List<ContentArticle>> {
        return db.articleDao()
            .observeBySource(source.id)
            .map { list -> list.map { it.toDomain() } }
    }

    fun observePagination(): Flow<PaginationStateEntity?> = db.paginationDao().observe(feedKey)

    suspend fun refresh(): Result<PageSyncResult> =
        fetchPage(startIndex = ContentSourceConfig.BLOGGER_INITIAL_START_INDEX, isRefresh = true)

    suspend fun loadNextPage(): Result<PageSyncResult> = withContext(Dispatchers.IO) {
        val current = db.paginationDao().get(feedKey)
        if (current != null) {
            if (current.isSyncing) {
                return@withContext Result.success(
                    PageSyncResult(0, 0, current.totalResults, current.hasMore)
                )
            }
            if (!current.hasMore) {
                return@withContext Result.success(
                    PageSyncResult(0, 0, current.totalResults, false)
                )
            }
        }
        val nextStart = current?.nextStartIndex ?: ContentSourceConfig.BLOGGER_INITIAL_START_INDEX
        fetchPage(startIndex = nextStart, isRefresh = false)
    }

    private suspend fun fetchPage(startIndex: Int, isRefresh: Boolean): Result<PageSyncResult> =
        withContext(Dispatchers.IO) {
            val url = ContentSourceConfig.bloggerFeedUrl(
                baseUrl = source.baseUrl,
                label = null,
                maxResults = ContentSourceConfig.BLOGGER_PAGE_SIZE,
                startIndex = startIndex
            )
            val prev = db.paginationDao().get(feedKey)
            db.paginationDao().upsert(
                (prev ?: PaginationStateEntity(
                    feedKey = feedKey,
                    sourceId = source.id,
                    subjectId = defaultSubjectId,
                    feedUrl = url
                )).copy(isSyncing = true, errorMessage = null)
            )

            try {
                val resp = api.fetchRaw(url)
                if (!resp.isSuccessful) {
                    throw IllegalStateException("HTTP ${resp.code()} fetching ${source.displayName}")
                }
                val rawBody = resp.body()?.string().orEmpty()
                val parsed = BloggerFeedParser.parse(rawBody).getOrThrow()
                val entries = parsed.feed?.entry.orEmpty()
                val totalResults = parsed.feed?.totalResults?.text()?.toIntOrNull() ?: entries.size

                val mapped = entries.mapNotNull { entry ->
                    BloggerMapper.mapEntry(
                        entry = entry,
                        source = source,
                        contentType = contentType,
                        subjectId = defaultSubjectId,
                        fallbackCategoryLabel = defaultCategoryLabel
                    )
                }
                val articles = mapped.map { it.first }
                val attachments = mapped.flatMap { it.second }

                val existingIds = if (articles.isEmpty()) emptySet()
                else db.articleDao().findExistingIds(articles.map { it.id }).toSet()
                val newCount = articles.count { !existingIds.contains(it.id) }

                db.articleDao().upsertArticlesWithAttachments(articles, attachments)

                val nextStart = if (isRefresh) entries.size + 1 else startIndex + entries.size
                val hasMore = entries.isNotEmpty() &&
                    nextStart <= totalResults &&
                    entries.size >= ContentSourceConfig.BLOGGER_PAGE_SIZE

                db.paginationDao().upsert(
                    PaginationStateEntity(
                        feedKey = feedKey,
                        sourceId = source.id,
                        subjectId = defaultSubjectId,
                        feedUrl = url,
                        nextStartIndex = nextStart,
                        totalResults = totalResults,
                        pageSize = ContentSourceConfig.BLOGGER_PAGE_SIZE,
                        hasMore = hasMore,
                        isSyncing = false,
                        lastFetchedAt = System.currentTimeMillis(),
                        errorMessage = null
                    )
                )

                Result.success(
                    PageSyncResult(
                        downloadedCount = articles.size,
                        newlyAddedCount = newCount,
                        totalResults = totalResults,
                        hasMore = hasMore
                    )
                )
            } catch (t: Throwable) {
                val latest = db.paginationDao().get(feedKey) ?: PaginationStateEntity(
                    feedKey = feedKey,
                    sourceId = source.id,
                    subjectId = defaultSubjectId,
                    feedUrl = url
                )
                db.paginationDao().upsert(
                    latest.copy(
                        isSyncing = false,
                        errorMessage = NetworkErrorFormatter.userMessage(t)
                    )
                )
                Result.failure(t)
            }
        }
}

class ObjectiveNotesRepository(
    private val db: AppDatabase,
    val subjectFeedRepository: SubjectFeedRepository
) {
    private val allFeedRepo = BloggerSourceRepository(
        db = db,
        source = ContentSourceId.OBJECTIVE_NOTES,
        contentType = ArticleContentType.OBJECTIVE,
        defaultSubjectId = "general",
        defaultCategoryLabel = "वस्तुगत नोट्स"
    )

    fun observeAll(): Flow<List<ContentArticle>> =
        db.articleDao().observeBySource(ContentSourceId.OBJECTIVE_NOTES.id)
            .map { list -> list.map { it.toDomain() } }

    fun observeSubjectSnapshots() = subjectFeedRepository.observeSubjectSnapshots()
    fun observeBySubject(subjectId: String) = subjectFeedRepository.observeSubjectArticles(subjectId)
    suspend fun refreshSubject(subjectId: String) = subjectFeedRepository.refreshSubject(subjectId)
    suspend fun loadNextSubjectPage(subjectId: String) = subjectFeedRepository.loadNextPage(subjectId)

    suspend fun syncAllSubjects(): Result<PageSyncResult> {
        var totalDownloaded = 0
        var totalNew = 0
        var lastError: Throwable? = null
        var anySuccess = false

        for (spec in ContentSourceConfig.objectiveSubjects) {
            val res = subjectFeedRepository.refreshSubject(spec.id)
            res.onSuccess {
                anySuccess = true
                totalDownloaded += it.downloadedCount
                totalNew += it.newlyAddedCount
            }.onFailure { lastError = it }
        }
        // Also fetch general feed to catch posts without matching subject labels
        allFeedRepo.refresh().onSuccess {
            anySuccess = true
            totalDownloaded += it.downloadedCount
            totalNew += it.newlyAddedCount
        }

        return if (anySuccess) {
            Result.success(PageSyncResult(totalDownloaded, totalNew, totalDownloaded, false))
        } else {
            Result.failure(lastError ?: IllegalStateException("Objective notes sync failed"))
        }
    }
}

class IQNotesRepository(db: AppDatabase) {
    private val delegate = BloggerSourceRepository(
        db = db,
        source = ContentSourceId.IQ_NOTES,
        contentType = ArticleContentType.IQ,
        defaultSubjectId = "iq",
        defaultCategoryLabel = "बौद्धिक परीक्षण (IQ)"
    )

    fun observeArticles(): Flow<List<ContentArticle>> = delegate.observeArticles()
    fun observePagination() = delegate.observePagination()
    suspend fun refresh() = delegate.refresh()
    suspend fun loadNextPage() = delegate.loadNextPage()
}

class CurrentAffairsRepository(db: AppDatabase) {
    private val delegate = BloggerSourceRepository(
        db = db,
        source = ContentSourceId.CURRENT_AFFAIRS,
        contentType = ArticleContentType.CURRENT_AFFAIRS,
        defaultSubjectId = "current_affairs",
        defaultCategoryLabel = "Current Affairs"
    )

    fun observeArticles(): Flow<List<ContentArticle>> = delegate.observeArticles()
    fun observePagination() = delegate.observePagination()
    suspend fun refresh() = delegate.refresh()
    suspend fun loadNextPage() = delegate.loadNextPage()
}

class GorkhapatraRepository(db: AppDatabase) {
    private val delegate = BloggerSourceRepository(
        db = db,
        source = ContentSourceId.GORKHAPATRA_DIGEST,
        contentType = ArticleContentType.GORKHAPATRA,
        defaultSubjectId = "gorkhapatra",
        defaultCategoryLabel = "गोरखापत्र सार"
    )

    fun observeArticles(): Flow<List<ContentArticle>> = delegate.observeArticles()
    fun observePagination() = delegate.observePagination()
    suspend fun refresh() = delegate.refresh()
    suspend fun loadNextPage() = delegate.loadNextPage()
}

class OldQuestionPapersRepository(
    private val context: Context,
    private val db: AppDatabase
) {
    private val delegate = BloggerSourceRepository(
        db = db,
        source = ContentSourceId.OLD_QUESTION_PAPERS,
        contentType = ArticleContentType.OLD_QUESTION,
        defaultSubjectId = "old_questions",
        defaultCategoryLabel = "विगतका प्रश्नपत्र"
    )

    fun observeArticles(): Flow<List<ContentArticle>> = delegate.observeArticles()
    fun observePagination() = delegate.observePagination()
    suspend fun refresh() = delegate.refresh()
    suspend fun loadNextPage() = delegate.loadNextPage()

    fun observeAttachments(articleId: String): Flow<List<ArticleAttachment>> =
        db.attachmentDao().observeForArticle(articleId).map { list -> list.map { it.toDomain() } }

    suspend fun downloadAttachment(attachment: ArticleAttachment): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, "downloads").apply { mkdirs() }
                val safeName = "${attachment.id}.pdf"
                val outFile = File(dir, safeName)
                val req = Request.Builder().url(attachment.remoteUrl).build()
                RemoteNetworkClient.okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("HTTP ${resp.code} downloading attachment")
                    }
                    val bytes = resp.body?.bytes()
                        ?: throw IllegalStateException("Empty download body")
                    outFile.writeBytes(bytes)
                }
                db.attachmentDao().markDownloaded(attachment.id, outFile.absolutePath)
                outFile
            }
        }
}

class SubjectiveNotesRepository(db: AppDatabase) {
    private val delegate = BloggerSourceRepository(
        db = db,
        source = ContentSourceId.SUBJECTIVE_NOTES,
        contentType = ArticleContentType.SUBJECTIVE,
        defaultSubjectId = "subjective",
        defaultCategoryLabel = "विषयगत नोट्स"
    )

    fun observeArticles(): Flow<List<ContentArticle>> = delegate.observeArticles()
    fun observePagination() = delegate.observePagination()
    suspend fun refresh() = delegate.refresh()
    suspend fun loadNextPage() = delegate.loadNextPage()
}

data class McqSyncSummary(
    val loadedSubjects: List<String>,
    val failedSubjects: Map<String, String>,
    val totalImported: Int,
    val newlyAdded: Int
)

class McqRepository(
    private val db: AppDatabase,
    private val remoteDataSource: McqRemoteDataSource = McqRemoteDataSource(),
    private val parser: McqJsonParser = McqJsonParser()
) {
    fun observeCountsBySubject(): Flow<Map<String, Int>> =
        db.mcqDao().observeCountsBySubject().map { list ->
            list.associateBy({ it.subjectKey }, { it.count })
        }

    fun observeTotalCount(): Flow<Int> = db.mcqDao().observeTotalCount()

    fun observeBookmarkedCount(): Flow<Int> = db.mcqDao().observeBookmarkedCount()

    fun observeQuizHistory(): Flow<List<McqQuizHistoryEntity>> = db.mcqDao().observeQuizHistory()

    suspend fun getQuestionsForSubject(subjectKey: String): List<McqQuestionItem> =
        db.mcqDao().getBySubjectWithOptions(subjectKey).map { it.toDomain() }

    suspend fun getAllQuestions(): List<McqQuestionItem> =
        db.mcqDao().getAllWithOptions().map { it.toDomain() }

    suspend fun getBookmarkedQuestions(): List<McqQuestionItem> =
        db.mcqDao().getBookmarkedWithOptions().map { it.toDomain() }

    suspend fun toggleBookmark(questionId: String, currentlyBookmarked: Boolean) {
        db.mcqDao().setBookmarked(questionId, !currentlyBookmarked)
    }

    suspend fun recordQuestionResult(questionId: String, isCorrect: Boolean) {
        db.mcqDao().recordAttempt(questionId, isCorrect)
    }

    suspend fun saveQuizHistory(history: McqQuizHistoryEntity) {
        db.mcqDao().insertQuizHistory(history)
    }

    suspend fun clearQuizHistory() {
        db.mcqDao().clearQuizHistory()
    }

    suspend fun syncSubject(spec: McqSubjectSpec): Result<Int> = withContext(Dispatchers.IO) {
        val rawJson = remoteDataSource.fetchSubjectJson(spec.fileKey).getOrElse {
            return@withContext Result.failure(it)
        }
        val existingMeta = db.mcqDao().getEntitiesBySubject(spec.subjectId).associate {
            it.id to ExistingMcqMeta(
                isBookmarked = it.isBookmarked,
                attemptsCount = it.attemptsCount,
                correctCount = it.correctCount,
                incorrectCount = it.incorrectCount
            )
        }
        val report = parser.parse(
            jsonString = rawJson,
            subjectKey = spec.subjectId,
            defaultSubjectLabel = spec.displayTitle,
            existingMetaById = existingMeta
        ).getOrElse {
            return@withContext Result.failure(it)
        }
        val existingIds = if (report.questions.isEmpty()) emptySet()
        else db.mcqDao().findExistingIds(report.questions.map { it.id }).toSet()
        val newCount = report.questions.count { !existingIds.contains(it.id) }

        db.mcqDao().upsertMcqsWithOptions(report.questions, report.options)
        Result.success(newCount)
    }

    suspend fun syncAllRegisteredSubjects(): McqSyncSummary = withContext(Dispatchers.IO) {
        val loaded = mutableListOf<String>()
        val failed = mutableMapOf<String, String>()
        var imported = 0
        var newlyAdded = 0

        for (spec in ContentSourceConfig.mcqSubjectRegistry) {
            val rawRes = remoteDataSource.fetchSubjectJson(spec.fileKey)
            rawRes.onSuccess { rawJson ->
                val existingMeta = db.mcqDao().getEntitiesBySubject(spec.subjectId).associate {
                    it.id to ExistingMcqMeta(
                        isBookmarked = it.isBookmarked,
                        attemptsCount = it.attemptsCount,
                        correctCount = it.correctCount,
                        incorrectCount = it.incorrectCount
                    )
                }
                parser.parse(rawJson, spec.subjectId, spec.displayTitle, existingMeta)
                    .onSuccess { report ->
                        val existingIds = if (report.questions.isEmpty()) emptySet()
                        else db.mcqDao().findExistingIds(report.questions.map { it.id }).toSet()
                        val newForSubject = report.questions.count { !existingIds.contains(it.id) }
                        db.mcqDao().upsertMcqsWithOptions(report.questions, report.options)
                        loaded.add(spec.subjectId)
                        imported += report.questions.size
                        newlyAdded += newForSubject
                    }
                    .onFailure { err ->
                        failed[spec.fileKey] = err.message ?: "Parse error"
                    }
            }.onFailure { err ->
                failed[spec.fileKey] = err.message ?: "Network error"
            }
        }

        McqSyncSummary(
            loadedSubjects = loaded,
            failedSubjects = failed,
            totalImported = imported,
            newlyAdded = newlyAdded
        )
    }
}

class GaukhaneKathaRepository(
    private val db: AppDatabase,
    private val api: RawFeedApiService = RemoteNetworkClient.rawApi,
    private val parser: GaukhaneJsonParser = GaukhaneJsonParser()
) {
    fun observeAll(): Flow<List<GaukhaneKathaEntity>> = db.gaukhaneKathaDao().observeAll()
    fun observeBookmarked(): Flow<List<GaukhaneKathaEntity>> = db.gaukhaneKathaDao().observeBookmarked()
    fun search(query: String): Flow<List<GaukhaneKathaEntity>> = db.gaukhaneKathaDao().search(query)
    suspend fun getRandom(): GaukhaneKathaEntity? = db.gaukhaneKathaDao().getRandom()

    suspend fun toggleBookmark(item: GaukhaneKathaEntity) {
        db.gaukhaneKathaDao().setBookmarked(item.id, !item.isBookmarked)
    }

    suspend fun sync(): Result<PageSyncResult> = withContext(Dispatchers.IO) {
        runCatching {
            val url = ContentSourceId.GAUKHANE_KATHA.baseUrl
            val resp = api.fetchRaw(url)
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code()} fetching Gaukhane Katha")
            }
            val raw = resp.body()?.string().orEmpty()
            val bookmarkedIds = db.gaukhaneKathaDao().getBookmarkedIds().toSet()
            val report = parser.parse(raw, bookmarkedIds).getOrThrow()

            val existingIds = if (report.riddles.isEmpty()) emptySet()
            else db.gaukhaneKathaDao().findExistingIds(report.riddles.map { it.id }).toSet()
            val newCount = report.riddles.count { !existingIds.contains(it.id) }

            db.gaukhaneKathaDao().upsertAll(report.riddles)
            PageSyncResult(
                downloadedCount = report.riddles.size,
                newlyAddedCount = newCount,
                totalResults = report.riddles.size,
                hasMore = false
            )
        }
    }
}
