# BinCut Windows x64

[Windows 실행 패키지](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-Windows-x64.zip)를 한 폴더에 풀고 **BinCut.exe**를 실행합니다. Windows 10 또는 11의 64비트 버전과 .NET Framework 4.8이 필요합니다.

원본 영상을 끌어다 놓고 길이와 개수를 설정한 뒤 **자동 편집 시작**을 누르세요. 기본 출력 폴더는 내 동영상 아래의 `BinCut`입니다. 자세한 설정은 [사용법](BinCut_사용법.txt)에 있습니다.

## 소스에서 빌드하기

1. 이 폴더에서 `build.cmd`를 실행합니다. 설치된 .NET Framework 64비트 C# 컴파일러로 `BinCut.cs`를 빌드합니다.
2. 실행 패키지의 `ffmpeg.exe`와 `libopenh264.dll`을 빌드한 `BinCut.exe` 옆에 복사합니다. `bincut_icon.png`도 같은 위치에 둡니다.
3. FFmpeg와 OpenH264 관련 고지는 [FFmpeg 안내](FFmpeg_readme.txt), [FFmpeg 라이선스](LICENSE_ffmpeg.md), [OpenH264 라이선스](LICENSE_libopenh264)에 있습니다.

Windows 버전은 소리 크기와 음성 대역을 기준으로 구간을 고릅니다. 음성 인식과 번역 자막은 Android 앱에서 지원합니다.
