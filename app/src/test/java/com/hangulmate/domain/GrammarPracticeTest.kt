package com.hangulmate.domain

import com.hangulmate.data.repository.GrammarJsonParser
import com.hangulmate.domain.grammar.ChapterPracticeGenerator
import com.hangulmate.domain.grammar.GrammarPracticeGenerator
import com.hangulmate.domain.grammar.GrammarQuestionType
import com.hangulmate.domain.model.BookItem
import com.hangulmate.domain.grammar.GrammarSearch
import com.hangulmate.domain.model.GrammarPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Practice-question audit over the REAL seed: every one of the 157
 * grammar points must yield at least 5 valid questions (4 distinct
 * options, exactly one key, Devanagari Nepali explanation), and every
 * chapter 1-60 a 10-question set from its two points. Also covers
 * grammar search by form / Nepali meaning / chapter number.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GrammarPracticeTest {

    private fun realPoints(): List<GrammarPoint> {
        val seed = javaClass.classLoader
            .getResourceAsStream("grammar_seed.json")!!
            .bufferedReader().readText()
        val gloss = javaClass.classLoader
            .getResourceAsStream("grammar_gloss.json")!!
            .bufferedReader().readText()
        return GrammarJsonParser.parse(seed, gloss).points
    }

    @Test
    fun everyPoint_hasAtLeastFiveValidQuestions() {
        val points = realPoints()
        assertEquals(157, points.size)
        for (point in points) {
            val questions =
                GrammarPracticeGenerator.questionsForPoint(point, points)
            assertTrue(
                "${point.id} (${point.form}) has ${questions.size} questions",
                questions.size >= 5,
            )
            for (question in questions) {
                assertEquals(4, question.options.size)
                assertEquals(
                    "duplicate options in ${point.id}: ${question.options}",
                    4,
                    question.options.toSet().size,
                )
                assertTrue(question.correctIndex in 0..3)
                assertTrue(question.prompt.isNotBlank())
                assertTrue(
                    "explanation not Devanagari for ${point.id}",
                    question.explanationNe.any { it in 'ऀ'..'ॿ' },
                )
            }
            val types = questions.map { it.type }.toSet()
            assertTrue(
                "${point.id} question types too narrow: $types",
                types.size >= 3,
            )
        }
    }

    @Test
    fun everyChapter_hasTenQuestionsFromBothPoints() {
        val points = realPoints()
        for (chapter in 1..60) {
            val questions =
                GrammarPracticeGenerator.questionsForChapter(chapter, points)
            assertEquals("chapter $chapter", 10, questions.size)
            assertEquals(
                "chapter $chapter points",
                2,
                questions.map { it.pointId }.toSet().size,
            )
        }
    }

    @Test
    fun everyChapter_listeningSetHasAudio() {
        val points = realPoints()
        val exampleSentences = points.flatMap { it.examples }
            .map { it.ko }.toSet()
        for (chapter in 1..60) {
            val questions = GrammarPracticeGenerator
                .listeningQuestionsForChapter(chapter, points)
            assertEquals("chapter $chapter listening", 10, questions.size)
            for (question in questions) {
                assertTrue(question.audioText != null)
                assertTrue(
                    "audio not an exact seed sentence: ${question.audioText}",
                    question.audioText in exampleSentences,
                )
                assertEquals(4, question.options.toSet().size)
            }
        }
    }

    @Test
    fun retrySeed_stillValid() {
        val points = realPoints()
        val point = points.first()
        val questions =
            GrammarPracticeGenerator.questionsForPoint(point, points, seed = 3)
        assertTrue(questions.size >= 5)
        assertTrue(questions.all { it.options.toSet().size == 4 })
    }

    @Test
    fun search_matchesFormMeaningAndChapter() {
        val points = realPoints()
        val first = points.first { it.id == "G-B1-U01-01" }
        assertTrue(GrammarSearch.matches(first, "입니다"))
        assertTrue(GrammarSearch.matches(first, "1"))
        assertTrue(GrammarSearch.matches(first, "chapter 1"))
        assertTrue(!GrammarSearch.matches(first, "2"))
        val chapterFive = points.filter { GrammarSearch.matches(it, "5") }
        assertTrue(chapterFive.isNotEmpty())
        assertTrue(chapterFive.all { it.unit == 5 })
        val byGloss = points.filter {
            GrammarSearch.matches(it, first.glossNe.take(4))
        }
        assertTrue(byGloss.any { it.id == first.id })
    }

    @Test
    fun everyChapter_mixedSetHasVocabGrammarListening() {
        val points = realPoints()
        // Synthetic chapter vocabulary shaped like bundled book items;
        // real per-chapter word counts are audited from assets.
        val vocabulary = (1..24).map { i ->
            BookItem(korean = "단어$i", nepali = "शब्द $i")
        }
        for (chapter in 1..60) {
            val questions = ChapterPracticeGenerator.questionsForChapter(
                chapter = chapter,
                vocabulary = vocabulary,
                allPoints = points,
            )
            assertEquals("chapter $chapter size", 12, questions.size)
            val types = questions.map { it.type }.toSet()
            assertTrue(
                "chapter $chapter missing vocab: $types",
                GrammarQuestionType.VOCAB_MEANING in types,
            )
            assertTrue(
                "chapter $chapter missing picture: $types",
                GrammarQuestionType.PICTURE in types,
            )
            assertTrue(
                "chapter $chapter missing listening: $types",
                questions.any { it.audioText != null },
            )
            for (question in questions) {
                assertEquals(4, question.options.size)
                assertEquals(4, question.options.toSet().size)
                assertTrue(question.correctIndex in 0..3)
                assertTrue(
                    question.explanationNe.any { it in 'ऀ'..'ॿ' },
                )
            }
        }
    }
}
