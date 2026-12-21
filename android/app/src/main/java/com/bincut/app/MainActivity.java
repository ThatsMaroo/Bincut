package com.bincut.app;
import android.content.SharedPreferences;


import android.app.Activity;
import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.util.LruCache;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.NumberPicker;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.media3.common.Effect;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.BitmapOverlay;
import androidx.media3.effect.OverlayEffect;
import androidx.media3.effect.Presentation;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.EditedMediaItemSequence;
import androidx.media3.transformer.Effects;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.ProgressHolder;
import androidx.media3.transformer.Transformer;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;

import org.json.JSONArray;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@UnstableApi
public final class MainActivity extends Activity {
    private static final int PICK_VIDEO = 41;
    private static final int PICK_SHARE_MEDIA = 43;
    private static final int REQUEST_VIDEO_PERMISSION = 42;
    private static final int TAB_HOME = 0;
    private static final int TAB_LIBRARY = 1;
    private static final int TAB_EDITOR = 2;
    private static final int TAB_OUTPUTS = 3;
    private static final int TAB_PROFILE = 4;
    private static final String[] TAB_LABELS = {"홈", "갤러리", "편집", "내 작품", "마이"};
    private static final String[] TAB_ICONS = {"⌂", "▦", "✂", "▣", "●"};
    private static final int CANVAS_WIDTH = 1080;
    private static final int CANVAS_HEIGHT = 1920;
    private static final int GREEN = Color.rgb(132, 245, 145);
    private static final int TEXT = Color.rgb(244, 247, 244);
    private static final int MUTED = Color.rgb(149, 160, 151);
    private static final int SURFACE = Color.rgb(18, 24, 20);
    private static final int SURFACE_RAISED = Color.rgb(26, 34, 28);
    private static final String[] SPEECH_CODES = {"ko", "en-us", "ja", "cn"};
    private static final String[] SPEECH_NAMES = {"한국어", "영어", "일본어", "중국어(간체)"};
    private static final String[] TARGET_CODES = {"device", "ko", "en", "ja", "zh", "es", "fr", "de", "id"};
    private static final String[] TARGET_NAMES = {"기기 언어 자동", "한국어", "영어", "일본어", "중국어(간체)", "스페인어", "프랑스어", "독일어", "인도네시아어"};

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final List<Uri> exportedVideos = new ArrayList<>();
    private final List<Uri> exportedSubtitles = new ArrayList<>();
    private final java.util.ArrayDeque<Integer> tabHistory = new java.util.ArrayDeque<>();
    private final List<List<CaptionOverlay.Cue>> captionsByCut = new ArrayList<>();
    private final List<String> subtitleSaveErrors = new ArrayList<>();
    private android.window.OnBackInvokedCallback systemBack;
    private LinearLayout backBar;
    private final List<FeedItem> localFeedItems = new ArrayList<>();
    private final LruCache<Long, Bitmap> videoThumbnailCache = new LruCache<Long, Bitmap>(24 * 1024 * 1024) {
        @Override protected int sizeOf(Long key, Bitmap bitmap) { return bitmap.getByteCount(); }
    };
    private final Set<Long> videoThumbnailLoads = java.util.Collections.synchronizedSet(new HashSet<>());
    private final View[] tabViews = new View[5];
    private final TextView[] tabItems = new TextView[5];

    private Uri sourceUri;
    private String sourceName = "";
    private int sourceDurationSeconds;
    private Bitmap selectedThumbnail;
    private Bitmap brandWatermarkBitmap;
    private LinearLayout appRoot;
    private FrameLayout tabHost;
    private int selectedTab = TAB_HOME;
    private GridView sourceVideoGrid;
    private GridView editedVideoGrid;
    private LinearLayout homeFeedList;
    private TextView sourceGalleryStatus;
    private TextView editedGalleryStatus;
    private TextView editedVideoStatus;
    private VideoGridAdapter sourceVideoAdapter;
    private VideoGridAdapter editedVideoAdapter;
    private int clipLengthSeconds = 12;
    private int clipCount = 5;
    private String speechLanguage = "ko";
    private String targetLanguage = "device";
    private boolean createSubtitles = true;
    private boolean currentSubtitlesEnabled;
    private String currentSpeechLanguage = "ko";
    private String currentSubtitleLanguage = "en";

    private String watermarkPosition = "하단 중앙";
    private String topicBadgeMode = "자동 추천";
    private String topicBadgeValue = "";
    private String currentTopicBadge = "";
    private String processingStage = "준비";
    private String lastErrorDetails = "";
    private long renderStartedElapsedMs;
    private boolean storageWarningAcceptedForStart;
    private boolean activityDestroyed;
    private File speechPcmFile;
    private boolean prioritizeSound = true;
    private boolean prioritizeVoice;
    private boolean isRunning;

    private LinearLayout page;
    private ImageView thumbnailView;
    private TextView sourceNameView;
    private TextView sourceMetaView;
    private TextView statusView;
    private TextView countValueView;
    private TextView durationValueView;
    private TextView speechLanguageView;
    private TextView targetLanguageView;
    private TextView watermarkPositionView;
    private TextView topicBadgeView;
    private TextView outputSummaryView;
    private TextView voiceToggleLabel;
    private ProgressBar progressBar;
    private Button editButton;
    private Button shareButton;
    private Button shareSubtitlesButton;
    private EditText titleInput;
    private EditText watermarkInput;
    private View soundToggle;
    private TextView soundToggleLabel;
    private Bitmap activeOverlayBitmap;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window window = getWindow();
        window.setStatusBarColor(Color.rgb(8, 11, 9));
        window.setNavigationBarColor(Color.rgb(8, 11, 9));
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false);
        else window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        cleanupStaleTemporaryFiles();
        loadLocalFeedItems();
        buildScreen();
    }

    private void cleanupStaleTemporaryFiles() {
        long staleBefore = System.currentTimeMillis() - 24L * 60 * 60 * 1000;
        File movies = getExternalFilesDir(Environment.DIRECTORY_MOVIES);
        if (movies != null) {
            File tempDir = new File(movies, "BinCutTemp");
            File[] oldOutputs = tempDir.listFiles();
            if (oldOutputs != null) {
                for (File file : oldOutputs) if (file.lastModified() < staleBefore) deleteTree(file);
            }
        }
        File[] cacheFiles = getCacheDir().listFiles();
        if (cacheFiles != null) {
            for (File file : cacheFiles) {
                String name = file.getName();
                if ((name.startsWith("bincut_speech_") || name.startsWith("bincut_")) && file.lastModified() < staleBefore) {
                    deleteTree(file);
                }
            }
        }
    }

    private boolean checkFreeSpace(int clipLength, boolean subtitles) {
        File storage = getExternalFilesDir(Environment.DIRECTORY_MOVIES);
        if (storage == null) storage = getFilesDir();
        long available;
        try {
            available = new StatFs(storage.getAbsolutePath()).getAvailableBytes();
        } catch (Exception ignored) {
            return true;
        }
        long oneClipEstimate = Math.max(80L * 1024 * 1024, clipLength * 1_250_000L);
        long modelReserve = subtitles ? 250L * 1024 * 1024 : 0L;
        long required = oneClipEstimate * 2 + 80L * 1024 * 1024 + modelReserve;
        if (available >= required) return true;
        new android.app.AlertDialog.Builder(this)
                .setTitle("저장 공간이 부족할 수 있습니다")
                .setMessage("현재 여유 공간은 약 " + formatStorageSize(available) + "입니다.\n" +
                        "이 설정은 임시 렌더링 파일과 모델 준비에 약 " + formatStorageSize(required) + "까지 사용할 수 있습니다.\n\n" +
                        "저장 공간을 확보하거나 계속 진행하세요.")
                .setNegativeButton("취소", null)
                .setPositiveButton("계속 진행", (dialog, which) -> {
                    storageWarningAcceptedForStart = true;
                    startEditing();
                })
                .show();
        return false;
    }

    private static String formatStorageSize(long bytes) {
        if (bytes >= 1024L * 1024 * 1024) return String.format(Locale.getDefault(), "%.1fGB", bytes / (1024.0 * 1024 * 1024));
        return String.format(Locale.getDefault(), "%.0fMB", bytes / (1024.0 * 1024));
    }



    private View createEditorPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(8, 11, 9));
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(18), dp(20), dp(32));
        scroll.addView(page, new ScrollView.LayoutParams(-1, -2));

        buildHeader();
        buildHero();
        buildVideoCard();
        buildSettings();
        buildActionArea();
        buildOutputCard();
        TextView footer = label("원본 영상은 그대로 보존되고, 편집 결과는 갤러리의 Movies/BinCut에 저장됩니다.", 12, MUTED, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(dp(10), dp(8), dp(10), 0);
        page.addView(footer, matchWrap());
        page.addView(space(12));
        LinearLayout editor = column();
        editor.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout footerActions = column();
        footerActions.setPadding(dp(16), dp(6), dp(16), dp(6));
        footerActions.addView(statusView, matchWrap());
        footerActions.addView(progressBar, matchWrap());
        footerActions.addView(editButton, matchWrap());
        editor.addView(footerActions, matchWrap());
        return editor;
    }

    private void buildBottomNavigation() {
        LinearLayout nav = row();
        nav.setGravity(Gravity.CENTER);
        nav.setPadding(dp(5), dp(5), dp(5), dp(5));
        nav.setBackgroundColor(Color.rgb(12, 16, 13));
        for (int i = 0; i < TAB_LABELS.length; i++) {
            final int tab = i;
            LinearLayout item = column();
            item.setGravity(Gravity.CENTER);
            TextView icon = label(TAB_ICONS[i], i == TAB_EDITOR ? 22 : 20, MUTED, true);
            icon.setGravity(Gravity.CENTER);
            TextView caption = label(TAB_LABELS[i], 10, MUTED, i == TAB_EDITOR);
            caption.setGravity(Gravity.CENTER);
            item.addView(icon, matchWrap());
            item.addView(caption, matchWrap());
            item.setPadding(dp(3), dp(3), dp(3), dp(3));
            item.setOnClickListener(v -> switchTab(tab));
            nav.addView(item, new LinearLayout.LayoutParams(0, dp(54), 1));
        }
        LinearLayout.LayoutParams params = matchWrap();
        params.bottomMargin = dp(2);
        appRoot.addView(nav, params);
    }

    private void switchTab(int tab) {

        if (tab != selectedTab) {
            tabHistory.remove((Integer) selectedTab);
            tabHistory.addLast(selectedTab);
            if (tab == TAB_HOME) tabHistory.clear();
        }
        showTab(tab);
    }



    @android.annotation.TargetApi(33)
    private void updateSystemBack() {
        if ((selectedTab != TAB_HOME || isRunning) && systemBack == null) {
            systemBack = this::navigateBack;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, systemBack);
        } else if (selectedTab == TAB_HOME && !isRunning && systemBack != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(systemBack);
            systemBack = null;
        }
    }

    private void navigateBack() {
        if (selectedTab == TAB_HOME && isRunning) moveTaskToBack(true);
        else if (selectedTab == TAB_HOME) super.onBackPressed();
        else showTab(tabHistory.isEmpty() ? TAB_HOME : tabHistory.removeLast());
    }

    // API 33+ uses updateSystemBack and OnBackInvokedDispatcher. Keep the legacy callback for API 29-32.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() { navigateBack(); }

    private void updateBottomNavigation() {
        if (appRoot == null || appRoot.getChildCount() < 2) return;
        View navigation = appRoot.getChildAt(appRoot.getChildCount() - 1);
        if (!(navigation instanceof LinearLayout)) return;
        LinearLayout nav = (LinearLayout) navigation;
        for (int i = 0; i < nav.getChildCount(); i++) {
            LinearLayout item = (LinearLayout) nav.getChildAt(i);
            boolean selected = i == selectedTab;
            int color = selected ? GREEN : MUTED;
            ((TextView) item.getChildAt(0)).setTextColor(color);
            ((TextView) item.getChildAt(1)).setTextColor(color);
            item.setBackground(selected ? roundRect(Color.rgb(19, 36, 22), dp(14), 0, 0) : null);
        }
    }

    private View createHomePage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(8, 11, 9));
        LinearLayout body = column();
        body.setPadding(dp(17), dp(10), dp(17), dp(24));
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));

        LinearLayout topBar = row();
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.bincut_icon);
        logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        topBar.addView(logo, new LinearLayout.LayoutParams(dp(38), dp(38)));
        TextView brand = label("BinCut", 22, TEXT, true);
        brand.setPadding(dp(9), 0, 0, 0);
        topBar.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView shareAction = label("＋", 27, TEXT, false);
        shareAction.setGravity(Gravity.CENTER);
        shareAction.setBackground(roundRect(SURFACE_RAISED, dp(16), Color.rgb(48, 59, 50), dp(1)));
        topBar.addView(shareAction, new LinearLayout.LayoutParams(dp(42), dp(42)));
        shareAction.setOnClickListener(v -> chooseShareMedia());
        body.addView(topBar, matchWrap());
        body.addView(space(15));

        LinearLayout welcome = card();
        welcome.setPadding(dp(17), dp(16), dp(17), dp(16));
        LinearLayout welcomeRow = row();
        LinearLayout welcomeText = column();
        welcomeText.addView(label("오늘의 숏폼 피드", 20, TEXT, true), matchWrap());
        TextView sub = label("내가 만든 영상과 사진을 둘러보고 공유하세요.", 12, MUTED, false);
        sub.setPadding(0, dp(5), 0, 0);
        welcomeText.addView(sub, matchWrap());
        welcomeRow.addView(welcomeText, new LinearLayout.LayoutParams(0, -2, 1));
        TextView sparkle = label("✦", 27, GREEN, true);
        welcomeRow.addView(sparkle, wrapWrap());
        welcome.addView(welcomeRow, matchWrap());
        LinearLayout actions = row();
        Button edit = button("동영상 편집", true);
        Button share = button("사진·영상 공유", false);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, -2, 1);
        half.topMargin = dp(14);
        half.rightMargin = dp(5);
        actions.addView(edit, half);
        LinearLayout.LayoutParams secondHalf = new LinearLayout.LayoutParams(0, -2, 1);
        secondHalf.topMargin = dp(14);
        secondHalf.leftMargin = dp(5);
        actions.addView(share, secondHalf);
        edit.setOnClickListener(v -> switchTab(TAB_EDITOR));
        share.setOnClickListener(v -> chooseShareMedia());
        welcome.addView(actions, matchWrap());
        body.addView(welcome, matchWrap());
        body.addView(space(15));

        body.addView(label("스토리", 17, TEXT, true), matchWrap());
        LinearLayout stories = row();
        stories.setGravity(Gravity.CENTER_VERTICAL);
        stories.addView(storyItem("B", "내 스토리", "＋", () -> new android.app.AlertDialog.Builder(this)
                .setTitle("내 스토리").setItems(new String[]{"동영상 구간 선택", "사진·영상 원본 공유"}, (dialog, which) -> {
                    if (which == 0) { switchTab(TAB_EDITOR); if (sourceUri == null) chooseVideo(); }
                    else chooseShareMedia();
                }).setNegativeButton("닫기", null).show()), new LinearLayout.LayoutParams(0, -2, 1));
        stories.addView(storyItem("▶", "숏폼", "내 작품", () -> switchTab(TAB_OUTPUTS)), new LinearLayout.LayoutParams(0, -2, 1));
        stories.addView(storyItem("▦", "동영상", "모아보기", () -> switchTab(TAB_LIBRARY)), new LinearLayout.LayoutParams(0, -2, 1));
        stories.addView(storyItem("✂", "편집 시작", "만들기", () -> switchTab(TAB_EDITOR)), new LinearLayout.LayoutParams(0, -2, 1));
        body.addView(stories, matchWrap());
        body.addView(space(17));

        LinearLayout feedHeader = row();
        feedHeader.addView(label("피드", 18, TEXT, true), new LinearLayout.LayoutParams(0, -2, 1));
        TextView sort = label("최신순  ▾", 12, GREEN, true);
        feedHeader.addView(sort, wrapWrap());
        body.addView(feedHeader, matchWrap());
        body.addView(space(9));
        homeFeedList = column();
        body.addView(homeFeedList, matchWrap());
        body.addView(buildAdPlaceholder(), matchWrap());
        return scroll;
    }

    private LinearLayout storyItem(String glyph, String title, String detail, Runnable action) {
        LinearLayout item = column();
        item.setGravity(Gravity.CENTER);
        TextView circle = label(glyph, 19, glyph.equals("B") ? Color.rgb(7, 15, 8) : GREEN, true);
        circle.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable ring = new android.graphics.drawable.GradientDrawable();
        ring.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        ring.setColor(glyph.equals("B") ? GREEN : Color.rgb(22, 34, 24));
        ring.setStroke(dp(2), GREEN);
        circle.setBackground(ring);
        item.addView(circle, new LinearLayout.LayoutParams(dp(58), dp(58)));
        TextView caption = label(title, 11, TEXT, true);
        caption.setGravity(Gravity.CENTER);
        caption.setPadding(0, dp(5), 0, 0);
        item.addView(caption, matchWrap());
        TextView hint = label(detail, 10, MUTED, false);
        hint.setGravity(Gravity.CENTER);
        item.addView(hint, matchWrap());
        item.setOnClickListener(v -> action.run());
        return item;
    }

    private LinearLayout buildAdPlaceholder() {
        LinearLayout ad = column();
        ad.setPadding(dp(15), dp(13), dp(15), dp(13));
        ad.setBackground(roundRect(Color.rgb(14, 18, 15), dp(16), Color.rgb(47, 57, 49), dp(1)));
        LinearLayout row = row();
        TextView badge = label("AD SPACE", 10, GREEN, true);
        badge.setPadding(dp(8), dp(5), dp(8), dp(5));
        badge.setBackground(roundRect(Color.rgb(25, 42, 28), dp(8), 0, 0));
        row.addView(badge, wrapWrap());
        TextView title = label("  광고 영역 · 추후 업데이트", 13, TEXT, true);
        row.addView(title, wrapWrap());
        ad.addView(row, matchWrap());
        TextView note = label("추천 콘텐츠나 광고가 들어갈 자리입니다.", 11, MUTED, false);
        note.setPadding(0, dp(8), 0, 0);
        ad.addView(note, matchWrap());
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(16);
        ad.setLayoutParams(params);
        return ad;
    }



    private void loadLocalFeedItems() {
        String saved = getSharedPreferences("bincut_feed", MODE_PRIVATE).getString("items", "[]");
        try {
            JSONArray array = new JSONArray(saved);
            for (int i = 0; i < array.length(); i++) {
                JSONObject row = array.getJSONObject(i);
                String uri = row.optString("uri", "");
                if (uri.isEmpty()) continue;
                localFeedItems.add(new FeedItem(Uri.parse(uri), row.optString("title", "BinCut 게시물"),
                        row.optString("caption", "내 피드"), row.optBoolean("video", false)));
            }
        } catch (Exception ignored) {
            localFeedItems.clear();
        }
    }

    private void saveLocalFeedItems() {
        JSONArray array = new JSONArray();
        for (FeedItem item : localFeedItems) {
            JSONObject row = new JSONObject();
            try {
                row.put("uri", item.uri.toString());
                row.put("title", item.title);
                row.put("caption", item.caption);
                row.put("video", item.isVideo);
                array.put(row);
            } catch (Exception ignored) { }
        }
        getSharedPreferences("bincut_feed", MODE_PRIVATE).edit().putString("items", array.toString()).apply();
    }

    private void addHomeFeedEmptyState() {
        LinearLayout empty = card();
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(18), dp(22), dp(18), dp(22));
        TextView glyph = label("▣", 30, GREEN, true);
        glyph.setGravity(Gravity.CENTER);
        empty.addView(glyph, matchWrap());
        TextView title = label("아직 피드에 올린 작품이 없습니다", 15, TEXT, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(8), 0, 0);
        empty.addView(title, matchWrap());
        TextView note = label("영상을 편집하거나 사진·영상을 선택해 다른 앱으로 공유해 보세요.", 12, MUTED, false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, dp(5), 0, 0);
        empty.addView(note, matchWrap());
        Button browse = button("내 동영상 보기", false);
        browse.setOnClickListener(v -> switchTab(TAB_LIBRARY));
        LinearLayout.LayoutParams browseParams = wrapWrap();
        browseParams.topMargin = dp(12);
        empty.addView(browse, browseParams);
        homeFeedList.addView(empty, matchWrap());
    }

    private void addHomeFeedMedia(Uri uri, String title, String caption, boolean isVideo) {
        LinearLayout post = column();
        post.setPadding(dp(13), dp(12), dp(13), dp(13));
        post.setBackground(roundRect(SURFACE, dp(18), Color.rgb(37, 45, 39), dp(1)));
        LinearLayout heading = row();
        TextView avatar = label("B", 15, Color.rgb(6, 14, 8), true);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(roundRect(GREEN, dp(22), 0, 0));
        heading.addView(avatar, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout identity = column();
        identity.setPadding(dp(9), 0, 0, 0);
        identity.addView(label("내 BinCut 피드", 13, TEXT, true), matchWrap());
        identity.addView(label("" + caption, 11, MUTED, false), matchWrap());
        heading.addView(identity, new LinearLayout.LayoutParams(0, -2, 1));
        heading.addView(label("•••", 16, MUTED, true), wrapWrap());
        post.addView(heading, matchWrap());

        ImageView preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        preview.setBackground(roundRect(Color.rgb(5, 8, 6), dp(12), 0, 0));
        LinearLayout.LayoutParams previewParams = matchWrap();
        previewParams.topMargin = dp(10);
        post.addView(preview, previewParams);
        preview.post(() -> {
            int width = Math.max(1, preview.getWidth());
            preview.getLayoutParams().height = Math.min(dp(440), Math.max(dp(240), width * 16 / 9));
            preview.requestLayout();
        });
        bindThumbnail(preview, uri, thumbnailCacheKey(uri));
        preview.setOnClickListener(v -> openMediaExternally(uri, isVideo));

        LinearLayout actions = row();
        TextView share = label("↗  공유", 14, TEXT, true);
        share.setPadding(0, dp(10), dp(18), 0);
        share.setOnClickListener(v -> shareSingleMedia(uri, "영상 공유"));
        actions.addView(share, wrapWrap());
        if (isVideo) {
            TextView edit = label("✂  편집", 14, GREEN, true);
            edit.setPadding(dp(10), dp(10), dp(10), 0);
            edit.setOnClickListener(v -> openEditorWithVideo(uri, title));
            actions.addView(edit, wrapWrap());
        }
        post.addView(actions, matchWrap());
        TextView headline = label(title, 14, TEXT, true);
        headline.setPadding(0, dp(6), 0, 0);
        post.addView(headline, matchWrap());
        homeFeedList.addView(post, matchWrap());
        homeFeedList.addView(space(12));
    }

    private View createVideoGalleryPage(boolean editedOnly) {
        LinearLayout root = column();
        root.setPadding(dp(16), dp(13), dp(16), dp(8));
        root.setBackgroundColor(Color.rgb(8, 11, 9));
        LinearLayout heading = row();
        LinearLayout titleBox = column();
        titleBox.addView(label(editedOnly ? "내 작품" : "내 동영상", 23, TEXT, true), matchWrap());
        titleBox.addView(label(editedOnly ? "BinCut에서 편집한 영상" : "기기에 있는 동영상을 한곳에서 보기", 12, MUTED, false), matchWrap());
        heading.addView(titleBox, new LinearLayout.LayoutParams(0, -2, 1));
        TextView refresh = label("↻", 24, TEXT, true);
        refresh.setGravity(Gravity.CENTER);
        refresh.setBackground(roundRect(SURFACE_RAISED, dp(14), Color.rgb(48, 58, 50), dp(1)));
        heading.addView(refresh, new LinearLayout.LayoutParams(dp(42), dp(42)));
        refresh.setOnClickListener(v -> refreshVideoGallery(editedOnly));
        root.addView(heading, matchWrap());

        LinearLayout actions = row();
        if (!editedOnly) {
            Button pick = button("파일 앱에서 선택", false);
            pick.setOnClickListener(v -> { switchTab(TAB_EDITOR); chooseVideo(); });
            LinearLayout.LayoutParams pickParams = wrapWrap();
            pickParams.topMargin = dp(11);
            actions.addView(pick, pickParams);
        }
        if (editedOnly) {
            Button share = button("완성 영상 공유", true);
            share.setOnClickListener(v -> shareExports());
            LinearLayout.LayoutParams shareParams = wrapWrap();
            shareParams.topMargin = dp(11);
            actions.addView(share, shareParams);
        }
        root.addView(actions, matchWrap());
        TextView status = label("동영상 목록을 준비하는 중…", 12, MUTED, false);
        LinearLayout.LayoutParams statusParams = matchWrap();
        statusParams.topMargin = dp(8);
        root.addView(status, statusParams);
        GridView grid = new GridView(this);
        grid.setNumColumns(2);
        grid.setHorizontalSpacing(dp(10));
        grid.setVerticalSpacing(dp(10));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setClipToPadding(false);
        grid.setPadding(0, dp(10), 0, dp(10));
        LinearLayout.LayoutParams gridParams = new LinearLayout.LayoutParams(-1, 0, 1);
        root.addView(grid, gridParams);
        VideoGridAdapter adapter = new VideoGridAdapter(new ArrayList<>(), editedOnly);
        grid.setAdapter(adapter);
        if (editedOnly) {
            editedVideoGrid = grid;
            editedVideoStatus = status;
            editedVideoAdapter = adapter;
            grid.setOnItemClickListener((parent, view, position, id) -> openVideoExternally(adapter.itemAt(position).uri));
        } else {
            sourceVideoGrid = grid;
            sourceGalleryStatus = status;
            sourceVideoAdapter = adapter;
            grid.setOnItemClickListener((parent, view, position, id) -> openEditorWithVideo(adapter.itemAt(position).uri, adapter.itemAt(position).name));
        }
        return root;
    }

    private View createProfilePage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(8, 11, 9));
        LinearLayout body = column();
        body.setPadding(dp(18), dp(17), dp(18), dp(28));
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));

        LinearLayout profile = row();
        ImageView avatar = new ImageView(this);
        avatar.setImageResource(R.drawable.bincut_icon);
        avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        profile.addView(avatar, new LinearLayout.LayoutParams(dp(82), dp(82)));
        LinearLayout name = column();
        name.setPadding(dp(14), 0, 0, 0);
        name.addView(label("내 BinCut", 22, TEXT, true), matchWrap());
        name.addView(label("기기에서 편집한 영상과 공유", 12, MUTED, false), matchWrap());
        profile.addView(name, matchWrap());
        body.addView(profile, matchWrap());
        body.addView(space(19));

        LinearLayout stats = card();
        LinearLayout statsRow = row();
        statsRow.addView(stat(String.valueOf(exportedVideos.size()), "이번 세션 작품"), new LinearLayout.LayoutParams(0, -2, 1));
        statsRow.addView(stat("기기 내", "저장 방식"), new LinearLayout.LayoutParams(0, -2, 1));
        statsRow.addView(stat("9:16", "숏폼 형식"), new LinearLayout.LayoutParams(0, -2, 1));
        stats.addView(statsRow, matchWrap());
        body.addView(stats, matchWrap());
        body.addView(space(17));
        body.addView(label("메뉴", 17, TEXT, true), matchWrap());
        body.addView(profileMenuItem("내 동영상", "기기에 있는 영상을 둘러봅니다", () -> switchTab(TAB_LIBRARY)), matchWrap());
        body.addView(profileMenuItem("편집한 작품", "BinCut 결과물과 공유", () -> switchTab(TAB_OUTPUTS)), matchWrap());
        body.addView(profileMenuItem("사진·영상 공유", "Instagram 등 설치된 앱으로 보내기", this::chooseShareMedia), matchWrap());
        body.addView(profileMenuItem("편집 설정", "길이·배지·자막을 설정합니다", () -> switchTab(TAB_EDITOR)), matchWrap());
        body.addView(profileMenuItem("오류 로그 저장", "최근 편집 오류 확인", () -> {
            if (lastErrorDetails.isEmpty()) Toast.makeText(this, "저장된 오류 기록이 없습니다.", Toast.LENGTH_SHORT).show();
            else saveErrorLog();
        }), matchWrap());
        TextView version = label("BinCut · 로컬 편집", 11, MUTED, false);
        version.setGravity(Gravity.CENTER);
        version.setPadding(0, dp(22), 0, 0);
        body.addView(version, matchWrap());
        return scroll;
    }

    private View profileMenuItem(String title, String detail, Runnable action) {
        LinearLayout item = row();
        item.setPadding(dp(14), dp(13), dp(14), dp(13));
        item.setBackground(roundRect(SURFACE, dp(14), 0, 0));
        LinearLayout text = column();
        text.addView(label(title, 14, TEXT, true), matchWrap());
        text.addView(label(detail, 11, MUTED, false), matchWrap());
        item.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        item.addView(label("›", 23, MUTED, false), wrapWrap());
        item.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(8);
        item.setLayoutParams(params);
        return item;
    }

    private void refreshVideoGallery(boolean editedOnly) {
        GridView grid = editedOnly ? editedVideoGrid : sourceVideoGrid;
        TextView status = editedOnly ? editedVideoStatus : sourceGalleryStatus;
        VideoGridAdapter adapter = editedOnly ? editedVideoAdapter : sourceVideoAdapter;
        if (grid == null || status == null || adapter == null) return;
        if (!hasVideoLibraryPermission()) {
            status.setText("기기 동영상 목록을 보려면 사진 및 동영상 접근 권한이 필요합니다.");
            adapter.setItems(new ArrayList<>());
            requestVideoLibraryPermission();
            return;
        }
        status.setText("동영상을 불러오는 중…");
        worker.execute(() -> {
            List<VideoItem> result;
            try { result = queryVideos(editedOnly); }
            catch (SecurityException error) { result = new ArrayList<>(); }
            catch (Exception error) { result = new ArrayList<>(); }
            List<VideoItem> items = result;
            mainHandler.post(() -> {
                if (grid != (editedOnly ? editedVideoGrid : sourceVideoGrid)) return;
                adapter.setItems(items);
                status.setText(items.isEmpty() ? (editedOnly ? "아직 Movies/BinCut에 편집 결과가 없습니다." : "기기에서 찾은 동영상이 없습니다.") : items.size() + "개 동영상");
            });
        });
    }

    private List<VideoItem> queryVideos(boolean editedOnly) {
        List<VideoItem> items = new ArrayList<>();
        String[] projection = {
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.DATE_ADDED,
                MediaStore.Video.Media.RELATIVE_PATH
        };
        String selection = editedOnly ? MediaStore.Video.Media.RELATIVE_PATH + " LIKE ?" : null;
        String[] selectionArgs = editedOnly ? new String[]{Environment.DIRECTORY_MOVIES + "/BinCut%"} : null;
        String sortOrder = MediaStore.Video.Media.DATE_ADDED + " DESC";
        try (android.database.Cursor cursor = getContentResolver().query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI, projection, selection, selectionArgs, sortOrder)) {
            if (cursor == null) return items;
            int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
            int nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
            int durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION);
            int sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE);
            while (cursor.moveToNext()) {
                long id = cursor.getLong(idColumn);
                String name = cursor.getString(nameColumn);
                int duration = (int) Math.max(0, cursor.getLong(durationColumn) / 1000L);
                long size = cursor.getLong(sizeColumn);
                Uri uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id);
                items.add(new VideoItem(id, uri, name == null ? "동영상" : name, duration, size));
            }
        }
        return items;
    }

    private boolean hasVideoLibraryPermission() {
        if (Build.VERSION.SDK_INT >= 34) {
            return checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                    checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED;
        }
        if (Build.VERSION.SDK_INT >= 33) return checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED;
        return Build.VERSION.SDK_INT < 23 || checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestVideoLibraryPermission() {
        String[] permissions;
        if (Build.VERSION.SDK_INT >= 34) {
            permissions = new String[]{Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED};
        } else if (Build.VERSION.SDK_INT >= 33) {
            permissions = new String[]{Manifest.permission.READ_MEDIA_VIDEO};
        } else {
            permissions = new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
        }
        requestPermissions(permissions, REQUEST_VIDEO_PERMISSION);
    }



    private void chooseShareMedia() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, PICK_SHARE_MEDIA);
    }

    private void shareSingleMedia(Uri uri, String title) {
        if (uri == null) return;
        Intent share = new Intent(Intent.ACTION_SEND);
        String mime = getContentResolver().getType(uri);
        share.setType(mime == null ? "video/*" : mime);
        share.putExtra(Intent.EXTRA_STREAM, uri);
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { startActivity(Intent.createChooser(share, title)); }
        catch (Exception e) { Toast.makeText(this, "공유 앱을 찾지 못했습니다.", Toast.LENGTH_SHORT).show(); }
    }

    private void openVideoExternally(Uri uri) {
        openMediaExternally(uri, true);
    }

    private void openMediaExternally(Uri uri, boolean isVideo) {
        Intent view = new Intent(Intent.ACTION_VIEW);
        String mime = getContentResolver().getType(uri);
        view.setDataAndType(uri, mime == null ? (isVideo ? "video/*" : "image/*") : mime);
        view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { startActivity(view); }
        catch (Exception e) { Toast.makeText(this, "파일을 열 앱을 찾지 못했습니다.", Toast.LENGTH_SHORT).show(); }
    }

    private void openEditorWithVideo(Uri uri, String name) {
        if (isRunning) {
            Toast.makeText(this, "현재 영상의 편집이 끝난 후 원본을 변경할 수 있습니다.", Toast.LENGTH_SHORT).show();
            switchTab(TAB_EDITOR);
            return;
        }
        sourceUri = uri;
        sourceName = name == null ? "선택한 동영상" : name;
        sourceDurationSeconds = 0;
        selectedThumbnail = null;
        switchTab(TAB_EDITOR);
        if (thumbnailView != null) thumbnailView.setImageDrawable(null);
        updateSourceCard();
        updateTopicBadgeView();
        loadSourceInfo(uri);
    }

    private long thumbnailCacheKey(Uri uri) {
        String last = uri == null ? "" : uri.getLastPathSegment();
        try { return Long.parseLong(last); }
        catch (Exception ignored) { return uri == null ? 0 : (uri.toString().hashCode() & 0xffffffffL); }
    }

    private void bindThumbnail(ImageView image, Uri uri, long key) {
        Bitmap cached = videoThumbnailCache.get(key);
        if (cached != null && !cached.isRecycled()) {
            image.setImageBitmap(cached);
            return;
        }
        image.setImageDrawable(null);
        if (!videoThumbnailLoads.add(key)) return;
        worker.execute(() -> {
            Bitmap bitmap = null;
            try { bitmap = getContentResolver().loadThumbnail(uri, new Size(360, 560), null); }
            catch (Exception ignored) { }
            final Bitmap result = bitmap;
            if (result != null) videoThumbnailCache.put(key, result);
            videoThumbnailLoads.remove(key);
            mainHandler.post(() -> {
                Object tag = image.getTag();
                if (result != null && tag instanceof Long && ((Long) tag) == key) image.setImageBitmap(result);
            });
        });
    }

    private LinearLayout createLibraryCell(VideoItem item, boolean editedOnly) {
        LinearLayout cell = column();
        cell.setBackground(roundRect(SURFACE, dp(13), Color.rgb(36, 45, 38), dp(1)));
        cell.setClipToOutline(true);
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackgroundColor(Color.rgb(14, 18, 15));
        image.setTag(item.id);
        cell.addView(image, new LinearLayout.LayoutParams(-1, dp(160)));
        bindThumbnail(image, item.uri, item.id);
        TextView title = label(item.name, 12, TEXT, true);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setPadding(dp(8), dp(7), dp(8), 0);
        cell.addView(title, matchWrap());
        TextView meta = label(formatDuration(item.durationSeconds) + "  ·  " + formatStorageSize(item.sizeBytes), 10, MUTED, false);
        meta.setPadding(dp(8), dp(4), dp(8), dp(8));
        cell.addView(meta, matchWrap());
        return cell;
    }

    private void loadSourceInfo(Uri picked) {
        if (statusView != null) statusView.setText("영상 정보를 읽는 중...");
        worker.execute(() -> {
            Bitmap frame = null;
            int duration = 0;
            String dimensions = "영상 파일";
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            try {
                retriever.setDataSource(this, picked);
                String rawDuration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                duration = rawDuration == null ? 0 : (int) Math.ceil(Long.parseLong(rawDuration) / 1000.0);
                String width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
                String height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
                if (width != null && height != null) dimensions = width + " × " + height;
                frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            } catch (Exception ignored) { }
            finally { try { retriever.release(); } catch (Exception ignored) { } }
            final Bitmap poster = frame;
            final int seconds = duration;
            final String size = dimensions;
            mainHandler.post(() -> {
                if (!picked.equals(sourceUri)) return;
                sourceDurationSeconds = seconds;
                selectedThumbnail = poster;
                if (poster != null && thumbnailView != null) thumbnailView.setImageBitmap(poster);
                if (sourceMetaView != null) sourceMetaView.setText((seconds > 0 ? formatDuration(seconds) : "길이 확인 필요") + "  ·  " + size);
                if (statusView != null) statusView.setText(seconds >= 10 ? "영상이 준비되었습니다. 길이와 개수를 정한 뒤 시작하세요." : "10초 이상인 영상을 선택해 주세요.");
            });
        });
    }

    private void buildHeader() {
        LinearLayout header = row();
        TextView mark = label("B", 25, Color.rgb(6, 14, 8), true);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(roundRect(GREEN, dp(15), 0, 0));
        LinearLayout.LayoutParams markParams = new LinearLayout.LayoutParams(dp(48), dp(48));
        header.addView(mark, markParams);

        LinearLayout brand = column();
        brand.setPadding(dp(12), 0, 0, 0);
        brand.addView(label("BinCut", 24, TEXT, true), matchWrap());
        TextView sub = label("AI VIDEO EDITOR", 10, MUTED, true);
        sub.setLetterSpacing(0.16f);
        brand.addView(sub, matchWrap());
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));

        TextView localBadge = label("기기에서 안전하게 편집", 11, GREEN, true);
        localBadge.setPadding(dp(11), dp(9), dp(11), dp(9));
        localBadge.setBackground(roundRect(Color.rgb(21, 43, 26), dp(20), 0, 0));
        header.addView(localBadge, wrapWrap());
        page.addView(header, matchWrap());
        page.addView(space(24));
    }

    private void buildHero() {
        LinearLayout hero = column();
        hero.setPadding(dp(20), dp(22), dp(20), dp(20));
        hero.setBackground(roundRect(Color.rgb(18, 27, 20), dp(24), Color.rgb(40, 58, 42), dp(1)));

        TextView eyebrow = label("LONG VIDEO  →  SHORTS", 11, GREEN, true);
        eyebrow.setLetterSpacing(0.11f);
        hero.addView(eyebrow, matchWrap());
        hero.addView(space(10));
        hero.addView(label("긴 영상의 순간을\n짧고 강하게.", 30, TEXT, true), matchWrap());
        hero.addView(space(8));
        hero.addView(label("하이라이트를 찾고, 음성을 자막으로\n인식해 선택한 언어로 번역합니다.", 14, MUTED, false), matchWrap());
        hero.addView(space(18));

        LinearLayout stats = row();
        stats.addView(stat("10초–5분", "직접 길이 설정"), new LinearLayout.LayoutParams(0, -2, 1));
        stats.addView(stat("9:16", "세로 화면"), new LinearLayout.LayoutParams(0, -2, 1));
        stats.addView(stat("MP4", "갤러리 저장"), new LinearLayout.LayoutParams(0, -2, 1));
        hero.addView(stats, matchWrap());
        page.addView(hero, matchWrap());
        page.addView(space(16));
    }

    private View stat(String value, String caption) {
        LinearLayout box = column();
        box.addView(label(value, 15, TEXT, true), matchWrap());
        box.addView(space(3));
        box.addView(label(caption, 11, MUTED, false), matchWrap());
        return box;
    }

    private void buildVideoCard() {
        LinearLayout card = card();
        card.addView(sectionHeader("01", "영상 불러오기", "편집할 원본 영상 선택"), matchWrap());
        card.addView(space(13));

        LinearLayout preview = row();
        preview.setGravity(Gravity.CENTER_VERTICAL);
        thumbnailView = new ImageView(this);
        thumbnailView.setBackground(roundRect(Color.rgb(9, 13, 10), dp(14), Color.rgb(42, 52, 44), dp(1)));
        thumbnailView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(dp(94), dp(72));
        preview.addView(thumbnailView, imageParams);

        LinearLayout info = column();
        info.setPadding(dp(13), 0, dp(8), 0);
        sourceNameView = label("선택된 영상이 없습니다", 14, TEXT, true);
        sourceNameView.setMaxLines(2);
        sourceMetaView = label("MP4 · MOV · MKV 등 지원", 12, MUTED, false);
        sourceMetaView.setPadding(0, dp(6), 0, 0);
        info.addView(sourceNameView, matchWrap());
        info.addView(sourceMetaView, matchWrap());
        preview.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(preview, matchWrap());

        Button pickButton = button("영상 선택하기", true);
        pickButton.setOnClickListener(v -> chooseVideo());
        LinearLayout.LayoutParams pickParams = matchWrap();
        pickParams.topMargin = dp(14);
        card.addView(pickButton, pickParams);
        page.addView(card, matchWrap());
        page.addView(space(14));
    }

    private void buildSettings() {
        LinearLayout card = card();
        card.addView(sectionHeader("02", "자동 숏폼 설정", "원하는 결과에 맞게 조절"), matchWrap());
        card.addView(space(16));

        LinearLayout lengthRow = row();
        LinearLayout lengthInfo = column();
        lengthInfo.addView(label("클립 길이 직접 설정", 14, TEXT, true), matchWrap());
        lengthInfo.addView(label("10초부터 5분까지 지정", 11, MUTED, false), matchWrap());
        lengthRow.addView(lengthInfo, new LinearLayout.LayoutParams(0, -2, 1));
        durationValueView = label(formatClipLength(clipLengthSeconds), 14, GREEN, true);
        durationValueView.setGravity(Gravity.CENTER);
        durationValueView.setPadding(dp(14), dp(11), dp(14), dp(11));
        durationValueView.setBackground(roundRect(Color.rgb(23, 47, 27), dp(13), Color.rgb(54, 83, 59), dp(1)));
        durationValueView.setOnClickListener(v -> showDurationPicker());
        lengthRow.addView(durationValueView, wrapWrap());
        card.addView(lengthRow, matchWrap());
        card.addView(space(18));

        LinearLayout countHeader = row();
        LinearLayout countTitles = column();
        countTitles.addView(label("숏폼 개수", 14, TEXT, true), matchWrap());
        countTitles.addView(label("서로 다른 하이라이트 구간을 선택", 11, MUTED, false), matchWrap());
        countHeader.addView(countTitles, new LinearLayout.LayoutParams(0, -2, 1));
        Button minus = stepButton("−");
        Button plus = stepButton("+");
        countValueView = label(String.valueOf(clipCount), 15, TEXT, true);
        countValueView.setGravity(Gravity.CENTER);
        LinearLayout countControl = row();
        countControl.setGravity(Gravity.CENTER_VERTICAL);
        countControl.addView(minus, new LinearLayout.LayoutParams(dp(36), dp(36)));
        countControl.addView(countValueView, new LinearLayout.LayoutParams(dp(40), dp(36)));
        countControl.addView(plus, new LinearLayout.LayoutParams(dp(36), dp(36)));
        countHeader.addView(countControl, wrapWrap());
        minus.setOnClickListener(v -> updateCount(-1));
        plus.setOnClickListener(v -> updateCount(1));
        card.addView(countHeader, matchWrap());
        card.addView(space(18));

        card.addView(label("숏폼 제목", 14, TEXT, true), matchWrap());
        titleInput = editField("예: 오늘의 게임 하이라이트", "BinCut 하이라이트");
        LinearLayout.LayoutParams titleParams = matchWrap();
        titleParams.topMargin = dp(8);
        card.addView(titleInput, titleParams);
        card.addView(space(14));

        LinearLayout badgeRow = row();
        LinearLayout badgeInfo = column();
        badgeInfo.addView(label("상단 게임 로고 · 여행 국기", 14, TEXT, true), matchWrap());
        badgeInfo.addView(label("파일명 자동 추천 또는 직접 지정", 11, MUTED, false), matchWrap());
        badgeRow.addView(badgeInfo, new LinearLayout.LayoutParams(0, -2, 1));
        topicBadgeView = selectorChip(topicBadgeSummary());
        topicBadgeView.setOnClickListener(v -> showTopicBadgePicker());
        badgeRow.addView(topicBadgeView, wrapWrap());
        card.addView(badgeRow, matchWrap());
        TextView badgeNote = label("정식 로고 파일 대신 영상에 맞춘 글자 배지와 국기 표시를 사용합니다. 자동 추천은 파일명을 기준으로 합니다.", 11, MUTED, false);
        LinearLayout.LayoutParams badgeNoteParams = matchWrap();
        badgeNoteParams.topMargin = dp(7);
        card.addView(badgeNote, badgeNoteParams);
        card.addView(space(14));

        card.addView(label("하단 크레딧", 14, TEXT, true), matchWrap());
        watermarkInput = editField("@채널명", "@BinCut");
        LinearLayout.LayoutParams wmParams = matchWrap();
        wmParams.topMargin = dp(8);
        card.addView(watermarkInput, wmParams);
        card.addView(space(14));

        LinearLayout watermarkPositionRow = row();
        watermarkPositionRow.addView(label("크레딧 위치", 13, TEXT, true), new LinearLayout.LayoutParams(0, -2, 1));
        watermarkPositionView = selectorChip(watermarkPosition);
        watermarkPositionView.setOnClickListener(v -> showWatermarkPositionPicker());
        watermarkPositionRow.addView(watermarkPositionView, wrapWrap());
        card.addView(watermarkPositionRow, matchWrap());
        TextView safeAreaNote = label("중앙 안전영역에 배치해 화면 가장자리의 플랫폼 버튼과 겹치지 않게 합니다.", 11, MUTED, false);
        LinearLayout.LayoutParams safeAreaParams = matchWrap();
        safeAreaParams.topMargin = dp(7);
        card.addView(safeAreaNote, safeAreaParams);
        card.addView(space(12));

        LinearLayout soundRow = row();
        LinearLayout soundInfo = column();
        soundInfo.addView(label("소리 활동이 높은 장면 우선", 13, TEXT, true), matchWrap());
        soundInfo.addView(label("오디오가 없으면 영상 전체에서 고르게 선택", 11, MUTED, false), matchWrap());
        soundRow.addView(soundInfo, new LinearLayout.LayoutParams(0, -2, 1));
        soundToggleLabel = label("ON", 12, GREEN, true);
        soundToggleLabel.setGravity(Gravity.CENTER);
        soundToggleLabel.setBackground(roundRect(Color.rgb(23, 48, 27), dp(16), 0, 0));
        soundToggleLabel.setPadding(dp(12), dp(8), dp(12), dp(8));
        soundRow.addView(soundToggleLabel, wrapWrap());
        soundRow.setOnClickListener(v -> {
            prioritizeSound = !prioritizeSound;
            soundToggleLabel.setText(prioritizeSound ? "ON" : "OFF");
            soundToggleLabel.setTextColor(prioritizeSound ? GREEN : MUTED);
            soundToggleLabel.setBackground(roundRect(prioritizeSound ? Color.rgb(23, 48, 27) : Color.rgb(35, 39, 36), dp(16), 0, 0));
        });
        soundToggle = soundRow;
        LinearLayout.LayoutParams soundParams = matchWrap();
        soundParams.topMargin = dp(4);
        card.addView(soundRow, soundParams);
        LinearLayout voiceRow = row();
        LinearLayout voiceInfo = column();
        voiceInfo.addView(label("말소리 포함 장면 우선", 13, TEXT, true), matchWrap());
        voiceInfo.addView(label("음성 활동 추정 · 실험 기능", 11, MUTED, false), matchWrap());
        voiceRow.addView(voiceInfo, new LinearLayout.LayoutParams(0, -2, 1));
        voiceToggleLabel = label("OFF", 12, MUTED, true);
        voiceToggleLabel.setGravity(Gravity.CENTER);
        voiceToggleLabel.setPadding(dp(12), dp(8), dp(12), dp(8));
        voiceToggleLabel.setBackground(roundRect(Color.rgb(35, 39, 36), dp(16), 0, 0));
        voiceRow.addView(voiceToggleLabel, wrapWrap());
        voiceRow.setOnClickListener(v -> {
            prioritizeVoice = !prioritizeVoice;
            updateVoiceToggle();
        });
        LinearLayout.LayoutParams voiceRowParams = matchWrap();
        voiceRowParams.topMargin = dp(14);
        card.addView(voiceRow, voiceRowParams);
        TextView voiceNote = label("목소리 구간을 우선 추천합니다. 특정 사람의 목소리를 등록해 구별하는 기능은 포함되지 않았습니다.", 11, MUTED, false);
        LinearLayout.LayoutParams voiceNoteParams = matchWrap();
        voiceNoteParams.topMargin = dp(8);
        card.addView(voiceNote, voiceNoteParams);

        card.addView(space(18));
        card.addView(label("음성 자막 및 번역", 14, TEXT, true), matchWrap());
        card.addView(space(8));
        LinearLayout speechRow = row();
        LinearLayout speechInfo = column();
        speechInfo.addView(label("원본 음성 인식", 13, TEXT, true), matchWrap());
        speechInfo.addView(label("영상에 자막 표시 + SRT 저장 · 첫 사용 시 모델 다운로드", 11, MUTED, false), matchWrap());
        speechRow.addView(speechInfo, new LinearLayout.LayoutParams(0, -2, 1));
        TextView speechToggle = label(createSubtitles ? "ON" : "OFF", 12, createSubtitles ? GREEN : MUTED, true);
        speechToggle.setGravity(Gravity.CENTER);
        speechToggle.setPadding(dp(12), dp(8), dp(12), dp(8));
        speechToggle.setBackground(roundRect(createSubtitles ? Color.rgb(23, 48, 27) : Color.rgb(35, 39, 36), dp(16), 0, 0));
        speechRow.addView(speechToggle, wrapWrap());
        speechRow.setOnClickListener(v -> {
            createSubtitles = !createSubtitles;
            speechToggle.setText(createSubtitles ? "ON" : "OFF");
            speechToggle.setTextColor(createSubtitles ? GREEN : MUTED);
            speechToggle.setBackground(roundRect(createSubtitles ? Color.rgb(23, 48, 27) : Color.rgb(35, 39, 36), dp(16), 0, 0));
            updateLanguageControlsEnabled();
        });
        card.addView(speechRow, matchWrap());
        card.addView(space(12));

        LinearLayout speechLangRow = row();
        speechLangRow.addView(label("영상 속 말소리", 12, MUTED, false), new LinearLayout.LayoutParams(0, -2, 1));
        speechLanguageView = selectorChip(speechLanguageName(speechLanguage));
        speechLanguageView.setOnClickListener(v -> showSpeechLanguagePicker());
        speechLangRow.addView(speechLanguageView, wrapWrap());
        card.addView(speechLangRow, matchWrap());
        card.addView(space(8));

        LinearLayout targetLangRow = row();
        targetLangRow.addView(label("자막 번역 언어", 12, MUTED, false), new LinearLayout.LayoutParams(0, -2, 1));
        targetLanguageView = selectorChip(targetLanguageName(targetLanguage));
        targetLanguageView.setOnClickListener(v -> showTargetLanguagePicker());
        targetLangRow.addView(targetLanguageView, wrapWrap());
        card.addView(targetLangRow, matchWrap());
        TextView locationNote = label("GPS 위치는 수집하지 않습니다. 기기 언어 또는 선택한 언어의 자막을 영상에 표시하고 SRT로도 저장합니다.", 11, MUTED, false);
        LinearLayout.LayoutParams locationNoteParams = matchWrap();
        locationNoteParams.topMargin = dp(8);
        card.addView(locationNote, locationNoteParams);
        page.addView(card, matchWrap());
        updateLanguageControlsEnabled();
        page.addView(space(14));
    }

    private TextView selectorChip(String text) {
        TextView chip = label(text + "  ▾", 13, GREEN, true);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(11), dp(9), dp(11), dp(9));
        chip.setBackground(roundRect(Color.rgb(23, 47, 27), dp(12), Color.rgb(54, 83, 59), dp(1)));
        return chip;
    }

    private void showDurationPicker() {
        LinearLayout pickerLayout = row();
        pickerLayout.setGravity(Gravity.CENTER);
        pickerLayout.setPadding(dp(12), dp(4), dp(12), dp(4));
        NumberPicker minutes = new NumberPicker(this);
        NumberPicker seconds = new NumberPicker(this);
        minutes.setMinValue(0);
        minutes.setMaxValue(5);
        minutes.setWrapSelectorWheel(false);
        seconds.setMinValue(0);
        seconds.setMaxValue(59);
        seconds.setWrapSelectorWheel(false);
        minutes.setValue(clipLengthSeconds / 60);
        seconds.setValue(clipLengthSeconds % 60);
        TextView minuteLabel = label("분", 14, MUTED, true);
        TextView secondLabel = label("초", 14, MUTED, true);
        LinearLayout minuteColumn = column();
        minuteColumn.setGravity(Gravity.CENTER);
        minuteColumn.addView(minutes, wrapWrap());
        minuteColumn.addView(minuteLabel, wrapWrap());
        LinearLayout secondColumn = column();
        secondColumn.setGravity(Gravity.CENTER);
        secondColumn.addView(seconds, wrapWrap());
        secondColumn.addView(secondLabel, wrapWrap());
        pickerLayout.addView(minuteColumn, new LinearLayout.LayoutParams(0, -2, 1));
        pickerLayout.addView(secondColumn, new LinearLayout.LayoutParams(0, -2, 1));
        applyDurationPickerBounds(minutes, seconds);
        minutes.setOnValueChangedListener((picker, oldValue, newValue) -> applyDurationPickerBounds(minutes, seconds));

        new android.app.AlertDialog.Builder(this)
                .setTitle("숏폼 길이 직접 설정")
                .setMessage("10초에서 5분 사이로 지정하세요.")
                .setView(pickerLayout)
                .setNegativeButton("취소", null)
                .setPositiveButton("적용", (dialog, which) -> {
                    clipLengthSeconds = Math.max(10, Math.min(300, minutes.getValue() * 60 + seconds.getValue()));
                    durationValueView.setText(formatClipLength(clipLengthSeconds));
                })
                .show();
    }

    private void applyDurationPickerBounds(NumberPicker minutes, NumberPicker seconds) {
        int minuteValue = minutes.getValue();
        seconds.setMinValue(minuteValue == 0 ? 10 : 0);
        seconds.setMaxValue(minuteValue == 5 ? 0 : 59);
        int current = seconds.getValue();
        seconds.setValue(Math.max(seconds.getMinValue(), Math.min(seconds.getMaxValue(), current)));
    }

    private void showSpeechLanguagePicker() {
        int checked = Math.max(0, Arrays.asList(SPEECH_CODES).indexOf(speechLanguage));
        new android.app.AlertDialog.Builder(this)
                .setTitle("영상 속 말소리 언어")
                .setSingleChoiceItems(SPEECH_NAMES, checked, (dialog, which) -> {
                    speechLanguage = SPEECH_CODES[which];
                    speechLanguageView.setText(speechLanguageName(speechLanguage) + "  ▾");
                    dialog.dismiss();
                })
                .setNegativeButton("닫기", null)
                .show();
    }

    private void showWatermarkPositionPicker() {
        String[] positions = {"하단 중앙", "상단 중앙"};
        int checked = Math.max(0, Arrays.asList(positions).indexOf(watermarkPosition));
        new android.app.AlertDialog.Builder(this)
                .setTitle("크레딧 위치")
                .setSingleChoiceItems(positions, checked, (dialog, which) -> {
                    watermarkPosition = positions[which];
                    watermarkPositionView.setText(watermarkPosition + "  ▾");
                    dialog.dismiss();
                })
                .setNegativeButton("닫기", null)
                .show();
    }

    private void showTopicBadgePicker() {
        String[] modes = {"자동 추천", "게임 배지", "여행 국가", "직접 입력", "표시 안 함"};
        int checked = Math.max(0, Arrays.asList(modes).indexOf(topicBadgeMode));
        new android.app.AlertDialog.Builder(this)
                .setTitle("영상별 상단 배지")
                .setSingleChoiceItems(modes, checked, (dialog, which) -> {
                    topicBadgeMode = modes[which];
                    dialog.dismiss();
                    if ("게임 배지".equals(topicBadgeMode)) {
                        showTopicBadgeTextDialog("게임 배지 이름", "GTA VI", "예: GTA VI, 마인크래프트");
                    } else if ("여행 국가".equals(topicBadgeMode)) {
                        showCountryBadgePicker();
                    } else if ("직접 입력".equals(topicBadgeMode)) {
                        showTopicBadgeTextDialog("상단 배지 문구", topicBadgeValue, "예: 제주도 여행");
                    } else {
                        topicBadgeValue = "";
                        updateTopicBadgeView();
                    }
                })
                .setNegativeButton("닫기", null)
                .show();
    }

    private void showTopicBadgeTextDialog(String title, String current, String hint) {
        EditText input = editField(hint, "");
        if (current != null && !current.trim().isEmpty()) input.setText(current);
        new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage("실제 로고 이미지 대신 굵은 글자 배지로 영상 상단에 표시됩니다.")
                .setView(input)
                .setNegativeButton("취소", null)
                .setPositiveButton("적용", (dialog, which) -> {
                    topicBadgeValue = input.getText().toString().trim();
                    updateTopicBadgeView();
                })
                .show();
    }

    private void showCountryBadgePicker() {
        String[] countries = {
                "🇰🇷  한국", "🇯🇵  일본", "🇺🇸  미국", "🇬🇧  영국", "🇫🇷  프랑스", "🇮🇹  이탈리아",
                "🇨🇭  스위스", "🇦🇺  호주", "🇹🇭  태국", "🇻🇳  베트남", "🇮🇩  인도네시아", "🇹🇼  대만",
                "🇨🇳  중국", "🇪🇸  스페인", "🇨🇦  캐나다", "🇳🇿  뉴질랜드", "🇵🇭  필리핀", "🇸🇬  싱가포르"
        };
        int checked = Math.max(0, Arrays.asList(countries).indexOf(topicBadgeValue));
        new android.app.AlertDialog.Builder(this)
                .setTitle("여행 국가 국기")
                .setSingleChoiceItems(countries, checked, (dialog, which) -> {
                    topicBadgeValue = countries[which];
                    updateTopicBadgeView();
                    dialog.dismiss();
                })
                .setNegativeButton("닫기", null)
                .show();
    }

    private String topicBadgeSummary() {
        if ("자동 추천".equals(topicBadgeMode)) {
            String recommended = inferTopicBadge(sourceName);
            return recommended.isEmpty() ? "자동 추천  ▾" : trimBadgeLabel(recommended) + "  ▾";
        }
        if ("표시 안 함".equals(topicBadgeMode)) return "표시 안 함  ▾";
        String value = topicBadgeValue;
        if (value.isEmpty()) return topicBadgeMode + "  ▾";
        return trimBadgeLabel(value) + "  ▾";
    }

    private static String trimBadgeLabel(String value) {
        return value.length() > 15 ? value.substring(0, 14) + "…" : value;
    }

    private void updateTopicBadgeView() {
        if (topicBadgeView != null) topicBadgeView.setText(topicBadgeSummary());
    }

    private String resolveTopicBadge() {
        if ("자동 추천".equals(topicBadgeMode)) return inferTopicBadge(sourceName);
        if ("표시 안 함".equals(topicBadgeMode)) return "";
        if ("게임 배지".equals(topicBadgeMode)) {
            String game = topicBadgeValue.trim();
            return game.isEmpty() ? "🎮  GAME HIGHLIGHT" : "🎮  " + game;
        }
        return topicBadgeValue.trim();
    }

    private static String inferTopicBadge(String filename) {
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        String[][] games = {
                {"gta vi", "🎮  GTA VI"}, {"gta6", "🎮  GTA VI"}, {"gta 6", "🎮  GTA VI"},
                {"grand theft auto", "🎮  GTA"}, {"gta v", "🎮  GTA V"}, {"gtav", "🎮  GTA V"},
                {"minecraft", "🎮  MINECRAFT"}, {"마인크래프트", "🎮  마인크래프트"},
                {"cyberpunk", "🎮  CYBERPUNK"}, {"사이버펑크", "🎮  사이버펑크"},
                {"valorant", "🎮  VALORANT"}, {"발로란트", "🎮  발로란트"},
                {"pubg", "🎮  PUBG"}, {"배틀그라운드", "🎮  배틀그라운드"}, {"배그", "🎮  배틀그라운드"},
                {"fortnite", "🎮  FORTNITE"}, {"포트나이트", "🎮  포트나이트"},
                {"overwatch", "🎮  OVERWATCH"}, {"오버워치", "🎮  오버워치"},
                {"elden ring", "🎮  ELDEN RING"}, {"엘든 링", "🎮  엘든 링"},
                {"zelda", "🎮  ZELDA"}, {"젤다", "🎮  젤다"}
        };
        for (String[] game : games) if (name.contains(game[0])) return game[1];
        String[][] countries = {
                {"japan", "🇯🇵  일본 여행"}, {"일본", "🇯🇵  일본 여행"}, {"tokyo", "🇯🇵  일본 여행"}, {"도쿄", "🇯🇵  일본 여행"},
                {"korea", "🇰🇷  한국 여행"}, {"한국", "🇰🇷  한국 여행"}, {"seoul", "🇰🇷  한국 여행"}, {"서울", "🇰🇷  한국 여행"},
                {"usa", "🇺🇸  미국 여행"}, {"america", "🇺🇸  미국 여행"}, {"미국", "🇺🇸  미국 여행"},
                {"london", "🇬🇧  영국 여행"}, {"england", "🇬🇧  영국 여행"}, {"영국", "🇬🇧  영국 여행"},
                {"france", "🇫🇷  프랑스 여행"}, {"paris", "🇫🇷  프랑스 여행"}, {"프랑스", "🇫🇷  프랑스 여행"},
                {"italy", "🇮🇹  이탈리아 여행"}, {"rome", "🇮🇹  이탈리아 여행"}, {"이탈리아", "🇮🇹  이탈리아 여행"},
                {"thailand", "🇹🇭  태국 여행"}, {"태국", "🇹🇭  태국 여행"},
                {"vietnam", "🇻🇳  베트남 여행"}, {"베트남", "🇻🇳  베트남 여행"},
                {"indonesia", "🇮🇩  인도네시아 여행"}, {"인도네시아", "🇮🇩  인도네시아 여행"}
        };
        for (String[] country : countries) if (name.contains(country[0])) return country[1];
        return "✨  HIGHLIGHT";
    }

    private void showTargetLanguagePicker() {
        int checked = Math.max(0, Arrays.asList(TARGET_CODES).indexOf(targetLanguage));
        new android.app.AlertDialog.Builder(this)
                .setTitle("자막 번역 언어")
                .setSingleChoiceItems(TARGET_NAMES, checked, (dialog, which) -> {
                    targetLanguage = TARGET_CODES[which];
                    targetLanguageView.setText(targetLanguageName(targetLanguage) + "  ▾");
                    dialog.dismiss();
                })
                .setNegativeButton("닫기", null)
                .show();
    }

    private void updateLanguageControlsEnabled() {
        boolean enabled = createSubtitles;
        if (speechLanguageView != null) {
            speechLanguageView.setEnabled(enabled);
            speechLanguageView.setAlpha(enabled ? 1f : 0.45f);
        }
        if (targetLanguageView != null) {
            targetLanguageView.setEnabled(enabled);
            targetLanguageView.setAlpha(enabled ? 1f : 0.45f);
        }
    }

    private String speechLanguageName(String code) {
        int index = Arrays.asList(SPEECH_CODES).indexOf(code);
        return index < 0 ? SPEECH_NAMES[0] : SPEECH_NAMES[index];
    }

    private String targetLanguageName(String code) {
        if ("device".equals(code)) {
            String deviceLanguage = Locale.getDefault().getDisplayLanguage(Locale.KOREAN);
            return "기기 언어 자동 · " + deviceLanguage;
        }
        int index = Arrays.asList(TARGET_CODES).indexOf(code);
        return index < 0 ? TARGET_NAMES[0] : TARGET_NAMES[index];
    }

    private String resolvedTargetLanguage() {
        if (!"device".equals(targetLanguage)) return targetLanguage;
        String language = Locale.getDefault().getLanguage();
        if ("zh".equals(language)) return "zh";
        return TranslateLanguage.getAllLanguages().contains(language) ? language : "en";
    }

    private static String speechModelName(String code) {
        switch (code) {
            case "en-us": return "vosk-model-small-en-us-0.15";
            case "ja": return "vosk-model-small-ja-0.22";
            case "cn": return "vosk-model-small-cn-0.22";
            default: return "vosk-model-small-ko-0.22";
        }
    }

    private static String speechTranslateCode(String code) {
        return "en-us".equals(code) ? "en" : ("cn".equals(code) ? "zh" : code);
    }

    private static String formatClipLength(int seconds) {
        if (seconds < 60) return seconds + "초";
        int minutes = seconds / 60;
        int remainder = seconds % 60;
        return remainder == 0 ? minutes + "분" : minutes + "분 " + remainder + "초";
    }

    private void buildActionArea() {
        statusView = label("영상을 선택한 다음 자동 편집을 시작하세요.", 13, MUTED, false);
        statusView.setGravity(Gravity.CENTER);
        statusView.setPadding(dp(8), dp(9), dp(8), dp(10));
        statusView.setMaxLines(3);
        statusView.setEllipsize(android.text.TextUtils.TruncateAt.END);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setIndeterminate(true);
        progressBar.setVisibility(View.GONE);


        editButton = button("스토리 구간 선택", true);
        editButton.setTextSize(16);
        editButton.setOnClickListener(v -> startEditing());

    }

    private void buildOutputCard() {
        LinearLayout card = card();
        card.addView(sectionHeader("03", "완성된 숏폼", "편집 결과는 갤러리에 저장됩니다"), matchWrap());
        outputSummaryView = label("아직 저장된 영상이 없습니다.", 13, MUTED, false);
        LinearLayout.LayoutParams summaryParams = matchWrap();
        summaryParams.topMargin = dp(12);
        card.addView(outputSummaryView, summaryParams);
        shareButton = button("숏폼 공유하기", false);
        shareButton.setEnabled(false);
        LinearLayout.LayoutParams shareParams = matchWrap();
        shareParams.topMargin = dp(12);
        card.addView(shareButton, shareParams);
        shareButton.setOnClickListener(v -> shareExports());
        shareSubtitlesButton = button("번역 자막(SRT) 공유", false);
        shareSubtitlesButton.setEnabled(false);
        LinearLayout.LayoutParams subtitleParams = matchWrap();
        subtitleParams.topMargin = dp(8);
        card.addView(shareSubtitlesButton, subtitleParams);
        shareSubtitlesButton.setOnClickListener(v -> shareSubtitles());
        LinearLayout.LayoutParams cardParams = matchWrap();
        cardParams.topMargin = dp(15);
        page.addView(card, cardParams);
    }

    private void rebuildScreenPreservingSelection() {
        int previousCount = clipCount;
        boolean previousSound = prioritizeSound;
        String previousTitle = titleInput == null ? "BinCut 하이라이트" : titleInput.getText().toString();
        String previousWatermark = watermarkInput == null ? "@BinCut" : watermarkInput.getText().toString();
        buildScreen();
        clipCount = previousCount;
        prioritizeSound = previousSound;
        countValueView.setText(String.valueOf(clipCount));
        titleInput.setText(previousTitle);
        watermarkInput.setText(previousWatermark);
        updateSourceCard();
        soundToggleLabel.setText(prioritizeSound ? "ON" : "OFF");
        soundToggleLabel.setTextColor(prioritizeSound ? GREEN : MUTED);
        soundToggleLabel.setBackground(roundRect(prioritizeSound ? Color.rgb(23, 48, 27) : Color.rgb(35, 39, 36), dp(16), 0, 0));
        updateVoiceToggle();
        if (!exportedVideos.isEmpty()) {
            outputSummaryView.setText("숏폼 " + exportedVideos.size() + "편이 저장되어 있습니다.\n갤러리 > Movies > BinCut에서 확인하세요.");
            shareButton.setEnabled(true);
        }
    }

    private void addLengthChoiceState() {
        // Length chips are rebuilt with the current choice when the screen refreshes.
    }

    private void chooseVideo() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("video/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, PICK_VIDEO);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri picked = data.getData();
        boolean permissionPersisted = false;
        try {
            getContentResolver().takePersistableUriPermission(picked, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            permissionPersisted = true;
        } catch (Exception ignored) {
            // Some document providers grant only temporary access; the current editing session can still use it.
        }
        if (requestCode == PICK_VIDEO) {
            openEditorWithVideo(picked, displayName(picked));
        } else if (requestCode == PICK_SHARE_MEDIA) {
            String mime = getContentResolver().getType(picked);
            boolean isVideo = mime != null && mime.startsWith("video/");
            String name = displayName(picked);
            localFeedItems.add(new FeedItem(picked, name, "방금 피드에 추가", isVideo));
            if (permissionPersisted) saveLocalFeedItems();
            if (selectedTab == TAB_HOME) refreshHomeFeed();
            Toast.makeText(this, "내 피드에 추가했습니다. 공유할 앱을 선택하세요.", Toast.LENGTH_SHORT).show();
            shareSingleMedia(picked, isVideo ? "영상 공유" : "사진 공유");
        }
    }

    private void updateSourceCard() {
        if (sourceUri == null) {
            sourceNameView.setText("선택된 영상이 없습니다");
            sourceMetaView.setText("MP4 · MOV · MKV 등 지원");
            thumbnailView.setImageDrawable(null);
            return;
        }
        sourceNameView.setText(sourceName.isEmpty() ? "선택한 영상" : sourceName);
        sourceMetaView.setText(sourceDurationSeconds > 0 ? formatDuration(sourceDurationSeconds) + "  ·  영상 준비 완료" : "영상 정보 불러오는 중…");
        if (selectedThumbnail != null && !selectedThumbnail.isRecycled()) thumbnailView.setImageBitmap(selectedThumbnail);
    }

    private void longOptions() {
        if (isRunning) return;
        if (sourceUri == null) { chooseVideo(); return; }
        if (sourceDurationSeconds < 3) {
            Toast.makeText(this, "영상 길이를 확인해 주세요.", Toast.LENGTH_SHORT).show();
            return;
        }
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(22), dp(8), dp(22), dp(8));
        TextView note = new TextView(this);
        note.setText("정지 상태가 몇 초 이상일 때 정리할까요?\n앞뒤로 1초씩 남기고 원본 비율로 저장합니다.");
        panel.addView(note);
        android.widget.NumberPicker picker = new android.widget.NumberPicker(this);
        picker.setMinValue(3);
        picker.setMaxValue(120);
        picker.setValue(5);
        picker.setWrapSelectorWheel(false);
        panel.addView(picker);
        android.widget.CheckBox quiet = new android.widget.CheckBox(this);
        quiet.setText("소리가 작은 구간만 정리 (대화 보호)");
        quiet.setChecked(true);
        panel.addView(quiet);
        android.widget.CheckBox idle = new android.widget.CheckBox(this);
        idle.setText("작은 움직임 허용 (게임 대기 화면)");
        panel.addView(idle);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel);
        new android.app.AlertDialog.Builder(this).setTitle("롱폼 정리").setView(scroll)
                .setPositiveButton("정지 구간 찾기", (dialog, which) -> {
                    picker.clearFocus();
                    scanLongForm(picker.getValue(), quiet.isChecked(), idle.isChecked());
                }).setNegativeButton("취소", null).show();
    }

    private void scanLongForm(int minimum, boolean quietOnly, boolean idle) {
        if (isRunning || sourceUri == null) return;
        final Uri input = sourceUri;
        final int seconds = sourceDurationSeconds;
        processingStage = "롱폼 분석";
        isRunning = true;
        exportedVideos.clear();
        exportedSubtitles.clear();
        statusView.setText("롱폼 분석 준비 중…");
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setIndeterminate(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ProcessingService.start(this, processingStage);
        worker.execute(() -> {
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            try {
                retriever.setDataSource(this, input);
                boolean audio = "yes".equals(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO));
                AudioAnalysis levels = null;
                if (audio && quietOnly) {
                    postStatus("롱폼 소리 분석 중…");
                    levels = analyzeAudio(input, seconds, null);
                }
                List<Cut> candidates = new ArrayList<>();
                int begin = 0;
                int[] previous = null;
                int[] anchor = null;
                int lastPercent = -1;
                for (int t = 0; t < seconds; t++) {
                    if (isDestroyed() || isFinishing()) { mainHandler.post(this::finishCancelled); return; }
                    Bitmap frame = retriever.getScaledFrameAtTime(t * 1000000L,
                            MediaMetadataRetriever.OPTION_CLOSEST, 96, 96);
                    if (frame == null) throw new IllegalStateException("화면을 읽지 못했습니다. " + formatDuration(t));
                    int[] pixels = new int[frame.getWidth() * frame.getHeight()];
                    frame.getPixels(pixels, 0, frame.getWidth(), 0, 0, frame.getWidth(), frame.getHeight());
                    frame.recycle();
                    boolean audible = levels != null && levels.loudness.get(t) > 0.005;
                    if (anchor == null) anchor = pixels;
                    boolean moved = previous != null &&
                            (frameChanged(previous, pixels, idle ? 6 : 1.7, idle ? 0.10 : 0.025) ||
                             frameChanged(anchor, pixels, idle ? 10 : 4, idle ? 0.16 : 0.06));
                    if (audible || moved) {
                        if (t - begin >= minimum) candidates.add(new Cut(begin + 1, t - begin - 2, 0));
                        begin = audible ? t + 1 : t;
                        anchor = audible ? null : pixels;
                    }
                    if (idle && !audible && (t - begin) % 8 == 0) anchor = pixels;
                    previous = pixels;
                    int percent = (int) (100L * (t + 1) / seconds);
                    if (lastPercent != percent) {
                        reportStage("정지 화면 분석 중  ·  " + percent + "%", percent);
                        lastPercent = percent;
                    }
                }
                if (seconds - begin >= minimum) candidates.add(new Cut(begin + 1, seconds - begin - 2, 0));
                mainHandler.post(() -> reviewLongForm(input, candidates, audio));
            } catch (Exception e) {
                mainHandler.post(() -> finishWithError(readableError(e)));
            } finally {
                try { retriever.release(); } catch (Exception ignored) { }
            }
        });
    }

    private static boolean frameChanged(int[] previous, int[] current, double mean, double fraction) {
        if (previous.length != current.length) return true;
        long total = 0;
        int changed = 0;
        for (int i = 0; i < current.length; i++) {
            int p = previous[i], c = current[i];
            int delta = (Math.abs(Color.red(p)-Color.red(c)) + 2*Math.abs(Color.green(p)-Color.green(c))
                    + Math.abs(Color.blue(p)-Color.blue(c))) / 4;
            total += delta;
            if (delta > 12) changed++;
        }
        return total > current.length * mean || changed > current.length * fraction;
    }

    private void reviewLongForm(Uri input, List<Cut> candidates, boolean audio) {
        if (activityDestroyed || isFinishing()) { finishCancelled(); return; }
        if (candidates.isEmpty()) {
            finishCancelled();
            statusView.setText("조건에 맞는 정지 구간이 없습니다.");
            outputSummaryView.setText("");
            return;
        }
        progressBar.setVisibility(View.GONE);
        statusView.setText("제외할 정지 구간을 선택하세요.");
        ProcessingService.update(this, "롱폼 구간 확인 대기 중", 100);
        String[] labels = new String[candidates.size()];
        boolean[] checked = new boolean[candidates.size()];
        for (int i = 0; i < labels.length; i++) {
            Cut cut = candidates.get(i);
            checked[i] = true;
            labels[i] = formatDuration(cut.startSeconds) + " – " +
                    formatDuration(cut.startSeconds + cut.durationSeconds) + "  ·  " + cut.durationSeconds + "초";
        }
        new android.app.AlertDialog.Builder(this).setTitle("체크한 구간만 삭제")
                .setMultiChoiceItems(labels, checked, (dialog, index, selected) -> checked[index] = selected)
                .setNegativeButton("취소", (dialog, which) -> finishCancelled())
                .setOnCancelListener(dialog -> finishCancelled())
                .setPositiveButton("선택 구간 빼고 저장", (dialog, which) -> {
                    List<Cut> cuts = new ArrayList<>();
                    for (int i = 0; i < checked.length; i++) if (checked[i]) cuts.add(candidates.get(i));
                    if (cuts.isEmpty()) { finishCancelled(); return; }
                    exportLongForm(input, cuts, audio);
                }).show();
    }

    private void exportLongForm(Uri input, List<Cut> cuts, boolean audio) {
        processingStage = "롱폼 저장";
        statusView.setText("롱폼 저장 중…");
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setIndeterminate(true);
        renderStartedElapsedMs = SystemClock.elapsedRealtime();
        File output = new File(getCacheDir(), "bincut_long_" + System.currentTimeMillis() + ".mp4");
        try {
            List<EditedMediaItem> items = new ArrayList<>();
            long start = 0;
            int removed = 0;
            for (int i = 0; i <= cuts.size(); i++) {
                MediaItem.ClippingConfiguration.Builder clip = new MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(start);
                if (i < cuts.size()) {
                    Cut cut = cuts.get(i);
                    clip.setEndPositionMs(cut.startSeconds * 1000L);
                    start = (cut.startSeconds + cut.durationSeconds) * 1000L;
                    removed += cut.durationSeconds;
                }
                MediaItem part = new MediaItem.Builder().setUri(input).setClippingConfiguration(clip.build()).build();
                items.add(new EditedMediaItem.Builder(part).build());
            }
            final String result = "롱폼 1편 저장 완료 · " + removed + "초 단축";
            Composition composition = new Composition.Builder(audio ?
                    EditedMediaItemSequence.withAudioAndVideoFrom(items) :
                    EditedMediaItemSequence.withVideoFrom(items)).build();
            Transformer transformer = new Transformer.Builder(this).setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC).addListener(new Transformer.Listener() {
                        @Override public void onCompleted(Composition composition, ExportResult exportResult) {
                            worker.execute(() -> {
                                try {
                                    Uri saved = publishVideo(output, "BinCut_Long_" + System.currentTimeMillis() + ".mp4");
                                    mainHandler.post(() -> {
                                        exportedVideos.add(saved);
                                        completeRun(result);
                                    });
                                } catch (Exception e) {
                                    output.delete();
                                    mainHandler.post(() -> finishWithError(readableError(e)));
                                }
                            });
                        }
                        @Override public void onError(Composition composition, ExportResult exportResult, ExportException e) {
                            output.delete();
                            finishWithError(readableError(e));
                        }
                    }).build();
            transformer.start(composition, output.getAbsolutePath());
            pollTransformerProgress(transformer, -1, 1);
        } catch (Exception e) {
            output.delete();
            finishWithError(readableError(e));
        }
    }

    private void startEditing() {
        if (isRunning) return;
        if (sourceUri == null) {
            Toast.makeText(this, "먼저 편집할 영상을 선택해 주세요.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (sourceDurationSeconds < 10) {
            Toast.makeText(this, "10초 이상인 영상을 선택해 주세요.", Toast.LENGTH_LONG).show();
            return;
        }
        final Uri input = sourceUri;
        final int duration = sourceDurationSeconds;
        final int seconds = Math.min(clipLengthSeconds, duration);
        final int requested = clipCount;
        final String title = safeText(titleInput.getText().toString(), "BinCut 하이라이트");
        final String watermark = safeText(watermarkInput.getText().toString(), "@BinCut");
        currentTopicBadge = resolveTopicBadge();
        final boolean useSound = prioritizeSound;
        final boolean useVoice = prioritizeVoice;
        final boolean makeSubtitles = createSubtitles;
        final String inputSpeechLanguage = speechLanguage;
        final String outputLanguage = resolvedTargetLanguage();
        boolean storageWarningAlreadyAccepted = storageWarningAcceptedForStart;
        storageWarningAcceptedForStart = false;
        if (!storageWarningAlreadyAccepted && !checkFreeSpace(seconds, makeSubtitles)) return;
        currentSubtitlesEnabled = makeSubtitles;
        currentSpeechLanguage = inputSpeechLanguage;
        currentSubtitleLanguage = outputLanguage;

        isRunning = true;
        exportedVideos.clear();
        exportedSubtitles.clear();
        captionsByCut.clear();
        subtitleSaveErrors.clear();
        editButton.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setIndeterminate(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        processingStage = "오디오 분석";
        String startMessage = makeSubtitles ? "오디오 분석과 음성 자막 준비 중" : "오디오 분석 중";
        ProcessingService.start(this, startMessage);
        statusView.setText(makeSubtitles ? "오디오 분석과 음성 자막 준비를 시작합니다…" : "오디오를 분석해 좋은 장면을 찾고 있습니다…");
        outputSummaryView.setText("분석 중…");
        shareButton.setEnabled(false);
        shareSubtitlesButton.setEnabled(false);

        worker.execute(() -> {
            try {
                File pcm = makeSubtitles ? new File(getCacheDir(), "bincut_speech_" + System.currentTimeMillis() + ".pcm") : null;
                speechPcmFile = pcm;
                AudioAnalysis analysis = (useSound || useVoice || makeSubtitles)
                        ? analyzeAudio(input, duration, pcm)
                        : AudioAnalysis.empty(duration);
                List<Cut> cuts = chooseCuts(analysis, duration, seconds, requested, useSound, useVoice);
                speechPcmFile = pcm;
                mainHandler.post(() -> {
                    statusView.setText("하이라이트 " + cuts.size() + "개를 찾았습니다. 렌더링 전에 구간을 확인하세요.");
                    outputSummaryView.setText("하이라이트 후보 " + cuts.size() + "개 · 원하는 구간을 고르고 시간을 조정할 수 있습니다.");
                    showCutReview(input, cuts, title, watermark, duration);
                });
            } catch (Exception ex) {
                if (speechPcmFile != null) speechPcmFile.delete();
                mainHandler.post(() -> finishWithError("소리 분석을 마치지 못했습니다.\n\n" + readableError(ex)));
            }
        });
    }

    private void showCutReview(Uri input, List<Cut> cuts, String title, String watermark, int duration) {
        processingStage = "하이라이트 후보 확인";
        ProcessingService.update(this, "하이라이트 후보 확인 중", 0);
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = column();
        list.setPadding(dp(18), dp(8), dp(18), dp(12));
        TextView intro = label("각 구간을 미리 보고 선택할 수 있습니다. 시작 시점과 길이도 조정할 수 있습니다.", 13, MUTED, false);
        intro.setPadding(0, dp(6), 0, dp(12));
        list.addView(intro, matchWrap());
        List<CutReviewChoice> choices = new ArrayList<>();
        for (int i = 0; i < cuts.size(); i++) {
            final int number = i + 1;
            Cut candidate = cuts.get(i);
            LinearLayout candidateCard = column();
            candidateCard.setPadding(dp(12), dp(10), dp(12), dp(10));
            candidateCard.setBackground(roundRect(SURFACE_RAISED, dp(14), Color.rgb(49, 61, 51), dp(1)));
            CheckBox selected = new CheckBox(this);
            selected.setText("하이라이트 " + String.format(Locale.KOREA, "%02d", number));
            selected.setTextColor(TEXT);
            selected.setTextSize(14);
            selected.setChecked(true);
            candidateCard.addView(selected, matchWrap());
            TextView timing = label("", 12, MUTED, false);
            LinearLayout.LayoutParams timingParams = matchWrap();
            timingParams.leftMargin = dp(4);
            timingParams.topMargin = dp(2);
            candidateCard.addView(timing, timingParams);
            CutReviewChoice choice = new CutReviewChoice(candidate, selected, timing);
            updateCutChoiceLabel(choice);
            LinearLayout actions = row();
            Button preview = button("미리보기", false);
            Button adjust = button("시간 조정", false);
            LinearLayout.LayoutParams actionButton = new LinearLayout.LayoutParams(0, dp(42), 1);
            actionButton.topMargin = dp(8);
            actionButton.rightMargin = dp(6);
            actions.addView(preview, actionButton);
            LinearLayout.LayoutParams adjustParams = new LinearLayout.LayoutParams(0, dp(42), 1);
            adjustParams.topMargin = dp(8);
            adjustParams.leftMargin = dp(6);
            actions.addView(adjust, adjustParams);
            preview.setOnClickListener(v -> previewCut(input, choice.cut));
            adjust.setOnClickListener(v -> showCutTimeEditor(choice, duration));
            candidateCard.addView(actions, matchWrap());
            LinearLayout.LayoutParams cardParams = matchWrap();
            cardParams.bottomMargin = dp(10);
            list.addView(candidateCard, cardParams);
            choices.add(choice);
        }
        scroll.addView(list, new ScrollView.LayoutParams(-1, -2));
        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
                .setTitle("하이라이트 구간 확인")
                .setView(scroll)
                .setNegativeButton("작업 취소", (d, which) -> finishCancelled())
                .setPositiveButton("선택 구간 렌더링", null)
                .setOnCancelListener(d -> finishCancelled())
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            List<Cut> selectedCuts = new ArrayList<>();
            for (CutReviewChoice choice : choices) if (choice.checkbox.isChecked()) selectedCuts.add(choice.cut);
            if (selectedCuts.isEmpty()) {
                Toast.makeText(this, "렌더링할 구간을 하나 이상 선택하세요.", Toast.LENGTH_SHORT).show();
                return;
            }
            selectedCuts.sort(Comparator.comparingDouble((Cut cut) -> cut.score).reversed());

            processingStage = "숏폼 렌더링";
            outputSummaryView.setText("선택한 숏폼 " + selectedCuts.size() + "편을 만드는 중…");
            dialog.dismiss();
            prepareCaptions(input, selectedCuts, title, watermark);
        }));
        dialog.show();
    }

    private void updateCutChoiceLabel(CutReviewChoice choice) {
        int end = choice.cut.startSeconds + choice.cut.durationSeconds;
        choice.timing.setText(formatDuration(choice.cut.startSeconds) + "  –  " + formatDuration(end) +
                "  ·  길이 " + formatClipLength(choice.cut.durationSeconds));
    }

    private void showCutTimeEditor(CutReviewChoice choice, int duration) {
        LinearLayout layout = column();
        layout.setPadding(dp(20), dp(4), dp(20), dp(4));
        layout.addView(label("시작 시점 (초)", 13, MUTED, true), matchWrap());
        EditText startInput = editField("예: 120", String.valueOf(choice.cut.startSeconds));
        startInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams startParams = matchWrap();
        startParams.topMargin = dp(5);
        layout.addView(startInput, startParams);
        TextView lengthLabel = label("클립 길이 (10초–5분)", 13, MUTED, true);
        LinearLayout.LayoutParams lengthLabelParams = matchWrap();
        lengthLabelParams.topMargin = dp(12);
        layout.addView(lengthLabel, lengthLabelParams);
        EditText lengthInput = editField("초 단위", String.valueOf(choice.cut.durationSeconds));
        lengthInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams lengthParams = matchWrap();
        lengthParams.topMargin = dp(5);
        layout.addView(lengthInput, lengthParams);
        new android.app.AlertDialog.Builder(this)
                .setTitle("구간 시간 조정")
                .setView(layout)
                .setNegativeButton("취소", null)
                .setPositiveButton("적용", (dialog, which) -> {
                    int start = parsePositiveSeconds(startInput.getText().toString(), choice.cut.startSeconds);
                    start = Math.max(0, Math.min(Math.max(0, duration - 10), start));
                    int maxLength = Math.min(300, duration - start);
                    int length = parsePositiveSeconds(lengthInput.getText().toString(), choice.cut.durationSeconds);
                    length = Math.max(Math.min(10, maxLength), Math.min(maxLength, length));
                    choice.cut = new Cut(start, length, choice.cut.score);
                    updateCutChoiceLabel(choice);
                })
                .show();
    }

    private static int parsePositiveSeconds(String value, int fallback) {
        try { return Math.max(0, Integer.parseInt(value.trim())); }
        catch (Exception ignored) { return fallback; }
    }

    private void previewCut(Uri input, Cut cut) {
        LinearLayout layout = column();
        layout.setPadding(dp(14), dp(4), dp(14), 0);
        VideoView video = new VideoView(this);
        layout.addView(video, new LinearLayout.LayoutParams(-1, dp(230)));
        TextView position = label("구간 시작 " + formatDuration(cut.startSeconds) + " · " + formatClipLength(cut.durationSeconds), 12, MUTED, false);
        position.setPadding(0, dp(8), 0, 0);
        layout.addView(position, matchWrap());
        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
                .setTitle("하이라이트 미리보기")
                .setView(layout)
                .setPositiveButton("닫기", null)
                .create();
        dialog.setOnDismissListener(d -> video.stopPlayback());
        dialog.show();
        MediaController controller = new MediaController(this);
        controller.setAnchorView(video);
        video.setMediaController(controller);
        video.setOnPreparedListener(player -> {
            video.seekTo(cut.startSeconds * 1000);
            video.start();
        });
        video.setVideoURI(input);
    }

    private void finishCancelled() {
        cleanupSpeechPcm();
        isRunning = false;
        if (Build.VERSION.SDK_INT >= 33) updateSystemBack();
        editButton.setEnabled(true);
        progressBar.setVisibility(View.GONE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ProcessingService.stop(this);
        processingStage = "취소됨";
        statusView.setText("편집이 취소되었습니다.");
        outputSummaryView.setText(exportedVideos.isEmpty()
                ? "편집이 취소되었습니다. 저장된 영상은 없습니다."
                : "숏폼 " + exportedVideos.size() + "편은 갤러리에 저장되어 있습니다.");
        shareButton.setEnabled(!exportedVideos.isEmpty());
        shareSubtitlesButton.setEnabled(!exportedSubtitles.isEmpty());
        if (isFinishing()) worker.shutdown();
    }

    private AudioAnalysis analyzeAudio(Uri uri, int durationSeconds, File speechPcm) throws Exception {
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec decoder = null;
        PcmAccumulator accumulator = new PcmAccumulator(Math.max(1, durationSeconds + 1), speechPcm);
        try {
            extractor.setDataSource(this, uri, null);
            int track = -1;
            MediaFormat audioFormat = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat format = extractor.getTrackFormat(i);
                String mime = format.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    track = i;
                    audioFormat = format;
                    break;
                }
            }
            if (track < 0 || audioFormat == null) return AudioAnalysis.empty(durationSeconds);
            extractor.selectTrack(track);
            String mime = audioFormat.getString(MediaFormat.KEY_MIME);
            decoder = MediaCodec.createDecoderByType(mime);
            decoder.configure(audioFormat, null, null, 0);
            decoder.start();

            boolean inputEnded = false;
            boolean outputEnded = false;
            int sampleRate = audioFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE) ? audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 44100;
            int channels = audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT) ? audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 2;
            int encoding = AudioFormat.ENCODING_PCM_16BIT;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

            while (!outputEnded) {
                if (!inputEnded) {
                    int inputIndex = decoder.dequeueInputBuffer(10_000);
                    if (inputIndex >= 0) {
                        ByteBuffer inputBuffer = decoder.getInputBuffer(inputIndex);
                        if (inputBuffer == null) continue;
                        inputBuffer.clear();
                        int size = extractor.readSampleData(inputBuffer, 0);
                        if (size < 0) {
                            decoder.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputEnded = true;
                        } else {
                            decoder.queueInputBuffer(inputIndex, 0, size, extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                    }
                }

                int outputIndex = decoder.dequeueOutputBuffer(info, 10_000);
                if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat outputFormat = decoder.getOutputFormat();
                    if (outputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sampleRate = outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    if (outputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) channels = outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    if (outputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) encoding = outputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING);
                } else if (outputIndex >= 0) {
                    ByteBuffer outputBuffer = decoder.getOutputBuffer(outputIndex);
                    if (outputBuffer != null && info.size > 0 && sampleRate > 0 && channels > 0) {
                        accumulator.add(outputBuffer, info, encoding, sampleRate, channels);
                    }
                    outputEnded = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                    decoder.releaseOutputBuffer(outputIndex, false);
                }
            }
        } finally {
            if (decoder != null) {
                try { decoder.stop(); } catch (Exception ignored) { }
                try { decoder.release(); } catch (Exception ignored) { }
            }
            extractor.release();
            accumulator.close();
        }
        accumulator.finishFrame();
        return accumulator.toAnalysis(durationSeconds);
    }

    private List<Cut> chooseCuts(AudioAnalysis analysis, int duration, int length, int count,
                                 boolean scoreSound, boolean prioritizeVoice) {
        int maxStart = Math.max(0, duration - length);
        List<Cut> candidates = new ArrayList<>();
        int stride = Math.max(2, length / 4);
        double strongestVoiceActivity = 0.0;
        for (double activity : analysis.voiceActivity) strongestVoiceActivity = Math.max(strongestVoiceActivity, activity);
        boolean scoreVoice = prioritizeVoice && strongestVoiceActivity >= 0.015;
        for (int start = 0; start <= maxStart; start += stride) {
            double soundSum = 0.0;
            double soundPeak = 0.0;
            double voiceSum = 0.0;
            double voicePeak = 0.0;
            int samples = 0;
            if ((scoreSound || scoreVoice) && !analysis.loudness.isEmpty()) {
                for (int second = start; second < Math.min(duration, start + length); second++) {
                    int position = Math.min(second, analysis.loudness.size() - 1);
                    double sound = analysis.loudness.get(position);
                    double voice = position < analysis.voiceActivity.size() ? analysis.voiceActivity.get(position) : 0.0;
                    soundSum += sound;
                    soundPeak = Math.max(soundPeak, sound);
                    voiceSum += voice;
                    voicePeak = Math.max(voicePeak, voice);
                    samples++;
                }
            }
            double soundScore = samples == 0 ? 0 : (soundSum / samples) * 0.75 + soundPeak * 0.25;
            double voiceScore = samples == 0 ? 0 : (voiceSum / samples) * 0.8 + voicePeak * 0.2;
            double score = scoreVoice ? voiceScore : (scoreSound ? soundScore : 0.0);
            candidates.add(new Cut(start, Math.min(length, duration - start), score));
        }
        if (candidates.isEmpty()) candidates.add(new Cut(0, Math.min(length, duration), 0));
        candidates.sort(Comparator.comparingDouble((Cut cut) -> cut.score).reversed().thenComparingInt(cut -> cut.startSeconds));

        List<Cut> selected = new ArrayList<>();
        int desired = Math.min(count, candidates.size());
        for (int separation : new int[]{length + 12, length + 4, length}) {
            for (Cut candidate : candidates) {
                boolean separated = true;
                for (Cut picked : selected) {
                    if (Math.abs(candidate.startSeconds - picked.startSeconds) < separation) {
                        separated = false;
                        break;
                    }
                }
                if (separated) selected.add(candidate);
                if (selected.size() >= desired) break;
            }
            if (selected.size() >= desired) break;
        }
        if (selected.isEmpty()) selected.add(candidates.get(0));
        selected.sort(Comparator.comparingDouble((Cut cut) -> cut.score).reversed());
        return selected;
    }

    private void renderNext(Uri input, List<Cut> cuts, int index, String title, String watermark) {
        if (index >= cuts.size()) {
            String message = "숏폼 " + exportedVideos.size() + "편 저장 완료";
            if (currentSubtitlesEnabled) {
                long count = captionsByCut.stream().filter(cues -> !cues.isEmpty()).count();
                message += " · 영상 자막 " + count + "편 · SRT " + exportedSubtitles.size() + "개";
                if (count < cuts.size()) message += "\n인식된 말소리가 없는 구간은 자막 없이 저장했습니다.";
            }
            if (!subtitleSaveErrors.isEmpty()) message += "\nSRT 저장 실패: " + android.text.TextUtils.join(", ", subtitleSaveErrors);
            completeRun(message);
            return;
        }
        Cut cut = cuts.get(index);
        final String overlayPosition = watermarkPosition;
        processingStage = "숏폼 렌더링 " + (index + 1) + "/" + cuts.size();
        statusView.setText("숏폼 렌더링 중  ·  " + (index + 1) + " / " + cuts.size());
        ProcessingService.update(this, statusView.getText().toString(), (index * 100) / cuts.size());
        progressBar.setIndeterminate(false);
        progressBar.setMax(cuts.size() * 100);
        progressBar.setProgress(index * 100);
        worker.execute(() -> {
            Bitmap overlay;
            try {
                overlay = createOverlay(input, cut.startSeconds, title + "  #" + String.format(Locale.KOREA, "%02d", index + 1), watermark, overlayPosition, currentTopicBadge);
            } catch (Exception e) {
                mainHandler.post(() -> finishWithError("숏폼 화면을 준비하지 못했습니다.\n\n" + readableError(e)));
                return;
            }
            mainHandler.post(() -> exportOne(input, cuts, index, title, watermark, cut, overlay));
        });
    }

    private void pollTransformerProgress(Transformer transformer, int index, int total) {
        if (!isRunning) return;
        ProgressHolder holder = new ProgressHolder();
        int state;
        try {
            state = transformer.getProgress(holder);
        } catch (Exception ignored) {
            return;
        }
        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
            int clipPercent = Math.max(0, Math.min(100, holder.progress));
            int overallProgress = Math.max(0, index) * 100 + clipPercent;
            progressBar.setIndeterminate(false);
            progressBar.setMax(total * 100);
            progressBar.setProgress(overallProgress);
            String message = "숏폼 렌더링 중  ·  " + (index + 1) + "/" + total + "  ·  " + clipPercent + "%";
            if (index < 0) message = "롱폼 저장 중  ·  " + clipPercent + "%";
            double completed = overallProgress / (double) (total * 100);
            long elapsed = Math.max(0, SystemClock.elapsedRealtime() - renderStartedElapsedMs);
            if (completed > 0.03 && elapsed > 3000) {
                long remaining = (long) (elapsed * (1.0 / completed - 1.0));
                message += "  ·  남은 시간 약 " + formatRemainingTime(remaining);
            }
            statusView.setText(message);
            ProcessingService.update(this, message, (overallProgress * 100) / (total * 100));
        }
        if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
            mainHandler.postDelayed(() -> pollTransformerProgress(transformer, index, total), 500);
        }
    }

    private static String formatRemainingTime(long millis) {
        long seconds = Math.max(1, millis / 1000);
        if (seconds < 60) return seconds + "초";
        return (seconds / 60) + "분 " + (seconds % 60) + "초";
    }

    private Bitmap createOverlay(Uri uri, int startSeconds, String title, String watermark, String watermarkPosition, String topicBadge) throws Exception {
        Bitmap source = null;
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(this, uri);
            source = retriever.getFrameAtTime(startSeconds * 1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
        } finally {
            try { retriever.release(); } catch (Exception ignored) { }
        }
        if (source == null) source = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888);
        Bitmap blurred = makeBlurredPortrait(source);
        if (source != blurred && !source.isRecycled()) source.recycle();

        Bitmap overlay = Bitmap.createBitmap(CANVAS_WIDTH, CANVAS_HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(overlay);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(blurred, null, new Rect(0, 0, CANVAS_WIDTH, CANVAS_HEIGHT), paint);
        blurred.recycle();
        canvas.drawColor(Color.argb(86, 0, 0, 0));

        float holeTop;
        float holeBottom;
        if (sourceWidth(uri) >= sourceHeight(uri)) {
            float contentHeight = CANVAS_WIDTH * ((float) Math.max(1, sourceHeight(uri)) / Math.max(1, sourceWidth(uri)));
            holeTop = (CANVAS_HEIGHT - contentHeight) / 2f;
            holeBottom = holeTop + contentHeight;
            holeTop = Math.max(0, holeTop - 1f);
            holeBottom = Math.min(CANVAS_HEIGHT, holeBottom + 1f);
            Paint clear = new Paint();
            clear.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            canvas.drawRect(0, holeTop, CANVAS_WIDTH, holeBottom, clear);
            clear.setXfermode(null);
        } else {
            float contentWidth = CANVAS_HEIGHT * ((float) Math.max(1, sourceWidth(uri)) / Math.max(1, sourceHeight(uri)));
            float left = (CANVAS_WIDTH - contentWidth) / 2f;
            Paint clear = new Paint();
            clear.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            canvas.drawRect(left - 1f, 0, left + contentWidth + 1f, CANVAS_HEIGHT, clear);
            clear.setXfermode(null);
        }

        Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadow.setColor(Color.argb(224, 3, 5, 4));
        RectF header = new RectF(28, 30, 1052, 300);
        canvas.drawRoundRect(header, 34, 34, shadow);
        drawTopicBadge(canvas, topicBadge);
        drawHeadline(canvas, title);

        boolean atTop = "상단 중앙".equals(watermarkPosition);
        RectF credit = atTop ? new RectF(270, 340, 810, 410) : new RectF(270, 1600, 810, 1670);
        shadow.setColor(Color.argb(190, 5, 9, 6));
        canvas.drawRoundRect(credit, 28, 28, shadow);
        drawTextFitted(canvas, watermark, 540, atTop ? 385 : 1646, 27, Color.WHITE, true, Paint.Align.CENTER);
        drawBrandWatermark(canvas);
        return overlay;
    }

    private void drawBrandWatermark(Canvas canvas) {
        if (brandWatermarkBitmap == null || brandWatermarkBitmap.isRecycled()) {
            brandWatermarkBitmap = BitmapFactory.decodeResource(getResources(), R.drawable.bincut_icon);
        }
        if (brandWatermarkBitmap == null) return;
        Paint logoPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        logoPaint.setAlpha(38);
        float size = 154f;
        RectF logo = new RectF((CANVAS_WIDTH - size) / 2f, 1690f, (CANVAS_WIDTH + size) / 2f, 1690f + size);
        canvas.drawBitmap(brandWatermarkBitmap, null, logo, logoPaint);
    }

    private static void drawTopicBadge(Canvas canvas, String badgeText) {
        String value = badgeText == null || badgeText.trim().isEmpty() ? "✨  HIGHLIGHT" : badgeText.trim();
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        text.setTypeface(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD));
        text.setTextSize(35);
        text.setTextAlign(Paint.Align.CENTER);
        while (text.measureText(value) > 760 && text.getTextSize() > 24) text.setTextSize(text.getTextSize() - 1);
        float pillWidth = Math.min(830, Math.max(260, text.measureText(value) + 74));
        RectF pill = new RectF((CANVAS_WIDTH - pillWidth) / 2f, 91, (CANVAS_WIDTH + pillWidth) / 2f, 157);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(Color.rgb(28, 51, 31));
        canvas.drawRoundRect(pill, 33, 33, fill);
        Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
        outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeWidth(3);
        outline.setColor(GREEN);
        canvas.drawRoundRect(pill, 33, 33, outline);
        text.setColor(Color.WHITE);
        text.setShadowLayer(5, 0, 2, Color.argb(220, 0, 0, 0));
        canvas.drawText(value, CANVAS_WIDTH / 2f, 137, text);
        text.clearShadowLayer();
    }

    private static void drawHeadline(Canvas canvas, String headline) {
        String value = headline == null ? "" : headline.trim();
        if (value.isEmpty()) value = "오늘의 하이라이트";
        Paint measure = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        measure.setTypeface(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD));
        measure.setTextAlign(Paint.Align.CENTER);
        String first = value;
        String second = "";
        float size = 66;
        measure.setTextSize(size);
        while (measure.measureText(first) > 940 && size > 42) {
            size -= 2;
            measure.setTextSize(size);
        }
        if (measure.measureText(first) > 940) {
            int splitAt = -1;
            int middle = value.length() / 2;
            for (int i = 1; i < value.length() - 1; i++) {
                if (Character.isWhitespace(value.charAt(i)) && (splitAt < 0 || Math.abs(i - middle) < Math.abs(splitAt - middle))) splitAt = i;
            }
            if (splitAt >= 0) {
                first = value.substring(0, splitAt).trim();
                second = value.substring(splitAt).trim();
            } else {
                splitAt = Math.min(value.length() - 1, Math.max(1, middle));
                first = value.substring(0, splitAt);
                second = value.substring(splitAt);
            }
            size = 54;
            measure.setTextSize(size);
            while ((measure.measureText(first) > 930 || measure.measureText(second) > 930) && size > 38) {
                size -= 2;
                measure.setTextSize(size);
            }
        }
        if (second.isEmpty()) {
            drawOutlinedHeadlineLine(canvas, first, 540, 243, size);
        } else {
            drawOutlinedHeadlineLine(canvas, first, 540, 203, size);
            drawOutlinedHeadlineLine(canvas, second, 540, 266, size);
        }
    }

    private static void drawOutlinedHeadlineLine(Canvas canvas, String value, float x, float baseline, float size) {
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        text.setTypeface(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD));
        text.setTextSize(size);
        text.setTextAlign(Paint.Align.CENTER);
        text.setStrokeJoin(Paint.Join.ROUND);
        text.setStyle(Paint.Style.STROKE);
        text.setStrokeWidth(Math.max(10, size * 0.22f));
        text.setColor(Color.argb(245, 4, 6, 5));
        canvas.drawText(value, x, baseline, text);
        text.setStrokeWidth(Math.max(4, size * 0.08f));
        text.setColor(Color.argb(245, 71, 193, 82));
        canvas.drawText(value, x, baseline, text);
        text.setStyle(Paint.Style.FILL);
        text.setColor(Color.WHITE);
        text.setShadowLayer(6, 0, 2, Color.argb(210, 0, 0, 0));
        canvas.drawText(value, x, baseline, text);
        text.clearShadowLayer();
    }

    private Bitmap makeBlurredPortrait(Bitmap source) {
        int width = 270;
        int height = 480;
        float targetRatio = (float) width / height;
        int srcWidth = source.getWidth();
        int srcHeight = source.getHeight();
        int cropWidth = srcWidth;
        int cropHeight = srcHeight;
        if ((float) srcWidth / srcHeight > targetRatio) {
            cropWidth = Math.max(1, (int) (srcHeight * targetRatio));
        } else {
            cropHeight = Math.max(1, (int) (srcWidth / targetRatio));
        }
        int left = Math.max(0, (srcWidth - cropWidth) / 2);
        int top = Math.max(0, (srcHeight - cropHeight) / 2);
        Bitmap cropped = Bitmap.createBitmap(source, left, top, cropWidth, cropHeight);
        Bitmap small = Bitmap.createScaledBitmap(cropped, width, height, true);
        if (cropped != source && cropped != small) cropped.recycle();
        if (small != source && !source.isRecycled()) source.recycle();
        int[] pixels = new int[width * height];
        small.getPixels(pixels, 0, width, 0, 0, width, height);
        boxBlur(pixels, width, height, 16);
        small.setPixels(pixels, 0, width, 0, 0, width, height);
        return small;
    }

    private static void boxBlur(int[] pixels, int width, int height, int radius) {
        int[] temp = new int[pixels.length];
        int window = radius * 2 + 1;
        for (int y = 0; y < height; y++) {
            long a = 0, r = 0, g = 0, b = 0;
            for (int dx = -radius; dx <= radius; dx++) {
                int color = pixels[y * width + Math.max(0, Math.min(width - 1, dx))];
                a += Color.alpha(color); r += Color.red(color); g += Color.green(color); b += Color.blue(color);
            }
            for (int x = 0; x < width; x++) {
                temp[y * width + x] = Color.argb((int) (a / window), (int) (r / window), (int) (g / window), (int) (b / window));
                int removeX = Math.max(0, x - radius);
                int addX = Math.min(width - 1, x + radius + 1);
                int remove = pixels[y * width + removeX];
                int add = pixels[y * width + addX];
                a += Color.alpha(add) - Color.alpha(remove); r += Color.red(add) - Color.red(remove);
                g += Color.green(add) - Color.green(remove); b += Color.blue(add) - Color.blue(remove);
            }
        }
        for (int x = 0; x < width; x++) {
            long a = 0, r = 0, g = 0, b = 0;
            for (int dy = -radius; dy <= radius; dy++) {
                int color = temp[Math.max(0, Math.min(height - 1, dy)) * width + x];
                a += Color.alpha(color); r += Color.red(color); g += Color.green(color); b += Color.blue(color);
            }
            for (int y = 0; y < height; y++) {
                pixels[y * width + x] = Color.argb((int) (a / window), (int) (r / window), (int) (g / window), (int) (b / window));
                int removeY = Math.max(0, y - radius);
                int addY = Math.min(height - 1, y + radius + 1);
                int remove = temp[removeY * width + x];
                int add = temp[addY * width + x];
                a += Color.alpha(add) - Color.alpha(remove); r += Color.red(add) - Color.red(remove);
                g += Color.green(add) - Color.green(remove); b += Color.blue(add) - Color.blue(remove);
            }
        }
    }

    private int sourceWidth(Uri uri) {
        return sourceDimension(uri, MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH, 16);
    }

    private int sourceHeight(Uri uri) {
        return sourceDimension(uri, MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT, 9);
    }

    private int sourceDimension(Uri uri, int key, int fallback) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(this, uri);
            String value = retriever.extractMetadata(key);
            return value == null ? fallback : Integer.parseInt(value);
        } catch (Exception ignored) {
            return fallback;
        } finally {
            try { retriever.release(); } catch (Exception ignored) { }
        }
    }

    private void exportOne(Uri input, List<Cut> cuts, int index, String title, String watermark, Cut cut, Bitmap overlay) {
        try {
            activeOverlayBitmap = overlay;
            long startMs = cut.startSeconds * 1000L;
            long endMs = startMs + cut.durationSeconds * 1000L;
            MediaItem mediaItem = new MediaItem.Builder()
                    .setUri(input)
                    .setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(startMs)
                            .setEndPositionMs(endMs)
                            .build())
                    .build();

            List<Effect> videoEffects = new ArrayList<>();
            videoEffects.add(Presentation.createForAspectRatio(9f / 16f, Presentation.LAYOUT_SCALE_TO_FIT));
            videoEffects.add(Presentation.createForHeight(CANVAS_HEIGHT));
            videoEffects.add(new OverlayEffect(Collections.singletonList(BitmapOverlay.createStaticBitmapOverlay(overlay))));
            EditedMediaItem editedMediaItem = new EditedMediaItem.Builder(mediaItem)
                    .setFrameRate(30)
                    .setEffects(new Effects(Collections.emptyList(), videoEffects))
                    .build();
            Composition.Builder compositionBuilder = new Composition.Builder(
                    EditedMediaItemSequence.withAudioAndVideoFrom(Collections.singletonList(editedMediaItem)));
            List<CaptionOverlay.Cue> cues = captionsByCut.isEmpty() ? Collections.emptyList() : captionsByCut.get(index);
            if (!cues.isEmpty()) {
                // A single clipped item per composition: these timestamps start at the clip boundary.
                compositionBuilder.setEffects(new Effects(Collections.emptyList(), Collections.singletonList(
                        new OverlayEffect(Collections.singletonList(new CaptionOverlay(cues))))));
            }
            Composition composition = compositionBuilder.build();

            File tempDir = new File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), "BinCutTemp");
            if (!tempDir.exists() && !tempDir.mkdirs()) throw new IllegalStateException("임시 저장 폴더를 만들 수 없습니다.");
            File output = File.createTempFile("bincut_", ".mp4", tempDir);
            String outputPath = output.getAbsolutePath();
            Transformer transformer = new Transformer.Builder(this)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(new Transformer.Listener() {
                        @Override
                        public void onCompleted(Composition completedComposition, ExportResult exportResult) {
                            worker.execute(() -> {
                                try {
                                    String filename = makeFilename(title, index + 1, cut.startSeconds);
                                    Uri saved = publishVideo(output, filename);
                                    Uri sidecar = null;
                                    String sidecarError = null;
                                    if (!cues.isEmpty()) {
                                        try { sidecar = publishSubtitle(cues, filename, currentSubtitleLanguage); }
                                        catch (Exception error) { sidecarError = (index + 1) + "번 (" + readableError(error) + ")"; }
                                    }
                                    Uri savedSidecar = sidecar;
                                    String failedSidecar = sidecarError;
                                    mainHandler.post(() -> {
                                        if (savedSidecar != null) exportedSubtitles.add(savedSidecar);
                                        if (failedSidecar != null) subtitleSaveErrors.add(failedSidecar);
                                        exportedVideos.add(saved);
                                        recycleActiveOverlay();
                                        progressBar.setProgress((index + 1) * 100);
                                        renderNext(input, cuts, index + 1, title, watermark);
                                    });
                                } catch (Exception e) {
                                    output.delete();
                                    mainHandler.post(() -> finishWithError("완성 영상을 갤러리에 저장하지 못했습니다.\n\n" + readableError(e)));
                                }
                            });
                        }

                        @Override
                        public void onError(Composition failedComposition, ExportResult exportResult, ExportException exception) {
                            output.delete();
                            mainHandler.post(() -> {
                                recycleActiveOverlay();
                                finishWithError("영상 내보내기에 실패했습니다. 다른 형식의 영상을 선택하거나 기기의 저장 공간을 확인해 주세요.\n\n" + readableError(exception));
                            });
                        }
                    })
                    .build();
            transformer.start(composition, outputPath);
            pollTransformerProgress(transformer, index, cuts.size());
        } catch (Exception e) {
            recycleActiveOverlay();
            finishWithError("편집을 시작하지 못했습니다.\n\n" + readableError(e));
        }
    }

    private Uri publishVideo(File inputFile, String filename) throws Exception {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Video.Media.DISPLAY_NAME, filename);
        values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        values.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/BinCut");
        values.put(MediaStore.Video.Media.IS_PENDING, 1);
        Uri collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
        Uri result = getContentResolver().insert(collection, values);
        if (result == null) throw new IllegalStateException("갤러리 저장 위치를 만들 수 없습니다.");
        boolean success = false;
        try (InputStream in = new FileInputStream(inputFile); OutputStream out = getContentResolver().openOutputStream(result, "w")) {
            if (out == null) throw new IllegalStateException("갤러리 파일을 열 수 없습니다.");
            byte[] buffer = new byte[1024 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
            out.flush();
            values.clear();
            values.put(MediaStore.Video.Media.IS_PENDING, 0);
            getContentResolver().update(result, values, null, null);
            success = true;
            return result;
        } finally {
            inputFile.delete();
            if (!success) getContentResolver().delete(result, null, null);
        }
    }

    private String makeFilename(String title, int index, int startSeconds) {
        String safe = title.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (safe.isEmpty()) safe = "BinCut";
        return safe + "_" + String.format(Locale.KOREA, "%02d", index) + "_" +
                String.format(Locale.KOREA, "%02d분%02d초", startSeconds / 60, startSeconds % 60) + "_" +
                new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.KOREA).format(new Date()) + ".mp4";
    }

    private void prepareCaptions(Uri input, List<Cut> cuts, String title, String watermark) {
        Runnable render = () -> {
            cleanupSpeechPcm();
            renderStartedElapsedMs = SystemClock.elapsedRealtime();
            renderNext(input, cuts, 0, title, watermark);
        };
        File pcm = speechPcmFile;
        if (!currentSubtitlesEnabled || pcm == null || pcm.length() < 2) {
            render.run();
            return;
        }
        progressBar.setIndeterminate(true);
        postStatus("자막용 음성 인식 모델 준비 중…");
        worker.execute(() -> {
            List<List<CaptionOverlay.Cue>> prepared = new ArrayList<>();
            Translator translator = null;
            try {
                File folder = ensureVoskModel(currentSpeechLanguage);
                String source = speechTranslateCode(currentSpeechLanguage);
                String target = currentSubtitleLanguage;
                if (!source.equals(target)) {
                    translator = Translation.getClient(new TranslatorOptions.Builder()
                            .setSourceLanguage(source).setTargetLanguage(target).build());
                    postStatus("번역 언어 모델 준비 중…");
                    Tasks.await(translator.downloadModelIfNeeded(new DownloadConditions.Builder().build()));
                }
                try (Model model = new Model(folder.getAbsolutePath());
                     java.io.RandomAccessFile audio = new java.io.RandomAccessFile(pcm, "r")) {
                    for (Cut cut : cuts) {
                        postStatus("구간 음성 인식 중 · " + (prepared.size() + 1) + "/" + cuts.size());
                        List<CaptionOverlay.Cue> recognized = recognizeCut(audio, model, cut);
                        List<CaptionOverlay.Cue> translated = new ArrayList<>();
                        for (CaptionOverlay.Cue cue : recognized) {
                            String text = translator == null ? cue.text : Tasks.await(translator.translate(cue.text));
                            if (!text.trim().isEmpty()) translated.add(new CaptionOverlay.Cue(cue.startSeconds, cue.endSeconds, text.trim()));
                        }
                        prepared.add(translated);
                    }
                }
                mainHandler.post(() -> {
                    if (isFinishing() || activityDestroyed) return;
                    captionsByCut.clear();
                    captionsByCut.addAll(prepared);
                    render.run();
                });
            } catch (Exception e) {
                String reason = readableError(e);
                mainHandler.post(() -> {
                    if (isFinishing() || activityDestroyed) return;
                    String message = "네트워크 연결과 저장 공간을 확인한 후 다시 시도하세요.\n\n" + reason;
                    statusView.setText("자막 준비를 마치지 못했습니다.");
                    new android.app.AlertDialog.Builder(this).setTitle("자막 준비 실패").setMessage(message)
                            .setPositiveButton("다시 시도", (d, w) -> prepareCaptions(input, cuts, title, watermark))
                            .setNeutralButton("자막 없이 편집", (d, w) -> { currentSubtitlesEnabled = false; render.run(); })
                            .setNegativeButton("취소", (d, w) -> finishCancelled())
                            .setOnCancelListener(d -> finishCancelled()).show();
                });
            } finally { if (translator != null) translator.close(); }
        });
    }

    private void completeRun(String message) {
        isRunning = false;
        if (Build.VERSION.SDK_INT >= 33) updateSystemBack();
        editButton.setEnabled(true);
        progressBar.setVisibility(View.GONE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ProcessingService.finish(this, "편집 완료 · 영상 " + exportedVideos.size() + "편 저장");
        processingStage = "완료";
        statusView.setText(message);
        String where = "갤러리 > Movies > BinCut";
        if (!exportedSubtitles.isEmpty()) where += "\n자막: Download > BinCut > Subtitles";
        outputSummaryView.setText(message + "\n" + where);
        shareButton.setEnabled(!exportedVideos.isEmpty());
        shareSubtitlesButton.setEnabled(!exportedSubtitles.isEmpty());
        if (!activityDestroyed) Toast.makeText(this, "BinCut 작업을 마쳤습니다.", Toast.LENGTH_LONG).show();
        if (isFinishing() || activityDestroyed) worker.shutdown();
    }

    private void cleanupSpeechPcm() {
        File pcm = speechPcmFile;
        speechPcmFile = null;
        if (pcm != null && pcm.exists()) pcm.delete();
    }

    private void postStatus(String message) {
        reportStage(message, -1);
    }

    private void reportStage(String message, int percent) {
        mainHandler.post(() -> {
            if (!isRunning || activityDestroyed) return;
            processingStage = message;
            statusView.setText(message);
            progressBar.setIndeterminate(percent < 0);
            if (percent >= 0) {
                progressBar.setMax(100);
                progressBar.setProgress(percent);
            }
            ProcessingService.update(this, message, percent);
        });
    }

    private File ensureVoskModel(String language) throws Exception {
        String modelName = speechModelName(language);
        File root = new File(getFilesDir(), "speech-models");
        if (!root.exists() && !root.mkdirs()) throw new IllegalStateException("음성 모델 저장 폴더를 만들지 못했습니다.");
        File model = new File(root, modelName);
        if (new File(model, "am/final.mdl").isFile()) return model;

        File archive = File.createTempFile("bincut_model_", ".zip", getCacheDir());
        File extracted = new File(root, archive.getName() + ".staging");
        try {
            downloadModel(modelName, archive);
            return installModel(modelName, model, archive, extracted);
        } finally {
            archive.delete();
            deleteTree(extracted);
        }
    }

    private void downloadModel(String modelName, File archive) throws Exception {
        HttpURLConnection connection = null;
        try {
            URL url = new URL("https://alphacephei.com/vosk/models/" + modelName + ".zip");
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(25_000);
            connection.setReadTimeout(60_000);
            connection.setInstanceFollowRedirects(true);
            connection.connect();
            if (connection.getResponseCode() < 200 || connection.getResponseCode() >= 300) {
                throw new IllegalStateException("음성 인식 모델 다운로드가 실패했습니다. 인터넷 연결을 확인해 주세요.");
            }
            try (InputStream in = connection.getInputStream(); OutputStream out = new FileOutputStream(archive)) {
                byte[] buffer = new byte[64 * 1024];
                int read;
                long total = connection.getContentLengthLong(), received = 0, lastUpdate = 0;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                    received += read;
                    long now = SystemClock.elapsedRealtime();
                    if (now - lastUpdate >= 300 || received == total) {
                        int percent = total > 0 ? (int)Math.min(100, received * 100 / total) : -1;
                        String amount = String.format(Locale.KOREA, "%.1f MB", received / 1048576.0);
                        reportStage("음성 모델 다운로드 · " + (percent < 0 ? amount : percent + "% · " + amount), percent);
                        lastUpdate = now;
                    }
                }
                if (total > 0 && total != received) throw new java.io.IOException("모델 다운로드가 중단되었습니다.");
            }
        } finally {
            if (connection != null) connection.disconnect();
        }

    }

    private File installModel(String modelName, File model, File archive, File extracted) throws Exception {
        postStatus("음성 모델 설치 중…");
        if (!extracted.mkdirs()) throw new IllegalStateException("음성 모델을 풀 폴더를 만들지 못했습니다.");
        String base = extracted.getCanonicalPath() + File.separator;
        try (ZipInputStream zip = new ZipInputStream(new FileInputStream(archive))) {
            ZipEntry entry;
            byte[] buffer = new byte[64 * 1024];
            while ((entry = zip.getNextEntry()) != null) {
                File target = new File(extracted, entry.getName());
                if (!target.getCanonicalPath().startsWith(base)) throw new IllegalStateException("음성 모델 압축 파일 경로가 올바르지 않습니다.");
                if (entry.isDirectory()) {
                    if (!target.exists() && !target.mkdirs()) throw new IllegalStateException("음성 모델 폴더를 만들지 못했습니다.");
                } else {
                    File parent = target.getParentFile();
                    if (parent != null && !parent.exists() && !parent.mkdirs()) throw new IllegalStateException("음성 모델 폴더를 만들지 못했습니다.");
                    try (OutputStream out = new FileOutputStream(target)) {
                        int read;
                        while ((read = zip.read(buffer)) != -1) out.write(buffer, 0, read);
                    }
                }
                zip.closeEntry();
            }
        }
        File unpackedModel = new File(extracted, modelName);
        if (!new File(unpackedModel, "am/final.mdl").isFile()) {
            throw new IllegalStateException("내려받은 음성 모델의 형식이 올바르지 않습니다.");
        }
        if (new File(model, "am/final.mdl").isFile()) return model;
        deleteTree(model);
        if (!unpackedModel.renameTo(model)) throw new IllegalStateException("음성 모델을 설치하지 못했습니다.");
        return model;
    }

    private static void deleteTree(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) for (File child : children) deleteTree(child);
        }
        file.delete();
    }

    private List<CaptionOverlay.Cue> recognizeCut(java.io.RandomAccessFile audio, Model model, Cut cut) throws Exception {
        List<CaptionOverlay.Cue> cues = new ArrayList<>();
        // 16 kHz mono PCM16, two bytes per sample.
        audio.seek(cut.startSeconds * 32000L);
        long remaining = cut.durationSeconds * 32000L;
        try (Recognizer recognizer = new Recognizer(model, 16_000f)) {
            recognizer.setWords(true);
            byte[] buffer = new byte[8000];
            while (remaining > 0) {
                int n = audio.read(buffer, 0, (int) Math.min(remaining, buffer.length));
                if (n < 0) break;
                if (recognizer.acceptWaveForm(buffer, n)) appendCaptions(cues, recognizer.getResult(), cut.durationSeconds);
                remaining -= n;
            }
            appendCaptions(cues, recognizer.getFinalResult(), cut.durationSeconds);
        }
        return cues;
    }

    private static void appendCaptions(List<CaptionOverlay.Cue> cues, String json, int duration) throws Exception {
        JSONArray words = new JSONObject(json).optJSONArray("result");
        if (words == null) return;
        StringBuilder phrase = new StringBuilder();
        double start = 0, end = 0;
        for (int i = 0; i < words.length(); i++) {
            JSONObject word = words.getJSONObject(i);
            String text = word.optString("word", "").trim();
            double from = Math.max(0, word.optDouble("start", -1)), to = Math.min(duration, word.optDouble("end", -1));
            if (text.isEmpty() || to <= from) continue;
            if (phrase.length() > 0 && (phrase.length() + text.length() > 32 || to - start > 3.8 || from - end > 0.55)) {
                cues.add(new CaptionOverlay.Cue(start, end, phrase.toString()));
                phrase.setLength(0);
            }
            if (phrase.length() == 0) start = from;
            else phrase.append(' ');
            phrase.append(text);
            end = to;
        }
        if (phrase.length() > 0) cues.add(new CaptionOverlay.Cue(start, end, phrase.toString()));
    }

    private Uri publishSubtitle(List<CaptionOverlay.Cue> cues, String videoName, String language) throws Exception {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Downloads.DISPLAY_NAME, makeSubtitleFilename(videoName, language));
        values.put(MediaStore.Downloads.MIME_TYPE, "application/x-subrip");
        values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/BinCut/Subtitles");
        values.put(MediaStore.Downloads.IS_PENDING, 1);
        Uri collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
        Uri result = getContentResolver().insert(collection, values);
        if (result == null) throw new IllegalStateException("자막 저장 위치를 만들지 못했습니다.");
        boolean success = false;
        try (OutputStream out = getContentResolver().openOutputStream(result, "w")) {
            if (out == null) throw new IllegalStateException("자막 파일을 쓸 수 없습니다.");
            int number = 0;
            for (CaptionOverlay.Cue cue : cues) {
                String entry = (++number) + "\n" + srtTimestamp(cue.startSeconds) + " --> "
                        + srtTimestamp(cue.endSeconds) + "\n" + cue.text + "\n\n";
                out.write(entry.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            out.flush();
            values.clear();
            values.put(MediaStore.Downloads.IS_PENDING, 0);
            getContentResolver().update(result, values, null, null);
            success = true;
            return result;
        } finally {
            if (!success) getContentResolver().delete(result, null, null);
        }
    }

    private String makeSubtitleFilename(String videoName, String language) {
        int extension = videoName.lastIndexOf('.');
        String base = extension > 0 ? videoName.substring(0, extension) : videoName;
        return base + "_" + language + ".srt";
    }

    private static String srtTimestamp(double seconds) {
        long millis = Math.max(0, Math.round(seconds * 1000.0));
        long hours = millis / 3_600_000;
        long minutes = (millis / 60_000) % 60;
        long wholeSeconds = (millis / 1000) % 60;
        long fraction = millis % 1000;
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, wholeSeconds, fraction);
    }

    private void finishWithError(String message) {
        cleanupSpeechPcm();
        isRunning = false;
        if (Build.VERSION.SDK_INT >= 33) updateSystemBack();
        editButton.setEnabled(true);
        progressBar.setVisibility(View.GONE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        String failedStage = processingStage;
        String summary = "단계: " + failedStage + "\n\n" + message;
        lastErrorDetails = "BinCut 오류 기록\n" +
                "시간: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date()) + "\n" +
                "기기: " + Build.MANUFACTURER + " " + Build.MODEL + "\n" +
                "Android API: " + Build.VERSION.SDK_INT + "\n" +
                summary;
        ProcessingService.finish(this, "편집 실패 · " + failedStage);
        processingStage = "오류";
        statusView.setText("편집이 중단되었습니다. 설정과 저장 공간을 확인해 주세요.");
        outputSummaryView.setText(exportedVideos.isEmpty() ? "아직 저장된 영상이 없습니다." : "완료된 숏폼 " + exportedVideos.size() + "편은 갤러리에 저장되어 있습니다.");
        shareButton.setEnabled(!exportedVideos.isEmpty());
        shareSubtitlesButton.setEnabled(!exportedSubtitles.isEmpty());
        if (!activityDestroyed && !isFinishing()) {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("편집 실패 · " + failedStage)
                    .setMessage(summary)
                    .setNegativeButton("로그 저장", (dialog, which) -> saveErrorLog())
                    .setNeutralButton("오류 복사", (dialog, which) -> copyErrorLog())
                    .setPositiveButton("확인", null)
                    .show();
        } else {
            saveErrorLog();
        }
        if (isFinishing() || activityDestroyed) worker.shutdown();
    }

    private void copyErrorLog() {
        ClipboardManager clipboard = getSystemService(ClipboardManager.class);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("BinCut 오류 로그", lastErrorDetails));
            Toast.makeText(this, "오류 정보와 실패 단계를 복사했습니다.", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveErrorLog() {
        ContentValues values = new ContentValues();
        String filename = "BinCut_오류_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.KOREA).format(new Date()) + ".txt";
        values.put(MediaStore.Downloads.DISPLAY_NAME, filename);
        values.put(MediaStore.Downloads.MIME_TYPE, "text/plain");
        values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/BinCut/Logs");
        values.put(MediaStore.Downloads.IS_PENDING, 1);
        Uri uri = getContentResolver().insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values);
        if (uri == null) {
            Toast.makeText(this, "오류 로그 파일을 만들지 못했습니다.", Toast.LENGTH_LONG).show();
            return;
        }
        boolean saved = false;
        try (OutputStream out = getContentResolver().openOutputStream(uri, "w")) {
            if (out == null) throw new IllegalStateException("저장 위치를 열 수 없습니다.");
            out.write(lastErrorDetails.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.flush();
            values.clear();
            values.put(MediaStore.Downloads.IS_PENDING, 0);
            getContentResolver().update(uri, values, null, null);
            saved = true;
            Toast.makeText(this, "Download/BinCut/Logs에 오류 로그를 저장했습니다.", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "오류 로그 저장 실패: " + readableError(e), Toast.LENGTH_LONG).show();
        } finally {
            if (!saved) getContentResolver().delete(uri, null, null);
        }
    }

    private void shareExports() {
        if (exportedVideos.isEmpty()) return;
        Intent share = new Intent(Intent.ACTION_SEND_MULTIPLE);
        share.setType("video/mp4");
        share.putParcelableArrayListExtra(Intent.EXTRA_STREAM, new ArrayList<>(exportedVideos));
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(share, "BinCut 숏폼 공유"));
        } catch (Exception e) {
            Toast.makeText(this, "공유 앱을 찾지 못했습니다.", Toast.LENGTH_SHORT).show();
        }
    }

    private void shareSubtitles() {
        if (exportedSubtitles.isEmpty()) return;
        Intent share = new Intent(Intent.ACTION_SEND_MULTIPLE);
        share.setType("application/x-subrip");
        share.putParcelableArrayListExtra(Intent.EXTRA_STREAM, new ArrayList<>(exportedSubtitles));
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(share, "BinCut 자막 공유"));
        } catch (Exception e) {
            Toast.makeText(this, "자막을 공유할 앱을 찾지 못했습니다.", Toast.LENGTH_SHORT).show();
        }
    }

    private void recycleActiveOverlay() {
        if (activeOverlayBitmap != null && !activeOverlayBitmap.isRecycled()) activeOverlayBitmap.recycle();
        activeOverlayBitmap = null;
    }

    private void updateCount(int change) {
        clipCount = Math.max(1, Math.min(20, clipCount + change));
        countValueView.setText(String.valueOf(clipCount));
    }

    private void updateVoiceToggle() {
        if (voiceToggleLabel == null) return;
        voiceToggleLabel.setText(prioritizeVoice ? "ON" : "OFF");
        voiceToggleLabel.setTextColor(prioritizeVoice ? GREEN : MUTED);
        voiceToggleLabel.setBackground(roundRect(prioritizeVoice ? Color.rgb(23, 48, 27) : Color.rgb(35, 39, 36), dp(16), 0, 0));
    }

    private Button stepButton(String text) {
        Button button = button(text, false);
        button.setTextSize(18);
        button.setPadding(0, 0, 0, 0);
        return button;
    }

    private EditText editField(String hint, String value) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(value);
        input.setHint(hint);
        input.setHintTextColor(Color.rgb(108, 119, 110));
        input.setTextColor(TEXT);
        input.setTextSize(14);
        input.setPadding(dp(14), dp(11), dp(14), dp(11));
        input.setBackground(roundRect(Color.rgb(11, 15, 12), dp(12), Color.rgb(41, 49, 43), dp(1)));
        return input;
    }

    private LinearLayout sectionHeader(String number, String title, String subtitle) {
        LinearLayout row = row();
        TextView badge = label(number, 11, GREEN, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(roundRect(Color.rgb(23, 47, 27), dp(10), 0, 0));
        row.addView(badge, new LinearLayout.LayoutParams(dp(34), dp(34)));
        LinearLayout labels = column();
        labels.setPadding(dp(11), 0, 0, 0);
        labels.addView(label(title, 16, TEXT, true), matchWrap());
        labels.addView(label(subtitle, 11, MUTED, false), matchWrap());
        row.addView(labels, matchWrap());
        return row;
    }

    private LinearLayout card() {
        LinearLayout card = column();
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.setBackground(roundRect(SURFACE, dp(20), Color.rgb(34, 43, 36), dp(1)));
        return card;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private TextView label(String value, int sp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(sp);
        if (bold) view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        view.setIncludeFontPadding(true);
        return view;
    }

    private Button button(String value, boolean primary) {
        Button button = new Button(this);
        button.setText(value);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTypeface(button.getTypeface(), android.graphics.Typeface.BOLD);
        button.setTextColor(primary ? Color.rgb(7, 15, 8) : TEXT);
        button.setPadding(dp(16), dp(9), dp(16), dp(9));
        button.setBackground(roundRect(primary ? GREEN : SURFACE_RAISED, dp(14), primary ? GREEN : Color.rgb(49, 58, 51), dp(1)));
        return button;
    }

    private android.graphics.drawable.GradientDrawable roundRect(int color, float radius, int stroke, int strokeWidth) {
        android.graphics.drawable.GradientDrawable drawable = new android.graphics.drawable.GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        if (strokeWidth > 0) drawable.setStroke(strokeWidth, stroke);
        return drawable;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    private LinearLayout.LayoutParams wrapWrap() {
        return new LinearLayout.LayoutParams(-2, -2);
    }

    private View space(int height) {
        View view = new View(this);
        view.setLayoutParams(new LinearLayout.LayoutParams(1, dp(height)));
        return view;
    }

    private View spaceH(int width) {
        View view = new View(this);
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(width), 1));
        return view;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private float dpFloat(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    private String displayName(Uri uri) {
        String name = "";
        try (android.database.Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (index >= 0) name = cursor.getString(index);
            }
        } catch (Exception ignored) { }
        return name.isEmpty() ? "선택한 영상" : name;
    }

    private static String safeText(String value, String fallback) {
        String text = value == null ? "" : value.trim();
        return text.isEmpty() ? fallback : text;
    }

    private static String formatDuration(int seconds) {
        return String.format(Locale.KOREA, "%02d:%02d:%02d", seconds / 3600, (seconds / 60) % 60, seconds % 60);
    }

    private static String readableError(Throwable error) {
        if (error == null || error.getMessage() == null || error.getMessage().trim().isEmpty()) return "알 수 없는 오류가 발생했습니다.";
        String message = error.getMessage();
        return message.length() > 600 ? message.substring(0, 600) : message;
    }

    private static void drawTextFitted(Canvas canvas, String value, float x, float baseline, float size, int color, boolean bold) {
        drawTextFitted(canvas, value, x, baseline, size, color, bold, Paint.Align.LEFT);
    }

    private static void drawTextFitted(Canvas canvas, String value, float x, float baseline, float size, int color, boolean bold, Paint.Align align) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setColor(color);
        paint.setTextSize(size);
        paint.setTextAlign(align);
        if (bold) paint.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        float maxWidth = align == Paint.Align.RIGHT ? x - 76 : 900;
        while (paint.measureText(value) > maxWidth && paint.getTextSize() > 18) paint.setTextSize(paint.getTextSize() - 1);
        canvas.drawText(value, x, baseline, paint);
    }

    private static final class AudioAnalysis {
        final List<Double> loudness;
        final List<Double> voiceActivity;

        AudioAnalysis(List<Double> loudness, List<Double> voiceActivity) {
            this.loudness = loudness;
            this.voiceActivity = voiceActivity;
        }

        static AudioAnalysis empty(int durationSeconds) {
            List<Double> loudness = new ArrayList<>();
            List<Double> voice = new ArrayList<>();
            for (int i = 0; i < Math.max(1, durationSeconds); i++) {
                loudness.add(0.0);
                voice.add(0.0);
            }
            return new AudioAnalysis(loudness, voice);
        }
    }

    /** Estimates speech-like activity from a filtered human voice frequency band. */
    private static final class PcmAccumulator {
        private final double[] squareSums;
        private final long[] sampleCounts;
        private final double[] voiceSums;
        private final int[] voiceFrameCounts;
        private int sampleRate = 44100;
        private int frameLength = 882;
        private double highPassAlpha;
        private double lowPassAlpha;
        private double previousInput;
        private double previousHighPass;
        private double previousLowPass;
        private double frameEnergy;
        private double frameBandEnergy;
        private double previousBand;
        private int frameZeroCrossings;
        private int frameSamples;
        private int frameSecond;
        private int pendingChannels;
        private double pendingChannelSum;
        private final OutputStream speechOut;
        private long nextSpeechSample;

        PcmAccumulator(int bucketCount, File speechPcm) throws java.io.IOException {
            squareSums = new double[bucketCount];
            sampleCounts = new long[bucketCount];
            voiceSums = new double[bucketCount];
            voiceFrameCounts = new int[bucketCount];
            speechOut = speechPcm == null ? null : new java.io.BufferedOutputStream(new FileOutputStream(speechPcm), 65536);
            setSampleRate(sampleRate);
        }

        void add(ByteBuffer source, MediaCodec.BufferInfo info, int encoding, int rate, int channels) throws java.io.IOException {
            if (rate > 0 && rate != sampleRate) setSampleRate(rate);
            int safeChannels = Math.max(1, channels);
            ByteBuffer data = source.duplicate().order(ByteOrder.LITTLE_ENDIAN);
            int start = Math.max(0, info.offset);
            int end = Math.min(data.capacity(), info.offset + info.size);
            if (end <= start) return;
            data.position(start);
            data.limit(end);
            long startUs = Math.max(0, info.presentationTimeUs);
            long frameNumber = 0;
            long sampleLimit = squareSums.length * 16_000L;
            if (speechOut != null) {
                // Keep gaps (including a delayed audio track) aligned with video timestamps.
                long firstSample = Math.min(sampleLimit, Math.round(startUs * 0.016));
                while (nextSpeechSample < firstSample) {
                    speechOut.write(0);
                    speechOut.write(0);
                    nextSpeechSample++;
                }
            }
            while (data.hasRemaining()) {
                double value;
                if (encoding == AudioFormat.ENCODING_PCM_FLOAT && data.remaining() >= 4) {
                    value = data.getFloat();
                } else if (encoding == AudioFormat.ENCODING_PCM_8BIT && data.remaining() >= 1) {
                    value = ((data.get() & 0xff) - 128) / 128.0;
                } else if (data.remaining() >= 2) {
                    value = data.getShort() / 32768.0;
                } else {
                    break;
                }
                pendingChannelSum += value;
                pendingChannels++;
                if (pendingChannels >= safeChannels) {
                    double mono = pendingChannelSum / pendingChannels;
                    pendingChannelSum = 0.0;
                    pendingChannels = 0;
                    double sampleTime = startUs / 1_000_000.0 + (double) frameNumber / sampleRate;
                    if (speechOut != null) {
                        long endSample = Math.min(sampleLimit, Math.round((sampleTime + 1.0 / sampleRate) * 16_000));
                        while (nextSpeechSample < endSample) {
                            int pcm = (int) Math.round(Math.max(-1.0, Math.min(1.0, mono)) * 32767.0);
                            speechOut.write(pcm & 0xff);
                            speechOut.write((pcm >>> 8) & 0xff);
                            nextSpeechSample++;
                        }
                    }
                    processSample(mono, (int) sampleTime);
                    frameNumber++;
                }
            }
        }

        private void processSample(double sample, int second) {
            if (second >= 0 && second < squareSums.length) {
                squareSums[second] += sample * sample;
                sampleCounts[second]++;
            }
            if (frameSamples == 0) frameSecond = second;

            double highPass = highPassAlpha * (previousHighPass + sample - previousInput);
            previousInput = sample;
            previousHighPass = highPass;
            double band = previousLowPass + lowPassAlpha * (highPass - previousLowPass);
            previousLowPass = band;
            if (frameSamples > 0 && ((band >= 0) != (previousBand >= 0))) frameZeroCrossings++;
            previousBand = band;

            frameEnergy += sample * sample;
            frameBandEnergy += band * band;
            frameSamples++;
            if (frameSamples >= frameLength) finishFrame();
        }

        void finishFrame() {
            if (frameSamples == 0) return;
            double rms = Math.sqrt(frameEnergy / frameSamples);
            double bandRatio = frameBandEnergy / (frameEnergy + 1e-12);
            double zeroCrossingRate = (double) frameZeroCrossings / Math.max(1, frameSamples - 1);
            double energyFactor = clamp01((rms - 0.006) / 0.045);
            double lowerCrossingFactor = clamp01((zeroCrossingRate - 0.005) / 0.05);
            double upperCrossingFactor = clamp01((0.48 - zeroCrossingRate) / 0.24);
            double voiceBandFactor = clamp01((bandRatio - 0.05) / 0.70);
            double speechLikelihood = energyFactor * lowerCrossingFactor * upperCrossingFactor * voiceBandFactor;
            if (frameSecond >= 0 && frameSecond < voiceSums.length) {
                voiceSums[frameSecond] += speechLikelihood;
                voiceFrameCounts[frameSecond]++;
            }
            frameEnergy = 0.0;
            frameBandEnergy = 0.0;
            frameZeroCrossings = 0;
            frameSamples = 0;
        }

        AudioAnalysis toAnalysis(int durationSeconds) {
            int outputSeconds = Math.max(1, durationSeconds);
            List<Double> loudness = new ArrayList<>(outputSeconds);
            List<Double> speech = new ArrayList<>(outputSeconds);
            for (int i = 0; i < outputSeconds; i++) {
                double rms = sampleCounts[i] == 0 ? 0.0 : Math.sqrt(squareSums[i] / sampleCounts[i]);
                double activity = voiceFrameCounts[i] == 0 ? 0.0 : voiceSums[i] / voiceFrameCounts[i];
                loudness.add(rms);
                speech.add(activity);
            }
            return new AudioAnalysis(loudness, speech);
        }

        void close() throws java.io.IOException {
            if (speechOut != null) speechOut.close();
        }

        private void setSampleRate(int rate) {
            sampleRate = Math.max(8000, rate);
            frameLength = Math.max(1, sampleRate / 50);
            double dt = 1.0 / sampleRate;
            double highPassRc = 1.0 / (2.0 * Math.PI * 110.0);
            highPassAlpha = highPassRc / (highPassRc + dt);
            double lowPassRc = 1.0 / (2.0 * Math.PI * 3600.0);
            lowPassAlpha = dt / (lowPassRc + dt);
        }

        private static double clamp01(double value) {
            return Math.max(0.0, Math.min(1.0, value));
        }
    }

    @Override
    protected void onDestroy() {
        activityDestroyed = true;
        recycleActiveOverlay();
        if (!isRunning) {
            worker.shutdown();
            ProcessingService.stop(this);
        }
        super.onDestroy();
    }

    private static final class Cut {
        final int startSeconds;
        final int durationSeconds;
        final double score;
        Cut(int startSeconds, int durationSeconds, double score) {
            this.startSeconds = startSeconds;
            this.durationSeconds = durationSeconds;
            this.score = score;
        }
    }

    private final class VideoGridAdapter extends BaseAdapter {
        private final List<VideoItem> items;
        private final boolean editedOnly;

        VideoGridAdapter(List<VideoItem> items, boolean editedOnly) {
            this.items = items;
            this.editedOnly = editedOnly;
        }

        void setItems(List<VideoItem> updated) {
            items.clear();
            items.addAll(updated);
            notifyDataSetChanged();
        }

        VideoItem itemAt(int position) { return items.get(position); }
        @Override public int getCount() { return items.size(); }
        @Override public VideoItem getItem(int position) { return items.get(position); }
        @Override public long getItemId(int position) { return items.get(position).id; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            return createLibraryCell(items.get(position), editedOnly);
        }
    }

    private static final class VideoItem {
        final long id;
        final Uri uri;
        final String name;
        final int durationSeconds;
        final long sizeBytes;

        VideoItem(long id, Uri uri, String name, int durationSeconds, long sizeBytes) {
            this.id = id;
            this.uri = uri;
            this.name = name;
            this.durationSeconds = durationSeconds;
            this.sizeBytes = sizeBytes;
        }
    }

    private static final class FeedItem {
        final Uri uri;
        final String title;
        final String caption;
        final boolean isVideo;

        FeedItem(Uri uri, String title, String caption, boolean isVideo) {
            this.uri = uri;
            this.title = title;
            this.caption = caption;
            this.isVideo = isVideo;
        }
    }

    private static final class CutReviewChoice {
        Cut cut;
        final CheckBox checkbox;
        final TextView timing;

        CutReviewChoice(Cut cut, CheckBox checkbox, TextView timing) {
            this.cut = cut;
            this.checkbox = checkbox;
            this.timing = timing;
        }
    }



    // BinCut UI 2026-12-10. MainActivity 내부에 넣는 화면 및 수명 주기 코드.
    private BinCutUI studio;

    private void buildScreen() {
        studio = new BinCutUI();
        studio.mount();
    }

    private void showTab(int tab) { studio.show(tab); }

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

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (studio != null) studio.save(state);
    }

    @Override protected void onRestoreInstanceState(Bundle state) {
        super.onRestoreInstanceState(state);
        if (studio != null) studio.restore(state);
    }

    private final class BinCutUI {
        private static final int BG = 0xff101214, PANEL = 0xff1c1f23, RAISED = 0xff292d32;
        private static final int INK = 0xfff7f8fa, SUB = 0xffb6bec6, LIME = 0xffa6f432;
        private static final int LINE = 0xff30353a, SHADE = 0xff18210f;
        private static final int F = -1, W = -2;
        private final MainActivity a = MainActivity.this;
        private final SharedPreferences prefs = getSharedPreferences("bincut_ui_2", MODE_PRIVATE);
        private final String[] tabs = {"홈", "갤러리", "편집", "작품", "더보기"};
        private final String[] icons = {"home", "gallery", "edit", "play", "more"};
        private final LinearLayout[] navCells = new LinearLayout[5];
        private final TextView[] navLabels = new TextView[5];
        private final Mark[] navIcons = new Mark[5];
        private LinearLayout bottom, languageBox, resultArea, sourceStrip;
        private View editor;
        private boolean welcome, loaded, requestInFlight, leftForSettings;
        private int epoch;
        private String access;
        private final int pad = dp(20);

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
            t.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_HIGH_QUALITY);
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
            TextView h=type(title,15,SUB,true); h.setAccessibilityHeading(true);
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
                checkSelfPermission("android.permission.READ_MEDIA_VIDEO") != PackageManager.PERMISSION_GRANTED) return "선택한 동영상";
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
                    checkSelfPermission("android.permission.READ_MEDIA_VIDEO") != PackageManager.PERMISSION_GRANTED) {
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
            selectedTab=id; int token=++epoch;
            if (android.os.Build.VERSION.SDK_INT>=33) updateSystemBack();
            backBar.removeAllViews(); backBar.setVisibility(View.VISIBLE);
            backBar.setMinimumHeight(d(62)); backBar.setPadding(id==0?pad:d(4),d(4),d(10),d(4));
            if (id==0) backBar.addView(brand(),fill());
            else {
                backBar.addView(iconButton("back","뒤로가기",()->navigateBack()),lp(d(48),W));
                TextView title=type(new String[]{"","갤러리","동영상 편집","내 작품","더보기"}[id],22,INK,true);
                title.setAccessibilityHeading(true); backBar.addView(title,fill());
            }
            if (id==1 || id==3) backBar.addView(iconButton("refresh","새로고침",()->show(id)),lp(d(48),W));
            if (id==0) backBar.addView(iconButton("share","사진이나 동영상 공유",()->chooseShareMedia()),lp(d(48),W));
            bottom.setVisibility(View.VISIBLE);
            for (int i=0;i<5;i++) {
                int tint=i==id?LIME:SUB;
                navCells[i].setSelected(i==id); navLabels[i].setTextColor(tint);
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
            LinearLayout card=col(); touch(card,LIME,23,()->{
                if (isRunning) switchTab(2); else chooseVideo();
            });
            card.setPadding(pad,d(18),pad,d(19));
            LinearLayout top=line();
            top.addView(mark("film",BG),lp(d(29),d(29)));
            top.addView(new View(a),fill()); top.addView(mark("arrow",BG),lp(d(27),d(27)));
            card.addView(top,lp(F,W)); gap(card,24);
            card.addView(type(isRunning?"편집으로 돌아가기":"새 숏폼 만들기",24,BG,true),lp(F,W));
            gap(card,3); card.addView(type(isRunning?processingStage:"파일에서 동영상 선택",15,0xff34451b,false),lp(F,W));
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
            if(id==0) { top.addView(feature(),lp(F,W)); heading(top,"최근 작업"); }
            if(id==1) {
                top.addView(action("파일에서 선택",false,()->chooseVideo()),lp(F,W)); gap(top,12);
                if (!hasVideoLibraryPermission()) {
                    gap(top,22);
                    top.addView(type("갤러리 접근이 꺼져 있어요",19,INK,true),lp(F,W)); gap(top,8);
                    top.addView(type("이 기기의 동영상 목록을 보려면 접근을 허용해 주세요.",15,SUB,false),lp(F,W));
                    gap(top,16); top.addView(action("동영상 접근 설정",true,this::manageAccess),lp(F,W));
                    return scroll(top);
                }
                if(android.os.Build.VERSION.SDK_INT>=34 && checkSelfPermission("android.permission.READ_MEDIA_VIDEO") != PackageManager.PERMISSION_GRANTED) {
                    top.addView(menu("gallery","선택한 동영상만 표시","변경",this::manageAccess),lp(F,W));
                }
            }
            if(id==3 && !exportedSubtitles.isEmpty()) {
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
                    .setItems(m.video?new String[]{"공유","다시 편집"}:new String[]{"공유"},(dialog,which)->{
                        if(which==0) shareSingleMedia(m.uri,m.video?"영상 공유":"사진 공유");
                        else openEditorWithVideo(m.uri,m.name);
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
            new android.app.AlertDialog.Builder(a).setTitle("저장 위치")
                .setItems(new String[]{"영상   Movies/BinCut","자막   Download/BinCut/Subtitles"},(dlg,i)->{
                    android.net.Uri path=android.provider.DocumentsContract.buildDocumentUri(
                        "com.android.externalstorage.documents","primary:"+(i==0?"Movies/BinCut":"Download/BinCut/Subtitles"));
                    if(!launch(new android.content.Intent(android.content.Intent.ACTION_VIEW)
                       .setDataAndType(path,android.provider.DocumentsContract.Document.MIME_TYPE_DIR)))
                        hint("파일 앱에서 "+(i==0?"Movies/BinCut":"Download/BinCut/Subtitles")+" 폴더를 열어 주세요.");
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
        private void toggle(LinearLayout host,String name,boolean initial,android.widget.CompoundButton.OnCheckedChangeListener change) {
            android.widget.Switch sw=new android.widget.Switch(a); sw.setText(name); sw.setTextColor(INK);
            sw.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP,16); sw.setSwitchPadding(d(12));
            sw.setMinHeight(d(58)); sw.setPadding(0,d(8),0,d(8)); sw.setChecked(initial);
            int[][] states=new int[][]{{android.R.attr.state_checked},{}};
            sw.setThumbTintList(new android.content.res.ColorStateList(states,new int[]{LIME,0xffced1d7}));
            sw.setTrackTintList(new android.content.res.ColorStateList(states,new int[]{0xff577431,0xff525961}));
            sw.setOnCheckedChangeListener(change); host.addView(sw,lp(F,W));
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
        private View editorPage() {
            LinearLayout shell=col(); page=col(); page.setPadding(pad,d(8),pad,d(18));
            ScrollView body=scroll(page); shell.addView(body,grow());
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
            gap(page,12);
            page.addView(action("롱폼 정리  ·  정지 구간 찾기",false,MainActivity.this::longOptions),lp(F,W));
            heading(page,"숏폼 설정");
            LinearLayout basic=group(page);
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
            gap(page,12);
            LinearLayout captions=group(page); languageBox=col();
            toggle(captions,"자동 자막",createSubtitles,(v,on)->{
                createSubtitles=on; languageBox.setVisibility(on?View.VISIBLE:View.GONE);
            });
            captions.addView(languageBox,lp(F,W)); rule(languageBox);
            speechLanguageView=setting(languageBox,"음성 언어",speechLanguageName(speechLanguage)+"  ▾",()->showSpeechLanguagePicker());
            targetLanguageView=setting(languageBox,"자막 언어",targetLanguageName(targetLanguage)+"  ▾",()->showTargetLanguagePicker());
            TextView note=type("영상에 자막을 입히고 SRT도 저장해요. 처음에는 음성 모델을 내려받아요.",14,SUB,false);
            note.setPadding(0,0,0,d(12)); languageBox.addView(note,lp(F,W));
            languageBox.setVisibility(createSubtitles?View.VISIBLE:View.GONE);
            LinearLayout style=fold(page,"제목·배지·크레딧");
            heading(style,"숏폼 제목"); titleInput=field("BinCut 하이라이트","숏폼 제목"); style.addView(titleInput,lp(F,W));
            topicBadgeView=setting(style,"상단 배지",topicBadgeSummary(),()->showTopicBadgePicker());
            rule(style); heading(style,"크레딧");
            watermarkInput=field(prefs.getString("credit","@BinCut"),"크레딧"); style.addView(watermarkInput,lp(F,W));
            watermarkPositionView=setting(style,"표시 위치",watermarkPosition+"  ▾",()->showWatermarkPositionPicker());
            LinearLayout filters=fold(page,"장면 추천 기준");
            toggle(filters,"소리가 큰 장면 우선",prioritizeSound,(v,on)->prioritizeSound=on);
            rule(filters); toggle(filters,"말소리 우선",prioritizeVoice,(v,on)->prioritizeVoice=on);
            resultArea=col(); page.addView(resultArea,lp(F,W)); heading(resultArea,"편집 결과");
            outputSummaryView=type("",14,SUB,false); resultArea.addView(outputSummaryView,lp(F,W));
            gap(resultArea,10); shareButton=action("영상 공유",false,()->shareExports());
            resultArea.addView(shareButton,lp(F,W)); gap(resultArea,6);
            shareSubtitlesButton=action("자막 파일 공유",false,()->shareSubtitles());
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
            updateSourceCard(); syncEditor(); return shell;
        }
        private void syncEditor() {
            boolean chosen=sourceUri!=null;
            sourceStrip.setVisibility(chosen?View.VISIBLE:View.GONE);
            editButton.setText(!chosen?"영상 선택":isRunning?"편집 중…":"스토리 구간 선택");
            boolean ready=!isRunning && (!chosen || sourceDurationSeconds>=10);
            editButton.setEnabled(ready); editButton.setAlpha(ready?1f:0.55f);
            String status=statusView.getText().toString();
            boolean quiet=status.isEmpty() || status.startsWith("영상이 준비되었습니다");
            statusView.setVisibility(quiet?View.GONE:View.VISIBLE);
            boolean finished=!isRunning && !exportedVideos.isEmpty();
            resultArea.setVisibility(finished?View.VISIBLE:View.GONE);
            shareSubtitlesButton.setVisibility(exportedSubtitles.isEmpty()?View.GONE:View.VISIBLE);
        }
        private void save(Bundle state) {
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
}
