package com.eatsoon.app.data.updater

/**
 * Compares semantic version tags like "v1.0.0" vs "1.1.0" or "v1.2".
 */
object VersionComparator {
    fun parseParts(rawTag: String): List<Int> {
        val cleaned = rawTag.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        return cleaned.split('.').mapNotNull { it.toIntOrNull() }
    }

    /**
     * Returns > 0 if [remote] is newer than [current], 0 if equal, < 0 if older.
     */
    fun compare(remote: String, current: String): Int {
        val a = parseParts(remote)
        val b = parseParts(current)
        val len = maxOf(a.size, b.size)
        for (i in 0 until len) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    fun isNewer(remote: String, current: String): Boolean = compare(remote, current) > 0
}
