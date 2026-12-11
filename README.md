# BinCut

긴 영상에서 하이라이트를 골라 세로 숏폼으로 저장합니다. 영상 분석과 편집은 휴대폰이나 PC에서 처리합니다.

## 다운로드

| 기기 | 파일 | 설치와 실행 |
| --- | --- | --- |
| Android 10 이상 · ARM64 | **[BinCut 1.1.1 APK](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-Android-1.1.1-arm64.apk)** | APK를 열어 설치합니다. 기존 1.1.0과 앱 ID와 서명이 같은 개발용 빌드입니다. |
| Windows 10·11 · x64 | **[BinCut Windows ZIP](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-Windows-x64.zip)** | 폴더에 모두 풀고 `BinCut.exe`를 실행합니다. .NET Framework 4.8이 필요합니다. |

[Android 프로젝트 ZIP](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-Android-1.1.1-source.zip) · [모든 소스 받기](https://github.com/ThatsMaroo/Bincut/archive/refs/heads/main.zip) · [이전 버전과 SHA-256](https://github.com/ThatsMaroo/Bincut/tree/downloads)

## Android에서 첫 영상 만들기

1. 홈에서 **새 숏폼 만들기**를 누르거나 갤러리에서 영상을 선택합니다.
2. 편집에서 길이와 개수를 정합니다. 자동 자막을 켜면 음성 언어와 자막 언어를 고를 수 있습니다.
3. **스토리 구간 선택**에서 후보를 미리 보고 시작과 끝을 조정합니다. **선택 구간 렌더링**을 누르면 작품 탭에서 완성본을 볼 수 있습니다.

1.1.1은 원본 편집 엔진에 Lab에서 작업한 다섯 탭 화면을 적용한 버전입니다. [기존 Lab 1.1.0](https://github.com/ThatsMaroo/Bincut/releases/tag/v1.1.0-lab.1)은 별도 설치용 앱입니다. 1.1.1의 빌드와 서명은 확인했으며 실기기 편집은 아직 검증하지 않았습니다.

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
