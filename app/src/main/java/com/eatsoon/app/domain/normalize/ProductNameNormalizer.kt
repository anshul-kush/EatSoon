package com.eatsoon.app.domain.normalize

object ProductNameNormalizer {
    private val whitespaceRegex = Regex("\\s+")
    private val edgePunctRegex = Regex("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}]+$")

    /**
     * Produces a canonical lowercase key to prevent duplicate catalog entries
     * like "  Soyabean " vs "soyabean" vs "SOYABEAN".
     */
    fun normalize(raw: String): String {
        return raw.trim()
            .lowercase()
            .replace(whitespaceRegex, " ")
            .replace(edgePunctRegex, "")
    }

    fun cleanDisplay(raw: String): String {
        return raw.trim().replace(whitespaceRegex, " ")
    }
}
