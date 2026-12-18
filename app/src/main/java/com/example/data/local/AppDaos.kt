package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SourceAndSubjectDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSources(sources: List<RemoteSourceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubjects(subjects: List<SubjectEntity>)

    @Query("SELECT * FROM subjects ORDER BY displayOrder ASC")
    fun observeSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM remote_sources")
    fun observeSources(): Flow<List<RemoteSourceEntity>>
}

@Dao
interface ArticleDao {
    @Query("SELECT * FROM articles ORDER BY publishedMillis DESC")
    fun observeAll(): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles WHERE sourceId = :sourceId ORDER BY publishedMillis DESC")
    fun observeBySource(sourceId: String): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles WHERE sourceId = :sourceId AND subjectId = :subjectId ORDER BY publishedMillis DESC")
    fun observeBySourceAndSubject(sourceId: String, subjectId: String): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ArticleEntity?

    @Query("SELECT id FROM articles WHERE id IN (:ids)")
    suspend fun findExistingIds(ids: List<String>): List<String>

    @Query("SELECT COUNT(*) FROM articles WHERE sourceId = :sourceId AND subjectId = :subjectId")
    suspend fun countBySourceAndSubject(sourceId: String, subjectId: String): Int

    @Query("SELECT COUNT(*) FROM articles WHERE sourceId = :sourceId")
    suspend fun countBySource(sourceId: String): Int

    @Query("SELECT subjectId, COUNT(*) as count FROM articles WHERE sourceId = :sourceId GROUP BY subjectId")
    fun observeSubjectCounts(sourceId: String): Flow<List<SubjectArticleCount>>

    @Query(
        "SELECT * FROM articles WHERE title LIKE '%' || :q || '%' " +
            "OR categoryLabel LIKE '%' || :q || '%' " +
            "OR keywords LIKE '%' || :q || '%' " +
            "OR plainTextContent LIKE '%' || :q || '%' " +
            "ORDER BY publishedMillis DESC"
    )
    fun search(q: String): Flow<List<ArticleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArticles(items: List<ArticleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttachments(items: List<AttachmentEntity>)

    @Transaction
    suspend fun upsertArticlesWithAttachments(
        articles: List<ArticleEntity>,
        attachments: List<AttachmentEntity>
    ) {
        if (articles.isNotEmpty()) {
            upsertArticles(articles)
        }
        if (attachments.isNotEmpty()) {
            upsertAttachments(attachments)
        }
    }
}

@Dao
interface McqDao {
    @Transaction
    @Query("SELECT * FROM mcq_questions WHERE subjectKey = :subjectKey ORDER BY id ASC")
    suspend fun getBySubjectWithOptions(subjectKey: String): List<McqQuestionWithOptions>

    @Transaction
    @Query("SELECT * FROM mcq_questions ORDER BY subjectKey ASC, id ASC")
    suspend fun getAllWithOptions(): List<McqQuestionWithOptions>

    @Transaction
    @Query("SELECT * FROM mcq_questions WHERE isBookmarked = 1 ORDER BY updatedAt DESC, id ASC")
    suspend fun getBookmarkedWithOptions(): List<McqQuestionWithOptions>

    @Transaction
    @Query("SELECT * FROM mcq_questions WHERE subjectKey = :subjectKey ORDER BY id ASC")
    fun observeBySubjectWithOptions(subjectKey: String): Flow<List<McqQuestionWithOptions>>

    @Query("SELECT subjectKey, COUNT(*) as count FROM mcq_questions GROUP BY subjectKey")
    fun observeCountsBySubject(): Flow<List<McqSubjectCount>>

    @Query("SELECT COUNT(*) FROM mcq_questions WHERE isBookmarked = 1")
    fun observeBookmarkedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM mcq_questions")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT * FROM mcq_questions WHERE subjectKey = :subjectKey")
    suspend fun getEntitiesBySubject(subjectKey: String): List<McqQuestionEntity>

    @Query("SELECT id FROM mcq_questions WHERE id IN (:ids)")
    suspend fun findExistingIds(ids: List<String>): List<String>

    @Query("SELECT COUNT(*) FROM mcq_questions")
    suspend fun totalCount(): Int

    @Query("UPDATE mcq_questions SET isBookmarked = :bookmarked WHERE id = :id")
    suspend fun setBookmarked(id: String, bookmarked: Boolean)

    @Query(
        "UPDATE mcq_questions SET " +
            "attemptsCount = attemptsCount + 1, " +
            "correctCount = correctCount + CASE WHEN :isCorrect = 1 THEN 1 ELSE 0 END, " +
            "incorrectCount = incorrectCount + CASE WHEN :isCorrect = 0 THEN 1 ELSE 0 END " +
            "WHERE id = :id"
    )
    suspend fun recordAttempt(id: String, isCorrect: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuestions(questions: List<McqQuestionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOptions(options: List<McqOptionEntity>)

    @Query("DELETE FROM mcq_options WHERE questionId IN (:questionIds)")
    suspend fun deleteOptionsForQuestions(questionIds: List<String>)

    @Transaction
    suspend fun upsertMcqsWithOptions(
        questions: List<McqQuestionEntity>,
        options: List<McqOptionEntity>
    ) {
        if (questions.isNotEmpty()) {
            val ids = questions.map { it.id }
            deleteOptionsForQuestions(ids)
            upsertQuestions(questions)
        }
        if (options.isNotEmpty()) {
            upsertOptions(options)
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuizHistory(history: McqQuizHistoryEntity)

    @Query("SELECT * FROM mcq_quiz_history ORDER BY completedAt DESC LIMIT 50")
    fun observeQuizHistory(): Flow<List<McqQuizHistoryEntity>>

    @Query("DELETE FROM mcq_quiz_history")
    suspend fun clearQuizHistory()
}

@Dao
interface GaukhaneKathaDao {
    @Query("SELECT * FROM gaukhane_katha ORDER BY isBookmarked DESC, id ASC")
    fun observeAll(): Flow<List<GaukhaneKathaEntity>>

    @Query("SELECT * FROM gaukhane_katha WHERE isBookmarked = 1 ORDER BY updatedAt DESC")
    fun observeBookmarked(): Flow<List<GaukhaneKathaEntity>>

    @Query(
        "SELECT * FROM gaukhane_katha WHERE question LIKE '%' || :q || '%' " +
            "OR answer LIKE '%' || :q || '%' ORDER BY isBookmarked DESC, id ASC"
    )
    fun search(q: String): Flow<List<GaukhaneKathaEntity>>

    @Query("SELECT * FROM gaukhane_katha ORDER BY RANDOM() LIMIT 1")
    suspend fun getRandom(): GaukhaneKathaEntity?

    @Query("SELECT id FROM gaukhane_katha WHERE isBookmarked = 1")
    suspend fun getBookmarkedIds(): List<String>

    @Query("SELECT id FROM gaukhane_katha WHERE id IN (:ids)")
    suspend fun findExistingIds(ids: List<String>): List<String>

    @Query("UPDATE gaukhane_katha SET isBookmarked = :bookmarked WHERE id = :id")
    suspend fun setBookmarked(id: String, bookmarked: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<GaukhaneKathaEntity>)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE contentId = :id)")
    fun isSaved(id: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(item: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE contentId = :id")
    suspend fun remove(id: String)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM reading_history ORDER BY readAt DESC LIMIT 20")
    fun recent(): Flow<List<HistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(item: HistoryEntity)

    @Query("DELETE FROM reading_history")
    suspend fun clear()
}

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments WHERE articleId = :articleId")
    fun observeForArticle(articleId: String): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AttachmentEntity?

    @Query("UPDATE attachments SET localFilePath = :localPath, isDownloaded = 1, downloadedAt = :ts WHERE id = :id")
    suspend fun markDownloaded(id: String, localPath: String, ts: Long = System.currentTimeMillis())
}

@Dao
interface PaginationDao {
    @Query("SELECT * FROM pagination_states WHERE feedKey = :feedKey LIMIT 1")
    suspend fun get(feedKey: String): PaginationStateEntity?

    @Query("SELECT * FROM pagination_states WHERE feedKey = :feedKey LIMIT 1")
    fun observe(feedKey: String): Flow<PaginationStateEntity?>

    @Query("SELECT * FROM pagination_states WHERE sourceId = :sourceId")
    fun observeBySource(sourceId: String): Flow<List<PaginationStateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: PaginationStateEntity)
}

@Dao
interface SyncStatusDao {
    @Query("SELECT * FROM sync_statuses")
    fun observeAll(): Flow<List<SourceSyncStatusEntity>>

    @Query("SELECT * FROM sync_statuses WHERE sourceId = :sourceId LIMIT 1")
    suspend fun get(sourceId: String): SourceSyncStatusEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(status: SourceSyncStatusEntity)
}
