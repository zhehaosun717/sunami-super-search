package com.sunami.supersearch.util

import net.sourceforge.pinyin4j.PinyinHelper as Pinyin4j
import net.sourceforge.pinyin4j.format.HanyuPinyinCaseType
import net.sourceforge.pinyin4j.format.HanyuPinyinOutputFormat
import net.sourceforge.pinyin4j.format.HanyuPinyinToneType
import net.sourceforge.pinyin4j.format.HanyuPinyinVCharType

object PinyinHelper {
    private val format = HanyuPinyinOutputFormat().apply {
        caseType = HanyuPinyinCaseType.LOWERCASE
        toneType = HanyuPinyinToneType.WITHOUT_TONE
        vCharType = HanyuPinyinVCharType.WITH_V
    }

    data class PinyinForms(
        val fullSet: Set<String>,
        val initialsSet: Set<String>,
    )

    /**
     * Generates polyphonic-aware full pinyin & pinyin initials combinations (bounded to 16 combinations
     * to avoid exponential blowup on long labels while retaining multi-polyphone readings).
     */
    fun buildForms(text: String): PinyinForms {
        if (text.isBlank()) return PinyinForms(emptySet(), emptySet())
        var fullCombos = listOf(StringBuilder())
        var initCombos = listOf(StringBuilder())

        for (ch in text) {
            when {
                ch.code in 0x4E00..0x9FFF -> {
                    val readings = runCatching {
                        Pinyin4j.toHanyuPinyinStringArray(ch, format)
                    }.getOrNull()
                        ?.map { it.lowercase() }
                        ?.distinct()
                        ?.take(4)
                        .orEmpty()

                    if (readings.isEmpty()) continue

                    val nextFull = ArrayList<StringBuilder>(minOf(16, fullCombos.size * readings.size))
                    for (prefix in fullCombos) {
                        for (r in readings) {
                            if (nextFull.size < 16) {
                                nextFull.add(StringBuilder(prefix).append(r))
                            }
                        }
                    }
                    fullCombos = nextFull

                    val initials = readings.mapNotNull { it.firstOrNull() }.distinct()
                    val nextInit = ArrayList<StringBuilder>(minOf(16, initCombos.size * initials.size))
                    for (prefix in initCombos) {
                        for (ini in initials) {
                            if (nextInit.size < 16) {
                                nextInit.add(StringBuilder(prefix).append(ini))
                            }
                        }
                    }
                    initCombos = nextInit
                }
                ch.isLetterOrDigit() -> {
                    val lower = ch.lowercaseChar()
                    fullCombos.forEach { it.append(lower) }
                    initCombos.forEach { it.append(lower) }
                }
            }
        }

        val fullSet = fullCombos.map { it.toString() }.filter { it.isNotEmpty() }.toSet()
        val initSet = initCombos.map { it.toString() }.filter { it.isNotEmpty() }.toSet()
        return PinyinForms(fullSet = fullSet, initialsSet = initSet)
    }

    fun generateDefaultTag(name: String): String {
        val forms = buildForms(name.trim())
        val initials = forms.initialsSet.firstOrNull().orEmpty()
        val full = forms.fullSet.firstOrNull().orEmpty()
        return listOf(initials, full)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
    }
}
