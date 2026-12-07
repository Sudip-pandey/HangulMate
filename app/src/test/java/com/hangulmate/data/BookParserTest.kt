package com.hangulmate.data

import com.hangulmate.data.repository.BookCatalog
import com.hangulmate.data.repository.BookJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Book chapter parser + catalog tests. The parser is fed inline JSON in
 * the bundled chapter shape (`assets/book/chapter-NN.json`); malformed
 * or empty content must parse to null so the chapter shows as
 * unavailable instead of opening an empty reader.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BookParserTest {

    @Test
    fun parse_wellFormedChapter() {
        val json = """
            {
              "chapter": 26,
              "title_ko": "한국의 주거 문화와 음식 문화",
              "title_ne": "कोरियाको आवास संस्कृति र खाना संस्कृति",
              "sections": [
                {
                  "type": "vocabulary",
                  "title_ko": "어휘",
                  "title_ne": "शब्दावली",
                  "items": [
                    {"korean": "한옥", "nepali": "hanok (परम्परागत कोरियाली घर)"},
                    {"korean": "지붕", "nepali": "छाना"}
                  ]
                },
                {
                  "type": "culture",
                  "title_ko": "문화와 정보",
                  "title_ne": "संस्कृति र जानकारी",
                  "items": [
                    {"korean": "긴 문단", "nepali": "लामो अनुच्छेद"}
                  ]
                }
              ]
            }
        """.trimIndent()

        val parsed = BookJsonParser.parse(json, fallbackChapter = 26)

        assertEquals(26, parsed?.chapter)
        assertEquals("한국의 주거 문화와 음식 문화", parsed?.titleKo)
        assertEquals(2, parsed?.sections?.size)
        assertEquals(2, parsed?.sections?.get(0)?.items?.size)
        assertEquals("छाना", parsed?.sections?.get(0)?.items?.get(1)?.nepali)
    }

    @Test
    fun parse_blankItemsAndEmptySectionsDropped() {
        val json = """
            {
              "chapter": 5,
              "sections": [
                {"type": "vocabulary", "items": [
                  {"korean": "", "nepali": ""},
                  {"korean": "날짜", "nepali": "मिति"}
                ]},
                {"type": "grammar", "items": []}
              ]
            }
        """.trimIndent()

        val parsed = BookJsonParser.parse(json, fallbackChapter = 5)

        assertEquals(1, parsed?.sections?.size)
        assertEquals(1, parsed?.sections?.get(0)?.items?.size)
    }

    @Test
    fun parse_sectionHeaderItemsDropped() {
        // Chapter files repeat the printed section header as an item
        // (no Korean, Nepali = section name); the reader shows it as
        // the header, so the duplicate must not become a card.
        val json = """
            {"chapter": 26, "sections": [
              {"type": "vocabulary", "items": [
                {"korean": "", "nepali": "शब्दावली"},
                {"korean": "지붕", "nepali": "छाना"}
              ]},
              {"type": "reading", "items": [
                {"korean": "", "nepali": "पढाइ"}
              ]}
            ]}
        """.trimIndent()

        val parsed = BookJsonParser.parse(json, fallbackChapter = 26)

        assertEquals(1, parsed?.sections?.size)
        assertEquals(1, parsed?.sections?.get(0)?.items?.size)
        assertEquals("지붕", parsed?.sections?.get(0)?.items?.get(0)?.korean)
    }

    @Test
    fun parse_malformedOrEmptyIsNull() {
        assertNull(BookJsonParser.parse("not json", fallbackChapter = 1))
        assertNull(BookJsonParser.parse("{}", fallbackChapter = 1))
        assertNull(
            BookJsonParser.parse(
                """{"chapter": 1, "sections": []}""",
                fallbackChapter = 1,
            ),
        )
    }

    @Test
    fun parse_missingChapterNumberFallsBack() {
        val json = """
            {"sections": [
              {"type": "vocabulary", "items": [
                {"korean": "은행", "nepali": "बैंक"}
              ]}
            ]}
        """.trimIndent()

        assertEquals(24, BookJsonParser.parse(json, fallbackChapter = 24)?.chapter)
    }

    @Test
    fun catalog_hasAll60ChaptersWithTitles() {
        assertEquals(60, BookCatalog.chapters.size)
        assertEquals((1..60).toList(), BookCatalog.chapters.map { it.number })
        assertTrue(
            BookCatalog.chapters.all {
                it.titleKo.isNotBlank() && it.titleNe.isNotBlank() &&
                    it.titleEn.isNotBlank()
            },
        )
        assertEquals(30, BookCatalog.chapters.count { it.book == 1 })
        assertEquals(30, BookCatalog.chapters.count { it.book == 2 })
    }
}
