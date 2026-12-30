package com.hangulmate.domain.grammar

import com.hangulmate.domain.model.GrammarPoint
import kotlin.random.Random

/** Kinds of practice question generated from one grammar point's seed data. */
enum class GrammarQuestionType {
    MEANING,
    EXAMPLE_MEANING,
    TRANSLATE_TO_KOREAN,
    FILL_BLANK,
    CORRECT_SENTENCE,
    STRUCTURE,
    KEY_POINT,
    LISTENING_MEANING,
    LISTENING_DICTATION,
    VOCAB_MEANING,
    VOCAB_KOREAN,
    LISTENING_WORD,
    PICTURE,
}

/**
 * One 4-option practice question. [explanationNe] is always Devanagari
 * Nepali and carries the grammar point's meaning, so a wrong answer
 * explains why, not just what the key was.
 */
data class GrammarQuestion(
    val pointId: String,
    val type: GrammarQuestionType,
    val prompt: String,
    val promptSub: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanationNe: String,
    /** Exact seed example sentence to speak with Korean TTS, if listening. */
    val audioText: String? = null,
    /** Bundled asset image path for picture questions, if any. */
    val imageAsset: String? = null,
)

/**
 * Grammar search matching: Korean form, Nepali gloss/meaning, English
 * meaning, unit titles, structure, and chapter/unit number. A purely
 * numeric query matches that chapter exactly ("5" = chapter 5 only);
 * "chapter 5" / "unit 5" also work.
 */
object GrammarSearch {

    fun matches(point: GrammarPoint, rawQuery: String): Boolean {
        val query = rawQuery.trim().lowercase()
        if (query.isEmpty()) return true
        val chapter = chapterOf(point)
        if (query.all { it.isDigit() }) {
            return chapter == query.toIntOrNull()
        }
        if (query == "chapter $chapter" || query == "unit $chapter" ||
            query == "अध्याय $chapter" || query == "एकाइ $chapter"
        ) {
            return true
        }
        return point.form.lowercase().contains(query) ||
            point.glossNe.lowercase().contains(query) ||
            point.meaningNe.lowercase().contains(query) ||
            point.meaningEn.lowercase().contains(query) ||
            point.meaningKo.lowercase().contains(query) ||
            point.unitTitle.lowercase().contains(query) ||
            point.unitTitleEn.lowercase().contains(query) ||
            point.structure.lowercase().contains(query)
    }

    /** Book 1 units are chapters 1-30, Book 2 units are chapters 31-60. */
    fun chapterOf(point: GrammarPoint): Int = point.unit
}

/**
 * Builds practice questions purely from bundled seed data — no invented
 * Korean. Every question's correct option is copied from the target
 * point (its gloss, an example sentence/translation, its structure, or
 * a key condition); distractors come from other points and are filtered
 * for distinctness and low text overlap with the key, so exactly one
 * option is correct. Deterministic per (point, seed): retry passes a
 * new seed for a reshuffled set.
 */
object GrammarPracticeGenerator {

    const val QUESTIONS_PER_POINT = 6
    const val QUESTIONS_PER_CHAPTER_POINT = 5

    fun questionsForPoint(
        point: GrammarPoint,
        allPoints: List<GrammarPoint>,
        seed: Int = 0,
    ): List<GrammarQuestion> {
        val rng = Random(point.id.hashCode() * 31 + seed)
        val pool = allPoints.filter { it.id != point.id }.shuffled(rng)

        val builders: List<() -> GrammarQuestion?> = listOf(
            { meaningQuestion(point, pool, rng) },
            { listeningMeaningQuestion(point, pool, rng, exampleIndex = 0) },
            { fillBlankQuestion(point, pool, rng) },
            { listeningDictationQuestion(point, pool, rng) },
            { exampleMeaningQuestion(point, pool, rng, exampleIndex = 0) },
            { correctSentenceQuestion(point, pool, rng) },
            { translateQuestion(point, pool, rng, exampleIndex = 1) },
            { structureQuestion(point, pool, rng) },
            { keyPointQuestion(point, pool, rng) },
            { exampleMeaningQuestion(point, pool, rng, exampleIndex = 2) },
            { translateQuestion(point, pool, rng, exampleIndex = 0) },
            { exampleMeaningQuestion(point, pool, rng, exampleIndex = 1) },
            { translateQuestion(point, pool, rng, exampleIndex = 2) },
        )

        // Rotate the starting type by seed so retry feels different,
        // then take the first valid questions until the set is full.
        val rotated = builders.drop(seed.mod(builders.size)) +
            builders.take(seed.mod(builders.size))
        val questions = mutableListOf<GrammarQuestion>()
        val seenPrompts = mutableSetOf<String>()
        for (build in rotated) {
            if (questions.size >= QUESTIONS_PER_POINT) break
            val question = build() ?: continue
            if (!seenPrompts.add(question.prompt + "|" + question.promptSub)) continue
            questions.add(question)
        }
        return questions
    }

    /** Chapter 1-60: both grammar points of the chapter, interleaved. */
    fun questionsForChapter(
        chapter: Int,
        allPoints: List<GrammarPoint>,
        seed: Int = 0,
    ): List<GrammarQuestion> {
        val chapterPoints = allPoints
            .filter { it.book in 1..2 && it.unit == chapter }
            .sortedBy { it.id }
        if (chapterPoints.isEmpty()) return emptyList()
        val perPoint = chapterPoints.map { point ->
            questionsForPoint(point, allPoints, seed)
                .take(QUESTIONS_PER_CHAPTER_POINT)
        }
        val interleaved = mutableListOf<GrammarQuestion>()
        val maxSize = perPoint.maxOf { it.size }
        for (index in 0 until maxSize) {
            for (list in perPoint) {
                if (index < list.size) interleaved.add(list[index])
            }
        }
        return interleaved
    }

    /** Chapter listening set: hear the sentence, choose meaning/form. */
    fun listeningQuestionsForChapter(
        chapter: Int,
        allPoints: List<GrammarPoint>,
        seed: Int = 0,
    ): List<GrammarQuestion> {
        val chapterPoints = allPoints
            .filter { it.book in 1..2 && it.unit == chapter }
            .sortedBy { it.id }
        if (chapterPoints.isEmpty()) return emptyList()
        val perPoint = chapterPoints.map { point ->
            val rng = Random(point.id.hashCode() * 17 + seed)
            val pool = allPoints.filter { it.id != point.id }.shuffled(rng)
            val questions = mutableListOf<GrammarQuestion>()
            listeningDictationQuestion(point, pool, rng)?.let { questions.add(it) }
            for (index in 0..2) {
                listeningMeaningQuestion(point, pool, rng, index)
                    ?.let { questions.add(it) }
            }
            var variant = 1
            while (questions.size < QUESTIONS_PER_CHAPTER_POINT &&
                variant <= 3
            ) {
                listeningMeaningQuestion(
                    point,
                    pool,
                    rng,
                    variant - 1,
                    variant = variant,
                )?.let { questions.add(it) }
                variant += 1
            }
            questions.take(QUESTIONS_PER_CHAPTER_POINT)
        }
        val interleaved = mutableListOf<GrammarQuestion>()
        val maxSize = perPoint.maxOf { it.size }
        for (index in 0 until maxSize) {
            for (list in perPoint) {
                if (index < list.size) interleaved.add(list[index])
            }
        }
        return interleaved
    }

    // ---- Question builders -------------------------------------------

    private fun meaningQuestion(
        point: GrammarPoint,
        pool: List<GrammarPoint>,
        rng: Random,
    ): GrammarQuestion? {
        val correct = point.glossNe.trim()
        if (correct.isEmpty()) return null
        val distractors = pickDistractors(pool, correct) { it.glossNe.trim() }
            ?: return null
        return question(
            point = point,
            type = GrammarQuestionType.MEANING,
            prompt = "‘${point.form}’ को अर्थ के हो?",
            promptSub = "",
            correct = correct,
            distractors = distractors,
            explanationNe = explanation(point),
            rng = rng,
        )
    }

    private fun exampleMeaningQuestion(
        point: GrammarPoint,
        pool: List<GrammarPoint>,
        rng: Random,
        exampleIndex: Int,
    ): GrammarQuestion? {
        val example = point.examples.getOrNull(exampleIndex) ?: return null
        val correct = example.ne.trim()
        if (correct.isEmpty()) return null
        val distractors = pickDistractors(pool, correct) { other ->
            other.examples.firstOrNull()?.ne?.trim().orEmpty()
        } ?: return null
        return question(
            point = point,
            type = GrammarQuestionType.EXAMPLE_MEANING,
            prompt = example.ko,
            promptSub = "यस वाक्यको नेपाली अर्थ कुन हो?",
            correct = correct,
            distractors = distractors,
            explanationNe = "वाक्यको अर्थ: $correct ${explanation(point)}",
            rng = rng,
        )
    }

    private fun translateQuestion(
        point: GrammarPoint,
        pool: List<GrammarPoint>,
        rng: Random,
        exampleIndex: Int,
    ): GrammarQuestion? {
        val example = point.examples.getOrNull(exampleIndex) ?: return null
        val correct = example.ko.trim()
        if (correct.isEmpty() || example.ne.isBlank()) return null
        val distractors = pickDistractors(pool, correct) { other ->
            other.examples.firstOrNull()?.ko?.trim().orEmpty()
        } ?: return null
        return question(
            point = point,
            type = GrammarQuestionType.TRANSLATE_TO_KOREAN,
            prompt = example.ne,
            promptSub = "यसको कोरियाली वाक्य कुन हो? (‘${point.form}’ प्रयोग भएको)",
            correct = correct,
            distractors = distractors,
            explanationNe = "सही वाक्य: $correct ${explanation(point)}",
            rng = rng,
        )
    }

    private fun fillBlankQuestion(
        point: GrammarPoint,
        pool: List<GrammarPoint>,
        rng: Random,
    ): GrammarQuestion? {
        val cores = coreForms(point.form)
        if (cores.isEmpty()) return null
        for (example in point.examples) {
            val core = cores.firstOrNull { example.ko.contains(it) } ?: continue
            val blanked = example.ko.replaceFirst(core, "______")
            if (blanked == example.ko) continue
            val distractors = pickDistractors(pool, core) { other ->
                coreForms(other.form).firstOrNull().orEmpty()
            }?.filter { !example.ko.contains(it) } ?: continue
            if (distractors.size < 3) continue
            return question(
                point = point,
                type = GrammarQuestionType.FILL_BLANK,
                prompt = blanked,
                promptSub = "खाली ठाउँमा के आउँछ? अर्थ: ${example.ne}",
                correct = core,
                distractors = distractors,
                explanationNe = "पूरा वाक्य: ${example.ko} ${explanation(point)}",
                rng = rng,
            )
        }
        return null
    }

    private fun correctSentenceQuestion(
        point: GrammarPoint,
        pool: List<GrammarPoint>,
        rng: Random,
    ): GrammarQuestion? {
        val cores = coreForms(point.form)
        if (cores.isEmpty()) return null
        val example = point.examples.firstOrNull { ex ->
            cores.any { ex.ko.contains(it) }
        } ?: return null
        val correct = example.ko.trim()
        val distractors = pickDistractors(pool, correct) { other ->
            other.examples.firstOrNull { ex ->
                cores.none { ex.ko.contains(it) }
            }?.ko?.trim().orEmpty()
        } ?: return null
        return question(
            point = point,
            type = GrammarQuestionType.CORRECT_SENTENCE,
            prompt = "‘${point.form}’ प्रयोग भएको वाक्य कुन हो?",
            promptSub = "",
            correct = correct,
            distractors = distractors,
            explanationNe = "‘$correct’ मा ${point.form} प्रयोग भएको छ। " +
                explanation(point),
            rng = rng,
        )
    }

    private fun structureQuestion(
        point: GrammarPoint,
        pool: List<GrammarPoint>,
        rng: Random,
    ): GrammarQuestion? {
        val correct = point.structure.trim()
        if (correct.isEmpty()) return null
        val distractors = pickDistractors(pool, correct) { it.structure.trim() }
            ?: return null
        return question(
            point = point,
            type = GrammarQuestionType.STRUCTURE,
            prompt = "‘${point.form}’ कसरी जोडिन्छ (structure)?",
            promptSub = "",
            correct = correct,
            distractors = distractors,
            explanationNe = "‘${point.form}’ को संरचना: $correct " +
                explanation(point),
            rng = rng,
        )
    }

    private fun keyPointQuestion(
        point: GrammarPoint,
        pool: List<GrammarPoint>,
        rng: Random,
    ): GrammarQuestion? {
        val correct = point.keyPoints.firstOrNull()?.ne?.trim().orEmpty()
        if (correct.isEmpty()) return null
        val distractors = pickDistractors(pool, correct) { other ->
            other.keyPoints.firstOrNull()?.ne?.trim().orEmpty()
        }?.filter { !it.contains(point.form) } ?: return null
        if (distractors.size < 3) return null
        return question(
            point = point,
            type = GrammarQuestionType.KEY_POINT,
            prompt = "‘${point.form}’ बारे सही भनाइ कुन हो?",
            promptSub = "",
            correct = correct,
            distractors = distractors,
            explanationNe = explanation(point),
            rng = rng,
        )
    }

    private fun listeningMeaningQuestion(
        point: GrammarPoint,
        pool: List<GrammarPoint>,
        rng: Random,
        exampleIndex: Int,
        variant: Int = 0,
    ): GrammarQuestion? {
        val example = point.examples.getOrNull(exampleIndex) ?: return null
        val correct = example.ne.trim()
        if (correct.isEmpty()) return null
        val rotatedPool = if (variant == 0) pool else pool.drop(40) + pool.take(40)
        val distractors = pickDistractors(rotatedPool, correct) { other ->
            other.examples.firstOrNull()?.ne?.trim().orEmpty()
        } ?: return null
        return question(
            point = point,
            type = GrammarQuestionType.LISTENING_MEANING,
            prompt = "सुन्नुहोस् र सही अर्थ छान्नुहोस्।",
            promptSub = "",
            correct = correct,
            distractors = distractors,
            explanationNe = "वाक्य: ${example.ko} अर्थ: $correct " +
                explanation(point),
            rng = rng,
            audioText = example.ko,
        )
    }

    private fun listeningDictationQuestion(
        point: GrammarPoint,
        pool: List<GrammarPoint>,
        rng: Random,
    ): GrammarQuestion? {
        val cores = coreForms(point.form)
        if (cores.isEmpty()) return null
        for (example in point.examples) {
            val core = cores.firstOrNull { example.ko.contains(it) } ?: continue
            val blanked = example.ko.replaceFirst(core, "______")
            val distractors = pickDistractors(pool, core) { other ->
                coreForms(other.form).firstOrNull().orEmpty()
            }?.filter { !example.ko.contains(it) } ?: continue
            if (distractors.size < 3) continue
            return question(
                point = point,
                type = GrammarQuestionType.LISTENING_DICTATION,
                prompt = blanked,
                promptSub = "सुनेर खाली ठाउँमा आउने रूप छान्नुहोस्।",
                correct = core,
                distractors = distractors,
                explanationNe = "पूरा वाक्य: ${example.ko} " +
                    explanation(point),
                rng = rng,
                audioText = example.ko,
            )
        }
        return null
    }

    // ---- Helpers ------------------------------------------------------

    private fun explanation(point: GrammarPoint): String {
        val gloss = point.glossNe.trim()
        val meaning = point.meaningNe.trim().take(240)
        return buildString {
            append("‘").append(point.form).append("’")
            if (gloss.isNotEmpty()) {
                append(" को अर्थ ‘").append(gloss).append("’ हो। ")
            } else {
                append("। ")
            }
            append(meaning)
        }.trim()
    }

    /**
     * Core Korean tokens of a form like "-아야/어야 되다" or
     * "입니다 / 입니까?" — at least 2 syllables, so blanking/recognition
     * questions stay unambiguous.
     */
    internal fun coreForms(form: String): List<String> =
        form.split('/', ' ', ',', '(', ')', '~')
            .map { it.trim().trim('-', '.', '?', '!', '…') }
            .filter { token ->
                token.length >= 2 && token.all { it in '가'..'힣' }
            }
            .distinct()

    /**
     * Three distractors from other points: non-blank, distinct from the
     * key and each other, and with low word overlap with the key (so a
     * near-synonym gloss/translation cannot also be correct).
     */
    private fun pickDistractors(
        pool: List<GrammarPoint>,
        correct: String,
        extract: (GrammarPoint) -> String,
    ): List<String>? {
        val picked = mutableListOf<String>()
        val seen = mutableSetOf(normalize(correct))
        for (other in pool) {
            if (picked.size >= 3) break
            val candidate = extract(other).trim()
            if (candidate.isEmpty()) continue
            if (!seen.add(normalize(candidate))) continue
            if (overlap(candidate, correct) >= 0.5) continue
            picked.add(candidate)
        }
        return if (picked.size == 3) picked else null
    }

    private fun normalize(text: String): String =
        text.lowercase().filter { it.isLetterOrDigit() }

    private fun overlap(a: String, b: String): Double {
        val wordsA = a.lowercase().split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.isNotEmpty() }.toSet()
        val wordsB = b.lowercase().split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.isNotEmpty() }.toSet()
        if (wordsA.isEmpty() || wordsB.isEmpty()) return 0.0
        val common = wordsA.intersect(wordsB).size
        return common.toDouble() / minOf(wordsA.size, wordsB.size)
    }

    private fun question(
        point: GrammarPoint,
        type: GrammarQuestionType,
        prompt: String,
        promptSub: String,
        correct: String,
        distractors: List<String>,
        explanationNe: String,
        rng: Random,
        audioText: String? = null,
    ): GrammarQuestion {
        val options = (distractors + correct).shuffled(rng)
        return GrammarQuestion(
            pointId = point.id,
            type = type,
            prompt = prompt,
            promptSub = promptSub,
            options = options,
            correctIndex = options.indexOf(correct),
            explanationNe = explanationNe,
            audioText = audioText,
        )
    }
}
