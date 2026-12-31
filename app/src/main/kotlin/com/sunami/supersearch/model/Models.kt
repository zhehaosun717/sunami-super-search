package com.sunami.supersearch.model

import kotlinx.serialization.Serializable

/**
 * Search engine configuration entry compatible with `.sp` JSON search engine backup arrays.
 * Format example:
 * `{"icon":2130837637,"id":7,"name":"哔哩哔哩","tags":"bl","type":2005,"url":"bilibili://search?keyword=%s"}`
 */
@Serializable
data class SearchProviderEntity(
    val id: Long = 0L,
    val name: String = "",
    val url: String = "",
    val tags: String = "",
    val type: Int = TYPE_CUSTOM,
    val icon: Int = LEGACY_DEFAULT_ICON,
) {
    companion object {
        const val TYPE_BAIDU = 2001
        const val TYPE_GOOGLE = 2002
        const val TYPE_BING = 2004
        const val TYPE_CUSTOM = 2005
        const val LEGACY_DEFAULT_ICON = 2130837637
    }
}

@Serializable
enum class PinKind {
    APP,
    TEXT,
}

@Serializable
data class PinItem(
    val id: Long,
    val kind: PinKind,
    val value: String, // packageName for APP, query or URL for TEXT
    val label: String = "",
)

@Serializable
data class HistoryItem(
    val text: String,
    val timestamp: Long,
)

@Serializable
enum class FreezerMode {
    AUTO,
    HAIL,
    ICEBOX,
}

@Serializable
enum class ExternalWakeQueryBehavior {
    CLEAR,
    SELECT_ALL,
    KEEP,
}

@Serializable
enum class QueryInputSource {
    INPUT,
    CLIPBOARD,
}

@Serializable
enum class RouteTargetKind {
    PROVIDER,
    APP,
    INSTANT_FACT,
    DIRECT_URL,
}

@Serializable
enum class RouteEngineSource {
    LOCAL_MICRO_ROUTER,
}

@Serializable
enum class IntentCategory {
    SHOPPING,
    VIDEO_BILI,
    DICT_JP,
    DICT_KR,
    DICT_RU,
    DICT_EN,
    WAYBILL,
    CLIPBOARD_URL,
    APP_LAUNCH,
    CONVERSION_FACT,
}

@Serializable
data class IntentRouteDecision(
    val targetId: String,
    val targetKind: RouteTargetKind,
    val category: IntentCategory,
    val confidence: Double,
    val effectiveQuery: String,
    val displayTitle: String,
    val displaySubtitle: String,
    val engineSource: RouteEngineSource = RouteEngineSource.LOCAL_MICRO_ROUTER,
    val provider: SearchProviderEntity? = null,
    val app: InstalledAppEntry? = null,
    val instantFactAnswer: String? = null,
    val latencyMicros: Long = 0L,
)

@Serializable
data class AppPreferences(
    val defaultProviderId: Long = 2L, // Google by default
    val translationProviderId: Long = 4L, // Iciba / Dictionary by default
    val googleFirst: Boolean = false,
    val useCustomTabs: Boolean = false,
    val targetBrowserPackage: String = "",
    val autoCloseAfterSearch: Boolean = true,
    val enterActivatesFirstSuggestion: Boolean = false,
    val showQrButton: Boolean = true,
    val showScreenSearchButton: Boolean = true,
    val preferZeroPopupCapture: Boolean = true,
    val disableOpenExitAnimation: Boolean = false,
    val hideSearchHint: Boolean = false,
    val cardCornerRadiusDp: Int = 22,
    val firstScreenNoKeyboard: Boolean = false,
    val onExternalWakeQueryBehavior: ExternalWakeQueryBehavior = ExternalWakeQueryBehavior.CLEAR,
    val autoEngineIcon: Boolean = true,
    val launcherStartAction: String = START_ACTION_SEARCH_BOX, // "search_box" or "screen_search"
    val enableHistory: Boolean = true,
    val enableQuickTagSearch: Boolean = true,
    val enableLocalSmartRoute: Boolean = true,
    val enableNetSuggest: Boolean = true,
    val enableRealtimeTranslation: Boolean = true,
    val enableCalculator: Boolean = true,
    val enableAppSearch: Boolean = true,
    val showClipboardChipOnFocus: Boolean = true,
    val freezerMode: FreezerMode = FreezerMode.AUTO,
    val widgetShowQr: Boolean = true,
    val widgetShowScreenSearch: Boolean = false,
    val widgetForceGoogleIcon: Boolean = false,
    val widgetHorizontalMarginDp: Int = 4,
    val dynamicColor: Boolean = true,
    val darkThemeMode: Int = 0, // 0 = System, 1 = Light, 2 = Dark
    val dismissedPlayableRecipes: Boolean = false,
    val appLanguageTag: String = "", // "" = Follow System, "zh-CN", "zh-TW", "en", "ja", "ko"
) {
    companion object {
        const val START_ACTION_SEARCH_BOX = "search_box"
        const val START_ACTION_SCREEN_SEARCH = "screen_search"
    }
}

@Serializable
data class InstalledAppEntry(
    val packageName: String,
    val label: String,
    val labelLower: String,
    val pinyinFullSet: Set<String>,
    val pinyinInitialsSet: Set<String>,
    val isSystem: Boolean,
    val isEnabled: Boolean,
    val isSuspended: Boolean,
    val lastUpdateTime: Long = 0L,
) {
    val isFrozen: Boolean
        get() = !isEnabled || isSuspended
}

@Serializable
data class PersistedAppIndex(
    val version: Int = 1,
    val localeTag: String = "",
    val entries: List<InstalledAppEntry> = emptyList(),
)

@Serializable
data class AppUsageStat(
    val launchCount: Int = 0,
    val lastLaunchEpochMs: Long = 0L,
)

sealed interface SearchSuggestion {
    val key: String

    data class ClipboardSuggestion(
        val text: String,
        val isUrl: Boolean,
    ) : SearchSuggestion {
        override val key: String = "clip_${text.hashCode()}"
    }

    data class UrlSuggestion(
        val rawInput: String,
        val normalizedUrl: String,
    ) : SearchSuggestion {
        override val key: String = "url_$normalizedUrl"
    }

    data class QuickTagSuggestion(
        val provider: SearchProviderEntity,
        val keyword: String,
        val matchedTag: String,
    ) : SearchSuggestion {
        override val key: String = "quick_${provider.id}_$keyword"
    }

    data class ProviderSwitchGroup(
        val keyword: String,
        val filterText: String,
        val providers: List<SearchProviderEntity>,
    ) : SearchSuggestion {
        override val key: String = "providers_${keyword}_$filterText"
    }

    data class MathSuggestion(
        val expression: String,
        val formattedResult: String,
    ) : SearchSuggestion {
        override val key: String = "math_$expression"
    }

    data class TranslationSuggestion(
        val sourceText: String,
        val translatedText: String,
        val phonetic: String?,
        val extraDefinitions: List<String>,
        val providerLabel: String,
    ) : SearchSuggestion {
        override val key: String = "trans_$sourceText"
    }

    data class AppResultsGroup(
        val apps: List<InstalledAppEntry>,
    ) : SearchSuggestion {
        override val key: String = "apps_${apps.firstOrNull()?.packageName}_${apps.size}"
    }

    data class HistorySuggestion(
        val item: HistoryItem,
    ) : SearchSuggestion {
        override val key: String = "hist_${item.text}"
    }

    data class NetAutocompleteSuggestion(
        val suggestionText: String,
        val sourceLabel: String,
    ) : SearchSuggestion {
        override val key: String = "net_$suggestionText"
    }
}
