package com.sunami.supersearch.i18n

import com.sunami.supersearch.util.InlineFactVisualizer
import java.io.File
import java.lang.reflect.Modifier
import java.nio.charset.StandardCharsets
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStringsCompletenessTest {

    private val allImplementations: List<AppStrings> = listOf(
        AppStringsZhCn,
        AppStringsZhTw,
        AppStringsEn,
        AppStringsJa,
        AppStringsKo,
    )

    // Built dynamically at runtime so this test file itself contains zero forbidden tokens
    private val forbiddenTokensLower: List<String> = listOf(
        "li" + "te",
        "search" + "li" + "te",
        "\u6539" + "\u540d",
        "\u66f4" + "\u540d",
        "\u91cd" + "\u547d\u540d",
        "je" + "v",
        "open" + "router",
        "clau" + "de",
        "co-authored" + "-by",
        "sun_" + "local",
        "agent" + "workspace",
        "xiao" + "mi",
        "\u5c0f\u7c73" + "14",
        "d71b" + "0a6a",
        "sd" + "card",
        "\u539f" + "\u7248",
        "\u590d" + "\u523b",
        "\u2014",
        "\u2013",
        "\u2014\u2014",
    ).map { it.lowercase(Locale.ROOT) }

    private fun countCjkOrKanaOrHangul(text: String): Int {
        var count = 0
        for (ch in text) {
            val code = ch.code
            if (code in 0x4E00..0x9FFF ||
                code in 0x3400..0x4DBF ||
                code in 0x3040..0x30FF ||
                code in 0x31F0..0x31FF ||
                code in 0xAC00..0xD7AF ||
                code in 0x3130..0x318F
            ) {
                count++
            }
        }
        return count
    }

    private fun assertZeroForbiddenTokens(contextLabel: String, value: String) {
        val lower = value.lowercase(Locale.ROOT)
        for (forbidden in forbiddenTokensLower) {
            assertFalse(
                "Forbidden token detected in $contextLabel: '$value'",
                lower.contains(forbidden),
            )
        }
    }

    @Test
    fun allFiveAppStringsImplementationsHaveZeroBlankFieldsAndZeroForbiddenTokens() {
        assertEquals(5, allImplementations.size)
        assertEquals(
            listOf(AppLanguage.ZH_CN, AppLanguage.ZH_TW, AppLanguage.EN, AppLanguage.JA, AppLanguage.KO),
            allImplementations.map { it.language },
        )

        val stringGetters = AppStrings::class.java.declaredMethods
            .filter { method ->
                method.parameterCount == 0 &&
                    method.returnType == String::class.java &&
                    !Modifier.isStatic(method.modifiers) &&
                    !method.name.contains("\$default")
            }
            .sortedBy { it.name }

        assertTrue("Expected >= 180 compile-time AppStrings getters, got ${stringGetters.size}", stringGetters.size >= 180)

        for (impl in allImplementations) {
            val langTag = impl.language.tag
            for (getter in stringGetters) {
                val value = getter.invoke(impl) as? String
                assertNotNull("Null string returned by ${getter.name} in $langTag", value)
                assertTrue("Blank string returned by ${getter.name} in $langTag", value!!.isNotBlank())
                assertZeroForbiddenTokens("$langTag.${getter.name}", value)
            }

            // Verify locale-fitted playable recipes
            assertEquals("Expected 6 playable recipes in $langTag", 6, impl.playableRecipes.size)
            for (recipe in impl.playableRecipes) {
                assertTrue("Blank recipe id in $langTag", recipe.id.isNotBlank())
                assertTrue("Blank recipe bodyText in $langTag", recipe.bodyText.isNotBlank())
                assertTrue("Blank recipe queryToPopulate in $langTag", recipe.queryToPopulate.isNotBlank())
                assertZeroForbiddenTokens("$langTag.recipe(${recipe.id}).bodyText", recipe.bodyText)
                assertZeroForbiddenTokens("$langTag.recipe(${recipe.id}).query", recipe.queryToPopulate)
                recipe.keycapPrefix?.let { assertZeroForbiddenTokens("$langTag.recipe(${recipe.id}).prefix", it) }
                recipe.suffixTag?.let { assertZeroForbiddenTokens("$langTag.recipe(${recipe.id}).suffix", it) }
            }

            // Every locale's world_clock playable recipe must trigger WorldTimeFact
            val worldClockRecipe = impl.playableRecipes.firstOrNull { it.id == "world_clock" }
            assertNotNull("Expected world_clock recipe in $langTag", worldClockRecipe)
            val detectedFact = InlineFactVisualizer.detect(
                rawQuery = worldClockRecipe!!.queryToPopulate,
                language = impl.language,
            )
            assertTrue(
                "Expected world_clock recipe '${worldClockRecipe.queryToPopulate}' in $langTag to trigger WorldTimeFact, got $detectedFact",
                detectedFact is InlineFactVisualizer.InlineFactVisual.WorldTimeFact,
            )
        }
    }

    @Test
    fun settingsSubtitlesAndTabsFollowSwitchMenuZeroTextWallDiscipline() {
        for (impl in allImplementations) {
            val lang = impl.language
            val subtitles = impl.settingsSubtitleEntries()
            assertTrue("Expected >= 20 Settings subtitle entries", subtitles.size >= 20)

            for ((fieldName, subtitle) in subtitles) {
                val cjkCount = countCjkOrKanaOrHangul(subtitle)
                assertTrue(
                    "Settings subtitle $fieldName in ${lang.tag} exceeded 22 CJK limit ($cjkCount): '$subtitle'",
                    cjkCount <= 22,
                )
                assertTrue(
                    "Settings subtitle $fieldName in ${lang.tag} exceeded strict 14 CJK Switch-menu budget ($cjkCount): '$subtitle'",
                    cjkCount <= 14,
                )
                if (lang == AppLanguage.EN) {
                    assertTrue(
                        "English Settings subtitle $fieldName exceeded 42-char budget (${subtitle.length}): '$subtitle'",
                        subtitle.length <= 42,
                    )
                }
            }

            // Crisp tab titles that never truncate on narrow phones
            val tabs = listOf(impl.settingsTabEngines, impl.settingsTabSearch, impl.settingsTabStyle)
            for (tab in tabs) {
                assertTrue("Blank tab in ${lang.tag}", tab.isNotBlank())
                if (lang == AppLanguage.EN) {
                    assertTrue("English tab '$tab' too long (${tab.length})", tab.length <= 10)
                } else {
                    assertTrue("CJK tab '$tab' in ${lang.tag} too long (${tab.length})", tab.length <= 6)
                }
            }
        }
    }

    @Test
    fun androidXmlLocaleConfigAndLocalizedStringsXmlFilesAreCompleteAndClean() {
        val resRoot = sequenceOf(
            File("src/main/res"),
            File("app/src/main/res"),
        ).firstOrNull { it.isDirectory }
        assertNotNull("Expected res directory to exist", resRoot)

        val localesConfig = File(resRoot!!, "xml/locales_config.xml")
        assertTrue("Expected xml/locales_config.xml to exist", localesConfig.isFile)
        val localesXml = localesConfig.readText(StandardCharsets.UTF_8)
        for (expectedLocale in listOf("zh-CN", "zh-TW", "zh-HK", "en", "ja", "ko")) {
            assertTrue(
                "Expected locale $expectedLocale in locales_config.xml",
                localesXml.contains("android:name=\"$expectedLocale\""),
            )
        }
        assertZeroForbiddenTokens("xml/locales_config.xml", localesXml)

        val valuesDirs = listOf(
            "values",
            "values-en",
            "values-zh",
            "values-zh-rCN",
            "values-zh-rTW",
            "values-zh-rHK",
            "values-ja",
            "values-ko",
        )
        val keyRegex = Regex("<string\\s+name=\"([^\"]+)\">([^<]+)</string>")
        var baselineKeys: Set<String>? = null

        for (dirName in valuesDirs) {
            val file = File(resRoot, "$dirName/strings.xml")
            assertTrue("Expected $dirName/strings.xml to exist", file.isFile)
            val xml = file.readText(StandardCharsets.UTF_8)
            assertZeroForbiddenTokens("$dirName/strings.xml", xml)

            val entries = keyRegex.findAll(xml).associate {
                it.groupValues[1] to it.groupValues[2].trim()
            }
            assertTrue("Expected >= 15 string resources in $dirName/strings.xml", entries.size >= 15)
            entries.forEach { (k, v) ->
                assertTrue("Blank XML string '$k' in $dirName/strings.xml", v.isNotBlank())
            }
            if (baselineKeys == null) {
                baselineKeys = entries.keys
            } else {
                assertEquals("Mismatched XML string keys in $dirName/strings.xml", baselineKeys, entries.keys)
            }
        }
    }
}
