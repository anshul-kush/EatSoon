package com.eatsoon.app.domain.key

/**
 * Generates and normalizes short, readable unique item keys (e.g., "SOY-01", "OAT-02")
 * that users can write on containers or edit into custom references (batch number, shop code, etc.).
 */
object ItemKeyGenerator {
    private val cleanRegex = Regex("[^A-Z0-9]")

    fun cleanKey(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")

    fun normalizeKey(raw: String): String = cleanKey(raw).uppercase()

    /**
     * Produces a 3-character uppercase prefix from a product name, falling back to "ES" if too short.
     */
    fun prefixFor(productName: String): String {
        val letters = productName.uppercase().replace(cleanRegex, "")
        return when {
            letters.length >= 3 -> letters.take(3)
            letters.isNotEmpty() -> letters.padEnd(2, 'X')
            else -> "ES"
        }
    }

    /**
     * Picks the lowest available sequential key such as "SOY-01", "SOY-02", etc.
     * Case-insensitive collision check against all existing keys.
     */
    fun generateUnique(productName: String, existingKeys: Collection<String>): String {
        val existingUpper = existingKeys.map { normalizeKey(it) }.toSet()
        val prefix = prefixFor(productName)
        var seq = 1
        while (true) {
            val candidate = "%s-%02d".format(prefix, seq)
            if (candidate.uppercase() !in existingUpper) {
                return candidate
            }
            seq++
        }
    }
}
