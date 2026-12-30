package com.sunami.supersearch.ui.search

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sunami.supersearch.R
import com.sunami.supersearch.SuperSearchApp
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
import com.sunami.supersearch.ui.theme.AppIcons
import com.sunami.supersearch.util.LauncherHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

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
    onRequestShowIme: () -> Unit = {},
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenScreenSearch: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current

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
    LaunchedEffect(focusTrigger, prefs.firstScreenNoKeyboard) {
        if (!prefs.firstScreenNoKeyboard) {
            runCatching { focusRequester.requestFocus() }
            onRequestShowIme()
            keyboardController?.show()
        }
    }

    var showEngineSheet by remember { mutableStateOf(false) }
    var editingProvider by remember { mutableStateOf<SearchProviderEntity?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var selectedAppMenuTarget by remember { mutableStateOf<InstalledAppEntry?>(null) }

    // Pull-down gesture state: >68dp toggles No-Suggestion Mode, >145dp dismisses the overlay
    val listState = rememberLazyListState()
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(dismissTransientTrigger) {
        if (dismissTransientTrigger > 0) {
            showEngineSheet = false
            editingProvider = null
            showOverflowMenu = false
            selectedAppMenuTarget = null
            dragOffsetPx = 0f
        }
    }
    val toggleThresholdPx = with(density) { 68.dp.toPx() }
    val dismissThresholdPx = with(density) { 145.dp.toPx() }

    val nestedScrollConnection = remember(listState, toggleThresholdPx, dismissThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (dragOffsetPx > 0f && available.y < 0f) {
                    val consumed = maxOf(available.y, -dragOffsetPx)
                    dragOffsetPx += consumed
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
                    dragOffsetPx = (dragOffsetPx + available.y * 0.55f).coerceAtMost(dismissThresholdPx * 1.6f)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragOffsetPx >= dismissThresholdPx) {
                    keyboardController?.hide()
                    onDismiss()
                } else if (dragOffsetPx >= toggleThresholdPx) {
                    viewModel.toggleNoSuggestionMode()
                    dragOffsetPx = 0f
                } else {
                    dragOffsetPx = 0f
                }
                return Velocity.Zero
            }
        }
    }

    val animatedOffsetPx by animateFloatAsState(targetValue = dragOffsetPx, label = "pullOffset")
    val scrimAlpha = (0.46f * (1f - (animatedOffsetPx / (dismissThresholdPx * 1.25f)).coerceIn(0f, 1f)))

    fun finishIfAutoClose(succeeded: Boolean = true) {
        if (succeeded && prefs.autoCloseAfterSearch) {
            keyboardController?.hide()
            onDismiss()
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
                copyToClipboard(context, sug.formattedResult)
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
                val ok = LauncherHelper.launchApp(context, firstApp, prefs.freezerMode)
                finishIfAutoClose(ok)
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
                val ok = LauncherHelper.launchApp(context, targetApp, prefs.freezerMode)
                finishIfAutoClose(ok)
            }
            RouteTargetKind.DIRECT_URL -> {
                viewModel.recordHistory(decision.effectiveQuery)
                val ok = LauncherHelper.openUri(context, decision.effectiveQuery, prefs)
                finishIfAutoClose(ok)
            }
            RouteTargetKind.INSTANT_FACT -> {
                val fact = decision.instantFactAnswer ?: decision.displaySubtitle
                copyToClipboard(context, fact)
            }
        }
    }

    fun executeEnterAction() {
        val raw = tfValue.text
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return

        // 1. Direct URL always opens directly
        LauncherHelper.detectUrlOrNull(trimmed)?.let { directUrl ->
            viewModel.recordHistory(trimmed)
            val ok = LauncherHelper.openUri(context, directUrl, prefs)
            finishIfAutoClose(ok)
            return
        }

        // 2. If user explicitly typed `{tag} {keyword}` or `{keyword}-{engine}` or enabled `enterActivatesFirstSuggestion`
        val topSug = suggestions.firstOrNull()
        if (topSug is SearchSuggestion.QuickTagSuggestion ||
            topSug is SearchSuggestion.ProviderSwitchGroup ||
            (prefs.enterActivatesFirstSuggestion && topSug != null)
        ) {
            executeSuggestion(topSug)
            return
        }

        // 3. Default search engine
        viewModel.recordHistory(trimmed)
        val ok = LauncherHelper.performSearch(context, activeProvider, trimmed, prefs)
        finishIfAutoClose(ok)
    }

    val cardShape = RoundedCornerShape(prefs.cardCornerRadiusDp.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .pointerInput(Unit) {
                detectTapGestures {
                    keyboardController?.hide()
                    onDismiss()
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .offset { IntOffset(0, animatedOffsetPx.roundToInt()) }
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
                    // Left Engine Switcher Icon
                    IconButton(onClick = { showEngineSheet = true }) {
                        EngineIconBadge(
                            provider = activeProvider,
                            autoEngineIcon = prefs.autoEngineIcon
                        )
                    }

                    // Search Input
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (tfValue.text.isEmpty() && !prefs.hideSearchHint) {
                            Text(
                                text = "使用 ${activeProvider.name} 搜索",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = tfValue,
                            onValueChange = { nextVal ->
                                tfValue = nextVal
                                viewModel.onQueryChanged(nextVal.text)
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 17.sp
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { executeEnterAction() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    }

                    // Right Action Buttons
                    val hasInput = tfValue.text.isNotEmpty()
                    if (hasInput) {
                        if (tfValue.text.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    val added = viewModel.pinCurrentQuery()
                                    Toast.makeText(
                                        context,
                                        if (added) "已钉到首屏" else "已在首屏中",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            ) {
                                Icon(
                                    imageVector = AppIcons.PushPin,
                                    contentDescription = "钉到首屏",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        val clearRotation by animateFloatAsState(
                            targetValue = if (hasInput) 90f else 0f,
                            label = "clearRot"
                        )
                        IconButton(
                            onClick = {
                                tfValue = TextFieldValue("", TextRange.Zero)
                                viewModel.onQueryChanged("")
                            }
                        ) {
                            Icon(
                                imageVector = AppIcons.Clear,
                                contentDescription = "清空",
                                modifier = Modifier.rotate(clearRotation)
                            )
                        }
                    } else {
                        if (prefs.showScreenSearchButton) {
                            IconButton(onClick = onOpenScreenSearch) {
                                Icon(
                                    imageVector = AppIcons.DocumentScanner,
                                    contentDescription = "屏幕搜索",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (prefs.showQrButton) {
                            IconButton(onClick = onOpenQrScanner) {
                                Icon(
                                    imageVector = AppIcons.QrCodeScanner,
                                    contentDescription = "二维码",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(
                                    imageVector = AppIcons.MoreVert,
                                    contentDescription = "更多与设置",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("切换搜索引擎") },
                                    leadingIcon = { Icon(AppIcons.Search, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showEngineSheet = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("屏幕搜索（离线取词）") },
                                    leadingIcon = { Icon(AppIcons.DocumentScanner, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenScreenSearch()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("扫码 / 图片二维码") },
                                    leadingIcon = { Icon(AppIcons.QrCodeScanner, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenQrScanner()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("设置与引擎备份") },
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
            AnimatedVisibility(visible = noSuggestionMode, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .padding(top = 8.dp, start = 4.dp)
                        .clickable { viewModel.toggleNoSuggestionMode() }
                ) {
                    Text(
                        text = "不显示建议模式（点击恢复）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Dedicated Non-Preemptive Fixed-Height (40.dp) Smart-Route Slot (CLS = 0.0)
            if (smartRouteState != SmartRouteUiState.Hidden && !noSuggestionMode) {
                Spacer(modifier = Modifier.height(6.dp))
                NonPreemptiveSmartRouteStrip(
                    state = smartRouteState,
                    providers = providers,
                    activeProviderId = activeProvider.id,
                    currentQuery = tfValue.text.trim(),
                    onExecuteRoute = { executeRouteDecision(it) },
                    onQuickSearchWithProvider = { chosenProvider, kw ->
                        if (kw.isNotEmpty()) {
                            viewModel.recordHistory(kw)
                            val ok = LauncherHelper.performSearch(
                                context = context,
                                provider = chosenProvider,
                                query = kw,
                                prefs = prefs,
                                forceEngineEvenIfUrl = true,
                            )
                            finishIfAutoClose(ok)
                        }
                    }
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
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (tfValue.text.isEmpty() && !noSuggestionMode) {
                    // 1. Optional foreground clipboard quick chip
                    val clip = clipboardText
                    if (prefs.showClipboardChipOnFocus && !clip.isNullOrBlank() && !clipboardDismissed) {
                        item(key = "first_clip") {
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
                                            text = if (clipUrl != null) "访问剪切板链接" else "搜索剪切板内容",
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
                                        Icon(AppIcons.NorthWest, contentDescription = "填入搜索框", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { viewModel.dismissClipboardChip() }) {
                                        Icon(AppIcons.Close, contentDescription = "忽略", modifier = Modifier.size(18.dp))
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
                                            contentDescription = "执行智能跳转",
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Pinned Apps ("钉" 应用)
                    val pinnedApps = pins.filter { it.kind == PinKind.APP }
                    if (pinnedApps.isNotEmpty()) {
                        item(key = "pinned_apps_card") {
                            PinnedAppsCard(
                                pinnedApps = pinnedApps,
                                installedApps = installedApps,
                                shape = cardShape,
                                onLaunchApp = { app ->
                                    val ok = LauncherHelper.launchApp(context, app, prefs.freezerMode)
                                    finishIfAutoClose(ok)
                                },
                                onUnpin = { pinId ->
                                    viewModel.removePin(pinId)
                                    Toast.makeText(context, "已移除钉住的应用", Toast.LENGTH_SHORT).show()
                                }
                            )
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
                                modifier = Modifier.fillMaxWidth()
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
                                                    Toast.makeText(context, "已取消钉住「${pin.value}」", Toast.LENGTH_SHORT).show()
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
                } else {
                    items(items = suggestions, key = { it.key }) { sug ->
                        SuggestionCard(
                            suggestion = sug,
                            shape = cardShape,
                            prefs = prefs,
                            onExecute = { executeSuggestion(sug) },
                            onExecuteProviderChoice = { chosenProvider, kw ->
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
                                val ok = LauncherHelper.launchApp(context, app, prefs.freezerMode)
                                finishIfAutoClose(ok)
                            },
                            onLongPressApp = { app -> selectedAppMenuTarget = app },
                            onFillIntoBar = { fillText ->
                                tfValue = TextFieldValue(fillText, TextRange(fillText.length))
                                viewModel.onQueryChanged(fillText)
                            },
                            onPinText = { textToPin ->
                                val ok = viewModel.pinText(textToPin)
                                Toast.makeText(
                                    context,
                                    if (ok) "已钉到首屏" else "已在首屏中",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onDeleteHistory = { histText ->
                                viewModel.deleteHistory(histText)
                            }
                        )
                    }
                }
            }
        }
    }

    // Engine Switcher Bottom Sheet
    if (showEngineSheet) {
        ModalBottomSheet(onDismissRequest = { showEngineSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("切换搜索引擎", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "快捷语法：「标签 关键词」直达，或「关键词-标签」临时切换",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row {
                        IconButton(onClick = {
                            editingProvider = SearchProviderEntity()
                        }) {
                            Icon(AppIcons.Add, contentDescription = "新增引擎")
                        }
                        IconButton(onClick = {
                            showEngineSheet = false
                            onOpenSettings()
                        }) {
                            Icon(AppIcons.Settings, contentDescription = "引擎与设置")
                        }
                    }
                }

                HorizontalDivider()

                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(providers, key = { it.id }) { p ->
                        val isSelected = p.id == activeProvider.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                Color.Transparent
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        viewModel.selectDefaultProvider(p.id)
                                        showEngineSheet = false
                                    },
                                    onLongClick = { editingProvider = p }
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EngineIconBadge(provider = p, autoEngineIcon = true)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = p.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    if (p.tags.isNotBlank()) {
                                        Text(
                                            text = "标签: ${p.tags}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { editingProvider = p }) {
                                    Icon(
                                        imageVector = AppIcons.Edit,
                                        contentDescription = "编辑",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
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
                        text = targetApp.packageName + if (targetApp.isFrozen) "（当前已冻结/停用）" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val ok = viewModel.pinApp(targetApp)
                            Toast.makeText(context, if (ok) "已钉到首屏" else "已在首屏中", Toast.LENGTH_SHORT).show()
                            selectedAppMenuTarget = null
                        }
                    ) {
                        Icon(AppIcons.PushPin, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("钉到首屏")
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
                            Text("通过「雹 Hail」解冻并启动")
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
                                Text("通过「雹 Hail」冻结")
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
                            Text("通过「冰盒 IceBox」解冻启动")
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
                        Text("系统应用详情")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedAppMenuTarget = null }) {
                    Text("关闭")
                }
            }
        )
    }
}

@Composable
private fun NonPreemptiveSmartRouteStrip(
    state: SmartRouteUiState,
    providers: List<SearchProviderEntity>,
    activeProviderId: Long,
    currentQuery: String,
    onExecuteRoute: (IntentRouteDecision) -> Unit,
    onQuickSearchWithProvider: (SearchProviderEntity, String) -> Unit,
) {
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
        when (state) {
            is SmartRouteUiState.ActiveRoute -> {
                val decision = state.decision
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
                                text = "直达",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
            SmartRouteUiState.QuickSwitchIdle -> {
                val quickProviders = remember(providers, activeProviderId) {
                    providers.filter { it.id != activeProviderId }.take(6)
                }
                LazyRow(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(items = quickProviders, key = { "quick_strip_${it.id}" }) { p ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .height(34.dp)
                                .clickable { onQuickSearchWithProvider(p, currentQuery) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
            SmartRouteUiState.Hidden -> Unit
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
            val badgeChar = provider.name.trim().firstOrNull()?.uppercase() ?: "S"
            Box(
                modifier = modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeChar,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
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
    prefs: AppPreferences,
    onExecute: () -> Unit,
    onExecuteProviderChoice: (SearchProviderEntity, String) -> Unit,
    onLaunchSpecificApp: (InstalledAppEntry) -> Unit,
    onLongPressApp: (InstalledAppEntry) -> Unit,
    onFillIntoBar: (String) -> Unit,
    onPinText: (String) -> Unit,
    onDeleteHistory: (String) -> Unit,
) {
    val context = LocalContext.current

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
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
                            text = if (suggestion.isUrl) "打开剪切板网址" else "搜索剪切板文本",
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
                            text = "用 ${suggestion.provider.name} 搜索",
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
                        text = "选择搜索引擎搜索「${suggestion.keyword}」",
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
                            text = "直接访问链接",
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onExecute() }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(AppIcons.Calculate, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = suggestion.expression,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "= ${suggestion.formattedResult}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = onExecute) {
                        Icon(AppIcons.ContentCopy, contentDescription = "复制结果")
                    }
                }
            }

            is SearchSuggestion.TranslationSuggestion -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = onExecute,
                            onLongClick = { copyToClipboard(context, suggestion.translatedText) }
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = AppIcons.Translate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${suggestion.providerLabel} · ${suggestion.sourceText}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            modifier = Modifier.size(32.dp),
                            onClick = { copyToClipboard(context, suggestion.translatedText) }
                        ) {
                            Icon(
                                imageVector = AppIcons.ContentCopy,
                                contentDescription = "复制译文",
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    Text(
                        text = suggestion.translatedText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!suggestion.phonetic.isNullOrBlank()) {
                        Text(
                            text = "[${suggestion.phonetic}]",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    suggestion.extraDefinitions.forEach { defLine ->
                        Text(
                            text = defLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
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
                                                    text = "已冻结 · 点击解冻",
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
                                        contentDescription = "应用操作",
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
                                                        contentDescription = "已冻结",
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
                                Text(if (expandedGrid) "收起" else "展开全部 (${suggestion.apps.size})")
                            }
                        }
                    }
                }
            }

            is SearchSuggestion.HistorySuggestion -> {
                var showHistMenu by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = onExecute,
                            onLongClick = { showHistMenu = true }
                        )
                        .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AppIcons.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = suggestion.item.text,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onFillIntoBar(suggestion.item.text) }) {
                        Icon(
                            imageVector = AppIcons.NorthWest,
                            contentDescription = "填入输入框",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showHistMenu,
                        onDismissRequest = { showHistMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("钉到首屏") },
                            leadingIcon = { Icon(AppIcons.PushPin, null) },
                            onClick = {
                                showHistMenu = false
                                onPinText(suggestion.item.text)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("删除此条历史") },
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = onExecute,
                            onLongClick = { onPinText(suggestion.suggestionText) }
                        )
                        .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AppIcons.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = suggestion.suggestionText,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onFillIntoBar(suggestion.suggestionText) }) {
                        Icon(
                            imageVector = AppIcons.NorthWest,
                            contentDescription = "填入输入框",
                            modifier = Modifier.size(18.dp)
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
    var name by remember(initial) { mutableStateOf(initial.name) }
    var url by remember(initial) { mutableStateOf(initial.url) }
    var tags by remember(initial) { mutableStateOf(initial.tags) }
    var asTrans by remember(initial) { mutableStateOf(isCurrentTranslationProvider) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id > 0L) "编辑搜索引擎" else "添加搜索引擎") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("名称（如 哔哩哔哩）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL 或深链（用 %s 代替搜索词）") },
                    placeholder = { Text("https://...%s 或 bilibili://search?keyword=%s") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("快捷标签（可填多个，空格分隔；留空自动生成拼音）") },
                    placeholder = { Text("如 bl 或 ご") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { asTrans = !asTrans }
                ) {
                    Checkbox(checked = asTrans, onCheckedChange = { asTrans = it })
                    Text("设为默认翻译跳转引擎")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isBlank() || url.isBlank()) {
                        Toast.makeText(context, "名称和 URL 不能为空", Toast.LENGTH_SHORT).show()
                        return@TextButton
                    }
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            url = url.trim(),
                            tags = tags.trim()
                        ),
                        asTrans
                    )
                }
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("取消")
                }
            }
        }
    )
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("super_search", text))
    Toast.makeText(context, "「$text」已复制到剪切板", Toast.LENGTH_SHORT).show()
}
