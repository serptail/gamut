package com.gamut.feature.search

import com.gamut.core.common.TrackIdentity
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal object FuzzyScore {
    private const val PRECISION_WEIGHT = 0.18
    private const val ORDER_BONUS = 0.04

    fun score(
        query: String,
        candidate: String,
    ): Double {
        val q = TrackIdentity.fold(query)
        val c = TrackIdentity.fold(candidate)
        if (q.isEmpty() || c.isEmpty()) return 0.0
        if (q == c) return 1.0
        return score(words(q), words(c), q, c)
    }

    fun words(folded: String): List<String> = folded.split(' ').filter { it.isNotEmpty() }

    private fun score(
        qw: List<String>,
        cw: List<String>,
        q: String,
        c: String,
    ): Double {
        var sum = 0.0
        val used = BooleanArray(cw.size)
        var lastIndex = -1
        var inOrder = true
        qw.forEachIndexed { i, token ->
            var best = 0.0
            var bestAt = -1
            cw.forEachIndexed { j, word ->
                val s = wordScore(token, word, unfinished = i == qw.lastIndex)
                if (s > best || (s == best && s > 0.0 && bestAt >= 0 && used[bestAt] && !used[j])) {
                    best = s
                    bestAt = j
                }
            }
            if (bestAt >= 0 && best >= 0.5) {
                used[bestAt] = true
                if (bestAt < lastIndex) inOrder = false
                lastIndex = max(lastIndex, bestAt)
            }
            sum += best
        }
        val recall = sum / qw.size
        if (recall == 0.0) return 0.0

        val matched = used.count { it }
        val precision = matched.toDouble() / cw.size
        var result = recall * (1.0 - PRECISION_WEIGHT) + recall * precision * PRECISION_WEIGHT
        if (inOrder && qw.size > 1 && matched == qw.size) result += ORDER_BONUS
        if (c.startsWith(q)) result += 0.04
        return result.coerceIn(0.0, 0.99)
    }

    fun wordScore(
        token: String,
        word: String,
        unfinished: Boolean,
    ): Double {
        if (token == word) return 1.0
        if (word.startsWith(token)) {
            val ratio = token.length.toDouble() / word.length
            return if (unfinished) 0.82 + 0.15 * ratio else 0.55 + 0.25 * ratio
        }
        val allowed = allowedEdits(token.length)
        if (allowed > 0) {
            val d = editDistance(token, word, allowed)
            if (d in 1..allowed) return 0.78 - 0.12 * (d - 1)
            if (unfinished && word.length > token.length) {
                val head = word.substring(0, min(word.length, token.length + 1))
                val dh = editDistance(token, head, allowed)
                if (dh in 1..allowed) return 0.62
            }
        }
        if (token.length >= 3 && word.contains(token)) return 0.45
        return 0.0
    }

    private fun allowedEdits(length: Int): Int =
        when {
            length <= 3 -> 0
            length <= 7 -> 1
            else -> 2
        }

    fun editDistance(
        a: String,
        b: String,
        limit: Int,
    ): Int {
        if (abs(a.length - b.length) > limit) return limit + 1
        val n = a.length
        val m = b.length
        var prev2 = IntArray(m + 1)
        var prev = IntArray(m + 1) { it }
        var cur = IntArray(m + 1)
        for (i in 1..n) {
            cur[0] = i
            var rowMin = cur[0]
            for (j in 1..m) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var v = min(min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) v = min(v, prev2[j - 2] + 1)
                cur[j] = v
                rowMin = min(rowMin, v)
            }
            if (rowMin > limit) return limit + 1
            val t = prev2
            prev2 = prev
            prev = cur
            cur = t
        }
        return prev[m]
    }
}
