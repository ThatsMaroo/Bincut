# BinCut

긴 동영상에서 하이라이트를 골라 자막이 있는 세로 숏폼으로 편집하는 Android 앱입니다. 이 저장소에서는 1.1.0용 화면 코드와 원본 프로젝트에 적용하는 도구, 개발 기록을 관리합니다.

**[BinCut Lab APK 받기](https://github.com/ThatsMaroo/Bincut/releases/tag/v1.1.0-lab.1)** · [변경 내역과 적용 방법](HANDOFF.md)

## 휴대폰에서 열기

릴리스의 **Assets**에서 `BinCut-Lab-arm64.apk`를 받습니다. Android 10 이상 arm64 기기용 개발 빌드입니다. **BinCut Lab**은 기존 BinCut과 별도로 설치되며 권한과 앱 설정도 따로 관리합니다. 실기기 동작은 아직 확인하지 않았습니다.

처음에 갤러리 접근을 건너뛰어도 파일을 직접 골라 편집할 수 있습니다. 맨 오른쪽 **더보기**에서 기본 크레딧과 저장 위치, 동영상 접근 권한, 휴대폰 글자 크기 설정을 찾을 수 있습니다.

## 개발 자료

| 자료 | 용도 |
| --- | --- |
| [Android 화면 코드](android-ui/BinCutUI.java.inc) | 원본 `MainActivity`에 삽입하는 다섯 탭 UI |
| [적용 도구](android-ui/ApplyBinCut.java) | JDK 17 이상에서 원본을 백업한 뒤 화면 코드 반영 |
| [작업 기록](HANDOFF.md) | 날짜별 변경 사항, 원본 프로젝트 적용법, 복구 방법, 기기 확인 항목 |
| [Lab 패키징 자료](tools/lab) | 1.1.0 APK에 새 화면을 연결할 때 사용한 선언과 변환 코드 |
| [이전 화면 시안](ui/v2/BinCut.html) | 세 탭과 북마크를 실험한 브라우저 시안. [v2 연결 안내](ui/v2/README.txt)는 이 시안에만 해당합니다. |

원본 Android Studio 프로젝트와 영상 편집 엔진 전체는 이 저장소에 포함되어 있지 않습니다. 기존 앱에 적용하려면 [원본 프로젝트에 적용하기](HANDOFF.md#원본-프로젝트에-적용하기)를 따르세요.
