package com.best.deskclock.ringtone;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.notification.NotificationListenerService;

public final class SpotifyAlarmPlayer {
    public static final class SessionAccess extends NotificationListenerService {}
    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AudioManager audio;
    private final String target;
    private final boolean shuffle;
    private final Runnable fallback;
    private long deadline, launchedAt;
    private int originalVolume = -1;
    private boolean originalMuted, active, confirmed, intermediate, launched;
    private int misses;
    public SpotifyAlarmPlayer(Context context, Uri config, Runnable fallback) {
        this.context = context;
        this.audio = context.getSystemService(AudioManager.class);
        this.target = "spotify:playlist:" + config.getLastPathSegment();
        this.shuffle = SpotifySound.shuffle(config);
        this.fallback = fallback;
    }
    private MediaController controller() {
        try {
            for (MediaController c : context.getSystemService(MediaSessionManager.class)
                    .getActiveSessions(new ComponentName(context, SessionAccess.class))) {
                if ("com.spotify.music".equals(c.getPackageName())) return c;
            }
        } catch (RuntimeException ignored) {}
        return null;
    }
    private String contextUri(MediaController c) {
        MediaMetadata m = c == null ? null : c.getMetadata();
        return m == null ? null : m.getString("com.spotify.music.extra.CONTEXT_URI");
    }
    private boolean playing(MediaController c) {
        PlaybackState s = c == null ? null : c.getPlaybackState();
        return s != null && s.getState() == PlaybackState.STATE_PLAYING;
    }
    private boolean configure(MediaController c) {
        if (c == null || c.getPlaybackState() == null) return false;
        String action = shuffle ? "TURN_SHUFFLE_ON" : "TURN_SHUFFLE_OFF";
        String opposite = shuffle ? "TURN_SHUFFLE_OFF" : "TURN_SHUFFLE_ON";
        for (PlaybackState.CustomAction a : c.getPlaybackState().getCustomActions()) {
            if (action.equals(a.getAction())) {
                c.getTransportControls().sendCustomAction(action, null);
                return false;
            }
            if (opposite.equals(a.getAction())) return true;
        }
        return false;
    }
    private void launch(String uri) {
        context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(uri))
            .setPackage("com.spotify.music").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        launched = true;
        launchedAt = SystemClock.elapsedRealtime();
    }
    public void start() {
        active = true;
        deadline = SystemClock.elapsedRealtime() + 30000;
        try {
            if (!androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.getPackageName())) {
                fail(); return;
            }
            originalVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
            originalMuted = audio.isStreamMute(AudioManager.STREAM_MUSIC);
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0);
            MediaController c = controller();
            String current = contextUri(c);
            intermediate = current == null || target.equals(current);
            if (intermediate) launch("spotify:track:4uLU6hMCjMI75M1A2tKUQC");
            else if (configure(c)) launch(target + ":play");
            else { intermediate = true; launch("spotify:track:4uLU6hMCjMI75M1A2tKUQC"); }
            handler.postDelayed(poll, 500);
        } catch (RuntimeException e) { fail(); }
    }
    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (!active) return;
            try {
                long now = SystemClock.elapsedRealtime();
                MediaController c = controller();
                if (!confirmed && now >= deadline) { fail(); return; }
                if (intermediate) {
                    if (playing(c) && contextUri(c) != null && !target.equals(contextUri(c)) && now - launchedAt >= 1000 && configure(c)) {
                        intermediate = false;
                        launch(target + ":play");
                    }
                } else if (target.equals(contextUri(c)) && playing(c) && configure(c)) {
                    if (!confirmed) {
                        confirmed = true;
                        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0);
                        audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.max(1, originalVolume), 0);
                    }
                    misses = 0;
                } else if (confirmed && ++misses >= 5) { fail(); return; }
                handler.postDelayed(this, confirmed ? 2000 : 500);
            } catch (RuntimeException e) { fail(); }
        }
    };
    private void fail() {
        if (!active) return;
        stop();
        fallback.run();
    }
    public void stop() {
        active = false;
        handler.removeCallbacks(poll);
        try {
            MediaController c = controller();
            if (launched && c != null) c.getTransportControls().pause();
        } catch (RuntimeException ignored) {}
        try {
            if (originalVolume >= 0) {
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, originalVolume, 0);
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                    originalMuted ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE, 0);
                originalVolume = -1;
            }
        } catch (RuntimeException ignored) {}
    }
}
