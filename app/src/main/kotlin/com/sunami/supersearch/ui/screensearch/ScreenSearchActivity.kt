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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.sunami.supersearch.SuperSearchApp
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
    onSearchQuery: (String) -> Unit,
    onExecuteProviderAction: (SearchProviderEntity, String) -> Unit,
    onTranslateQuery: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val captureState by ScreenCaptureBus.state.collectAsState()

    var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var ocrBoxes by remember { mutableStateOf<List<OcrTextBox>>(emptyList()) }
    var focusTargets by remember { mutableStateOf<List<VisualTargetRanker.FocusTarget>>(emptyList()) }
    var rankElapsedMicros by remember { mutableStateOf(0L) }
    var isRunningOcr by remember { mutableStateOf(false) }
    var ocrError by remember { mutableStateOf<String?>(null) }
    var activeSegmentSource by remember { mutableStateOf<String?>(null) }
    var selectedBoxIndex by remember { mutableStateOf<Int?>(null) }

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

            // Sub-millisecond offline Visual Salience + Entity Ranker (< 1 ms, 0 B APK bloat)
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
            rankElapsedMicros = rankResult.elapsedMicros

            Log.i(
                "SuperSearchCapture",
                String.format(
                    Locale.US,
                    "ocr_done source=%s capture_ms=%.2f ocr_ms=%.2f rank_us=%d e2e_ms=%.2f boxes=%d focus=%d top1=%s chars=%d nlp_backend=%s",
                    sourceLabel,
                    captureLatencyMs,
                    ocrMs,
                    rankResult.elapsedMicros,
                    captureLatencyMs + ocrMs + (rankResult.elapsedMicros / 1000.0),
                    boxes.size,
                    rankResult.targets.size,
                    rankResult.targets.firstOrNull()?.actionChipLabel.orEmpty(),
                    totalChars,
                    WordSegmenter.activeBackendName()
                )
            )
            ocrBoxes = boxes
            if (boxes.isEmpty()) {
                Toast.makeText(context, "画面上未识别到文字", Toast.LENGTH_SHORT).show()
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
            Toast.makeText(context, "未授予截屏权限，也可以直接从相册选图取词", Toast.LENGTH_SHORT).show()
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
                    Toast.makeText(context, "无法解码所选图片", Toast.LENGTH_SHORT).show()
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
                    val src = ImageDecoder.createSource(context.contentResolver, initialImageUri)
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
            Toast.makeText(context, "已复制: ${payload.take(36)}", Toast.LENGTH_SHORT).show()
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
            .background(if (showDarkOverlay) Color(0xD90E1014) else Color.Transparent)
    ) {
        val bmp = currentBitmap
        if (bmp != null) {
            var containerSize by remember { mutableStateOf(IntSize.Zero) }
            val imgW = bmp.width.toFloat().coerceAtLeast(1f)
            val imgH = bmp.height.toFloat().coerceAtLeast(1f)
            val focusByBoxIdx = remember(focusTargets) {
                focusTargets.filter { it.boxIndex >= 0 }.associateBy { it.boxIndex }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { containerSize = it }
                    .pointerInput(ocrBoxes, focusTargets, containerSize, bmp) {
                        detectTapGestures { tapOffset ->
                            if (containerSize.width == 0 || containerSize.height == 0) return@detectTapGestures
                            val scale = minOf(
                                containerSize.width / imgW,
                                containerSize.height / imgH
                            )
                            val drawnW = imgW * scale
                            val drawnH = imgH * scale
                            val offsetX = (containerSize.width - drawnW) / 2f
                            val offsetY = (containerSize.height - drawnH) / 2f

                            val bmpX = ((tapOffset.x - offsetX) / scale).toInt()
                            val bmpY = ((tapOffset.y - offsetY) / scale).toInt()

                            // Check focus boxes first so overlapping clutter never hijacks taps on core targets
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

                            val hitIdx = ocrBoxes.indexOfFirst { box ->
                                val r = Rect(
                                    box.bounds.left - 12,
                                    box.bounds.top - 12,
                                    box.bounds.right + 12,
                                    box.bounds.bottom + 12
                                )
                                r.contains(bmpX, bmpY)
                            }
                            if (hitIdx >= 0) {
                                selectedBoxIndex = hitIdx
                                activeSegmentSource = ocrBoxes[hitIdx].text
                            }
                        }
                    }
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "截屏画面",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                val accentColor = MaterialTheme.colorScheme.primary
                val primaryGold = Color(0xFFFFC107)
                val secondaryGold = Color(0xFFFFB300)

                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (size.width <= 0f || size.height <= 0f) return@Canvas
                    val scale = minOf(size.width / imgW, size.height / imgH)
                    val drawnW = imgW * scale
                    val drawnH = imgH * scale
                    val offsetX = (size.width - drawnW) / 2f
                    val offsetY = (size.height - drawnH) / 2f

                    // Layer 1: All standard OCR boxes remain rendered & clickable
                    ocrBoxes.forEachIndexed { idx, box ->
                        if (idx in focusByBoxIdx) return@forEachIndexed
                        val left = offsetX + box.bounds.left * scale
                        val top = offsetY + box.bounds.top * scale
                        val w = box.bounds.width() * scale
                        val h = box.bounds.height() * scale
                        val isSelected = idx == selectedBoxIndex

                        drawRoundRect(
                            color = if (isSelected) accentColor.copy(alpha = 0.32f) else Color(0x2600E5FF),
                            topLeft = Offset(left, top),
                            size = Size(w, h),
                            cornerRadius = CornerRadius(6.dp.toPx())
                        )
                        drawRoundRect(
                            color = if (isSelected) accentColor else Color(0xB300E5FF),
                            topLeft = Offset(left, top),
                            size = Size(w, h),
                            cornerRadius = CornerRadius(6.dp.toPx()),
                            style = Stroke(width = if (isSelected) 2.5.dp.toPx() else 1.2.dp.toPx())
                        )
                    }

                    // Layer 2: Top-3 Visual Salience Focus Targets with distinct gold accent borders
                    focusTargets.asReversed().forEach { target ->
                        val padPx = if (target.rank == 1) 4.dp.toPx() else 2.dp.toPx()
                        val left = offsetX + target.bounds.left * scale - padPx
                        val top = offsetY + target.bounds.top * scale - padPx
                        val w = target.bounds.width * scale + padPx * 2f
                        val h = target.bounds.height * scale + padPx * 2f
                        val isPrimary = target.rank == 1
                        val isSelected = target.boxIndex >= 0 && target.boxIndex == selectedBoxIndex

                        val strokeColor = if (isPrimary) primaryGold else secondaryGold.copy(alpha = 0.90f)
                        val fillAlpha = when {
                            isSelected -> 0.34f
                            isPrimary -> 0.24f
                            else -> 0.16f
                        }

                        drawRoundRect(
                            color = strokeColor.copy(alpha = fillAlpha),
                            topLeft = Offset(left, top),
                            size = Size(w, h),
                            cornerRadius = CornerRadius(8.dp.toPx())
                        )
                        drawRoundRect(
                            color = strokeColor,
                            topLeft = Offset(left, top),
                            size = Size(w, h),
                            cornerRadius = CornerRadius(8.dp.toPx()),
                            style = Stroke(
                                width = when {
                                    isPrimary -> 2.8.dp.toPx()
                                    else -> 2.0.dp.toPx()
                                }
                            )
                        )
                    }
                }
            }

            // Top floating controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(onClick = onClose) {
                    Icon(AppIcons.Close, contentDescription = "退出")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (ocrBoxes.isNotEmpty()) {
                        FilledTonalButton(
                            onClick = {
                                activeSegmentSource = ocrBoxes.joinToString("\n") { it.text }
                            }
                        ) {
                            Icon(AppIcons.TextFields, contentDescription = null)
                            Spacer(Modifier.size(4.dp))
                            Text("全文分词 (${ocrBoxes.size})")
                        }
                    }
                    FilledTonalIconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Icon(AppIcons.PhotoLibrary, contentDescription = "选图取词")
                    }
                    FilledTonalIconButton(onClick = { requestScreenCapture(isManualRefresh = true) }) {
                        Icon(AppIcons.Refresh, contentDescription = "重新截屏")
                    }
                }
            }

            // Error / GMS model download status card with 1-tap retry, or bottom Focus Recommendations card
            if (!isRunningOcr && ocrError != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(16.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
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
                            Text("重试")
                        }
                    }
                }
            } else if (!isRunningOcr && ocrBoxes.isNotEmpty() && activeSegmentSource == null) {
                FocusRecommendationOverlayCard(
                    focusTargets = focusTargets,
                    rankElapsedMicros = rankElapsedMicros,
                    onExecuteTarget = { executeFocusAction(it) },
                    onSegmentTarget = { target ->
                        if (target.boxIndex >= 0) selectedBoxIndex = target.boxIndex
                        if (target.rawText.isNotBlank()) {
                            activeSegmentSource = target.rawText
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .fillMaxWidth()
                )
            }
        }

        if (isRunningOcr) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text(
                    text = "正在识别屏幕文字…",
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
                    Text("分词点选", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { fineGrained = !fineGrained }) {
                            Text(if (fineGrained) "切换词组切分" else "切换单字切分")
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
                            Text(if (selectedIndices.size == tokens.size) "清空" else "全选")
                        }
                    }
                }

                if (smartEntities.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "智能实体一键提取",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            smartEntities.distinctBy { "${it.kind}:${it.text}" }.forEach { entity ->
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
                                            text = "${entity.kind.label}: ${entity.text.take(28)}" +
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
                    label = { Text("已组合文本（可直接编辑）") },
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
                        Text("搜索")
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
                        Text("翻译")
                    }

                    OutlinedButton(
                        enabled = editableQuery.isNotBlank(),
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("ocr", editableQuery.trim()))
                            Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
                            activeSegmentSource = null
                            onClose()
                        }
                    ) {
                        Icon(AppIcons.ContentCopy, contentDescription = null)
                        Spacer(Modifier.size(4.dp))
                        Text("复制")
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun FocusRecommendationOverlayCard(
    focusTargets: List<VisualTargetRanker.FocusTarget>,
    rankElapsedMicros: Long,
    onExecuteTarget: (VisualTargetRanker.FocusTarget) -> Unit,
    onSegmentTarget: (VisualTargetRanker.FocusTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val goldAccent = Color(0xFFFFC107)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xEB151820),
        border = BorderStroke(1.dp, Color(0x40FFC107)),
        tonalElevation = 8.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = AppIcons.AutoAwesome,
                    contentDescription = null,
                    tint = goldAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "焦点推荐",
                    color = goldAccent,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                val subtitle = if (focusTargets.isNotEmpty()) {
                    String.format(
                        Locale.US,
                        "离线 %.2f ms · 画面全部文字框均可点选",
                        rankElapsedMicros / 1000.0
                    )
                } else {
                    "点击画面任意文字框即可分词或复制"
                }
                Text(
                    text = subtitle,
                    color = Color(0xFFB8C0CC),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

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
                        shape = RoundedCornerShape(14.dp),
                        color = if (isPrimary) Color(0x2EFFC107) else Color(0xFF222733),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isPrimary) Color(0x88FFC107) else Color(0x33FFFFFF)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onExecuteTarget(target) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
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
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${target.actionChipLabel}$providerHint",
                                color = if (isPrimary) Color(0xFFFFE082) else Color(0xFFE6ECF5),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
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
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.TextFields,
                                contentDescription = "分词编辑",
                                tint = Color(0xFFB8C0CC),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
