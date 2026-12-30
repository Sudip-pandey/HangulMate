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
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.hangulmate.domain.grammar.GrammarPracticeGenerator
import com.hangulmate.domain.repository.GrammarLoadState
import com.hangulmate.ui.components.EmptyState
import com.hangulmate.ui.components.LoadingState
import com.hangulmate.ui.theme.Spacing

/**
 * Chapter-wise grammar practice: pick a chapter (1-60), then answer a
 * 10-question set mixing that chapter's two grammar points, with the
 * same correct/wrong Nepali-explanation flow as the detail page.
 */
@Composable
fun ChapterPracticeScreen(
    onBack: () -> Unit,
    viewModel: GrammarViewModel = hiltViewModel(),
) {
    val loadState by viewModel.loadState.collectAsStateWithLifecycle()
    var selectedChapter by remember { mutableIntStateOf(0) }
    var listeningMode by remember { mutableStateOf(false) }
    val (seed, retry) = rememberPracticeSeed(selectedChapter)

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
                    stringResource(
                        R.string.grammar_chapter_practice_chapter,
                        selectedChapter,
                    )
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
                    ChapterPicker(
                        chapters = viewModel.chapters(state.points),
                        onChapterClick = { selectedChapter = it },
                    )
                } else {
                    val chapterPoints = state.points.filter {
                        it.book in 1..2 && it.unit == selectedChapter
                    }
                    val questions = remember(
                        selectedChapter,
                        seed,
                        state.points,
                        listeningMode,
                    ) {
                        if (listeningMode) {
                            GrammarPracticeGenerator
                                .listeningQuestionsForChapter(
                                    chapter = selectedChapter,
                                    allPoints = state.points,
                                    seed = seed,
                                )
                        } else {
                            GrammarPracticeGenerator.questionsForChapter(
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
                        Row(
                            horizontalArrangement =
                                Arrangement.spacedBy(Spacing.sm),
                        ) {
                            FilterChip(
                                selected = !listeningMode,
                                onClick = { listeningMode = false },
                                label = {
                                    Text(
                                        stringResource(
                                            R.string.grammar_mode_grammar,
                                        ),
                                    )
                                },
                            )
                            FilterChip(
                                selected = listeningMode,
                                onClick = { listeningMode = true },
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
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterPicker(
    chapters: List<Pair<Int, String>>,
    onChapterClick: (Int) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        items(chapters, key = { it.first }) { (chapter, title) ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onChapterClick(chapter) },
            ) {
                Column(
                    modifier = Modifier.padding(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    Text(
                        text = stringResource(
                            R.string.grammar_chapter_practice_chapter,
                            chapter,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (title.isNotBlank()) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
