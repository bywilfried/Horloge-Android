package com.best.deskclock.ringtone;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.util.Log;
import com.spotify.android.appremote.api.Connector;
import com.spotify.android.appremote.api.PlayerApi;
import com.spotify.android.appremote.api.SpotifyAppRemote;
import com.spotify.protocol.types.PlayerState;

public final class SpotifyAlarmPlayer {
    // Retained for compatibility with the existing manifest.
    public static final class SessionAccess extends NotificationListenerService {}
    private static final String TAG = "ClockSpotify";
    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final String target;
    private final boolean shuffle;
    private final Runnable fallback;
    private SpotifyAppRemote remote;
    private boolean active, requested, accepted, confirmed;
    private String currentContext, lastTrack, previousTrack;
    private int shuffleSkips;
    private boolean skipping;
    private long lastPosition = -1;
    private int misses;
    public SpotifyAlarmPlayer(Context context, Uri config, Runnable fallback) {
        this.context = context.getApplicationContext();
        this.target = "spotify:playlist:" + config.getLastPathSegment();
        this.shuffle = SpotifySound.shuffle(config);
        this.fallback = fallback;
    }
    private final Runnable timeout = () -> fail("Startup timeout");
    private final Runnable poll = this::pollState;
    public void start() {
        handler.post(() -> {
            active = true;
            handler.postDelayed(timeout, 30000);
            try {
                if (SpotifyRemoteSettings.clientId(context).isEmpty()) { fail("Missing Client ID"); return; }
                Log.i(TAG, "SDK connecting; target=" + target + "; shuffle=" + shuffle);
                SpotifyAppRemote.connect(context, SpotifyRemoteSettings.params(context, false), new Connector.ConnectionListener() {
                    @Override public void onConnected(SpotifyAppRemote connection) {
                        handler.post(() -> connected(connection));
                    }
                    @Override public void onFailure(Throwable error) {
                        handler.post(() -> fail("Connection: " + error));
                    }
                });
            } catch (RuntimeException e) { fail("Connection: " + e); }
        });
    }
    private void connected(SpotifyAppRemote connection) {
        if (!active) { SpotifyAppRemote.disconnect(connection); return; }
        remote = connection;
        try {
            Log.i(TAG, "SDK connected");
            PlayerApi player = remote.getPlayerApi();
            player.subscribeToPlayerContext().setEventCallback(value -> handler.post(() -> {
                if (active) { currentContext = value.uri; Log.i(TAG, "SDK context=" + currentContext); }
            }));
            player.getPlayerState().setResultCallback(state -> handler.post(() -> {
                if (!active) return;
                previousTrack = state.track == null ? null : state.track.uri;
                Log.i(TAG, "SDK previous track=" + previousTrack);
                player.setShuffle(shuffle).setResultCallback(value -> handler.post(this::play))
                    .setErrorCallback(error -> handler.post(() -> fail("Shuffle: " + error)));
            })).setErrorCallback(error -> handler.post(() -> fail("Initial state: " + error)));
        } catch (RuntimeException e) { fail("Setup: " + e); }
    }
    private void play() {
        if (!active || remote == null) return;
        try {
            requested = true;
            Log.i(TAG, "SDK play ALARM " + target);
            remote.getPlayerApi().play(target, PlayerApi.StreamType.ALARM)
                .setResultCallback(value -> handler.post(() -> {
                    if (!active) return;
                    accepted = true;
                    Log.i(TAG, "SDK play accepted");
                    pollState();
                })).setErrorCallback(error -> handler.post(() -> fail("Play: " + error)));
        } catch (RuntimeException e) { fail("Play: " + e); }
    }
    private void pollState() {
        if (!active || remote == null) return;
        try {
            remote.getPlayerApi().getPlayerState()
                .setResultCallback(state -> handler.post(() -> inspect(state)))
                .setErrorCallback(error -> handler.post(() -> fail("State: " + error)));
        } catch (RuntimeException e) { fail("State: " + e); }
    }
    private void inspect(PlayerState state) {
        if (!active) return;
        String track = state.track == null ? null : state.track.uri;
        boolean matching = target.equals(currentContext);
        boolean progressing = track != null && track.equals(lastTrack) && state.playbackPosition > lastPosition;
        Log.i(TAG, "SDK state paused=" + state.isPaused + " position=" + state.playbackPosition
            + " context=" + currentContext + " track=" + track
            + " shuffle=" + (state.playbackOptions == null ? "unknown" : state.playbackOptions.isShuffling));
        if (!confirmed && accepted && matching && !state.isPaused && progressing
                && shuffle && track.equals(previousTrack) && shuffleSkips < 2) {
            if (skipping) return;
            skipping = true;
            shuffleSkips++;
            lastTrack = null;
            lastPosition = -1;
            Log.i(TAG, "SDK same track; advancing shuffled queue, attempt=" + shuffleSkips);
            remote.getPlayerApi().skipNext().setResultCallback(value -> handler.post(() -> {
                if (!active) return;
                skipping = false;
                handler.postDelayed(poll, 750);
            })).setErrorCallback(error -> handler.post(() -> {
                if (!active) return;
                skipping = false;
                shuffleSkips = 2;
                Log.w(TAG, "SDK skip unavailable; retaining playable alarm: " + error);
                handler.postDelayed(poll, 500);
            }));
            return;
        }
        if (accepted && matching && !state.isPaused && progressing) {
            if (!confirmed) {
                confirmed = true;
                handler.removeCallbacks(timeout);
                Log.i(TAG, "SDK target playlist confirmed; previous=" + previousTrack + "; selected=" + track + "; skips=" + shuffleSkips);
            }
            misses = 0;
        } else if (confirmed && ++misses >= 5) { fail("Playback no longer confirmed"); return; }
        lastTrack = track;
        lastPosition = state.playbackPosition;
        handler.postDelayed(poll, confirmed ? 2000 : 500);
    }
    private void fail(String reason) {
        if (!active) return;
        Log.w(TAG, "SDK fallback: " + reason);
        stopInternal();
        fallback.run();
    }
    public void stop() {
        if (Looper.myLooper() == Looper.getMainLooper()) stopInternal();
        else handler.post(this::stopInternal);
    }
    private void stopInternal() {
        active = false;
        handler.removeCallbacks(timeout);
        handler.removeCallbacks(poll);
        SpotifyAppRemote connection = remote;
        remote = null;
        if (connection == null) return;
        try {
            if (requested) {
                connection.getPlayerApi().pause()
                    .setResultCallback(value -> SpotifyAppRemote.disconnect(connection))
                    .setErrorCallback(error -> SpotifyAppRemote.disconnect(connection));
                handler.postDelayed(() -> SpotifyAppRemote.disconnect(connection), 2000);
            } else SpotifyAppRemote.disconnect(connection);
        } catch (RuntimeException e) { SpotifyAppRemote.disconnect(connection); }
    }
}
