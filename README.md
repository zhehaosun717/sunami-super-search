# Sunami Super Search (SSS)

**English** | [简体中文](docs/README.zh-CN.md) | [日本語](docs/README.ja.md) | [한국어](docs/README.ko.md)

A local floating search bar and offline screen OCR tool for Android.
Tap a home widget or a Quick Settings tile to open it in 5.5 ms. Core routing, app indexing, math evaluation, and screen text recognition all run on the device without cloud requests.

![Sunami Super Search overview](docs/assets/hero.png)

## Install

Download a signed `arm64-v8a` APK from [GitHub Releases](https://github.com/zhehaosun717/sunami-super-search/releases/latest).
Both builds share the package name `com.sunami.supersearch` and the same release signature, so you can install one over the other at any time.
Requires Android 9 to 17 (API 28 to 37).

| Build | File | arm64-v8a size | When to pick it |
| --- | --- | --- | --- |
| `bundled` | `sunami-super-search-1.3.0-bundled-arm64.apk` | `23.05 MiB` | Includes offline CJK and Latin OCR plus barcode models inside the APK. Works right after sideloading with zero Google Play Services dependency. |
| `gms` | `sunami-super-search-1.3.0-gms-arm64.apk` | `4.57 MiB` | Shares OCR models through Google Play Services. Smaller download for phones with Play Services installed; models fetch on the first screen scan. |

## Screenshots

![Sunami Super Search v1.3.0 screens](docs/assets/screens.png)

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
| `{tag} {query}` | `bl Geekerwan`<br>`tb GaN charger`<br>`ai Kotlin Coroutines` | A space after a tag sends the query straight to an HTTPS search URL or an app deep link (`bilibili://`, `taobao://`, Perplexity, GitHub). |
| Single-character non-ASCII tags | `ご 木漏れ日`<br>`ㅈ 설렘` / `ㄱ 깍두기`<br>`б вдохновение` | Looks up goo Japanese, Naver Korean, or BKRS Russian dictionaries without switching to an English keyboard layout. |
| `{query}-{filter}` | `Compose perf-g`<br>`keyboard-tb` | A hyphen after the query filters matching engine chips inside the active card. |
| Math (`exp4j`) | `(128+256)*0.85`<br>`2^10 + sin(30)` | Evaluates arithmetic, powers, parentheses, and trigonometry locally. Converts full-width brackets and `×` or `÷` automatically. Tap to copy. |
| Untagged smart route (`< 0.04 ms`) | `懐かしい` / `안녕하세요`<br>`BV1xx411c7mD` / `SF1357924680123`<br>`100 USD to CNY` / `5 ft 11 in to cm` | `LocalIntentRouter` detects foreign script words, Bilibili `BV` IDs, parcel numbers, Taobao share codes, and unit conversions offline in a fixed `40 dp` bar (`CLS = 0.0`, `0.0%` false hijack on web queries). |
| App search and frozen apps | `w` / `wx`<br>`Hail` / `IceBox` | Searches a persistent 16-combination polyphone Pinyin index (`1.5 ms`) ranked by Frecency. Disabled apps unfreeze and launch in one tap through Hail (`com.aistra.hail`) or IceBox (`com.catchingnow.icebox`). |
| Clipboard and pull gestures | Single space ` ` | Typing one space offers recent clipboard links or tracking IDs. Pulling the list down past `68 dp` hides suggestions; pulling past `145 dp` closes the overlay. |

To add extra tags such as `ai`, `gh`, `xhs`, and `zh`, open **Settings > Engines and Backup > Modern Extension Pack** and tap **Merge**. Merging keeps your existing UTF-8 JSON `.sp` engine list intact.

System entry points include 5 home screen widgets (translucent, light pill, dark pill, classic card, Pixel bar), 2 Quick Settings tiles (`SSS` and `Screen Search`), the `PROCESS_TEXT` text selection action, the `ACTION_ASSIST` gesture, and a CameraX barcode scanner.

## Screen search and zero-popup capture

Screen search captures a single frame, runs offline OCR on the device, and ranks visual targets in `0.14 ms` (`VisualTargetRanker`).
Status bars, navigation bars, and ad banners are filtered out. The top 3 targets (such as parcel pickup codes, tracking numbers, or addresses) receive a golden frame and one-tap copy or deep-link chips at the bottom, while every other recognized text box stays tappable with native ICU word segmentation.

### Enabling zero-popup capture on Android 13 and newer

Android 13 and newer block accessibility switches for sideloaded APKs under Restricted Settings by default. Without this switch, screen search falls back to `MediaProjection`, which asks for system confirmation on every capture. To enable single-frame capture in `68 ms` with zero dialogs:

1. Open **Settings > Apps > Sunami Super Search**, open the top-right menu (or scroll to the bottom on some ROMs), and enable **Allow restricted settings**.
2. Open **Settings > Accessibility > Downloaded apps** and turn on the SSS zero-popup screen capture service.

> [!IMPORTANT]
> The capture service explicitly declares `android:accessibilityEventTypes=""` and `android:canRetrieveWindowContent="false"`. Android sends it zero UI events and blocks it from reading any window view hierarchy. It uses 0.0% CPU at rest and captures one bitmap only at the moment you trigger Screen Search.

## Measured benchmarks

![Sunami Super Search v1.3.0 measured benchmarks](docs/assets/benchmarks.svg)

| Metric | Cold or full-scan baseline | SSS v1.3.0 | Mechanism |
| --- | --- | --- | --- |
| Hot overlay wake (`WaitTime`) | `678.0 ms` | `5.5 ms` (`4.0 ms` after 60 s idle) | `moveTaskToBack(true)` resident task (`excludeFromRecents="true"`), tiered icon cache trimming, `0.0%` idle CPU |
| App Pinyin index load | `320.0 ms` | `1.5 ms` | Persistent `app_index_v1.json` cache; unchanged packages skip re-indexing |
| Local smart route (`LocalIntentRouter`) | Prefix-only | `0.036 ms` (`36.2 µs` mean) | 100% precision on 100-query test set, `0.0%` false hijack, fixed `40 dp` slot (`CLS = 0.0`) |
| Screen capture ready | `534.0 ms` + 3 dialogs | `68.0 ms` + 0 dialogs | On-demand `AccessibilityService.takeScreenshot` after transparent overlay hides itself |
| Visual focus ranker (`VisualTargetRanker`) | 30 to 50 unranked boxes | `0.14 ms` (`143.6 µs` mean) | Suppresses 74.2% chrome and ad noise; 12/12 Top-1 hit rate across 12 cluttered real screens |
| Release APK (`arm64-v8a`) | `67.61 MiB` | `23.05 MiB` (`bundled`) / `4.57 MiB` (`gms`) | R8 full mode, ABI splits, resource shrinking, and `MlKitInitProvider` stripped to save `11.7 MB` cold RAM |

## Execution pipeline

The main search process never loads ML Kit or CameraX native libraries during cold start or text search. Vision libraries initialize once on demand (`MlKitLazyInit`) only when you open Screen Search or the barcode scanner.

![Sunami Super Search local execution pipeline](docs/assets/pipeline.svg)

```mermaid
flowchart LR
  subgraph Entry["System triggers"]
    E1["5 widgets and 2 Quick Settings tiles"]
    E2["PROCESS_TEXT and ACTION_ASSIST"]
    E3["Screen Search tile and CameraX scan"]
  end

  subgraph TextPath["Deterministic text path (0 cloud calls)"]
    T0["SearchActivity resident overlay (5.5 ms wake)"]
    T1["Prefix tags and inline engine filter"]
    T2["LocalIntentRouter (0.036 ms, CLS 0.0)"]
    T3["exp4j math evaluator"]
    T4["Incremental Pinyin index and Frecency (1.5 ms)"]
  end

  subgraph VisionPath["On-demand vision path (MlKitLazyInit)"]
    V0["Single-frame capture (68 ms) or gallery image"]
    V1["Offline OCR and barcode decode"]
    V2["VisualTargetRanker top-3 focus (0.14 ms)"]
    V3["Native ICU word tokens (14 entity rules)"]
  end

  subgraph Target["Local actions"]
    A1["Custom Tabs URL or app deep link"]
    A2["App launch or Hail and IceBox unfreeze"]
    A3["One-tap copy for codes, tracking IDs, math"]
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
