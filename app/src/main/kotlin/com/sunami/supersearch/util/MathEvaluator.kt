package com.sunami.supersearch.util

import java.math.BigDecimal
import java.math.RoundingMode
import net.objecthunter.exp4j.ExpressionBuilder

object MathEvaluator {
    private val operatorChars = charArrayOf('+', '-', '*', '/', '^', '%')
    private val allowedExprRegex = Regex("^[0-9a-zA-Z.+\\-*/^%(),\\s]+$")
    private val bareNumberRegex = Regex("^[+\\-]?\\d+(\\.\\d+)?$")
    private val digitMultXRegex = Regex("(?<=\\d)[xX](?=\\d)")
    private val standalonePiTokenRegex = Regex("(?<![a-zA-Z])p(?![a-zA-Z])")
    private val unboundVariableXRegex = Regex("(?<![a-zA-Z])[xX](?![a-zA-Z0-9])")

    /**
     * Evaluates closed scalar mathematical expressions like `1*(3-2)+sin(30)` or `(128+256)×0.85`.
     * Returns `null` when unbound variable `x` is present or input is not a scalar calculation.
     */
    fun evaluateOrNull(raw: String): Pair<String, String>? {
        val trimmed = raw.trim()
        if (trimmed.length < 2) return null

        val normalized = trimmed
            .replace('（', '(')
            .replace('）', ')')
            .replace('\u2014', '-')
            .replace('\u2013', '-')
            .replace('－', '-')
            .replace('＋', '+')
            .replace('÷', '/')
            .replace('×', '*')
            .replace('π', 'p')
            .let { s ->
                // Convert 'x'/'X' strictly between digits (e.g. "3x4") into '*', leaving variable 'x' untouched
                val withMult = digitMultXRegex.replace(s, "*")
                standalonePiTokenRegex.replace(withMult, "pi")
            }

        if (unboundVariableXRegex.containsMatchIn(normalized)) return null
        if (bareNumberRegex.matches(normalized)) return null
        val hasOperator = normalized.any { it in operatorChars }
        val hasFunc = normalized.contains('(') && normalized.contains(')')
        if (!hasOperator && !hasFunc) return null
        if (!allowedExprRegex.matches(normalized)) return null

        // Avoid matching ordinary hyphenated search phrases like "gpt-4o" or "super-search"
        val hasDigit = normalized.any { it.isDigit() }
        if (!hasDigit && !normalized.contains("pi") && !normalized.contains("e")) return null

        return runCatching {
            val value = ExpressionBuilder(normalized).build().evaluate()
            if (value.isNaN() || value.isInfinite()) return null
            val bd = BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
            trimmed to bd.toPlainString()
        }.getOrNull()
    }
}
