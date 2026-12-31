# Sunami Super Search (SSS)

**English** | [简体中文](docs/README.zh-CN.md) | [日本語](docs/README.ja.md) | [한국어](docs/README.ko.md)

A local floating search bar and offline screen OCR tool for Android.
Tap a home widget or a Quick Settings tile to open it in 5.5 ms. Core routing, app indexing, math and function plotting, world time, and screen text recognition all run on the device without cloud requests.

![Sunami Super Search overview](docs/assets/hero.png)

## Install

Download a signed `arm64-v8a` APK from [GitHub Releases](https://github.com/zhehaosun717/sunami-super-search/releases/latest).
Both builds share the package name `com.sunami.supersearch` and the same release signature, so you can install one over the other at any time.
Requires Android 9 to 17 (API 28 to 37).

| Build | File | arm64-v8a size | When to pick it |
| --- | --- | --- | --- |
| `bundled` | `sunami-super-search-1.4.0-bundled-arm64.apk` | `20.70 MiB` | Includes offline CJK and Latin OCR plus barcode models inside the APK. Works right after sideloading with zero Google Play Services dependency. |
| `gms` | `sunami-super-search-1.4.0-gms-arm64.apk` | `2.54 MiB` | Shares OCR models through Google Play Services. Ultra-compact download for phones with Play Services installed; models fetch on the first screen scan. |

## What is new in v1.4.0

- **5 UI languages and region-adaptive first-install engines**: Complete compile-time-checked UI in Simplified Chinese (`zh-CN`), Traditional Chinese (`zh-TW`), English (`en`), Japanese (`ja`), and Korean (`ko`), with Android 13 and newer per-app language sync and an instant in-app language switcher. Fresh installs automatically seed regional primary engines (`zh-CN`: Bing `cn.bing.com`; `ko-KR`: NAVER; `ja-JP`: Google + Yahoo! JAPAN; `zh-TW` and `zh-HK`: Google + International Bing; `en` and global: Google + DuckDuckGo) without overwriting existing users' saved `.sp` providers.
- **5 interactive direct-answer cards (`< 0.4 ms` local detection)**:
  - **Visual dictionary and lazy TTS**: Structured color-coded part-of-speech keycap badges with on-demand word pronunciation (`0` startup TTS threads).
  - **Interactive function curve plotter**: Plots single-variable expressions such as `sin(x)`, `1/x`, `tan(x)`, and `f(x) = (x-2)(x+2)` with vertical-asymptote splitting, horizontal scrubbing, and haptic snap onto roots and local extrema (`0.0%` false trigger on words containing `x`).
  - **24-hour world time horizon**: Pure offline day-and-night horizon bar across 50+ global cities and timezones (`tokyo time`, `14:00 PST`, `ロンドン時間`, `도쿄 시간`).
  - **Dual-tick conversion scale**: Vernier-style metric and imperial ruler, temperature reference anchors, binary vs decimal storage bars, and offline reference FX estimates.
  - **Instant color and WCAG 2.1 card**: Parses `#HEX`, `rgb()`, and `hsl()` with an HSL lightness bar and WCAG 2.1 AA/AAA contrast ratios on white and black backgrounds.
- **100 ms critically-damped motion and live inline syntax pills**: RenderThread spring entrance, Material 3 segmented suggestion cards, tactile controller keycaps, playable quick-try recipe chips, and live `{tag} ` micro-pills with strict 1:1 cursor mapping.
- **3-mode Screen Search stage and zero-text-wall Settings**: Non-occluded Screen Search switcher (`Focus` spotlight cutouts, `Boxes`, and `Heat` salience X-Ray), 2-step micro-wireframe accessibility guide, live interactive overlay and 5-widget preview stage, and hardened IME/on-bar Search button execution across custom ROMs and frozen-app trampolines.

## Screenshots

![Sunami Super Search screens](docs/assets/screens.png)

From left to right: floating overlay routing a `bl` prefix query to Bilibili, untagged Japanese input routed locally in 0.036 ms, offline screen OCR highlighting a parcel pickup code in gold, and Material 3 settings.

<details>
<summary>Expand full-size 1080x1920 captures</summary>

| Floating overlay and prefix tag | Local intent bar (0.036 ms) | Offline OCR golden focus | Material 3 settings |
| :---: | :---: | :---: | :---: |
| <img src="docs/assets/screen-01-overlay.png" alt="Floating overlay and prefix tag" width="220" /> | <img src="docs/assets/screen-02-smart.png" alt="Local intent bar" width="220" /> | <img src="docs/assets/screen-03-ocr-focus.png" alt="Offline OCR golden focus" width="220" /> | <img src="docs/assets/screen-04-settings.png" alt="Material 3 settings" width="220" /> |

</details>

## Quick syntax and local routing

| Input | Example | What happens |
| --- | --- | --- |
| `{tag} {query}` | `bl Geekerwan`<br>`tb GaN charger`<br>`ai Kotlin Coroutines` | A space after a tag renders a live brand-colored micro-pill and sends the query straight to an HTTPS search URL or an app deep link (`bilibili://`, `taobao://`, Perplexity, GitHub). |
| Single-character non-ASCII tags | `ご 木漏れ日`<br>`ㅈ 설렘` / `ㄱ 깍두기`<br>`б вдохновение` | Looks up goo Japanese, Naver Korean, or BKRS Russian dictionaries without switching to an English keyboard layout. |
| `{query}-{filter}` | `Compose perf-g`<br>`keyboard-tb` | A hyphen after the query highlights the inline suffix and filters matching engine chips inside the active card. |
| Math and function plots (`exp4j`) | `(128+256)*0.85`<br>`sin(x)` / `1/x` | Evaluates arithmetic with integer `HEX` and `BIN` base strips, or plots interactive single-variable function curves with root and peak snapping. |
| Instant visual facts (`< 0.4 ms`) | `tokyo time` / `14:00 PST`<br>`#FF6B4A` / `1735689600`<br>`5 ft 11 in to cm` | Renders 24-hour world time horizons, WCAG 2.1 color cards, Unix timestamp day-progress timelines, and dual-tick unit scales right at the top of the card stack. |
| Untagged smart route (`< 0.04 ms`) | `懐かしい` / `안녕하세요`<br>`BV1xx411c7mD` / `SF1357924680123`<br>`100 USD to CNY` | `LocalIntentRouter` detects foreign script words, Bilibili `BV` IDs, parcel numbers, Taobao share codes, and unit conversions offline in a fixed `40 dp` bar (`CLS = 0.0`, `0.0%` false hijack on web queries). |
| App search and frozen apps | `w` / `wx`<br>`Hail` / `IceBox` | Searches a persistent 16-combination polyphone Pinyin index (`1.5 ms`) ranked by Frecency. Disabled apps unfreeze and launch in one tap through Hail (`com.aistra.hail`) or IceBox (`com.catchingnow.icebox`). |
| Clipboard and pull gestures | Single space ` ` | Typing one space offers recent clipboard links or tracking IDs. Pulling the list down past `68 dp` toggles Pure Mode; pulling past `145 dp` closes the overlay with a floating dual-threshold gauge. |

To switch regional engine presets (`CN Pack`, `Global`, `Japan`, `Korea`, `Multilingual Dicts`, or `Modern Web & AI`), open **Settings > Engines > Quick Preset Packs** and choose **Merge** or **Overwrite**. Merging keeps your existing UTF-8 JSON `.sp` engine list intact.

System entry points include 5 home screen widgets (translucent, round light, round dark, classic card, Pixel pill), 2 Quick Settings tiles (`SSS` and `Screen Search`), the `PROCESS_TEXT` text selection action, the `ACTION_ASSIST` gesture, and a CameraX barcode scanner.

## Screen search and zero-popup capture

Screen search captures a single frame, runs offline OCR on the device, and ranks visual targets in `0.14 ms` (`VisualTargetRanker`).
The top bar lets you switch between `Focus` (rounded spotlight cutouts over top-3 targets), `Boxes` (all recognized lines), and `Heat` (4D salience X-Ray with top 5.5% and bottom 94.0% chrome filter guides). Every recognized text box stays tappable with native ICU word segmentation.

### Enabling zero-popup capture on Android 13 and newer

Android 13 and newer block accessibility switches for sideloaded APKs under Restricted Settings by default. Without this switch, screen search falls back to `MediaProjection`, which asks for system confirmation on every capture. To enable single-frame capture in `68 ms` with zero dialogs:

1. Open **Settings > Apps > Sunami Super Search**, open the top-right menu (or scroll to the bottom on some ROMs), and enable **Allow restricted settings**.
2. Open **Settings > Accessibility > Downloaded apps** and turn on the SSS zero-popup screen capture service.

> [!IMPORTANT]
> The capture service explicitly declares `android:accessibilityEventTypes=""` and `android:canRetrieveWindowContent="false"`. Android sends it zero UI events and blocks it from reading any window view hierarchy. It uses 0.0% CPU at rest and captures one bitmap only at the moment you trigger Screen Search.

## Measured benchmarks

![Sunami Super Search measured benchmarks](docs/assets/benchmarks.svg)

| Metric | Cold or full-scan baseline | SSS v1.4.0 | Mechanism |
| --- | --- | --- | --- |
| Hot overlay wake (`WaitTime`) | `678.0 ms` | `3.0 to 5.5 ms` | `moveTaskToBack(true)` resident task (`excludeFromRecents="true"`), 100 ms RenderThread spring, `0.0%` idle CPU |
| App Pinyin index load | `320.0 ms` | `1.5 ms` | Persistent `app_index_v1.json` cache; unchanged packages skip re-indexing |
| Local smart route & visual facts | Prefix-only | `0.036 ms` (`< 0.4 ms` visual facts) | 100% precision on 100-query test set, `0.0%` false hijack, fixed `40 dp` slot (`CLS = 0.0`) |
| 120 Hz function curve scrubbing | Static text only | `3.65 ms` P95 (`0.0%` jank) | Singularity-safe adaptive `exp4j` sampler + pure Compose `Canvas` crosshair snap |
| Screen capture & focus ranker | `534.0 ms` + 3 dialogs | `68.0 ms` + `0.14 ms` rank (`0` dialogs) | On-demand `AccessibilityService.takeScreenshot` + 74.2% chrome noise suppression (12/12 Top-1 hit) |
| Release APK (`arm64-v8a`) | `67.61 MiB` | `20.70 MiB` (`bundled`) / `2.54 MiB` (`gms`) | R8 full mode, compressed DEX packaging, ABI splits, resource shrinking, and `MlKitInitProvider` stripped |

## Execution pipeline

The main search process never loads ML Kit, CameraX, or TTS services during cold start or text search. Vision libraries initialize once on demand (`MlKitLazyInit`) only when you open Screen Search or the barcode scanner, and `LazyWordPronouncer` binds `TextToSpeech` only when you tap the speaker icon on a dictionary card.

![Sunami Super Search local execution pipeline](docs/assets/pipeline.svg)

```mermaid
flowchart LR
  subgraph Entry["System triggers"]
    E1["5 widgets and 2 Quick Settings tiles"]
    E2["PROCESS_TEXT and ACTION_ASSIST"]
    E3["Screen Search tile and CameraX scan"]
  end

  subgraph TextPath["Deterministic text path (0 cloud calls)"]
    T0["SearchActivity resident overlay (3 to 5.5 ms wake)"]
    T1["Inline tag micro-pills and suffix filter"]
    T2["LocalIntentRouter (0.036 ms, CLS 0.0)"]
    T3["InlineFactVisualizer (plots, world time, ruler, WCAG)"]
    T4["Incremental Pinyin index and Frecency (1.5 ms)"]
  end

  subgraph VisionPath["On-demand vision path (MlKitLazyInit)"]
    V0["Single-frame capture (68 ms) or gallery image"]
    V1["Offline OCR and barcode decode"]
    V2["3-mode Focus spotlight and salience heatmap (0.14 ms)"]
    V3["Native ICU word tokens (14 entity rules)"]
  end

  subgraph Target["Local actions"]
    A1["Browser waterfall, Custom Tabs, or app deep link"]
    A2["App launch or Hail and IceBox unfreeze"]
    A3["One-tap copy for codes, coords, world time, math"]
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

## Build from source

Requirements:

- JDK 17 (Kotlin `2.3.20` toolchain)
- Android SDK with `compileSdk = 36` (`minSdk = 28`)
- Included Gradle Wrapper (no global Gradle install needed)

Clone and build both variants with unit tests and release lint checks (falls back to debug signing automatically when release keystore variables are unset):

```bash
git clone https://github.com/zhehaosun717/sunami-super-search.git
cd sunami-super-search

./gradlew testBundledDebugUnitTest testGmsDebugUnitTest \
          lintVitalBundledRelease lintVitalGmsRelease \
          assembleBundledRelease assembleGmsRelease
```

On Windows PowerShell:

```powershell
.\gradlew.bat testBundledDebugUnitTest testGmsDebugUnitTest lintVitalBundledRelease lintVitalGmsRelease assembleBundledRelease assembleGmsRelease
```

APKs are written to `app/build/outputs/apk/{bundled,gms}/release/`, split by `arm64-v8a` and `x86_64`. To sign a release build with APK Signature Scheme v1, v2, and v3, set `SSS_KEYSTORE_PATH`, `SSS_KEYSTORE_PASSWORD`, `SSS_KEY_ALIAS`, and `SSS_KEY_PASSWORD` in your environment.

## License

MIT. See [LICENSE](LICENSE).
