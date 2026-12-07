package com.hangulmate.data.repository

import com.hangulmate.domain.model.BookChapterContent
import com.hangulmate.domain.model.BookItem
import com.hangulmate.domain.model.BookSection
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure parser for one bundled chapter file (`assets/book/chapter-NN.json`):
 *
 * ```
 * {chapter, title_ko, title_ne,
 *  sections: [{type, title_ko, title_ne, items: [{korean, nepali}]}]}
 * ```
 *
 * Uses org.json like GrammarJsonParser — no extra dependency — and
 * never crashes on malformed input: blank items and empty sections are
 * dropped, and a file with no usable section parses to null (the
 * chapter then shows as unavailable instead of opening an empty
 * reader). Kept separate from the repository so unit tests can feed it
 * JSON as a string, with no asset access.
 */
object BookJsonParser {

    fun parse(json: String, fallbackChapter: Int): BookChapterContent? {
        val root = try {
            JSONObject(json)
        } catch (e: Exception) {
            return null
        }
        val sections = parseSections(root.optJSONArray("sections"))
        if (sections.isEmpty()) return null
        val chapter = root.optInt("chapter", fallbackChapter)
        return BookChapterContent(
            chapter = if (chapter in 1..60) chapter else fallbackChapter,
            titleKo = root.optString("title_ko").trim(),
            titleNe = root.optString("title_ne").trim(),
            sections = sections,
        )
    }

    private fun parseSections(array: JSONArray?): List<BookSection> {
        if (array == null) return emptyList()
        val out = mutableListOf<BookSection>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val items = parseItems(obj.optJSONArray("items"))
            if (items.isEmpty()) continue
            out += BookSection(
                type = obj.optString("type").trim(),
                titleKo = obj.optString("title_ko").trim(),
                titleNe = obj.optString("title_ne").trim(),
                items = items,
            )
        }
        return out
    }

    private fun parseItems(array: JSONArray?): List<BookItem> {
        if (array == null) return emptyList()
        val out = mutableListOf<BookItem>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val korean = obj.optString("korean").trim()
            val nepali = obj.optString("nepali").trim()
            if (korean.isEmpty() && nepali.isEmpty()) continue
            // Chapter files carry each section's printed header as an
            // item too (no Korean, Nepali = the section name). The
            // reader already shows that name as the section header,
            // so the duplicate card is dropped.
            if (korean.isEmpty() && nepali in SECTION_HEADER_NEPALI) continue
            out += BookItem(korean = korean, nepali = nepali)
        }
        return out
    }

    /** Nepali section names as printed in the book. */
    private val SECTION_HEADER_NEPALI = setOf(
        "शब्दावली",
        "व्याकरण",
        "संवाद",
        "संस्कृति र जानकारी",
        "उच्चारण",
        "पढाइ",
        "सुनाइ",
        "उपयोगी अभिव्यक्ति",
    )
}
