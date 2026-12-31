package com.sunami.supersearch.ui.screensearch

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.Display
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.sunami.supersearch.SuperSearchApp
import com.sunami.supersearch.i18n.AppStrings
import com.sunami.supersearch.i18n.LocalAppStrings
import com.sunami.supersearch.i18n.withConfiguredAppLocale
import com.sunami.supersearch.model.AppPreferences
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.service.ScreenSearchAccessibilityService
import com.sunami.supersearch.ui.search.SearchActivity
import com.sunami.supersearch.ui.theme.AppIcons
import com.sunami.supersearch.ui.theme.SuperSearchTheme
import com.sunami.supersearch.util.LauncherHelper
import com.sunami.supersearch.util.MlKitLazyInit
import com.sunami.supersearch.util.MlKitModuleSupport
import com.sunami.supersearch.util.SmartEntityHelper
import com.sunami.supersearch.util.VisualTargetRanker
import com.sunami.supersearch.util.WordSegmenter
import com.sunami.supersearch.util.awaitResult
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class OcrTextBox(
    val text: String,
    val bounds: Rect,
)

enum class ScreenVisualLayerMode(val label: String) {
    FOCUS("焦点"),
    ALL_BOXES("全框"),
    HEATMAP_XRAY("热力");

    fun localizedLabel(strings: AppStrings): String = when (this) {
        FOCUS -> strings.screenModeFocus
        ALL_BOXES -> strings.screenModeAllBoxes
        HEATMAP_XRAY -> strings.screenModeHeatmap
    }

    companion object {
        fun fromWireKey(raw: String?): ScreenVisualLayerMode? {
            return when (raw?.trim()?.lowercase(Locale.US)) {
                "focus", "焦点" -> FOCUS
                "all", "all_boxes", "全框" -> ALL_BOXES
                "xray", "heatmap", "heat", "热力" -> HEATMAP_XRAY
                else -> null
            }
        }
    }
}

/**
 * Experiment 2 hierarchy variants for Mode 1 (`焦点`):
 * - [SPOTLIGHT_CUTOUT]: Variant A (default), dims background clutter with a `0.28f` dark scrim
 *   while carving rounded cutouts around Top-3 Focus targets so primary targets shine at 100%
 *   original screenshot luminance.
 * - [SUBTLE_HAIRLINE]: Variant B, keeps full screenshot un-dimmed and relies purely on gold
 *   framing vs `0.11f` frost hairlines.
 */
enum class FocusSpotlightVariant {
    SPOTLIGHT_CUTOUT,
    SUBTLE_HAIRLINE;

    companion object {
        fun fromWireKey(raw: String?): FocusSpotlightVariant? {
            return when (raw?.trim()?.lowercase(Locale.US)) {
                "cutout", "spotlight", "a" -> SPOTLIGHT_CUTOUT
                "hairline", "undimmed", "b" -> SUBTLE_HAIRLINE
                else -> null
            }
        }
    }
}

private fun Rect.toPixelBounds(): VisualTargetRanker.PixelBounds {
    return VisualTargetRanker.PixelBounds(
        left = left,
        top = top,
        right = right,
        bottom = bottom,
    )
}

class ScreenSearchActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MlKitLazyInit.ensureInitialized(this)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        ScreenCaptureBus.reset()

        val initialUriStr = intent?.getStringExtra(EXTRA_IMAGE_URI)
        val initialUri = initialUriStr?.let { Uri.parse(it) }
        val shadeDelayMs = intent?.getLongExtra(EXTRA_DELAY_FOR_SHADE_MS, 0L) ?: 0L
        val autoOpenFullText = intent?.getBooleanExtra(EXTRA_AUTO_OPEN_FULLTEXT_SHEET, false) ?: false
        val initialVisualMode = ScreenVisualLayerMode.fromWireKey(
            intent?.getStringExtra(EXTRA_INITIAL_VISUAL_MODE)
        ) ?: ScreenVisualLayerMode.FOCUS
        val initialSpotlightVariant = FocusSpotlightVariant.fromWireKey(
            intent?.getStringExtra(EXTRA_SPOTLIGHT_VARIANT)
        ) ?: DEFAULT_FOCUS_SPOTLIGHT_VARIANT

        setContent {
            val repo = SuperSearchApp.repo
            val prefs by repo.preferences.collectAsState()
            val providers by repo.providers.collectAsState()

            SuperSearchTheme(darkThemeMode = prefs.darkThemeMode, dynamicColor = prefs.dynamicColor) {
                ScreenSearchScreen(
                    initialImageUri = initialUri,
                    initialDelayMs = shadeDelayMs,
                    prefs = prefs,
                    providers = providers,
                    autoOpenFullTextSheet = autoOpenFullText,
                    initialVisualLayerMode = initialVisualMode,
                    spotlightVariant = initialSpotlightVariant,
                    onSearchQuery = { query ->
                        startActivity(SearchActivity.createQueryIntent(this, query))
                        finish()
                    },
                    onExecuteProviderAction = { provider, query ->
                        LauncherHelper.performSearch(
                            context = this,
                            provider = provider,
                            query = query,
                            prefs = prefs,
                            forceEngineEvenIfUrl = true,
                        )
                        if (prefs.autoCloseAfterSearch) {
                            finish()
                        }
                    },
                    onTranslateQuery = { query ->
                        val transProvider = repo.getTranslationProvider()
                        LauncherHelper.performSearch(
                            context = this,
                            provider = transProvider,
                            query = query,
                            prefs = prefs,
                            forceEngineEvenIfUrl = true
                        )
                        finish()
                    },
                    onClose = { finish() }
                )
            }
        }
    }

    override fun onDestroy() {
        ScreenCaptureBus.reset()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_IMAGE_URI = "extra_image_uri"
        const val EXTRA_DELAY_FOR_SHADE_MS = "extra_delay_for_shade_ms"
        const val EXTRA_AUTO_OPEN_FULLTEXT_SHEET = "extra_auto_open_fulltext_sheet"
        const val EXTRA_INITIAL_VISUAL_MODE = "extra_initial_visual_mode"
        const val EXTRA_SPOTLIGHT_VARIANT = "extra_spotlight_variant"

        const val SPOTLIGHT_SCRIM_ALPHA = 0.28f
        val DEFAULT_FOCUS_SPOTLIGHT_VARIANT = FocusSpotlightVariant.SPOTLIGHT_CUTOUT

        fun createImageUriIntent(context: Context, uri: Uri): Intent {
            return Intent(context, ScreenSearchActivity::class.java).apply {
                putExtra(EXTRA_IMAGE_URI, uri.toString())
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ScreenSearchScreen(
    initialImageUri: Uri?,
    initialDelayMs: Long,
    prefs: AppPreferences,
    providers: List<SearchProviderEntity>,
    autoOpenFullTextSheet: Boolean,
    initialVisualLayerMode: ScreenVisualLayerMode = ScreenVisualLayerMode.FOCUS,
    spotlightVariant: FocusSpotlightVariant = ScreenSearchActivity.DEFAULT_FOCUS_SPOTLIGHT_VARIANT,
    onSearchQuery: (String) -> Unit,
    onExecuteProviderAction: (SearchProviderEntity, String) -> Unit,
    onTranslateQuery: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val captureState by ScreenCaptureBus.state.collectAsState()

    var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var ocrBoxes by remember { mutableStateOf<List<OcrTextBox>>(emptyList()) }
    var focusTargets by remember { mutableStateOf<List<VisualTargetRanker.FocusTarget>>(emptyList()) }
    var boxDiagnostics by remember { mutableStateOf<List<VisualTargetRanker.BoxDiagnostic>>(emptyList()) }
    var survivingBoxCount by remember { mutableIntStateOf(0) }
    var rankElapsedMicros by remember { mutableLongStateOf(0L) }
    var isRunningOcr by remember { mutableStateOf(false) }
    var ocrError by remember { mutableStateOf<String?>(null) }
    var activeSegmentSource by remember { mutableStateOf<String?>(null) }
    var selectedBoxIndex by remember { mutableStateOf<Int?>(null) }
    var visualLayerMode by remember { mutableStateOf(initialVisualLayerMode) }
    var ocrLockGeneration by remember { mutableIntStateOf(0) }

    // 100 ms critically-damped mechanical lock-in settle (zero bounce, read only in DrawScope)
    val lockInAnim = remember { Animatable(1f) }
    LaunchedEffect(ocrLockGeneration) {
        if (ocrLockGeneration > 0) {
            lockInAnim.snapTo(0f)
            lockInAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 2400f,
                    visibilityThreshold = 0.002f,
                )
            )
        }
    }

    val recognizer = remember {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    LaunchedEffect(recognizer) {
        MlKitModuleSupport.ensureOcrModuleInstalled(context, recognizer)
    }

    DisposableEffect(Unit) {
        onDispose {
            recognizer.close()
        }
    }

    suspend fun runLocalOcr(
        bitmap: Bitmap,
        captureLatencyMs: Double = 0.0,
        sourceLabel: String = "IMAGE_URI",
    ) {
        currentBitmap = bitmap
        isRunningOcr = true
        ocrError = null
        selectedBoxIndex = null
        focusTargets = emptyList()
        boxDiagnostics = emptyList()
        survivingBoxCount = 0
        val ocrStartNs = SystemClock.elapsedRealtimeNanos()
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val visionText = recognizer.process(image).awaitResult()
            val boxes = ArrayList<OcrTextBox>()
            var totalChars = 0
            for (block in visionText.textBlocks) {
                for (line in block.lines) {
                    val rect = line.boundingBox
                    val txt = line.text.trim()
                    if (rect != null && txt.isNotEmpty()) {
                        boxes.add(OcrTextBox(text = txt, bounds = rect))
                        totalChars += txt.length
                    }
                }
            }
            val ocrMs = (SystemClock.elapsedRealtimeNanos() - ocrStartNs) / 1_000_000.0

            // Sub-millisecond offline Visual Salience + Entity Ranker (< 0.3 ms, 0 B APK bloat)
            val rankInputs = boxes.mapIndexed { idx, b ->
                VisualTargetRanker.InputOcrBox(
                    index = idx,
                    text = b.text,
                    bounds = b.bounds.toPixelBounds(),
                )
            }
            val rankResult = VisualTargetRanker.rank(
                boxes = rankInputs,
                screenWidth = bitmap.width,
                screenHeight = bitmap.height,
                providers = providers,
                defaultProviderId = prefs.defaultProviderId,
                maxTargets = 3,
            )
            focusTargets = rankResult.targets
            boxDiagnostics = rankResult.diagnostics
            survivingBoxCount = rankResult.survivingCandidateCount
            rankElapsedMicros = rankResult.elapsedMicros

            Log.i(
                "SuperSearchCapture",
                String.format(
                    Locale.US,
                    "ocr_done source=%s capture_ms=%.2f ocr_ms=%.2f rank_us=%d e2e_ms=%.2f boxes=%d surviving=%d topBand=%d focus=%d top1=%s chars=%d nlp_backend=%s",
                    sourceLabel,
                    captureLatencyMs,
                    ocrMs,
                    rankResult.elapsedMicros,
                    captureLatencyMs + ocrMs + (rankResult.elapsedMicros / 1000.0),
                    boxes.size,
                    rankResult.survivingCandidateCount,
                    rankResult.topToolbarBandSurvivorCount,
                    rankResult.targets.size,
                    rankResult.targets.firstOrNull()?.actionChipLabel.orEmpty(),
                    totalChars,
                    WordSegmenter.activeBackendName()
                )
            )
            ocrBoxes = boxes
            if (boxes.isNotEmpty()) {
                ocrLockGeneration++
            }
            if (boxes.isEmpty()) {
                Toast.makeText(context.withConfiguredAppLocale(), strings.ocrNoTextFoundToast, Toast.LENGTH_SHORT).show()
            } else if (autoOpenFullTextSheet) {
                activeSegmentSource = boxes.joinToString("\n") { it.text }
            }
        } catch (e: Exception) {
            val ocrMs = (SystemClock.elapsedRealtimeNanos() - ocrStartNs) / 1_000_000.0
            val friendly = MlKitModuleSupport.formatOcrFailureMessage(e)
            Log.w("SuperSearchCapture", "ocr_failed elapsedMs=${"%.2f".format(Locale.US, ocrMs)}: ${e.message}")
            ocrError = friendly
            Toast.makeText(
                context,
                friendly,
                if (MlKitModuleSupport.IS_GMS_UNBUNDLED) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
            ).show()
        } finally {
            isRunningOcr = false
        }
    }

    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            val svcIntent = Intent(context, ScreenCaptureService::class.java).apply {
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, res.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, res.data)
            }
            ContextCompat.startForegroundService(context, svcIntent)
        } else {
            Toast.makeText(context.withConfiguredAppLocale(), strings.capturePermissionDeniedToast, Toast.LENGTH_SHORT).show()
            if (currentBitmap == null) onClose()
        }
    }

    fun launchMediaProjectionConsent() {
        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(mgr.createScreenCaptureIntent())
    }

    fun requestScreenCapture(isManualRefresh: Boolean = false) {
        if (prefs.preferZeroPopupCapture && ScreenSearchAccessibilityService.isServiceConnected()) {
            scope.launch {
                if (isManualRefresh && currentBitmap != null) {
                    currentBitmap = null
                    ocrBoxes = emptyList()
                    focusTargets = emptyList()
                    boxDiagnostics = emptyList()
                    survivingBoxCount = 0
                    ocrError = null
                    selectedBoxIndex = null
                    activeSegmentSource = null
                    delay(90L)
                }
                if (!ScreenSearchAccessibilityService.captureScreenToBus(Display.DEFAULT_DISPLAY)) {
                    launchMediaProjectionConsent()
                }
            }
        } else {
            launchMediaProjectionConsent()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        val src = ImageDecoder.createSource(context.contentResolver, uri)
                        ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        }
                    }.getOrNull()
                }
                if (bmp != null) {
                    runLocalOcr(bmp)
                } else {
                    Toast.makeText(context.withConfiguredAppLocale(), strings.cannotDecodeImageToast, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(captureState) {
        when (val st = captureState) {
            is ScreenCaptureBus.State.Ready -> runLocalOcr(
                bitmap = st.bitmap,
                captureLatencyMs = st.captureLatencyMs,
                sourceLabel = st.source.name
            )
            is ScreenCaptureBus.State.FallbackToMediaProjection -> {
                launchMediaProjectionConsent()
            }
            is ScreenCaptureBus.State.Error -> {
                Toast.makeText(context, st.message, Toast.LENGTH_SHORT).show()
                if (currentBitmap == null) onClose()
            }
            else -> Unit
        }
    }

    LaunchedEffect(initialImageUri) {
        if (initialImageUri != null) {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    val src = if (initialImageUri.scheme.equals("file", ignoreCase = true)) {
                        ImageDecoder.createSource(java.io.File(requireNotNull(initialImageUri.path)))
                    } else {
                        ImageDecoder.createSource(context.contentResolver, initialImageUri)
                    }
                    ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                }.getOrNull()
            }
            if (bmp != null) {
                runLocalOcr(bmp)
            } else {
                requestScreenCapture()
            }
        } else {
            if (initialDelayMs > 0L) delay(initialDelayMs)
            requestScreenCapture()
        }
    }

    fun executeFocusAction(target: VisualTargetRanker.FocusTarget) {
        val payload = target.actionPayload.ifBlank { target.rawText }.trim()
        if (payload.isEmpty()) {
            if (target.rawText.isNotBlank()) {
                activeSegmentSource = target.rawText
            }
            return
        }
        if (target.actionKind == VisualTargetRanker.FocusActionKind.COPY || target.matchedProvider == null) {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("sss_focus", payload))
            val copiedToast = String.format(Locale.ROOT, strings.screenCopiedPrefixTemplate, payload.take(36))
            Toast.makeText(context.withConfiguredAppLocale(), copiedToast, Toast.LENGTH_SHORT).show()
            if (prefs.autoCloseAfterSearch) {
                onClose()
            }
        } else {
            onExecuteProviderAction(target.matchedProvider, payload)
        }
    }

    // Stay 100% transparent until screenshot frame is captured so zero-popup capture never tints the screen!
    val showDarkOverlay = currentBitmap != null || isRunningOcr || ocrError != null
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (showDarkOverlay) Color(0xFF0A0D12) else Color.Transparent)
    ) {
        val bmp = currentBitmap
        if (bmp != null) {
            val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
            val focusByBoxIdx = remember(focusTargets) {
                focusTargets.filter { it.boxIndex >= 0 }.associateBy { it.boxIndex }
            }
            val textMeasurer = rememberTextMeasurer()
            val scrimPath = remember { Path() }
            val cutoutPath = remember { Path() }

            // Non-occluded 3-zone vertical stage:
            // [1] Compact Top Bar -> [2] Fitted Screenshot Canvas Stage (weight 1f) -> [3] Bottom Focus Card.
            // Guarantees 0.0% UI occlusion over every pixel and every OCR text box on the screenshot.
            Column(modifier = Modifier.fillMaxSize()) {
                ScreenSearchTopBar(
                    ocrBoxCount = ocrBoxes.size,
                    selectedMode = visualLayerMode,
                    onSelectMode = { mode ->
                        visualLayerMode = mode
                        if (mode == ScreenVisualLayerMode.FOCUS && focusTargets.isNotEmpty()) {
                            ocrLockGeneration++
                        }
                    },
                    onOpenFullText = {
                        if (ocrBoxes.isNotEmpty()) {
                            activeSegmentSource = ocrBoxes.joinToString("\n") { it.text }
                        }
                    },
                    onPickPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRecapture = { requestScreenCapture(isManualRefresh = true) },
                    onClose = onClose,
                )

                // Middle Non-Occluded Screenshot Stage
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    val accentColor = MaterialTheme.colorScheme.primary
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(ocrBoxes, focusTargets, boxDiagnostics, bmp) {
                                detectTapGestures { tapOffset ->
                                    if (size.width <= 0 || size.height <= 0) return@detectTapGestures
                                    val fit = VisualTargetRanker.computeStageFitTransform(
                                        stageWidthPx = size.width.toFloat(),
                                        stageHeightPx = size.height.toFloat(),
                                        bitmapWidthPx = bmp.width,
                                        bitmapHeightPx = bmp.height,
                                    )
                                    if (!fit.isInsideDrawnImage(tapOffset.x, tapOffset.y, slopPx = 14f)) {
                                        return@detectTapGestures
                                    }
                                    val bmpX = fit.stageToBitmapX(tapOffset.x)
                                    val bmpY = fit.stageToBitmapY(tapOffset.y)

                                    // Priority 1: Top-3 Focus boxes so surrounding clutter never hijacks taps
                                    val focusHit = focusTargets.firstOrNull { target ->
                                        val b = target.bounds
                                        bmpX in (b.left - 14)..(b.right + 14) &&
                                            bmpY in (b.top - 14)..(b.bottom + 14)
                                    }
                                    if (focusHit != null && focusHit.rawText.isNotBlank()) {
                                        if (focusHit.boxIndex >= 0) selectedBoxIndex = focusHit.boxIndex
                                        activeSegmentSource = focusHit.rawText
                                        return@detectTapGestures
                                    }

                                    // Priority 2: Surviving non-suppressed OCR text boxes
                                    var hitIdx = -1
                                    for (idx in ocrBoxes.indices) {
                                        val diag = boxDiagnostics.getOrNull(idx)
                                        if (diag != null && diag.isSuppressed) continue
                                        val b = ocrBoxes[idx].bounds
                                        if (bmpX in (b.left - 12)..(b.right + 12) &&
                                            bmpY in (b.top - 12)..(b.bottom + 12)
                                        ) {
                                            hitIdx = idx
                                            break
                                        }
                                    }

                                    // Priority 3: Fallback direct tap on suppressed boxes (exact bounds + 4px)
                                    if (hitIdx < 0) {
                                        for (idx in ocrBoxes.indices) {
                                            val b = ocrBoxes[idx].bounds
                                            if (bmpX in (b.left - 4)..(b.right + 4) &&
                                                bmpY in (b.top - 4)..(b.bottom + 4)
                                            ) {
                                                hitIdx = idx
                                                break
                                            }
                                        }
                                    }

                                    if (hitIdx >= 0) {
                                        selectedBoxIndex = hitIdx
                                        activeSegmentSource = ocrBoxes[hitIdx].text
                                    }
                                }
                            }
                    ) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = strings.cdCapturedScreenImage,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        )

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (size.width <= 0f || size.height <= 0f) return@Canvas
                            val fit = VisualTargetRanker.computeStageFitTransform(
                                stageWidthPx = size.width,
                                stageHeightPx = size.height,
                                bitmapWidthPx = bmp.width,
                                bitmapHeightPx = bmp.height,
                            )
                            val lockProgress = lockInAnim.value.coerceIn(0f, 1f)

                            when (visualLayerMode) {
                                ScreenVisualLayerMode.FOCUS -> drawFocusHierarchyLayer(
                                    fit = fit,
                                    ocrBoxes = ocrBoxes,
                                    boxDiagnostics = boxDiagnostics,
                                    focusTargets = focusTargets,
                                    focusByBoxIdx = focusByBoxIdx,
                                    selectedBoxIndex = selectedBoxIndex,
                                    spotlightVariant = spotlightVariant,
                                    lockProgress = lockProgress,
                                    accentColor = accentColor,
                                    scrimPath = scrimPath,
                                    cutoutPath = cutoutPath,
                                )

                                ScreenVisualLayerMode.ALL_BOXES -> drawAllBoxesLayer(
                                    fit = fit,
                                    ocrBoxes = ocrBoxes,
                                    boxDiagnostics = boxDiagnostics,
                                    focusTargets = focusTargets,
                                    focusByBoxIdx = focusByBoxIdx,
                                    selectedBoxIndex = selectedBoxIndex,
                                    accentColor = accentColor,
                                )

                                ScreenVisualLayerMode.HEATMAP_XRAY -> drawSalienceXrayLayer(
                                    fit = fit,
                                    ocrBoxes = ocrBoxes,
                                    boxDiagnostics = boxDiagnostics,
                                    selectedBoxIndex = selectedBoxIndex,
                                    textMeasurer = textMeasurer,
                                    strings = strings,
                                )
                            }

                            // Subtle stage border framing the fitted screenshot bounds
                            drawRect(
                                color = Color(0x26FFFFFF),
                                topLeft = Offset(fit.offsetX, fit.offsetY),
                                size = Size(fit.drawnWidth, fit.drawnHeight),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }

                    if (isRunningOcr) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xE6131720),
                            border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.2.dp,
                                    color = Color(0xFFFFC107)
                                )
                                Text(
                                    text = strings.ocrRecognizingLabel,
                                    color = Color(0xFFE6ECF5),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }

                // Bottom Non-Occluded Action / Error Slot (stays mounted while BottomSheet is open so stage never jumps)
                if (!isRunningOcr && ocrError != null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        tonalElevation = 6.dp,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = ocrError.orEmpty(),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = {
                                    scope.launch { runLocalOcr(bmp) }
                                }
                            ) {
                                Icon(AppIcons.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text(strings.actionRetry)
                            }
                        }
                    }
                } else if (!isRunningOcr && ocrBoxes.isNotEmpty()) {
                    FocusRecommendationOverlayCard(
                        focusTargets = focusTargets,
                        totalBoxCount = ocrBoxes.size,
                        survivingBoxCount = survivingBoxCount,
                        rankElapsedMicros = rankElapsedMicros,
                        visualLayerMode = visualLayerMode,
                        onExecuteTarget = { executeFocusAction(it) },
                        onSegmentTarget = { target ->
                            if (target.boxIndex >= 0) selectedBoxIndex = target.boxIndex
                            if (target.rawText.isNotBlank()) {
                                activeSegmentSource = target.rawText
                            }
                        },
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .fillMaxWidth()
                    )
                } else {
                    Spacer(modifier = Modifier.navigationBarsPadding().height(8.dp))
                }
            }
        } else if (isRunningOcr) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text(
                    text = strings.ocrRecognizingLabel,
                    color = Color.White
                )
            }
        }
    }

    // BigBang Word Segmentation Bottom Sheet
    if (activeSegmentSource != null) {
        val rawText = activeSegmentSource.orEmpty()
        var fineGrained by remember(rawText) { mutableStateOf(false) }
        val tokens = remember(rawText, fineGrained) {
            WordSegmenter.segment(rawText, fineGrained = fineGrained)
        }
        var smartEntities by remember(rawText) {
            mutableStateOf(WordSegmenter.detectEntities(rawText))
        }
        LaunchedEffect(rawText) {
            smartEntities = SmartEntityHelper.extractMergedEntities(context, rawText)
        }
        val selectedIndices = remember(tokens) {
            mutableStateListOf<Int>().apply {
                addAll(tokens.indices)
            }
        }
        var editableQuery by remember(tokens) {
            mutableStateOf(rawText)
        }

        fun rebuildFromSelection() {
            val ordered = selectedIndices.sorted()
            val sb = StringBuilder()
            for (idx in ordered) {
                val tok = tokens.getOrNull(idx) ?: continue
                if (sb.isNotEmpty() && tok.first().isLetterOrDigit() && sb.last().isLetterOrDigit() &&
                    tok.first().code < 128 && sb.last().code < 128
                ) {
                    sb.append(' ')
                }
                sb.append(tok)
            }
            editableQuery = sb.toString()
        }

        ModalBottomSheet(onDismissRequest = { activeSegmentSource = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.segmentSheetTitle, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { fineGrained = !fineGrained }) {
                            Text(if (fineGrained) strings.segmentSwitchToPhrase else strings.segmentSwitchToChar)
                        }
                        TextButton(onClick = {
                            if (selectedIndices.size == tokens.size) {
                                selectedIndices.clear()
                            } else {
                                selectedIndices.clear()
                                selectedIndices.addAll(tokens.indices)
                            }
                            rebuildFromSelection()
                        }) {
                            Icon(AppIcons.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text(if (selectedIndices.size == tokens.size) strings.actionClear else strings.actionSelectAll)
                        }
                    }
                }

                if (smartEntities.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.segmentSmartEntityHeader,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            smartEntities.distinctBy { "${it.kind}:${it.text}" }.forEach { entity ->
                                val kindLabel = when (entity.kind) {
                                    WordSegmenter.EntityKind.URL -> strings.entityUrl
                                    WordSegmenter.EntityKind.DEEP_LINK -> strings.entityDeepLink
                                    WordSegmenter.EntityKind.EMAIL -> strings.entityEmail
                                    WordSegmenter.EntityKind.PHONE -> strings.entityPhone
                                    WordSegmenter.EntityKind.TRACKING_CODE -> strings.entityTrackingCode
                                    WordSegmenter.EntityKind.VERSION_OR_IP -> strings.entityVersionOrIp
                                    WordSegmenter.EntityKind.ADDRESS -> strings.entityAddress
                                }
                                AssistChip(
                                    onClick = {
                                        selectedIndices.clear()
                                        tokens.forEachIndexed { idx, tok ->
                                            if (tok == entity.text) {
                                                selectedIndices.add(idx)
                                            }
                                        }
                                        editableQuery = entity.text
                                    },
                                    label = {
                                        Text(
                                            text = "$kindLabel: ${entity.text.take(28)}" +
                                                if (entity.text.length > 28) "…" else ""
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tokens.forEachIndexed { idx, token ->
                        val isSelected = idx in selectedIndices
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) selectedIndices.remove(idx) else selectedIndices.add(idx)
                                rebuildFromSelection()
                            },
                            label = { Text(token) }
                        )
                    }
                }

                OutlinedTextField(
                    value = editableQuery,
                    onValueChange = { editableQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings.segmentCombinedTextFieldLabel) },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        modifier = Modifier.weight(1f),
                        enabled = editableQuery.isNotBlank(),
                        onClick = {
                            val q = editableQuery.trim()
                            activeSegmentSource = null
                            onSearchQuery(q)
                        }
                    ) {
                        Icon(AppIcons.Search, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text(strings.actionSearch)
                    }

                    FilledTonalButton(
                        enabled = editableQuery.isNotBlank(),
                        onClick = {
                            val q = editableQuery.trim()
                            activeSegmentSource = null
                            onTranslateQuery(q)
                        }
                    ) {
                        Icon(AppIcons.Translate, contentDescription = null)
                        Spacer(Modifier.size(4.dp))
                        Text(strings.actionTranslate)
                    }

                    OutlinedButton(
                        enabled = editableQuery.isNotBlank(),
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("ocr", editableQuery.trim()))
                            Toast.makeText(context.withConfiguredAppLocale(), strings.actionCopied, Toast.LENGTH_SHORT).show()
                            activeSegmentSource = null
                            onClose()
                        }
                    ) {
                        Icon(AppIcons.ContentCopy, contentDescription = null)
                        Spacer(Modifier.size(4.dp))
                        Text(strings.actionCopy)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun ScreenSearchTopBar(
    ocrBoxCount: Int,
    selectedMode: ScreenVisualLayerMode,
    onSelectMode: (ScreenVisualLayerMode) -> Unit,
    onOpenFullText: () -> Unit,
    onPickPhoto: () -> Unit,
    onRecapture: () -> Unit,
    onClose: () -> Unit,
) {
    val strings = LocalAppStrings.current
    Surface(
        color = Color(0xF510131A),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactBarIconButton(
                    icon = AppIcons.Close,
                    contentDescription = strings.actionExit,
                    onClick = onClose,
                )

                // 3-Mode Visual Layer Segmented Switcher: 焦点 | 全框 | 热力
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = Color(0xFF171B24),
                    border = BorderStroke(1.dp, Color(0x24FFFFFF)),
                ) {
                    Row(
                        modifier = Modifier.padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ScreenVisualLayerMode.entries.forEach { mode ->
                            val isSelected = mode == selectedMode
                            val activeBg = when (mode) {
                                ScreenVisualLayerMode.FOCUS -> Color(0x33FFC107)
                                ScreenVisualLayerMode.ALL_BOXES -> Color(0x2E94A3B8)
                                ScreenVisualLayerMode.HEATMAP_XRAY -> Color(0x33FB923C)
                            }
                            val activeBorder = when (mode) {
                                ScreenVisualLayerMode.FOCUS -> Color(0x99FFC107)
                                ScreenVisualLayerMode.ALL_BOXES -> Color(0x8094A3B8)
                                ScreenVisualLayerMode.HEATMAP_XRAY -> Color(0x99FB923C)
                            }
                            val activeText = when (mode) {
                                ScreenVisualLayerMode.FOCUS -> Color(0xFFFFE082)
                                ScreenVisualLayerMode.ALL_BOXES -> Color(0xFFF1F5F9)
                                ScreenVisualLayerMode.HEATMAP_XRAY -> Color(0xFFFFCC80)
                            }
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (isSelected) activeBg else Color.Transparent,
                                border = if (isSelected) BorderStroke(1.dp, activeBorder) else null,
                                modifier = Modifier.clickable { onSelectMode(mode) }
                            ) {
                                Text(
                                    text = mode.localizedLabel(strings),
                                    color = if (isSelected) activeText else Color(0xFF9BA5B4),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (ocrBoxCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = Color(0xFF1C212D),
                        border = BorderStroke(1.dp, Color(0x2BFFFFFF)),
                        modifier = Modifier
                            .height(34.dp)
                            .clickable { onOpenFullText() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.TextFields,
                                contentDescription = null,
                                tint = Color(0xFFD5DCE6),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = strings.formatScreenSegmentCount(ocrBoxCount),
                                color = Color(0xFFE6ECF5),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 11.5.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                CompactBarIconButton(
                    icon = AppIcons.PhotoLibrary,
                    contentDescription = strings.cdPickPhotoOcr,
                    onClick = onPickPhoto,
                )

                CompactBarIconButton(
                    icon = AppIcons.Refresh,
                    contentDescription = strings.cdRecaptureScreen,
                    onClick = onRecapture,
                )
            }
            HorizontalDivider(thickness = 1.dp, color = Color(0x1CFFFFFF))
        }
    }
}

@Composable
private fun CompactBarIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = Color(0xFF1C212D),
        border = BorderStroke(1.dp, Color(0x26FFFFFF)),
        modifier = Modifier
            .size(34.dp)
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color(0xFFE2E8F0),
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

private fun DrawScope.drawFocusHierarchyLayer(
    fit: VisualTargetRanker.StageFitTransform,
    ocrBoxes: List<OcrTextBox>,
    boxDiagnostics: List<VisualTargetRanker.BoxDiagnostic>,
    focusTargets: List<VisualTargetRanker.FocusTarget>,
    focusByBoxIdx: Map<Int, VisualTargetRanker.FocusTarget>,
    selectedBoxIndex: Int?,
    spotlightVariant: FocusSpotlightVariant,
    lockProgress: Float,
    accentColor: Color,
    scrimPath: Path,
    cutoutPath: Path,
) {
    val primaryGold = Color(0xFFFFC107)
    val secondaryGold = Color(0xFFFFB300)
    val lockScale = 1.06f - 0.06f * lockProgress
    val cornerRadiusPx = 8.dp.toPx()

    // Variant A (Spotlight Cutout): dim non-focus regions by 0.28f while keeping Top-3 cutouts at 100% luminance
    if (spotlightVariant == FocusSpotlightVariant.SPOTLIGHT_CUTOUT && focusTargets.isNotEmpty()) {
        scrimPath.reset()
        scrimPath.addRect(
            ComposeRect(
                left = fit.offsetX,
                top = fit.offsetY,
                right = fit.offsetX + fit.drawnWidth,
                bottom = fit.offsetY + fit.drawnHeight,
            )
        )
        for (target in focusTargets) {
            val padPx = if (target.rank == 1) 4.dp.toPx() else 2.5.dp.toPx()
            val baseW = target.bounds.width * fit.scale + padPx * 2f
            val baseH = target.bounds.height * fit.scale + padPx * 2f
            val cx = fit.bitmapToStageX(target.bounds.centerX.toFloat())
            val cy = fit.bitmapToStageY(target.bounds.centerY.toFloat())
            val animW = baseW * lockScale
            val animH = baseH * lockScale
            val rect = ComposeRect(
                left = (cx - animW * 0.5f).coerceAtLeast(fit.offsetX),
                top = (cy - animH * 0.5f).coerceAtLeast(fit.offsetY),
                right = (cx + animW * 0.5f).coerceAtMost(fit.offsetX + fit.drawnWidth),
                bottom = (cy + animH * 0.5f).coerceAtMost(fit.offsetY + fit.drawnHeight),
            )
            if (rect.width > 1f && rect.height > 1f) {
                cutoutPath.reset()
                cutoutPath.addRoundRect(RoundRect(rect, CornerRadius(cornerRadiusPx)))
                scrimPath.op(scrimPath, cutoutPath, PathOperation.Difference)
            }
        }
        drawPath(
            path = scrimPath,
            color = Color(0xFF06080D).copy(
                alpha = ScreenSearchActivity.SPOTLIGHT_SCRIM_ALPHA * lockProgress
            )
        )
    }

    // Tier 3: Surviving non-focus boxes as ultra-subtle low-glare frost hairlines (0.11f stroke, 0.0f fill),
    // lighting up crisply (0.85f) immediately when tapped/selected! Suppressed chrome stays hidden unless tapped.
    val microCorner = CornerRadius(5.dp.toPx())
    val hairlineStroke = Stroke(width = 1.dp.toPx())
    val selectedStroke = Stroke(width = 2.2.dp.toPx())

    ocrBoxes.forEachIndexed { idx, box ->
        if (idx in focusByBoxIdx) return@forEachIndexed
        val isSelected = idx == selectedBoxIndex
        val diag = boxDiagnostics.getOrNull(idx)
        if (!isSelected && diag != null && diag.isSuppressed) return@forEachIndexed

        val left = fit.bitmapToStageX(box.bounds.left.toFloat())
        val top = fit.bitmapToStageY(box.bounds.top.toFloat())
        val w = box.bounds.width() * fit.scale
        val h = box.bounds.height() * fit.scale

        if (isSelected) {
            drawRoundRect(
                color = accentColor.copy(alpha = 0.22f),
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = microCorner,
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.85f),
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = microCorner,
                style = selectedStroke,
            )
        } else {
            drawRoundRect(
                color = Color(0xFFF1F5F9).copy(alpha = 0.11f),
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = microCorner,
                style = hairlineStroke,
            )
        }
    }

    // Tier 1 & Tier 2: Top-3 Focus targets with amber-gold framing, dual-layer contrast backing,
    // corner reticle brackets, and 100 ms mechanical lock-in settle + subtle scan wave.
    focusTargets.asReversed().forEach { target ->
        val isPrimary = target.rank == 1
        val isSelected = target.boxIndex >= 0 && target.boxIndex == selectedBoxIndex
        val padPx = if (isPrimary) 4.dp.toPx() else 2.5.dp.toPx()

        val baseW = target.bounds.width * fit.scale + padPx * 2f
        val baseH = target.bounds.height * fit.scale + padPx * 2f
        val cx = fit.bitmapToStageX(target.bounds.centerX.toFloat())
        val cy = fit.bitmapToStageY(target.bounds.centerY.toFloat())
        val animW = baseW * lockScale
        val animH = baseH * lockScale
        val left = cx - animW * 0.5f
        val top = cy - animH * 0.5f

        val strokeColor = if (isPrimary) primaryGold else secondaryGold.copy(alpha = 0.88f)
        val fillAlpha = when {
            isSelected -> 0.22f
            spotlightVariant == FocusSpotlightVariant.SPOTLIGHT_CUTOUT -> if (isPrimary) 0.04f else 0.02f
            isPrimary -> 0.14f
            else -> 0.08f
        }

        if (fillAlpha > 0f) {
            drawRoundRect(
                color = strokeColor.copy(alpha = fillAlpha),
                topLeft = Offset(left, top),
                size = Size(animW, animH),
                cornerRadius = CornerRadius(cornerRadiusPx),
            )
        }

        // Dark local-contrast backing stroke so gold frame reads crisply even on pure-white backgrounds
        val frameWidthPx = if (isPrimary) 1.7.dp.toPx() else 1.3.dp.toPx()
        drawRoundRect(
            color = Color(0x66000000),
            topLeft = Offset(left, top),
            size = Size(animW, animH),
            cornerRadius = CornerRadius(cornerRadiusPx),
            style = Stroke(width = frameWidthPx + 1.4.dp.toPx())
        )
        drawRoundRect(
            color = strokeColor.copy(alpha = if (isPrimary) 0.72f else 0.58f),
            topLeft = Offset(left, top),
            size = Size(animW, animH),
            cornerRadius = CornerRadius(cornerRadiusPx),
            style = Stroke(width = frameWidthPx)
        )

        // Crisp mechanical corner reticle brackets
        drawCornerReticleBrackets(
            left = left,
            top = top,
            width = animW,
            height = animH,
            color = strokeColor,
            strokeWidthPx = if (isPrimary) 2.8.dp.toPx() else 2.1.dp.toPx(),
        )

        // Transient 100 ms subtle lock-in scan wave (vanishes completely once settled at lockProgress == 1f)
        if (lockProgress < 0.99f && animH > 4f) {
            val scanY = top + animH * lockProgress
            val waveAlpha = (1f - lockProgress) * (if (isPrimary) 0.58f else 0.38f)
            drawLine(
                color = Color(0xFFFFECB3).copy(alpha = waveAlpha),
                start = Offset(left + 4.dp.toPx(), scanY),
                end = Offset((left + animW - 4.dp.toPx()).coerceAtLeast(left + 4.dp.toPx()), scanY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawCornerReticleBrackets(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    color: Color,
    strokeWidthPx: Float,
) {
    val right = left + width
    val bottom = top + height
    val arm = minOf(10.dp.toPx(), width * 0.25f, height * 0.38f).coerceAtLeast(3.5.dp.toPx())

    // Top-left
    drawLine(color, Offset(left, top + arm), Offset(left, top), strokeWidthPx, StrokeCap.Round)
    drawLine(color, Offset(left, top), Offset(left + arm, top), strokeWidthPx, StrokeCap.Round)
    // Top-right
    drawLine(color, Offset(right - arm, top), Offset(right, top), strokeWidthPx, StrokeCap.Round)
    drawLine(color, Offset(right, top), Offset(right, top + arm), strokeWidthPx, StrokeCap.Round)
    // Bottom-left
    drawLine(color, Offset(left, bottom - arm), Offset(left, bottom), strokeWidthPx, StrokeCap.Round)
    drawLine(color, Offset(left, bottom), Offset(left + arm, bottom), strokeWidthPx, StrokeCap.Round)
    // Bottom-right
    drawLine(color, Offset(right - arm, bottom), Offset(right, bottom), strokeWidthPx, StrokeCap.Round)
    drawLine(color, Offset(right, bottom), Offset(right, bottom - arm), strokeWidthPx, StrokeCap.Round)
}

private fun DrawScope.drawAllBoxesLayer(
    fit: VisualTargetRanker.StageFitTransform,
    ocrBoxes: List<OcrTextBox>,
    boxDiagnostics: List<VisualTargetRanker.BoxDiagnostic>,
    focusTargets: List<VisualTargetRanker.FocusTarget>,
    focusByBoxIdx: Map<Int, VisualTargetRanker.FocusTarget>,
    selectedBoxIndex: Int?,
    accentColor: Color,
) {
    val primaryGold = Color(0xFFFFC107)
    val secondaryGold = Color(0xFFFFB300)
    val boxCorner = CornerRadius(6.dp.toPx())

    // Clean medium-contrast slate-ice outlines for every recognized box (zero harsh neon cyan)
    ocrBoxes.forEachIndexed { idx, box ->
        if (idx in focusByBoxIdx) return@forEachIndexed
        val left = fit.bitmapToStageX(box.bounds.left.toFloat())
        val top = fit.bitmapToStageY(box.bounds.top.toFloat())
        val w = box.bounds.width() * fit.scale
        val h = box.bounds.height() * fit.scale
        val isSelected = idx == selectedBoxIndex
        val isSuppressed = boxDiagnostics.getOrNull(idx)?.isSuppressed == true

        val fillColor = when {
            isSelected -> accentColor.copy(alpha = 0.28f)
            isSuppressed -> Color(0x1264748B)
            else -> Color(0x1894A3B8)
        }
        val borderColor = when {
            isSelected -> Color.White.copy(alpha = 0.90f)
            isSuppressed -> Color(0xFF94A3B8).copy(alpha = 0.36f)
            else -> Color(0xFFCBD5E1).copy(alpha = 0.68f)
        }
        val strokeWidth = if (isSelected) 2.3.dp.toPx() else if (isSuppressed) 1.0.dp.toPx() else 1.3.dp.toPx()

        drawRoundRect(
            color = fillColor,
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = boxCorner
        )
        if (!isSuppressed) {
            drawRoundRect(
                color = Color(0x40000000),
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = boxCorner,
                style = Stroke(width = strokeWidth + 1.dp.toPx())
            )
        }
        drawRoundRect(
            color = borderColor,
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = boxCorner,
            style = Stroke(width = strokeWidth)
        )
    }

    // Top-3 Focus targets remain distinctly amber-gold
    focusTargets.asReversed().forEach { target ->
        val isPrimary = target.rank == 1
        val padPx = if (isPrimary) 4.dp.toPx() else 2.dp.toPx()
        val left = fit.bitmapToStageX(target.bounds.left.toFloat()) - padPx
        val top = fit.bitmapToStageY(target.bounds.top.toFloat()) - padPx
        val w = target.bounds.width * fit.scale + padPx * 2f
        val h = target.bounds.height * fit.scale + padPx * 2f
        val isSelected = target.boxIndex >= 0 && target.boxIndex == selectedBoxIndex
        val strokeColor = if (isPrimary) primaryGold else secondaryGold.copy(alpha = 0.90f)

        drawRoundRect(
            color = strokeColor.copy(alpha = if (isSelected) 0.28f else if (isPrimary) 0.18f else 0.12f),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(8.dp.toPx())
        )
        drawRoundRect(
            color = Color(0x66000000),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(8.dp.toPx()),
            style = Stroke(width = (if (isPrimary) 2.6.dp else 2.0.dp).toPx() + 1.2.dp.toPx())
        )
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(8.dp.toPx()),
            style = Stroke(width = if (isPrimary) 2.6.dp.toPx() else 2.0.dp.toPx())
        )
    }
}

private fun salienceHeatColor(normScore: Float): Color {
    val t = normScore.coerceIn(0f, 1f)
    val lowSlate = Color(0xFF5B708B)
    val midCopper = Color(0xFFD9822B)
    val peakAmber = Color(0xFFFFCA28)
    return if (t < 0.55f) {
        lerp(lowSlate, midCopper, t / 0.55f)
    } else {
        lerp(midCopper, peakAmber, (t - 0.55f) / 0.45f)
    }
}

private fun DrawScope.drawSalienceXrayLayer(
    fit: VisualTargetRanker.StageFitTransform,
    ocrBoxes: List<OcrTextBox>,
    boxDiagnostics: List<VisualTargetRanker.BoxDiagnostic>,
    selectedBoxIndex: Int?,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    strings: AppStrings,
) {
    // 1. Calm telemetry slate backdrop over the screenshot so heat encoding & guide lines read clearly
    drawRect(
        color = Color(0xFF070A10).copy(alpha = 0.36f),
        topLeft = Offset(fit.offsetX, fit.offsetY),
        size = Size(fit.drawnWidth, fit.drawnHeight),
    )

    val topCutoffY = fit.offsetY + fit.drawnHeight * VisualTargetRanker.STATUS_BAR_TOP_CUTOFF.toFloat()
    val bottomCutoffY = fit.offsetY + fit.drawnHeight * VisualTargetRanker.GESTURE_BAR_BOTTOM_CUTOFF.toFloat()

    // Shaded chrome exclusion zones at top (< 5.5%) and bottom (> 94.0%)
    drawRect(
        color = Color(0x220F172A),
        topLeft = Offset(fit.offsetX, fit.offsetY),
        size = Size(fit.drawnWidth, (topCutoffY - fit.offsetY).coerceAtLeast(0f))
    )
    drawRect(
        color = Color(0x220F172A),
        topLeft = Offset(fit.offsetX, bottomCutoffY),
        size = Size(fit.drawnWidth, (fit.offsetY + fit.drawnHeight - bottomCutoffY).coerceAtLeast(0f))
    )

    val guideDash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
    val suppressedDash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()), 0f)

    // Horizontal dashed cutoff guide lines
    drawLine(
        color = Color(0xCC94A3B8),
        start = Offset(fit.offsetX, topCutoffY),
        end = Offset(fit.offsetX + fit.drawnWidth, topCutoffY),
        strokeWidth = 1.2.dp.toPx(),
        pathEffect = guideDash,
    )
    drawLine(
        color = Color(0xCC94A3B8),
        start = Offset(fit.offsetX, bottomCutoffY),
        end = Offset(fit.offsetX + fit.drawnWidth, bottomCutoffY),
        strokeWidth = 1.2.dp.toPx(),
        pathEffect = guideDash,
    )

    val guideTextStyle = TextStyle(
        color = Color(0xFFD8E0EC),
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = FontFamily.Monospace,
        fontFeatureSettings = "tnum",
    )

    fun drawGuideBadge(label: String, anchorY: Float, placeAbove: Boolean) {
        val layout = textMeasurer.measure(text = label, style = guideTextStyle, maxLines = 1, softWrap = false)
        val padH = 5.dp.toPx()
        val padV = 2.dp.toPx()
        val bw = layout.size.width + padH * 2f
        val bh = layout.size.height + padV * 2f
        val bx = (fit.offsetX + fit.drawnWidth - bw - 6.dp.toPx()).coerceAtLeast(fit.offsetX + 4.dp.toPx())
        val by = if (placeAbove) {
            (anchorY - bh - 3.dp.toPx()).coerceAtLeast(fit.offsetY + 2.dp.toPx())
        } else {
            (anchorY + 3.dp.toPx()).coerceAtMost(fit.offsetY + fit.drawnHeight - bh - 2.dp.toPx())
        }
        drawRoundRect(
            color = Color(0xE610151F),
            topLeft = Offset(bx, by),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(4.dp.toPx()),
        )
        drawRoundRect(
            color = Color(0x5594A3B8),
            topLeft = Offset(bx, by),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(4.dp.toPx()),
            style = Stroke(width = 0.8.dp.toPx())
        )
        drawText(textLayoutResult = layout, topLeft = Offset(bx + padH, by + padV))
    }

    drawGuideBadge(strings.xrayTopCutoffBadge, topCutoffY, placeAbove = false)
    drawGuideBadge(strings.xrayBottomCutoffBadge, bottomCutoffY, placeAbove = true)

    // Compute min/max surviving scores for normalized perceptual salience heat ramp
    var minScore = Double.POSITIVE_INFINITY
    var maxScore = Double.NEGATIVE_INFINITY
    for (d in boxDiagnostics) {
        if (!d.isSuppressed) {
            if (d.totalScore < minScore) minScore = d.totalScore
            if (d.totalScore > maxScore) maxScore = d.totalScore
        }
    }
    if (!minScore.isFinite()) {
        minScore = 0.0
        maxScore = 1.0
    }
    val scoreSpan = (maxScore - minScore).coerceAtLeast(1.6)

    // 2. Suppressed chrome/ad/edge boxes as muted gray dashed outlines
    val boxCorner = CornerRadius(5.dp.toPx())
    var sampleSuppressedAnchor: VisualTargetRanker.BoxDiagnostic? = null
    boxDiagnostics.forEachIndexed { idx, diag ->
        if (!diag.isSuppressed) return@forEachIndexed
        val left = fit.bitmapToStageX(diag.bounds.left.toFloat())
        val top = fit.bitmapToStageY(diag.bounds.top.toFloat())
        val w = diag.bounds.width * fit.scale
        val h = diag.bounds.height * fit.scale
        val isSelected = idx == selectedBoxIndex

        drawRoundRect(
            color = if (isSelected) Color(0x3394A3B8) else Color(0x160F172A),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = boxCorner,
        )
        drawRoundRect(
            color = if (isSelected) Color.White.copy(alpha = 0.82f) else Color(0x8C7C889B),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = boxCorner,
            style = Stroke(
                width = if (isSelected) 1.8.dp.toPx() else 1.0.dp.toPx(),
                pathEffect = suppressedDash,
            )
        )
        // Pick one representative mid-viewport chrome box to annotate without cluttering all 25+ chrome items
        if (sampleSuppressedAnchor == null &&
            diag.suppressionReason == VisualTargetRanker.SUPPRESS_UI_CHROME &&
            diag.normalizedBox.top in 0.14..0.80 &&
            w >= 38.dp.toPx()
        ) {
            sampleSuppressedAnchor = diag
        }
    }

    // 3. Surviving boxes along perceptual Slate -> Copper -> Amber salience heat ramp
    boxDiagnostics.forEachIndexed { idx, diag ->
        if (diag.isSuppressed) return@forEachIndexed
        val norm = ((diag.totalScore - minScore) / scoreSpan).toFloat().coerceIn(0f, 1f)
        val heatColor = if (diag.assignedRank == 1) Color(0xFFFFCA28) else salienceHeatColor(norm)
        val isTopRank = diag.assignedRank != null
        val isSelected = idx == selectedBoxIndex
        val padPx = if (diag.assignedRank == 1) 3.dp.toPx() else if (isTopRank) 1.5.dp.toPx() else 0f

        val left = fit.bitmapToStageX(diag.bounds.left.toFloat()) - padPx
        val top = fit.bitmapToStageY(diag.bounds.top.toFloat()) - padPx
        val w = diag.bounds.width * fit.scale + padPx * 2f
        val h = diag.bounds.height * fit.scale + padPx * 2f

        val fillAlpha = when {
            isSelected -> 0.30f
            diag.assignedRank == 1 -> 0.22f
            isTopRank -> 0.16f
            else -> 0.07f + 0.10f * norm
        }
        val strokeWidth = when {
            isSelected -> 2.4.dp.toPx()
            diag.assignedRank == 1 -> 2.5.dp.toPx()
            isTopRank -> 1.9.dp.toPx()
            else -> (1.1f + 0.6f * norm).dp.toPx()
        }

        drawRoundRect(
            color = heatColor.copy(alpha = fillAlpha),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(6.dp.toPx()),
        )
        drawRoundRect(
            color = Color(0x59000000),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(6.dp.toPx()),
            style = Stroke(width = strokeWidth + 1.dp.toPx())
        )
        drawRoundRect(
            color = if (isSelected) Color.White else heatColor,
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(6.dp.toPx()),
            style = Stroke(width = strokeWidth)
        )
    }

    // 4. Compact score + 4D breakdown pill tags on Top-3 candidates (anti-collision placed)
    val placedTagRects = ArrayList<ComposeRect>(4)
    val topCandidates = boxDiagnostics
        .filter { !it.isSuppressed && it.assignedRank != null }
        .sortedBy { it.assignedRank }

    for (diag in topCandidates) {
        val rank = diag.assignedRank ?: continue
        val norm = ((diag.totalScore - minScore) / scoreSpan).toFloat().coerceIn(0f, 1f)
        val heatColor = if (rank == 1) Color(0xFFFFCA28) else salienceHeatColor(norm)
        val label = String.format(
            Locale.US,
            "#%d %.1f · %s",
            rank,
            diag.totalScore,
            diag.dominantDriversLabel()
        )
        val pillTextStyle = TextStyle(
            color = if (rank == 1) Color(0xFFFFE082) else Color(0xFFE6ECF5),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            fontFeatureSettings = "tnum",
        )
        val layout = textMeasurer.measure(text = label, style = pillTextStyle, maxLines = 1, softWrap = false)

        val padH = 6.dp.toPx()
        val padTop = 3.dp.toPx()
        val barH = 3.dp.toPx()
        val barGap = 2.5.dp.toPx()
        val pillW = maxOf(layout.size.width + padH * 2f, 68.dp.toPx())
        val pillH = padTop + layout.size.height + barGap + barH + 3.dp.toPx()

        val boxLeft = fit.bitmapToStageX(diag.bounds.left.toFloat())
        val boxTop = fit.bitmapToStageY(diag.bounds.top.toFloat())
        val boxBottom = fit.bitmapToStageY(diag.bounds.bottom.toFloat())

        val minX = fit.offsetX + 4.dp.toPx()
        val maxX = (fit.offsetX + fit.drawnWidth - pillW - 4.dp.toPx()).coerceAtLeast(minX)
        val px = boxLeft.coerceIn(minX, maxX)

        var py = boxTop - pillH - 4.dp.toPx()
        if (py < fit.offsetY + 18.dp.toPx()) {
            py = (boxBottom + 4.dp.toPx()).coerceAtMost(fit.offsetY + fit.drawnHeight - pillH - 18.dp.toPx())
        }
        var candidateRect = ComposeRect(px, py, px + pillW, py + pillH)
        if (placedTagRects.any { it.overlaps(candidateRect) }) {
            val belowY = (boxBottom + 4.dp.toPx()).coerceAtMost(fit.offsetY + fit.drawnHeight - pillH - 18.dp.toPx())
            candidateRect = ComposeRect(px, belowY, px + pillW, belowY + pillH)
        }
        placedTagRects.add(candidateRect)

        drawRoundRect(
            color = Color(0xF010141D),
            topLeft = Offset(candidateRect.left, candidateRect.top),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(6.dp.toPx()),
        )
        drawRoundRect(
            color = heatColor.copy(alpha = 0.85f),
            topLeft = Offset(candidateRect.left, candidateRect.top),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(6.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(candidateRect.left + padH, candidateRect.top + padTop)
        )

        // 4D proportional score breakdown mini-bar: 实体 (gold) | 语种 (coral) | 高斯 (emerald) | 字号 (ice blue)
        val entityW = diag.semanticEntityBonus.coerceAtLeast(0.0).toFloat()
        val scriptW = diag.scriptBonus.coerceAtLeast(0.0).toFloat()
        val gaussW = diag.spatialGaussianWeight.coerceAtLeast(0.0).toFloat()
        val typoW = diag.typographyScore.coerceAtLeast(0.0).toFloat()
        val sumPos = (entityW + scriptW + gaussW + typoW).coerceAtLeast(0.01f)

        val barLeft = candidateRect.left + padH
        val barTop = candidateRect.top + padTop + layout.size.height + barGap
        val barTotalW = pillW - padH * 2f
        drawRect(
            color = Color(0xFF1F2633),
            topLeft = Offset(barLeft, barTop),
            size = Size(barTotalW, barH)
        )

        var curX = barLeft
        fun drawDimSegment(weight: Float, segColor: Color) {
            if (weight <= 0.01f) return
            val sw = (barTotalW * (weight / sumPos)).coerceAtMost(barLeft + barTotalW - curX)
            if (sw > 0.5f) {
                drawRect(
                    color = segColor,
                    topLeft = Offset(curX, barTop),
                    size = Size(sw, barH)
                )
                curX += sw
            }
        }
        drawDimSegment(entityW, Color(0xFFFFC107))
        drawDimSegment(scriptW, Color(0xFFFB923C))
        drawDimSegment(gaussW, Color(0xFF34D399))
        drawDimSegment(typoW, Color(0xFF60A5FA))
    }

    // Optional single muted callout on one in-page suppressed chrome box if non-overlapping
    sampleSuppressedAnchor?.let { sup ->
        val muteStyle = TextStyle(
            color = Color(0xFFA3B1C6),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontFeatureSettings = "tnum",
        )
        val layout = textMeasurer.measure(
            text = strings.xraySuppressedCallout,
            style = muteStyle,
            maxLines = 1,
            softWrap = false,
        )
        val padH = 4.dp.toPx()
        val padV = 1.5.dp.toPx()
        val tw = layout.size.width + padH * 2f
        val th = layout.size.height + padV * 2f
        val tx = fit.bitmapToStageX(sup.bounds.left.toFloat())
            .coerceIn(fit.offsetX + 4.dp.toPx(), (fit.offsetX + fit.drawnWidth - tw - 4.dp.toPx()).coerceAtLeast(fit.offsetX + 4.dp.toPx()))
        val ty = (fit.bitmapToStageY(sup.bounds.top.toFloat()) - th - 2.dp.toPx())
            .coerceAtLeast(topCutoffY + 16.dp.toPx())
        val rect = ComposeRect(tx, ty, tx + tw, ty + th)
        if (placedTagRects.none { it.overlaps(rect) } && ocrBoxes.isNotEmpty()) {
            drawRoundRect(
                color = Color(0xD90F141D),
                topLeft = Offset(tx, ty),
                size = Size(tw, th),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
            drawText(textLayoutResult = layout, topLeft = Offset(tx + padH, ty + padV))
        }
    }
}

@Composable
private fun FocusRecommendationOverlayCard(
    focusTargets: List<VisualTargetRanker.FocusTarget>,
    totalBoxCount: Int,
    survivingBoxCount: Int,
    rankElapsedMicros: Long,
    visualLayerMode: ScreenVisualLayerMode,
    onExecuteTarget: (VisualTargetRanker.FocusTarget) -> Unit,
    onSegmentTarget: (VisualTargetRanker.FocusTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val goldAccent = Color(0xFFFFC107)
    val suppressedCount = (totalBoxCount - survivingBoxCount).coerceAtLeast(0)
    val elapsedMsText = remember(rankElapsedMicros) {
        String.format(Locale.US, "%.2f", rankElapsedMicros / 1000.0)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xF2141821),
        border = BorderStroke(
            width = 1.dp,
            color = if (visualLayerMode == ScreenVisualLayerMode.HEATMAP_XRAY) {
                Color(0x55FB923C)
            } else {
                Color(0x40FFC107)
            }
        ),
        tonalElevation = 8.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = AppIcons.AutoAwesome,
                    contentDescription = null,
                    tint = if (visualLayerMode == ScreenVisualLayerMode.HEATMAP_XRAY) Color(0xFFFFB74D) else goldAccent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (visualLayerMode == ScreenVisualLayerMode.HEATMAP_XRAY) strings.focusCardTitleHeatmap else strings.focusCardTitleRecommend,
                    color = if (visualLayerMode == ScreenVisualLayerMode.HEATMAP_XRAY) Color(0xFFFFCC80) else goldAccent,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings.formatFocusCardStats(suppressedCount, totalBoxCount, elapsedMsText),
                    color = Color(0xFFB8C0CC),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            if (visualLayerMode == ScreenVisualLayerMode.HEATMAP_XRAY) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    XrayLegendDot(color = Color(0xFFFFC107), label = strings.xrayDimEntity)
                    XrayLegendDot(color = Color(0xFFFB923C), label = strings.xrayDimScript)
                    XrayLegendDot(color = Color(0xFF34D399), label = strings.xrayDimGaussian)
                    XrayLegendDot(color = Color(0xFF60A5FA), label = strings.xrayDimTypography)
                    Text(
                        text = strings.xrayDashedLegend,
                        color = Color(0xFF94A3B8),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (focusTargets.isEmpty()) {
                Text(
                    text = strings.focusEmptyTapAnyBoxHint,
                    color = Color(0xFF9BA5B4),
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                focusTargets.take(3).forEach { target ->
                    val isPrimary = target.rank == 1
                    val providerHint = target.matchedProvider?.name?.let { " ($it)" }.orEmpty()
                    val preview = target.actionPayload.ifBlank { target.rawText }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = if (isPrimary) Color(0x2EFFC107) else Color(0xFF202531),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isPrimary) Color(0x88FFC107) else Color(0x2EFFFFFF)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onExecuteTarget(target) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = when (target.actionKind) {
                                        VisualTargetRanker.FocusActionKind.COPY -> AppIcons.ContentCopy
                                        VisualTargetRanker.FocusActionKind.JP_DICT,
                                        VisualTargetRanker.FocusActionKind.KR_DICT,
                                        VisualTargetRanker.FocusActionKind.RU_DICT,
                                        VisualTargetRanker.FocusActionKind.EN_DICT -> AppIcons.Translate
                                        else -> AppIcons.Search
                                    },
                                    contentDescription = null,
                                    tint = if (isPrimary) goldAccent else Color(0xFFD5DCE6),
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${target.actionChipLabel}$providerHint",
                                    color = if (isPrimary) Color(0xFFFFE082) else Color(0xFFE6ECF5),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = preview,
                                    color = Color(0xFFC7CFD9),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (target.rawText.isNotBlank()) {
                            IconButton(
                                onClick = { onSegmentTarget(target) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.TextFields,
                                    contentDescription = strings.cdSegmentEdit,
                                    tint = Color(0xFFB8C0CC),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun XrayLegendDot(
    color: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(color = color, shape = CircleShape)
        )
        Text(
            text = label,
            color = Color(0xFFD0D7E2),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            maxLines = 1,
            softWrap = false
        )
    }
}
