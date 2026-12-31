package com.sunami.supersearch.ui.search

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunami.supersearch.R
import com.sunami.supersearch.SuperSearchApp
import com.sunami.supersearch.i18n.AppStrings
import com.sunami.supersearch.i18n.LocalAppLanguage
import com.sunami.supersearch.i18n.LocalAppStrings
import com.sunami.supersearch.i18n.withConfiguredAppLocale
import com.sunami.supersearch.model.AppPreferences
import com.sunami.supersearch.model.InstalledAppEntry
import com.sunami.supersearch.model.IntentRouteDecision
import com.sunami.supersearch.model.PinItem
import com.sunami.supersearch.model.PinKind
import com.sunami.supersearch.model.RouteTargetKind
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.model.SearchSuggestion
import com.sunami.supersearch.router.HybridIntentRouter
import com.sunami.supersearch.router.SmartRouteUiState
import com.sunami.supersearch.ui.settings.TactileKeycapBadge
import com.sunami.supersearch.ui.settings.parseProviderTagTokens
import com.sunami.supersearch.ui.theme.AppIcons
import com.sunami.supersearch.util.InlineFactVisualizer
import com.sunami.supersearch.util.LauncherHelper
import com.sunami.supersearch.util.SearchUrlTemplateExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface OverlayListItem {
    val key: String
    val isSegmentedTextRow: Boolean

    data class FactHeroEntry(
        val fact: InlineFactVisualizer.InlineFactVisual,
    ) : OverlayListItem {
        override val key: String = fact.key
        override val isSegmentedTextRow: Boolean = false
    }

    data class SuggestionEntry(
        val suggestion: SearchSuggestion,
        override val isSegmentedTextRow: Boolean,
    ) : OverlayListItem {
        override val key: String = suggestion.key
    }
}

private data class PositionedOverlayItem(
    val entry: OverlayListItem,
    val topGap: Dp,
    val shape: RoundedCornerShape,
    val isElevatedHero: Boolean,
)

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalFoundationApi::class,
    ExperimentalLayoutApi::class
)
@Composable
fun SearchOverlayScreen(
    viewModel: SearchViewModel,
    focusTrigger: Int,
    selectAllTrigger: Int = 0,
    dismissTransientTrigger: Int = 0,
    openEngineSwitcherTrigger: Int = 0,
    wakeTrigger: Int = 1,
    predictiveBackProgress: Float = 0f,
    predictiveBackEdge: Int = 0,
    onPredictiveBackProgress: (Float, Int) -> Unit = { _, _ -> },
    onEngineSwitcherVisibilityChanged: (Boolean) -> Unit = {},
    enableCrispEntranceMotion: Boolean = OverlayMotionConfig.useCrispGraphicsLayerSpring,
    useSegmentedSuggestions: Boolean = OverlayMotionConfig.useSegmentedSuggestionContainer,
    onRequestShowIme: () -> Unit = {},
    onRequestHideIme: () -> Unit = {},
    onDismiss: () -> Unit,
    onDismissAfterLaunch: () -> Unit = onDismiss,
    onDismissDeferredForTrampoline: () -> Unit = onDismissAfterLaunch,
    onOpenSettings: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenScreenSearch: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val coroutineScope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val activeLanguage = LocalAppLanguage.current

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val activeProvider by viewModel.activeProvider.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val pins by viewModel.pins.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val clipboardText by viewModel.clipboardText.collectAsStateWithLifecycle()
    val clipboardDismissed by viewModel.clipboardDismissed.collectAsStateWithLifecycle()
    val noSuggestionMode by viewModel.noSuggestionMode.collectAsStateWithLifecycle()
    val smartRouteState by viewModel.smartRouteState.collectAsStateWithLifecycle()
    val clipboardSmartRoute by viewModel.clipboardSmartRoute.collectAsStateWithLifecycle()
    val vmInlineFact by viewModel.inlineFactVisual.collectAsStateWithLifecycle()

    val systemDark = isSystemInDarkTheme()
    val isDarkTheme = when (prefs.darkThemeMode) {
        1 -> false
        2 -> true
        else -> systemDark
    }

    var tfValue by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    LaunchedEffect(query) {
        if (tfValue.text != query) {
            tfValue = TextFieldValue(query, TextRange(query.length))
        }
    }

    LaunchedEffect(selectAllTrigger) {
        if (selectAllTrigger > 0 && tfValue.text.isNotEmpty()) {
            tfValue = tfValue.copy(selection = TextRange(0, tfValue.text.length))
        }
    }

    val focusRequester = remember { FocusRequester() }
    var showEngineSheet by remember { mutableStateOf(openEngineSwitcherTrigger > 0) }
    var editingProvider by remember { mutableStateOf<SearchProviderEntity?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var selectedAppMenuTarget by remember { mutableStateOf<InstalledAppEntry?>(null) }

    fun setEngineSheetOpen(open: Boolean, restoreInputFocus: Boolean = false) {
        showEngineSheet = open
        onEngineSwitcherVisibilityChanged(open)
        if (open) {
            showOverflowMenu = false
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            onRequestHideIme()
        } else if (restoreInputFocus && !prefs.firstScreenNoKeyboard) {
            runCatching { focusRequester.requestFocus() }
            onRequestShowIme()
            keyboardController?.show()
        }
    }

    LaunchedEffect(openEngineSwitcherTrigger) {
        if (openEngineSwitcherTrigger > 0) {
            setEngineSheetOpen(true)
        }
    }

    // 0 ms Frame 1 input focus & immediate IME dispatch (never delayed by motion; paused when engine switcher is open)
    LaunchedEffect(focusTrigger, prefs.firstScreenNoKeyboard) {
        if (!showEngineSheet && !prefs.firstScreenNoKeyboard) {
            runCatching { focusRequester.requestFocus() }
            onRequestShowIme()
            keyboardController?.show()
        }
    }

    // RenderThread-only 100 ms critically-damped entrance settle (no bounce, zero layout recomposition)
    val entranceAnim = remember { Animatable(if (enableCrispEntranceMotion) 0f else 1f) }
    LaunchedEffect(wakeTrigger, enableCrispEntranceMotion) {
        if (enableCrispEntranceMotion) {
            entranceAnim.snapTo(0f)
            entranceAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = OverlayMotionConfig.ENTRANCE_SPRING_STIFFNESS,
                    visibilityThreshold = 0.004f,
                )
            )
        } else {
            entranceAnim.snapTo(1f)
        }
    }

    BackHandler(enabled = showEngineSheet) {
        setEngineSheetOpen(false, restoreInputFocus = false)
    }

    // Android 14-17 Predictive Back driving graphicsLayer (1.0f -> 0.92f scale)
    PredictiveBackHandler(
        enabled = !showEngineSheet && editingProvider == null && selectedAppMenuTarget == null
    ) { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                onPredictiveBackProgress(backEvent.progress.coerceIn(0f, 1f), backEvent.swipeEdge)
            }
            onPredictiveBackProgress(0f, 0)
            keyboardController?.hide()
            onDismiss()
        } catch (_: CancellationException) {
            val startP = predictiveBackProgress
            if (startP > 0f) {
                animate(
                    initialValue = startP,
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 1800f,
                    )
                ) { value, _ ->
                    onPredictiveBackProgress(value, predictiveBackEdge)
                }
            }
            onPredictiveBackProgress(0f, 0)
        }
    }

    // Dual-threshold pull-down gesture state (>68dp toggles Pure Mode, >145dp dismisses overlay)
    val listState = rememberLazyListState()
    var isDraggingPull by remember { mutableStateOf(false) }
    var activeDragPx by remember { mutableFloatStateOf(0f) }
    val snapbackAnim = remember { Animatable(0f) }
    var lastHapticStage by remember { mutableStateOf(PullThresholdStage.IDLE) }

    LaunchedEffect(dismissTransientTrigger) {
        if (dismissTransientTrigger > 0) {
            setEngineSheetOpen(false, restoreInputFocus = false)
            editingProvider = null
            showOverflowMenu = false
            selectedAppMenuTarget = null
            isDraggingPull = false
            activeDragPx = 0f
            lastHapticStage = PullThresholdStage.IDLE
            onPredictiveBackProgress(0f, 0)
            snapbackAnim.snapTo(0f)
        }
    }

    val toggleThresholdPx = with(density) { 68.dp.toPx() }
    val dismissThresholdPx = with(density) { 145.dp.toPx() }

    val nestedScrollConnection = remember(listState, toggleThresholdPx, dismissThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val curOffset = if (isDraggingPull) activeDragPx else snapbackAnim.value
                if (curOffset > 0f && available.y < 0f) {
                    isDraggingPull = true
                    val consumed = maxOf(available.y, -curOffset)
                    val nextOffset = (curOffset + consumed).coerceAtLeast(0f)
                    activeDragPx = nextOffset
                    val stage = PullThresholdLogic.classifyStage(nextOffset, toggleThresholdPx, dismissThresholdPx)
                    PullThresholdLogic.performStageTransitionHaptic(view, lastHapticStage, stage)
                    lastHapticStage = stage
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f &&
                    listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                ) {
                    val base = if (isDraggingPull) activeDragPx else snapbackAnim.value
                    isDraggingPull = true
                    val nextOffset = (base + available.y * 0.55f).coerceAtMost(dismissThresholdPx * 1.6f)
                    activeDragPx = nextOffset
                    val stage = PullThresholdLogic.classifyStage(nextOffset, toggleThresholdPx, dismissThresholdPx)
                    PullThresholdLogic.performStageTransitionHaptic(view, lastHapticStage, stage)
                    lastHapticStage = stage
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val releaseOffset = if (isDraggingPull) activeDragPx else snapbackAnim.value
                lastHapticStage = PullThresholdStage.IDLE
                if (releaseOffset <= 0f) {
                    isDraggingPull = false
                    activeDragPx = 0f
                    return Velocity.Zero
                }
                if (releaseOffset >= dismissThresholdPx) {
                    isDraggingPull = false
                    activeDragPx = 0f
                    snapbackAnim.snapTo(0f)
                    keyboardController?.hide()
                    onDismiss()
                    return Velocity(0f, available.y)
                }
                if (releaseOffset >= toggleThresholdPx) {
                    viewModel.toggleNoSuggestionMode()
                }
                snapbackAnim.snapTo(releaseOffset)
                isDraggingPull = false
                activeDragPx = 0f
                coroutineScope.launch {
                    snapbackAnim.animateTo(
                        targetValue = 0f,
                        initialVelocity = available.y * 0.55f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = OverlayMotionConfig.SNAPBACK_SPRING_STIFFNESS,
                        )
                    )
                }
                return Velocity(0f, available.y)
            }
        }
    }

    val currentPullPx = if (isDraggingPull) activeDragPx else snapbackAnim.value

    // Live inline `{tag} ` micro-pill + `-{filter}` highlight & left engine badge target
    val liveInlineSyntax = remember(tfValue.text, providers, prefs.enableQuickTagSearch) {
        viewModel.resolveLiveInlineSyntax(tfValue.text)
    }
    val effectiveBarProvider = liveInlineSyntax?.targetProvider ?: activeProvider
    val syntaxAccentColor = remember(liveInlineSyntax, activeProvider, isDarkTheme) {
        resolveProviderBrandAccent(liveInlineSyntax?.targetProvider ?: activeProvider, isDarkTheme)
    }

    var inputTextLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var inputFieldWidthPx by remember { mutableFloatStateOf(0f) }
    val isInputOverflowingHorizontally = inputTextLayout?.let {
        it.lineCount > 0 && it.getLineRight(0) > inputFieldWidthPx + 4f
    } == true

    val inlineVisualTransformation = remember(
        liveInlineSyntax,
        syntaxAccentColor,
        isInputOverflowingHorizontally,
    ) {
        InlineSyntaxVisualTransformation(
            match = liveInlineSyntax,
            accentColor = syntaxAccentColor,
            overflowFallbackBg = isInputOverflowingHorizontally,
        )
    }

    // Zero-frame synchronous `< 0.4 ms` Inline Micro-Visualization Hero Card detection
    val activeInlineFact = remember(tfValue.text, noSuggestionMode, vmInlineFact, query, activeLanguage) {
        if (noSuggestionMode || tfValue.text.isBlank()) {
            null
        } else if (tfValue.text == query && vmInlineFact != null) {
            vmInlineFact
        } else {
            InlineFactVisualizer.detect(tfValue.text, language = activeLanguage)
        }
    }

    val completionMatchQuery = remember(tfValue.text, liveInlineSyntax) {
        liveInlineSyntax?.effectiveCompletionQuery?.takeIf { it.isNotEmpty() } ?: tfValue.text.trim()
    }

    var lastEnterSubmitElapsedMs by remember { mutableLongStateOf(0L) }

    fun finishIfAutoClose(succeeded: Boolean = true) {
        if (succeeded && prefs.autoCloseAfterSearch) {
            keyboardController?.hide()
            onDismissAfterLaunch()
        }
    }

    fun launchAppAndAutoClose(targetApp: InstalledAppEntry) {
        when (LauncherHelper.launchAppDetailed(context, targetApp, prefs.freezerMode)) {
            LauncherHelper.AppLaunchPath.DIRECT -> finishIfAutoClose(true)
            LauncherHelper.AppLaunchPath.FREEZER_TRAMPOLINE -> {
                if (prefs.autoCloseAfterSearch) {
                    keyboardController?.hide()
                    onDismissDeferredForTrampoline()
                }
            }
            LauncherHelper.AppLaunchPath.FAILED -> Unit
        }
    }

    fun executeSuggestion(sug: SearchSuggestion) {
        when (sug) {
            is SearchSuggestion.ClipboardSuggestion -> {
                viewModel.recordHistory(sug.text)
                val ok = if (sug.isUrl) {
                    LauncherHelper.openUri(context, LauncherHelper.detectUrlOrNull(sug.text) ?: sug.text, prefs)
                } else {
                    LauncherHelper.performSearch(context, activeProvider, sug.text, prefs)
                }
                finishIfAutoClose(ok)
            }
            is SearchSuggestion.UrlSuggestion -> {
                viewModel.recordHistory(sug.rawInput)
                val ok = LauncherHelper.openUri(context, sug.normalizedUrl, prefs)
                finishIfAutoClose(ok)
            }
            is SearchSuggestion.QuickTagSuggestion -> {
                viewModel.recordHistory("${sug.matchedTag} ${sug.keyword}")
                val ok = LauncherHelper.performSearch(
                    context = context,
                    provider = sug.provider,
                    query = sug.keyword,
                    prefs = prefs,
                    forceEngineEvenIfUrl = true
                )
                finishIfAutoClose(ok)
            }
            is SearchSuggestion.ProviderSwitchGroup -> {
                val first = sug.providers.firstOrNull() ?: return
                viewModel.recordHistory(sug.keyword)
                val ok = LauncherHelper.performSearch(
                    context = context,
                    provider = first,
                    query = sug.keyword,
                    prefs = prefs,
                    forceEngineEvenIfUrl = true
                )
                finishIfAutoClose(ok)
            }
            is SearchSuggestion.MathSuggestion -> {
                copyToClipboard(context, sug.formattedResult, strings)
            }
            is SearchSuggestion.TranslationSuggestion -> {
                val transEngine = SuperSearchApp.repo.getTranslationProvider()
                val ok = LauncherHelper.performSearch(
                    context = context,
                    provider = transEngine,
                    query = sug.sourceText,
                    prefs = prefs,
                    forceEngineEvenIfUrl = true
                )
                finishIfAutoClose(ok)
            }
            is SearchSuggestion.AppResultsGroup -> {
                val firstApp = sug.apps.firstOrNull() ?: return
                launchAppAndAutoClose(firstApp)
            }
            is SearchSuggestion.HistorySuggestion -> {
                viewModel.recordHistory(sug.item.text)
                val ok = LauncherHelper.performSearch(context, activeProvider, sug.item.text, prefs)
                finishIfAutoClose(ok)
            }
            is SearchSuggestion.NetAutocompleteSuggestion -> {
                viewModel.recordHistory(sug.suggestionText)
                val ok = LauncherHelper.performSearch(context, activeProvider, sug.suggestionText, prefs)
                finishIfAutoClose(ok)
            }
        }
    }

    fun executeRouteDecision(decision: IntentRouteDecision) {
        when (decision.targetKind) {
            RouteTargetKind.PROVIDER -> {
                val targetProvider = decision.provider
                    ?: providers.firstOrNull { "prov:${it.id}" == decision.targetId }
                    ?: activeProvider
                viewModel.recordHistory(decision.effectiveQuery)
                val ok = LauncherHelper.performSearch(
                    context = context,
                    provider = targetProvider,
                    query = decision.effectiveQuery,
                    prefs = prefs,
                    forceEngineEvenIfUrl = true,
                )
                finishIfAutoClose(ok)
            }
            RouteTargetKind.APP -> {
                val targetApp = decision.app
                    ?: installedApps.firstOrNull { "app:${it.packageName}" == decision.targetId }
                    ?: return
                launchAppAndAutoClose(targetApp)
            }
            RouteTargetKind.DIRECT_URL -> {
                viewModel.recordHistory(decision.effectiveQuery)
                val ok = LauncherHelper.openUri(context, decision.effectiveQuery, prefs)
                finishIfAutoClose(ok)
            }
            RouteTargetKind.INSTANT_FACT -> {
                val fact = decision.instantFactAnswer ?: decision.displaySubtitle
                copyToClipboard(context, fact, strings)
            }
        }
    }

    fun executeEnterAction(overrideRawText: String? = null) {
        val raw = overrideRawText ?: tfValue.text
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return

        val nowElapsed = SystemClock.elapsedRealtime()
        if (nowElapsed - lastEnterSubmitElapsedMs < ENTER_ACTION_DEBOUNCE_MS) return
        lastEnterSubmitElapsedMs = nowElapsed

        if (tfValue.composition != null) {
            tfValue = tfValue.copy(composition = null)
        }

        // 1. Direct URL always opens directly
        LauncherHelper.detectUrlOrNull(trimmed)?.let { directUrl ->
            viewModel.recordHistory(trimmed)
            val ok = LauncherHelper.openUri(context, directUrl, prefs)
            finishIfAutoClose(ok)
            return
        }

        // 2. Explicit `{tag} {keyword}` or `{keyword}-{engine}` (with synchronous fallback if suggestions flow hasn't emitted yet)
        val topSug = suggestions.firstOrNull()
        if (topSug is SearchSuggestion.QuickTagSuggestion ||
            topSug is SearchSuggestion.ProviderSwitchGroup
        ) {
            executeSuggestion(topSug)
            return
        }
        val syncInline = viewModel.resolveLiveInlineSyntax(raw)
        if (syncInline != null &&
            syncInline.targetProvider != null &&
            syncInline.effectiveCompletionQuery.isNotBlank()
        ) {
            val historyEntry = when (syncInline.kind) {
                InlineSyntaxKind.PREFIX_QUICK_TAG -> trimmed
                InlineSyntaxKind.SUFFIX_PROVIDER_FILTER -> syncInline.effectiveCompletionQuery
            }
            viewModel.recordHistory(historyEntry)
            val ok = LauncherHelper.performSearch(
                context = context,
                provider = syncInline.targetProvider,
                query = syncInline.effectiveCompletionQuery,
                prefs = prefs,
                forceEngineEvenIfUrl = true,
            )
            finishIfAutoClose(ok)
            return
        }
        if (prefs.enterActivatesFirstSuggestion) {
            if (activeInlineFact != null) {
                copyToClipboard(context, activeInlineFact.primaryCopyText, strings)
                return
            }
            if (topSug != null) {
                executeSuggestion(topSug)
                return
            }
        }

        // 3. Default search engine
        viewModel.recordHistory(trimmed)
        val ok = LauncherHelper.performSearch(context, activeProvider, trimmed, prefs)
        finishIfAutoClose(ok)
    }

    val outerRadius = prefs.cardCornerRadiusDp.dp
    val cardShape = RoundedCornerShape(outerRadius)

    // Expressive Segmented Suggestion Hierarchy: distinct elevated top Hero cards + unified M3 segmented rows
    val positionedSuggestionItems = remember(
        suggestions,
        activeInlineFact,
        outerRadius,
        useSegmentedSuggestions,
    ) {
        buildPositionedOverlayItems(
            suggestions = suggestions,
            inlineFact = activeInlineFact,
            outerRadius = outerRadius,
            useSegmentedContainer = useSegmentedSuggestions,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val pullFade = 1f - (currentPullPx / (dismissThresholdPx * 1.25f)).coerceIn(0f, 1f)
                val backFade = 1f - 0.65f * predictiveBackProgress.coerceIn(0f, 1f)
                val enterFade = if (enableCrispEntranceMotion) {
                    0.36f + 0.64f * entranceAnim.value.coerceIn(0f, 1f)
                } else {
                    1f
                }
                val alpha = (0.46f * pullFade * backFade * enterFade).coerceIn(0f, 0.65f)
                drawRect(Color.Black.copy(alpha = alpha))
            }
            .pointerInput(Unit) {
                detectTapGestures {
                    keyboardController?.hide()
                    onDismiss()
                }
            }
    ) {
        // Zero-CLS Floating Dual-Threshold Pull-Down Gauge above Search Bar
        if (currentPullPx > 2f) {
            PullThresholdGauge(
                dragOffsetPx = currentPullPx,
                toggleThresholdPx = toggleThresholdPx,
                dismissThresholdPx = dismissThresholdPx,
                isPureModeActive = noSuggestionMode,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 6.dp)
                    .graphicsLayer {
                        val reveal = ((currentPullPx - 2f) / (toggleThresholdPx * 0.45f)).coerceIn(0f, 1f)
                        alpha = reveal
                        val maxDrop = (currentPullPx * 0.36f - 10.dp.toPx()).coerceAtLeast(0f)
                        translationY = maxDrop.coerceAtMost(26.dp.toPx())
                        val scale = 0.92f + 0.08f * reveal
                        scaleX = scale
                        scaleY = scale
                    }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .graphicsLayer {
                    val enterP = entranceAnim.value.coerceIn(0f, 1f)
                    val enterSettlePx = (1f - enterP) * OverlayMotionConfig.ENTRANCE_SETTLE_OFFSET_DP.dp.toPx()
                    val backP = predictiveBackProgress.coerceIn(0f, 1f)
                    val backScale = 1f - (1f - OverlayMotionConfig.PREDICTIVE_BACK_MIN_SCALE) * backP
                    val edgeDir = if (predictiveBackEdge == BackEventCompat.EDGE_LEFT) 1f else -1f

                    scaleX = backScale
                    scaleY = backScale
                    translationX = edgeDir * backP * 10.dp.toPx()
                    translationY = enterSettlePx + currentPullPx + (backP * 12.dp.toPx())
                    alpha = ((0.76f + 0.24f * enterP) * (1f - 0.20f * backP)).coerceIn(0f, 1f)
                }
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            // Top Floating Search Bar Card
            Surface(
                shape = cardShape,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {} // Consume taps so tapping search card never triggers backdrop dismiss
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Engine Switcher Icon (100 ms crisp scale+fade morph to matched inline syntax engine)
                    val hasInlineMatchedProvider = liveInlineSyntax?.targetProvider != null
                    IconButton(
                        onClick = {
                            performTickHaptic(view)
                            val closing = showEngineSheet
                            setEngineSheetOpen(!closing, restoreInputFocus = closing)
                        }
                    ) {
                        AnimatedContent(
                            targetState = effectiveBarProvider to hasInlineMatchedProvider,
                            contentKey = { (prov, forcedByTag) ->
                                "${prov.id}_${prov.type}_${prov.name}_$forcedByTag"
                            },
                            transitionSpec = {
                                (fadeIn(tween(durationMillis = 100)) + scaleIn(
                                    initialScale = 0.78f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = 1800f,
                                    )
                                )).togetherWith(
                                    fadeOut(tween(durationMillis = 80)) + scaleOut(
                                        targetScale = 0.78f,
                                        animationSpec = tween(durationMillis = 80)
                                    )
                                )
                            },
                            label = "leftEngineBadgeMorph",
                        ) { (displayProv, forcedByTag) ->
                            EngineIconBadge(
                                provider = displayProv,
                                autoEngineIcon = if (forcedByTag) true else prefs.autoEngineIcon,
                            )
                        }
                    }

                    // Search Input with Live `{tag} ` Filled Micro-Pill & `-{filter}` Highlight
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (tfValue.text.isEmpty() && !prefs.hideSearchHint) {
                            Text(
                                text = strings.formatSearchWithEngine(activeProvider.name),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                        BasicTextField(
                            value = tfValue,
                            onValueChange = { nextVal ->
                                val sanitized = sanitizeSingleLineSearchInput(
                                    previousText = tfValue.text,
                                    incoming = nextVal,
                                )
                                tfValue = sanitized.sanitizedValue
                                viewModel.onQueryChanged(sanitized.sanitizedValue.text)
                                if (sanitized.triggeredEnterAction) {
                                    executeEnterAction(overrideRawText = sanitized.sanitizedValue.text)
                                }
                            },
                            onTextLayout = { layoutResult ->
                                inputTextLayout = layoutResult
                            },
                            visualTransformation = inlineVisualTransformation,
                            singleLine = true,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 17.sp
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { executeEnterAction() },
                                onGo = { executeEnterAction() },
                                onDone = { executeEnterAction() },
                                onSend = { executeEnterAction() },
                                onNext = { executeEnterAction() },
                                onPrevious = { executeEnterAction() },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .onSizeChanged { inputFieldWidthPx = it.width.toFloat() }
                                .drawInlineSyntaxPills(
                                    match = liveInlineSyntax,
                                    textLayoutResult = inputTextLayout,
                                    accentColor = syntaxAccentColor,
                                    isDark = isDarkTheme,
                                )
                                .onPreviewKeyEvent { keyEvent ->
                                    if (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter) {
                                        if (keyEvent.type == KeyEventType.KeyDown) {
                                            executeEnterAction()
                                        }
                                        true
                                    } else {
                                        false
                                    }
                                }
                                .focusRequester(focusRequester)
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused && showEngineSheet) {
                                        showEngineSheet = false
                                        onEngineSwitcherVisibilityChanged(false)
                                    }
                                }
                        )
                    }

                    // Right Action Buttons
                    val hasInput = tfValue.text.isNotEmpty()
                    val hasNonBlankInput = tfValue.text.isNotBlank()
                    val isCurrentQueryPinned = remember(pins, tfValue.text) {
                        val trimmedInput = tfValue.text.trim()
                        trimmedInput.isNotEmpty() && pins.any {
                            it.kind == PinKind.TEXT && it.value == trimmedInput
                        }
                    }
                    if (hasInput) {
                        if (hasNonBlankInput) {
                            TactilePinActionButton(
                                isAlreadyPinned = isCurrentQueryPinned,
                                onPinCurrentQuery = { viewModel.pinCurrentQuery() },
                                modifier = Modifier.size(38.dp),
                            )
                        }
                        val clearRotation by animateFloatAsState(
                            targetValue = if (hasInput) 90f else 0f,
                            label = "clearRot"
                        )
                        IconButton(
                            onClick = {
                                tfValue = TextFieldValue("", TextRange.Zero)
                                viewModel.onQueryChanged("")
                            },
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.Clear,
                                contentDescription = strings.actionClear,
                                modifier = Modifier.rotate(clearRotation)
                            )
                        }
                        if (hasNonBlankInput) {
                            IconButton(
                                onClick = {
                                    performTickHaptic(view)
                                    executeEnterAction()
                                },
                                modifier = Modifier.size(42.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Search,
                                        contentDescription = strings.actionSearch,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        if (prefs.showScreenSearchButton) {
                            IconButton(onClick = onOpenScreenSearch) {
                                Icon(
                                    imageVector = AppIcons.DocumentScanner,
                                    contentDescription = strings.cdScreenSearch,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (prefs.showQrButton) {
                            IconButton(onClick = onOpenQrScanner) {
                                Icon(
                                    imageVector = AppIcons.QrCodeScanner,
                                    contentDescription = strings.cdQrScanner,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(
                                    imageVector = AppIcons.MoreVert,
                                    contentDescription = strings.cdMoreAndSettings,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(strings.menuSwitchEngine) },
                                    leadingIcon = { Icon(AppIcons.Search, null) },
                                    onClick = {
                                        performTickHaptic(view)
                                        setEngineSheetOpen(true)
                                    }
                                )
                                if (prefs.dismissedPlayableRecipes) {
                                    DropdownMenuItem(
                                        text = { Text(strings.menuShowPlayableRecipes) },
                                        leadingIcon = { Icon(AppIcons.AutoAwesome, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            performTickHaptic(view)
                                            SuperSearchApp.repo.updatePreferences {
                                                it.copy(dismissedPlayableRecipes = false)
                                            }
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(strings.menuScreenSearchOcr) },
                                    leadingIcon = { Icon(AppIcons.DocumentScanner, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenScreenSearch()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.menuQrAndImage) },
                                    leadingIcon = { Icon(AppIcons.QrCodeScanner, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenQrScanner()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.menuSettingsAndBackup) },
                                    leadingIcon = { Icon(AppIcons.Settings, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenSettings()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // No-suggestion mode badge
            AnimatedVisibility(
                visible = noSuggestionMode,
                enter = fadeIn(tween(100)),
                exit = fadeOut(tween(80)),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .padding(top = 8.dp, start = 4.dp)
                        .clickable { viewModel.toggleNoSuggestionMode() }
                ) {
                    Text(
                        text = strings.pureModeBadge,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Dedicated Non-Preemptive Fixed-Height (40.dp) Smart-Route Slot (only rendered on ActiveRoute)
            if (smartRouteState is SmartRouteUiState.ActiveRoute && !noSuggestionMode) {
                Spacer(modifier = Modifier.height(6.dp))
                NonPreemptiveSmartRouteStrip(
                    state = smartRouteState as SmartRouteUiState.ActiveRoute,
                    onExecuteRoute = { executeRouteDecision(it) },
                )
                Spacer(modifier = Modifier.height(6.dp))
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Suggestions & First-Screen Pins Area (Empty space below items passes taps through to dismiss!)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .nestedScroll(nestedScrollConnection),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (tfValue.text.isEmpty() && !noSuggestionMode) {
                    // 1. Optional foreground clipboard quick chip (clean Option A empty state)
                    val clip = clipboardText
                    if (prefs.showClipboardChipOnFocus && !clip.isNullOrBlank() && !clipboardDismissed) {
                        item(key = "first_clip") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .animateItem(
                                        fadeInSpec = tween(95, easing = FastOutSlowInEasing),
                                        placementSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = OverlayMotionConfig.ITEM_PLACEMENT_STIFFNESS,
                                            visibilityThreshold = IntOffset.VisibilityThreshold,
                                        ),
                                        fadeOutSpec = tween(75, easing = FastOutLinearInEasing),
                                    )
                            ) {
                                val clipUrl = LauncherHelper.detectUrlOrNull(clip)
                                Surface(
                                    shape = cardShape,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    tonalElevation = 3.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                viewModel.recordHistory(clip)
                                                val ok = if (clipUrl != null) {
                                                    LauncherHelper.openUri(context, clipUrl, prefs)
                                                } else {
                                                    LauncherHelper.performSearch(context, activeProvider, clip, prefs)
                                                }
                                                finishIfAutoClose(ok)
                                            },
                                            onLongClick = {
                                                tfValue = TextFieldValue(clip, TextRange(clip.length))
                                                viewModel.onQueryChanged(clip)
                                            }
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.ContentPaste,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (clipUrl != null) strings.clipboardOpenLink else strings.clipboardSearchContent,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = clip,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                tfValue = TextFieldValue(clip, TextRange(clip.length))
                                                viewModel.onQueryChanged(clip)
                                            }
                                        ) {
                                            Icon(AppIcons.NorthWest, contentDescription = strings.cdFillIntoSearchBar, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { viewModel.dismissClipboardChip() }) {
                                            Icon(AppIcons.Close, contentDescription = strings.actionDismiss, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                val clipRoute = clipboardSmartRoute
                                if (clipRoute != null) {
                                    Spacer(Modifier.height(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        tonalElevation = 2.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { executeRouteDecision(clipRoute) }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.Bolt,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "${clipRoute.displayTitle}：${clipRoute.displaySubtitle}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                imageVector = AppIcons.OpenInNew,
                                                contentDescription = strings.cdExecuteSmartRoute,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 1b. Calm single-row Nintendo "World 1-1" Playable Recipe Strip (dismissible via `×`)
                    if (!prefs.dismissedPlayableRecipes) {
                        item(key = "first_screen_playable_recipes") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .animateItem(
                                        fadeInSpec = tween(95, easing = FastOutSlowInEasing),
                                        placementSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = OverlayMotionConfig.ITEM_PLACEMENT_STIFFNESS,
                                            visibilityThreshold = IntOffset.VisibilityThreshold,
                                        ),
                                        fadeOutSpec = tween(75, easing = FastOutLinearInEasing),
                                    )
                            ) {
                                FirstScreenPlayableRecipesBar(
                                    shape = cardShape,
                                    onSelectRecipeQuery = { sampleQuery ->
                                        tfValue = TextFieldValue(sampleQuery, TextRange(sampleQuery.length))
                                        viewModel.onQueryChanged(sampleQuery)
                                        if (!prefs.firstScreenNoKeyboard) {
                                            runCatching { focusRequester.requestFocus() }
                                            onRequestShowIme()
                                            keyboardController?.show()
                                        }
                                    },
                                    onDismissForever = {
                                        SuperSearchApp.repo.updatePreferences {
                                            it.copy(dismissedPlayableRecipes = true)
                                        }
                                    },
                                )
                            }
                        }
                    }

                    // 2. Pinned Apps ("钉" 应用)
                    val pinnedApps = pins.filter { it.kind == PinKind.APP }
                    if (pinnedApps.isNotEmpty()) {
                        item(key = "pinned_apps_card") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .animateItem(
                                        fadeInSpec = tween(95, easing = FastOutSlowInEasing),
                                        placementSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = OverlayMotionConfig.ITEM_PLACEMENT_STIFFNESS,
                                            visibilityThreshold = IntOffset.VisibilityThreshold,
                                        ),
                                        fadeOutSpec = tween(75, easing = FastOutLinearInEasing),
                                    )
                            ) {
                                PinnedAppsCard(
                                    pinnedApps = pinnedApps,
                                    installedApps = installedApps,
                                    shape = cardShape,
                                    onLaunchApp = { app ->
                                        launchAppAndAutoClose(app)
                                    },
                                    onUnpin = { pinId ->
                                        viewModel.removePin(pinId)
                                        Toast.makeText(context.withConfiguredAppLocale(), strings.unpinnedAppToast, Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }
                    }

                    // 3. Pinned Text / Queries ("钉" 搜索词/链接)
                    val pinnedTexts = pins.filter { it.kind == PinKind.TEXT }
                    if (pinnedTexts.isNotEmpty()) {
                        item(key = "pinned_texts_card") {
                            Surface(
                                shape = cardShape,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                tonalElevation = 3.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(
                                        fadeInSpec = tween(95, easing = FastOutSlowInEasing),
                                        placementSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = OverlayMotionConfig.ITEM_PLACEMENT_STIFFNESS,
                                            visibilityThreshold = IntOffset.VisibilityThreshold,
                                        ),
                                        fadeOutSpec = tween(75, easing = FastOutLinearInEasing),
                                    )
                            ) {
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    pinnedTexts.forEach { pin ->
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier.combinedClickable(
                                                onClick = {
                                                    viewModel.recordHistory(pin.value)
                                                    val ok = LauncherHelper.performSearch(
                                                        context,
                                                        activeProvider,
                                                        pin.value,
                                                        prefs
                                                    )
                                                    finishIfAutoClose(ok)
                                                },
                                                onLongClick = {
                                                    viewModel.removePin(pin.id)
                                                    Toast.makeText(context.withConfiguredAppLocale(), strings.formatUnpinnedTextToast(pin.value), Toast.LENGTH_SHORT).show()
                                                }
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = AppIcons.PushPin,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = pin.value,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (!noSuggestionMode) {
                    items(items = positionedSuggestionItems, key = { it.entry.key }) { positioned ->
                        val itemModifier = Modifier
                            .fillMaxWidth()
                            .padding(top = positioned.topGap)
                            .animateItem(
                                fadeInSpec = tween(durationMillis = 95, easing = FastOutSlowInEasing),
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = OverlayMotionConfig.ITEM_PLACEMENT_STIFFNESS,
                                    visibilityThreshold = IntOffset.VisibilityThreshold,
                                ),
                                fadeOutSpec = tween(durationMillis = 75, easing = FastOutLinearInEasing),
                            )

                        when (val entry = positioned.entry) {
                            is OverlayListItem.FactHeroEntry -> {
                                InlineFactHeroCard(
                                    fact = entry.fact,
                                    shape = positioned.shape,
                                    onCopyText = { textToCopy -> copyToClipboard(context, textToCopy, strings) },
                                    modifier = itemModifier,
                                )
                            }
                            is OverlayListItem.SuggestionEntry -> {
                                SuggestionCard(
                                    suggestion = entry.suggestion,
                                    shape = positioned.shape,
                                    isElevatedHero = positioned.isElevatedHero,
                                    compactSegmentedRow = useSegmentedSuggestions && entry.isSegmentedTextRow,
                                    typedMatchQuery = completionMatchQuery,
                                    onExecute = { executeSuggestion(entry.suggestion) },
                                    onExecuteProviderChoice = { chosenProvider, kw ->
                                        performTickHaptic(view)
                                        viewModel.recordHistory(kw)
                                        val ok = LauncherHelper.performSearch(
                                            context = context,
                                            provider = chosenProvider,
                                            query = kw,
                                            prefs = prefs,
                                            forceEngineEvenIfUrl = true
                                        )
                                        finishIfAutoClose(ok)
                                    },
                                    onLaunchSpecificApp = { app ->
                                        launchAppAndAutoClose(app)
                                    },
                                    onLongPressApp = { app -> selectedAppMenuTarget = app },
                                    onFillIntoBar = { fillText ->
                                        tfValue = TextFieldValue(fillText, TextRange(fillText.length))
                                        viewModel.onQueryChanged(fillText)
                                    },
                                    onPinText = { textToPin ->
                                        val ok = viewModel.pinText(textToPin)
                                        Toast.makeText(
                                            context.withConfiguredAppLocale(),
                                            if (ok) strings.pinAddedToast else strings.pinAlreadyExistsToast,
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    onDeleteHistory = { histText ->
                                        viewModel.deleteHistory(histText)
                                    },
                                    modifier = itemModifier,
                                )
                            }
                        }
                    }
                }
            }
        }

        // In-Window Top-Anchored Engine Switcher Card (100% immune to child-Dialog / IME / translucent window focus collisions)
        AnimatedVisibility(
            visible = showEngineSheet,
            enter = fadeIn(tween(durationMillis = 100)) + scaleIn(
                initialScale = 0.94f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 1800f,
                )
            ),
            exit = fadeOut(tween(durationMillis = 80)) + scaleOut(
                targetScale = 0.95f,
                animationSpec = tween(durationMillis = 80)
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 70.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.24f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { setEngineSheetOpen(false, restoreInputFocus = false) }
                        )
                )

                Surface(
                    shape = cardShape,
                    tonalElevation = 8.dp,
                    shadowElevation = 14.dp,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {} // Consume taps inside card
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.engineSwitcherTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = strings.engineSwitcherSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    editingProvider = SearchProviderEntity()
                                }) {
                                    Icon(AppIcons.Add, contentDescription = strings.cdAddEngine)
                                }
                                IconButton(onClick = {
                                    setEngineSheetOpen(false, restoreInputFocus = false)
                                    onOpenSettings()
                                }) {
                                    Icon(AppIcons.Settings, contentDescription = strings.cdEngineAndSettings)
                                }
                                IconButton(onClick = {
                                    setEngineSheetOpen(false, restoreInputFocus = false)
                                }) {
                                    Icon(AppIcons.Clear, contentDescription = strings.actionClose)
                                }
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 336.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(providers, key = { it.id }) { p ->
                                val isSelected = p.id == activeProvider.id
                                val rowShape = RoundedCornerShape(14.dp)
                                val keycapTags = remember(p.tags, p.name) {
                                    parseProviderTagTokens(p.tags, fallbackName = p.name, maxTokens = 4)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .background(
                                            if (isSelected) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                            } else {
                                                Color.Transparent
                                            }
                                        )
                                        .combinedClickable(
                                            onClick = {
                                                performTickHaptic(view)
                                                viewModel.selectDefaultProvider(p.id)
                                                setEngineSheetOpen(false, restoreInputFocus = true)
                                            },
                                            onLongClick = { editingProvider = p }
                                        )
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    EngineIconBadge(provider = p, autoEngineIcon = true)
                                    Spacer(Modifier.width(12.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = p.name,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            if (isSelected) {
                                                Text(
                                                    text = strings.currentEngineBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(
                                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                        )
                                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        if (keycapTags.isNotEmpty()) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                keycapTags.forEach { tok ->
                                                    TactileKeycapBadge(tag = tok, compact = true)
                                                }
                                            }
                                        }
                                    }
                                    IconButton(onClick = { editingProvider = p }) {
                                        Icon(
                                            imageVector = AppIcons.Edit,
                                            contentDescription = strings.actionEdit,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )

                        EngineSwitcherPlayableRecipesFooter(
                            onSelectRecipeQuery = { sampleQuery ->
                                setEngineSheetOpen(false, restoreInputFocus = true)
                                tfValue = TextFieldValue(sampleQuery, TextRange(sampleQuery.length))
                                viewModel.onQueryChanged(sampleQuery)
                            }
                        )
                    }
                }
            }
        }
    }

    // Quick Add / Edit Engine Dialog
    if (editingProvider != null) {
        ProviderEditorDialog(
            initial = editingProvider!!,
            isCurrentTranslationProvider = editingProvider!!.id == prefs.translationProviderId,
            onDismiss = { editingProvider = null },
            onSave = { updated, asTrans ->
                SuperSearchApp.repo.upsertProvider(updated, setAsTranslationProvider = asTrans)
                editingProvider = null
            },
            onDelete = if (editingProvider!!.id > 0L && providers.size > 1) {
                {
                    SuperSearchApp.repo.deleteProvider(editingProvider!!.id)
                    editingProvider = null
                }
            } else {
                null
            }
        )
    }

    // App Long-Press Action Dialog (Pin, Hail Unfreeze/Freeze, IceBox Unfreeze, App Info)
    if (selectedAppMenuTarget != null) {
        val targetApp = selectedAppMenuTarget!!
        val pm = context.packageManager
        val hasHail = remember(targetApp) { LauncherHelper.isPackageInstalled(pm, LauncherHelper.HAIL_PACKAGE) }
        val hasIceBox = remember(targetApp) { LauncherHelper.isPackageInstalled(pm, LauncherHelper.ICEBOX_PACKAGE) }

        AlertDialog(
            onDismissRequest = { selectedAppMenuTarget = null },
            title = { Text(targetApp.label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = targetApp.packageName + if (targetApp.isFrozen) strings.appFrozenOrDisabledSuffix else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val ok = viewModel.pinApp(targetApp)
                            Toast.makeText(context.withConfiguredAppLocale(), if (ok) strings.pinAddedToast else strings.pinAlreadyExistsToast, Toast.LENGTH_SHORT).show()
                            selectedAppMenuTarget = null
                        }
                    ) {
                        Icon(AppIcons.PushPin, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.pinAction)
                    }
                    if (hasHail) {
                        FilledTonalButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                selectedAppMenuTarget = null
                                val ok = LauncherHelper.launchViaHail(context, targetApp.packageName)
                                finishIfAutoClose(ok)
                            }
                        ) {
                            Icon(AppIcons.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.unfreezeAndLaunchViaHail)
                        }
                        if (!targetApp.isFrozen) {
                            FilledTonalButton(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    selectedAppMenuTarget = null
                                    LauncherHelper.freezeViaHail(context, targetApp.packageName)
                                }
                            ) {
                                Icon(AppIcons.AcUnit, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(strings.freezeViaHail)
                            }
                        }
                    }
                    if (hasIceBox) {
                        FilledTonalButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                selectedAppMenuTarget = null
                                val ok = LauncherHelper.launchViaIceBox(context, targetApp.packageName)
                                finishIfAutoClose(ok)
                            }
                        ) {
                            Icon(AppIcons.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.unfreezeAndLaunchViaIceBox)
                        }
                    }
                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            selectedAppMenuTarget = null
                            LauncherHelper.openAppDetails(context, targetApp.packageName)
                        }
                    ) {
                        Icon(AppIcons.Info, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.systemAppInfo)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedAppMenuTarget = null }) {
                    Text(strings.actionClose)
                }
            }
        )
    }
}

private fun buildPositionedOverlayItems(
    suggestions: List<SearchSuggestion>,
    inlineFact: InlineFactVisualizer.InlineFactVisual?,
    outerRadius: Dp,
    useSegmentedContainer: Boolean,
): List<PositionedOverlayItem> {
    if (suggestions.isEmpty() && inlineFact == null) return emptyList()

    val rawItems = ArrayList<OverlayListItem>(suggestions.size + 1)
    var insertedFact = inlineFact == null

    for (sug in suggestions) {
        val isSyntaxPriority = sug is SearchSuggestion.QuickTagSuggestion ||
            sug is SearchSuggestion.ProviderSwitchGroup
        if (!insertedFact && !isSyntaxPriority && inlineFact != null) {
            rawItems.add(OverlayListItem.FactHeroEntry(inlineFact))
            insertedFact = true
        }
        val isTextRow = sug is SearchSuggestion.HistorySuggestion ||
            sug is SearchSuggestion.NetAutocompleteSuggestion
        rawItems.add(OverlayListItem.SuggestionEntry(sug, isSegmentedTextRow = isTextRow))
    }
    if (!insertedFact && inlineFact != null) {
        rawItems.add(OverlayListItem.FactHeroEntry(inlineFact))
    }

    val innerCorner = 4.dp
    val fullShape = RoundedCornerShape(outerRadius)

    return rawItems.mapIndexed { idx, entry ->
        val curSeg = useSegmentedContainer && entry.isSegmentedTextRow
        val prevSeg = idx > 0 && useSegmentedContainer && rawItems[idx - 1].isSegmentedTextRow
        val nextSeg = idx < rawItems.lastIndex && useSegmentedContainer && rawItems[idx + 1].isSegmentedTextRow

        val topGap = when {
            idx == 0 -> 0.dp
            curSeg && prevSeg -> 1.5.dp
            else -> 8.dp
        }

        val shape = if (!curSeg) {
            fullShape
        } else {
            when {
                !prevSeg && !nextSeg -> fullShape
                !prevSeg && nextSeg -> RoundedCornerShape(
                    topStart = outerRadius,
                    topEnd = outerRadius,
                    bottomStart = innerCorner,
                    bottomEnd = innerCorner,
                )
                prevSeg && nextSeg -> RoundedCornerShape(innerCorner)
                else -> RoundedCornerShape(
                    topStart = innerCorner,
                    topEnd = innerCorner,
                    bottomStart = outerRadius,
                    bottomEnd = outerRadius,
                )
            }
        }

        PositionedOverlayItem(
            entry = entry,
            topGap = topGap,
            shape = shape,
            isElevatedHero = !curSeg,
        )
    }
}

private fun buildCompletionAnnotatedText(
    suggestionText: String,
    typedQuery: String,
    typedColor: Color,
    novelColor: Color,
): AnnotatedString {
    val segments = InlineFactVisualizer.computeCompletionHighlightSegments(
        suggestionText = suggestionText,
        typedQuery = typedQuery,
    )
    return buildAnnotatedString {
        for (seg in segments) {
            val start = length
            append(seg.text)
            addStyle(
                style = if (seg.isNovelCompletion) {
                    SpanStyle(color = novelColor, fontWeight = FontWeight.SemiBold)
                } else {
                    SpanStyle(color = typedColor, fontWeight = FontWeight.Normal)
                },
                start = start,
                end = length,
            )
        }
    }
}

@Composable
private fun NonPreemptiveSmartRouteStrip(
    state: SmartRouteUiState.ActiveRoute,
    onExecuteRoute: (IntentRouteDecision) -> Unit,
) {
    val strings = LocalAppStrings.current
    val decision = state.decision
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(HybridIntentRouter.SMART_ROUTE_SLOT_HEIGHT_DP.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {} // Prevent accidental backdrop dismiss inside strip gap
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxSize()
                .clickable { onExecuteRoute(decision) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = AppIcons.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${decision.displayTitle} · ${decision.displaySubtitle}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = strings.smartRouteDirectBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun EngineIconBadge(
    provider: SearchProviderEntity,
    autoEngineIcon: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!autoEngineIcon) {
        Icon(
            imageVector = AppIcons.Search,
            contentDescription = provider.name,
            tint = MaterialTheme.colorScheme.primary,
            modifier = modifier.size(24.dp)
        )
        return
    }
    when {
        provider.type == SearchProviderEntity.TYPE_GOOGLE ||
            provider.name.equals("Google", ignoreCase = true) -> {
            Icon(
                painter = painterResource(R.drawable.ic_engine_google),
                contentDescription = provider.name,
                tint = Color.Unspecified,
                modifier = modifier.size(24.dp)
            )
        }
        provider.type == SearchProviderEntity.TYPE_BING ||
            provider.name.equals("Bing", ignoreCase = true) -> {
            Icon(
                painter = painterResource(R.drawable.ic_engine_bing),
                contentDescription = provider.name,
                tint = Color.Unspecified,
                modifier = modifier.size(24.dp)
            )
        }
        provider.type == SearchProviderEntity.TYPE_BAIDU ||
            provider.name.contains("百度") -> {
            Icon(
                painter = painterResource(R.drawable.ic_engine_baidu),
                contentDescription = provider.name,
                tint = Color.Unspecified,
                modifier = modifier.size(24.dp)
            )
        }
        else -> {
            val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
            val accent = resolveProviderBrandAccent(provider, isDark)
            val badgeChar = provider.name.trim().firstOrNull()?.uppercase() ?: "S"
            Box(
                modifier = modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (isDark) 0.24f else 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeChar,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedAppsCard(
    pinnedApps: List<PinItem>,
    installedApps: List<InstalledAppEntry>,
    shape: RoundedCornerShape,
    onLaunchApp: (InstalledAppEntry) -> Unit,
    onUnpin: (Long) -> Unit,
) {
    val appByPkg = remember(installedApps) { installedApps.associateBy { it.packageName } }
    val resolved = pinnedApps.mapNotNull { pin ->
        val entry = appByPkg[pin.value] ?: InstalledAppEntry(
            packageName = pin.value,
            label = pin.label.ifBlank { pin.value },
            labelLower = pin.label.lowercase(),
            pinyinFullSet = emptySet(),
            pinyinInitialsSet = emptySet(),
            isSystem = false,
            isEnabled = true,
            isSuspended = false
        )
        pin to entry
    }
    if (resolved.isEmpty()) return

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            val rows = resolved.chunked(5)
            rows.forEachIndexed { rIdx, rowItems ->
                if (rIdx > 0) Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start
                ) {
                    rowItems.forEach { (pin, app) ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    onClick = { onLaunchApp(app) },
                                    onLongClick = { onUnpin(pin.id) }
                                )
                                .padding(vertical = 4.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AppIconImage(packageName = app.packageName, modifier = Modifier.size(42.dp))
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    repeat(5 - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SuggestionCard(
    suggestion: SearchSuggestion,
    shape: RoundedCornerShape,
    isElevatedHero: Boolean,
    compactSegmentedRow: Boolean,
    typedMatchQuery: String,
    onExecute: () -> Unit,
    onExecuteProviderChoice: (SearchProviderEntity, String) -> Unit,
    onLaunchSpecificApp: (InstalledAppEntry) -> Unit,
    onLongPressApp: (InstalledAppEntry) -> Unit,
    onFillIntoBar: (String) -> Unit,
    onPinText: (String) -> Unit,
    onDeleteHistory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = if (isElevatedHero) 4.dp else 2.dp,
        shadowElevation = if (isElevatedHero) 3.dp else 0.dp,
        modifier = modifier
    ) {
        when (suggestion) {
            is SearchSuggestion.ClipboardSuggestion -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onExecute() }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(AppIcons.ContentPaste, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (suggestion.isUrl) strings.clipboardOpenUrlSuggestion else strings.clipboardSearchTextSuggestion,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(suggestion.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            is SearchSuggestion.QuickTagSuggestion -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onExecute() }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EngineIconBadge(provider = suggestion.provider, autoEngineIcon = true)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.formatQuickTagSearchWith(suggestion.provider.name),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = suggestion.keyword,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    AssistChip(
                        onClick = onExecute,
                        label = { Text(suggestion.matchedTag) }
                    )
                }
            }

            is SearchSuggestion.ProviderSwitchGroup -> {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Text(
                        text = strings.formatProviderSwitchHeader(suggestion.keyword),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    suggestion.providers.forEach { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onExecuteProviderChoice(p, suggestion.keyword) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EngineIconBadge(provider = p, autoEngineIcon = true)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = p.name,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            if (p.tags.isNotBlank()) {
                                Text(
                                    text = p.tags,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            is SearchSuggestion.UrlSuggestion -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = onExecute,
                            onLongClick = { onPinText(suggestion.normalizedUrl) }
                        )
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(AppIcons.Language, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.directOpenUrlLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = suggestion.normalizedUrl,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(AppIcons.OpenInNew, null, modifier = Modifier.size(18.dp))
                }
            }

            is SearchSuggestion.MathSuggestion -> {
                MathMicroVisCardContent(
                    suggestion = suggestion,
                    onCopyText = { value -> copyToClipboard(context, value, strings) },
                )
            }

            is SearchSuggestion.TranslationSuggestion -> {
                VisualDictionaryCardContent(
                    suggestion = suggestion,
                    onExecute = onExecute,
                    onCopyText = { copyToClipboard(context, it, strings) },
                )
            }

            is SearchSuggestion.AppResultsGroup -> {
                var expandedGrid by remember(suggestion.key) { mutableStateOf(false) }
                if (suggestion.apps.size <= 3) {
                    Column {
                        suggestion.apps.forEachIndexed { idx, app ->
                            if (idx > 0) HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = { onLaunchSpecificApp(app) },
                                        onLongClick = { onLongPressApp(app) }
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIconImage(packageName = app.packageName, modifier = Modifier.size(38.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (app.isFrozen) {
                                            Spacer(Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = strings.appFrozenTapToUnfreeze,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                IconButton(onClick = { onLongPressApp(app) }) {
                                    Icon(
                                        imageVector = AppIcons.MoreVert,
                                        contentDescription = strings.cdAppActions,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val visibleApps = if (expandedGrid) suggestion.apps else suggestion.apps.take(10)
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                        val rows = visibleApps.chunked(5)
                        rows.forEachIndexed { rIdx, rowApps ->
                            if (rIdx > 0) Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth()) {
                                rowApps.forEach { app ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .combinedClickable(
                                                onClick = { onLaunchSpecificApp(app) },
                                                onLongClick = { onLongPressApp(app) }
                                            )
                                            .padding(vertical = 4.dp, horizontal = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box {
                                            AppIconImage(packageName = app.packageName, modifier = Modifier.size(42.dp))
                                            if (app.isFrozen) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .size(14.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = AppIcons.AcUnit,
                                                        contentDescription = strings.appFrozenShort,
                                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.size(10.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                repeat(5 - rowApps.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        if (suggestion.apps.size > 10) {
                            TextButton(
                                onClick = { expandedGrid = !expandedGrid },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text(if (expandedGrid) strings.actionCollapse else strings.formatExpandAllApps(suggestion.apps.size))
                            }
                        }
                    }
                }
            }

            is SearchSuggestion.HistorySuggestion -> {
                var showHistMenu by remember { mutableStateOf(false) }
                val typedColor = MaterialTheme.colorScheme.onSurfaceVariant
                val novelColor = MaterialTheme.colorScheme.onSurface
                val highlighted = remember(suggestion.item.text, typedMatchQuery, typedColor, novelColor) {
                    buildCompletionAnnotatedText(
                        suggestionText = suggestion.item.text,
                        typedQuery = typedMatchQuery,
                        typedColor = typedColor,
                        novelColor = novelColor,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (compactSegmentedRow) Modifier.height(44.dp) else Modifier.height(56.dp))
                        .combinedClickable(
                            onClick = onExecute,
                            onLongClick = { showHistMenu = true }
                        )
                        .padding(start = 14.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AppIcons.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(11.dp))
                    Text(
                        text = highlighted,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { onFillIntoBar(suggestion.item.text) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = AppIcons.NorthWest,
                            contentDescription = strings.cdFillIntoInput,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showHistMenu,
                        onDismissRequest = { showHistMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.pinAction) },
                            leadingIcon = { Icon(AppIcons.PushPin, null) },
                            onClick = {
                                showHistMenu = false
                                onPinText(suggestion.item.text)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.deleteHistoryItem) },
                            leadingIcon = { Icon(AppIcons.Delete, null) },
                            onClick = {
                                showHistMenu = false
                                onDeleteHistory(suggestion.item.text)
                            }
                        )
                    }
                }
            }

            is SearchSuggestion.NetAutocompleteSuggestion -> {
                val typedColor = MaterialTheme.colorScheme.onSurfaceVariant
                val novelColor = MaterialTheme.colorScheme.onSurface
                val highlighted = remember(suggestion.suggestionText, typedMatchQuery, typedColor, novelColor) {
                    buildCompletionAnnotatedText(
                        suggestionText = suggestion.suggestionText,
                        typedQuery = typedMatchQuery,
                        typedColor = typedColor,
                        novelColor = novelColor,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (compactSegmentedRow) Modifier.height(44.dp) else Modifier.height(56.dp))
                        .combinedClickable(
                            onClick = onExecute,
                            onLongClick = { onPinText(suggestion.suggestionText) }
                        )
                        .padding(start = 14.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AppIcons.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(11.dp))
                    Text(
                        text = highlighted,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { onFillIntoBar(suggestion.suggestionText) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = AppIcons.NorthWest,
                            contentDescription = strings.cdFillIntoInput,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppIconImage(packageName: String, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = packageName) {
        value = withContext(Dispatchers.IO) {
            val drawable = SuperSearchApp.repo.loadAppIcon(packageName) ?: return@withContext null
            drawableToImageBitmap(drawable)
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = null,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        )
    }
}

private fun drawableToImageBitmap(drawable: Drawable): ImageBitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return drawable.bitmap.asImageBitmap()
    }
    val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: 96
    val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: 96
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bmp.asImageBitmap()
}

@Composable
fun ProviderEditorDialog(
    initial: SearchProviderEntity,
    isCurrentTranslationProvider: Boolean,
    onDismiss: () -> Unit,
    onSave: (SearchProviderEntity, Boolean) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val strings = LocalAppStrings.current
    var name by remember(initial) { mutableStateOf(initial.name) }
    var url by remember(initial) { mutableStateOf(initial.url) }
    var tags by remember(initial) { mutableStateOf(initial.tags) }
    var asTrans by remember(initial) { mutableStateOf(isCurrentTranslationProvider) }

    val sampleWord = strings.enginePreviewSampleWord
    val extraction = remember(url) { SearchUrlTemplateExtractor.extract(url) }
    val previewTarget = remember(url, extraction, sampleWord) {
        SearchUrlTemplateExtractor.formatReadablePreviewTarget(
            urlOrTemplate = extraction?.templateUrl ?: url,
            sampleWord = sampleWord,
        )
    }
    val keycapPreviewTokens = remember(tags, name) {
        parseProviderTagTokens(tags, fallbackName = name, maxTokens = 5)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id > 0L) strings.editEngineTitle else strings.addEngineTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.engineNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { nextUrl ->
                        val wasBlank = url.isBlank()
                        url = nextUrl
                        if (wasBlank && name.isBlank()) {
                            SearchUrlTemplateExtractor.suggestEngineName(nextUrl)?.let { suggested ->
                                name = suggested
                            }
                        }
                    },
                    label = { Text(strings.engineUrlLabel) },
                    placeholder = { Text(strings.engineUrlPlaceholder) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (extraction != null) {
                    val kwShort = extraction.detectedKeyword.let { kw ->
                        if (kw.length > 6) kw.take(5) + "…" else kw
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                performTickHaptic(view)
                                url = extraction.templateUrl
                                if (name.isBlank() && !extraction.suggestedName.isNullOrBlank()) {
                                    name = extraction.suggestedName
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = AppIcons.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = strings.formatExtractedKeywordConvert(kwShort),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
                if (previewTarget != null) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = AppIcons.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = strings.formatEnginePreviewQuery(sampleWord, previewTarget),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text(strings.quickTagsLabel) },
                    placeholder = { Text(strings.quickTagsPlaceholder) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (keycapPreviewTokens.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = if (tags.isBlank()) strings.autoKeycapLabel else strings.previewKeycapLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        keycapPreviewTokens.forEach { tok ->
                            TactileKeycapBadge(
                                tag = tok,
                                accentColor = MaterialTheme.colorScheme.primary,
                                compact = true,
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { asTrans = !asTrans }
                ) {
                    Checkbox(checked = asTrans, onCheckedChange = { asTrans = it })
                    Text(strings.setAsDefaultTranslationEngine)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val effectiveName = name.trim().ifEmpty {
                        SearchUrlTemplateExtractor.suggestEngineName(url).orEmpty()
                    }
                    if (effectiveName.isBlank() || url.isBlank()) {
                        Toast.makeText(context.withConfiguredAppLocale(), strings.nameAndUrlRequiredToast, Toast.LENGTH_SHORT).show()
                        return@TextButton
                    }
                    onSave(
                        initial.copy(
                            name = effectiveName,
                            url = url.trim(),
                            tags = tags.trim()
                        ),
                        asTrans
                    )
                }
            ) {
                Text(strings.actionSave)
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(strings.actionDelete, color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(strings.actionCancel)
                }
            }
        }
    )
}

private const val ENTER_ACTION_DEBOUNCE_MS = 240L

internal data class InputSanitizationResult(
    val sanitizedValue: TextFieldValue,
    val triggeredEnterAction: Boolean,
)

private val multiNewlineRegex = Regex("[\\r\\n]+")

/**
 * Distinguishes an IME `commitText("\n")` Enter keystroke (which strips `\r`/`\n` and triggers
 * Search) from a multi-line clipboard paste (which collapses line breaks to single spaces without
 * unintended auto-submission).
 */
internal fun sanitizeSingleLineSearchInput(
    previousText: String,
    incoming: TextFieldValue,
): InputSanitizationResult {
    val raw = incoming.text
    if (!raw.contains('\n') && !raw.contains('\r')) {
        return InputSanitizationResult(
            sanitizedValue = incoming,
            triggeredEnterAction = false,
        )
    }

    val strippedNoNewline = raw.replace("\r", "").replace("\n", "")
    val newlineCount = raw.count { it == '\n' || it == '\r' }
    if (strippedNoNewline == previousText && newlineCount in 1..2) {
        val clampedStart = incoming.selection.start.coerceIn(0, strippedNoNewline.length)
        val clampedEnd = incoming.selection.end.coerceIn(0, strippedNoNewline.length)
        return InputSanitizationResult(
            sanitizedValue = TextFieldValue(
                text = strippedNoNewline,
                selection = TextRange(clampedStart, clampedEnd),
                composition = null,
            ),
            triggeredEnterAction = strippedNoNewline.isNotBlank(),
        )
    }

    val collapsed = raw.replace(multiNewlineRegex, " ").trimEnd(' ')
    val clampedStart = incoming.selection.start.coerceIn(0, collapsed.length)
    val clampedEnd = incoming.selection.end.coerceIn(0, collapsed.length)
    return InputSanitizationResult(
        sanitizedValue = TextFieldValue(
            text = collapsed,
            selection = TextRange(clampedStart, clampedEnd),
            composition = incoming.composition?.let { comp ->
                val s = comp.start.coerceIn(0, collapsed.length)
                val e = comp.end.coerceIn(s, collapsed.length)
                if (e > s) TextRange(s, e) else null
            },
        ),
        triggeredEnterAction = false,
    )
}

private fun copyToClipboard(context: Context, text: String, strings: AppStrings) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("super_search", text))
    Toast.makeText(context.withConfiguredAppLocale(), strings.formatCopiedToast(text), Toast.LENGTH_SHORT).show()
}
