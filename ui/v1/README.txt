BinCut 안드로이드 통합 안내
12월 7일 APK의 패키지명 기준. 독립 실행 앱이 아닌 Java UI 구성 요소입니다.

1. BinCutMore.java를 app/src/main/java/com/bincut/app/에 추가합니다.
2. MainActivity에 private BinCutMore more; 필드를 선언합니다.
3. onCreate에서 기존 화면과 영상 선택기를 준비한 뒤 다음 형태로 연결합니다.
   more = new BinCutMore(this, this::pickVideo, this::showProjects, this::showEditorSettings);
   more.onReady(savedInstanceState);
   위 세 메서드명은 예시입니다. 각각 기존 시스템 영상 선택기, 프로젝트 목록, 편집 설정을 여는 인자 없는 메서드로 교체합니다. buildSettings가 View를 반환한다면 해당 View를 본문에 표시하는 메서드로 감쌉니다.
   선택기는 ACTION_OPEN_DOCUMENT와 video/* 또는 시스템 동영상 선택기를 사용합니다. 취소 시 기존 편집 상태를 유지합니다. 전체 저장소 권한 추가는 필요 없습니다.
4. onSaveInstanceState에서 more.save(outState)를 호출하고 기존 super 호출을 유지합니다.
5. 기존 하단 가로 LinearLayout의 마지막 설정 탭을 제거하고 한 번만 다음을 호출합니다.
   more.appendTab(bar, () -> { content.removeAllViews(); content.addView(more.page()); });
   bar와 content는 각각 하단 바와 본문 컨테이너로 교체합니다. 기존 탭 전환 함수가 있다면 선택 표시와 뒤로 가기 처리를 위해 해당 함수를 거쳐 page()를 표시합니다. 탭 높이는 wrap_content로 둡니다.
6. 기존 화면의 글자는 setTextSize(TypedValue.COMPLEX_UNIT_SP, 크기) 또는 XML sp로 통일하고 고정 fontScale을 제거합니다. fontScale 변경 시 Activity가 재생성되도록 확인합니다. 영상 출력 자막의 크기는 유지합니다.

검증할 항목
최초 실행 후 나중에 선택 → 재실행 시 안내 생략 → 더보기에서 안내 재열기
안내 도중 회전 → 안내 1개 유지 → 영상 선택 및 취소 각각 확인
MY 프로젝트와 편집 설정 전환, 시스템 설정 복귀, 큰 글자에서 스크롤 및 하단 탭 확인
기존 영상 분석과 내보내기 회귀 테스트
