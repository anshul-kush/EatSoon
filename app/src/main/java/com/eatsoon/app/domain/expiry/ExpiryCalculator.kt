package com.eatsoon.app.domain.expiry

import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

enum class ExpiryBucket(val label: String, val shortLabel: String) {
    EXPIRED("Expired", "Expired"),
    THIS_MONTH("This Month", "This Mo"),
    NEXT_MONTH("Next Month", "Next Mo"),
    SAFE("Safe / Later", "Safe")
}

object ExpiryCalculator {
    fun monthIndex(year: Int, month: Int): Int = year * 12 + (month - 1)

    fun deltaMonths(
        expiryYear: Int,
        expiryMonth: Int,
        currentYearMonth: YearMonth = YearMonth.now()
    ): Int = monthIndex(expiryYear, expiryMonth) - monthIndex(currentYearMonth.year, currentYearMonth.monthValue)

    fun classify(
        expiryYear: Int,
        expiryMonth: Int,
        currentYearMonth: YearMonth = YearMonth.now()
    ): ExpiryBucket = when {
        deltaMonths(expiryYear, expiryMonth, currentYearMonth) < 0 -> ExpiryBucket.EXPIRED
        deltaMonths(expiryYear, expiryMonth, currentYearMonth) == 0 -> ExpiryBucket.THIS_MONTH
        deltaMonths(expiryYear, expiryMonth, currentYearMonth) == 1 -> ExpiryBucket.NEXT_MONTH
        else -> ExpiryBucket.SAFE
    }

    fun formatMMYY(year: Int, month: Int): String =
        "%02d/%02d".format(Locale.US, month.coerceIn(1, 12), ((year % 100) + 100) % 100)

    fun formatFullMonthShortYear(year: Int, month: Int): String {
        val monthName = YearMonth.of(year, month.coerceIn(1, 12))
            .month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        return "$monthName/${"%02d".format(Locale.US, ((year % 100) + 100) % 100)}"
    }

    fun formatShortMonthYear(year: Int, month: Int): String {
        val monthName = YearMonth.of(year, month.coerceIn(1, 12))
            .month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
        return "$monthName '${"%02d".format(Locale.US, ((year % 100) + 100) % 100)}"
    }

    /**
     * Parses a strict MM/YY numeric input string (auto-masked as "01/28") into (year, month).
     * Returns null when incomplete or invalid (e.g., month outside 01..12).
     */
    fun parseMMYY(input: String): Pair<Int, Int>? {
        val match = Regex("^(\\d{2})/(\\d{2})$").matchEntire(input.trim()) ?: return null
        val month = match.groupValues[1].toIntOrNull() ?: return null
        val twoDigitYear = match.groupValues[2].toIntOrNull() ?: return null
        if (month !in 1..12) return null
        return (2000 + twoDigitYear) to month
    }

    /**
     * Adds [shelfLifeMonths] to a manufacturing (year, month) pair.
     * Example: addMonths(2027, 1, 36) -> (2030, 1).
     */
    fun addMonths(mfgYear: Int, mfgMonth: Int, shelfLifeMonths: Int): Pair<Int, Int> {
        val result = YearMonth.of(mfgYear, mfgMonth.coerceIn(1, 12))
            .plusMonths(shelfLifeMonths.coerceAtLeast(0).toLong())
        return result.year to result.monthValue
    }

    /**
     * Applies the auto-slash MM/YY mask to raw user input (e.g., "0128" -> "01/28").
     */
    fun formatMmYyInputMask(raw: String): String {
        val digits = raw.filter { it.isDigit() }.take(4)
        return if (digits.length >= 3) {
            "${digits.substring(0, 2)}/${digits.substring(2)}"
        } else {
            digits
        }
    }
}
