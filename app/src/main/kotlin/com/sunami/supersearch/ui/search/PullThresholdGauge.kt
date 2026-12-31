package com.sunami.supersearch.ui.search

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import com.sunami.supersearch.i18n.AppStrings
import com.sunami.supersearch.i18n.AppStringsZhCn
import com.sunami.supersearch.i18n.LocalAppStrings
import androidx.compose.ui.unit.dp

enum class PullThresholdStage {
    IDLE,
    PULL_HINT,
    TOGGLE_PURE_MODE,
    DISMISS_OVERLAY,
}

object PullThresholdLogic {

    fun classifyStage(
        dragOffsetPx: Float,
        toggleThresholdPx: Float,
        dismissThresholdPx: Float,
    ): PullThresholdStage {
        return when {
            dragOffsetPx <= 2f -> PullThresholdStage.IDLE
            dragOffsetPx >= dismissThresholdPx -> PullThresholdStage.DISMISS_OVERLAY
            dragOffsetPx >= toggleThresholdPx -> PullThresholdStage.TOGGLE_PURE_MODE
            else -> PullThresholdStage.PULL_HINT
        }
    }

    fun stageLabel(
        stage: PullThresholdStage,
        isPureModeActive: Boolean,
        strings: AppStrings = AppStringsZhCn,
    ): String {
        return when (stage) {
            PullThresholdStage.IDLE -> ""
            PullThresholdStage.PULL_HINT -> if (isPureModeActive) strings.pullToRestoreSuggestions else strings.pullToHideSuggestions
            PullThresholdStage.TOGGLE_PURE_MODE -> strings.releaseToTogglePureMode
            PullThresholdStage.DISMISS_OVERLAY -> strings.releaseToDismissOverlay
        }
    }

    fun performStageTransitionHaptic(
        view: View,
        previous: PullThresholdStage,
        current: PullThresholdStage,
    ) {
        if (previous == current) return
        when (current) {
            PullThresholdStage.TOGGLE_PURE_MODE -> {
                val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                } else {
                    HapticFeedbackConstants.CLOCK_TICK
                }
                view.performHapticFeedback(code)
            }
            PullThresholdStage.DISMISS_OVERLAY -> {
                val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
                } else {
                    HapticFeedbackConstants.LONG_PRESS
                }
                view.performHapticFeedback(code)
            }
            else -> Unit
        }
    }
}

/**
 * Dual-threshold (`68 dp` / `145 dp`) pull-down `Canvas` capsule gauge drawn above the search bar
 * when `dragOffsetPx > 2f`, causing `0.0` layout shift on the main overlay column.
 */
@Composable
fun PullThresholdGauge(
    dragOffsetPx: Float,
    toggleThresholdPx: Float,
    dismissThresholdPx: Float,
    isPureModeActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val stage = PullThresholdLogic.classifyStage(
        dragOffsetPx = dragOffsetPx,
        toggleThresholdPx = toggleThresholdPx,
        dismissThresholdPx = dismissThresholdPx,
    )
    if (stage == PullThresholdStage.IDLE) return

    val progress = (dragOffsetPx / dismissThresholdPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val firstTickFraction = (toggleThresholdPx / dismissThresholdPx.coerceAtLeast(1f)).coerceIn(0.1f, 0.9f)

    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    val activeColor = when (stage) {
        PullThresholdStage.PULL_HINT -> MaterialTheme.colorScheme.onSurfaceVariant
        PullThresholdStage.TOGGLE_PURE_MODE -> MaterialTheme.colorScheme.primary
        PullThresholdStage.DISMISS_OVERLAY -> MaterialTheme.colorScheme.tertiary
        PullThresholdStage.IDLE -> MaterialTheme.colorScheme.primary
    }

    val pillBg = when (stage) {
        PullThresholdStage.DISMISS_OVERLAY -> MaterialTheme.colorScheme.tertiaryContainer
        PullThresholdStage.TOGGLE_PURE_MODE -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val labelColor = when (stage) {
        PullThresholdStage.DISMISS_OVERLAY -> MaterialTheme.colorScheme.onTertiaryContainer
        PullThresholdStage.TOGGLE_PURE_MODE -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = pillBg,
        tonalElevation = 4.dp,
        shadowElevation = 4.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .width(76.dp)
                    .height(10.dp)
            ) {
                val barHeight = 5.dp.toPx()
                val barTop = (size.height - barHeight) * 0.5f
                val radius = CornerRadius(barHeight * 0.5f, barHeight * 0.5f)

                // Background capsule track
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(0f, barTop),
                    size = Size(size.width, barHeight),
                    cornerRadius = radius,
                )

                // Filled progress capsule
                val fillW = (size.width * progress).coerceAtLeast(barHeight)
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(0f, barTop),
                    size = Size(fillW.coerceAtMost(size.width), barHeight),
                    cornerRadius = radius,
                )

                // 68 dp first threshold tick
                val tick1X = size.width * firstTickFraction
                drawLine(
                    color = tickColor,
                    start = Offset(tick1X, 0f),
                    end = Offset(tick1X, size.height),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                // 145 dp second threshold end cap marker
                val tick2X = size.width - 1.dp.toPx()
                drawLine(
                    color = tickColor,
                    start = Offset(tick2X, 0.5.dp.toPx()),
                    end = Offset(tick2X, size.height - 0.5.dp.toPx()),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            Spacer(Modifier.width(9.dp))

            Text(
                text = PullThresholdLogic.stageLabel(stage, isPureModeActive, strings),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = if (stage != PullThresholdStage.PULL_HINT) FontWeight.SemiBold else FontWeight.Medium,
                color = labelColor,
                maxLines = 1,
            )
        }
    }
}
