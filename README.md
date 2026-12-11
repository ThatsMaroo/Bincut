# BinCut 다운로드

2026년 12월 11일 기준입니다. [소스와 개발 안내](https://github.com/ThatsMaroo/Bincut/tree/main)에서 개발을 이어갈 수 있습니다.

| 파일 | 사용 방법 |
| --- | --- |
| [Android 1.1.1 APK](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-Android-1.1.1-arm64.apk) | Android 10 이상 ARM64 기기에 설치합니다. 기존 1.1.0과 같은 앱 ID와 디버그 서명을 사용합니다. |
| [Windows x64 ZIP](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-Windows-x64.zip) | 압축을 모두 풀고 BinCut.exe를 실행합니다. FFmpeg, OpenH264, 관련 라이선스가 포함되어 있습니다. |
| [Android 1.1.1 소스 ZIP](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-Android-1.1.1-source.zip) | 압축을 풀고 Android Studio에서 폴더를 엽니다. |

Android 1.1.1은 다섯 탭 화면을 원본 편집 엔진과 통합한 개발용 빌드입니다. APK 서명과 빌드를 확인했습니다. 실기기에서 편집과 저장은 아직 확인하지 못했습니다.

## 이전 버전

[archive](archive)에 Android 1.0.0과 1.1.0의 원본 APK를 각각 ZIP으로 보관했습니다. 이전 소스 ZIP과 초기 Python 편집기 두 버전도 이 폴더에 있습니다. 별도 설치용 [BinCut Lab](https://github.com/ThatsMaroo/Bincut/releases/tag/v1.1.0-lab.1)은 기존 릴리스에서 받으세요.

## 다운로드 확인

Windows PowerShell에서 아래 명령을 실행한 뒤 [SHA256SUMS.txt](SHA256SUMS.txt)의 해당 파일과 대조할 수 있습니다.

```powershell
Get-FileHash .\BinCut-Android-1.1.1-arm64.apk -Algorithm SHA256
```
