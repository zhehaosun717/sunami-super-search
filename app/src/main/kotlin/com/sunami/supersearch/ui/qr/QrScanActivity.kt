package com.sunami.supersearch.ui.qr

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.Size
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.sunami.supersearch.SuperSearchApp
import com.sunami.supersearch.i18n.LocalAppStrings
import com.sunami.supersearch.i18n.withConfiguredAppLocale
import com.sunami.supersearch.ui.screensearch.ScreenSearchActivity
import com.sunami.supersearch.ui.search.SearchActivity
import com.sunami.supersearch.ui.theme.AppIcons
import com.sunami.supersearch.ui.theme.SuperSearchTheme
import com.sunami.supersearch.util.LauncherHelper
import com.sunami.supersearch.util.MlKitLazyInit
import com.sunami.supersearch.util.MlKitModuleSupport
import com.sunami.supersearch.util.awaitResult
import java.util.concurrent.Executors
import kotlinx.coroutines.launch

class QrScanActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MlKitLazyInit.ensureInitialized(this)
        enableEdgeToEdge()

        val initialSharedImageUri = extractIncomingImageUri(intent)

        setContent {
            val prefs by SuperSearchApp.repo.preferences.collectAsState()
            SuperSearchTheme(darkThemeMode = prefs.darkThemeMode, dynamicColor = prefs.dynamicColor) {
                QrScanScreen(
                    initialImageUri = initialSharedImageUri,
                    onClose = { finish() },
                    onOpenInSearch = { text ->
                        startActivity(SearchActivity.createQueryIntent(this, text))
                        finish()
                    },
                    onOpenInOcr = { uri ->
                        startActivity(ScreenSearchActivity.createImageUriIntent(this, uri))
                        finish()
                    }
                )
            }
        }
    }

    private fun extractIncomingImageUri(intent: Intent?): Uri? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
            }
            Intent.ACTION_VIEW -> intent.data
            else -> null
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QrScanScreen(
    initialImageUri: Uri?,
    onClose: () -> Unit,
    onOpenInSearch: (String) -> Unit,
    onOpenInOcr: (Uri) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by SuperSearchApp.repo.preferences.collectAsState()
    val strings = LocalAppStrings.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var decodedValue by remember { mutableStateOf<String?>(null) }
    var lastInspectedUri by remember { mutableStateOf(initialImageUri) }
    var noQrInImageUri by remember { mutableStateOf<Uri?>(null) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    suspend fun decodeFromUri(uri: Uri) {
        lastInspectedUri = uri
        noQrInImageUri = null
        val scanner = BarcodeScanning.getClient()
        MlKitModuleSupport.ensureBarcodeModuleInstalled(context, scanner)
        try {
            val image = InputImage.fromFilePath(context, uri)
            val barcodes = scanner.process(image).awaitResult()
            val hit = barcodes.firstNotNullOfOrNull { it.rawValue?.takeIf { s -> s.isNotBlank() } }
            if (hit != null) {
                decodedValue = hit
            } else {
                noQrInImageUri = uri
            }
        } catch (e: Exception) {
            val (isModuleWait, msg) = MlKitModuleSupport.formatBarcodeFailureMessage(e)
            Log.w("SuperSearchQr", "qr_decode_err waiting=$isModuleWait: ${e.message}")
            Toast.makeText(
                context,
                msg,
                if (isModuleWait || MlKitModuleSupport.IS_GMS_UNBUNDLED) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
            ).show()
        } finally {
            scanner.close()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch { decodeFromUri(uri) }
        }
    }

    LaunchedEffect(initialImageUri) {
        if (initialImageUri != null) {
            decodeFromUri(initialImageUri)
        } else if (!hasCameraPermission) {
            permLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (hasCameraPermission && decodedValue == null && noQrInImageUri == null) {
            CameraBarcodePreview(
                onCameraBound = { cam -> boundCamera = cam },
                onBarcodeDetected = { raw ->
                    if (decodedValue == null) {
                        decodedValue = raw
                    }
                }
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val boxSize = size.minDimension * 0.64f
                val left = (size.width - boxSize) / 2f
                val top = (size.height - boxSize) / 2f
                drawRoundRect(
                    color = Color(0xCCFFFFFF),
                    topLeft = Offset(left, top),
                    size = androidx.compose.ui.geometry.Size(boxSize, boxSize),
                    cornerRadius = CornerRadius(24.dp.toPx()),
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        } else if (!hasCameraPermission && initialImageUri == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = AppIcons.QrCodeScanner,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(56.dp)
                )
                Text(strings.qrCameraPermissionPrompt, color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { permLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text(strings.qrGrantCameraButton)
                    }
                    FilledTonalButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Text(strings.qrPickFromAlbumButton)
                    }
                }
            }
        }

        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalIconButton(onClick = onClose) {
                Icon(AppIcons.Close, contentDescription = strings.actionClose)
            }
            Text(
                text = strings.qrScreenTitle,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Spacer(modifier = Modifier.size(40.dp))
        }

        // Bottom controls
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 36.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = {
                    val next = !torchEnabled
                    torchEnabled = next
                    boundCamera?.cameraControl?.enableTorch(next)
                },
                enabled = hasCameraPermission
            ) {
                Icon(
                    imageVector = if (torchEnabled) AppIcons.FlashOn else AppIcons.FlashOff,
                    contentDescription = null
                )
                Spacer(Modifier.size(6.dp))
                Text(if (torchEnabled) strings.qrTorchOff else strings.qrTorchOn)
            }

            FilledTonalButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            ) {
                Icon(AppIcons.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.size(6.dp))
                Text(strings.qrSelectImageButton)
            }
        }
    }

    if (noQrInImageUri != null) {
        ModalBottomSheet(onDismissRequest = { noQrInImageUri = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(strings.qrNoBarcodeSheetTitle, style = MaterialTheme.typography.titleMedium)
                Text(
                    strings.qrNoBarcodeSheetBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val target = noQrInImageUri
                            noQrInImageUri = null
                            if (target != null) onOpenInOcr(target)
                        }
                    ) {
                        Icon(AppIcons.DocumentScanner, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text(strings.qrRunOfflineOcrButton)
                    }
                    OutlinedButton(onClick = { noQrInImageUri = null }) {
                        Text(strings.qrContinueScanningButton)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (decodedValue != null) {
        val text = decodedValue.orEmpty()
        val detectedUrl = LauncherHelper.detectUrlOrNull(text)
        ModalBottomSheet(onDismissRequest = { decodedValue = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (detectedUrl != null) strings.qrDetectedLinkTitle else strings.qrDetectedResultTitle,
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (lastInspectedUri != null) {
                        IconButton(onClick = {
                            val uri = lastInspectedUri
                            decodedValue = null
                            if (uri != null) onOpenInOcr(uri)
                        }) {
                            Icon(AppIcons.DocumentScanner, contentDescription = strings.cdSwitchToOcr)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SelectionContainer {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .padding(14.dp)
                                .verticalScroll(rememberScrollState())
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (detectedUrl != null) {
                        Button(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                LauncherHelper.openUri(context, detectedUrl, prefs)
                                onClose()
                            }
                        ) {
                            Icon(AppIcons.OpenInBrowser, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text(strings.qrOpenLinkButton)
                        }
                    } else {
                        Button(
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenInSearch(text) }
                        ) {
                            Icon(AppIcons.Search, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text(strings.qrGoSearchButton)
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("qr", text))
                            Toast.makeText(context.withConfiguredAppLocale(), strings.copiedPlainToast, Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(AppIcons.ContentCopy, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text(strings.actionCopy)
                    }

                    if (detectedUrl != null) {
                        OutlinedButton(onClick = { onOpenInSearch(text) }) {
                            Text(strings.actionSearch)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@Composable
private fun CameraBarcodePreview(
    onCameraBound: (Camera?) -> Unit,
    onBarcodeDetected: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember { BarcodeScanning.getClient() }
    var warnedModuleDownloading by remember { mutableStateOf(false) }

    LaunchedEffect(scanner) {
        MlKitModuleSupport.ensureBarcodeModuleInstalled(context, scanner)
    }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            val cameraProvider = runCatching { providerFuture.get() }.getOrNull() ?: return@Runnable
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            @Suppress("DEPRECATION")
            val analysis = ImageAnalysis.Builder()
                .setTargetResolution(Size(1280, 720))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            analysis.setAnalyzer(executor) { imageProxy ->
                val mediaImage = imageProxy.image
                if (mediaImage != null) {
                    val inputImage = InputImage.fromMediaImage(
                        mediaImage,
                        imageProxy.imageInfo.rotationDegrees
                    )
                    scanner.process(inputImage)
                        .addOnSuccessListener { barcodes ->
                            val raw = barcodes.firstNotNullOfOrNull {
                                it.rawValue?.takeIf { s -> s.isNotBlank() }
                            }
                            if (raw != null) {
                                onBarcodeDetected(raw)
                            }
                        }
                        .addOnFailureListener { err ->
                            if (!warnedModuleDownloading && MlKitModuleSupport.IS_GMS_UNBUNDLED) {
                                val (isWaiting, msg) = MlKitModuleSupport.formatBarcodeFailureMessage(err)
                                if (isWaiting) {
                                    warnedModuleDownloading = true
                                    Log.w("SuperSearchQr", "gms_camera_qr_waiting: ${err.message}")
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                        .addOnCompleteListener {
                            imageProxy.close()
                        }
                } else {
                    imageProxy.close()
                }
            }

            runCatching {
                cameraProvider.unbindAll()
                val cam = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
                onCameraBound(cam)
            }
        }
        providerFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            onCameraBound(null)
            runCatching { providerFuture.get().unbindAll() }
            scanner.close()
            executor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}
