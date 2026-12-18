package com.example.data.html

enum class HtmlTextAlign {
    START,
    CENTER,
    END,
    JUSTIFY
}

enum class HtmlVerticalAlign {
    TOP,
    MIDDLE,
    BOTTOM
}

data class InlineStyle(
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val isStrikethrough: Boolean = false,
    val isMonospace: Boolean = false,
    val isInlineCode: Boolean = false,
    val isSubscript: Boolean = false,
    val isSuperscript: Boolean = false,
    val fontSizeScale: Float = 1f,
    val colorArgb: Long? = null,
    val backgroundColorArgb: Long? = null,
    val linkUrl: String? = null
)

data class StyledRun(
    val text: String,
    val style: InlineStyle
)

data class StyledText(
    val runs: List<StyledRun> = emptyList(),
    val align: HtmlTextAlign = HtmlTextAlign.START
) {
    val isEmpty: Boolean
        get() = runs.isEmpty() || runs.all { it.text.isEmpty() }

    val isBlank: Boolean
        get() = runs.isEmpty() || runs.all { it.text.isBlank() }

    val plainText: String
        get() = buildString {
            runs.forEach { append(it.text) }
        }
}

data class HtmlTableCell(
    val blocks: List<HtmlBlock>,
    val isHeader: Boolean,
    val colIndex: Int,
    val rowIndex: Int,
    val colSpan: Int = 1,
    val rowSpan: Int = 1,
    val align: HtmlTextAlign = if (isHeader) HtmlTextAlign.CENTER else HtmlTextAlign.START,
    val verticalAlign: HtmlVerticalAlign = HtmlVerticalAlign.MIDDLE,
    val backgroundColorArgb: Long? = null,
    val textColorArgb: Long? = null
)

data class HtmlTableRow(
    val cells: List<HtmlTableCell>,
    val isHeaderSection: Boolean = false
)

data class HtmlTableModel(
    val caption: StyledText? = null,
    val rows: List<HtmlTableRow>,
    val columnCount: Int,
    val align: HtmlTextAlign = HtmlTextAlign.START
)

data class HtmlDefinitionEntry(
    val term: StyledText,
    val descriptions: List<HtmlBlock>
)

sealed interface HtmlBlock {
    data class Heading(val level: Int, val content: StyledText) : HtmlBlock
    data class Paragraph(val content: StyledText) : HtmlBlock
    data class Blockquote(
        val blocks: List<HtmlBlock>,
        val align: HtmlTextAlign = HtmlTextAlign.START
    ) : HtmlBlock
    data class CodeBlock(val code: String) : HtmlBlock
    data class BulletList(
        val items: List<List<HtmlBlock>>,
        val listStyle: String = "disc",
        val nestingLevel: Int = 0
    ) : HtmlBlock
    data class OrderedList(
        val items: List<List<HtmlBlock>>,
        val startIndex: Int = 1,
        val nestingLevel: Int = 0
    ) : HtmlBlock
    data class DefinitionList(val entries: List<HtmlDefinitionEntry>) : HtmlBlock
    data class Image(
        val url: String,
        val alt: String = "",
        val caption: StyledText? = null,
        val align: HtmlTextAlign = HtmlTextAlign.CENTER
    ) : HtmlBlock
    data class Table(val table: HtmlTableModel) : HtmlBlock
    data object Divider : HtmlBlock
}
