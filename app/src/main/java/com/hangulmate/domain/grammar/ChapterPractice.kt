package com.hangulmate.domain.grammar

import com.hangulmate.domain.model.BookItem
import com.hangulmate.domain.model.GrammarPoint
import kotlin.random.Random

/**
 * Chapter-wise practice set for one textbook chapter (1-60): questions
 * matched to THAT chapter only — its vocabulary words (from the bundled
 * book chapter), its two grammar points, and listening questions spoken
 * by Korean TTS from exact seed words/sentences. 12 questions:
 * 4 vocabulary + 6 grammar + 2 listening. Distractors for vocabulary
 * come from the same chapter, so every option belongs to the chapter
 * the user chose. No invented Korean/Nepali: prompts, keys and
 * explanations are copied from bundled chapter/grammar data.
 */
object ChapterPracticeGenerator {

    const val QUESTIONS_PER_CHAPTER = 12

    fun questionsForChapter(
        chapter: Int,
        vocabulary: List<BookItem>,
        allPoints: List<GrammarPoint>,
        seed: Int = 0,
    ): List<GrammarQuestion> {
        val rng = Random(chapter * 1009 + seed * 31)
        val words = vocabulary
            .map { BookItem(it.korean.trim(), it.nepali.trim()) }
            .filter { it.korean.isNotEmpty() && it.nepali.isNotEmpty() }
            .distinctBy { it.korean }
        val vocabQuestions = vocabularyQuestions(chapter, words, rng)
        val chapterPoints = allPoints
            .filter { it.book in 1..2 && it.unit == chapter }
            .sortedBy { it.id }
        val grammarQuestions = chapterPoints.flatMap { point ->
            GrammarPracticeGenerator.questionsForPoint(point, allPoints, seed)
                .filter { it.audioText == null }
                .take(3)
        }
        val listeningQuestions = GrammarPracticeGenerator
            .listeningQuestionsForChapter(chapter, allPoints, seed)
            .take(2)
        val mixed = (vocabQuestions + grammarQuestions + listeningQuestions)
            .distinctBy { it.prompt + "|" + it.promptSub }
        // If vocabulary failed to load, top up with chapter grammar so
        // the set still reaches 10+ questions.
        if (mixed.size >= 10) return mixed.take(QUESTIONS_PER_CHAPTER)
        val topUp = GrammarPracticeGenerator
            .questionsForChapter(chapter, allPoints, seed)
            .filter { q -> mixed.none { it.prompt == q.prompt } }
        return (mixed + topUp).take(QUESTIONS_PER_CHAPTER)
    }

    private fun vocabularyQuestions(
        chapter: Int,
        words: List<BookItem>,
        rng: Random,
    ): List<GrammarQuestion> {
        if (words.size < 8) return emptyList()
        val picked = words.shuffled(rng).take(8)
        val questions = mutableListOf<GrammarQuestion>()
        // 2x Korean -> Nepali meaning
        for (word in picked.take(2)) {
            buildVocabQuestion(
                chapter, word, words, rng,
                type = GrammarQuestionType.VOCAB_MEANING,
                prompt = "‘${word.korean}’ को अर्थ के हो?",
                correct = word.nepali,
                extract = { it.nepali },
            )?.let { questions.add(it) }
        }
        // 1x Nepali -> Korean word
        picked.getOrNull(2)?.let { word ->
            buildVocabQuestion(
                chapter, word, words, rng,
                type = GrammarQuestionType.VOCAB_KOREAN,
                prompt = "‘${word.nepali}’ लाई कोरियालीमा के भनिन्छ?",
                correct = word.korean,
                extract = { it.korean },
            )?.let { questions.add(it) }
        }
        // 1x listening word (TTS speaks the exact chapter word)
        picked.getOrNull(3)?.let { word ->
            buildVocabQuestion(
                chapter, word, words, rng,
                type = GrammarQuestionType.LISTENING_WORD,
                prompt = "सुन्नुहोस् र सही अर्थ छान्नुहोस्।",
                correct = word.nepali,
                extract = { it.nepali },
                audioText = word.korean,
            )?.let { questions.add(it) }
        }
        return questions
    }

    private fun buildVocabQuestion(
        chapter: Int,
        word: BookItem,
        words: List<BookItem>,
        rng: Random,
        type: GrammarQuestionType,
        prompt: String,
        correct: String,
        extract: (BookItem) -> String,
        audioText: String? = null,
    ): GrammarQuestion? {
        val seen = mutableSetOf(normalize(correct))
        val distractors = mutableListOf<String>()
        for (other in words.shuffled(rng)) {
            if (distractors.size >= 3) break
            if (other.korean == word.korean) continue
            val candidate = extract(other).trim()
            if (candidate.isEmpty()) continue
            if (!seen.add(normalize(candidate))) continue
            distractors.add(candidate)
        }
        if (distractors.size < 3) return null
        val options = (distractors + correct).shuffled(rng)
        return GrammarQuestion(
            pointId = "chapter-$chapter-vocab-${word.korean}",
            type = type,
            prompt = prompt,
            promptSub = "",
            options = options,
            correctIndex = options.indexOf(correct),
            explanationNe = "‘${word.korean}’ को अर्थ ‘${word.nepali}’ हो। " +
                "यो अध्याय $chapter को शब्द हो।",
            audioText = audioText,
        )
    }

    private fun normalize(text: String): String =
        text.lowercase().filter { it.isLetterOrDigit() }
}
