package com.bincut.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.IBinder;

public final class ProcessingService extends Service {
    private static final String CHANNEL_ID = "bincut_processing";
    private static final int NOTIFICATION_ID = 7401;
    private static final String ACTION_START = "com.bincut.app.action.START_PROCESSING";
    private static final String ACTION_UPDATE = "com.bincut.app.action.UPDATE_PROCESSING";
    private static final String ACTION_FINISH = "com.bincut.app.action.FINISH_PROCESSING";
    private static final String ACTION_STOP = "com.bincut.app.action.STOP_PROCESSING";
    private static final String EXTRA_MESSAGE = "message";
    private static final String EXTRA_PROGRESS = "progress";

    private String message = "BinCut에서 영상을 처리하고 있습니다.";
    private int progress = -1;
    private boolean foreground;

    public static void start(android.content.Context context, String message) {
        Intent intent = new Intent(context, ProcessingService.class)
                .setAction(ACTION_START)
                .putExtra(EXTRA_MESSAGE, message);
        context.startForegroundService(intent);
    }

    public static void update(android.content.Context context, String message, int progress) {
        Intent intent = new Intent(context, ProcessingService.class)
                .setAction(ACTION_UPDATE)
                .putExtra(EXTRA_MESSAGE, message)
                .putExtra(EXTRA_PROGRESS, progress);
        try {
            context.startService(intent);
        } catch (IllegalStateException ignored) {
            // The foreground service owns the work while the Activity is backgrounded.
        }
    }

    public static void stop(android.content.Context context) {
        Intent intent = new Intent(context, ProcessingService.class).setAction(ACTION_STOP);
        try {
            context.startService(intent);
        } catch (IllegalStateException ignored) {
            context.stopService(new Intent(context, ProcessingService.class));
        }
    }

    public static void finish(android.content.Context context, String message) {
        Intent intent = new Intent(context, ProcessingService.class)
                .setAction(ACTION_FINISH)
                .putExtra(EXTRA_MESSAGE, message)
                .putExtra(EXTRA_PROGRESS, 100);
        try {
            context.startService(intent);
        } catch (IllegalStateException ignored) {
            context.stopService(new Intent(context, ProcessingService.class));
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(new NotificationChannel(
                    CHANNEL_ID, UiStrings.translate(getResources(), "BinCut 영상 처리"), NotificationManager.IMPORTANCE_LOW));
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        if (intent != null) {
            String nextMessage = intent.getStringExtra(EXTRA_MESSAGE);
            if (nextMessage != null && !nextMessage.isEmpty()) message = nextMessage;
            if (intent.hasExtra(EXTRA_PROGRESS)) progress = intent.getIntExtra(EXTRA_PROGRESS, -1);
        }
        if (ACTION_FINISH.equals(action)) {
            foreground = false;
            stopForeground(STOP_FOREGROUND_DETACH);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null && (Build.VERSION.SDK_INT < 33 ||
                    checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED)) manager.notify(NOTIFICATION_ID, buildNotification());
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                NotificationManager delayedManager = getSystemService(NotificationManager.class);
                if (delayedManager != null) delayedManager.cancel(NOTIFICATION_ID);
                stopSelf(startId);
            }, 60_000);
            return START_NOT_STICKY;
        }
        Notification notification = buildNotification();
        if (!foreground) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
            foreground = true;
        } else {
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null && (Build.VERSION.SDK_INT < 33 ||
                    checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED)) manager.notify(NOTIFICATION_ID, notification);
        }
        return START_NOT_STICKY;
    }

    @androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
    private Notification buildNotification() {
        Intent openApp = new Intent(this, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, openApp, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        builder.setSmallIcon(android.R.drawable.stat_sys_upload)
                .setContentTitle(UiStrings.translate(getResources(), "BinCut 영상 처리 중"))
                .setContentText(UiStrings.translate(getResources(), message))
                .setContentIntent(pendingIntent)
                .setOnlyAlertOnce(true)
                .setAutoCancel(progress >= 100)
                .setOngoing(progress < 100)
                .setCategory(Notification.CATEGORY_PROGRESS);
        if (progress >= 0) builder.setProgress(100, Math.max(0, Math.min(100, progress)), false);
        else builder.setProgress(0, 0, true);
        return builder.build();
    }

    @Override
    public void onTimeout(int startId, int foregroundServiceType) {
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf(startId);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
