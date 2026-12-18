package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ContentRepository
import com.example.data.PreferencesStore
import com.example.data.model.ArticleAttachment
import com.example.data.model.ContentArticle
import com.example.data.repository.OldQuestionPapersRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ReaderContentState {
    data object Loading : ReaderContentState
    data class Loaded(val article: ContentArticle) : ReaderContentState
    data object NotFound : ReaderContentState
}

class ReaderViewModel(
    private val articleId: String,
    private val repository: ContentRepository,
    private val oldQuestionsRepo: OldQuestionPapersRepository,
    private val preferences: PreferencesStore
) : ViewModel() {

    private val _contentState = MutableStateFlow<ReaderContentState>(ReaderContentState.Loading)
    val contentState: StateFlow<ReaderContentState> = _contentState.asStateFlow()

    val isBookmarked: StateFlow<Boolean> = repository.isBookmarked(articleId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val fontSize: StateFlow<Int> = preferences.fontSize
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 16)

    val attachments: StateFlow<List<ArticleAttachment>> = oldQuestionsRepo.observeAttachments(articleId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _downloadingAttachmentId = MutableStateFlow<String?>(null)
    val downloadingAttachmentId: StateFlow<String?> = _downloadingAttachmentId.asStateFlow()

    private val _attachmentMessage = MutableStateFlow<String?>(null)
    val attachmentMessage: StateFlow<String?> = _attachmentMessage.asStateFlow()

    init {
        loadArticle()
    }

    private fun loadArticle() {
        viewModelScope.launch {
            _contentState.value = ReaderContentState.Loading
            val article = repository.getArticle(articleId)
            if (article != null) {
                repository.recordArticleOpened(article)
                _contentState.value = ReaderContentState.Loaded(article)
            } else {
                _contentState.value = ReaderContentState.NotFound
            }
        }
    }

    fun toggleBookmark() {
        val loaded = _contentState.value as? ReaderContentState.Loaded ?: return
        val saved = isBookmarked.value
        viewModelScope.launch {
            repository.toggleBookmark(loaded.article, saved)
        }
    }

    fun adjustFontSize(delta: Int) {
        viewModelScope.launch {
            preferences.setFontSize(fontSize.value + delta)
        }
    }

    fun resetFontSize() {
        viewModelScope.launch {
            preferences.setFontSize(16)
        }
    }

    fun downloadAttachment(attachment: ArticleAttachment) {
        if (_downloadingAttachmentId.value != null) return
        viewModelScope.launch {
            _downloadingAttachmentId.value = attachment.id
            oldQuestionsRepo.downloadAttachment(attachment).fold(
                onSuccess = {
                    _attachmentMessage.value = "Saved offline: ${attachment.title}"
                },
                onFailure = { err ->
                    _attachmentMessage.value = "Download failed: ${err.message}"
                }
            )
            _downloadingAttachmentId.value = null
        }
    }

    fun clearAttachmentMessage() {
        _attachmentMessage.value = null
    }

    class Factory(
        private val articleId: String,
        private val repository: ContentRepository,
        private val oldQuestionsRepo: OldQuestionPapersRepository,
        private val preferences: PreferencesStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReaderViewModel(articleId, repository, oldQuestionsRepo, preferences) as T
        }
    }
}
