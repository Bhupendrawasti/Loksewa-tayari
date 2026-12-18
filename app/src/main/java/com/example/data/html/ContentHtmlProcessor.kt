package com.example.data.html

import androidx.core.text.HtmlCompat
import java.net.URI

data class ExtractedAttachment(
    val url: String,
    val title: String,
    val mimeType: String
)

data class ExamPaperMetadata(
    val examTitle: String,
    val year: String,
    val level: String
)

data class ProcessedHtmlContent(
    val sanitizedHtml: String,
    val plainText: String,
    val featuredImageUrl: String,
    val allImageUrls: List<String>,
    val attachments: List<ExtractedAttachment>
)

object ContentHtmlProcessor {
    private val scriptBlock = Regex("(?is)<script\\b[^>]*>.*?</script>")
    private val styleBlock = Regex("(?is)<style\\b[^>]*>.*?</style>")
    private val htmlComment = Regex("(?is)<!--.*?-->")
    private val unsafeEmbeds = Regex("(?is)<(iframe|object|embed|applet|form|meta|base)\\b[^>]*>.*?</\\1>|<(iframe|object|embed|applet|form|meta|base)\\b[^>]*?/?>")
    private val inlineEventHandlers = Regex("(?i)\\s+on[a-z]+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)")
    private val javascriptLinks = Regex("(?i)(href|src)\\s*=\\s*([\"'])\\s*javascript:[^\"']*\\2")

    private val imgTagRegex = Regex("(?is)<img\\b[^>]*?>")
    private val srcAttrRegex = Regex("(?is)\\bsrc\\s*=\\s*[\"']([^\"']+)[\"']")
    private val hrefAttrRegex = Regex("(?is)\\bhref\\s*=\\s*[\"']([^\"']+)[\"']")

    private val emptyAnchorRegex = Regex("(?is)<a\\b[^>]*>(?:\\s|&nbsp;|<br\\s*/?>)*</a>")
    private val emptySeparatorDivRegex = Regex(
        "(?is)<div\\b[^>]*class\\s*=\\s*[\"'][^\"']*separator[^\"']*[\"'][^>]*>(?:\\s|&nbsp;|<br\\s*/?>)*</div>"
    )
    private val emptyParagraphRegex = Regex("(?is)<p\\b[^>]*>(?:\\s|&nbsp;|<br\\s*/?>)*</p>")
    private val leadingBreaksRegex = Regex("(?is)^(?:\\s|<br\\s*/?>|&nbsp;)+")

    private val httpsUpgradeHosts = listOf(
        "blogspot.com",
        "bp.blogspot.com",
        "blogger.googleusercontent.com",
        "googleusercontent.com",
        "ggpht.com",
        "bhupendrawasti.com.np"
    )

    private val pdfOrDriveHrefRegex = Regex(
        "(?is)<a\\b[^>]*href\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a>"
    )

    private val yearRegex = Regex("(20\\d{2}|२०[७८९][०-९])")
    private val levelKeywords = listOf(
        "चौथो तह", "पाँचौँ तह", "पाँचौं तह", "छैठौँ तह", "सातौँ तह",
        "खरिदार", "नायब सुब्बा", "ना.सु.", "शाखा अधिकृत", "अधिकृत",
        "पूर्वयोग्यता", "संगठित संस्था"
    )

    fun process(
        rawHtml: String,
        sourceBaseUrl: String,
        thumbnailHint: String = "",
        stripDuplicateLeadingImage: Boolean = true
    ): ProcessedHtmlContent {
        val strippedUnsafe = rawHtml
            .replace(scriptBlock, "")
            .replace(styleBlock, "")
            .replace(htmlComment, "")
            .replace(unsafeEmbeds, "")
            .replace(inlineEventHandlers, "")
            .replace(javascriptLinks, "$1=$2#$2")

        val resolvedHtml = resolveRelativeAttributes(strippedUnsafe, sourceBaseUrl)

        val imagesInBody = extractImageUrls(resolvedHtml)
        val normalizedHint = normalizeBloggerImage(resolveUrl(thumbnailHint, sourceBaseUrl))
        val featuredImage = when {
            imagesInBody.isNotEmpty() -> normalizeBloggerImage(imagesInBody.first())
            normalizedHint.isNotBlank() -> normalizedHint
            else -> ""
        }

        val cleanedForReader = if (stripDuplicateLeadingImage && imagesInBody.isNotEmpty()) {
            stripFirstImage(resolvedHtml)
        } else {
            resolvedHtml.trim()
        }

        val attachments = extractAttachments(resolvedHtml, sourceBaseUrl)
        val plain = toPlainText(cleanedForReader.ifBlank { resolvedHtml })

        return ProcessedHtmlContent(
            sanitizedHtml = cleanedForReader.ifBlank { resolvedHtml },
            plainText = plain,
            featuredImageUrl = featuredImage,
            allImageUrls = imagesInBody,
            attachments = attachments
        )
    }

    fun stripFirstImage(html: String): String {
        val firstMatch = imgTagRegex.find(html) ?: return html.trim()
        return removeImageMatchAndEmptyWrappers(html, firstMatch)
    }

    fun stripHeaderImageIfPresent(html: String, featuredImageUrl: String): String {
        if (html.isBlank() || featuredImageUrl.isBlank()) return html
        val targetNorm = normalizeImageComparisonKey(featuredImageUrl)
        if (targetNorm.isBlank()) return html
        val firstMatch = imgTagRegex.find(html) ?: return html
        val firstSrc = srcAttrRegex.find(firstMatch.value)?.groupValues?.getOrNull(1).orEmpty()
        if (normalizeImageComparisonKey(firstSrc) == targetNorm) {
            return removeImageMatchAndEmptyWrappers(html, firstMatch)
        }
        return html
    }

    private fun removeImageMatchAndEmptyWrappers(html: String, match: MatchResult): String {
        val withoutImg = buildString(html.length) {
            append(html, 0, match.range.first)
            append(html, match.range.last + 1, html.length)
        }
        return withoutImg
            .replace(emptyAnchorRegex, "")
            .replace(emptySeparatorDivRegex, "")
            .replace(emptyParagraphRegex, "")
            .replace(leadingBreaksRegex, "")
            .trim()
    }

    private fun normalizeImageComparisonKey(url: String): String {
        val clean = url.trim()
            .replace("&amp;", "&")
            .replace(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
        return normalizeBloggerImage(clean)
    }

    fun decodeHtmlText(raw: String): String {
        if (raw.isBlank()) return ""
        return if (raw.contains('&') || raw.contains('<')) {
            HtmlCompat.fromHtml(raw, HtmlCompat.FROM_HTML_MODE_COMPACT)
                .toString()
                .replace('\u00A0', ' ')
                .replace(Regex("\\s+"), " ")
                .trim()
        } else {
            raw.trim()
        }
    }

    fun toPlainText(html: String): String {
        if (html.isBlank()) return ""
        return HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT)
            .toString()
            .replace('\u00A0', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun extractImageUrls(html: String): List<String> {
        return imgTagRegex.findAll(html).mapNotNull { match ->
            srcAttrRegex.find(match.value)?.groupValues?.getOrNull(1)?.trim()
                ?.replace("&amp;", "&")
                ?.takeIf { it.isNotBlank() && !it.startsWith("data:", ignoreCase = true) }
        }.distinct().toList()
    }

    fun extractAttachments(html: String, baseUrl: String): List<ExtractedAttachment> {
        val results = mutableListOf<ExtractedAttachment>()
        pdfOrDriveHrefRegex.findAll(html).forEach { match ->
            val rawHref = match.groupValues.getOrNull(1)?.trim().orEmpty()
            val anchorHtml = match.groupValues.getOrNull(2).orEmpty()
            val resolved = resolveUrl(rawHref, baseUrl)
            val lower = resolved.lowercase()
            val isPdf = lower.endsWith(".pdf") || lower.contains(".pdf?")
            val isDriveDoc = lower.contains("drive.google.com/file/") ||
                lower.contains("drive.google.com/uc?") ||
                lower.contains("docs.google.com/document/")
            if (isPdf || isDriveDoc) {
                val label = toPlainText(anchorHtml).ifBlank {
                    if (isPdf) "Question Paper PDF" else "Document Attachment"
                }
                val mime = if (isPdf) "application/pdf" else "application/octet-stream"
                if (results.none { it.url == resolved }) {
                    results.add(ExtractedAttachment(url = resolved, title = label, mimeType = mime))
                }
            }
        }
        return results
    }

    fun extractExamMetadata(title: String, categories: List<String>): ExamPaperMetadata {
        val year = yearRegex.find(title)?.value.orEmpty()
        val matchedLevel = levelKeywords.firstOrNull { kw ->
            title.contains(kw, ignoreCase = true) || categories.any { it.contains(kw, ignoreCase = true) }
        } ?: categories.firstOrNull().orEmpty()
        return ExamPaperMetadata(
            examTitle = title.trim(),
            year = year,
            level = matchedLevel
        )
    }

    fun resolveUrl(url: String, baseUrl: String): String {
        val trimmed = url.trim().replace("&amp;", "&")
        if (trimmed.isEmpty()) return ""
        val resolved = when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("#") || trimmed.startsWith("mailto:", ignoreCase = true) -> trimmed
            else -> runCatching { URI(baseUrl).resolve(trimmed).toString() }.getOrDefault(trimmed)
        }
        return upgradeHostToHttps(resolved)
    }

    private fun upgradeHostToHttps(url: String): String {
        if (!url.startsWith("http://", ignoreCase = true)) return url
        val host = runCatching { URI(url).host?.lowercase().orEmpty() }.getOrDefault("")
        return if (httpsUpgradeHosts.any { host == it || host.endsWith(".$it") }) {
            "https://" + url.substring(7)
        } else {
            url
        }
    }

    fun normalizeBloggerImage(url: String): String {
        if (url.isBlank()) return ""
        return url
            .replace(Regex("/s\\d+(-c)?/"), "/s1200/")
            .replace(Regex("/w\\d+-h\\d+(-p-k-no-nu|-c)?/"), "/s1200/")
            .replace(Regex("=s\\d+(-c)?$"), "=s1200")
            .replace(Regex("=w\\d+-h\\d+(-c)?$"), "=s1200")
    }

    private fun resolveRelativeAttributes(html: String, baseUrl: String): String {
        val withSrc = srcAttrRegex.replace(html) { m ->
            val raw = m.groupValues[1]
            val resolved = resolveUrl(raw, baseUrl)
            "src=\"$resolved\""
        }
        return hrefAttrRegex.replace(withSrc) { m ->
            val raw = m.groupValues[1]
            val resolved = resolveUrl(raw, baseUrl)
            "href=\"$resolved\""
        }
    }
}
