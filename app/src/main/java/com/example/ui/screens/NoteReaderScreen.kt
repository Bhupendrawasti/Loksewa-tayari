package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.text.Spanned
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.SubscriptSpan
import android.text.style.SuperscriptSpan
import android.text.style.TypefaceSpan
import android.text.style.URLSpan
import android.text.style.UnderlineSpan
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.text.HtmlCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.html.ContentHtmlProcessor
import com.example.data.html.HtmlBlock
import com.example.data.html.HtmlDocumentParser
import com.example.data.html.TableRow
import com.example.data.model.ArticleAttachment
import com.example.data.model.ArticleContentType
import com.example.data.remote.ContentSourceId
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudyCard
import com.example.ui.viewmodel.ReaderContentState
import com.example.ui.viewmodel.ReaderViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteReaderScreen(
    viewModel: ReaderViewModel,
    onBack: () -> Unit
) {
    val contentState by viewModel.contentState.collectAsStateWithLifecycle()
    val isBookmarked by viewModel.isBookmarked.collectAsStateWithLifecycle()
    val fontSize by viewModel.fontSize.collectAsStateWithLifecycle()
    val attachments by viewModel.attachments.collectAsStateWithLifecycle()
    val downloadingId by viewModel.downloadingAttachmentId.collectAsStateWithLifecycle()
    val attachmentMsg by viewModel.attachmentMessage.collectAsStateWithLifecycle()

    val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(attachmentMsg) {
        val msg = attachmentMsg
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearAttachmentMessage()
        }
    }

    val loadedArticle = (contentState as? ReaderContentState.Loaded)?.article
    val titleText = loadedArticle?.title ?: "Reader"

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("reader_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    if (loadedArticle != null) {
                        IconButton(
                            onClick = { viewModel.toggleBookmark() },
                            modifier = Modifier.testTag("reader_bookmark_button")
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) {
                                    Icons.Default.Bookmark
                                } else {
                                    Icons.Default.BookmarkBorder
                                },
                                contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark article",
                                tint = if (isBookmarked) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        IconButton(
                            onClick = {
                                val shareBody = buildString {
                                    append(loadedArticle.title)
                                    append("\n\n")
                                    append(loadedArticle.plainTextContent.take(50_000))
                                }
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, loadedArticle.title)
                                    putExtra(Intent.EXTRA_TEXT, shareBody)
                                }
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(
                                            intent,
                                            context.getString(R.string.share_note)
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.testTag("reader_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = stringResource(R.string.share_note)
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Font Size",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { viewModel.adjustFontSize(-2) },
                            enabled = fontSize > 12,
                            modifier = Modifier.testTag("reader_font_decrease")
                        ) {
                            Text("A-")
                        }
                        TextButton(
                            onClick = { viewModel.resetFontSize() },
                            modifier = Modifier.testTag("reader_font_reset")
                        ) {
                            Text("${fontSize}sp", fontWeight = FontWeight.Bold)
                        }
                        FilledTonalButton(
                            onClick = { viewModel.adjustFontSize(2) },
                            enabled = fontSize < 32,
                            modifier = Modifier.testTag("reader_font_increase")
                        ) {
                            Text("A+")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        when (val state = contentState) {
            ReaderContentState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            ReaderContentState.NotFound -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp)
                ) {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        title = "Article Not Found",
                        subtitle = "This cached article is unavailable."
                    )
                }
            }

            is ReaderContentState.Loaded -> {
                val article = state.article
                val sourceLabel = remember(article.sourceId) {
                    ContentSourceId.entries.firstOrNull { it.id == article.sourceId }?.displayName
                        ?: article.sourceId
                }
                val bodyHtml = remember(article.id, article.htmlContent, article.featuredImage) {
                    ContentHtmlProcessor.stripHeaderImageIfPresent(
                        html = article.htmlContent,
                        featuredImageUrl = article.featuredImage
                    )
                }
                var headerImageError by remember(article.id, article.featuredImage) {
                    mutableStateOf(false)
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(scrollState)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    StudyCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f, fill = false),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CategoryBadge(text = article.categoryLabel)
                                CategoryBadge(
                                    text = sourceLabel,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            if (article.contentType == ArticleContentType.CURRENT_AFFAIRS) {
                                val displayDate = article.lastUpdatedDate.ifBlank { article.publishedDate }
                                if (displayDate.isNotBlank()) {
                                    Text(
                                        text = displayDate,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (article.examYear.isNotBlank() || article.examLevel.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (article.examLevel.isNotBlank()) {
                                    CategoryBadge(
                                        text = "Level: ${article.examLevel}",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                if (article.examYear.isNotBlank()) {
                                    CategoryBadge(
                                        text = "Year: ${article.examYear}",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = article.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (article.featuredImage.isNotBlank() && !headerImageError) {
                            Spacer(modifier = Modifier.height(12.dp))
                            AsyncImage(
                                model = article.featuredImage,
                                contentDescription = article.title,
                                contentScale = ContentScale.Crop,
                                onError = { headerImageError = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                    }

                    if (attachments.isNotEmpty()) {
                        StudyCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Attachments & PDFs",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            attachments.forEach { att ->
                                AttachmentRow(
                                    attachment = att,
                                    isDownloading = downloadingId == att.id,
                                    onDownload = { viewModel.downloadAttachment(att) },
                                    onOpen = { openAttachment(context, att) }
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }

                    StudyCard(modifier = Modifier.fillMaxWidth()) {
                        WebHtmlReader(
                            html = bodyHtml,
                            fontSizeSp = fontSize,
                            onOpenUrl = { targetUrl ->
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
                                    )
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun AttachmentRow(
    attachment: ArticleAttachment,
    isDownloading: Boolean,
    onDownload: () -> Unit,
    onOpen: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.PictureAsPdf,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (attachment.isDownloaded) "Saved offline" else "Remote PDF / Document",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isDownloading) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                if (!attachment.isDownloaded) {
                    IconButton(onClick = onDownload) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Download for offline use"
                        )
                    }
                }
                TextButton(onClick = onOpen) {
                    Text("Open")
                }
            }
        }
    }
}

private fun openAttachment(context: Context, attachment: ArticleAttachment) {
    runCatching {
        val localFile = attachment.localFilePath.takeIf { it.isNotBlank() }?.let(::File)
        val uri: Uri = if (attachment.isDownloaded && localFile != null && localFile.exists()) {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                localFile
            )
        } else {
            Uri.parse(attachment.remoteUrl)
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, attachment.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, attachment.title))
    }
}

@Composable
private fun WebHtmlReader(
    html: String,
    fontSizeSp: Int,
    onOpenUrl: (String) -> Unit
) {
    val blocks = remember(html) { HtmlDocumentParser.parse(html) }

    if (blocks.isEmpty()) {
        Text(
            text = "No article content available.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("web_html_reader")
        )
        return
    }

    SelectionContainer {
        Column(
            modifier = Modifier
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
    val linkColor = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val accentColor = MaterialTheme.colorScheme.primary

    when (block) {
        is HtmlBlock.Heading -> {
            val headingSize = when (block.level) {
                1 -> (fontSizeSp + 7).sp
                2 -> (fontSizeSp + 5).sp
                3 -> (fontSizeSp + 3).sp
                else -> (fontSizeSp + 1).sp
            }
            val annotated = remember(block.html, linkColor) {
                htmlInlineToAnnotatedString(block.html, linkColor, onOpenUrl)
            }
            if (annotated.isNotEmpty()) {
                Text(
                    text = annotated,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = headingSize,
                        lineHeight = (headingSize.value * 1.35f).sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    ),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        is HtmlBlock.Paragraph -> {
            val annotated = remember(block.html, linkColor) {
                htmlInlineToAnnotatedString(block.html, linkColor, onOpenUrl)
            }
            if (annotated.isNotEmpty()) {
                Text(
                    text = annotated,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.62f).sp,
                        color = onSurface
                    )
                )
            }
        }

        is HtmlBlock.Blockquote -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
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
                        lineHeight = ((fontSizeSp - 1).coerceAtLeast(12) * 1.45f).sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        is HtmlBlock.BulletList -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                block.items.forEach { itemBlocks ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = fontSizeSp.sp,
                                lineHeight = (fontSizeSp * 1.55f).sp,
                                fontWeight = FontWeight.Bold,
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

        is HtmlBlock.OrderedList -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                block.items.forEachIndexed { index, itemBlocks ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "${index + 1}.",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = fontSizeSp.sp,
                                lineHeight = (fontSizeSp * 1.55f).sp,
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

        is HtmlBlock.Image -> {
            var imgError by remember(block.url) { mutableStateOf(false) }
            if (!imgError) {
                AsyncImage(
                    model = block.url,
                    contentDescription = block.alt.ifBlank { "Article image" },
                    contentScale = ContentScale.FillWidth,
                    onError = { imgError = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                )
            }
        }

        is HtmlBlock.Table -> {
            HtmlTableView(
                rows = block.rows,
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

@Composable
private fun HtmlTableView(
    rows: List<TableRow>,
    fontSizeSp: Int,
    onOpenUrl: (String) -> Unit
) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val headerBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    val linkColor = MaterialTheme.colorScheme.primary
    val tableFontSize = (fontSizeSp - 1).coerceAtLeast(12)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
    ) {
        Column {
            rows.forEachIndexed { rowIndex, row ->
                val isHeaderRow = row.cells.any { it.isHeader } || rowIndex == 0
                Row(
                    modifier = Modifier
                        .background(if (isHeaderRow) headerBg else Color.Transparent)
                        .height(IntrinsicSize.Min)
                ) {
                    row.cells.forEach { cell ->
                        val cellAnnotated = remember(cell.html, linkColor) {
                            htmlInlineToAnnotatedString(cell.html, linkColor, onOpenUrl)
                        }
                        Box(
                            modifier = Modifier
                                .widthIn(min = 96.dp, max = 220.dp)
                                .fillMaxHeight()
                                .border(0.5.dp, borderColor)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = cellAnnotated,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = tableFontSize.sp,
                                    lineHeight = (tableFontSize * 1.4f).sp,
                                    fontWeight = if (cell.isHeader || isHeaderRow) {
                                        FontWeight.SemiBold
                                    } else {
                                        FontWeight.Normal
                                    },
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun htmlInlineToAnnotatedString(
    html: String,
    linkColor: Color,
    onOpenUrl: (String) -> Unit
): AnnotatedString {
    val spanned: Spanned = HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT)
    val raw = spanned.toString().replace('\u00A0', ' ')
    val firstNonWs = raw.indexOfFirst { !it.isWhitespace() }
    if (firstNonWs < 0) return AnnotatedString("")
    val lastNonWs = raw.indexOfLast { !it.isWhitespace() }
    val text = raw.substring(firstNonWs, lastNonWs + 1)
    val len = text.length

    return buildAnnotatedString {
        append(text)
        spanned.getSpans(0, spanned.length, Any::class.java).forEach { span ->
            val start = (spanned.getSpanStart(span) - firstNonWs).coerceIn(0, len)
            val end = (spanned.getSpanEnd(span) - firstNonWs).coerceIn(0, len)
            if (start >= end) return@forEach
            when (span) {
                is StyleSpan -> when (span.style) {
                    Typeface.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, end)
                    Typeface.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, end)
                    Typeface.BOLD_ITALIC -> addStyle(
                        SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic),
                        start,
                        end
                    )
                }
                is UnderlineSpan -> addStyle(
                    SpanStyle(textDecoration = TextDecoration.Underline),
                    start,
                    end
                )
                is StrikethroughSpan -> addStyle(
                    SpanStyle(textDecoration = TextDecoration.LineThrough),
                    start,
                    end
                )
                is TypefaceSpan -> if (span.family == "monospace") {
                    addStyle(SpanStyle(fontFamily = FontFamily.Monospace), start, end)
                }
                is SubscriptSpan -> addStyle(
                    SpanStyle(baselineShift = BaselineShift.Subscript),
                    start,
                    end
                )
                is SuperscriptSpan -> addStyle(
                    SpanStyle(baselineShift = BaselineShift.Superscript),
                    start,
                    end
                )
                is URLSpan -> {
                    val url = span.url.orEmpty().trim()
                    if (url.isNotEmpty() && !url.startsWith("#")) {
                        addLink(
                            LinkAnnotation.Url(
                                url = url,
                                styles = TextLinkStyles(
                                    style = SpanStyle(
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
                        addStyle(
                            SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                            start,
                            end
                        )
                    }
                }
            }
        }
    }
}
