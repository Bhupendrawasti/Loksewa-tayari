package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.html.HtmlBlock
import com.example.data.html.HtmlCssParser
import com.example.data.html.HtmlDocumentParser
import com.example.data.html.HtmlTableCell
import com.example.data.html.HtmlTableModel
import com.example.data.html.HtmlTextAlign
import com.example.data.html.HtmlVerticalAlign
import com.example.data.html.StyledText
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun RichHtmlReader(
    html: String,
    fontSizeSp: Int,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val blocks = remember(html) { HtmlDocumentParser.parse(html) }

    if (blocks.isEmpty()) {
        Text(
            text = "No article content available.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier
                .fillMaxWidth()
                .testTag("web_html_reader")
        )
        return
    }

    SelectionContainer {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .testTag("web_html_reader"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            blocks.forEach { block ->
                HtmlBlockView(
                    block = block,
                    fontSizeSp = fontSizeSp,
                    onOpenUrl = onOpenUrl
                )
            }
        }
    }
}

@Composable
private fun HtmlBlockView(
    block: HtmlBlock,
    fontSizeSp: Int,
    onOpenUrl: (String) -> Unit
) {
    val isDark = isDarkThemeActive()
    val linkColor = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val accentColor = MaterialTheme.colorScheme.primary
    val inlineCodeBg = MaterialTheme.colorScheme.surfaceVariant

    when (block) {
        is HtmlBlock.Heading -> {
            val headingSizeSp = when (block.level) {
                1 -> (fontSizeSp + 8)
                2 -> (fontSizeSp + 6)
                3 -> (fontSizeSp + 4)
                4 -> (fontSizeSp + 2)
                5 -> (fontSizeSp + 1)
                else -> fontSizeSp
            }
            val headingWeight = when (block.level) {
                1, 2 -> FontWeight.ExtraBold
                3, 4 -> FontWeight.Bold
                else -> FontWeight.SemiBold
            }
            val headingColor = when (block.level) {
                1, 2, 3 -> accentColor
                else -> onSurface
            }
            val annotated = remember(block.content, fontSizeSp, isDark, linkColor, inlineCodeBg) {
                buildStyledAnnotatedString(
                    styledText = block.content,
                    baseFontSizeSp = headingSizeSp.toFloat(),
                    isDark = isDark,
                    linkColor = linkColor,
                    inlineCodeBg = inlineCodeBg,
                    defaultColor = headingColor,
                    onOpenUrl = onOpenUrl
                )
            }
            if (annotated.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (block.level <= 2) 8.dp else 4.dp)
                ) {
                    Text(
                        text = annotated,
                        textAlign = block.content.align.toComposeTextAlign(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = headingSizeSp.sp,
                            lineHeight = (headingSizeSp * 1.35f).sp,
                            fontWeight = headingWeight,
                            color = headingColor
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (block.level == 1) {
                        HorizontalDivider(
                            modifier = Modifier.padding(top = 6.dp),
                            thickness = 2.dp,
                            color = accentColor.copy(alpha = 0.35f)
                        )
                    } else if (block.level == 2) {
                        HorizontalDivider(
                            modifier = Modifier.padding(top = 4.dp),
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }

        is HtmlBlock.Paragraph -> {
            val annotated = remember(block.content, fontSizeSp, isDark, linkColor, inlineCodeBg) {
                buildStyledAnnotatedString(
                    styledText = block.content,
                    baseFontSizeSp = fontSizeSp.toFloat(),
                    isDark = isDark,
                    linkColor = linkColor,
                    inlineCodeBg = inlineCodeBg,
                    defaultColor = onSurface,
                    onOpenUrl = onOpenUrl
                )
            }
            if (annotated.isNotEmpty()) {
                Text(
                    text = annotated,
                    textAlign = block.content.align.toComposeTextAlign(),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.62f).sp,
                        color = onSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        is HtmlBlock.Blockquote -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(accentColor)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        block.blocks.forEach { inner ->
                            HtmlBlockView(
                                block = inner,
                                fontSizeSp = fontSizeSp,
                                onOpenUrl = onOpenUrl
                            )
                        }
                    }
                }
            }
        }

        is HtmlBlock.CodeBlock -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                Text(
                    text = block.code,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = (fontSizeSp - 1).coerceAtLeast(12).sp,
                        lineHeight = ((fontSizeSp - 1).coerceAtLeast(12) * 1.48f).sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        is HtmlBlock.BulletList -> {
            val marker = when (block.listStyle) {
                "circle" -> "◦"
                "square" -> "▪"
                "none" -> ""
                else -> "•"
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                block.items.forEach { itemBlocks ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = if (block.nestingLevel > 0) 12.dp else 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        if (marker.isNotEmpty()) {
                            Text(
                                text = marker,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp * 1.6f).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemBlocks.forEach { inner ->
                                HtmlBlockView(
                                    block = inner,
                                    fontSizeSp = fontSizeSp,
                                    onOpenUrl = onOpenUrl
                                )
                            }
                        }
                    }
                }
            }
        }

        is HtmlBlock.OrderedList -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                block.items.forEachIndexed { index, itemBlocks ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = if (block.nestingLevel > 0) 12.dp else 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "${block.startIndex + index}.",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = fontSizeSp.sp,
                                lineHeight = (fontSizeSp * 1.6f).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor
                            )
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemBlocks.forEach { inner ->
                                HtmlBlockView(
                                    block = inner,
                                    fontSizeSp = fontSizeSp,
                                    onOpenUrl = onOpenUrl
                                )
                            }
                        }
                    }
                }
            }
        }

        is HtmlBlock.DefinitionList -> {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                block.entries.forEach { entry ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val termAnnotated = remember(entry.term, fontSizeSp, isDark, linkColor, inlineCodeBg) {
                            buildStyledAnnotatedString(
                                styledText = entry.term,
                                baseFontSizeSp = fontSizeSp.toFloat(),
                                isDark = isDark,
                                linkColor = linkColor,
                                inlineCodeBg = inlineCodeBg,
                                defaultColor = accentColor,
                                onOpenUrl = onOpenUrl
                            )
                        }
                        Text(
                            text = termAnnotated,
                            textAlign = entry.term.align.toComposeTextAlign(),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = fontSizeSp.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            entry.descriptions.forEach { desc ->
                                HtmlBlockView(
                                    block = desc,
                                    fontSizeSp = fontSizeSp,
                                    onOpenUrl = onOpenUrl
                                )
                            }
                        }
                    }
                }
            }
        }

        is HtmlBlock.Image -> {
            var imgError by remember(block.url) { mutableStateOf(false) }
            if (!imgError) {
                val horizontalAlign = when (block.align) {
                    HtmlTextAlign.START -> Alignment.Start
                    HtmlTextAlign.END -> Alignment.End
                    else -> Alignment.CenterHorizontally
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = horizontalAlign,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AsyncImage(
                        model = block.url,
                        contentDescription = block.alt.ifBlank { "Article image" },
                        contentScale = ContentScale.FillWidth,
                        onError = { imgError = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                    )
                    block.caption?.takeIf { !it.isBlank }?.let { caption ->
                        val captionAnnotated = remember(caption, fontSizeSp, isDark, linkColor, inlineCodeBg) {
                            buildStyledAnnotatedString(
                                styledText = caption,
                                baseFontSizeSp = (fontSizeSp - 2).coerceAtLeast(12).toFloat(),
                                isDark = isDark,
                                linkColor = linkColor,
                                inlineCodeBg = inlineCodeBg,
                                defaultColor = onSurface.copy(alpha = 0.78f),
                                onOpenUrl = onOpenUrl
                            )
                        }
                        Text(
                            text = captionAnnotated,
                            textAlign = caption.align.toComposeTextAlign(),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = (fontSizeSp - 2).coerceAtLeast(12).sp,
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        is HtmlBlock.Table -> {
            HtmlTableView(
                table = block.table,
                fontSizeSp = fontSizeSp,
                onOpenUrl = onOpenUrl
            )
        }

        HtmlBlock.Divider -> {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

private class DrawnCellRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val backgroundColor: Color
)

private class TableGeometryHolder {
    var rects: List<DrawnCellRect> = emptyList()
}

@Composable
private fun HtmlTableView(
    table: HtmlTableModel,
    fontSizeSp: Int,
    onOpenUrl: (String) -> Unit
) {
    val isDark = isDarkThemeActive()
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val headerBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.45f else 0.55f)
    val zebraBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.30f else 0.38f)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val linkColor = MaterialTheme.colorScheme.primary
    val inlineCodeBg = MaterialTheme.colorScheme.surfaceVariant
    val tableFontSizeSp = (fontSizeSp - 1).coerceAtLeast(12)
    val density = LocalDensity.current
    val strokeWidthPx = with(density) { 1.dp.toPx() }
    val minColWidthPx = with(density) { 76.dp.toPx() }.roundToInt()
    val maxSingleColWidthPx = with(density) { 260.dp.toPx() }.roundToInt()

    val flatCells = remember(table) {
        buildList {
            table.rows.forEachIndexed { rIdx, row ->
                row.cells.forEach { cell ->
                    add(Triple(cell, row.isHeaderSection, rIdx))
                }
            }
        }
    }
    val rowCount = table.rows.size
    val colCount = table.columnCount
    val geometry = remember(table) { TableGeometryHolder() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("html_table"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        table.caption?.takeIf { !it.isBlank }?.let { caption ->
            val captionAnnotated = remember(caption, tableFontSizeSp, isDark, linkColor, inlineCodeBg) {
                buildStyledAnnotatedString(
                    styledText = caption,
                    baseFontSizeSp = tableFontSizeSp.toFloat(),
                    isDark = isDark,
                    linkColor = linkColor,
                    inlineCodeBg = inlineCodeBg,
                    defaultColor = onSurface,
                    onOpenUrl = onOpenUrl
                )
            }
            Text(
                text = captionAnnotated,
                textAlign = caption.align.toComposeTextAlign(),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = onSurface
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val containerWidthPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(1)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            ) {
                Layout(
                    modifier = Modifier.drawBehind {
                        geometry.rects.forEach { rect ->
                            if (rect.backgroundColor.alpha > 0f) {
                                drawRect(
                                    color = rect.backgroundColor,
                                    topLeft = Offset(rect.left, rect.top),
                                    size = Size(rect.width, rect.height)
                                )
                            }
                        }
                        geometry.rects.forEach { rect ->
                            drawRect(
                                color = borderColor,
                                topLeft = Offset(rect.left, rect.top),
                                size = Size(rect.width, rect.height),
                                style = Stroke(width = strokeWidthPx)
                            )
                        }
                    },
                    content = {
                        flatCells.forEach { (cell, _, _) ->
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    cell.blocks.forEach { inner ->
                                        HtmlTableCellBlockView(
                                            block = inner,
                                            fontSizeSp = tableFontSizeSp,
                                            cell = cell,
                                            isDark = isDark,
                                            defaultColor = onSurface,
                                            linkColor = linkColor,
                                            inlineCodeBg = inlineCodeBg,
                                            onOpenUrl = onOpenUrl
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { measurables, _ ->
                    if (measurables.isEmpty() || colCount == 0 || rowCount == 0) {
                        geometry.rects = emptyList()
                        return@Layout layout(0, 0) {}
                    }

                    val colWidths = IntArray(colCount) { minColWidthPx }
                    val effectiveMaxColPx = maxOf(
                        maxSingleColWidthPx,
                        (containerWidthPx * 0.72f).roundToInt()
                    )

                    // Pass 1: estimate natural width of every single-column cell
                    measurables.forEachIndexed { index, measurable ->
                        val cell = flatCells[index].first
                        if (cell.colSpan == 1 && cell.colIndex in 0 until colCount) {
                            val intrinsic = runCatching {
                                measurable.maxIntrinsicWidth(Constraints.Infinity)
                            }.getOrElse {
                                estimateCellWidthPx(cell, tableFontSizeSp, density.density)
                            }
                            val clamped = intrinsic.coerceIn(minColWidthPx, effectiveMaxColPx)
                            colWidths[cell.colIndex] = max(colWidths[cell.colIndex], clamped)
                        }
                    }

                    // Ensure spanned cells also fit comfortably
                    measurables.forEachIndexed { index, measurable ->
                        val cell = flatCells[index].first
                        if (cell.colSpan > 1) {
                            val endCol = (cell.colIndex + cell.colSpan).coerceAtMost(colCount)
                            val spanCount = (endCol - cell.colIndex).coerceAtLeast(1)
                            val currentSum = (cell.colIndex until endCol).sumOf { colWidths[it] }
                            val intrinsic = runCatching {
                                measurable.maxIntrinsicWidth(Constraints.Infinity)
                            }.getOrElse {
                                estimateCellWidthPx(cell, tableFontSizeSp, density.density)
                            }.coerceAtMost(effectiveMaxColPx * spanCount)
                            if (intrinsic > currentSum) {
                                val extra = intrinsic - currentSum
                                val perCol = extra / spanCount
                                var rem = extra % spanCount
                                for (c in cell.colIndex until endCol) {
                                    colWidths[c] += perCol + if (rem > 0) 1.also { rem-- } else 0
                                }
                            }
                        }
                    }

                    // If table fits inside card width, expand columns proportionally to fill edge-to-edge
                    val naturalTotal = colWidths.sum()
                    if (naturalTotal < containerWidthPx) {
                        val extraTotal = containerWidthPx - naturalTotal
                        var distributed = 0
                        for (c in 0 until colCount) {
                            val share = if (c == colCount - 1) {
                                extraTotal - distributed
                            } else {
                                (extraTotal.toLong() * colWidths[c] / naturalTotal.coerceAtLeast(1)).toInt()
                            }
                            colWidths[c] += share
                            distributed += share
                        }
                    } else if (colCount <= 2 && naturalTotal > containerWidthPx) {
                        // Keep 2-column tables cleanly fitted inside mobile viewport without awkward horizontal scrolling
                        val scale = containerWidthPx.toFloat() / naturalTotal
                        val minTwoCol = (containerWidthPx * 0.28f).roundToInt().coerceAtLeast(minColWidthPx)
                        var used = 0
                        for (c in 0 until colCount) {
                            val target = if (c == colCount - 1) {
                                (containerWidthPx - used).coerceAtLeast(minTwoCol)
                            } else {
                                (colWidths[c] * scale).roundToInt().coerceIn(minTwoCol, containerWidthPx - minTwoCol)
                            }
                            colWidths[c] = target
                            used += target
                        }
                    }

                    val colOffsets = IntArray(colCount + 1)
                    for (c in 0 until colCount) {
                        colOffsets[c + 1] = colOffsets[c] + colWidths[c]
                    }
                    val totalWidth = colOffsets[colCount]

                    // Pass 2: measure each cell exactly once with its locked final column width
                    val placeables = measurables.mapIndexed { index, measurable ->
                        val cell = flatCells[index].first
                        val startCol = cell.colIndex.coerceIn(0, colCount - 1)
                        val endCol = (startCol + cell.colSpan).coerceAtMost(colCount)
                        val cellWidth = (colOffsets[endCol] - colOffsets[startCol]).coerceAtLeast(1)
                        measurable.measure(Constraints.fixedWidth(cellWidth))
                    }

                    // Compute exact row heights respecting rowSpan
                    val rowHeights = IntArray(rowCount)
                    placeables.forEachIndexed { index, placeable ->
                        val cell = flatCells[index].first
                        if (cell.rowSpan == 1 && cell.rowIndex in 0 until rowCount) {
                            rowHeights[cell.rowIndex] = max(rowHeights[cell.rowIndex], placeable.height)
                        }
                    }
                    placeables.forEachIndexed { index, placeable ->
                        val cell = flatCells[index].first
                        if (cell.rowSpan > 1) {
                            val startRow = cell.rowIndex.coerceIn(0, rowCount - 1)
                            val endRow = (startRow + cell.rowSpan).coerceAtMost(rowCount)
                            val spanCount = (endRow - startRow).coerceAtLeast(1)
                            val currentSum = (startRow until endRow).sumOf { rowHeights[it] }
                            if (placeable.height > currentSum) {
                                val extra = placeable.height - currentSum
                                val perRow = extra / spanCount
                                var rem = extra % spanCount
                                for (r in startRow until endRow) {
                                    rowHeights[r] += perRow + if (rem > 0) 1.also { rem-- } else 0
                                }
                            }
                        }
                    }

                    val rowOffsets = IntArray(rowCount + 1)
                    for (r in 0 until rowCount) {
                        rowOffsets[r + 1] = rowOffsets[r] + rowHeights[r]
                    }
                    val totalHeight = rowOffsets[rowCount]

                    // Precompute cell background & border geometry aligned to grid coordinates
                    var bodyRowCounter = -1
                    val rowIsHeader = table.rows.map { it.isHeaderSection }
                    val rowDataIndex = IntArray(rowCount) { r ->
                        if (rowIsHeader[r]) -1 else (++bodyRowCounter)
                    }

                    geometry.rects = flatCells.map { (cell, _, rIdx) ->
                        val startCol = cell.colIndex.coerceIn(0, colCount - 1)
                        val endCol = (startCol + cell.colSpan).coerceAtMost(colCount)
                        val startRow = cell.rowIndex.coerceIn(0, rowCount - 1)
                        val endRow = (startRow + cell.rowSpan).coerceAtMost(rowCount)

                        val explicitBg = cell.backgroundColorArgb?.let { argb ->
                            adaptBackgroundColor(argb, isDark)
                        }
                        val bgColor = when {
                            explicitBg != null -> explicitBg
                            cell.isHeader || rowIsHeader[rIdx] -> headerBg
                            rowDataIndex[rIdx] % 2 == 1 -> zebraBg
                            else -> Color.Transparent
                        }

                        DrawnCellRect(
                            left = colOffsets[startCol].toFloat(),
                            top = rowOffsets[startRow].toFloat(),
                            width = (colOffsets[endCol] - colOffsets[startCol]).toFloat(),
                            height = (rowOffsets[endRow] - rowOffsets[startRow]).toFloat(),
                            backgroundColor = bgColor
                        )
                    }

                    layout(totalWidth, totalHeight) {
                        placeables.forEachIndexed { index, placeable ->
                            val cell = flatCells[index].first
                            val startCol = cell.colIndex.coerceIn(0, colCount - 1)
                            val startRow = cell.rowIndex.coerceIn(0, rowCount - 1)
                            val endRow = (startRow + cell.rowSpan).coerceAtMost(rowCount)
                            val slotHeight = rowOffsets[endRow] - rowOffsets[startRow]

                            val x = colOffsets[startCol]
                            val y = when (cell.verticalAlign) {
                                HtmlVerticalAlign.TOP -> rowOffsets[startRow]
                                HtmlVerticalAlign.BOTTOM -> rowOffsets[startRow] + (slotHeight - placeable.height)
                                HtmlVerticalAlign.MIDDLE -> rowOffsets[startRow] + (slotHeight - placeable.height) / 2
                            }
                            placeable.placeRelative(x, y)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HtmlTableCellBlockView(
    block: HtmlBlock,
    fontSizeSp: Int,
    cell: HtmlTableCell,
    isDark: Boolean,
    defaultColor: Color,
    linkColor: Color,
    inlineCodeBg: Color,
    onOpenUrl: (String) -> Unit
) {
    when (block) {
        is HtmlBlock.Paragraph -> {
            val cellBgLum = cell.backgroundColorArgb?.let { HtmlCssParser.relativeLuminance(it) }
            val adaptedDefault = if (cellBgLum != null && cellBgLum > 0.72f) {
                Color(0xFF111C2D)
            } else {
                defaultColor
            }
            val annotated = remember(block.content, fontSizeSp, isDark, linkColor, inlineCodeBg, adaptedDefault) {
                buildStyledAnnotatedString(
                    styledText = block.content,
                    baseFontSizeSp = fontSizeSp.toFloat(),
                    isDark = isDark,
                    linkColor = linkColor,
                    inlineCodeBg = inlineCodeBg,
                    defaultColor = adaptedDefault,
                    onOpenUrl = onOpenUrl
                )
            }
            if (annotated.isNotEmpty()) {
                Text(
                    text = annotated,
                    textAlign = block.content.align.toComposeTextAlign(),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.45f).sp,
                        fontWeight = if (cell.isHeader) FontWeight.Bold else FontWeight.Normal,
                        color = adaptedDefault
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        else -> HtmlBlockView(
            block = block,
            fontSizeSp = fontSizeSp,
            onOpenUrl = onOpenUrl
        )
    }
}

private fun estimateCellWidthPx(cell: HtmlTableCell, fontSizeSp: Int, density: Float): Int {
    val maxLineLen = cell.blocks.maxOfOrNull { block ->
        when (block) {
            is HtmlBlock.Paragraph -> block.content.plainText.split('\n').maxOfOrNull { it.length } ?: 0
            is HtmlBlock.Heading -> block.content.plainText.length
            else -> 12
        }
    } ?: 6
    val charPx = fontSizeSp * 0.56f * density
    val paddingPx = 24f * density
    return (maxLineLen * charPx + paddingPx).roundToInt()
}

private fun buildStyledAnnotatedString(
    styledText: StyledText,
    baseFontSizeSp: Float,
    isDark: Boolean,
    linkColor: Color,
    inlineCodeBg: Color,
    defaultColor: Color,
    onOpenUrl: (String) -> Unit
): AnnotatedString {
    if (styledText.isEmpty) return AnnotatedString("")

    return buildAnnotatedString {
        for (run in styledText.runs) {
            val start = length
            append(run.text)
            val end = length
            if (start >= end) continue

            val s = run.style
            val rawBg = s.backgroundColorArgb
            val bgColor = when {
                rawBg != null -> adaptBackgroundColor(rawBg, isDark)
                s.isInlineCode -> inlineCodeBg
                else -> Color.Unspecified
            }

            val bgLum = rawBg?.let { HtmlCssParser.relativeLuminance(it) }
            val textColor = when {
                s.linkUrl != null -> linkColor
                s.colorArgb != null -> adaptForegroundColor(s.colorArgb, isDark, defaultColor, bgLum)
                bgLum != null && bgLum > 0.65f -> Color(0xFF111C2D)
                else -> Color.Unspecified
            }

            val decorations = buildList {
                if (s.isUnderline) add(TextDecoration.Underline)
                if (s.isStrikethrough) add(TextDecoration.LineThrough)
            }
            val textDecoration = when (decorations.size) {
                0 -> TextDecoration.None
                1 -> decorations.first()
                else -> TextDecoration.combine(decorations)
            }

            val fontSize = when {
                s.isSubscript || s.isSuperscript -> (baseFontSizeSp * 0.75f).sp
                s.fontSizeScale != 1f -> (baseFontSizeSp * s.fontSizeScale).coerceIn(10f, 38f).sp
                s.isInlineCode -> (baseFontSizeSp * 0.92f).sp
                else -> androidx.compose.ui.unit.TextUnit.Unspecified
            }

            val spanStyle = SpanStyle(
                color = textColor,
                background = bgColor,
                fontSize = fontSize,
                fontWeight = if (s.isBold) FontWeight.Bold else null,
                fontStyle = if (s.isItalic) FontStyle.Italic else null,
                fontFamily = if (s.isMonospace) FontFamily.Monospace else null,
                textDecoration = textDecoration.takeIf { it != TextDecoration.None },
                baselineShift = when {
                    s.isSubscript -> BaselineShift.Subscript
                    s.isSuperscript -> BaselineShift.Superscript
                    else -> null
                }
            )

            val url = s.linkUrl?.trim().orEmpty()
            if (url.isNotEmpty() && !url.startsWith("#")) {
                addLink(
                    LinkAnnotation.Url(
                        url = url,
                        styles = TextLinkStyles(
                            style = spanStyle.copy(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline
                            )
                        ),
                        linkInteractionListener = { onOpenUrl(url) }
                    ),
                    start = start,
                    end = end
                )
            } else {
                addStyle(spanStyle, start = start, end = end)
            }
        }
    }
}

private fun adaptForegroundColor(
    argb: Long,
    isDark: Boolean,
    defaultColor: Color,
    explicitBgLum: Float?
): Color {
    val raw = Color(argb.toInt())
    if (explicitBgLum != null) return raw
    val lum = HtmlCssParser.relativeLuminance(argb)
    return if (isDark) {
        when {
            lum < 0.14f -> defaultColor
            lum < 0.35f -> lerp(raw, Color.White, 0.45f)
            else -> raw
        }
    } else {
        if (lum > 0.88f) defaultColor else raw
    }
}

private fun adaptBackgroundColor(argb: Long, isDark: Boolean): Color {
    val raw = Color(argb.toInt())
    val lum = HtmlCssParser.relativeLuminance(argb)
    return if (isDark && lum > 0.65f) {
        // Keep bright highlighter colors crisp and readable in dark theme
        raw.copy(alpha = 0.88f)
    } else {
        raw
    }
}

private fun HtmlTextAlign.toComposeTextAlign(): TextAlign = when (this) {
    HtmlTextAlign.START -> TextAlign.Start
    HtmlTextAlign.CENTER -> TextAlign.Center
    HtmlTextAlign.END -> TextAlign.End
    HtmlTextAlign.JUSTIFY -> TextAlign.Justify
}

@Composable
private fun isDarkThemeActive(): Boolean {
    return MaterialTheme.colorScheme.background.luminance() < 0.5f
}
