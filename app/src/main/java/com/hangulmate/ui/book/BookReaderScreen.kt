package com.hangulmate.ui.book

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hangulmate.R
import com.hangulmate.data.repository.BookCatalog
import com.hangulmate.domain.model.BookChapterContent
import com.hangulmate.domain.model.BookItem
import com.hangulmate.domain.model.BookSection
import com.hangulmate.ui.components.EmptyState
import com.hangulmate.ui.components.LoadingState
import com.hangulmate.ui.components.SectionHeader
import com.hangulmate.ui.theme.Spacing

/**
 * One textbook chapter, read section by section: vocabulary, grammar,
 * dialogue, culture and whatever else the chapter file carries. Each
 * item shows the Korean text with its Nepali translation below it —
 * the same pairing as the printed Nepali edition. Long culture
 * paragraphs wrap inside their card.
 *
 * Every string on screen comes from the chapter file, the catalog, or
 * the app's string resources — nothing is invented. A chapter whose
 * file is missing shows an honest unavailable state.
 */
@Composable
fun BookReaderScreen(
    chapter: Int,
    onBack: () -> Unit,
    viewModel: BookViewModel = hiltViewModel(),
) {
    val state by viewModel.chapterState(chapter).collectAsStateWithLifecycle()

    LaunchedEffect(chapter) {
        viewModel.loadChapter(chapter)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.quiz_back),
                    )
                }
                Text(
                    text = stringResource(R.string.book_title),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        when (val current = state) {
            BookChapterState.Loading -> {
                item {
                    LoadingState(message = stringResource(R.string.book_loading))
                }
            }
            BookChapterState.Unavailable -> {
                item {
                    EmptyState(message = stringResource(R.string.book_not_available))
                }
            }
            is BookChapterState.Ready -> {
                chapterItems(current.content)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.chapterItems(
    content: BookChapterContent,
) {
    val meta = BookCatalog.meta(content.chapter)
    // Catalog titles win: they are the textbook's verified unit titles,
    // while a chapter file's title_ko can carry PDF-extraction damage.
    // The file's titles are only a fallback for non-catalog chapters.
    val titleKo = meta?.titleKo ?: content.titleKo
    val titleNe = meta?.titleNe ?: content.titleNe

    item(key = "chapter-header") {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = stringResource(R.string.book_chapter_label, content.chapter),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (titleKo.isNotBlank()) {
                Text(
                    text = titleKo,
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            if (titleNe.isNotBlank()) {
                Text(
                    text = titleNe,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    content.sections.forEachIndexed { sectionIndex, section ->
        item(key = "section-$sectionIndex") {
            SectionHeader(
                title = sectionTitle(section),
                modifier = Modifier.padding(top = Spacing.sm),
            )
        }
        itemsIndexed(
            section.items,
            key = { itemIndex, _ -> "section-$sectionIndex-item-$itemIndex" },
        ) { _, item ->
            BookItemCard(item = item)
        }
    }
}

@Composable
private fun BookItemCard(item: BookItem) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            if (item.korean.isNotBlank()) {
                Text(
                    text = item.korean,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (item.nepali.isNotBlank()) {
                Text(
                    text = item.nepali,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

/**
 * "어휘 · शब्दावली" from the chapter file's own titles; falls back to
 * the book's standard section names when a file leaves them blank.
 */
private fun sectionTitle(section: BookSection): String {
    val fallback = SECTION_TITLES[section.type.lowercase()]
    val ko = section.titleKo.ifBlank { fallback?.first.orEmpty() }
    val ne = section.titleNe.ifBlank { fallback?.second.orEmpty() }
    return when {
        ko.isNotBlank() && ne.isNotBlank() -> "$ko · $ne"
        ko.isNotBlank() -> ko
        ne.isNotBlank() -> ne
        else -> section.type
    }
}

/** The textbook's own section names (Korean · Nepali). */
private val SECTION_TITLES: Map<String, Pair<String, String>> = mapOf(
    "opener" to ("" to "अध्याय परिचय"),
    "vocabulary" to ("어휘" to "शब्दावली"),
    "grammar" to ("문법" to "व्याकरण"),
    "dialogue" to ("대화" to "संवाद"),
    "conversation" to ("대화" to "संवाद"),
    "culture" to ("문화와 정보" to "संस्कृति र जानकारी"),
    "pronunciation" to ("발음" to "उच्चारण"),
    "reading" to ("읽기" to "पढाइ"),
    "listening" to ("듣기" to "सुनाइ"),
    "expression" to ("유용한 표현" to "उपयोगी अभिव्यक्ति"),
)
