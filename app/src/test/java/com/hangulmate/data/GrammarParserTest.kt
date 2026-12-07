package com.hangulmate.data

import com.hangulmate.data.repository.GrammarJsonParser
import com.hangulmate.domain.model.ExampleSource
import com.hangulmate.domain.model.PersonRule
import com.hangulmate.domain.model.TenseRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Grammar-seed parser tests, fed by the REAL seed file copied to
 * `app/src/test/resources/grammar_seed.json` (hermetic — no asset
 * access), mirroring [SeedImportTest]. Guards the v0.3+extras shape: 157
 * points, 60/60/37 per book (1/2/extras), and the honest NOT_STATED mapping for rules the
 * book does not state.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GrammarParserTest {

    private fun realSeedJson(): String =
        javaClass.classLoader.getResourceAsStream("grammar_seed.json")!!
            .bufferedReader().readText()

    @Test
    fun realSeed_parsesAll157Points() = runTest {
        val parsed = GrammarJsonParser.parse(realSeedJson())

        assertEquals(157, parsed.points.size)
        assertEquals(0, parsed.skipped)
        assertEquals(60, parsed.points.count { it.book == 1 })
        assertEquals(60, parsed.points.count { it.book == 2 })
        assertEquals(37, parsed.points.count { it.book == 3 })
        assertEquals(157, parsed.points.map { it.id }.toSet().size)
        assertTrue(parsed.points.all { it.examples.isNotEmpty() })
        assertTrue(parsed.points.filter { it.book == 3 }.all { point ->
            point.keyPoints.any { it.ne.startsWith("पछिको वाक्य:") }
        })
    }

    @Test
    fun realSeed_firstPointMatchesBook() = runTest {
        val first = GrammarJsonParser.parse(realSeedJson()).points.first()

        assertEquals("G-B1-U01-01", first.id)
        assertEquals(1, first.book)
        assertEquals(1, first.unit)
        assertEquals("입니다 / 입니까?", first.form)
        assertEquals(TenseRule.YES, first.tensePast)
        assertEquals(PersonRule.ALL, first.person)
        assertEquals(3, first.examples.size)
        assertEquals(ExampleSource.AUTHORED, first.examples.first().source)
        assertTrue(first.meaningNe.isNotBlank())
    }

    @Test
    fun realSeed_notStatedRulesStayNotStated() = runTest {
        val points = GrammarJsonParser.parse(realSeedJson()).points

        val silentTense = points.first { it.id == "G-B1-U01-02" }
        assertEquals(TenseRule.NOT_STATED, silentTense.tensePast)

        val silentPerson = points.first { it.id == "G-B1-U17-02" }
        assertEquals(PersonRule.NOT_STATED, silentPerson.person)
    }

    @Test
    fun realSeed_bookExamplesKeepTheirSource() = runTest {
        val points = GrammarJsonParser.parse(realSeedJson()).points
        val withBookExample = points.first { it.id == "G-B1-U22-02" }

        assertTrue(withBookExample.examples.any { it.source == ExampleSource.BOOK })
    }

    @Test
    fun emptyObject_parsesToZeroPoints() = runTest {
        val parsed = GrammarJsonParser.parse("{}")

        assertEquals(0, parsed.points.size)
        assertEquals(0, parsed.skipped)
    }

    @Test
    fun malformedEntriesAreSkippedNotFatal() = runTest {
        val json = """
            {"entries": [
              {"id": "", "form": "입니다"},
              {"form": "-아/어요"},
              {"id": "G-TEST-01", "form": "-고 싶다", "book": 1, "unit": 5,
               "tense_past": "maybe", "person": "everyone",
               "examples": [{"ko": "가고 싶어요.", "source": "book"}]}
            ]}
        """.trimIndent()
        val parsed = GrammarJsonParser.parse(json)

        assertEquals(1, parsed.points.size)
        assertEquals(2, parsed.skipped)
        val point = parsed.points.single()
        assertEquals("G-TEST-01", point.id)
        // Unknown rule values fall back to NOT_STATED, never to an invention.
        assertEquals(TenseRule.NOT_STATED, point.tensePast)
        assertEquals(PersonRule.NOT_STATED, point.person)
        assertEquals(ExampleSource.BOOK, point.examples.single().source)
        assertNull(parsed.points.singleOrNull { it.id == "" })
    }

    @Test
    fun gloss_mergesById_andMalformedGlossIsIgnored() = runTest {
        val json = """
            {"entries": [
              {"id": "G-TEST-01", "form": "-는 바람에", "book": 1, "unit": 20},
              {"id": "G-TEST-02", "form": "-고 싶다", "book": 1, "unit": 5}
            ]}
        """.trimIndent()
        val gloss = """{"G-TEST-01": "एको कारणले"}"""

        val parsed = GrammarJsonParser.parse(json, gloss)
        assertEquals("एको कारणले", parsed.points[0].glossNe)
        assertEquals("", parsed.points[1].glossNe)

        // A malformed gloss file means no glosses, never a failed load.
        val noGloss = GrammarJsonParser.parse(json, "not json")
        assertEquals(2, noGloss.points.size)
        assertTrue(noGloss.points.all { it.glossNe.isEmpty() })
    }

    @Test
    fun realGloss_everySeedPointGetsNonBlankGloss() = runTest {
        val glossJson = javaClass.classLoader
            .getResourceAsStream("grammar_gloss.json")!!
            .bufferedReader().readText()
        val parsed = GrammarJsonParser.parse(realSeedJson(), glossJson)

        assertEquals(157, parsed.points.size)
        assertTrue(
            "points missing gloss: " +
                parsed.points.filter { it.glossNe.isBlank() }.map { it.id },
            parsed.points.all { it.glossNe.isNotBlank() },
        )
    }
}
