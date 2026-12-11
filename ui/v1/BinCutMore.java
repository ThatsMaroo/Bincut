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
            .setMessage("휴대폰에서 직접 고른 영상만 BinCut이 읽을 수 있어요. 지금 건너뛰어도 더보기에서 다시 선택할 수 있어요.")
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
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP,size);
        if (bold) v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        v.setPadding(dp(18),dp(14),dp(18),dp(14));
        return v;
    }
    private void row(LinearLayout parent,String name,Runnable action) {
        TextView v = label(name,16,false);
        v.setMinHeight(dp(52));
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
    public void appendTab(LinearLayout bar,Runnable open) {
        TextView tab = label("•••\n더보기",13,true);
        tab.setPadding(dp(2),dp(6),dp(2),dp(6));
        tab.setMinHeight(dp(48));
        tab.setGravity(Gravity.CENTER);
        tab.setContentDescription("더보기");
        tab.setFocusable(true);
        tab.setOnClickListener(v -> open.run());
        bar.addView(tab,new LinearLayout.LayoutParams(0,-2,1f));
    }
    public View page() {
        ScrollView scroll = new ScrollView(host);
        LinearLayout body = new LinearLayout(host);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body,-1,-2);
        body.addView(label("더보기",25,true));
        body.addView(label("MY",14,true));
        row(body,"내 프로젝트",projects);
        row(body,"새 영상 선택",pick);
        body.addView(label("설정",14,true));
        row(body,"편집 설정",settings);
        row(body,"영상 접근 안내",this::explain);
        row(body,"앱 정보 및 권한",() -> system(new Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+host.getPackageName()))));
        row(body,"글자 크기 · 휴대폰 설정 따름",() -> system(
            new Intent(Settings.ACTION_DISPLAY_SETTINGS)));
        return scroll;
    }
}
