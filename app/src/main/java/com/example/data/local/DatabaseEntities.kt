package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.data.model.ArticleAttachment
import com.example.data.model.ArticleContentType
import com.example.data.model.ContentArticle
import com.example.data.model.McqQuestionItem
import com.example.data.model.SyncState

@Entity(tableName = "remote_sources")
data class RemoteSourceEntity(
    @PrimaryKey val sourceId: String,
    val displayName: String,
    val baseUrl: String,
    val sourceKind: String
)

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey val subjectId: String,
    val sourceId: String,
    val bloggerLabel: String,
    val englishTitle: String,
    val feedUrl: String,
    val displayOrder: Int
)

@Entity(
    tableName = "articles",
    indices = [
        Index(value = ["sourceId", "subjectId"]),
        Index(value = ["canonicalKey"], unique = true),
        Index(value = ["publishedMillis"])
    ]
)
data class ArticleEntity(
    @PrimaryKey val id: String,
    val canonicalKey: String,
    val sourceId: String,
    val contentType: String,
    val subjectId: String,
    val categoryLabel: String,
    val title: String,
    val description: String,
    val htmlContent: String,
    val plainTextContent: String,
    val featuredImage: String,
    val originalUrl: String,
    val publishedDate: String,
    val lastUpdatedDate: String,
    val publishedMillis: Long,
    val updatedMillis: Long,
    val keywords: String,
    val isCached: Boolean = true,
    val examYear: String = "",
    val examLevel: String = ""
) {
    fun toDomain(): ContentArticle = ContentArticle(
        id = id,
        sourceId = sourceId,
        contentType = ArticleContentType.fromKey(contentType),
        subjectId = subjectId,
        categoryLabel = categoryLabel,
        title = title,
        description = description,
        htmlContent = htmlContent,
        plainTextContent = plainTextContent,
        featuredImage = featuredImage,
        originalUrl = originalUrl,
        publishedDate = publishedDate,
        lastUpdatedDate = lastUpdatedDate,
        publishedMillis = publishedMillis,
        updatedMillis = updatedMillis,
        keywords = keywords,
        isCached = isCached,
        examYear = examYear,
        examLevel = examLevel
    )
}

@Entity(
    tableName = "mcq_questions",
    indices = [Index(value = ["subjectKey"]), Index(value = ["isBookmarked"])]
)
data class McqQuestionEntity(
    @PrimaryKey val id: String,
    val subjectKey: String,
    val subjectLabel: String,
    val question: String,
    val answerText: String,
    val answerIndex: Int,
    val explanation: String,
    val imageUrl: String = "",
    val isBookmarked: Boolean = false,
    val attemptsCount: Int = 0,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "mcq_options",
    primaryKeys = ["questionId", "optionIndex"]
)
data class McqOptionEntity(
    val questionId: String,
    val optionIndex: Int,
    val optionText: String
)

data class McqQuestionWithOptions(
    @Embedded val question: McqQuestionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "questionId"
    )
    val options: List<McqOptionEntity>
) {
    fun toDomain(): McqQuestionItem {
        val sortedOptions = options.sortedBy { it.optionIndex }.map { it.optionText }
        return McqQuestionItem(
            id = question.id,
            subjectKey = question.subjectKey,
            subjectLabel = question.subjectLabel,
            question = question.question,
            options = sortedOptions,
            answerIndex = question.answerIndex,
            answerText = question.answerText,
            explanation = question.explanation,
            imageUrl = question.imageUrl,
            isBookmarked = question.isBookmarked,
            attemptsCount = question.attemptsCount,
            correctCount = question.correctCount,
            incorrectCount = question.incorrectCount
        )
    }
}

@Entity(tableName = "mcq_quiz_history")
data class McqQuizHistoryEntity(
    @PrimaryKey val id: String,
    val mode: String,
    val subjectKey: String,
    val subjectTitle: String,
    val totalQuestions: Int,
    val attemptedCount: Int,
    val correctCount: Int,
    val incorrectCount: Int,
    val skippedCount: Int,
    val durationSeconds: Int,
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "gaukhane_katha")
data class GaukhaneKathaEntity(
    @PrimaryKey val id: String,
    val question: String,
    val answer: String,
    val isBookmarked: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val contentId: String,
    val contentType: String,
    val sourceId: String,
    val title: String,
    val category: String,
    val savedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "reading_history")
data class HistoryEntity(
    @PrimaryKey val contentId: String,
    val sourceId: String,
    val title: String,
    val category: String,
    val readAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "attachments",
    indices = [Index(value = ["articleId"])]
)
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val articleId: String,
    val title: String,
    val remoteUrl: String,
    val mimeType: String,
    val localFilePath: String = "",
    val isDownloaded: Boolean = false,
    val downloadedAt: Long = 0L
) {
    fun toDomain(): ArticleAttachment = ArticleAttachment(
        id = id,
        articleId = articleId,
        title = title,
        remoteUrl = remoteUrl,
        mimeType = mimeType,
        localFilePath = localFilePath,
        isDownloaded = isDownloaded
    )
}

@Entity(tableName = "pagination_states")
data class PaginationStateEntity(
    @PrimaryKey val feedKey: String,
    val sourceId: String,
    val subjectId: String,
    val feedUrl: String,
    val nextStartIndex: Int = 1,
    val totalResults: Int = 0,
    val pageSize: Int = 50,
    val hasMore: Boolean = true,
    val isSyncing: Boolean = false,
    val lastFetchedAt: Long = 0L,
    val errorMessage: String? = null
)

@Entity(tableName = "sync_statuses")
data class SourceSyncStatusEntity(
    @PrimaryKey val sourceId: String,
    val displayName: String,
    val state: String = SyncState.IDLE.name,
    val lastAttemptAt: Long = 0L,
    val lastSuccessAt: Long = 0L,
    val downloadedCount: Int = 0,
    val newlyAddedCount: Int = 0,
    val errorMessage: String? = null
)

data class McqSubjectCount(
    val subjectKey: String,
    val count: Int
)

data class SubjectArticleCount(
    val subjectId: String,
    val count: Int
)
