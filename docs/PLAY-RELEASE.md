# BinCut Google Play 출시 준비

## 현재 소스

- Android Studio 프로젝트는 `android/`에 있다. 앱 ID는 `com.bincut.app`, 버전은 `1.2.1`(코드 5), 최소 Android 10, 대상 API 36이다. 현재 ARM64만 포함한다.
- 홈과 설정의 가독성을 개선하고 `HighlightRanker`를 실제 후보 선택에 연결했다. 추천기가 원하는 편수를 채울 수 있도록 남은 구간을 확인한다.
- `HighlightRankerTest` 7개와 Gradle 단위 테스트, `bundleRelease`, `lintRelease`가 통과했다. ARM64 네이티브 라이브러리의 ELF LOAD 정렬은 16KB다. 실기기 검증은 남아 있다.
- 스토어 아이콘과 대표 이미지는 `docs/play-assets/`에 있다. 실제 앱 스크린샷은 실기기 또는 에뮬레이터에서 촬영한다.
- 서명한 `BinCut-1.2.1-signed.aab`를 생성했다. SHA-256은 `fd3f2256f257276578aae9f81437715d7426b67d82b5fa580289c2116b2b765d`다.

## 업로드 키

이 PC의 `.bincut-tools/play-upload/`에 새 업로드 키와 Windows 사용자 계정으로 암호화한 비밀번호가 있다. 둘 다 Git에서 제외된다. 이 키를 Play의 최초 업로드 키로 사용하기 전에 안전한 별도 백업을 준비한다. DPAPI 비밀번호 파일은 다른 Windows 계정이나 PC에서 바로 복호화되지 않는다. 키와 비밀번호를 공개 저장소에 올리지 않는다.

같은 Windows 계정에서 새 AAB를 서명하려면 `tools/Sign-PlayBundle.ps1 -Bundle <AAB 경로> -JavaHome <JDK 경로> -Output <새 출력 경로>`를 실행한다. 키를 잃어버린 경우 Play App Signing의 업로드 키 재설정 절차를 확인한다.

## 스토어 등록정보 초안

| 항목 | 내용 |
| --- | --- |
| 앱 이름 | BinCut |
| 유형 | 앱 |
| 카테고리 후보 | 동영상 플레이어 및 편집기 |
| 짧은 설명 | 긴 영상에서 하이라이트를 골라 자막이 있는 세로 숏폼을 만드세요. |
| 기본 언어 | 한국어 |

상세 설명 초안

> BinCut으로 긴 영상을 짧은 영상으로 편집하세요. 원본에서 추천 구간을 고르고 시작 시점과 길이를 조정할 수 있습니다. 자동 자막과 번역, 제목과 크레딧을 설정하고 MP4와 SRT 파일을 기기에 저장하세요. 롱폼 정리에서는 정지 구간을 찾아 필요한 구간만 선택해 제거할 수 있습니다. 완성된 영상은 작품에서 재생하고 원하는 앱으로 공유할 수 있습니다. 음성 및 번역 모델을 처음 내려받을 때 인터넷 연결이 필요할 수 있습니다.

## 출시 순서

1. Play Console에서 신원 확인 결과를 기다리고 Play Console 모바일 앱으로 Android 기기 인증을 마친다. 전화번호 인증 안내도 확인한다.
2. 앱 만들기에서 이름, 언어, 무료·유료 여부와 연락처를 지정한다. 앱 서명 약관과 배포 관련 선언은 계정 소유자가 검토하고 수락한다.
3. Android Studio에서 `android/`를 열고 SDK 약관을 검토한다. 단위 테스트와 린트를 실행하고 실제 기기에서 영상 선택, 추천, 자막, 렌더링, 공유, 롱폼 정리를 확인한다.
4. Generate Signed Bundle / APK에서 Android App Bundle을 선택한다. 업로드 키를 만들거나 기존 키를 사용한다. 키와 비밀번호는 저장소 밖에 안전하게 백업한다. Play App Signing을 설정한다.
5. 등록정보에 위 설명과 `docs/play-assets/` 이미지를 넣고 실제 앱 화면을 촬영한 스크린샷을 추가한다. 문의 이메일은 공개할 주소를 직접 정한다.
6. 개인정보 처리방침을 공개 HTTPS 페이지로 호스팅하고 Play Console에 URL을 입력한다. `docs/privacy.html`은 게시용 초안이다. 공개 전에 운영 주체와 연락 방법을 확인한다.
7. 데이터 보안, 광고 여부, 대상 연령, 콘텐츠 등급, 동영상 권한 및 기타 앱 콘텐츠 선언을 작성한다. 실제 SDK 동작과 설정을 확인하고 답변한다.
8. AAB를 내부 또는 비공개 테스트에 올린다. 신규 개인 계정은 12명 이상이 14일 연속 참여한 비공개 테스트 후 프로덕션 액세스를 신청한다.
9. 프로덕션 액세스와 앱 심사가 승인되면 국가와 배포 범위를 확인하고 정식 출시한다.

## 정책 확인 사항

- 현재 앱은 `READ_MEDIA_VIDEO`를 사용한다. 광범위한 동영상 접근이 핵심 기능에 꼭 필요한지 검토한다. Play의 권한 선언 승인이 필요할 수 있으며, 파일 선택기로 충분하다면 권한을 제거하고 갤러리 흐름을 수정해야 한다.
- ML Kit 번역은 기기·앱 정보, 설치 식별자, 성능 지표, 언어 설정 등의 진단 정보를 처리할 수 있다. 데이터 보안 답변은 사용 버전의 공식 문서와 병합 매니페스트를 확인한다.
- Vosk 등 네이티브 라이브러리의 16 KB 페이지 크기 호환성과 출시 AAB의 지원 기기를 확인한다.
- 기존 개발용 APK와 Play 배포판은 앱 ID 또는 서명이 달라 서로 덮어 설치되지 않을 수 있다.

공식 안내

- https://support.google.com/googleplay/android-developer/answer/9859152
- https://support.google.com/googleplay/android-developer/answer/14151465
- https://support.google.com/googleplay/android-developer/answer/11926878
- https://support.google.com/googleplay/android-developer/answer/9859455
- https://support.google.com/googleplay/android-developer/answer/16935362
- https://developers.google.com/ml-kit/android-data-disclosure
- https://developer.android.com/studio/publish/app-signing
