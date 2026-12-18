package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ContentRepository
import com.example.data.PreferencesStore
import com.example.data.html.ContentHtmlProcessor
import com.example.data.html.HtmlBlock
import com.example.data.html.HtmlDocumentParser
import com.example.data.html.HtmlTextAlign
import com.example.data.local.AppDatabase
import com.example.data.model.StableIdGenerator
import com.example.data.model.SyncState
import com.example.data.remote.BloggerFeedParser
import com.example.data.remote.ContentSourceConfig
import com.example.data.remote.ContentSourceId
import com.example.data.remote.GaukhaneJsonParser
import com.example.data.remote.McqJsonParser
import com.example.data.remote.NetworkErrorFormatter
import com.example.data.remote.RawFeedApiService
import com.example.data.repository.CurrentAffairsRepository
import com.example.data.repository.GaukhaneKathaRepository
import com.example.data.repository.GorkhapatraRepository
import com.example.data.repository.IQNotesRepository
import com.example.data.repository.McqRepository
import com.example.data.repository.ObjectiveNotesRepository
import com.example.data.repository.OldQuestionPapersRepository
import com.example.data.repository.SubjectFeedRepository
import com.example.data.repository.SubjectiveNotesRepository
import com.example.data.sync.ContentSyncManager
import com.example.data.sync.ContentSyncWorker
import com.example.ui.viewmodel.GaukhaneKathaViewModel
import com.example.ui.viewmodel.McqQuizUiState
import com.example.ui.viewmodel.McqViewModel
import com.example.ui.viewmodel.QuizLaunchConfig
import com.example.ui.viewmodel.QuizMode
import com.example.ui.viewmodel.QuizScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `app name and objective subject config are valid`() {
        assertEquals("Hamro Loksewa", context.getString(R.string.app_name))
        assertEquals(10, ContentSourceConfig.objectiveSubjects.size)

        val universeUrl = ContentSourceConfig.bloggerFeedUrl(
            baseUrl = ContentSourceId.OBJECTIVE_NOTES.baseUrl,
            label = ContentSourceConfig.objectiveSubjectById("universe")!!.bloggerLabel
        )
        assertTrue(universeUrl.contains("feeds/posts/default/-/"))
        assertFalse(universeUrl.contains("+"))
        assertTrue(universeUrl.contains("%20"))
        assertTrue(universeUrl.endsWith("alt=json&max-results=50&start-index=1"))
    }

    @Test
    fun `network error formatter hides raw host errors and shows friendly connect prompt`() {
        val dnsError = java.net.UnknownHostException(
            "Unable to resolve host \"data.bhupendrawasti.com.np\": No address associated with hostname"
        )
        assertEquals(
            "Please connect to the network to sync data.",
            NetworkErrorFormatter.userMessage(dnsError)
        )
        assertEquals(
            "Please connect to the network to sync data.",
            NetworkErrorFormatter.sanitizeStoredMessage(
                "Sync failed: Unable to resolve host \"data.bhupendrawasti.com.np\""
            )
        )
    }

    @Test
    fun `html processor sanitizes unsafe tags resolves urls extracts images and strips leading image`() {
        val raw = """
            <div class="separator"><a href="/full.jpg"><img src="/images/hero.jpg" /></a></div>
            <style>.x{color:red}</style>
            <script>alert(1)</script>
            <iframe src="https://evil.test"></iframe>
            <!-- hidden -->
            <h2 onclick="evil()">नेपालको संविधान</h2>
            <p>Download <a href="/files/paper2083.pdf">खरिदार प्रश्नपत्र PDF</a></p>
        """.trimIndent()

        val processed = ContentHtmlProcessor.process(
            rawHtml = raw,
            sourceBaseUrl = "https://hamroloksewaquestion.blogspot.com/"
        )

        assertEquals("https://hamroloksewaquestion.blogspot.com/images/hero.jpg", processed.featuredImageUrl)
        assertFalse(processed.sanitizedHtml.contains("<script"))
        assertFalse(processed.sanitizedHtml.contains("<style"))
        assertFalse(processed.sanitizedHtml.contains("<iframe"))
        assertFalse(processed.sanitizedHtml.contains("<!--"))
        assertFalse(processed.sanitizedHtml.contains("onclick"))
        assertFalse(processed.sanitizedHtml.contains("<img"))
        assertTrue(processed.sanitizedHtml.contains("<h2>नेपालको संविधान</h2>"))
        assertEquals(1, processed.attachments.size)
        assertEquals(
            "https://hamroloksewaquestion.blogspot.com/files/paper2083.pdf",
            processed.attachments.first().url
        )
    }

    @Test
    fun `html processor removes only first image inside nested wrapper and keeps other images in place`() {
        val raw = """
            <div dir="ltr">
              <p>प्रस्तावना पाठ</p>
              <div class="separator"><a href="https://1.bp.blogspot.com/s1600/first.jpg"><img src="http://1.bp.blogspot.com/s320/first.jpg?a=1&amp;b=2" /></a></div>
              <p>मुख्य विषयवस्तु</p>
              <div class="separator"><a href="https://2.bp.blogspot.com/s1600/second.jpg"><img src="http://2.bp.blogspot.com/s400/second.jpg" /></a></div>
              <p>अन्तिम अनुच्छेद</p>
              <img src="https://3.bp.blogspot.com/s640/third.jpg" />
            </div>
        """.trimIndent()

        val processed = ContentHtmlProcessor.process(
            rawHtml = raw,
            sourceBaseUrl = "https://bwloksewanotes.blogspot.com/"
        )

        assertEquals("https://1.bp.blogspot.com/s1200/first.jpg?a=1&b=2", processed.featuredImageUrl)
        assertFalse(processed.sanitizedHtml.contains("first.jpg"))
        assertTrue(processed.sanitizedHtml.contains("https://2.bp.blogspot.com/s400/second.jpg"))
        assertTrue(processed.sanitizedHtml.contains("https://3.bp.blogspot.com/s640/third.jpg"))

        val secondIdx = processed.sanitizedHtml.indexOf("second.jpg")
        val bodyTextIdx = processed.sanitizedHtml.indexOf("मुख्य विषयवस्तु")
        val finalTextIdx = processed.sanitizedHtml.indexOf("अन्तिम अनुच्छेद")
        val thirdIdx = processed.sanitizedHtml.indexOf("third.jpg")
        assertTrue(bodyTextIdx < secondIdx && secondIdx < finalTextIdx && finalTextIdx < thirdIdx)

        // Cached fallback also strips matching header image once while preserving later images
        val legacyCached = """
            <div dir="ltr"><div class="separator"><img src="https://1.bp.blogspot.com/s320/first.jpg?a=1&amp;b=2" /></div><p>Body</p><img src="https://2.bp.blogspot.com/s400/second.jpg" /></div>
        """.trimIndent()
        val deduped = ContentHtmlProcessor.stripHeaderImageIfPresent(legacyCached, processed.featuredImageUrl)
        assertFalse(deduped.contains("first.jpg"))
        assertTrue(deduped.contains("second.jpg"))
    }

    @Test
    fun `html document parser preserves web layout blocks and inline images in order`() {
        val sample = """
            <h2>नेपालको भूगोल</h2>
            <p>प्रस्तावना <a href="https://example.com/map">नक्सा हेर्नुहोस्</a></p>
            <blockquote><p>महत्त्वपूर्ण बुँदा</p></blockquote>
            <ul><li>हिमाल</li><li>पहाड</li></ul>
            <div class="separator"><img src="https://2.bp.blogspot.com/s400/map.jpg" alt="Map" /></div>
            <table><tr><th>क्षेत्र</th><th>प्रतिशत</th></tr><tr><td>हिमाल</td><td>१५%</td></tr></table>
            <hr />
            <p>अन्तिम टिप्पणी</p>
        """.trimIndent()

        val blocks = HtmlDocumentParser.parse(sample)
        assertEquals(8, blocks.size)
        assertTrue(blocks[0] is HtmlBlock.Heading)
        assertTrue(blocks[1] is HtmlBlock.Paragraph)
        assertTrue(blocks[2] is HtmlBlock.Blockquote)
        assertTrue(blocks[3] is HtmlBlock.BulletList)
        assertEquals("https://2.bp.blogspot.com/s400/map.jpg", (blocks[4] as HtmlBlock.Image).url)
        val table = (blocks[5] as HtmlBlock.Table).table
        assertEquals(2, table.rows.size)
        assertEquals(2, table.columnCount)
        assertTrue(table.rows[0].isHeaderSection)
        assertTrue(table.rows[0].cells[0].isHeader)
        assertFalse(table.rows[1].isHeaderSection)
        assertFalse(table.rows[1].cells[0].isHeader)
        assertTrue(blocks[6] is HtmlBlock.Divider)
        assertTrue(blocks[7] is HtmlBlock.Paragraph)
    }

    @Test
    fun `html document parser handles inline styles h1-h4 text-align and td-only tables with spans`() {
        val html = """
            <h1 style="text-align:center">शीर्षक १</h1>
            <h2 align="right">शीर्षक २</h2>
            <h3>शीर्षक ३</h3>
            <h4>शीर्षक ४</h4>
            <p style="text-align:justify">सामान्य <b>मोटो</b> <i>छड्के</i> <u>अण्डरलाइन</u> <s>काटिएको</s> <mark>हाइलाइट</mark> <span style="color:#ff0000;font-weight:700">रातो</span> <code>code()</code></p>
            <center><p>बीचमा</p></center>
            <table>
              <tr><td>ताल</td><td>रारा ताल</td></tr>
              <tr><td rowspan="2">नदी</td><td>सप्तकोशी</td></tr>
              <tr><td>कर्णाली</td></tr>
              <tr><td colspan="2" style="text-align:center">सारांश</td></tr>
            </table>
        """.trimIndent()

        val blocks = HtmlDocumentParser.parse(html)
        val h1 = blocks[0] as HtmlBlock.Heading
        assertEquals(1, h1.level)
        assertEquals(HtmlTextAlign.CENTER, h1.content.align)
        assertTrue(h1.content.runs.first().style.isBold)

        val h2 = blocks[1] as HtmlBlock.Heading
        assertEquals(2, h2.level)
        assertEquals(HtmlTextAlign.END, h2.content.align)

        assertEquals(3, (blocks[2] as HtmlBlock.Heading).level)
        assertEquals(4, (blocks[3] as HtmlBlock.Heading).level)

        val p = blocks[4] as HtmlBlock.Paragraph
        assertEquals(HtmlTextAlign.JUSTIFY, p.content.align)
        assertTrue(p.content.runs.any { it.text.contains("मोटो") && it.style.isBold })
        assertTrue(p.content.runs.any { it.text.contains("छड्के") && it.style.isItalic })
        assertTrue(p.content.runs.any { it.text.contains("अण्डरलाइन") && it.style.isUnderline })
        assertTrue(p.content.runs.any { it.text.contains("काटिएको") && it.style.isStrikethrough })
        assertTrue(p.content.runs.any { it.text.contains("हाइलाइट") && it.style.backgroundColorArgb == 0xFFFFEB3BL })
        assertTrue(p.content.runs.any { it.text.contains("रातो") && it.style.colorArgb == 0xFFFF0000L && it.style.isBold })
        assertTrue(p.content.runs.any { it.text.contains("code()") && it.style.isInlineCode && it.style.isMonospace })

        val centered = blocks[5] as HtmlBlock.Paragraph
        assertEquals(HtmlTextAlign.CENTER, centered.content.align)

        // Plain <td> first row must NOT be mislabeled as a header section
        val table = (blocks[6] as HtmlBlock.Table).table
        assertEquals(4, table.rows.size)
        assertEquals(2, table.columnCount)
        assertFalse(table.rows[0].isHeaderSection)
        assertFalse(table.rows[0].cells[0].isHeader)
        assertEquals(2, table.rows[1].cells[0].rowSpan)
        assertEquals(1, table.rows[2].cells[0].colIndex) // Shifted right because row 1 col 0 spans down!
        assertEquals(2, table.rows[3].cells[0].colSpan)
        assertEquals(HtmlTextAlign.CENTER, table.rows[3].cells[0].align)
    }

    @Test
    fun `mcq parser enforces top level array rejects individual malformed items and handles missing description`() {
        val sampleJson = """
            [
              {
                "question": "यदि ५ जनाले ५ काम ५ दिनमा गर्छन् भने १ जनाले १ काम कति दिनमा गर्छ?",
                "subject": "तार्किक तर्क",
                "options": ["१ दिन", "५ दिन", "१० दिन", "२५ दिन"],
                "answer": "५ दिन",
                "description": "प्रत्येक व्यक्तिले ५ दिन लगाउँछ।"
              },
              {
                "question": "What is 2 + 2?",
                "subject": "Math",
                "options": ["2", "3", "4", "5"],
                "answer": "4"
              },
              {
                "question": "यदि ५ जनाले ५ काम ५ दिनमा गर्छन् भने १ जनाले १ काम कति दिनमा गर्छ?",
                "subject": "तार्किक तर्क",
                "options": ["१ दिन", "५ दिन", "१० दिन", "२५ दिन"],
                "answer": "५ दिन"
              },
              {
                "question": "",
                "options": ["A", "B"],
                "answer": "A"
              },
              {
                "question": "Bad options type",
                "options": "not-a-list",
                "answer": "A"
              },
              {
                "question": "Invalid answer question",
                "options": ["A", "B", "C", "D"],
                "answer": "Z"
              }
            ]
        """.trimIndent()

        val parser = McqJsonParser()
        val report = parser.parse(sampleJson, "iq", "IQ").getOrThrow()
        assertEquals(2, report.questions.size)
        assertEquals(8, report.options.size)
        assertEquals(4, report.rejectedCount)
        assertEquals(1, report.questions[0].answerIndex)
        assertEquals("", report.questions[1].explanation)

        val wrappedObject = parser.parse("""{"data": []}""", "iq", "IQ")
        assertTrue(wrappedObject.isFailure)

        val malformed = parser.parse("{not valid json", "iq", "IQ")
        assertTrue(malformed.isFailure)
    }

    @Test
    fun `gaukhane parser enforces top level array rejects malformed elements and preserves bookmarks`() {
        val sample = """
            [
              {"question": "अँध्यारो ओडारमा सेता जन्ती । के हो ?", "answer": "दाँत"},
              {"question": "अँध्यारो ओडारमा सेता जन्ती । के हो ?", "answer": "दाँत"},
              {"question": "जति निकाल्यो उति ठूलो हुने के हो?", "answer": ""},
              12345
            ]
        """.trimIndent()

        val existingBookmarked = setOf(StableIdGenerator.riddleId("अँध्यारो ओडारमा सेता जन्ती । के हो ?"))
        val report = GaukhaneJsonParser().parse(sample, existingBookmarked).getOrThrow()
        assertEquals(1, report.riddles.size)
        assertEquals(3, report.rejectedCount)
        assertTrue(report.riddles.first().isBookmarked)

        val wrappedObject = GaukhaneJsonParser().parse("""{"results": []}""")
        assertTrue(wrappedObject.isFailure)
    }

    @Test
    fun `mcq practice exam modes bookmarking and quiz history work offline in Room`() = runBlocking {
        val sampleJson = """
            [
              {
                "question": "Q1?",
                "subject": "IQ",
                "options": ["A1", "B1", "C1", "D1"],
                "answer": "B1",
                "description": "Because B1"
              },
              {
                "question": "Q2?",
                "subject": "IQ",
                "options": ["A2", "B2", "C2", "D2"],
                "answer": "C2"
              }
            ]
        """.trimIndent()

        val parser = McqJsonParser()
        val parsed = parser.parse(sampleJson, "iq", "IQ").getOrThrow()
        db.mcqDao().upsertMcqsWithOptions(parsed.questions, parsed.options)

        val mcqRepo = McqRepository(db)
        val vm = McqViewModel(mcqRepo)

        // Start Exam Mode across All Subjects without timer
        vm.startQuiz(
            QuizLaunchConfig(
                scope = QuizScope.AllSubjects,
                mode = QuizMode.EXAM,
                questionLimit = 10,
                randomSelection = false,
                timerEnabled = false
            )
        )

        // Wait briefly for coroutine on Main looper in Robolectric
        var active = vm.uiState.value as? McqQuizUiState.ActiveQuiz
        var attempts = 0
        while (active == null && attempts < 20) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            kotlinx.coroutines.delay(25)
            active = vm.uiState.value as? McqQuizUiState.ActiveQuiz
            attempts++
        }
        assertNotNull(active)
        assertEquals(2, active!!.questions.size)

        // Select correct answer for question 0, navigate Next, select wrong answer for question 1, navigate Previous, then Submit
        val q0Correct = active.questions[0].answerIndex
        val q1Wrong = (active.questions[1].answerIndex + 1) % active.questions[1].options.size

        vm.selectOption(q0Correct)
        vm.toggleBookmarkForQuestion(active.questions[0].id, false)
        vm.goToNextQuestion()
        vm.selectOption(q1Wrong)
        vm.goToPreviousQuestion()
        assertEquals(0, (vm.uiState.value as McqQuizUiState.ActiveQuiz).currentIndex)
        vm.submitExam()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

        val summary = vm.uiState.value as McqQuizUiState.Summary
        assertEquals(1, summary.correctCount)
        assertEquals(1, summary.incorrectCount)
        assertEquals(0, summary.skippedCount)

        // Verify history persisted
        kotlinx.coroutines.delay(50)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val history = mcqRepo.observeQuizHistory().first()
        assertEquals(1, history.size)
        assertEquals("EXAM", history.first().mode)
        assertEquals(1, history.first().correctCount)

        // Verify bookmark persisted in Room
        val bookmarked = mcqRepo.getBookmarkedQuestions()
        assertEquals(1, bookmarked.size)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    @Test
    fun `blogger feed parser handles optional fields and atom links`() {
        val sampleFeed = """
            {
              "version": "1.0",
              "feed": {
                "openSearch${'$'}totalResults": {"${'$'}t": "1"},
                "entry": [
                  {
                    "id": {"${'$'}t": "tag:blogger.com,1999:blog-1.post-99"},
                    "title": {"${'$'}t": "संविधान दिवस"},
                    "content": {"${'$'}t": "<p>नेपालको संविधान दिवस</p>"},
                    "published": {"${'$'}t": "2026-09-19T07:30:00.000+05:45"},
                    "link": [
                      {"rel": "self", "href": "https://example.com/self"},
                      {"rel": "alternate", "type": "text/html", "href": "https://currentaffairs.bhupendrawasti.com.np/2026/09/constitution.html"}
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val parsed = BloggerFeedParser.parse(sampleFeed).getOrThrow()
        val entries = parsed.feed?.entry.orEmpty()
        assertEquals(1, entries.size)
        assertEquals(
            "https://currentaffairs.bhupendrawasti.com.np/2026/09/constitution.html",
            BloggerFeedParser.extractAlternateUrl(entries.first().link)
        )
    }

    @Test
    fun `subject feed pagination loads 50 then next page prevents duplicates and stops at end`() = runBlocking {
        val requestedUrls = mutableListOf<String>()
        val fakeApi = object : RawFeedApiService {
            override suspend fun fetchRaw(fullUrl: String): Response<okhttp3.ResponseBody> {
                requestedUrls.add(fullUrl)
                val startIndex = Regex("start-index=(\\d+)").find(fullUrl)?.groupValues?.get(1)?.toIntOrNull() ?: 1
                val count = if (startIndex == 1) 50 else 10
                val entriesJson = (startIndex until startIndex + count).joinToString(",") { idx ->
                    """
                    {
                      "id": {"${'$'}t": "tag:blogger.com,1999:blog-1.post-$idx"},
                      "title": {"${'$'}t": "Post $idx"},
                      "content": {"${'$'}t": "<p>Content $idx</p>"},
                      "published": {"${'$'}t": "2026-01-01T00:00:00Z"},
                      "link": [{"rel": "alternate", "href": "https://bwloksewanotes.blogspot.com/p/$idx.html"}]
                    }
                    """.trimIndent()
                }
                val json = """
                    {
                      "feed": {
                        "openSearch${'$'}totalResults": {"${'$'}t": "60"},
                        "entry": [$entriesJson]
                      }
                    }
                """.trimIndent()
                return Response.success(json.toResponseBody("application/json".toMediaType()))
            }
        }

        val repo = SubjectFeedRepository(db, fakeApi)
        val page1 = repo.refreshSubject("universe").getOrThrow()
        assertEquals(50, page1.downloadedCount)
        assertEquals(50, page1.newlyAddedCount)
        assertTrue(page1.hasMore)

        val page2 = repo.loadNextPage("universe").getOrThrow()
        assertEquals(10, page2.downloadedCount)
        assertEquals(10, page2.newlyAddedCount)
        assertFalse(page2.hasMore)

        val callsBeforeNoOp = requestedUrls.size
        val page3 = repo.loadNextPage("universe").getOrThrow()
        assertEquals(0, page3.downloadedCount)
        assertEquals(callsBeforeNoOp, requestedUrls.size)

        val refreshAgain = repo.refreshSubject("universe").getOrThrow()
        assertEquals(50, refreshAgain.downloadedCount)
        assertEquals(0, refreshAgain.newlyAddedCount)
        assertEquals(60, repo.observeSubjectArticles("universe").first().size)
    }

    @Test
    fun `work manager schedules periodic sync and live sync integrates accessible sources`() = runBlocking {
        ContentSyncWorker.schedulePeriodicSync(context)

        val prefs = PreferencesStore(context)
        val subjectFeedRepo = SubjectFeedRepository(db)
        val objectiveRepo = ObjectiveNotesRepository(db, subjectFeedRepo)
        val iqRepo = IQNotesRepository(db)
        val caRepo = CurrentAffairsRepository(db)
        val gorkhaRepo = GorkhapatraRepository(db)
        val oldQRepo = OldQuestionPapersRepository(context, db)
        val subjRepo = SubjectiveNotesRepository(db)
        val mcqRepo = McqRepository(db)
        val gkRepo = GaukhaneKathaRepository(db)

        val syncManager = ContentSyncManager(
            db = db,
            objectiveRepo = objectiveRepo,
            iqRepo = iqRepo,
            currentAffairsRepo = caRepo,
            gorkhapatraRepo = gorkhaRepo,
            oldQuestionsRepo = oldQRepo,
            subjectiveRepo = subjRepo,
            mcqRepo = mcqRepo,
            gaukhaneRepo = gkRepo,
            preferences = prefs
        )

        val summary = syncManager.syncAll()
        assertTrue("Expected items downloaded from live sources", summary.totalDownloaded > 0)

        // Verify all 8 source sync status records exist
        val statuses = syncManager.sourceStatuses.first()
        assertEquals(8, statuses.size)
        val mcqStatus = statuses.firstOrNull { it.sourceId == ContentSourceId.MCQ_PRACTICE.id }
        assertNotNull(mcqStatus)
        assertEquals(SyncState.SUCCESS.name, mcqStatus!!.state)
        assertEquals(null, mcqStatus.errorMessage)

        // Verify real sources stored in Room
        assertTrue(db.articleDao().countBySource(ContentSourceId.OBJECTIVE_NOTES.id) > 0)
        assertTrue(db.articleDao().countBySource(ContentSourceId.CURRENT_AFFAIRS.id) > 0)
        assertTrue(db.articleDao().countBySource(ContentSourceId.GORKHAPATRA_DIGEST.id) > 0)
        assertTrue(db.articleDao().countBySource(ContentSourceId.OLD_QUESTION_PAPERS.id) > 0)
        assertTrue(db.articleDao().countBySource(ContentSourceId.SUBJECTIVE_NOTES.id) > 0)
        assertTrue(db.mcqDao().totalCount() >= 21)
        assertTrue(db.gaukhaneKathaDao().observeAll().first().size >= 300)

        // Verify GaukhaneKathaViewModel can read & navigate cached riddles
        val gkVm = GaukhaneKathaViewModel(gkRepo)
        assertNotNull(gkVm.uiState.value)

        // Verify offline reading, bookmarking, and reading history persistence in Room
        val contentRepo = ContentRepository(db)
        val firstArticle = contentRepo.allArticles.first().first()
        contentRepo.recordArticleOpened(firstArticle)
        contentRepo.toggleBookmark(firstArticle, currentlySaved = false)
        assertTrue(contentRepo.isBookmarked(firstArticle.id).first())
        assertTrue(contentRepo.history.first().any { it.contentId == firstArticle.id })

        // Verify individual 404 MCQ subject fails safely without deleting cached IQ MCQs
        val universeSpec = ContentSourceConfig.mcqSubjectRegistry.first { it.subjectId == "universe" }
        val failedSubjectRes = mcqRepo.syncSubject(universeSpec)
        assertTrue(failedSubjectRes.isFailure)
        assertTrue(db.mcqDao().totalCount() >= 21)
    }
}
