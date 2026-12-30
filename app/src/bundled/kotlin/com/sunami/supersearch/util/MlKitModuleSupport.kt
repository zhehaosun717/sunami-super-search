package com.sunami.supersearch.util

import android.content.Context
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.text.TextRecognizer

object MlKitModuleSupport {
    const val IS_GMS_UNBUNDLED: Boolean = false

    fun ensureBarcodeModuleInstalled(context: Context, scanner: BarcodeScanner) {
        MlKitLazyInit.ensureInitialized(context)
    }

    fun ensureOcrModuleInstalled(context: Context, recognizer: TextRecognizer) {
        MlKitLazyInit.ensureInitialized(context)
    }

    fun formatOcrFailureMessage(err: Throwable): String {
        return "本地 OCR 识别失败：${err.localizedMessage ?: err.javaClass.simpleName}"
    }

    fun formatBarcodeFailureMessage(err: Throwable): Pair<Boolean, String> {
        return false to "读取图片失败：${err.localizedMessage ?: err.javaClass.simpleName}"
    }
}
