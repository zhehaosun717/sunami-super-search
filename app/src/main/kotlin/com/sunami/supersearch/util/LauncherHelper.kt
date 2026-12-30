package com.sunami.supersearch.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import com.sunami.supersearch.SuperSearchApp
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

    /**
     * Opens any HTTP(S) URL or DeepLink scheme (`bilibili://`, `taobao://`, `qsb://`, etc.).
     * Never forces Custom Tabs or browser package onto non-HTTP(S) deep links.
     */
    fun openUri(context: Context, uriString: String, prefs: AppPreferences): Boolean {
        val normalized = when {
            uriString.startsWith("HTTP://") -> "http://" + uriString.removePrefix("HTTP://")
            uriString.startsWith("HTTPS://") -> "https://" + uriString.removePrefix("HTTPS://")
            else -> uriString
        }
        val uri = runCatching { Uri.parse(normalized) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        val isWeb = scheme == "http" || scheme == "https"

        if (!isWeb) {
            return runCatching {
                val intent = if (normalized.startsWith("intent:", ignoreCase = true)) {
                    Intent.parseUri(normalized, Intent.URI_INTENT_SCHEME)
                } else {
                    Intent(Intent.ACTION_VIEW, uri)
                }
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            }.onFailure {
                Toast.makeText(context, "未找到支持 ${scheme}:// 的应用", Toast.LENGTH_SHORT).show()
            }.getOrDefault(false)
        }

        if (prefs.useCustomTabs) {
            val launchedCustomTab = runCatching {
                val builder = CustomTabsIntent.Builder().setShowTitle(true)
                val customTabsIntent = builder.build()
                customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (prefs.targetBrowserPackage.isNotBlank()) {
                    customTabsIntent.intent.setPackage(prefs.targetBrowserPackage)
                }
                customTabsIntent.launchUrl(context, uri)
                true
            }.getOrDefault(false)
            if (launchedCustomTab) return true
        }

        if (prefs.targetBrowserPackage.isNotBlank()) {
            val launchedTarget = runCatching {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    setPackage(prefs.targetBrowserPackage)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launchedTarget) return true
        }

        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.onFailure {
            Toast.makeText(context, "无法打开链接：$normalized", Toast.LENGTH_SHORT).show()
        }.getOrDefault(false)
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

    /**
     * Launches normal apps directly, or unfreezes & launches frozen/suspended apps
     * via Hail (`com.aistra.hail.action.LAUNCH` with extra `"package"`) or IceBox (`icebox://action/run_app/...`).
     */
    fun launchApp(
        context: Context,
        app: InstalledAppEntry,
        freezerMode: FreezerMode = FreezerMode.AUTO,
    ): Boolean {
        val pm = context.packageManager
        if (!app.isFrozen) {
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
                return true
            }
        }

        val order = when (freezerMode) {
            FreezerMode.HAIL -> listOf(FreezerMode.HAIL, FreezerMode.ICEBOX)
            FreezerMode.ICEBOX -> listOf(FreezerMode.ICEBOX, FreezerMode.HAIL)
            FreezerMode.AUTO -> listOf(FreezerMode.HAIL, FreezerMode.ICEBOX)
        }

        for (candidate in order) {
            when (candidate) {
                FreezerMode.HAIL -> if (isPackageInstalled(pm, HAIL_PACKAGE)) {
                    val ok = launchViaHailInternal(context, app.packageName)
                    if (ok) {
                        recordAppLaunchSafely(app.packageName)
                        return true
                    }
                }
                FreezerMode.ICEBOX -> if (isPackageInstalled(pm, ICEBOX_PACKAGE)) {
                    val ok = launchViaIceBoxInternal(context, app.packageName)
                    if (ok) {
                        recordAppLaunchSafely(app.packageName)
                        return true
                    }
                }
                FreezerMode.AUTO -> Unit
            }
        }

        Toast.makeText(context, "应用已停用且未检测到可用的解冻器（雹 / 冰盒）", Toast.LENGTH_SHORT).show()
        openAppDetails(context, app.packageName)
        return false
    }

    /**
     * Invokes Hail's `com.aistra.hail.action.LAUNCH` Intent API with string extra `"package"`
     * to unfreeze and launch the target application.
     */
    fun launchViaHail(context: Context, targetPackage: String): Boolean {
        val ok = launchViaHailInternal(context, targetPackage)
        if (ok) recordAppLaunchSafely(targetPackage)
        return ok
    }

    private fun launchViaHailInternal(context: Context, targetPackage: String): Boolean {
        return runCatching {
            val intent = Intent("com.aistra.hail.action.LAUNCH").apply {
                component = ComponentName(HAIL_PACKAGE, "com.aistra.hail.ui.api.ApiActivity")
                putExtra("package", targetPackage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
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
     * Invokes IceBox's `icebox://action/run_app/<package>?user=0` URI scheme to unfreeze and launch the target application.
     */
    fun launchViaIceBox(context: Context, targetPackage: String): Boolean {
        val ok = launchViaIceBoxInternal(context, targetPackage)
        if (ok) recordAppLaunchSafely(targetPackage)
        return ok
    }

    private fun launchViaIceBoxInternal(context: Context, targetPackage: String): Boolean {
        return runCatching {
            val uri = Uri.parse("icebox://action/run_app/$targetPackage?user=0")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(ICEBOX_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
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
            pm.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)
    }
}
