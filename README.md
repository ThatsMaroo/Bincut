# BinCut

긴 영상에서 하이라이트를 골라 숏폼을 만들거나, 멈춘 화면을 잘라 롱폼으로 저장합니다. 영상 분석과 편집은 휴대폰이나 PC에서 처리합니다.

## 다운로드

| 기기 | 파일 | 설치와 실행 |
| --- | --- | --- |
| Android 10 이상 · ARM64 | **[BinCut 1.2.0 APK](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-1.2.0-arm64.apk)** | APK를 열어 설치합니다. 기존 1.1.0과 앱 ID와 서명이 같은 개발용 빌드입니다. |
| Windows 10·11 · x64 | **[BinCut Studio 2.3 다운로드 도우미](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/Get-BinCut-Studio-2.3.cmd)** | 쓰기 가능한 폴더에 저장해 실행하세요. 완성된 ZIP을 모두 풀고 `BinCut Studio.exe` 또는 `YouTube.exe`를 엽니다. |
| Windows 이전 버전 | **[BinCut 1.2.0 Windows ZIP](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-1.2.0-Windows-x64.zip)** | 폴더에 모두 풀고 `BinCut.exe`를 실행합니다. .NET Framework 4.8이 필요합니다. |

[1.2.0 Android + Windows 소스 ZIP](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-1.2.0-source.zip) · [모든 소스 받기](https://github.com/ThatsMaroo/Bincut/archive/refs/heads/main.zip) · [이전 버전과 SHA-256](https://github.com/ThatsMaroo/Bincut/tree/downloads)

## Windows Studio 2.3

새 프로젝트는 15초씩 원본당 최대 10편을 추천합니다. BEST 모드는 발화, 음량 변화와 화면 움직임을 분석해 유사한 장면을 줄입니다. 실제 대사를 이용한 제목 추천과 구간 수정을 지원합니다.

[Studio 사용법](windows/Studio/README.md) · [YouTube 연결과 예약](windows/Studio/YouTube.md) · [Studio 2.3 소스 ZIP](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-Studio-2.3-Source.zip)

다운로드 도우미는 GitHub의 분할 파일 34개를 합쳐 같은 폴더에 ZIP을 만들고 SHA-256을 확인합니다. 설치나 관리자 권한은 필요하지 않습니다. Android는 기존 1.2.0을 사용하세요.

## 롱폼 정리 · Android와 Windows

1. 영상을 선택하고 **롱폼 정리**에서 정지 시간을 정합니다. 기본은 5초이며 3~120초까지 조절할 수 있습니다.
2. 대화가 담긴 장면을 보호하려면 **소리가 작은 구간만 정리**를 켜 두세요. 음량 기준이므로 조용한 대사는 후보에 포함될 수 있습니다. 게임 대기 화면처럼 일부만 움직이면 **작은 움직임 허용**을 사용하세요.
3. 분석 결과에서 잘라낼 구간만 체크하고 저장합니다. 정지 구간 양쪽에 1초씩 남기고 원본 화면 비율의 MP4를 새로 만듭니다.

## Android에서 첫 영상 만들기

1. 홈에서 **새 숏폼 만들기**를 누르거나 갤러리에서 영상을 선택합니다.
2. 편집에서 길이와 개수를 정합니다. 자동 자막을 켜면 음성 언어와 자막 언어를 고를 수 있습니다.
3. **스토리 구간 선택**에서 후보를 미리 보고 시작과 끝을 조정합니다. **선택 구간 렌더링**을 누르면 작품 탭에서 완성본을 볼 수 있습니다.

1.2.0 APK 빌드와 서명을 확인했습니다. Android 실기기 편집은 아직 확인하지 못했습니다.

## 다른 PC에서 개발 이어가기

```sh
git clone --single-branch --branch main https://github.com/ThatsMaroo/Bincut.git
```

| 경로 | 내용 |
| --- | --- |
| [android](android) | Android Studio에서 열 수 있는 전체 프로젝트. 최신 화면이 이미 적용되어 있습니다. |
| [windows](windows) | Windows 편집기 소스, 빌드 스크립트, 아이콘과 라이선스 문서 |
| [HANDOFF.md](HANDOFF.md) | 변경 기록, 이전 버전, 실기기 확인 항목 |
| [android-ui](android-ui) · [tools/lab](tools/lab) | 1.1.0 원본에 화면을 적용하는 도구와 Lab 패키징 기록 |
| [ui/v2](ui/v2) · [archive/windows](archive/windows) | 이전 화면 시안과 초기 Python·C# 편집기 |

실행 파일은 [downloads 브랜치](https://github.com/ThatsMaroo/Bincut/tree/downloads)에 모았습니다. 서명 키, 개인별 SDK 설정, 편집에 사용한 영상은 소스에 포함하지 않습니다.

## Android 자동 업데이트

[빌드 결과](https://github.com/ThatsMaroo/Bincut/actions/workflows/bincut.yml)에서 검사와 배포 성공 여부를 확인하세요. main의 android 폴더나 빌드 설정이 변경되면 Gradle 빌드, 단위 테스트 작업, Lint를 실행합니다. PR에서는 검사만 합니다. 실행 번호에 따라 1.1.x와 버전 코드가 증가하므로 번호가 건너뛸 수 있습니다.

첫 배포에 성공하면 [설치 파일 목록](https://github.com/ThatsMaroo/Bincut/tree/downloads)에 BinCut-latest.apk, SHA-256 파일과 Android-history.txt가 생깁니다. 이후 [최신 APK](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-latest.apk) 주소는 고정됩니다. 실패하면 이전 파일을 유지합니다. temporary-test-only는 임시 키를 사용하므로 업데이트용으로 설치하지 마세요.

### 기존 개발 키를 한 번 등록하기

1. 1.1.1을 만든 Windows PC에서 기본 Android 디버그 키를 사용했을 때만 [등록 도우미](tools/BinCut-Key.cmd)를 내려받습니다. 클립보드 기록과 동기화를 끄고 실행한 다음 Y를 누릅니다.
2. 열린 GitHub 저장소의 Actions secret 등록 화면에서 Name에 `BINCUT_DEBUG_KEYSTORE_BASE64`, Secret에 Ctrl+V를 입력하고 Add secret을 누릅니다. 키는 채팅이나 저장소에 올리지 마세요.
3. 도우미 창에서 Enter를 눌러 클립보드를 지운 다음 Actions에서 Run workflow → main → Run workflow를 누릅니다. 기본 키가 다르거나 없으면 원래 키를 찾아야 합니다. 기존 앱은 삭제하지 마세요.

이 과정은 개발용 APK에만 사용합니다. main에 반영하는 코드와 워크플로 변경은 키에 접근할 수 있으므로 신뢰할 수 있는 변경만 병합하세요.
