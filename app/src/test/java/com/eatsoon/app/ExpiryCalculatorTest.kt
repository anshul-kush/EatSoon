package com.eatsoon.app

import com.eatsoon.app.domain.expiry.ExpiryBucket
import com.eatsoon.app.domain.expiry.ExpiryCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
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
}
