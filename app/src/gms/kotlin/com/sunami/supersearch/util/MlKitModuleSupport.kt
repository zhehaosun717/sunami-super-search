package com.sunami.supersearch.util

import android.content.Context
import android.util.Log
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.text.TextRecognizer

object MlKitModuleSupport {
    const val IS_GMS_UNBUNDLED: Boolean = true
    private const val TAG = "SuperSearchMlKit"

    fun ensureBarcodeModuleInstalled(context: Context, scanner: BarcodeScanner) {
        MlKitLazyInit.ensureInitialized(context)
        runCatching {
            val req = ModuleInstallRequest.newBuilder().addApi(scanner).build()
            ModuleInstall.getClient(context).installModules(req)
                .addOnSuccessListener { res ->
                    Log.i(TAG, "gms_barcode_module_check alreadyInstalled=${res.areModulesAlreadyInstalled()}")
                }
                .addOnFailureListener { err ->
                    Log.w(TAG, "gms_barcode_module_install_err: ${err.message}")
                }
        }
    }

    fun ensureOcrModuleInstalled(context: Context, recognizer: TextRecognizer) {
        MlKitLazyInit.ensureInitialized(context)
        runCatching {
            val req = ModuleInstallRequest.newBuilder().addApi(recognizer).build()
            ModuleInstall.getClient(context).installModules(req)
                .addOnSuccessListener { res ->
                    Log.i(TAG, "gms_ocr_module_check alreadyInstalled=${res.areModulesAlreadyInstalled()}")
                }
                .addOnFailureListener { err ->
                    Log.w(TAG, "gms_ocr_module_install_err: ${err.message}")
                }
        }
    }

    fun formatOcrFailureMessage(err: Throwable): String {
        if (err is MlKitException) {
            val isWaiting = err.errorCode == MlKitException.UNAVAILABLE ||
                err.message?.contains("module", ignoreCase = true) == true ||
                err.message?.contains("download", ignoreCase = true) == true
            return if (isWaiting) {
                "Google Play 服务尚未完成中文识别模型下载，请保持联网并稍候点击重试"
            } else {
                "Google Play 服务 OCR 暂不可用（状态码 ${err.errorCode}）：${err.localizedMessage ?: "请检查 GMS 服务"}"
            }
        }
        return "OCR 识别失败：${err.localizedMessage ?: err.javaClass.simpleName}"
    }

    fun formatBarcodeFailureMessage(err: Throwable): Pair<Boolean, String> {
        if (err is MlKitException) {
            val isWaiting = err.errorCode == MlKitException.UNAVAILABLE ||
                err.message?.contains("module", ignoreCase = true) == true ||
                err.message?.contains("download", ignoreCase = true) == true
            val msg = if (isWaiting) {
                "Google Play 服务正在下载扫码模型，请确认设备已联网并稍候重试"
            } else {
                "扫码服务暂不可用（状态码 ${err.errorCode}）：${err.localizedMessage ?: "请检查 GMS 服务"}"
            }
            return isWaiting to msg
        }
        return false to "读取图片失败：${err.localizedMessage ?: err.javaClass.simpleName}"
    }
}
