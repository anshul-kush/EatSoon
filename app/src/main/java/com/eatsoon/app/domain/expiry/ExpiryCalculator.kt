package com.eatsoon.app.domain.expiry

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class ExpiryBucket(val label: String, val shortLabel: String) {
    EXPIRED("Expired", "Expired"),
    THIS_MONTH("This Month", "This Mo"),
    NEXT_MONTH("Next Month", "Next Mo"),
    SAFE("Safe", "Safe")
}

object ExpiryCalculator {
    const val URGENT_WINDOW_DAYS = 14L

    fun monthIndex(year: Int, month: Int): Int = year * 12 + (month - 1)

    fun daysInMonth(year: Int, month: Int): Int =
        YearMonth.of(year, month.coerceIn(1, 12)).lengthOfMonth()

    fun toLocalDate(year: Int, month: Int, day: Int): LocalDate {
        val safeMonth = month.coerceIn(1, 12)
        val safeDay = day.coerceIn(1, daysInMonth(year, safeMonth))
        return LocalDate.of(year, safeMonth, safeDay)
    }

    fun deltaMonths(
        expiryYear: Int,
        expiryMonth: Int,
        currentYearMonth: YearMonth = YearMonth.now()
    ): Int = monthIndex(expiryYear, expiryMonth) - monthIndex(currentYearMonth.year, currentYearMonth.monthValue)

    fun daysUntil(
        expiryYear: Int,
        expiryMonth: Int,
        expiryDay: Int,
        today: LocalDate = LocalDate.now()
    ): Long = ChronoUnit.DAYS.between(today, toLocalDate(expiryYear, expiryMonth, expiryDay))

    fun isWithinNextTwoWeeks(
        expiryYear: Int,
        expiryMonth: Int,
        expiryDay: Int,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        val days = daysUntil(expiryYear, expiryMonth, expiryDay, today)
        return days in 0..URGENT_WINDOW_DAYS
    }

    fun classify(
        expiryYear: Int,
        expiryMonth: Int,
        currentYearMonth: YearMonth = YearMonth.now()
    ): ExpiryBucket = classify(expiryYear, expiryMonth, 1, currentYearMonth.atDay(1))

    fun classify(
        expiryYear: Int,
        expiryMonth: Int,
        expiryDay: Int,
        today: LocalDate = LocalDate.now()
    ): ExpiryBucket {
        val days = daysUntil(expiryYear, expiryMonth, expiryDay, today)
        if (days < 0) return ExpiryBucket.EXPIRED
        if (days <= URGENT_WINDOW_DAYS) return ExpiryBucket.THIS_MONTH
        val ym = YearMonth.from(today)
        return when {
            deltaMonths(expiryYear, expiryMonth, ym) == 0 -> ExpiryBucket.THIS_MONTH
            deltaMonths(expiryYear, expiryMonth, ym) == 1 -> ExpiryBucket.NEXT_MONTH
            else -> ExpiryBucket.SAFE
        }
    }

    fun badgeLabel(
        expiryYear: Int,
        expiryMonth: Int,
        expiryDay: Int,
        today: LocalDate = LocalDate.now()
    ): String {
        val days = daysUntil(expiryYear, expiryMonth, expiryDay, today)
        return when {
            days < 0 -> formatDDMMYY(expiryYear, expiryMonth, expiryDay)
            days == 0L -> "Today"
            days == 1L -> "Tomorrow"
            days <= URGENT_WINDOW_DAYS -> "${days}d left"
            else -> formatDDMMYY(expiryYear, expiryMonth, expiryDay)
        }
    }

    fun formatMMYY(year: Int, month: Int): String =
        "%02d/%02d".format(Locale.US, month.coerceIn(1, 12), ((year % 100) + 100) % 100)

    fun formatDDMMYY(year: Int, month: Int, day: Int): String {
        val safeDay = day.coerceIn(1, daysInMonth(year, month))
        return "%02d/%02d/%02d".format(Locale.US, safeDay, month.coerceIn(1, 12), ((year % 100) + 100) % 100)
    }

    fun formatDayMonthShort(year: Int, month: Int, day: Int): String {
        val safeDay = day.coerceIn(1, daysInMonth(year, month))
        val monthShort = YearMonth.of(year, month.coerceIn(1, 12))
            .month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
        return "$safeDay $monthShort"
    }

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

    fun formatPrice(amount: Double, locale: Locale = Locale.getDefault()): String {
        val symbol = runCatching { java.util.Currency.getInstance(locale).symbol }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: "₹"
        return if (amount % 1.0 == 0.0) {
            "$symbol${amount.toLong()}"
        } else {
            "$symbol${"%.2f".format(locale, amount)}"
        }
    }

    fun parsePriceInput(raw: String): Double? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
    }

    fun parseMMYY(input: String): Pair<Int, Int>? {
        val match = Regex("^(\\d{2})/(\\d{2})$").matchEntire(input.trim()) ?: return null
        val month = match.groupValues[1].toIntOrNull() ?: return null
        val twoDigitYear = match.groupValues[2].toIntOrNull() ?: return null
        if (month !in 1..12) return null
        return (2000 + twoDigitYear) to month
    }

    /**
     * Parses strict DD/MM/YY (e.g., "30/12/26") with full calendar day validation.
     */
    fun parseDDMMYY(input: String): LocalDate? {
        val match = Regex("^(\\d{2})/(\\d{2})/(\\d{2})$").matchEntire(input.trim()) ?: return null
        val day = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val year = 2000 + (match.groupValues[3].toIntOrNull() ?: return null)
        if (month !in 1..12) return null
        if (day !in 1..daysInMonth(year, month)) return null
        return LocalDate.of(year, month, day)
    }

    /**
     * Adds [shelfLifeMonths] to a manufacturing (year, month) pair.
     */
    fun addMonths(mfgYear: Int, mfgMonth: Int, shelfLifeMonths: Int): Pair<Int, Int> {
        val result = YearMonth.of(mfgYear, mfgMonth.coerceIn(1, 12))
            .plusMonths(shelfLifeMonths.coerceAtLeast(0).toLong())
        return result.year to result.monthValue
    }

    fun formatMmYyInputMask(raw: String): String {
        val digits = raw.filter { it.isDigit() }.take(4)
        return if (digits.length >= 3) {
            "${digits.substring(0, 2)}/${digits.substring(2)}"
        } else {
            digits
        }
    }

    fun formatDdMmYyInputMask(raw: String): String {
        val digits = raw.filter { it.isDigit() }.take(6)
        return when {
            digits.length >= 5 -> "${digits.substring(0, 2)}/${digits.substring(2, 4)}/${digits.substring(4)}"
            digits.length >= 3 -> "${digits.substring(0, 2)}/${digits.substring(2)}"
            else -> digits
        }
    }
}
