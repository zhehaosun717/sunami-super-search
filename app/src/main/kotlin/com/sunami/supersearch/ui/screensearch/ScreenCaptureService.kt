package com.sunami.supersearch.ui.screensearch

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.sunami.supersearch.R
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ScreenCaptureBus {
    enum class CaptureSource {
        ACCESSIBILITY_ZERO_POPUP,
        MEDIA_PROJECTION,
    }

    sealed interface State {
        data object Idle : State
        data class Capturing(val zeroPopup: Boolean = false) : State
        data class Ready(
            val bitmap: Bitmap,
            val captureLatencyMs: Double = 0.0,
            val source: CaptureSource = CaptureSource.MEDIA_PROJECTION,
        ) : State
        data class FallbackToMediaProjection(val reasonCode: Int) : State
        data class Error(val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    fun update(newState: State) {
        _state.value = newState
    }

    fun reset() {
        _state.value = State.Idle
    }
}

/**
 * Android 14-17 compliant `foregroundServiceType="mediaProjection"` service.
 * Captures a single screenshot frame after dialog fade-out, then stops immediately.
 */
class ScreenCaptureService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var capturedOnce = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = createForegroundNotification()
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIF_ID, notification, fgType)

        if (intent == null) {
            ScreenCaptureBus.update(ScreenCaptureBus.State.Error("未收到截屏授权数据"))
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || resultData == null) {
            ScreenCaptureBus.update(ScreenCaptureBus.State.Error("截屏权限未授予"))
            stopSelf()
            return START_NOT_STICKY
        }

        val startNs = SystemClock.elapsedRealtimeNanos()
        ScreenCaptureBus.update(ScreenCaptureBus.State.Capturing(zeroPopup = false))
        capturedOnce = false

        // Wait ~260ms so the MediaProjection confirmation sheet fades out before grabbing the frame
        mainHandler.postDelayed({
            performOneShotCapture(resultCode, resultData, startNs)
        }, 260L)

        return START_NOT_STICKY
    }

    private fun performOneShotCapture(resultCode: Int, resultData: Intent, startNs: Long) {
        try {
            val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val mp = mgr.getMediaProjection(resultCode, resultData)
            if (mp == null) {
                ScreenCaptureBus.update(ScreenCaptureBus.State.Error("无法创建截屏会话"))
                stopSelf()
                return
            }
            projection = mp

            // Mandatory on Android 14+ (API 34-37) before calling createVirtualDisplay!
            mp.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    cleanupCaptureResources()
                }
            }, mainHandler)

            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val (width, height, densityDpi) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds = wm.maximumWindowMetrics.bounds
                Triple(bounds.width(), bounds.height(), resources.displayMetrics.densityDpi)
            } else {
                val dm = resources.displayMetrics
                Triple(dm.widthPixels, dm.heightPixels, dm.densityDpi)
            }

            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            imageReader = reader

            reader.setOnImageAvailableListener({ ir ->
                if (capturedOnce) return@setOnImageAvailableListener
                val image = ir.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val plane = image.planes[0]
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * width
                    val paddedWidth = width + rowPadding / pixelStride

                    val paddedBitmap = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
                    paddedBitmap.copyPixelsFromBuffer(buffer)
                    val finalBitmap = if (paddedWidth != width) {
                        Bitmap.createBitmap(paddedBitmap, 0, 0, width, height).also {
                            paddedBitmap.recycle()
                        }
                    } else {
                        paddedBitmap
                    }
                    capturedOnce = true
                    val totalMs = (SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000.0
                    Log.i(
                        "SuperSearchCapture",
                        String.format(
                            Locale.US,
                            "media_projection_capture_ok total_ms=%.2f size=%dx%d",
                            totalMs,
                            finalBitmap.width,
                            finalBitmap.height
                        )
                    )
                    ScreenCaptureBus.update(
                        ScreenCaptureBus.State.Ready(
                            bitmap = finalBitmap,
                            captureLatencyMs = totalMs,
                            source = ScreenCaptureBus.CaptureSource.MEDIA_PROJECTION
                        )
                    )
                } catch (t: Throwable) {
                    ScreenCaptureBus.update(ScreenCaptureBus.State.Error("截屏解码失败：${t.localizedMessage}"))
                } finally {
                    image.close()
                    teardownAndStop()
                }
            }, mainHandler)

            virtualDisplay = mp.createVirtualDisplay(
                "SuperSearchScreenSearch",
                width,
                height,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                mainHandler
            )
        } catch (t: Throwable) {
            ScreenCaptureBus.update(ScreenCaptureBus.State.Error("截屏异常：${t.localizedMessage}"))
            teardownAndStop()
        }
    }

    private fun cleanupCaptureResources() {
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.close() }
        imageReader = null
    }

    private fun teardownAndStop() {
        cleanupCaptureResources()
        runCatching { projection?.stop() }
        projection = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        cleanupCaptureResources()
        runCatching { projection?.stop() }
        projection = null
        super.onDestroy()
    }

    private fun createForegroundNotification(): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "屏幕取词截屏",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "用于屏幕搜索瞬间截屏"
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_screen_ocr)
            .setContentTitle("屏幕搜索正在截取当前画面")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "screen_search_capture"
        private const val NOTIF_ID = 3101
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
    }
}
