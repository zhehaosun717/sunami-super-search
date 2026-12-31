package com.sunami.supersearch.util

import com.sunami.supersearch.i18n.AppLanguage
import com.sunami.supersearch.i18n.AppLocaleManager
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import net.objecthunter.exp4j.Expression
import net.objecthunter.exp4j.ExpressionBuilder

/**
 * Pure local `< 0.4 ms` micro-visualization evaluator (`0 B` extra dependencies, zero network I/O).
 *
 * Detects and computes visual scale geometry for:
 * 1. Instant CSS / Android colors (`#RGB`, `#RRGGBB`, `#AARRGGBB`, `rgb(...)`, `hsl(...)`) with
 *    HSL lightness coordinates and WCAG 2.1 contrast ratios against `#FFFFFF` and `#000000`.
 * 2. Unix timestamps (`10`-digit seconds and `13`-digit milliseconds) with local + UTC tabular
 *    formatting and 24-hour day-progress fraction `[0f..1f]`.
 * 3. Physical unit, temperature (`°C`/`°F`/`K`), binary/decimal storage, and offline reference
 *    currency conversions with dual-tick proportional ruler and reference anchor coordinates.
 * 4. Exact `Long`-range integer base strips (`HEX 0x...` and `BIN 0b...`) for calculator results.
 */
object InlineFactVisualizer {

    enum class WcagGrade(val badgeLabel: String) {
        AAA("AAA"),
        AA("AA"),
        LOW("低对比"),
    }

    enum class ConversionDimension {
        LENGTH,
        MASS,
        VOLUME,
        TEMPERATURE,
        DATA_STORAGE,
        CURRENCY,
    }

    enum class ScaleKind {
        DUAL_UNIT_RULER,
        TEMPERATURE_ANCHORS,
        PROPORTIONAL_BAR,
    }

    data class ScaleTick(
        val fraction: Float,
        val label: String,
        val isMajor: Boolean = true,
    )

    data class ConversionScaleModel(
        val kind: ScaleKind,
        val markerFraction: Float,
        val secondaryFraction: Float = 0f,
        val topUnitLabel: String,
        val bottomUnitLabel: String,
        val topTicks: List<ScaleTick>,
        val bottomTicks: List<ScaleTick>,
        val comparisonNote: String = "",
    )

    enum class WorldDayPhase(val label: String) {
        DAWN("清晨"),
        DAYLIGHT("白天"),
        DUSK("傍晚"),
        NIGHT("深夜"),
    }

    enum class PlotFeatureKind(val badgeLabel: String) {
        ROOT("零点"),
        EXTREMUM("极值"),
    }

    data class PlotPoint(
        val x: Double,
        val y: Double,
    )

    data class PlotFeaturePoint(
        val x: Double,
        val y: Double,
        val kind: PlotFeatureKind,
    )

    class CompiledFunctionEvaluator internal constructor(
        val normalizedExpression: String,
        private val expression: Expression,
    ) {
        fun evaluateAt(x: Double): Double? {
            if (!x.isFinite()) return null
            return try {
                val raw = synchronized(expression) {
                    expression.setVariable("x", x).evaluate()
                }
                if (raw.isFinite()) raw else null
            } catch (_: Throwable) {
                null
            }
        }

        override fun equals(other: Any?): Boolean =
            other is CompiledFunctionEvaluator && other.normalizedExpression == normalizedExpression

        override fun hashCode(): Int = normalizedExpression.hashCode()
    }

    sealed interface InlineFactVisual {
        val key: String
        val primaryCopyText: String

        data class ColorFact(
            val rawInput: String,
            val red: Int,
            val green: Int,
            val blue: Int,
            val alpha: Int,
            val argbInt: Int,
            val normalizedHex: String,
            val rgbCss: String,
            val hslCss: String,
            val hueDeg: Float,
            val saturation: Float,
            val hslLightness: Float,
            val relativeLuminance: Double,
            val contrastOnWhite: Double,
            val gradeOnWhite: WcagGrade,
            val contrastOnBlack: Double,
            val gradeOnBlack: WcagGrade,
        ) : InlineFactVisual {
            override val key: String = "vis_color_$normalizedHex"
            override val primaryCopyText: String = normalizedHex
        }

        data class UnixTimestampFact(
            val rawInput: String,
            val epochSeconds: Long,
            val epochMillis: Long,
            val isMillisecondsInput: Boolean,
            val localFormatted: String,
            val localZoneLabel: String,
            val utcFormatted: String,
            val iso8601Utc: String,
            val localDayProgress: Float,
            val utcDayProgress: Float,
            val relativeLabel: String,
        ) : InlineFactVisual {
            override val key: String = "vis_ts_$epochMillis"
            override val primaryCopyText: String = localFormatted
        }

        data class ConversionFact(
            val rawInput: String,
            val dimension: ConversionDimension,
            val sourceAmount: Double,
            val sourceUnit: String,
            val targetAmount: Double,
            val targetUnit: String,
            val primaryReadout: String,
            val secondaryReadout: String,
            val isReferenceRate: Boolean,
            val scaleModel: ConversionScaleModel,
        ) : InlineFactVisual {
            override val key: String = "vis_conv_${sourceUnit}_${targetUnit}_$sourceAmount"
            override val primaryCopyText: String = primaryReadout
        }

        data class WorldTimeFact(
            val rawInput: String,
            val cityLabel: String,
            val zoneCode: String,
            val zoneId: ZoneId,
            val targetZdt: ZonedDateTime,
            val localZdt: ZonedDateTime,
            val targetClockHm: String,
            val targetDateYmd: String,
            val targetUtcBadge: String,
            val localClockHm: String,
            val offsetBadge: String,
            val relativeDayBadge: String,
            val localRelativeDayBadge: String,
            val dayPhase: WorldDayPhase,
            val localDayPhase: WorldDayPhase,
            val targetDayProgress: Float,
            val localDayProgress: Float,
            val isExplicitTimeConversion: Boolean,
            val localizedCopyText: String = "",
        ) : InlineFactVisual {
            override val key: String =
                "vis_world_${cityLabel}_${zoneId.id}_${targetZdt.toEpochSecond()}_$isExplicitTimeConversion"
            override val primaryCopyText: String = localizedCopyText.ifEmpty {
                if (isExplicitTimeConversion) {
                    "$cityLabel $targetClockHm ($targetUtcBadge) = 本机 $localClockHm ($localRelativeDayBadge)"
                } else {
                    "$cityLabel $targetClockHm ($targetUtcBadge · $relativeDayBadge)"
                }
            }
        }

        data class FunctionPlotFact(
            val rawInput: String,
            val displayFormula: String,
            val normalizedExpression: String,
            val xMin: Double,
            val xMax: Double,
            val yMin: Double,
            val yMax: Double,
            val segments: List<List<PlotPoint>>,
            val featurePoints: List<PlotFeaturePoint>,
            val hasAsymptoteOrDiscontinuity: Boolean,
            val compiledEvaluator: CompiledFunctionEvaluator,
        ) : InlineFactVisual {
            override val key: String = "vis_plot_$normalizedExpression"
            override val primaryCopyText: String = displayFormula

            fun evaluateAt(x: Double): Double? = compiledEvaluator.evaluateAt(x)
        }
    }

    data class IntegerBaseInfo(
        val exactLong: Long,
        val hexFormatted: String,
        val binFormatted: String,
        val combinedStrip: String,
    )

    data class CompletionHighlightSegment(
        val text: String,
        val isNovelCompletion: Boolean,
    )

    // --- Precompiled patterns (zero per-keystroke regex compilation) ---

    private val hexColorRegex = Regex("^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$")
    private val rgbFuncRegex = Regex(
        "^rgba?\\(\\s*(\\d{1,3}%?)\\s*(?:,|\\s)\\s*(\\d{1,3}%?)\\s*(?:,|\\s)\\s*(\\d{1,3}%?)(?:\\s*(?:,|/)\\s*([0-9]*\\.?[0-9]+%?))?\\s*\\)$",
        RegexOption.IGNORE_CASE,
    )
    private val hslFuncRegex = Regex(
        "^hsla?\\(\\s*([+\\-]?\\d+(?:\\.\\d+)?)(?:deg)?\\s*(?:,|\\s)\\s*(\\d+(?:\\.\\d+)?)%?\\s*(?:,|\\s)\\s*(\\d+(?:\\.\\d+)?)%?(?:\\s*(?:,|/)\\s*([0-9]*\\.?[0-9]+%?))?\\s*\\)$",
        RegexOption.IGNORE_CASE,
    )

    private val unixTimestampRegex = Regex("^([1-9]\\d{9}|[1-9]\\d{12})(?:\\s*(s|sec|ms))?$", RegexOption.IGNORE_CASE)

    private val compoundFeetInchesRegex = Regex(
        "^(\\d+(?:\\.\\d+)?)\\s*(?:英尺|呎|ft|feet)\\s*(\\d+(?:\\.\\d+)?)\\s*(?:英寸|吋|in|inch)?(?:\\s*(?:(?:等于|=|是|合|折合|换算成?|to|in|as|->)\\s*(?:多少|几|\\?)?\\s*)?(厘米|公分|cm|米|m))?\\s*[?？]?$",
        RegexOption.IGNORE_CASE,
    )

    private val bareSingleUnitRegex = Regex(
        "^([+\\-]?\\d+(?:,\\d{3})*(?:\\.\\d+)?)\\s*(°f|°c|华氏度|摄氏度|开尔文|f|mi|miles?|英里|ft|feet|英尺|in|inch|inches|英寸|lb|lbs|pounds?|磅|fl\\s*oz|液量盎司|gal|gallon|加仑|usd|美元|美金|jpy|日元|eur|欧元|gbp|英镑|hkd|港币)\\s*[?？]?$",
        RegexOption.IGNORE_CASE,
    )

    private val generalConversionRegex = Regex(
        "^([+\\-]?\\d+(?:,\\d{3})*(?:\\.\\d+)?)\\s*([A-Za-z\\u4e00-\\u9fff°]{1,10}?)(?:\\s+(?:fl\\s*oz))?\\s*(?:(?:等于|=|是|合|折合|换算成?|兑换)\\s*(?:多少|几)?|(?:多少|几)|(?:to|in|as|->|=\\s*\\??))\\s*([A-Za-z\\u4e00-\\u9fff°\\s]{1,10}?)\\s*[?？]?$",
        RegexOption.IGNORE_CASE,
    )

    private val localTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)

    private val hmClockFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

    private val ymdDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT)

    /**
     * Evaluates [rawQuery] synchronously in `< 0.4 ms`.
     * Returns `null` on empty/blank input so the idle overlay remains 100% clean.
     */
    fun detect(
        rawQuery: String,
        localZone: ZoneId = ZoneId.systemDefault(),
        nowEpochMs: Long = System.currentTimeMillis(),
        language: AppLanguage = AppLanguage.ZH_CN,
    ): InlineFactVisual? {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return null

        val c0 = trimmed[0]

        // 1. Instant Color (`#RGB`, `#RRGGBB`, `#AARRGGBB`, `rgb(...)`, `hsl(...)`)
        if (c0 == '#' ||
            trimmed.startsWith("rgb", ignoreCase = true) ||
            trimmed.startsWith("hsl", ignoreCase = true)
        ) {
            parseColorFact(trimmed)?.let { return it }
        }

        // 2. Instant Unix Timestamp (`10`-digit s / `13`-digit ms)
        if (c0 in '1'..'9' && trimmed.length in 10..16) {
            parseUnixTimestampFact(trimmed, localZone, nowEpochMs, language)?.let { return it }
        }

        // 3. Physical Unit / Temperature / Storage / Currency Conversion
        if (c0.isDigit() || c0 == '+' || c0 == '-') {
            parseConversionFact(trimmed, language)?.let { return it }
        }

        // 4. Pure Offline World Time & Timezone Horizon Conversion
        parseWorldTimeFact(trimmed, localZone, nowEpochMs, language)?.let { return it }

        // 5. Single-Variable Function Curve Plot (`exp4j`, zero false-hijack on words containing `x`)
        parseFunctionPlotFact(trimmed)?.let { return it }

        return null
    }

    // --- 1. Color & WCAG 2.1 Contrast ---

    fun parseColorFact(trimmed: String): InlineFactVisual.ColorFact? {
        hexColorRegex.matchEntire(trimmed)?.let { m ->
            val hex = m.groupValues[1]
            var a = 255
            val r: Int
            val g: Int
            val b: Int
            when (hex.length) {
                3 -> {
                    r = hexDigit(hex[0]) * 17
                    g = hexDigit(hex[1]) * 17
                    b = hexDigit(hex[2]) * 17
                }
                6 -> {
                    r = hex.substring(0, 2).toInt(16)
                    g = hex.substring(2, 4).toInt(16)
                    b = hex.substring(4, 6).toInt(16)
                }
                8 -> {
                    a = hex.substring(0, 2).toInt(16)
                    r = hex.substring(2, 4).toInt(16)
                    g = hex.substring(4, 6).toInt(16)
                    b = hex.substring(6, 8).toInt(16)
                }
                else -> return null
            }
            return buildColorFact(trimmed, r, g, b, a)
        }

        rgbFuncRegex.matchEntire(trimmed)?.let { m ->
            val isRgba = trimmed.startsWith("rgba", ignoreCase = true)
            val alphaGroup = m.groupValues[4]
            if (!isRgba && alphaGroup.isEmpty() && trimmed.contains('/')) return null
            val r = parseRgbChannel(m.groupValues[1]) ?: return null
            val g = parseRgbChannel(m.groupValues[2]) ?: return null
            val b = parseRgbChannel(m.groupValues[3]) ?: return null
            val a = if (alphaGroup.isNotEmpty()) {
                parseAlphaChannel(alphaGroup) ?: return null
            } else {
                255
            }
            return buildColorFact(trimmed, r, g, b, a)
        }

        hslFuncRegex.matchEntire(trimmed)?.let { m ->
            val rawHue = m.groupValues[1].toDoubleOrNull() ?: return null
            val rawSat = m.groupValues[2].toDoubleOrNull() ?: return null
            val rawLight = m.groupValues[3].toDoubleOrNull() ?: return null
            if (rawSat !in 0.0..100.0 || rawLight !in 0.0..100.0) return null
            val alphaGroup = m.groupValues[4]
            val a = if (alphaGroup.isNotEmpty()) {
                parseAlphaChannel(alphaGroup) ?: return null
            } else {
                255
            }
            val normHue = (((rawHue % 360.0) + 360.0) % 360.0).toFloat()
            val sat = (rawSat / 100.0).toFloat()
            val light = (rawLight / 100.0).toFloat()
            val (r, g, b) = hslToRgb(normHue, sat, light)
            return buildColorFact(
                rawInput = trimmed,
                red = r,
                green = g,
                blue = b,
                alpha = a,
                explicitHsl = Triple(normHue, sat, light),
            )
        }

        return null
    }

    private fun buildColorFact(
        rawInput: String,
        red: Int,
        green: Int,
        blue: Int,
        alpha: Int,
        explicitHsl: Triple<Float, Float, Float>? = null,
    ): InlineFactVisual.ColorFact {
        val r = red.coerceIn(0, 255)
        val g = green.coerceIn(0, 255)
        val b = blue.coerceIn(0, 255)
        val a = alpha.coerceIn(0, 255)
        val argb = (a shl 24) or (r shl 16) or (g shl 8) or b

        val normalizedHex = if (a == 255) {
            String.format(Locale.ROOT, "#%02X%02X%02X", r, g, b)
        } else {
            String.format(Locale.ROOT, "#%02X%02X%02X%02X", a, r, g, b)
        }

        val rgbCss = if (a == 255) {
            "rgb($r, $g, $b)"
        } else {
            val alphaFloat = BigDecimal.valueOf(a / 255.0)
                .setScale(2, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
            "rgba($r, $g, $b, $alphaFloat)"
        }

        val (hue, sat, light) = explicitHsl ?: rgbToHsl(r, g, b)
        val hslCss = if (a == 255) {
            "hsl(${hue.roundToInt()}°, ${(sat * 100f).roundToInt()}%, ${(light * 100f).roundToInt()}%)"
        } else {
            val alphaFloat = BigDecimal.valueOf(a / 255.0)
                .setScale(2, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
            "hsla(${hue.roundToInt()}°, ${(sat * 100f).roundToInt()}%, ${(light * 100f).roundToInt()}%, $alphaFloat)"
        }

        val ownLum = computeRelativeLuminance(r, g, b)
        val lumOnWhite = if (a == 255) {
            ownLum
        } else {
            val af = a / 255.0
            computeRelativeLuminance(
                (r * af + 255.0 * (1.0 - af)).roundToInt(),
                (g * af + 255.0 * (1.0 - af)).roundToInt(),
                (b * af + 255.0 * (1.0 - af)).roundToInt(),
            )
        }
        val lumOnBlack = if (a == 255) {
            ownLum
        } else {
            val af = a / 255.0
            computeRelativeLuminance(
                (r * af).roundToInt(),
                (g * af).roundToInt(),
                (b * af).roundToInt(),
            )
        }

        val crWhite = computeContrastRatio(lumOnWhite, 1.0)
        val crBlack = computeContrastRatio(lumOnBlack, 0.0)

        return InlineFactVisual.ColorFact(
            rawInput = rawInput,
            red = r,
            green = g,
            blue = b,
            alpha = a,
            argbInt = argb,
            normalizedHex = normalizedHex,
            rgbCss = rgbCss,
            hslCss = hslCss,
            hueDeg = hue,
            saturation = sat,
            hslLightness = light,
            relativeLuminance = ownLum,
            contrastOnWhite = crWhite,
            gradeOnWhite = classifyWcagContrast(crWhite),
            contrastOnBlack = crBlack,
            gradeOnBlack = classifyWcagContrast(crBlack),
        )
    }

    /**
     * WCAG 2.1 relative luminance formula (`0.0` pure black .. `1.0` pure white).
     */
    fun computeRelativeLuminance(r: Int, g: Int, b: Int): Double {
        fun linearize(channel8Bit: Int): Double {
            val c = channel8Bit.coerceIn(0, 255) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
    }

    /**
     * WCAG 2.1 contrast ratio `(L1 + 0.05) / (L2 + 0.05)` in `[1.0, 21.0]`.
     */
    fun computeContrastRatio(lumA: Double, lumB: Double): Double {
        val lighter = max(lumA, lumB)
        val darker = min(lumA, lumB)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun classifyWcagContrast(ratio: Double): WcagGrade {
        return when {
            ratio >= 7.0 -> WcagGrade.AAA
            ratio >= 4.5 -> WcagGrade.AA
            else -> WcagGrade.LOW
        }
    }

    private fun hexDigit(ch: Char): Int = Character.digit(ch, 16).coerceAtLeast(0)

    private fun parseRgbChannel(token: String): Int? {
        return if (token.endsWith('%')) {
            val pct = token.dropLast(1).toDoubleOrNull() ?: return null
            if (pct !in 0.0..100.0) return null
            ((pct / 100.0) * 255.0).roundToInt()
        } else {
            val v = token.toIntOrNull() ?: return null
            if (v !in 0..255) null else v
        }
    }

    private fun parseAlphaChannel(token: String): Int? {
        return if (token.endsWith('%')) {
            val pct = token.dropLast(1).toDoubleOrNull() ?: return null
            if (pct !in 0.0..100.0) return null
            ((pct / 100.0) * 255.0).roundToInt()
        } else {
            val f = token.toDoubleOrNull() ?: return null
            if (f !in 0.0..1.0) null else (f * 255.0).roundToInt()
        }
    }

    private fun rgbToHsl(r: Int, g: Int, b: Int): Triple<Float, Float, Float> {
        val rf = r / 255f
        val gf = g / 255f
        val bf = b / 255f
        val maxC = maxOf(rf, gf, bf)
        val minC = minOf(rf, gf, bf)
        val l = (maxC + minC) * 0.5f
        val d = maxC - minC
        if (d < 1e-6f) return Triple(0f, 0f, l)
        val s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
        val hRaw = when (maxC) {
            rf -> (gf - bf) / d + (if (gf < bf) 6f else 0f)
            gf -> (bf - rf) / d + 2f
            else -> (rf - gf) / d + 4f
        }
        return Triple((hRaw * 60f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    private fun hslToRgb(hueDeg: Float, sat: Float, light: Float): Triple<Int, Int, Int> {
        if (sat <= 1e-6f) {
            val gray = (light * 255f).roundToInt().coerceIn(0, 255)
            return Triple(gray, gray, gray)
        }
        val c = (1f - abs(2f * light - 1f)) * sat
        val hPrime = (hueDeg / 60f) % 6f
        val x = c * (1f - abs(hPrime % 2f - 1f))
        val (r1, g1, b1) = when {
            hPrime < 1f -> Triple(c, x, 0f)
            hPrime < 2f -> Triple(x, c, 0f)
            hPrime < 3f -> Triple(0f, c, x)
            hPrime < 4f -> Triple(0f, x, c)
            hPrime < 5f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val m = light - c * 0.5f
        return Triple(
            ((r1 + m) * 255f).roundToInt().coerceIn(0, 255),
            ((g1 + m) * 255f).roundToInt().coerceIn(0, 255),
            ((b1 + m) * 255f).roundToInt().coerceIn(0, 255),
        )
    }

    // --- 2. Unix Timestamp (10-digit s / 13-digit ms) ---

    fun parseUnixTimestampFact(
        trimmed: String,
        localZone: ZoneId = ZoneId.systemDefault(),
        nowEpochMs: Long = System.currentTimeMillis(),
        language: AppLanguage = AppLanguage.ZH_CN,
    ): InlineFactVisual.UnixTimestampFact? {
        val m = unixTimestampRegex.matchEntire(trimmed) ?: return null
        val digits = m.groupValues[1]
        val suffix = m.groupValues[2].lowercase(Locale.ROOT)

        val isMs = when {
            digits.length == 13 && suffix != "s" && suffix != "sec" -> true
            digits.length == 10 && suffix != "ms" -> false
            else -> return null
        }

        val rawNum = digits.toLongOrNull() ?: return null
        val epochMillis = if (isMs) rawNum else rawNum * 1_000L
        val epochSeconds = if (isMs) rawNum / 1_000L else rawNum

        val instant = runCatching { Instant.ofEpochMilli(epochMillis) }.getOrNull() ?: return null
        val localZdt = ZonedDateTime.ofInstant(instant, localZone)
        val utcZdt = ZonedDateTime.ofInstant(instant, ZoneOffset.UTC)

        val localFormatted = localTimeFormatter.format(localZdt)
        val utcFormatted = "${localTimeFormatter.format(utcZdt)} UTC"
        val offsetId = localZdt.offset.id.let { if (it == "Z") "UTC+00:00" else "UTC$it" }

        val localSecOfDay = localZdt.hour * 3600 + localZdt.minute * 60 + localZdt.second
        val utcSecOfDay = utcZdt.hour * 3600 + utcZdt.minute * 60 + utcZdt.second

        return InlineFactVisual.UnixTimestampFact(
            rawInput = trimmed,
            epochSeconds = epochSeconds,
            epochMillis = epochMillis,
            isMillisecondsInput = isMs,
            localFormatted = localFormatted,
            localZoneLabel = offsetId,
            utcFormatted = utcFormatted,
            iso8601Utc = DateTimeFormatter.ISO_INSTANT.format(instant),
            localDayProgress = (localSecOfDay / 86_400f).coerceIn(0f, 1f),
            utcDayProgress = (utcSecOfDay / 86_400f).coerceIn(0f, 1f),
            relativeLabel = formatRelativeDelta(epochMillis - nowEpochMs, language),
        )
    }

    private fun formatRelativeDelta(deltaMs: Long, language: AppLanguage): String {
        val strings = AppLocaleManager.stringsFor(language)
        val absSec = abs(deltaMs) / 1_000L
        if (absSec < 45L) return strings.timeJustNow
        val isPast = deltaMs < 0L
        return when {
            absSec < 3_600L -> {
                val mins = absSec / 60L
                String.format(
                    Locale.ROOT,
                    if (isPast) strings.timeMinutesAgoTemplate else strings.timeMinutesLaterTemplate,
                    mins,
                )
            }
            absSec < 86_400L -> {
                val hrs = absSec / 3_600L
                String.format(
                    Locale.ROOT,
                    if (isPast) strings.timeHoursAgoTemplate else strings.timeHoursLaterTemplate,
                    hrs,
                )
            }
            absSec < 86_400L * 365L -> {
                val days = absSec / 86_400L
                String.format(
                    Locale.ROOT,
                    if (isPast) strings.timeDaysAgoTemplate else strings.timeDaysLaterTemplate,
                    days,
                )
            }
            else -> {
                val yrs = String.format(Locale.ROOT, "%.1f", absSec / (86_400.0 * 365.25))
                String.format(
                    Locale.ROOT,
                    if (isPast) strings.timeYearsAgoTemplate else strings.timeYearsLaterTemplate,
                    yrs,
                )
            }
        }
    }

    // --- 3. Math Exact Integer HEX / BIN Base Strip ---

    fun analyzeIntegerBases(formattedResult: String): IntegerBaseInfo? {
        val cleaned = formattedResult.trim()
        if (cleaned.isEmpty()) return null
        val bd = runCatching { BigDecimal(cleaned).stripTrailingZeros() }.getOrNull() ?: return null
        if (bd.scale() > 0) return null
        val exactLong = runCatching { bd.longValueExact() }.getOrNull() ?: return null

        val hexFormatted: String
        val binFormatted: String
        if (exactLong >= 0L) {
            hexFormatted = "0x${java.lang.Long.toHexString(exactLong).uppercase(Locale.ROOT)}"
            binFormatted = "0b${java.lang.Long.toBinaryString(exactLong)}"
        } else {
            val mag = BigInteger.valueOf(exactLong).abs()
            hexFormatted = "-0x${mag.toString(16).uppercase(Locale.ROOT)}"
            binFormatted = "-0b${mag.toString(2)}"
        }

        return IntegerBaseInfo(
            exactLong = exactLong,
            hexFormatted = hexFormatted,
            binFormatted = binFormatted,
            combinedStrip = "HEX $hexFormatted · BIN $binFormatted",
        )
    }

    // --- 4. Unit / Temperature / Storage / Currency Conversion & Dual-Tick Scale ---

    private data class UnitDef(
        val canonical: String,
        val dimension: ConversionDimension,
        val toBaseFactor: Double,
        val isReferenceRate: Boolean = false,
        val isBinaryStorage: Boolean = false,
    )

    private val unitMap: Map<String, UnitDef> = buildMap {
        fun reg(def: UnitDef, vararg aliases: String) {
            for (a in aliases) put(a.lowercase(Locale.ROOT), def)
        }

        // Currency (offline reference rates vs CNY)
        reg(UnitDef("CNY", ConversionDimension.CURRENCY, 1.0, isReferenceRate = true), "人民币", "元", "cny", "rmb")
        reg(UnitDef("JPY", ConversionDimension.CURRENCY, 0.048, isReferenceRate = true), "日元", "日币", "jpy")
        reg(UnitDef("USD", ConversionDimension.CURRENCY, 7.24, isReferenceRate = true), "美元", "美金", "刀", "usd")
        reg(UnitDef("HKD", ConversionDimension.CURRENCY, 0.93, isReferenceRate = true), "港币", "港元", "hkd")
        reg(UnitDef("EUR", ConversionDimension.CURRENCY, 7.82, isReferenceRate = true), "欧元", "eur")
        reg(UnitDef("GBP", ConversionDimension.CURRENCY, 9.15, isReferenceRate = true), "英镑", "gbp")
        reg(UnitDef("CAD", ConversionDimension.CURRENCY, 5.18, isReferenceRate = true), "加元", "加币", "cad")
        reg(UnitDef("AUD", ConversionDimension.CURRENCY, 4.68, isReferenceRate = true), "澳元", "澳币", "aud")
        reg(UnitDef("KRW", ConversionDimension.CURRENCY, 0.0052, isReferenceRate = true), "韩元", "韩币", "krw")
        reg(UnitDef("TWD", ConversionDimension.CURRENCY, 0.225, isReferenceRate = true), "新台币", "台币", "twd")

        // Length (base = meter)
        reg(UnitDef("km", ConversionDimension.LENGTH, 1_000.0), "公里", "千米", "km")
        reg(UnitDef("m", ConversionDimension.LENGTH, 1.0), "米", "m", "meter", "meters")
        reg(UnitDef("cm", ConversionDimension.LENGTH, 0.01), "厘米", "公分", "cm")
        reg(UnitDef("mm", ConversionDimension.LENGTH, 0.001), "毫米", "mm")
        reg(UnitDef("mi", ConversionDimension.LENGTH, 1609.344), "英里", "哩", "mi", "mile", "miles")
        reg(UnitDef("yd", ConversionDimension.LENGTH, 0.9144), "码", "yd", "yard", "yards")
        reg(UnitDef("ft", ConversionDimension.LENGTH, 0.3048), "英尺", "呎", "ft", "feet", "foot")
        reg(UnitDef("in", ConversionDimension.LENGTH, 0.0254), "英寸", "吋", "in", "inch", "inches")

        // Mass (base = kg)
        reg(UnitDef("kg", ConversionDimension.MASS, 1.0), "公斤", "千克", "kg")
        reg(UnitDef("g", ConversionDimension.MASS, 0.001), "克", "g", "gram", "grams")
        reg(UnitDef("斤", ConversionDimension.MASS, 0.5), "斤", "市斤")
        reg(UnitDef("lb", ConversionDimension.MASS, 0.45359237), "磅", "lb", "lbs", "pound", "pounds")
        reg(UnitDef("oz", ConversionDimension.MASS, 0.0283495231), "盎司重", "ozwt")

        // Volume (base = mL)
        reg(UnitDef("mL", ConversionDimension.VOLUME, 1.0), "毫升", "ml")
        reg(UnitDef("L", ConversionDimension.VOLUME, 1_000.0), "升", "公升", "l")
        reg(UnitDef("fl oz", ConversionDimension.VOLUME, 29.57352956), "盎司", "液量盎司", "floz", "fl oz", "oz")
        reg(UnitDef("gal", ConversionDimension.VOLUME, 3785.411784), "加仑", "gal", "gallon")

        // Temperature (C / F / K)
        reg(UnitDef("°C", ConversionDimension.TEMPERATURE, 1.0), "摄氏度", "°c", "c", "celsius")
        reg(UnitDef("°F", ConversionDimension.TEMPERATURE, 1.0), "华氏度", "°f", "f", "fahrenheit")
        reg(UnitDef("K", ConversionDimension.TEMPERATURE, 1.0), "开尔文", "开氏度", "°k", "k", "kelvin")

        // Data storage (base = byte)
        reg(UnitDef("TiB", ConversionDimension.DATA_STORAGE, 1_099_511_627_776.0, isBinaryStorage = true), "tib")
        reg(UnitDef("TB", ConversionDimension.DATA_STORAGE, 1_000_000_000_000.0), "tb")
        reg(UnitDef("GiB", ConversionDimension.DATA_STORAGE, 1_073_741_824.0, isBinaryStorage = true), "gib")
        reg(UnitDef("GB", ConversionDimension.DATA_STORAGE, 1_000_000_000.0), "gb")
        reg(UnitDef("MiB", ConversionDimension.DATA_STORAGE, 1_048_576.0, isBinaryStorage = true), "mib")
        reg(UnitDef("MB", ConversionDimension.DATA_STORAGE, 1_000_000.0), "mb")
        reg(UnitDef("KiB", ConversionDimension.DATA_STORAGE, 1_024.0, isBinaryStorage = true), "kib")
        reg(UnitDef("KB", ConversionDimension.DATA_STORAGE, 1_000.0), "kb")
    }

    fun parseConversionFact(
        trimmed: String,
        language: AppLanguage = AppLanguage.ZH_CN,
    ): InlineFactVisual.ConversionFact? {
        val strings = AppLocaleManager.stringsFor(language)
        compoundFeetInchesRegex.matchEntire(trimmed)?.let { m ->
            val feet = m.groupValues[1].toDoubleOrNull() ?: return null
            val inches = m.groupValues[2].toDoubleOrNull() ?: return null
            val targetToken = m.groupValues[3].lowercase(Locale.ROOT)
            val totalFeet = feet + inches / 12.0
            val totalCm = feet * 30.48 + inches * 2.54
            val isMeter = targetToken == "米" || targetToken == "m"
            val targetAmount = if (isMeter) totalCm / 100.0 else totalCm
            val targetUnit = if (isMeter) "m" else "cm"
            val primary = "${formatCompactNumber(feet)} ft ${formatCompactNumber(inches)} in = ${formatCompactNumber(targetAmount)} $targetUnit"
            val scale = buildDualUnitRulerScale(
                srcAmount = totalFeet,
                srcUnit = "ft",
                srcToTargetFactor = if (isMeter) 0.3048 else 30.48,
                dstUnit = targetUnit,
            )
            return InlineFactVisual.ConversionFact(
                rawInput = trimmed,
                dimension = ConversionDimension.LENGTH,
                sourceAmount = totalFeet,
                sourceUnit = "ft",
                targetAmount = targetAmount,
                targetUnit = targetUnit,
                primaryReadout = primary,
                secondaryReadout = "1 ft = 30.48 cm · 1 in = 2.54 cm",
                isReferenceRate = false,
                scaleModel = scale,
            )
        }

        val m = generalConversionRegex.matchEntire(trimmed)
        val amount: Double
        val rawSrcToken: String
        val rawDstToken: String
        if (m != null) {
            amount = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
            rawSrcToken = if (trimmed.lowercase(Locale.ROOT).contains("fl oz") && m.groupValues[2].equals("fl", true)) {
                "fl oz"
            } else {
                m.groupValues[2].trim().lowercase(Locale.ROOT)
            }
            rawDstToken = m.groupValues[3].trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)
        } else {
            val bm = bareSingleUnitRegex.matchEntire(trimmed) ?: return null
            amount = bm.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
            rawSrcToken = bm.groupValues[2].trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)
            val srcProbe = unitMap[rawSrcToken] ?: return null
            rawDstToken = when (srcProbe.canonical) {
                "°F" -> "°c"
                "°C" -> "°f"
                "K" -> "°c"
                "mi" -> "km"
                "ft", "in" -> "cm"
                "lb" -> "kg"
                "fl oz", "gal" -> "ml"
                "USD", "JPY", "EUR", "GBP", "HKD" -> "cny"
                else -> return null
            }
        }

        val src = unitMap[rawSrcToken] ?: return null
        val dst = unitMap[rawDstToken] ?: return null
        if (src.dimension != dst.dimension || src.canonical == dst.canonical) return null

        return when (src.dimension) {
            ConversionDimension.TEMPERATURE -> buildTemperatureFact(trimmed, amount, src.canonical, dst.canonical, strings)
            ConversionDimension.DATA_STORAGE -> buildStorageFact(trimmed, amount, src, dst, strings)
            ConversionDimension.CURRENCY -> buildCurrencyFact(trimmed, amount, src, dst, strings)
            ConversionDimension.LENGTH,
            ConversionDimension.MASS,
            ConversionDimension.VOLUME -> {
                if (amount < 0.0) return null
                val factor = src.toBaseFactor / dst.toBaseFactor
                val out = amount * factor
                val primary = "${formatCompactNumber(amount)} ${src.canonical} = ${formatCompactNumber(out)} ${dst.canonical}"
                val unitRate = "1 ${src.canonical} = ${formatCompactNumber(factor)} ${dst.canonical}"
                val scale = buildDualUnitRulerScale(
                    srcAmount = amount,
                    srcUnit = src.canonical,
                    srcToTargetFactor = factor,
                    dstUnit = dst.canonical,
                )
                InlineFactVisual.ConversionFact(
                    rawInput = trimmed,
                    dimension = src.dimension,
                    sourceAmount = amount,
                    sourceUnit = src.canonical,
                    targetAmount = out,
                    targetUnit = dst.canonical,
                    primaryReadout = primary,
                    secondaryReadout = unitRate,
                    isReferenceRate = false,
                    scaleModel = scale,
                )
            }
        }
    }

    private fun buildTemperatureFact(
        rawInput: String,
        amount: Double,
        srcUnit: String,
        dstUnit: String,
        strings: com.sunami.supersearch.i18n.AppStrings = AppLocaleManager.stringsFor(AppLanguage.ZH_CN),
    ): InlineFactVisual.ConversionFact? {
        val celsius = when (srcUnit) {
            "°C" -> amount
            "°F" -> (amount - 32.0) * 5.0 / 9.0
            "K" -> amount - 273.15
            else -> return null
        }
        // Reject unphysical temperatures below absolute zero
        if (celsius < -273.16) return null

        val out = celsiusToUnit(celsius, dstUnit) ?: return null
        val thirdUnit = listOf("°C", "°F", "K").first { it != srcUnit && it != dstUnit }
        val thirdVal = celsiusToUnit(celsius, thirdUnit) ?: 0.0

        val minC = min(-25.0, floor((celsius - 15.0) / 10.0) * 10.0)
        val maxC = max(200.0, kotlin.math.ceil((celsius + 20.0) / 10.0) * 10.0)
        val spanC = (maxC - minC).coerceAtLeast(1.0)
        val markerFrac = ((celsius - minC) / spanC).toFloat().coerceIn(0f, 1f)

        val anchorsC = buildList {
            if (minC <= -270.0) add(-273.15 to strings.convTempAnchorAbsoluteZero)
            add(0.0 to strings.convTempAnchorFreezing)
            add(37.0 to strings.convTempAnchorBody)
            add(100.0 to strings.convTempAnchorBoiling)
            add(180.0 to strings.convTempAnchorBaking)
        }.filter { (c, _) -> c in minC..maxC }

        val topTicks = anchorsC.map { (c, label) ->
            val f = ((c - minC) / spanC).toFloat().coerceIn(0f, 1f)
            val v = celsiusToUnit(c, srcUnit) ?: c
            ScaleTick(fraction = f, label = "$label ${formatCompactNumber(v)}$srcUnit", isMajor = true)
        }
        val bottomTicks = anchorsC.map { (c, _) ->
            val f = ((c - minC) / spanC).toFloat().coerceIn(0f, 1f)
            val v = celsiusToUnit(c, dstUnit) ?: c
            ScaleTick(fraction = f, label = "${formatCompactNumber(v)}$dstUnit", isMajor = true)
        }

        val primary = "${formatCompactNumber(amount)} $srcUnit = ${formatCompactNumber(out)} $dstUnit"
        val secondary = String.format(Locale.ROOT, strings.convTempSyncRefTemplate, "${formatCompactNumber(thirdVal)} $thirdUnit")

        return InlineFactVisual.ConversionFact(
            rawInput = rawInput,
            dimension = ConversionDimension.TEMPERATURE,
            sourceAmount = amount,
            sourceUnit = srcUnit,
            targetAmount = out,
            targetUnit = dstUnit,
            primaryReadout = primary,
            secondaryReadout = secondary,
            isReferenceRate = false,
            scaleModel = ConversionScaleModel(
                kind = ScaleKind.TEMPERATURE_ANCHORS,
                markerFraction = markerFrac,
                topUnitLabel = srcUnit,
                bottomUnitLabel = dstUnit,
                topTicks = topTicks,
                bottomTicks = bottomTicks,
                comparisonNote = strings.convTempRefAnchorsNote,
            ),
        )
    }

    private fun celsiusToUnit(celsius: Double, unit: String): Double? {
        return when (unit) {
            "°C" -> celsius
            "°F" -> celsius * 9.0 / 5.0 + 32.0
            "K" -> celsius + 273.15
            else -> null
        }
    }

    private fun buildStorageFact(
        rawInput: String,
        amount: Double,
        src: UnitDef,
        dst: UnitDef,
        strings: com.sunami.supersearch.i18n.AppStrings = AppLocaleManager.stringsFor(AppLanguage.ZH_CN),
    ): InlineFactVisual.ConversionFact? {
        if (amount < 0.0) return null
        val bytes = amount * src.toBaseFactor
        val converted = bytes / dst.toBaseFactor

        val primary = if (src.canonical == "GiB" && dst.canonical == "MB") {
            val mib = bytes / 1_048_576.0
            "${formatCompactNumber(amount)} GiB = ${formatCompactNumber(mib)} MiB (${formatCompactNumber(converted)} MB)"
        } else {
            "${formatCompactNumber(amount)} ${src.canonical} = ${formatCompactNumber(converted)} ${dst.canonical}"
        }

        // Compare binary (1024-base) vs decimal (1000-base) byte payload at the target magnitude
        val binaryRatio = if (src.isBinaryStorage != dst.isBinaryStorage) {
            val gibFactor = 1_073_741_824.0 / 1_000_000_000.0
            (1.0 / gibFactor).toFloat()
        } else {
            0.9313f
        }

        val scale = ConversionScaleModel(
            kind = ScaleKind.PROPORTIONAL_BAR,
            markerFraction = 1.0f,
            secondaryFraction = binaryRatio.coerceIn(0.15f, 1f),
            topUnitLabel = "${formatCompactNumber(amount)} ${src.canonical}",
            bottomUnitLabel = "${formatCompactNumber(converted)} ${dst.canonical}",
            topTicks = listOf(
                ScaleTick(0f, "0"),
                ScaleTick(0.5f, formatCompactNumber(amount * 0.5)),
                ScaleTick(1f, "${formatCompactNumber(amount)} ${src.canonical}"),
            ),
            bottomTicks = listOf(
                ScaleTick(0f, "0"),
                ScaleTick(binaryRatio.coerceIn(0.15f, 1f), strings.convStorageBaseTick),
                ScaleTick(1f, "${formatCompactNumber(converted)} ${dst.canonical}"),
            ),
            comparisonNote = "${strings.convStorageBaseTick} · ${formatCompactNumber(bytes)} B",
        )

        return InlineFactVisual.ConversionFact(
            rawInput = rawInput,
            dimension = ConversionDimension.DATA_STORAGE,
            sourceAmount = amount,
            sourceUnit = src.canonical,
            targetAmount = converted,
            targetUnit = dst.canonical,
            primaryReadout = primary,
            secondaryReadout = "1 GiB = 1024 MiB = 1073.74 MB",
            isReferenceRate = false,
            scaleModel = scale,
        )
    }

    private fun buildCurrencyFact(
        rawInput: String,
        amount: Double,
        src: UnitDef,
        dst: UnitDef,
        strings: com.sunami.supersearch.i18n.AppStrings = AppLocaleManager.stringsFor(AppLanguage.ZH_CN),
    ): InlineFactVisual.ConversionFact? {
        if (amount < 0.0) return null
        val unitRate = src.toBaseFactor / dst.toBaseFactor
        val converted = amount * unitRate
        val primary = "${formatCompactNumber(amount)} ${src.canonical} ≈ ${formatCompactNumber(converted)} ${dst.canonical}"
        val rateText = if (unitRate >= 0.1) {
            "1 ${src.canonical} ≈ ${formatCompactNumber(unitRate)} ${dst.canonical} · ${strings.convOfflineRateSuffix}"
        } else {
            "100 ${src.canonical} ≈ ${formatCompactNumber(unitRate * 100.0)} ${dst.canonical} · ${strings.convOfflineRateSuffix}"
        }

        val scale = buildDualUnitRulerScale(
            srcAmount = amount,
            srcUnit = src.canonical,
            srcToTargetFactor = unitRate,
            dstUnit = dst.canonical,
            kindOverride = ScaleKind.PROPORTIONAL_BAR,
            note = rateText,
        )

        return InlineFactVisual.ConversionFact(
            rawInput = rawInput,
            dimension = ConversionDimension.CURRENCY,
            sourceAmount = amount,
            sourceUnit = src.canonical,
            targetAmount = converted,
            targetUnit = dst.canonical,
            primaryReadout = primary,
            secondaryReadout = rateText,
            isReferenceRate = true,
            scaleModel = scale,
        )
    }

    private fun buildDualUnitRulerScale(
        srcAmount: Double,
        srcUnit: String,
        srcToTargetFactor: Double,
        dstUnit: String,
        kindOverride: ScaleKind = ScaleKind.DUAL_UNIT_RULER,
        note: String = "",
    ): ConversionScaleModel {
        val safeSrc = if (srcAmount <= 0.0) 1.0 else srcAmount
        val maxSrc = chooseNiceCeiling(safeSrc * 1.25)
        val maxDst = maxSrc * srcToTargetFactor
        val markerFrac = (srcAmount / maxSrc).toFloat().coerceIn(0f, 1f)

        val topStep = chooseNiceStep(maxSrc, targetTickCount = 4)
        val topTicks = generateTicks(maxValue = maxSrc, step = topStep, unitSuffix = "")

        val bottomStep = chooseNiceStep(maxDst, targetTickCount = 4)
        val bottomTicks = generateTicks(maxValue = maxDst, step = bottomStep, unitSuffix = "")

        return ConversionScaleModel(
            kind = kindOverride,
            markerFraction = markerFrac,
            secondaryFraction = (1.0 / (1.0 + srcToTargetFactor)).toFloat().coerceIn(0.12f, 0.88f),
            topUnitLabel = srcUnit,
            bottomUnitLabel = dstUnit,
            topTicks = topTicks,
            bottomTicks = bottomTicks,
            comparisonNote = note.ifEmpty { "1 $srcUnit = ${formatCompactNumber(srcToTargetFactor)} $dstUnit" },
        )
    }

    private fun chooseNiceCeiling(rawMax: Double): Double {
        if (rawMax <= 0.0 || !rawMax.isFinite()) return 1.0
        val exp = floor(log10(rawMax))
        val base = 10.0.pow(exp)
        val mantissa = rawMax / base
        val niceMantissa = when {
            mantissa <= 1.2 -> 1.2
            mantissa <= 1.5 -> 1.5
            mantissa <= 2.0 -> 2.0
            mantissa <= 2.5 -> 2.5
            mantissa <= 3.0 -> 3.0
            mantissa <= 4.0 -> 4.0
            mantissa <= 5.0 -> 5.0
            mantissa <= 6.0 -> 6.0
            mantissa <= 8.0 -> 8.0
            else -> 10.0
        }
        return niceMantissa * base
    }

    private fun chooseNiceStep(maxValue: Double, targetTickCount: Int): Double {
        if (maxValue <= 0.0 || !maxValue.isFinite()) return 1.0
        val rough = maxValue / targetTickCount.coerceAtLeast(2)
        val exp = floor(log10(rough))
        val base = 10.0.pow(exp)
        val mantissa = rough / base
        val nice = when {
            mantissa <= 1.0 -> 1.0
            mantissa <= 2.0 -> 2.0
            mantissa <= 2.5 -> 2.5
            mantissa <= 5.0 -> 5.0
            else -> 10.0
        }
        return (nice * base).coerceAtLeast(1e-9)
    }

    private fun generateTicks(maxValue: Double, step: Double, unitSuffix: String): List<ScaleTick> {
        if (maxValue <= 0.0 || step <= 0.0) return emptyList()
        val list = ArrayList<ScaleTick>(8)
        var v = 0.0
        var guard = 0
        while (v <= maxValue + step * 0.001 && guard < 12) {
            val frac = (v / maxValue).toFloat().coerceIn(0f, 1f)
            val label = formatCompactNumber(v) + unitSuffix
            list.add(ScaleTick(fraction = frac, label = label, isMajor = true))
            v += step
            guard++
        }
        return list
    }

    fun formatCompactNumber(value: Double): String {
        if (!value.isFinite()) return "0"
        val scale = if (abs(value) >= 100.0) 2 else 4
        return BigDecimal.valueOf(value)
            .setScale(scale, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    // --- 5. Substring / Prefix Completion Highlight Segmentation ---

    /**
     * Splits [suggestionText] against [typedQuery] into already-typed span(s)
     * (`isNovelCompletion = false`, rendered in `onSurfaceVariant`) and novel completion span(s)
     * (`isNovelCompletion = true`, rendered in `onSurface` + `FontWeight.SemiBold`).
     */
    fun computeCompletionHighlightSegments(
        suggestionText: String,
        typedQuery: String,
    ): List<CompletionHighlightSegment> {
        if (suggestionText.isEmpty()) return emptyList()
        val needle = typedQuery.trim()
        if (needle.isEmpty()) {
            return listOf(CompletionHighlightSegment(suggestionText, isNovelCompletion = true))
        }
        val idx = suggestionText.indexOf(needle, ignoreCase = true)
        if (idx < 0) {
            return listOf(CompletionHighlightSegment(suggestionText, isNovelCompletion = true))
        }
        val end = (idx + needle.length).coerceAtMost(suggestionText.length)
        val out = ArrayList<CompletionHighlightSegment>(3)
        if (idx > 0) {
            out.add(CompletionHighlightSegment(suggestionText.substring(0, idx), isNovelCompletion = true))
        }
        out.add(CompletionHighlightSegment(suggestionText.substring(idx, end), isNovelCompletion = false))
        if (end < suggestionText.length) {
            out.add(CompletionHighlightSegment(suggestionText.substring(end), isNovelCompletion = true))
        }
        return out
    }

    // --- 6. Pure Offline 24h World Time & Timezone Horizon ---

    private data class WorldPlaceSpec(
        val zhCnLabel: String,
        val zhTwLabel: String,
        val enLabel: String,
        val jaLabel: String,
        val koLabel: String,
        val zoneCode: String,
        val zoneId: ZoneId,
    ) {
        fun labelFor(language: AppLanguage): String {
            return when (language) {
                AppLanguage.ZH_CN -> zhCnLabel
                AppLanguage.ZH_TW -> zhTwLabel
                AppLanguage.EN -> enLabel
                AppLanguage.JA -> jaLabel
                AppLanguage.KO -> koLabel
                AppLanguage.SYSTEM -> zhCnLabel
            }
        }
    }

    private val worldPlaceMap: Map<String, WorldPlaceSpec> = buildMap {
        fun reg(
            zhCn: String,
            zhTw: String,
            en: String,
            ja: String,
            ko: String,
            code: String,
            zoneId: ZoneId,
            vararg aliases: String,
        ) {
            val spec = WorldPlaceSpec(
                zhCnLabel = zhCn,
                zhTwLabel = zhTw,
                enLabel = en,
                jaLabel = ja,
                koLabel = ko,
                zoneCode = code,
                zoneId = zoneId,
            )
            put(zhCn.lowercase(Locale.ROOT), spec)
            put(zhTw.lowercase(Locale.ROOT), spec)
            put(en.lowercase(Locale.ROOT), spec)
            put(ja.lowercase(Locale.ROOT), spec)
            put(ko.lowercase(Locale.ROOT), spec)
            for (alias in aliases) {
                put(alias.lowercase(Locale.ROOT), spec)
            }
        }

        fun regIana(
            zhCn: String,
            zhTw: String,
            en: String,
            ja: String,
            ko: String,
            code: String,
            ianaId: String,
            vararg aliases: String,
        ) {
            val zid = runCatching { ZoneId.of(ianaId) }.getOrNull() ?: return
            reg(zhCn, zhTw, en, ja, ko, code, zid, *aliases)
        }

        // Standard abbreviations
        reg("UTC", "UTC", "UTC", "UTC", "UTC", "UTC", ZoneOffset.UTC, "utc", "协调世界时", "協調世界時", "協定世界時", "협정세계시")
        reg("GMT", "GMT", "GMT", "GMT", "GMT", "GMT", ZoneOffset.UTC, "gmt", "格林尼治", "格林威治", "グリニッジ", "그리니치")
        reg("美东标准 EST", "美東標準 EST", "US Eastern EST", "米国東部 EST", "미국 동부 EST", "EST", ZoneOffset.ofHours(-5), "est")
        reg("美东夏令 EDT", "美東夏令 EDT", "US Eastern EDT", "米国東部夏 EDT", "미국 동부 EDT", "EDT", ZoneOffset.ofHours(-4), "edt")
        reg("美西标准 PST", "美西標準 PST", "US Pacific PST", "米国太平洋 PST", "미국 태평양 PST", "PST", ZoneOffset.ofHours(-8), "pst")
        reg("美西夏令 PDT", "美西夏令 PDT", "US Pacific PDT", "米国太平洋夏 PDT", "미국 태평양 PDT", "PDT", ZoneOffset.ofHours(-7), "pdt")
        reg("美中标准 CST", "美中標準 CST", "US Central CST", "米国中部 CST", "미국 중부 CST", "CST", ZoneOffset.ofHours(-6), "cst")
        reg("美中夏令 CDT", "美中夏令 CDT", "US Central CDT", "米国中部夏 CDT", "미국 중부 CDT", "CDT", ZoneOffset.ofHours(-5), "cdt")
        reg("山地标准 MST", "山地標準 MST", "US Mountain MST", "米国山岳部 MST", "미국 산악 MST", "MST", ZoneOffset.ofHours(-7), "mst")
        reg("山地夏令 MDT", "山地夏令 MDT", "US Mountain MDT", "米国山岳部夏 MDT", "미국 산악 MDT", "MDT", ZoneOffset.ofHours(-6), "mdt")
        regIana("日本时间 JST", "日本時間 JST", "Japan JST", "日本標準時 JST", "일본 표준시 JST", "JST", "Asia/Tokyo", "jst")
        regIana("韩国时间 KST", "韓國時間 KST", "Korea KST", "韓国標準時 KST", "한국 표준시 KST", "KST", "Asia/Seoul", "kst")
        reg("中欧时间 CET", "中歐時間 CET", "Central Europe CET", "中央欧州 CET", "중부유럽 CET", "CET", ZoneOffset.ofHours(1), "cet")
        reg("中欧夏令 CEST", "中歐夏令 CEST", "Central Europe CEST", "中央欧州夏 CEST", "중부유럽 CEST", "CEST", ZoneOffset.ofHours(2), "cest")
        reg("英国夏令 BST", "英國夏令 BST", "UK Summer BST", "英国夏時間 BST", "영국 서머타임 BST", "BST", ZoneOffset.ofHours(1), "bst")
        reg("印度时间 IST", "印度時間 IST", "India IST", "インド標準時 IST", "인도 표준시 IST", "IST", ZoneOffset.ofHoursMinutes(5, 30), "ist")
        regIana("香港时间 HKT", "香港時間 HKT", "Hong Kong HKT", "香港時間 HKT", "홍콩 시간 HKT", "HKT", "Asia/Hong_Kong", "hkt")
        regIana("新加坡 SGT", "新加坡 SGT", "Singapore SGT", "シンガポール SGT", "싱가포르 SGT", "SGT", "Asia/Singapore", "sgt")
        reg("澳东标准 AEST", "澳東標準 AEST", "Australia East AEST", "豪州東部 AEST", "호주 동부 AEST", "AEST", ZoneOffset.ofHours(10), "aest")
        reg("澳东夏令 AEDT", "澳東夏令 AEDT", "Australia East AEDT", "豪州東部夏 AEDT", "호주 동부 AEDT", "AEDT", ZoneOffset.ofHours(11), "aedt")

        // East Asia
        regIana("北京", "北京", "Beijing", "北京", "베이징", "CST", "Asia/Shanghai", "beijing", "peking", "中国", "中國", "china", "북경")
        regIana("上海", "上海", "Shanghai", "上海", "상하이", "CST", "Asia/Shanghai", "shanghai", "상해")
        regIana("深圳", "深圳", "Shenzhen", "深セン", "선전", "CST", "Asia/Shanghai", "shenzhen")
        regIana("广州", "廣州", "Guangzhou", "広州", "광저우", "CST", "Asia/Shanghai", "guangzhou")
        regIana("香港", "香港", "Hong Kong", "香港", "홍콩", "HKT", "Asia/Hong_Kong", "hong kong", "hongkong", "hk", "ホンコン")
        regIana("台北", "台北", "Taipei", "台北", "타이베이", "CST", "Asia/Taipei", "taipei", "臺北", "台湾", "台灣", "臺灣", "taiwan", "タイペイ", "대만")
        regIana("澳门", "澳門", "Macau", "マカオ", "마카오", "CST", "Asia/Macau", "macau", "macao")
        regIana("东京", "東京", "Tokyo", "東京", "도쿄", "JST", "Asia/Tokyo", "tokyo", "日本", "japan", "トウキョウ", "일본")
        regIana("大阪", "大阪", "Osaka", "大阪", "오사카", "JST", "Asia/Tokyo", "osaka", "京都", "kyoto", "교토")
        regIana("首尔", "首爾", "Seoul", "ソウル", "서울", "KST", "Asia/Seoul", "seoul", "韩国", "韓國", "韓国", "korea", "한국")

        // Southeast & South Asia
        regIana("新加坡", "新加坡", "Singapore", "シンガポール", "싱가포르", "SGT", "Asia/Singapore", "singapore", "sg", "星洲")
        regIana("曼谷", "曼谷", "Bangkok", "バンコク", "방콕", "ICT", "Asia/Bangkok", "bangkok", "泰国", "泰國", "thailand", "タイ", "태국")
        regIana("吉隆坡", "吉隆坡", "Kuala Lumpur", "クアラルンプール", "쿠알라룸푸르", "MYT", "Asia/Kuala_Lumpur", "kuala lumpur", "malaysia", "马来西亚", "馬來西亞", "マレーシア", "말레이시아")
        regIana("雅加达", "雅加達", "Jakarta", "ジャカルタ", "자카르타", "WIB", "Asia/Jakarta", "jakarta", "印尼", "インドネシア", "인도네시아")
        regIana("马尼拉", "馬尼拉", "Manila", "マニラ", "마닐라", "PHT", "Asia/Manila", "manila", "菲律宾", "菲律賓", "フィリピン", "필리핀")
        regIana("河内", "河內", "Hanoi", "ハノイ", "하노이", "ICT", "Asia/Ho_Chi_Minh", "hanoi", "胡志明", "ho chi minh", "ホーチミン", "호치민", "越南", "vietnam", "ベトナム", "베트남")
        regIana("新德里", "新德里", "New Delhi", "ニューデリー", "뉴델리", "IST", "Asia/Kolkata", "new delhi", "delhi", "デリー", "孟买", "孟買", "mumbai", "ムンバイ", "뭄바이", "班加罗尔", "班加羅爾", "bangalore", "印度", "india", "インド", "인도")

        // Middle East
        regIana("迪拜", "杜拜", "Dubai", "ドバイ", "두바이", "GST", "Asia/Dubai", "dubai", "阿联酋", "阿聯酋", "uae")
        regIana("多哈", "杜哈", "Doha", "ドーハ", "도하", "AST", "Asia/Qatar", "doha", "卡塔尔", "卡達", "qatar", "カタール", "카타르")
        regIana("利雅得", "利雅德", "Riyadh", "リヤド", "리야드", "AST", "Asia/Riyadh", "riyadh", "沙特", "沙烏地")
        regIana("耶路撒冷", "耶路撒冷", "Jerusalem", "エルサレム", "예루살렘", "IST", "Asia/Jerusalem", "jerusalem", "特拉维夫", "特拉維夫", "tel aviv", "テルアビブ", "텔아비브")
        regIana("伊斯坦布尔", "伊斯坦堡", "Istanbul", "イスタンブール", "이스탄불", "TRT", "Europe/Istanbul", "istanbul", "土耳其", "turkey", "トルコ", "튀르키예", "터키")

        // Europe
        regIana("伦敦", "倫敦", "London", "ロンドン", "런던", "UK", "Europe/London", "london", "英国", "英國", "uk", "britain", "イギリス", "영국")
        regIana("巴黎", "巴黎", "Paris", "パリ", "파리", "CET", "Europe/Paris", "paris", "法国", "法國", "france", "フランス", "프랑스")
        regIana("柏林", "柏林", "Berlin", "ベルリン", "베를린", "CET", "Europe/Berlin", "berlin", "德国", "德國", "germany", "ドイツ", "독일", "法兰克福", "法蘭克福", "frankfurt", "フランクフルト", "프랑크푸르트", "慕尼黑", "munich", "ミュンヘン", "뮌헨")
        regIana("阿姆斯特丹", "阿姆斯特丹", "Amsterdam", "アムステルダム", "암스테르담", "CET", "Europe/Amsterdam", "amsterdam", "荷兰", "荷蘭", "netherlands", "オランダ", "네덜란드")
        regIana("苏黎世", "蘇黎世", "Zurich", "チューリッヒ", "취리히", "CET", "Europe/Zurich", "zurich", "日内瓦", "日內瓦", "geneva", "ジュネーブ", "제네바", "瑞士", "switzerland", "スイス", "스위스")
        regIana("罗马", "羅馬", "Rome", "ローマ", "로마", "CET", "Europe/Rome", "rome", "米兰", "米蘭", "milan", "ミラノ", "밀라노", "意大利", "義大利", "italy", "イタリア", "이탈리아")
        regIana("马德里", "馬德里", "Madrid", "マドリード", "마드리드", "CET", "Europe/Madrid", "madrid", "巴塞罗那", "巴塞隆納", "barcelona", "バルセロナ", "바르셀로나", "西班牙", "spain", "スペイン", "스페인")
        regIana("里斯本", "里斯本", "Lisbon", "リスボン", "리스본", "WET", "Europe/Lisbon", "lisbon", "葡萄牙", "portugal", "ポルトガル", "포르투갈")
        regIana("都柏林", "都柏林", "Dublin", "ダブリン", "더블린", "IST", "Europe/Dublin", "dublin", "爱尔兰", "愛爾蘭", "ireland", "アイルランド", "아일랜드")
        regIana("斯德哥尔摩", "斯德哥爾摩", "Stockholm", "ストックホルム", "스톡홀름", "CET", "Europe/Stockholm", "stockholm", "瑞典", "sweden", "スウェーデン", "스웨덴")
        regIana("华沙", "華沙", "Warsaw", "ワルシャワ", "바르샤바", "CET", "Europe/Warsaw", "warsaw", "波兰", "波蘭", "poland", "ポーランド", "폴란드")
        regIana("雅典", "雅典", "Athens", "アテネ", "아테네", "EET", "Europe/Athens", "athens", "希腊", "希臘", "greece", "ギリシャ", "그리스")
        regIana("莫斯科", "莫斯科", "Moscow", "モスクワ", "모스크바", "MSK", "Europe/Moscow", "moscow", "俄罗斯", "俄羅斯", "russia", "ロシア", "러시아")

        // North & South America
        regIana("纽约", "紐約", "New York", "ニューヨーク", "뉴욕", "ET", "America/New_York", "new york", "ny", "nyc", "美东", "美東", "et")
        regIana("华盛顿", "華盛頓", "Washington", "ワシントン", "워싱턴", "ET", "America/New_York", "washington", "dc")
        regIana("波士顿", "波士頓", "Boston", "ボストン", "보스턴", "ET", "America/New_York", "boston")
        regIana("旧金山", "舊金山", "San Francisco", "サンフランシスコ", "샌프란시스코", "PT", "America/Los_Angeles", "san francisco", "sf", "三藩市")
        regIana("硅谷", "矽谷", "Silicon Valley", "シリコンバレー", "실리콘밸리", "PT", "America/Los_Angeles", "silicon valley", "cupertino", "palo alto")
        regIana("洛杉矶", "洛杉磯", "Los Angeles", "ロサンゼルス", "로스앤젤레스", "PT", "America/Los_Angeles", "los angeles", "la", "美西", "加州", "california", "pt")
        regIana("西雅图", "西雅圖", "Seattle", "シアトル", "시애틀", "PT", "America/Los_Angeles", "seattle")
        regIana("芝加哥", "芝加哥", "Chicago", "シカゴ", "시카고", "CT", "America/Chicago", "chicago", "美中", "达拉斯", "達拉斯", "dallas", "ダラス", "달라스", "休斯顿", "休士頓", "houston", "ヒューストン", "휴스턴")
        regIana("丹佛", "丹佛", "Denver", "デンバー", "덴버", "MT", "America/Denver", "denver")
        regIana("多伦多", "多倫多", "Toronto", "トロント", "토론토", "ET", "America/Toronto", "toronto")
        regIana("温哥华", "溫哥華", "Vancouver", "バンクーバー", "밴쿠버", "PT", "America/Vancouver", "vancouver")
        regIana("夏威夷", "夏威夷", "Hawaii", "ハワイ", "하와이", "HST", "Pacific/Honolulu", "hawaii", "檀香山", "honolulu", "ホノルル", "호놀룰루")
        regIana("墨西哥城", "墨西哥城", "Mexico City", "メキシコシティ", "멕시코시티", "CST", "America/Mexico_City", "mexico city", "mexico")
        regIana("圣保罗", "聖保羅", "Sao Paulo", "サンパウロ", "상파울루", "BRT", "America/Sao_Paulo", "sao paulo", "巴西", "brazil", "ブラジル", "브라질")
        regIana("布宜诺斯艾利斯", "布宜諾斯艾利斯", "Buenos Aires", "ブエノスアイレス", "부에노스아이레스", "ART", "America/Argentina/Buenos_Aires", "buenos aires", "阿根廷", "argentina", "アルゼンチン", "아르헨티나")

        // Oceania & Africa
        regIana("悉尼", "雪梨", "Sydney", "シドニー", "시드니", "AET", "Australia/Sydney", "sydney", "墨尔本", "墨爾本", "melbourne", "メルボルン", "멜버른", "澳大利亚", "澳大利亞", "澳洲", "australia", "オーストラリア", "호주")
        regIana("珀斯", "伯斯", "Perth", "パース", "퍼스", "AWST", "Australia/Perth", "perth")
        regIana("奥克兰", "奧克蘭", "Auckland", "オークランド", "오클랜드", "NZT", "Pacific/Auckland", "auckland", "新西兰", "紐西蘭", "new zealand", "nz", "ニュージーランド", "뉴질랜드")
        regIana("开罗", "開羅", "Cairo", "カイロ", "카이로", "EET", "Africa/Cairo", "cairo", "埃及", "egypt", "エジプト", "이집트")
        regIana("约翰内斯堡", "約翰尼斯堡", "Johannesburg", "ヨハネスブルグ", "요하네스버그", "SAST", "Africa/Johannesburg", "johannesburg", "南非", "南アフリカ", "남아공")
        regIana("内罗毕", "奈洛比", "Nairobi", "ナイロビ", "나이로비", "EAT", "Africa/Nairobi", "nairobi")
    }

    private val explicitUtcOffsetRegex = Regex(
        "^(?:utc|gmt)\\s*([+\\-])\\s*(\\d{1,2})(?::(\\d{2}))?$",
        RegexOption.IGNORE_CASE,
    )

    // Matches Simplified Chinese, Traditional Chinese, and Japanese natural world-time queries:
    // e.g. "东京时间", "東京時間", "倫敦幾點", "ロンドン時間", "ニューヨーク時間", "ロンドンの現在時刻", "今ロンドン何時"
    private val cjkLiveWorldTimeRegex = Regex(
        "^(?:现在|現在|今)?\\s*(.+?)\\s*(?:の|的)?\\s*(?:现在|現在|今|当地|當地|現地)?\\s*(?:(?:は|って)\\s*(?:今)?)?(?:时间|時間|時刻|几点了?|幾點了?|几点钟|幾點鐘|现在几点|現在幾點|何時(?:ですか)?|时区|時區|タイムゾーン)\\s*[?？]?$",
        RegexOption.IGNORE_CASE,
    )

    // Matches Korean natural world-time queries:
    // e.g. "도쿄 시간", "런던 시간", "뉴욕 시간", "런던 지금 몇시", "도쿄 현재 시각"
    private val koLiveWorldTimeRegex = Regex(
        "^(?:지금|현재)?\\s*(.+?)\\s*(?:의)?\\s*(?:현지|현재|지금)?\\s*(?:시간|시각|몇\\s*시(?:야|예요|인가요)?|타임존)\\s*[?？]?$",
        RegexOption.IGNORE_CASE,
    )

    private val enLiveWorldTimeRegex = Regex(
        "^(?:(?:current\\s+)?time\\s+in\\s+(.+?)|(.+?)\\s+(?:current\\s+)?(?:local\\s+)?(?:time|clock|now))\\s*[?？]?$",
        RegexOption.IGNORE_CASE,
    )

    private val timeFirstWorldConvRegex = Regex(
        "^(\\d{1,2}):(\\d{2})\\s*(am|pm)?\\s+([A-Za-z\\u4e00-\\u9fff\\u3040-\\u30ff\\uac00-\\ud7af][A-Za-z\\u4e00-\\u9fff\\u3040-\\u30ff\\uac00-\\ud7af\\s+\\-:0-9]{0,22}?)(?:\\s*(?:是?(?:本地|北京|台灣|日本)?(?:几点了?|幾點了?)|转本地|轉本地|换算|換算|現地時間|日本時間|何時|한국\\s*시간|몇\\s*시|in\\s+local|to\\s+local))?\\s*[?？]?$",
        RegexOption.IGNORE_CASE,
    )

    private val placeFirstWorldConvRegex = Regex(
        "^([A-Za-z\\u4e00-\\u9fff\\u3040-\\u30ff\\uac00-\\ud7af][A-Za-z\\u4e00-\\u9fff\\u3040-\\u30ff\\uac00-\\ud7af\\s+\\-0-9]{0,20}?)\\s+(\\d{1,2})(?::(\\d{2}))\\s*(am|pm)?(?:\\s*(?:是?(?:本地|北京|台灣|日本)?(?:几点了?|幾點了?)|转本地|轉本地|换算|換算|現地時間|日本時間|何時|한국\\s*시간|몇\\s*시|in\\s+local|to\\s+local))?\\s*[?？]?$",
        RegexOption.IGNORE_CASE,
    )

    fun parseWorldTimeFact(
        trimmed: String,
        localZone: ZoneId = ZoneId.systemDefault(),
        nowEpochMs: Long = System.currentTimeMillis(),
        language: AppLanguage = AppLanguage.ZH_CN,
    ): InlineFactVisual.WorldTimeFact? {
        if (!mayBeWorldTimeQuery(trimmed)) return null

        val normalizedColon = trimmed.replace('：', ':')

        // 1. Specific time conversion: "14:00 PST", "9:30 UTC", "14:00 ロンドン", "14:00 도쿄"
        timeFirstWorldConvRegex.matchEntire(normalizedColon)?.let { m ->
            val localTime = parse24hLocalTime(m.groupValues[1], m.groupValues[2], m.groupValues[3]) ?: return null
            val placeSpec = resolveWorldPlace(m.groupValues[4]) ?: return null
            return buildWorldTimeFact(
                rawInput = trimmed,
                place = placeSpec,
                localZone = localZone,
                nowEpochMs = nowEpochMs,
                explicitTargetTime = localTime,
                language = language,
            )
        }

        // 2. Specific time conversion: "东京 15:00", "東京 15:00", "ロンドン 15:00", "도쿄 15:00"
        placeFirstWorldConvRegex.matchEntire(normalizedColon)?.let { m ->
            val placeSpec = resolveWorldPlace(m.groupValues[1]) ?: return null
            val localTime = parse24hLocalTime(m.groupValues[2], m.groupValues[3], m.groupValues[4]) ?: return null
            return buildWorldTimeFact(
                rawInput = trimmed,
                place = placeSpec,
                localZone = localZone,
                nowEpochMs = nowEpochMs,
                explicitTargetTime = localTime,
                language = language,
            )
        }

        // 3. Natural Simplified/Traditional Chinese & Japanese current time query:
        // "东京时间", "東京時間", "倫敦幾點", "ロンドン時間", "ニューヨーク時間"
        cjkLiveWorldTimeRegex.matchEntire(normalizedColon)?.let { m ->
            val placeSpec = resolveWorldPlace(m.groupValues[1]) ?: return null
            return buildWorldTimeFact(
                rawInput = trimmed,
                place = placeSpec,
                localZone = localZone,
                nowEpochMs = nowEpochMs,
                explicitTargetTime = null,
                language = language,
            )
        }

        // 4. Natural Korean current time query: "도쿄 시간", "런던 시간", "뉴욕 시간"
        koLiveWorldTimeRegex.matchEntire(normalizedColon)?.let { m ->
            val placeSpec = resolveWorldPlace(m.groupValues[1]) ?: return null
            return buildWorldTimeFact(
                rawInput = trimmed,
                place = placeSpec,
                localZone = localZone,
                nowEpochMs = nowEpochMs,
                explicitTargetTime = null,
                language = language,
            )
        }

        // 5. Natural English current time query: "tokyo time", "london time", "ny time", "sf time", "utc now"
        enLiveWorldTimeRegex.matchEntire(normalizedColon)?.let { m ->
            val rawPlace = m.groupValues[1].ifEmpty { m.groupValues[2] }
            val placeSpec = resolveWorldPlace(rawPlace) ?: return null
            return buildWorldTimeFact(
                rawInput = trimmed,
                place = placeSpec,
                localZone = localZone,
                nowEpochMs = nowEpochMs,
                explicitTargetTime = null,
                language = language,
            )
        }

        return null
    }

    private fun mayBeWorldTimeQuery(trimmed: String): Boolean {
        if (trimmed.length < 3 || trimmed.length > 42) return false
        if (trimmed.contains(':') ||
            trimmed.contains('：') ||
            trimmed.contains('时') ||
            trimmed.contains('時') ||
            trimmed.contains('点') ||
            trimmed.contains('點') ||
            trimmed.contains('시') ||
            trimmed.contains("ゾーン") ||
            trimmed.contains("타임존")
        ) {
            return true
        }
        val lower = trimmed.lowercase(Locale.ROOT)
        return lower.contains("time") || lower.contains("now") || lower.contains("clock")
    }

    private fun resolveWorldPlace(rawPlace: String): WorldPlaceSpec? {
        val cleaned = rawPlace.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return null
        val lower = cleaned.lowercase(Locale.ROOT)
        worldPlaceMap[lower]?.let { return it }

        explicitUtcOffsetRegex.matchEntire(lower)?.let { m ->
            val sign = if (m.groupValues[1] == "-") -1 else 1
            val hours = m.groupValues[2].toIntOrNull() ?: return null
            val mins = m.groupValues[3].ifEmpty { "0" }.toIntOrNull() ?: return null
            if (hours !in 0..18 || mins !in 0..59) return null
            if (hours == 18 && mins > 0) return null
            val offset = runCatching {
                ZoneOffset.ofHoursMinutes(sign * hours, sign * mins)
            }.getOrNull() ?: return null
            val compact = formatCompactUtcBadge(offset)
            return WorldPlaceSpec(
                zhCnLabel = compact,
                zhTwLabel = compact,
                enLabel = compact,
                jaLabel = compact,
                koLabel = compact,
                zoneCode = compact,
                zoneId = offset,
            )
        }
        return null
    }

    private fun parse24hLocalTime(hourToken: String, minToken: String, amPmToken: String): LocalTime? {
        val rawHour = hourToken.toIntOrNull() ?: return null
        val minute = minToken.toIntOrNull() ?: return null
        if (minute !in 0..59) return null
        val amPm = amPmToken.trim().lowercase(Locale.ROOT)
        val hour24 = when (amPm) {
            "am" -> {
                if (rawHour !in 1..12) return null
                if (rawHour == 12) 0 else rawHour
            }
            "pm" -> {
                if (rawHour !in 1..12) return null
                if (rawHour == 12) 12 else rawHour + 12
            }
            "" -> {
                if (rawHour !in 0..23) return null
                rawHour
            }
            else -> return null
        }
        return LocalTime.of(hour24, minute)
    }

    private fun buildWorldTimeFact(
        rawInput: String,
        place: WorldPlaceSpec,
        localZone: ZoneId,
        nowEpochMs: Long,
        explicitTargetTime: LocalTime?,
        language: AppLanguage = AppLanguage.ZH_CN,
    ): InlineFactVisual.WorldTimeFact {
        val strings = AppLocaleManager.stringsFor(language)
        val nowInstant = Instant.ofEpochMilli(nowEpochMs)
        val targetZdt: ZonedDateTime
        val localZdt: ZonedDateTime

        if (explicitTargetTime != null) {
            val targetRefDate = ZonedDateTime.ofInstant(nowInstant, place.zoneId).toLocalDate()
            targetZdt = ZonedDateTime.of(targetRefDate, explicitTargetTime, place.zoneId)
            localZdt = targetZdt.withZoneSameInstant(localZone)
        } else {
            localZdt = ZonedDateTime.ofInstant(nowInstant, localZone)
            targetZdt = ZonedDateTime.ofInstant(nowInstant, place.zoneId)
        }

        val targetUtcBadge = formatCompactUtcBadge(targetZdt.offset)
        val localUtcBadge = formatCompactUtcBadge(localZdt.offset)

        val diffMinutes = (targetZdt.offset.totalSeconds - localZdt.offset.totalSeconds) / 60
        val offsetBadge = if (diffMinutes == 0) {
            String.format(Locale.ROOT, strings.worldSameOffsetTemplate, localUtcBadge)
        } else {
            val sign = if (diffMinutes > 0) "+" else "-"
            val absMin = abs(diffMinutes)
            val h = absMin / 60
            val m = absMin % 60
            when {
                m == 0 -> "$sign${h}h"
                h == 0 -> "$sign${m}m"
                else -> "$sign${h}h${m}m"
            }
        }

        val targetDate = targetZdt.toLocalDate()
        val localDate = localZdt.toLocalDate()
        val relativeDayBadge = when {
            targetDate.isEqual(localDate) -> strings.dayToday
            targetDate.isBefore(localDate) -> strings.dayYesterday
            else -> strings.dayTomorrow
        }
        val localRelativeDayBadge = when {
            localDate.isEqual(targetDate) -> strings.dayToday
            localDate.isBefore(targetDate) -> strings.dayYesterday
            else -> strings.dayTomorrow
        }

        val targetSec = targetZdt.hour * 3600 + targetZdt.minute * 60 + targetZdt.second
        val localSec = localZdt.hour * 3600 + localZdt.minute * 60 + localZdt.second
        val targetClock = hmClockFormatter.format(targetZdt)
        val localClock = hmClockFormatter.format(localZdt)
        val resolvedCityLabel = place.labelFor(language)
        val localClockDisplay = String.format(Locale.ROOT, strings.worldLocalDeviceClockTemplate, localClock)
        val copySummary = if (explicitTargetTime != null) {
            "$resolvedCityLabel $targetClock ($targetUtcBadge) = $localClockDisplay ($localRelativeDayBadge)"
        } else {
            "$resolvedCityLabel $targetClock ($targetUtcBadge · $relativeDayBadge)"
        }

        return InlineFactVisual.WorldTimeFact(
            rawInput = rawInput,
            cityLabel = resolvedCityLabel,
            zoneCode = place.zoneCode,
            zoneId = place.zoneId,
            targetZdt = targetZdt,
            localZdt = localZdt,
            targetClockHm = targetClock,
            targetDateYmd = ymdDateFormatter.format(targetZdt),
            targetUtcBadge = targetUtcBadge,
            localClockHm = localClock,
            offsetBadge = offsetBadge,
            relativeDayBadge = relativeDayBadge,
            localRelativeDayBadge = localRelativeDayBadge,
            dayPhase = classifyWorldDayPhase(targetZdt.hour),
            localDayPhase = classifyWorldDayPhase(localZdt.hour),
            targetDayProgress = (targetSec / 86_400f).coerceIn(0f, 1f),
            localDayProgress = (localSec / 86_400f).coerceIn(0f, 1f),
            isExplicitTimeConversion = explicitTargetTime != null,
            localizedCopyText = copySummary,
        )
    }

    fun classifyWorldDayPhase(hour24: Int): WorldDayPhase {
        return when (hour24) {
            in 5..7 -> WorldDayPhase.DAWN
            in 8..16 -> WorldDayPhase.DAYLIGHT
            in 17..19 -> WorldDayPhase.DUSK
            else -> WorldDayPhase.NIGHT
        }
    }

    private fun formatCompactUtcBadge(offset: ZoneOffset): String {
        val totalMin = offset.totalSeconds / 60
        if (totalMin == 0) return "UTC"
        val sign = if (totalMin > 0) "+" else "-"
        val absMin = abs(totalMin)
        val h = absMin / 60
        val m = absMin % 60
        return if (m == 0) {
            "UTC$sign$h"
        } else {
            String.format(Locale.ROOT, "UTC%s%d:%02d", sign, h, m)
        }
    }

    // --- 7. Single-Variable Function Curve Plotter & Singularity-Safe Adaptive Sampler ---

    private val allowedPlotFunctions: Set<String> = setOf(
        "sin", "cos", "tan",
        "asin", "acos", "atan",
        "sinh", "cosh", "tanh",
        "sqrt", "cbrt",
        "log", "log10", "log2", "ln",
        "abs", "exp", "ceil", "floor", "signum",
    )

    private val allowedPlotConstants: Set<String> = setOf("pi", "e")

    private val functionPrefixRegex = Regex(
        "^(?:y|f\\s*\\(\\s*x\\s*\\))\\s*=\\s*(.+)$",
        RegexOption.IGNORE_CASE,
    )

    private enum class MathLexKind {
        NUMBER,
        VAR_X,
        CONSTANT,
        FUNC,
        LPAREN,
        RPAREN,
        OP,
    }

    private data class MathLexToken(
        val kind: MathLexKind,
        val text: String,
        val precededBySpace: Boolean,
    )

    private const val PLOT_DEFAULT_X_MIN = -6.0
    private const val PLOT_DEFAULT_X_MAX = 6.0
    private const val PLOT_SAMPLE_COUNT = 241

    fun parseFunctionPlotFact(trimmed: String): InlineFactVisual.FunctionPlotFact? {
        if (trimmed.isEmpty() || trimmed.length > 80) return null
        if (!trimmed.contains('x', ignoreCase = true)) return null
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return null
        }

        val preNormalized = trimmed
            .replace('（', '(')
            .replace('）', ')')
            .replace('＋', '+')
            .replace('－', '-')
            .replace('\u2014', '-')
            .replace('\u2013', '-')
            .replace('×', '*')
            .replace('÷', '/')

        val prefixMatch = functionPrefixRegex.matchEntire(preNormalized)
        val hasExplicitPrefix = prefixMatch != null
        val rawBody = (prefixMatch?.groupValues?.get(1) ?: preNormalized).trim()
        if (rawBody.isEmpty() || rawBody.contains('=')) return null

        val tokens = lexFunctionExpressionOrNull(rawBody) ?: return null
        val normalizedExpr = validateAndNormalizeFunctionTokens(tokens, hasExplicitPrefix) ?: return null

        val compiled = runCatching {
            val expr = ExpressionBuilder(normalizedExpr).variable("x").build()
            CompiledFunctionEvaluator(normalizedExpr, expr)
        }.getOrNull() ?: return null

        return sampleFunctionCurve(
            rawInput = trimmed,
            cleanBodyDisplay = rawBody,
            hasExplicitPrefix = hasExplicitPrefix,
            normalizedExpr = normalizedExpr,
            evaluator = compiled,
        )
    }

    private fun lexFunctionExpressionOrNull(body: String): List<MathLexToken>? {
        val tokens = ArrayList<MathLexToken>(16)
        var i = 0
        val n = body.length
        var parenDepth = 0
        var sawSpace = false

        while (i < n) {
            val ch = body[i]
            when {
                ch.isWhitespace() -> {
                    sawSpace = true
                    i++
                }

                ch == 'π' -> {
                    tokens.add(MathLexToken(MathLexKind.CONSTANT, "pi", sawSpace))
                    sawSpace = false
                    i++
                }

                ch.isDigit() || ch == '.' -> {
                    val start = i
                    var dotCount = 0
                    while (i < n && (body[i].isDigit() || body[i] == '.')) {
                        if (body[i] == '.') dotCount++
                        i++
                    }
                    if (dotCount > 1) return null
                    val numStr = body.substring(start, i)
                    if (numStr == ".") return null
                    tokens.add(MathLexToken(MathLexKind.NUMBER, numStr, sawSpace))
                    sawSpace = false
                }

                ch in 'a'..'z' || ch in 'A'..'Z' -> {
                    val start = i
                    while (i < n && (body[i] in 'a'..'z' || body[i] in 'A'..'Z')) {
                        i++
                    }
                    // Include trailing digits in identifier so tokens like "x86", "x64", "3x4", "0xFF", "log10", "log2" stay intact!
                    while (i < n && body[i].isDigit()) {
                        i++
                    }
                    val identLower = body.substring(start, i).lowercase(Locale.ROOT)
                    val kind = when {
                        identLower == "x" -> MathLexKind.VAR_X
                        identLower in allowedPlotConstants -> MathLexKind.CONSTANT
                        identLower in allowedPlotFunctions -> MathLexKind.FUNC
                        else -> return null // Immediately reject ordinary words/tags/models ("linux", "box", "xhs", "x86", "x-ray")
                    }
                    val canonical = if (identLower == "ln") "log" else identLower
                    tokens.add(MathLexToken(kind, canonical, sawSpace))
                    sawSpace = false
                }

                ch == '(' -> {
                    parenDepth++
                    tokens.add(MathLexToken(MathLexKind.LPAREN, "(", sawSpace))
                    sawSpace = false
                    i++
                }

                ch == ')' -> {
                    parenDepth--
                    if (parenDepth < 0) return null
                    tokens.add(MathLexToken(MathLexKind.RPAREN, ")", sawSpace))
                    sawSpace = false
                    i++
                }

                ch == '+' || ch == '-' || ch == '*' || ch == '/' || ch == '^' || ch == '%' -> {
                    tokens.add(MathLexToken(MathLexKind.OP, ch.toString(), sawSpace))
                    sawSpace = false
                    i++
                }

                else -> return null
            }
        }

        if (parenDepth != 0 || tokens.isEmpty()) return null
        return tokens
    }

    private fun validateAndNormalizeFunctionTokens(
        tokens: List<MathLexToken>,
        hasExplicitPrefix: Boolean,
    ): String? {
        var hasVarX = false
        var hasFunctionCall = false
        var hasOperator = false
        var hasImplicitMult = false

        val sb = StringBuilder(tokens.size * 4)

        for (idx in tokens.indices) {
            val tok = tokens[idx]
            val prev = if (idx > 0) tokens[idx - 1] else null
            val next = if (idx + 1 < tokens.size) tokens[idx + 1] else null

            when (tok.kind) {
                MathLexKind.VAR_X -> hasVarX = true
                MathLexKind.FUNC -> {
                    // Every function identifier must be invoked with parentheses, e.g. sin(x)
                    if (next == null || next.kind != MathLexKind.LPAREN) return null
                    hasFunctionCall = true
                }
                MathLexKind.OP -> {
                    hasOperator = true
                    // Reject trailing operator or invalid binary start (*, /, ^, %)
                    if (next == null) return null
                    if ((prev == null || prev.kind == MathLexKind.LPAREN || prev.kind == MathLexKind.OP) &&
                        tok.text != "+" && tok.text != "-"
                    ) {
                        return null
                    }
                }
                MathLexKind.LPAREN -> {
                    if (next != null && next.kind == MathLexKind.RPAREN) return null
                }
                else -> Unit
            }

            if (prev != null) {
                val prevIsValue = prev.kind == MathLexKind.NUMBER ||
                    prev.kind == MathLexKind.VAR_X ||
                    prev.kind == MathLexKind.CONSTANT ||
                    prev.kind == MathLexKind.RPAREN
                val currStartsValue = tok.kind == MathLexKind.NUMBER ||
                    tok.kind == MathLexKind.VAR_X ||
                    tok.kind == MathLexKind.CONSTANT ||
                    tok.kind == MathLexKind.FUNC ||
                    tok.kind == MathLexKind.LPAREN

                if (prevIsValue && currStartsValue) {
                    // Never treat "x 100" or "2 3" or spaced "2 x" without operators as implicit multiplication
                    if (tok.kind == MathLexKind.NUMBER && prev.kind != MathLexKind.RPAREN) {
                        return null
                    }
                    if (prev.kind == MathLexKind.NUMBER &&
                        (tok.kind == MathLexKind.VAR_X || tok.kind == MathLexKind.CONSTANT || tok.kind == MathLexKind.FUNC) &&
                        tok.precededBySpace
                    ) {
                        return null
                    }
                    sb.append('*')
                    hasImplicitMult = true
                }
            }

            sb.append(tok.text)
        }

        if (!hasVarX) return null
        if (!hasExplicitPrefix && !hasFunctionCall && !hasOperator && !hasImplicitMult) {
            // Bare "x" or "(x)" without y=/f(x)= prefix must not hijack search!
            return null
        }

        return sb.toString()
    }

    private fun sampleFunctionCurve(
        rawInput: String,
        cleanBodyDisplay: String,
        hasExplicitPrefix: Boolean,
        normalizedExpr: String,
        evaluator: CompiledFunctionEvaluator,
    ): InlineFactVisual.FunctionPlotFact? {
        val xMin = PLOT_DEFAULT_X_MIN
        val xMax = PLOT_DEFAULT_X_MAX
        val count = PLOT_SAMPLE_COUNT
        val dx = (xMax - xMin) / (count - 1).toDouble()

        val xs = DoubleArray(count)
        val ys = DoubleArray(count)
        val valid = BooleanArray(count)
        var finiteCount = 0

        for (i in 0 until count) {
            val x = if (i == (count - 1) / 2) 0.0 else xMin + i * dx
            xs[i] = x
            val y = evaluator.evaluateAt(x)
            if (y != null) {
                ys[i] = y
                valid[i] = true
                finiteCount++
            }
        }

        if (finiteCount < 5) return null

        // Auto-range Y bounds with quartile spike protection so 1/x and tan(x) stay textbook-clean
        val sortedY = DoubleArray(finiteCount)
        var w = 0
        for (i in 0 until count) {
            if (valid[i]) sortedY[w++] = ys[i]
        }
        sortedY.sort()

        val rawMin = sortedY[0]
        val rawMax = sortedY[finiteCount - 1]
        val p10 = sortedY[((finiteCount - 1) * 10) / 100]
        val q1 = sortedY[(finiteCount - 1) / 4]
        val q3 = sortedY[((finiteCount - 1) * 3) / 4]
        val p90 = sortedY[((finiteCount - 1) * 90) / 100]
        val iqr = max(q3 - q1, 0.5)

        val hasUpperBlowup = rawMax > q3 + 6.5 * iqr && rawMax > max(8.0, abs(p90) * 2.2)
        val hasLowerBlowup = rawMin < q1 - 6.5 * iqr && rawMin < min(-8.0, -abs(p10) * 2.2)

        var yLow = if (hasLowerBlowup) {
            max(rawMin, -min(abs(q1) + 4.2 * iqr, max(abs(p10), abs(p90)) * 2.25).coerceIn(5.0, 10.0))
        } else {
            rawMin
        }
        var yHigh = if (hasUpperBlowup) {
            min(rawMax, min(abs(q3) + 4.2 * iqr, max(abs(p10), abs(p90)) * 2.25).coerceIn(5.0, 10.0))
        } else {
            rawMax
        }

        if (hasUpperBlowup && hasLowerBlowup) {
            val sym = max(abs(yLow), abs(yHigh)).coerceIn(5.0, 10.0)
            yLow = -sym
            yHigh = sym
        }

        var span = yHigh - yLow
        if (span < 1e-6) {
            val center = 0.5 * (yLow + yHigh)
            yLow = min(center - 1.5, if (center in 0.0..3.0) -0.5 else center - 1.5)
            yHigh = max(center + 1.5, if (center in -3.0..0.0) 0.5 else center + 1.5)
            span = yHigh - yLow
        } else {
            val pad = span * 0.14
            if (yLow > 0.0 && yLow <= span * 0.35) {
                yLow = -pad * 0.6
            } else if (!hasLowerBlowup) {
                yLow -= pad
            }
            if (yHigh < 0.0 && -yHigh <= span * 0.35) {
                yHigh = pad * 0.6
            } else if (!hasUpperBlowup) {
                yHigh += pad
            }
            span = (yHigh - yLow).coerceAtLeast(1e-3)
        }

        val roots = ArrayList<PlotFeaturePoint>(8)
        val segments = ArrayList<List<PlotPoint>>(4)
        var currentSeg = ArrayList<PlotPoint>(count)
        var detectedDiscontinuity = hasUpperBlowup || hasLowerBlowup

        val isConstZero = abs(rawMax) < 1e-9 && abs(rawMin) < 1e-9

        for (i in 0 until count) {
            if (!valid[i]) {
                if (currentSeg.isNotEmpty()) {
                    // Extend approaching branch closer to vertical pole/boundary
                    val prevX = xs[i - 1]
                    val prevY = ys[i - 1]
                    val nearX = prevX + 0.78 * dx
                    val nearY = evaluator.evaluateAt(nearX)
                    if (nearY != null) {
                        currentSeg.add(PlotPoint(nearX, nearY))
                    }
                    segments.add(currentSeg)
                    currentSeg = ArrayList(64)
                }
                detectedDiscontinuity = true
                continue
            }

            val xCurr = xs[i]
            val yCurr = ys[i]

            val prevNonZero = i == 0 || !valid[i - 1] || abs(ys[i - 1]) > 1e-9
            val nextNonZero = i == count - 1 || !valid[i + 1] || abs(ys[i + 1]) > 1e-9
            if (!isConstZero && abs(yCurr) <= 1e-9 && prevNonZero && nextNonZero) {
                roots.add(PlotFeaturePoint(snapZero(xCurr), 0.0, PlotFeatureKind.ROOT))
            }

            // Emerging from non-finite domain (e.g. ln(x) or 1/x for x > 0): seed fine boundary points and start branch
            if (i > 0 && !valid[i - 1] && currentSeg.isEmpty()) {
                val prevInvalidX = xs[i - 1]
                for (frac in doubleArrayOf(0.08, 0.25, 0.55)) {
                    val probeX = prevInvalidX + frac * dx
                    val probeY = evaluator.evaluateAt(probeX)
                    if (probeY != null) {
                        currentSeg.add(PlotPoint(probeX, probeY))
                    }
                }
                currentSeg.add(PlotPoint(xCurr, yCurr))
                continue
            }

            if (currentSeg.isEmpty()) {
                currentSeg.add(PlotPoint(xCurr, yCurr))
                continue
            }

            val xPrev = xs[i - 1]
            val yPrev = ys[i - 1]
            val dy = abs(yCurr - yPrev)
            val oppositeSign = (yPrev < -1e-9 && yCurr > 1e-9) || (yPrev > 1e-9 && yCurr < -1e-9)

            var splitHere = false
            if (oppositeSign) {
                val rootOrNull = refineRootOrDetectDiscontinuity(
                    evaluator = evaluator,
                    x0 = xPrev,
                    y0 = yPrev,
                    x1 = xCurr,
                    y1 = yCurr,
                    ySpan = span,
                )
                if (rootOrNull != null) {
                    roots.add(PlotFeaturePoint(snapZero(rootOrNull), 0.0, PlotFeatureKind.ROOT))
                } else {
                    splitHere = true
                }
            } else if (dy > 0.26 * span) {
                if (isSameSignDiscontinuity(evaluator, xPrev, yPrev, xCurr, yCurr, dy)) {
                    splitHere = true
                }
            }

            if (splitHere) {
                detectedDiscontinuity = true
                // Probe slightly toward the pole on the left branch
                val leftProbeX = xPrev + 0.35 * dx
                val leftProbeY = evaluator.evaluateAt(leftProbeX)
                if (leftProbeY != null && abs(leftProbeY - yPrev) <= dy * 4.0) {
                    currentSeg.add(PlotPoint(leftProbeX, leftProbeY))
                }
                if (currentSeg.isNotEmpty()) {
                    segments.add(currentSeg)
                }
                currentSeg = ArrayList(64)
                val rightProbeX = xCurr - 0.35 * dx
                val rightProbeY = evaluator.evaluateAt(rightProbeX)
                if (rightProbeY != null && abs(rightProbeY - yCurr) <= dy * 4.0) {
                    currentSeg.add(PlotPoint(rightProbeX, rightProbeY))
                }
                currentSeg.add(PlotPoint(xCurr, yCurr))
            } else {
                currentSeg.add(PlotPoint(xCurr, yCurr))
            }
        }

        if (currentSeg.isNotEmpty()) {
            segments.add(currentSeg)
        }
        if (segments.isEmpty()) return null

        // Locate visible local extrema (dy/dx = 0) inside continuous segments
        val extrema = ArrayList<PlotFeaturePoint>(8)
        for (seg in segments) {
            if (seg.size < 3) continue
            for (k in 1 until seg.lastIndex) {
                val p0 = seg[k - 1]
                val p1 = seg[k]
                val p2 = seg[k + 1]
                val isMax = p1.y >= p0.y && p1.y >= p2.y && (p1.y > p0.y + 1e-6 || p1.y > p2.y + 1e-6)
                val isMin = p1.y <= p0.y && p1.y <= p2.y && (p1.y < p0.y - 1e-6 || p1.y < p2.y - 1e-6)
                if (!isMax && !isMin) continue

                val refined = refineExtremumGoldenSection(evaluator, p0.x, p2.x, findMax = isMax) ?: continue
                if (refined.second in yLow..yHigh) {
                    extrema.add(
                        PlotFeaturePoint(
                            x = snapZero(refined.first),
                            y = snapZero(refined.second),
                            kind = PlotFeatureKind.EXTREMUM,
                        )
                    )
                }
            }
        }

        val mergedFeatures = mergeAndSelectKeyFeatures(roots, extrema, xMin, xMax, yLow, yHigh)
        val displayFormula = if (hasExplicitPrefix) {
            rawInput.trim()
        } else {
            "f(x) = $cleanBodyDisplay"
        }

        return InlineFactVisual.FunctionPlotFact(
            rawInput = rawInput,
            displayFormula = displayFormula,
            normalizedExpression = normalizedExpr,
            xMin = xMin,
            xMax = xMax,
            yMin = yLow,
            yMax = yHigh,
            segments = segments,
            featurePoints = mergedFeatures,
            hasAsymptoteOrDiscontinuity = detectedDiscontinuity,
            compiledEvaluator = evaluator,
        )
    }

    /**
     * Distinguishes a genuine continuous zero crossing from a vertical asymptote (`1/x`, `tan(x)`)
     * or a step jump (`signum(x)`). Returns the refined root `x` if continuous, or `null` if discontinuous.
     */
    private fun refineRootOrDetectDiscontinuity(
        evaluator: CompiledFunctionEvaluator,
        x0: Double,
        y0: Double,
        x1: Double,
        y1: Double,
        ySpan: Double,
    ): Double? {
        var a = x0
        var fa = y0
        var b = x1
        var fb = y1
        val maxEndpoint = max(abs(y0), abs(y1))
        val initialJump = abs(y1 - y0)

        repeat(14) { step ->
            val mid = 0.5 * (a + b)
            val fm = evaluator.evaluateAt(mid) ?: return null
            // Divergence beyond bracket endpoints signals a pole / vertical asymptote
            if (step < 8 && abs(fm) > maxEndpoint * 1.25 + 1e-5) {
                return null
            }
            if (abs(fm) <= 1e-11) {
                return mid
            }
            if ((fa < 0.0) == (fm < 0.0)) {
                a = mid
                fa = fm
            } else {
                b = mid
                fb = fm
            }
        }

        val finalGap = abs(fb - fa)
        val minResidual = min(abs(fa), abs(fb))
        // Step discontinuity (e.g. signum(x)) maintains finalGap == 2.0 despite bracket width -> 3e-6
        if (finalGap > 0.25 * initialJump + 1e-3 || minResidual > 0.08 * max(1.0, ySpan)) {
            return null
        }
        return 0.5 * (a + b)
    }

    private fun isSameSignDiscontinuity(
        evaluator: CompiledFunctionEvaluator,
        x0: Double,
        y0: Double,
        x1: Double,
        y1: Double,
        dy: Double,
    ): Boolean {
        val xMid = 0.5 * (x0 + x1)
        val yMid = evaluator.evaluateAt(xMid) ?: return true
        val lo = min(y0, y1) - 0.08 * dy
        val hi = max(y0, y1) + 0.08 * dy
        if (yMid < lo || yMid > hi) return true

        val yQ1 = evaluator.evaluateAt(0.75 * x0 + 0.25 * x1) ?: return true
        val yQ3 = evaluator.evaluateAt(0.25 * x0 + 0.75 * x1) ?: return true
        if (yQ1 < lo || yQ1 > hi || yQ3 < lo || yQ3 > hi) return true

        val maxSubJump = maxOf(
            abs(yQ1 - y0),
            abs(yMid - yQ1),
            abs(yQ3 - yMid),
            abs(y1 - yQ3),
        )
        // Step functions (floor/ceil) concentrate 100% of dy into a single sub-interval
        return maxSubJump > 0.86 * dy && dy >= 0.45
    }

    private fun refineExtremumGoldenSection(
        evaluator: CompiledFunctionEvaluator,
        left: Double,
        right: Double,
        findMax: Boolean,
    ): Pair<Double, Double>? {
        val invPhi = 0.6180339887498949
        var a = left
        var b = right
        var c = b - invPhi * (b - a)
        var d = a + invPhi * (b - a)
        var fc = evaluator.evaluateAt(c) ?: return null
        var fd = evaluator.evaluateAt(d) ?: return null

        repeat(14) {
            val cBetter = if (findMax) fc > fd else fc < fd
            if (cBetter) {
                b = d
                d = c
                fd = fc
                c = b - invPhi * (b - a)
                fc = evaluator.evaluateAt(c) ?: return null
            } else {
                a = c
                c = d
                fc = fd
                d = a + invPhi * (b - a)
                fd = evaluator.evaluateAt(d) ?: return null
            }
        }
        val xBest = 0.5 * (a + b)
        val yBest = evaluator.evaluateAt(xBest) ?: return null
        return xBest to yBest
    }

    private fun mergeAndSelectKeyFeatures(
        roots: List<PlotFeaturePoint>,
        extrema: List<PlotFeaturePoint>,
        xMin: Double,
        xMax: Double,
        yMin: Double,
        yMax: Double,
    ): List<PlotFeaturePoint> {
        val candidates = ArrayList<PlotFeaturePoint>(roots.size + extrema.size)

        // Add roots first so tangent roots like x^2 at (0, 0) keep ROOT classification
        for (r in roots) {
            if (r.x in xMin..xMax && r.y in yMin..yMax) {
                if (candidates.none { abs(it.x - r.x) < 0.065 }) {
                    candidates.add(r)
                }
            }
        }
        for (e in extrema) {
            if (e.x in xMin..xMax && e.y in yMin..yMax) {
                if (candidates.none { abs(it.x - e.x) < 0.065 }) {
                    candidates.add(e)
                }
            }
        }

        if (candidates.size <= 6) {
            return candidates.sortedBy { it.x }
        }

        return candidates
            .sortedBy { abs(it.x) }
            .take(6)
            .sortedBy { it.x }
    }

    private fun snapZero(v: Double): Double {
        return if (abs(v) < 1e-6) 0.0 else v
    }
}
