package com.sunami.supersearch.util

import com.sunami.supersearch.data.PresetProviders
import com.sunami.supersearch.model.SearchProviderEntity
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlinx.serialization.Serializable

/**
 * Sub-millisecond offline Visual Salience + Semantic Entity & Script Ranker (`0 B` extra dependencies).
 *
 * Filters out Android system chrome (status bar `top < 0.055`, gesture bar `bottom > 0.94`, bottom tabs,
 * timestamps, counters, danmaku, and button labels) and ranks remaining OCR blocks by:
 * 1. Relative typography height vs screen median line height;
 * 2. Viewport center-weighted 2D Gaussian salience;
 * 3. Actionable entity richness (pickup codes, express waybills, product model+price, Bilibili BV/video titles,
 *    runtime exceptions/HTTP faults, flight numbers, physical street addresses, LAN/server IPs & URLs);
 * 4. Multilingual dictionary script richness (Japanese Kana, Korean Hangul, Russian Cyrillic, English vocabulary).
 */
object VisualTargetRanker {

    const val STATUS_BAR_TOP_CUTOFF = 0.055
    const val GESTURE_BAR_BOTTOM_CUTOFF = 0.94
    const val BOTTOM_TAB_TOP_CUTOFF = 0.885
    const val TOP_TOOLBAR_BAND_CUTOFF = 0.115

    const val SUPPRESS_STATUS_BAR = "顶栏状态区"
    const val SUPPRESS_GESTURE_BAR = "底栏手势区"
    const val SUPPRESS_BOTTOM_NAV = "底栏导航区"
    const val SUPPRESS_UI_CHROME = "界面按钮/噪声"
    const val SUPPRESS_SHORT_SYMBOL = "过短符号"

    data class PixelBounds(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
    ) {
        val width: Int get() = (right - left).coerceAtLeast(0)
        val height: Int get() = (bottom - top).coerceAtLeast(0)
        val area: Long get() = width.toLong() * height.toLong()
        val centerX: Double get() = (left + right) * 0.5
        val centerY: Double get() = (top + bottom) * 0.5

        fun toNormalized(screenWidth: Int, screenHeight: Int): NormalizedBox {
            val w = screenWidth.coerceAtLeast(1).toDouble()
            val h = screenHeight.coerceAtLeast(1).toDouble()
            return NormalizedBox(
                top = (top / h).coerceIn(0.0, 1.0),
                bottom = (bottom / h).coerceIn(0.0, 1.0),
                left = (left / w).coerceIn(0.0, 1.0),
                right = (right / w).coerceIn(0.0, 1.0),
            )
        }

        fun intersectionArea(other: PixelBounds): Long {
            val ix0 = max(left, other.left)
            val iy0 = max(top, other.top)
            val ix1 = min(right, other.right)
            val iy1 = min(bottom, other.bottom)
            if (ix1 <= ix0 || iy1 <= iy0) return 0L
            return (ix1 - ix0).toLong() * (iy1 - iy0).toLong()
        }
    }

    @Serializable
    data class NormalizedBox(
        val top: Double,
        val bottom: Double,
        val left: Double,
        val right: Double,
    ) {
        fun isValid(): Boolean {
            return top in 0.0..1.0 &&
                bottom in 0.0..1.0 &&
                left in 0.0..1.0 &&
                right in 0.0..1.0 &&
                bottom > top &&
                right > left
        }

        fun toPixelBounds(screenWidth: Int, screenHeight: Int): PixelBounds {
            val w = screenWidth.coerceAtLeast(1)
            val h = screenHeight.coerceAtLeast(1)
            val l = (left * w).toInt().coerceIn(0, w)
            val t = (top * h).toInt().coerceIn(0, h)
            val r = (right * w).toInt().coerceIn(l, w)
            val b = (bottom * h).toInt().coerceIn(t, h)
            return PixelBounds(left = l, top = t, right = r, bottom = b)
        }
    }

    /**
     * Exact `ContentScale.Fit` + `Alignment.Center` coordinate projection for a non-occluded
     * screenshot stage container, shared identically between `Canvas` rendering and `pointerInput`
     * tap hit-testing.
     */
    data class StageFitTransform(
        val scale: Float,
        val drawnWidth: Float,
        val drawnHeight: Float,
        val offsetX: Float,
        val offsetY: Float,
    ) {
        fun bitmapToStageX(bitmapX: Float): Float = offsetX + bitmapX * scale
        fun bitmapToStageY(bitmapY: Float): Float = offsetY + bitmapY * scale

        fun isInsideDrawnImage(stageX: Float, stageY: Float, slopPx: Float = 12f): Boolean {
            return stageX >= offsetX - slopPx &&
                stageX <= offsetX + drawnWidth + slopPx &&
                stageY >= offsetY - slopPx &&
                stageY <= offsetY + drawnHeight + slopPx
        }

        fun stageToBitmapX(stageX: Float): Int = ((stageX - offsetX) / scale).toInt()
        fun stageToBitmapY(stageY: Float): Int = ((stageY - offsetY) / scale).toInt()
    }

    fun computeStageFitTransform(
        stageWidthPx: Float,
        stageHeightPx: Float,
        bitmapWidthPx: Int,
        bitmapHeightPx: Int,
    ): StageFitTransform {
        val safeStageW = stageWidthPx.coerceAtLeast(1f)
        val safeStageH = stageHeightPx.coerceAtLeast(1f)
        val imgW = bitmapWidthPx.coerceAtLeast(1).toFloat()
        val imgH = bitmapHeightPx.coerceAtLeast(1).toFloat()
        val scale = min(safeStageW / imgW, safeStageH / imgH)
        val drawnW = imgW * scale
        val drawnH = imgH * scale
        return StageFitTransform(
            scale = scale,
            drawnWidth = drawnW,
            drawnHeight = drawnH,
            offsetX = (safeStageW - drawnW) * 0.5f,
            offsetY = (safeStageH - drawnH) * 0.5f,
        )
    }

    data class InputOcrBox(
        val index: Int,
        val text: String,
        val bounds: PixelBounds,
    )

    enum class FocusActionKind(val wireChoiceKey: String) {
        COPY("copy"),
        TAOBAO("taobao"),
        BILIBILI("bili"),
        JP_DICT("jp_dict"),
        KR_DICT("kr_dict"),
        RU_DICT("ru_dict"),
        EN_DICT("en_dict"),
        WEB_SEARCH("web");

        companion object {
            fun fromWireChoice(choice: String?): FocusActionKind? {
                if (choice.isNullOrBlank()) return null
                val normalized = choice.trim().lowercase()
                return entries.firstOrNull { it.wireChoiceKey == normalized }
            }
        }
    }

    data class FocusTarget(
        val rank: Int,
        val boxIndex: Int,
        val rawText: String,
        val actionPayload: String,
        val bounds: PixelBounds,
        val normalizedBox: NormalizedBox,
        val score: Double,
        val actionKind: FocusActionKind,
        val actionChipLabel: String,
        val matchedProvider: SearchProviderEntity?,
    )

    data class BoxDiagnostic(
        val boxIndex: Int,
        val bounds: PixelBounds,
        val normalizedBox: NormalizedBox,
        val isSuppressed: Boolean,
        val suppressionReason: String?,
        val typographyScore: Double,
        val spatialGaussianWeight: Double,
        val semanticEntityBonus: Double,
        val scriptBonus: Double,
        val totalScore: Double,
        val assignedRank: Int?,
        val penaltyAdjustment: Double = 0.0,
        val actionChipLabel: String? = null,
    ) {
        fun dominantDriversLabel(): String {
            if (isSuppressed) return suppressionReason ?: SUPPRESS_UI_CHROME
            val entityVal = if (semanticEntityBonus >= 1.0) semanticEntityBonus else 0.0
            val scriptVal = scriptBonus
            val gaussVal = spatialGaussianWeight
            val typoVal = typographyScore

            var firstLabel = ""
            var firstVal = 0.22
            var secondLabel = ""
            var secondVal = 0.22

            if (entityVal > firstVal) {
                firstLabel = "实体"
                firstVal = entityVal
            }
            if (scriptVal > firstVal) {
                secondLabel = firstLabel
                secondVal = firstVal
                firstLabel = "语种"
                firstVal = scriptVal
            } else if (scriptVal > secondVal) {
                secondLabel = "语种"
                secondVal = scriptVal
            }
            if (gaussVal > firstVal) {
                secondLabel = firstLabel
                secondVal = firstVal
                firstLabel = "高斯"
                firstVal = gaussVal
            } else if (gaussVal > secondVal) {
                secondLabel = "高斯"
                secondVal = gaussVal
            }
            if (typoVal > firstVal) {
                secondLabel = firstLabel
                secondVal = firstVal
                firstLabel = "字号"
                firstVal = typoVal
            } else if (typoVal > secondVal) {
                secondLabel = "字号"
                secondVal = typoVal
            }

            return when {
                firstLabel.isNotEmpty() && secondLabel.isNotEmpty() -> "$firstLabel+$secondLabel"
                firstLabel.isNotEmpty() -> firstLabel
                else -> "综合"
            }
        }
    }

    data class RankResult(
        val targets: List<FocusTarget>,
        val survivingCandidateCount: Int,
        val totalInputCount: Int,
        val elapsedMicros: Long,
        val diagnostics: List<BoxDiagnostic> = emptyList(),
        val topToolbarBandSurvivorCount: Int = 0,
    )

    private data class SemanticSignal(
        val entityBonus: Double,
        val scriptBonus: Double,
        val actionKind: FocusActionKind,
        val chipLabel: String,
        val payload: String,
    ) {
        val totalBonus: Double get() = entityBonus + scriptBonus
    }

    private class ScoredCandidate(
        val inputPos: Int,
        val box: InputOcrBox,
        val normalizedBox: NormalizedBox,
        val typographyScore: Double,
        val spatialGaussianWeight: Double,
        val semanticEntityBonus: Double,
        val scriptBonus: Double,
        val penaltyAdjustment: Double,
        val totalScore: Double,
        val signal: SemanticSignal,
    )

    private val exactUiChrome: Set<String> = setOf(
        "返回", "关闭", "取消", "确定", "确认", "退出", "更多", "分享", "转发", "收藏",
        "点赞", "喜欢", "不喜欢", "评论", "回复", "关注", "已关注", "已读", "未读", "发送",
        "搜索", "刷新", "设置", "详情", "简介", "客服", "店铺", "首页", "发现", "消息",
        "动态", "购物车", "我的", "我", "市集", "会员", "会员购", "订单", "行程", "订票",
        "词库", "阅读", "听力", "概览", "容器", "日志", "终端", "桌面", "最近任务", "广告",
        "特惠", "福利", "精选", "热门", "推荐", "展开", "收起", "展开全文", "查看全部",
        "查看物流", "去兑换", "立即购买", "加入购物车", "立即抢购", "立即领取", "去寄件",
        "去开通", "下载", "重试", "重启应用", "发送反馈", "切换语音", "表情", "服务",
        "字号", "书签", "上一篇", "下一篇", "听朗读", "呼叫", "退订回t", "在线选房",
        "发票申请", "发票报销", "退改签规则", "接送机服务", "一键开柜", "代取授权",
        "点我发弹幕", "充电", "倍速", "上滑返回桌面", "开启", "正常", "已同步", "无可用更新",
        "防火墙规则", "重启实例", "快照备份", "查看全部日志", "官方正品", "假一赔四",
        "百亿补贴", "商品详情", "行程详情", "订单详情", "服务通知短信", "驿站服务通知",
        "节点监控面板", "每日外刊精读", "系统更新", "电池与性能", "关于本机", "账号与云同步",
        "通知与控制中心", "隐私与权限管理",
        "5g", "4g", "lte", "hd", "volte", "nfc", "wi-fi", "wlan", "vpn", "sim1", "sim2",
        "1080p60", "1080p", "720p", "4k"
    )

    private val trimDecorChars = charArrayOf(
        ' ', '\t', '<', '>', '+', '·', '•', '|', '/', '…', '.', '>', '›', '»', '【', '】'
    )
    private val tagSplitRegex = Regex("[\\s,;，；]+")
    private val whitespaceCollapseRegex = Regex("\\s+")

    private val purePercentOrSpeedRegex = Regex(
        "^(?:\\d{1,3}%|\\d+(?:\\.\\d+)?\\s*(?:KB/s|MB/s|B/s|GB/s))$",
        RegexOption.IGNORE_CASE
    )
    private val clockOrDateNoiseRegex = Regex(
        "^(?:(?:今天|昨天|前天|刚刚)?\\s*\\d{1,2}:\\d{2}(?::\\d{2})?|" +
            "\\d+\\s*(?:秒|分钟|小时|天)前|" +
            "\\d{1,2}月\\d{1,2}日(?:\\s+\\d{1,2}:\\d{2})?|" +
            "\\d{4}[-/.]\\d{1,2}[-/.]\\d{1,2}(?:\\s+\\d{1,2}:\\d{2}(?::\\d{2})?)?|" +
            "时间戳\\s*\\d{4}.*|" +
            "\\d{1,2}:\\d{2}\\s*/\\s*\\d{1,2}:\\d{2}|" +
            "\\d{1,2}\\s*/\\s*\\d{1,2})$"
    )
    private val engagementCounterRegex = Regex(
        "^(?:\\d+(?:\\.\\d+)?[万kKwW+]?\\s*(?:粉丝|人正在看|人|播放|赞|阅读|评论)?|" +
            "(?:点赞|收藏|评论|赞同|阅读|月销|评分|好评率|笔记|在线|CPU|磁盘)\\s*[:：]?\\s*\\d+.*)$",
        RegexOption.IGNORE_CASE
    )
    private val inputPlaceholderOrDanmakuRegex = Regex(
        "^(?:输入消息|发消息|发送彩信或短信|弹幕\\s*[:：]).*$"
    )

    // Actionable entity extractors
    private val pickupCodeHyphenRegex = Regex("(?<![A-Za-z0-9])([A-Za-z0-9]{1,4}-\\d{1,3}-\\d{3,6})(?![A-Za-z0-9])")
    private val pickupKeywordCodeRegex = Regex("(?:取件码|提货码|取餐码)\\s*[:：]?\\s*([A-Za-z0-9-]{4,14})")
    private val expressWaybillRegex = Regex("(?<![A-Za-z0-9])((?:SF|YT|JT|JD|JDVA|ZTO|STO|YD|EMS)\\d{9,15})(?![A-Za-z0-9])")
    private val numericWaybillWithCourierRegex = Regex(
        "(?:顺丰|圆通|中通|申通|韵达|极兔|京东|邮政|快件|运单|单号)[^0-9]{0,6}(\\d{12,16})(?!\\d)"
    )
    private val bilibiliBvRegex = Regex("(?<![A-Za-z0-9])(BV1[A-Za-z0-9]{9})(?![A-Za-z0-9])")
    private val priceTagRegex = Regex("[¥￥]\\s*\\d[\\d,]*(?:\\.\\d+)?")
    private val priceStripTailRegex = Regex(
        "\\s*(?:券后价?|到手价?|补贴价?|活动价|原价|特惠价)?\\s*[¥￥]\\s*\\d[\\d,]*(?:\\.\\d+)?.*$"
    )
    private val couponNoiseRegex = Regex("满\\s*\\d+\\s*减\\s*\\d+|首单\\d+(?:\\.\\d+)?折|随机立减|限时\\d+(?:\\.\\d+)?元")
    private val modelTokenRegex = Regex("[A-Za-z]{1,8}[- ]?\\d{2,5}[A-Za-z0-9-]*")
    private val exceptionOrHttpErrorRegex = Regex(
        "(?:[A-Za-z0-9_]+(?:Exception|Error|Fault)\\b|\\bHTTP\\s+[45]\\d{2}\\b|\\bErrno\\s+\\d+\\b)"
    )
    private val stackFramePrefixRegex = Regex("^at\\s+[a-zA-Z0-9_\$.]+\\(.*\\)$|^at\\s+[a-zA-Z0-9_\$]+\\.[a-zA-Z0-9_\$.]+$")
    private val flightNumberRegex = Regex(
        "\\b((?:MU|CA|CZ|HU|ZH|MF|3U|FM|HO|9C|SC|KN|GS|PN|TV)\\d{3,4})\\b"
    )
    private val pnrCodeRegex = Regex("\\bPNR\\s*[:：]?\\s*([A-Z0-9]{5,8})\\b")
    private val orderConfirmRegex = Regex("(?:订单号|确认号|确认单号)\\s*[:：]?\\s*([A-Z0-9-]{6,18})")
    private val cnStreetAddressRegex = Regex(
        "((?:[\\u4e00-\\u9fa5]{2,7}(?:省|市|自治区))?[\\u4e00-\\u9fa5]{2,7}(?:区|县|市)" +
            "[\\u4e00-\\u9fa5A-Za-z0-9]{2,18}(?:路|街|道|巷|胡同|大街|大道)" +
            "[\\u4e00-\\u9fa5A-Za-z0-9-]{1,16}(?:号|院|大厦|广场|楼|室|栋)[\\u4e00-\\u9fa5A-Za-z0-9-]*)"
    )
    private val ipv4PortRegex = Regex(
        "(?<!\\d)((?:(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)\\.){3}(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)(?::\\d{1,5})?)(?!\\d)"
    )
    private val singleEnglishWordRegex = Regex("^[A-Za-z][A-Za-z-]{3,23}$")
    private val adOrBoilerplateHintRegex = Regex(
        "精选赞助内容|未经作者授权|请勿向他人泄露|点击重点词可直接|点击词条可查看|免费取消时段已截止|会员特惠|流量包|流量卡|新游公测"
    )

    fun classifySuppressionReason(
        text: String,
        bounds: PixelBounds,
        screenWidth: Int,
        screenHeight: Int,
    ): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return SUPPRESS_SHORT_SYMBOL
        val h = screenHeight.coerceAtLeast(1).toDouble()
        val normTop = bounds.top / h
        val normBottom = bounds.bottom / h

        // 1. System status bar & bottom gesture navigation bar
        if (normTop < STATUS_BAR_TOP_CUTOFF) return SUPPRESS_STATUS_BAR
        if (normBottom > GESTURE_BAR_BOTTOM_CUTOFF) return SUPPRESS_GESTURE_BAR

        val stripped = trimmed.trim(*trimDecorChars)
        if (stripped.isEmpty()) return SUPPRESS_SHORT_SYMBOL
        val lower = stripped.lowercase()

        // 2. Bottom navigation tab bar short labels
        if (normTop > BOTTOM_TAB_TOP_CUTOFF && stripped.length <= 5) {
            return SUPPRESS_BOTTOM_NAV
        }

        // 3. Single non-alphanumeric symbol
        if (stripped.length == 1 && !stripped[0].isLetterOrDigit()) {
            return SUPPRESS_SHORT_SYMBOL
        }

        // 4. Exact UI chrome vocabulary & pure telemetry/timestamps/counters
        if (lower in exactUiChrome) return SUPPRESS_UI_CHROME
        if (purePercentOrSpeedRegex.matches(stripped)) return SUPPRESS_UI_CHROME
        if (clockOrDateNoiseRegex.matches(stripped)) return SUPPRESS_UI_CHROME
        if (engagementCounterRegex.matches(stripped)) return SUPPRESS_UI_CHROME
        if (inputPlaceholderOrDanmakuRegex.matches(stripped)) return SUPPRESS_UI_CHROME

        return null
    }

    fun isChromeOrEdgeNoise(
        text: String,
        bounds: PixelBounds,
        screenWidth: Int,
        screenHeight: Int,
    ): Boolean {
        return classifySuppressionReason(text, bounds, screenWidth, screenHeight) != null
    }

    fun rank(
        boxes: List<InputOcrBox>,
        screenWidth: Int,
        screenHeight: Int,
        providers: List<SearchProviderEntity> = PresetProviders.MERGED_USER_DEFAULTS,
        defaultProviderId: Long = 2L,
        maxTargets: Int = 3,
    ): RankResult {
        val t0 = System.nanoTime()
        val totalCount = boxes.size
        if (totalCount == 0 || maxTargets <= 0) {
            return RankResult(
                targets = emptyList(),
                survivingCandidateCount = 0,
                totalInputCount = totalCount,
                elapsedMicros = (System.nanoTime() - t0) / 1_000L,
                diagnostics = emptyList(),
                topToolbarBandSurvivorCount = 0,
            )
        }

        val safeW = screenWidth.coerceAtLeast(1)
        val safeH = screenHeight.coerceAtLeast(1)
        val safeWD = safeW.toDouble()
        val safeHD = safeH.toDouble()

        val suppressionReasons = arrayOfNulls<String>(totalCount)
        val survivorPositions = IntArray(totalCount)
        val allHeights = IntArray(totalCount)
        var survivorCount = 0
        var topBandSurvivors = 0

        for (i in 0 until totalCount) {
            val box = boxes[i]
            allHeights[i] = box.bounds.height.coerceAtLeast(1)
            val reason = classifySuppressionReason(box.text, box.bounds, safeW, safeH)
            suppressionReasons[i] = reason
            if (reason == null) {
                survivorPositions[survivorCount++] = i
                if (box.bounds.top / safeHD < TOP_TOOLBAR_BAND_CUTOFF) {
                    topBandSurvivors++
                }
            }
        }

        if (survivorCount == 0) {
            val suppressedDiagnostics = ArrayList<BoxDiagnostic>(totalCount)
            for (i in 0 until totalCount) {
                val box = boxes[i]
                suppressedDiagnostics.add(
                    BoxDiagnostic(
                        boxIndex = box.index,
                        bounds = box.bounds,
                        normalizedBox = box.bounds.toNormalized(safeW, safeH),
                        isSuppressed = true,
                        suppressionReason = suppressionReasons[i],
                        typographyScore = 0.0,
                        spatialGaussianWeight = 0.0,
                        semanticEntityBonus = 0.0,
                        scriptBonus = 0.0,
                        totalScore = 0.0,
                        assignedRank = null,
                    )
                )
            }
            return RankResult(
                targets = emptyList(),
                survivingCandidateCount = 0,
                totalInputCount = totalCount,
                elapsedMicros = (System.nanoTime() - t0) / 1_000L,
                diagnostics = suppressedDiagnostics,
                topToolbarBandSurvivorCount = 0,
            )
        }

        // Compute screen median OCR box height for scale-invariant relative font salience
        allHeights.sort()
        val medianHeight = allHeights[totalCount / 2].toDouble().coerceAtLeast(18.0)

        val scored = ArrayList<ScoredCandidate>(survivorCount)
        val scoredByInputPos = arrayOfNulls<ScoredCandidate>(totalCount)

        for (sIdx in 0 until survivorCount) {
            val inputPos = survivorPositions[sIdx]
            val cand = boxes[inputPos]
            val txt = cand.text.trim()
            val relHeight = (cand.bounds.height.toDouble() / medianHeight).coerceIn(0.45, 2.75)
            val relWidth = (cand.bounds.width.toDouble() / safeWD).coerceIn(0.06, 0.92)
            val fontSalience = (relHeight - 0.72).coerceAtLeast(0.0) * 2.15 + relWidth * 0.32

            val cx = cand.bounds.centerX / safeWD
            val cy = cand.bounds.centerY / safeHD
            val dy = (cy - 0.41) / 0.24
            val dx = (cx - 0.50) / 0.40
            val centerSalience = 1.65 * exp(-0.5 * (dy * dy + 0.30 * dx * dx))

            val bandPenalty = when {
                cy < 0.105 -> -1.85
                cy > 0.84 -> -1.95
                else -> 0.0
            }
            val boilerplatePenalty = if (adOrBoilerplateHintRegex.containsMatchIn(txt) || couponNoiseRegex.containsMatchIn(txt)) {
                -2.35
            } else {
                0.0
            }
            val penaltyAdj = bandPenalty + boilerplatePenalty

            val signal = analyzeSemanticAndScript(txt, relHeight)
            val totalScore = fontSalience + centerSalience + signal.totalBonus + bandPenalty + boilerplatePenalty
            val sc = ScoredCandidate(
                inputPos = inputPos,
                box = cand,
                normalizedBox = cand.bounds.toNormalized(safeW, safeH),
                typographyScore = fontSalience,
                spatialGaussianWeight = centerSalience,
                semanticEntityBonus = signal.entityBonus,
                scriptBonus = signal.scriptBonus,
                penaltyAdjustment = penaltyAdj,
                totalScore = totalScore,
                signal = signal,
            )
            scored.add(sc)
            scoredByInputPos[inputPos] = sc
        }

        scored.sortByDescending { it.totalScore }

        val assignedRanks = IntArray(totalCount)
        val topTargets = ArrayList<FocusTarget>(min(maxTargets, scored.size))
        for (sc in scored) {
            if (topTargets.size >= maxTargets) break
            // Avoid near-duplicate payloads in Top-3 chips
            if (topTargets.any { it.actionPayload.equals(sc.signal.payload, ignoreCase = true) }) {
                continue
            }
            val provider = resolveProviderForAction(
                actionKind = sc.signal.actionKind,
                providers = providers,
                defaultProviderId = defaultProviderId,
            )
            val assignedRank = topTargets.size + 1
            assignedRanks[sc.inputPos] = assignedRank
            topTargets.add(
                FocusTarget(
                    rank = assignedRank,
                    boxIndex = sc.box.index,
                    rawText = sc.box.text.trim(),
                    actionPayload = sc.signal.payload,
                    bounds = sc.box.bounds,
                    normalizedBox = sc.normalizedBox,
                    score = sc.totalScore,
                    actionKind = sc.signal.actionKind,
                    actionChipLabel = sc.signal.chipLabel,
                    matchedProvider = provider,
                )
            )
        }

        val diagnostics = ArrayList<BoxDiagnostic>(totalCount)
        for (i in 0 until totalCount) {
            val reason = suppressionReasons[i]
            if (reason != null) {
                val box = boxes[i]
                diagnostics.add(
                    BoxDiagnostic(
                        boxIndex = box.index,
                        bounds = box.bounds,
                        normalizedBox = box.bounds.toNormalized(safeW, safeH),
                        isSuppressed = true,
                        suppressionReason = reason,
                        typographyScore = 0.0,
                        spatialGaussianWeight = 0.0,
                        semanticEntityBonus = 0.0,
                        scriptBonus = 0.0,
                        totalScore = 0.0,
                        assignedRank = null,
                    )
                )
            } else {
                val sc = scoredByInputPos[i]!!
                val r = assignedRanks[i]
                diagnostics.add(
                    BoxDiagnostic(
                        boxIndex = sc.box.index,
                        bounds = sc.box.bounds,
                        normalizedBox = sc.normalizedBox,
                        isSuppressed = false,
                        suppressionReason = null,
                        typographyScore = sc.typographyScore,
                        spatialGaussianWeight = sc.spatialGaussianWeight,
                        semanticEntityBonus = sc.semanticEntityBonus,
                        scriptBonus = sc.scriptBonus,
                        totalScore = sc.totalScore,
                        assignedRank = if (r > 0) r else null,
                        penaltyAdjustment = sc.penaltyAdjustment,
                        actionChipLabel = sc.signal.chipLabel,
                    )
                )
            }
        }

        val elapsedMicros = (System.nanoTime() - t0) / 1_000L
        return RankResult(
            targets = topTargets,
            survivingCandidateCount = survivorCount,
            totalInputCount = totalCount,
            elapsedMicros = elapsedMicros,
            diagnostics = diagnostics,
            topToolbarBandSurvivorCount = topBandSurvivors,
        )
    }

    fun resolveProviderForAction(
        actionKind: FocusActionKind,
        providers: List<SearchProviderEntity>,
        defaultProviderId: Long = 2L,
    ): SearchProviderEntity? {
        if (actionKind == FocusActionKind.COPY) return null
        val list = providers.ifEmpty { PresetProviders.MERGED_USER_DEFAULTS }

        fun hasTag(p: SearchProviderEntity, tag: String): Boolean {
            if (p.tags.isEmpty()) return false
            return p.tags.split(tagSplitRegex).any { it.equals(tag, ignoreCase = true) }
        }

        return when (actionKind) {
            FocusActionKind.COPY -> null
            FocusActionKind.TAOBAO -> {
                list.firstOrNull {
                    hasTag(it, "tb") ||
                        it.url.startsWith("taobao://", ignoreCase = true) ||
                        it.url.contains("taobao.com", ignoreCase = true) ||
                        it.name.contains("淘宝")
                } ?: list.firstOrNull { hasTag(it, "jd") || it.name.contains("京东") }
                    ?: resolveWebProvider(list, defaultProviderId)
            }
            FocusActionKind.BILIBILI -> {
                list.firstOrNull {
                    hasTag(it, "bl") ||
                        hasTag(it, "bili") ||
                        it.url.startsWith("bilibili://", ignoreCase = true) ||
                        it.url.contains("bilibili.com", ignoreCase = true) ||
                        it.name.contains("哔哩")
                } ?: resolveWebProvider(list, defaultProviderId)
            }
            FocusActionKind.JP_DICT -> {
                list.firstOrNull {
                    hasTag(it, "ご") ||
                        it.url.contains("goo.ne.jp", ignoreCase = true) ||
                        it.name.contains("日语")
                } ?: list.firstOrNull {
                    hasTag(it, "wb") ||
                        it.url.contains("weblio.jp", ignoreCase = true) ||
                        it.name.contains("中日")
                } ?: resolveWebProvider(list, defaultProviderId)
            }
            FocusActionKind.KR_DICT -> {
                list.firstOrNull {
                    hasTag(it, "ㅈ") ||
                        hasTag(it, "ㄱ") ||
                        it.url.contains("dict.naver.com", ignoreCase = true) ||
                        it.name.contains("韩")
                } ?: resolveWebProvider(list, defaultProviderId)
            }
            FocusActionKind.RU_DICT -> {
                list.firstOrNull {
                    hasTag(it, "б") ||
                        it.url.contains("bkrs.info", ignoreCase = true) ||
                        it.name.contains("俄")
                } ?: resolveWebProvider(list, defaultProviderId)
            }
            FocusActionKind.EN_DICT -> {
                list.firstOrNull {
                    hasTag(it, "co") ||
                        it.url.contains("collinsdictionary", ignoreCase = true) ||
                        it.name.contains("Collins", ignoreCase = true)
                } ?: list.firstOrNull {
                    hasTag(it, "ca") ||
                        hasTag(it, "ic") ||
                        it.url.contains("cambridge.org", ignoreCase = true) ||
                        it.url.contains("iciba.com", ignoreCase = true) ||
                        it.name.contains("英语") ||
                        it.name.contains("词霸")
                } ?: resolveWebProvider(list, defaultProviderId)
            }
            FocusActionKind.WEB_SEARCH -> resolveWebProvider(list, defaultProviderId)
        }
    }

    private fun resolveWebProvider(
        list: List<SearchProviderEntity>,
        defaultProviderId: Long,
    ): SearchProviderEntity {
        val preferred = list.firstOrNull { it.id == defaultProviderId }
        if (preferred != null && (
                preferred.type == SearchProviderEntity.TYPE_GOOGLE ||
                    preferred.type == SearchProviderEntity.TYPE_BING ||
                    preferred.type == SearchProviderEntity.TYPE_BAIDU ||
                    preferred.url.startsWith("https://", ignoreCase = true)
                )
        ) {
            return preferred
        }
        return list.firstOrNull { it.type == SearchProviderEntity.TYPE_GOOGLE }
            ?: list.firstOrNull { it.type == SearchProviderEntity.TYPE_BING }
            ?: list.firstOrNull { it.type == SearchProviderEntity.TYPE_BAIDU }
            ?: list.first()
    }

    private fun analyzeSemanticAndScript(text: String, relHeight: Double): SemanticSignal {
        var hasDigit = false
        var hasAsciiUpper = false
        var hasAsciiAlpha = false
        var hasDot = false
        var hasYen = false
        var kanaCount = 0
        var hangulCount = 0
        var cyrillicCount = 0
        var latinCount = 0
        var hanCount = 0

        for (i in 0 until text.length) {
            val ch = text[i]
            val code = ch.code
            when {
                code in 0x30..0x39 -> hasDigit = true
                code in 0x41..0x5A -> {
                    hasAsciiUpper = true
                    hasAsciiAlpha = true
                    latinCount++
                }
                code in 0x61..0x7A -> {
                    hasAsciiAlpha = true
                    latinCount++
                }
                ch == '.' -> hasDot = true
                ch == '¥' || ch == '￥' -> hasYen = true
                code in 0x3040..0x309F || code in 0x30A0..0x30FF || code in 0x31F0..0x31FF -> kanaCount++
                code in 0xAC00..0xD7AF || code in 0x3130..0x318F -> hangulCount++
                code in 0x0400..0x04FF -> cyrillicCount++
                code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF -> hanCount++
            }
        }

        // 1. Parcel pickup code (highest immediate copy utility)
        if (hasDigit) {
            if (text.contains("取件") || text.contains("提货") || text.contains("取餐")) {
                pickupKeywordCodeRegex.find(text)?.groupValues?.getOrNull(1)?.let { code ->
                    return SemanticSignal(3.85, 0.0, FocusActionKind.COPY, "复制取件码", code)
                }
            }
            if (text.contains('-') && (text.contains("取件") || text.contains("驿站") || text.contains("快递柜"))) {
                pickupCodeHyphenRegex.find(text)?.groupValues?.getOrNull(1)?.let { code ->
                    return SemanticSignal(3.85, 0.0, FocusActionKind.COPY, "复制取件码", code)
                }
            }
        }

        // 2. Express tracking waybill
        if (hasDigit) {
            if (hasAsciiUpper) {
                expressWaybillRegex.find(text)?.groupValues?.getOrNull(1)?.let { waybill ->
                    return SemanticSignal(3.55, 0.0, FocusActionKind.COPY, "复制单号", waybill)
                }
            }
            if (hanCount >= 2 && text.length >= 14) {
                numericWaybillWithCourierRegex.find(text)?.groupValues?.getOrNull(1)?.let { waybill ->
                    return SemanticSignal(3.40, 0.0, FocusActionKind.COPY, "复制单号", waybill)
                }
            }
        }

        // 3. Bilibili BV code or creator video title
        if (hasDigit && hasAsciiUpper && text.contains("BV1") && bilibiliBvRegex.containsMatchIn(text)) {
            val cleanQuery = text.replace('【', ' ').replace('】', ' ').replace(whitespaceCollapseRegex, " ").trim()
            return SemanticSignal(3.60, 0.0, FocusActionKind.BILIBILI, "B站搜索", cleanQuery)
        }

        // 4. Runtime exception / HTTP error dialog headline
        if (hasAsciiAlpha) {
            if ((text.contains("Exception") || text.contains("Error") || text.contains("Fault") ||
                    text.contains("HTTP ") || text.contains("Errno")) &&
                exceptionOrHttpErrorRegex.containsMatchIn(text)
            ) {
                return SemanticSignal(3.60, 0.0, FocusActionKind.WEB_SEARCH, "网页排错", text)
            }
            if (text.startsWith("at ") && hasDot && stackFramePrefixRegex.matches(text)) {
                return SemanticSignal(1.15, 0.0, FocusActionKind.WEB_SEARCH, "搜堆栈帧", text)
            }
        }

        // 5. E-commerce product title + price (excluding pure coupon banners)
        if (hasYen && hasDigit && priceTagRegex.containsMatchIn(text) && !couponNoiseRegex.containsMatchIn(text)) {
            val hasModelOrProduct = (hasAsciiAlpha && modelTokenRegex.containsMatchIn(text)) || text.length >= 10
            if (hasModelOrProduct) {
                val cleanProduct = text.replace(priceStripTailRegex, "").trim().ifEmpty { text }
                return SemanticSignal(3.50, 0.0, FocusActionKind.TAOBAO, "淘宝比价", cleanProduct)
            }
        }

        // 6. Flight number itinerary
        if (hasDigit && hasAsciiUpper) {
            flightNumberRegex.find(text)?.groupValues?.getOrNull(1)?.let { flightNo ->
                return SemanticSignal(3.45, 0.0, FocusActionKind.WEB_SEARCH, "查航班动态", flightNo)
            }
        }

        // 7. Physical street address (fast O(L) char gate skips heavy regex on 98% of lines)
        if (hanCount >= 6 &&
            (text.contains('区') || text.contains('县') || text.contains('市')) &&
            (text.contains('路') || text.contains('街') || text.contains('道') || text.contains('巷'))
        ) {
            cnStreetAddressRegex.find(text)?.groupValues?.getOrNull(1)?.let { addr ->
                return SemanticSignal(3.55, 0.0, FocusActionKind.COPY, "复制地址", addr)
            }
        }

        // 8. LAN/Server IPv4:port or URLs
        if (hasDot && hasDigit) {
            ipv4PortRegex.find(text)?.groupValues?.getOrNull(1)?.let { ipPort ->
                return SemanticSignal(3.55, 0.0, FocusActionKind.COPY, "复制地址", ipPort)
            }
        }
        if (hasDot || text.contains("://")) {
            val detectedEntities = WordSegmenter.detectEntities(text)
            detectedEntities.firstOrNull {
                it.kind == WordSegmenter.EntityKind.URL || it.kind == WordSegmenter.EntityKind.DEEP_LINK
            }?.let { urlEnt ->
                return SemanticSignal(2.35, 0.0, FocusActionKind.COPY, "复制链接", urlEnt.text)
            }
        }

        // 9. PNR or booking confirmation number
        if (hasAsciiUpper && text.contains("PNR")) {
            pnrCodeRegex.find(text)?.groupValues?.getOrNull(1)?.let { pnr ->
                return SemanticSignal(2.40, 0.0, FocusActionKind.COPY, "复制确认号", pnr)
            }
        }
        if (hasDigit && (text.contains("单号") || text.contains("确认号"))) {
            orderConfirmRegex.find(text)?.groupValues?.getOrNull(1)?.let { orderId ->
                return SemanticSignal(2.30, 0.0, FocusActionKind.COPY, "复制单号", orderId)
            }
        }

        // 10. Multilingual script profiling (counts already computed in single pass above!)
        if (kanaCount >= 2) {
            return SemanticSignal(0.0, 3.40, FocusActionKind.JP_DICT, "查日语词典", text)
        }
        if (hangulCount >= 2) {
            return SemanticSignal(0.0, 3.40, FocusActionKind.KR_DICT, "查韩语词典", text)
        }
        if (cyrillicCount >= 3) {
            return SemanticSignal(0.0, 3.40, FocusActionKind.RU_DICT, "查俄语词典", text)
        }

        if (hanCount == 0 && hasAsciiAlpha) {
            if (singleEnglishWordRegex.matches(text)) {
                val isAllCapsShort = text.length <= 5 && text.all { !it.isLowerCase() }
                if (!isAllCapsShort && (relHeight >= 1.15 || text.length >= 6)) {
                    return SemanticSignal(0.0, 3.50, FocusActionKind.EN_DICT, "查英语词典", text)
                }
            }
            if (latinCount >= 10) {
                return SemanticSignal(0.0, 2.05, FocusActionKind.EN_DICT, "查英语释义", text)
            }
        }

        // Default general text block
        val genericBonus = if (text.length in 6..38) 0.45 else 0.15
        return SemanticSignal(genericBonus, 0.0, FocusActionKind.WEB_SEARCH, "搜索文本", text)
    }
}
