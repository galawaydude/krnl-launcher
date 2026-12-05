package com.krnl.launcher.domain

/**
 * Allocation-light fuzzy matcher optimized for instant app launching.
 * Priority: exact > prefix > word-boundary prefix > substring > ordered subsequence.
 */
object FuzzyMatcher {

    fun score(query: String, target: String): Int {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return 1
        val t = target.lowercase()
        if (t.isEmpty()) return 0

        if (t == q) return 1000
        if (t.startsWith(q)) return 850 - (t.length - q.length).coerceAtMost(100)

        // Check word boundary prefix (e.g. "cal" matches "Google Calendar")
        val boundaryIndex = findWordBoundaryMatch(t, q)
        if (boundaryIndex >= 0) {
            return 700 - boundaryIndex.coerceAtMost(100)
        }

        // Contiguous substring
        val subIndex = t.indexOf(q)
        if (subIndex >= 0) {
            return 550 - subIndex.coerceAtMost(100)
        }

        // Ordered subsequence (e.g. "ytm" -> "YouTube Music", "ig" -> "Instagram")
        var qi = 0
        var consecutive = 0
        var maxConsecutive = 0
        var firstMatch = -1
        for (ti in t.indices) {
            if (t[ti] == q[qi]) {
                if (firstMatch == -1) firstMatch = ti
                qi++
                consecutive++
                if (consecutive > maxConsecutive) maxConsecutive = consecutive
                if (qi == q.length) {
                    val span = (ti - firstMatch + 1).coerceAtLeast(1)
                    val densityBonus = (q.length * 40) / span
                    return 200 + maxConsecutive * 25 + densityBonus
                }
            } else {
                consecutive = 0
            }
        }
        return 0
    }

    private fun findWordBoundaryMatch(text: String, query: String): Int {
        var idx = text.indexOf(query)
        while (idx >= 0) {
            if (idx == 0 || !text[idx - 1].isLetterOrDigit()) {
                return idx
            }
            idx = text.indexOf(query, idx + 1)
        }
        return -1
    }
}
