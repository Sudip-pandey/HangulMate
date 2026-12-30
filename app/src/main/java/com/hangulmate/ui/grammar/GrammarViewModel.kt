package com.hangulmate.ui.grammar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hangulmate.domain.grammar.GrammarSearch
import com.hangulmate.domain.model.BookItem
import com.hangulmate.domain.model.GrammarPoint
import com.hangulmate.domain.repository.BookRepository
import com.hangulmate.domain.repository.GrammarLoadState
import com.hangulmate.domain.repository.GrammarRepository
import com.hangulmate.speech.TtsManager
import com.hangulmate.speech.TtsState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Owns the grammar list: bundled points, Korean / Nepali / English
 * search, and the Book 1 / Book 2 / Extra filter.
 *
 * Search matches the form, the Nepali and English meanings, and the unit
 * titles — the same 3-way search idea as the Dictionary, over the
 * in-memory list (157 rows, no database involved).
 */
@HiltViewModel
class GrammarViewModel @Inject constructor(
    private val grammarRepository: GrammarRepository,
    private val bookRepository: BookRepository,
    private val ttsManager: TtsManager,
) : ViewModel() {

    val ttsState: StateFlow<TtsState> = ttsManager.state

    /** Speak an exact seed example sentence; rate 0.7 slow / 1.0 / 1.3. */
    fun speak(text: String, rate: Float = 1.0f) {
        ttsManager.setRate(rate)
        ttsManager.speak(text)
    }

    val loadState: StateFlow<GrammarLoadState> = grammarRepository.state

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** Null = all books; 1, 2 or 3 = one book only (3 = KGIU extras). */
    private val _bookFilter = MutableStateFlow<Int?>(null)
    val bookFilter: StateFlow<Int?> = _bookFilter.asStateFlow()

    val filteredPoints: StateFlow<List<GrammarPoint>> = combine(
        loadState,
        query,
        bookFilter,
    ) { state, queryText, book ->
        val points = (state as? GrammarLoadState.Ready)?.points.orEmpty()
        val byBook = if (book == null) points else points.filter { it.book == book }
        val trimmed = queryText.trim()
        if (trimmed.isEmpty()) {
            byBook
        } else {
            byBook.filter { point -> GrammarSearch.matches(point, trimmed) }
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    init {
        viewModelScope.launch { grammarRepository.loadIfNeeded() }
    }

    fun setQuery(value: String) {
        _query.value = value
    }

    fun clearQuery() {
        _query.value = ""
    }

    fun setBookFilter(book: Int?) {
        _bookFilter.value = book
    }

    fun getPoint(id: String): GrammarPoint? = grammarRepository.getById(id)

    /** Vocabulary words of the selected chapter, for chapter practice. */
    private val _chapterVocabulary = MutableStateFlow<List<BookItem>>(emptyList())
    val chapterVocabulary: StateFlow<List<BookItem>> =
        _chapterVocabulary.asStateFlow()

    fun loadChapterVocabulary(chapter: Int) {
        viewModelScope.launch {
            val content = bookRepository.loadChapter(chapter)
            _chapterVocabulary.value = content?.sections
                ?.filter { it.type == "vocabulary" }
                ?.flatMap { it.items }
                .orEmpty()
        }
    }

    /** Chapters 1-60 with their unit titles, for chapter-wise practice. */
    fun chapters(points: List<GrammarPoint>): List<Pair<Int, String>> =
        points.filter { it.book in 1..2 }
            .groupBy { it.unit }
            .toSortedMap()
            .map { (unit, unitPoints) ->
                val first = unitPoints.first()
                val title = listOf(first.unitTitle, first.unitTitleEn)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                unit to title
            }
}
