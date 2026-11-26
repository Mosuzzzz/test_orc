package com.example.thaiocrbenchmark.domain.evaluator

import java.text.BreakIterator
import java.util.Locale
import kotlin.math.min

object ErrorRateCalculator {

    /**
     * Calculates Character Error Rate (CER) using Levenshtein distance.
     * CER = (Substitutions + Deletions + Insertions) / Total Characters in Ground Truth
     */
    fun calculateCer(groundTruth: String, hypothesis: String): Float {
        val gtNorm = normalizeWhitespace(groundTruth)
        val hypNorm = normalizeWhitespace(hypothesis)

        if (gtNorm.isEmpty()) {
            return if (hypNorm.isEmpty()) 0f else 1f
        }

        val distance = levenshteinDistance(gtNorm, hypNorm)
        return distance.toFloat() / gtNorm.length.toFloat()
    }

    /**
     * Calculates Word Error Rate (WER) using word-level Levenshtein distance.
     * For Thai text, uses BreakIterator with Thai locale for accurate segmentation.
     */
    fun calculateWer(groundTruth: String, hypothesis: String): Float {
        val gtWords = tokenizeThai(groundTruth)
        val hypWords = tokenizeThai(hypothesis)

        if (gtWords.isEmpty()) {
            return if (hypWords.isEmpty()) 0f else 1f
        }

        val distance = levenshteinDistanceToken(gtWords, hypWords)
        return distance.toFloat() / gtWords.size.toFloat()
    }

    /**
     * Tokenizes Thai and mixed text using BreakIterator for Thai and whitespace for Latin/digits.
     */
    fun tokenizeThai(text: String): List<String> {
        val clean = normalizeWhitespace(text)
        if (clean.isBlank()) return emptyList()

        val tokens = mutableListOf<String>()
        val breakIterator = BreakIterator.getWordInstance(Locale("th", "TH"))
        breakIterator.setText(clean)

        var start = breakIterator.first()
        var end = breakIterator.next()
        while (end != BreakIterator.DONE) {
            val token = clean.substring(start, end).trim()
            if (token.isNotEmpty()) {
                tokens.add(token)
            }
            start = end
            end = breakIterator.next()
        }
        return tokens
    }

    /**
     * Character-level Levenshtein Distance (Space-optimized O(min(m, n)))
     */
    fun levenshteinDistance(s1: String, s2: String): Int {
        if (s1 == s2) return 0
        if (s1.isEmpty()) return s2.length
        if (s2.isEmpty()) return s1.length

        val len1 = s1.length
        val len2 = s2.length

        var prev = IntArray(len2 + 1) { it }
        var curr = IntArray(len2 + 1)

        for (i in 1..len1) {
            curr[0] = i
            val c1 = s1[i - 1]
            for (j in 1..len2) {
                val c2 = s2[j - 1]
                val cost = if (c1 == c2) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            val temp = prev
            prev = curr
            curr = temp
        }

        return prev[len2]
    }

    /**
     * Token-level Levenshtein Distance for WER
     */
    fun levenshteinDistanceToken(s1: List<String>, s2: List<String>): Int {
        if (s1 == s2) return 0
        if (s1.isEmpty()) return s2.size
        if (s2.isEmpty()) return s1.size

        val len1 = s1.size
        val len2 = s2.size

        var prev = IntArray(len2 + 1) { it }
        var curr = IntArray(len2 + 1)

        for (i in 1..len1) {
            curr[0] = i
            val w1 = s1[i - 1]
            for (j in 1..len2) {
                val w2 = s2[j - 1]
                val cost = if (w1.equals(w2, ignoreCase = true)) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            val temp = prev
            prev = curr
            curr = temp
        }

        return prev[len2]
    }

    /**
     * Computes similarity between two strings (1.0 = identical, 0.0 = completely different).
     */
    fun calculateSimilarity(s1: String, s2: String): Float {
        val n1 = normalizeWhitespace(s1)
        val n2 = normalizeWhitespace(s2)
        if (n1.isEmpty() && n2.isEmpty()) return 1f
        val maxLen = kotlin.math.max(n1.length, n2.length)
        if (maxLen == 0) return 1f
        val dist = levenshteinDistance(n1, n2)
        return (maxLen - dist).toFloat() / maxLen.toFloat()
    }

    private fun normalizeWhitespace(text: String): String {
        return text.replace(Regex("\\s+"), " ").trim()
    }
}
