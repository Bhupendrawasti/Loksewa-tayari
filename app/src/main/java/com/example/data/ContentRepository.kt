package com.example.data

import com.example.data.local.AppDatabase
import com.example.data.local.BookmarkEntity
import com.example.data.local.HistoryEntity
import com.example.data.model.ContentArticle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ContentRepository(private val db: AppDatabase) {
    val allArticles: Flow<List<ContentArticle>> = db.articleDao()
        .observeAll()
        .map { list -> list.map { it.toDomain() } }

    val bookmarks: Flow<List<BookmarkEntity>> = db.bookmarkDao().observeAll()
    val history: Flow<List<HistoryEntity>> = db.historyDao().recent()

    fun searchArticles(query: String): Flow<List<ContentArticle>> =
        db.articleDao().search(query).map { list -> list.map { it.toDomain() } }

    fun isBookmarked(contentId: String): Flow<Boolean> =
        db.bookmarkDao().isSaved(contentId)

    suspend fun getArticle(id: String): ContentArticle? =
        db.articleDao().getById(id)?.toDomain()

    suspend fun recordArticleOpened(article: ContentArticle) {
        db.historyDao().add(
            HistoryEntity(
                contentId = article.id,
                sourceId = article.sourceId,
                title = article.title,
                category = article.categoryLabel
            )
        )
    }

    suspend fun toggleBookmark(article: ContentArticle, currentlySaved: Boolean) {
        if (currentlySaved) {
            db.bookmarkDao().remove(article.id)
        } else {
            db.bookmarkDao().add(
                BookmarkEntity(
                    contentId = article.id,
                    contentType = article.contentType.key,
                    sourceId = article.sourceId,
                    title = article.title,
                    category = article.categoryLabel
                )
            )
        }
    }

    suspend fun removeBookmark(contentId: String) {
        db.bookmarkDao().remove(contentId)
    }
}
