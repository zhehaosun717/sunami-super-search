package com.sunami.supersearch.util

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.textclassifier.TextClassificationManager
import android.view.textclassifier.TextClassifier
import android.view.textclassifier.TextLinks
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Combines [WordSegmenter.detectEntities] (sub-millisecond local CJK-boundary-safe entity rules
 * for URLs, custom app deep links, tracking numbers, BV IDs, emails, phones, and IPs) with
 * Android's [TextClassificationManager] (`TextLinks`) on a worker thread for extra spans
 * such as physical addresses or international phone formats.
 */
object SmartEntityHelper {

    private const val TAG = "SuperSearchNlp"

    suspend fun extractMergedEntities(
        context: Context,
        text: String,
    ): List<WordSegmenter.DetectedEntity> = withContext(Dispatchers.Default) {
        if (text.isBlank()) return@withContext emptyList()

        val t0 = SystemClock.elapsedRealtimeNanos()
        val fastEntities = WordSegmenter.detectEntities(text)
        val t1 = SystemClock.elapsedRealtimeNanos()
        val regexMs = (t1 - t0) / 1_000_000.0

        val systemEntities = ArrayList<WordSegmenter.DetectedEntity>()
        var textLinksMs = 0.0

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val tlStart = SystemClock.elapsedRealtimeNanos()
            runCatching {
                val tcm = context.getSystemService(TextClassificationManager::class.java)
                val classifier = tcm?.textClassifier
                if (classifier != null && classifier != TextClassifier.NO_OP) {
                    val request = TextLinks.Request.Builder(text).build()
                    val links = classifier.generateLinks(request)
                    for (link in links.links) {
                        if (link.entityCount <= 0) continue
                        val topType = link.getEntity(0)
                        val mappedKind = when (topType) {
                            TextClassifier.TYPE_URL -> WordSegmenter.EntityKind.URL
                            TextClassifier.TYPE_EMAIL -> WordSegmenter.EntityKind.EMAIL
                            TextClassifier.TYPE_PHONE -> WordSegmenter.EntityKind.PHONE
                            TextClassifier.TYPE_ADDRESS -> WordSegmenter.EntityKind.ADDRESS
                            TextClassifier.TYPE_FLIGHT_NUMBER -> WordSegmenter.EntityKind.TRACKING_CODE
                            else -> null
                        } ?: continue
                        val spanText = text.substring(link.start, link.end)
                        systemEntities.add(
                            WordSegmenter.DetectedEntity(
                                text = spanText,
                                kind = mappedKind,
                                startIndex = link.start,
                                endIndex = link.end
                            )
                        )
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "text_links_classify_failed: ${err.message}")
            }
            textLinksMs = (SystemClock.elapsedRealtimeNanos() - tlStart) / 1_000_000.0
        }

        val merged = ArrayList<WordSegmenter.DetectedEntity>(fastEntities)
        for (sysEnt in systemEntities) {
            val overlapsExisting = merged.any { prev ->
                sysEnt.startIndex < prev.endIndex && sysEnt.endIndex > prev.startIndex
            }
            if (!overlapsExisting) {
                merged.add(sysEnt)
            }
        }
        merged.sortBy { it.startIndex }

        Log.i(
            TAG,
            String.format(
                Locale.US,
                "entity_extract regex_count=%d regex_ms=%.3f textlinks_count=%d textlinks_ms=%.2f merged_count=%d",
                fastEntities.size,
                regexMs,
                systemEntities.size,
                textLinksMs,
                merged.size
            )
        )
        merged
    }
}
