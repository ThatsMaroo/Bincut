# BinCut Studio 2.3 · Windows x64

[Studio 설치·사용법과 빌드 안내](Studio/README.md) · [WPF 소스](Studio/). 새 버전은 Studio 폴더의 build.cmd로 빌드합니다. 기존 1.2.0은 아래에 보존했습니다.

## BinCut 1.2.0 Windows x64

## 롱폼 정리

게임 대기 화면처럼 캐릭터나 배경이 조금씩 움직일 때는 [작은 움직임 허용]을 켜세요. 배경음이 계속 들리면 [소리가 작은 구간만 정리]를 끄고 대사가 포함된 구간은 목록에서 체크를 해제하세요.

원본과 저장 위치를 지정하고 **롱폼 정리**를 누릅니다. 최소 정지 시간은 3~120초로 설정할 수 있으며 기본값은 5초입니다. 정지 구간의 양쪽 1초씩은 남깁니다. **소리가 작은 구간만 정리**를 켜면 소리 크기를 기준으로 대화가 있는 장면을 보호합니다. 배경 음악도 감지되므로 필요하면 옵션을 끄고 후보를 확인하세요. 남길 구간의 체크를 해제한 후 저장하면 새 폴더에 MP4 한 편과 제외한 시간 목록이 만들어집니다.

[Windows 실행 패키지](https://github.com/ThatsMaroo/Bincut/raw/refs/heads/downloads/BinCut-Windows-x64.zip)를 한 폴더에 풀고 **BinCut.exe**를 실행합니다. Windows 10 또는 11의 64비트 버전과 .NET Framework 4.8이 필요합니다.

원본 영상을 끌어다 놓고 길이와 개수를 설정한 뒤 **자동 편집 시작**을 누르세요. 기본 출력 폴더는 내 동영상 아래의 `BinCut`입니다. 자세한 설정은 [사용법](BinCut_사용법.txt)에 있습니다.

## 소스에서 빌드하기

1. 이 폴더에서 `build.cmd`를 실행합니다. 설치된 .NET Framework 64비트 C# 컴파일러로 `BinCut.cs`와 `LongForm.cs`를 빌드합니다.
2. 실행 패키지의 `ffmpeg.exe`와 `libopenh264.dll`을 빌드한 `BinCut.exe` 옆에 복사합니다. `bincut_icon.png`도 같은 위치에 둡니다.
3. FFmpeg와 OpenH264 관련 고지는 [FFmpeg 안내](FFmpeg_readme.txt), [FFmpeg 라이선스](LICENSE_ffmpeg.md), [OpenH264 라이선스](LICENSE_libopenh264)에 있습니다.

Windows 버전은 소리 크기와 음성 대역을 기준으로 구간을 고릅니다. 음성 인식과 번역 자막은 Android 앱에서 지원합니다.
