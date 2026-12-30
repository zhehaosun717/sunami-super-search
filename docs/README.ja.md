# Sunami Super Search (SSS)

[English](../README.md) | [简体中文](README.zh-CN.md) | **日本語** | [한국어](README.ko.md)

Android向けのローカル完結型フローティング検索・オフライン画面OCRツールです。
ホーム画面のウィジェットやクイック設定タイルから5.5 msで起動し、タグ検索、アプリ索引、数式計算、画面内の文字認識まですべて端末内で処理します。クラウドへの通信は発生しません。

![Sunami Super Search 概要](assets/hero.png)

## インストール

[GitHub Releases](https://github.com/zhehaosun717/sunami-super-search/releases/latest) から署名済みの `arm64-v8a` APKをダウンロードしてください。
2つのビルドは同じパッケージ名 `com.sunami.supersearch` と同一のリリース署名を持つため、いつでも上書き切り替えが可能です。
Android 9からAndroid 17（API 28から37）に対応しています。

| ビルド | ファイル名 | arm64-v8a サイズ | 選び方 |
| --- | --- | --- | --- |
| `bundled` | `sunami-super-search-1.3.0-bundled-arm64.apk` | `23.05 MiB` | オフラインOCRモデルとバーコード認識モデルをAPKに内蔵しています。Google Play開発者サービスに依存せず、インストール直後からオフラインで動作します。 |
| `gms` | `sunami-super-search-1.3.0-gms-arm64.apk` | `4.57 MiB` | Google Play開発者サービス経由でOCRモデルを共有します。GMS搭載端末向けの軽量版で、初回スキャン時にモデルを自動取得します。 |

## スクリーンショット

![Sunami Super Search v1.3.0 画面一覧](assets/screens.png)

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
| `{タグ} {検索語}` | `bl Geekerwan`<br>`tb GaN 充電器`<br>`ai Kotlin Coroutines` | タグの後に空白を入れると、指定した検索URLやアプリのディープリンク（`bilibili://`、`taobao://`、Perplexity、GitHubなど）を直接開きます。 |
| 非ASCII 1文字タグ | `ご 木漏れ日`<br>`ㅈ 설렘` / `ㄱ 깍두기`<br>`б вдохновение` | 英字キーボードへ切り替えずに、かな、ハングル、キリル文字の1文字タグからgoo国語辞典、Naver辞典、BKRS露中辞典を引けます。 |
| `{検索語}-{絞り込み}` | `Compose 性能-g`<br>`キーボード-tb` | 検索語の後ろにハイフン `-` を付けると、現在のカード内で一致する検索エンジンボタンを即座に絞り込みます。 |
| 数式計算 (`exp4j`) | `(128+256)*0.85`<br>`2^10 + sin(30)` | 四則演算、累乗、括弧、三角関数をローカルで計算します。全角括弧や `×` / `÷` も自動変換し、タップで結果をコピーします。 |
| タグなし自動判定 (`< 0.04 ms`) | `懐かしい` / `안녕하세요`<br>`BV1xx411c7mD` / `SF1357924680123`<br>`100 USD to CNY` / `5 ft 11 in to cm` | `LocalIntentRouter` が外国語語句、動画 `BV` 番号、配送伝票番号、単位換算をオフラインで判別し、高さ固定の `40 dp` バーに表示します（`CLS = 0.0`、通常検索の誤判定率 `0.0%`）。 |
| アプリ検索と凍結アプリの起動 | `w` / `wx`<br>`Hail` / `IceBox` | 差分キャッシュ済みのピンイン・頭文字索引（`1.5 ms`）を利用頻度（Frecency）順に表示します。無効化されたアプリもHail（`com.aistra.hail`）やIceBox（`com.catchingnow.icebox`）と連携してワンタップで解凍・起動できます。 |
| クリップボードとプル操作 | 空白1文字 ` ` | 空白を1つ入力すると直近のクリップボードURLや番号を提案します。リストを `68 dp` 以上引くと候補非表示、`145 dp` 以上引くとオーバーレイを閉じます。 |

`ai`、`gh`、`xhs`、`zh` などの追加タグを使う場合は、**設定 > エンジンとバックアップ > モダン拡張パック** から **マージ追加** を選択してください。既存のUTF-8 JSON `.sp` 設定を上書きせずに追加できます。

システム連携として、5種類のホームウィジェット（半透明、ライトピル、ダークピル、カード、Pixelバー）、2つのクイック設定タイル（`SSS` と `画面検索`）、テキスト選択メニュー `PROCESS_TEXT`、アシスタント起動 `ACTION_ASSIST`、CameraXバーコードスキャンを備えています。

## 画面検索と確認ダイアログなしキャプチャ

画面検索を実行すると1フレームだけ画面を取得し、端末内でオフラインOCRを実行したあと、`VisualTargetRanker` が `0.14 ms` でターゲットを順位付けします。
ステータスバー、ナビゲーションバー、広告バナーなどのノイズを除外し、上位3件（荷物受取コード、追跡番号、住所など）を金色の枠で強調して画面下部にコピーやディープリンクのボタンを表示します。画面上の全テキスト枠もそのままタップ選択でき、OS標準のICU分かち書き（14種の固有表現保護付き）で語句を切り出せます。

### Android 13以降で確認ダイアログなしキャプチャを有効にする手順

Android 13以降では、サイドロードしたAPKのユーザー補助スイッチに「制限付き設定」の保護がかかります。未有効時は標準の `MediaProjection` にフォールバックするため、毎回システムの確認ダイアログが表示されます。`68 ms` のゼロダイアログ取得を有効にするには次の2ステップを行います。

1. 端末の **設定 > アプリ > Sunami Super Search** を開き、右上のメニュー（機種によっては画面最下部）から **制限付き設定を許可** を有効にします。
2. 端末の **設定 > ユーザー補助 > ダウンロードしたアプリ** を開き、SSSのゼロポップアップ画面キャプチャサービスをオンにします。

> [!IMPORTANT]
> このユーザー補助サービスはマニフェストで `android:accessibilityEventTypes=""` と `android:canRetrieveWindowContent="false"` を明示的に固定しています。画面イベントの購読もウィンドウ構造ツリーの読み取りも一切行えません。待機中のCPU消費は0.0%で、あなたが画面検索を押した瞬間に1枚のビットマップを取得する目的だけに動作します。

## 実測ベンチマーク

![Sunami Super Search v1.3.0 実測ベンチマーク](assets/benchmarks.svg)

| 計測項目 | 従来の毎回再起動・全件走査 | SSS v1.3.0 実測値 | 主な仕組み |
| --- | --- | --- | --- |
| ホット復帰遅延 (`WaitTime`) | `678.0 ms` | `5.5 ms`（60秒待機後 `4.0 ms`） | `moveTaskToBack(true)` 常駐（`excludeFromRecents="true"`）と段階的アイコンキャッシュ解放、待機時CPU `0.0%` |
| アプリ索引の読み込み | `320.0 ms` | `1.5 ms` | `app_index_v1.json` 永続化キャッシュにより未変更パッケージの再解析を省略 |
| ローカル意図判定 (`LocalIntentRouter`) | 前置タグのみ | `0.036 ms`（平均 `36.2 µs`） | 100件テストセットで適合率100%、誤ハイジャック率 `0.0%`、固定 `40 dp` スロット（`CLS = 0.0`） |
| 画面キャプチャ完了まで | `534.0 ms` + 3段階ダイアログ | `68.0 ms` + ダイアログ 0回 | 透過オーバーレイ退避後に `AccessibilityService.takeScreenshot` で1フレーム直接取得 |
| 視覚フォーカス順位付け (`VisualTargetRanker`) | 30から50枠の並列表示 | `0.14 ms`（平均 `143.6 µs`） | 画面上下バーや広告ノイズを74.2%削減、実画面12種すべてでTop-1的中（12/12） |
| リリースAPKサイズ (`arm64-v8a`) | `67.61 MiB` | `23.05 MiB` (`bundled`) / `4.57 MiB` (`gms`) | R8 Full Mode、ABI分割、リソース圧縮、`MlKitInitProvider` 除去により起動メモリ `11.7 MB` 削減 |

## 実行パイプライン

メインの検索プロセスは、起動時や通常のテキスト検索中にML KitやCameraXのネイティブライブラリを一切読み込みません。画面検索またはバーコードスキャンを開いた時点で初めてオンデマンド初期化（`MlKitLazyInit`）が走ります。

![Sunami Super Search ローカル実行パイプライン](assets/pipeline.svg)

```mermaid
flowchart LR
  subgraph Entry["システム起動トリガー"]
    E1["5種のウィジェットと2種のクイック設定タイル"]
    E2["選択メニュー PROCESS_TEXT と ACTION_ASSIST"]
    E3["画面検索タイルと CameraX スキャン"]
  end

  subgraph TextPath["決定的テキスト処理系 (通信ゼロ)"]
    T0["SearchActivity 常駐オーバーレイ (5.5 ms 復帰)"]
    T1["前置タグと後置エンジン絞り込み"]
    T2["LocalIntentRouter (0.036 ms, CLS 0.0)"]
    T3["exp4j 数式計算"]
    T4["差分アプリ索引と Frecency 順 (1.5 ms)"]
  end

  subgraph VisionPath["オンデマンド視覚処理系 (MlKitLazyInit)"]
    V0["単一フレーム取得 (68 ms) または画像選択"]
    V1["オフラインOCRとバーコード解析"]
    V2["VisualTargetRanker 上位3件フォーカス (0.14 ms)"]
    V3["標準 ICU 分かち書き (14種の固有表現保護)"]
  end

  subgraph Target["ローカル実行アクション"]
    A1["Custom Tabs またはアプリ DeepLink"]
    A2["アプリ起動 / Hail・IceBox 解凍起動"]
    A3["受取コード・追跡番号・計算結果のコピー"]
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
