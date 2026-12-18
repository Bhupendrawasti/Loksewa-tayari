package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.PaginationStateEntity
import com.example.data.model.ContentArticle
import com.example.data.remote.ContentSourceConfig
import com.example.ui.components.ArticleCard
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudyCard
import com.example.ui.components.subjectVisualFor
import com.example.ui.viewmodel.MainViewModel
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectsScreen(
    viewModel: MainViewModel,
    onSelectSubject: (String) -> Unit
) {
    val subjects by viewModel.objectiveSubjects.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Column {
                        Text(
                            text = "Objective Notes",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${subjects.size} official Blogger subject feeds",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(subjects, key = { it.subjectId }) { subject ->
                val visual = subjectVisualFor(subject.subjectId)
                StudyCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subject_card_${subject.subjectId}"),
                    onClick = { onSelectSubject(subject.subjectId) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(visual.pastelContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = visual.icon,
                                contentDescription = subject.englishTitle,
                                tint = visual.tintColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        if (subject.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = subject.bloggerLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subject.englishTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CategoryBadge(
                        text = "${subject.cachedCount} Notes",
                        containerColor = visual.pastelContainer,
                        contentColor = visual.tintColor
                    )
                    if (!subject.errorMessage.isNullOrBlank() && subject.cachedCount == 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap to retry sync",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectDetailScreen(
    subjectId: String,
    viewModel: MainViewModel,
    onOpenArticle: (String) -> Unit,
    onBack: () -> Unit
) {
    val spec = remember(subjectId) { ContentSourceConfig.objectiveSubjectById(subjectId) }
    val articles by viewModel.observeObjectiveSubjectArticles(subjectId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val pagination by viewModel.observeObjectiveSubjectPagination(subjectId)
        .collectAsStateWithLifecycle(initialValue = null)

    LaunchedEffect(subjectId) {
        if (articles.isEmpty() && pagination?.isSyncing != true) {
            viewModel.refreshObjectiveSubject(subjectId)
        }
    }

    PaginatedArticleFeedScaffold(
        title = spec?.bloggerLabel ?: subjectId,
        subtitle = spec?.englishTitle,
        articles = articles,
        pagination = pagination,
        onRefresh = { viewModel.refreshObjectiveSubject(subjectId) },
        onLoadMore = { viewModel.loadNextObjectivePage(subjectId) },
        onOpenArticle = onOpenArticle,
        onBack = onBack
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceFeedScreen(
    sourceId: String,
    title: String,
    viewModel: MainViewModel,
    onOpenArticle: (String) -> Unit,
    onBack: () -> Unit
) {
    val articles by viewModel.observeSourceArticles(sourceId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val pagination by viewModel.observeSourcePagination(sourceId)
        .collectAsStateWithLifecycle(initialValue = null)

    LaunchedEffect(sourceId) {
        if (articles.isEmpty() && pagination?.isSyncing != true) {
            viewModel.refreshSourceFeed(sourceId)
        }
    }

    PaginatedArticleFeedScaffold(
        title = title,
        subtitle = "${articles.size} cached articles",
        articles = articles,
        pagination = pagination,
        onRefresh = { viewModel.refreshSourceFeed(sourceId) },
        onLoadMore = { viewModel.loadNextSourcePage(sourceId) },
        onOpenArticle = onOpenArticle,
        onBack = onBack
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaginatedArticleFeedScaffold(
    title: String,
    subtitle: String?,
    articles: List<ContentArticle>,
    pagination: PaginationStateEntity?,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenArticle: (String) -> Unit,
    onBack: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val filtered = remember(articles, query) {
        if (query.isBlank()) articles
        else articles.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.description.contains(query, ignoreCase = true) ||
                it.keywords.contains(query, ignoreCase = true) ||
                it.categoryLabel.contains(query, ignoreCase = true)
        }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val totalItems = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            query.isBlank() &&
                totalItems > 0 &&
                lastVisible >= totalItems - 2 &&
                pagination?.hasMore == true &&
                pagination.isSyncing == false
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            onLoadMore()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("feed_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        enabled = pagination?.isSyncing != true,
                        modifier = Modifier.testTag("feed_refresh_button")
                    ) {
                        if (pagination?.isSyncing == true) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Refresh feed"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (pagination?.isSyncing == true) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("feed_search_input"),
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )

            if (!pagination?.errorMessage.isNullOrBlank()) {
                StudyCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Could not refresh feed. Check your connection and retry.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = onRefresh) {
                            Text("Retry")
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        title = if (pagination?.isSyncing == true) {
                            "Loading Articles…"
                        } else if (query.isNotBlank()) {
                            "No Matching Results"
                        } else {
                            "No Published Posts Available"
                        },
                        subtitle = if (pagination?.isSyncing == true) {
                            "Fetching posts from official Blogger feed..."
                        } else if (query.isNotBlank()) {
                            "Try another keyword or clear your search filter."
                        } else {
                            val updatedNote = if ((pagination?.lastFetchedAt ?: 0L) > 0L) {
                                "Last checked ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(pagination!!.lastFetchedAt))}. This feed currently has 0 published posts."
                            } else {
                                "Tap Refresh to fetch articles from this feed."
                            }
                            updatedNote
                        },
                        action = if (pagination?.isSyncing != true && query.isBlank()) {
                            {
                                Button(onClick = onRefresh) {
                                    Text("Refresh Feed")
                                }
                            }
                        } else null
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { article ->
                        ArticleCard(
                            article = article,
                            onClick = { onOpenArticle(article.id) }
                        )
                    }
                    if (query.isBlank() && pagination?.hasMore == true) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                OutlinedButton(
                                    onClick = onLoadMore,
                                    enabled = pagination.isSyncing != true
                                ) {
                                    Text(if (pagination.isSyncing) "Loading more…" else "Load More Posts")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
