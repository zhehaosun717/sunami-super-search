package com.sunami.supersearch.util

import android.app.Activity
import android.content.Context
import android.util.Log
import android.view.ViewGroup
import com.google.mlkit.common.sdkinternal.MlKitContext
import com.sunami.supersearch.data.SuperSearchRepository
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Zero-bloat cold-path telemetry counters and `/proc/self/maps` audit probe.
 * Does not import or reference ML Kit, CameraX, Compose, or network classes.
 */
object ColdPathAuditState {
    private val mlkitInitialized = AtomicBoolean(false)
    private val networkRequestsTriggered = AtomicInteger(0)

    fun isMlKitInitialized(): Boolean = mlkitInitialized.get()

    fun networkRequestCount(): Int = networkRequestsTriggered.get()

    internal fun markMlKitInitialized() {
        mlkitInitialized.set(true)
    }

    internal fun recordNetworkRequest() {
        networkRequestsTriggered.incrementAndGet()
    }

    fun logPostFirstFrameAudit(uiMode: String, activity: Activity) {
        val contentParent = activity.findViewById<ViewGroup>(android.R.id.content)
        val rootChildName = contentParent?.getChildAt(0)?.javaClass?.name ?: "none"
        Thread {
            val mapsLines = runCatching { File("/proc/self/maps").readLines() }.getOrDefault(emptyList())
            val hasMlKitOcrSo = mapsLines.any { it.contains("libmlkit_google_ocr_pipeline.so") }
            val hasBarhopperSo = mapsLines.any { it.contains("libbarhopper_v3.so") }
            val hasCameraSo = mapsLines.any {
                it.contains("libimage_processing_util_jni.so") || it.contains("libsurface_util_jni.so")
            }
            val hasComposePathSo = mapsLines.any { it.contains("libandroidx.graphics.path.so") }
            val threadNames = Thread.getAllStackTraces().keys.map { it.name }
            val hasMlKitThread = threadNames.any { it.contains("MlKit", ignoreCase = true) }
            val hasCameraThread = threadNames.any { it.contains("CameraX", ignoreCase = true) }
            Log.i(
                SuperSearchRepository.PERF_TAG,
                "ColdAudit ui=$uiMode contentRoot=$rootChildName " +
                    "mlkitInit=${isMlKitInitialized()} mlkitThread=$hasMlKitThread " +
                    "mlkitOcrSo=$hasMlKitOcrSo barhopperSo=$hasBarhopperSo " +
                    "cameraThread=$hasCameraThread cameraSo=$hasCameraSo " +
                    "composePathSo=$hasComposePathSo netReqs=${networkRequestCount()}"
            )
        }.apply {
            name = "sss-cold-audit"
            isDaemon = true
            start()
        }
    }
}

/**
 * Lazily initializes ML Kit (`MlKitContext`) only when OCR or QR scanning is explicitly opened.
 */
object MlKitLazyInit {
    fun ensureInitialized(context: Context) {
        if (ColdPathAuditState.isMlKitInitialized()) return
        synchronized(this) {
            if (!ColdPathAuditState.isMlKitInitialized()) {
                MlKitContext.initializeIfNeeded(context.applicationContext)
                ColdPathAuditState.markMlKitInitialized()
            }
        }
    }
}
