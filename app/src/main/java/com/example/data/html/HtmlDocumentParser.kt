package com.example.data.html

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
        "address", "article", "aside", "blockquote", "center", "div", "dl", "dt", "dd",
        "fieldset", "figcaption", "figure", "footer", "form", "h1", "h2", "h3",
        "h4", "h5", "h6", "header", "hr", "li", "main", "nav", "ol", "p",
        "pre", "section", "table", "tbody", "thead", "tfoot", "tr", "td", "th", "ul"
    )
    private val headingTags = setOf("h1", "h2", "h3", "h4", "h5", "h6")
    private val pClosingTags = setOf(
        "p", "h1", "h2", "h3", "h4", "h5", "h6", "ul", "ol", "dl",
        "blockquote", "center", "pre", "table", "hr", "div", "figure"
    )

    private val attrRegex = Regex(
        """([a-zA-Z0-9_:\-]+)(?:\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>`]+)))?"""
    )

    fun parse(html: String): List<HtmlBlock> {
        if (html.isBlank()) return emptyList()
        val root = parseDom(html)
        return convertChildrenToBlocks(
            nodes = root.children,
            inheritedAlign = HtmlTextAlign.START,
            inheritedStyle = InlineStyle(),
            listNesting = 0
        )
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
                if (text.isNotEmpty()) stack.last().children.add(DomNode.Text(text))
                break
            }
            if (lt > pos) {
                val text = html.substring(pos, lt)
                if (text.isNotEmpty()) stack.last().children.add(DomNode.Text(text))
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
            map[name] = HtmlCssParser.decodeEntities(value)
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
            "dt", "dd" -> {
                val idx = stack.indexOfLast { it.tag == "dt" || it.tag == "dd" }
                if (idx > 0 && stack.drop(idx + 1).none { it.tag == "dl" }) {
                    while (stack.size > idx) stack.removeAt(stack.lastIndex)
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

    private fun convertChildrenToBlocks(
        nodes: List<DomNode>,
        inheritedAlign: HtmlTextAlign,
        inheritedStyle: InlineStyle,
        listNesting: Int
    ): List<HtmlBlock> {
        val blocks = mutableListOf<HtmlBlock>()
        val runs = mutableListOf<StyledRun>()

        fun flushInline(align: HtmlTextAlign = inheritedAlign) {
            val cleaned = finalizeStyledRuns(runs, align)
            runs.clear()
            if (!cleaned.isBlank) {
                blocks.add(HtmlBlock.Paragraph(cleaned))
            }
        }

        for (node in nodes) {
            when (node) {
                is DomNode.Text -> appendTextRun(runs, node.content, inheritedStyle)
                is DomNode.Element -> {
                    val css = HtmlCssParser.parseInlineCss(node.attrs["style"])
                    val nodeAlign = if (node.tag == "center") {
                        HtmlTextAlign.CENTER
                    } else {
                        HtmlCssParser.parseTextAlign(css, node.attrs["align"]) ?: inheritedAlign
                    }
                    val nodeStyle = applyTagAndCssStyle(node, css, inheritedStyle)

                    when {
                        node.tag == "br" -> appendBreakRun(runs, inheritedStyle)

                        node.tag == "img" -> {
                            flushInline()
                            val src = node.attrs["src"].orEmpty().trim()
                            if (src.isNotBlank() && !src.startsWith("data:", ignoreCase = true)) {
                                blocks.add(
                                    HtmlBlock.Image(
                                        url = src,
                                        alt = node.attrs["alt"].orEmpty(),
                                        align = nodeAlign
                                    )
                                )
                            }
                        }

                        node.tag == "figure" -> {
                            flushInline()
                            val captionNode = node.children
                                .filterIsInstance<DomNode.Element>()
                                .firstOrNull { it.tag == "figcaption" }
                            val captionText = captionNode?.let {
                                extractStyledText(it.children, HtmlTextAlign.CENTER, InlineStyle(isItalic = true))
                            }
                            val nonCaption = node.children.filterNot { it === captionNode }
                            val innerBlocks = convertChildrenToBlocks(nonCaption, nodeAlign, inheritedStyle, listNesting)
                            var attachedCaption = false
                            for (b in innerBlocks) {
                                if (!attachedCaption && b is HtmlBlock.Image && captionText != null && !captionText.isBlank) {
                                    blocks.add(b.copy(caption = captionText))
                                    attachedCaption = true
                                } else {
                                    blocks.add(b)
                                }
                            }
                            if (!attachedCaption && captionText != null && !captionText.isBlank) {
                                blocks.add(HtmlBlock.Paragraph(captionText))
                            }
                        }

                        node.tag == "hr" -> {
                            flushInline()
                            blocks.add(HtmlBlock.Divider)
                        }

                        node.tag in headingTags -> {
                            flushInline()
                            val level = node.tag.drop(1).toIntOrNull()?.coerceIn(1, 6) ?: 2
                            val headingStyle = nodeStyle.copy(isBold = true)
                            val innerImages = collectNestedImages(node, nodeAlign)
                            val styledHeading = extractStyledText(node.children, nodeAlign, headingStyle, excludeImages = true)
                            if (!styledHeading.isBlank) {
                                blocks.add(HtmlBlock.Heading(level = level, content = styledHeading))
                            }
                            blocks.addAll(innerImages)
                        }

                        node.tag == "blockquote" -> {
                            flushInline()
                            val innerBlocks = convertChildrenToBlocks(node.children, nodeAlign, nodeStyle, listNesting)
                            if (innerBlocks.isNotEmpty()) {
                                blocks.add(HtmlBlock.Blockquote(innerBlocks, nodeAlign))
                            }
                        }

                        node.tag == "pre" -> {
                            flushInline()
                            val codeText = collectPreformattedText(node.children).trimEnd()
                            if (codeText.isNotBlank()) {
                                blocks.add(HtmlBlock.CodeBlock(codeText))
                            }
                        }

                        node.tag == "ul" -> {
                            flushInline()
                            val items = extractListItems(node, nodeAlign, nodeStyle, listNesting + 1)
                            if (items.isNotEmpty()) {
                                val listStyle = css["list-style-type"]?.lowercase()
                                    ?: node.attrs["type"]?.lowercase()
                                    ?: when (listNesting % 3) {
                                        0 -> "disc"
                                        1 -> "circle"
                                        else -> "square"
                                    }
                                blocks.add(HtmlBlock.BulletList(items, listStyle, listNesting))
                            }
                        }

                        node.tag == "ol" -> {
                            flushInline()
                            val items = extractListItems(node, nodeAlign, nodeStyle, listNesting + 1)
                            if (items.isNotEmpty()) {
                                val start = node.attrs["start"]?.toIntOrNull() ?: 1
                                blocks.add(HtmlBlock.OrderedList(items, start, listNesting))
                            }
                        }

                        node.tag == "dl" -> {
                            flushInline()
                            val entries = extractDefinitionList(node, nodeAlign, nodeStyle, listNesting)
                            if (entries.isNotEmpty()) {
                                blocks.add(HtmlBlock.DefinitionList(entries))
                            }
                        }

                        node.tag == "table" -> {
                            flushInline()
                            val table = extractTableModel(node, nodeAlign)
                            if (table != null) {
                                blocks.add(HtmlBlock.Table(table))
                            }
                        }

                        node.tag in blockTags -> {
                            flushInline()
                            blocks.addAll(
                                convertChildrenToBlocks(node.children, nodeAlign, nodeStyle, listNesting)
                            )
                        }

                        containsBlockOrImage(node) -> {
                            flushInline()
                            blocks.addAll(
                                convertChildrenToBlocks(node.children, nodeAlign, nodeStyle, listNesting)
                            )
                        }

                        else -> {
                            collectInlineRuns(node.children, nodeStyle, runs)
                        }
                    }
                }
            }
        }

        flushInline()
        return blocks
    }

    private fun applyTagAndCssStyle(
        element: DomNode.Element,
        css: Map<String, String>,
        inherited: InlineStyle
    ): InlineStyle {
        var style = inherited
        style = when (element.tag) {
            "b", "strong" -> style.copy(isBold = true)
            "i", "em", "cite", "dfn", "var" -> style.copy(isItalic = true)
            "u", "ins" -> style.copy(isUnderline = true)
            "s", "strike", "del" -> style.copy(isStrikethrough = true)
            "code", "kbd", "samp", "tt" -> style.copy(isMonospace = true, isInlineCode = true)
            "mark" -> style.copy(backgroundColorArgb = 0xFFFFEB3BL)
            "sub" -> style.copy(isSubscript = true, isSuperscript = false)
            "sup" -> style.copy(isSuperscript = true, isSubscript = false)
            "small" -> style.copy(fontSizeScale = (style.fontSizeScale * 0.85f).coerceAtLeast(0.70f))
            "big" -> style.copy(fontSizeScale = (style.fontSizeScale * 1.18f).coerceAtMost(1.85f))
            "a" -> {
                val href = element.attrs["href"]?.trim().orEmpty()
                if (href.isNotEmpty() && !href.startsWith("javascript:", ignoreCase = true)) {
                    style.copy(linkUrl = href, isUnderline = true)
                } else {
                    style
                }
            }
            else -> style
        }
        return HtmlCssParser.applyCssToInlineStyle(style, css, element.attrs)
    }

    private fun collectInlineRuns(
        nodes: List<DomNode>,
        inheritedStyle: InlineStyle,
        out: MutableList<StyledRun>,
        excludeImages: Boolean = false
    ) {
        for (node in nodes) {
            when (node) {
                is DomNode.Text -> appendTextRun(out, node.content, inheritedStyle)
                is DomNode.Element -> {
                    when (node.tag) {
                        "br" -> appendBreakRun(out, inheritedStyle)
                        "img" -> if (!excludeImages) {
                            val alt = node.attrs["alt"]?.trim().orEmpty()
                            if (alt.isNotEmpty()) appendTextRun(out, alt, inheritedStyle)
                        }
                        else -> {
                            val css = HtmlCssParser.parseInlineCss(node.attrs["style"])
                            val childStyle = applyTagAndCssStyle(node, css, inheritedStyle)
                            collectInlineRuns(node.children, childStyle, out, excludeImages)
                        }
                    }
                }
            }
        }
    }

    private fun appendTextRun(out: MutableList<StyledRun>, raw: String, style: InlineStyle) {
        if (raw.isEmpty()) return
        val decoded = HtmlCssParser.decodeEntities(raw)
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        // Collapse HTML whitespace sequences (keeping non-breaking spaces intact via entity map -> space)
        val collapsed = decoded.replace(Regex("[ \t\n\u000C]+"), " ")
        if (collapsed.isEmpty()) return

        val last = out.lastOrNull()
        val textToAdd = if (collapsed.startsWith(" ") && (last == null || last.text.endsWith(" ") || last.text.endsWith("\n"))) {
            collapsed.substring(1)
        } else {
            collapsed
        }
        if (textToAdd.isEmpty()) return
        if (last != null && last.style == style) {
            out[out.lastIndex] = last.copy(text = last.text + textToAdd)
        } else {
            out.add(StyledRun(text = textToAdd, style = style))
        }
    }

    private fun appendBreakRun(out: MutableList<StyledRun>, style: InlineStyle) {
        val last = out.lastOrNull()
        if (last != null && last.text.endsWith(" ")) {
            out[out.lastIndex] = last.copy(text = last.text.dropLast(1))
        }
        if (last != null && last.style == style) {
            out[out.lastIndex] = last.copy(text = last.text + "\n")
        } else {
            out.add(StyledRun(text = "\n", style = style))
        }
    }

    private fun finalizeStyledRuns(rawRuns: List<StyledRun>, align: HtmlTextAlign): StyledText {
        if (rawRuns.isEmpty()) return StyledText(emptyList(), align)
        val mutable = rawRuns.toMutableList()
        while (mutable.isNotEmpty()) {
            val trimmedStart = mutable.first().text.trimStart(' ', '\n', '\t')
            if (trimmedStart.isEmpty()) {
                mutable.removeAt(0)
            } else {
                mutable[0] = mutable[0].copy(text = trimmedStart)
                break
            }
        }
        while (mutable.isNotEmpty()) {
            val trimmedEnd = mutable.last().text.trimEnd(' ', '\n', '\t')
            if (trimmedEnd.isEmpty()) {
                mutable.removeAt(mutable.lastIndex)
            } else {
                mutable[mutable.lastIndex] = mutable.last().copy(text = trimmedEnd)
                break
            }
        }
        return StyledText(runs = mutable, align = align)
    }

    private fun extractStyledText(
        nodes: List<DomNode>,
        align: HtmlTextAlign,
        style: InlineStyle,
        excludeImages: Boolean = false
    ): StyledText {
        val runs = mutableListOf<StyledRun>()
        collectInlineRuns(nodes, style, runs, excludeImages)
        return finalizeStyledRuns(runs, align)
    }

    private fun collectPreformattedText(nodes: List<DomNode>): String {
        val sb = StringBuilder()
        fun walk(n: DomNode) {
            when (n) {
                is DomNode.Text -> sb.append(HtmlCssParser.decodeEntities(n.content))
                is DomNode.Element -> {
                    if (n.tag == "br") {
                        sb.append('\n')
                    } else {
                        n.children.forEach(::walk)
                        if (n.tag == "p" || n.tag == "div") sb.append('\n')
                    }
                }
            }
        }
        nodes.forEach(::walk)
        return sb.toString()
    }

    private fun extractListItems(
        listNode: DomNode.Element,
        align: HtmlTextAlign,
        style: InlineStyle,
        nextNesting: Int
    ): List<List<HtmlBlock>> {
        val items = mutableListOf<List<HtmlBlock>>()
        for (child in listNode.children) {
            if (child is DomNode.Element && child.tag == "li") {
                val css = HtmlCssParser.parseInlineCss(child.attrs["style"])
                val liAlign = HtmlCssParser.parseTextAlign(css, child.attrs["align"]) ?: align
                val liStyle = applyTagAndCssStyle(child, css, style)
                val itemBlocks = convertChildrenToBlocks(child.children, liAlign, liStyle, nextNesting)
                if (itemBlocks.isNotEmpty()) items.add(itemBlocks)
            }
        }
        if (items.isEmpty()) {
            val fallback = convertChildrenToBlocks(listNode.children, align, style, nextNesting)
            if (fallback.isNotEmpty()) items.add(fallback)
        }
        return items
    }

    private fun extractDefinitionList(
        dlNode: DomNode.Element,
        align: HtmlTextAlign,
        style: InlineStyle,
        listNesting: Int
    ): List<HtmlDefinitionEntry> {
        val entries = mutableListOf<HtmlDefinitionEntry>()
        var currentTerm: StyledText? = null
        val currentDescs = mutableListOf<HtmlBlock>()

        fun flush() {
            val term = currentTerm
            if (term != null && !term.isBlank) {
                entries.add(HtmlDefinitionEntry(term = term, descriptions = currentDescs.toList()))
            }
            currentTerm = null
            currentDescs.clear()
        }

        for (child in dlNode.children) {
            if (child !is DomNode.Element) continue
            when (child.tag) {
                "dt" -> {
                    flush()
                    val css = HtmlCssParser.parseInlineCss(child.attrs["style"])
                    val dtAlign = HtmlCssParser.parseTextAlign(css, child.attrs["align"]) ?: align
                    currentTerm = extractStyledText(child.children, dtAlign, style.copy(isBold = true))
                }
                "dd" -> {
                    val css = HtmlCssParser.parseInlineCss(child.attrs["style"])
                    val ddAlign = HtmlCssParser.parseTextAlign(css, child.attrs["align"]) ?: align
                    val ddStyle = applyTagAndCssStyle(child, css, style)
                    currentDescs.addAll(convertChildrenToBlocks(child.children, ddAlign, ddStyle, listNesting))
                }
            }
        }
        flush()
        return entries
    }

    private fun extractTableModel(
        tableNode: DomNode.Element,
        inheritedAlign: HtmlTextAlign
    ): HtmlTableModel? {
        val tableCss = HtmlCssParser.parseInlineCss(tableNode.attrs["style"])
        val tableAlign = HtmlCssParser.parseTextAlign(tableCss, tableNode.attrs["align"]) ?: inheritedAlign
        var caption: StyledText? = null
        val rawRows = mutableListOf<Pair<DomNode.Element, Boolean>>()

        fun collectSections(node: DomNode.Element, inThead: Boolean) {
            for (child in node.children) {
                if (child !is DomNode.Element) continue
                when (child.tag) {
                    "caption" -> {
                        if (caption == null) {
                            caption = extractStyledText(
                                child.children,
                                HtmlTextAlign.CENTER,
                                InlineStyle(isBold = true)
                            )
                        }
                    }
                    "thead" -> collectSections(child, true)
                    "tbody", "tfoot" -> collectSections(child, false)
                    "tr" -> rawRows.add(child to inThead)
                }
            }
        }
        collectSections(tableNode, false)
        if (rawRows.isEmpty()) return null

        // Track occupied (row, col) coordinates so rowspan & colspan map to exact grid indices
        val occupied = mutableSetOf<Pair<Int, Int>>()
        val parsedRows = mutableListOf<HtmlTableRow>()
        var maxCols = 0

        rawRows.forEachIndexed { rowIndex, (trElement, inThead) ->
            val trCss = HtmlCssParser.parseInlineCss(trElement.attrs["style"])
            val trAlign = HtmlCssParser.parseTextAlign(trCss, trElement.attrs["align"])
            val trVAlign = HtmlCssParser.parseVerticalAlign(trCss, trElement.attrs["valign"])
            val trBg = HtmlCssParser.parseColor(trCss["background-color"] ?: trElement.attrs["bgcolor"])
                ?.takeIf { (it and 0x00FFFFFFL) != 0x00FFFFFFL }
            val trColor = HtmlCssParser.parseColor(trCss["color"])

            val rowCells = mutableListOf<HtmlTableCell>()
            var colCursor = 0

            val cellElements = trElement.children
                .filterIsInstance<DomNode.Element>()
                .filter { it.tag == "td" || it.tag == "th" }

            for (cellEl in cellElements) {
                while ((rowIndex to colCursor) in occupied) {
                    colCursor++
                }
                val cellCss = HtmlCssParser.parseInlineCss(cellEl.attrs["style"])
                val isHeader = cellEl.tag == "th" || inThead
                val colSpan = (cellEl.attrs["colspan"]?.toIntOrNull() ?: 1).coerceIn(1, 20)
                val rowSpan = (cellEl.attrs["rowspan"]?.toIntOrNull() ?: 1).coerceIn(1, 50)
                val defaultAlign = if (isHeader) HtmlTextAlign.CENTER else HtmlTextAlign.START
                val cellAlign = HtmlCssParser.parseTextAlign(cellCss, cellEl.attrs["align"])
                    ?: trAlign
                    ?: defaultAlign
                val cellVAlign = HtmlCssParser.parseVerticalAlign(cellCss, cellEl.attrs["valign"])
                    ?: trVAlign
                    ?: HtmlVerticalAlign.MIDDLE
                val cellBg = HtmlCssParser.parseColor(cellCss["background-color"] ?: cellEl.attrs["bgcolor"])
                    ?.takeIf { (it and 0x00FFFFFFL) != 0x00FFFFFFL }
                    ?: trBg
                val cellColor = HtmlCssParser.parseColor(cellCss["color"]) ?: trColor

                val baseStyle = HtmlCssParser.applyCssToInlineStyle(
                    InlineStyle(isBold = isHeader, colorArgb = cellColor),
                    cellCss,
                    cellEl.attrs
                )
                val cellBlocks = convertChildrenToBlocks(cellEl.children, cellAlign, baseStyle, 0)

                for (r in rowIndex until rowIndex + rowSpan) {
                    for (c in colCursor until colCursor + colSpan) {
                        occupied.add(r to c)
                    }
                }

                rowCells.add(
                    HtmlTableCell(
                        blocks = cellBlocks,
                        isHeader = isHeader,
                        colIndex = colCursor,
                        rowIndex = rowIndex,
                        colSpan = colSpan,
                        rowSpan = rowSpan,
                        align = cellAlign,
                        verticalAlign = cellVAlign,
                        backgroundColorArgb = cellBg,
                        textColorArgb = cellColor
                    )
                )
                colCursor += colSpan
                if (colCursor > maxCols) maxCols = colCursor
            }

            if (rowCells.isNotEmpty()) {
                parsedRows.add(
                    HtmlTableRow(
                        cells = rowCells,
                        isHeaderSection = inThead || rowCells.all { it.isHeader }
                    )
                )
            }
        }

        if (parsedRows.isEmpty() || maxCols == 0) return null
        return HtmlTableModel(
            caption = caption?.takeIf { !it.isBlank },
            rows = parsedRows,
            columnCount = maxCols,
            align = tableAlign
        )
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

    private fun collectNestedImages(node: DomNode, align: HtmlTextAlign): List<HtmlBlock.Image> {
        val images = mutableListOf<HtmlBlock.Image>()
        fun walk(n: DomNode) {
            if (n is DomNode.Element) {
                if (n.tag == "img") {
                    val src = n.attrs["src"].orEmpty().trim()
                    if (src.isNotBlank() && !src.startsWith("data:", ignoreCase = true)) {
                        images.add(HtmlBlock.Image(url = src, alt = n.attrs["alt"].orEmpty(), align = align))
                    }
                } else {
                    n.children.forEach(::walk)
                }
            }
        }
        walk(node)
        return images
    }
}
