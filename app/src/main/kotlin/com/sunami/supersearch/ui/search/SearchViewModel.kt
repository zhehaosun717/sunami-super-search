package com.sunami.supersearch.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sunami.supersearch.SuperSearchApp
import com.sunami.supersearch.data.MemoryTrimPolicy
import com.sunami.supersearch.data.RegionalPresets
import com.sunami.supersearch.i18n.AppLanguage
import com.sunami.supersearch.i18n.AppLocaleManager
import com.sunami.supersearch.model.AppPreferences
import com.sunami.supersearch.model.InstalledAppEntry
import com.sunami.supersearch.model.IntentRouteDecision
import com.sunami.supersearch.model.PinItem
import com.sunami.supersearch.model.PinKind
import com.sunami.supersearch.model.QueryInputSource
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.model.SearchSuggestion
import com.sunami.supersearch.router.HybridIntentRouter
import com.sunami.supersearch.router.LocalIntentRouter
import com.sunami.supersearch.router.SmartRouteUiState
import com.sunami.supersearch.util.InlineFactVisualizer
import com.sunami.supersearch.util.LauncherHelper
import com.sunami.supersearch.util.LazyWordPronouncer
import com.sunami.supersearch.util.MathEvaluator
import com.sunami.supersearch.util.OnlineSuggestClient
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SearchViewModel : ViewModel() {

    private val repo = SuperSearchApp.repo

    val preferences: StateFlow<AppPreferences> = repo.preferences
    val providers: StateFlow<List<SearchProviderEntity>> = repo.providers
    val pins: StateFlow<List<PinItem>> = repo.pins
    val installedApps: StateFlow<List<InstalledAppEntry>> = repo.installedApps

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _googleReachableOverride = MutableStateFlow(false)

    val activeProvider: StateFlow<SearchProviderEntity> = combine(
        repo.providers,
        repo.preferences,
        _googleReachableOverride,
    ) { _, prefs, googleOk ->
        repo.getActiveProvider(overrideGoogleFirst = prefs.googleFirst && googleOk)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = repo.getActiveProvider()
    )

    private val _clipboardText = MutableStateFlow<String?>(null)
    val clipboardText: StateFlow<String?> = _clipboardText.asStateFlow()

    private val _clipboardDismissed = MutableStateFlow(false)
    val clipboardDismissed: StateFlow<Boolean> = _clipboardDismissed.asStateFlow()

    private val _noSuggestionMode = MutableStateFlow(false)
    val noSuggestionMode: StateFlow<Boolean> = _noSuggestionMode.asStateFlow()

    private val _expandAllHistory = MutableStateFlow(false)

    private val _onlineTranslation = MutableStateFlow<SearchSuggestion.TranslationSuggestion?>(null)
    private val _onlineNetSuggestions = MutableStateFlow<List<SearchSuggestion.NetAutocompleteSuggestion>>(emptyList())

    private val hybridRouter by lazy(LazyThreadSafetyMode.NONE) { HybridIntentRouter() }
    private val _smartRouteState = MutableStateFlow<SmartRouteUiState>(SmartRouteUiState.Hidden)
    val smartRouteState: StateFlow<SmartRouteUiState> = _smartRouteState.asStateFlow()

    private val _clipboardSmartRoute = MutableStateFlow<IntentRouteDecision?>(null)
    val clipboardSmartRoute: StateFlow<IntentRouteDecision?> = _clipboardSmartRoute.asStateFlow()

    val inlineFactVisual: StateFlow<InlineFactVisualizer.InlineFactVisual?> = combine(
        _query,
        _noSuggestionMode,
        repo.preferences.map { it.appLanguageTag }.distinctUntilChanged(),
    ) { rawQuery, noSug, langTag ->
        if (noSug || rawQuery.isBlank()) {
            null
        } else {
            val lang = AppLocaleManager.resolveEffectiveLanguage(SuperSearchApp.instanceOrNull, langTag)
            InlineFactVisualizer.detect(rawQuery, language = lang)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null,
    )

    private var onlineJob: Job? = null

    init {
        viewModelScope.launch {
            repo.preferences
                .map { it.enableLocalSmartRoute to it.appLanguageTag }
                .distinctUntilChanged()
                .collect {
                    evaluateLocalSmartRouting(_query.value)
                    evaluateClipboardSmartRoute(_clipboardText.value)
                }
        }
    }

    val suggestions: StateFlow<List<SearchSuggestion>> = combine(
        _query,
        repo.preferences,
        repo.history,
        combine(repo.installedApps, repo.appUsageStats) { apps, usage -> apps.size to usage.size },
        _noSuggestionMode,
    ) { rawQuery, prefs, historyList, _, noSug ->
        LocalInputSnapshot(rawQuery, prefs, historyList, noSug)
    }.combine(
        combine(_onlineTranslation, _onlineNetSuggestions, _clipboardText, _expandAllHistory) { trans, net, clip, expHist ->
            OnlineSnapshot(trans, net, clip, expHist)
        }
    ) { local, online ->
        if (local.noSug || local.rawQuery.isEmpty()) {
            return@combine emptyList()
        }

        val list = ArrayList<SearchSuggestion>()

        // 1. Space-only input -> quick clipboard suggestion trigger
        if (local.rawQuery.isNotEmpty() && local.rawQuery.isBlank()) {
            val clip = online.clip?.trim().orEmpty()
            if (clip.isNotEmpty()) {
                list.add(
                    SearchSuggestion.ClipboardSuggestion(
                        text = clip,
                        isUrl = LauncherHelper.detectUrlOrNull(clip) != null
                    )
                )
            }
            return@combine list
        }

        val trimmed = local.rawQuery.trim()

        // 2. Suffix inline engine switcher: `{keyword}-{filter}`
        val dashMatch = findInlineEngineSplit(trimmed)
        if (dashMatch != null) {
            val (kw, filter) = dashMatch
            val matchedProviders = repo.filterProvidersByNameOrTag(filter)
            if (matchedProviders.isNotEmpty()) {
                list.add(
                    SearchSuggestion.ProviderSwitchGroup(
                        keyword = kw,
                        filterText = filter,
                        providers = matchedProviders
                    )
                )
            }
        }

        // 3. Prefix quick tag search: `{tag} {keyword}`
        if (local.prefs.enableQuickTagSearch) {
            val spaceIdx = trimmed.indexOfFirst { it == ' ' || it == '　' }
            if (spaceIdx > 0 && spaceIdx < trimmed.length - 1) {
                val tagPart = trimmed.substring(0, spaceIdx).trim()
                val kwPart = trimmed.substring(spaceIdx + 1).trim()
                if (tagPart.isNotEmpty() && kwPart.isNotEmpty()) {
                    val matchedProvider = repo.matchProviderByQuickTag(tagPart)
                    if (matchedProvider != null) {
                        list.add(
                            SearchSuggestion.QuickTagSuggestion(
                                provider = matchedProvider,
                                keyword = kwPart,
                                matchedTag = tagPart
                            )
                        )
                    }
                }
            }
        }

        // 4. Direct URL / DeepLink detection
        LauncherHelper.detectUrlOrNull(trimmed)?.let { normalizedUrl ->
            list.add(SearchSuggestion.UrlSuggestion(rawInput = trimmed, normalizedUrl = normalizedUrl))
        }

        // 5. Expression Calculator (`exp4j`)
        if (local.prefs.enableCalculator) {
            MathEvaluator.evaluateOrNull(trimmed)?.let { (expr, resultStr) ->
                list.add(SearchSuggestion.MathSuggestion(expression = expr, formattedResult = resultStr))
            }
        }

        // 6. Local & Frozen Apps (`AppSearcher`)
        if (local.prefs.enableAppSearch) {
            val matchedApps = repo.searchInstalledApps(trimmed)
            if (matchedApps.isNotEmpty()) {
                list.add(SearchSuggestion.AppResultsGroup(apps = matchedApps))
            }
        }

        // 7. Realtime Translation
        if (local.prefs.enableRealtimeTranslation && online.trans != null) {
            list.add(online.trans)
        }

        // 8. Search History
        if (local.prefs.enableHistory) {
            val qLower = trimmed.lowercase()
            val matchedHist = local.history
                .filter { it.text.lowercase().contains(qLower) }
                .let { if (online.expandHistory) it.take(20) else it.take(3) }
            matchedHist.forEach { list.add(SearchSuggestion.HistorySuggestion(it)) }
        }

        // 9. HTTPS Search Engine Autocomplete
        if (local.prefs.enableNetSuggest) {
            list.addAll(online.net)
        }

        list
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private data class LocalInputSnapshot(
        val rawQuery: String,
        val prefs: AppPreferences,
        val history: List<com.sunami.supersearch.model.HistoryItem>,
        val noSug: Boolean,
    )

    private data class OnlineSnapshot(
        val trans: SearchSuggestion.TranslationSuggestion?,
        val net: List<SearchSuggestion.NetAutocompleteSuggestion>,
        val clip: String?,
        val expandHistory: Boolean,
    )

    fun onQueryChanged(newQuery: String) {
        _query.value = newQuery
        _expandAllHistory.value = false
        evaluateLocalSmartRouting(newQuery)
        scheduleOnlineQueries(newQuery)
    }

    fun refreshGoogleFirstIfEnabled() {
        val prefs = repo.preferences.value
        if (!prefs.googleFirst) {
            _googleReachableOverride.value = false
            return
        }
        viewModelScope.launch {
            _googleReachableOverride.value = OnlineSuggestClient.isGoogleReachable()
        }
    }

    fun updateClipboardSnapshot(text: String?) {
        val cleaned = text?.trim()?.takeIf { it.isNotEmpty() }
        if (cleaned != _clipboardText.value) {
            _clipboardText.value = cleaned
            _clipboardDismissed.value = false
            evaluateClipboardSmartRoute(cleaned)
        }
    }

    fun dismissClipboardChip() {
        _clipboardDismissed.value = true
    }

    fun resetNoSuggestionMode() {
        if (_noSuggestionMode.value) {
            _noSuggestionMode.value = false
        }
    }

    fun toggleNoSuggestionMode() {
        val next = !_noSuggestionMode.value
        _noSuggestionMode.value = next
        if (next) {
            onlineJob?.cancel()
            _onlineTranslation.value = null
            _onlineNetSuggestions.value = emptyList()
            _smartRouteState.value = SmartRouteUiState.Hidden
        } else {
            evaluateLocalSmartRouting(_query.value)
            scheduleOnlineQueries(_query.value)
        }
    }

    /**
     * Cancels in-flight network autocomplete/translation jobs and clears transient suggestion state
     * when the overlay moves to the background (`moveTaskToBack` / `onStop`), maintaining `0.0%` idle CPU.
     */
    fun onOverlayHidden(clearQueryIfConfigured: Boolean) {
        onlineJob?.cancel()
        onlineJob = null
        LazyWordPronouncer.stopIfActive()
        _onlineTranslation.value = null
        _onlineNetSuggestions.value = emptyList()
        _expandAllHistory.value = false
        if (clearQueryIfConfigured &&
            MemoryTrimPolicy.shouldPreClearQueryOnDismiss(
                repo.preferences.value.onExternalWakeQueryBehavior
            )
        ) {
            _noSuggestionMode.value = false
            _smartRouteState.value = SmartRouteUiState.Hidden
            if (_query.value.isNotEmpty()) {
                _query.value = ""
            }
        }
    }

    private fun resolveActiveLanguage(prefs: AppPreferences = repo.preferences.value): AppLanguage {
        return AppLocaleManager.resolveEffectiveLanguage(
            context = SuperSearchApp.instanceOrNull,
            appLanguageTag = prefs.appLanguageTag,
        )
    }

    private fun evaluateLocalSmartRouting(rawQuery: String) {
        val prefs = repo.preferences.value
        if (_noSuggestionMode.value || !prefs.enableLocalSmartRoute || rawQuery.isBlank()) {
            _smartRouteState.value = SmartRouteUiState.Hidden
            return
        }

        val routingCtx = LocalIntentRouter.RoutingContext(
            rawQuery = rawQuery,
            source = QueryInputSource.INPUT,
            providers = repo.providers.value,
            installedApps = repo.installedApps.value,
            appUsageStats = repo.appUsageStats.value,
            language = resolveActiveLanguage(prefs),
        )

        when (
            val fastEval = hybridRouter.evaluateFastLocal(
                ctx = routingCtx,
                prefs = prefs,
                matchQuickTag = repo::matchProviderByQuickTag,
            )
        ) {
            is HybridIntentRouter.FastPathEvaluation.SettledLocally -> {
                _smartRouteState.value = SmartRouteUiState.ActiveRoute(fastEval.decision)
            }
            is HybridIntentRouter.FastPathEvaluation.Bypassed -> {
                _smartRouteState.value = if (fastEval.decision != null) {
                    SmartRouteUiState.ActiveRoute(fastEval.decision)
                } else {
                    SmartRouteUiState.Hidden
                }
            }
        }
    }

    private fun evaluateClipboardSmartRoute(cleanedClip: String?) {
        val prefs = repo.preferences.value
        if (cleanedClip.isNullOrBlank() || !prefs.enableLocalSmartRoute) {
            _clipboardSmartRoute.value = null
            return
        }
        // Skip bare URLs since the clipboard chip already opens bare URLs directly
        if (LauncherHelper.detectUrlOrNull(cleanedClip) != null) {
            _clipboardSmartRoute.value = null
            return
        }
        val clipCtx = LocalIntentRouter.RoutingContext(
            rawQuery = cleanedClip,
            source = QueryInputSource.CLIPBOARD,
            providers = repo.providers.value,
            installedApps = repo.installedApps.value,
            appUsageStats = repo.appUsageStats.value,
            language = resolveActiveLanguage(prefs),
        )
        _clipboardSmartRoute.value = LocalIntentRouter.route(clipCtx)
    }

    private fun scheduleOnlineQueries(rawQuery: String) {
        onlineJob?.cancel()
        _onlineTranslation.value = null
        _onlineNetSuggestions.value = emptyList()

        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty() || _noSuggestionMode.value) return

        // Skip network autocomplete when user is actively filtering inline engines (`foo-bar`)
        if (findInlineEngineSplit(trimmed) != null) return

        val prefs = repo.preferences.value
        if (!prefs.enableRealtimeTranslation && !prefs.enableNetSuggest) return

        // If `{tag} {keyword}` matched an engine, run autocomplete & translation on the actual keyword!
        var effectiveOnlineQuery = trimmed
        var effectiveEngine = activeProvider.value
        if (prefs.enableQuickTagSearch) {
            val spaceIdx = trimmed.indexOfFirst { it == ' ' || it == '　' }
            if (spaceIdx > 0 && spaceIdx < trimmed.length - 1) {
                val tagPart = trimmed.substring(0, spaceIdx).trim()
                val kwPart = trimmed.substring(spaceIdx + 1).trim()
                val matched = repo.matchProviderByQuickTag(tagPart)
                if (matched != null && kwPart.isNotEmpty()) {
                    effectiveOnlineQuery = kwPart
                    effectiveEngine = matched
                }
            }
        }
        val activeLanguage = resolveActiveLanguage(prefs)
        val activeRegion = RegionalPresets.forLanguage(activeLanguage)
        val isPureMath = prefs.enableCalculator && MathEvaluator.evaluateOrNull(trimmed) != null
        val isInstantVisualFact = InlineFactVisualizer.detect(trimmed, language = activeLanguage) != null

        onlineJob = viewModelScope.launch {
            delay(140L) // Crisp debounce while typing
            val transDeferred = if (prefs.enableRealtimeTranslation && !isPureMath && !isInstantVisualFact) {
                async {
                    OnlineSuggestClient.fetchTranslationIfTriggered(
                        rawQuery = effectiveOnlineQuery,
                        language = activeLanguage,
                    )
                }
            } else {
                null
            }
            val netDeferred = if (prefs.enableNetSuggest && !isPureMath) {
                async {
                    OnlineSuggestClient.fetchAutocomplete(
                        query = effectiveOnlineQuery,
                        activeProvider = effectiveEngine,
                        limit = 5,
                        language = activeLanguage,
                        region = activeRegion,
                    )
                }
            } else {
                null
            }
            _onlineTranslation.value = transDeferred?.await()
            _onlineNetSuggestions.value = netDeferred?.await().orEmpty()
        }
    }

    fun selectDefaultProvider(id: Long) {
        repo.setDefaultProvider(id)
    }

    fun pinCurrentQuery(): Boolean {
        return repo.addPin(PinKind.TEXT, _query.value.trim())
    }

    fun pinText(text: String): Boolean {
        return repo.addPin(PinKind.TEXT, text)
    }

    fun pinApp(app: InstalledAppEntry): Boolean {
        return repo.addPin(PinKind.APP, app.packageName, app.label)
    }

    fun removePin(id: Long) {
        repo.removePin(id)
    }

    fun deleteHistory(text: String) {
        repo.removeHistoryItem(text)
    }

    fun recordHistory(text: String) {
        repo.recordHistory(text)
    }

    fun resolveLiveInlineSyntax(rawText: String): LiveInlineSyntaxMatch? {
        val prefs = repo.preferences.value
        return InlineTagPillParser.detect(
            rawText = rawText,
            enableQuickTagSearch = prefs.enableQuickTagSearch,
            matchQuickTag = repo::matchProviderByQuickTag,
            filterProviders = repo::filterProvidersByNameOrTag,
        )
    }

    private fun findInlineEngineSplit(trimmed: String): Pair<String, String>? {
        val emIdx = trimmed.indexOf('\u2014')
        if (emIdx > 0) {
            val kw = trimmed.substring(0, emIdx).trim()
            val rest = trimmed.substring(emIdx).trimStart('\u2014', '-').trim()
            if (kw.isNotEmpty() && !rest.contains('\u2014')) return kw to rest
        }
        val hyIdx = trimmed.lastIndexOf('-')
        if (hyIdx > 0) {
            val kw = trimmed.substring(0, hyIdx).trim()
            val rest = trimmed.substring(hyIdx + 1).trim()
            // Avoid hijacking URLs (`https://my-site.com`)
            if (kw.isNotEmpty() && !trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) {
                return kw to rest
            }
        }
        return null
    }
}
