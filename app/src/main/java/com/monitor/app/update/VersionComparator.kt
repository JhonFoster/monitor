package com.monitor.app.update

object VersionComparator {

    /**
     * Returns true if [latestVersion] is strictly newer than [currentVersion].
     * Supports prefixes like "v0.03", "0.04", "1.2.0", etc.
     */
    fun isNewer(latestVersion: String, currentVersion: String): Boolean {
        val latestParts = parseSegments(latestVersion)
        val currentParts = parseSegments(currentVersion)
        if (latestParts.isEmpty() || currentParts.isEmpty()) return false

        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    internal fun parseSegments(version: String): List<Int> {
        val cleaned = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        if (cleaned.isBlank()) return emptyList()
        return cleaned.split('.').mapNotNull { it.toIntOrNull() }
    }
}
