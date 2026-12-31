package com.sunami.supersearch.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.sunami.supersearch.R
import com.sunami.supersearch.SuperSearchApp
import com.sunami.supersearch.i18n.AppLocaleManager
import com.sunami.supersearch.i18n.withConfiguredAppLocale
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.ui.qr.QrScanActivity
import com.sunami.supersearch.ui.screensearch.ScreenSearchActivity
import com.sunami.supersearch.ui.search.SearchActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object WidgetUpdater {
    private val widgetEntries: List<Pair<Class<out BaseSearchWidgetProvider>, BaseSearchWidgetProvider>> = listOf(
        WidgetTranslucentProvider::class.java to WidgetTranslucentProvider(),
        WidgetRoundLightProvider::class.java to WidgetRoundLightProvider(),
        WidgetRoundDarkProvider::class.java to WidgetRoundDarkProvider(),
        WidgetClassicProvider::class.java to WidgetClassicProvider(),
        WidgetPixelProvider::class.java to WidgetPixelProvider(),
    )

    fun updateAllWidgets(context: Context) {
        val appCtx = context.applicationContext ?: context
        val mgr = runCatching { AppWidgetManager.getInstance(appCtx) }.getOrNull() ?: return
        for ((cls, providerInstance) in widgetEntries) {
            val ids = runCatching { mgr.getAppWidgetIds(ComponentName(appCtx, cls)) }.getOrNull()
            if (ids != null && ids.isNotEmpty()) {
                val views = providerInstance.createRemoteViews(appCtx)
                for (widgetId in ids) {
                    runCatching { mgr.updateAppWidget(widgetId, views) }
                }
            }
        }
    }
}

abstract class BaseSearchWidgetProvider(
    private val layoutResId: Int,
    private val useLightIcons: Boolean,
    private val isPixelStyle: Boolean = false,
) : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val views = createRemoteViews(context)
        for (widgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    internal fun createRemoteViews(context: Context): RemoteViews {
        val repo = SuperSearchApp.repo
        val prefs = repo.preferences.value
        val activeEngine = repo.getActiveProvider(overrideGoogleFirst = prefs.googleFirst)
        val views = RemoteViews(context.packageName, layoutResId)

        // Horizontal padding / margin
        if (!isPixelStyle) {
            val px = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                prefs.widgetHorizontalMarginDp.toFloat(),
                context.resources.displayMetrics
            ).toInt()
            views.setViewPadding(R.id.widget_root_margin, px, 0, px, 0)
        }

        // Engine Icon (built-in brand vector or crisp dynamic circular initial badge for custom engines)
        val fixedRes: Int? = when {
            prefs.widgetForceGoogleIcon -> R.drawable.ic_engine_google
            !prefs.autoEngineIcon -> if (useLightIcons) R.drawable.ic_search_lens else R.drawable.ic_search_lens_dark
            activeEngine.type == SearchProviderEntity.TYPE_GOOGLE ||
                activeEngine.name.equals("Google", ignoreCase = true) -> R.drawable.ic_engine_google
            activeEngine.type == SearchProviderEntity.TYPE_BING ||
                activeEngine.name.equals("Bing", ignoreCase = true) -> R.drawable.ic_engine_bing
            activeEngine.type == SearchProviderEntity.TYPE_BAIDU ||
                activeEngine.name.contains("百度") -> R.drawable.ic_engine_baidu
            else -> null
        }
        if (fixedRes != null) {
            views.setImageViewResource(R.id.widget_engine_icon, fixedRes)
        } else {
            views.setImageViewBitmap(
                R.id.widget_engine_icon,
                renderCustomProviderBadgeBitmap(activeEngine, isDarkSurface = useLightIcons)
            )
        }

        // Localized hint text & Pixel date / weekday
        val localizedContext = context.withConfiguredAppLocale(prefs.appLanguageTag)
        val effectiveLanguage = AppLocaleManager.resolveEffectiveLanguage(localizedContext, prefs.appLanguageTag)
        val strings = AppLocaleManager.stringsFor(effectiveLanguage)
        if (!isPixelStyle) {
            val hint = if (prefs.hideSearchHint) "" else strings.formatSearchWithEngine(activeEngine.name)
            views.setTextViewText(R.id.widget_hint_text, hint)
        } else {
            val now = Date()
            val targetLocale = effectiveLanguage.toJavaLocale()
            val dateStr = SimpleDateFormat(strings.pixelWidgetDatePattern, targetLocale).format(now)
            val weekStr = SimpleDateFormat("EEEE · yyyy", targetLocale).format(now)
            views.setTextViewText(R.id.widget_pixel_date, dateStr)
            views.setTextViewText(R.id.widget_pixel_weekday, weekStr)
        }

        // Optional right buttons
        views.setViewVisibility(
            R.id.widget_btn_qr,
            if (prefs.widgetShowQr) View.VISIBLE else View.GONE
        )
        views.setViewVisibility(
            R.id.widget_btn_screen,
            if (prefs.widgetShowScreenSearch) View.VISIBLE else View.GONE
        )

        val searchIntent = Intent(context, SearchActivity::class.java).apply {
            action = SearchActivity.ACTION_WIDGET_SEARCH
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val searchPending = PendingIntent.getActivity(
            context,
            1001,
            searchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val engineSwitchIntent = Intent(context, SearchActivity::class.java).apply {
            action = SearchActivity.ACTION_WIDGET_ENGINE_SWITCH
            putExtra(SearchActivity.EXTRA_OPEN_ENGINE_SWITCHER, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val engineSwitchPending = PendingIntent.getActivity(
            context,
            1004,
            engineSwitchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        views.setOnClickPendingIntent(R.id.widget_bar_container, searchPending)
        views.setOnClickPendingIntent(R.id.widget_engine_icon, engineSwitchPending)
        if (!isPixelStyle) {
            views.setOnClickPendingIntent(R.id.widget_hint_text, searchPending)
        } else {
            views.setOnClickPendingIntent(R.id.widget_date_container, searchPending)
        }

        val qrIntent = Intent(context, QrScanActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val qrPending = PendingIntent.getActivity(
            context,
            1002,
            qrIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_btn_qr, qrPending)

        val screenIntent = Intent(context, ScreenSearchActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val screenPending = PendingIntent.getActivity(
            context,
            1003,
            screenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_btn_screen, screenPending)

        return views
    }

    companion object {
        internal fun renderCustomProviderBadgeBitmap(
            provider: SearchProviderEntity,
            isDarkSurface: Boolean,
            sizePx: Int = 96,
        ): Bitmap {
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val accentArgb = resolveWidgetProviderAccentArgb(provider, isDarkSurface)
            val bgAlpha = if (isDarkSurface) 0x47 else 0x29
            val bgColor = (bgAlpha shl 24) or (accentArgb and 0x00FFFFFF)

            val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = bgColor
            }
            val cx = sizePx * 0.5f
            val cy = sizePx * 0.5f
            canvas.drawCircle(cx, cy, sizePx * 0.46f, circlePaint)

            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = sizePx * 0.045f
                color = (0x88 shl 24) or (accentArgb and 0x00FFFFFF)
            }
            canvas.drawCircle(cx, cy, sizePx * 0.44f, ringPaint)

            val glyph = provider.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "S"
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = (0xFF shl 24) or (accentArgb and 0x00FFFFFF)
                textAlign = Paint.Align.CENTER
                textSize = sizePx * 0.48f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val fm = textPaint.fontMetrics
            val baselineY = cy - (fm.ascent + fm.descent) * 0.5f
            canvas.drawText(glyph, cx, baselineY, textPaint)
            return bmp
        }

        internal fun resolveWidgetProviderAccentArgb(
            provider: SearchProviderEntity,
            isDarkSurface: Boolean,
        ): Int {
            val lowerName = provider.name.lowercase(Locale.ROOT)
            val lowerUrl = provider.url.lowercase(Locale.ROOT)
            return when {
                lowerName.contains("哔哩") || lowerName.contains("bili") || lowerUrl.startsWith("bilibili://") ->
                    if (isDarkSurface) 0xFFFF7DA9.toInt() else 0xFFD43F72.toInt()
                lowerName.contains("淘宝") || lowerName.contains("天猫") || lowerName.contains("京东") || lowerUrl.startsWith("taobao://") ->
                    if (isDarkSurface) 0xFFFF9E6D.toInt() else 0xFFD65A18.toInt()
                lowerName.contains("小红书") || lowerUrl.startsWith("xhs") ->
                    if (isDarkSurface) 0xFFFF858F.toInt() else 0xFFD12638.toInt()
                lowerName.contains("知乎") || lowerUrl.contains("zhihu.com") ->
                    if (isDarkSurface) 0xFF79B4FF.toInt() else 0xFF056DE8.toInt()
                (lowerName.contains("naver") || lowerUrl.contains("naver.com")) &&
                    !lowerUrl.contains("dict.naver.com") && !lowerName.contains("사전") && !lowerName.contains("韩语") && !lowerName.contains("韓語") ->
                    if (isDarkSurface) 0xFF2EE078.toInt() else 0xFF03C75A.toInt()
                lowerName.contains("yahoo") || lowerUrl.contains("yahoo.co.jp") ->
                    if (isDarkSurface) 0xFFFF5C77.toInt() else 0xFFFF0033.toInt()
                lowerName.contains("duckduckgo") || lowerUrl.contains("duckduckgo.com") ->
                    if (isDarkSurface) 0xFFFF8E6E.toInt() else 0xFFDE5833.toInt()
                lowerName.contains("daum") || lowerUrl.contains("daum.net") ->
                    if (isDarkSurface) 0xFF76A9FF.toInt() else 0xFF3B82F6.toInt()
                lowerName.contains("reddit") || lowerUrl.contains("reddit.com") ->
                    if (isDarkSurface) 0xFFFF7A45.toInt() else 0xFFFF4500.toInt()
                lowerName.contains("youtube") || lowerUrl.contains("youtube.com") ->
                    if (isDarkSurface) 0xFFFF6B6B.toInt() else 0xFFFF0000.toInt()
                lowerName.contains("wikipedia") || lowerUrl.contains("wikipedia.org") ->
                    if (isDarkSurface) 0xFFD5DCE6.toInt() else 0xFF475569.toInt()
                lowerName.contains("amazon") || lowerName.contains("coupang") || lowerUrl.contains("amazon.") || lowerUrl.contains("coupang.com") ->
                    if (isDarkSurface) 0xFFFFB454.toInt() else 0xFFD97706.toInt()
                lowerName.contains("github") || lowerUrl.contains("github.com") ->
                    if (isDarkSurface) 0xFFE6EDF3.toInt() else 0xFF24292F.toInt()
                lowerName.contains("perplexity") || lowerName.contains("ai") ->
                    if (isDarkSurface) 0xFF63D9CB.toInt() else 0xFF0F8578.toInt()
                lowerName.contains("goo") || lowerName.contains("weblio") || lowerName.contains("naver") ||
                    lowerName.contains("bkrs") || lowerName.contains("collins") ||
                    lowerName.contains("cambridge") || lowerName.contains("词霸") ->
                    if (isDarkSurface) 0xFFC5BAFF.toInt() else 0xFF5A48B0.toInt()
                else -> {
                    val palette = if (isDarkSurface) {
                        intArrayOf(
                            0xFF7FD1B9.toInt(),
                            0xFFFFB27D.toInt(),
                            0xFF9AC0FF.toInt(),
                            0xFFE59EFF.toInt(),
                        )
                    } else {
                        intArrayOf(
                            0xFF177E69.toInt(),
                            0xFFC45B1A.toInt(),
                            0xFF2364C7.toInt(),
                            0xFF8338A8.toInt(),
                        )
                    }
                    palette[(provider.name.hashCode() and 0x7FFFFFFF) % palette.size]
                }
            }
        }
    }
}

class WidgetTranslucentProvider : BaseSearchWidgetProvider(
    layoutResId = R.layout.widget_bar_translucent,
    useLightIcons = true,
)

class WidgetRoundLightProvider : BaseSearchWidgetProvider(
    layoutResId = R.layout.widget_bar_round_light,
    useLightIcons = false,
)

class WidgetRoundDarkProvider : BaseSearchWidgetProvider(
    layoutResId = R.layout.widget_bar_round_dark,
    useLightIcons = true,
)

class WidgetClassicProvider : BaseSearchWidgetProvider(
    layoutResId = R.layout.widget_bar_classic,
    useLightIcons = false,
)

class WidgetPixelProvider : BaseSearchWidgetProvider(
    layoutResId = R.layout.widget_bar_pixel,
    useLightIcons = false,
    isPixelStyle = true,
)
