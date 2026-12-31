package com.sunami.supersearch.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Log
import android.util.LruCache
import com.sunami.supersearch.i18n.AppLocaleManager
import com.sunami.supersearch.model.AppPreferences
import com.sunami.supersearch.model.AppUsageStat
import com.sunami.supersearch.model.HistoryItem
import com.sunami.supersearch.model.InstalledAppEntry
import com.sunami.supersearch.model.PersistedAppIndex
import com.sunami.supersearch.model.PinItem
import com.sunami.supersearch.model.PinKind
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.util.PinyinHelper
import com.sunami.supersearch.widget.WidgetUpdater
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SuperSearchRepository(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefsStore = appContext.getSharedPreferences("sunami_super_search_store", Context.MODE_PRIVATE)

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val prettyJson by lazy(LazyThreadSafetyMode.PUBLICATION) {
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = true
        }
    }

    private val _preferences: MutableStateFlow<AppPreferences>
    val preferences: StateFlow<AppPreferences>

    private val _providers: MutableStateFlow<List<SearchProviderEntity>>
    val providers: StateFlow<List<SearchProviderEntity>>

    private val _pins = MutableStateFlow(loadPins())
    val pins: StateFlow<List<PinItem>> = _pins.asStateFlow()

    private val _history = MutableStateFlow(loadHistory())
    val history: StateFlow<List<HistoryItem>> = _history.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppEntry>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppEntry>> = _installedApps.asStateFlow()

    private val _appUsageStats = MutableStateFlow<Map<String, AppUsageStat>>(loadAppUsageStats())
    val appUsageStats: StateFlow<Map<String, AppUsageStat>> = _appUsageStats.asStateFlow()

    private val _lastBootIndexMetrics = MutableStateFlow<AppIndexEngine.BootIndexMetrics?>(null)
    val lastBootIndexMetrics: StateFlow<AppIndexEngine.BootIndexMetrics?> = _lastBootIndexMetrics.asStateFlow()

    private val appIconCache = LruCache<String, Drawable>(160)
    private val indexMutex = Mutex()
    @Volatile
    private var lastSyncedLocaleTag: String = ""

    init {
        val initialStore = RegionalPresets.resolveInitialStoreState(
            rawProvidersJson = prefsStore.getString(KEY_PROVIDERS, null),
            rawPrefsJson = prefsStore.getString(KEY_PREFS, null),
            locale = AppLocaleManager.getTrueDeviceLocale(appContext),
            json = json,
        )
        if (initialStore.shouldPersistProviders || initialStore.shouldPersistPreferences) {
            val editor = prefsStore.edit()
            if (initialStore.shouldPersistProviders) {
                editor.putString(KEY_PROVIDERS, json.encodeToString(initialStore.providers))
            }
            if (initialStore.shouldPersistPreferences) {
                editor.putString(KEY_PREFS, json.encodeToString(initialStore.preferences))
            }
            editor.apply()
        }
        _preferences = MutableStateFlow(initialStore.preferences)
        preferences = _preferences.asStateFlow()
        _providers = MutableStateFlow(initialStore.providers)
        providers = _providers.asStateFlow()

        bootInstalledAppsAsync()
    }

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        val prev = _preferences.value
        val updated = transform(prev)
        _preferences.value = updated
        val editor = prefsStore.edit().putString(KEY_PREFS, json.encodeToString(updated))
        if (updated.appLanguageTag != prev.appLanguageTag) {
            val syncedTag = AppLocaleManager.syncToSystemLocaleManager(appContext, updated.appLanguageTag)
            editor.putString(KEY_LAST_SYNCED_OS_LOCALE, syncedTag)
        }
        editor.apply()
        WidgetUpdater.updateAllWidgets(appContext)
    }

    fun reconcileSystemLocaleIfNeeded() {
        val currentPrefTag = _preferences.value.appLanguageTag
        val lastSyncedOsTag = prefsStore.getString(KEY_LAST_SYNCED_OS_LOCALE, null)
        val (updatedPrefTag, newSyncedOsTag) = AppLocaleManager.reconcileWithSystemLocaleManager(
            context = appContext,
            currentPrefTag = currentPrefTag,
            lastSyncedOsTag = lastSyncedOsTag,
        )
        if (updatedPrefTag != null && updatedPrefTag != currentPrefTag) {
            val updated = _preferences.value.copy(appLanguageTag = updatedPrefTag)
            _preferences.value = updated
            prefsStore.edit()
                .putString(KEY_PREFS, json.encodeToString(updated))
                .putString(KEY_LAST_SYNCED_OS_LOCALE, newSyncedOsTag)
                .apply()
            WidgetUpdater.updateAllWidgets(appContext)
        } else if (newSyncedOsTag != lastSyncedOsTag) {
            prefsStore.edit().putString(KEY_LAST_SYNCED_OS_LOCALE, newSyncedOsTag).apply()
        }
    }

    private fun saveProvidersInternal(list: List<SearchProviderEntity>) {
        prefsStore.edit().putString(KEY_PROVIDERS, json.encodeToString(list)).apply()
    }

    fun getActiveProvider(overrideGoogleFirst: Boolean = false): SearchProviderEntity {
        val list = _providers.value.ifEmpty { PresetProviders.MERGED_USER_DEFAULTS }
        if (overrideGoogleFirst) {
            list.firstOrNull {
                it.type == SearchProviderEntity.TYPE_GOOGLE || it.name.equals("Google", ignoreCase = true)
            }?.let { return it }
        }
        val prefId = _preferences.value.defaultProviderId
        return list.firstOrNull { it.id == prefId } ?: list.first()
    }

    fun getTranslationProvider(): SearchProviderEntity {
        val list = _providers.value.ifEmpty { PresetProviders.MERGED_USER_DEFAULTS }
        val transId = _preferences.value.translationProviderId
        return list.firstOrNull { it.id == transId }
            ?: list.firstOrNull {
                it.name.contains("词霸") ||
                    it.name.contains("Collins", ignoreCase = true) ||
                    it.name.contains("Cambridge", ignoreCase = true) ||
                    it.name.contains("Weblio", ignoreCase = true) ||
                    it.name.contains("어학사전") ||
                    it.name.contains("辞書") ||
                    it.name.contains("詞典") ||
                    it.name.contains("词典") ||
                    it.url.contains("dict.naver.com", ignoreCase = true) ||
                    it.type == SearchProviderEntity.TYPE_GOOGLE
            }
            ?: getActiveProvider()
    }

    fun setDefaultProvider(id: Long) {
        val picked = _providers.value.firstOrNull { it.id == id }
        val pickedIsGoogle = picked != null && (
            picked.type == SearchProviderEntity.TYPE_GOOGLE ||
                picked.name.equals("Google", ignoreCase = true)
            )
        updatePreferences { prefs ->
            prefs.copy(
                defaultProviderId = id,
                googleFirst = if (prefs.googleFirst && !pickedIsGoogle) false else prefs.googleFirst,
            )
        }
    }

    fun upsertProvider(entity: SearchProviderEntity, setAsTranslationProvider: Boolean = false) {
        val current = _providers.value.toMutableList()
        val finalTags = entity.tags.trim().ifEmpty { PinyinHelper.generateDefaultTag(entity.name) }
        val assignedId = if (entity.id > 0L) entity.id else ((current.maxOfOrNull { it.id } ?: 0L) + 1L)
        val normalized = entity.copy(
            id = assignedId,
            name = entity.name.trim(),
            url = entity.url.trim(),
            tags = finalTags,
        )
        val idx = current.indexOfFirst { it.id == assignedId }
        if (idx >= 0) {
            current[idx] = normalized
        } else {
            current.add(normalized)
        }
        _providers.value = current
        saveProvidersInternal(current)
        if (setAsTranslationProvider) {
            updatePreferences { it.copy(translationProviderId = assignedId) }
        } else {
            WidgetUpdater.updateAllWidgets(appContext)
        }
    }

    fun deleteProvider(id: Long) {
        val remaining = _providers.value.filterNot { it.id == id }
        if (remaining.isEmpty()) return
        _providers.value = remaining
        saveProvidersInternal(remaining)
        if (_preferences.value.defaultProviderId == id) {
            setDefaultProvider(remaining.first().id)
        } else {
            WidgetUpdater.updateAllWidgets(appContext)
        }
    }

    fun moveProvider(fromIndex: Int, toIndex: Int) {
        val list = _providers.value.toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices) return
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        _providers.value = list
        saveProvidersInternal(list)
    }

    /**
     * Parses a `.sp` JSON search engine backup array.
     */
    fun parseSpBackup(rawJson: String): List<SearchProviderEntity> {
        val cleaned = rawJson.trim().removePrefix("\uFEFF")
        val parsed = json.decodeFromString<List<SearchProviderEntity>>(cleaned)
        return parsed
            .filter { it.name.isNotBlank() && it.url.isNotBlank() }
            .mapIndexed { index, item ->
                // Upgrade known legacy cleartext dictionary URLs to HTTPS on import, keeping other URLs verbatim
                val upgradedUrl = when (item.url) {
                    "http://www.iciba.com/%s" -> "https://www.iciba.com/word?w=%s"
                    else -> item.url
                }
                item.copy(
                    id = if (item.id > 0L) item.id else (index + 1L),
                    tags = item.tags.trim(),
                    url = upgradedUrl,
                )
            }
    }

    fun importProviders(imported: List<SearchProviderEntity>, overwrite: Boolean): Int {
        if (imported.isEmpty()) return 0
        if (overwrite) {
            val reindexed = imported.mapIndexed { index, p ->
                p.copy(id = if (p.id > 0L) p.id else (index + 1L))
            }
            _providers.value = reindexed
            saveProvidersInternal(reindexed)
            if (reindexed.none { it.id == _preferences.value.defaultProviderId }) {
                setDefaultProvider(reindexed.first().id)
            } else {
                WidgetUpdater.updateAllWidgets(appContext)
            }
            return reindexed.size
        } else {
            val current = _providers.value.toMutableList()
            var nextId = (current.maxOfOrNull { it.id } ?: 0L) + 1L
            var added = 0
            for (cand in imported) {
                val exists = current.any {
                    it.url.equals(cand.url, ignoreCase = true) ||
                        (it.name.equals(cand.name, ignoreCase = true) && it.type == cand.type)
                }
                if (!exists) {
                    current.add(cand.copy(id = nextId++))
                    added++
                }
            }
            _providers.value = current
            saveProvidersInternal(current)
            WidgetUpdater.updateAllWidgets(appContext)
            return added
        }
    }

    /**
     * Exports current search engines to `.sp` JSON array format.
     */
    fun exportSpBackupJson(): String {
        return prettyJson.encodeToString(_providers.value)
    }

    /**
     * Matches `{tag} {keyword}` prefix tag syntax.
     * Supports multi-token tags (`bl bili`), exact Unicode single-char tags (`ご`, `ㅈ`, `ㄱ`, `б`),
     * and automatic Pinyin/initial fallback when `tags` was left empty in `.sp`.
     */
    fun matchProviderByQuickTag(tag: String): SearchProviderEntity? {
        val target = tag.trim()
        if (target.isEmpty()) return null
        val list = _providers.value

        fun tokensFor(p: SearchProviderEntity): List<String> {
            val explicit = p.tags.split(Regex("[\\s,;，；]+")).filter { it.isNotBlank() }
            if (explicit.isNotEmpty()) return explicit
            val fallback = PinyinHelper.generateDefaultTag(p.name)
            return (fallback.split(' ') + p.name).filter { it.isNotBlank() }
        }

        list.firstOrNull { p ->
            tokensFor(p).any { tok -> tok.equals(target, ignoreCase = true) }
        }?.let { return it }

        list.firstOrNull { p -> p.name.equals(target, ignoreCase = true) }?.let { return it }

        if (target.length >= 2) {
            list.firstOrNull { p ->
                tokensFor(p).any { tok -> tok.startsWith(target, ignoreCase = true) }
            }?.let { return it }
        }
        return null
    }

    /**
     * Matches `{keyword} - {filter}` inline engine switcher syntax.
     * Empty filter returns all providers!
     */
    fun filterProvidersByNameOrTag(filter: String): List<SearchProviderEntity> {
        val f = filter.trim()
        val list = _providers.value
        if (f.isEmpty()) return list
        val fLower = f.lowercase()
        return list.filter { p ->
            if (p.name.lowercase().contains(fLower) || p.tags.lowercase().contains(fLower)) {
                true
            } else {
                val forms = PinyinHelper.buildForms(p.name)
                forms.initialsSet.any { it.contains(fLower) } || forms.fullSet.any { it.contains(fLower) }
            }
        }
    }

    // --- Pins ("钉") ---

    private fun loadPins(): List<PinItem> {
        val raw = prefsStore.getString(KEY_PINS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<PinItem>>(raw) }.getOrDefault(emptyList())
    }

    private fun savePinsInternal(list: List<PinItem>) {
        prefsStore.edit().putString(KEY_PINS, json.encodeToString(list)).apply()
    }

    fun addPin(kind: PinKind, value: String, label: String = ""): Boolean {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return false
        val current = _pins.value.toMutableList()
        if (current.any { it.kind == kind && it.value == trimmed }) return false
        val nextId = (current.maxOfOrNull { it.id } ?: 0L) + 1L
        current.add(PinItem(id = nextId, kind = kind, value = trimmed, label = label))
        _pins.value = current
        savePinsInternal(current)
        return true
    }

    fun removePin(id: Long) {
        val updated = _pins.value.filterNot { it.id == id }
        _pins.value = updated
        savePinsInternal(updated)
    }

    fun isPinned(kind: PinKind, value: String): Boolean {
        return _pins.value.any { it.kind == kind && it.value == value.trim() }
    }

    // --- History ---

    private fun loadHistory(): List<HistoryItem> {
        val raw = prefsStore.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<HistoryItem>>(raw) }.getOrDefault(emptyList())
    }

    private fun saveHistoryInternal(list: List<HistoryItem>) {
        prefsStore.edit().putString(KEY_HISTORY, json.encodeToString(list)).apply()
    }

    fun recordHistory(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val current = _history.value
            .filterNot { it.text.equals(trimmed, ignoreCase = true) }
            .toMutableList()
        current.add(0, HistoryItem(text = trimmed, timestamp = System.currentTimeMillis()))
        val capped = current.take(150)
        _history.value = capped
        saveHistoryInternal(capped)
    }

    fun removeHistoryItem(text: String) {
        val updated = _history.value.filterNot { it.text == text }
        _history.value = updated
        saveHistoryInternal(updated)
    }

    fun clearHistory() {
        _history.value = emptyList()
        saveHistoryInternal(emptyList())
    }

    // --- Local & Frozen Apps Persistent Incremental Indexing & Frecency ---

    private fun loadAppUsageStats(): Map<String, AppUsageStat> {
        val raw = prefsStore.getString(KEY_APP_USAGE, null) ?: return emptyMap()
        return runCatching { json.decodeFromString<Map<String, AppUsageStat>>(raw) }.getOrDefault(emptyMap())
    }

    private fun saveAppUsageStatsInternal(map: Map<String, AppUsageStat>) {
        prefsStore.edit().putString(KEY_APP_USAGE, json.encodeToString(map)).apply()
    }

    fun recordAppLaunch(packageName: String, nowEpochMs: Long = System.currentTimeMillis()) {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return
        val current = _appUsageStats.value.toMutableMap()
        val prev = current[pkg]
        val updated = AppUsageStat(
            launchCount = (prev?.launchCount ?: 0) + 1,
            lastLaunchEpochMs = maxOf(prev?.lastLaunchEpochMs ?: 0L, nowEpochMs),
        )
        current[pkg] = updated
        _appUsageStats.value = current
        saveAppUsageStatsInternal(current)
    }

    fun seedAppUsageStats(stats: Map<String, AppUsageStat>, overwrite: Boolean = false) {
        val next = if (overwrite) {
            stats.filter { it.key.isNotBlank() && it.value.launchCount > 0 }
        } else {
            val merged = _appUsageStats.value.toMutableMap()
            for ((pkg, incoming) in stats) {
                if (pkg.isBlank() || incoming.launchCount <= 0) continue
                val existing = merged[pkg]
                merged[pkg] = if (existing == null) {
                    incoming
                } else {
                    AppUsageStat(
                        launchCount = maxOf(existing.launchCount, incoming.launchCount),
                        lastLaunchEpochMs = maxOf(existing.lastLaunchEpochMs, incoming.lastLaunchEpochMs),
                    )
                }
            }
            merged
        }
        _appUsageStats.value = next
        saveAppUsageStatsInternal(next)
    }

    fun seedLaunchCounts(
        counts: Map<String, Int>,
        defaultLastLaunchEpochMs: Long = 0L,
        overwrite: Boolean = false,
    ) {
        val mapped = counts.mapValues { (_, count) ->
            AppUsageStat(launchCount = count, lastLaunchEpochMs = defaultLastLaunchEpochMs)
        }
        seedAppUsageStats(mapped, overwrite = overwrite)
    }

    fun clearAppUsageStats() {
        _appUsageStats.value = emptyMap()
        saveAppUsageStatsInternal(emptyMap())
    }

    private fun bootInstalledAppsAsync() {
        scope.launch {
            indexMutex.withLock {
                val indexFile = File(appContext.filesDir, AppIndexEngine.APP_INDEX_FILE_NAME)
                val (cached, cacheLoadMs) = AppIndexEngine.loadPersistedIndex(indexFile, json)
                if (cached != null && cached.entries.isNotEmpty()) {
                    _installedApps.value = cached.entries
                    lastSyncedLocaleTag = cached.localeTag
                    Log.i(
                        PERF_TAG,
                        String.format(
                            Locale.US,
                            "AppIndex cold cache ready: loaded %d apps from %s in %.2f ms (0 Pinyin4j calls)",
                            cached.entries.size,
                            AppIndexEngine.APP_INDEX_FILE_NAME,
                            cacheLoadMs,
                        )
                    )
                }
                syncWithPackageManagerLocked(
                    indexFile = indexFile,
                    baselineCache = cached,
                    cacheLoadMs = cacheLoadMs,
                    hadDiskCacheOnBoot = cached != null,
                )
            }
        }
    }

    fun refreshInstalledAppsAsync() {
        scope.launch {
            indexMutex.withLock {
                val indexFile = File(appContext.filesDir, AppIndexEngine.APP_INDEX_FILE_NAME)
                val currentLocaleTag = Locale.getDefault().toLanguageTag()
                val memoryBaseline = _installedApps.value.takeIf { it.isNotEmpty() }?.let {
                    PersistedAppIndex(
                        version = AppIndexEngine.CURRENT_INDEX_VERSION,
                        localeTag = lastSyncedLocaleTag.ifEmpty { currentLocaleTag },
                        entries = it,
                    )
                }
                val (diskBaseline, loadMs) = if (memoryBaseline == null) {
                    AppIndexEngine.loadPersistedIndex(indexFile, json)
                } else {
                    memoryBaseline to 0.0
                }
                syncWithPackageManagerLocked(
                    indexFile = indexFile,
                    baselineCache = diskBaseline,
                    cacheLoadMs = loadMs,
                    hadDiskCacheOnBoot = diskBaseline != null,
                )
            }
        }
    }

    private suspend fun syncWithPackageManagerLocked(
        indexFile: File,
        baselineCache: PersistedAppIndex?,
        cacheLoadMs: Double,
        hadDiskCacheOnBoot: Boolean,
    ) = withContext(Dispatchers.IO) {
        val pmStartNs = System.nanoTime()
        val pm = appContext.packageManager
        val selfPkg = appContext.packageName
        val currentLocaleTag = Locale.getDefault().toLanguageTag()

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val queryFlags = PackageManager.MATCH_DISABLED_COMPONENTS or PackageManager.MATCH_ALL
        val launcherInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(queryFlags.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, queryFlags)
        }
        val launcherPackages = launcherInfos.mapTo(HashSet(launcherInfos.size * 2)) {
            it.activityInfo.packageName
        }

        val allPackages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(
                PackageManager.PackageInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(PackageManager.MATCH_DISABLED_COMPONENTS)
        }

        val appInfoByPkg = HashMap<String, ApplicationInfo>(allPackages.size * 2)
        val snapshots = ArrayList<AppIndexEngine.PackageSnapshot>(allPackages.size)
        for (pkgInfo in allPackages) {
            val appInfo = pkgInfo.applicationInfo ?: continue
            val pkg = pkgInfo.packageName
            appInfoByPkg[pkg] = appInfo
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            val isEnabled = appInfo.enabled
            val isSuspended = (appInfo.flags and ApplicationInfo.FLAG_SUSPENDED) != 0
            snapshots.add(
                AppIndexEngine.PackageSnapshot(
                    packageName = pkg,
                    lastUpdateTime = pkgInfo.lastUpdateTime,
                    isSystem = isSystem,
                    isEnabled = isEnabled,
                    isSuspended = isSuspended,
                    isLaunchable = pkg in launcherPackages,
                )
            )
        }
        val pmQueryMs = (System.nanoTime() - pmStartNs) / 1_000_000.0

        val syncReport = AppIndexEngine.syncDelta(
            snapshots = snapshots,
            selfPackageName = selfPkg,
            currentLocaleTag = currentLocaleTag,
            cachedIndex = baselineCache,
            loadLabel = { pkg ->
                val info = appInfoByPkg[pkg]
                if (info != null) pm.getApplicationLabel(info).toString() else pkg
            },
        )

        var diskWriteMs = 0.0
        if (syncReport.changed || _installedApps.value.isEmpty()) {
            _installedApps.value = syncReport.entries
        }
        lastSyncedLocaleTag = currentLocaleTag
        if (syncReport.changed) {
            diskWriteMs = runCatching {
                AppIndexEngine.savePersistedIndexAtomically(
                    indexFile = indexFile,
                    index = PersistedAppIndex(
                        version = AppIndexEngine.CURRENT_INDEX_VERSION,
                        localeTag = currentLocaleTag,
                        entries = syncReport.entries,
                    ),
                    json = json,
                )
            }.getOrDefault(0.0)
        }

        val totalSyncMs = cacheLoadMs + pmQueryMs + syncReport.deltaScanMs + diskWriteMs
        val metrics = AppIndexEngine.BootIndexMetrics(
            hadPersistedCache = hadDiskCacheOnBoot,
            cacheLoadMs = cacheLoadMs,
            pmQueryMs = pmQueryMs,
            deltaScanMs = syncReport.deltaScanMs,
            diskWriteMs = diskWriteMs,
            totalSyncMs = totalSyncMs,
            totalIndexed = syncReport.totalPackagesIndexed,
            cacheHits = syncReport.cacheHits,
            recomputedCount = syncReport.recomputedCount,
            removedCount = syncReport.removedCount,
        )
        _lastBootIndexMetrics.value = metrics

        if (!hadDiskCacheOnBoot) {
            Log.i(
                PERF_TAG,
                String.format(
                    Locale.US,
                    "AppIndex initial cold build: indexed=%d recomputed=%d pmQuery=%.2f ms build=%.2f ms write=%.2f ms total=%.2f ms",
                    metrics.totalIndexed,
                    metrics.recomputedCount,
                    metrics.pmQueryMs,
                    metrics.deltaScanMs,
                    metrics.diskWriteMs,
                    metrics.totalSyncMs,
                )
            )
        } else {
            Log.i(
                PERF_TAG,
                String.format(
                    Locale.US,
                    "AppIndex cached boot + delta: indexed=%d hits=%d recomputed=%d removed=%d changed=%b cacheLoad=%.2f ms pmQuery=%.2f ms delta=%.2f ms write=%.2f ms total=%.2f ms",
                    metrics.totalIndexed,
                    metrics.cacheHits,
                    metrics.recomputedCount,
                    metrics.removedCount,
                    syncReport.changed,
                    metrics.cacheLoadMs,
                    metrics.pmQueryMs,
                    metrics.deltaScanMs,
                    metrics.diskWriteMs,
                    metrics.totalSyncMs,
                )
            )
        }
    }

    fun searchInstalledApps(
        query: String,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<InstalledAppEntry> {
        return AppIndexEngine.searchApps(
            apps = _installedApps.value,
            query = query,
            usageStats = _appUsageStats.value,
            nowEpochMs = nowEpochMs,
        )
    }

    fun loadAppIcon(packageName: String): Drawable? {
        appIconCache.get(packageName)?.let { return it }
        val loaded = runCatching {
            val appInfo = appContext.packageManager.getApplicationInfo(
                packageName,
                PackageManager.MATCH_DISABLED_COMPONENTS
            )
            appInfo.loadIcon(appContext.packageManager)
        }.getOrNull()
        if (loaded != null) {
            appIconCache.put(packageName, loaded)
        }
        return loaded
    }

    fun cachedIconCount(): Int = appIconCache.size()

    /**
     * Releases transient app icon drawables when the overlay moves to the background or system
     * memory trims occur, while keeping lightweight index/provider/preference StateFlows warm.
     */
    fun trimMemory(level: Int) {
        when (val action = MemoryTrimPolicy.classify(level, _pins.value)) {
            MemoryTrimAction.EvictAll -> appIconCache.evictAll()
            is MemoryTrimAction.RetainPinnedOnly -> {
                val keys = appIconCache.snapshot().keys
                for (pkg in keys) {
                    if (pkg !in action.pinnedPackages) {
                        appIconCache.remove(pkg)
                    }
                }
                appIconCache.trimToSize(action.maxRetainedIcons)
            }
            MemoryTrimAction.KeepAll -> Unit
        }
    }

    companion object {
        const val PERF_TAG = "SuperSearchPerf"
        private const val KEY_PREFS = "preferences_v1"
        private const val KEY_PROVIDERS = "providers_v1"
        private const val KEY_PINS = "pins_v1"
        private const val KEY_HISTORY = "history_v1"
        private const val KEY_APP_USAGE = "app_usage_v1"
        private const val KEY_LAST_SYNCED_OS_LOCALE = "last_synced_os_locale_v1"
    }
}
