package com.sunami.supersearch.i18n

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.sunami.supersearch.SuperSearchApp
import java.util.Locale

enum class AppLanguage(
    val tag: String,
    val nativeDisplayName: String,
    val googleHl: String,
    val googleTranslateTl: String,
) {
    SYSTEM(
        tag = "",
        nativeDisplayName = "System",
        googleHl = "en",
        googleTranslateTl = "en",
    ),
    ZH_CN(
        tag = "zh-CN",
        nativeDisplayName = "简体中文",
        googleHl = "zh-CN",
        googleTranslateTl = "zh-CN",
    ),
    ZH_TW(
        tag = "zh-TW",
        nativeDisplayName = "繁體中文",
        googleHl = "zh-TW",
        googleTranslateTl = "zh-TW",
    ),
    EN(
        tag = "en",
        nativeDisplayName = "English",
        googleHl = "en",
        googleTranslateTl = "en",
    ),
    JA(
        tag = "ja",
        nativeDisplayName = "日本語",
        googleHl = "ja",
        googleTranslateTl = "ja",
    ),
    KO(
        tag = "ko",
        nativeDisplayName = "한국어",
        googleHl = "ko",
        googleTranslateTl = "ko",
    );

    val isConcrete: Boolean
        get() = this != SYSTEM

    fun toJavaLocale(): Locale {
        return when (this) {
            SYSTEM -> Locale.getDefault()
            ZH_CN -> Locale.SIMPLIFIED_CHINESE
            ZH_TW -> Locale.TRADITIONAL_CHINESE
            EN -> Locale.ENGLISH
            JA -> Locale.JAPANESE
            KO -> Locale.KOREAN
        }
    }

    companion object {
        val CONCRETE_LANGUAGES: List<AppLanguage> = listOf(ZH_CN, ZH_TW, EN, JA, KO)

        private val TRADITIONAL_REGIONS = setOf("TW", "HK", "MO")

        fun fromPreferenceTag(rawTag: String?): AppLanguage {
            val cleaned = rawTag?.trim().orEmpty()
            if (cleaned.isEmpty() || cleaned.equals("system", ignoreCase = true)) {
                return SYSTEM
            }
            val normalized = cleaned.replace('_', '-').lowercase(Locale.ROOT)
            return when {
                normalized.startsWith("zh") -> {
                    if (normalized.contains("hant") ||
                        normalized.endsWith("-tw") ||
                        normalized.endsWith("-hk") ||
                        normalized.endsWith("-mo") ||
                        normalized.contains("-tw-") ||
                        normalized.contains("-hk-") ||
                        normalized.contains("-mo-")
                    ) {
                        ZH_TW
                    } else {
                        ZH_CN
                    }
                }
                normalized == "ja" || normalized.startsWith("ja-") -> JA
                normalized == "ko" || normalized.startsWith("ko-") -> KO
                normalized == "en" || normalized.startsWith("en-") -> EN
                else -> fromLocale(Locale.forLanguageTag(cleaned))
            }
        }

        fun fromLocale(locale: Locale): AppLanguage {
            val lang = locale.language.lowercase(Locale.ROOT)
            val country = locale.country.uppercase(Locale.ROOT)
            val script = runCatching { locale.script.lowercase(Locale.ROOT) }.getOrDefault("")
            val fullTag = runCatching { locale.toLanguageTag().lowercase(Locale.ROOT) }.getOrDefault("")

            return when {
                lang == "zh" -> {
                    if (script == "hant" ||
                        country in TRADITIONAL_REGIONS ||
                        fullTag.contains("hant")
                    ) {
                        ZH_TW
                    } else {
                        ZH_CN
                    }
                }
                lang == "ja" -> JA
                lang == "ko" -> KO
                else -> EN
            }
        }
    }
}

object AppLocaleManager {

    /**
     * Pure deterministic resolution:
     * 1. Explicit in-app preference `appLanguageTag` (if non-blank)
     * 2. Android 13+ per-app `LocaleManager.applicationLocales` (if set in OS Settings)
     * 3. Device `Locale` (`zh-TW`/`HK`/`MO`/`Hant` -> `ZH_TW`, other `zh` -> `ZH_CN`, `ja` -> `JA`, `ko` -> `KO`, else `EN`).
     */
    fun resolveEffectiveLanguage(
        appLanguageTag: String,
        systemAppLocale: Locale? = null,
        deviceLocale: Locale = Locale.getDefault(),
    ): AppLanguage {
        val fromPref = AppLanguage.fromPreferenceTag(appLanguageTag)
        if (fromPref.isConcrete) {
            return fromPref
        }
        if (systemAppLocale != null) {
            return AppLanguage.fromLocale(systemAppLocale)
        }
        return AppLanguage.fromLocale(deviceLocale)
    }

    fun resolveEffectiveLanguage(
        context: Context?,
        appLanguageTag: String,
    ): AppLanguage {
        val systemAppLocale = getAndroid13ApplicationLocaleOrNull(context)
        val deviceLocale = getTrueDeviceLocale(context)
        return resolveEffectiveLanguage(
            appLanguageTag = appLanguageTag,
            systemAppLocale = systemAppLocale,
            deviceLocale = deviceLocale,
        )
    }

    fun currentEffectiveLanguage(): AppLanguage {
        val app = SuperSearchApp.instanceOrNull
        val prefTag = SuperSearchApp.repoOrNull?.preferences?.value?.appLanguageTag.orEmpty()
        return resolveEffectiveLanguage(context = app, appLanguageTag = prefTag)
    }

    fun stringsFor(language: AppLanguage): AppStrings {
        val concrete = if (language.isConcrete) {
            language
        } else {
            resolveEffectiveLanguage(appLanguageTag = "")
        }
        return when (concrete) {
            AppLanguage.ZH_CN -> AppStringsZhCn
            AppLanguage.ZH_TW -> AppStringsZhTw
            AppLanguage.EN -> AppStringsEn
            AppLanguage.JA -> AppStringsJa
            AppLanguage.KO -> AppStringsKo
            AppLanguage.SYSTEM -> AppStringsEn
        }
    }

    fun stringsForTag(
        appLanguageTag: String,
        context: Context? = null,
    ): AppStrings {
        return stringsFor(resolveEffectiveLanguage(context = context, appLanguageTag = appLanguageTag))
    }

    /**
     * Pushes an in-app language change to Android 13+ (`API >= 33`) `LocaleManager.applicationLocales`
     * so System Settings -> App Languages stays two-way synchronized with in-app preferences.
     */
    fun syncToSystemLocaleManager(
        context: Context,
        appLanguageTag: String,
    ): String {
        val parsed = AppLanguage.fromPreferenceTag(appLanguageTag)
        val canonicalTag = if (parsed.isConcrete) parsed.tag else ""
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val localeManager = context.getSystemService(LocaleManager::class.java)
                if (localeManager != null) {
                    val targetList = if (canonicalTag.isEmpty()) {
                        LocaleList.getEmptyLocaleList()
                    } else {
                        LocaleList.forLanguageTags(canonicalTag)
                    }
                    val currentTags = localeManager.applicationLocales.toLanguageTags()
                    val targetTags = targetList.toLanguageTags()
                    if (!currentTags.equals(targetTags, ignoreCase = true)) {
                        localeManager.applicationLocales = targetList
                    }
                }
            }
        }
        return canonicalTag
    }

    /**
     * Reconciles external changes made by the user in Android 13+ System Settings -> App Languages
     * back into `AppPreferences.appLanguageTag`.
     *
     * Returns a non-null canonical tag (`""`, `"zh-CN"`, `"zh-TW"`, `"en"`, `"ja"`, `"ko"`) only when
     * `AppPreferences.appLanguageTag` needs updating, or `null` if already consistent.
     */
    fun reconcileWithSystemLocaleManager(
        context: Context,
        currentPrefTag: String,
        lastSyncedOsTag: String?,
    ): Pair<String?, String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            val normPref = AppLanguage.fromPreferenceTag(currentPrefTag).tag
            return null to normPref
        }

        val osLocale = getAndroid13ApplicationLocaleOrNull(context)
        val osCanonicalTag = osLocale?.let { AppLanguage.fromLocale(it).tag }.orEmpty()
        val prefCanonicalTag = AppLanguage.fromPreferenceTag(currentPrefTag).tag

        // First boot with Android 13+ sync tracking:
        if (lastSyncedOsTag == null) {
            return when {
                // User had an in-app pref saved before sync tracking: push pref -> OS
                prefCanonicalTag.isNotEmpty() && osCanonicalTag.isEmpty() -> {
                    syncToSystemLocaleManager(context, prefCanonicalTag)
                    null to prefCanonicalTag
                }
                // User set per-app language in OS Settings while in-app pref was SYSTEM (""):
                // keep pref as "" (Follow System / OS per-app) or mirror if pref was different
                prefCanonicalTag.isNotEmpty() && osCanonicalTag != prefCanonicalTag -> {
                    osCanonicalTag to osCanonicalTag
                }
                else -> null to osCanonicalTag
            }
        }

        // If OS per-app locale changed since our last sync, the user edited it in System Settings!
        if (osCanonicalTag != lastSyncedOsTag) {
            val updatedPref = if (prefCanonicalTag != osCanonicalTag) osCanonicalTag else null
            return updatedPref to osCanonicalTag
        }

        // Otherwise, if in-app pref differs from OS per-app locale, push in-app pref -> OS
        if (prefCanonicalTag != osCanonicalTag) {
            syncToSystemLocaleManager(context, prefCanonicalTag)
            return null to prefCanonicalTag
        }

        return null to osCanonicalTag
    }

    fun getAndroid13ApplicationLocaleOrNull(context: Context?): Locale? {
        if (context == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return null
        }
        return runCatching {
            val lm = context.getSystemService(LocaleManager::class.java)
            val locales = lm?.applicationLocales
            if (locales != null && !locales.isEmpty) locales.get(0) else null
        }.getOrNull()
    }

    fun getTrueDeviceLocale(context: Context?): Locale {
        if (context != null) {
            runCatching {
                val sysLocales = Resources.getSystem().configuration.locales
                if (!sysLocales.isEmpty) {
                    return sysLocales.get(0)
                }
            }
        }
        return Locale.getDefault()
    }
}

/**
 * Returns a localized [Context] configured for [appLanguageTag] on Android 9 through 17,
 * suitable for resolving XML `Resources`, `RemoteViews` / `WidgetUpdater`, and localized `Toast` text.
 */
fun Context.withConfiguredAppLocale(
    appLanguageTag: String = SuperSearchApp.repoOrNull?.preferences?.value?.appLanguageTag.orEmpty(),
): Context {
    val effective = AppLocaleManager.resolveEffectiveLanguage(context = this, appLanguageTag = appLanguageTag)
    val targetLocale = effective.toJavaLocale()
    return runCatching {
        val currentConfig = resources.configuration
        val updatedConfig = Configuration(currentConfig).apply {
            setLocale(targetLocale)
            setLocales(LocaleList(targetLocale))
        }
        createConfigurationContext(updatedConfig)
    }.getOrDefault(this)
}

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { AppStringsZhCn }

val LocalAppLanguage = staticCompositionLocalOf<AppLanguage> { AppLanguage.ZH_CN }

@Composable
fun ProvideAppStrings(
    appLanguageTag: String,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val effectiveLanguage = remember(appLanguageTag, configuration) {
        AppLocaleManager.resolveEffectiveLanguage(context = context, appLanguageTag = appLanguageTag)
    }
    val strings = remember(effectiveLanguage) {
        AppLocaleManager.stringsFor(effectiveLanguage)
    }
    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalAppLanguage provides effectiveLanguage,
        content = content,
    )
}
