    // BinCut Lab 2. MainActivity 내부에 넣는 화면 및 구간 추천 코드.
    private BinCutUI studio;

    private void buildScreen() {
        studio = new BinCutUI();
        studio.mount();
    }

    private void showTab(int tab) { studio.show(tab); }

    private java.util.List<Cut> chooseCuts(AudioAnalysis audio, int seconds, int length, int count,
                                           boolean sound, boolean voice) {
        return studio.recommend(audio,seconds,length,count,sound,voice);
    }

    private void updateCutChoiceLabel(CutReviewChoice choice) {
        Cut c=choice.cut;
        String why=studio.reasons.get(c);
        choice.timing.setText(formatDuration(c.startSeconds)+" – "+formatDuration(c.startSeconds+c.durationSeconds)
                +"  ·  "+formatClipLength(c.durationSeconds)+"\n"+(why==null?"직접 조정한 구간":why));
    }

    private void refreshHomeFeed() {
        if (studio != null && selectedTab == 0 && !studio.welcome) studio.show(0);
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] grants) {
        super.onRequestPermissionsResult(code, names, grants);
        if (code == REQUEST_VIDEO_PERMISSION && studio != null) studio.returnFromAccess();
    }

    @Override protected void onResume() {
        super.onResume();
        if (studio != null) studio.resumed();
    }

    @Override protected void onPause() {
        if (studio != null) studio.rememberDraft();
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (studio != null) studio.save(state);
    }

    @Override protected void onRestoreInstanceState(Bundle state) {
        super.onRestoreInstanceState(state);
        if (studio != null) studio.restore(state);
    }

    private final class BinCutUI {
        private static final int BG = 0xff0d100f, PANEL = 0xff1a201c, RAISED = 0xff29312b;
        private static final int INK = 0xfff7faf7, SUB = 0xffc0cbc2, LIME = 0xffa6f432;
        private static final int LINE = 0xff39443b, SHADE = 0xff23351b;
        private static final int F = -1, W = -2;
        private final MainActivity a = MainActivity.this;
        private final SharedPreferences prefs = getSharedPreferences("bincut_ui_2", MODE_PRIVATE);
        private final String[] tabs = {"홈", "갤러리", "편집", "작품", "더보기"};
        private final String[] icons = {"home", "gallery", "edit", "play", "more"};
        private final LinearLayout[] navCells = new LinearLayout[5];
        private final TextView[] navLabels = new TextView[5];
        private final Mark[] navIcons = new Mark[5];
        private LinearLayout bottom, languageBox, resultArea, sourceStrip;
        private ScrollView editorBody;
        private android.widget.Switch soundSwitch,voiceSwitch,captionSwitch;
        private TextView modeLabel,capacity;
        private String jobCopy="",resultCopy="";
        private boolean processing,applying;
        private View editor;
        private boolean welcome, loaded, requestInFlight, leftForSettings;
        private int epoch;
        private String access;
        private final int pad = dp(20);
        private volatile java.util.Map<Cut,String> reasons=java.util.Collections.emptyMap();

        private double sample(java.util.List<Double> values,int t) {
            if (values==null || t<0 || t>=values.size()) return 0;
            Double v=values.get(t);
            return v!=null && Double.isFinite(v) && v>0 ? v : 0;
        }

        // Blend the raw sample with its local median to reduce isolated audio spikes.
        private double steady(java.util.List<Double> values,int t,int seconds) {
            double x=sample(values,t);
            if(t<=0 || t>=seconds-1) return x;
            double l=sample(values,t-1),r=sample(values,t+1);
            double median=Math.max(Math.min(l,x),Math.min(Math.max(l,x),r));
            return 0.5*x+0.5*median;
        }

        // Use the engine's one-second measurements. Evidence belongs to the original
        // Cut object, so an edited interval never inherits the old peak label.
        private java.util.List<Cut> recommend(AudioAnalysis audio,int seconds,int length,int count,
                                              boolean sound,boolean voice) {
            java.util.List<Cut> cuts=new java.util.ArrayList<>();
            java.util.IdentityHashMap<Cut,String> notes=new java.util.IdentityHashMap<>();
            if(seconds<=0 || count<1 || length<1){ reasons=notes; return cuts; }
            int width=Math.min(seconds,length), total=Math.min(count,seconds/width);
            double voicePeak=0;
            if(voice && audio!=null) for(int i=0;i<seconds;i++) voicePeak=Math.max(voicePeak,steady(audio.voiceActivity,i,seconds));
            boolean speech=voice && voicePeak>=0.015;
            java.util.List<Double> signal=audio==null?null:(speech?audio.voiceActivity:audio.loudness);
            int windows=seconds-width+1;
            double[] weights=new double[windows];
            double highest=0, lowest=Double.POSITIVE_INFINITY;
            if(speech || sound) {
                double sum=0;
                java.util.ArrayDeque<Integer> peaks=new java.util.ArrayDeque<>();
                for(int t=0;t<seconds;t++) {
                    double v=steady(signal,t,seconds);
                    sum+=v;
                    if(t>=width) sum-=steady(signal,t-width,seconds);
                    while(!peaks.isEmpty() && peaks.peekFirst()<=t-width) peaks.removeFirst();
                    while(!peaks.isEmpty() && steady(signal,peaks.peekLast(),seconds)<v) peaks.removeLast();
                    peaks.addLast(t);
                    if(t+1<width)continue;
                    double mean=Math.max(0,sum/width),peak=steady(signal,peaks.peekFirst(),seconds);
                    double value=0.9*mean+0.1*peak;
                    weights[t-width+1]=value;
                    highest=Math.max(highest,value); lowest=Math.min(lowest,value);
                }
            }
            if(highest<=0 || highest-lowest<=highest*1e-6) {
                String why=!(sound||voice)?"전체 길이에 고르게 배치":
                    voice && !speech && !sound?"말소리 신호가 약해 고르게 배치":
                    "구간별 소리 차이가 작아 고르게 배치";
                for(int i=0;i<total;i++) {
                    int start=(int)Math.round((i+0.5)*seconds/total-width/2.0);
                    Cut c=new Cut(start,width,0); cuts.add(c); notes.put(c,why);
                }
            } else {
                // Select a full, non-overlapping set rather than picking a single
                // middle peak that blocks two neighbouring clips. O(seconds * count).
                double[] last=new double[seconds+1],next=new double[seconds+1];
                java.util.BitSet[] take=new java.util.BitSet[total+1];
                for(int k=1;k<=total;k++) {
                    take[k]=new java.util.BitSet(seconds+1);
                    java.util.Arrays.fill(next,Double.NEGATIVE_INFINITY);
                    double center=(k-0.5)*seconds/total;
                    for(int end=k*width;end<=seconds;end++) {
                        int start=end-width;
                        double tie=Math.abs(start+width/2.0-center)/seconds;
                        double gain=last[start]+weights[start]/highest-tie*0.08;
                        if(gain>next[end-1]) { next[end]=gain; take[k].set(end); }
                        else next[end]=next[end-1];
                    }
                    double[] swap=last; last=next; next=swap;
                }
                int end=seconds;
                for(int k=total;k>=1;k--) {
                    end=take[k].previousSetBit(end);
                    int start=end-width,peak=start;
                    for(int t=start+1;t<end;t++) if(sample(signal,t)>sample(signal,peak)) peak=t;
                    Cut c=new Cut(start,width,weights[start]); cuts.add(c);
                    String why=sample(signal,peak)<=0?"이 구간에서 뚜렷한 신호를 찾지 못했어요":
                        (speech?"말소리 추정치 최고점":voice?"말소리 신호가 약해 음량 기준":"음량 최고점")
                            +"  ·  원본 "+formatDuration(peak);
                    notes.put(c,why); end=start;
                }
                cuts.sort((x,y)->{
                    int byScore=Double.compare(y.score,x.score);
                    return byScore==0?Integer.compare(x.startSeconds,y.startSeconds):byScore;
                });
            }
            reasons=notes; return cuts;
        }

        private int d(int value) { return dp(value); }
        private LinearLayout.LayoutParams lp(int width, int height) {
            return new LinearLayout.LayoutParams(width, height);
        }
        private LinearLayout.LayoutParams fill() { return new LinearLayout.LayoutParams(0, W, 1f); }
        private LinearLayout.LayoutParams grow() { return new LinearLayout.LayoutParams(F, 0, 1f); }
        private LinearLayout box(boolean vertical) {
            LinearLayout b = new LinearLayout(a);
            b.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            if (!vertical) b.setGravity(Gravity.CENTER_VERTICAL);
            return b;
        }
        private LinearLayout col() { return box(true); }
        private LinearLayout line() { return box(false); }
        private void gap(LinearLayout p, int size) {
            View space = new View(a);
            p.addView(space, p.getOrientation() == LinearLayout.VERTICAL ? lp(F,d(size)) : lp(d(size),1));
        }
        private void rule(LinearLayout p) {
            View v = new View(a); v.setBackgroundColor(LINE); p.addView(v, lp(F, Math.max(1,d(1))));
        }
        private android.graphics.drawable.GradientDrawable shape(int color, int radius) {
            android.graphics.drawable.GradientDrawable s = new android.graphics.drawable.GradientDrawable();
            s.setCornerRadius(d(radius)); s.setColor(color); return s;
        }
        private void touch(View v, int bg, int radius, Runnable action) {
            v.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(bg == LIME ? 0x30000000 : 0x28ffffff),
                    shape(bg,radius), shape(0xffffffff,radius)));
            v.setOnClickListener(x -> action.run()); v.setFocusable(true);
            v.setMinimumHeight(d(48));
        }
        private TextView type(String text, int sp, int color, boolean strong) {
            TextView t = new TextView(a); t.setText(text);
            t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP,sp); t.setTextColor(color);
            t.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, strong ? 700 : 400, false));
            t.setIncludeFontPadding(true); t.setGravity(Gravity.CENTER_VERTICAL);
            t.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY);
            return t;
        }
        private Button action(String text, boolean primary, Runnable fn) {
            Button b = new Button(a); b.setAllCaps(false); b.setText(text);
            b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP,16);
            b.setTextColor(new android.content.res.ColorStateList(new int[][]{
                    {-android.R.attr.state_enabled},{}},new int[]{0xff838991,primary ? BG : INK}));
            b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); b.setMinWidth(0); b.setMinimumWidth(0);
            b.setSingleLine(false); b.setGravity(Gravity.CENTER); b.setStateListAnimator(null);
            touch(b, primary ? LIME : RAISED, 15, fn);
            b.setPadding(d(14),d(12),d(14),d(12)); b.setMinimumHeight(d(primary?56:48)); return b;
        }
        private Mark mark(String icon,int color) { return new Mark(icon,color); }
        private View iconButton(String name,String label,Runnable fn) {
            LinearLayout b = line(); b.setGravity(Gravity.CENTER); b.setContentDescription(label);
            b.setMinimumWidth(d(48)); b.addView(mark(name,INK),lp(d(24),d(24)));
            touch(b,0,18,fn); return b;
        }
        private void heading(LinearLayout p,String title) {
            TextView h=type(title,18,INK,true); h.setAccessibilityHeading(true);
            h.setPadding(0,d(20),0,d(8)); p.addView(h,lp(F,W));
        }
        private ScrollView scroll(LinearLayout content) {
            ScrollView s = new ScrollView(a); s.setFillViewport(true);
            s.setVerticalScrollBarEnabled(false); s.setClipToPadding(false);
            s.addView(content,new FrameLayout.LayoutParams(F,W)); return s;
        }
        private boolean large() {
            android.content.res.Configuration c=getResources().getConfiguration();
            return c.fontScale >= 1.3f || c.screenWidthDp < 355;
        }
        private void hint(String text) { android.widget.Toast.makeText(a,text,android.widget.Toast.LENGTH_SHORT).show(); }
        private void mount() {
            appRoot = col(); appRoot.setBackgroundColor(BG);
            getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
            getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            appRoot.setOnApplyWindowInsetsListener((v,i) -> {
                int l,t,r,b;
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets in=i.getInsets(android.view.WindowInsets.Type.systemBars()
                            |android.view.WindowInsets.Type.displayCutout()|android.view.WindowInsets.Type.ime());
                    l=in.left; t=in.top; r=in.right; b=in.bottom;
                } else {
                    android.view.DisplayCutout c = i.getDisplayCutout();
                    l=Math.max(i.getSystemWindowInsetLeft(),c==null?0:c.getSafeInsetLeft());
                    t=Math.max(i.getSystemWindowInsetTop(),c==null?0:c.getSafeInsetTop());
                    r=Math.max(i.getSystemWindowInsetRight(),c==null?0:c.getSafeInsetRight());
                    b=Math.max(i.getSystemWindowInsetBottom(),c==null?0:c.getSafeInsetBottom());
                }
                v.setPadding(l,t,r,b);
                if (bottom!=null) bottom.setVisibility(welcome || b>d(102) ? View.GONE : View.VISIBLE);
                return i;
            });
            backBar=line(); appRoot.addView(backBar,lp(F,W));
            tabHost=new FrameLayout(a); appRoot.addView(tabHost,grow());
            bottom=col(); bottom.setBackgroundColor(BG); rule(bottom);
            LinearLayout row=line(); row.setGravity(Gravity.CENTER_VERTICAL); bottom.addView(row,lp(F,W));
            for (int k=0;k<5;k++) {
                final int id=k;
                LinearLayout cell=navCells[k]=col(); cell.setGravity(Gravity.CENTER);
                cell.setContentDescription(tabs[k]); touch(cell,0,15,()->switchTab(id));
                cell.setPadding(0,d(9),0,d(8));
                Mark m=navIcons[k]=mark(icons[k],SUB); cell.addView(m,lp(d(25),d(25))); gap(cell,3);
                TextView title=navLabels[k]=type(tabs[k],12,SUB,true);
                title.setGravity(Gravity.CENTER); cell.addView(title,lp(F,W));
                row.addView(cell,new LinearLayout.LayoutParams(0,F,1f));
            }
            appRoot.addView(bottom,lp(F,W)); setContentView(appRoot);
            access=accessLabel();
            welcome=!prefs.getBoolean("intro_done",false) && !hasVideoLibraryPermission();
            if(welcome) intro(); else { prefs.edit().putBoolean("intro_done",true).apply(); show(0); }
            appRoot.requestApplyInsets();
        }
        private void intro() {
            backBar.setVisibility(View.GONE); bottom.setVisibility(View.GONE);
            LinearLayout p=col(); p.setPadding(d(26),d(26),d(26),d(20));
            p.addView(brand(),lp(F,W)); p.addView(new View(a),grow()); gap(p,28);
            LinearLayout tile=line(); tile.setGravity(Gravity.CENTER); tile.setBackground(shape(SHADE,23));
            tile.addView(mark("gallery",LIME),lp(d(36),d(36))); p.addView(tile,lp(d(72),d(72)));
            gap(p,22); p.addView(type("동영상을 불러올까요?",27,INK,true),lp(F,W)); gap(p,12);
            p.addView(type("갤러리에서 편집할 영상을 고르려면 동영상 접근을 허용해 주세요.",16,SUB,false),lp(F,W));
            gap(p,12); p.addView(type("건너뛰어도 파일을 직접 선택해 편집할 수 있어요.",15,SUB,false),lp(F,W));
            gap(p,32); p.addView(new View(a),grow());
            p.addView(action("접근 권한 설정",true,()->finishIntro(true)),lp(F,W)); gap(p,8);
            p.addView(action("건너뛰기",false,()->finishIntro(false)),lp(F,W));
            tabHost.removeAllViews(); tabHost.addView(scroll(p),new FrameLayout.LayoutParams(F,F));
        }
        private void finishIntro(boolean ask) {
            if (!welcome) return;
            prefs.edit().putBoolean("intro_done",true).apply(); welcome=false;
            show(0); appRoot.requestApplyInsets();
            if (ask && !hasVideoLibraryPermission()) askAccess();
        }
        private void askAccess() {
            if (requestInFlight) return;
            requestInFlight=true;
            prefs.edit().putBoolean("asked",true).apply();
            try { requestVideoLibraryPermission(); }
            catch (RuntimeException e) { requestInFlight=false; appDetails(); }
        }
        private String accessLabel() {
            if (!hasVideoLibraryPermission()) return "허용 안 함";
            if (android.os.Build.VERSION.SDK_INT>=34 &&
                checkSelfPermission("android.permission.READ_MEDIA_VIDEO")!=0) return "선택한 동영상";
            return "모든 동영상";
        }
        private void returnFromAccess() {
            requestInFlight=false;
            access=accessLabel();
            if (!welcome && selectedTab!=2) show(selectedTab);
        }
        private void resumed() {
            boolean fromSettings=leftForSettings; leftForSettings=false;
            if (welcome || requestInFlight) return;
            if (fromSettings || !accessLabel().equals(access) || (loaded && selectedTab==1 &&
                android.os.Build.VERSION.SDK_INT>=34)) returnFromAccess();
            loaded=true;
        }
        private void appDetails() {
            launch(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:"+getPackageName())));
        }
        private boolean launch(android.content.Intent intent) {
            try { startActivity(intent); leftForSettings=true; return true; }
            catch (RuntimeException ignored) { return false; }
        }
        private void manageAccess() {
            if (!hasVideoLibraryPermission() && !prefs.getBoolean("asked",false)) { askAccess(); return; }
            if (android.os.Build.VERSION.SDK_INT>=34 && hasVideoLibraryPermission() &&
                    checkSelfPermission("android.permission.READ_MEDIA_VIDEO")!=0) {
                new android.app.AlertDialog.Builder(a).setTitle("동영상 접근")
                    .setItems(new String[]{"동영상 다시 선택","앱 권한 설정"},(dialog,index)->{
                        if(index==0) askAccess(); else appDetails();
                    }).show();
            } else appDetails();
        }
        private void displaySettings() {
            if (!launch(new android.content.Intent("android.settings.TEXT_READING_SETTINGS"))
                && !launch(new android.content.Intent(android.provider.Settings.ACTION_DISPLAY_SETTINGS)))
                hint("휴대폰 설정의 디스플레이에서 글자 크기를 바꿀 수 있어요.");
        }

        private LinearLayout brand() {
            LinearLayout b=line(); ImageView logo=new ImageView(a);
            logo.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
            b.addView(logo,lp(d(32),d(32))); gap(b,9);
            b.addView(type("BinCut",24,INK,true),fill()); return b;
        }
        private void show(int id) {
            if (welcome || id < 0 || id >= tabs.length) return;
            if (selectedTab==2 && id!=2) rememberDraft();
            selectedTab=id; int token=++epoch;
            if (android.os.Build.VERSION.SDK_INT>=33) updateSystemBack();
            backBar.removeAllViews(); backBar.setVisibility(View.VISIBLE);
            backBar.setMinimumHeight(d(62)); backBar.setPadding(id==0?pad:d(4),d(4),d(10),d(4));
            if (id==0) backBar.addView(brand(),fill());
            else {
                backBar.addView(iconButton("back","뒤로가기",()->navigateBack()),lp(d(48),W));
                TextView title=type(new String[]{"","갤러리","숏폼 편집","내 작품","더보기"}[id],22,INK,true);
                title.setAccessibilityHeading(true); backBar.addView(title,fill());
            }
            if (id==1 || id==3) backBar.addView(iconButton("refresh","새로고침",()->show(id)),lp(d(48),W));
            if (id==0) backBar.addView(iconButton("share","사진이나 동영상 공유",()->chooseShareMedia()),lp(d(48),W));
            bottom.setVisibility(View.VISIBLE);
            for (int i=0;i<5;i++) {
                int tint=i==id?LIME:SUB;
                navCells[i].setSelected(i==id); navLabels[i].setTextColor(tint);
                navLabels[i].setBackgroundColor(0);
                navIcons[i].setBackground(i==id?shape(SHADE,12):null);
                navIcons[i].tint=tint; navIcons[i].invalidate();
            }
            tabHost.removeAllViews();
            View root;
            if (id==2) { if (editor==null) editor=editorPage(); root=editor; }
            else if (id==4) root=more();
            else root=library(id,token);
            tabHost.addView(root,new FrameLayout.LayoutParams(F,F)); appRoot.requestApplyInsets();
        }
        private View feature() {
            LinearLayout card=col(); touch(card,PANEL,23,()->{
                if (isRunning) switchTab(2); else chooseVideo();
            });
            card.setPadding(pad,d(18),pad,d(18));
            LinearLayout top=line();
            top.addView(mark("film",LIME),lp(d(26),d(26))); gap(top,8);
            top.addView(type("숏폼 제작",14,LIME,true),fill());
            card.addView(top,lp(F,W)); gap(card,12);
            card.addView(type(isRunning?"편집으로 돌아가기":"새 숏폼 만들기",26,INK,true),lp(F,W));
            gap(card,4); card.addView(type(isRunning?processingStage:"긴 영상에서 하이라이트를 골라요",16,SUB,false),lp(F,W));
            gap(card,16);
            TextView cta=type(isRunning?"편집 계속하기":"동영상 선택   →",16,BG,true);
            cta.setGravity(Gravity.CENTER); cta.setPadding(d(12),d(12),d(12),d(12));
            cta.setBackground(shape(LIME,14)); card.addView(cta,lp(F,W));
            return card;
        }
        private final class Media {
            final android.net.Uri uri;
            final String name, info;
            final boolean video;
            Media(android.net.Uri uri,String name,String info,boolean video) {
                this.uri=uri; this.name=name; this.info=info; this.video=video;
            }
        }
        private void addMedia(java.util.LinkedHashMap<String,Media> entries, Media item) {
            if(item.uri!=null) entries.putIfAbsent(item.uri.toString(),item);
        }
        private View library(int id,int token) {
            LinearLayout p=col(); p.setPadding(pad,0,pad,0);
            android.widget.ListView list=new android.widget.ListView(a);
            list.setDivider(null); list.setDividerHeight(0); list.setVerticalScrollBarEnabled(false);
            list.setClipToPadding(false); list.setPadding(0,0,0,d(12));
            LinearLayout top=col(); gap(top,8);
            if(id==0) {
                top.addView(feature(),lp(F,W));
                if (!isRunning && prefs.getBoolean("remember",true) && prefs.contains("draft")) {
                    gap(top,12);
                    top.addView(menu("edit","마지막 편집 이어하기","",this::resumeDraft),lp(F,W));
                }
                heading(top,"최근 작업");
            }
            if(id==1) {
                top.addView(action("파일에서 선택",false,()->chooseVideo()),lp(F,W)); gap(top,12);
                if (!hasVideoLibraryPermission()) {
                    gap(top,22);
                    top.addView(type("갤러리 접근이 꺼져 있어요",19,INK,true),lp(F,W)); gap(top,8);
                    top.addView(type("이 기기의 동영상 목록을 보려면 접근을 허용해 주세요.",15,SUB,false),lp(F,W));
                    gap(top,16); top.addView(action("동영상 접근 설정",true,this::manageAccess),lp(F,W));
                    return scroll(top);
                }
                if(android.os.Build.VERSION.SDK_INT>=34 && checkSelfPermission("android.permission.READ_MEDIA_VIDEO")!=0) {
                    top.addView(menu("gallery","선택한 동영상만 표시","변경",this::manageAccess),lp(F,W));
                }
            }
            if(id==3 && !isRunning && !exportedVideos.isEmpty()) {
                top.addView(menu("share","최근 완성본 게시 준비",exportedVideos.size()+"편",this::preparePost),lp(F,W)); gap(top,12);
            }
            if(id==3 && !exportedSubtitles.isEmpty() && !isRunning) {
                top.addView(menu("text","최근 자막 공유","SRT",()->shareSubtitles()),lp(F,W)); gap(top,12);
            }
            TextView status=type("불러오는 중…",15,SUB,false); status.setPadding(0,d(12),0,d(18));
            top.addView(status,lp(F,W)); list.addHeaderView(top,null,false);
            java.util.ArrayList<Media> rows=new java.util.ArrayList<>();
            android.widget.BaseAdapter adapter=new android.widget.BaseAdapter(){
                public int getCount(){return rows.size();}
                public Media getItem(int i){return rows.get(i);}
                public long getItemId(int i){return i;}
                public View getView(int index, View reused, android.view.ViewGroup container) {
                    Media m=rows.get(index);
                    return mediaRow(m,id);
                }
            };
            list.setAdapter(adapter); p.addView(list,grow());
            java.util.LinkedHashMap<String,Media> entries=new java.util.LinkedHashMap<>();
            if(id==0) for(int i=localFeedItems.size()-1;i>=0 && entries.size()<3;i--){
                FeedItem f=localFeedItems.get(i);
                addMedia(entries,new Media(f.uri,f.title,"공유한 "+(f.isVideo?"동영상":"사진"),f.isVideo));
            }
            if(id!=1) for(int i=exportedVideos.size()-1;i>=0;i--){
                android.net.Uri u=exportedVideos.get(i);
                addMedia(entries,new Media(u,"숏폼 "+(i+1),"최근 저장",true));
            }
            if (isRunning && id!=1) {
                display(rows,entries,id,status,adapter,false); return p;
            }
            worker.execute(()->{
                boolean failed=false;
                try {
                    for(VideoItem item:queryVideos(id!=1)){
                        if(id==0 && entries.size()>=6) break;
                        String info=formatDuration(item.durationSeconds)+"  ·  "+formatStorageSize(item.sizeBytes);
                        addMedia(entries,new Media(item.uri,item.name,info,true));
                    }
                } catch(RuntimeException ex) { failed=true; }
                final boolean error=failed;
                runOnUiThread(()->{
                    if(epoch!=token || activityDestroyed || isFinishing())return;
                    display(rows,entries,id,status,adapter,error);
                });
            });
            return p;
        }
        private void display(java.util.List<Media> rows,java.util.Map<String,Media> entries,int id,
                             TextView status,android.widget.BaseAdapter adapter,boolean error) {
            for(Media m:entries.values()) {
                if(id==0 && rows.size()>=6) break;
                rows.add(m);
            }
            if (rows.isEmpty()) status.setText(error?"목록을 불러올 수 없어요. 잠시 후 다시 열어 주세요.":
                id==0?"편집하거나 공유한 영상이 여기에 표시돼요.":id==1?"표시할 동영상이 없어요.":"저장한 숏폼이 여기에 표시돼요.");
            else status.setVisibility(View.GONE);
            adapter.notifyDataSetChanged();
        }
        private View mediaRow(Media m,int id) {
            LinearLayout row=line();
            touch(row,0,13,()->{
                if(id==1) openEditorWithVideo(m.uri,m.name);
                else openMediaExternally(m.uri,m.video);
            });
            row.setPadding(0,d(9),0,d(9));
            ImageView image=new ImageView(a);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP); image.setBackground(shape(RAISED,12));
            image.setClipToOutline(true);
            long key=thumbnailCacheKey(m.uri); image.setTag(Long.valueOf(key)); bindThumbnail(image,m.uri,key);
            row.addView(image,lp(d(large()?62:85),d(66))); gap(row,13);
            LinearLayout detail=col(); TextView title=type(m.name,16,INK,true);
            title.setMaxLines(2); title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            detail.addView(title,lp(F,W)); gap(detail,3); detail.addView(type(m.info,13,SUB,false),lp(F,W));
            row.addView(detail,fill());
            if(id!=1) row.addView(iconButton("more",m.name+" 작업",()->{
                new android.app.AlertDialog.Builder(a).setTitle(m.name)
                    .setItems(m.video?new String[]{"공유","다시 편집","표지 만들기"}:new String[]{"공유"},(dialog,which)->{
                        if(which==0) shareSingleMedia(m.uri,m.video?"영상 공유":"사진 공유");
                        else if(which==1) openEditorWithVideo(m.uri,m.name);
                        else if(isRunning) hint("편집이 끝나면 표지를 만들 수 있어요.");
                        else new CoverPicker(m.uri).open();
                    }).show();
            }),lp(d(48),W));
            return row;
        }
        private View menu(String symbol,String label,String detail,Runnable fn) {
            LinearLayout row=line(); touch(row,PANEL,16,fn); row.setPadding(d(14),d(13),d(12),d(13));
            row.setMinimumHeight(d(60)); row.addView(mark(symbol,INK),lp(d(22),d(22))); gap(row,13);
            LinearLayout words=box(large()); TextView title=type(label,16,INK,false);
            words.addView(title,large()?lp(F,W):fill());
            if(detail!=null && !detail.isEmpty()) {
                TextView value=type(detail,14,SUB,false);
                words.addView(value,large()?lp(F,W):lp(W,W));
            }
            row.addView(words,fill()); gap(row,6); row.addView(mark("right",SUB),lp(d(18),d(18)));
            return row;
        }
        private void menuRow(LinearLayout host,String icon,String title,String detail,Runnable run) {
            host.addView(menu(icon,title,detail,run),lp(F,W)); gap(host,6);
        }
        private View more() {
            LinearLayout p=col(); p.setPadding(pad,0,pad,pad);
            heading(p,"MY");
            menuRow(p,"person","기본 크레딧","",this::rename);
            menuRow(p,"folder","저장 위치","",this::folders);
            LinearLayout memory=group(p);
            toggle(memory,"마지막 편집 기억",prefs.getBoolean("remember",true),(v,on)->{
                SharedPreferences.Editor db=prefs.edit().putBoolean("remember",on);
                if(!on) db.remove("draft");
                db.apply();
                if(on) rememberDraft();
                else hint("이어하기 기록을 지웠어요. 원본과 완성본은 유지됩니다.");
            });
            heading(p,"설정");
            menuRow(p,"shield","동영상 접근",accessLabel(),this::manageAccess);
            menuRow(p,"text","글자 크기","휴대폰 설정",this::displaySettings);
            menuRow(p,"info","앱 정보","",this::about);
            return scroll(p);
        }
        private void rename() {
            LinearLayout wrap=col(); wrap.setPadding(pad,d(10),pad,0);
            String before=prefs.getString("credit","@BinCut");
            EditText input=field(before,"@채널명");
            input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(20)});
            wrap.addView(input,lp(F,W));
            new android.app.AlertDialog.Builder(a).setTitle("기본 크레딧").setMessage("편집할 때 사용할 채널명을 입력해 주세요.")
                .setView(wrap).setNegativeButton("취소",null).setPositiveButton("저장",(dialog,which)->{
                    String value=input.getText().toString().trim();
                    if(value.isEmpty()) value="@BinCut";
                    prefs.edit().putString("credit",value).apply();
                    if(watermarkInput!=null && before.equals(watermarkInput.getText().toString())) watermarkInput.setText(value);
                }).show();
        }
        private void folders() {
            String[] paths={"Movies/BinCut","Download/BinCut/Subtitles","Pictures/BinCut"};
            new android.app.AlertDialog.Builder(a).setTitle("저장 위치")
                .setItems(new String[]{"영상   "+paths[0],"자막   "+paths[1],"표지   "+paths[2]},(dlg,i)->{
                    android.net.Uri path=android.provider.DocumentsContract.buildDocumentUri(
                        "com.android.externalstorage.documents","primary:"+paths[i]);
                    if(!launch(new android.content.Intent(android.content.Intent.ACTION_VIEW)
                       .setDataAndType(path,android.provider.DocumentsContract.Document.MIME_TYPE_DIR)))
                        hint("파일 앱에서 "+paths[i]+" 폴더를 열어 주세요.");
                }).show();
        }
        private void about() {
            String version="";
            try { version=getPackageManager().getPackageInfo(getPackageName(),0).versionName; }
            catch(android.content.pm.PackageManager.NameNotFoundException ignored) {}
            android.app.AlertDialog.Builder builder=new android.app.AlertDialog.Builder(a)
                .setTitle(getApplicationInfo().loadLabel(getPackageManager())+" "+version)
                .setMessage("원본은 그대로 두고 편집한 영상만 기기에 저장해요.")
                .setPositiveButton("닫기",null);
            if(lastErrorDetails!=null && !lastErrorDetails.isEmpty())
                builder.setNeutralButton("오류 기록 저장",(dialog,i)->saveErrorLog());
            builder.show();
        }

        private EditText field(String value,String hint) {
            EditText input=new EditText(a); input.setText(value);
            input.setContentDescription(hint); input.setHint(hint);
            input.setTextColor(INK); input.setHintTextColor(SUB);
            input.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP,16);
            input.setBackground(shape(RAISED,12)); input.setMinimumHeight(d(50));
            input.setPadding(d(12),d(10),d(12),d(10));
            input.setSingleLine(true); input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
            return input;
        }
        private LinearLayout group(LinearLayout host) {
            LinearLayout b=col(); b.setPadding(d(15),d(4),d(15),d(4)); b.setBackground(shape(PANEL,18));
            host.addView(b,lp(F,W)); return b;
        }
        private TextView setting(LinearLayout host,String label,String value,Runnable change) {
            LinearLayout r=box(large()); touch(r,0,12,change);
            r.setPadding(0,d(12),0,d(12)); r.setMinimumHeight(d(58));
            r.addView(type(label,16,INK,false),large()?lp(F,W):fill());
            TextView v=type(value,15,LIME,true);
            v.setMaxWidth(Math.max(d(112), getResources().getDisplayMetrics().widthPixels/2-d(22)));
            if(large()) v.setMaxWidth(Integer.MAX_VALUE);
            v.setGravity(large()?Gravity.START|Gravity.CENTER_VERTICAL:Gravity.END|Gravity.CENTER_VERTICAL);
            r.addView(v,large()?lp(F,W):lp(W,W)); host.addView(r,lp(F,W)); return v;
        }
        private android.widget.Switch toggle(LinearLayout host,String name,boolean initial,android.widget.CompoundButton.OnCheckedChangeListener change) {
            android.widget.Switch sw=new android.widget.Switch(a); sw.setText(name); sw.setTextColor(INK);
            sw.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP,16); sw.setSwitchPadding(d(12));
            sw.setMinHeight(d(58)); sw.setPadding(0,d(8),0,d(8)); sw.setChecked(initial);
            int[][] states=new int[][]{{android.R.attr.state_checked},{}};
            sw.setThumbTintList(new android.content.res.ColorStateList(states,new int[]{LIME,0xffced1d7}));
            sw.setTrackTintList(new android.content.res.ColorStateList(states,new int[]{0xff577431,0xff525961}));
            sw.setOnCheckedChangeListener(change); host.addView(sw,lp(F,W));
            return sw;
        }
        private LinearLayout fold(LinearLayout host,String label) {
            LinearLayout section=col(); section.setVisibility(View.GONE);
            LinearLayout r=line(); r.setPadding(d(14),d(14),d(12),d(14));
            r.addView(type(label,16,INK,true),fill()); Mark chevron=mark("right",SUB);
            r.addView(chevron,lp(d(22),d(22))); touch(r,PANEL,15,()->{
                boolean expand=section.getVisibility()!=View.VISIBLE;
                section.setVisibility(expand?View.VISIBLE:View.GONE);
                chevron.setRotation(expand?90:0);
                r.setContentDescription(label+(expand?", 펼쳐짐":", 접힘"));
            });
            r.setContentDescription(label+", 접힘");
            gap(host,12); host.addView(r,lp(F,W)); section.setPadding(0,d(6),0,0);
            host.addView(section,lp(F,W)); return group(section);
        }
        private String modeName() {
            if(clipLengthSeconds==15 && clipCount==3 && prioritizeSound && !prioritizeVoice) return "게임";
            if(clipLengthSeconds==20 && clipCount==3 && !prioritizeSound && !prioritizeVoice) return "여행";
            if(clipLengthSeconds==30 && clipCount==2 && prioritizeSound && prioritizeVoice) return "말 중심";
            return "직접 설정";
        }
        private void refreshPlan() {
            if(modeLabel==null || capacity==null || applying)return;
            modeLabel.setText(modeName()+"  ▾");
            int span=Math.max(1,Math.min(clipLengthSeconds,sourceDurationSeconds));
            int possible=Math.min(clipCount,sourceDurationSeconds/span);
            boolean shorter=span<clipLengthSeconds || possible<clipCount;
            capacity.setVisibility(sourceDurationSeconds>=10 && shorter?View.VISIBLE:View.GONE);
            if(shorter && sourceDurationSeconds>=10)
                capacity.setText("원본 길이에 맞춰 "+formatClipLength(span)+"씩 "+possible+"편을 추천해요.");
        }
        private void quickSettings() {
            if(isRunning){hint("편집이 끝난 뒤 설정을 바꿀 수 있어요.");return;}
            java.util.List<String> rows=new java.util.ArrayList<>();
            rows.add("게임  ·  15초 × 3편  ·  큰 소리");
            rows.add("여행  ·  20초 × 3편  ·  고르게");
            rows.add("말 중심  ·  30초 × 2편  ·  말소리");
            rows.add("현재 설정을 내 설정으로 저장");
            if(prefs.contains("preset")) rows.add("내 설정 불러오기");
            new android.app.AlertDialog.Builder(a).setTitle("빠른 설정")
                .setItems(rows.toArray(new String[0]),(dlg,i)->{
                    if(i==3) {
                        if(storePlan(false))hint("길이·개수·추천 기준과 자막 설정을 저장했어요.");
                        return;
                    }
                    if(i==4) {
                        org.json.JSONObject saved=readPlan("preset");
                        if(saved!=null) applyPlan(saved);
                        return;
                    }
                    applyOptions(new int[]{15,20,30}[i],i==2?2:3,i!=1,i==2,createSubtitles);
                }).setNegativeButton("닫기",null).show();
        }
        private void applyOptions(int length,int count,boolean sound,boolean voice,boolean captions) {
            applying=true;
            try {
                clipLengthSeconds=Math.max(10,Math.min(300,length));
                clipCount=Math.max(1,Math.min(20,count));
                prioritizeSound=sound; prioritizeVoice=voice; createSubtitles=captions;
                if(editor==null)return;
                durationValueView.setText(formatClipLength(clipLengthSeconds)+"  ▾");
                countValueView.setText(String.valueOf(clipCount));
                soundSwitch.setChecked(sound); voiceSwitch.setChecked(voice); captionSwitch.setChecked(captions);
                languageBox.setVisibility(captions?View.VISIBLE:View.GONE);
                speechLanguageView.setText(speechLanguageName(speechLanguage)+"  ▾");
                targetLanguageView.setText(targetLanguageName(targetLanguage)+"  ▾");
            } finally { applying=false; refreshPlan(); }
        }
        private boolean storePlan(boolean draft) {
            try {
                org.json.JSONObject plan=new org.json.JSONObject()
                    .put("length",clipLengthSeconds).put("count",clipCount).put("voice",prioritizeVoice)
                    .put("sound",prioritizeSound).put("caps",createSubtitles)
                    .put("speech",speechLanguage).put("target",targetLanguage);
                if(draft) {
                    plan.put("uri",sourceUri.toString()).put("name",sourceName)
                        .put("title",titleInput.getText().toString()).put("credit",watermarkInput.getText().toString())
                        .put("position",watermarkPosition).put("badge",topicBadgeMode).put("badgeValue",topicBadgeValue);
                }
                prefs.edit().putString(draft?"draft":"preset",plan.toString()).apply();
                return true;
            } catch(org.json.JSONException e){if(!draft)hint("설정을 저장하지 못했어요.");return false;}
        }
        private org.json.JSONObject readPlan(String key) {
            try {return new org.json.JSONObject(prefs.getString(key,"")); }
            catch(org.json.JSONException e){
                prefs.edit().remove(key).apply(); hint("기록을 읽을 수 없어요. 다시 선택해 주세요.");return null;
            }
        }
        private void applyPlan(org.json.JSONObject plan) {
            speechLanguage=plan.optString("speech",speechLanguage);
            targetLanguage=plan.optString("target",targetLanguage);
            applyOptions(plan.optInt("length",clipLengthSeconds),plan.optInt("count",clipCount),
                plan.optBoolean("sound",prioritizeSound),plan.optBoolean("voice",prioritizeVoice),
                plan.optBoolean("caps",createSubtitles));
        }
        private void rememberDraft() {
            if(prefs.getBoolean("remember",true) && editor!=null && sourceUri!=null && sourceDurationSeconds>=10)
                storePlan(true);
        }
        private void resumeDraft() {
            if(isRunning || (editor!=null && sourceUri!=null && sourceDurationSeconds>=10)){switchTab(2);return;}
            org.json.JSONObject draft=readPlan("draft");
            if(draft==null){show(0);return;}
            android.net.Uri uri=android.net.Uri.parse(draft.optString("uri",""));
            final int ticket=epoch;
            worker.execute(()->{
                boolean ok=false;
                if("content".equals(uri.getScheme())) {
                    try(android.content.res.AssetFileDescriptor fd=getContentResolver().openAssetFileDescriptor(uri,"r")){
                        ok=fd!=null;
                    } catch(java.io.IOException|RuntimeException ignored){}
                }
                final boolean readable=ok;
                runOnUiThread(()->{
                    if(ticket!=epoch || isFinishing() || activityDestroyed || isRunning)return;
                    if(!readable) {
                        new android.app.AlertDialog.Builder(a).setTitle("원본을 다시 선택해 주세요")
                            .setMessage("영상이 이동했거나 접근 권한이 바뀌었어요. 편집 설정은 다시 쓸 수 있어요.")
                            .setPositiveButton("다시 선택",(dlg,i)->{restoreDraft(draft);chooseVideo();})
                            .setNeutralButton("기록 지우기",(dlg,i)->{prefs.edit().remove("draft").apply();show(0);})
                            .setNegativeButton("취소",null).show();return;
                    }
                    restoreDraft(draft);
                    openEditorWithVideo(uri,draft.optString("name","선택한 영상"));
                });
            });
        }
        private void restoreDraft(org.json.JSONObject draft) {
            topicBadgeMode=draft.optString("badge",topicBadgeMode);
            topicBadgeValue=draft.optString("badgeValue",topicBadgeValue);
            watermarkPosition=draft.optString("position",watermarkPosition);
            applyPlan(draft);
            if(editor==null) editor=editorPage();
            titleInput.setText(draft.optString("title","BinCut 하이라이트"));
            watermarkInput.setText(draft.optString("credit",prefs.getString("credit","@BinCut")));
            watermarkPositionView.setText(watermarkPosition+"  ▾");
            topicBadgeView.setText(topicBadgeSummary());
        }
        private final class CoverPicker {
            private final android.net.Uri video;
            private final ImageView preview=new ImageView(a);
            private final android.widget.SeekBar timeline=new android.widget.SeekBar(a);
            private final TextView info=type("",14,SUB,false);
            private android.app.AlertDialog dialog;
            private Button saveCover;
            private android.graphics.Bitmap frame;
            private volatile int request;
            private long duration;
            CoverPicker(android.net.Uri video){this.video=video;}
            void open() {
                LinearLayout content=col();content.setBackgroundColor(PANEL);
                content.setPadding(pad,d(12),pad,d(16));
                preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
                preview.setBackground(shape(BG,12)); preview.setContentDescription("저장할 표지");
                content.addView(preview,lp(F,Math.min(d(285),getResources().getDisplayMetrics().heightPixels/3)));
                gap(content,10);content.addView(info,lp(F,W));
                timeline.setMax(1000); timeline.setProgress(200);
                timeline.setContentDescription("표지로 쓸 장면 선택");
                timeline.setProgressTintList(android.content.res.ColorStateList.valueOf(LIME));
                timeline.setThumbTintList(android.content.res.ColorStateList.valueOf(LIME));
                content.addView(timeline,lp(F,d(48)));
                saveCover=action("JPG 표지 저장",true,this::saveFrame);
                content.addView(saveCover,lp(F,W));
                timeline.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener(){
                    public void onProgressChanged(android.widget.SeekBar bar,int value,boolean user){
                        if(!user)return;
                        saveCover.setEnabled(false); request++;
                        info.setText(position(duration,value)+"  ·  장면 선택 중");
                        bar.removeCallbacks(decode); bar.postDelayed(decode,180);
                    }
                    public void onStartTrackingTouch(android.widget.SeekBar bar){}
                    public void onStopTrackingTouch(android.widget.SeekBar bar){bar.removeCallbacks(decode);decode.run();}
                });
                dialog=new android.app.AlertDialog.Builder(a).setTitle("표지 만들기").setView(scroll(content))
                        .setNegativeButton("닫기",null).create();
                dialog.setOnDismissListener(dlg->{request++;timeline.removeCallbacks(decode);preview.setImageDrawable(null);frame=null;});
                dialog.show(); decode.run();
            }
            private String position(long ms,int value){
                return String.format(java.util.Locale.KOREA,"%.1f초 / %.1f초",ms*value/1000000.0,ms/1000.0);
            }
            private final Runnable decode=()->loadFrame(timeline.getProgress());
            private void loadFrame(int value) {
                int ticket=++request;
                saveCover.setEnabled(false); info.setText("장면을 불러오는 중…");
                worker.execute(()->{
                    if(ticket!=request)return;
                    long ms=0; android.graphics.Bitmap image=null;
                    try {
                        android.media.MediaMetadataRetriever reader=new android.media.MediaMetadataRetriever();
                        try {
                            reader.setDataSource(a,video);
                            ms=Long.parseLong(reader.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION));
                            if(ms>0)image=reader.getScaledFrameAtTime(Math.min(ms*value,Math.max(0,ms-1)*1000),
                                android.media.MediaMetadataRetriever.OPTION_CLOSEST,1080,1920);
                        } finally {reader.release();}
                    } catch(Exception ignored){}
                    final android.graphics.Bitmap loaded=image; final long length=ms;
                    runOnUiThread(()->{
                        if(ticket!=request || activityDestroyed || isFinishing() || !dialog.isShowing()){
                            if(loaded!=null)loaded.recycle();return;
                        }
                        duration=length; frame=loaded; preview.setImageBitmap(loaded);
                        info.setText(loaded==null?"이 장면을 열 수 없어요. 다른 위치를 골라 주세요.":position(length,value));
                        saveCover.setEnabled(loaded!=null);
                    });
                });
            }
            private void saveFrame() {
                final android.graphics.Bitmap image=frame;
                if(image==null)return;
                saveCover.setEnabled(false);timeline.setEnabled(false);info.setText("저장 중…");
                worker.execute(()->{
                    android.content.ContentResolver resolver=getContentResolver();
                    android.net.Uri item=null; boolean saved=false;
                    try {
                        android.content.ContentValues values=new android.content.ContentValues();
                        values.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME,"BinCut_"+System.currentTimeMillis()+".jpg");
                        values.put(android.provider.MediaStore.MediaColumns.MIME_TYPE,"image/jpeg");
                        values.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,"Pictures/BinCut");
                        values.put(android.provider.MediaStore.MediaColumns.IS_PENDING,1);
                        item=resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);
                        if(item==null)throw new java.io.IOException();
                        try(java.io.OutputStream out=resolver.openOutputStream(item)){
                            if(out==null || !image.compress(android.graphics.Bitmap.CompressFormat.JPEG,94,out))
                                throw new java.io.IOException();
                        }
                        values.clear();values.put(android.provider.MediaStore.MediaColumns.IS_PENDING,0);
                        saved=resolver.update(item,values,null,null)==1;
                    } catch(java.io.IOException|RuntimeException ignored){}
                    if(!saved && item!=null)try{resolver.delete(item,null,null);}catch(RuntimeException ignored){}
                    final boolean ok=saved;
                    runOnUiThread(()->{
                        if(activityDestroyed || isFinishing())return;
                        if(ok){if(dialog.isShowing())dialog.dismiss();hint("Pictures/BinCut에 표지를 저장했어요.");}
                        else if(dialog.isShowing()){
                            info.setText("저장하지 못했어요. 남은 공간을 확인해 주세요.");
                            timeline.setEnabled(true);saveCover.setEnabled(true);
                        } else hint("표지를 저장하지 못했어요.");
                    });
                });
            }
        }
        private String postText() {
            String title=titleInput.getText().toString().trim();
            String credit=watermarkInput.getText().toString().trim();
            String mode=modeName();
            String tags=mode.equals("게임")?"#게임 #하이라이트 #숏폼":mode.equals("여행")?"#여행 #여행기록 #숏폼":"#숏폼";
            if(credit.equals("@BinCut"))credit="";
            return (title.isEmpty()?"":title+"\n")+(credit.isEmpty()?"":credit+"\n")+"\n"+tags;
        }
        private void preparePost() {
            if(isRunning || exportedVideos.isEmpty()){ hint("완성한 영상이 없어요.");return; }
            LinearLayout content=col(); content.setBackgroundColor(PANEL);
            content.setPadding(pad,d(14),pad,d(16));
            content.addView(type("영상 "+exportedVideos.size()+"편과 함께 보낼 문구",15,INK,true),lp(F,W));
            gap(content,10);
            EditText copy=field(resultCopy,"게시 문구");
            copy.setSingleLine(false); copy.setMinLines(3); copy.setMaxLines(7);
            copy.setGravity(Gravity.TOP|Gravity.START);
            copy.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_ENTER_ACTION);
            content.addView(copy,lp(F,W));
            android.widget.Switch subs=toggle(content,"SRT 자막 "+exportedSubtitles.size()+"개 포함",false,(v,on)->{});
            if(exportedSubtitles.isEmpty())subs.setVisibility(View.GONE);
            gap(content,10);
            content.addView(action("문구 복사",false,()->{
                resultCopy=copy.getText().toString().trim();
                if(resultCopy.isEmpty()){hint("먼저 문구를 입력해 주세요.");return;}
                android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("BinCut",resultCopy));
                if(android.os.Build.VERSION.SDK_INT<33) hint("문구를 복사했어요.");
            }),lp(F,W));
            gap(content,10);
            content.addView(type("받는 앱에 따라 문구나 자막 파일이 빠질 수 있어요.",13,SUB,false),lp(F,W));
            android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(a).setTitle("게시 준비")
                .setView(scroll(content)).setPositiveButton("공유 앱 선택",(dlg,i)->
                    sharePost(copy.getText().toString().trim(),subs.isChecked()))
                .setNegativeButton("닫기",null).create();
            dialog.setOnDismissListener(dlg->resultCopy=copy.getText().toString().trim());
            dialog.show();
        }
        private void sharePost(String copy,boolean subtitles) {
            java.util.ArrayList<android.net.Uri> files=new java.util.ArrayList<>(exportedVideos);
            if(files.isEmpty() || isRunning)return;
            if(subtitles)files.addAll(exportedSubtitles);
            boolean many=files.size()>1;
            android.content.Intent send=new android.content.Intent(many?android.content.Intent.ACTION_SEND_MULTIPLE:
                    android.content.Intent.ACTION_SEND);
            send.setType(subtitles?"*/*":"video/mp4");
            if(!copy.isEmpty())send.putExtra(android.content.Intent.EXTRA_TEXT,copy);
            if(many)send.putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM,files);
            else send.putExtra(android.content.Intent.EXTRA_STREAM,files.get(0));
            android.content.ClipData grants=new android.content.ClipData("BinCut",new String[]{send.getType()},
                new android.content.ClipData.Item(files.get(0)));
            for(int i=1;i<files.size();i++)grants.addItem(new android.content.ClipData.Item(files.get(i)));
            send.setClipData(grants);
            send.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            try {startActivity(android.content.Intent.createChooser(send,"완성본 공유"));}
            catch(RuntimeException e){hint("이 파일을 함께 보낼 수 없어요. 영상과 자막을 따로 공유해 주세요.");}
        }
        private View editorPage() {
            LinearLayout shell=col(); page=col(); page.setPadding(pad,d(8),pad,d(18));
            editorBody=scroll(page); shell.addView(editorBody,grow());
            sourceStrip=line(); sourceStrip.setPadding(d(12),d(12),d(6),d(12));
            sourceStrip.setBackground(shape(PANEL,18));
            thumbnailView=new ImageView(a); thumbnailView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumbnailView.setBackground(shape(RAISED,10)); thumbnailView.setClipToOutline(true);
            sourceStrip.addView(thumbnailView,lp(d(58),d(62))); gap(sourceStrip,12);
            LinearLayout source=col(); sourceNameView=type("",16,INK,true);
            sourceNameView.setMaxLines(2); sourceNameView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            sourceMetaView=type("",13,SUB,false);
            source.addView(sourceNameView,lp(F,W)); source.addView(sourceMetaView,lp(F,W));
            sourceStrip.addView(source,fill());
            sourceStrip.addView(iconButton("change","동영상 변경",()->{
                if(!isRunning)chooseVideo(); else hint("편집이 끝나면 영상을 변경할 수 있어요.");
            }),lp(d(48),W)); page.addView(sourceStrip,lp(F,W));
            heading(page,"영상 설정");
            LinearLayout basic=group(page);
            modeLabel=setting(basic,"빠른 설정",modeName()+"  ▾",this::quickSettings);
            rule(basic);
            durationValueView=setting(basic,"길이",formatClipLength(clipLengthSeconds)+"  ▾",()->showDurationPicker());
            rule(basic);
            LinearLayout number=box(large()); number.setPadding(0,d(5),0,d(5));
            number.addView(type("개수",16,INK,false),large()?lp(F,W):fill());
            LinearLayout step=line();
            step.addView(iconButton("minus","한 편 줄이기",()->updateCount(-1)),lp(d(48),W));
            countValueView=type(String.valueOf(clipCount),17,LIME,true);
            countValueView.setMinWidth(d(34)); countValueView.setGravity(Gravity.CENTER);
            step.addView(countValueView,lp(W,W));
            step.addView(iconButton("plus","한 편 늘리기",()->updateCount(1)),lp(d(48),W));
            number.addView(step,lp(W,W)); basic.addView(number,lp(F,W));
            capacity=type("",14,SUB,false); capacity.setPadding(0,0,0,d(10));
            basic.addView(capacity,lp(F,W));
            heading(page,"자막 설정");
            LinearLayout captions=group(page); languageBox=col();
            captionSwitch=toggle(captions,"자동 자막",createSubtitles,(v,on)->{
                createSubtitles=on; languageBox.setVisibility(on?View.VISIBLE:View.GONE);
            });
            captions.addView(languageBox,lp(F,W)); rule(languageBox);
            speechLanguageView=setting(languageBox,"음성 언어",speechLanguageName(speechLanguage)+"  ▾",()->showSpeechLanguagePicker());
            targetLanguageView=setting(languageBox,"자막 언어",targetLanguageName(targetLanguage)+"  ▾",()->showTargetLanguagePicker());
            TextView note=type("영상에 자막을 입히고 SRT도 저장해요. 처음에는 음성 모델을 내려받아요.",14,SUB,false);
            note.setPadding(0,0,0,d(12)); languageBox.addView(note,lp(F,W));
            languageBox.setVisibility(createSubtitles?View.VISIBLE:View.GONE);
            heading(page,"추가 설정");
            LinearLayout style=fold(page,"제목·배지·크레딧");
            heading(style,"숏폼 제목"); titleInput=field("BinCut 하이라이트","숏폼 제목"); style.addView(titleInput,lp(F,W));
            topicBadgeView=setting(style,"상단 배지",topicBadgeSummary(),()->showTopicBadgePicker());
            rule(style); heading(style,"크레딧");
            watermarkInput=field(prefs.getString("credit","@BinCut"),"크레딧"); style.addView(watermarkInput,lp(F,W));
            watermarkPositionView=setting(style,"표시 위치",watermarkPosition+"  ▾",()->showWatermarkPositionPicker());
            LinearLayout filters=fold(page,"장면 추천 기준");
            soundSwitch=toggle(filters,"소리가 큰 장면 우선",prioritizeSound,(v,on)->{prioritizeSound=on;refreshPlan();});
            rule(filters); voiceSwitch=toggle(filters,"말소리 우선",prioritizeVoice,(v,on)->{prioritizeVoice=on;refreshPlan();});
            TextView criteria=type("둘 다 켜면 말소리를 먼저 찾고, 신호가 약하면 음량을 봐요. 둘 다 끄면 영상을 고르게 나눠요.",14,SUB,false);
            criteria.setPadding(0,0,0,d(12));filters.addView(criteria,lp(F,W));
            resultArea=col(); page.addView(resultArea,lp(F,W)); heading(resultArea,"편집 결과");
            outputSummaryView=type("",14,SUB,false); resultArea.addView(outputSummaryView,lp(F,W));
            gap(resultArea,10); resultArea.addView(action("게시 준비",true,this::preparePost),lp(F,W));
            gap(resultArea,6); shareButton=action("영상만 공유",false,()->shareExports());
            resultArea.addView(shareButton,lp(F,W)); gap(resultArea,6);
            shareSubtitlesButton=action("자막만 공유",false,()->shareSubtitles());
            resultArea.addView(shareSubtitlesButton,lp(F,W)); resultArea.setVisibility(View.GONE);
            LinearLayout dock=col(); rule(shell); dock.setPadding(pad,d(9),pad,d(10));
            statusView=type("",14,SUB,false); statusView.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            statusView.setPadding(0,0,0,d(6)); dock.addView(statusView,lp(F,W));
            progressBar=new android.widget.ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
            progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(LIME));
            progressBar.setVisibility(View.GONE); dock.addView(progressBar,lp(F,d(9)));
            editButton=action("스토리 구간 선택",true,()->{ if(sourceUri==null) chooseVideo(); else startEditing(); });
            dock.addView(editButton,lp(F,W)); shell.addView(dock,lp(F,W));
            android.text.TextWatcher observer=new android.text.TextWatcher(){
                public void beforeTextChanged(CharSequence s,int start,int count,int after){}
                public void onTextChanged(CharSequence s,int start,int before,int count){}
                public void afterTextChanged(android.text.Editable text){ syncEditor(); }
            };
            statusView.addTextChangedListener(observer); outputSummaryView.addTextChangedListener(observer);
            sourceNameView.addTextChangedListener(observer); sourceMetaView.addTextChangedListener(observer);
            countValueView.addTextChangedListener(observer); durationValueView.addTextChangedListener(observer);
            updateSourceCard(); syncEditor(); return shell;
        }
        private void syncEditor() {
            refreshPlan();
            boolean chosen=sourceUri!=null;
            sourceStrip.setVisibility(chosen?View.VISIBLE:View.GONE);
            editButton.setText(!chosen?"영상 선택":isRunning?"편집 중…":"스토리 구간 선택");
            boolean ready=!isRunning && (!chosen || sourceDurationSeconds>=10);
            editButton.setEnabled(ready); editButton.setAlpha(ready?1f:0.55f);
            String status=statusView.getText().toString();
            boolean quiet=status.isEmpty() || status.startsWith("영상이 준비되었습니다");
            statusView.setVisibility(quiet?View.GONE:View.VISIBLE);
            boolean finished=!isRunning && !exportedVideos.isEmpty();
            if(isRunning && !processing)jobCopy=postText();
            if(finished && processing) {
                resultCopy=jobCopy;
                editorBody.post(()->{if(selectedTab==2 && !isRunning)editorBody.fullScroll(View.FOCUS_DOWN);});
            }
            processing=isRunning;
            resultArea.setVisibility(finished?View.VISIBLE:View.GONE);
            shareSubtitlesButton.setVisibility(exportedSubtitles.isEmpty()?View.GONE:View.VISIBLE);
        }
        private void save(Bundle state) {
            state.putString("bc.post",resultCopy);
            state.putInt("bc.tab",selectedTab); state.putParcelable("bc.uri",sourceUri);
            state.putString("bc.name",sourceName); state.putInt("bc.length",clipLengthSeconds); state.putInt("bc.count",clipCount);
            state.putBoolean("bc.sound",prioritizeSound); state.putBoolean("bc.voice",prioritizeVoice);
            state.putBoolean("bc.captions",createSubtitles); state.putString("bc.speech",speechLanguage);
            state.putString("bc.target",targetLanguage); state.putString("bc.badge",topicBadgeMode);
            state.putString("bc.value",topicBadgeValue); state.putString("bc.position",watermarkPosition);
            if(titleInput!=null) state.putString("bc.title",titleInput.getText().toString());
            if(watermarkInput!=null) state.putString("bc.credit",watermarkInput.getText().toString());
            state.putParcelableArrayList("bc.videos",new java.util.ArrayList<android.net.Uri>(exportedVideos));
            state.putParcelableArrayList("bc.subs",new java.util.ArrayList<android.net.Uri>(exportedSubtitles));
            state.putIntegerArrayList("bc.history",new java.util.ArrayList<Integer>(tabHistory));
        }
        private void restore(Bundle state) {
            if(!state.containsKey("bc.tab") || welcome)return;
            resultCopy=state.getString("bc.post","");
            clipLengthSeconds=state.getInt("bc.length",clipLengthSeconds); clipCount=state.getInt("bc.count",clipCount);
            prioritizeSound=state.getBoolean("bc.sound",prioritizeSound); prioritizeVoice=state.getBoolean("bc.voice",prioritizeVoice);
            createSubtitles=state.getBoolean("bc.captions",createSubtitles);
            speechLanguage=state.getString("bc.speech",speechLanguage); targetLanguage=state.getString("bc.target",targetLanguage);
            topicBadgeMode=state.getString("bc.badge",topicBadgeMode); topicBadgeValue=state.getString("bc.value",topicBadgeValue);
            watermarkPosition=state.getString("bc.position",watermarkPosition);
            exportedVideos.clear(); exportedSubtitles.clear();
            if(state.containsKey("bc.videos")) exportedVideos.addAll(state.<android.net.Uri>getParcelableArrayList("bc.videos"));
            if(state.containsKey("bc.subs")) exportedSubtitles.addAll(state.<android.net.Uri>getParcelableArrayList("bc.subs"));
            if(state.containsKey("bc.history")) { tabHistory.clear(); tabHistory.addAll(state.getIntegerArrayList("bc.history")); }
            sourceUri=state.getParcelable("bc.uri"); sourceName=state.getString("bc.name","");
            if(sourceUri!=null || state.containsKey("bc.title")) {
                editor=editorPage();
                titleInput.setText(state.getString("bc.title","BinCut 하이라이트"));
                watermarkInput.setText(state.getString("bc.credit","@BinCut"));
                if(sourceUri!=null) loadSourceInfo(sourceUri);
            }
            show(state.getInt("bc.tab",0));
        }

        // 24 dp 그리드. 탭 이름은 아이콘과 별개로 시스템 sp를 따른다.
        private final class Mark extends View {
            private final String symbol;
            private final android.graphics.Paint pen=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private int tint;
            Mark(String symbol,int tint) {
                super(MainActivity.this); this.symbol=symbol; this.tint=tint;
                setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                pen.setStrokeCap(android.graphics.Paint.Cap.ROUND); pen.setStrokeJoin(android.graphics.Paint.Join.ROUND);
            }
            private void route(android.graphics.Canvas c,float... xy) {
                android.graphics.Path p=new android.graphics.Path(); p.moveTo(xy[0],xy[1]);
                for(int i=2;i+1<xy.length;i+=2)p.lineTo(xy[i],xy[i+1]);
                c.drawPath(p,pen);
            }
            @Override protected void onDraw(android.graphics.Canvas c) {
                c.save(); c.scale(getWidth()/24f,getHeight()/24f);
                pen.setColor(tint); pen.setStrokeWidth(1.85f); pen.setStyle(android.graphics.Paint.Style.STROKE);
                switch(symbol) {
                    case "home": route(c,3,10,12,2.7f,21,10,21,20,15,20,15,14,9,14,9,20,3,20,3,10); break;
                    case "gallery": c.drawRoundRect(2.5f,3.5f,21.5f,20.5f,4,4,pen); c.drawCircle(8,9,1.6f,pen);
                        route(c,4,18,10,13,13,16,17,11,21,15); break;
                    case "edit": c.drawCircle(6,6,3,pen); c.drawCircle(6,18,3,pen);
                        route(c,8.3f,8,20.5f,20.5f); route(c,8.3f,16,20.5f,3.5f); break;
                    case "play": c.drawRoundRect(3,5.5f,21,21,3,3,pen); route(c,6,2.5f,18,2.5f);
                        route(c,10,10,15,13.3f,10,16.6f,10,10); break;
                    case "more": pen.setStyle(android.graphics.Paint.Style.FILL);
                        for(int x=5;x<=19;x+=7)c.drawCircle(x,12,1.85f,pen); break;
                    case "share": c.drawCircle(5,12,2.5f,pen); c.drawCircle(18,5,2.5f,pen);
                        c.drawCircle(18,19,2.5f,pen); route(c,7.3f,10.8f,15.8f,6.3f); route(c,7.3f,13.2f,15.8f,17.7f); break;
                    case "back": route(c,14.5f,4,6.5f,12,14.5f,20); break;
                    case "right": route(c,9,5,16,12,9,19); break;
                    case "arrow": route(c,5,19,19,5); route(c,6,5,19,5,19,18); break;
                    case "refresh": c.drawArc(3,3,21,21,-45,300,false,pen); route(c,20,3,20,8,15,8); break;
                    case "change": route(c,3,8,20,8,16,4); route(c,21,16,4,16,8,20); break;
                    case "film": c.drawRoundRect(2,3,22,21,3,3,pen);
                        for(int x=7;x<22;x+=5){route(c,x,3,x,7);route(c,x,17,x,21);}
                        route(c,2,7,22,7);route(c,2,17,22,17);route(c,10.5f,10,14,12,10.5f,14,10.5f,10);break;
                    case "person": c.drawCircle(12,7,4,pen); c.drawArc(4,14,20,26,180,180,false,pen); break;
                    case "folder": route(c,2,6,2,19,22,19,22,7,11,7,9,4,2,4,2,6);break;
                    case "shield": route(c,12,2,21,5,20,14,17,18,12,22,7,18,4,14,3,5,12,2);
                        route(c,8,11,11,14,16,9); break;
                    case "text": route(c,2,19,8,4,14,19); route(c,4,14,12,14);
                        c.drawCircle(18,15,3.5f,pen); route(c,21.5f,11.5f,21.5f,19);break;
                    case "info": c.drawCircle(12,12,9.5f,pen);route(c,12,11,12,17);c.drawPoint(12,7,pen);break;
                    case "plus": route(c,12,5,12,19);route(c,5,12,19,12);break;
                    case "minus": route(c,5,12,19,12);break;
                }
                c.restore();
            }
        }
    }
    // End BinCut UI
