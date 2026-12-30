package com.sunami.supersearch.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.sunami.supersearch.R
import com.sunami.supersearch.SuperSearchApp
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.ui.qr.QrScanActivity
import com.sunami.supersearch.ui.screensearch.ScreenSearchActivity
import com.sunami.supersearch.ui.search.SearchActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object WidgetUpdater {
    private val widgetProviders = listOf(
        WidgetTranslucentProvider::class.java,
        WidgetRoundLightProvider::class.java,
        WidgetRoundDarkProvider::class.java,
        WidgetClassicProvider::class.java,
        WidgetPixelProvider::class.java,
    )

    fun updateAllWidgets(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        for (cls in widgetProviders) {
            val ids = mgr.getAppWidgetIds(ComponentName(context, cls))
            if (ids != null && ids.isNotEmpty()) {
                val intent = Intent(context, cls).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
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
        for (widgetId in appWidgetIds) {
            val views = buildRemoteViews(context)
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    private fun buildRemoteViews(context: Context): RemoteViews {
        val repo = SuperSearchApp.repo
        val prefs = repo.preferences.value
        val activeEngine = repo.getActiveProvider()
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

        // Engine Icon
        val iconRes = when {
            prefs.widgetForceGoogleIcon -> R.drawable.ic_engine_google
            !prefs.autoEngineIcon -> if (useLightIcons) R.drawable.ic_search_lens else R.drawable.ic_search_lens_dark
            activeEngine.type == SearchProviderEntity.TYPE_GOOGLE ||
                activeEngine.name.equals("Google", ignoreCase = true) -> R.drawable.ic_engine_google
            activeEngine.type == SearchProviderEntity.TYPE_BING ||
                activeEngine.name.equals("Bing", ignoreCase = true) -> R.drawable.ic_engine_bing
            activeEngine.type == SearchProviderEntity.TYPE_BAIDU ||
                activeEngine.name.contains("百度") -> R.drawable.ic_engine_baidu
            else -> if (useLightIcons) R.drawable.ic_search_lens else R.drawable.ic_search_lens_dark
        }
        views.setImageViewResource(R.id.widget_engine_icon, iconRes)

        // Hint text
        if (!isPixelStyle) {
            val hint = if (prefs.hideSearchHint) "" else "使用 ${activeEngine.name} 搜索"
            views.setTextViewText(R.id.widget_hint_text, hint)
        } else {
            val now = Date()
            val dateStr = SimpleDateFormat("M月d日", Locale.CHINA).format(now)
            val weekStr = SimpleDateFormat("EEEE · yyyy", Locale.CHINA).format(now)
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
        views.setOnClickPendingIntent(R.id.widget_bar_container, searchPending)
        views.setOnClickPendingIntent(R.id.widget_engine_icon, searchPending)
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
