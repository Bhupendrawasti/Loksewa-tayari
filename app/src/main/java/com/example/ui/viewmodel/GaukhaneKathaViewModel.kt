package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.GaukhaneKathaEntity
import com.example.data.remote.NetworkErrorFormatter
import com.example.data.repository.GaukhaneKathaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class GaukhaneViewMode {
    SINGLE_CARD,
    SCROLL_LIST
}

data class GaukhaneKathaUiState(
    val items: List<GaukhaneKathaEntity> = emptyList(),
    val totalCachedCount: Int = 0,
    val bookmarkedCount: Int = 0,
    val searchQuery: String = "",
    val onlyBookmarked: Boolean = false,
    val viewMode: GaukhaneViewMode = GaukhaneViewMode.SINGLE_CARD,
    val currentIndex: Int = 0,
    val isCurrentAnswerRevealed: Boolean = false,
    val revealedListIds: Set<String> = emptySet(),
    val isSyncing: Boolean = false,
    val statusMessage: String? = null
) {
    val currentItem: GaukhaneKathaEntity?
        get() = items.getOrNull(currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
}

class GaukhaneKathaViewModel(
    private val repository: GaukhaneKathaRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val onlyBookmarked = MutableStateFlow(false)
    private val viewMode = MutableStateFlow(GaukhaneViewMode.SINGLE_CARD)
    private val currentIndex = MutableStateFlow(0)
    private val isCurrentRevealed = MutableStateFlow(false)
    private val revealedListIds = MutableStateFlow<Set<String>>(emptySet())
    private val isSyncing = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    private data class NavSlice(
        val index: Int,
        val currentRevealed: Boolean,
        val listRevealed: Set<String>,
        val syncing: Boolean,
        val message: String?
    )

    private val navSliceFlow = combine(
        currentIndex,
        isCurrentRevealed,
        revealedListIds,
        isSyncing,
        statusMessage
    ) { idx, curRev, listRev, syncing, msg ->
        NavSlice(idx, curRev, listRev, syncing, msg)
    }

    val uiState: StateFlow<GaukhaneKathaUiState> = combine(
        repository.observeAll(),
        searchQuery,
        onlyBookmarked,
        viewMode,
        navSliceFlow
    ) { allItems, query, bookmarkedOnly, mode, nav ->
        val filtered = allItems.filter { item ->
            val matchesMark = !bookmarkedOnly || item.isBookmarked
            val matchesQuery = query.isBlank() ||
                item.question.contains(query, ignoreCase = true) ||
                item.answer.contains(query, ignoreCase = true)
            matchesMark && matchesQuery
        }
        val safeIdx = if (filtered.isEmpty()) 0 else nav.index.coerceIn(0, filtered.lastIndex)
        GaukhaneKathaUiState(
            items = filtered,
            totalCachedCount = allItems.size,
            bookmarkedCount = allItems.count { it.isBookmarked },
            searchQuery = query,
            onlyBookmarked = bookmarkedOnly,
            viewMode = mode,
            currentIndex = safeIdx,
            isCurrentAnswerRevealed = nav.currentRevealed,
            revealedListIds = nav.listRevealed,
            isSyncing = nav.syncing,
            statusMessage = nav.message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GaukhaneKathaUiState()
    )

    fun syncIfEmpty() {
        if (uiState.value.totalCachedCount == 0 && !isSyncing.value) {
            refresh()
        }
    }

    fun refresh() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            repository.sync().fold(
                onSuccess = { res ->
                    statusMessage.value = "Synced ${res.downloadedCount} Gaukhane Katha (${res.newlyAddedCount} new)"
                },
                onFailure = { err ->
                    statusMessage.value = NetworkErrorFormatter.userMessage(err)
                }
            )
            isSyncing.value = false
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
        currentIndex.value = 0
        isCurrentRevealed.value = false
    }

    fun setOnlyBookmarked(only: Boolean) {
        onlyBookmarked.value = only
        currentIndex.value = 0
        isCurrentRevealed.value = false
    }

    fun setViewMode(mode: GaukhaneViewMode) {
        viewMode.value = mode
    }

    fun toggleCurrentAnswer() {
        isCurrentRevealed.update { !it }
    }

    fun revealCurrentAnswer() {
        isCurrentRevealed.value = true
    }

    fun nextQuestion() {
        val size = uiState.value.items.size
        if (size <= 1) return
        currentIndex.value = (uiState.value.currentIndex + 1) % size
        isCurrentRevealed.value = false
    }

    fun previousQuestion() {
        val size = uiState.value.items.size
        if (size <= 1) return
        val cur = uiState.value.currentIndex
        currentIndex.value = if (cur <= 0) size - 1 else cur - 1
        isCurrentRevealed.value = false
    }

    fun pickRandomQuestion() {
        val size = uiState.value.items.size
        if (size == 0) return
        if (size == 1) {
            currentIndex.value = 0
            isCurrentRevealed.value = false
            return
        }
        val current = uiState.value.currentIndex
        var nextIdx = Random.nextInt(size)
        if (nextIdx == current) {
            nextIdx = (current + 1) % size
        }
        currentIndex.value = nextIdx
        isCurrentRevealed.value = false
    }

    fun toggleListReveal(id: String) {
        revealedListIds.update { existing ->
            if (existing.contains(id)) existing - id else existing + id
        }
    }

    fun toggleBookmark(item: GaukhaneKathaEntity) {
        viewModelScope.launch {
            repository.toggleBookmark(item)
        }
    }

    class Factory(
        private val repository: GaukhaneKathaRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GaukhaneKathaViewModel(repository) as T
        }
    }
}
