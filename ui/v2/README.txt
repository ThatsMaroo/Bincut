BinCut UI 통합용 부품 (API 21 이상)
BinCut.html은 브라우저 시안입니다. Java 부품과 별개로 실행합니다.
BinCutMore.java를 app/src/main/java/com/bincut/app/에 교체합니다.
기존 appendTab 호출을 삭제하고 Activity에서 다음 예시처럼 연결합니다.
more = new BinCutMore(this, this::pickVideo, this::showCollection, this::showEditorSettings);
more.onReady(savedInstanceState);
more.attachMenu(menuButton);
more.navigation(bottomBar, this::showBookmarks, 0);
onSaveInstanceState에서 more.save(outState)를 호출합니다.
메서드명은 예시입니다. bottomBar는 전용 빈 가로 LinearLayout을 사용합니다. 북마크 화면에서는 마지막 인자를 2로 바꿔 다시 호출합니다.
showCollection에서 전체, 숏폼, 스토리 필터에 맞는 썸네일 View 목록을 만들어 more.gallery(tiles)를 스크롤 영역에 넣습니다. 각 타일의 높이와 클릭 동작, 북마크 저장 및 필터 처리는 원본 앱에서 연결합니다. 시스템 바 여백은 상위 화면에서 처리합니다.
기존 분석, 자막, 저장, 공유 기능은 원본 편집기에 유지합니다. 이 패키지에는 해당 엔진과 설치 파일이 없습니다.
