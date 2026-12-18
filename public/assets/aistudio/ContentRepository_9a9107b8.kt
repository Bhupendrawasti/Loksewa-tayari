package com.bhupendra.hamroloksewa.data

import android.text.Html
import android.os.Build
import kotlinx.coroutines.flow.combine

class ContentRepository(private val db: AppDatabase, private val api: ContentApi) {
    val notes = db.notes().observeAll()
    val affairs = db.affairs().observeAll()
    val riddles = db.riddles().observeAll()
    val bookmarks = db.bookmarks().observeAll()
    val history = db.history().recent()
    fun search(q: String) = db.notes().search(q)
    fun category(category: String) = db.notes().byCategory(category)
    suspend fun note(id: String) = db.notes().get(id)
    suspend fun openNote(note: NoteEntity) = db.history().add(HistoryEntity(note.id, note.title))
    fun saved(id: String) = db.bookmarks().isSaved(id)
    suspend fun toggleBookmark(id: String, title: String, saved: Boolean) {
        if (saved) db.bookmarks().remove(id) else db.bookmarks().add(BookmarkEntity(id, "note"))
    }
    suspend fun sync(): Result<Int> = runCatching {
        val entries = api.posts().feed?.entry.orEmpty()
        val mapped = entries.mapNotNull { e ->
            val id = e.id?.text()?.takeLast(40)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val raw = e.content?.text().orEmpty()
            val title = e.title?.text()?.ifBlank { "Untitled note" } ?: "Untitled note"
            val cleaned = HtmlCleaner.clean(raw)
            NoteEntity(id, title, "सामान्य", HtmlCleaner.plain(cleaned).take(160), cleaned, HtmlCleaner.firstImage(raw))
        }
        db.notes().upsertAll(mapped)
        mapped.size
    }
}
object HtmlCleaner {
    private val unsafe = Regex("(?is)<(script|style)[^>]*>.*?</\\1>|<!--.*?-->")
    private val leadingImage = Regex("(?is)^\\s*(<img\\b[^>]*>\\s*)+")
    private val image = Regex("(?is)<img[^>]+src=[\"']([^\"']+)")
    fun clean(html: String): String = html.replace(unsafe, "").replace(leadingImage, "").trim()
    fun firstImage(html: String): String = image.find(html)?.groupValues?.getOrNull(1).orEmpty()
    fun plain(html: String): String = Html.fromHtml(clean(html), Html.FROM_HTML_MODE_COMPACT).toString().replace(Regex("\\s+"), " ").trim()
}
