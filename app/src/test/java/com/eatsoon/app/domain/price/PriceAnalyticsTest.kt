package com.eatsoon.app.domain.price

import com.eatsoon.app.data.local.PriceEntryWithProduct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PriceAnalyticsTest {

    private fun entry(
        id: String,
        productId: String = "p1",
        name: String = "Toor Dal",
        date: String,
        price: Double,
        qty: Int = 1,
        size: Double? = 1.0,
        unit: String? = "kg",
        store: String? = "DMart",
        section: String? = "Pantry",
        itemId: String? = null
    ) = PriceEntryWithProduct(
        id = id,
        productId = productId,
        displayName = name,
        normalizedName = name.lowercase(),
        inventoryItemId = itemId,
        purchasedAt = date,
        unitPricePaid = price,
        quantity = qty,
        totalPaid = price * qty,
        packSize = size,
        packUnit = unit,
        normalizedUnitPrice = PriceAnalytics.normalizeUnit(size, unit, price).pricePerBaseUnit,
        storeName = store,
        sectionTag = section,
        notes = "",
        createdAt = "${date}T10:00:00Z"
    )

    @Test
    fun normalizeUnit_convertsGramsAndMillilitersProperly() {
        val grams = PriceAnalytics.normalizeUnit(500.0, "g", 60.0)
        assertEquals(120.0, grams.pricePerBaseUnit, 0.001)
        assertEquals("kg", grams.baseUnit)
        assertEquals("weight", grams.compatGroup)

        val ml = PriceAnalytics.normalizeUnit(500.0, "ml", 34.0)
        assertEquals(68.0, ml.pricePerBaseUnit, 0.001)
        assertEquals("L", ml.baseUnit)
        assertEquals("vol", ml.compatGroup)

        val noPack = PriceAnalytics.normalizeUnit(null, null, 150.0)
        assertEquals(150.0, noPack.pricePerBaseUnit, 0.001)
        assertEquals("pack", noPack.baseUnit)
    }

    @Test
    fun isShrinkflation_detectsSmallerPackAndRejectsNullOrCrossGroup() {
        assertTrue(PriceAnalytics.isShrinkflation(100.0, 1.0, "kg", 100.0, 900.0, "g"))
        assertFalse(PriceAnalytics.isShrinkflation(100.0, null, null, 100.0, 500.0, "g"))
        assertFalse(PriceAnalytics.isShrinkflation(100.0, 1.0, "kg", 100.0, 1.0, "L"))
        assertFalse(PriceAnalytics.isShrinkflation(100.0, 1.0, "kg", 110.0, 900.0, "g"))
    }

    @Test
    fun sanitizeDecimal_andParsePositiveDecimal_preventMultipleDots() {
        assertEquals("12.34", PriceAnalytics.sanitizeDecimal("12.3.4"))
        assertEquals("0.5", PriceAnalytics.sanitizeDecimal(".5"))
        assertNull(PriceAnalytics.parsePositiveDecimal("."))
        assertNull(PriceAnalytics.parsePositiveDecimal("0"))
        assertEquals(68.5, PriceAnalytics.parsePositiveDecimal("68.5")!!, 0.001)
    }

    @Test
    fun computeLiveFeedback_handlesTotalModeAndShrinkflation() {
        val prev = listOf(entry("e1", name = "Rolled Oats", date = "2026-09-01", price = 100.0, size = 1.0, unit = "kg"))
        val fbShrink = PriceAnalytics.computeLiveFeedback(
            rawPriceText = "200",
            priceMode = PriceMode.TOTAL,
            quantity = 2,
            rawPackSizeText = "900",
            packUnit = "g",
            previousEntries = prev
        )
        assertNotNull(fbShrink)
        assertEquals(100.0, fbShrink!!.perPackPrice, 0.001)
        assertEquals(200.0, fbShrink.totalPaid, 0.001)
        assertEquals(FeedbackTone.ORANGE, fbShrink.tone)
        assertTrue(fbShrink.text.contains("Shrinkflation"))
    }

    @Test
    fun computeDashboardSummary_calculatesSpendWeightedInflationAndStores() {
        val today = LocalDate.of(2026, 12, 30)
        val entries = listOf(
            entry("e1", productId = "p1", name = "Toor Dal", date = "2026-09-05", price = 100.0, qty = 1, store = "DMart"),
            entry("e2", productId = "p1", name = "Toor Dal", date = "2026-12-10", price = 120.0, qty = 1, store = "Blinkit"),
            entry("e3", productId = "p2", name = "Milk", date = "2026-10-05", price = 50.0, qty = 2, size = 1.0, unit = "L", store = "Local Dairy", section = "Fridge"),
            entry("e4", productId = "p2", name = "Milk", date = "2026-12-20", price = 50.0, qty = 2, size = 1.0, unit = "L", store = "Local Dairy", section = "Fridge")
        )
        val summary = PriceAnalytics.computeDashboardSummary(entries, PricePeriod.SIX_MONTHS, PriceMoverSort.RISING, today)
        assertEquals(420.0, summary.totalSpent, 0.01)
        assertEquals(2, summary.trackedCount)
        assertEquals("Toor Dal", summary.topRiser?.displayName)
        // Dal +20% weighted by 220, Milk 0% weighted by 200 -> 20 * 220 / 420 = 10.476%
        assertEquals(10.476, summary.weightedInflationPercent, 0.05)

        val dalStat = summary.movers.first { it.productId == "p1" }
        val stores = PriceAnalytics.computeStoreComparison(dalStat.compatibleEntries)
        assertEquals(2, stores.size)
        assertEquals("DMart", stores[0].storeName)
        assertEquals(20.0, stores[1].diffPercentFromCheapest, 0.01)
    }

    @Test
    fun computeItemTrendChip_comparesAgainstPrecedingEntrySafely() {
        val entries = listOf(
            entry("e1", date = "2026-09-01", price = 100.0, itemId = "i1"),
            entry("e2", date = "2026-10-01", price = 110.0, itemId = "i2")
        )
        assertNull(PriceAnalytics.computeItemTrendChip("i1", entries))
        val chip = PriceAnalytics.computeItemTrendChip("i2", entries)
        assertNotNull(chip)
        assertEquals("▲ +10%", chip!!.label)
        assertEquals(FeedbackTone.RED, chip.tone)
    }
}
