package com.sunami.supersearch.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import androidx.annotation.RequiresApi
import com.sunami.supersearch.ui.screensearch.ScreenCaptureBus
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Zero-background-overhead screenshot channel for Android 11-17 (API 30-37).
 *
 * Configured with `accessibilityEventTypes=""` and `canRetrieveWindowContent="false"`,
 * so Android's AccessibilityManagerService dispatches zero window/input events to this
 * service during normal device usage. It stays completely idle until the user explicitly
 * triggers Screen Search and invokes [captureScreenToBus].
 */
class ScreenSearchAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
        Log.i(TAG, "service_connected zero_event_mode=true")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Never invoked because accessibilityEventTypes="" in xml/accessibility_screen_search.xml
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (activeInstance === this) {
            activeInstance = null
        }
        Log.i(TAG, "service_unbound")
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "SuperSearchCapture"
        private const val ERROR_SECURE_WINDOW_API34 = 4
        private val mainHandler = Handler(Looper.getMainLooper())
        private val captureExecutor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "supersearch-a11y-screenshot").apply { isDaemon = true }
        }

        @Volatile
        private var activeInstance: ScreenSearchAccessibilityService? = null

        fun isServiceConnected(): Boolean {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && activeInstance != null
        }

        fun isEnabledInSystemSettings(context: Context): Boolean {
            val raw = runCatching {
                Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                )
            }.getOrNull().orEmpty()
            if (raw.isBlank()) return false
            val target = ComponentName(context, ScreenSearchAccessibilityService::class.java)
            return raw.split(':').any { token ->
                ComponentName.unflattenFromString(token.trim()) == target
            }
        }

        /**
         * Captures [displayId] (defaults to [Display.DEFAULT_DISPLAY]) directly with zero
         * confirmation popups, converts the HardwareBuffer to a software `ARGB_8888` Bitmap
         * for ML Kit & Canvas, closes the native HardwareBuffer immediately, and posts to [ScreenCaptureBus].
         */
        fun captureScreenToBus(
            displayId: Int = Display.DEFAULT_DISPLAY,
            retryOnShortInterval: Boolean = true,
        ): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
            val service = activeInstance ?: return false
            captureApi30(service, displayId, retryOnShortInterval)
            return true
        }

        @RequiresApi(Build.VERSION_CODES.R)
        private fun captureApi30(
            service: ScreenSearchAccessibilityService,
            displayId: Int,
            retryOnShortInterval: Boolean,
        ) {
            val startNs = SystemClock.elapsedRealtimeNanos()
            ScreenCaptureBus.update(ScreenCaptureBus.State.Capturing(zeroPopup = true))

            service.takeScreenshot(
                displayId,
                captureExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        val callbackNs = SystemClock.elapsedRealtimeNanos()
                        val hwBuffer = screenshot.hardwareBuffer
                        try {
                            val wrapped = Bitmap.wrapHardwareBuffer(hwBuffer, screenshot.colorSpace)
                            if (wrapped == null) {
                                ScreenCaptureBus.update(
                                    ScreenCaptureBus.State.Error("无法读取系统截屏图像缓冲区")
                                )
                                return
                            }
                            val softwareBitmap = if (wrapped.config == Bitmap.Config.HARDWARE ||
                                wrapped.config != Bitmap.Config.ARGB_8888
                            ) {
                                wrapped.copy(Bitmap.Config.ARGB_8888, false).also { copied ->
                                    if (copied !== wrapped) wrapped.recycle()
                                }
                            } else {
                                wrapped
                            }
                            if (softwareBitmap == null) {
                                ScreenCaptureBus.update(
                                    ScreenCaptureBus.State.Error("截屏转换 ARGB_8888 位图失败")
                                )
                                return
                            }

                            val doneNs = SystemClock.elapsedRealtimeNanos()
                            val totalMs = (doneNs - startNs) / 1_000_000.0
                            val ipcMs = (callbackNs - startNs) / 1_000_000.0
                            val copyMs = (doneNs - callbackNs) / 1_000_000.0
                            Log.i(
                                TAG,
                                String.format(
                                    Locale.US,
                                    "zero_popup_capture_ok display_id=%d total_ms=%.2f ipc_ms=%.2f copy_ms=%.2f size=%dx%d config=%s",
                                    displayId,
                                    totalMs,
                                    ipcMs,
                                    copyMs,
                                    softwareBitmap.width,
                                    softwareBitmap.height,
                                    softwareBitmap.config
                                )
                            )
                            ScreenCaptureBus.update(
                                ScreenCaptureBus.State.Ready(
                                    bitmap = softwareBitmap,
                                    captureLatencyMs = totalMs,
                                    source = ScreenCaptureBus.CaptureSource.ACCESSIBILITY_ZERO_POPUP
                                )
                            )
                        } catch (t: Throwable) {
                            Log.e(TAG, "zero_popup_capture_exception", t)
                            ScreenCaptureBus.update(
                                ScreenCaptureBus.State.Error("零弹窗截屏失败：${t.localizedMessage}")
                            )
                        } finally {
                            runCatching { hwBuffer.close() }
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        if (errorCode == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT && retryOnShortInterval) {
                            Log.w(TAG, "zero_popup_capture_throttled display_id=$displayId retrying_in_420ms")
                            mainHandler.postDelayed({
                                val currentSvc = activeInstance
                                if (currentSvc != null) {
                                    captureApi30(currentSvc, displayId, retryOnShortInterval = false)
                                } else {
                                    ScreenCaptureBus.update(
                                        ScreenCaptureBus.State.FallbackToMediaProjection(errorCode)
                                    )
                                }
                            }, 420L)
                            return
                        }

                        if (errorCode != ERROR_SECURE_WINDOW_API34 && displayId != Display.DEFAULT_DISPLAY) {
                            Log.w(TAG, "zero_popup_capture_display_fallback from=$displayId to=DEFAULT_DISPLAY code=$errorCode")
                            captureApi30(service, Display.DEFAULT_DISPLAY, retryOnShortInterval = false)
                            return
                        }

                        if (errorCode == ERROR_SECURE_WINDOW_API34) {
                            Log.w(TAG, "zero_popup_capture_secure_window code=$errorCode")
                            ScreenCaptureBus.update(
                                ScreenCaptureBus.State.Error("当前页面启用了防截屏保护 (FLAG_SECURE)，系统禁止截取")
                            )
                            return
                        }

                        Log.w(TAG, "zero_popup_capture_failed code=$errorCode falling_back_to_mediaprojection")
                        ScreenCaptureBus.update(
                            ScreenCaptureBus.State.FallbackToMediaProjection(errorCode)
                        )
                    }
                }
            )
        }
    }
}
