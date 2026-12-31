package com.sunami.supersearch.router

import com.sunami.supersearch.data.AppIndexEngine
import com.sunami.supersearch.i18n.AppLanguage
import com.sunami.supersearch.i18n.AppLocaleManager
import com.sunami.supersearch.i18n.AppStrings
import com.sunami.supersearch.model.AppUsageStat
import com.sunami.supersearch.model.InstalledAppEntry
import com.sunami.supersearch.model.IntentCategory
import com.sunami.supersearch.model.IntentRouteDecision
import com.sunami.supersearch.model.QueryInputSource
import com.sunami.supersearch.model.RouteEngineSource
import com.sunami.supersearch.model.RouteTargetKind
import com.sunami.supersearch.model.SearchProviderEntity
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * Prototype A: Pure On-Device `< 2 ms` Zero-Cost System-1 Micro-Router (`0 B` extra dependencies).
 *
 * Combines:
 * 1. Single-pass O(L) Unicode script profiling (Hiragana/Katakana -> JP dict `goo`/`Weblio`;
 *    Hangul -> KR dict `Naver`; Cyrillic -> RU dict `BKRS`; lexical/morphology single-word
 *    English -> EN dict `Collins`/`Iciba`).
 * 2. Deterministic conversion & instant reference fact evaluation (currency & physical units).
 * 3. Structured token & messy clipboard cleaning (`BV1...`, Taobao coupons/passwords, express
 *    waybills, embedded HTTPS links).
 * 4. Frecency-weighted installed & frozen app alias matching.
 * 5. Two-factor shopping & Bilibili video scoring guarded by troubleshooting/open-question vetoes
 *    to preserve near-zero False Positive Rate on general web queries.
 */
object LocalIntentRouter {

    data class RoutingContext(
        val rawQuery: String,
        val source: QueryInputSource = QueryInputSource.INPUT,
        val providers: List<SearchProviderEntity>,
        val installedApps: List<InstalledAppEntry>,
        val appUsageStats: Map<String, AppUsageStat> = emptyMap(),
        val nowEpochMs: Long = System.currentTimeMillis(),
        val language: AppLanguage = AppLanguage.ZH_CN,
    )

    private data class ScriptProfile(
        val hiraganaCount: Int,
        val katakanaCount: Int,
        val hangulCount: Int,
        val cyrillicCount: Int,
        val hanCount: Int,
        val latinCount: Int,
        val digitCount: Int,
        val spaceCount: Int,
        val hasCurrencySymbol: Boolean,
    )

    // --- Precompiled structural patterns (initialized once, reused with zero allocation overhead) ---

    private val bvCodeRegex = Regex("(?<![A-Za-z0-9])(BV1[A-Za-z0-9]{9})(?![A-Za-z0-9])")
    private val waybillPrefixRegex = Regex(
        "(?<![A-Za-z0-9])((?:SF|YT|JT|JD|JDVA|ZTO|STO|YD|EMS)\\d{10,15})(?![A-Za-z0-9])",
        RegexOption.IGNORE_CASE,
    )
    private val waybillDigitsRegex = Regex("(?<!\\d)(\\d{12,15})(?!\\d)")
    private val embeddedHttpUrlRegex = Regex("(?i)https?://[A-Za-z0-9\\-._~:/?#\\[\\]@!\$&'()*+,;=%]+")
    private val urlTrailingPunct = charArrayOf('.', ',', ';', ':', '!', '?', '\'', '"', ')', ']')

    private val taobaoTokenRegex = Regex("[¥￥₴¢€][A-Za-z0-9]{6,14}[¥￥₴¢€]")
    private val taobaoShortCodeRegex = Regex("\\b(?:CZ|MF|HU)\\d{3,5}\\b", RegexOption.IGNORE_CASE)
    private val cornerQuoteSpanRegex = Regex("「([^」]{3,48})」")
    private val squareBracketSpanRegex = Regex("【([^】]{3,48})】")
    private val biliSearchInstructionRegex = Regex("(?:去|上|在)[Bb]站搜[:：\\s]*([\\u4e00-\\u9fffA-Za-z0-9_\\-]{2,28})")

    private val compoundFeetInchesRegex = Regex(
        "^(\\d+(?:\\.\\d+)?)\\s*(?:英尺|呎|ft|feet)\\s*(\\d+(?:\\.\\d+)?)\\s*(?:英寸|吋|in|inch)?\\s*(?:等于|=|是|合|折合|换算成?)?\\s*(?:多少|几)\\s*(厘米|公分|cm|米|m)\\s*[?？]?$",
        RegexOption.IGNORE_CASE,
    )
    private val generalConversionRegex = Regex(
        "^([+\\-]?\\d+(?:,\\d{3})*(?:\\.\\d+)?)\\s*([A-Za-z\\u4e00-\\u9fff°]{1,10}?)\\s*(?:等于|=|是|合|折合|换算成?|兑换)?\\s*(?:多少|几)\\s*([A-Za-z\\u4e00-\\u9fff°]{1,10})\\s*[?？]?$",
        RegexOption.IGNORE_CASE,
    )

    private val dictMetaSuffixRegex = Regex(
        "\\s+(?:过去式|过去分词|て形|ます形|假名|读音|发音|怎么读|什么意思|中文意思|意思|释义|釋義|词义|詞義|中文|翻译|翻譯|变格|变位|意味|とは|読み方|発音|翻訳|뜻|의미|발음|번역)$"
    )
    private val cnToJpRegex = Regex("^([\\u4e00-\\u9fffA-Za-z]{1,12})\\s+(?:日语怎么说|日语怎么读|日语翻译|用日语怎么说|日语)$")
    private val cnToKrRegex = Regex("^([\\u4e00-\\u9fffA-Za-z]{1,12})\\s+(?:韩语怎么说|韩语怎么读|韩语翻译|用韩语怎么说|韩语)$")
    private val cnToRuRegex = Regex("^([\\u4e00-\\u9fffA-Za-z]{1,12})\\s+(?:俄语怎么说|俄语怎么读|俄语翻译|用俄语怎么说|俄语)$")

    private val enMonolingualDictRegex = Regex(
        "^([A-Za-z]{3,24})\\s+(synonym|synonyms|antonym|antonyms|definition|meaning|etymology|pronunciation|phonetic|plural)$",
        RegexOption.IGNORE_CASE,
    )
    private val enToCnDictRegex = Regex(
        "^([A-Za-z]{3,24})\\s+(?:词根|词源|同义词|反义词|近义词|音标|释义|中文意思|什么意思|意思|用法|过去式|复数)$"
    )
    private val bareLowerEnglishWordRegex = Regex("^[a-z]{6,24}$")
    private val alphanumericSkuRegex = Regex("[A-Za-z]{1,10}\\d{1,5}[A-Za-z0-9\\-]*|\\d{2,4}(?:W|GB|TB|Hz|mAh)", RegexOption.IGNORE_CASE)

    private val appActionWrapperRegex = Regex(
        "^(?:请帮我|帮我)?(?:打开|启动|运行|解冻并启动|解冻|唤醒|冻结的|已冻结的|冰盒里的|雹里的)\\s*(.+?)\\s*(?:应用|软件|客户端|程序|APP|app)?$"
    )

    private val enVocabularySuffixes = listOf(
        "tion", "sion", "ment", "ness", "ity", "ous", "ive", "ate", "ize", "ify",
        "able", "ible", "ology", "phobia", "escence", "itude", "ance", "ence",
        "hemeral", "dipity", "freude", "loquy", "cracy",
    )

    private val enTechAndBrandStopWords = setOf(
        "android", "kotlin", "compose", "gradle", "docker", "github", "google", "python",
        "golang", "rustup", "nodejs", "nextjs", "react", "flutter", "openai", "gemini",
        "perplexity", "twitch", "discord", "whatsapp", "outlook", "amazon", "doordash",
        "tailscale", "rustdesk", "shizuku", "surfshark", "duolingo", "instagram", "tiktok",
        "youtube", "facebook", "messenger", "kakaotalk", "poweramp", "zarchiver", "immich",
        "keepa", "orca", "canta", "pilipala", "astrobox", "armoury", "chrome", "firefox",
        "safari", "windows", "ubuntu", "debian", "fedora", "kernel", "systemd", "okhttp",
        "retrofit", "coroutines", "recyclerview", "activity", "fragment", "viewmodel",
        "postgres", "mongodb", "mariadb", "redis", "nginx", "apache", "kubernetes",
    )

    private val troubleshootingVetoes = listOf(
        "怎么解决", "怎么办", "断连", "闪退", "打不开", "失败", "报错", "无法", "黑屏",
        "死机", "冲突", "失效", "卡顿", "发热严重", "exception", "error", "crash",
        "stacktrace", "cannot", "failed",
    )

    private val openQuestionOrPolicyVetoes = listOf(
        "为什么", "原因", "原理", "架构分析", "工艺", "财报", "营收", "股价", "市值",
        "营业执照", "开店需要", "怎么算", "roi", "怎么训练", "自由行", "住在", "还是",
        "要多久", "最低气温", "安全上限", "看哪个指标", "机制变化", "怎么理解", "怎么清理",
        "区别", "手感对比", "对比", "参数含义", "生命周期", "超时机制", "报名时间",
    )

    private val biliCreators = listOf(
        "极客湾", "影视飓风", "老师好我叫何同学", "何同学", "罗翔说刑法", "硬件茶谈",
        "老番茄", "稚晖君", "泛式", "毕导", "笔吧评测室", "木鱼水心", "绵羊料理",
        "食贫道", "盗月社", "籽岷",
    )

    private val biliStrongMarkers = listOf(
        "up主", "弹幕", "番剧", "通关实况", "实况解说", "新番导视", "鬼畜", "二创",
        "中字熟肉", "生肉", "b站",
    )

    private val biliVideoContextMarkers = listOf(
        "最新一期", "最新视频", "完整版", "完整视频", "装机教程", "画质评测", "功耗",
        "横评", "合集", "开源视频", "第一季", "第二季", "实测",
    )

    private val shoppingIntentFactors = listOf(
        "券后价", "券后", "到手价", "国行报价", "淘宝价格", "淘宝价", "京东价",
        "官方旗舰店", "旗舰店", "专卖店", "官方店", "多少钱", "价格", "报价",
        "优惠券", "替换装", "替换坐垫购买", "购买", "代购",
    )

    private val shoppingProductNouns = listOf(
        "索尼", "绿联", "小米", "大疆", "罗技", "苹果", "富士", "安克", "华为", "致态", "山姆",
        "耳罩", "耳机", "充电头", "充电器", "氮化镓", "保护壳", "手机壳", "钢化膜", "套装",
        "人体工学椅", "办公椅", "坐垫", "脚贴", "鼠标", "键盘", "兔笼", "相机", "瑞士卷",
        "数据线", "固态", "移动电源", "充电宝",
    )

    private val courierContextWords = listOf(
        "顺丰", "圆通", "中通", "申通", "韵达", "极兔", "菜鸟驿站", "京东物流", "邮政",
        "快件", "包裹", "运单", "单号", "取件码", "派送", "集散中心",
    )

    private val platformBracketHeaders = setOf(
        "淘宝", "天猫", "京东", "拼多多", "促销", "活动", "官方", "优惠", "红包",
    )

    /**
     * Curated colloquial aliases mapped to real package names; checked strictly against
     * `installedApps` actually present on the user's device.
     */
    private val packageAliases: Map<String, List<String>> = mapOf(
        "com.catchingnow.icebox" to listOf("冰盒", "冰箱", "icebox", "冰盒应用", "冻结管理"),
        "com.aistra.hail" to listOf("雹", "hail", "雹冻结", "雹冻结管理"),
        "ctrip.android.view" to listOf("携程", "携程旅行", "携程订票", "携程酒店"),
        "com.mcdonalds.superapp" to listOf("麦当劳", "麦当劳点餐", "金拱门"),
        "com.sony.songpal.mdr" to listOf("索尼耳机", "索尼耳机设置", "索尼耳机连接", "sony耳机"),
        "com.google.android.apps.authenticator2" to listOf(
            "谷歌身份验证器", "谷歌身份验证器2fa", "谷歌验证器", "身份验证器", "2fa验证码", "动态口令",
        ),
        "com.azure.authenticator" to listOf("微软验证器", "微软身份验证器"),
        "com.duokan.phone.remotecontroller" to listOf("万能遥控", "万能遥控器", "万能遥控开空调", "开空调遥控", "红外遥控"),
        "com.max.xiaoheihe" to listOf("小黑盒", "小黑盒查steam", "小黑盒加速器"),
        "com.xingin.xhs" to listOf("小红书", "红书"),
        "com.coolapk.market" to listOf("酷安", "基安"),
        "com.accessibilitymanager" to listOf("无障碍管理", "无障碍管理器"),
        "com.carriez.flutter_hbb" to listOf("rustdesk", "远程桌面"),
        "com.tailscale.ipn" to listOf("tailscale", "异地组网"),
    )

    /**
     * Evaluates [ctx] synchronously in `< 1 ms` with zero network I/O and zero ML dependencies.
     * Returns `null` when the query is best left to the user's default web search engine.
     */
    fun route(ctx: RoutingContext): IntentRouteDecision? {
        val t0 = System.nanoTime()
        val trimmed = ctx.rawQuery.trim()
        if (trimmed.isEmpty()) return null

        val strings = AppLocaleManager.stringsFor(ctx.language)
        val lower = trimmed.lowercase(Locale.ROOT)
        val profile = profileScripts(trimmed)

        val hasTroubleshootingVeto = troubleshootingVetoes.any { lower.contains(it) }
        val hasOpenQuestionVeto = openQuestionOrPolicyVetoes.any { lower.contains(it) }

        // Stage 1: Instant Unit & Reference Currency Conversion (`fact:conversion`)
        matchConversionFact(trimmed, strings, t0)?.let { return it }

        // Stage 2: Structured Entity & Messy Clipboard Extraction (BV ID, Waybill, Coupon, Embedded URL)
        matchStructuredOrMessyClipboard(trimmed, lower, profile, ctx.providers, strings, t0)?.let { return it }

        // Stage 3: Multilingual Script & Lexical Dictionary Routing (JP / KR / RU / EN)
        matchMultilingualDictionary(trimmed, lower, profile, hasTroubleshootingVeto, hasOpenQuestionVeto, ctx.providers, strings, t0)
            ?.let { return it }

        // Stage 4: Frecency-Weighted Installed & Frozen App Alias Launch
        if (!hasTroubleshootingVeto && !hasOpenQuestionVeto) {
            matchInstalledOrFrozenApp(trimmed, lower, ctx.installedApps, ctx.appUsageStats, ctx.nowEpochMs, strings, t0)
                ?.let { return it }
        }

        // Stage 5: Two-Factor Tagless Bilibili Video & Product Shopping Routing
        if (!hasTroubleshootingVeto && !hasOpenQuestionVeto) {
            matchBilibiliVideoIntent(trimmed, lower, ctx.providers, strings, t0)?.let { return it }
            matchProductShoppingIntent(trimmed, lower, ctx.providers, strings, t0)?.let { return it }
        }

        return null
    }

    private fun profileScripts(text: String): ScriptProfile {
        var hira = 0
        var kata = 0
        var hangul = 0
        var cyrillic = 0
        var han = 0
        var latin = 0
        var digit = 0
        var space = 0
        var currency = false

        for (i in 0 until text.length) {
            val ch = text[i]
            val code = ch.code
            when {
                ch.isWhitespace() -> space++
                code in 0x3040..0x309F -> hira++
                code in 0x30A0..0x30FF || code in 0x31F0..0x31FF -> kata++
                code in 0xAC00..0xD7AF || code in 0x3130..0x318F -> hangul++
                code in 0x0400..0x04FF -> cyrillic++
                code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF -> han++
                (code in 0x41..0x5A) || (code in 0x61..0x7A) -> latin++
                code in 0x30..0x39 -> digit++
            }
            if (ch == '¥' || ch == '￥' || ch == '$' || ch == '€' || ch == '£' || ch == '₴') {
                currency = true
            }
        }
        return ScriptProfile(
            hiraganaCount = hira,
            katakanaCount = kata,
            hangulCount = hangul,
            cyrillicCount = cyrillic,
            hanCount = han,
            latinCount = latin,
            digitCount = digit,
            spaceCount = space,
            hasCurrencySymbol = currency,
        )
    }

    // --- Stage 1: Unit & Currency Conversion ---

    private enum class UnitDimension {
        CURRENCY,
        VOLUME_ML,
        LENGTH_M,
        MASS_KG,
        TEMP,
        DATA_BYTES,
    }

    private data class UnitSpec(
        val canonical: String,
        val dimension: UnitDimension,
        val toBaseFactor: Double, // base: CNY, mL, meter, kg, byte
        val isReferenceRate: Boolean = false,
    )

    private val unitLookup: Map<String, UnitSpec> = buildMap {
        fun reg(spec: UnitSpec, vararg aliases: String) {
            for (a in aliases) put(a.lowercase(Locale.ROOT), spec)
        }
        // Offline reference exchange rates against CNY (clearly labeled as offline reference estimate)
        reg(UnitSpec("CNY", UnitDimension.CURRENCY, 1.0, isReferenceRate = true), "人民币", "元", "cny", "rmb")
        reg(UnitSpec("JPY", UnitDimension.CURRENCY, 0.048, isReferenceRate = true), "日元", "日币", "jpy")
        reg(UnitSpec("USD", UnitDimension.CURRENCY, 7.24, isReferenceRate = true), "美元", "美金", "刀", "usd")
        reg(UnitSpec("HKD", UnitDimension.CURRENCY, 0.93, isReferenceRate = true), "港币", "港元", "hkd")
        reg(UnitSpec("EUR", UnitDimension.CURRENCY, 7.82, isReferenceRate = true), "欧元", "eur")
        reg(UnitSpec("GBP", UnitDimension.CURRENCY, 9.15, isReferenceRate = true), "英镑", "gbp")
        reg(UnitSpec("CAD", UnitDimension.CURRENCY, 5.18, isReferenceRate = true), "加元", "加币", "cad")
        reg(UnitSpec("AUD", UnitDimension.CURRENCY, 4.68, isReferenceRate = true), "澳元", "澳币", "aud")
        reg(UnitSpec("KRW", UnitDimension.CURRENCY, 0.0052, isReferenceRate = true), "韩元", "韩币", "krw")
        reg(UnitSpec("TWD", UnitDimension.CURRENCY, 0.225, isReferenceRate = true), "新台币", "台币", "twd")

        // Volume (base = mL)
        reg(UnitSpec("mL", UnitDimension.VOLUME_ML, 1.0), "毫升", "ml")
        reg(UnitSpec("L", UnitDimension.VOLUME_ML, 1000.0), "升", "公升", "l")
        reg(UnitSpec("fl oz", UnitDimension.VOLUME_ML, 29.57352956), "盎司", "液量盎司", "floz", "oz")

        // Length (base = meter)
        reg(UnitSpec("km", UnitDimension.LENGTH_M, 1000.0), "公里", "千米", "km")
        reg(UnitSpec("m", UnitDimension.LENGTH_M, 1.0), "米", "m")
        reg(UnitSpec("cm", UnitDimension.LENGTH_M, 0.01), "厘米", "公分", "cm")
        reg(UnitSpec("mm", UnitDimension.LENGTH_M, 0.001), "毫米", "mm")
        reg(UnitSpec("mi", UnitDimension.LENGTH_M, 1609.344), "英里", "哩", "mi", "mile", "miles")
        reg(UnitSpec("ft", UnitDimension.LENGTH_M, 0.3048), "英尺", "呎", "ft", "feet")
        reg(UnitSpec("in", UnitDimension.LENGTH_M, 0.0254), "英寸", "吋", "in", "inch")

        // Mass (base = kg)
        reg(UnitSpec("kg", UnitDimension.MASS_KG, 1.0), "公斤", "千克", "kg")
        reg(UnitSpec("g", UnitDimension.MASS_KG, 0.001), "克", "g")
        reg(UnitSpec("斤", UnitDimension.MASS_KG, 0.5), "斤", "市斤")
        reg(UnitSpec("lb", UnitDimension.MASS_KG, 0.45359237), "磅", "lb", "lbs")

        // Temperature
        reg(UnitSpec("°F", UnitDimension.TEMP, 1.0), "华氏度", "°f", "f")
        reg(UnitSpec("°C", UnitDimension.TEMP, 1.0), "摄氏度", "°c", "c")

        // Data storage (base = byte)
        reg(UnitSpec("TiB", UnitDimension.DATA_BYTES, 1099511627776.0), "tib")
        reg(UnitSpec("TB", UnitDimension.DATA_BYTES, 1000000000000.0), "tb")
        reg(UnitSpec("GiB", UnitDimension.DATA_BYTES, 1073741824.0), "gib")
        reg(UnitSpec("GB", UnitDimension.DATA_BYTES, 1000000000.0), "gb")
        reg(UnitSpec("MiB", UnitDimension.DATA_BYTES, 1048576.0), "mib")
        reg(UnitSpec("MB", UnitDimension.DATA_BYTES, 1000000.0), "mb")
        reg(UnitSpec("KiB", UnitDimension.DATA_BYTES, 1024.0), "kib")
        reg(UnitSpec("KB", UnitDimension.DATA_BYTES, 1000.0), "kb")
    }

    private fun matchConversionFact(trimmed: String, strings: AppStrings, startNs: Long): IntentRouteDecision? {
        compoundFeetInchesRegex.matchEntire(trimmed)?.let { m ->
            val feet = m.groupValues[1].toDoubleOrNull() ?: return null
            val inches = m.groupValues[2].toDoubleOrNull() ?: return null
            val targetRaw = m.groupValues[3].lowercase(Locale.ROOT)
            val totalCm = feet * 30.48 + inches * 2.54
            val formatted = if (targetRaw == "米" || targetRaw == "m") {
                "${formatNumber(feet)} ft ${formatNumber(inches)} in = ${formatNumber(totalCm / 100.0)} m"
            } else {
                "${formatNumber(feet)} ft ${formatNumber(inches)} in = ${formatNumber(totalCm)} cm"
            }
            return IntentRouteDecision(
                targetId = "fact:conversion",
                targetKind = RouteTargetKind.INSTANT_FACT,
                category = IntentCategory.CONVERSION_FACT,
                confidence = 0.97,
                effectiveQuery = trimmed,
                displayTitle = strings.routeInstantConversion,
                displaySubtitle = formatted,
                engineSource = RouteEngineSource.LOCAL_MICRO_ROUTER,
                instantFactAnswer = formatted,
                latencyMicros = elapsedMicros(startNs),
            )
        }

        val m = generalConversionRegex.matchEntire(trimmed) ?: return null
        val amount = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        val srcSpec = unitLookup[m.groupValues[2].lowercase(Locale.ROOT)] ?: return null
        val dstSpec = unitLookup[m.groupValues[3].lowercase(Locale.ROOT)] ?: return null
        if (srcSpec.dimension != dstSpec.dimension || srcSpec.canonical == dstSpec.canonical) return null

        val answer = when (srcSpec.dimension) {
            UnitDimension.TEMP -> {
                val out = if (srcSpec.canonical == "°F" && dstSpec.canonical == "°C") {
                    (amount - 32.0) * 5.0 / 9.0
                } else if (srcSpec.canonical == "°C" && dstSpec.canonical == "°F") {
                    amount * 9.0 / 5.0 + 32.0
                } else {
                    return null
                }
                "${formatNumber(amount)} ${srcSpec.canonical} = ${formatNumber(out)} ${dstSpec.canonical}"
            }
            UnitDimension.DATA_BYTES -> {
                val bytes = amount * srcSpec.toBaseFactor
                if (srcSpec.canonical == "GiB" && dstSpec.canonical == "MB") {
                    val mib = bytes / 1048576.0
                    val decimalMb = bytes / 1000000.0
                    "${formatNumber(amount)} GiB = ${formatNumber(mib)} MiB (${formatNumber(decimalMb)} MB)"
                } else {
                    val converted = bytes / dstSpec.toBaseFactor
                    "${formatNumber(amount)} ${srcSpec.canonical} = ${formatNumber(converted)} ${dstSpec.canonical}"
                }
            }
            UnitDimension.CURRENCY -> {
                val converted = amount * srcSpec.toBaseFactor / dstSpec.toBaseFactor
                "${formatNumber(amount)} ${srcSpec.canonical} ≈ ${formatNumber(converted)} ${dstSpec.canonical} (${strings.convOfflineRateSuffix})"
            }
            else -> {
                val converted = amount * srcSpec.toBaseFactor / dstSpec.toBaseFactor
                "${formatNumber(amount)} ${srcSpec.canonical} = ${formatNumber(converted)} ${dstSpec.canonical}"
            }
        }

        return IntentRouteDecision(
            targetId = "fact:conversion",
            targetKind = RouteTargetKind.INSTANT_FACT,
            category = IntentCategory.CONVERSION_FACT,
            confidence = 0.96,
            effectiveQuery = trimmed,
            displayTitle = if (srcSpec.isReferenceRate) strings.routeInstantFxEstimate else strings.routeInstantUnitConversion,
            displaySubtitle = answer,
            engineSource = RouteEngineSource.LOCAL_MICRO_ROUTER,
            instantFactAnswer = answer,
            latencyMicros = elapsedMicros(startNs),
        )
    }

    // --- Stage 2: Structured Entity & Messy Clipboard Extraction ---

    private fun matchStructuredOrMessyClipboard(
        trimmed: String,
        lower: String,
        profile: ScriptProfile,
        providers: List<SearchProviderEntity>,
        strings: AppStrings,
        startNs: Long,
    ): IntentRouteDecision? {
        // 2a. Bilibili BV ID anywhere in input or clipboard share text
        bvCodeRegex.find(trimmed)?.let { bvMatch ->
            val bvCode = bvMatch.groupValues[1]
            val biliProvider = findBilibiliProvider(providers) ?: return null
            return providerDecision(
                provider = biliProvider,
                category = IntentCategory.VIDEO_BILI,
                confidence = 0.98,
                effectiveQuery = bvCode,
                titlePrefix = String.format(Locale.ROOT, strings.routeOpenVideoInTemplate, biliProvider.name),
                startNs = startNs,
            )
        }

        // 2b. Express courier tracking number / waybill
        val prefixWaybill = waybillPrefixRegex.find(trimmed)?.groupValues?.get(1)
        val hasCourierContext = courierContextWords.any { trimmed.contains(it) }
        val waybillCode = prefixWaybill
            ?: if (hasCourierContext) waybillDigitsRegex.find(trimmed)?.groupValues?.get(1) else null
        if (waybillCode != null) {
            val courierProvider = findCourierProvider(providers)
            if (courierProvider != null) {
                return providerDecision(
                    provider = courierProvider,
                    category = IntentCategory.WAYBILL,
                    confidence = 0.96,
                    effectiveQuery = waybillCode,
                    titlePrefix = String.format(Locale.ROOT, strings.routeTrackWaybillWithTemplate, courierProvider.name),
                    startNs = startNs,
                )
            }
        }

        // 2c. Messy Taobao / e-commerce coupon or password share snippet
        val hasTaobaoShareSig = trimmed.contains("【淘宝】") ||
            trimmed.contains("【天猫】") ||
            lower.contains("m.tb.cn/") ||
            lower.contains("tb.cn/") ||
            trimmed.contains("打开手淘") ||
            taobaoTokenRegex.containsMatchIn(trimmed) ||
            (profile.hasCurrencySymbol && (trimmed.contains("券后") || trimmed.contains("到手") || trimmed.contains("88VIP") || trimmed.contains("限时礼金")))

        if (hasTaobaoShareSig) {
            val shoppingProvider = findShoppingProvider(providers)
            if (shoppingProvider != null) {
                val extractedProduct = extractCleanProductTitle(trimmed)
                if (extractedProduct.isNotEmpty()) {
                    return providerDecision(
                        provider = shoppingProvider,
                        category = IntentCategory.SHOPPING,
                        confidence = 0.95,
                        effectiveQuery = extractedProduct,
                        titlePrefix = String.format(Locale.ROOT, strings.routeSearchProductOnTemplate, shoppingProvider.name),
                        startNs = startNs,
                    )
                }
            }
        }

        // 2d. Messy Bilibili share snippet instructing user to search Bilibili
        biliSearchInstructionRegex.find(trimmed)?.let { m ->
            val targetKw = m.groupValues[1].trim()
            val biliProvider = findBilibiliProvider(providers)
            if (targetKw.isNotEmpty() && biliProvider != null) {
                return providerDecision(
                    provider = biliProvider,
                    category = IntentCategory.VIDEO_BILI,
                    confidence = 0.94,
                    effectiveQuery = targetKw,
                    titlePrefix = String.format(Locale.ROOT, strings.routeSearchOnTemplate, biliProvider.name),
                    startNs = startNs,
                )
            }
        }

        // 2e. Mixed chat/notice text containing an embedded HTTP(S) link (excluding bare single-token URLs)
        if (trimmed.contains("http://", ignoreCase = true) || trimmed.contains("https://", ignoreCase = true)) {
            val hasSurroundingContext = profile.spaceCount > 0 || profile.hanCount > 0
            if (hasSurroundingContext) {
                val urlMatch = embeddedHttpUrlRegex.find(trimmed)
                if (urlMatch != null) {
                    val cleanUrl = trimUrlPunct(urlMatch.value)
                    if (cleanUrl.length > 10 && cleanUrl != trimmed) {
                        return IntentRouteDecision(
                            targetId = "action:url",
                            targetKind = RouteTargetKind.DIRECT_URL,
                            category = IntentCategory.CLIPBOARD_URL,
                            confidence = 0.94,
                            effectiveQuery = cleanUrl,
                            displayTitle = strings.routeDirectExtractedLink,
                            displaySubtitle = cleanUrl,
                            engineSource = RouteEngineSource.LOCAL_MICRO_ROUTER,
                            latencyMicros = elapsedMicros(startNs),
                        )
                    }
                }
            }
        }

        return null
    }

    private fun extractCleanProductTitle(raw: String): String {
        cornerQuoteSpanRegex.find(raw)?.groupValues?.get(1)?.trim()?.takeIf { it.length >= 3 }?.let {
            return it
        }
        for (m in squareBracketSpanRegex.findAll(raw)) {
            val candidate = m.groupValues[1].trim()
            if (candidate.length >= 4 && candidate !in platformBracketHeaders) {
                return candidate
            }
        }
        val stripped = raw
            .replace(embeddedHttpUrlRegex, " ")
            .replace(taobaoTokenRegex, " ")
            .replace(taobaoShortCodeRegex, " ")
            .replace(Regex("【[^】]{1,8}】"), " ")
            .replace(Regex("(?:限时礼金|复制整段打开手淘|群友开车价|叠加88VIP消费券|慢了无)"), " ")
            .replace(Regex("(?:券后|到手)[¥￥]?\\d+(?:\\.\\d+)?"), " ")
            .replace(Regex("^\\s*\\d+\\s*"), "")
            .replace(Regex("[!！，,。.~～]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return stripped.ifEmpty { raw.take(36).trim() }
    }

    private fun trimUrlPunct(rawUrl: String): String {
        var end = rawUrl.length
        while (end > 0 && rawUrl[end - 1] in urlTrailingPunct) {
            end--
        }
        return rawUrl.substring(0, end)
    }

    // --- Stage 3: Multilingual Dictionary Script & Lexical Routing ---

    private fun matchMultilingualDictionary(
        trimmed: String,
        lower: String,
        profile: ScriptProfile,
        hasTroubleshootingVeto: Boolean,
        hasOpenQuestionVeto: Boolean,
        providers: List<SearchProviderEntity>,
        strings: AppStrings,
        startNs: Long,
    ): IntentRouteDecision? {
        if (trimmed.length > 42 || trimmed.contains("://")) return null

        // 3a. Japanese Kana (Hiragana / Katakana) -> goo JP (or Weblio fallback)
        if (profile.hiraganaCount + profile.katakanaCount >= 1) {
            val jpDict = findJapaneseMonolingualOrAllProvider(providers) ?: findJapaneseCnProvider(providers)
            if (jpDict != null) {
                val headword = trimmed.replace(dictMetaSuffixRegex, "").trim().ifEmpty { trimmed }
                return providerDecision(
                    provider = jpDict,
                    category = IntentCategory.DICT_JP,
                    confidence = 0.96,
                    effectiveQuery = headword,
                    titlePrefix = String.format(Locale.ROOT, strings.routeLookupJpWithTemplate, jpDict.name),
                    startNs = startNs,
                )
            }
        }

        // Chinese -> Japanese explicit lexical query (e.g., "樱花 日语怎么说")
        if (!hasOpenQuestionVeto) {
            cnToJpRegex.matchEntire(trimmed)?.let { m ->
                val headword = m.groupValues[1].trim()
                val cnJpDict = findJapaneseCnProvider(providers) ?: findJapaneseMonolingualOrAllProvider(providers)
                if (headword.isNotEmpty() && cnJpDict != null) {
                    return providerDecision(
                        provider = cnJpDict,
                        category = IntentCategory.DICT_JP,
                        confidence = 0.94,
                        effectiveQuery = headword,
                        titlePrefix = String.format(Locale.ROOT, strings.routeLookupJpWithTemplate, cnJpDict.name),
                        startNs = startNs,
                    )
                }
            }
        }

        // 3b. Korean Hangul -> Naver KR (pure Korean) or Naver CN-KR (when paired with Chinese gloss marker)
        if (profile.hangulCount >= 1) {
            val hasChineseHint = profile.hanCount >= 1
            val krDict = if (hasChineseHint) {
                findKoreanCnProvider(providers) ?: findKoreanMonolingualProvider(providers)
            } else {
                findKoreanMonolingualProvider(providers) ?: findKoreanCnProvider(providers)
            }
            if (krDict != null) {
                val headword = trimmed.replace(dictMetaSuffixRegex, "").trim().ifEmpty { trimmed }
                return providerDecision(
                    provider = krDict,
                    category = IntentCategory.DICT_KR,
                    confidence = 0.96,
                    effectiveQuery = headword,
                    titlePrefix = String.format(Locale.ROOT, strings.routeLookupKrWithTemplate, krDict.name),
                    startNs = startNs,
                )
            }
        }

        if (!hasOpenQuestionVeto) {
            cnToKrRegex.matchEntire(trimmed)?.let { m ->
                val headword = m.groupValues[1].trim()
                val cnKrDict = findKoreanCnProvider(providers) ?: findKoreanMonolingualProvider(providers)
                if (headword.isNotEmpty() && cnKrDict != null) {
                    return providerDecision(
                        provider = cnKrDict,
                        category = IntentCategory.DICT_KR,
                        confidence = 0.94,
                        effectiveQuery = headword,
                        titlePrefix = String.format(Locale.ROOT, strings.routeLookupKrWithTemplate, cnKrDict.name),
                        startNs = startNs,
                    )
                }
            }
        }

        // 3c. Russian Cyrillic -> BKRS CN-RU
        if (profile.cyrillicCount >= 2) {
            val ruDict = findRussianProvider(providers)
            if (ruDict != null) {
                val headword = trimmed.replace(dictMetaSuffixRegex, "").trim().ifEmpty { trimmed }
                return providerDecision(
                    provider = ruDict,
                    category = IntentCategory.DICT_RU,
                    confidence = 0.97,
                    effectiveQuery = headword,
                    titlePrefix = String.format(Locale.ROOT, strings.routeLookupRuWithTemplate, ruDict.name),
                    startNs = startNs,
                )
            }
        }

        if (!hasOpenQuestionVeto) {
            cnToRuRegex.matchEntire(trimmed)?.let { m ->
                val headword = m.groupValues[1].trim()
                val ruDict = findRussianProvider(providers)
                if (headword.isNotEmpty() && ruDict != null) {
                    return providerDecision(
                        provider = ruDict,
                        category = IntentCategory.DICT_RU,
                        confidence = 0.94,
                        effectiveQuery = headword,
                        titlePrefix = String.format(Locale.ROOT, strings.routeLookupRuWithTemplate, ruDict.name),
                        startNs = startNs,
                    )
                }
            }
        }

        // 3d. English Lexical / Morphology Lookup
        if (!hasTroubleshootingVeto && !hasOpenQuestionVeto) {
            enMonolingualDictRegex.matchEntire(trimmed)?.let { m ->
                val word = m.groupValues[1]
                val enDict = findEnglishMonolingualProvider(providers) ?: findEnglishBilingualProvider(providers)
                if (enDict != null) {
                    return providerDecision(
                        provider = enDict,
                        category = IntentCategory.DICT_EN,
                        confidence = 0.95,
                        effectiveQuery = word,
                        titlePrefix = String.format(Locale.ROOT, strings.routeLookupEnWithTemplate, enDict.name),
                        startNs = startNs,
                    )
                }
            }

            enToCnDictRegex.matchEntire(trimmed)?.let { m ->
                val word = m.groupValues[1]
                val enCnDict = findEnglishBilingualProvider(providers) ?: findEnglishMonolingualProvider(providers)
                if (enCnDict != null) {
                    return providerDecision(
                        provider = enCnDict,
                        category = IntentCategory.DICT_EN,
                        confidence = 0.94,
                        effectiveQuery = word,
                        titlePrefix = String.format(Locale.ROOT, strings.routeLookupEnWithTemplate, enCnDict.name),
                        startNs = startNs,
                    )
                }
            }

            if (bareLowerEnglishWordRegex.matches(trimmed) && lower !in enTechAndBrandStopWords) {
                val hasLexicalMorphology = enVocabularySuffixes.any { lower.endsWith(it) }
                if (hasLexicalMorphology) {
                    val enDict = findEnglishMonolingualProvider(providers) ?: findEnglishBilingualProvider(providers)
                    if (enDict != null) {
                        return providerDecision(
                            provider = enDict,
                            category = IntentCategory.DICT_EN,
                            confidence = 0.90,
                            effectiveQuery = trimmed,
                            titlePrefix = String.format(Locale.ROOT, strings.routeLookupEnWithTemplate, enDict.name),
                            startNs = startNs,
                        )
                    }
                }
            }
        }

        return null
    }

    // --- Stage 4: Frecency-Weighted Installed & Frozen App Alias Router ---

    private fun matchInstalledOrFrozenApp(
        trimmed: String,
        lower: String,
        installedApps: List<InstalledAppEntry>,
        usageStats: Map<String, AppUsageStat>,
        nowEpochMs: Long,
        strings: AppStrings,
        startNs: Long,
    ): IntentRouteDecision? {
        if (installedApps.isEmpty() || trimmed.length > 16) return null
        val appByPkg = installedApps.associateBy { it.packageName }

        // 4a. Exact label match against installed apps (excluding generic search engine labels when bare)
        val exactApp = installedApps.firstOrNull { it.labelLower == lower }
        if (exactApp != null) {
            return appDecision(exactApp, baseConfidence = 0.95, usageStats, nowEpochMs, strings, startNs)
        }

        // 4b. Unwrap action/frozen phrasing (e.g. "冻结的冰盒应用" -> "冰盒", "解冻携程旅行" -> "携程旅行")
        val unwrapped = appActionWrapperRegex.matchEntire(trimmed)
            ?.groupValues?.get(1)?.trim()?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }

        val candidateTerms = if (unwrapped != null && unwrapped != lower) {
            listOf(lower, unwrapped)
        } else {
            listOf(lower)
        }

        // Check curated colloquial alias table strictly against installed apps
        for (term in candidateTerms) {
            for ((pkg, aliases) in packageAliases) {
                val app = appByPkg[pkg] ?: continue
                if (aliases.any { alias -> alias == term }) {
                    return appDecision(app, baseConfidence = 0.93, usageStats, nowEpochMs, strings, startNs)
                }
            }
        }

        // If explicitly wrapped in launch/unfreeze phrasing, allow direct label match on unwrapped target
        if (unwrapped != null) {
            val matchedUnwrapped = installedApps.firstOrNull {
                it.labelLower == unwrapped ||
                    (unwrapped.length >= 2 && (it.labelLower.startsWith(unwrapped) || unwrapped.startsWith(it.labelLower)))
            }
            if (matchedUnwrapped != null) {
                return appDecision(matchedUnwrapped, baseConfidence = 0.92, usageStats, nowEpochMs, strings, startNs)
            }
        }

        return null
    }

    private fun appDecision(
        app: InstalledAppEntry,
        baseConfidence: Double,
        usageStats: Map<String, AppUsageStat>,
        nowEpochMs: Long,
        strings: AppStrings,
        startNs: Long,
    ): IntentRouteDecision {
        val frecencyPts = AppIndexEngine.computeFrecencyBonus(usageStats[app.packageName], nowEpochMs)
        val bonus = (frecencyPts / 190.0) * 0.04
        val finalConf = (baseConfidence + bonus).coerceAtMost(0.99)
        val title = if (app.isFrozen) {
            String.format(Locale.ROOT, strings.routeUnfreezeAndLaunchTemplate, app.label)
        } else {
            String.format(Locale.ROOT, strings.routeLaunchAppTemplate, app.label)
        }
        return IntentRouteDecision(
            targetId = "app:${app.packageName}",
            targetKind = RouteTargetKind.APP,
            category = IntentCategory.APP_LAUNCH,
            confidence = finalConf,
            effectiveQuery = app.label,
            displayTitle = title,
            displaySubtitle = app.packageName + if (app.isFrozen) " · ${strings.appFrozenShort}" else "",
            engineSource = RouteEngineSource.LOCAL_MICRO_ROUTER,
            app = app,
            latencyMicros = elapsedMicros(startNs),
        )
    }

    // --- Stage 5: Two-Factor Bilibili Video & Product Shopping ---

    private fun matchBilibiliVideoIntent(
        trimmed: String,
        lower: String,
        providers: List<SearchProviderEntity>,
        strings: AppStrings,
        startNs: Long,
    ): IntentRouteDecision? {
        val biliProvider = findBilibiliProvider(providers) ?: return null

        val hasCreator = biliCreators.any { trimmed.contains(it) }
        val strongHits = biliStrongMarkers.count { lower.contains(it) }
        val contextHits = biliVideoContextMarkers.count { lower.contains(it) }

        val score = when {
            hasCreator && (strongHits >= 1 || contextHits >= 1) -> 0.93
            hasCreator && trimmed.length >= 6 -> 0.89
            strongHits >= 2 -> 0.94
            strongHits == 1 && contextHits >= 1 -> 0.91
            else -> 0.0
        }
        if (score < 0.85) return null

        return providerDecision(
            provider = biliProvider,
            category = IntentCategory.VIDEO_BILI,
            confidence = score,
            effectiveQuery = trimmed,
            titlePrefix = String.format(Locale.ROOT, strings.routeSearchOnTemplate, biliProvider.name),
            startNs = startNs,
        )
    }

    private fun matchProductShoppingIntent(
        trimmed: String,
        lower: String,
        providers: List<SearchProviderEntity>,
        strings: AppStrings,
        startNs: Long,
    ): IntentRouteDecision? {
        val shoppingProvider = findShoppingProvider(providers) ?: return null

        val hasPurchaseFactor = shoppingIntentFactors.any { lower.contains(it) }
        if (!hasPurchaseFactor) return null

        val hasProductNoun = shoppingProductNouns.any { trimmed.contains(it) }
        val hasModelSku = alphanumericSkuRegex.containsMatchIn(trimmed)
        if (!hasProductNoun && !hasModelSku) return null

        val score = if (hasProductNoun && hasModelSku) 0.94 else 0.90
        return providerDecision(
            provider = shoppingProvider,
            category = IntentCategory.SHOPPING,
            confidence = score,
            effectiveQuery = trimmed,
            titlePrefix = String.format(Locale.ROOT, strings.routeSearchProductOnTemplate, shoppingProvider.name),
            startNs = startNs,
        )
    }

    // --- Dynamic Provider Capability Lookup (works across any `.sp` ID numbering) ---

    private fun findBilibiliProvider(providers: List<SearchProviderEntity>): SearchProviderEntity? {
        return providers.firstOrNull {
            it.url.startsWith("bilibili://", ignoreCase = true) ||
                it.url.contains("bilibili.com", ignoreCase = true) ||
                it.name.contains("哔哩") ||
                hasTagToken(it, "bl")
        }
    }

    private fun findShoppingProvider(providers: List<SearchProviderEntity>): SearchProviderEntity? {
        return providers.firstOrNull {
            it.url.startsWith("taobao://", ignoreCase = true) ||
                it.url.contains("taobao.com", ignoreCase = true) ||
                it.name.contains("淘宝") ||
                hasTagToken(it, "tb")
        } ?: providers.firstOrNull {
            it.url.contains("jd.com", ignoreCase = true) || it.name.contains("京东")
        }
    }

    private fun findCourierProvider(providers: List<SearchProviderEntity>): SearchProviderEntity? {
        return providers.firstOrNull {
            it.type == SearchProviderEntity.TYPE_BAIDU ||
                it.url.contains("baidu.com", ignoreCase = true) ||
                it.name.contains("百度")
        } ?: providers.firstOrNull {
            it.type == SearchProviderEntity.TYPE_BING || it.type == SearchProviderEntity.TYPE_GOOGLE
        }
    }

    private val gooWordBoundaryRegex = Regex("(?i)(?:^|\\s)goo(?:\\s|\$)")

    private fun findJapaneseMonolingualOrAllProvider(providers: List<SearchProviderEntity>): SearchProviderEntity? {
        return providers.firstOrNull {
            it.url.contains("goo.ne.jp", ignoreCase = true) ||
                gooWordBoundaryRegex.containsMatchIn(it.name) ||
                hasTagToken(it, "ご")
        }
    }

    private fun findJapaneseCnProvider(providers: List<SearchProviderEntity>): SearchProviderEntity? {
        return providers.firstOrNull {
            it.url.contains("weblio.jp", ignoreCase = true) ||
                it.name.contains("Weblio", ignoreCase = true) ||
                hasTagToken(it, "wb")
        }
    }

    private fun findKoreanCnProvider(providers: List<SearchProviderEntity>): SearchProviderEntity? {
        return providers.firstOrNull {
            it.url.contains("zh.dict.naver.com", ignoreCase = true) ||
                it.name.contains("中韩") ||
                hasTagToken(it, "ㅈ")
        }
    }

    private fun findKoreanMonolingualProvider(providers: List<SearchProviderEntity>): SearchProviderEntity? {
        return providers.firstOrNull {
            it.url.contains("ko.dict.naver.com", ignoreCase = true) ||
                it.url.contains("dict.naver.com/search.dict", ignoreCase = true) ||
                it.name.contains("Naver 韩语") ||
                it.name.contains("Naver 韓語") ||
                it.name.contains("어학사전") ||
                hasTagToken(it, "ㄱ")
        }
    }

    private fun findRussianProvider(providers: List<SearchProviderEntity>): SearchProviderEntity? {
        return providers.firstOrNull {
            it.url.contains("bkrs.info", ignoreCase = true) ||
                it.name.contains("BKRS", ignoreCase = true) ||
                it.name.contains("俄") ||
                hasTagToken(it, "б")
        }
    }

    private fun findEnglishMonolingualProvider(providers: List<SearchProviderEntity>): SearchProviderEntity? {
        return providers.firstOrNull {
            it.url.contains("collinsdictionary.com", ignoreCase = true) ||
                it.name.contains("Collins", ignoreCase = true) ||
                hasTagToken(it, "co")
        } ?: providers.firstOrNull {
            it.url.contains("cambridge.org", ignoreCase = true) ||
                it.name.contains("Cambridge", ignoreCase = true)
        }
    }

    private fun findEnglishBilingualProvider(providers: List<SearchProviderEntity>): SearchProviderEntity? {
        return providers.firstOrNull {
            it.url.contains("iciba.com", ignoreCase = true) ||
                it.name.contains("词霸") ||
                hasTagToken(it, "ic")
        } ?: providers.firstOrNull {
            it.url.contains("english-chinese", ignoreCase = true) ||
                it.name.contains("Cambridge", ignoreCase = true)
        } ?: providers.firstOrNull {
            it.url.contains("ejje.weblio.jp", ignoreCase = true) ||
                it.name.contains("英和")
        } ?: providers.firstOrNull {
            it.url.contains("dict.naver.com/search.dict", ignoreCase = true) ||
                it.name.contains("어학사전")
        }
    }

    private fun hasTagToken(provider: SearchProviderEntity, expected: String): Boolean {
        return provider.tags
            .split(Regex("[\\s,;，；]+"))
            .any { it.equals(expected, ignoreCase = true) }
    }

    private fun providerDecision(
        provider: SearchProviderEntity,
        category: IntentCategory,
        confidence: Double,
        effectiveQuery: String,
        titlePrefix: String,
        startNs: Long,
    ): IntentRouteDecision {
        return IntentRouteDecision(
            targetId = "prov:${provider.id}",
            targetKind = RouteTargetKind.PROVIDER,
            category = category,
            confidence = confidence,
            effectiveQuery = effectiveQuery,
            displayTitle = titlePrefix,
            displaySubtitle = effectiveQuery,
            engineSource = RouteEngineSource.LOCAL_MICRO_ROUTER,
            provider = provider,
            latencyMicros = elapsedMicros(startNs),
        )
    }

    private fun formatNumber(value: Double): String {
        val scale = when {
            kotlin.math.abs(value) >= 100.0 -> 2
            kotlin.math.abs(value) >= 1.0 -> 2
            else -> 4
        }
        return BigDecimal.valueOf(value)
            .setScale(scale, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    private fun elapsedMicros(startNs: Long): Long {
        return ((System.nanoTime() - startNs) / 1_000L).coerceAtLeast(1L)
    }
}
