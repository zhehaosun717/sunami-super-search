package com.sunami.supersearch.ui.search

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sunami.supersearch.i18n.AppStrings
import com.sunami.supersearch.i18n.LocalAppStrings
import com.sunami.supersearch.model.SearchSuggestion
import com.sunami.supersearch.ui.theme.AppIcons
import com.sunami.supersearch.util.DictionarySenseRow
import com.sunami.supersearch.util.InlineFactVisualizer
import com.sunami.supersearch.util.LazyWordPronouncer
import com.sunami.supersearch.util.OnlineSuggestClient
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

/**
 * Lightweight cached vector glyphs used exclusively by inline micro-visualization hero cards.
 */
private object MicroVisIcons {
    private fun buildIcon(name: String, block: PathBuilder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = PathBuilder().apply(block).nodes,
            pathFillType = PathFillType.NonZero,
            fill = SolidColor(Color.Black),
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Bevel,
        ).build()
    }

    val Check: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        buildIcon("MicroVis.Check") {
            moveTo(9.0f, 16.17f)
            lineTo(4.83f, 12.0f)
            lineTo(3.41f, 13.41f)
            lineTo(9.0f, 19.0f)
            lineTo(21.0f, 7.0f)
            lineTo(19.59f, 5.59f)
            close()
        }
    }

    val Straighten: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        buildIcon("MicroVis.Straighten") {
            moveTo(21.0f, 6.0f)
            horizontalLineTo(3.0f)
            curveTo(1.9f, 6.0f, 1.0f, 6.9f, 1.0f, 8.0f)
            verticalLineToRelative(8.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(18.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            verticalLineTo(8.0f)
            curveTo(23.0f, 6.9f, 22.1f, 6.0f, 21.0f, 6.0f)
            close()
            moveTo(21.0f, 16.0f)
            horizontalLineTo(3.0f)
            verticalLineTo(8.0f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(4.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(8.0f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(4.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(8.0f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(4.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(8.0f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(4.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(8.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(16.0f)
            close()
        }
    }

    val Schedule: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        buildIcon("MicroVis.Schedule") {
            moveTo(11.99f, 2.0f)
            curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
            reflectiveCurveToRelative(4.47f, 10.0f, 9.99f, 10.0f)
            curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
            reflectiveCurveTo(17.52f, 2.0f, 11.99f, 2.0f)
            close()
            moveTo(12.0f, 20.0f)
            curveToRelative(-4.42f, 0.0f, -8.0f, -3.58f, -8.0f, -8.0f)
            reflectiveCurveToRelative(3.58f, -8.0f, 8.0f, -8.0f)
            reflectiveCurveToRelative(8.0f, 3.58f, 8.0f, 8.0f)
            reflectiveCurveToRelative(-3.58f, 8.0f, -8.0f, 8.0f)
            close()
            moveTo(12.5f, 7.0f)
            horizontalLineTo(11.0f)
            verticalLineToRelative(6.0f)
            lineToRelative(5.25f, 3.15f)
            lineToRelative(0.75f, -1.23f)
            lineToRelative(-4.5f, -2.67f)
            close()
        }
    }
}

@Composable
private fun AnimatedCopyIconButton(
    copied: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier) {
        AnimatedContent(
            targetState = copied,
            transitionSpec = {
                (fadeIn(tween(95)) + scaleIn(
                    initialScale = 0.72f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 1800f,
                    )
                )).togetherWith(
                    fadeOut(tween(75)) + scaleOut(targetScale = 0.72f, animationSpec = tween(75))
                )
            },
            label = "copyCheckMorph",
        ) { isCheck ->
            Icon(
                imageVector = if (isCheck) MicroVisIcons.Check else AppIcons.ContentCopy,
                contentDescription = contentDescription,
                tint = if (isCheck) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun CopyActionPill(
    label: String,
    copied: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (copied) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                targetState = copied,
                transitionSpec = {
                    (fadeIn(tween(90)) + scaleIn(
                        initialScale = 0.75f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = 1800f,
                        )
                    )).togetherWith(fadeOut(tween(70)))
                },
                label = "pillCopyMorph",
            ) { isCheck ->
                Icon(
                    imageVector = if (isCheck) MicroVisIcons.Check else AppIcons.ContentCopy,
                    contentDescription = null,
                    tint = if (isCheck) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(13.dp),
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum",
                ),
                color = if (copied) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
            )
        }
    }
}

/**
 * Dispatches `< 0.4 ms` Compose `Canvas` Inline Micro-Visualization Hero Cards for
 * [InlineFactVisualizer.InlineFactVisual] (Color, Unix Timestamp, and Conversion Dual-Tick Scale).
 */
@Composable
fun InlineFactHeroCard(
    fact: InlineFactVisualizer.InlineFactVisual,
    shape: RoundedCornerShape,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 4.dp,
        shadowElevation = 3.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        when (fact) {
            is InlineFactVisualizer.InlineFactVisual.ColorFact -> {
                ColorMicroVisCardContent(fact = fact, onCopyText = onCopyText)
            }
            is InlineFactVisualizer.InlineFactVisual.UnixTimestampFact -> {
                TimestampMicroVisCardContent(fact = fact, onCopyText = onCopyText)
            }
            is InlineFactVisualizer.InlineFactVisual.ConversionFact -> {
                ConversionMicroVisCardContent(fact = fact, onCopyText = onCopyText)
            }
            is InlineFactVisualizer.InlineFactVisual.WorldTimeFact -> {
                WorldTimeHorizonCard(fact = fact, onCopyText = onCopyText)
            }
            is InlineFactVisualizer.InlineFactVisual.FunctionPlotFact -> {
                FunctionPlotHeroCard(fact = fact, onCopyText = onCopyText)
            }
        }
    }
}

/**
 * Upgraded Math Hero Card with OpenType `tnum` tabular numerals, animated copy-to-checkmark morph,
 * and exact `Long`-range integer `HEX 0x... · BIN 0b...` monospaced base strip.
 */
@Composable
fun MathMicroVisCardContent(
    suggestion: SearchSuggestion.MathSuggestion,
    onCopyText: (String) -> Unit,
) {
    val view = LocalView.current
    val strings = LocalAppStrings.current
    var copyTrigger by remember(suggestion.key) { mutableIntStateOf(0) }
    var copiedMain by remember(suggestion.key) { mutableStateOf(false) }
    var copiedBaseTag by remember(suggestion.key) { mutableStateOf("") }

    LaunchedEffect(copyTrigger) {
        if (copyTrigger > 0) {
            delay(1350L)
            copiedMain = false
            copiedBaseTag = ""
        }
    }

    val baseInfo = remember(suggestion.formattedResult) {
        InlineFactVisualizer.analyzeIntegerBases(suggestion.formattedResult)
    }

    fun triggerCopy(value: String, baseTag: String = "") {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        if (baseTag.isEmpty()) {
            copiedMain = true
            copiedBaseTag = ""
        } else {
            copiedMain = false
            copiedBaseTag = baseTag
        }
        copyTrigger++
        onCopyText(value)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { triggerCopy(suggestion.formattedResult) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = AppIcons.Calculate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = suggestion.expression,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "= ${suggestion.formattedResult}",
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            AnimatedCopyIconButton(
                copied = copiedMain,
                contentDescription = strings.cdCopyResult,
                onClick = { triggerCopy(suggestion.formattedResult) },
            )
        }

        if (baseInfo != null) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "HEX ${baseInfo.hexFormatted}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum",
                            fontSize = 11.5.sp,
                        ),
                        fontWeight = FontWeight.Medium,
                        color = if (copiedBaseTag == "HEX") {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.clickable { triggerCopy(baseInfo.hexFormatted, baseTag = "HEX") },
                    )
                    Text(
                        text = " · ",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.outline,
                    )
                    Text(
                        text = "BIN ${baseInfo.binFormatted}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum",
                            fontSize = 11.5.sp,
                        ),
                        fontWeight = FontWeight.Medium,
                        color = if (copiedBaseTag == "BIN") {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.clickable { triggerCopy(baseInfo.binFormatted, baseTag = "BIN") },
                    )
                }
            }
        }
    }
}

// --- Instant Color Swatch + HSL Luminance Bar + WCAG 2.1 Contrast Badges ---

@Composable
private fun ColorMicroVisCardContent(
    fact: InlineFactVisualizer.InlineFactVisual.ColorFact,
    onCopyText: (String) -> Unit,
) {
    val view = LocalView.current
    val strings = LocalAppStrings.current
    var copyEpoch by remember(fact.key) { mutableIntStateOf(0) }
    var copiedSlot by remember(fact.key) { mutableStateOf("") }

    LaunchedEffect(copyEpoch) {
        if (copyEpoch > 0) {
            delay(1350L)
            copiedSlot = ""
        }
    }

    fun copyColorValue(text: String, slot: String) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        copiedSlot = slot
        copyEpoch++
        onCopyText(text)
    }

    val swatchColor = Color(fact.argbInt)
    val pureHueColor = remember(fact.hueDeg, fact.saturation) {
        Color.hsl(
            hue = fact.hueDeg.coerceIn(0f, 360f),
            saturation = fact.saturation.coerceIn(0f, 1f),
            lightness = 0.5f,
        )
    }
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val markerColor = MaterialTheme.colorScheme.onSurface
    val markerFill = MaterialTheme.colorScheme.surface

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { copyColorValue(fact.normalizedHex, "HEX") }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Rounded Color Swatch Canvas (with alpha checkerboard support)
            Canvas(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                if (fact.alpha < 255) {
                    val cell = size.width / 4f
                    for (r in 0 until 4) {
                        for (c in 0 until 4) {
                            val checker = if ((r + c) % 2 == 0) Color(0xFFE0E0E0) else Color(0xFFA8A8A8)
                            drawRect(
                                color = checker,
                                topLeft = Offset(c * cell, r * cell),
                                size = Size(cell, cell),
                            )
                        }
                    }
                }
                val corner = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                drawRoundRect(
                    color = swatchColor,
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = outlineColor.copy(alpha = 0.65f),
                    cornerRadius = corner,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.colorCardHeader,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = fact.normalizedHex,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum",
                    ),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${fact.rgbCss} · ${fact.hslCss}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.End,
            ) {
                CopyActionPill(
                    label = "#HEX",
                    copied = copiedSlot == "HEX",
                    onClick = { copyColorValue(fact.normalizedHex, "HEX") },
                )
                CopyActionPill(
                    label = "rgb()",
                    copied = copiedSlot == "RGB",
                    onClick = { copyColorValue(fact.rgbCss, "RGB") },
                )
            }
        }

        // HSL Lightness & Relative Luminance Marker Canvas
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val lPct = (fact.hslLightness * 100f).roundToInt()
            val yFmt = String.format(Locale.ROOT, "%.2f", fact.relativeLuminance)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = String.format(Locale.ROOT, strings.colorHslLightnessTemplate, lPct),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = String.format(Locale.ROOT, strings.colorWcagLuminanceTemplate, yFmt),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
            ) {
                val trackH = 7.dp.toPx()
                val trackTop = (size.height - trackH) * 0.5f
                val corner = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                val gradient = Brush.horizontalGradient(
                    colors = listOf(Color.Black, pureHueColor, Color.White),
                )
                drawRoundRect(
                    brush = gradient,
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width, trackH),
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = outlineColor.copy(alpha = 0.55f),
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width, trackH),
                    cornerRadius = corner,
                    style = Stroke(width = 1.dp.toPx()),
                )

                // Relative luminance bottom tick
                val lumX = (fact.relativeLuminance.toFloat().coerceIn(0f, 1f)) * size.width
                drawLine(
                    color = markerColor.copy(alpha = 0.55f),
                    start = Offset(lumX, trackTop + trackH),
                    end = Offset(lumX, size.height),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                // HSL Lightness primary circular thumb marker
                val markerX = (fact.hslLightness.coerceIn(0f, 1f)) * size.width
                val center = Offset(markerX.coerceIn(5.dp.toPx(), size.width - 5.dp.toPx()), size.height * 0.5f)
                drawCircle(
                    color = markerColor,
                    radius = 5.5.dp.toPx(),
                    center = center,
                )
                drawCircle(
                    color = markerFill,
                    radius = 3.2.dp.toPx(),
                    center = center,
                )
            }
        }

        // WCAG 2.1 Contrast Badges against #FFFFFF and #000000
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WcagContrastBadge(
                bgLabel = strings.colorOnWhiteBg,
                swatchDotColor = Color.White,
                ratio = fact.contrastOnWhite,
                grade = fact.gradeOnWhite,
                lowContrastBadgeLabel = strings.wcagLowContrastBadge,
                modifier = Modifier.weight(1f),
            )
            WcagContrastBadge(
                bgLabel = strings.colorOnBlackBg,
                swatchDotColor = Color.Black,
                ratio = fact.contrastOnBlack,
                grade = fact.gradeOnBlack,
                lowContrastBadgeLabel = strings.wcagLowContrastBadge,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun WcagContrastBadge(
    bgLabel: String,
    swatchDotColor: Color,
    ratio: Double,
    grade: InlineFactVisualizer.WcagGrade,
    lowContrastBadgeLabel: String,
    modifier: Modifier = Modifier,
) {
    val passes = grade != InlineFactVisualizer.WcagGrade.LOW
    val containerColor = if (passes) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val badgeBg = when (grade) {
        InlineFactVisualizer.WcagGrade.AAA -> MaterialTheme.colorScheme.primary
        InlineFactVisualizer.WcagGrade.AA -> MaterialTheme.colorScheme.primary.copy(alpha = 0.82f)
        InlineFactVisualizer.WcagGrade.LOW -> MaterialTheme.colorScheme.outlineVariant
    }
    val badgeFg = when (grade) {
        InlineFactVisualizer.WcagGrade.AAA,
        InlineFactVisualizer.WcagGrade.AA -> MaterialTheme.colorScheme.onPrimary
        InlineFactVisualizer.WcagGrade.LOW -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(swatchDotColor)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
            )
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bgLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = String.format(Locale.ROOT, "%.2f:1", ratio),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum",
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = badgeBg,
            ) {
                Text(
                    text = if (grade == InlineFactVisualizer.WcagGrade.LOW) lowContrastBadgeLabel else grade.badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

// --- Instant Unix Timestamp + 24h Day-Progress Canvas Timeline ---

@Composable
private fun TimestampMicroVisCardContent(
    fact: InlineFactVisualizer.InlineFactVisual.UnixTimestampFact,
    onCopyText: (String) -> Unit,
) {
    val view = LocalView.current
    val strings = LocalAppStrings.current
    var copyEpoch by remember(fact.key) { mutableIntStateOf(0) }
    var copiedSlot by remember(fact.key) { mutableStateOf("") }

    LaunchedEffect(copyEpoch) {
        if (copyEpoch > 0) {
            delay(1350L)
            copiedSlot = ""
        }
    }

    fun triggerCopy(value: String, slot: String) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        copiedSlot = slot
        copyEpoch++
        onCopyText(value)
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val tickColor = MaterialTheme.colorScheme.outline
    val daylightBandColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { triggerCopy(fact.localFormatted, "LOCAL") }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = MicroVisIcons.Schedule,
                contentDescription = null,
                tint = primaryColor,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = String.format(
                        Locale.ROOT,
                        if (fact.isMillisecondsInput) strings.timestampHeaderMsTemplate else strings.timestampHeaderSecTemplate,
                        fact.relativeLabel,
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = primaryColor,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = fact.localFormatted,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum",
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = fact.localZoneLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
                Text(
                    text = fact.utcFormatted,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.End,
            ) {
                CopyActionPill(
                    label = strings.timestampLocalPill,
                    copied = copiedSlot == "LOCAL",
                    onClick = { triggerCopy(fact.localFormatted, "LOCAL") },
                )
                CopyActionPill(
                    label = "ISO",
                    copied = copiedSlot == "ISO",
                    onClick = { triggerCopy(fact.iso8601Utc, "ISO") },
                )
            }
        }

        // 24h Day-Progress Canvas Timeline Tick
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
            ) {
                val barH = 6.dp.toPx()
                val barTop = (size.height - barH) * 0.5f
                val corner = CornerRadius(barH * 0.5f, barH * 0.5f)

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(0f, barTop),
                    size = Size(size.width, barH),
                    cornerRadius = corner,
                )

                // Daylight 06:00..18:00 subtle band
                drawRect(
                    color = daylightBandColor,
                    topLeft = Offset(size.width * 0.25f, barTop),
                    size = Size(size.width * 0.50f, barH),
                )

                // Elapsed local day fill
                val localX = (fact.localDayProgress.coerceIn(0f, 1f)) * size.width
                if (localX > 1f) {
                    drawRoundRect(
                        color = primaryColor.copy(alpha = 0.78f),
                        topLeft = Offset(0f, barTop),
                        size = Size(localX.coerceAtLeast(barH), barH),
                        cornerRadius = corner,
                    )
                }

                // 24h major (every 6h) & minor (every 2h) ticks
                for (hour in 0..24 step 2) {
                    val tx = (hour / 24f) * size.width
                    val isMajor = hour % 6 == 0
                    val tickHalf = if (isMajor) size.height * 0.44f else size.height * 0.24f
                    drawLine(
                        color = tickColor.copy(alpha = if (isMajor) 0.75f else 0.38f),
                        start = Offset(tx, size.height * 0.5f - tickHalf),
                        end = Offset(tx, size.height * 0.5f + tickHalf),
                        strokeWidth = if (isMajor) 1.3.dp.toPx() else 0.9.dp.toPx(),
                    )
                }

                // Local day-progress needle
                val clampedX = localX.coerceIn(3.dp.toPx(), size.width - 3.dp.toPx())
                drawLine(
                    color = primaryColor,
                    start = Offset(clampedX, 0f),
                    end = Offset(clampedX, size.height),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = primaryColor,
                    radius = 3.6.dp.toPx(),
                    center = Offset(clampedX, size.height * 0.5f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val pctFormatted = String.format(Locale.ROOT, "%.1f", fact.localDayProgress * 100f)
                val pctText = String.format(Locale.ROOT, strings.timestampDayProgressTemplate, pctFormatted)
                Text(
                    text = "00:00",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "12:00 · $pctText",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "24:00",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// --- Conversion Dual-Tick Scale / Reference Anchor Gauge ---

@Composable
private fun ConversionMicroVisCardContent(
    fact: InlineFactVisualizer.InlineFactVisual.ConversionFact,
    onCopyText: (String) -> Unit,
) {
    val view = LocalView.current
    val strings = LocalAppStrings.current
    var copyEpoch by remember(fact.key) { mutableIntStateOf(0) }
    var copied by remember(fact.key) { mutableStateOf(false) }

    LaunchedEffect(copyEpoch) {
        if (copyEpoch > 0) {
            delay(1350L)
            copied = false
        }
    }

    fun triggerCopy() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        copied = true
        copyEpoch++
        onCopyText(fact.primaryReadout)
    }

    val headerLabel = when (fact.dimension) {
        InlineFactVisualizer.ConversionDimension.TEMPERATURE -> strings.convHeaderTemperature
        InlineFactVisualizer.ConversionDimension.CURRENCY -> strings.convHeaderCurrency
        InlineFactVisualizer.ConversionDimension.DATA_STORAGE -> strings.convHeaderStorage
        InlineFactVisualizer.ConversionDimension.LENGTH -> strings.convHeaderLength
        InlineFactVisualizer.ConversionDimension.MASS -> strings.convHeaderMass
        InlineFactVisualizer.ConversionDimension.VOLUME -> strings.convHeaderVolume
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { triggerCopy() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = MicroVisIcons.Straighten,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = headerLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = fact.primaryReadout,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = fact.secondaryReadout,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AnimatedCopyIconButton(
                copied = copied,
                contentDescription = strings.cdCopyConversion,
                onClick = { triggerCopy() },
            )
        }

        ConversionDualTickCanvas(scale = fact.scaleModel, strings = strings)
    }
}

@Composable
private fun ConversionDualTickCanvas(
    scale: InlineFactVisualizer.ConversionScaleModel,
    strings: AppStrings,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.tertiary
    val spineColor = MaterialTheme.colorScheme.outlineVariant
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val containerBg = MaterialTheme.colorScheme.surfaceContainerHigh

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerBg,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Top scale unit & boundary labels
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val topFirst = scale.topTicks.firstOrNull()?.label.orEmpty()
                val topLast = scale.topTicks.lastOrNull()?.label.orEmpty()
                Text(
                    text = String.format(Locale.ROOT, strings.convScaleUnitLabelTemplate, scale.topUnitLabel, topFirst),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = topLast,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
            ) {
                val midY = size.height * 0.5f
                val leftPad = 3.dp.toPx()
                val usableW = (size.width - leftPad * 2f).coerceAtLeast(1f)

                when (scale.kind) {
                    InlineFactVisualizer.ScaleKind.PROPORTIONAL_BAR -> {
                        val barH = 5.dp.toPx()
                        val topBarY = midY - barH - 1.5.dp.toPx()
                        val botBarY = midY + 1.5.dp.toPx()
                        val corner = CornerRadius(barH * 0.5f, barH * 0.5f)

                        // Background tracks
                        drawRoundRect(
                            color = spineColor.copy(alpha = 0.4f),
                            topLeft = Offset(leftPad, topBarY),
                            size = Size(usableW, barH),
                            cornerRadius = corner,
                        )
                        drawRoundRect(
                            color = spineColor.copy(alpha = 0.4f),
                            topLeft = Offset(leftPad, botBarY),
                            size = Size(usableW, barH),
                            cornerRadius = corner,
                        )

                        val topFill = (usableW * scale.markerFraction.coerceIn(0.06f, 1f))
                        val botFill = (usableW * scale.secondaryFraction.coerceIn(0.06f, 1f))
                        drawRoundRect(
                            color = primaryColor,
                            topLeft = Offset(leftPad, topBarY),
                            size = Size(topFill, barH),
                            cornerRadius = corner,
                        )
                        drawRoundRect(
                            color = secondaryColor.copy(alpha = 0.85f),
                            topLeft = Offset(leftPad, botBarY),
                            size = Size(botFill, barH),
                            cornerRadius = corner,
                        )
                    }

                    InlineFactVisualizer.ScaleKind.DUAL_UNIT_RULER,
                    InlineFactVisualizer.ScaleKind.TEMPERATURE_ANCHORS -> {
                        // Central ruler spine
                        drawLine(
                            color = spineColor,
                            start = Offset(leftPad, midY),
                            end = Offset(leftPad + usableW, midY),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round,
                        )

                        // Filled active span up to markerFraction
                        val markerX = leftPad + usableW * scale.markerFraction.coerceIn(0f, 1f)
                        drawLine(
                            color = primaryColor.copy(alpha = 0.75f),
                            start = Offset(leftPad, midY),
                            end = Offset(markerX, midY),
                            strokeWidth = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                        )

                        // Top unit ticks (pointing upward from spine)
                        for (t in scale.topTicks) {
                            val tx = leftPad + usableW * t.fraction.coerceIn(0f, 1f)
                            val tickLen = if (t.isMajor) 7.5.dp.toPx() else 4.dp.toPx()
                            drawLine(
                                color = tickColor.copy(alpha = 0.72f),
                                start = Offset(tx, midY),
                                end = Offset(tx, midY - tickLen),
                                strokeWidth = if (t.isMajor) 1.3.dp.toPx() else 0.9.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }

                        // Bottom unit ticks (pointing downward from spine at true target ratio!)
                        for (t in scale.bottomTicks) {
                            val tx = leftPad + usableW * t.fraction.coerceIn(0f, 1f)
                            val tickLen = if (t.isMajor) 7.5.dp.toPx() else 4.dp.toPx()
                            drawLine(
                                color = secondaryColor.copy(alpha = 0.78f),
                                start = Offset(tx, midY),
                                end = Offset(tx, midY + tickLen),
                                strokeWidth = if (t.isMajor) 1.3.dp.toPx() else 0.9.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }

                        // Sub-divisions along top & bottom edges for tactile vernier ruler feel
                        if (scale.kind == InlineFactVisualizer.ScaleKind.DUAL_UNIT_RULER && scale.topTicks.size >= 2) {
                            val topStepFrac = (scale.topTicks[1].fraction - scale.topTicks[0].fraction) * 0.5f
                            if (topStepFrac > 0.03f) {
                                var f = topStepFrac
                                while (f < 0.99f) {
                                    val tx = leftPad + usableW * f
                                    drawLine(
                                        color = tickColor.copy(alpha = 0.35f),
                                        start = Offset(tx, midY),
                                        end = Offset(tx, midY - 3.8.dp.toPx()),
                                        strokeWidth = 0.9.dp.toPx(),
                                    )
                                    f += topStepFrac * 2f
                                }
                            }
                        }

                        // Queried value cursor needle cutting across both top & bottom scales
                        drawLine(
                            color = primaryColor,
                            start = Offset(markerX, 1.dp.toPx()),
                            end = Offset(markerX, size.height - 1.dp.toPx()),
                            strokeWidth = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawCircle(
                            color = primaryColor,
                            radius = 3.5.dp.toPx(),
                            center = Offset(markerX, midY),
                        )
                    }
                }
            }

            // Bottom scale unit & comparison note
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val botFirst = scale.bottomTicks.firstOrNull()?.label.orEmpty()
                val botLast = scale.bottomTicks.lastOrNull()?.label.orEmpty()
                Text(
                    text = if (scale.kind == InlineFactVisualizer.ScaleKind.TEMPERATURE_ANCHORS) {
                        scale.comparisonNote
                    } else {
                        String.format(Locale.ROOT, strings.convScaleUnitLabelTemplate, scale.bottomUnitLabel, botFirst)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (scale.kind != InlineFactVisualizer.ScaleKind.TEMPERATURE_ANCHORS) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = botLast,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

// --- Interactive Single-Variable Function Curve Plotter Card (Switch Aesthetic + Scrubber) ---

@Composable
fun FunctionPlotHeroCard(
    fact: InlineFactVisualizer.InlineFactVisual.FunctionPlotFact,
    onCopyText: (String) -> Unit,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val strings = LocalAppStrings.current
    var copyEpoch by remember(fact.key) { mutableIntStateOf(0) }
    var copied by remember(fact.key) { mutableStateOf(false) }

    LaunchedEffect(copyEpoch) {
        if (copyEpoch > 0) {
            delay(1350L)
            copied = false
        }
    }

    val initialX = remember(fact.key) {
        val nearZeroFeature = fact.featurePoints.firstOrNull { abs(it.x) <= 0.14 }
        when {
            nearZeroFeature != null -> nearZeroFeature.x
            fact.evaluateAt(0.0) != null -> 0.0
            fact.featurePoints.isNotEmpty() -> fact.featurePoints.first().x
            else -> 1.0
        }
    }

    var scrubX by remember(fact.key) { mutableDoubleStateOf(initialX) }
    var snappedFeature by remember(fact.key) {
        mutableStateOf(fact.featurePoints.firstOrNull { abs(it.x - initialX) <= 1e-4 })
    }
    var lastSnappedIndex by remember(fact.key) {
        mutableIntStateOf(fact.featurePoints.indexOfFirst { abs(it.x - initialX) <= 1e-4 })
    }

    val scrubY = remember(fact.key, scrubX, snappedFeature) {
        snappedFeature?.y ?: fact.evaluateAt(scrubX)
    }

    val horizontalPadPx = with(density) { 10.dp.toPx() }
    val verticalPadPx = with(density) { 8.dp.toPx() }

    fun updateScrubPosition(px: Float, canvasWidthPx: Float) {
        if (canvasWidthPx <= 1f) return
        val usableW = (canvasWidthPx - horizontalPadPx * 2f).coerceAtLeast(1f)
        val frac = ((px - horizontalPadPx) / usableW).coerceIn(0f, 1f)
        val rawX = fact.xMin + frac * (fact.xMax - fact.xMin)

        var bestIdx = -1
        var bestDist = Double.MAX_VALUE
        for (i in fact.featurePoints.indices) {
            val dist = abs(fact.featurePoints[i].x - rawX)
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = i
            }
        }

        if (bestIdx >= 0 && bestDist <= 0.14) {
            val fp = fact.featurePoints[bestIdx]
            scrubX = fp.x
            snappedFeature = fp
            if (lastSnappedIndex != bestIdx) {
                lastSnappedIndex = bestIdx
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        } else {
            scrubX = rawX
            snappedFeature = null
            lastSnappedIndex = -1
        }
    }

    val readoutText = remember(scrubX, scrubY, strings) {
        val xStr = formatPlotCoord(scrubX)
        if (scrubY != null) {
            "x=$xStr  y=${formatPlotCoord(scrubY)}"
        } else {
            String.format(Locale.ROOT, strings.plotUndefinedAtXTemplate, xStr)
        }
    }

    fun triggerCopy() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        copied = true
        copyEpoch++
        val copyPayload = if (scrubY != null) {
            "${fact.displayFormula} ($readoutText)"
        } else {
            fact.displayFormula
        }
        onCopyText(copyPayload)
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val extremumColor = Color(0xFFE08B00)
    val rootColor = MaterialTheme.colorScheme.tertiary
    val axisColor = MaterialTheme.colorScheme.outline
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header: Function formula + Live tnum coordinate pill + Copy button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = primaryColor.copy(alpha = 0.14f),
                modifier = Modifier.size(28.dp),
            ) {
                Canvas(modifier = Modifier.padding(5.dp)) {
                    val path = Path()
                    val steps = 16
                    for (s in 0..steps) {
                        val t = s / steps.toFloat()
                        val px = t * size.width
                        val py = size.height * 0.5f - sin(t * 2.0 * PI).toFloat() * (size.height * 0.36f)
                        if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    drawPath(
                        path = path,
                        color = primaryColor,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            Text(
                text = fact.displayFormula,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum",
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            Spacer(Modifier.width(6.dp))

            // Crisp Switch-style coordinate readout capsule
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (snappedFeature != null) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                modifier = Modifier.clickable { triggerCopy() },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    val activeFeature = snappedFeature
                    if (activeFeature != null) {
                        val badgeColor = if (activeFeature.kind == InlineFactVisualizer.PlotFeatureKind.ROOT) {
                            rootColor
                        } else {
                            extremumColor
                        }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = badgeColor.copy(alpha = 0.20f),
                        ) {
                            Text(
                                text = when (activeFeature.kind) {
                                    InlineFactVisualizer.PlotFeatureKind.ROOT -> strings.plotRootBadge
                                    InlineFactVisualizer.PlotFeatureKind.EXTREMUM -> strings.plotExtremumBadge
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Text(
                        text = readoutText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum",
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = if (snappedFeature != null) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                    )
                }
            }

            AnimatedCopyIconButton(
                copied = copied,
                contentDescription = strings.cdCopyCoordinates,
                onClick = { triggerCopy() },
                modifier = Modifier.size(32.dp),
            )
        }

        // Crisp Switch-Menu Geometric Plotter Stage (~108.dp) with Horizontal Scrubber
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = surfaceColor,
            border = BorderStroke(1.dp, gridColor.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
                    .pointerInput(fact.key) {
                        detectTapGestures(
                            onPress = { offset ->
                                updateScrubPosition(offset.x, size.width.toFloat())
                            }
                        )
                    }
                    .pointerInput(fact.key) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                updateScrubPosition(offset.x, size.width.toFloat())
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                updateScrubPosition(change.position.x, size.width.toFloat())
                            },
                        )
                    }
            ) {
                val left = horizontalPadPx
                val right = (size.width - horizontalPadPx).coerceAtLeast(left + 1f)
                val top = verticalPadPx
                val bottom = (size.height - verticalPadPx).coerceAtLeast(top + 1f)
                val plotW = right - left
                val plotH = bottom - top
                val xSpan = (fact.xMax - fact.xMin).coerceAtLeast(1e-6)
                val ySpan = (fact.yMax - fact.yMin).coerceAtLeast(1e-6)

                fun mapX(x: Double): Float =
                    (left + ((x - fact.xMin) / xSpan) * plotW).toFloat()

                fun mapY(y: Double): Float =
                    (bottom - ((y - fact.yMin) / ySpan) * plotH).toFloat()

                // 1. Subtle Switch geometric grid subdivisions
                for (gx in intArrayOf(-4, -2, 2, 4)) {
                    if (gx.toDouble() in fact.xMin..fact.xMax) {
                        val px = mapX(gx.toDouble())
                        drawLine(
                            color = gridColor.copy(alpha = 0.30f),
                            start = Offset(px, top),
                            end = Offset(px, bottom),
                            strokeWidth = 0.8.dp.toPx(),
                        )
                    }
                }
                for (frac in floatArrayOf(0.25f, 0.5f, 0.75f)) {
                    val py = top + plotH * frac
                    drawLine(
                        color = gridColor.copy(alpha = 0.24f),
                        start = Offset(left, py),
                        end = Offset(right, py),
                        strokeWidth = 0.8.dp.toPx(),
                    )
                }

                // 2. Zero axes (x = 0 and y = 0)
                if (0.0 in fact.xMin..fact.xMax) {
                    val xZeroPx = mapX(0.0)
                    drawLine(
                        color = axisColor.copy(alpha = 0.55f),
                        start = Offset(xZeroPx, top),
                        end = Offset(xZeroPx, bottom),
                        strokeWidth = 1.2.dp.toPx(),
                    )
                }
                if (0.0 in fact.yMin..fact.yMax) {
                    val yZeroPx = mapY(0.0)
                    drawLine(
                        color = axisColor.copy(alpha = 0.55f),
                        start = Offset(left, yZeroPx),
                        end = Offset(right, yZeroPx),
                        strokeWidth = 1.2.dp.toPx(),
                    )
                }

                // 3. Anti-aliased continuous curve segments clipped cleanly at [yMin, yMax]
                val curvePath = Path()
                for (seg in fact.segments) {
                    if (seg.isEmpty()) continue
                    var penDown = false
                    if (seg.size == 1) {
                        val p = seg[0]
                        if (p.y in fact.yMin..fact.yMax) {
                            drawCircle(
                                color = primaryColor,
                                radius = 2.dp.toPx(),
                                center = Offset(mapX(p.x), mapY(p.y)),
                            )
                        }
                        continue
                    }

                    for (idx in 0 until seg.lastIndex) {
                        val p0 = seg[idx]
                        val p1 = seg[idx + 1]
                        val clipped = clipSegmentToYBounds(p0.x, p0.y, p1.x, p1.y, fact.yMin, fact.yMax)
                        if (clipped == null) {
                            penDown = false
                            continue
                        }
                        val (cx0, cy0, cx1, cy1) = clipped
                        if (!penDown || abs(cx0 - p0.x) > 1e-7 || abs(cy0 - p0.y) > 1e-7) {
                            curvePath.moveTo(mapX(cx0), mapY(cy0))
                            penDown = true
                        }
                        curvePath.lineTo(mapX(cx1), mapY(cy1))
                        if (abs(cx1 - p1.x) > 1e-7 || abs(cy1 - p1.y) > 1e-7) {
                            penDown = false
                        }
                    }
                }

                drawPath(
                    path = curvePath,
                    color = primaryColor,
                    style = Stroke(
                        width = 2.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                // 4. Distinct feature dots on visible roots & local extrema
                for (fp in fact.featurePoints) {
                    val fx = mapX(fp.x)
                    val fy = mapY(fp.y)
                    val dotColor = if (fp.kind == InlineFactVisualizer.PlotFeatureKind.ROOT) {
                        rootColor
                    } else {
                        extremumColor
                    }
                    drawCircle(
                        color = dotColor,
                        radius = 4.dp.toPx(),
                        center = Offset(fx, fy),
                    )
                    drawCircle(
                        color = surfaceColor,
                        radius = 2.dp.toPx(),
                        center = Offset(fx, fy),
                    )
                }

                // 5. Tactile scrubber crosshair & snapped bullseye cursor
                val cursorPxX = mapX(scrubX).coerceIn(left, right)
                drawLine(
                    color = primaryColor.copy(alpha = 0.45f),
                    start = Offset(cursorPxX, top),
                    end = Offset(cursorPxX, bottom),
                    strokeWidth = 1.2.dp.toPx(),
                )

                val curY = scrubY
                if (curY != null && curY in fact.yMin..fact.yMax) {
                    val cursorPxY = mapY(curY)
                    drawLine(
                        color = primaryColor.copy(alpha = 0.25f),
                        start = Offset(left, cursorPxY),
                        end = Offset(right, cursorPxY),
                        strokeWidth = 1.dp.toPx(),
                    )
                    val cursorAccent = when (snappedFeature?.kind) {
                        InlineFactVisualizer.PlotFeatureKind.ROOT -> rootColor
                        InlineFactVisualizer.PlotFeatureKind.EXTREMUM -> extremumColor
                        null -> primaryColor
                    }
                    drawCircle(
                        color = cursorAccent.copy(alpha = 0.22f),
                        radius = 8.dp.toPx(),
                        center = Offset(cursorPxX, cursorPxY),
                    )
                    drawCircle(
                        color = surfaceColor,
                        radius = 4.8.dp.toPx(),
                        center = Offset(cursorPxX, cursorPxY),
                    )
                    drawCircle(
                        color = cursorAccent,
                        radius = 3.4.dp.toPx(),
                        center = Offset(cursorPxX, cursorPxY),
                    )
                }
            }
        }

        // Compact range & tactile hint footer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "x [${formatRangeBound(fact.xMin)}, ${formatRangeBound(fact.xMax)}]",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = if (fact.featurePoints.isNotEmpty()) strings.plotScrubSnapHint else strings.plotScrubExploreHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = "y [${formatRangeBound(fact.yMin)}, ${formatRangeBound(fact.yMax)}]",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private data class ClippedPlotLine(
    val x0: Double,
    val y0: Double,
    val x1: Double,
    val y1: Double,
)

private fun clipSegmentToYBounds(
    x0: Double,
    y0: Double,
    x1: Double,
    y1: Double,
    yMin: Double,
    yMax: Double,
): ClippedPlotLine? {
    if ((y0 < yMin && y1 < yMin) || (y0 > yMax && y1 > yMax)) return null
    var cx0 = x0
    var cy0 = y0
    var cx1 = x1
    var cy1 = y1
    val dy = y1 - y0

    if (cy0 < yMin && abs(dy) > 1e-12) {
        val t = (yMin - y0) / dy
        cx0 = x0 + t * (x1 - x0)
        cy0 = yMin
    } else if (cy0 > yMax && abs(dy) > 1e-12) {
        val t = (yMax - y0) / dy
        cx0 = x0 + t * (x1 - x0)
        cy0 = yMax
    }

    if (cy1 < yMin && abs(dy) > 1e-12) {
        val t = (yMin - y0) / dy
        cx1 = x0 + t * (x1 - x0)
        cy1 = yMin
    } else if (cy1 > yMax && abs(dy) > 1e-12) {
        val t = (yMax - y0) / dy
        cx1 = x0 + t * (x1 - x0)
        cy1 = yMax
    }

    if (cy0 !in (yMin - 1e-6)..(yMax + 1e-6) || cy1 !in (yMin - 1e-6)..(yMax + 1e-6)) {
        return null
    }
    return ClippedPlotLine(cx0, cy0, cx1, cy1)
}

private fun formatPlotCoord(v: Double): String {
    if (!v.isFinite()) return "NaN"
    val clean = if (abs(v) < 0.005) 0.0 else v
    return String.format(Locale.ROOT, "%.2f", clean)
}

private fun formatRangeBound(v: Double): String {
    if (!v.isFinite()) return "NaN"
    val clean = if (abs(v) < 0.005) 0.0 else v
    val roundedInt = clean.roundToInt()
    return if (abs(clean - roundedInt.toDouble()) < 0.005) {
        roundedInt.toString()
    } else {
        String.format(Locale.ROOT, "%.2f", clean)
    }
}

// --- 24h Day/Night Horizon World Time & Timezone Card ---

@Composable
fun WorldTimeHorizonCard(
    fact: InlineFactVisualizer.InlineFactVisual.WorldTimeFact,
    onCopyText: (String) -> Unit,
) {
    val view = LocalView.current
    val strings = LocalAppStrings.current
    var copyEpoch by remember(fact.key) { mutableIntStateOf(0) }
    var copied by remember(fact.key) { mutableStateOf(false) }

    LaunchedEffect(copyEpoch) {
        if (copyEpoch > 0) {
            delay(1350L)
            copied = false
        }
    }

    fun triggerCopy() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        copied = true
        copyEpoch++
        onCopyText(fact.primaryCopyText)
    }

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainer
    val localMarkerColor = MaterialTheme.colorScheme.onSurfaceVariant

    val phaseAccent = when (fact.dayPhase) {
        InlineFactVisualizer.WorldDayPhase.DAWN -> if (isDark) Color(0xFFFFB27D) else Color(0xFFD96B27)
        InlineFactVisualizer.WorldDayPhase.DAYLIGHT -> if (isDark) Color(0xFFFFD166) else Color(0xFFC98A00)
        InlineFactVisualizer.WorldDayPhase.DUSK -> if (isDark) Color(0xFFF4978E) else Color(0xFFC85A53)
        InlineFactVisualizer.WorldDayPhase.NIGHT -> if (isDark) Color(0xFF8FB8FF) else Color(0xFF3B5BDB)
    }

    val nightBand = if (isDark) Color(0xFF232B42) else Color(0xFFDCE3F4)
    val dawnBand = if (isDark) Color(0xFF4F382E) else Color(0xFFFCE4D4)
    val dayBand = if (isDark) Color(0xFF4A4428) else Color(0xFFFDF1C8)
    val duskBand = if (isDark) Color(0xFF493142) else Color(0xFFF8DCE4)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { triggerCopy() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Geometric Day-Phase Icon Badge (Dawn / Daylight / Dusk / Night)
            DayPhaseGeometricBadge(
                phase = fact.dayPhase,
                accentColor = phaseAccent,
            )

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                // City + UTC Zone + Day Phase + Offset badges
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = fact.cityLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    WorldMetaBadge(
                        text = fact.targetUtcBadge,
                        bg = MaterialTheme.colorScheme.surfaceContainerHighest,
                        fg = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    WorldMetaBadge(
                        text = when (fact.dayPhase) {
                            InlineFactVisualizer.WorldDayPhase.DAWN -> strings.dayPhaseDawn
                            InlineFactVisualizer.WorldDayPhase.DAYLIGHT -> strings.dayPhaseDaylight
                            InlineFactVisualizer.WorldDayPhase.DUSK -> strings.dayPhaseDusk
                            InlineFactVisualizer.WorldDayPhase.NIGHT -> strings.dayPhaseNight
                        },
                        bg = phaseAccent.copy(alpha = 0.16f),
                        fg = phaseAccent,
                    )
                    WorldMetaBadge(
                        text = fact.offsetBadge,
                        bg = primaryColor.copy(alpha = 0.14f),
                        fg = primaryColor,
                    )
                }

                // Big tnum Clock + Relative Day + Paired Local Clock Capsule
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = fact.targetClockHm,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum",
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    val isTodayTarget = fact.relativeDayBadge == strings.dayToday
                    val isTodayLocal = fact.localRelativeDayBadge == strings.dayToday
                    if (!fact.isExplicitTimeConversion || !isTodayTarget) {
                        WorldMetaBadge(
                            text = fact.relativeDayBadge,
                            bg = if (isTodayTarget) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.tertiaryContainer
                            },
                            fg = if (isTodayTarget) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            },
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (fact.isExplicitTimeConversion) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ) {
                        val localTag = if (fact.isExplicitTimeConversion && !isTodayLocal) {
                            String.format(Locale.ROOT, strings.worldLocalDeviceClockWithDayTemplate, fact.localClockHm, fact.localRelativeDayBadge)
                        } else {
                            String.format(Locale.ROOT, strings.worldLocalDeviceClockTemplate, fact.localClockHm)
                        }
                        Text(
                            text = localTag,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontFeatureSettings = "tnum",
                            ),
                            fontWeight = if (fact.isExplicitTimeConversion) FontWeight.Bold else FontWeight.Medium,
                            color = if (fact.isExplicitTimeConversion) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            AnimatedCopyIconButton(
                copied = copied,
                contentDescription = strings.cdCopyWorldTime,
                onClick = { triggerCopy() },
            )
        }

        // 24h Dawn / Daylight / Dusk / Night Horizon Track with Dual Markers (本机 & 目标地)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
            ) {
                val trackH = 10.dp.toPx()
                val trackTop = (size.height - trackH) * 0.5f
                val corner = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                val w = size.width

                // Base rounded night track (00:00 .. 24:00)
                drawRoundRect(
                    color = nightBand,
                    topLeft = Offset(0f, trackTop),
                    size = Size(w, trackH),
                    cornerRadius = corner,
                )

                // Dawn band (05:00 .. 08:00)
                drawRect(
                    color = dawnBand,
                    topLeft = Offset(w * (5f / 24f), trackTop),
                    size = Size(w * (3f / 24f), trackH),
                )
                // Daylight band (08:00 .. 17:00)
                drawRect(
                    color = dayBand,
                    topLeft = Offset(w * (8f / 24f), trackTop),
                    size = Size(w * (9f / 24f), trackH),
                )
                // Dusk band (17:00 .. 20:00)
                drawRect(
                    color = duskBand,
                    topLeft = Offset(w * (17f / 24f), trackTop),
                    size = Size(w * (3f / 24f), trackH),
                )

                // Subtle 6h ticks (06:00, 12:00, 18:00)
                for (h in intArrayOf(6, 12, 18)) {
                    val tx = (h / 24f) * w
                    drawLine(
                        color = localMarkerColor.copy(alpha = 0.35f),
                        start = Offset(tx, trackTop),
                        end = Offset(tx, trackTop + trackH),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                val pad = 5.dp.toPx()
                val localX = (fact.localDayProgress * w).coerceIn(pad, (w - pad).coerceAtLeast(pad))
                val targetX = (fact.targetDayProgress * w).coerceIn(pad, (w - pad).coerceAtLeast(pad))
                val midY = size.height * 0.5f

                // Subtle connector span between Local and Target markers
                if (abs(targetX - localX) > 4.dp.toPx()) {
                    drawLine(
                        color = primaryColor.copy(alpha = 0.38f),
                        start = Offset(localX, midY),
                        end = Offset(targetX, midY),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Local Device Marker (crisp hollow geometric ring)
                drawCircle(
                    color = surfaceColor,
                    radius = 5.2.dp.toPx(),
                    center = Offset(localX, midY),
                )
                drawCircle(
                    color = localMarkerColor,
                    radius = 4.2.dp.toPx(),
                    center = Offset(localX, midY),
                    style = Stroke(width = 2.dp.toPx()),
                )

                // Target City Marker (solid primary geometric pin with crisp surface halo)
                drawCircle(
                    color = surfaceColor,
                    radius = 6.6.dp.toPx(),
                    center = Offset(targetX, midY),
                )
                drawCircle(
                    color = primaryColor,
                    radius = 4.8.dp.toPx(),
                    center = Offset(targetX, midY),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "00:00",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "○ ${String.format(Locale.ROOT, strings.worldLocalDeviceClockTemplate, fact.localClockHm)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "● ${fact.cityLabel} ${fact.targetClockHm}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = primaryColor,
                    )
                }
                Text(
                    text = "24:00",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WorldMetaBadge(
    text: String,
    bg: Color,
    fg: Color,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
        )
    }
}

@Composable
private fun DayPhaseGeometricBadge(
    phase: InlineFactVisualizer.WorldDayPhase,
    accentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accentColor.copy(alpha = 0.16f),
        modifier = Modifier.size(38.dp),
    ) {
        Canvas(modifier = Modifier.padding(8.dp)) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = size.minDimension * 0.28f
            when (phase) {
                InlineFactVisualizer.WorldDayPhase.DAYLIGHT -> {
                    drawCircle(color = accentColor, radius = r, center = Offset(cx, cy))
                    val rayInner = size.minDimension * 0.38f
                    val rayOuter = size.minDimension * 0.49f
                    for (deg in 0 until 360 step 45) {
                        val rad = deg * (PI / 180.0)
                        val cosA = kotlin.math.cos(rad).toFloat()
                        val sinA = sin(rad).toFloat()
                        drawLine(
                            color = accentColor,
                            start = Offset(cx + cosA * rayInner, cy + sinA * rayInner),
                            end = Offset(cx + cosA * rayOuter, cy + sinA * rayOuter),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
                InlineFactVisualizer.WorldDayPhase.DAWN,
                InlineFactVisualizer.WorldDayPhase.DUSK -> {
                    val horizonY = size.height * 0.68f
                    drawArc(
                        color = accentColor,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(cx - r * 1.15f, horizonY - r * 1.15f),
                        size = Size(r * 2.3f, r * 2.3f),
                    )
                    drawLine(
                        color = accentColor,
                        start = Offset(size.width * 0.10f, horizonY),
                        end = Offset(size.width * 0.90f, horizonY),
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                InlineFactVisualizer.WorldDayPhase.NIGHT -> {
                    // Clean geometric crescent + star dot
                    val moonPath = Path().apply {
                        addOval(
                            androidx.compose.ui.geometry.Rect(
                                left = cx - r * 1.25f,
                                top = cy - r * 1.25f,
                                right = cx + r * 1.25f,
                                bottom = cy + r * 1.25f,
                            )
                        )
                    }
                    val cutoutPath = Path().apply {
                        addOval(
                            androidx.compose.ui.geometry.Rect(
                                left = cx - r * 0.65f,
                                top = cy - r * 1.55f,
                                right = cx + r * 1.65f,
                                bottom = cy + r * 0.75f,
                            )
                        )
                    }
                    val crescent = Path().apply {
                        op(moonPath, cutoutPath, androidx.compose.ui.graphics.PathOperation.Difference)
                    }
                    drawPath(path = crescent, color = accentColor)
                    drawCircle(
                        color = accentColor,
                        radius = 1.5.dp.toPx(),
                        center = Offset(cx + r * 1.05f, cy - r * 0.85f),
                    )
                }
            }
        }
    }
}

// --- Structured Visual Dictionary & On-Demand TTS Card ---

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VisualDictionaryCardContent(
    suggestion: SearchSuggestion.TranslationSuggestion,
    onExecute: () -> Unit,
    onCopyText: (String) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val strings = LocalAppStrings.current

    var copyEpoch by remember(suggestion.key) { mutableIntStateOf(0) }
    var copied by remember(suggestion.key) { mutableStateOf(false) }

    LaunchedEffect(copyEpoch) {
        if (copyEpoch > 0) {
            delay(1350L)
            copied = false
        }
    }

    val senseRows = remember(suggestion) {
        OnlineSuggestClient.parseStructuredDictionarySenses(suggestion)
    }

    val cleanPhonetic = remember(suggestion.phonetic) {
        suggestion.phonetic
            ?.trim()
            ?.trim('[', ']', '/')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    val speakingWord by LazyWordPronouncer.speakingWord.collectAsState()
    val isSpeaking = speakingWord == suggestion.sourceText.trim()

    val primaryCopyMeaning = remember(senseRows, suggestion.translatedText) {
        senseRows.firstOrNull()?.meaningText ?: suggestion.translatedText
    }

    fun triggerCopy() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        copied = true
        copyEpoch++
        onCopyText(primaryCopyMeaning)
    }

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onExecute,
                onLongClick = { triggerCopy() },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Headword + /phonetic/ pill + Animated 3-Bar Soundwave TTS Button + Copy Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = suggestion.sourceText,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (cleanPhonetic != null) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = "/$cleanPhonetic/",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.width(6.dp))

            SoundwaveSpeakerButton(
                isSpeaking = isSpeaking,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    LazyWordPronouncer.speakOrStop(context, suggestion.sourceText)
                },
            )

            Spacer(Modifier.width(2.dp))

            AnimatedCopyIconButton(
                copied = copied,
                contentDescription = strings.cdCopyDefinition,
                onClick = { triggerCopy() },
                modifier = Modifier.size(34.dp),
            )
        }

        // Aligned Color-Coded POS Keycap Rows
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            senseRows.forEachIndexed { idx, row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (row.posBadge != null) {
                        PosKeycapMicroBadge(
                            posBadge = row.posBadge,
                            isDark = isDark,
                            modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                    Text(
                        text = row.meaningText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SoundwaveSpeakerButton(
    isSpeaking: Boolean,
    onClick: () -> Unit,
) {
    val wavePhase = if (isSpeaking) {
        val transition = rememberInfiniteTransition(label = "ttsWave")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 620, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "ttsWavePhase",
        )
        anim
    } else {
        0f
    }

    val containerColor = if (isSpeaking) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val barColor = if (isSpeaking) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSpeaking) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            },
        ),
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Canvas(modifier = Modifier.padding(8.dp)) {
            val idleFractions = floatArrayOf(0.44f, 0.88f, 0.58f)
            val barWidth = 2.4.dp.toPx()
            val gap = (size.width - barWidth * 3f) / 4f
            val midY = size.height * 0.5f

            for (i in 0 until 3) {
                val frac = if (isSpeaking) {
                    val wave = (sin(wavePhase.toDouble() + i * 1.15) * 0.5 + 0.5).toFloat()
                    0.30f + 0.66f * wave
                } else {
                    idleFractions[i]
                }
                val barH = (size.height * frac).coerceAtLeast(barWidth)
                val x = gap + i * (barWidth + gap) + barWidth * 0.5f
                drawLine(
                    color = barColor,
                    start = Offset(x, midY - barH * 0.5f),
                    end = Offset(x, midY + barH * 0.5f),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

private data class PosKeycapPalette(
    val bg: Color,
    val fg: Color,
    val border: Color,
)

@Composable
private fun PosKeycapMicroBadge(
    posBadge: String,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = when (posBadge) {
        "n.", "pron." -> if (isDark) {
            PosKeycapPalette(bg = Color(0xFF1F3147), fg = Color(0xFF9CC4F6), border = Color(0xFF36557A))
        } else {
            PosKeycapPalette(bg = Color(0xFFE3ECF8), fg = Color(0xFF28548A), border = Color(0xFFB7CDE8))
        }
        "v.", "vt.", "vi.", "aux." -> if (isDark) {
            PosKeycapPalette(bg = Color(0xFF173A34), fg = Color(0xFF7CE0CA), border = Color(0xFF2C665C))
        } else {
            PosKeycapPalette(bg = Color(0xFFDFF3EE), fg = Color(0xFF146C5B), border = Color(0xFFAADFD3))
        }
        "adj." -> if (isDark) {
            PosKeycapPalette(bg = Color(0xFF423012), fg = Color(0xFFF8CA72), border = Color(0xFF70521E))
        } else {
            PosKeycapPalette(bg = Color(0xFFFBF0D9), fg = Color(0xFF8A5600), border = Color(0xFFECD096))
        }
        "adv." -> if (isDark) {
            PosKeycapPalette(bg = Color(0xFF35214A), fg = Color(0xFFD6B4FA), border = Color(0xFF5A397C))
        } else {
            PosKeycapPalette(bg = Color(0xFFEFE4FA), fg = Color(0xFF663499), border = Color(0xFFD3B6F0))
        }
        else -> PosKeycapPalette(
            bg = MaterialTheme.colorScheme.surfaceContainerHighest,
            fg = MaterialTheme.colorScheme.onSurfaceVariant,
            border = MaterialTheme.colorScheme.outlineVariant,
        )
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = palette.bg,
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier.defaultMinSize(minWidth = 38.dp),
    ) {
        Text(
            text = posBadge,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
            ),
            fontWeight = FontWeight.Bold,
            color = palette.fg,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
        )
    }
}
