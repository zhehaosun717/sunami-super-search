# Sunami Super Search (SSS)

[English](../README.md) | **简体中文** | [日本語](README.ja.md) | [한국어](README.ko.md)

面向 Android 的纯本地悬浮全局搜索与离线屏幕取词工具。
从桌面小部件或控制中心磁贴唤起仅需 5.5 ms，核心路由、拼音检索、算式与函数图像、世界时间、离线屏幕 OCR 均在设备端运行，零云端推理请求。

![Sunami Super Search 总览](assets/hero.png)

## 下载与安装

前往 [GitHub Releases](https://github.com/zhehaosun717/sunami-super-search/releases/latest) 下载正式签名的 `arm64-v8a` 安装包。
两个构建变体共享同一包名 `com.sunami.supersearch` 与同一发布签名，可随时互相覆盖安装。
支持 Android 9 至 Android 17（API 28 至 37）。

| 构建变体 | 安装包文件名 | arm64-v8a 体积 | 适用场景 |
| --- | --- | --- | --- |
| `bundled` | `sunami-super-search-1.4.0-bundled-arm64.apk` | `20.70 MiB` | 内置完整离线中日韩英 OCR 与条码识别模型，零 Google Play 服务依赖，侧载安装后免联网直接可用，适合国产 ROM 与无 GMS 设备。 |
| `gms` | `sunami-super-search-1.4.0-gms-arm64.apk` | `2.54 MiB` | 通过系统 Google Play Services 动态共享识别模型，超轻量体积，适合自带完整 GMS 框架的设备（首次进入取词或扫码时按需拉取模型）。 |

## v1.4.0 新特性

- **简繁英日韩五语界面与地区自适应初装默认引擎**：内置编译期类型安全的简体中文（`zh-CN`）、繁体中文（`zh-TW`）、英语（`en`）、日语（`ja`）与韩语（`ko`）五套词条，双向同步 Android 13 及以上系统应用语言设置，并在「外观与小部件」提供应用内秒切开关。全新安装时按设备地区自动注入推荐默认主引擎（`zh-CN` 默认 `Bing cn.bing.com`；`ko-KR` 默认 `NAVER`；`ja-JP` 默认 `Google` + `Yahoo! JAPAN`；`zh-TW`/`zh-HK` 默认 `Google` + 国际版 `Bing`；`en` 及其他地区默认 `Google` + `DuckDuckGo`），覆盖升级时 100% 保留用户原有 `.sp` 引擎列表与默认配置。
- **五类即时直答微可视化卡片（端侧 `< 0.4 ms` 同步判定）**：
  - **结构化分色词性发音词典**：多词性彩色立体键帽对齐排版，按需懒加载系统 TTS 单词朗读（冷启动 `0` 语音线程开销）。
  - **奇点安全可交互函数曲线绘板**：支持 `sin(x)`、`1/x`、`tan(x)`、`f(x) = (x-2)(x+2)` 等单变量函数，自动断开垂直渐近线，支持 120 Hz 横滑探查坐标与零点、极值微震吸附（对 `linux`、`box`、`1920x1080` 等含 `x` 普通词 `0.0%` 误触发）。
  - **24 小时昼夜地平线世界时间**：纯离线覆盖全球 50+ 城市与时区（如 `东京时间`、`14:00 PST`、`ロンドン時間`、`도쿄 시간`），直观对比本机与目标地昼夜相位。
  - **双刻度游标换算尺**：公英制双刻度直尺、冰点/体温/沸点/烘焙温度参照锚点、二进制/十进制存储比例条与离线参考汇率估算。
  - **即时色彩与 WCAG 2.1 对比度卡**：解析 `#HEX`、`rgb()`、`hsl()`，绘制 HSL 明度滑轨与黑白底色 WCAG 2.1 AA/AAA 无障碍对比度徽章。
- **100 ms 临界阻尼物理动效与内联 `{标签}` 胶囊**：RenderThread 零回弹弹簧入场、Material 3 分段式建议容器、手柄立体键帽、首屏可关闭的一触试玩胶囊，以及严格 1:1 光标映射的搜索框实时品牌色标签胶囊。
- **三模式屏幕取词聚光灯舞台与任天堂式零文字墙设置**：屏幕取词顶栏支持 `焦点`（暗幕圆角聚光灯镂空）、`全框`、`热力`（四维显著性评分与顶底栏滤除线透视）三档秒切；设置页配备两步微缩线框无障碍引导卡与实时外观/小部件交互预览台，并加固国产系统输入法回车提交、搜索栏右侧直达搜索按钮与冻结浏览器回退瀑布流。

## 实机截图

![Sunami Super Search 实机界面](assets/screens.png)

从左至右：`bl` 前缀标签直达哔哩哔哩、无标签日语词条 0.036 ms 本地智能微路由、离线屏幕 OCR 金色焦点框提取菜鸟取件码、Material 3 纯净设置页。

<details>
<summary>点击展开查看 4 张 1080x1920 原始分辨率截图</summary>

| 悬浮秒开与标签直达 | 0.036 ms 智能微路由 | 离线取词与金色焦点推荐 | Material 3 设置页 |
| :---: | :---: | :---: | :---: |
| <img src="assets/screen-01-overlay.png" alt="悬浮秒开与标签直达" width="220" /> | <img src="assets/screen-02-smart.png" alt="0.036 ms 智能微路由" width="220" /> | <img src="assets/screen-03-ocr-focus.png" alt="离线取词与金色焦点推荐" width="220" /> | <img src="assets/screen-04-settings.png" alt="Material 3 设置页" width="220" /> |

</details>

## 快捷语法与本地路由

| 触发方式 | 输入示例 | 行为说明 |
| --- | --- | --- |
| `{标签} {关键词}` | `bl 极客湾`<br>`tb 氮化镓充电器`<br>`ai Kotlin Coroutines` | 空格后在输入框内即时渲染品牌色微胶囊并联动左侧图标，回车直达目标网页或客户端深链（`bilibili://`、`taobao://`、Perplexity、GitHub 等）。 |
| 多语种单字词典标签 | `ご 木漏れ日`<br>`ㅈ 설렘` / `ㄱ 깍두기`<br>`б вдохновение` | 原生支持非 ASCII 单字符标签，免切英文键盘直接查 goo 日语、Naver 韩语或 BKRS 俄语词典。 |
| `{关键词}-{筛选词}` | `Compose 性能-g`<br>`机械键盘-tb` | 在搜索词后输入连字符 `-`，实时高亮后缀并在卡片内即时筛选匹配的搜索引擎。 |
| 算式求值与函数曲线 (`exp4j`) | `(128+256)*0.85`<br>`sin(x)` / `1/x` | 本地计算四则与三角函数并展示精确整数 `HEX` / `BIN` 进制条；含变量 `x` 的函数自动绘制可横滑吸附零点与极值的交互曲线。 |
| 即时直答微可视化 (`< 0.4 ms`) | `东京时间` / `14:00 PST`<br>`#FF6B4A` / `1735689600`<br>`5 ft 11 in to cm` | 首屏直接呈现 24h 世界时间昼夜条、WCAG 2.1 色卡、Unix 时间戳日进度轴与双制式换算标尺，一点即复制。 |
| 无标签智能微路由 (`< 0.04 ms`) | `懐かしい` / `안녕하세요`<br>`BV1xx411c7mD` / `SF1357924680123`<br>`100 美元等于多少人民币` | `LocalIntentRouter` 免联网识别外语词条、B 站 `BV` 号、快递单号、淘口令与单位换算，固定展示在 `40 dp` 槽位（`CLS = 0.0`，常规网页搜索误劫持率 `0.0%`）。 |
| 应用拼音检索与解冻直启 | `w` / `wx`<br>`雹` / `冰盒` | 基于 16 组合多音字持久化增量索引（`1.5 ms`）与 Frecency 频次活跃度排序；已停用或冻结应用可一键调用雹（`com.aistra.hail`）或冰盒（`com.catchingnow.icebox`）解冻并启动。 |
| 剪切板与双阈值下拉手势 | 单个空格 ` ` | 输入单空格快速唤出剪切板链接或单号建议；列表顶部短下拉（`> 68 dp`）切换无建议纯净模式，长下拉（`> 145 dp`）收起浮层并配有悬浮刻度胶囊提示。 |

如需一键载入不同地区的搜索引擎预设（`中文区`、`Global`、`日本`、`한국`、`多语词典` 或 `现代扩展`），可在 **设置 > 引擎与备份 > 一键载入预设包** 中选择 **合并追加** 或 **覆盖替换**，完美兼容 UTF-8 JSON `.sp` 备份格式。

系统级入口包含 5 款桌面搜索小部件（半透明、浅色圆角、深色圆角、经典卡片、Pixel 风格）、2 个控制中心快捷磁贴（`SSS` 与 `屏幕搜索`）、系统文本选中菜单 `PROCESS_TEXT`、`ACTION_ASSIST` 数字助理手势与 CameraX 实时扫码。

## 屏幕搜索与零弹窗截屏

触发「屏幕搜索」后，应用截取单帧画面并在端侧完成离线 OCR，`VisualTargetRanker` 在 `0.14 ms` 内滤除状态栏、手势条、底栏与广告横幅噪声。顶栏可在 `焦点`（前三核心目标圆角聚光灯高亮）、`全框` 与 `热力`（四维显著性热力透视）间一键切换，底部给出复制或深链直达按钮；其余文字框仍可自由点选并使用原生 ICU 分词（含 14 类实体边界保护）。

### Android 13 及更高版本开启零弹窗截屏

Android 13 起对侧载安装的 APK 默认启用「受限制的设置」保护。未开启单帧截屏服务时，屏幕搜索会自动回退至标准 `MediaProjection` 接口（每次截屏需点按系统三步确认框）。按以下两步即可开启 `68 ms` 零弹窗截屏通道：

1. 打开系统 **设置 > 应用 > Sunami Super Search**，点击右上角更多菜单（部分系统位于应用详情页最底部），勾选 **允许受限制的设置**。
2. 打开系统 **设置 > 无障碍 > 已下载的应用**，开启 SSS 零弹窗屏幕取词服务。

> [!IMPORTANT]
> 该服务在无障碍配置中显式固定 `android:accessibilityEventTypes=""` 且 `android:canRetrieveWindowContent="false"`，不订阅任何系统界面事件，也不具备读取窗口控件树的能力。日常后台 0.0% CPU 与电量开销，仅在你主动点击「屏幕搜索」的瞬间截取单帧画面供本地 OCR 使用。

## 实测性能

![Sunami Super Search 实测性能基准](assets/benchmarks.svg)

| 评测指标 | 冷重建或全量扫描基线 | SSS v1.4.0 实测值 | 关键机制 |
| --- | --- | --- | --- |
| 日常热唤醒延迟 (`WaitTime`) | `678.0 ms` | `3.0 至 5.5 ms` | `moveTaskToBack(true)` 常驻保活 + 100 ms RenderThread 弹簧，后台 `0.0%` CPU |
| 应用拼音索引加载 | `320.0 ms` | `1.5 ms` | `app_index_v1.json` 持久化缓存，未变更应用 0 次重复解析 |
| 本地智能微路由与直答判定 | 仅显式前缀触发 | `0.036 ms`（视觉直答 `< 0.4 ms`） | 100 题评测集精确率 100%、误劫持率 `0.0%`，固定 `40 dp` 槽位 `CLS = 0.0` |
| 120 Hz 函数曲线横滑探查 | 仅静态数字结果 | P95 `3.65 ms`（`0.0%` 掉帧） | 奇点安全自适应 `exp4j` 采样 + 纯 Compose `Canvas` 特征点吸附绘制 |
| 屏幕取词与视觉焦点排序 | `534.0 ms` + 3 步系统弹窗 | `68.0 ms` + `0.14 ms` 排序（`0` 弹窗） | `AccessibilityService.takeScreenshot` 单帧直出 + 74.2% 噪声滤除（12/12 Top-1 命中） |
| 安装包体积 (`arm64-v8a`) | `67.61 MiB` | `20.70 MiB` (`bundled`) / `2.54 MiB` (`gms`) | R8 Full Mode + DEX 压缩打包 + ABI 分包 + 资源压缩，剥离 `MlKitInitProvider` |

## 执行流水线

主搜索进程在冷启动与日常文字检索期间不加载任何 ML Kit、CameraX 或 TTS 语音服务：视觉库仅在进入屏幕取词或扫码界面时按需单次初始化（`MlKitLazyInit`），`LazyWordPronouncer` 仅在用户点击词典发音按钮时按需绑定系统 `TextToSpeech`。

![Sunami Super Search 本地执行流水线](assets/pipeline.svg)

```mermaid
flowchart LR
  subgraph Entry["系统唤起入口"]
    E1["5 款桌面小部件与 2 个快捷磁贴"]
    E2["划词 PROCESS_TEXT 与 ACTION_ASSIST"]
    E3["屏幕搜索磁贴与 CameraX 扫码"]
  end

  subgraph TextPath["确定性文字流水线 (0 云端请求)"]
    T0["SearchActivity 常驻浮层 (3 至 5.5 ms 热唤醒)"]
    T1["内联标签微胶囊与后缀引擎筛选"]
    T2["LocalIntentRouter 微路由 (0.036 ms, CLS 0.0)"]
    T3["InlineFactVisualizer (函数曲线、世界时间、标尺、色卡)"]
    T4["增量拼音索引与 Frecency 排序 (1.5 ms)"]
  end

  subgraph VisionPath["按需离线视觉流水线 (MlKitLazyInit)"]
    V0["单帧零弹窗截屏 (68 ms) 或相册选图"]
    V1["离线 OCR 与条码解析"]
    V2["三模式聚光灯与显著性热力层 (0.14 ms)"]
    V3["原生 ICU 分词 (14 类实体保护)"]
  end

  subgraph Target["端侧直达动作"]
    A1["浏览器防冻回退瀑布流、Custom Tabs 或客户端深链"]
    A2["直接启动或雹与冰盒解冻启动"]
    A3["一键复制取件码、函数坐标、世界时间、算式结果"]
  end

  E1 --> T0
  E2 --> T0
  T0 --> T1
  T0 --> T2
  T0 --> T3
  T0 --> T4
  E3 --> V0
  V0 --> V1
  V1 --> V2
  V1 --> V3
  T1 --> A1
  T2 --> A1
  T2 --> A2
  T3 --> A3
  T4 --> A2
  V2 --> A1
  V2 --> A3
  V3 --> T0
```

## 从源码构建

环境要求：

- JDK 17（Kotlin `2.3.20` 工具链）
- Android SDK：`compileSdk = 36`，`minSdk = 28`
- 仓库自带 Gradle Wrapper（无需全局安装 Gradle）

无需配置任何密钥即可克隆、运行单元测试、执行 Release Lint 检查并编译两个构建变体（未配置签名环境变量时自动使用 `debug` 签名）：

```bash
git clone https://github.com/zhehaosun717/sunami-super-search.git
cd sunami-super-search

./gradlew testBundledDebugUnitTest testGmsDebugUnitTest \
          lintVitalBundledRelease lintVitalGmsRelease \
          assembleBundledRelease assembleGmsRelease
```

Windows PowerShell：

```powershell
.\gradlew.bat testBundledDebugUnitTest testGmsDebugUnitTest lintVitalBundledRelease lintVitalGmsRelease assembleBundledRelease assembleGmsRelease
```

编译产物输出至 `app/build/outputs/apk/{bundled,gms}/release/`（按 `arm64-v8a` 与 `x86_64` 分包）。如需输出 APK Signature Scheme v1 / v2 / v3 正式签名包，通过环境变量注入 `SSS_KEYSTORE_PATH`、`SSS_KEYSTORE_PASSWORD`、`SSS_KEY_ALIAS`、`SSS_KEY_PASSWORD` 即可。

## 开源协议

MIT 协议，详见 [LICENSE](../LICENSE)。
