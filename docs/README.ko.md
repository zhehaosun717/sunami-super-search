# Sunami Super Search (SSS)

[English](../README.md) | [简体中文](README.zh-CN.md) | [日本語](README.ja.md) | **한국어**

Android용 로컬 플로팅 검색창 및 오프라인 화면 OCR 도구입니다.
홈 화면 위젯이나 빠른 설정 타일에서 5.5 ms 만에 열리며, 태그 라우팅, 앱 인덱싱, 수식 계산, 화면 텍스트 인식이 모두 기기 내부에서 네트워크 요청 없이 실행됩니다.

![Sunami Super Search 개요](assets/hero.png)

## 설치 및 빌드 선택

[GitHub Releases](https://github.com/zhehaosun717/sunami-super-search/releases/latest)에서 서명된 `arm64-v8a` APK를 내려받으세요.
두 빌드는 동일한 패키지 이름(`com.sunami.supersearch`)과 동일한 릴리스 서명을 공유하므로 데이터를 유지한 채 언제든 덮어쓰기 전환이 가능합니다.
Android 9부터 Android 17(API 28부터 37)까지 지원합니다.

| 빌드 변형 | APK 파일명 | arm64-v8a 용량 | 권장 환경 |
| --- | --- | --- | --- |
| `bundled` | `sunami-super-search-1.3.0-bundled-arm64.apk` | `23.05 MiB` | 오프라인 한중일 및 영문 OCR 모델과 바코드 모델을 APK 내부에 포함합니다. Google Play 서비스 없이 설치 직후 완전 오프라인으로 동작합니다. |
| `gms` | `sunami-super-search-1.3.0-gms-arm64.apk` | `4.57 MiB` | Google Play 서비스를 통해 OCR 모델을 동적으로 공유합니다. Play 서비스가 탑재된 기기에 적합한 경량 버전으로 첫 화면 스캔 시 모델을 받아옵니다. |

## 실제 실행 화면

![Sunami Super Search v1.3.0 실행 화면](assets/screens.png)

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
| `{태그} {검색어}` | `bl Geekerwan`<br>`tb GaN 충전기`<br>`ai Kotlin Coroutines` | 태그 뒤에 공백을 입력하면 지정된 웹 검색 URL이나 앱 딥링크(`bilibili://`, `taobao://`, Perplexity, GitHub 등)로 바로 연결합니다. |
| 비ASCII 단일 문자 태그 | `ㅈ 설렘` / `ㄱ 깍두기`<br>`ご 木漏れ日`<br>`б вдохновение` | 영문 키보드로 전환할 필요 없이 한글 자음(`ㅈ`, `ㄱ`), 일본어 가나, 키릴 단일 문자 태그로 Naver 사전, goo 일본어 사전, BKRS 사전을 즉시 검색합니다. |
| `{검색어}-{필터}` | `Compose 성능-g`<br>`키보드-tb` | 검색어 뒤에 하이픈(`-`)을 붙이면 현재 카드 안에서 일치하는 검색 엔진 칩만 즉시 필터링합니다. |
| 수식 계산기 (`exp4j`) | `(128+256)*0.85`<br>`2^10 + sin(30)` | 사칙연산, 거듭제곱, 괄호, 삼각함수를 로컬에서 계산합니다. 전각 괄호와 `×` / `÷` 기호를 자동 변환하며 탭 한 번으로 결과를 복사합니다. |
| 무태그 스마트 라우팅 (`< 0.04 ms`) | `안녕하세요` / `懐かしい`<br>`BV1xx411c7mD` / `SF1357924680123`<br>`100 USD to CNY` / `5 ft 11 in to cm` | `LocalIntentRouter`가 외국어 단어, 동영상 `BV` 코드, 운송장 번호, 단위 및 오프라인 기준 환율 변환을 고정된 `40 dp` 슬롯에 표시합니다(`CLS = 0.0`, 일반 웹 검색 오작동률 `0.0%`). |
| 앱 검색 및 동결 앱 바로 실행 | `w` / `wx`<br>`Hail` / `IceBox` | 영구 증분 캐시 인덱스(`1.5 ms`)와 사용 빈도·최근성(Frecency) 점수로 앱을 정렬합니다. 비활성화된 앱도 Hail(`com.aistra.hail`) 또는 IceBox(`com.catchingnow.icebox`)와 연동해 원탭으로 잠금 해제 후 실행합니다. |
| 클립보드 및 당기기 제스처 | 공백 한 칸 ` ` | 공백 하나를 입력하면 최근 클립보드 링크나 송장 번호를 제안합니다. 목록을 `68 dp` 이상 당기면 추천 숨김 모드로 전환되고 `145 dp` 이상 당기면 창이 닫힙니다. |

`ai`, `gh`, `xhs`, `zh` 등의 확장 태그를 추가하려면 **설정 > 엔진 및 백업 > 모던 확장 팩**에서 **병합 추가**를 누르세요. 기존 UTF-8 JSON `.sp` 엔진 목록을 덮어쓰지 않고 안전하게 합쳐집니다.

시스템 진입점으로 홈 화면 위젯 5종(반투명, 라이트 필, 다크 필, 클래식 카드, Pixel 바), 빠른 설정 타일 2종(`SSS`, `화면 검색`), 텍스트 선택 메뉴 `PROCESS_TEXT`, 디지털 어시스턴트 제스처 `ACTION_ASSIST`, CameraX 실시간 바코드 스캔을 제공합니다.

## 화면 검색 및 무팝업 캡처

화면 검색을 실행하면 단일 프레임을 캡처해 기기에서 오프라인 OCR을 수행한 뒤 `VisualTargetRanker`가 `0.14 ms` 만에 시각 대상을 순위화합니다.
상태 표시줄, 내비게이션 바, 광고 배너 노이즈를 자동으로 걸러내고 상위 3개 핵심 텍스트(택배 픽업 번호, 운송장 번호, 주소 등)를 금색 테두리로 강조하여 하단에 원탭 복사 및 딥링크 칩을 띄웁니다. 화면의 나머지 텍스트 박스도 모두 탭하여 선택할 수 있으며 네이티브 ICU 형태소 분할(14종 개체 경계 보호 포함)을 지원합니다.

### Android 13 이상에서 무팝업 화면 캡처 켜기

Android 13 이상에서는 사이드로드로 설치한 APK의 접근성 스위치에 기본적으로 '제한된 설정' 보호가 적용됩니다. 해당 서비스를 켜지 않으면 표준 `MediaProjection` 방식으로 자동 전환되어 매번 3단계 시스템 확인 팝업이 나타납니다. `68 ms` 무팝업 단일 프레임 캡처를 켜려면 아래 두 단계를 순서대로 진행하세요.

1. 시스템 **설정 > 애플리케이션 > Sunami Super Search**로 이동한 뒤 오른쪽 위 더보기 메뉴(일부 기기는 앱 정보 맨 아래)에서 **제한된 설정 허용**을 켭니다.
2. 시스템 **설정 > 접근성 > 설치된 앱**에서 SSS 무팝업 화면 캡처 서비스를 활성화합니다.

> [!IMPORTANT]
> 이 접근성 서비스는 매니페스트에 `android:accessibilityEventTypes=""` 및 `android:canRetrieveWindowContent="false"`를 명시적으로 고정합니다. 시스템 UI 이벤트를 전혀 구독하지 않으며 화면 뷰 계층 트리를 읽을 권한도 없습니다. 대기 중 CPU와 배터리 소모는 0.0%이며 사용자가 직접 화면 검색을 실행한 순간에만 단일 비트맵 한 장을 캡처합니다.

## 실측 벤치마크

![Sunami Super Search v1.3.0 실측 벤치마크](assets/benchmarks.svg)

| 측정 항목 | 기존 콜드 재시작 및 전체 스캔 | SSS v1.3.0 실측치 | 핵심 메커니즘 |
| --- | --- | --- | --- |
| 일상 핫 호출 지연 (`WaitTime`) | `678.0 ms` | `5.5 ms` (60초 대기 후 `4.0 ms`) | `moveTaskToBack(true)` 상주 유지(`excludeFromRecents="true"`), 아이콘 캐시 단계별 정리, 대기 CPU `0.0%` |
| 앱 인덱스 로드 | `320.0 ms` | `1.5 ms` | `app_index_v1.json` 영구 캐시로 변경되지 않은 패키지 재분석 생략 |
| 로컬 스마트 라우팅 (`LocalIntentRouter`) | 명시적 접두사만 동작 | `0.036 ms` (평균 `36.2 µs`) | 100문항 골든 테스트셋 정밀도 100%, 오작동 납치율 `0.0%`, 고정 `40 dp` 슬롯(`CLS = 0.0`) |
| 화면 캡처 준비 시간 | `534.0 ms` + 3단계 팝업 | `68.0 ms` + 팝업 0회 | 투명 오버레이 숨김 직후 `AccessibilityService.takeScreenshot` 단일 프레임 캡처 |
| 시각 포커스 랭킹 (`VisualTargetRanker`) | 30에서 50개 박스 무순서 나열 | `0.14 ms` (평균 `143.6 µs`) | 상하단 바 및 광고 노이즈 74.2% 제거, 12종 실제 복잡한 화면에서 Top-1 적중 12/12 |
| 릴리스 APK 용량 (`arm64-v8a`) | `67.61 MiB` | `23.05 MiB` (`bundled`) / `4.57 MiB` (`gms`) | R8 Full Mode, ABI 분할, 리소스 축소, `MlKitInitProvider` 제거로 초기 RAM `11.7 MB` 절감 |

## 실행 파이프라인

메인 검색 프로세스는 콜드 스타트와 텍스트 검색 중에 ML Kit이나 CameraX 네이티브 라이브러리를 전혀 로드하지 않습니다. 화면 검색이나 바코드 스캐너를 열 때만 온디맨드로 한 번 초기화(`MlKitLazyInit`)됩니다.

![Sunami Super Search 로컬 실행 파이프라인](assets/pipeline.svg)

```mermaid
flowchart LR
  subgraph Entry["시스템 호출 진입점"]
    E1["위젯 5종 및 빠른 설정 타일 2종"]
    E2["텍스트 선택 PROCESS_TEXT 및 ACTION_ASSIST"]
    E3["화면 검색 타일 및 CameraX 스캔"]
  end

  subgraph TextPath["결정론적 텍스트 경로 (클라우드 요청 0)"]
    T0["SearchActivity 상주 오버레이 (5.5 ms 호출)"]
    T1["접두 태그 및 접미 인라인 엔진 필터"]
    T2["LocalIntentRouter (0.036 ms, CLS 0.0)"]
    T3["exp4j 수식 계산기"]
    T4["증분 앱 인덱스 및 Frecency 정렬 (1.5 ms)"]
  end

  subgraph VisionPath["온디맨드 비전 경로 (MlKitLazyInit)"]
    V0["단일 프레임 무팝업 캡처 (68 ms) 또는 갤러리"]
    V1["오프라인 OCR 및 바코드 디코딩"]
    V2["VisualTargetRanker 상위 3개 포커스 (0.14 ms)"]
    V3["네이티브 ICU 형태소 분할 (14종 개체 보호)"]
  end

  subgraph Target["로컬 실행 동작"]
    A1["Custom Tabs 웹 또는 앱 딥링크"]
    A2["앱 즉시 실행 / Hail 및 IceBox 잠금 해제 실행"]
    A3["수령 코드, 운송장 번호, 계산 결과 원탭 복사"]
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
