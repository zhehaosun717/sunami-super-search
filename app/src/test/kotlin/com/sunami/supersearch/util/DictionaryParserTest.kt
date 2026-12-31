package com.sunami.supersearch.util

import com.sunami.supersearch.model.SearchSuggestion
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DictionaryParserTest {

    @Test
    fun parsesGoogleGtxFullPosLabelsIntoAlignedAbbreviationsAndDeduplicatesHeadline() {
        val googleSuggestion = SearchSuggestion.TranslationSuggestion(
            sourceText = "ephemeral",
            translatedText = "短暂的",
            phonetic = "əˈfem(ə)rəl",
            extraDefinitions = listOf(
                "adjective: 短暂的；瞬息的；朝生暮死的",
                "noun: 蜉蝣；短命的事物",
            ),
            providerLabel = "Google 翻译",
        )

        val rows = OnlineSuggestClient.parseStructuredDictionarySenses(googleSuggestion)
        assertEquals(2, rows.size)
        assertEquals("adj.", rows[0].posBadge)
        assertEquals("短暂的；瞬息的；朝生暮死的", rows[0].meaningText)
        assertEquals("n.", rows[1].posBadge)
        assertEquals("蜉蝣；短命的事物", rows[1].meaningText)

        val verbAdverbSuggestion = SearchSuggestion.TranslationSuggestion(
            sourceText = "swiftly",
            translatedText = "迅速地",
            phonetic = null,
            extraDefinitions = listOf(
                "adverb: 迅速地；敏捷地",
                "verb: 快速移动",
            ),
            providerLabel = "Google 翻译",
        )
        val vaRows = OnlineSuggestClient.parseStructuredDictionarySenses(verbAdverbSuggestion)
        assertEquals(2, vaRows.size)
        assertEquals("adv.", vaRows[0].posBadge)
        assertEquals("v.", vaRows[1].posBadge)
    }

    @Test
    fun splitsYoudaoSingleAndMultiPosLinesAndFiltersSecondaryHeadwords() {
        val singlePosYoudao = SearchSuggestion.TranslationSuggestion(
            sourceText = "serendipity",
            translatedText = "n. 机缘巧合；意外发现珍奇事物的本领",
            phonetic = null,
            extraDefinitions = listOf("serendipitous: adj. 偶然发现的"),
            providerLabel = "词典释义",
        )
        val singleRows = OnlineSuggestClient.parseStructuredDictionarySenses(singlePosYoudao)
        assertEquals(1, singleRows.size)
        assertEquals("n.", singleRows[0].posBadge)
        assertEquals("机缘巧合；意外发现珍奇事物的本领", singleRows[0].meaningText)

        // Semicolon-separated multi-POS line from Youdao
        val multiPosSemicolon = SearchSuggestion.TranslationSuggestion(
            sourceText = "record",
            translatedText = "n. 记录，记载；唱片；vt. 记录，记载；录音；vi. 记录；adj. 创纪录的",
            phonetic = null,
            extraDefinitions = listOf("recorder: n. 录音机；记录器"),
            providerLabel = "词典释义",
        )
        val multiRows = OnlineSuggestClient.parseStructuredDictionarySenses(multiPosSemicolon)
        assertEquals(4, multiRows.size)
        assertEquals(DictionarySenseRow("n.", "记录，记载；唱片"), multiRows[0])
        assertEquals(DictionarySenseRow("vt.", "记录，记载；录音"), multiRows[1])
        assertEquals(DictionarySenseRow("vi.", "记录"), multiRows[2])
        assertEquals(DictionarySenseRow("adj.", "创纪录的"), multiRows[3])

        // Whitespace-separated multi-POS line from Youdao ("n. ... vi. ...")
        val multiPosSpace = SearchSuggestion.TranslationSuggestion(
            sourceText = "experiment",
            translatedText = "n. 实验，试验；尝试 vi. 做实验，进行试验",
            phonetic = null,
            extraDefinitions = emptyList(),
            providerLabel = "词典释义",
        )
        val spaceRows = OnlineSuggestClient.parseStructuredDictionarySenses(multiPosSpace)
        assertEquals(2, spaceRows.size)
        assertEquals(DictionarySenseRow("n.", "实验，试验；尝试"), spaceRows[0])
        assertEquals(DictionarySenseRow("vi.", "做实验，进行试验"), spaceRows[1])
    }

    @Test
    fun preservesPhraseTranslationWithoutPosBadgeWhenNoPosStructureExists() {
        val phraseSuggestion = SearchSuggestion.TranslationSuggestion(
            sourceText = "keep calm and carry on",
            translatedText = "保持冷静，继续前行",
            phonetic = null,
            extraDefinitions = emptyList(),
            providerLabel = "Google 翻译",
        )
        val rows = OnlineSuggestClient.parseStructuredDictionarySenses(phraseSuggestion)
        assertEquals(1, rows.size)
        assertNull(rows[0].posBadge)
        assertEquals("保持冷静，继续前行", rows[0].meaningText)
    }

    @Test
    fun selectsPronunciationLocaleFromCharacterScriptWithZeroColdStartWork() {
        // Confirm zero eager TTS state on cold class touch
        assertNull(LazyWordPronouncer.speakingWord.value)

        assertEquals(Locale.US, LazyWordPronouncer.selectLocaleForText("serendipity"))
        assertEquals(Locale.US, LazyWordPronouncer.selectLocaleForText("state-of-the-art"))
        assertEquals(Locale.JAPANESE, LazyWordPronouncer.selectLocaleForText("木漏れ日"))
        assertEquals(Locale.JAPANESE, LazyWordPronouncer.selectLocaleForText("カタカナ"))
        assertEquals(Locale.KOREAN, LazyWordPronouncer.selectLocaleForText("안녕하세요"))
        assertEquals(Locale.SIMPLIFIED_CHINESE, LazyWordPronouncer.selectLocaleForText("机缘巧合"))
        assertTrue(OnlineSuggestClient.normalizePosBadge("adjective") == "adj.")
    }
}
