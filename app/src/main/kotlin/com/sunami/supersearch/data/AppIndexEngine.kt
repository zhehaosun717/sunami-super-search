package com.sunami.supersearch.data

import com.sunami.supersearch.model.AppUsageStat
import com.sunami.supersearch.model.InstalledAppEntry
import com.sunami.supersearch.model.PersistedAppIndex
import com.sunami.supersearch.util.PinyinHelper
import java.io.File
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object AppIndexEngine {

    const val APP_INDEX_FILE_NAME = "app_index_v1.json"
    const val CURRENT_INDEX_VERSION = 1
    const val MAX_FRECENCY_BONUS = 190

    data class PackageSnapshot(
        val packageName: String,
        val lastUpdateTime: Long,
        val isSystem: Boolean,
        val isEnabled: Boolean,
        val isSuspended: Boolean,
        val isLaunchable: Boolean,
    ) {
        val shouldIncludeInIndex: Boolean
            get() = isLaunchable || (!isSystem && (!isEnabled || isSuspended))
    }

    data class IndexSyncReport(
        val entries: List<InstalledAppEntry>,
        val changed: Boolean,
        val totalPackagesIndexed: Int,
        val cacheHits: Int,
        val recomputedCount: Int,
        val removedCount: Int,
        val localeChanged: Boolean,
        val deltaScanMs: Double,
        val diskWriteMs: Double = 0.0,
    )

    data class BootIndexMetrics(
        val hadPersistedCache: Boolean,
        val cacheLoadMs: Double,
        val pmQueryMs: Double,
        val deltaScanMs: Double,
        val diskWriteMs: Double,
        val totalSyncMs: Double,
        val totalIndexed: Int,
        val cacheHits: Int,
        val recomputedCount: Int,
        val removedCount: Int,
    )

    val entryComparator: Comparator<InstalledAppEntry> =
        compareBy<InstalledAppEntry> { it.isFrozen }
            .thenBy { it.pinyinFullSet.firstOrNull() ?: it.labelLower }
            .thenBy { it.packageName }

    fun loadPersistedIndex(indexFile: File, json: Json): Pair<PersistedAppIndex?, Double> {
        val t0 = System.nanoTime()
        if (!indexFile.isFile) {
            return null to 0.0
        }
        val parsed = runCatching {
            val raw = indexFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) null else json.decodeFromString<PersistedAppIndex>(raw)
        }.getOrNull()?.takeIf { it.version == CURRENT_INDEX_VERSION }
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000.0
        return parsed to elapsedMs
    }

    fun savePersistedIndexAtomically(
        indexFile: File,
        index: PersistedAppIndex,
        json: Json,
    ): Double {
        val t0 = System.nanoTime()
        indexFile.parentFile?.mkdirs()
        val tmpFile = File(indexFile.parentFile, "${indexFile.name}.tmp")
        val payload = json.encodeToString(index)
        tmpFile.writeText(payload, Charsets.UTF_8)
        if (!tmpFile.renameTo(indexFile)) {
            tmpFile.copyTo(indexFile, overwrite = true)
            tmpFile.delete()
        }
        return (System.nanoTime() - t0) / 1_000_000.0
    }

    /**
     * Performs an incremental delta check keyed by:
     * `packageName` + `lastUpdateTime` + `isEnabled` + `isSuspended` + `currentLocaleTag`.
     *
     * Unchanged packages incur 0 `loadLabel` calls and 0 `buildPinyin` (`Pinyin4j`) calls.
     */
    fun syncDelta(
        snapshots: List<PackageSnapshot>,
        selfPackageName: String,
        currentLocaleTag: String,
        cachedIndex: PersistedAppIndex?,
        loadLabel: (packageName: String) -> String,
        buildPinyin: (label: String) -> PinyinHelper.PinyinForms = PinyinHelper::buildForms,
    ): IndexSyncReport {
        val t0 = System.nanoTime()
        val localeMatches = cachedIndex != null &&
            cachedIndex.version == CURRENT_INDEX_VERSION &&
            cachedIndex.localeTag == currentLocaleTag
        val localeChanged = cachedIndex != null && !localeMatches
        val cachedByPkg: Map<String, InstalledAppEntry> = if (localeMatches) {
            cachedIndex.entries.associateBy { it.packageName }
        } else {
            emptyMap()
        }

        val entries = ArrayList<InstalledAppEntry>(snapshots.size.coerceAtLeast(16))
        val seen = HashSet<String>(snapshots.size * 2)
        var cacheHits = 0
        var recomputedCount = 0

        for (snap in snapshots) {
            val pkg = snap.packageName
            if (pkg == selfPackageName || !seen.add(pkg)) continue
            if (!snap.shouldIncludeInIndex) continue

            val prev = cachedByPkg[pkg]
            val isCacheHit = prev != null &&
                prev.lastUpdateTime == snap.lastUpdateTime &&
                prev.isEnabled == snap.isEnabled &&
                prev.isSuspended == snap.isSuspended &&
                prev.isSystem == snap.isSystem

            if (isCacheHit) {
                entries.add(prev)
                cacheHits++
            } else {
                val label = runCatching { loadLabel(pkg).trim() }
                    .getOrDefault(pkg)
                    .ifEmpty { pkg }
                val forms = buildPinyin(label)
                entries.add(
                    InstalledAppEntry(
                        packageName = pkg,
                        label = label,
                        labelLower = label.lowercase(),
                        pinyinFullSet = forms.fullSet,
                        pinyinInitialsSet = forms.initialsSet,
                        isSystem = snap.isSystem,
                        isEnabled = snap.isEnabled,
                        isSuspended = snap.isSuspended,
                        lastUpdateTime = snap.lastUpdateTime,
                    )
                )
                recomputedCount++
            }
        }

        val includedSet = entries.mapTo(HashSet(entries.size * 2)) { it.packageName }
        val removedCount = if (localeMatches) {
            cachedByPkg.keys.count { it !in includedSet }
        } else {
            0
        }

        val changed = cachedIndex == null || !localeMatches || recomputedCount > 0 || removedCount > 0
        val finalEntries = if (!changed) {
            cachedIndex.entries
        } else {
            entries.sortWith(entryComparator)
            entries
        }

        val elapsedMs = (System.nanoTime() - t0) / 1_000_000.0
        return IndexSyncReport(
            entries = finalEntries,
            changed = changed,
            totalPackagesIndexed = finalEntries.size,
            cacheHits = cacheHits,
            recomputedCount = recomputedCount,
            removedCount = removedCount,
            localeChanged = localeChanged,
            deltaScanMs = elapsedMs,
        )
    }

    fun computeMatchBaseScore(app: InstalledAppEntry, normalizedQuery: String): Int {
        val q = normalizedQuery
        if (q.isEmpty()) return 0
        val primaryInitials = app.pinyinInitialsSet.firstOrNull()
        val primaryFull = app.pinyinFullSet.firstOrNull()
        return when {
            app.labelLower == q -> 1150
            q.length >= 2 && primaryInitials == q -> 955
            q.length >= 2 && app.pinyinInitialsSet.any { it == q } -> 945
            q.length >= 2 && primaryFull == q -> 935
            q.length >= 2 && app.pinyinFullSet.any { it == q } -> 925
            q.length == 1 && primaryInitials == q -> 890
            q.length == 1 && app.pinyinInitialsSet.any { it == q } -> 850
            q.length == 1 && primaryFull == q -> 885
            app.labelLower.startsWith(q) -> 868
            primaryInitials?.startsWith(q) == true -> 865
            app.pinyinInitialsSet.any { it.startsWith(q) } -> if (q.length == 1) 825 else 855
            primaryFull?.startsWith(q) == true -> 845
            app.pinyinFullSet.any { it.startsWith(q) } -> if (q.length == 1) 810 else 838
            app.labelLower.contains(q) -> 700
            primaryInitials?.contains(q) == true -> 650
            app.pinyinInitialsSet.any { it.contains(q) } -> if (q.length == 1) 615 else 642
            primaryFull?.contains(q) == true -> 600
            app.pinyinFullSet.any { it.contains(q) } -> if (q.length == 1) 575 else 595
            q.length >= 3 && app.packageName.lowercase().contains(q) -> 450
            else -> 0
        }
    }

    fun computeFrecencyBonus(
        stat: AppUsageStat?,
        nowEpochMs: Long,
    ): Int {
        if (stat == null || stat.launchCount <= 0) return 0
        val freqBonus = (14.5 * ln(1.0 + stat.launchCount.toDouble())).coerceAtMost(140.0)
        val recencyBonus = if (stat.lastLaunchEpochMs > 0L) {
            val ageHours = ((nowEpochMs - stat.lastLaunchEpochMs).coerceAtLeast(0L)) / 3_600_000.0
            60.0 / (1.0 + ageHours / 48.0)
        } else {
            // Count-only imported stats without lastLaunchEpochMs receive a neutral recency baseline
            20.0
        }
        return (freqBonus + recencyBonus).roundToInt().coerceIn(0, MAX_FRECENCY_BONUS)
    }

    private data class ScoredApp(
        val app: InstalledAppEntry,
        val totalScore: Int,
        val launchCount: Int,
        val lastLaunchEpochMs: Long,
    )

    fun searchApps(
        apps: List<InstalledAppEntry>,
        query: String,
        usageStats: Map<String, AppUsageStat>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<InstalledAppEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty() || apps.isEmpty()) return emptyList()

        val scored = ArrayList<ScoredApp>()
        for (app in apps) {
            val baseScore = computeMatchBaseScore(app, q)
            if (baseScore <= 0) continue
            val stat = usageStats[app.packageName]
            val frecencyBonus = computeFrecencyBonus(stat, nowEpochMs)
            scored.add(
                ScoredApp(
                    app = app,
                    totalScore = baseScore + frecencyBonus,
                    launchCount = stat?.launchCount ?: 0,
                    lastLaunchEpochMs = stat?.lastLaunchEpochMs ?: 0L,
                )
            )
        }

        scored.sortWith(
            compareByDescending<ScoredApp> { it.totalScore }
                .thenByDescending { it.launchCount }
                .thenByDescending { it.lastLaunchEpochMs }
                .thenBy { it.app.isFrozen }
                .thenBy { it.app.label.length }
                .thenBy { it.app.pinyinFullSet.firstOrNull() ?: it.app.labelLower }
                .thenBy { it.app.packageName }
        )
        return scored.map { it.app }
    }
}
