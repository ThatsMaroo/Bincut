package com.bincut.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import androidx.media3.common.OverlaySettings;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.BitmapOverlay;
import androidx.media3.effect.StaticOverlaySettings;

import java.util.List;

/** Captions use the same clip-local times as the SRT sidecar. */
@UnstableApi
final class CaptionOverlay extends BitmapOverlay {
    static final class Cue {
        final double startSeconds, endSeconds;
        final String text;
        Cue(double startSeconds, double endSeconds, String text) {
            this.startSeconds = startSeconds;
            this.endSeconds = endSeconds;
            this.text = text;
        }
    }

    private final List<Cue> cues;
    private final StaticOverlaySettings settings = new StaticOverlaySettings.Builder()
            .setBackgroundFrameAnchor(0, -0.48f).build();
    private final Bitmap transparent = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
    private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private Cue lastCue;
    private Bitmap rendered = transparent;

    CaptionOverlay(List<Cue> cues) {
        this.cues = cues;
        paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        paint.setColor(Color.WHITE);
        paint.setTextSize(46f);
    }

    @Override public OverlaySettings getOverlaySettings(long presentationTimeUs) { return settings; }

    @Override public Bitmap getBitmap(long presentationTimeUs) {
        double time = presentationTimeUs / 1_000_000.0;
        Cue current = null;
        for (Cue cue : cues) {
            if (time < cue.startSeconds) break;
            if (time < cue.endSeconds) { current = cue; break; }
        }
        if (current != lastCue) {
            rendered = current == null ? transparent : drawCaption(current.text);
            lastCue = current;
        }
        return rendered;
    }

    private Bitmap drawCaption(String text) {
        int width = Math.max(1, Math.min(888, (int)Math.ceil(paint.measureText(text)) + 2));
        StaticLayout layout = StaticLayout.Builder.obtain(text, 0, text.length(), paint, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(true).build();
        Bitmap bitmap = Bitmap.createBitmap(width + 48, layout.getHeight() + 20, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint background = new Paint(Paint.ANTI_ALIAS_FLAG);
        background.setColor(Color.argb(200, 9, 12, 10));
        canvas.drawRoundRect(0, 0, bitmap.getWidth(), bitmap.getHeight(), 18, 18, background);
        canvas.translate(24, 10);
        layout.draw(canvas);
        return bitmap;
    }
}
