package com.sunami.supersearch.util

import android.icu.text.BreakIterator as AndroidIcuBreakIterator
import java.util.Locale

/**
 * Dictionary-backed multilingual BigBang tokenizer with atomic entity protection.
 *
 * Architecture:
 * 1. Pre-protects structured spans (HTTP/HTTPS URLs, custom deep-link schemes, bare domains,
 *    emails, IPv4/ports, semantic versions, phone numbers, express/Bilibili tracking codes,
 *    currency amounts, ISO dates/times, technical alphanumerics, and English contractions)
 *    with strict ASCII/CJK boundary checks so URLs glued directly to Chinese text never swallow
 *    adjacent Han characters.
 * 2. Protects high-frequency modern Chinese brand/tech compounds (`哔哩哔哩`, `极客湾`, `小红书`, etc.).
 * 3. Segments remaining Chinese, Japanese (Kanji/Hiragana/Katakana), and Korean runs via
 *    Android's built-in ICU dictionary (`android.icu.text.BreakIterator`, API 24+, 0 KB APK overhead),
 *    falling back cleanly on host JVM unit tests to a Bi-Directional Maximum Matching (BiMM)
 *    core lexicon + CJK script-transition segmenter.
 */
object WordSegmenter {

    enum class EntityKind(val label: String) {
        URL("链接"),
        DEEP_LINK("应用深链"),
        EMAIL("邮箱"),
        PHONE("电话"),
        TRACKING_CODE("单号/编码"),
        VERSION_OR_IP("版本/地址"),
        ADDRESS("地址"),
    }

    data class DetectedEntity(
        val text: String,
        val kind: EntityKind,
        val startIndex: Int,
        val endIndex: Int,
    )

    private data class ProtectedSpan(
        val start: Int,
        val end: Int,
        val text: String,
        val entityKind: EntityKind?,
        val priority: Int,
    )

    private data class PatternRule(
        val regex: Regex,
        val entityKind: EntityKind?,
        val priority: Int,
        val trimUrlTail: Boolean = false,
    )

    private val urlTrailingPunct = charArrayOf('.', ',', ';', ':', '!', '?', '\'', '"')

    private val atomicRules: List<PatternRule> = listOf(
        // 1. HTTP(S) URLs (strictly RFC-3986 ASCII so adjacent CJK chars are never swallowed)
        PatternRule(
            regex = Regex("(?i)https?://[A-Za-z0-9\\-._~:/?#\\[\\]@!\$&'()*+,;=%]+"),
            entityKind = EntityKind.URL,
            priority = 100,
            trimUrlTail = true,
        ),
        // 2. Custom App Deep-Link Schemes (bilibili://, taobao://, qsb://, xhsdiscover://, etc.)
        PatternRule(
            regex = Regex("(?<![A-Za-z0-9])(?!(?i:https?)://)[a-zA-Z][a-zA-Z0-9+.\\-]{1,20}://[A-Za-z0-9\\-._~:/?#\\[\\]@!\$&'()*+,;=%]+"),
            entityKind = EntityKind.DEEP_LINK,
            priority = 98,
            trimUrlTail = true,
        ),
        // 3. Email addresses
        PatternRule(
            regex = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,12}"),
            entityKind = EntityKind.EMAIL,
            priority = 95,
        ),
        // 4. Bare domain URLs with path/port (e.g., github.com/user/repo, b23.tv/AbCdEfG, m.tb.cn/h.5xyz)
        PatternRule(
            regex = Regex("(?i)(?<![A-Za-z0-9@._\\-])(?:[A-Za-z0-9\\-]+\\.)+(?:com|cn|net|org|io|gov|edu|tv|me|cc|app|dev|ai|top|xyz|hk|jp|kr|uk|co)(?::\\d{1,5})?(?:/[A-Za-z0-9\\-._~:/?#\\[\\]@!\$&'()*+,;=%]*)?"),
            entityKind = EntityKind.URL,
            priority = 90,
            trimUrlTail = true,
        ),
        // 5. IPv4 (+ optional port)
        PatternRule(
            regex = Regex("(?<!\\d)(?:(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)\\.){3}(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)(?::\\d{1,5})?(?!\\d)"),
            entityKind = EntityKind.VERSION_OR_IP,
            priority = 88,
        ),
        // 6. Express waybills, Bilibili BV IDs, and 12-18 digit tracking numbers
        PatternRule(
            regex = Regex("(?<![A-Za-z0-9])(?:(?:SF|YT|JT|JD|JDVA|ZTO|STO|YD|EMS)\\d{9,15}|BV1[A-Za-z0-9]{9})(?![A-Za-z0-9])"),
            entityKind = EntityKind.TRACKING_CODE,
            priority = 86,
        ),
        PatternRule(
            regex = Regex("(?<!\\d)\\d{12,18}(?!\\d)"),
            entityKind = EntityKind.TRACKING_CODE,
            priority = 85,
        ),
        // 7. Phone numbers (Mainland 11-digit mobile with optional +86 / hyphens & 400 hotlines)
        PatternRule(
            regex = Regex("(?<!\\d)(?:\\+?86-?)?1[3-9]\\d(?:-\\d{4}-\\d{4}|\\d{8})(?!\\d)|(?<!\\d)400-\\d{3}-\\d{4}(?!\\d)"),
            entityKind = EntityKind.PHONE,
            priority = 84,
        ),
        // 8. Semantic versions (v1.12.4-beta, V2.0, 16.0.1)
        PatternRule(
            regex = Regex("(?<![A-Za-z0-9])[vV]\\d+(?:\\.\\d+)+(?:-[A-Za-z0-9._\\-]+)?|(?<!\\d)\\d+\\.\\d+\\.\\d+(?:-[A-Za-z0-9._\\-]+)?"),
            entityKind = EntityKind.VERSION_OR_IP,
            priority = 82,
        ),
        // 9. Currency prices (¥5,499.00, $19.99, ￥128)
        PatternRule(
            regex = Regex("[¥￥\$€£]\\d[\\d,]*(?:\\.\\d+)?"),
            entityKind = null,
            priority = 75,
        ),
        // 10. ISO dates & clock times (2026-12-29, 14:30:00)
        PatternRule(
            regex = Regex("(?<!\\d)\\d{4}[-/.]\\d{1,2}[-/.]\\d{1,2}(?!\\d)|(?<!\\d)\\d{1,2}:\\d{2}(?::\\d{2})?(?!\\d)"),
            entityKind = null,
            priority = 72,
        ),
        // 11. Hyphenated/underscored tech compounds & English contractions
        PatternRule(
            regex = Regex("(?i)(?:Wi-Fi|Type-C|USB-C|arm64-v8a|armeabi-v7a|x86_64|UTF-8|Material-3|Android-\\d+)"),
            entityKind = null,
            priority = 70,
        ),
        PatternRule(
            regex = Regex("[A-Za-z]+(?:'[A-Za-z]+)+|[A-Za-z][A-Za-z0-9]*_[A-Za-z0-9_]+"),
            entityKind = null,
            priority = 68,
        ),
        // 12. Numbers with measurement units (16GB, 512GB, 120Hz, 5000mAh, 90W, 67.6MB, 99.5%)
        PatternRule(
            regex = Regex("\\d+(?:\\.\\d+)?(?:GHz|MHz|GB|MB|KB|TB|mAh|Hz|fps|ms|dp|px|kg|cm|mm|km|W|%)(?![A-Za-z])"),
            entityKind = null,
            priority = 66,
        ),
        // 13. Alphanumeric model/chip tokens starting with ASCII letter (Gen3, iOS18, M3, A18, 5G)
        PatternRule(
            regex = Regex("[A-Za-z]+\\d+[A-Za-z0-9]*|\\d+G(?![A-Za-z0-9])"),
            entityKind = null,
            priority = 64,
        ),
        // 14. Plain decimals/integers & plain English words
        PatternRule(
            regex = Regex("\\d+(?:,\\d{3})*(?:\\.\\d+)?|[A-Za-z]+"),
            entityKind = null,
            priority = 60,
        ),
    )

    /**
     * High-priority proper nouns and multi-character mobile/Chinese compounds that should
     * never be split across older ICU dictionary revisions or host JVM runs.
     */
    private val priorityCompounds: Set<String> = setOf(
        "中华人民共和国", "中央人民政府", "人民政府",
        "哔哩哔哩", "小红书", "拼多多", "极客湾", "米哈游", "网易云音乐",
        "微信小程序", "支付宝", "顺丰速运", "圆通速递", "中通快递", "京东物流", "菜鸟驿站",
        "无障碍服务", "快捷磁贴", "控制中心", "屏幕搜索", "二维码", "深色模式", "小部件",
        "官方旗舰店", "旗舰店", "详情页", "优惠券", "派送中", "取件码",
        "数码评测", "深度评测", "人工智能", "机器学习", "离线识别",
        "数据线", "刷新率", "安装包", "准确率", "搜索框", "搜索引擎",
        "澎湃", "骁龙", "天玑", "麒麟", "鸿蒙", "小米", "华为", "苹果", "三星", "魅族",
        "京东", "淘宝", "微信", "知乎", "豆瓣", "抖音", "美团",
        "自营", "立减", "包邮", "券后", "快充", "芯片", "实测", "功耗",
        "链接", "快件", "电联", "到站", "领取", "发货", "客服", "热线",
        "离线", "取词", "分词", "截屏", "点击", "直达"
    )
    private val priorityMaxLen: Int = priorityCompounds.maxOf { it.length }

    /**
     * Compact core Chinese dictionary for the Host-JVM BiMM fallback when `android.icu` stubs throw.
     * On real Android devices (API 28-37), `android.icu.text.BreakIterator` uses Android's full
     * ~300k-word `cjdict.brk` Viterbi lexicon natively with 0 bytes of APK size.
     */
    private val jvmFallbackCoreDict: Set<String> by lazy {
        priorityCompounds + setOf(
            // Common 4-char & 3-char words
            "中华人民", "共和国", "互联网", "客户端", "浏览器", "搜索框", "搜索引擎", "剪贴板", "剪切板",
            "开发者", "管理员", "手机号", "验证码", "快递单", "快递员", "收件人", "发件人", "购物车",
            "性价比", "处理器", "摄像头", "刷新率", "分辨率", "续航力", "充电器", "数据线", "耳机孔",
            "安装包", "准确率", "日本語",
            "为什么", "怎么回事", "怎么样", "没问题", "不知道", "一下子", "看起来", "接下来",
            // Common 2-char words across messaging, shopping, tech, news, daily life, and JP Kanji
            "東京", "京都", "大阪", "辞書", "言葉", "日本",
            "芯片", "实测", "直达", "到站", "领取", "连接", "传输", "反馈", "准确", "发货", "客服", "热线",
            "触发", "点击", "即可", "开启", "随时", "为您",
            "今天", "明天", "昨天", "现在", "刚才", "已经", "正在", "即将", "马上", "立刻",
            "成立", "发布", "更新", "升级", "下载", "安装", "卸载", "启动", "关闭", "开启",
            "打开", "访问", "查看", "浏览", "搜索", "查找", "识别", "扫描", "复制", "粘贴",
            "分享", "转发", "收藏", "点赞", "投币", "关注", "订阅", "评论", "回复", "发送",
            "收到", "通知", "消息", "提醒", "设置", "系统", "权限", "服务", "功能", "模式",
            "应用", "软件", "程序", "版本", "官网", "网站", "门户", "网页", "链接", "地址",
            "详情", "信息", "内容", "标题", "正文", "摘要", "报告", "数据", "结果", "评测",
            "对比", "体验", "测试", "性能", "功耗", "帧率", "温度", "散热", "屏幕", "电池",
            "快充", "无线", "蓝牙", "网络", "信号", "流量", "内存", "存储", "容量", "价格",
            "券后", "到手", "原价", "折扣", "补贴", "满减", "下单", "订单", "物流", "快件",
            "包裹", "派送", "签收", "驿站", "柜机", "电联", "联系", "电话", "邮箱", "账号",
            "密码", "登录", "注册", "安全", "隐私", "离线", "本地", "云端", "同步", "备份",
            "恢复", "导入", "导出", "合并", "替换", "清空", "删除", "编辑", "添加", "保存",
            "取消", "确认", "确定", "返回", "退出", "重试", "刷新", "加载", "失败", "成功",
            "支持", "兼容", "适配", "优化", "提升", "降低", "消除", "解决", "修复", "问题",
            "视频", "音频", "图片", "相册", "截图", "截屏", "取词", "分词", "翻译", "词典",
            "中文", "英文", "日语", "韩语", "俄语", "语言", "文字", "字符", "词组", "单字",
            "微信", "淘宝", "京东", "知乎", "豆瓣", "微博", "抖音", "快手", "美团", "饿了么",
            "旗舰", "官方", "全新", "国行", "正品", "现货", "预售", "限量", "新款", "经典",
            "中央", "人民", "政府", "国家", "中国", "北京", "上海", "广州", "深圳", "杭州",
            "香港", "台湾", "东京", "首尔", "大学", "学院", "研究", "科学", "技术", "工程",
            "我们", "你们", "他们", "自己", "大家", "什么", "怎么", "这个", "那个", "哪些",
            "因为", "所以", "但是", "不过", "而且", "或者", "如果", "虽然", "以及", "关于",
            "通过", "根据", "按照", "使用", "采用", "提供", "包含", "显示", "出现", "需要",
            "可以", "能够", "应该", "必须", "不要", "无需", "直接", "自动", "手动", "默认"
        )
    }
    private val jvmMaxWordLen: Int = 7

    @Volatile
    private var androidIcuProbeState: Int = 0 // 0 = unknown, 1 = available, -1 = stub/jvm

    private val androidBreakIteratorLocal = ThreadLocal<AndroidIcuBreakIterator?>()

    /**
     * Reports which CJK dictionary engine is active in the current runtime.
     */
    fun activeBackendName(): String {
        return if (isAndroidIcuAvailable()) "android.icu.BreakIterator" else "jvm.bimm.fallback"
    }

    private fun isAndroidIcuAvailable(): Boolean {
        val cached = androidIcuProbeState
        if (cached != 0) return cached == 1
        val ok = try {
            val bi = AndroidIcuBreakIterator.getWordInstance(Locale.CHINESE)
            bi.setText("测试分词")
            val first = bi.first()
            val next = bi.next()
            first == 0 && next > 0
        } catch (_: Throwable) {
            false
        }
        androidIcuProbeState = if (ok) 1 else -1
        return ok
    }

    /**
     * Extracts structured actionable entities (URLs, deep links, emails, phone numbers,
     * express tracking / Bilibili BV codes, and IPv4/version identifiers) in text order.
     */
    fun detectEntities(text: String): List<DetectedEntity> {
        if (text.isBlank()) return emptyList()
        return findProtectedSpans(text)
            .mapNotNull { span ->
                val kind = span.entityKind ?: return@mapNotNull null
                DetectedEntity(
                    text = span.text,
                    kind = kind,
                    startIndex = span.start,
                    endIndex = span.end
                )
            }
    }

    /**
     * Segments [text] into interactive BigBang word chips.
     * - `fineGrained = false`: preserves atomic entities (URLs, deep links, tracking numbers,
     *   emails, phone numbers, versions, prices, English words) and segments Chinese/Japanese/Korean
     *   along natural dictionary word boundaries.
     * - `fineGrained = true`: keeps atomic ASCII entities intact while splitting CJK runs
     *   character-by-character for single-character selection.
     */
    fun segment(text: String, fineGrained: Boolean = false): List<String> {
        if (text.isBlank()) return emptyList()

        val protectedSpans = findProtectedSpans(text)
        val result = ArrayList<String>(text.length / 2 + 4)
        var cursor = 0

        for (span in protectedSpans) {
            if (span.start > cursor) {
                segmentUnprotectedSlice(
                    slice = text.substring(cursor, span.start),
                    fineGrained = fineGrained,
                    out = result
                )
            }
            result.add(span.text)
            cursor = span.end
        }

        if (cursor < text.length) {
            segmentUnprotectedSlice(
                slice = text.substring(cursor),
                fineGrained = fineGrained,
                out = result
            )
        }

        return result
    }

    private fun hasPotentialAtomicChars(text: String): Boolean {
        for (i in 0 until text.length) {
            val c = text[i].code
            if ((c in 0x30..0x39) || (c in 0x41..0x5A) || (c in 0x61..0x7A) ||
                c == 0x24 || c == 0xA5 || c == 0xFFE5 || c == 0x20AC || c == 0xA3
            ) {
                return true
            }
        }
        return false
    }

    private fun findProtectedSpans(text: String): List<ProtectedSpan> {
        if (!hasPotentialAtomicChars(text)) return emptyList()
        val hasColon = text.indexOf(':') >= 0
        val hasAt = text.indexOf('@') >= 0
        val hasDot = text.indexOf('.') >= 0

        val candidates = ArrayList<ProtectedSpan>()
        for (idx in atomicRules.indices) {
            // Fast O(1) character pre-filters skip heavy URL/Email/Domain/IP regex passes when impossible
            when (idx) {
                0, 1 -> if (!hasColon) continue
                2 -> if (!hasAt || !hasDot) continue
                3, 4 -> if (!hasDot) continue
            }
            val rule = atomicRules[idx]
            for (match in rule.regex.findAll(text)) {
                val start = match.range.first
                var end = match.range.last + 1
                if (rule.trimUrlTail) {
                    end = trimTrailingUrlPunctuation(text, start, end)
                }
                if (end > start) {
                    candidates.add(
                        ProtectedSpan(
                            start = start,
                            end = end,
                            text = text.substring(start, end),
                            entityKind = rule.entityKind,
                            priority = rule.priority
                        )
                    )
                }
            }
        }

        if (candidates.isEmpty()) return emptyList()

        // Sort by earliest start; at same start (or overlap), prefer higher priority then longer match
        candidates.sortWith { a, b ->
            when {
                a.start != b.start -> a.start - b.start
                a.priority != b.priority -> b.priority - a.priority
                else -> (b.end - b.start) - (a.end - a.start)
            }
        }

        // Greedy interval selection with higher-priority containment check
        val accepted = ArrayList<ProtectedSpan>()
        for (cand in candidates) {
            val overlaps = accepted.any { prev -> cand.start < prev.end && cand.end > prev.start }
            if (!overlaps) {
                accepted.add(cand)
            } else {
                // Replace last accepted span only if candidate strictly contains or outranks it at overlapping start
                val lastIdx = accepted.lastIndex
                if (lastIdx >= 0) {
                    val prev = accepted[lastIdx]
                    val overlapsPrevOnly = (lastIdx == 0 || cand.start >= accepted[lastIdx - 1].end)
                    if (overlapsPrevOnly && cand.priority > prev.priority && cand.end > prev.end) {
                        accepted[lastIdx] = cand
                    }
                }
            }
        }
        accepted.sortBy { it.start }
        return accepted
    }

    private fun trimTrailingUrlPunctuation(text: String, start: Int, initialEnd: Int): Int {
        var end = initialEnd
        while (end > start) {
            val ch = text[end - 1]
            if (ch in urlTrailingPunct) {
                end--
                continue
            }
            if (ch == ')') {
                var openCount = 0
                var closeCount = 0
                for (i in start until end) {
                    if (text[i] == '(') openCount++
                    else if (text[i] == ')') closeCount++
                }
                if (closeCount > openCount) {
                    end--
                    continue
                }
            }
            if (ch == ']') {
                var openCount = 0
                var closeCount = 0
                for (i in start until end) {
                    if (text[i] == '[') openCount++
                    else if (text[i] == ']') closeCount++
                }
                if (closeCount > openCount) {
                    end--
                    continue
                }
            }
            break
        }
        return end
    }

    private fun segmentUnprotectedSlice(
        slice: String,
        fineGrained: Boolean,
        out: MutableList<String>,
    ) {
        if (slice.isEmpty()) return
        if (fineGrained) {
            for (ch in slice) {
                if (!ch.isWhitespace()) {
                    out.add(ch.toString())
                }
            }
            return
        }

        // Split around high-priority proper nouns first, then delegate sub-slices to ICU / BiMM
        var cursor = 0
        var i = 0
        while (i < slice.length) {
            var matchedCompound: String? = null
            val maxLen = minOf(priorityMaxLen, slice.length - i)
            for (len in maxLen downTo 2) {
                val sub = slice.substring(i, i + len)
                if (sub in priorityCompounds) {
                    matchedCompound = sub
                    break
                }
            }
            if (matchedCompound != null) {
                if (i > cursor) {
                    segmentWithDictionaryBackend(slice.substring(cursor, i), out)
                }
                out.add(matchedCompound)
                i += matchedCompound.length
                cursor = i
            } else {
                i++
            }
        }
        if (cursor < slice.length) {
            segmentWithDictionaryBackend(slice.substring(cursor), out)
        }
    }

    private fun segmentWithDictionaryBackend(slice: String, out: MutableList<String>) {
        if (slice.isEmpty()) return
        if (isAndroidIcuAvailable()) {
            val bi = androidBreakIteratorLocal.get() ?: AndroidIcuBreakIterator
                .getWordInstance(Locale.CHINESE)
                .also { androidBreakIteratorLocal.set(it) }
            bi.setText(slice)
            var start = bi.first()
            var end = bi.next()
            while (end != AndroidIcuBreakIterator.DONE) {
                val tok = slice.substring(start, end)
                if (tok.isNotBlank()) {
                    // Keep individual paired brackets/punctuation distinct if ICU grouped two symbols
                    if (tok.length > 1 && tok.all { isPunctuationOrSymbol(it) }) {
                        for (c in tok) {
                            if (!c.isWhitespace()) out.add(c.toString())
                        }
                    } else {
                        out.add(tok)
                    }
                }
                start = end
                end = bi.next()
            }
        } else {
            segmentWithJvmFallback(slice, out)
        }
    }

    private enum class CharScript {
        WHITESPACE,
        HAN,
        HIRAGANA,
        KATAKANA,
        HANGUL,
        OTHER,
    }

    private fun classifyChar(ch: Char): CharScript {
        if (ch.isWhitespace()) return CharScript.WHITESPACE
        val code = ch.code
        return when {
            code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF -> CharScript.HAN
            code in 0x3040..0x309F -> CharScript.HIRAGANA
            code in 0x30A0..0x30FF || code in 0x31F0..0x31FF -> CharScript.KATAKANA
            code in 0xAC00..0xD7AF || code in 0x3130..0x318F -> CharScript.HANGUL
            else -> CharScript.OTHER
        }
    }

    private fun isPunctuationOrSymbol(ch: Char): Boolean {
        val type = Character.getType(ch)
        return type == Character.CONNECTOR_PUNCTUATION.toInt() ||
            type == Character.DASH_PUNCTUATION.toInt() ||
            type == Character.START_PUNCTUATION.toInt() ||
            type == Character.END_PUNCTUATION.toInt() ||
            type == Character.INITIAL_QUOTE_PUNCTUATION.toInt() ||
            type == Character.FINAL_QUOTE_PUNCTUATION.toInt() ||
            type == Character.OTHER_PUNCTUATION.toInt() ||
            type == Character.MATH_SYMBOL.toInt() ||
            type == Character.CURRENCY_SYMBOL.toInt() ||
            type == Character.OTHER_SYMBOL.toInt()
    }

    /**
     * Deterministic Host-JVM CJK segmenter used in JUnit tests where `android.icu` throws `Stub!`.
     * Uses Bi-Directional Maximum Matching (BiMM) over [jvmFallbackCoreDict] for Han runs,
     * script-boundary + particle splitting for Japanese Kana/Kanji, and Hangul word grouping.
     */
    private fun segmentWithJvmFallback(slice: String, out: MutableList<String>) {
        var i = 0
        while (i < slice.length) {
            when (val script = classifyChar(slice[i])) {
                CharScript.WHITESPACE -> i++
                CharScript.OTHER -> {
                    out.add(slice[i].toString())
                    i++
                }
                CharScript.KATAKANA, CharScript.HANGUL -> {
                    val start = i
                    while (i < slice.length && classifyChar(slice[i]) == script) i++
                    out.add(slice.substring(start, i))
                }
                CharScript.HIRAGANA -> {
                    val start = i
                    while (i < slice.length && classifyChar(slice[i]) == CharScript.HIRAGANA) i++
                    splitHiraganaRun(slice.substring(start, i), out)
                }
                CharScript.HAN -> {
                    val start = i
                    while (i < slice.length && classifyChar(slice[i]) == CharScript.HAN) i++
                    // Check if immediately followed by Japanese okurigana (e.g., 行き)
                    val hanRun = slice.substring(start, i)
                    out.addAll(biDirectionalMaxMatch(hanRun))
                }
            }
        }
    }

    private val japaneseParticles = setOf('は', 'が', 'を', 'に', 'へ', 'で', 'と', 'の', 'も', 'か', 'ね', 'よ')

    private fun splitHiraganaRun(run: String, out: MutableList<String>) {
        if (run.length <= 2) {
            if (run.length == 2 && run[0] in japaneseParticles) {
                out.add(run[0].toString())
                out.add(run[1].toString())
            } else {
                out.add(run)
            }
            return
        }
        // Split leading single-char case particle (e.g. へ行きたい -> へ + 行きたい / たい)
        var start = 0
        if (run[0] in japaneseParticles) {
            out.add(run[0].toString())
            start = 1
        }
        val rem = run.substring(start)
        if (rem.length > 2 && (rem.endsWith("たい") || rem.endsWith("ます") || rem.endsWith("です"))) {
            out.add(rem.substring(0, rem.length - 2))
            out.add(rem.substring(rem.length - 2))
        } else {
            out.add(rem)
        }
    }

    private fun biDirectionalMaxMatch(hanRun: String): List<String> {
        if (hanRun.length <= 1) return listOf(hanRun)
        val dict = jvmFallbackCoreDict
        if (hanRun in dict) return listOf(hanRun)

        // Forward Maximum Matching (FMM)
        val fmm = ArrayList<String>()
        var i = 0
        while (i < hanRun.length) {
            val maxLen = minOf(jvmMaxWordLen, hanRun.length - i)
            var matched: String? = null
            for (len in maxLen downTo 2) {
                val sub = hanRun.substring(i, i + len)
                if (sub in dict) {
                    matched = sub
                    break
                }
            }
            if (matched != null) {
                fmm.add(matched)
                i += matched.length
            } else {
                fmm.add(hanRun[i].toString())
                i++
            }
        }

        // Backward Maximum Matching (BMM)
        val bmmRev = ArrayList<String>()
        var j = hanRun.length
        while (j > 0) {
            val maxLen = minOf(jvmMaxWordLen, j)
            var matched: String? = null
            for (len in maxLen downTo 2) {
                val sub = hanRun.substring(j - len, j)
                if (sub in dict) {
                    matched = sub
                    break
                }
            }
            if (matched != null) {
                bmmRev.add(matched)
                j -= matched.length
            } else {
                bmmRev.add(hanRun[j - 1].toString())
                j--
            }
        }
        val bmm = bmmRev.asReversed()

        if (fmm == bmm) return fmm
        return when {
            fmm.size != bmm.size -> if (fmm.size < bmm.size) fmm else bmm
            else -> {
                val fmmSingles = fmm.count { it.length == 1 }
                val bmmSingles = bmm.count { it.length == 1 }
                if (fmmSingles < bmmSingles) fmm else bmm
            }
        }
    }
}
