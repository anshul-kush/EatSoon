package com.eatsoon.app

import com.eatsoon.app.domain.ocr.ExpiryDateParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class ExpiryDateParserTest {
    private val refNow = YearMonth.of(2026, 12)

    @Test
    fun prefersExpOverPkd() {
        val text = """
            PKD 08/26
            EXP 02/27
            BATCH #A491
        """.trimIndent()
        val candidates = ExpiryDateParser.extractCandidates(text, refNow)
        assertTrue(candidates.isNotEmpty())
        assertEquals(2027, candidates.first().year)
        assertEquals(2, candidates.first().month)
        assertEquals("EXP Match", candidates.first().label)
    }

    @Test
    fun parsesNamedMonthAndIsoFormats() {
        val named = ExpiryDateParser.extractCandidates("BEST BEFORE FEB 2027", refNow)
        assertEquals(2027, named.first().year)
        assertEquals(2, named.first().month)

        val iso = ExpiryDateParser.extractCandidates("USE BY 2028-05-14", refNow)
        assertEquals(2028, iso.first().year)
        assertEquals(5, iso.first().month)
    }

    @Test
    fun ignoresInvalidMonths() {
        val bad = ExpiryDateParser.extractCandidates("EXP 15/27 CODE 99/99", refNow)
        assertTrue(bad.isEmpty())
    }

    @Test
    fun doesNotMatchTrailingDayAsMonthYearInsideIsoDate() {
        val candidates = ExpiryDateParser.extractCandidates("USE BY 2027-02-28", refNow)
        assertEquals(1, candidates.size)
        assertEquals(2027, candidates.first().year)
        assertEquals(2, candidates.first().month)
    }
}
