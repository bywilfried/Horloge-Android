// SPDX-License-Identifier: GPL-3.0-only
package com.best.deskclock.ringtone;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;

import com.best.deskclock.R;
import com.best.deskclock.utils.LogUtils;

/** Owns a radio player explicitly continued after dismissing an alarm. Main thread only. */
public final class StreamPlaybackService extends Service {
    private static final String CHANNEL = "continued_internet_audio";
    private static final int NOTIFICATION_ID = 47021;
    private static final String START = "com.best.deskclock.stream.START";
    private static final String STOP = "com.best.deskclock.stream.STOP";
    private static StreamAlarmPlayer pending;
    private static StreamPlaybackService owner;

    private StreamAlarmPlayer player;
    private MediaSession session;

    public static void handoff(Context context, StreamAlarmPlayer source) {
        stopPlayback();
        pending = source;
        if (!source.continueAsMedia(() -> stopIfOwner(source))) {
            if (pending == source) pending = null;
            source.stop();
            return;
        }
        try {
            Intent intent = new Intent(context, StreamPlaybackService.class).setAction(START);
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent);
            else context.startService(intent);
        } catch (RuntimeException e) {
            LogUtils.i("Internet media service could not start: " + e.getClass().getSimpleName());
            stopIfOwner(source);
        }
    }

    public static void stopPlayback() {
        StreamAlarmPlayer next = pending;
        pending = null;
        if (next != null) next.stop();
        if (owner != null) owner.finishPlayback();
    }

    private static void stopIfOwner(StreamAlarmPlayer source) {
        if (pending == source) {
            pending = null;
            source.stop();
        }
        if (owner != null && owner.player == source) owner.finishPlayback();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && STOP.equals(intent.getAction())) {
            stopPlayback();
            stopSelf();
            return START_NOT_STICKY;
        }
        // Even if a new alarm cancelled a pending handoff, satisfy the foreground-service
        // start contract before stopping; never restart playback after process death.
        if (pending != null) {
            releasePlayer();
            player = pending;
            pending = null;
        }
        owner = this;
        try {
            startForeground(NOTIFICATION_ID, buildNotification());
            if (player == null) finishPlayback();
        } catch (RuntimeException e) {
            LogUtils.i("Internet media notification failed: " + e.getClass().getSimpleName());
            finishPlayback();
        }
        return START_NOT_STICKY;
    }

    private Notification buildNotification() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                getString(R.string.stream_media_channel), NotificationManager.IMPORTANCE_LOW));
        }
        if (session == null) {
            session = new MediaSession(this, "ClockInternetAudio");
            session.setCallback(new MediaSession.Callback() {
                @Override public void onStop() { finishPlayback(); }
                @Override public void onCustomAction(String action, android.os.Bundle extras) {
                    if (STOP.equals(action)) finishPlayback();
                }
            });
            session.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, getString(R.string.stream_media_title)).build());
            session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_STOP)
                .addCustomAction(STOP, getString(R.string.stream_stop_playback), R.drawable.ic_alarm_off)
                .setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                .build());
            session.setActive(true);
        }
        PendingIntent stop = PendingIntent.getService(this, 0,
            new Intent(this, StreamPlaybackService.class).setAction(STOP),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        return builder.setSmallIcon(R.drawable.ic_tab_alarm_static)
            .setContentTitle(getString(R.string.stream_media_title))
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .addAction(new Notification.Action.Builder(R.drawable.ic_alarm_off,
                getString(R.string.stream_stop_playback), stop).build())
            .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0))
            .build();
    }

    private void releasePlayer() {
        if (player != null) {
            player.stop();
            player = null;
        }
    }

    private void finishPlayback() {
        releasePlayer();
        if (session != null) {
            session.setActive(false);
            session.release();
            session = null;
        }
        if (owner == this) owner = null;
        stopForeground(true);
        stopSelf();
    }

    @Override public void onDestroy() {
        releasePlayer();
        if (session != null) {
            session.setActive(false);
            session.release();
            session = null;
        }
        if (owner == this) owner = null;
        super.onDestroy();
    }
}
