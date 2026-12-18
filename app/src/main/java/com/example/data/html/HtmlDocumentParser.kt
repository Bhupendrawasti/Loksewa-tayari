package com.example.data.html

import androidx.core.text.HtmlCompat

sealed interface HtmlBlock {
    data class Heading(val level: Int, val html: String) : HtmlBlock
    data class Paragraph(val html: String) : HtmlBlock
    data class Blockquote(val blocks: List<HtmlBlock>) : HtmlBlock
    data class CodeBlock(val code: String) : HtmlBlock
    data class BulletList(val items: List<List<HtmlBlock>>) : HtmlBlock
    data class OrderedList(val items: List<List<HtmlBlock>>) : HtmlBlock
    data class Image(val url: String, val alt: String = "") : HtmlBlock
    data class Table(val rows: List<TableRow>) : HtmlBlock
    data object Divider : HtmlBlock
}

data class TableRow(val cells: List<TableCell>)
data class TableCell(val html: String, val isHeader: Boolean)

object HtmlDocumentParser {

    private sealed interface DomNode {
        data class Text(val content: String) : DomNode
        data class Element(
            val tag: String,
            val attrs: Map<String, String>,
            val children: MutableList<DomNode> = mutableListOf()
        ) : DomNode
    }

    private val voidTags = setOf(
        "area", "base", "br", "col", "embed", "hr", "img",
        "input", "link", "meta", "param", "source", "track", "wbr"
    )
    private val skipContentTags = setOf("script", "style", "noscript", "svg")
    private val blockTags = setOf(
        "address", "article", "aside", "blockquote", "div", "dl", "dt", "dd",
        "fieldset", "figcaption", "figure", "footer", "form", "h1", "h2", "h3",
        "h4", "h5", "h6", "header", "hr", "li", "main", "nav", "ol", "p",
        "pre", "section", "table", "tbody", "thead", "tfoot", "tr", "td", "th", "ul"
    )
    private val headingTags = setOf("h1", "h2", "h3", "h4", "h5", "h6")
    private val pClosingTags = setOf(
        "p", "h1", "h2", "h3", "h4", "h5", "h6", "ul", "ol", "blockquote", "pre", "table", "hr", "div"
    )

    private val attrRegex = Regex(
        """([a-zA-Z0-9_:\-]+)(?:\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>`]+)))?"""
    )

    fun parse(html: String): List<HtmlBlock> {
        if (html.isBlank()) return emptyList()
        val root = parseDom(html)
        val rawBlocks = convertChildrenToBlocks(root.children)
        return mergeAdjacentBlocks(rawBlocks)
    }

    private fun parseDom(html: String): DomNode.Element {
        val root = DomNode.Element("root", emptyMap())
        val stack = mutableListOf(root)
        val len = html.length
        var pos = 0

        while (pos < len) {
            val lt = html.indexOf('<', pos)
            if (lt < 0) {
                val text = html.substring(pos)
                if (text.isNotEmpty()) {
                    stack.last().children.add(DomNode.Text(text))
                }
                break
            }
            if (lt > pos) {
                val text = html.substring(pos, lt)
                if (text.isNotEmpty()) {
                    stack.last().children.add(DomNode.Text(text))
                }
            }

            if (html.startsWith("<!--", lt)) {
                val endComment = html.indexOf("-->", lt + 4)
                pos = if (endComment >= 0) endComment + 3 else len
                continue
            }

            val gt = findTagEnd(html, lt + 1)
            if (gt < 0) {
                stack.last().children.add(DomNode.Text(html.substring(lt)))
                break
            }

            val rawInside = html.substring(lt + 1, gt).trim()
            pos = gt + 1

            if (rawInside.isEmpty() || rawInside.startsWith("!") || rawInside.startsWith("?")) {
                continue
            }

            if (rawInside.startsWith("/")) {
                val closeTag = rawInside.substring(1).trim().takeWhile { !it.isWhitespace() }.lowercase()
                val matchIdx = stack.indexOfLast { it.tag == closeTag }
                if (matchIdx > 0) {
                    while (stack.size > matchIdx) {
                        stack.removeAt(stack.lastIndex)
                    }
                }
                continue
            }

            val selfClosing = rawInside.endsWith("/")
            val tagBody = if (selfClosing) rawInside.dropLast(1).trim() else rawInside
            val tagName = tagBody.takeWhile { !it.isWhitespace() }.lowercase()
            if (tagName.isEmpty()) continue

            val attrPart = tagBody.drop(tagName.length).trim()
            val attrs = if (attrPart.isNotEmpty()) parseAttributes(attrPart) else emptyMap()

            if (tagName in skipContentTags && !selfClosing && tagName !in voidTags) {
                val closeMarker = "</$tagName"
                val closeIdx = html.indexOf(closeMarker, pos, ignoreCase = true)
                if (closeIdx >= 0) {
                    val closeGt = html.indexOf('>', closeIdx)
                    pos = if (closeGt >= 0) closeGt + 1 else len
                } else {
                    pos = len
                }
                continue
            }

            applyAutoCloseRules(stack, tagName)

            val element = DomNode.Element(tagName, attrs)
            stack.last().children.add(element)
            if (!selfClosing && tagName !in voidTags) {
                stack.add(element)
            }
        }
        return root
    }

    private fun findTagEnd(html: String, start: Int): Int {
        var quote: Char? = null
        var i = start
        while (i < html.length) {
            val ch = html[i]
            if (quote != null) {
                if (ch == quote) quote = null
            } else {
                when (ch) {
                    '"', '\'' -> quote = ch
                    '>' -> return i
                }
            }
            i++
        }
        return -1
    }

    private fun parseAttributes(attrText: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        for (match in attrRegex.findAll(attrText)) {
            val name = match.groupValues[1].lowercase()
            val value = match.groupValues[2].ifEmpty {
                match.groupValues[3].ifEmpty { match.groupValues[4] }
            }
            map[name] = decodeAttrEntities(value)
        }
        return map
    }

    private fun applyAutoCloseRules(stack: MutableList<DomNode.Element>, openingTag: String) {
        if (openingTag in pClosingTags) {
            val pIdx = stack.indexOfLast { it.tag == "p" }
            if (pIdx > 0 && stack.drop(pIdx + 1).none { it.tag in setOf("ul", "ol", "table", "blockquote") }) {
                while (stack.size > pIdx) stack.removeAt(stack.lastIndex)
            }
        }
        when (openingTag) {
            "li" -> {
                val liIdx = stack.indexOfLast { it.tag == "li" }
                if (liIdx > 0 && stack.drop(liIdx + 1).none { it.tag == "ul" || it.tag == "ol" }) {
                    while (stack.size > liIdx) stack.removeAt(stack.lastIndex)
                }
            }
            "td", "th" -> {
                val cellIdx = stack.indexOfLast { it.tag == "td" || it.tag == "th" }
                if (cellIdx > 0 && stack.drop(cellIdx + 1).none { it.tag == "table" }) {
                    while (stack.size > cellIdx) stack.removeAt(stack.lastIndex)
                }
            }
            "tr" -> {
                val trIdx = stack.indexOfLast { it.tag == "tr" }
                if (trIdx > 0 && stack.drop(trIdx + 1).none { it.tag == "table" }) {
                    while (stack.size > trIdx) stack.removeAt(stack.lastIndex)
                }
            }
        }
    }

    private fun convertChildrenToBlocks(nodes: List<DomNode>): List<HtmlBlock> {
        val blocks = mutableListOf<HtmlBlock>()
        val inlineBuffer = StringBuilder()

        fun flushInline() {
            val raw = inlineBuffer.toString()
            inlineBuffer.setLength(0)
            val cleaned = trimInlineBreaks(raw)
            if (hasVisibleText(cleaned)) {
                blocks.add(HtmlBlock.Paragraph(cleaned))
            }
        }

        for (node in nodes) {
            when (node) {
                is DomNode.Text -> inlineBuffer.append(escapeHtmlText(node.content))
                is DomNode.Element -> {
                    when {
                        node.tag == "img" -> {
                            flushInline()
                            val src = node.attrs["src"].orEmpty().trim()
                            if (src.isNotBlank() && !src.startsWith("data:", ignoreCase = true)) {
                                blocks.add(HtmlBlock.Image(url = src, alt = node.attrs["alt"].orEmpty()))
                            }
                        }

                        node.tag == "hr" -> {
                            flushInline()
                            blocks.add(HtmlBlock.Divider)
                        }

                        node.tag in headingTags -> {
                            flushInline()
                            val level = node.tag.drop(1).toIntOrNull() ?: 2
                            val innerImages = collectDirectAndNestedImages(node)
                            val inlineHtml = trimInlineBreaks(serializeInlineExcludingImages(node.children))
                            if (hasVisibleText(inlineHtml)) {
                                blocks.add(HtmlBlock.Heading(level = level, html = inlineHtml))
                            }
                            innerImages.forEach { blocks.add(it) }
                        }

                        node.tag == "blockquote" -> {
                            flushInline()
                            val innerBlocks = convertChildrenToBlocks(node.children)
                            if (innerBlocks.isNotEmpty()) {
                                blocks.add(HtmlBlock.Blockquote(innerBlocks))
                            }
                        }

                        node.tag == "pre" -> {
                            flushInline()
                            val codeText = HtmlCompat.fromHtml(
                                serializeChildren(node.children),
                                HtmlCompat.FROM_HTML_MODE_COMPACT
                            ).toString().trimEnd()
                            if (codeText.isNotBlank()) {
                                blocks.add(HtmlBlock.CodeBlock(codeText))
                            }
                        }

                        node.tag == "ul" || node.tag == "ol" -> {
                            flushInline()
                            val listItems = extractListItems(node)
                            if (listItems.isNotEmpty()) {
                                if (node.tag == "ul") {
                                    blocks.add(HtmlBlock.BulletList(listItems))
                                } else {
                                    blocks.add(HtmlBlock.OrderedList(listItems))
                                }
                            }
                        }

                        node.tag == "table" -> {
                            flushInline()
                            val rows = extractTableRows(node)
                            if (rows.isNotEmpty()) {
                                blocks.add(HtmlBlock.Table(rows))
                            }
                        }

                        node.tag in blockTags -> {
                            flushInline()
                            blocks.addAll(convertChildrenToBlocks(node.children))
                        }

                        containsBlockOrImage(node) -> {
                            flushInline()
                            blocks.addAll(convertChildrenToBlocks(node.children))
                        }

                        else -> {
                            inlineBuffer.append(serializeElement(node))
                        }
                    }
                }
            }
        }
        flushInline()
        return blocks
    }

    private fun extractListItems(listNode: DomNode.Element): List<List<HtmlBlock>> {
        val items = mutableListOf<List<HtmlBlock>>()
        for (child in listNode.children) {
            if (child is DomNode.Element && child.tag == "li") {
                val itemBlocks = convertChildrenToBlocks(child.children)
                if (itemBlocks.isNotEmpty()) {
                    items.add(itemBlocks)
                }
            }
        }
        if (items.isEmpty()) {
            val fallback = convertChildrenToBlocks(listNode.children)
            if (fallback.isNotEmpty()) items.add(fallback)
        }
        return items
    }

    private fun extractTableRows(tableNode: DomNode.Element): List<TableRow> {
        val rows = mutableListOf<TableRow>()
        fun walk(node: DomNode) {
            if (node !is DomNode.Element) return
            if (node.tag == "tr") {
                val cells = node.children
                    .filterIsInstance<DomNode.Element>()
                    .filter { it.tag == "td" || it.tag == "th" }
                    .map { cell ->
                        TableCell(
                            html = trimInlineBreaks(serializeInlineExcludingImages(cell.children)),
                            isHeader = cell.tag == "th"
                        )
                    }
                if (cells.isNotEmpty()) {
                    rows.add(TableRow(cells))
                }
            } else {
                node.children.forEach(::walk)
            }
        }
        walk(tableNode)
        return rows
    }

    private fun containsBlockOrImage(node: DomNode.Element): Boolean {
        for (child in node.children) {
            if (child is DomNode.Element) {
                if (child.tag == "img" || child.tag in blockTags || containsBlockOrImage(child)) {
                    return true
                }
            }
        }
        return false
    }

    private fun collectDirectAndNestedImages(node: DomNode): List<HtmlBlock.Image> {
        val images = mutableListOf<HtmlBlock.Image>()
        fun walk(n: DomNode) {
            if (n is DomNode.Element) {
                if (n.tag == "img") {
                    val src = n.attrs["src"].orEmpty().trim()
                    if (src.isNotBlank() && !src.startsWith("data:", ignoreCase = true)) {
                        images.add(HtmlBlock.Image(url = src, alt = n.attrs["alt"].orEmpty()))
                    }
                } else {
                    n.children.forEach(::walk)
                }
            }
        }
        walk(node)
        return images
    }

    private fun serializeInlineExcludingImages(nodes: List<DomNode>): String {
        val sb = StringBuilder()
        for (node in nodes) {
            when (node) {
                is DomNode.Text -> sb.append(escapeHtmlText(node.content))
                is DomNode.Element -> {
                    if (node.tag == "img") continue
                    sb.append(serializeElement(node, excludeImages = true))
                }
            }
        }
        return sb.toString()
    }

    private fun serializeChildren(nodes: List<DomNode>): String {
        val sb = StringBuilder()
        for (node in nodes) {
            when (node) {
                is DomNode.Text -> sb.append(escapeHtmlText(node.content))
                is DomNode.Element -> sb.append(serializeElement(node))
            }
        }
        return sb.toString()
    }

    private fun serializeElement(node: DomNode.Element, excludeImages: Boolean = false): String {
        if (excludeImages && node.tag == "img") return ""
        if (node.tag in voidTags) {
            return if (node.tag == "br") "<br/>" else "<${node.tag}/>"
        }
        val sb = StringBuilder()
        sb.append('<').append(node.tag)
        if (node.tag == "a") {
            val href = node.attrs["href"]
            if (!href.isNullOrBlank()) {
                sb.append(" href=\"").append(escapeAttr(href)).append('"')
            }
        }
        sb.append('>')
        for (child in node.children) {
            when (child) {
                is DomNode.Text -> sb.append(escapeHtmlText(child.content))
                is DomNode.Element -> sb.append(serializeElement(child, excludeImages))
            }
        }
        sb.append("</").append(node.tag).append('>')
        return sb.toString()
    }

    private fun mergeAdjacentBlocks(blocks: List<HtmlBlock>): List<HtmlBlock> {
        return blocks.filterNot { block ->
            block is HtmlBlock.Paragraph && !hasVisibleText(block.html)
        }
    }

    private fun hasVisibleText(html: String): Boolean {
        if (html.isBlank()) return false
        val plain = HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT)
            .toString()
            .replace('\u00A0', ' ')
            .trim()
        return plain.isNotEmpty()
    }

    private fun trimInlineBreaks(html: String): String {
        return html
            .replace(Regex("^(?:\\s|<br\\s*/?>|&nbsp;)+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("(?:\\s|<br\\s*/?>|&nbsp;)+$", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    private fun escapeHtmlText(text: String): String {
        return text
            .replace("<", "&lt;")
            .replace(">", "&gt;")
    }

    private fun escapeAttr(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("\"", "&quot;")
    }

    private fun decodeAttrEntities(value: String): String {
        return value
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }
}
