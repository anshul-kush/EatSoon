package com.eatsoon.app

import com.eatsoon.app.domain.normalize.ProductNameNormalizer
import org.junit.Assert.assertEquals
import org.junit.Test

class ProductNameNormalizerTest {
    @Test
    fun normalizesCasingSpacingAndEdgePunctuation() {
        assertEquals("soyabean", ProductNameNormalizer.normalize("Soyabean"))
        assertEquals("soyabean", ProductNameNormalizer.normalize("  soyabean  "))
        assertEquals("soyabean", ProductNameNormalizer.normalize("SOYABEAN!"))
        assertEquals("whole milk", ProductNameNormalizer.normalize("  Whole   Milk "))
        assertEquals("Whole Milk", ProductNameNormalizer.cleanDisplay("  Whole   Milk "))
    }
}
