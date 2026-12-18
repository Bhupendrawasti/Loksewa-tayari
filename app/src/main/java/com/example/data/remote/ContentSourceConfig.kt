package com.example.data.remote

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class ContentSourceId(
    val id: String,
    val displayName: String,
    val baseUrl: String,
    val sourceKind: SourceKind
) {
    OBJECTIVE_NOTES(
        id = "objective_notes",
        displayName = "Objective Notes",
        baseUrl = "https://bwloksewanotes.blogspot.com/",
        sourceKind = SourceKind.BLOGGER_FEED
    ),
    IQ_NOTES(
        id = "iq_notes",
        displayName = "IQ Notes",
        baseUrl = "https://hamroiq.blogspot.com/",
        sourceKind = SourceKind.BLOGGER_FEED
    ),
    CURRENT_AFFAIRS(
        id = "current_affairs",
        displayName = "Current Affairs",
        baseUrl = "https://currentaffairs.bhupendrawasti.com.np/",
        sourceKind = SourceKind.BLOGGER_FEED
    ),
    GORKHAPATRA_DIGEST(
        id = "gorkhapatra_digest",
        displayName = "Gorkhapatra Digest",
        baseUrl = "https://hamroloksewanpl.blogspot.com/",
        sourceKind = SourceKind.BLOGGER_FEED
    ),
    OLD_QUESTION_PAPERS(
        id = "old_question_papers",
        displayName = "Old Question Papers",
        baseUrl = "https://hamroloksewaquestion.blogspot.com/",
        sourceKind = SourceKind.BLOGGER_FEED
    ),
    SUBJECTIVE_NOTES(
        id = "subjective_notes",
        displayName = "Subjective Notes",
        baseUrl = "https://nplloksewanotes.blogspot.com/",
        sourceKind = SourceKind.BLOGGER_FEED
    ),
    MCQ_PRACTICE(
        id = "mcq_practice",
        displayName = "MCQ Practice",
        baseUrl = "https://data.bhupendrawasti.com.np/loksewaquize/data/",
        sourceKind = SourceKind.JSON_ENDPOINT
    ),
    GAUKHANE_KATHA(
        id = "gaukhane_katha",
        displayName = "Gaukhane Katha",
        baseUrl = "https://data.bhupendrawasti.com.np/Data/GaukhaneKatha/GaukhaneKatha.json",
        sourceKind = SourceKind.JSON_ENDPOINT
    )
}

enum class SourceKind {
    BLOGGER_FEED,
    JSON_ENDPOINT
}

data class ObjectiveSubjectSpec(
    val id: String,
    val bloggerLabel: String,
    val alternateLabels: List<String> = emptyList(),
    val englishTitle: String
) {
    fun allCandidateLabels(): List<String> = listOf(bloggerLabel) + alternateLabels
}

data class McqSubjectSpec(
    val subjectId: String,
    val displayTitle: String,
    val subtitle: String,
    val fileKey: String
)

object ContentSourceConfig {
    const val BLOGGER_PAGE_SIZE = 50
    const val BLOGGER_INITIAL_START_INDEX = 1
    const val PERIODIC_SYNC_INTERVAL_HOURS = 6L

    val objectiveSubjects: List<ObjectiveSubjectSpec> = listOf(
        ObjectiveSubjectSpec(
            id = "universe",
            bloggerLabel = "ब्रह्माण्ड तथा खगोल विज्ञान",
            englishTitle = "Universe & Astronomy"
        ),
        ObjectiveSubjectSpec(
            id = "worldgeography",
            bloggerLabel = "विश्वको भूगोल",
            englishTitle = "World Geography"
        ),
        ObjectiveSubjectSpec(
            id = "nplgeography",
            bloggerLabel = "नेपालको भूगोल",
            // Actual Blogger label in bwloksewanotes.blogspot.com uses decomposed 'ाे'
            alternateLabels = listOf("नेपालकाे भूगोल"),
            englishTitle = "Geography of Nepal"
        ),
        ObjectiveSubjectSpec(
            id = "worldhistory",
            bloggerLabel = "विश्वको इतिहास",
            englishTitle = "World History"
        ),
        ObjectiveSubjectSpec(
            id = "nplhistory",
            bloggerLabel = "नेपालको इतिहास",
            englishTitle = "History of Nepal"
        ),
        ObjectiveSubjectSpec(
            id = "culture",
            bloggerLabel = "नेपालको धार्मिक, सांस्कृतिक तथा सामाजिक अवस्था",
            englishTitle = "Society, Culture & Religion"
        ),
        ObjectiveSubjectSpec(
            id = "economy",
            bloggerLabel = "नेपालको आर्थिक अवस्था",
            englishTitle = "Economy of Nepal"
        ),
        ObjectiveSubjectSpec(
            id = "science",
            bloggerLabel = "विज्ञान, प्रविधि, स्वास्थ्य तथा वातावरण",
            englishTitle = "Science, Health & Environment"
        ),
        ObjectiveSubjectSpec(
            id = "sports",
            bloggerLabel = "खेलकुद",
            englishTitle = "Sports"
        ),
        ObjectiveSubjectSpec(
            id = "international",
            bloggerLabel = "अन्तराष्ट्रिय सम्बन्ध तथा संघसंस्था",
            englishTitle = "International Relations & Orgs"
        )
    )

    val mcqSubjectRegistry: List<McqSubjectSpec> = listOf(
        McqSubjectSpec("iq", "बौद्धिक परीक्षण (IQ)", "Logical & Numerical Reasoning", "iq"),
        McqSubjectSpec("universe", "ब्रह्माण्ड तथा खगोल विज्ञान", "Universe & Astronomy", "universe"),
        McqSubjectSpec("worldgeography", "विश्वको भूगोल", "World Geography", "worldgeography"),
        McqSubjectSpec("nplgeography", "नेपालको भूगोल", "Geography of Nepal", "nplgeography"),
        McqSubjectSpec("worldhistory", "विश्वको इतिहास", "World History", "worldhistory"),
        McqSubjectSpec("nplhistory", "नेपालको इतिहास", "History of Nepal", "nplhistory"),
        McqSubjectSpec("culture", "सामाजिक तथा सांस्कृतिक अवस्था", "Culture & Society", "culture"),
        McqSubjectSpec("economy", "नेपालको आर्थिक अवस्था", "Economy of Nepal", "economy"),
        McqSubjectSpec("science", "विज्ञान तथा प्रविधि", "Science & Environment", "science"),
        McqSubjectSpec("sports", "खेलकुद", "Sports", "sports"),
        McqSubjectSpec("international", "अन्तराष्ट्रिय सम्बन्ध", "International Relations", "international")
    )

    fun encodePathSegment(segment: String): String {
        return URLEncoder.encode(segment, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
    }

    fun bloggerFeedUrl(
        baseUrl: String,
        label: String? = null,
        maxResults: Int = BLOGGER_PAGE_SIZE,
        startIndex: Int = BLOGGER_INITIAL_START_INDEX
    ): String {
        val normalizedBase = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val path = if (label.isNullOrBlank()) {
            "feeds/posts/default"
        } else {
            "feeds/posts/default/-/${encodePathSegment(label)}"
        }
        return "${normalizedBase}${path}?alt=json&max-results=$maxResults&start-index=$startIndex"
    }

    fun mcqEndpointUrl(fileKey: String): String {
        val cleanKey = fileKey.removeSuffix(".json")
        return "${ContentSourceId.MCQ_PRACTICE.baseUrl}$cleanKey.json"
    }

    fun objectiveSubjectById(id: String): ObjectiveSubjectSpec? =
        objectiveSubjects.firstOrNull { it.id == id }
}
