package com.hangulmate.ui.book

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hangulmate.R
import com.hangulmate.domain.model.BookChapterMeta
import com.hangulmate.ui.components.EmptyState
import com.hangulmate.ui.components.SectionHeader
import com.hangulmate.ui.theme.Spacing

/**
 * Book tab home: all 60 EPS-TOPIK chapters grouped Book 1 (1–30) /
 * Book 2 (31–60), each with its Korean and Nepali title.
 *
 * Only chapters whose content file is bundled are tappable; the rest
 * are shown dimmed with a "coming soon" label — never an empty reader.
 * Layout follows GrammarListScreen: one LazyColumn, header, search
 * field, grouped rows. While searching the grouping is dropped.
 */
@Composable
fun BookListScreen(
    onChapterClick: (Int) -> Unit,
    viewModel: BookViewModel = hiltViewModel(),
) {
    val available by viewModel.available.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filtered by viewModel.filteredChapters.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item {
            Text(
                text = stringResource(R.string.book_title),
                style = MaterialTheme.typography.headlineMedium,
            )
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.setQuery(it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.book_search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotBlank()) {
                        IconButton(onClick = { viewModel.clearQuery() }) {
                            Icon(
                                Icons.Filled.Clear,
                                contentDescription = stringResource(
                                    R.string.book_clear_search,
                                ),
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { /* results update live */ }),
            )
        }

        item {
            Text(
                text = stringResource(R.string.book_available_count, available.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (filtered.isEmpty()) {
            item {
                EmptyState(message = stringResource(R.string.book_no_results))
            }
        } else if (query.isBlank()) {
            groupedItems(filtered, available, onChapterClick)
        } else {
            items(filtered, key = { it.number }) { meta ->
                ChapterRow(
                    meta = meta,
                    isAvailable = meta.number in available,
                    onClick = { onChapterClick(meta.number) },
                )
            }
        }
    }
}

/** Book 1 / Book 2 sections. */
private fun androidx.compose.foundation.lazy.LazyListScope.groupedItems(
    chapters: List<BookChapterMeta>,
    available: Set<Int>,
    onChapterClick: (Int) -> Unit,
) {
    val byBook = chapters.groupBy { it.book }.toSortedMap()
    for ((book, bookChapters) in byBook) {
        item(key = "book-$book") {
            SectionHeader(
                title = stringResource(
                    if (book == 1) R.string.book_1_title else R.string.book_2_title,
                ),
            )
        }
        items(bookChapters, key = { it.number }) { meta ->
            ChapterRow(
                meta = meta,
                isAvailable = meta.number in available,
                onClick = { onChapterClick(meta.number) },
            )
        }
    }
}

@Composable
private fun ChapterRow(
    meta: BookChapterMeta,
    isAvailable: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isAvailable) Modifier.clickable { onClick() } else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(Spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                text = meta.number.toString(),
                style = MaterialTheme.typography.titleLarge,
                color = if (isAvailable) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    text = meta.titleKo,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isAvailable) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Text(
                    text = meta.titleNe,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!isAvailable) {
                Text(
                    text = stringResource(R.string.book_coming_soon),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
