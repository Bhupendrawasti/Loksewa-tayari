package com.example.data.repository

import com.example.data.html.ContentHtmlProcessor
import com.example.data.local.AppDatabase
import com.example.data.local.ArticleEntity
import com.example.data.local.AttachmentEntity
import com.example.data.local.PaginationStateEntity
import com.example.data.model.ArticleContentType
import com.example.data.model.ContentArticle
import com.example.data.model.StableIdGenerator
import com.example.data.model.SubjectFeedSnapshot
import com.example.data.remote.BloggerEntryDto
import com.example.data.remote.BloggerFeedParser
import com.example.data.remote.ContentSourceConfig
import com.example.data.remote.ContentSourceId
import com.example.data.remote.NetworkErrorFormatter
import com.example.data.remote.ObjectiveSubjectSpec
import com.example.data.remote.RawFeedApiService
import com.example.data.remote.RemoteNetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class PageSyncResult(
    val downloadedCount: Int,
    val newlyAddedCount: Int,
    val totalResults: Int,
    val hasMore: Boolean
)

internal object BloggerMapper {
    private val isoFormats = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
        "yyyy-MM-dd'T'HH:mm:ss'Z'"
    )

    fun parseIsoMillis(raw: String?): Long {
        if (raw.isNullOrBlank()) return System.currentTimeMillis()
        for (pattern in isoFormats) {
            runCatching {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val date = sdf.parse(raw.trim())
                if (date != null) return date.time
            }
        }
        return System.currentTimeMillis()
    }

    fun formatDisplayDate(rawIso: String?, fallbackMillis: Long): String {
        val millis = if (!rawIso.isNullOrBlank()) parseIsoMillis(rawIso) else fallbackMillis
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.US)
        return sdf.format(java.util.Date(millis))
    }

    fun mapEntry(
        entry: BloggerEntryDto,
        source: ContentSourceId,
        contentType: ArticleContentType,
        subjectId: String,
        fallbackCategoryLabel: String
    ): Pair<ArticleEntity, List<AttachmentEntity>>? {
        val rawEntryId = entry.id?.text().orEmpty()
        val originalUrl = BloggerFeedParser.extractAlternateUrl(entry.link)
        if (rawEntryId.isBlank() && originalUrl.isBlank()) return null

        val articleId = StableIdGenerator.articleId(source.id, rawEntryId, originalUrl)
        val canonicalKey = "${source.id}|${originalUrl.ifBlank { rawEntryId }}"

        val rawTitle = entry.title?.text().orEmpty()
        val title = ContentHtmlProcessor.decodeHtmlText(rawTitle).ifBlank { "Untitled Article" }
        val rawHtml = entry.content?.text()?.takeIf { it.isNotBlank() }
            ?: entry.summary?.text().orEmpty()
        val thumbnailHint = entry.mediaThumbnail?.url.orEmpty()

        val processed = ContentHtmlProcessor.process(
            rawHtml = rawHtml,
            sourceBaseUrl = source.baseUrl,
            thumbnailHint = thumbnailHint,
            stripDuplicateLeadingImage = true
        )

        val categories = entry.category.orEmpty().mapNotNull { it.term?.trim()?.takeIf { t -> t.isNotEmpty() } }
        val categoryLabel = categories.firstOrNull() ?: fallbackCategoryLabel

        val pubIso = entry.published?.text().orEmpty()
        val updIso = entry.updated?.text().orEmpty()
        val pubMillis = parseIsoMillis(pubIso)
        val updMillis = parseIsoMillis(updIso.ifBlank { pubIso })

        val summary = entry.summary?.text()?.let { ContentHtmlProcessor.toPlainText(it) }
            ?.takeIf { it.isNotBlank() }
            ?: processed.plainText.take(180)

        val examMeta = if (contentType == ArticleContentType.OLD_QUESTION) {
            ContentHtmlProcessor.extractExamMetadata(title, categories)
        } else {
            null
        }

        val entity = ArticleEntity(
            id = articleId,
            canonicalKey = canonicalKey,
            sourceId = source.id,
            contentType = contentType.key,
            subjectId = subjectId,
            categoryLabel = categoryLabel,
            title = title,
            description = summary,
            htmlContent = processed.sanitizedHtml,
            plainTextContent = processed.plainText,
            featuredImage = processed.featuredImageUrl,
            originalUrl = originalUrl,
            publishedDate = formatDisplayDate(pubIso, pubMillis),
            lastUpdatedDate = formatDisplayDate(updIso.ifBlank { pubIso }, updMillis),
            publishedMillis = pubMillis,
            updatedMillis = updMillis,
            keywords = categories.joinToString(", "),
            isCached = true,
            examYear = examMeta?.year.orEmpty(),
            examLevel = examMeta?.level.orEmpty()
        )

        val attachments = mutableListOf<AttachmentEntity>()
        processed.attachments.forEach { att ->
            attachments.add(
                AttachmentEntity(
                    id = StableIdGenerator.attachmentId(articleId, att.url),
                    articleId = articleId,
                    title = att.title,
                    remoteUrl = att.url,
                    mimeType = att.mimeType
                )
            )
        }
        BloggerFeedParser.extractEnclosureLinks(entry.link).forEach { enc ->
            val href = ContentHtmlProcessor.resolveUrl(enc.href.orEmpty(), source.baseUrl)
            if (href.isNotBlank() && attachments.none { it.remoteUrl == href }) {
                attachments.add(
                    AttachmentEntity(
                        id = StableIdGenerator.attachmentId(articleId, href),
                        articleId = articleId,
                        title = enc.title?.takeIf { it.isNotBlank() } ?: "Attachment",
                        remoteUrl = href,
                        mimeType = enc.type?.takeIf { it.isNotBlank() } ?: "application/pdf"
                    )
                )
            }
        }

        return entity to attachments
    }
}

class SubjectFeedRepository(
    private val db: AppDatabase,
    private val api: RawFeedApiService = RemoteNetworkClient.rawApi
) {
    private val source = ContentSourceId.OBJECTIVE_NOTES

    fun observeSubjectSnapshots(): Flow<List<SubjectFeedSnapshot>> {
        return combine(
            db.paginationDao().observeBySource(source.id),
            db.articleDao().observeSubjectCounts(source.id)
        ) { paginationList, countList ->
            val pageMap = paginationList.associateBy { it.subjectId }
            val countMap = countList.associateBy({ it.subjectId }, { it.count })

            ContentSourceConfig.objectiveSubjects.map { spec ->
                val pageState = pageMap[spec.id]
                val defaultFeedUrl = ContentSourceConfig.bloggerFeedUrl(
                    baseUrl = source.baseUrl,
                    label = spec.bloggerLabel
                )
                SubjectFeedSnapshot(
                    subjectId = spec.id,
                    bloggerLabel = spec.bloggerLabel,
                    englishTitle = spec.englishTitle,
                    feedUrl = pageState?.feedUrl ?: defaultFeedUrl,
                    nextStartIndex = pageState?.nextStartIndex ?: ContentSourceConfig.BLOGGER_INITIAL_START_INDEX,
                    totalResults = pageState?.totalResults ?: 0,
                    hasMore = pageState?.hasMore ?: true,
                    isSyncing = pageState?.isSyncing ?: false,
                    lastUpdatedAt = pageState?.lastFetchedAt ?: 0L,
                    errorMessage = pageState?.errorMessage,
                    cachedCount = countMap[spec.id] ?: 0
                )
            }
        }
    }

    fun observeSubjectArticles(subjectId: String): Flow<List<ContentArticle>> {
        return db.articleDao()
            .observeBySourceAndSubject(source.id, subjectId)
            .map { list -> list.map { it.toDomain() } }
    }

    fun observeSubjectPagination(subjectId: String): Flow<PaginationStateEntity?> {
        return db.paginationDao().observe(feedKey(subjectId))
    }

    suspend fun refreshSubject(subjectId: String): Result<PageSyncResult> {
        val spec = ContentSourceConfig.objectiveSubjectById(subjectId)
            ?: return Result.failure(IllegalArgumentException("Unknown objective subject: $subjectId"))
        return fetchPage(spec = spec, startIndex = ContentSourceConfig.BLOGGER_INITIAL_START_INDEX, isRefresh = true)
    }

    suspend fun loadNextPage(subjectId: String): Result<PageSyncResult> = withContext(Dispatchers.IO) {
        val spec = ContentSourceConfig.objectiveSubjectById(subjectId)
            ?: return@withContext Result.failure(IllegalArgumentException("Unknown objective subject: $subjectId"))

        val current = db.paginationDao().get(feedKey(subjectId))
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
        fetchPage(spec = spec, startIndex = nextStart, isRefresh = false)
    }

    private suspend fun fetchPage(
        spec: ObjectiveSubjectSpec,
        startIndex: Int,
        isRefresh: Boolean
    ): Result<PageSyncResult> = withContext(Dispatchers.IO) {
        val key = feedKey(spec.id)
        val prev = db.paginationDao().get(key)
        val primaryUrl = ContentSourceConfig.bloggerFeedUrl(
            baseUrl = source.baseUrl,
            label = spec.bloggerLabel,
            maxResults = ContentSourceConfig.BLOGGER_PAGE_SIZE,
            startIndex = startIndex
        )

        db.paginationDao().upsert(
            (prev ?: PaginationStateEntity(
                feedKey = key,
                sourceId = source.id,
                subjectId = spec.id,
                feedUrl = primaryUrl
            )).copy(isSyncing = true, errorMessage = null)
        )

        try {
            var usedUrl = primaryUrl
            var parsedFeed = fetchAndParseFeed(primaryUrl)

            // Fallback to alternate Blogger label (e.g., decomposed Unicode variant) if primary returned 0 entries
            if (parsedFeed.feed?.entry.isNullOrEmpty() && spec.alternateLabels.isNotEmpty()) {
                for (altLabel in spec.alternateLabels) {
                    val altUrl = ContentSourceConfig.bloggerFeedUrl(
                        baseUrl = source.baseUrl,
                        label = altLabel,
                        maxResults = ContentSourceConfig.BLOGGER_PAGE_SIZE,
                        startIndex = startIndex
                    )
                    val altParsed = fetchAndParseFeed(altUrl)
                    if (!altParsed.feed?.entry.isNullOrEmpty()) {
                        parsedFeed = altParsed
                        usedUrl = altUrl
                        break
                    }
                }
            }

            val entries = parsedFeed.feed?.entry.orEmpty()
            val totalResults = parsedFeed.feed?.totalResults?.text()?.toIntOrNull() ?: entries.size

            val mappedPairs = entries.mapNotNull { entry ->
                BloggerMapper.mapEntry(
                    entry = entry,
                    source = source,
                    contentType = ArticleContentType.OBJECTIVE,
                    subjectId = spec.id,
                    fallbackCategoryLabel = spec.bloggerLabel
                )
            }
            val articles = mappedPairs.map { it.first }
            val attachments = mappedPairs.flatMap { it.second }

            val existingIds = if (articles.isEmpty()) emptySet()
            else db.articleDao().findExistingIds(articles.map { it.id }).toSet()
            val newCount = articles.count { !existingIds.contains(it.id) }

            db.articleDao().upsertArticlesWithAttachments(articles, attachments)

            val nextStart = if (isRefresh) {
                entries.size + 1
            } else {
                startIndex + entries.size
            }
            val hasMore = entries.isNotEmpty() && (nextStart <= totalResults) && entries.size >= ContentSourceConfig.BLOGGER_PAGE_SIZE

            db.paginationDao().upsert(
                PaginationStateEntity(
                    feedKey = key,
                    sourceId = source.id,
                    subjectId = spec.id,
                    feedUrl = usedUrl,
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
            val latest = db.paginationDao().get(key) ?: PaginationStateEntity(
                feedKey = key,
                sourceId = source.id,
                subjectId = spec.id,
                feedUrl = primaryUrl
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

    private suspend fun fetchAndParseFeed(url: String) = run {
        val resp = api.fetchRaw(url)
        if (!resp.isSuccessful) {
            throw IllegalStateException("HTTP ${resp.code()} for $url")
        }
        val body = resp.body()?.string().orEmpty()
        BloggerFeedParser.parse(body).getOrThrow()
    }

    companion object {
        fun feedKey(subjectId: String): String = "${ContentSourceId.OBJECTIVE_NOTES.id}:$subjectId"
    }
}
