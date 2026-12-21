# BinCut Google Play 출시 가이드

최근 검토 결과는 [출시 검토](PLAY-LAUNCH-REVIEW.md)를 참고하세요.

## 출시 후보

- Android 프로젝트는 `android/`에 있습니다. 앱 ID는 `com.bincut.app`, 버전은 1.2.2(코드 6), 최소 Android 10, 대상 API 36입니다. 현재 ARM64 기기를 대상으로 빌드합니다.
- 앱 UI와 개인정보 안내에 한국어, 영어, 일본어, 중국어 간체, 스페인어 리소스를 추가했습니다. 일부 오류 메시지와 자동 생성 배지에는 한국어가 남을 수 있습니다. 실기기에서 언어별 검수를 진행하세요.
- 파일 선택기로 사용자가 고른 영상과 앱이 만든 결과에 접근합니다. 갤러리는 선택 기록을 표시합니다. 기기 전체 동영상 접근 권한은 요청하지 않습니다.
- 언어별 등록 문구는 [play-listings](play-listings/README.md), 아이콘과 대표 이미지는 `docs/play-assets/`에 있습니다. 실제 앱 화면 스크린샷은 별도로 촬영해야 합니다.

## 준비 및 등록 순서

1. Play Console 계정의 신원·연락처·Android 기기 인증 상태를 확인합니다. 인증이 끝나야 앱 생성이 가능할 수 있습니다.
2. 실제 ARM64 기기에서 영상 선택, 취소, 하이라이트 미리보기와 시간 조정, 자막 다운로드 동의, 내보내기, 공유, 롱폼 정리를 확인합니다. 언어별 화면과 큰 글자 설정도 점검합니다.
3. 앱을 만들고 기본 언어, 앱 유형, 무료·유료 여부와 공개 문의 이메일을 지정합니다. Play App Signing 약관은 계정 소유자가 검토합니다.
4. 스토어 등록정보의 번역 관리에서 언어를 추가하고 [각 문구](play-listings/README.md)를 입력합니다. 실제 앱 스크린샷 2장 이상과 스토어 이미지를 올립니다. 배포 국가 설정도 별도로 확인합니다.
5. `docs/privacy.html`을 공개 HTTPS 페이지에 게시합니다. 운영 주체와 문의 경로가 실제로 사용 가능한지 확인한 뒤 Play Console에 URL을 입력합니다. 앱 내 정책과 내용이 일치해야 합니다.
6. 데이터 보안, 광고 여부, 대상 연령, 콘텐츠 등급과 기타 앱 콘텐츠 선언을 실제 앱 및 포함된 SDK 동작에 맞게 작성합니다. ML Kit의 진단 데이터 안내를 확인합니다.
7. 서명한 AAB를 내부 테스트에 올려 설치를 확인하고 비공개 테스트를 시작합니다. 신규 개인 계정에 적용되는 경우 12명 이상이 14일 연속 참여한 뒤 프로덕션 액세스를 신청합니다.
8. 프로덕션 액세스와 앱 심사가 승인되면 국가, 출시 버전과 배포 범위를 확인하고 정식 출시합니다.

## 업로드 키와 빌드

`.bincut-tools/play-upload/`의 업로드 키와 DPAPI 비밀번호 파일은 Git에서 제외됩니다. 최초 등록 전에 키와 복구 가능한 비밀번호를 안전한 별도 장소에 백업하세요. DPAPI 파일은 다른 Windows 계정이나 PC에서 바로 복호화할 수 없습니다. 키와 비밀번호는 GitHub에 올리지 않습니다.

같은 Windows 계정에서 `tools/Sign-PlayBundle.ps1 -Bundle <AAB 경로> -JavaHome <JDK 경로> -Output <새 경로>`로 서명합니다. 새 Play 업로드에는 기존에 등록한 업로드 키와 동일한 키를 사용하세요.

Android UI 번역은 `tools/ui-translations.tsv`를 수정한 뒤 `node tools/generate-ui-strings.cjs`로 생성합니다. 개인정보 안내는 앱의 `assets/privacy-*.txt`를 수정한 뒤 `node tools/generate-privacy-page.cjs`로 웹 페이지를 생성합니다.

## 남은 확인 사항

- 실제 기기에서 모델 다운로드, 메모리 사용, 결과 저장과 공유를 검증합니다. 언어별 문구의 자연스러움과 긴 문자열의 잘림을 원어민과 확인합니다.
- 파일 선택 기록에는 접근이 취소되거나 삭제된 문서가 있을 수 있습니다. 파일 선택기로 다시 선택할 수 있습니다.
- Google Play에서 지원하는 배포 국가를 확인합니다. 중국어 간체 등록정보는 싱가포르 등 해당 언어 사용자를 위한 것입니다. 중국 본토 배포에는 별도 유통 및 현지 요건 검토가 필요합니다.

## 공식 자료

- [스토어 등록정보](https://support.google.com/googleplay/android-developer/answer/9859152)
- [번역 관리](https://support.google.com/googleplay/android-developer/answer/9844778)
- [비공개 테스트](https://support.google.com/googleplay/android-developer/answer/14151465)
- [앱 콘텐츠 및 개인정보 처리방침](https://support.google.com/googleplay/android-developer/answer/9859455)
- [사진·동영상 권한](https://support.google.com/googleplay/android-developer/answer/16935362)
- [ML Kit 데이터 안내](https://developers.google.com/ml-kit/android-data-disclosure)
- [Play App Signing](https://developer.android.com/studio/publish/app-signing)
