package com.eatsoon.app.domain.ocr

import com.eatsoon.app.domain.expiry.ExpiryCalculator
import java.time.YearMonth

data class DateCandidate(
    val year: Int,
    val month: Int,
    val label: String,
    val matchedText: String,
    val score: Int
) {
    val formattedMMYY: String get() = ExpiryCalculator.formatMMYY(year, month)
    val formattedFull: String get() = ExpiryCalculator.formatFullMonthShortYear(year, month)
}

/**
 * Pure Kotlin date extractor for ML Kit OCR output.
 * Boosts expiry keywords (EXP, BB, BBE, USE BY) and deprioritizes manufacturing labels (MFG, PKD, MFD).
 */
object ExpiryDateParser {

    private val expiryKeywords = listOf(
        "BEST BEFORE", "USE BY", "EXPIRY", "EXP.", "EXP", "BBE", "BB", "UB", "E:"
    )
    private val mfgKeywords = listOf(
        "MFG", "MFD", "PKD", "PACKED", "PROD", "PRD", "DOM", "DATE OF MFG"
    )

    private val monthNames = mapOf(
        "JAN" to 1, "JANUARY" to 1,
        "FEB" to 2, "FEBRUARY" to 2,
        "MAR" to 3, "MARCH" to 3,
        "APR" to 4, "APRIL" to 4,
        "MAY" to 5,
        "JUN" to 6, "JUNE" to 6,
        "JUL" to 7, "JULY" to 7,
        "AUG" to 8, "AUGUST" to 8,
        "SEP" to 9, "SEPT" to 9, "SEPTEMBER" to 9,
        "OCT" to 10, "OCTOBER" to 10,
        "NOV" to 11, "NOVEMBER" to 11,
        "DEC" to 12, "DECEMBER" to 12
    )

    private val monthNameAlternation = monthNames.keys.sortedByDescending { it.length }.joinToString("|")

    // DD/MM/YYYY or DD/MM/YY (day discarded; assumes DD/MM order common on grocery packaging)
    private val dmyPattern = Regex("\\b(0?[1-9]|[12][0-9]|3[01])[/\\-. ](0?[1-9]|1[0-2])[/\\-. ](20\\d{2}|\\d{2})\\b")

    // YYYY-MM or YYYY/MM or YYYY-MM-DD
    private val ymdPattern = Regex("\\b(20\\d{2})[/\\-.](0?[1-9]|1[0-2])(?:[/\\-.](?:0?[1-9]|[12][0-9]|3[01]))?\\b")

    // MM/YYYY or MM/YY
    private val myPattern = Regex("\\b(0?[1-9]|1[0-2])[/\\-. ](20\\d{2}|\\d{2})\\b")

    // Optional day + MonthName + Year (e.g., "FEB 2027", "02 FEB 27", "FEBRUARY 2028")
    private val namedMonthPattern = Regex(
        "\\b(?:(?:0?[1-9]|[12][0-9]|3[01])[\\s\\-/]+)?($monthNameAlternation)[\\s\\-/,.]*(20\\d{2}|\\d{2})\\b",
        RegexOption.IGNORE_CASE
    )

    fun extractCandidates(
        rawText: String,
        referenceNow: YearMonth = YearMonth.now()
    ): List<DateCandidate> {
        val minYear = referenceNow.year - 2
        val maxYear = referenceNow.year + 15
        val lines = rawText.lines()
        val bestByYearMonth = LinkedHashMap<Pair<Int, Int>, DateCandidate>()

        fun consider(yearRaw: String, month: Int, lineUpper: String, matchStart: Int, matched: String, baseBonus: Int) {
            val year = when (yearRaw.length) {
                2 -> 2000 + (yearRaw.toIntOrNull() ?: return)
                4 -> yearRaw.toIntOrNull() ?: return
                else -> return
            }
            if (month !in 1..12 || year !in minYear..maxYear) return

            // Look closely at the prefix window before the match on the same line
            val prefixStart = (matchStart - 18).coerceAtLeast(0)
            val prefix = lineUpper.substring(prefixStart, matchStart)
            val hasExpPrefix = expiryKeywords.any { prefix.contains(it) }
            val hasMfgPrefix = mfgKeywords.any { prefix.contains(it) }
            val hasExpLine = expiryKeywords.any { lineUpper.contains(it) }
            val hasMfgLine = mfgKeywords.any { lineUpper.contains(it) }

            var score = baseBonus
            val label: String
            when {
                hasExpPrefix -> {
                    score += 100
                    label = "EXP Match"
                }
                hasMfgPrefix -> {
                    score -= 60
                    label = "MFG / PKD"
                }
                hasExpLine && !hasMfgLine -> {
                    score += 65
                    label = "EXP Match"
                }
                hasMfgLine && !hasExpLine -> {
                    score -= 40
                    label = "MFG / PKD"
                }
                else -> {
                    label = "Detected"
                }
            }

            // Slight preference for dates that are current or in the future
            val delta = ExpiryCalculator.deltaMonths(year, month, referenceNow)
            if (delta >= 0) score += 15 else score -= 10

            val key = year to month
            val candidate = DateCandidate(
                year = year,
                month = month,
                label = label,
                matchedText = matched.trim(),
                score = score
            )
            val existing = bestByYearMonth[key]
            if (existing == null || candidate.score > existing.score) {
                bestByYearMonth[key] = candidate
            }
        }

        for (line in lines) {
            val upper = line.uppercase()
            val consumedRanges = mutableListOf<IntRange>()

            fun overlapsConsumed(range: IntRange): Boolean =
                consumedRanges.any { range.first <= it.last && range.last >= it.first }

            namedMonthPattern.findAll(upper).forEach { m ->
                val month = monthNames[m.groupValues[1].uppercase()] ?: return@forEach
                consider(m.groupValues[2], month, upper, m.range.first, m.value, 25)
                consumedRanges.add(m.range)
            }

            ymdPattern.findAll(upper).forEach { m ->
                if (overlapsConsumed(m.range)) return@forEach
                val month = m.groupValues[2].toIntOrNull() ?: return@forEach
                consider(m.groupValues[1], month, upper, m.range.first, m.value, 20)
                consumedRanges.add(m.range)
            }

            dmyPattern.findAll(upper).forEach { m ->
                if (overlapsConsumed(m.range)) return@forEach
                val month = m.groupValues[2].toIntOrNull() ?: return@forEach
                consider(m.groupValues[3], month, upper, m.range.first, m.value, 18)
                consumedRanges.add(m.range)
            }

            myPattern.findAll(upper).forEach { m ->
                // Prevent matching "02-28" inside "2027-02-28" or "02/27" inside a longer DD/MM/YYYY token.
                if (overlapsConsumed(m.range)) return@forEach
                val month = m.groupValues[1].toIntOrNull() ?: return@forEach
                val yearStr = m.groupValues[2]
                if (m.value.contains(' ') && yearStr.length == 2) {
                    val yNum = 2000 + (yearStr.toIntOrNull() ?: return@forEach)
                    if (yNum < referenceNow.year - 1 || yNum > referenceNow.year + 10) return@forEach
                }
                consider(yearStr, month, upper, m.range.first, m.value, 12)
            }
        }

        return bestByYearMonth.values.sortedWith(
            compareByDescending<DateCandidate> { it.score }
                .thenBy { ExpiryCalculator.monthIndex(it.year, it.month) }
        )
    }
}
