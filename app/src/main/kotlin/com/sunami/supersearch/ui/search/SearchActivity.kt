package com.sunami.supersearch.ui.search

import android.app.ActivityManager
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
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
    private var openEngineSwitcherTrigger by mutableIntStateOf(0)
    private var wakeAnimationTrigger by mutableIntStateOf(0)
    private var backGestureProgress by mutableFloatStateOf(0f)
    private var backSwipeEdge by mutableIntStateOf(0)
    private var isEngineSwitcherVisible: Boolean = false

    private var wakeStartElapsedMs: Long = 0L
    private var wakeStartElapsedNs: Long = 0L
    private var loggedImeForCurrentWake: Boolean = false
    private var pendingImmediateImeOnFocus: Boolean = false

    private var pendingAutoCloseAfterLaunch: Boolean = false
    private var pendingAutoCloseIsTrampoline: Boolean = false
    private var pendingAutoClosePausedAtElapsedMs: Long = 0L
    private var pendingSameTaskChildReturnDismiss: Boolean = false
    private var autoCloseGeneration: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        wakeStartElapsedMs = SystemClock.elapsedRealtime()
        wakeStartElapsedNs = SystemClock.elapsedRealtimeNanos()
        loggedImeForCurrentWake = false
        super.onCreate(savedInstanceState)
        applyBenchmarkOverridesFromIntent(intent)
        applyTransitionPreference()
        enableEdgeToEdge()

        if (handleDirectRouteIfNeeded(intent)) {
            finish()
            return
        }

        backGestureProgress = 0f
        backSwipeEdge = 0
        wakeAnimationTrigger++

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    dismissOverlay()
                }
            }
        )

        val openSwitcherOnBoot = shouldOpenEngineSwitcher(intent)
        isEngineSwitcherVisible = openSwitcherOnBoot
        loggedImeForCurrentWake = openSwitcherOnBoot
        pendingImmediateImeOnFocus = !openSwitcherOnBoot &&
            !SuperSearchApp.repo.preferences.value.firstScreenNoKeyboard
        if (openSwitcherOnBoot) {
            openEngineSwitcherTrigger++
        }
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
                    openEngineSwitcherTrigger = openEngineSwitcherTrigger,
                    wakeTrigger = wakeAnimationTrigger,
                    predictiveBackProgress = backGestureProgress,
                    predictiveBackEdge = backSwipeEdge,
                    onPredictiveBackProgress = { progress, edge ->
                        backGestureProgress = progress
                        backSwipeEdge = edge
                    },
                    onEngineSwitcherVisibilityChanged = { visible ->
                        isEngineSwitcherVisible = visible
                        if (visible) {
                            pendingImmediateImeOnFocus = false
                            hideImeImmediately()
                        }
                    },
                    enableCrispEntranceMotion = OverlayMotionConfig.useCrispGraphicsLayerSpring,
                    useSegmentedSuggestions = OverlayMotionConfig.useSegmentedSuggestionContainer,
                    onRequestShowIme = { showImeImmediately() },
                    onRequestHideIme = { hideImeImmediately() },
                    onDismiss = { dismissOverlay() },
                    onDismissAfterLaunch = {
                        scheduleAutoCloseAfterExternalLaunch(isTrampoline = false)
                    },
                    onDismissDeferredForTrampoline = {
                        scheduleAutoCloseAfterExternalLaunch(isTrampoline = true)
                    },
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
            val firstFrameExactMs = (SystemClock.elapsedRealtimeNanos() - wakeStartElapsedNs) / 1_000_000.0
            Log.i(
                SuperSearchRepository.PERF_TAG,
                String.format(Locale.US, "SearchActivity firstFrame post=%d ms (%.2f ms)", firstFrameMs, firstFrameExactMs)
            )
            ColdPathAuditState.logPostFirstFrameAudit("compose", this)
        }
    }

    override fun onNewIntent(intent: Intent) {
        cancelPendingAutoClose()
        wakeStartElapsedMs = SystemClock.elapsedRealtime()
        wakeStartElapsedNs = SystemClock.elapsedRealtimeNanos()
        loggedImeForCurrentWake = false
        super.onNewIntent(intent)
        setIntent(intent)
        val openSwitcher = shouldOpenEngineSwitcher(intent)
        isEngineSwitcherVisible = openSwitcher
        loggedImeForCurrentWake = openSwitcher
        backGestureProgress = 0f
        backSwipeEdge = 0
        if (!openSwitcher) {
            dismissTransientTrigger++
        }
        window.decorView.alpha = 1f
        window.decorView.visibility = View.VISIBLE
        applyBenchmarkOverridesFromIntent(intent)
        applyTransitionPreference()
        if (handleDirectRouteIfNeeded(intent)) {
            dismissOverlay()
            return
        }
        val showIme = !openSwitcher && !SuperSearchApp.repo.preferences.value.firstScreenNoKeyboard
        pendingImmediateImeOnFocus = showIme
        consumeIncomingIntent(intent, isRecreatingConfigChange = false)
        wakeAnimationTrigger++
        if (openSwitcher) {
            openEngineSwitcherTrigger++
            hideImeImmediately()
        } else {
            focusTrigger++
            if (showIme) {
                showImeImmediately()
            }
        }
        window.decorView.post {
            val warmFrameMs = SystemClock.elapsedRealtime() - wakeStartElapsedMs
            val warmFrameExactMs = (SystemClock.elapsedRealtimeNanos() - wakeStartElapsedNs) / 1_000_000.0
            Log.i(
                SuperSearchRepository.PERF_TAG,
                String.format(Locale.US, "SearchActivity warm firstFrame post=%d ms (%.2f ms)", warmFrameMs, warmFrameExactMs)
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
        if (pendingSameTaskChildReturnDismiss && !isOwnTaskHostingChildActivity()) {
            Log.i(SuperSearchRepository.PERF_TAG, "AutoClose dismissing after same-task child activity closed")
            dismissOverlay()
            return
        }
        if (pendingAutoCloseAfterLaunch && pendingAutoClosePausedAtElapsedMs > 0L) {
            val pausedMs = SystemClock.elapsedRealtime() - pendingAutoClosePausedAtElapsedMs
            if (OutgoingLaunchAutoClosePolicy.shouldCancelPendingAutoCloseOnResume(
                    pendingAutoClose = pendingAutoCloseAfterLaunch,
                    isTrampolineLaunch = pendingAutoCloseIsTrampoline,
                    pausedDurationMs = pausedMs,
                    ownTaskHasChildActivity = isOwnTaskHostingChildActivity(),
                )
            ) {
                Log.i(SuperSearchRepository.PERF_TAG, "AutoClose cancelled on resume after floating prompt ($pausedMs ms)")
                cancelPendingAutoClose()
            }
        }
        window.decorView.alpha = 1f
        window.decorView.visibility = View.VISIBLE
        viewModel.refreshGoogleFirstIfEnabled()
        if (!pendingAutoCloseAfterLaunch &&
            !isEngineSwitcherVisible &&
            !SuperSearchApp.repo.preferences.value.firstScreenNoKeyboard
        ) {
            showImeImmediately()
        }
    }

    override fun onPause() {
        super.onPause()
        if (pendingAutoCloseAfterLaunch && pendingAutoClosePausedAtElapsedMs == 0L) {
            pendingAutoClosePausedAtElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    override fun onStop() {
        super.onStop()
        isEngineSwitcherVisible = false
        loggedImeForCurrentWake = true
        backGestureProgress = 0f
        backSwipeEdge = 0
        dismissTransientTrigger++
        if (pendingAutoCloseAfterLaunch) {
            val hasSameTaskChild = isOwnTaskHostingChildActivity()
            viewModel.onOverlayHidden(clearQueryIfConfigured = true)
            SuperSearchApp.repo.trimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
            if (hasSameTaskChild) {
                // Never call moveTaskToBack while a same-task Custom Tab or system prompt is on top of our task!
                pendingAutoCloseAfterLaunch = false
                pendingAutoCloseIsTrampoline = false
                pendingAutoClosePausedAtElapsedMs = 0L
                pendingSameTaskChildReturnDismiss = true
                Log.i(SuperSearchRepository.PERF_TAG, "AutoClose deferred in onStop: same-task child activity active")
            } else {
                val gen = autoCloseGeneration
                window.decorView.postDelayed(
                    {
                        if (gen == autoCloseGeneration &&
                            OutgoingLaunchAutoClosePolicy.shouldMoveTaskToBackAfterStop(
                                pendingAutoClose = pendingAutoCloseAfterLaunch,
                                isAtLeastStarted = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
                                ownTaskHasChildActivity = isOwnTaskHostingChildActivity(),
                            )
                        ) {
                            cancelPendingAutoClose()
                            val moved = moveTaskToBack(true)
                            Log.i(SuperSearchRepository.PERF_TAG, "AutoClose post-stop moveTaskToBack moved=$moved")
                        }
                    },
                    OutgoingLaunchAutoClosePolicy.POST_STOP_MOVE_TO_BACK_DELAY_MS
                )
            }
        } else {
            viewModel.onOverlayHidden(clearQueryIfConfigured = false)
            SuperSearchApp.repo.trimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
        }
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
                if (!isEngineSwitcherVisible && !SuperSearchApp.repo.preferences.value.firstScreenNoKeyboard) {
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
                val imeExactMs = (SystemClock.elapsedRealtimeNanos() - wakeStartElapsedNs) / 1_000_000.0
                Log.i(
                    SuperSearchRepository.PERF_TAG,
                    String.format(Locale.US, "SearchActivity IME visible delta=%d ms (%.2f ms)", imeDeltaMs, imeExactMs)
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

    private fun applyBenchmarkOverridesFromIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.hasExtra(OverlayMotionConfig.EXTRA_BENCH_CRISP_SPRING)) {
            OverlayMotionConfig.useCrispGraphicsLayerSpring =
                intent.getBooleanExtra(OverlayMotionConfig.EXTRA_BENCH_CRISP_SPRING, true)
        }
        if (intent.hasExtra(OverlayMotionConfig.EXTRA_BENCH_SEGMENTED_LIST)) {
            OverlayMotionConfig.useSegmentedSuggestionContainer =
                intent.getBooleanExtra(OverlayMotionConfig.EXTRA_BENCH_SEGMENTED_LIST, true)
        }
    }

    private fun shouldSuppressSystemWindowTransition(): Boolean {
        return SuperSearchApp.repo.preferences.value.disableOpenExitAnimation ||
            OverlayMotionConfig.useCrispGraphicsLayerSpring
    }

    private fun applyTransitionPreference() {
        if (shouldSuppressSystemWindowTransition()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
                overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            }
        }
    }

    private fun cancelPendingAutoClose() {
        pendingAutoCloseAfterLaunch = false
        pendingAutoCloseIsTrampoline = false
        pendingAutoClosePausedAtElapsedMs = 0L
        pendingSameTaskChildReturnDismiss = false
        autoCloseGeneration++
    }

    /**
     * Checks whether Android / OEM ROM (e.g. HyperOS `ConfirmStartActivity` WakePath prompt,
     * `ResolverActivity`, or a same-task `CustomTabActivity`) pushed a child Activity onto
     * `SearchActivity`'s own task. Calling `moveTaskToBack(true)` while a child Activity is on top
     * of our task would immediately bury that prompt or Custom Tab behind the home launcher.
     */
    private fun isOwnTaskHostingChildActivity(): Boolean {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        val myTaskId = taskId
        return runCatching {
            am.appTasks.any { appTask ->
                val info = appTask.taskInfo
                val id = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    info.taskId
                } else {
                    @Suppress("DEPRECATION")
                    info.id
                }
                if (id != myTaskId) {
                    false
                } else {
                    val top = info.topActivity
                    info.numActivities > 1 || (top != null && top != componentName)
                }
            }
        }.getOrDefault(false)
    }

    /**
     * Defers `moveTaskToBack(true)` until the newly launched external browser/app has cleanly
     * transitioned to the foreground (`onStop`), preventing same-frame `moveTaskToBack` races that
     * abort HyperOS WakePath `ConfirmStartActivity` prompts or bury Custom Tabs.
     */
    private fun scheduleAutoCloseAfterExternalLaunch(isTrampoline: Boolean) {
        isEngineSwitcherVisible = false
        pendingImmediateImeOnFocus = false
        hideImeImmediately()
        backGestureProgress = 0f
        backSwipeEdge = 0
        dismissTransientTrigger++
        pendingAutoCloseAfterLaunch = true
        pendingAutoCloseIsTrampoline = isTrampoline
        pendingAutoClosePausedAtElapsedMs = 0L
        pendingSameTaskChildReturnDismiss = false
        val gen = ++autoCloseGeneration
        window.decorView.postDelayed(
            {
                if (gen == autoCloseGeneration &&
                    OutgoingLaunchAutoClosePolicy.shouldFallbackDismissStillResumed(
                        pendingAutoClose = pendingAutoCloseAfterLaunch,
                        isResumed = lifecycle.currentState == Lifecycle.State.RESUMED,
                        hasWindowFocus = hasWindowFocus(),
                        ownTaskHasChildActivity = isOwnTaskHostingChildActivity(),
                    )
                ) {
                    Log.i(SuperSearchRepository.PERF_TAG, "AutoClose fallback dismiss for NoDisplay launch")
                    dismissOverlay()
                }
            },
            OutgoingLaunchAutoClosePolicy.NO_DISPLAY_FALLBACK_DISMISS_DELAY_MS
        )
    }

    /**
     * Moves the singleTask search overlay task to the background instead of calling `finish()`,
     * eliminating Android's `<0.8s` empty-process reaping of `excludeFromRecents="true"` tasks.
     */
    private fun dismissOverlay() {
        cancelPendingAutoClose()
        isEngineSwitcherVisible = false
        hideImeImmediately()
        backGestureProgress = 0f
        backSwipeEdge = 0
        dismissTransientTrigger++
        viewModel.onOverlayHidden(clearQueryIfConfigured = true)
        SuperSearchApp.repo.trimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
        val moved = moveTaskToBack(true)
        if (!moved) {
            finish()
        }
        if (shouldSuppressSystemWindowTransition()) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            }
        }
    }

    private fun dismissForScreenCapture() {
        cancelPendingAutoClose()
        hideImeImmediately()
        backGestureProgress = 0f
        backSwipeEdge = 0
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

    private fun shouldOpenEngineSwitcher(intent: Intent?): Boolean {
        if (intent == null) return false
        return intent.action == ACTION_WIDGET_ENGINE_SWITCH ||
            intent.getBooleanExtra(EXTRA_OPEN_ENGINE_SWITCHER, false)
    }

    companion object {
        const val ACTION_WIDGET_SEARCH = "com.sunami.supersearch.ACTION_WIDGET_SEARCH"
        const val ACTION_WIDGET_ENGINE_SWITCH = "com.sunami.supersearch.ACTION_WIDGET_ENGINE_SWITCH"
        const val ACTION_TILE_SEARCH = "com.sunami.supersearch.ACTION_TILE_SEARCH"
        const val ACTION_QUERY_PREFILL = "com.sunami.supersearch.ACTION_QUERY_PREFILL"
        const val EXTRA_QUERY_TEXT = "extra_query_text"
        const val EXTRA_OPEN_ENGINE_SWITCHER = "extra_open_engine_switcher"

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

internal object OutgoingLaunchAutoClosePolicy {
    const val POST_STOP_MOVE_TO_BACK_DELAY_MS = 120L
    const val NO_DISPLAY_FALLBACK_DISMISS_DELAY_MS = 650L
    const val USER_DIALOG_CANCEL_MIN_PAUSE_MS = 180L

    fun shouldMoveTaskToBackAfterStop(
        pendingAutoClose: Boolean,
        isAtLeastStarted: Boolean,
        ownTaskHasChildActivity: Boolean,
    ): Boolean {
        return pendingAutoClose && !isAtLeastStarted && !ownTaskHasChildActivity
    }

    fun shouldCancelPendingAutoCloseOnResume(
        pendingAutoClose: Boolean,
        isTrampolineLaunch: Boolean,
        pausedDurationMs: Long,
        ownTaskHasChildActivity: Boolean,
    ): Boolean {
        if (!pendingAutoClose || ownTaskHasChildActivity) return false
        if (isTrampolineLaunch) return false
        return pausedDurationMs >= USER_DIALOG_CANCEL_MIN_PAUSE_MS
    }

    fun shouldFallbackDismissStillResumed(
        pendingAutoClose: Boolean,
        isResumed: Boolean,
        hasWindowFocus: Boolean,
        ownTaskHasChildActivity: Boolean,
    ): Boolean {
        return pendingAutoClose && isResumed && hasWindowFocus && !ownTaskHasChildActivity
    }
}
