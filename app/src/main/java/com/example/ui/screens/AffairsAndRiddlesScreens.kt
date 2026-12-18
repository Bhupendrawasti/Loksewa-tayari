package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.GaukhaneKathaEntity
import com.example.data.model.ContentArticle
import com.example.data.remote.ContentSourceId
import com.example.ui.components.ArticleCard
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudyCard
import com.example.ui.viewmodel.GaukhaneKathaViewModel
import com.example.ui.viewmodel.GaukhaneViewMode
import com.example.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AffairsScreen(
    viewModel: MainViewModel,
    onOpenArticle: (String) -> Unit,
    onBack: () -> Unit
) {
    val affairs by viewModel.currentAffairs.collectAsStateWithLifecycle()
    val pagination by viewModel.observeSourcePagination(ContentSourceId.CURRENT_AFFAIRS.id)
        .collectAsStateWithLifecycle(initialValue = null)
    var query by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        if (affairs.isEmpty() && pagination?.isSyncing != true) {
            viewModel.refreshSourceFeed(ContentSourceId.CURRENT_AFFAIRS.id)
        }
    }

    val filtered = remember(affairs, query) {
        if (query.isBlank()) affairs
        else affairs.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.description.contains(query, ignoreCase = true) ||
                it.categoryLabel.contains(query, ignoreCase = true) ||
                it.keywords.contains(query, ignoreCase = true)
        }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            query.isBlank() &&
                total > 0 &&
                last >= total - 2 &&
                pagination?.hasMore == true &&
                pagination?.isSyncing != true
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            viewModel.loadNextSourcePage(ContentSourceId.CURRENT_AFFAIRS.id)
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
                        modifier = Modifier.testTag("affairs_back_button")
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
                            text = "Current Affairs",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${affairs.size} cached articles",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.refreshSourceFeed(ContentSourceId.CURRENT_AFFAIRS.id) },
                        enabled = pagination?.isSyncing != true,
                        modifier = Modifier.testTag("affairs_refresh_button")
                    ) {
                        if (pagination?.isSyncing == true) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Refresh current affairs"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (pagination?.isSyncing == true) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            if (affairs.isNotEmpty()) {
                item {
                    AffairsHighlightPager(
                        items = affairs.take(5),
                        onOpenArticle = onOpenArticle
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("affairs_search_input"),
                    placeholder = { Text("Search current affairs…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.testTag("affairs_search_clear")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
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
            }

            if (!pagination?.errorMessage.isNullOrBlank()) {
                item {
                    StudyCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Could not refresh articles. Check your connection and retry.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { viewModel.refreshSourceFeed(ContentSourceId.CURRENT_AFFAIRS.id) }
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Public,
                        title = if (pagination?.isSyncing == true) {
                            "Loading Current Affairs…"
                        } else {
                            "No Current Affairs Cached"
                        },
                        subtitle = if (query.isNotBlank()) {
                            "Clear your search filter to see cached articles."
                        } else {
                            "Tap Refresh to sync articles from Current Affairs."
                        },
                        action = if (query.isBlank() && pagination?.isSyncing != true) {
                            {
                                Button(
                                    onClick = { viewModel.refreshSourceFeed(ContentSourceId.CURRENT_AFFAIRS.id) }
                                ) {
                                    Text("Refresh")
                                }
                            }
                        } else null
                    )
                }
            } else {
                items(filtered, key = { it.id }) { affair ->
                    ArticleCard(
                        article = affair,
                        onClick = { onOpenArticle(affair.id) }
                    )
                }
                if (query.isBlank() && pagination?.hasMore == true) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.loadNextSourcePage(ContentSourceId.CURRENT_AFFAIRS.id) }
                            ) {
                                Text("Load More Articles")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AffairsHighlightPager(
    items: List<ContentArticle>,
    onOpenArticle: (String) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .testTag("affairs_image_slider")
        ) { page ->
            val item = items[page]
            Surface(
                onClick = { onOpenArticle(item.id) },
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (item.featuredImage.isNotBlank()) {
                        AsyncImage(
                            model = item.featuredImage,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.img_affairs_banner),
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x330B2545), Color(0xE60B2545))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFFFB300)
                        ) {
                            Text(
                                text = item.categoryLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF261800),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Column {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.publishedDate.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = item.publishedDate,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD6E4FF)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (items.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(items.size) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (active) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiddlesScreen(
    viewModel: GaukhaneKathaViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.syncIfEmpty()
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("riddles_back_button")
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
                            text = "गाउँखाने कथा",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${state.totalCachedCount} cached offline",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val nextMode = if (state.viewMode == GaukhaneViewMode.SINGLE_CARD) {
                                GaukhaneViewMode.SCROLL_LIST
                            } else {
                                GaukhaneViewMode.SINGLE_CARD
                            }
                            viewModel.setViewMode(nextMode)
                        },
                        modifier = Modifier.testTag("riddles_mode_toggle")
                    ) {
                        Icon(
                            imageVector = if (state.viewMode == GaukhaneViewMode.SINGLE_CARD) {
                                Icons.AutoMirrored.Filled.ViewList
                            } else {
                                Icons.Default.Style
                            },
                            contentDescription = "Toggle single card or list view"
                        )
                    }
                    IconButton(
                        onClick = {
                            viewModel.setViewMode(GaukhaneViewMode.SINGLE_CARD)
                            viewModel.pickRandomQuestion()
                        },
                        enabled = state.items.isNotEmpty(),
                        modifier = Modifier.testTag("riddles_random_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = "Pick random riddle"
                        )
                    }
                    IconButton(
                        onClick = { viewModel.refresh() },
                        enabled = !state.isSyncing,
                        modifier = Modifier.testTag("riddles_refresh_button")
                    ) {
                        if (state.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Refresh Gaukhane Katha"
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
            if (state.isSyncing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::updateSearchQuery,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("riddles_search_input"),
                    placeholder = { Text("प्रश्न वा उत्तर खोज्नुहोस् (Search)…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.updateSearchQuery("") },
                                modifier = Modifier.testTag("riddles_search_clear")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !state.onlyBookmarked,
                        onClick = { viewModel.setOnlyBookmarked(false) },
                        label = { Text("All (${state.totalCachedCount})") }
                    )
                    FilterChip(
                        selected = state.onlyBookmarked,
                        onClick = { viewModel.setOnlyBookmarked(true) },
                        label = { Text("Saved (${state.bookmarkedCount})") }
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    FilterChip(
                        selected = state.viewMode == GaukhaneViewMode.SINGLE_CARD,
                        onClick = {
                            viewModel.setViewMode(
                                if (state.viewMode == GaukhaneViewMode.SINGLE_CARD) {
                                    GaukhaneViewMode.SCROLL_LIST
                                } else {
                                    GaukhaneViewMode.SINGLE_CARD
                                }
                            )
                        },
                        label = {
                            Text(if (state.viewMode == GaukhaneViewMode.SINGLE_CARD) "Card" else "List")
                        }
                    )
                }
            }

            if (state.items.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Default.Lightbulb,
                        title = if (state.isSyncing) "Loading Gaukhane Katha…" else "No Riddles Found",
                        subtitle = if (state.onlyBookmarked) {
                            "Bookmark any Gaukhane Katha to access it quickly here."
                        } else if (state.searchQuery.isNotBlank()) {
                            "Try a different Nepali or English keyword."
                        } else {
                            "Tap Refresh to fetch Gaukhane Katha from the official feed."
                        },
                        action = if (!state.onlyBookmarked && state.searchQuery.isBlank() && !state.isSyncing) {
                            {
                                Button(onClick = { viewModel.refresh() }) {
                                    Text("Refresh Riddles")
                                }
                            }
                        } else null
                    )
                }
            } else if (state.viewMode == GaukhaneViewMode.SINGLE_CARD) {
                SingleRiddleCardView(
                    item = state.currentItem!!,
                    currentIndex = state.currentIndex,
                    totalCount = state.items.size,
                    isAnswerRevealed = state.isCurrentAnswerRevealed,
                    onToggleReveal = viewModel::toggleCurrentAnswer,
                    onPrevious = viewModel::previousQuestion,
                    onNext = viewModel::nextQuestion,
                    onRandom = viewModel::pickRandomQuestion,
                    onToggleBookmark = { viewModel.toggleBookmark(state.currentItem!!) }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        GaukhaneBannerHeader()
                    }
                    items(state.items, key = { it.id }) { riddle ->
                        val isRevealed = state.revealedListIds.contains(riddle.id)
                        GaukhaneListCard(
                            riddle = riddle,
                            isRevealed = isRevealed,
                            onToggleReveal = { viewModel.toggleListReveal(riddle.id) },
                            onToggleBookmark = { viewModel.toggleBookmark(riddle) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GaukhaneBannerHeader() {
    Surface(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_riddles_banner),
                contentDescription = "Gaukhane Katha banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x22000000), Color(0xCC121638))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                Text(
                    text = "गाउँखाने कथा संग्रह",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "उत्तर हेर्न 'उत्तर हेर्नुहोस्' थिच्नुहोस्",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFFFE082)
                )
            }
        }
    }
}

@Composable
private fun SingleRiddleCardView(
    item: GaukhaneKathaEntity,
    currentIndex: Int,
    totalCount: Int,
    isAnswerRevealed: Boolean,
    onToggleReveal: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRandom: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    val progress = if (totalCount > 0) (currentIndex + 1f) / totalCount.toFloat() else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GaukhaneBannerHeader()

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "प्रश्न ${currentIndex + 1} / $totalCount",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${((progress) * 100).toInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(8.dp))
        )

        StudyCard(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .testTag("gaukhane_single_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryBadge(text = "गाउँखाने कथा")
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.testTag("gaukhane_bookmark_button")
                ) {
                    Icon(
                        imageVector = if (item.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Bookmark riddle",
                        tint = if (item.isBookmarked) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = item.question,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(16.dp))

            AnimatedVisibility(
                visible = isAnswerRevealed,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .testTag("gaukhane_revealed_answer")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "उत्तर",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = item.answer,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Button(
                onClick = onToggleReveal,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("gaukhane_reveal_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = if (isAnswerRevealed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isAnswerRevealed) "उत्तर लुकाउनुहोस्" else "उत्तर हेर्नुहोस्")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onPrevious,
                enabled = totalCount > 1,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("gaukhane_prev_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Previous")
            }
            OutlinedButton(
                onClick = onRandom,
                enabled = totalCount > 1,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("gaukhane_random_inline_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Shuffle,
                    contentDescription = "Random question",
                    modifier = Modifier.size(18.dp)
                )
            }
            Button(
                onClick = onNext,
                enabled = totalCount > 1,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("gaukhane_next_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Next")
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun GaukhaneListCard(
    riddle: GaukhaneKathaEntity,
    isRevealed: Boolean,
    onToggleReveal: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    StudyCard(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("riddle_card_${riddle.id}"),
        onClick = onToggleReveal
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryBadge(text = "गाउँखाने कथा")
            IconButton(
                onClick = onToggleBookmark,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = if (riddle.isBookmarked) {
                        Icons.Default.Bookmark
                    } else {
                        Icons.Default.BookmarkBorder
                    },
                    contentDescription = "Bookmark riddle",
                    tint = if (riddle.isBookmarked) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = riddle.question,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        AnimatedVisibility(
            visible = isRevealed,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "उत्तर: ${riddle.answer}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(
            onClick = onToggleReveal,
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
        ) {
            Text(
                text = if (isRevealed) "उत्तर लुकाउनुहोस्" else "उत्तर हेर्नुहोस्",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
