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
        // Prioritise fill-in-the-blank + correct-sentence + meaning so
        // every chapter set mixes question types, not one kind only.
        val typePriority = listOf(
            GrammarQuestionType.FILL_BLANK,
            GrammarQuestionType.CORRECT_SENTENCE,
            GrammarQuestionType.MEANING,
            GrammarQuestionType.EXAMPLE_MEANING,
            GrammarQuestionType.TRANSLATE_TO_KOREAN,
            GrammarQuestionType.STRUCTURE,
            GrammarQuestionType.KEY_POINT,
        )
        val grammarQuestions = chapterPoints.flatMap { point ->
            GrammarPracticeGenerator.questionsForPoint(point, allPoints, seed)
                .filter { it.audioText == null }
                .sortedBy { q ->
                    typePriority.indexOf(q.type).let {
                        if (it < 0) typePriority.size else it
                    }
                }
                .take(3)
        }
        val pictureQuestion = pictureQuestion(chapter, words, rng)
        val listeningQuestions = GrammarPracticeGenerator
            .listeningQuestionsForChapter(chapter, allPoints, seed)
            .take(2)
        val vocabPart = if (pictureQuestion != null) {
            vocabQuestions.take(3)
        } else {
            vocabQuestions
        }
        val mixed = (vocabPart + listOfNotNull(pictureQuestion) +
            grammarQuestions + listeningQuestions)
            .distinctBy { it.prompt + "|" + it.promptSub }
        // Top up with chapter grammar whenever deduplication or a
        // short vocabulary list leaves the set below 12 questions.
        if (mixed.size >= QUESTIONS_PER_CHAPTER) {
            return mixed.take(QUESTIONS_PER_CHAPTER)
        }
        val seenPrompts = mixed
            .map { it.prompt + "|" + it.promptSub }.toMutableSet()
        val topUp = (vocabQuestions +
            GrammarPracticeGenerator
                .questionsForChapter(chapter, allPoints, seed) +
            GrammarPracticeGenerator
                .listeningQuestionsForChapter(chapter, allPoints, seed))
            .filter { q -> seenPrompts.add(q.prompt + "|" + q.promptSub) }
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

    /**
     * Real-photo picture question: photo bundled in assets/picture/
     * (downloaded at build time from Wikimedia/Wikipedia lead images,
     * compressed JPG, works offline — never hotlinked). Shows the
     * photo, user chooses the Korean word. One curated concrete noun
     * per chapter, all 60 chapters covered.
     */
    private fun pictureQuestion(
        chapter: Int,
        words: List<BookItem>,
        rng: Random,
    ): GrammarQuestion? {
        val korean = PICTURE_WORDS[chapter] ?: return null
        val nepali = words.firstOrNull { it.korean.contains(korean) }
            ?.nepali.orEmpty()
        val seen = mutableSetOf(normalize(korean))
        val distractors = mutableListOf<String>()
        for (other in words.shuffled(rng)) {
            if (distractors.size >= 3) break
            val candidate = other.korean.trim()
            if (candidate.isEmpty() || candidate.contains('/')) continue
            if (candidate.length > 12) continue
            if (!seen.add(normalize(candidate))) continue
            distractors.add(candidate)
        }
        if (distractors.size < 3) return null
        val options = (distractors + korean).shuffled(rng)
        return GrammarQuestion(
            pointId = "chapter-$chapter-picture",
            type = GrammarQuestionType.PICTURE,
            prompt = "तस्विरमा देखिएको कुरालाई कोरियालीमा के भनिन्छ?",
            promptSub = "",
            options = options,
            correctIndex = options.indexOf(korean),
            explanationNe = if (nepali.isNotEmpty()) {
                "तस्विरको शब्द ‘$korean’ हो, अर्थ ‘$nepali’। " +
                    "यो अध्याय $chapter को शब्द हो।"
            } else {
                "तस्विरको शब्द ‘$korean’ हो। यो अध्याय $chapter को शब्द हो।"
            },
            imageAsset = "picture/chapter-" +
                chapter.toString().padStart(2, '0') + ".jpg.b64",
        )
    }

    private val PICTURE_WORDS: Map<Int, String> = mapOf(1 to "한국", 2 to "연필", 3 to "침대", 4 to "밥", 5 to "날짜", 6 to "시간", 7 to "눈", 8 to "집", 9 to "비빔밥", 10 to "과일", 11 to "종이", 12 to "버스", 13 to "축구", 14 to "의자", 15 to "운동화", 16 to "아파트", 17 to "호텔", 18 to "기타", 19 to "레몬", 20 to "스마트폰", 21 to "약", 22 to "마스크", 23 to "우표", 24 to "은행", 25 to "컴퓨터", 26 to "한옥", 27 to "국기", 28 to "한복", 29 to "도서관", 30 to "경기장", 31 to "넥타이", 32 to "계단", 33 to "동료", 34 to "표정", 35 to "작업대", 36 to "파렛트", 37 to "스위치", 38 to "스패너", 39 to "망치", 40 to "자", 41 to "원사", 42 to "대패", 43 to "시멘트", 44 to "호스", 45 to "삽", 46 to "소", 47 to "그물", 48 to "프로펠러", 49 to "광부", 50 to "나무", 51 to "수건", 52 to "통조림", 53 to "경고표지", 54 to "귀마개", 55 to "안전모", 56 to "소화기", 57 to "제조업", 58 to "임금", 59 to "여권", 60 to "병원")

    private fun normalize(text: String): String =
        text.lowercase().filter { it.isLetterOrDigit() }
}
