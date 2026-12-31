# Sunami Super Search (SSS)

[English](../README.md) | [简体中文](README.zh-CN.md) | [日本語](README.ja.md) | **한국어**

Android용 로컬 플로팅 검색창 및 오프라인 화면 OCR 도구입니다.
홈 화면 위젯이나 빠른 설정 타일에서 5.5 ms 만에 열리며, 태그 라우팅, 앱 인덱싱, 수식 및 함수 그래프, 세계 시간, 화면 텍스트 인식이 모두 기기 내부에서 클라우드 요청 없이 실행됩니다.

![Sunami Super Search 개요](assets/hero.png)

## 설치 및 빌드 선택

[GitHub Releases](https://github.com/zhehaosun717/sunami-super-search/releases/latest)에서 서명된 `arm64-v8a` APK를 내려받으세요.
두 빌드는 동일한 패키지 이름(`com.sunami.supersearch`)과 동일한 릴리스 서명을 공유하므로 데이터를 유지한 채 언제든 덮어쓰기 전환이 가능합니다.
Android 9부터 Android 17(API 28부터 37)까지 지원합니다.

| 빌드 변형 | APK 파일명 | arm64-v8a 용량 | 권장 환경 |
| --- | --- | --- | --- |
| `bundled` | `sunami-super-search-1.4.0-bundled-arm64.apk` | `20.70 MiB` | 오프라인 한중일 및 영문 OCR 모델과 바코드 모델을 APK 내부에 포함합니다. Google Play 서비스 없이 설치 직후 완전 오프라인으로 동작합니다. |
| `gms` | `sunami-super-search-1.4.0-gms-arm64.apk` | `2.54 MiB` | Google Play 서비스를 통해 OCR 모델을 동적으로 공유합니다. Play 서비스가 탑재된 기기에 적합한 초경량 버전으로 첫 화면 스캔 시 모델을 받아옵니다. |

## v1.4.0 주요 변경점

- **5개 국어 UI 및 지역 맞춤형 첫 설치 기본 엔진**: 한국어(`ko`), 중국어 간체(`zh-CN`), 중국어 번체(`zh-TW`), 영어(`en`), 일본어(`ja`) 5개 언어를 컴파일 타임 검증으로 지원하며, Android 13 이상 시스템 앱 언어 설정과 앱 내 언어 전환기가 양방향 동기화됩니다. 신규 설치 시 기기 지역에 맞춰 기본 엔진을 자동 구성하며(`ko-KR`은 `NAVER` 기본 + `Daum` + `Naver 어학사전`, `zh-CN`은 `Bing cn.bing.com`, `ja-JP`는 `Google` + `Yahoo! JAPAN`, `en` 및 글로벌은 `Google` + `DuckDuckGo`), 기존 사용자의 저장된 `.sp` 엔진 목록은 절대 덮어쓰지 않습니다.
- **5종 인터랙티브 즉답 시각화 카드(`< 0.4 ms` 로컬 판별)**:
  - **품사별 컬러 키캡 사전 및 지연 로딩 TTS**: 품사별로 구분된 입체 키캡 배지와 발음 아이콘을 탭할 때만 초기화되는 단어 발음 재생(초기 구동 TTS 스레드 0개).
  - **인터랙티브 함수 그래프 플로터**: `sin(x)`, `1/x`, `tan(x)`, `f(x) = (x-2)(x+2)` 등 단일 변수 함수를 수직 점근선 분리와 함께 그리며, 좌우 드래그 시 영점과 극값에 햅틱과 함께 스냅됩니다(`linux`, `box` 등 일반 단어 오작동 `0.0%`).
  - **24시간 주야간 세계 시간 호라이즌**: 전 세계 50개 이상 도시와 시간대(`도쿄 시간`, `런던 시간`, `14:00 PST`)를 완전 오프라인으로 계산하여 내 기기 시각과 주야간 구간을 나란히 보여줍니다.
  - **이중 눈금 단위 환산 자**: 미터법과 야드파운드법 이중 눈금자, 어는점·체온·끓는점 온도 기준점, 2진/10진 저장 용량 막대 및 오프라인 참고 환율 계산을 제공합니다.
  - **색상 분석 및 WCAG 2.1 대비 카드**: `#HEX`, `rgb()`, `hsl()` 입력 시 명도 트랙과 흰색·검은색 배경 기준 WCAG 2.1 AA/AAA 명도 대비 등급을 즉시 표시합니다.
- **100 ms 임계 감쇠 스프링 모션 및 실시간 `{태그}` 캡슐**: RenderThread 스프링 진입 모션, Material 3 분할 제안 컨테이너, 입체 키캡 배지, 첫 화면 원탭 체험 칩, 1:1 커서 오프셋을 유지하는 브랜드 색상 인라인 태그 캡슐을 적용했습니다.
- **3모드 화면 검색 스포트라이트 및 텍스트 벽 없는 설정 화면**: 화면 검색 상단에서 `포커스`(상위 3개 대상 스포트라이트 컷아웃), `전체`, `히트맵`(4차원 중요도 히트맵 및 상하단 노이즈 제외선)을 즉시 전환할 수 있으며, 설정 화면에 2단계 마이크로 와이어프레임 접근성 가이드와 실시간 외관·위젯 5종 미리보기 무대를 탑재했습니다.

## 실제 실행 화면

![Sunami Super Search 실행 화면](assets/screens.png)

왼쪽부터 순서대로 `bl` 접두 태그를 통한 빌리빌리 딥링크 이동, 태그 없는 일본어 입력의 0.036 ms 로컬 의도 라우팅, 오프라인 화면 OCR의 택배 수령 코드 금색 포커스 강조, Material 3 설정 화면입니다.

<details>
<summary>1080x1920 원본 해상도 스크린샷 펼치기</summary>

| 플로팅 오버레이 및 접두 태그 | 로컬 의도 라우팅 (0.036 ms) | 오프라인 OCR 골든 포커스 | Material 3 설정 |
| :---: | :---: | :---: | :---: |
| <img src="assets/screen-01-overlay.png" alt="플로팅 오버레이 및 접두 태그" width="220" /> | <img src="assets/screen-02-smart.png" alt="로컬 의도 라우팅" width="220" /> | <img src="assets/screen-03-ocr-focus.png" alt="오프라인 OCR 골든 포커스" width="220" /> | <img src="assets/screen-04-settings.png" alt="Material 3 설정" width="220" /> |

</details>

## 단축 문법 및 로컬 라우팅

| 입력 방식 | 입력 예시 | 동작 설명 |
| --- | --- | --- |
| `{태그} {검색어}` | `n 성수동 맛집`<br>`yt Kotlin`<br>`ai Coroutines` | 태그 뒤에 공백을 입력하면 검색창 안에 브랜드 색상 캡슐이 켜지며 지정된 웹 검색 URL이나 앱 딥링크로 바로 연결합니다. |
| 비ASCII 단일 문자 태그 | `ㄱ 깍두기` / `ㅈ 설렘`<br>`ご 木漏れ日`<br>`б вдохновение` | 영문 키보드로 전환할 필요 없이 한글 자음(`ㄱ`, `ㅈ`), 일본어 가나, 키릴 단일 문자 태그로 Naver 어학사전, goo 일본어 사전, BKRS 사전을 즉시 검색합니다. |
| `{검색어}-{필터}` | `Compose 성능-g`<br>`키보드-cp` | 검색어 뒤에 하이픈(`-`)을 붙이면 현재 카드 안에서 일치하는 검색 엔진 칩만 즉시 필터링합니다. |
| 수식 계산 및 함수 그래프 (`exp4j`) | `(128+256)*0.85`<br>`sin(x)` / `1/x` | 사칙연산과 정수 `HEX` / `BIN` 진법 스트립을 표시하며, 변수 `x`가 포함된 수식은 영점과 극값 스냅을 지원하는 곡선 그래프를 그립니다. |
| 즉답 시각화 카드 (`< 0.4 ms`) | `도쿄 시간` / `14:00 PST`<br>`#FF6B4A` / `1735689600`<br>`5 ft 11 in to cm` | 24시간 세계 시간 막대, WCAG 2.1 색상 카드, Unix 타임스탬프 하루 진행률, 이중 눈금 환산 자를 목록 최상단에 즉시 렌더링합니다. |
| 무태그 스마트 라우팅 (`< 0.04 ms`) | `안녕하세요` / `懐かしい`<br>`BV1xx411c7mD` / `SF1357924680123`<br>`100 USD to CNY` | `LocalIntentRouter`가 외국어 단어, 동영상 `BV` 코드, 운송장 번호, 단위 및 오프라인 참고 환율 변환을 고정된 `40 dp` 슬롯에 표시합니다(`CLS = 0.0`, 일반 웹 검색 오작동률 `0.0%`). |
| 앱 검색 및 동결 앱 바로 실행 | `w` / `wx`<br>`Hail` / `IceBox` | 영구 증분 캐시 인덱스(`1.5 ms`)와 사용 빈도·최근성(Frecency) 점수로 앱을 정렬합니다. 비활성화된 앱도 Hail(`com.aistra.hail`) 또는 IceBox(`com.catchingnow.icebox`)와 연동해 원탭으로 해동 후 실행합니다. |
| 클립보드 및 2단계 당기기 제스처 | 공백 한 칸 ` ` | 공백 하나를 입력하면 최근 클립보드 링크나 송장 번호를 제안합니다. 목록을 `68 dp` 이상 당기면 순수 모드로 전환되고 `145 dp` 이상 당기면 창이 닫힙니다. |

지역별 엔진 프리셋 팩(`한국 (NAVER/Daum)`, `Global`, `日本 (Yahoo!/Weblio)`, `중국권`, `다국어 사전`)을 불러오려면 **설정 > 엔진 > 프리셋 팩 불러오기**에서 **병합 추가** 또는 **덮어쓰기**를 선택하세요. 기존 UTF-8 JSON `.sp` 백업 형식과 완벽히 호환됩니다.

시스템 진입점으로 홈 화면 위젯 5종(반투명, 둥근 라이트, 둥근 다크, 클래식 카드, Pixel 캡슐), 빠른 설정 타일 2종(`SSS`, `화면 검색`), 텍스트 선택 메뉴 `PROCESS_TEXT`, 디지털 어시스턴트 제스처 `ACTION_ASSIST`, CameraX 실시간 바코드 스캔을 제공합니다.

## 화면 검색 및 무팝업 캡처

화면 검색을 실행하면 단일 프레임을 캡처해 기기에서 오프라인 OCR을 수행한 뒤 `VisualTargetRanker`가 `0.14 ms` 만에 시각 대상을 순위화합니다.
상단 바에서 `포커스`(상위 3개 핵심 텍스트 스포트라이트 강조), `전체`, `히트맵`(4차원 중요도 히트맵) 모드를 전환할 수 있으며, 화면의 모든 텍스트 박스를 탭하여 네이티브 ICU 형태소 분할(14종 개체 경계 보호 포함)로 단어를 조합하거나 번역·복사할 수 있습니다.

### Android 13 이상에서 무팝업 화면 캡처 켜기

Android 13 이상에서는 사이드로드로 설치한 APK의 접근성 스위치에 기본적으로 '제한된 설정' 보호가 적용됩니다. 해당 서비스를 켜지 않으면 표준 `MediaProjection` 방식으로 자동 전환되어 매번 3단계 시스템 확인 팝업이 나타납니다. `68 ms` 무팝업 단일 프레임 캡처를 켜려면 아래 두 단계를 순서대로 진행하세요.

1. 시스템 **설정 > 애플리케이션 > Sunami Super Search**로 이동한 뒤 오른쪽 위 더보기 메뉴(일부 기기는 앱 정보 맨 아래)에서 **제한된 설정 허용**을 켭니다.
2. 시스템 **설정 > 접근성 > 설치된 앱**에서 SSS 무팝업 화면 캡처 서비스를 활성화합니다.

> [!IMPORTANT]
> 이 접근성 서비스는 매니페스트에 `android:accessibilityEventTypes=""` 및 `android:canRetrieveWindowContent="false"`를 명시적으로 고정합니다. 시스템 UI 이벤트를 전혀 구독하지 않으며 화면 뷰 계층 트리를 읽을 권한도 없습니다. 대기 중 CPU와 배터리 소모는 0.0%이며 사용자가 직접 화면 검색을 실행한 순간에만 단일 비트맵 한 장을 캡처합니다.

## 실측 벤치마크

![Sunami Super Search 실측 벤치마크](assets/benchmarks.svg)

| 측정 항목 | 기존 콜드 재시작 및 전체 스캔 | SSS v1.4.0 실측치 | 핵심 메커니즘 |
| --- | --- | --- | --- |
| 일상 핫 호출 지연 (`WaitTime`) | `678.0 ms` | `3.0 에서 5.5 ms` | `moveTaskToBack(true)` 상주 유지 + 100 ms RenderThread 스프링, 대기 CPU `0.0%` |
| 앱 인덱스 로드 | `320.0 ms` | `1.5 ms` | `app_index_v1.json` 영구 캐시로 변경되지 않은 패키지 재분석 생략 |
| 로컬 스마트 라우팅 및 즉답 카드 | 명시적 접두사만 동작 | `0.036 ms` (즉답 판별 `< 0.4 ms`) | 100문항 테스트셋 정밀도 100%, 오작동 납치율 `0.0%`, 고정 `40 dp` 슬롯(`CLS = 0.0`) |
| 120 Hz 함수 그래프 드래그 탐색 | 정적 숫자만 표시 | P95 `3.65 ms` (프레임 드롭 `0.0%`) | 특이점 안전 적응형 `exp4j` 샘플러 + Compose `Canvas` 특징점 스냅 |
| 화면 캡처 및 포커스 랭킹 | `534.0 ms` + 3단계 팝업 | `68.0 ms` + `0.14 ms` 랭킹 (팝업 `0`회) | `AccessibilityService.takeScreenshot` 단일 프레임 캡처 + 상하단 노이즈 74.2% 제거 |
| 릴리스 APK 용량 (`arm64-v8a`) | `67.61 MiB` | `20.70 MiB` (`bundled`) / `2.54 MiB` (`gms`) | R8 Full Mode, 압축 DEX 패키징, ABI 분할, 리소스 축소, `MlKitInitProvider` 제거 |

## 실행 파이프라인

메인 검색 프로세스는 콜드 스타트와 텍스트 검색 중에 ML Kit, CameraX, TTS 음성 서비스를 전혀 로드하지 않습니다. 비전 라이브러리는 화면 검색이나 바코드 스캐너를 열 때만 온디맨드로 한 번 초기화(`MlKitLazyInit`)되며, `LazyWordPronouncer`는 사전 카드의 발음 아이콘을 탭할 때만 `TextToSpeech`를 바인딩합니다.

![Sunami Super Search 로컬 실행 파이프라인](assets/pipeline.svg)

```mermaid
flowchart LR
  subgraph Entry["시스템 호출 진입점"]
    E1["위젯 5종 및 빠른 설정 타일 2종"]
    E2["텍스트 선택 PROCESS_TEXT 및 ACTION_ASSIST"]
    E3["화면 검색 타일 및 CameraX 스캔"]
  end

  subgraph TextPath["결정론적 텍스트 경로 (클라우드 요청 0)"]
    T0["SearchActivity 상주 오버레이 (3 에서 5.5 ms 호출)"]
    T1["인라인 태그 캡슐 및 접미 엔진 필터"]
    T2["LocalIntentRouter (0.036 ms, CLS 0.0)"]
    T3["InlineFactVisualizer (함수 그래프, 세계 시간, 눈금자, WCAG)"]
    T4["증분 앱 인덱스 및 Frecency 정렬 (1.5 ms)"]
  end

  subgraph VisionPath["온디맨드 비전 경로 (MlKitLazyInit)"]
    V0["단일 프레임 무팝업 캡처 (68 ms) 또는 갤러리"]
    V1["오프라인 OCR 및 바코드 디코딩"]
    V2["3모드 포커스 스포트라이트 및 중요도 히트맵 (0.14 ms)"]
    V3["네이티브 ICU 형태소 분할 (14종 개체 보호)"]
  end

  subgraph Target["로컬 실행 동작"]
    A1["브라우저 폴백 워터폴, Custom Tabs 또는 앱 딥링크"]
    A2["앱 즉시 실행 / Hail 및 IceBox 해동 실행"]
    A3["수령 코드, 함수 좌표, 세계 시간, 계산 결과 원탭 복사"]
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

## 소스에서 빌드하기

요구 사항:

- JDK 17 (Kotlin `2.3.20` 툴체인)
- Android SDK (`compileSdk = 36`, `minSdk = 28`)
- 저장소에 포함된 Gradle Wrapper 사용 (별도 Gradle 설치 불필요)

별도의 서명 키 환경 변수가 없어도 자동으로 디버그 서명으로 폴백되며 단위 테스트, Release Lint, 두 빌드 변형 APK 생성을 바로 실행할 수 있습니다.

```bash
git clone https://github.com/zhehaosun717/sunami-super-search.git
cd sunami-super-search

./gradlew testBundledDebugUnitTest testGmsDebugUnitTest \
          lintVitalBundledRelease lintVitalGmsRelease \
          assembleBundledRelease assembleGmsRelease
```

Windows PowerShell:

```powershell
.\gradlew.bat testBundledDebugUnitTest testGmsDebugUnitTest lintVitalBundledRelease lintVitalGmsRelease assembleBundledRelease assembleGmsRelease
```

생성된 APK는 `app/build/outputs/apk/{bundled,gms}/release/` 아래에 `arm64-v8a` 및 `x86_64`별로 출력됩니다. APK Signature Scheme v1 / v2 / v3 정식 릴리스 서명을 적용하려면 `SSS_KEYSTORE_PATH`, `SSS_KEYSTORE_PASSWORD`, `SSS_KEY_ALIAS`, `SSS_KEY_PASSWORD` 환경 변수를 설정하세요.

## 라이선스

MIT 라이선스를 따릅니다. 자세한 내용은 [LICENSE](../LICENSE)를 참고하세요.
