package com.eatsoon.app

import com.eatsoon.app.domain.expiry.ExpiryBucket
import com.eatsoon.app.domain.expiry.ExpiryCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ExpiryCalculatorTest {
    @Test
    fun decemberToJanuaryRolloverWorks() {
        val dec2026 = YearMonth.of(2026, 12)
        assertEquals(ExpiryBucket.EXPIRED, ExpiryCalculator.classify(2026, 11, dec2026))
        assertEquals(ExpiryBucket.THIS_MONTH, ExpiryCalculator.classify(2026, 12, dec2026))
        assertEquals(ExpiryBucket.NEXT_MONTH, ExpiryCalculator.classify(2027, 1, dec2026))
        assertEquals(ExpiryBucket.SAFE, ExpiryCalculator.classify(2027, 2, dec2026))
    }

    @Test
    fun soybeansEscalatesAcrossMonths() {
        assertEquals(ExpiryBucket.SAFE, ExpiryCalculator.classify(2027, 2, YearMonth.of(2026, 12)))
        assertEquals(ExpiryBucket.NEXT_MONTH, ExpiryCalculator.classify(2027, 2, YearMonth.of(2027, 1)))
        assertEquals(ExpiryBucket.THIS_MONTH, ExpiryCalculator.classify(2027, 2, YearMonth.of(2027, 2)))
        assertEquals(ExpiryBucket.EXPIRED, ExpiryCalculator.classify(2027, 2, YearMonth.of(2027, 3)))
    }

    @Test
    fun mmYyMaskAndValidation() {
        assertEquals("01", ExpiryCalculator.formatMmYyInputMask("01"))
        assertEquals("01/2", ExpiryCalculator.formatMmYyInputMask("012"))
        assertEquals("01/28", ExpiryCalculator.formatMmYyInputMask("0128"))
        assertEquals("01/28", ExpiryCalculator.formatMmYyInputMask("01/2899"))
        assertEquals(2028 to 1, ExpiryCalculator.parseMMYY("01/28"))
        assertNull(ExpiryCalculator.parseMMYY("00/28"))
        assertNull(ExpiryCalculator.parseMMYY("13/28"))
        assertNull(ExpiryCalculator.parseMMYY("1/28"))
    }

    @Test
    fun addsShelfLifeMonthsToMfgDate() {
        // Razor blade example: MFG 01/27 + Best before 36 months -> 01/30
        assertEquals(2030 to 1, ExpiryCalculator.addMonths(2027, 1, 36))
        // Rollover across years: MFG 10/26 + 6 months -> 04/27
        assertEquals(2027 to 4, ExpiryCalculator.addMonths(2026, 10, 6))
        // MFG 02/27 + 18 months -> 08/28
        assertEquals(2028 to 8, ExpiryCalculator.addMonths(2027, 2, 18))
    }

    @Test
    fun parsesAndMasksDdMmYyAndDetectsTwoWeekWindow() {
        val today = LocalDate.of(2026, 12, 28)
        assertEquals("30/12/26", ExpiryCalculator.formatDdMmYyInputMask("301226"))
        assertEquals(LocalDate.of(2026, 12, 30), ExpiryCalculator.parseDDMMYY("30/12/26"))
        assertNull(ExpiryCalculator.parseDDMMYY("30/02/27"))
        assertNull(ExpiryCalculator.parseDDMMYY("32/01/27"))

        // Existing MM/YY converted to 1st of month: 01/27 -> 01/01/27 (4 days away from Dec 28)
        assertEquals(ExpiryBucket.THIS_MONTH, ExpiryCalculator.classify(2027, 1, 1, today))
        assertEquals("4d left", ExpiryCalculator.badgeLabel(2027, 1, 1, today))
        assertEquals(true, ExpiryCalculator.isWithinNextTwoWeeks(2027, 1, 1, today))

        // 14 days away (Jan 11) is within the daily 8 AM window
        assertEquals(true, ExpiryCalculator.isWithinNextTwoWeeks(2027, 1, 11, today))
        assertEquals("14d left", ExpiryCalculator.badgeLabel(2027, 1, 11, today))

        // 15 days away (Jan 12) is outside the 14-day window
        assertEquals(false, ExpiryCalculator.isWithinNextTwoWeeks(2027, 1, 12, today))
        assertEquals(ExpiryBucket.NEXT_MONTH, ExpiryCalculator.classify(2027, 1, 12, today))

        // Expired yesterday inside current month
        assertEquals(ExpiryBucket.EXPIRED, ExpiryCalculator.classify(2026, 12, 27, today))
    }

    @Test
    fun parsesAndFormatsOptionalPrice() {
        assertNull(ExpiryCalculator.parsePriceInput(""))
        assertNull(ExpiryCalculator.parsePriceInput("   "))
        assertNull(ExpiryCalculator.parsePriceInput("-5"))
        assertNull(ExpiryCalculator.parsePriceInput("abc"))
        assertEquals(120.0, ExpiryCalculator.parsePriceInput("120")!!, 0.001)
        assertEquals(49.5, ExpiryCalculator.parsePriceInput("49.50")!!, 0.001)
        assertEquals("$120", ExpiryCalculator.formatPrice(120.0, java.util.Locale.US))
        assertEquals("$49.50", ExpiryCalculator.formatPrice(49.5, java.util.Locale.US))
    }
}
