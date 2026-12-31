package com.sunami.supersearch.util

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import com.sunami.supersearch.SuperSearchApp
import com.sunami.supersearch.data.SuperSearchRepository
import com.sunami.supersearch.i18n.AppLocaleManager
import com.sunami.supersearch.i18n.AppStrings
import com.sunami.supersearch.i18n.withConfiguredAppLocale
import com.sunami.supersearch.model.AppPreferences
import com.sunami.supersearch.model.FreezerMode
import com.sunami.supersearch.model.InstalledAppEntry
import com.sunami.supersearch.model.SearchProviderEntity
import java.net.URLEncoder

object LauncherHelper {
    const val HAIL_PACKAGE = "com.aistra.hail"
    const val ICEBOX_PACKAGE = "com.catchingnow.icebox"

    private val domainUrlRegex by lazy(LazyThreadSafetyMode.PUBLICATION) {
        Regex(
            pattern = "^((https?://)?(([a-zA-Z0-9\\-]+\\.)+[a-zA-Z]{2,}|(\\d{1,3}\\.){3}\\d{1,3})(:\\d+)?(/\\S*)?)$",
            option = RegexOption.IGNORE_CASE
        )
    }
    private val customSchemeRegex by lazy(LazyThreadSafetyMode.PUBLICATION) {
        Regex("^[a-zA-Z][a-zA-Z0-9+.-]{1,24}://\\S+$")
    }

    fun detectUrlOrNull(input: String): String? {
        val trimmed = input.trim().replace('。', '.')
        if (trimmed.isEmpty() || trimmed.contains(' ')) return null
        if (customSchemeRegex.matches(trimmed)) return trimmed
        if (domainUrlRegex.matches(trimmed)) {
            return if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }
        }
        return null
    }

    fun buildSearchUrl(provider: SearchProviderEntity, query: String): String {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return if (provider.url.contains("%s")) {
            provider.url.replace("%s", encoded)
        } else {
            provider.url + encoded
        }
    }

    internal fun resolveDeepLinkWebFallbackUrl(uriString: String): String? {
        val trimmed = uriString.trim()
        val schemeEnd = trimmed.indexOf("://")
        if (schemeEnd <= 0) return null
        val scheme = trimmed.substring(0, schemeEnd).lowercase()
        val rest = trimmed.substring(schemeEnd + 3)
        val qIdx = rest.indexOf('?')
        val pathHost = if (qIdx >= 0) rest.substring(0, qIdx) else rest
        val rawQuery = if (qIdx >= 0 && qIdx + 1 < rest.length) rest.substring(qIdx + 1) else ""

        fun extractQueryParam(paramName: String): String? {
            if (rawQuery.isEmpty()) return null
            for (pair in rawQuery.split('&')) {
                val eq = pair.indexOf('=')
                if (eq > 0) {
                    val k = pair.substring(0, eq)
                    if (k.equals(paramName, ignoreCase = true)) {
                        return pair.substring(eq + 1).takeIf { it.isNotEmpty() }
                    }
                }
            }
            return null
        }

        return when (scheme) {
            "bilibili" -> {
                if (pathHost.startsWith("search", ignoreCase = true)) {
                    val kw = extractQueryParam("keyword") ?: return null
                    "https://m.bilibili.com/search?keyword=$kw"
                } else {
                    null
                }
            }
            "taobao" -> {
                if (pathHost.contains("s.m.taobao.com", ignoreCase = true)) {
                    val q = extractQueryParam("q") ?: return null
                    "https://s.m.taobao.com/h5?q=$q"
                } else {
                    null
                }
            }
            "xhsdiscover" -> {
                if (pathHost.startsWith("search", ignoreCase = true)) {
                    val kw = extractQueryParam("keyword") ?: return null
                    "https://www.xiaohongshu.com/search_result?keyword=$kw"
                } else {
                    null
                }
            }
            else -> null
        }
    }

    internal fun isSystemResolverPlaceholderPackage(packageName: String?, selfPackage: String): Boolean {
        val pkg = packageName?.trim().orEmpty()
        if (pkg.isEmpty() || pkg == selfPackage) return true
        return pkg == "android" ||
            pkg == "com.android.internal.app" ||
            pkg == "com.android.fallback" ||
            pkg == "com.android.settings"
    }

    /**
     * Pure browser package selection waterfall (`null` represents an implicit `ACTION_VIEW` intent
     * without `setPackage`, preserving native App Links and system chooser behavior when safe).
     * Never routes to a frozen or suspended browser package.
     */
    internal fun selectBrowserPackageCandidates(
        configuredTargetPackage: String,
        defaultResolvedPackage: String?,
        activeBrowserPackages: List<String>,
        selfPackage: String,
        isFrozen: (String) -> Boolean,
    ): List<String?> {
        val candidates = ArrayList<String?>(activeBrowserPackages.size + 3)
        fun addUnique(pkg: String?) {
            if (!candidates.contains(pkg)) {
                candidates.add(pkg)
            }
        }

        val target = configuredTargetPackage.trim()
        if (target.isNotEmpty() && target != selfPackage && !isFrozen(target)) {
            addUnique(target)
        }

        val defaultPkg = defaultResolvedPackage?.trim()?.takeIf { it.isNotEmpty() }
        val defaultIsPlaceholder = isSystemResolverPlaceholderPackage(defaultPkg, selfPackage)
        val defaultIsFrozen = !defaultIsPlaceholder && defaultPkg != null && isFrozen(defaultPkg)

        if (!defaultIsFrozen) {
            if (defaultPkg != null && !defaultIsPlaceholder) {
                // Default handler is active & non-frozen: try implicit first (preserves App Links), then explicit package
                addUnique(null)
                addUnique(defaultPkg)
            } else if (activeBrowserPackages.isNotEmpty()) {
                // System chooser has active browsers available
                addUnique(null)
            }
        }

        for (pkg in activeBrowserPackages) {
            val cleaned = pkg.trim()
            if (cleaned.isNotEmpty() && cleaned != selfPackage && !isFrozen(cleaned)) {
                addUnique(cleaned)
            }
        }

        return candidates
    }

    private fun queryWebBrowserPackages(
        pm: PackageManager,
        uri: Uri,
        selfPackage: String,
        includeDisabled: Boolean,
    ): List<String> {
        val flags = if (includeDisabled) {
            PackageManager.MATCH_ALL or PackageManager.MATCH_DISABLED_COMPONENTS
        } else {
            PackageManager.MATCH_ALL
        }
        val browsableProbe = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val infos = runCatching { pm.queryIntentActivities(browsableProbe, flags) }
            .getOrDefault(emptyList())
            .ifEmpty {
                runCatching { pm.queryIntentActivities(Intent(Intent.ACTION_VIEW, uri), flags) }
                    .getOrDefault(emptyList())
            }
        return infos
            .mapNotNull { it.activityInfo?.packageName }
            .filter { !isSystemResolverPlaceholderPackage(it, selfPackage) }
            .distinct()
    }

    private fun localizedToast(
        context: Context,
        appLanguageTag: String = SuperSearchApp.repoOrNull?.preferences?.value?.appLanguageTag.orEmpty(),
        message: (AppStrings) -> String,
    ) {
        val localizedCtx = context.withConfiguredAppLocale(appLanguageTag)
        val strings = AppLocaleManager.stringsForTag(appLanguageTag, localizedCtx)
        Toast.makeText(localizedCtx, message(strings), Toast.LENGTH_SHORT).show()
    }

    /**
     * Opens any HTTP(S) URL or DeepLink scheme (`bilibili://`, `taobao://`, `qsb://`, etc.).
     * Never forces Custom Tabs or browser package onto non-HTTP(S) deep links, and automatically
     * falls back past frozen/suspended browsers or missing deep-link apps.
     */
    fun openUri(context: Context, uriString: String, prefs: AppPreferences): Boolean {
        val trimmedInput = uriString.trim()
        val normalized = when {
            trimmedInput.startsWith("http://", ignoreCase = true) -> {
                "http://" + trimmedInput.substring(7)
            }
            trimmedInput.startsWith("https://", ignoreCase = true) -> {
                "https://" + trimmedInput.substring(8)
            }
            else -> trimmedInput
        }
        val uri = runCatching { Uri.parse(normalized) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        val isWeb = scheme == "http" || scheme == "https"
        val pm = context.packageManager
        val selfPkg = context.packageName

        if (!isWeb) {
            val intent = runCatching {
                if (normalized.startsWith("intent:", ignoreCase = true)) {
                    Intent.parseUri(normalized, Intent.URI_INTENT_SCHEME)
                } else {
                    Intent(Intent.ACTION_VIEW, uri)
                }
            }.getOrNull()
            if (intent == null) {
                localizedToast(context, prefs.appLanguageTag) { strings ->
                    String.format(java.util.Locale.ROOT, strings.invalidLinkToastTemplate, normalized)
                }
                return false
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            val resolvedPkg = runCatching { pm.resolveActivity(intent, 0)?.activityInfo?.packageName }.getOrNull()
            val resolvedFrozen = !isSystemResolverPlaceholderPackage(resolvedPkg, selfPkg) &&
                resolvedPkg != null &&
                isPackageCurrentlyFrozen(pm, resolvedPkg)

            if (!resolvedFrozen) {
                val launchedDirect = runCatching {
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (launchedDirect) {
                    Log.i(SuperSearchRepository.PERF_TAG, "OpenUri deepLink scheme=$scheme ok=true")
                    return true
                }
            }

            // Fallback 1: Known search deep-link web equivalent (`bilibili://`, `taobao://`, `xhsdiscover://`)
            resolveDeepLinkWebFallbackUrl(normalized)?.let { webFallback ->
                Log.i(SuperSearchRepository.PERF_TAG, "OpenUri deepLink fallback->web scheme=$scheme")
                return openUri(context, webFallback, prefs)
            }

            // Fallback 2: Unfreeze disabled/suspended deep-link owner app via active freezer if available
            val disabledOwnerPkg = resolvedPkg?.takeIf { resolvedFrozen }
                ?: runCatching {
                    pm.queryIntentActivities(intent, PackageManager.MATCH_DISABLED_COMPONENTS)
                        .firstOrNull()
                        ?.activityInfo
                        ?.packageName
                }.getOrNull()
            if (!disabledOwnerPkg.isNullOrBlank() && !isSystemResolverPlaceholderPackage(disabledOwnerPkg, selfPkg)) {
                if (tryUnfreezePackageViaConfiguredFreezer(context, pm, disabledOwnerPkg, prefs.freezerMode)) {
                    localizedToast(context, prefs.appLanguageTag) { it.targetAppFrozenWakingToast }
                    return true
                }
            }

            localizedToast(context, prefs.appLanguageTag) { strings ->
                String.format(java.util.Locale.ROOT, strings.noAppForSchemeToastTemplate, scheme)
            }
            return false
        }

        val defaultResolvedPkg = runCatching {
            pm.resolveActivity(Intent(Intent.ACTION_VIEW, uri), 0)?.activityInfo?.packageName
        }.getOrNull()
        val allEnabledBrowsers = queryWebBrowserPackages(pm, uri, selfPkg, includeDisabled = false)
            .filter { !isPackageCurrentlyFrozen(pm, it) }

        val candidates = selectBrowserPackageCandidates(
            configuredTargetPackage = prefs.targetBrowserPackage,
            defaultResolvedPackage = defaultResolvedPkg,
            activeBrowserPackages = allEnabledBrowsers,
            selfPackage = selfPkg,
            isFrozen = { pkg -> isPackageCurrentlyFrozen(pm, pkg) },
        )

        for (candidatePkg in candidates) {
            if (prefs.useCustomTabs) {
                val launchedCustomTab = runCatching {
                    val customTabsIntent = CustomTabsIntent.Builder().setShowTitle(true).build()
                    customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (candidatePkg != null) {
                        customTabsIntent.intent.setPackage(candidatePkg)
                    }
                    customTabsIntent.launchUrl(context, uri)
                    true
                }.getOrDefault(false)
                if (launchedCustomTab) {
                    Log.i(SuperSearchRepository.PERF_TAG, "OpenUri web customTab pkg=${candidatePkg ?: "default"} ok=true")
                    return true
                }
            }

            val launchedView = runCatching {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (candidatePkg != null) {
                        setPackage(candidatePkg)
                    }
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launchedView) {
                Log.i(SuperSearchRepository.PERF_TAG, "OpenUri web view pkg=${candidatePkg ?: "default"} ok=true")
                return true
            }
        }

        // Last-resort check: are all installed browsers frozen in IceBox / Hail?
        val frozenBrowsers = buildList {
            val target = prefs.targetBrowserPackage.trim()
            if (target.isNotEmpty() && isPackageInstalled(pm, target) && isPackageCurrentlyFrozen(pm, target)) {
                add(target)
            }
            for (pkg in queryWebBrowserPackages(pm, uri, selfPkg, includeDisabled = true)) {
                if (isPackageCurrentlyFrozen(pm, pkg) && !contains(pkg)) {
                    add(pkg)
                }
            }
        }
        val frozenToWake = frozenBrowsers.firstOrNull()
        if (frozenToWake != null) {
            val wokeFreezer = tryUnfreezePackageViaConfiguredFreezer(context, pm, frozenToWake, prefs.freezerMode)
            localizedToast(context, prefs.appLanguageTag) { strings ->
                if (wokeFreezer) strings.browserFrozenWakingToast else strings.browserFrozenManualUnfreezeToast
            }
            return false
        }

        localizedToast(context, prefs.appLanguageTag) { it.noAvailableBrowserToast }
        return false
    }

    private fun tryUnfreezePackageViaConfiguredFreezer(
        context: Context,
        pm: PackageManager,
        targetPackage: String,
        freezerMode: FreezerMode,
    ): Boolean {
        val order = resolveFreezerOrder(context, pm, freezerMode, targetPackage)
        for (candidate in order) {
            when (candidate) {
                FreezerMode.HAIL -> if (launchViaHailInternal(context, pm, targetPackage)) return true
                FreezerMode.ICEBOX -> if (launchViaIceBoxInternal(context, pm, targetPackage)) return true
                FreezerMode.AUTO -> Unit
            }
        }
        return false
    }

    fun performSearch(
        context: Context,
        provider: SearchProviderEntity,
        query: String,
        prefs: AppPreferences,
        forceEngineEvenIfUrl: Boolean = false,
    ): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return false
        if (!forceEngineEvenIfUrl) {
            detectUrlOrNull(trimmed)?.let { directUrl ->
                return openUri(context, directUrl, prefs)
            }
        }
        val targetUrl = buildSearchUrl(provider, trimmed)
        return openUri(context, targetUrl, prefs)
    }

    private fun recordAppLaunchSafely(packageName: String) {
        runCatching {
            SuperSearchApp.repo.recordAppLaunch(packageName)
        }
    }

    enum class AppLaunchPath {
        DIRECT,
        FREEZER_TRAMPOLINE,
        FAILED,
    }

    /**
     * Checks live `PackageManager` enabled/suspended flags at tap time so apps frozen or unfrozen
     * while `SearchActivity` stayed resident via `moveTaskToBack(true)` never hit stale `app.isFrozen`.
     */
    fun isPackageCurrentlyFrozen(
        pm: PackageManager,
        packageName: String,
        fallback: Boolean = false,
    ): Boolean {
        val liveInfo = runCatching {
            pm.getApplicationInfo(packageName, PackageManager.MATCH_DISABLED_COMPONENTS)
        }.getOrNull() ?: return fallback
        return !liveInfo.enabled || (liveInfo.flags and ApplicationInfo.FLAG_SUSPENDED) != 0
    }

    /**
     * Queries IceBox's `NoPermissionProvider` (`content://com.catchingnow.icebox.STATE`, `prot=normal`)
     * to check whether IceBox has an active configured working mode (`work_mode != 0`).
     */
    fun queryIceBoxWorkMode(context: Context): Int {
        return runCatching {
            val bundle = context.contentResolver.call(
                Uri.parse("content://com.catchingnow.icebox.STATE"),
                "query_work_mode",
                null,
                null,
            )
            bundle?.getInt("work_mode", 0) ?: 0
        }.getOrDefault(0)
    }

    /**
     * Pure decision rule for `FreezerMode.AUTO` when one or both freezers are installed.
     */
    internal fun chooseAutoFreezerOrder(
        iceboxUsable: Boolean,
        hailUsable: Boolean,
        iceboxWorkMode: Int,
        iceboxIsDeviceOwner: Boolean,
        hailIsDeviceOwner: Boolean,
        iceboxLaunchCount: Int,
        hailLaunchCount: Int,
    ): List<FreezerMode> {
        if (iceboxUsable && !hailUsable) return listOf(FreezerMode.ICEBOX)
        if (hailUsable && !iceboxUsable) return listOf(FreezerMode.HAIL)
        if (!iceboxUsable && !hailUsable) return emptyList()

        // Both Hail and IceBox are installed & enabled:
        if (hailIsDeviceOwner && !iceboxIsDeviceOwner) {
            return listOf(FreezerMode.HAIL, FreezerMode.ICEBOX)
        }
        if (iceboxIsDeviceOwner || iceboxWorkMode != 0) {
            return listOf(FreezerMode.ICEBOX, FreezerMode.HAIL)
        }
        return if (iceboxLaunchCount >= hailLaunchCount) {
            listOf(FreezerMode.ICEBOX, FreezerMode.HAIL)
        } else {
            listOf(FreezerMode.HAIL, FreezerMode.ICEBOX)
        }
    }

    private fun isFreezerPackageActiveAndResolvable(
        pm: PackageManager,
        packageName: String,
        probeIntent: Intent,
    ): Boolean {
        val info = runCatching {
            pm.getApplicationInfo(packageName, PackageManager.MATCH_DISABLED_COMPONENTS)
        }.getOrNull() ?: return false
        if (!info.enabled || (info.flags and ApplicationInfo.FLAG_SUSPENDED) != 0) {
            return false
        }
        return runCatching { pm.resolveActivity(probeIntent, 0) != null }.getOrDefault(false)
    }

    private fun resolveFreezerOrder(
        context: Context,
        pm: PackageManager,
        freezerMode: FreezerMode,
        targetPackage: String,
    ): List<FreezerMode> {
        val iceboxUsable = isFreezerPackageActiveAndResolvable(
            pm = pm,
            packageName = ICEBOX_PACKAGE,
            probeIntent = buildIceBoxRunIntent(targetPackage, includeUserParam = true),
        ) || isFreezerPackageActiveAndResolvable(
            pm = pm,
            packageName = ICEBOX_PACKAGE,
            probeIntent = buildIceBoxRunIntent(targetPackage, includeUserParam = false),
        )
        val hailUsable = isFreezerPackageActiveAndResolvable(
            pm = pm,
            packageName = HAIL_PACKAGE,
            probeIntent = buildHailLaunchIntent(targetPackage),
        )

        return when (freezerMode) {
            FreezerMode.HAIL -> buildList {
                if (hailUsable) add(FreezerMode.HAIL)
                if (iceboxUsable) add(FreezerMode.ICEBOX)
            }
            FreezerMode.ICEBOX -> buildList {
                if (iceboxUsable) add(FreezerMode.ICEBOX)
                if (hailUsable) add(FreezerMode.HAIL)
            }
            FreezerMode.AUTO -> {
                val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
                val iceOwner = runCatching { dpm?.isDeviceOwnerApp(ICEBOX_PACKAGE) == true }.getOrDefault(false)
                val hailOwner = runCatching { dpm?.isDeviceOwnerApp(HAIL_PACKAGE) == true }.getOrDefault(false)
                val workMode = if (iceboxUsable) queryIceBoxWorkMode(context) else 0
                val usage = runCatching { SuperSearchApp.repo.appUsageStats.value }.getOrDefault(emptyMap())
                chooseAutoFreezerOrder(
                    iceboxUsable = iceboxUsable,
                    hailUsable = hailUsable,
                    iceboxWorkMode = workMode,
                    iceboxIsDeviceOwner = iceOwner,
                    hailIsDeviceOwner = hailOwner,
                    iceboxLaunchCount = usage[ICEBOX_PACKAGE]?.launchCount ?: 0,
                    hailLaunchCount = usage[HAIL_PACKAGE]?.launchCount ?: 0,
                )
            }
        }
    }

    /**
     * Launches normal apps directly, or unfreezes & launches frozen/suspended apps
     * via the active configured freezer (`IceBox` or `Hail`).
     */
    fun launchApp(
        context: Context,
        app: InstalledAppEntry,
        freezerMode: FreezerMode = FreezerMode.AUTO,
    ): Boolean {
        return launchAppDetailed(context, app, freezerMode) != AppLaunchPath.FAILED
    }

    fun launchAppDetailed(
        context: Context,
        app: InstalledAppEntry,
        freezerMode: FreezerMode = FreezerMode.AUTO,
    ): AppLaunchPath {
        val pm = context.packageManager
        val liveFrozen = isPackageCurrentlyFrozen(pm, app.packageName, fallback = app.isFrozen)
        if (!liveFrozen) {
            val direct = runCatching {
                val launchIntent = pm.getLaunchIntentForPackage(app.packageName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (direct) {
                recordAppLaunchSafely(app.packageName)
                return AppLaunchPath.DIRECT
            }
        }

        val order = resolveFreezerOrder(context, pm, freezerMode, app.packageName)
        for (candidate in order) {
            when (candidate) {
                FreezerMode.HAIL -> {
                    val ok = launchViaHailInternal(context, pm, app.packageName)
                    if (ok) {
                        Log.i(SuperSearchRepository.PERF_TAG, "UnfreezeLaunch via=HAIL mode=$freezerMode pkg=${app.packageName}")
                        recordAppLaunchSafely(app.packageName)
                        return AppLaunchPath.FREEZER_TRAMPOLINE
                    }
                }
                FreezerMode.ICEBOX -> {
                    val ok = launchViaIceBoxInternal(context, pm, app.packageName)
                    if (ok) {
                        Log.i(SuperSearchRepository.PERF_TAG, "UnfreezeLaunch via=ICEBOX mode=$freezerMode pkg=${app.packageName}")
                        recordAppLaunchSafely(app.packageName)
                        return AppLaunchPath.FREEZER_TRAMPOLINE
                    }
                }
                FreezerMode.AUTO -> Unit
            }
        }

        localizedToast(context) { it.frozenAppNoFreezerToast }
        openAppDetails(context, app.packageName)
        return AppLaunchPath.FAILED
    }

    private fun buildHailLaunchIntent(targetPackage: String): Intent {
        return Intent("com.aistra.hail.action.LAUNCH").apply {
            component = ComponentName(HAIL_PACKAGE, "com.aistra.hail.ui.api.ApiActivity")
            putExtra("package", targetPackage)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
    }

    private fun buildIceBoxRunIntent(targetPackage: String, includeUserParam: Boolean): Intent {
        val uriStr = if (includeUserParam) {
            "icebox://action/run_app/$targetPackage?user=0"
        } else {
            "icebox://action/run_app/$targetPackage"
        }
        return Intent(Intent.ACTION_VIEW, Uri.parse(uriStr)).apply {
            setPackage(ICEBOX_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
    }

    /**
     * Invokes Hail's `com.aistra.hail.action.LAUNCH` Intent API with string extra `"package"`
     * to unfreeze and launch the target application.
     */
    fun launchViaHail(context: Context, targetPackage: String): Boolean {
        val ok = launchViaHailInternal(context, context.packageManager, targetPackage)
        if (ok) recordAppLaunchSafely(targetPackage)
        return ok
    }

    private fun launchViaHailInternal(
        context: Context,
        pm: PackageManager,
        targetPackage: String,
    ): Boolean {
        return runCatching {
            val intent = buildHailLaunchIntent(targetPackage)
            if (pm.resolveActivity(intent, 0) == null) return false
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun freezeViaHail(context: Context, targetPackage: String): Boolean {
        return runCatching {
            val intent = Intent("com.aistra.hail.action.FREEZE").apply {
                component = ComponentName(HAIL_PACKAGE, "com.aistra.hail.ui.api.ApiActivity")
                putExtra("package", targetPackage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Invokes IceBox's `icebox://action/run_app/<package>?user=0` URI scheme (`ShortcutActionActivity`)
     * to unfreeze and launch the target application.
     */
    fun launchViaIceBox(context: Context, targetPackage: String): Boolean {
        val ok = launchViaIceBoxInternal(context, context.packageManager, targetPackage)
        if (ok) recordAppLaunchSafely(targetPackage)
        return ok
    }

    private fun launchViaIceBoxInternal(
        context: Context,
        pm: PackageManager,
        targetPackage: String,
    ): Boolean {
        for (includeUser in listOf(true, false)) {
            val launched = runCatching {
                val intent = buildIceBoxRunIntent(targetPackage, includeUserParam = includeUser)
                if (pm.resolveActivity(intent, 0) != null) {
                    context.startActivity(intent)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (launched) return true
        }
        return false
    }

    fun openAppDetails(context: Context, packageName: String) {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun listInstalledBrowsers(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        val probe = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.example.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val infos = pm.queryIntentActivities(probe, PackageManager.MATCH_ALL)
        return infos
            .map { info ->
                val pkg = info.activityInfo.packageName
                val label = info.loadLabel(pm).toString().ifBlank { pkg }
                pkg to label
            }
            .filter { it.first != context.packageName }
            .distinctBy { it.first }
    }

    fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
        return runCatching {
            pm.getPackageInfo(packageName, PackageManager.MATCH_DISABLED_COMPONENTS)
            true
        }.getOrDefault(false)
    }
}
