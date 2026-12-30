package com.hangulmate.ui.grammar

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.hangulmate.R
import com.hangulmate.domain.grammar.GrammarQuestion
import com.hangulmate.domain.grammar.GrammarQuestionType
import com.hangulmate.ui.theme.Spacing

/**
 * Practice set UI shared by the grammar detail page and chapter-wise
 * practice. Answering locks that question: correct turns green, wrong
 * turns red, the right option is highlighted, and the Devanagari Nepali
 * explanation shows why. Score/progress line + retry (new seed) at top.
 */
@Composable
fun GrammarPracticeSection(
    questions: List<GrammarQuestion>,
    onRetry: () -> Unit,
    onSpeak: (String) -> Unit = {},
) {
    val answers = remember(questions) { mutableStateMapOf<Int, Int>() }
    val answered = answers.size
    val correctCount = answers.count { (index, chosen) ->
        questions.getOrNull(index)?.correctIndex == chosen
    }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(
                    R.string.grammar_practice_score,
                    correctCount,
                    answered,
                    questions.size,
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Button(onClick = onRetry) {
                Text(stringResource(R.string.grammar_practice_retry))
            }
        }
        if (answered == questions.size && questions.isNotEmpty()) {
            Text(
                text = stringResource(
                    R.string.grammar_practice_done,
                    correctCount,
                    questions.size,
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        questions.forEachIndexed { index, question ->
            QuestionCard(
                number = index + 1,
                question = question,
                chosen = answers[index],
                onChoose = { option -> answers[index] = option },
                onSpeak = onSpeak,
            )
        }
    }
}

@Composable
private fun QuestionCard(
    number: Int,
    question: GrammarQuestion,
    chosen: Int?,
    onChoose: (Int) -> Unit,
    onSpeak: (String) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                text = stringResource(
                    R.string.grammar_practice_question_label,
                    number,
                    stringResource(typeLabelRes(question.type)),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = question.prompt,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (question.promptSub.isNotBlank()) {
                Text(
                    text = question.promptSub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (question.imageAsset != null) {
                val context = LocalContext.current
                val bitmap = remember(question.imageAsset) {
                    runCatching {
                        // Photos are bundled as base64 text assets
                        // (picture/chapter-NN.jpg.b64) and decoded here.
                        val text = context.assets
                            .open(question.imageAsset)
                            .bufferedReader().readText()
                        val bytes = android.util.Base64.decode(
                            text,
                            android.util.Base64.DEFAULT,
                        )
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }.getOrNull()
                }
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp),
                    )
                }
            }
            if (question.audioText != null) {
                Button(onClick = { onSpeak(question.audioText) }) {
                    Text(stringResource(R.string.grammar_listen_play))
                }
            }
            question.options.forEachIndexed { optionIndex, option ->
                val isCorrect = optionIndex == question.correctIndex
                val isChosen = optionIndex == chosen
                val containerColor = when {
                    chosen == null -> MaterialTheme.colorScheme.surfaceVariant
                    isCorrect -> MaterialTheme.colorScheme.primaryContainer
                    isChosen -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = chosen == null) {
                            onChoose(optionIndex)
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = containerColor,
                    ),
                ) {
                    Text(
                        text = "${optionIndex + 1}. $option",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(Spacing.md),
                    )
                }
            }
            if (chosen != null) {
                val wasCorrect = chosen == question.correctIndex
                Text(
                    text = stringResource(
                        if (wasCorrect) {
                            R.string.grammar_practice_correct
                        } else {
                            R.string.grammar_practice_wrong
                        },
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (wasCorrect) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
                if (!wasCorrect) {
                    Text(
                        text = stringResource(
                            R.string.grammar_practice_correct_answer,
                            question.options[question.correctIndex],
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (question.imageAsset != null) {
                val context = LocalContext.current
                val bitmap = remember(question.imageAsset) {
                    runCatching {
                        // Photos are bundled as base64 text assets
                        // (picture/chapter-NN.jpg.b64) and decoded here.
                        val text = context.assets
                            .open(question.imageAsset)
                            .bufferedReader().readText()
                        val bytes = android.util.Base64.decode(
                            text,
                            android.util.Base64.DEFAULT,
                        )
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }.getOrNull()
                }
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp),
                    )
                }
            }
            if (question.audioText != null) {
                    Text(
                        text = stringResource(
                            R.string.grammar_listen_transcript,
                            question.audioText,
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = question.explanationNe,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

private fun typeLabelRes(type: GrammarQuestionType): Int = when (type) {
    GrammarQuestionType.MEANING -> R.string.grammar_practice_type_meaning
    GrammarQuestionType.EXAMPLE_MEANING ->
        R.string.grammar_practice_type_example
    GrammarQuestionType.TRANSLATE_TO_KOREAN ->
        R.string.grammar_practice_type_translate
    GrammarQuestionType.FILL_BLANK -> R.string.grammar_practice_type_fill
    GrammarQuestionType.CORRECT_SENTENCE ->
        R.string.grammar_practice_type_sentence
    GrammarQuestionType.STRUCTURE -> R.string.grammar_practice_type_structure
    GrammarQuestionType.KEY_POINT -> R.string.grammar_practice_type_keypoint
    GrammarQuestionType.LISTENING_MEANING ->
        R.string.grammar_practice_type_listening
    GrammarQuestionType.LISTENING_DICTATION ->
        R.string.grammar_practice_type_dictation
    GrammarQuestionType.VOCAB_MEANING ->
        R.string.grammar_practice_type_vocab
    GrammarQuestionType.VOCAB_KOREAN ->
        R.string.grammar_practice_type_vocab_korean
    GrammarQuestionType.LISTENING_WORD ->
        R.string.grammar_practice_type_listening
    GrammarQuestionType.PICTURE ->
        R.string.grammar_practice_type_picture
}

/** Seed state holder so retry reshuffles the generated set. */
@Composable
fun rememberPracticeSeed(key: Any): Pair<Int, () -> Unit> {
    var seed by remember(key) { mutableIntStateOf(0) }
    return seed to { seed += 1 }
}
