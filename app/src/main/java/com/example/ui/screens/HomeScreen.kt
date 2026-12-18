package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.HistoryEntity
import com.example.data.model.SubjectFeedSnapshot
import com.example.data.remote.ContentSourceId
import com.example.ui.components.ArticleCard
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudyCard
import com.example.ui.components.subjectVisualFor
import com.example.ui.viewmodel.MainViewModel

private data class QuickActionItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val containerColor: Color,
    val iconTint: Color,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onOpenArticle: (String) -> Unit,
    onOpenSubjects: () -> Unit,
    onOpenSubjectDetail: (String) -> Unit,
    onOpenSourceFeed: (sourceId: String, title: String) -> Unit,
    onOpenQuiz: () -> Unit,
    onOpenAffairs: () -> Unit,
    onOpenRiddles: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val allArticles by viewModel.allArticles.collectAsStateWithLifecycle()
    val objectiveSubjects by viewModel.objectiveSubjects.collectAsStateWithLifecycle()
    val history by viewModel.recentHistory.collectAsStateWithLifecycle()
    val syncProgress by viewModel.syncProgress.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val quickActions = remember(
        onOpenSubjects, onOpenSourceFeed, onOpenQuiz, onOpenAffairs, onOpenRiddles
    ) {
        listOf(
            QuickActionItem(
                id = "objective_notes",
                title = "Objective Notes",
                subtitle = "१० विषयगत नोट्स",
                icon = Icons.Default.Category,
                containerColor = Color(0xFFE3F2FD),
                iconTint = Color(0xFF1565C0),
                onClick = onOpenSubjects
            ),
            QuickActionItem(
                id = "iq_notes",
                title = "IQ Notes",
                subtitle = "बौद्धिक परीक्षण",
                icon = Icons.Default.Psychology,
                containerColor = Color(0xFFEDE7F6),
                iconTint = Color(0xFF512DA8),
                onClick = { onOpenSourceFeed(ContentSourceId.IQ_NOTES.id, "IQ Notes") }
            ),
            QuickActionItem(
                id = "current_affairs",
                title = "Current Affairs",
                subtitle = "समसामयिक घटना",
                icon = Icons.Default.Public,
                containerColor = Color(0xFFE0F7FA),
                iconTint = Color(0xFF00838F),
                onClick = onOpenAffairs
            ),
            QuickActionItem(
                id = "gorkhapatra_digest",
                title = "Gorkhapatra Digest",
                subtitle = "गोरखापत्र ज्ञानसागर",
                icon = Icons.Default.Newspaper,
                containerColor = Color(0xFFF3E5F5),
                iconTint = Color(0xFF7B1FA2),
                onClick = {
                    onOpenSourceFeed(ContentSourceId.GORKHAPATRA_DIGEST.id, "Gorkhapatra Digest")
                }
            ),
            QuickActionItem(
                id = "old_questions",
                title = "Old Questions",
                subtitle = "विगतका प्रश्नपत्र",
                icon = Icons.Default.Description,
                containerColor = Color(0xFFFFEBEE),
                iconTint = Color(0xFFC62828),
                onClick = {
                    onOpenSourceFeed(ContentSourceId.OLD_QUESTION_PAPERS.id, "Old Question Papers")
                }
            ),
            QuickActionItem(
                id = "subjective_notes",
                title = "Subjective Notes",
                subtitle = "विषयगत उत्तर लेखन",
                icon = Icons.Default.EditNote,
                containerColor = Color(0xFFE8EAF6),
                iconTint = Color(0xFF283593),
                onClick = {
                    onOpenSourceFeed(ContentSourceId.SUBJECTIVE_NOTES.id, "Subjective Notes")
                }
            ),
            QuickActionItem(
                id = "mcq_practice",
                title = "MCQ Practice",
                subtitle = "अभ्यास प्रश्नोत्तर",
                icon = Icons.Default.Quiz,
                containerColor = Color(0xFFE8F5E9),
                iconTint = Color(0xFF2E7D32),
                onClick = onOpenQuiz
            ),
            QuickActionItem(
                id = "gaukhane_katha",
                title = "Gaukhane Katha",
                subtitle = "गाउँखाने कथा",
                icon = Icons.Default.Lightbulb,
                containerColor = Color(0xFFFFF3E0),
                iconTint = Color(0xFFE65100),
                onClick = onOpenRiddles
            )
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.home_greeting),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("home_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search notes"
                        )
                    }
                    IconButton(
                        onClick = { viewModel.triggerSyncAll() },
                        enabled = !syncProgress.isSyncing,
                        modifier = Modifier.testTag("home_sync_button")
                    ) {
                        if (syncProgress.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Sync all sources"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (syncProgress.isSyncing) {
                item {
                    StudyCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Syncing: ${syncProgress.currentSourceName ?: "Preparing..."}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            } else if (syncProgress.failedSources.isNotEmpty()) {
                item {
                    StudyCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Partial Sync Warning",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Unavailable: ${syncProgress.failedSources.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                            TextButton(onClick = { viewModel.retryFailedSources() }) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            item {
                HeroBannerCard(onStartStudying = onOpenSubjects)
            }

            item {
                Text(
                    text = stringResource(R.string.quick_access),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            items(quickActions.chunked(2)) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { action ->
                        QuickAccessCard(
                            item = action,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            if (objectiveSubjects.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.tab_subjects),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            onClick = onOpenSubjects,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.testTag("home_see_all_subjects")
                        ) {
                            Text(
                                text = "All 10",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(objectiveSubjects, key = { it.subjectId }) { snap ->
                            HorizontalSubjectChip(
                                snapshot = snap,
                                onClick = { onOpenSubjectDetail(snap.subjectId) }
                            )
                        }
                    }
                }
            }

            if (history.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.recently_viewed),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(history, key = { it.contentId }) { item ->
                            RecentHistoryCard(
                                item = item,
                                onClick = { onOpenArticle(item.contentId) }
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.featured_notes),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            if (allArticles.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.CloudOff,
                        title = if (syncProgress.isSyncing) "Downloading Official Content…" else "No Cached Articles Yet",
                        subtitle = if (syncProgress.isSyncing) {
                            "Fetching study notes from your official Hamro Loksewa feeds."
                        } else {
                            "Tap Sync Now to download study notes, current affairs, and past papers."
                        },
                        action = if (!syncProgress.isSyncing) {
                            {
                                Button(onClick = { viewModel.triggerSyncAll() }) {
                                    Text(stringResource(R.string.sync_now))
                                }
                            }
                        } else null
                    )
                }
            } else {
                items(allArticles.take(10), key = { it.id }) { article ->
                    ArticleCard(
                        article = article,
                        onClick = { onOpenArticle(article.id) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun HeroBannerCard(onStartStudying: () -> Unit) {
    Surface(
        onClick = onStartStudying,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(188.dp)
            .testTag("hero_banner_card")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_banner),
                contentDescription = stringResource(R.string.home_hero_title),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xE60B2F5E),
                                Color(0xB31565C0),
                                Color(0x331565C0)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFFB300)
                ) {
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF261800),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Column(modifier = Modifier.fillMaxWidth(0.84f)) {
                    Text(
                        text = stringResource(R.string.home_hero_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.home_hero_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFE3F2FD),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickAccessCard(
    item: QuickActionItem,
    modifier: Modifier = Modifier
) {
    StudyCard(
        modifier = modifier.testTag("quick_access_${item.id}"),
        onClick = item.onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(item.containerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.title,
                    tint = item.iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HorizontalSubjectChip(
    snapshot: SubjectFeedSnapshot,
    onClick: () -> Unit
) {
    val visual = subjectVisualFor(snapshot.subjectId)
    StudyCard(
        modifier = Modifier
            .width(188.dp)
            .testTag("home_subject_${snapshot.subjectId}"),
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(visual.pastelContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = snapshot.bloggerLabel,
                    tint = visual.tintColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = snapshot.bloggerLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${snapshot.cachedCount} cached",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RecentHistoryCard(
    item: HistoryEntity,
    onClick: () -> Unit
) {
    StudyCard(
        modifier = Modifier
            .width(220.dp)
            .testTag("history_card_${item.contentId}"),
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            CategoryBadge(text = item.category)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
