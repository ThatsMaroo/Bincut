# BinCut Lab 2에 적용한 제품 아이디어와 코드

2026년 12월 11일 · 입력 자료 `ai-leader-notes.md` 2026년 12월 4일자 · Android `1.1.0-lab.2`

**긴 영상을 고른 뒤, 추천 이유를 확인하고, 게시에 쓸 영상·자막·문구·표지까지 휴대폰에서 준비하는 흐름**에 집중했다. 우선 확인할 가설은 추천 구간의 시간을 다시 고치는 횟수와 완성본을 공유하기까지 걸리는 시간이 줄어드는지다.

원문에는 제품 사례 10개, 설계 패턴 5개, 미디어 API 안내 2개가 있다. 실행 가능한 소스 코드, SDK 예제, 소스 저장소 주소는 없다. 아래 Android 코드는 BinCut 1.1.0의 기존 편집 엔진에 맞춰 작성했다. 기업별 수치와 외부 링크는 별도로 검증하지 않았다. 원문 7·32행에서 설명하듯 연간 반복 매출, 연환산 추정치, 회계연도 매출은 기준과 시점이 달라서 구현 순위를 정하는 데 쓰지 않았다. [Axios 분석](https://www.axios.com/2026/10/13/openai-anthropic-revenue-finances)은 원문에 수록된 보충 자료다.

## 휴대폰에서 바로 써 보기

| 순서 | 메뉴 | 결과 |
| --- | --- | --- |
| 1 | 홈 → 새 숏폼 만들기 → 편집 → 빠른 설정 | 게임은 15초 3편을 음량 기준으로, 여행은 20초 3편을 영상 전반에서, 말 중심은 30초 2편을 말소리 우선으로 추천한다. 자동 자막 선택은 그대로 둔다. |
| 2 | 편집 → 길이·개수 → 빠른 설정 → 현재 설정을 내 설정으로 저장 | 자주 쓰는 길이, 개수, 추천 기준, 자막 사용 여부와 언어를 한 조합으로 저장한다. 다른 영상에서 불러올 수 있다. |
| 3 | 스토리 구간 선택 | 후보마다 원본 시각과 추천 이유를 확인한다. 원본이 짧으면 가능한 길이와 개수를 편집 화면에 미리 안내한다. 시간을 직접 수정하면 추천 이유가 ‘직접 조정한 구간’으로 바뀐다. |
| 4 | 편집 화면을 벗어나거나 앱을 백그라운드로 전환 → 홈 → 마지막 편집 이어하기 | 마지막 원본과 편집 설정 한 건을 불러온다. 더보기 → MY → 마지막 편집 기억을 끄면 이어하기 기록을 지운다. |
| 5 | 편집 결과 또는 작품 → 최근 완성본 게시 준비 | 제목·크레딧·설정에 맞춘 문구를 고쳐 복사한다. 필요하면 SRT 포함을 켜고 공유할 앱을 직접 선택한다. 영상만, 자막만 보내기도 가능하다. |
| 6 | 작품 → 영상 옆 ⋯ → 표지 만들기 | 슬라이더로 장면을 고른 뒤 미리 본 화면을 JPG로 저장한다. 더보기 → 저장 위치 → 표지에서 `Pictures/BinCut`을 연다. |

예를 들어 **3분짜리 여행 영상**에서 20초 3편을 고르면 00:20–00:40, 01:20–01:40, 02:20–02:40이 나온다. 40초짜리 원본에서 같은 설정을 쓰면 겹치지 않는 20초 2편으로 줄인다. 이는 균등 배치 계산 예시다.

## 제품 사례 10개에서 가져온 판단

각 행의 링크는 원문 11–20행에 실린 참고 자료다. 세 번째 열부터는 BinCut에 맞춘 해석이다.

| 원문 사례 | 노트가 다룬 작업과 참고 자료 | BinCut에서의 쓰임 | 상태 |
| --- | --- | --- | --- |
| Anthropic · Claude, Claude Code | 업무별 작업 모드 · [Anthropic IPO fact sheet](https://ipo.anthropic.com/documents/us/factsheet.pdf) | 같은 편집 화면에서 목적에 맞게 게임·여행·말 중심을 선택한다. | 적용 |
| OpenAI · ChatGPT, Codex | 한곳에서 여러 도구 사용 · [Axios, 2026-10-08](https://www.axios.com/2026/10/08/openai-50-billion-arr-anthropic-revenue-accounting) | 영상 선택부터 추천, 저장, 게시 준비까지 기존 탭 안에서 이어진다. | 적용 |
| Anysphere · Cursor | 작업 중인 화면 안에서 수정 · [AP, 2026-06-16](https://apnews.com/article/a5c60fcbaaca262cf107d30f1de899ef) | 기존 구간 미리보기·시간 수정을 유지하고 사용자가 손댄 구간을 구별한다. | 기존 기능 보강 |
| Perplexity | 근거가 보이는 결과 · [Semafor 공식 게시물](https://x.com/semafor/status/2122456557602459903) | 음량 또는 말소리 추정치가 가장 높은 시각, 균등 배치 이유를 표시한다. | 적용 |
| Cognition · Devin | 여러 단계의 일 처리 · [Cognition 발표](https://cognition.com/blog/1b-run-rate) | 길이와 편수 제약을 먼저 계산하고 후보 전체를 함께 선택한다. 사용자가 확정한 구간을 기존 엔진이 내보낸다. | 적용 |
| Lovable | 짧은 입력에서 사용 가능한 초안 만들기 · [TechCrunch, 2026-09-24](https://techcrunch.com/2026/09/24/lovables-annualized-revenue-crosses-600m-as-vibe-coding-takes-off/) | 영상 제목과 크레딧에서 편집 가능한 게시 문구를 만든다. | 적용 |
| ElevenLabs | 음성 제작과 음성 중심 작업 · [TechCrunch, 2026-09-24](https://techcrunch.com/2026/09/24/twenty-minutes-with-the-ceo-of-elevenlabs-now-reportedly-valued-at-22-billion/) | 말소리가 있는 부분을 우선 추천한다. 합성 음성은 추가하지 않았다. | 선택 기준 적용 |
| Replit Agent | 만든 결과를 바로 실행하고 전달 · [Sacra](https://sacra.com/c/replit/) | 영상·문구와 선택한 SRT를 Android 공유 창으로 넘긴다. 수신 앱에 따라 일부 형식은 빠질 수 있다. | 적용 |
| Suno | 짧은 제작 의도 입력 · [TechCrunch, 2026-02-27](https://techcrunch.com/2026/02/27/ai-music-generator-suno-hits-2-million-paid-subscribers-and-300m-in-annual-recurring-revenue/), [Music Business Worldwide, 2026-10-02](https://www.musicbusinessworldwide.com/suno-is-far-beyond-2m-subscribers-and-300m-in-revenue-says-mikey-shulman-who-argues-its-good-that-ai-music-has-no-firm-rules-of-the-road-yet/) | 복잡한 조절값을 목적별 버튼과 개인 설정 한 건으로 묶었다. 음악 생성은 포함하지 않았다. | 입력 방식 적용 |
| Midjourney | 시각 결과를 확인하고 고르기 · [Forbes company profile](https://www.forbes.com/companies/midjourney/) | 완성 영상의 실제 장면을 골라 표지로 저장한다. | 적용 |

## 설계 패턴 5개와 소스 위치

원문 24–28행의 순서다. 아래 메서드는 [Android 화면과 추천 코드](android-ui/BinCutUI.java.inc) 안에 있다. 줄 번호가 달라지면 메서드 이름으로 검색한다.

| 패턴 | 코드 위치 | 구현 내용 |
| --- | --- | --- |
| 하나의 입구, 여러 작업 모드 | [빠른 설정](android-ui/BinCutUI.java.inc#L631) · `modeName`, `quickSettings`, `applyOptions`, `refreshPlan` | 기존 편집기의 길이·개수·추천 스위치를 함께 바꾸고, 짧은 원본의 실제 가능 편수를 표시한다. |
| 근거 표시 | [추천 진입점과 표시](android-ui/BinCutUI.java.inc#L11) · `chooseCuts`, `updateCutChoiceLabel` · [추천 계산](android-ui/BinCutUI.java.inc#L85) · `recommend` | 1초 간격의 측정값으로 겹치지 않는 후보를 고르고, 자동 선택 당시의 구간에만 이유를 연결한다. |
| 바로 쓸 수 있는 결과 | [게시 준비](android-ui/BinCutUI.java.inc#L860) · `postText`, `preparePost`, `sharePost`, `syncEditor` | 작업 시작 때 제목과 크레딧을 읽는다. 완성본 URI와 선택한 SRT에 한해 받는 앱에 읽기 권한을 준다. |
| 미디어 제작 조건과 미리보기 | [표지 선택](android-ui/BinCutUI.java.inc#L755) · `CoverPicker.loadFrame`, `saveFrame` | 백그라운드에서 선택한 시각의 프레임을 읽는다. 1080 × 1920 범위에서 비율을 유지한다. 저장 실패 시 새로 만든 미완성 항목을 정리한다. |
| 반복 사용 | [개인 설정과 이어하기](android-ui/BinCutUI.java.inc#L684) · `storePlan`, `applyPlan`, `rememberDraft`, `resumeDraft`, `restoreDraft` · [기록 관리](android-ui/BinCutUI.java.inc#L526) | 기기 내 앱 설정에 개인 설정과 최근 편집을 따로 보관한다. 원본 접근이 끊기면 파일을 다시 선택하거나 기록을 지울 수 있다. |

### 구간을 고르는 규칙

- **말 중심**은 말소리 추정치의 최댓값이 0.015 이상이면 구간 평균 80%와 최고점 20%를 사용한다. 신호가 약하고 음량 기준도 켜져 있으면 음량으로 전환한다.
- **게임**의 음량 점수는 구간 평균 75%와 최고점 25%를 합친다. **여행**처럼 두 기준을 모두 끄거나 후보 점수 차이가 거의 없으면 전체 시간에 고르게 배치한다.
- 가능 편수는 요청 편수와 원본 길이를 한 편 길이로 나눈 몫 중 작은 값이다. 동적 계획법으로 겹치지 않는 구간 조합을 비교한다. 각 구간에 표시한 최고점은 원본의 초 단위 시각이다.
- 위 가중치는 첫 버전의 가설이다. 게임 승리, 여행 명소, 대화의 의미를 판별하지 않는다. 추천 후 사용자가 직접 바꾼 구간 사이에는 겹침이 생길 수 있다.

### 기존 엔진과 연결한 부분

| 파일 | 역할 |
| --- | --- |
| [ApplyBinCut.java](android-ui/ApplyBinCut.java) | 원본 프로젝트 또는 변경되지 않은 Lab 1 코드에 적용한다. 원본 파일을 백업하고 수정된 이전 블록을 발견하면 덮어쓰지 않는다. |
| [MainActivity.stub](tools/lab/MainActivity.stub) | 원래 APK의 필드와 메서드 형태, 음성 분석값과 구간 자료형을 컴파일러에 알려 준다. |
| [Merge.java](tools/lab/Merge.java) | 기존 엔진과 새 화면·추천 코드의 메서드 형식을 대조해 연결한다. |
| [Repack.java](tools/lab/Repack.java) | Lab 앱 ID, 버전 이름·번호를 지정하고 디버깅을 끈다. 원본 프로젝트의 빌드 설정은 별도로 관리한다. |

원래 1.1.0 엔진의 `analyzeAudio`, `previewCut`, `showCutTimeEditor`, `prepareCaptions`, `CaptionOverlay`, `exportOne`을 사용한다. 자막 합성, 모델 다운로드와 선택 구간 인식은 기존 기능이다. 원본 프로젝트 전체는 이 묶음에 들어 있지 않다. [프로젝트 적용 및 복구 방법](HANDOFF.md#원본-프로젝트에-적용하기)을 참고한다.

## 원문에 있는 API 자료 2개

| 원문 위치 | 노트가 설명한 형식 | BinCut에서 검토할 조건 |
| --- | --- | --- |
| 36행 · [OpenAI 이미지 생성 안내](https://platform.openai.com/docs/guides/image-generation) | Responses 또는 Image API, PNG의 Base64 인코딩 | 실제 프레임으로 원하는 표지를 만들기 어려운지 먼저 확인한다. 외부 생성이 필요해지면 전송 범위, 비용과 서버 측 키 보관 방식을 정한다. |
| 37행 · [OpenAI Text-to-speech 안내](https://platform.openai.com/docs/guides/text-to-speech) | Speech API, MP3 응답, 영어 중심 음성에 관한 안내 | 한국어 발음, 읽는 속도, 대본 전송 동의, 사용량별 비용을 별도로 평가한다. |

이번 버전은 두 API를 호출하지 않는다. 새 기능에 외부 계정이나 API 키가 필요하지 않다. 기존 자동 자막 기능은 첫 모델 다운로드에 인터넷을 쓸 수 있다.

## 다음 개발 순서와 판단 기준

1. **추천 품질부터 비교한다.** 동일한 게임·여행·대화 원본에서 Lab 1과 Lab 2를 비교한다. 시간 수정 없이 채택한 구간 수를 전체 후보 수로 나누고, 원본 선택부터 첫 저장까지 시간을 기록한다. 게임에서 효과음만 큰 장면을 자주 고르면 화면 변화량과 장면 전환 정보를 다음 후보로 검토한다.
2. **한국어 자막을 저장 전에 고칠 수 있게 한다.** 원본 프로젝트의 자막 확정 단계에서 한 번 수정하면 영상과 SRT 양쪽에 같은 문구가 들어가도록 한다. 고유명사 수정 횟수와 자막 때문에 재출력한 횟수를 비교한다.
3. **이어하기 범위를 넓힌다.** 현재는 원본 URI·이름, 길이·편수, 제목·배지·크레딧과 자막 설정 한 건을 기억한다. 직접 조정한 구간, 체크 상태, 진행 중인 인코딩은 복원하지 않는다. 반복 작업이 많으면 구간별 편집 상태부터 보존한다.
4. **게시 흐름을 확인한다.** 대상 앱별로 영상 한 편, 여러 편, SRT 포함 공유와 문구 복사를 구분해 살펴본다. 사진 앱에서 표지의 방향과 화질도 확인한다. 공유 앱을 열었다고 실제 게시로 집계하지 않는다.

위 지표는 비교 제안이다. 이번 빌드에 이용자 행동을 외부로 전송하는 분석 기능은 추가하지 않았다.
