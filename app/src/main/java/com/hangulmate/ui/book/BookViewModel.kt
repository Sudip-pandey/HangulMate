package com.hangulmate.ui.book

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hangulmate.data.repository.BookCatalog
import com.hangulmate.domain.model.BookChapterContent
import com.hangulmate.domain.model.BookChapterMeta
import com.hangulmate.domain.repository.BookRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Load state of one chapter in the reader. */
sealed interface BookChapterState {
    data object Loading : BookChapterState
    data class Ready(
        val content: BookChapterContent,
        /** Nepali-edition page images; empty = text fallback. */
        val pages: List<String> = emptyList(),
    ) : BookChapterState

    /** Not bundled yet, or bundled file unusable — shown honestly. */
    data object Unavailable : BookChapterState
}

/**
 * Owns the Book tab: the 60-chapter catalog, which chapters are
 * actually bundled, chapter search (number / Korean / Nepali /
 * English title), and per-chapter reader state.
 */
@HiltViewModel
class BookViewModel @Inject constructor(
    private val bookRepository: BookRepository,
) : ViewModel() {

    private val _available = MutableStateFlow<Set<Int>>(emptySet())
    val available: StateFlow<Set<Int>> = _available.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val filteredChapters: StateFlow<List<BookChapterMeta>> = query
        .map { queryText ->
            val trimmed = queryText.trim()
            if (trimmed.isEmpty()) {
                BookCatalog.chapters
            } else {
                BookCatalog.chapters.filter { meta ->
                    meta.number.toString() == trimmed ||
                        meta.titleKo.contains(trimmed, ignoreCase = true) ||
                        meta.titleNe.contains(trimmed, ignoreCase = true) ||
                        meta.titleEn.contains(trimmed, ignoreCase = true)
                }
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            BookCatalog.chapters,
        )

    private val chapterStates =
        mutableMapOf<Int, MutableStateFlow<BookChapterState>>()

    init {
        viewModelScope.launch {
            _available.value = bookRepository.availableChapters()
        }
    }

    fun setQuery(value: String) {
        _query.value = value
    }

    fun clearQuery() {
        _query.value = ""
    }

    fun chapterState(number: Int): StateFlow<BookChapterState> =
        chapterStates.getOrPut(number) {
            MutableStateFlow(BookChapterState.Loading)
        }

    /** Loads [number] once; later calls reuse the cached state. */
    fun loadChapter(number: Int) {
        val state = chapterStates.getOrPut(number) {
            MutableStateFlow(BookChapterState.Loading)
        }
        if (state.value !is BookChapterState.Loading) return
        viewModelScope.launch {
            val content = bookRepository.loadChapter(number)
            state.value = if (content == null) {
                BookChapterState.Unavailable
            } else {
                BookChapterState.Ready(
                    content = content,
                    pages = bookRepository.chapterPages(number),
                )
            }
        }
    }
}
