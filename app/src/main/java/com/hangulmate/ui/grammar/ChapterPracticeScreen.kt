package com.hangulmate.ui.grammar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hangulmate.R
import com.hangulmate.data.repository.BookCatalog
import com.hangulmate.domain.grammar.ChapterPracticeGenerator
import com.hangulmate.domain.grammar.GrammarPracticeGenerator
import com.hangulmate.domain.repository.GrammarLoadState
import com.hangulmate.ui.components.EmptyState
import com.hangulmate.ui.components.LoadingState
import com.hangulmate.ui.theme.Spacing

private enum class ChapterMode { MIXED, GRAMMAR, LISTENING }

/**
 * Chapter-wise practice: enter, choose a chapter (1-60, Korean + Nepali
 * titles, searchable), then practice a 12-question set matched to that
 * chapter — its vocabulary, its two grammar points and listening.
 * Grammar-only and listening-only modes stay available as chips.
 */
@Composable
fun ChapterPracticeScreen(
    onBack: () -> Unit,
    viewModel: GrammarViewModel = hiltViewModel(),
) {
    val loadState by viewModel.loadState.collectAsStateWithLifecycle()
    val vocabulary by viewModel.chapterVocabulary.collectAsStateWithLifecycle()
    var selectedChapter by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf(ChapterMode.MIXED) }
    val (seed, retry) = rememberPracticeSeed(selectedChapter)

    LaunchedEffect(selectedChapter) {
        if (selectedChapter != 0) {
            viewModel.loadChapterVocabulary(selectedChapter)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(Spacing.lg)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (selectedChapter != 0) selectedChapter = 0 else onBack()
                },
            ) {
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.quiz_back),
                )
            }
            Text(
                text = if (selectedChapter == 0) {
                    stringResource(R.string.grammar_chapter_practice_title)
                } else {
                    val meta = BookCatalog.meta(selectedChapter)
                    stringResource(
                        R.string.grammar_chapter_practice_chapter,
                        selectedChapter,
                    ) + if (meta != null) {
                        " · ${meta.titleKo} · ${meta.titleNe}"
                    } else {
                        ""
                    }
                },
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f),
            )
        }

        when (val state = loadState) {
            GrammarLoadState.Loading -> {
                LoadingState(message = stringResource(R.string.grammar_loading))
            }
            is GrammarLoadState.Failed -> {
                EmptyState(message = stringResource(R.string.grammar_failed))
            }
            is GrammarLoadState.Ready -> {
                if (selectedChapter == 0) {
                    ChapterPicker(onChapterClick = { selectedChapter = it })
                } else {
                    val chapterPoints = state.points.filter {
                        it.book in 1..2 && it.unit == selectedChapter
                    }
                    val questions = remember(
                        selectedChapter,
                        seed,
                        state.points,
                        vocabulary,
                        mode,
                    ) {
                        when (mode) {
                            ChapterMode.MIXED ->
                                ChapterPracticeGenerator.questionsForChapter(
                                    chapter = selectedChapter,
                                    vocabulary = vocabulary,
                                    allPoints = state.points,
                                    seed = seed,
                                )
                            ChapterMode.GRAMMAR ->
                                GrammarPracticeGenerator.questionsForChapter(
                                    chapter = selectedChapter,
                                    allPoints = state.points,
                                    seed = seed,
                                )
                            ChapterMode.LISTENING ->
                                GrammarPracticeGenerator
                                    .listeningQuestionsForChapter(
                                        chapter = selectedChapter,
                                        allPoints = state.points,
                                        seed = seed,
                                    )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.grammar_chapter_mix_desc,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            horizontalArrangement =
                                Arrangement.spacedBy(Spacing.sm),
                        ) {
                            FilterChip(
                                selected = mode == ChapterMode.MIXED,
                                onClick = { mode = ChapterMode.MIXED },
                                label = {
                                    Text(
                                        stringResource(
                                            R.string.grammar_mode_mixed,
                                        ),
                                    )
                                },
                            )
                            FilterChip(
                                selected = mode == ChapterMode.GRAMMAR,
                                onClick = { mode = ChapterMode.GRAMMAR },
                                label = {
                                    Text(
                                        stringResource(
                                            R.string.grammar_mode_grammar,
                                        ),
                                    )
                                },
                            )
                            FilterChip(
                                selected = mode == ChapterMode.LISTENING,
                                onClick = { mode = ChapterMode.LISTENING },
                                label = {
                                    Text(
                                        stringResource(
                                            R.string.grammar_mode_listening,
                                        ),
                                    )
                                },
                            )
                        }
                        chapterPoints.forEach { point ->
                            Text(
                                text = "${point.form} — ${point.glossNe}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        GrammarPracticeSection(
                            questions = questions,
                            onRetry = retry,
                            onSpeak = { text -> viewModel.speak(text) },
                        )
                        if (selectedChapter < 60) {
                            Button(
                                onClick = { selectedChapter += 1 },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    stringResource(
                                        R.string.grammar_chapter_next,
                                    ) + " (${selectedChapter + 1})",
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterPicker(onChapterClick: (Int) -> Unit) {
    var query by remember { mutableStateOf("") }
    val chapters = BookCatalog.chapters.filter { meta ->
        val q = query.trim().lowercase()
        q.isEmpty() || meta.number.toString() == q ||
            meta.titleKo.lowercase().contains(q) ||
            meta.titleNe.lowercase().contains(q) ||
            meta.titleEn.lowercase().contains(q)
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = {
                Text(stringResource(R.string.grammar_chapter_search_hint))
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            items(chapters, key = { it.number }) { meta ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onChapterClick(meta.number) },
                ) {
                    Column(
                        modifier = Modifier.padding(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.grammar_chapter_practice_chapter,
                                meta.number,
                            ) + " · ${meta.titleKo}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = meta.titleNe,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
