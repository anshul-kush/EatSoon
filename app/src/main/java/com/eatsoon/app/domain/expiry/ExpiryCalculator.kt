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
    const val URGENT_WINDOW_DAYS = 7L

    fun monthIndex(year: Int, month: Int): Int = year * 12 + (month - 1)

    fun daysInMonth(year: Int, month: Int): Int =
        YearMonth.of(year, month.coerceIn(1, 12)).lengthOfMonth()

    fun deltaMonths(
        expiryYear: Int,
        expiryMonth: Int,
        currentYearMonth: YearMonth = YearMonth.now()
    ): Int = monthIndex(expiryYear, expiryMonth) - monthIndex(currentYearMonth.year, currentYearMonth.monthValue)

    fun daysUntil(
        expiryYear: Int,
        expiryMonth: Int,
        expiryDay: Int?,
        today: LocalDate = LocalDate.now()
    ): Long? {
        if (expiryDay == null) return null
        val safeDay = expiryDay.coerceIn(1, daysInMonth(expiryYear, expiryMonth))
        val target = LocalDate.of(expiryYear, expiryMonth, safeDay)
        return ChronoUnit.DAYS.between(today, target)
    }

    fun isUrgentThisWeek(
        expiryYear: Int,
        expiryMonth: Int,
        expiryDay: Int?,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        val days = daysUntil(expiryYear, expiryMonth, expiryDay, today) ?: return false
        return days in 0..URGENT_WINDOW_DAYS
    }

    fun classify(
        expiryYear: Int,
        expiryMonth: Int,
        currentYearMonth: YearMonth = YearMonth.now()
    ): ExpiryBucket = classify(expiryYear, expiryMonth, null, currentYearMonth.atDay(1))

    fun classify(
        expiryYear: Int,
        expiryMonth: Int,
        expiryDay: Int?,
        today: LocalDate = LocalDate.now()
    ): ExpiryBucket {
        if (expiryDay != null) {
            val days = daysUntil(expiryYear, expiryMonth, expiryDay, today)!!
            if (days < 0) return ExpiryBucket.EXPIRED
            if (days <= URGENT_WINDOW_DAYS) return ExpiryBucket.THIS_MONTH
        }
        val ym = YearMonth.from(today)
        return when {
            deltaMonths(expiryYear, expiryMonth, ym) < 0 -> ExpiryBucket.EXPIRED
            deltaMonths(expiryYear, expiryMonth, ym) == 0 -> ExpiryBucket.THIS_MONTH
            deltaMonths(expiryYear, expiryMonth, ym) == 1 -> ExpiryBucket.NEXT_MONTH
            else -> ExpiryBucket.SAFE
        }
    }

    fun badgeLabel(
        expiryYear: Int,
        expiryMonth: Int,
        expiryDay: Int?,
        today: LocalDate = LocalDate.now()
    ): String {
        if (expiryDay == null) return formatMMYY(expiryYear, expiryMonth)
        val days = daysUntil(expiryYear, expiryMonth, expiryDay, today)!!
        return when {
            days < 0 -> "Expired"
            days == 0L -> "Today"
            days == 1L -> "Tomorrow"
            days <= URGENT_WINDOW_DAYS -> "${days}d left"
            else -> {
                val monthShort = YearMonth.of(expiryYear, expiryMonth)
                    .month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                "$expiryDay $monthShort '${"%02d".format(Locale.US, ((expiryYear % 100) + 100) % 100)}"
            }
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

    /**
     * Parses a strict MM/YY numeric input string (auto-masked as "01/28") into (year, month).
     */
    fun parseMMYY(input: String): Pair<Int, Int>? {
        val match = Regex("^(\\d{2})/(\\d{2})$").matchEntire(input.trim()) ?: return null
        val month = match.groupValues[1].toIntOrNull() ?: return null
        val twoDigitYear = match.groupValues[2].toIntOrNull() ?: return null
        if (month !in 1..12) return null
        return (2000 + twoDigitYear) to month
    }

    /**
     * Parses a strict DD/MM/YY string (e.g., "30/12/26") validating calendar day bounds.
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
