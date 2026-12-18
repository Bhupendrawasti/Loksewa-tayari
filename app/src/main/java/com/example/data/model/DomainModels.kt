package com.example.data.model

import java.security.MessageDigest

enum class ArticleContentType(val key: String) {
    OBJECTIVE("objective"),
    IQ("iq"),
    CURRENT_AFFAIRS("current_affairs"),
    GORKHAPATRA("gorkhapatra"),
    OLD_QUESTION("old_question"),
    SUBJECTIVE("subjective");

    companion object {
        fun fromKey(key: String): ArticleContentType =
            entries.firstOrNull { it.key == key } ?: OBJECTIVE
    }
}

data class ContentArticle(
    val id: String,
    val sourceId: String,
    val contentType: ArticleContentType,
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
    val isCached: Boolean,
    val examYear: String = "",
    val examLevel: String = ""
)

data class McqQuestionItem(
    val id: String,
    val subjectKey: String,
    val subjectLabel: String,
    val question: String,
    val options: List<String>,
    val answerIndex: Int,
    val answerText: String,
    val explanation: String,
    val imageUrl: String = "",
    val isBookmarked: Boolean = false,
    val attemptsCount: Int = 0,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0
)

data class ArticleAttachment(
    val id: String,
    val articleId: String,
    val title: String,
    val remoteUrl: String,
    val mimeType: String,
    val localFilePath: String,
    val isDownloaded: Boolean
)

data class SubjectFeedSnapshot(
    val subjectId: String,
    val bloggerLabel: String,
    val englishTitle: String,
    val feedUrl: String,
    val nextStartIndex: Int,
    val totalResults: Int,
    val hasMore: Boolean,
    val isSyncing: Boolean,
    val lastUpdatedAt: Long,
    val errorMessage: String?,
    val cachedCount: Int
)

enum class SyncState {
    IDLE,
    SYNCING,
    SUCCESS,
    FAILED
}

object StableIdGenerator {
    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    fun articleId(sourceId: String, rawEntryId: String, canonicalUrl: String): String {
        val basis = canonicalUrl.ifBlank { rawEntryId }.trim()
        return "${sourceId}_${sha256("$sourceId|$basis")}"
    }

    fun mcqId(subjectKey: String, question: String): String {
        val normalized = question.trim().replace(Regex("\\s+"), " ")
        return "mcq_${subjectKey}_${sha256("$subjectKey|$normalized")}"
    }

    fun riddleId(question: String): String {
        val normalized = question.trim().replace(Regex("\\s+"), " ")
        return "gk_riddle_${sha256(normalized)}"
    }

    fun attachmentId(articleId: String, remoteUrl: String): String {
        return "att_${sha256("$articleId|${remoteUrl.trim()}")}"
    }
}
