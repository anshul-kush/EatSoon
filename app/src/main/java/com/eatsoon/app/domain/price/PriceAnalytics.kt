package com.eatsoon.app.domain.price

import com.eatsoon.app.data.local.PriceEntryWithProduct
import com.eatsoon.app.domain.expiry.ExpiryCalculator
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Currency
import java.util.Locale
import kotlin.math.abs

enum class PriceMode(val label: String) {
    PER_PACK("Per Pack"),
    TOTAL("Total")
}

enum class PricePeriod(val label: String, val months: Int?) {
    THREE_MONTHS("3M", 3),
    SIX_MONTHS("6M", 6),
    ONE_YEAR("1Y", 12),
    ALL("All", null)
}

enum class PriceMoverSort(val label: String) {
    RISING("Rising"),
    DROPS("Drops"),
    FREQUENT("Most")
}

data class NormalizedPrice(
    val pricePerBaseUnit: Double,
    val baseUnit: String,     // kg | L | pc | pack
    val compatGroup: String   // weight | vol | pc | pack
)

data class EnrichedPriceEntry(
    val raw: PriceEntryWithProduct,
    val normalized: NormalizedPrice
)

data class ProductPriceStat(
    val productId: String,
    val displayName: String,
    val normalizedName: String,
    val allEntries: List<EnrichedPriceEntry>,
    val compatibleEntries: List<EnrichedPriceEntry>,
    val baseUnit: String,
    val first: EnrichedPriceEntry,
    val last: EnrichedPriceEntry,
    val totalSpend: Double,
    val changePercent: Double?,
    val lowest: Double,
    val highest: Double,
    val weightedAverage: Double,
    val purchaseCount: Int,
    val shrinkflationNote: String?,
    val fellBackToAll: Boolean = false
)

data class StoreAverage(
    val storeName: String,
    val averageUnitPrice: Double,
    val diffPercentFromCheapest: Double
)

data class MonthlySpendBucket(
    val yearMonth: YearMonth,
    val label: String,
    val totalSpend: Double,
    val bySection: Map<String, Double>
)

data class PricesDashboardSummary(
    val totalSpent: Double,
    val weightedInflationPercent: Double,
    val topRiser: ProductPriceStat?,
    val trackedCount: Int,
    val droppingCount: Int,
    val movers: List<ProductPriceStat>,
    val monthlyBars: List<MonthlySpendBucket>
)

enum class FeedbackTone { NEUTRAL, GREEN, ORANGE, RED }

data class LivePriceFeedback(
    val text: String,
    val tone: FeedbackTone,
    val perPackPrice: Double,
    val totalPaid: Double
)

data class TrendChip(
    val label: String,
    val tone: FeedbackTone
)

object PriceAnalytics {
    val PACK_UNITS = listOf("g", "kg", "ml", "L", "pc", "pack")

    fun sanitizeDecimal(raw: String, maxDecimals: Int = 2, maxIntDigits: Int = 8): String = buildString {
        var seenDot = false
        var decimals = 0
        for (ch in raw) {
            if (ch.isDigit()) {
                if (seenDot) {
                    if (decimals < maxDecimals) {
                        append(ch)
                        decimals++
                    }
                } else if (length < maxIntDigits) {
                    append(ch)
                }
            } else if (ch == '.' && !seenDot) {
                seenDot = true
                append(if (isEmpty()) "0." else ".")
            }
        }
    }

    fun parsePositiveDecimal(raw: String): Double? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed == ".") return null
        return trimmed.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
    }

    fun currencySymbol(locale: Locale = Locale.getDefault()): String =
        runCatching { Currency.getInstance(locale).symbol }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: "₹"

    fun formatCompactCurrency(amount: Double, locale: Locale = Locale.getDefault()): String {
        val sym = currencySymbol(locale)
        return when {
            amount >= 10_000 -> "$sym${"%.0f".format(Locale.US, amount / 1000.0)}k"
            amount >= 1_000 -> "$sym${"%.1f".format(Locale.US, amount / 1000.0)}k"
            else -> "$sym${Math.round(amount)}"
        }
    }

    fun formatShortIsoDate(isoDate: String): String {
        val date = runCatching { LocalDate.parse(isoDate.take(10)) }.getOrNull() ?: return isoDate
        val mon = date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
        val yr = "%02d".format(Locale.US, ((date.year % 100) + 100) % 100)
        return "${date.dayOfMonth} $mon '$yr"
    }

    fun normalizeUnit(
        packSize: Double?,
        packUnit: String?,
        unitPricePaid: Double
    ): NormalizedPrice {
        val size = packSize?.takeIf { it.isFinite() && it > 0.0 }
        val unit = packUnit?.trim()?.takeIf { it.isNotEmpty() }
        if (size == null || unit == null) {
            return NormalizedPrice(unitPricePaid, "pack", "pack")
        }
        return when (unit.lowercase(Locale.US)) {
            "g" -> NormalizedPrice((unitPricePaid / size) * 1000.0, "kg", "weight")
            "kg" -> NormalizedPrice(unitPricePaid / size, "kg", "weight")
            "ml" -> NormalizedPrice((unitPricePaid / size) * 1000.0, "L", "vol")
            "l" -> NormalizedPrice(unitPricePaid / size, "L", "vol")
            else -> NormalizedPrice(unitPricePaid / size, unit, unit.lowercase(Locale.US))
        }
    }

    private fun sizeInSmallestUnit(size: Double, unit: String): Double = when (unit.lowercase(Locale.US)) {
        "kg", "l" -> size * 1000.0
        else -> size
    }

    /**
     * Detects true shrinkflation: same sticker price per pack, strictly smaller pack weight/volume
     * within the same compatibility group. Guards against null/zero pack sizes (no false positives).
     */
    fun isShrinkflation(
        prevPrice: Double,
        prevSize: Double?,
        prevUnit: String?,
        curPrice: Double,
        curSize: Double?,
        curUnit: String?
    ): Boolean {
        if (prevSize == null || prevSize <= 0.0 || curSize == null || curSize <= 0.0) return false
        if (prevUnit.isNullOrBlank() || curUnit.isNullOrBlank()) return false
        val pn = normalizeUnit(prevSize, prevUnit, prevPrice)
        val cn = normalizeUnit(curSize, curUnit, curPrice)
        if (pn.compatGroup != cn.compatGroup || pn.compatGroup == "pack") return false
        val prevAmt = sizeInSmallestUnit(prevSize, prevUnit)
        val curAmt = sizeInSmallestUnit(curSize, curUnit)
        return abs(prevPrice - curPrice) < 0.01 && curAmt < prevAmt
    }

    fun isInPeriod(isoDate: String, period: PricePeriod, today: LocalDate = LocalDate.now()): Boolean {
        val months = period.months ?: return true
        val date = runCatching { LocalDate.parse(isoDate.take(10)) }.getOrNull() ?: return false
        val cutoff = YearMonth.from(today).minusMonths((months - 1).toLong()).atDay(1)
        return !date.isBefore(cutoff)
    }

    fun computeProductStat(
        entriesForProduct: List<PriceEntryWithProduct>,
        period: PricePeriod,
        today: LocalDate = LocalDate.now()
    ): ProductPriceStat? {
        val sortedAll = entriesForProduct.sortedWith(
            compareBy<PriceEntryWithProduct> { it.purchasedAt }
                .thenBy { it.createdAt }
                .thenBy { it.id }
        )
        val filtered = sortedAll.filter { isInPeriod(it.purchasedAt, period, today) }
        if (filtered.isEmpty()) return null

        val enriched = filtered.map {
            EnrichedPriceEntry(
                raw = it,
                normalized = normalizeUnit(it.packSize, it.packUnit, it.unitPricePaid)
            )
        }
        val last = enriched.last()
        val compat = enriched.filter { it.normalized.compatGroup == last.normalized.compatGroup }
        val first = compat.first()
        val totalSpend = enriched.sumOf { it.raw.totalPaid }
        val totalQty = compat.sumOf { it.raw.quantity.coerceAtLeast(1) }
        val pct = if (compat.size >= 2 && first.normalized.pricePerBaseUnit > 0.0) {
            ((last.normalized.pricePerBaseUnit - first.normalized.pricePerBaseUnit) / first.normalized.pricePerBaseUnit) * 100.0
        } else {
            null
        }
        val low = compat.minOf { it.normalized.pricePerBaseUnit }
        val high = compat.maxOf { it.normalized.pricePerBaseUnit }
        val weightedAvg = if (totalQty > 0) {
            compat.sumOf { it.normalized.pricePerBaseUnit * it.raw.quantity.coerceAtLeast(1) } / totalQty
        } else {
            last.normalized.pricePerBaseUnit
        }

        var shrinkNote: String? = null
        for (i in 1 until compat.size) {
            val p = compat[i - 1].raw
            val c = compat[i].raw
            if (isShrinkflation(p.unitPricePaid, p.packSize, p.packUnit, c.unitPricePaid, c.packSize, c.packUnit)) {
                shrinkNote = "Pack shrank from ${formatSize(p.packSize)}${p.packUnit} → ${formatSize(c.packSize)}${c.packUnit} while sticker price stayed ${ExpiryCalculator.formatPrice(c.unitPricePaid)}."
            }
        }

        return ProductPriceStat(
            productId = last.raw.productId,
            displayName = last.raw.displayName,
            normalizedName = last.raw.normalizedName,
            allEntries = enriched,
            compatibleEntries = compat,
            baseUnit = last.normalized.baseUnit,
            first = first,
            last = last,
            totalSpend = totalSpend,
            changePercent = pct,
            lowest = low,
            highest = high,
            weightedAverage = weightedAvg,
            purchaseCount = enriched.size,
            shrinkflationNote = shrinkNote
        )
    }

    fun computeDashboardSummary(
        allEntries: List<PriceEntryWithProduct>,
        period: PricePeriod,
        sort: PriceMoverSort,
        today: LocalDate = LocalDate.now()
    ): PricesDashboardSummary {
        val byProduct = allEntries.groupBy { it.productId }
        val stats = byProduct.values.mapNotNull { computeProductStat(it, period, today) }
        val totalSpent = stats.sumOf { it.totalSpend }
        val repeatStats = stats.filter { it.changePercent != null }
        val repeatSpend = repeatStats.sumOf { it.totalSpend }
        val weightedInflation = if (repeatSpend > 0.0) {
            repeatStats.sumOf { (it.changePercent ?: 0.0) * it.totalSpend } / repeatSpend
        } else {
            0.0
        }
        val topRiser = repeatStats.maxByOrNull { it.changePercent ?: Double.NEGATIVE_INFINITY }
        val droppingCount = repeatStats.count { (it.changePercent ?: 0.0) < -0.1 }

        val movers = when (sort) {
            PriceMoverSort.RISING -> repeatStats.sortedByDescending { it.changePercent ?: 0.0 }
            PriceMoverSort.DROPS -> repeatStats.sortedBy { it.changePercent ?: 0.0 }
            PriceMoverSort.FREQUENT -> repeatStats.sortedByDescending { it.purchaseCount }
        }

        val monthlyMap = linkedMapOf<YearMonth, MutableMap<String, Double>>()
        allEntries
            .filter { isInPeriod(it.purchasedAt, period, today) }
            .sortedBy { it.purchasedAt }
            .forEach { entry ->
                val date = runCatching { LocalDate.parse(entry.purchasedAt.take(10)) }.getOrNull() ?: return@forEach
                val ym = YearMonth.from(date)
                val section = entry.sectionTag?.takeIf { it.isNotBlank() } ?: "None"
                val bucket = monthlyMap.getOrPut(ym) { linkedMapOf() }
                bucket[section] = (bucket[section] ?: 0.0) + entry.totalPaid
            }

        val monthlyBars = monthlyMap.entries
            .sortedBy { it.key }
            .takeLast(6)
            .map { (ym, secMap) ->
                MonthlySpendBucket(
                    yearMonth = ym,
                    label = ym.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                    totalSpend = secMap.values.sum(),
                    bySection = secMap.entries.sortedByDescending { it.value }.associate { it.key to it.value }
                )
            }

        return PricesDashboardSummary(
            totalSpent = totalSpent,
            weightedInflationPercent = weightedInflation,
            topRiser = topRiser,
            trackedCount = repeatStats.size,
            droppingCount = droppingCount,
            movers = movers,
            monthlyBars = monthlyBars
        )
    }

    fun computeStoreComparison(entries: List<EnrichedPriceEntry>): List<StoreAverage> {
        val grouped = entries
            .filter { !it.raw.storeName.isNullOrBlank() }
            .groupBy { it.raw.storeName!!.trim() }
        if (grouped.size < 2) return emptyList()
        val rawAverages = grouped.mapNotNull { (store, list) ->
            val qtySum = list.sumOf { it.raw.quantity.coerceAtLeast(1) }
            if (qtySum <= 0) null
            else store to (list.sumOf { it.normalized.pricePerBaseUnit * it.raw.quantity.coerceAtLeast(1) } / qtySum)
        }.sortedBy { it.second }
        val cheapest = rawAverages.firstOrNull()?.second ?: return emptyList()
        return rawAverages.mapIndexed { idx, (store, avg) ->
            val diffPct = if (idx == 0 || cheapest <= 0.0) 0.0 else ((avg - cheapest) / cheapest) * 100.0
            StoreAverage(store, avg, diffPct)
        }
    }

    fun computeItemTrendChip(
        itemId: String,
        entriesForProduct: List<PriceEntryWithProduct>
    ): TrendChip? {
        if (entriesForProduct.size < 2) return null
        val sorted = entriesForProduct.sortedWith(
            compareBy<PriceEntryWithProduct> { it.purchasedAt }
                .thenBy { it.createdAt }
                .thenBy { it.id }
        )
        val curIdx = sorted.indexOfFirst { it.id == itemId || it.inventoryItemId == itemId }
        val idx = when {
            curIdx >= 1 -> curIdx
            curIdx == 0 -> return null
            else -> sorted.lastIndex
        }
        if (idx < 1) return null
        val last = sorted[idx]
        val prev = sorted[idx - 1]
        val ln = normalizeUnit(last.packSize, last.packUnit, last.unitPricePaid)
        val pn = normalizeUnit(prev.packSize, prev.packUnit, prev.unitPricePaid)
        if (ln.compatGroup != pn.compatGroup || pn.pricePerBaseUnit <= 0.0) return null
        val pct = ((ln.pricePerBaseUnit - pn.pricePerBaseUnit) / pn.pricePerBaseUnit) * 100.0
        if (isShrinkflation(prev.unitPricePaid, prev.packSize, prev.packUnit, last.unitPricePaid, last.packSize, last.packUnit)) {
            return TrendChip("Shrink +${Math.round(pct)}%", FeedbackTone.ORANGE)
        }
        if (abs(pct) < 0.5) return null
        return if (pct > 0) {
            TrendChip("▲ +${Math.round(pct)}%", FeedbackTone.RED)
        } else {
            TrendChip("▼ ${Math.round(pct)}%", FeedbackTone.GREEN)
        }
    }

    fun computeLiveFeedback(
        rawPriceText: String,
        priceMode: PriceMode,
        quantity: Int,
        rawPackSizeText: String,
        packUnit: String,
        previousEntries: List<PriceEntryWithProduct>,
        excludeInventoryItemId: String? = null
    ): LivePriceFeedback? {
        val trimmed = rawPriceText.trim()
        if (trimmed.isEmpty()) return null
        val parsed = parsePositiveDecimal(trimmed)
        if (parsed == null) {
            return if (trimmed == "0" || trimmed.toDoubleOrNull() == 0.0) {
                LivePriceFeedback(
                    text = "0 is excluded from price stats & trends.",
                    tone = FeedbackTone.NEUTRAL,
                    perPackPrice = 0.0,
                    totalPaid = 0.0
                )
            } else {
                LivePriceFeedback(
                    text = "Enter a valid number (e.g. 120 or 68.50).",
                    tone = FeedbackTone.RED,
                    perPackPrice = 0.0,
                    totalPaid = 0.0
                )
            }
        }
        val safeQty = quantity.coerceAtLeast(1)
        val perPack = if (priceMode == PriceMode.TOTAL) parsed / safeQty else parsed
        val totalPaid = if (priceMode == PriceMode.TOTAL) parsed else parsed * safeQty
        val sizeVal = parsePositiveDecimal(rawPackSizeText)
        val curUnit = if (sizeVal != null) packUnit else null
        val curNorm = normalizeUnit(sizeVal, curUnit, perPack)

        val history = previousEntries
            .filter { excludeInventoryItemId == null || it.inventoryItemId != excludeInventoryItemId }
            .sortedWith(compareBy<PriceEntryWithProduct> { it.purchasedAt }.thenBy { it.createdAt }.thenBy { it.id })

        if (history.isEmpty()) {
            return LivePriceFeedback(
                text = "First price saved (${ExpiryCalculator.formatPrice(curNorm.pricePerBaseUnit)}/${curNorm.baseUnit}) — trend starts next buy",
                tone = FeedbackTone.NEUTRAL,
                perPackPrice = perPack,
                totalPaid = totalPaid
            )
        }

        val last = history.last()
        val prevNorm = normalizeUnit(last.packSize, last.packUnit, last.unitPricePaid)
        if (curNorm.compatGroup != prevNorm.compatGroup) {
            return LivePriceFeedback(
                text = "Unit changed (${last.packUnit ?: "pack"} → ${curUnit ?: "pack"}) — new baseline",
                tone = FeedbackTone.NEUTRAL,
                perPackPrice = perPack,
                totalPaid = totalPaid
            )
        }

        val compatHistory = history.filter {
            normalizeUnit(it.packSize, it.packUnit, it.unitPricePaid).compatGroup == curNorm.compatGroup
        }
        val lowNorm = compatHistory.minOf {
            normalizeUnit(it.packSize, it.packUnit, it.unitPricePaid).pricePerBaseUnit
        }
        val diff = curNorm.pricePerBaseUnit - prevNorm.pricePerBaseUnit
        val pct = if (prevNorm.pricePerBaseUnit > 0.0) (diff / prevNorm.pricePerBaseUnit) * 100.0 else 0.0
        val shrink = isShrinkflation(last.unitPricePaid, last.packSize, last.packUnit, perPack, sizeVal, curUnit)

        val fmtCur = ExpiryCalculator.formatPrice(curNorm.pricePerBaseUnit)
        val fmtPrev = ExpiryCalculator.formatPrice(prevNorm.pricePerBaseUnit)
        val fmtLow = ExpiryCalculator.formatPrice(lowNorm)
        val pctTxt = "%.1f".format(Locale.US, abs(pct))

        return when {
            curNorm.pricePerBaseUnit < lowNorm - 0.01 -> LivePriceFeedback(
                text = "Best price yet! $fmtCur/${curNorm.baseUnit} (prev low $fmtLow)",
                tone = FeedbackTone.GREEN,
                perPackPrice = perPack,
                totalPaid = totalPaid
            )
            shrink && pct > 0.5 -> LivePriceFeedback(
                text = "Shrinkflation! Same ${ExpiryCalculator.formatPrice(perPack)} pack, ${formatSize(last.packSize)}${last.packUnit} → ${formatSize(sizeVal)}$curUnit (▲ +$pctTxt%/${curNorm.baseUnit})",
                tone = FeedbackTone.ORANGE,
                perPackPrice = perPack,
                totalPaid = totalPaid
            )
            abs(pct) < 0.2 -> LivePriceFeedback(
                text = "= Same as last time ($fmtPrev/${curNorm.baseUnit} on ${formatShortIsoDate(last.purchasedAt)})",
                tone = FeedbackTone.NEUTRAL,
                perPackPrice = perPack,
                totalPaid = totalPaid
            )
            pct > 0 -> LivePriceFeedback(
                text = "▲ +$pctTxt% (+${ExpiryCalculator.formatPrice(diff)}/${curNorm.baseUnit}) vs last ($fmtPrev on ${formatShortIsoDate(last.purchasedAt)})",
                tone = FeedbackTone.RED,
                perPackPrice = perPack,
                totalPaid = totalPaid
            )
            else -> LivePriceFeedback(
                text = "▼ -$pctTxt% (${ExpiryCalculator.formatPrice(abs(diff))}/${curNorm.baseUnit}) vs last ($fmtPrev on ${formatShortIsoDate(last.purchasedAt)})",
                tone = FeedbackTone.GREEN,
                perPackPrice = perPack,
                totalPaid = totalPaid
            )
        }
    }

    fun formatSize(size: Double?): String {
        if (size == null) return ""
        return if (size % 1.0 == 0.0) size.toLong().toString() else "%.1f".format(Locale.US, size)
    }
}
