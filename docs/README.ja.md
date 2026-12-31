# Sunami Super Search (SSS)

[English](../README.md) | [简体中文](README.zh-CN.md) | **日本語** | [한국어](README.ko.md)

Android向けのローカル完結型フローティング検索・オフライン画面OCRツールです。
ホーム画面のウィジェットやクイック設定タイルから5.5 msで起動し、タグ検索、アプリ索引、数式・関数グラフ、世界時計、画面内の文字認識まですべて端末内で処理します。クラウド推論への通信は発生しません。

![Sunami Super Search 概要](assets/hero.png)

## インストール

[GitHub Releases](https://github.com/zhehaosun717/sunami-super-search/releases/latest) から署名済みの `arm64-v8a` APKをダウンロードしてください。
2つのビルドは同じパッケージ名 `com.sunami.supersearch` と同一のリリース署名を持つため、いつでも上書き切り替えが可能です。
Android 9からAndroid 17（API 28から37）に対応しています。

| ビルド | ファイル名 | arm64-v8a サイズ | 選び方 |
| --- | --- | --- | --- |
| `bundled` | `sunami-super-search-1.4.0-bundled-arm64.apk` | `20.70 MiB` | オフライン日中韓英OCRモデルとバーコード認識モデルをAPKに内蔵しています。Google Play開発者サービスに依存せず、インストール直後からオフラインで動作します。 |
| `gms` | `sunami-super-search-1.4.0-gms-arm64.apk` | `2.54 MiB` | Google Play開発者サービス経由でOCRモデルを共有します。GMS搭載端末向けの超軽量版で、初回スキャン時にモデルを自動取得します。 |

## v1.4.0 の新機能

- **5言語UIと地域最適化された初回既定エンジン**：日本語（`ja`）、簡体字中国語（`zh-CN`）、繁体字中国語（`zh-TW`）、英語（`en`）、韓国語（`ko`）の5言語UIを収録し、Android 13以降のOSアプリ言語設定とアプリ内スイッチャーで即時切り替えが可能です。新規インストール時は端末の地域に合わせて既定エンジンを自動設定し（`ja-JP` は `Google` + `Yahoo! JAPAN` + `Weblio 英和`、`ko-KR` は `NAVER`、`zh-CN` は `Bing cn.bing.com`、`en` などは `Google` + `DuckDuckGo`）、既存ユーザーの保存済み `.sp` 設定は一切上書きしません。
- **5種類のインタラクティブ直答カード（`< 0.4 ms` ローカル判定）**：
  - **品詞色分け辞書とオンデマンドTTS発音**：品詞ごとの立体キーバッジと、スピーカーボタン押下時のみ起動する単語読み上げ（起動時のTTSスレッド負荷ゼロ）。
  - **関数グラフプロッター**：`sin(x)`、`1/x`、`tan(x)`、`f(x) = (x-2)(x+2)` などの1変数関数を漸近線分離付きで描画し、左右ドラッグで零点や極値にスナップします（`linux` や `box` などの一般単語では誤作動 `0.0%`）。
  - **24時間昼夜ホライズン世界時計**：50以上の都市とタイムゾーンを完全オフラインで計算し（`ロンドン時間`、`ニューヨーク時間`、`14:00 PST`）、端末時刻との昼夜比較バーを表示します。
  - **2段目盛の単位換算スケール**：メートル法とヤード・ポンド法の並列ルーラー、氷点・体温・沸点の温度目盛、2進/10進ストレージ比較バー、オフライン参考為替レート。
  - **カラー解析とWCAG 2.1コントラストカード**：`#HEX`、`rgb()`、`hsl()` の明度バーと白黒背景に対するWCAG 2.1 AA/AAAコントラスト比を即時算出します。
- **100 ms 臨界減衰スプリングとライブ `{タグ}` ピル**：RenderThreadスプリングアニメーション、Material 3セグメント候補リスト、立体キーキャップ、ワンタップのお試しチップ、1:1カーソル位置を維持する検索欄内ブランド色タグピル。
- **3モード画面検索と文字壁ゼロの設定画面**：画面検索に `注目`（スポットライト切り抜き）、`全枠`、`熱度`（4次元顕著性ヒートマップ）切替を搭載。設定画面には2ステップのマイクロ図解ガイドとライブ外観・ウィジェット5種プレビュー台を備えています。

## スクリーンショット

![Sunami Super Search 画面一覧](assets/screens.png)

左から順に、`bl` 前置タグによるBilibiliディープリンク検索、タグなし日本語入力の0.036 msローカル判定、オフライン画面OCRによる受取番号の金枠ハイライト、Material 3設定画面です。

<details>
<summary>1080x1920 原寸スクリーンショットを展開</summary>

| フローティング検索と前置タグ | ローカル意図判定 (0.036 ms) | オフラインOCR金枠フォーカス | Material 3 設定画面 |
| :---: | :---: | :---: | :---: |
| <img src="assets/screen-01-overlay.png" alt="フローティング検索と前置タグ" width="220" /> | <img src="assets/screen-02-smart.png" alt="ローカル意図判定" width="220" /> | <img src="assets/screen-03-ocr-focus.png" alt="オフラインOCR金枠フォーカス" width="220" /> | <img src="assets/screen-04-settings.png" alt="Material 3 設定画面" width="220" /> |

</details>

## ショートカット構文とローカル判定

| 入力形式 | 入力例 | 動作 |
| --- | --- | --- |
| `{タグ} {検索語}` | `yj 京都 カフェ`<br>`yt Kotlin`<br>`ai Coroutines` | タグの後に空白を入れると検索欄内にブランド色のピルが点灯し、指定した検索URLやアプリのディープリンクを直接開きます。 |
| 非ASCII 1文字タグ | `ご 木漏れ日`<br>`ㅈ 설렘` / `ㄱ 깍두기`<br>`б вдохновение` | 英字キーボードへ切り替えずに、かな、ハングル、キリル文字の1文字タグからgoo辞書、Naver辞典、BKRS露中辞典を引けます。 |
| `{検索語}-{絞り込み}` | `Compose 性能-g`<br>`キーボード-amz` | 検索語の後ろにハイフン `-` を付けると、現在のカード内で一致する検索エンジンボタンを即座に絞り込みます。 |
| 数式計算と関数グラフ (`exp4j`) | `(128+256)*0.85`<br>`sin(x)` / `1/x` | 四則演算や整数の `HEX` / `BIN` 基数表示に加え、変数 `x` を含む関数は零点・極値スナップ付きの曲線グラフを描画します。 |
| 直答マイクロ可視化 (`< 0.4 ms`) | `ロンドン時間` / `14:00 PST`<br>`#FF6B4A` / `1735689600`<br>`5 ft 11 in to cm` | 24時間世界時計、WCAG 2.1カラーカード、Unixタイムスタンプ進行バー、単位換算目盛を最上段に即時表示します。 |
| タグなし自動判定 (`< 0.04 ms`) | `懐かしい` / `안녕하세요`<br>`BV1xx411c7mD` / `SF1357924680123`<br>`100 USD to CNY` | `LocalIntentRouter` が外国語語句、動画 `BV` 番号、配送伝票番号、単位換算をオフラインで判別し、高さ固定の `40 dp` バーに表示します（`CLS = 0.0`、通常検索の誤判定率 `0.0%`）。 |
| アプリ検索と凍結アプリの起動 | `w` / `wx`<br>`Hail` / `IceBox` | 差分キャッシュ済みのアプリ索引（`1.5 ms`）を利用頻度（Frecency）順に表示します。凍結されたアプリもHail（`com.aistra.hail`）やIceBox（`com.catchingnow.icebox`）経由でワンタップ起動できます。 |
| クリップボードと2段階プル操作 | 空白1文字 ` ` | 空白を1つ入力すると直近のクリップボードURLや番号を提案します。リストを `68 dp` 以上引くとシンプルモード切替、`145 dp` 以上引くとオーバーレイを閉じます。 |

地域別の検索エンジンセット（`日本 (Yahoo!/Weblio)`、`Global`、`한국 (NAVER/Daum)`、`中国圏`、`多言語辞書`）を追加する場合は、**設定 > エンジン > プリセット読込** から **追加統合** または **上書き置換** を選択してください。UTF-8 JSON `.sp` 形式と完全互換です。

システム連携として、5種類のホームウィジェット（半透明、丸角ライト、丸角ダーク、クラシック、Pixelピル）、2つのクイック設定タイル（`SSS` と `画面検索`）、テキスト選択メニュー `PROCESS_TEXT`、アシスタント起動 `ACTION_ASSIST`、CameraXバーコードスキャンを備えています。

## 画面検索と確認ダイアログなしキャプチャ

画面検索を実行すると1フレームだけ画面を取得し、端末内でオフラインOCRを実行したあと、`VisualTargetRanker` が `0.14 ms` でターゲットを順位付けします。
上部バーで `注目`（上位3件のスポットライト強調）、`全枠`、`熱度`（4次元顕著性ヒートマップ）を切り替えられ、すべてのテキスト枠をOS標準のICU分かち書き（14種の固有表現保護付き）で編集・検索できます。

### Android 13以降で確認ダイアログなしキャプチャを有効にする手順

Android 13以降では、サイドロードしたAPKのユーザー補助スイッチに「制限付き設定」の保護がかかります。未有効時は標準の `MediaProjection` にフォールバックするため、毎回システムの確認ダイアログが表示されます。`68 ms` のゼロダイアログ取得を有効にするには次の2ステップを行います。

1. 端末の **設定 > アプリ > Sunami Super Search** を開き、右上のメニュー（機種によっては画面最下部）から **制限付き設定を許可** を有効にします。
2. 端末の **設定 > ユーザー補助 > ダウンロードしたアプリ** を開き、SSSのゼロポップアップ画面キャプチャサービスをオンにします。

> [!IMPORTANT]
> このユーザー補助サービスはマニフェストで `android:accessibilityEventTypes=""` と `android:canRetrieveWindowContent="false"` を明示的に固定しています。画面イベントの購読もウィンドウ構造ツリーの読み取りも一切行えません。待機中のCPU消費は0.0%で、あなたが画面検索を押した瞬間に1枚のビットマップを取得する目的だけに動作します。

## 実測ベンチマーク

![Sunami Super Search 実測ベンチマーク](assets/benchmarks.svg)

| 計測項目 | 従来の毎回再起動・全件走査 | SSS v1.4.0 実測値 | 主な仕組み |
| --- | --- | --- | --- |
| ホット復帰遅延 (`WaitTime`) | `678.0 ms` | `3.0 から 5.5 ms` | `moveTaskToBack(true)` 常駐と100 ms RenderThreadスプリング、待機時CPU `0.0%` |
| アプリ索引の読み込み | `320.0 ms` | `1.5 ms` | `app_index_v1.json` 永続化キャッシュにより未変更パッケージの再解析を省略 |
| ローカル意図判定と直答カード | 前置タグのみ | `0.036 ms`（直答判定 `< 0.4 ms`） | 100件テストセットで適合率100%、誤ハイジャック率 `0.0%`、固定 `40 dp` スロット（`CLS = 0.0`） |
| 120 Hz 関数グラフのドラッグ操作 | 静的な数値のみ | P95 `3.65 ms`（コマ落ち `0.0%`） | 漸近線対応 `exp4j` サンプラー + Compose `Canvas` 座標スナップ描画 |
| 画面キャプチャと順位付け | `534.0 ms` + 3段階ダイアログ | `68.0 ms` + `0.14 ms` 順位付け（ダイアログ `0`） | `AccessibilityService.takeScreenshot` 単一フレーム取得 + 74.2% UIノイズ除去 |
| リリースAPKサイズ (`arm64-v8a`) | `67.61 MiB` | `20.70 MiB` (`bundled`) / `2.54 MiB` (`gms`) | R8 Full Mode、圧縮DEXパッケージング、ABI分割、リソース圧縮、`MlKitInitProvider` 除去 |

## 実行パイプライン

メインの検索プロセスは、起動時や通常のテキスト検索中にML Kit、CameraX、TTS音声サービスを一切読み込みません。視覚ライブラリは画面検索やバーコードスキャンを開いた時点でオンデマンド初期化（`MlKitLazyInit`）され、`LazyWordPronouncer` は辞書の発音ボタンを押したときだけ `TextToSpeech` を起動します。

![Sunami Super Search ローカル実行パイプライン](assets/pipeline.svg)

```mermaid
flowchart LR
  subgraph Entry["システム起動トリガー"]
    E1["5種のウィジェットと2種のクイック設定タイル"]
    E2["選択メニュー PROCESS_TEXT と ACTION_ASSIST"]
    E3["画面検索タイルと CameraX スキャン"]
  end

  subgraph TextPath["決定的テキスト処理系 (クラウド通信ゼロ)"]
    T0["SearchActivity 常駐オーバーレイ (3 から 5.5 ms 復帰)"]
    T1["ライブタグピルと後置エンジン絞り込み"]
    T2["LocalIntentRouter (0.036 ms, CLS 0.0)"]
    T3["InlineFactVisualizer (関数グラフ・世界時計・換算目盛・WCAG)"]
    T4["差分アプリ索引と Frecency 順 (1.5 ms)"]
  end

  subgraph VisionPath["オンデマンド視覚処理系 (MlKitLazyInit)"]
    V0["単一フレーム取得 (68 ms) または画像選択"]
    V1["オフラインOCRとバーコード解析"]
    V2["3モード注目スポットライトと顕著性ヒートマップ (0.14 ms)"]
    V3["標準 ICU 分かち書き (14種の固有表現保護)"]
  end

  subgraph Target["ローカル実行アクション"]
    A1["ブラウザ自動フォールバック、Custom Tabs または DeepLink"]
    A2["アプリ起動 / Hail と IceBox 解凍起動"]
    A3["受取コード・座標・世界時刻・計算結果のワンタップコピー"]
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

## ソースからのビルド

必要環境：

- JDK 17（Kotlin `2.3.20` ツールチェーン）
- Android SDK（`compileSdk = 36`、`minSdk = 28`）
- 同梱のGradle Wrapper（Gradle本体の事前インストールは不要）

署名用の環境変数を設定しない場合は自動でデバッグ署名にフォールバックし、単体テスト、Release Lint、両フレーバーのAPKビルドをそのまま実行できます。

```bash
git clone https://github.com/zhehaosun717/sunami-super-search.git
cd sunami-super-search

./gradlew testBundledDebugUnitTest testGmsDebugUnitTest \
          lintVitalBundledRelease lintVitalGmsRelease \
          assembleBundledRelease assembleGmsRelease
```

Windows PowerShellの場合：

```powershell
.\gradlew.bat testBundledDebugUnitTest testGmsDebugUnitTest lintVitalBundledRelease lintVitalGmsRelease assembleBundledRelease assembleGmsRelease
```

生成されたAPKは `app/build/outputs/apk/{bundled,gms}/release/` に `arm64-v8a` と `x86_64` ごとに出力されます。APK Signature Scheme v1 / v2 / v3 でリリース署名する場合は、環境変数 `SSS_KEYSTORE_PATH`、`SSS_KEYSTORE_PASSWORD`、`SSS_KEY_ALIAS`、`SSS_KEY_PASSWORD` を設定してください。

## ライセンス

MITライセンスです。詳細は [LICENSE](../LICENSE) を参照してください。
