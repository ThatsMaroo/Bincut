# BinCut 다운로드

[소스와 개발 안내](https://github.com/ThatsMaroo/Bincut/tree/main)에서 개발을 이어갈 수 있습니다.

| 파일 | 사용 방법 |
| --- | --- |
| [Windows Studio 2.3 다운로드](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/Get-BinCut-Studio-2.3.cmd) | 도우미를 저장해 실행하세요. ZIP을 모두 풀고 BinCut Studio.exe 또는 YouTube.exe를 실행합니다. |
| [Studio 2.3 소스 ZIP](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-Studio-2.3-Source.zip) | Studio 폴더의 build.cmd로 컴파일합니다. 실행에 필요한 엔진과 모델은 위 배포 ZIP에 있습니다. |
| [Android 1.2.0 APK](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-1.2.0-arm64.apk) | Android 10 이상 ARM64 기기에 설치합니다. 기존 1.1.0과 같은 앱 ID와 디버그 서명을 사용합니다. |
| [Windows 1.2.0 ZIP](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-1.2.0-Windows-x64.zip) | 압축을 모두 풀고 BinCut.exe를 실행합니다. FFmpeg, OpenH264, 관련 라이선스가 포함되어 있습니다. |
| [Android + Windows 1.2.0 소스 ZIP](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-1.2.0-source.zip) | 압축을 풀고 Android Studio에서 android 폴더를 엽니다. |

Android 1.2.0은 롱폼 정리를 추가한 개발용 빌드입니다. APK 서명과 빌드를 확인했습니다. 실기기에서 편집과 저장은 아직 확인하지 못했습니다.

## Windows Studio 2.3

다운로드 도우미는 [분할 파일 34개](Studio-2.3)를 내려받고 같은 폴더에 BinCut-Studio-2.3-Windows-x64.zip을 만듭니다. 관리자 권한과 별도 설치는 필요 없습니다. 이 브랜치를 통째로 내려받은 경우 같은 경로의 분할 파일을 사용합니다. 원본 ZIP의 SHA-256은 아래와 같습니다.

    a6b8d03fde79396ee5a1b36d8c6baad18e74e3254f653c2dda3332050c0dba7a

[사용 방법](https://github.com/ThatsMaroo/Bincut/blob/main/windows/Studio/README.md) · [YouTube 연결과 예약](https://github.com/ThatsMaroo/Bincut/blob/main/windows/Studio/YouTube.md)

## 이전 버전

Windows Studio [2.0](archive/BinCut-Studio-2.0-Source.zip), [2.1](archive/BinCut-Studio-2.1-Source.zip), [2.2](archive/BinCut-Studio-2.2-Source.zip)의 소스도 보관합니다.

[archive](archive)에 Android 1.0.0과 1.1.0의 원본 APK를 각각 ZIP으로 보관했습니다. 이전 소스 ZIP과 초기 Python 편집기 두 버전도 이 폴더에 있습니다. 별도 설치용 [BinCut Lab](https://github.com/ThatsMaroo/Bincut/releases/tag/v1.1.0-lab.1)은 기존 릴리스에서 받으세요.

## 다운로드 확인

Windows PowerShell에서 아래 명령을 실행한 뒤 [SHA256SUMS.txt](SHA256SUMS.txt)의 해당 파일과 대조할 수 있습니다.

```powershell
Get-FileHash .\BinCut-1.2.0-arm64.apk -Algorithm SHA256
```
