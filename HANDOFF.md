# BinCut 작업 기록과 적용 방법

## 현재 개발 기준

**2026년 12월 13일 · 1.2.0** [Android](android)와 [Windows](windows)에 롱폼 정리를 추가했습니다. Android Studio에서는 android 폴더를 엽니다. Windows 빌드에는 LongForm.cs가 필요합니다.

| 버전 | 보관한 자료 |
| --- | --- |
| 1.2.0 | 롱폼 정리, 정지 화면 감지와 구간 선택, 음량 보호 옵션 |
| [Android 1.0.0](https://github.com/ThatsMaroo/Bincut/tree/b179de438d9055d2b1fa5428400bb01bcb09f81c/android) | 초기 Android 프로젝트와 [Windows 초기 편집기](archive/windows) |
| [Android 1.1.0](https://github.com/ThatsMaroo/Bincut/tree/6b29c132cda0b62ef86f785ead2b59ba8788f5fc/android) | Lab 화면을 적용하기 전의 원본 프로젝트와 Windows x64 소스 |
| Android 1.1.1 | 원본 편집 엔진과 Lab 화면을 결합했습니다. 앱 ID는 `com.bincut.app`, 버전 코드는 3입니다. 설치 파일의 DEX와 네이티브 라이브러리를 압축했습니다. |

[설치 파일 보관소](https://github.com/ThatsMaroo/Bincut/tree/downloads)에서 최신 설치본과 이전 Android 빌드를 받을 수 있습니다. 개인별 SDK 경로와 키스토어는 별도로 관리합니다.

## 작업 이력

| 날짜 | 진행 내용 |
| --- | --- |
| 2026년 12월 9일 | 초기 APK를 살펴보고 영상 자막 합성, 음성 모델 다운로드 안내와 재시도, 뒤로가기, 안전 여백과 하단 버튼 고정을 개선 항목으로 정리했습니다. |
| 12월 10일 | 새로 받은 1.1.0 APK에서 `CaptionOverlay`, 선택 구간별 음성 인식, 모델 다운로드 진행과 재시도 코드를 확인했습니다. 이 편집 엔진에 새 화면을 연결해 독립 설치용 Lab APK를 만들었습니다. |
| 12월 11일 | 원본 프로젝트에 적용할 Java 도구와 작업 기록을 정리했습니다. GitHub의 기존 UI 자료와 통합하고, 중복되는 구버전은 이전 커밋에서 볼 수 있게 정리했습니다. |

## 화면별 변경 사항

| 화면 | 동작 |
| --- | --- |
| 첫 실행 | 동영상 접근을 요청하는 이유를 한 번 설명합니다. 건너뛰면 파일 선택기로 편집을 시작할 수 있습니다. |
| 홈 | 새 숏폼 만들기와 최근 작업을 보여 줍니다. 오른쪽 위에서 원본을 공유합니다. 반복되던 스토리 바로가기, 광고 자리와 홍보 문구를 없앴습니다. |
| 갤러리 | 원본을 선택합니다. 일부 영상만 허용했다면 대상을 바꿀 수 있습니다. 권한이 없어도 탭을 열 때마다 시스템 권한 창이 나타나지 않습니다. |
| 편집 | 길이·개수·자동 자막을 먼저 보여 줍니다. 자막을 켜면 음성 언어와 자막 언어가 나타납니다. 제목·배지·크레딧과 장면 추천 기준은 펼쳐서 수정합니다. |
| 작품 | 완성본을 재생합니다. 각 항목의 점 세 개 버튼에서 공유하거나 다시 편집합니다. |
| 더보기 | **MY**에는 기본 크레딧과 저장 위치를, **설정**에는 동영상 접근·글자 크기·앱 정보를 배치했습니다. 최근 편집 오류가 있으면 앱 정보에서 기록을 저장할 수 있습니다. |

화면 글자는 휴대폰 글자 크기 설정을 따릅니다. 큰 글자나 좁은 화면에서는 항목 이름과 값을 위아래로 배치합니다. 영상에 렌더링되는 자막 크기는 기존 설정을 따릅니다.

상태 표시줄, 카메라 홀, 하단 제스처 영역과 키보드를 고려해 여백을 계산합니다. 홈을 제외한 탭에는 뒤로가기 버튼을 두고 **스토리 구간 선택**은 스크롤 영역 아래에 고정했습니다.

## 원본 프로젝트에 적용하기

아래 절차는 **화면을 적용하기 전의 1.1.0 사본**에서 변경 과정을 재현할 때만 사용합니다.

1. BinCut 1.1.0을 빌드한 원래 Android Studio 프로젝트를 준비하고 변경 사항을 저장합니다. 적용 대상은 `com.bincut.app.MainActivity`입니다.
2. 이 저장소의 [android-ui](android-ui) 폴더에서 PowerShell을 엽니다. JDK 17 이상으로 아래 명령을 실행합니다. 예시 경로를 원래 프로젝트 폴더나 `MainActivity.java` 경로로 바꾸세요.

```powershell
java "-Dfile.encoding=UTF-8" .\ApplyBinCut.java "D:\AndroidStudioProjects\BinCut"
```

Android Studio에 포함된 Java를 쓰는 경우 아래 명령으로 실행할 수 있습니다.

```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\java.exe" "-Dfile.encoding=UTF-8" .\ApplyBinCut.java "D:\AndroidStudioProjects\BinCut"
```

3. 도구가 원본 옆에 `MainActivity.java.before-bincut-날짜-시간.bak`을 남기고 화면 진입부와 권한 콜백을 교체합니다. `BinCutUI.java.inc`는 클래스 내부에 삽입됩니다.
4. Android Studio에서 변경 내역을 확인하고 원래 프로젝트를 빌드합니다. 기존 BinCut을 업데이트할 때에는 원래 앱 ID와 서명 키를 사용합니다.

### 수동 병합과 복구

- 버전 차이가 있으면 `buildScreen`, `showTab`, `refreshHomeFeed`, `onRequestPermissionsResult`를 새 코드와 대조합니다. `onResume`, `onSaveInstanceState`, `onRestoreInstanceState`에 기존 처리가 있다면 각각 한 메서드에 합칩니다. 필요한 import는 [적용 도구](android-ui/ApplyBinCut.java)에서 확인할 수 있습니다.
- `requestVideoLibraryPermission`, `hasVideoLibraryPermission`, `queryVideos`, `startEditing`, `prepareCaptions`, `exportOne`, `CaptionOverlay`, `ProcessingService`에는 원래 1.1.0 구현을 사용합니다.
- 되돌리려면 이후 작성한 변경 사항을 먼저 보관하고 같은 폴더의 백업을 `MainActivity.java`로 복원합니다.

## Lab 제작 기록

[Lab 사전 릴리스](https://github.com/ThatsMaroo/Bincut/releases/tag/v1.1.0-lab.1)는 버전 1.1.0, 앱 ID `com.bincut.lab`, Android API 29 이상, arm64 전용입니다. 기존 앱과 다른 키로 서명한 개발용 패키지입니다. 원본 프로젝트를 보유한 경우 위의 소스 적용 절차를 사용하세요.

1. 입력 APK에서 `classes3.dex`를 추출했습니다. [컴파일용 선언](tools/lab/MainActivity.stub) 뒤에 [UI 코드](android-ui/BinCutUI.java.inc)와 클래스 닫는 중괄호를 붙여 임시 `MainActivity.java`를 만들었습니다. 이 선언 파일은 원본 Activity의 필드와 메서드 형식을 맞추는 용도입니다.
2. JDK 17의 `javac --release 8`과 Android SDK 35의 `android.jar`로 컴파일하고 D8의 최소 API를 29로 지정해 새 DEX를 만들었습니다.
3. [Merge.java](tools/lab/Merge.java)는 기존 DEX, 새 DEX, 출력 DEX 경로를 차례로 받아 화면 코드만 연결합니다. 사용한 의존성은 dexlib2 2.5.2, Guava 27.1-android, jsr305 3.0.2입니다.
4. [Repack.java](tools/lab/Repack.java)는 원본 APK, 병합 DEX, 출력 APK 경로를 받아 앱 이름과 패키지 식별자를 분리한 미서명 APK를 만듭니다. Android Build Tools 35에서 `zipalign -P 16 4`를 적용하고 별도 키로 서명했습니다.

Lab 패키지 정보와 파일 해시를 확인했습니다. 이후 1.1.1 작업에서 원본 Android 프로젝트에 화면을 적용하고 Gradle 빌드와 APK 서명 검증을 마쳤습니다. 실기기 실행은 아직 확인하지 못했습니다.

| 파일 | SHA-256 |
| --- | --- |
| 입력 `빈컷.apk` | `a07149a43870ac5a7518b40960e135593531a855741ee1a6459b524c4b50e207` |
| 배포 `BinCut-Lab-arm64.apk` | `9c2635b6979962d7a23e8c0b4e39ffb18d3cb4160dac10fe73344053ea3d5d83` |

## 실기기에서 확인할 순서

- [ ] 첫 실행 안내를 건너뛴 뒤 파일을 골라 편집합니다. 재실행해 안내가 반복되지 않는지 확인합니다.
- [ ] 동영상 전체 허용, 일부 허용, 거부 후 설정 변경을 살펴봅니다. 일부 허용은 Android 14 이상에서 확인합니다.
- [ ] 휴대폰 글자를 크게 바꾸고 탭 이름과 설정값, 카메라 홀과 제스처 여백을 확인합니다. 키보드가 닫힌 뒤 하단 버튼이 보이는지 확인합니다.
- [ ] 갤러리에서 고른 영상과 입력값이 탭 이동, 뒤로가기, 글자 크기 변경 이후에도 유지되는지 확인합니다.
- [ ] 말소리가 있는 영상으로 모델 다운로드와 재시도, 구간 인식, MP4 재생 시 자막 표시와 음성 동기화, SRT 저장과 공유를 확인합니다.

## 이전 자료

현재 Lab은 다섯 탭 구조입니다. [v2](ui/v2)는 북마크와 세 탭을 사용한 별도 시안입니다. 두 화면 구현을 한 프로젝트에 동시에 적용하지 마세요. 기존 `BinCutMore` 클래스와 겹치던 [v1 코드와 안내](https://github.com/ThatsMaroo/Bincut/tree/c8319d9f08db004e984dbfd63c034f75d1f59b19/ui/v1), [이전 APK 해시 목록](https://github.com/ThatsMaroo/Bincut/blob/c8319d9f08db004e984dbfd63c034f75d1f59b19/README.md)은 당시 커밋에서 열 수 있습니다.
