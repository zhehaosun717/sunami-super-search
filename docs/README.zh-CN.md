# Sunami Super Search (SSS)

[English](../README.md) | **简体中文** | [日本語](README.ja.md) | [한국어](README.ko.md)

面向 Android 的纯本地悬浮全局搜索与离线屏幕取词工具。
从桌面小部件或控制中心磁贴唤起仅需 5.5 ms，核心路由、拼音检索、算式求值与离线屏幕 OCR 均在设备端运行，零云端推理请求。

![Sunami Super Search 总览](assets/hero.png)

## 下载与安装

前往 [GitHub Releases](https://github.com/zhehaosun717/sunami-super-search/releases/latest) 下载正式签名的 `arm64-v8a` 安装包。
两个构建变体共享同一包名 `com.sunami.supersearch` 与同一发布签名，可随时互相覆盖安装。
支持 Android 9 至 Android 17（API 28 至 37）。

| 构建变体 | 安装包文件名 | arm64-v8a 体积 | 适用场景 |
| --- | --- | --- | --- |
| `bundled` | `sunami-super-search-1.3.0-bundled-arm64.apk` | `23.05 MiB` | 内置完整离线中英 OCR 与条码识别模型，零 Google Play 服务依赖，侧载安装后免联网直接可用，适合国产 ROM 与无 GMS 设备。 |
| `gms` | `sunami-super-search-1.3.0-gms-arm64.apk` | `4.57 MiB` | 通过系统 Google Play Services 动态共享识别模型，体积缩减 80%，适合自带完整 GMS 框架的设备（首次进入取词或扫码时按需拉取模型）。 |

## 实机截图

![Sunami Super Search v1.3.0 实机界面](assets/screens.png)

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
| `{标签} {关键词}` | `bl 极客湾`<br>`tb 氮化镓充电器`<br>`ai Kotlin Coroutines` | 以空格分隔标签与搜索词，回车直达目标网页或客户端深链（`bilibili://`、`taobao://`、Perplexity、GitHub 等）。 |
| 多语种单字词典标签 | `ご 木漏れ日`<br>`ㅈ 설렘` / `ㄱ 깍두기`<br>`б вдохновение` | 原生支持非 ASCII 单字符标签，免切英文键盘直接查 goo 日语、Naver 韩语或 BKRS 俄语词典。 |
| `{关键词}-{筛选词}` | `Compose 性能-g`<br>`机械键盘-tb` | 在搜索词后输入连字符 `-`，在当前卡片内即时筛选匹配的搜索引擎按钮。 |
| 数学表达式计算 (`exp4j`) | `(128+256)*0.85`<br>`2^10 + sin(30)` | 本地计算四则、幂运算、括号与三角函数，自动兼容中文全角括号与 `×` / `÷`，点击结果直接复制。 |
| 无标签智能微路由 (`< 0.04 ms`) | `懐かしい` / `안녕하세요`<br>`BV1xx411c7mD` / `SF1357924680123`<br>`100 美元等于多少人民币` | `LocalIntentRouter` 免联网识别外语词条、B 站 `BV` 号、快递单号、淘口令与离线汇率及物理单位换算，固定展示在 `40 dp` 槽位（`CLS = 0.0`，常规网页搜索误劫持率 `0.0%`）。 |
| 应用拼音检索与解冻直启 | `w` / `wx`<br>`雹` / `冰盒` | 基于 16 组合多音字持久化增量索引（`1.5 ms`）与 Frecency 频次活跃度排序；已停用或冻结应用可一键调用雹（`com.aistra.hail`）或冰盒（`com.catchingnow.icebox`）解冻并启动。 |
| 剪切板与下拉手势 | 单个空格 ` ` | 输入单空格快速唤出剪切板链接或单号建议；列表顶部短下拉（`> 68 dp`）切换无建议纯净模式，长下拉（`> 145 dp`）收起浮层。 |

如需启用 `ai`、`gh`、`xhs`、`zh` 等扩展标签，可在 **设置 > 引擎与备份 > 现代扩展包** 中点击 **合并追加**，不会覆盖现有的 UTF-8 JSON `.sp` 搜索引擎配置。

系统级入口包含 5 款桌面搜索小部件（半透明、圆角浅色、圆角深色、经典卡片、Pixel 胶囊）、2 个控制中心快捷磁贴（`SSS` 与 `屏幕搜索`）、系统文本选中菜单 `PROCESS_TEXT`、`ACTION_ASSIST` 数字助理手势与 CameraX 实时扫码。

## 屏幕搜索与零弹窗截屏

触发「屏幕搜索」后，应用截取单帧画面并在端侧完成离线 OCR，`VisualTargetRanker` 在 `0.14 ms` 内滤除状态栏、手势条、底栏与广告横幅噪声，以金色边框高亮前 3 个核心目标（如驿站取件码、快递单号、收货地址）并在底部给出复制或深链直达按钮；画面其余文字框仍可自由点选，并支持原生 ICU 分词（含 14 类实体边界保护）。

### Android 13 及更高版本开启零弹窗截屏

Android 13 起对侧载安装的 APK 默认启用「受限制的设置」保护。未开启单帧截屏服务时，屏幕搜索会自动回退至标准 `MediaProjection` 接口（每次截屏需点按系统三步确认框）。按以下两步即可开启 `68 ms` 零弹窗截屏通道：

1. 打开系统 **设置 > 应用 > Sunami Super Search**，点击右上角更多菜单（部分系统位于应用详情页最底部），勾选 **允许受限制的设置**。
2. 打开系统 **设置 > 无障碍 > 已下载的应用**，开启 SSS 零弹窗屏幕取词服务。

> [!IMPORTANT]
> 该服务在无障碍配置中显式固定 `android:accessibilityEventTypes=""` 且 `android:canRetrieveWindowContent="false"`，不订阅任何系统界面事件，也不具备读取窗口控件树的能力。日常后台 0.0% CPU 与电量开销，仅在你主动点击「屏幕搜索」的瞬间截取单帧画面供本地 OCR 使用。

## 实测性能

![Sunami Super Search v1.3.0 实测性能基准](assets/benchmarks.svg)

| 评测指标 | 冷重建或全量扫描基线 | SSS v1.3.0 实测值 | 关键机制 |
| --- | --- | --- | --- |
| 日常热唤醒延迟 (`WaitTime`) | `678.0 ms` | `5.5 ms`（静置 60 秒后 `4.0 ms`） | `moveTaskToBack(true)` 常驻保活（`excludeFromRecents="true"`）+ 分级图标缓存修剪，后台 `0.0%` CPU |
| 应用拼音索引加载 | `320.0 ms` | `1.5 ms` | `app_index_v1.json` 持久化缓存，未变更应用 0 次重复解析 |
| 本地智能微路由 (`LocalIntentRouter`) | 仅显式前缀触发 | `0.036 ms`（均值 `36.2 µs`） | 100 题评测集精确率 100%、误劫持率 `0.0%`，固定 `40 dp` 槽位 `CLS = 0.0` |
| 屏幕取词截屏就绪 | `534.0 ms` + 3 步系统弹窗 | `68.0 ms` + 0 弹窗 | 透明窗口自隐藏后调用 `AccessibilityService.takeScreenshot` 单帧直出 |
| 视觉焦点排序 (`VisualTargetRanker`) | 满屏 30 至 50 框无主次 | `0.14 ms`（均值 `143.6 µs`） | 自动滤除 74.2% 状态栏与广告噪声，12 类真实杂乱界面 Top-1 命中 12/12 |
| 安装包体积 (`arm64-v8a`) | `67.61 MiB` | `23.05 MiB` (`bundled`) / `4.57 MiB` (`gms`) | R8 Full Mode + ABI 分包 + 资源压缩，剥离 `MlKitInitProvider` 冷启动省 `11.7 MB` 内存 |

## 执行流水线

主搜索进程在冷启动与日常文字检索期间不加载任何 ML Kit 或 CameraX 原生库，仅在进入屏幕取词或扫码界面时按需单次初始化（`MlKitLazyInit`）。

![Sunami Super Search 本地执行流水线](assets/pipeline.svg)

```mermaid
flowchart LR
  subgraph Entry["系统唤起入口"]
    E1["5 款桌面小部件与 2 个快捷磁贴"]
    E2["划词 PROCESS_TEXT 与 ACTION_ASSIST"]
    E3["屏幕搜索磁贴与 CameraX 扫码"]
  end

  subgraph TextPath["确定性文字流水线 (0 云端请求)"]
    T0["SearchActivity 常驻浮层 (5.5 ms 热唤醒)"]
    T1["前缀标签与后缀内联引擎筛选"]
    T2["LocalIntentRouter 微路由 (0.036 ms, CLS 0.0)"]
    T3["exp4j 表达式计算器"]
    T4["增量拼音索引与 Frecency 排序 (1.5 ms)"]
  end

  subgraph VisionPath["按需离线视觉流水线 (MlKitLazyInit)"]
    V0["单帧零弹窗截屏 (68 ms) 或相册选图"]
    V1["离线 OCR 与条码解析"]
    V2["VisualTargetRanker 前三焦点排序 (0.14 ms)"]
    V3["原生 ICU 分词 (14 类实体保护)"]
  end

  subgraph Target["端侧直达动作"]
    A1["Custom Tabs 网页或客户端深链"]
    A2["直接启动或雹与冰盒解冻启动"]
    A3["一键复制取件码、单号、算式结果"]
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
