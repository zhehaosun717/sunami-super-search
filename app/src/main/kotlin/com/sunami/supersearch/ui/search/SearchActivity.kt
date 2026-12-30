package com.sunami.supersearch.ui.search

import android.app.SearchManager
import android.content.ClipboardManager
import android.content.ComponentCallbacks2
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunami.supersearch.SuperSearchApp
import com.sunami.supersearch.data.SuperSearchRepository
import com.sunami.supersearch.model.AppPreferences
import com.sunami.supersearch.service.ScreenSearchAccessibilityService
import com.sunami.supersearch.ui.theme.SuperSearchTheme
import com.sunami.supersearch.util.ColdPathAuditState
import java.util.Locale

class SearchActivity : ComponentActivity() {

    private val viewModel: SearchViewModel by viewModels()
    private var focusTrigger by mutableIntStateOf(0)
    private var selectAllTrigger by mutableIntStateOf(0)
    private var dismissTransientTrigger by mutableIntStateOf(0)

    private var wakeStartElapsedMs: Long = 0L
    private var loggedImeForCurrentWake: Boolean = false
    private var pendingImmediateImeOnFocus: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        wakeStartElapsedMs = SystemClock.elapsedRealtime()
        loggedImeForCurrentWake = false
        super.onCreate(savedInstanceState)
        applyTransitionPreference()
        enableEdgeToEdge()

        if (handleDirectRouteIfNeeded(intent)) {
            finish()
            return
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    dismissOverlay()
                }
            }
        )

        pendingImmediateImeOnFocus = !SuperSearchApp.repo.preferences.value.firstScreenNoKeyboard
        installWakeLatencyProbes()
        consumeIncomingIntent(intent, isRecreatingConfigChange = savedInstanceState != null)

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            SuperSearchTheme(
                darkThemeMode = prefs.darkThemeMode,
                dynamicColor = prefs.dynamicColor
            ) {
                SearchOverlayScreen(
                    viewModel = viewModel,
                    focusTrigger = focusTrigger,
                    selectAllTrigger = selectAllTrigger,
                    dismissTransientTrigger = dismissTransientTrigger,
                    onRequestShowIme = { showImeImmediately() },
                    onDismiss = { dismissOverlay() },
                    onOpenSettings = {
                        startActivity(
                            Intent().setComponent(
                                ComponentName(packageName, SETTINGS_ACTIVITY_CLASS)
                            )
                        )
                    },
                    onOpenQrScanner = {
                        dismissOverlay()
                        startActivity(
                            Intent()
                                .setComponent(ComponentName(packageName, QR_SCAN_ACTIVITY_CLASS))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    },
                    onOpenScreenSearch = {
                        val zeroPopupReady = SuperSearchApp.repo.preferences.value.preferZeroPopupCapture &&
                            ScreenSearchAccessibilityService.isServiceConnected()
                        dismissForScreenCapture()
                        startActivity(
                            Intent()
                                .setComponent(ComponentName(packageName, SCREEN_SEARCH_ACTIVITY_CLASS))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                .putExtra(
                                    EXTRA_DELAY_FOR_SHADE_MS,
                                    if (zeroPopupReady) 160L else 220L
                                )
                        )
                    }
                )
            }
        }

        window.decorView.post {
            val firstFrameMs = SystemClock.elapsedRealtime() - wakeStartElapsedMs
            Log.i(
                SuperSearchRepository.PERF_TAG,
                String.format(Locale.US, "SearchActivity firstFrame post=%d ms", firstFrameMs)
            )
            ColdPathAuditState.logPostFirstFrameAudit("compose", this)
        }
    }

    override fun onNewIntent(intent: Intent) {
        wakeStartElapsedMs = SystemClock.elapsedRealtime()
        loggedImeForCurrentWake = false
        super.onNewIntent(intent)
        setIntent(intent)
        window.decorView.alpha = 1f
        window.decorView.visibility = View.VISIBLE
        applyTransitionPreference()
        if (handleDirectRouteIfNeeded(intent)) {
            dismissOverlay()
            return
        }
        val showIme = !SuperSearchApp.repo.preferences.value.firstScreenNoKeyboard
        pendingImmediateImeOnFocus = showIme
        consumeIncomingIntent(intent, isRecreatingConfigChange = false)
        focusTrigger++
        if (showIme) {
            showImeImmediately()
        }
        window.decorView.post {
            val warmFrameMs = SystemClock.elapsedRealtime() - wakeStartElapsedMs
            Log.i(
                SuperSearchRepository.PERF_TAG,
                String.format(Locale.US, "SearchActivity warm firstFrame post=%d ms", warmFrameMs)
            )
        }
    }

    override fun onStart() {
        super.onStart()
        window.decorView.alpha = 1f
        window.decorView.visibility = View.VISIBLE
    }

    override fun onResume() {
        super.onResume()
        window.decorView.alpha = 1f
        window.decorView.visibility = View.VISIBLE
        viewModel.refreshGoogleFirstIfEnabled()
        if (!SuperSearchApp.repo.preferences.value.firstScreenNoKeyboard) {
            showImeImmediately()
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.onOverlayHidden(clearQueryIfConfigured = false)
        SuperSearchApp.repo.trimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        SuperSearchApp.repo.trimMemory(level)
        Log.i(
            SuperSearchRepository.PERF_TAG,
            "TrimMemory level=$level cachedIcons=${SuperSearchApp.repo.cachedIconCount()}"
        )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            if (pendingImmediateImeOnFocus) {
                pendingImmediateImeOnFocus = false
                if (!SuperSearchApp.repo.preferences.value.firstScreenNoKeyboard) {
                    showImeImmediately()
                }
            }
            // Android 10+ allows clipboard inspection only after window gains focus
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = runCatching {
                cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
            }.getOrNull()
            viewModel.updateClipboardSnapshot(clipText)
        }
    }

    private fun showImeImmediately() {
        val target = window.currentFocus ?: window.decorView
        WindowCompat.getInsetsController(window, target)
            .show(WindowInsetsCompat.Type.ime())
        window.currentFocus?.let { focused ->
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(focused, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun hideImeImmediately() {
        WindowCompat.getInsetsController(window, window.decorView)
            .hide(WindowInsetsCompat.Type.ime())
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(window.decorView.windowToken, 0)
    }

    private fun installWakeLatencyProbes() {
        ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { view, insets ->
            if (!loggedImeForCurrentWake && insets.isVisible(WindowInsetsCompat.Type.ime())) {
                loggedImeForCurrentWake = true
                val imeDeltaMs = SystemClock.elapsedRealtime() - wakeStartElapsedMs
                Log.i(
                    SuperSearchRepository.PERF_TAG,
                    String.format(Locale.US, "SearchActivity IME visible delta=%d ms", imeDeltaMs)
                )
            }
            ViewCompat.onApplyWindowInsets(view, insets)
        }
    }

    private fun handleDirectRouteIfNeeded(intent: Intent?): Boolean {
        val action = intent?.action.orEmpty()
        if (action == Intent.ACTION_MAIN) {
            val prefs = SuperSearchApp.repo.preferences.value
            if (prefs.launcherStartAction == AppPreferences.START_ACTION_SCREEN_SEARCH) {
                startActivity(
                    Intent()
                        .setComponent(ComponentName(packageName, SCREEN_SEARCH_ACTIVITY_CLASS))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                return true
            }
        }
        return false
    }

    private fun consumeIncomingIntent(intent: Intent?, isRecreatingConfigChange: Boolean) {
        val extractedQuery = extractQueryFromIntent(intent)
        val behavior = SuperSearchApp.repo.preferences.value.onExternalWakeQueryBehavior
        val resolution = WakeIntentPolicy.resolve(
            action = intent?.action,
            extractedQuery = extractedQuery,
            behavior = behavior,
            isRecreatingConfigChange = isRecreatingConfigChange,
        )
        val resolutionLabel = when (resolution) {
            is WakeQueryResolution.Prefill -> {
                viewModel.resetNoSuggestionMode()
                viewModel.onQueryChanged(resolution.text)
                "Prefill"
            }
            WakeQueryResolution.Clear -> {
                viewModel.resetNoSuggestionMode()
                if (viewModel.query.value.isNotEmpty()) {
                    viewModel.onQueryChanged("")
                }
                "Clear"
            }
            WakeQueryResolution.SelectAll -> {
                if (viewModel.query.value.isNotEmpty()) {
                    selectAllTrigger++
                }
                "SelectAll"
            }
            WakeQueryResolution.Keep -> "Keep"
        }
        Log.i(
            SuperSearchRepository.PERF_TAG,
            "WakeIntent action=${intent?.action} behavior=$behavior resolution=$resolutionLabel query='${viewModel.query.value}'"
        )
    }

    private fun extractQueryFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_WEB_SEARCH,
            Intent.ACTION_SEARCH,
            "android.search.action.GLOBAL_SEARCH" -> {
                intent.getStringExtra(SearchManager.QUERY)
                    ?: intent.getStringExtra("query")
                    ?: intent.getStringExtra(EXTRA_QUERY_TEXT)
            }
            Intent.ACTION_PROCESS_TEXT -> {
                intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            }
            Intent.ACTION_SEND -> {
                intent.getStringExtra(Intent.EXTRA_TEXT)
            }
            ACTION_QUERY_PREFILL -> {
                intent.getStringExtra(EXTRA_QUERY_TEXT)
            }
            else -> intent.getStringExtra(EXTRA_QUERY_TEXT)
        }
    }

    private fun applyTransitionPreference() {
        if (SuperSearchApp.repo.preferences.value.disableOpenExitAnimation) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
                overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            }
        }
    }

    /**
     * Moves the singleTask search overlay task to the background instead of calling `finish()`,
     * eliminating Android's `<0.8s` empty-process reaping of `excludeFromRecents="true"` tasks.
     */
    private fun dismissOverlay() {
        hideImeImmediately()
        dismissTransientTrigger++
        viewModel.onOverlayHidden(clearQueryIfConfigured = true)
        SuperSearchApp.repo.trimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
        val moved = moveTaskToBack(true)
        if (!moved) {
            finish()
        }
        if (SuperSearchApp.repo.preferences.value.disableOpenExitAnimation) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            }
        }
    }

    private fun dismissForScreenCapture() {
        hideImeImmediately()
        dismissTransientTrigger++
        viewModel.onOverlayHidden(clearQueryIfConfigured = false)
        SuperSearchApp.repo.trimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
        window.decorView.alpha = 0f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
        val moved = moveTaskToBack(true)
        if (!moved) {
            finish()
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        const val ACTION_WIDGET_SEARCH = "com.sunami.supersearch.ACTION_WIDGET_SEARCH"
        const val ACTION_TILE_SEARCH = "com.sunami.supersearch.ACTION_TILE_SEARCH"
        const val ACTION_QUERY_PREFILL = "com.sunami.supersearch.ACTION_QUERY_PREFILL"
        const val EXTRA_QUERY_TEXT = "extra_query_text"

        private const val SETTINGS_ACTIVITY_CLASS = "com.sunami.supersearch.ui.settings.SettingsActivity"
        private const val QR_SCAN_ACTIVITY_CLASS = "com.sunami.supersearch.ui.qr.QrScanActivity"
        private const val SCREEN_SEARCH_ACTIVITY_CLASS = "com.sunami.supersearch.ui.screensearch.ScreenSearchActivity"
        private const val EXTRA_DELAY_FOR_SHADE_MS = "extra_delay_for_shade_ms"

        fun createQueryIntent(context: Context, query: String): Intent {
            return Intent(context, SearchActivity::class.java).apply {
                action = ACTION_QUERY_PREFILL
                putExtra(EXTRA_QUERY_TEXT, query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        }
    }
}
