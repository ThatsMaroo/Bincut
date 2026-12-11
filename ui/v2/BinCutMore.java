package com.bincut.app;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;

public final class BinCutMore {
    private final Activity host;
    private final Runnable pick, projects, settings;
    private final SharedPreferences prefs;
    private AlertDialog active;

    public BinCutMore(Activity host, Runnable pick, Runnable projects, Runnable settings) {
        this.host = host;
        this.pick = pick;
        this.projects = projects;
        this.settings = settings;
        prefs = host.getSharedPreferences("bincut_intro", Context.MODE_PRIVATE);
    }

    public void onReady(Bundle state) {
        if (!prefs.getBoolean("seen", false) ||
            (state != null && state.getBoolean("introVisible"))) explain();
    }
    public void save(Bundle state) {
        state.putBoolean("introVisible", active != null && active.isShowing());
    }
    private void explain() {
        if (host.isFinishing() || host.isDestroyed() ||
            (active != null && active.isShowing())) return;
        active = new AlertDialog.Builder(host)
            .setTitle("편집할 영상에 대한 접근")
            .setMessage("휴대폰에서 직접 고른 영상만 BinCut이 읽을 수 있어요. 지금 건너뛰어도 만들기에서 다시 선택할 수 있어요.")
            .setPositiveButton("영상 선택", (d,w) -> {seen(); pick.run();})
            .setNegativeButton("나중에", (d,w) -> seen())
            .setOnCancelListener(d -> seen()).show();
    }
    private void seen() { prefs.edit().putBoolean("seen",true).apply(); }
    private int dp(int n) {
        return Math.round(n * host.getResources().getDisplayMetrics().density);
    }
    private TextView label(String title, int size, boolean bold) {
        TextView v = new TextView(host);
        v.setText(title);
        v.setTextColor(0xfff4f7f4);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP,size);
        if (bold) v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        v.setPadding(dp(18),dp(14),dp(18),dp(14));
        return v;
    }
    private void row(LinearLayout parent,String name,Runnable action) {
        TextView v = label(name,16,false);
        v.setMinHeight(dp(60));
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setFocusable(true);
        TypedValue value = new TypedValue();
        if (host.getTheme().resolveAttribute(android.R.attr.selectableItemBackground,value,true))
            v.setBackgroundResource(value.resourceId);
        v.setOnClickListener(view -> action.run());
        parent.addView(v,-1,-2);
    }
    private void system(Intent intent) {
        try {host.startActivity(intent);}
        catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(host,"휴대폰 설정에서 직접 변경해 주세요.",Toast.LENGTH_LONG).show();
        }
    }
    public void attachMenu(View menu) {
        menu.setContentDescription("설정");
        menu.setOnClickListener(v -> new AlertDialog.Builder(host)
            .setView(page()).setNegativeButton("닫기",null).show());
    }
    public void navigation(LinearLayout bar, Runnable bookmarks, int selected) {
        bar.removeAllViews();
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(0xff181214);
        String[] names={"내 작품","＋ 만들기","북마크"};
        Runnable[] actions={projects,pick,bookmarks};
        for(int i=0;i<3;i++){
            final int index=i;
            TextView tab=label(names[i],15,true);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(3),dp(12),dp(3),dp(12));
            tab.setMinHeight(dp(52));
            tab.setSelected(i==selected);
            if(i==selected || i==1) tab.setTextColor(0xfff58491);
            tab.setOnClickListener(v -> actions[index].run());
            bar.addView(tab,new LinearLayout.LayoutParams(0,-2,1f));
        }
    }
    public GridLayout gallery(java.util.List<View> tiles) {
        GridLayout grid=new GridLayout(host);
        grid.setColumnCount(3);
        grid.setBackgroundColor(0xff181214);
        for(int i=0;i<tiles.size();i++){
            GridLayout.LayoutParams lp=new GridLayout.LayoutParams(
                GridLayout.spec(i/3),GridLayout.spec(i%3,1f));
            lp.width=0;
            lp.setGravity(Gravity.FILL_HORIZONTAL);
            lp.setMargins(dp(1),dp(1),dp(1),dp(1));
            grid.addView(tiles.get(i),lp);
        }
        return grid;
    }
    public View page() {
        ScrollView scroll=new ScrollView(host);
        scroll.setBackgroundColor(0xff221a1c);
        LinearLayout body=new LinearLayout(host);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body,-1,-2);
        TextView title=label("설정",22,true);
        title.setTextColor(0xfff58491);
        body.addView(title);
        row(body,"편집 설정",settings);
        row(body,"영상 접근 및 권한",() -> new AlertDialog.Builder(host)
            .setMessage("직접 선택한 영상만 불러옵니다. 앱 권한은 휴대폰 설정에서 확인할 수 있어요.")
            .setPositiveButton("앱 정보",(d,w)->system(new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+host.getPackageName()))))
            .setNegativeButton("닫기",null).show());
        row(body,"글자 크기 · 휴대폰 설정",() -> system(new Intent(Settings.ACTION_DISPLAY_SETTINGS)));
        return scroll;
    }
}
