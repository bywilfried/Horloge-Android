package com.best.deskclock.ringtone;

import android.content.Context;
import android.net.Uri;
import android.media.AudioManager;
import android.media.AudioAttributes;
import android.media.AudioPlaybackConfiguration;
import android.media.AudioDeviceInfo;
import android.os.Build;
import android.os.SystemClock;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import com.best.deskclock.alarms.AlarmFallbackReport.Reason;
import com.spotify.android.appremote.api.Connector;
import com.spotify.android.appremote.api.PlayerApi;
import com.spotify.android.appremote.api.SpotifyAppRemote;
import com.spotify.protocol.types.PlayerState;
import com.spotify.protocol.types.Repeat;

public final class SpotifyAlarmPlayer {
    private static final String TAG = "ClockSpotify";
    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final String target;
    private final boolean singleTrack;
    private boolean trackSetupStarted, trackSetupComplete;
    private int originalRepeatMode = -1;
    private final boolean shuffle;
    private final boolean keepVolume;
    public interface Fallback { void onFailure(Reason reason); }
    private final Fallback fallback;
    private final boolean speakerRequired;
    private final Runnable routeCheck = new Runnable() {
        @Override public void run() {
            if (!active) return;
            if (routeConflict()) { fail(Reason.EXTERNAL_DEVICE, "Speaker required; external audio output connected"); return; }
            handler.postDelayed(this, 500);
        }
    };
    private boolean routeConflict() {
        return speakerRequired && com.best.deskclock.utils.RingtoneUtils.hasExternalAudioDeviceConnected(context, true);
    }
    private SpotifyAppRemote remote;
    private boolean active, requested, accepted, confirmed, contextDecisionStarted;
    private String currentContext, lastTrack;
    private long lastPosition = -1;
    private int misses;
    private String nowPlaying;

    public String getNowPlaying() { return active ? nowPlaying : null; }
    private final AudioManager audio;
    private final int configuredVolume, crescendoSeconds;
    private int originalAlarm = -1, originalMusic = -1, targetAlarm, targetMusic;
    private boolean originalAlarmMute, originalMusicMute;
    private long rampStart, lastHealthy, lastState;
    private boolean stateHealthy;
    private boolean stopped;
    private final Runnable watchdog = this::checkAudio;
    private int audioFailures;
    public SpotifyAlarmPlayer(Context context, Uri config, int configuredVolume, int crescendoSeconds, boolean speakerRequired, Fallback fallback) {
        this.context = context.getApplicationContext();
        this.target = SpotifySound.target(config);
        this.singleTrack = SpotifySound.isTrack(target);
        this.shuffle = SpotifySound.shuffle(config);
        this.keepVolume = SpotifySound.keepVolume(context, config);
        this.fallback = fallback;
        this.speakerRequired = speakerRequired;
        this.audio = this.context.getSystemService(AudioManager.class);
        this.configuredVolume = configuredVolume;
        this.crescendoSeconds = Math.max(0, crescendoSeconds);
    }
    private void diagnostic(String message) {
        Log.i(TAG, message);
        SpotifyDiagnostics.record(context, message);
    }
    private final Runnable timeout = () -> fail(Reason.SPOTIFY_TIMEOUT, "Startup timeout");
    private final Runnable poll = this::pollState;
    public void start() {
        handler.post(() -> {
            if (stopped) return;
            active = true;
            diagnostic("Alarm playback started; Android API " + Build.VERSION.SDK_INT);
            if (target == null) { fail(Reason.SPOTIFY_LINK, "Invalid Spotify target"); return; }
            if (routeConflict()) { fail(Reason.EXTERNAL_DEVICE, "Speaker required; external audio output connected"); return; }
            if (speakerRequired) handler.postDelayed(routeCheck, 500);
            handler.postDelayed(timeout, 30000);
            try {
                if (SpotifyRemoteSettings.clientId(context).isEmpty()) { fail(Reason.SPOTIFY_CLIENT, "Missing Client ID"); return; }
                diagnostic("SDK connecting; target=" + target + "; shuffle=" + shuffle);
                SpotifyAppRemote.connect(context, SpotifyRemoteSettings.params(context, false), new Connector.ConnectionListener() {
                    @Override public void onConnected(SpotifyAppRemote connection) {
                        handler.post(() -> connected(connection));
                    }
                    @Override public void onFailure(Throwable error) {
                        handler.post(() -> fail(Reason.SPOTIFY_CONNECTION, "Connection: " + error));
                    }
                });
            } catch (RuntimeException e) { fail(Reason.SPOTIFY_CONNECTION, "Connection: " + e); }
        });
    }
    private void connected(SpotifyAppRemote connection) {
        if (!active) { SpotifyAppRemote.disconnect(connection); return; }
        SpotifyRemoteSettings.markValidated(context, SpotifyRemoteSettings.clientId(context));
        remote = connection;
        try {
            diagnostic("SDK connected");
            PlayerApi player = remote.getPlayerApi();
            player.subscribeToPlayerContext().setEventCallback(value -> handler.post(() -> {
                if (!active) return;
                currentContext = value.uri;
                diagnostic("SDK context=" + currentContext);
                if (!contextDecisionStarted) choosePlayback();
            }));
            handler.postDelayed(() -> {
                if (active && !contextDecisionStarted) choosePlayback();
            }, 1500);

        } catch (RuntimeException e) { fail(Reason.SPOTIFY_PLAYBACK, "Setup: " + e); }
    }
    private boolean playbackDecisionMade;
    private boolean shuffleRetryNeeded;
    private boolean shuffleRetried;

    private void choosePlayback() {
        if (!active || remote == null || contextDecisionStarted) return;
        contextDecisionStarted = true;
        if (singleTrack) {
            // Shuffle is irrelevant for a single track; do not change the user's global shuffle setting.
            prepareTrackPlayback();
            return;
        }
        handler.postDelayed(() -> beginPlayback(true, "Shuffle command timeout"), 1500);
        try {
            diagnostic("SDK setShuffle=" + shuffle);
            remote.getPlayerApi().setShuffle(shuffle)
                .setResultCallback(value -> handler.post(() -> beginPlayback(false, "Shuffle accepted")))
                .setErrorCallback(error -> handler.post(() -> beginPlayback(true, "Shuffle: " + error)));
        } catch (RuntimeException error) { beginPlayback(true, "Shuffle: " + error); }
    }

    private void prepareTrackPlayback() {
        try {
            remote.getPlayerApi().getPlayerState()
                .setResultCallback(state -> handler.post(() -> {
                    if (!active || remote == null) return;
                    if (state.playbackOptions == null) { fail(Reason.SPOTIFY_PLAYBACK, "Repeat mode unavailable"); return; }
                    int repeat = state.playbackOptions.repeatMode;
                    if (repeat != Repeat.OFF && repeat != Repeat.ONE && repeat != Repeat.ALL) {
                        fail(Reason.SPOTIFY_PLAYBACK, "Unknown repeat mode"); return;
                    }
                    originalRepeatMode = repeat;
                    diagnostic("SDK saved repeat mode=" + repeat);
                    if (routeConflict()) { fail(Reason.EXTERNAL_DEVICE, "Speaker required; external audio output connected"); return; }
                    // Always issue play, even if this track is already playing.
                    play();
                }))
                .setErrorCallback(error -> handler.post(() -> fail(Reason.SPOTIFY_PLAYBACK, "Track setup: " + error)));
        } catch (RuntimeException error) { fail(Reason.SPOTIFY_PLAYBACK, "Track setup: " + error); }
    }

    /** Seek only after the SDK reports the requested track, then enable repeat-one. */
    private void configureTrack() {
        if (!active || remote == null || trackSetupStarted) return;
        trackSetupStarted = true;
        try {
            PlayerApi player = remote.getPlayerApi();
            player.seekTo(0L)
                .setResultCallback(value -> handler.post(() -> {
                    if (!active || remote == null) return;
                    try {
                        player.setRepeat(Repeat.ONE)
                            .setResultCallback(result -> handler.post(() -> {
                                if (!active) return;
                                trackSetupComplete = true;
                                lastTrack = null;
                                lastPosition = -1;
                                diagnostic("SDK track restarted; repeat-one accepted");
                                pollState();
                            }))
                            .setErrorCallback(error -> handler.post(() -> fail(Reason.SPOTIFY_PLAYBACK, "Repeat track: " + error)));
                    } catch (RuntimeException error) { fail(Reason.SPOTIFY_PLAYBACK, "Repeat track: " + error); }
                }))
                .setErrorCallback(error -> handler.post(() -> fail(Reason.SPOTIFY_PLAYBACK, "Restart track: " + error)));
        } catch (RuntimeException error) { fail(Reason.SPOTIFY_PLAYBACK, "Restart track: " + error); }
    }

    private void beginPlayback(boolean retry, String message) {
        if (!active || remote == null || playbackDecisionMade) return;
        if (routeConflict()) { fail(Reason.EXTERNAL_DEVICE, "Speaker required; external audio output connected"); return; }
        playbackDecisionMade = true;
        shuffleRetryNeeded = retry;
        diagnostic(message + "; proceeding with playback");
        if (target.equals(currentContext)) advanceQueue();
        else play();
    }

    private void retryShuffle() {
        if (!active || remote == null || shuffleRetried) return;
        shuffleRetried = true;
        try {
            diagnostic("SDK retry setShuffle=" + shuffle);
            remote.getPlayerApi().setShuffle(shuffle)
                .setResultCallback(value -> handler.post(() -> diagnostic("Shuffle retry accepted")))
                .setErrorCallback(error -> handler.post(() -> diagnostic("Shuffle retry failed; keeping playback: " + error)));
        } catch (RuntimeException error) {
            diagnostic("Shuffle retry failed; keeping playback: " + error);
        }
    }

    private void advanceQueue() {
        if (!active || remote == null) return;
        try {
            prepareVolume();
            requested = true;
            lastState = SystemClock.elapsedRealtime();
            handler.post(watchdog);
            diagnostic("SDK same collection; advancing queue");
            PlayerApi player = remote.getPlayerApi();
            player.skipNext().setResultCallback(value -> handler.post(() -> {
                if (!active) return;
                player.getPlayerState().setResultCallback(state -> handler.post(() -> {
                    if (!active) return;
                    if (state.isPaused) {
                        player.resume().setResultCallback(result -> handler.post(this::acceptQueue))
                            .setErrorCallback(error -> handler.post(() -> fail(Reason.SPOTIFY_PLAYBACK, "Resume: " + error)));
                    } else acceptQueue();
                })).setErrorCallback(error -> handler.post(() -> fail(Reason.SPOTIFY_PLAYBACK, "Queue state: " + error)));
            })).setErrorCallback(error -> handler.post(() -> fail(Reason.SPOTIFY_PLAYBACK, "Next: " + error)));
        } catch (RuntimeException error) { fail(Reason.SPOTIFY_PLAYBACK, "Next: " + error); }
    }

    private void acceptQueue() {
        if (!active) return;
        accepted = true;
        pollState();
    }

    private void play() {
        if (!active || remote == null) return;
        try {
            prepareVolume();
            requested = true;
            lastState = SystemClock.elapsedRealtime();
            handler.post(watchdog);
            diagnostic("SDK play ALARM " + target);
            remote.getPlayerApi().play(target, PlayerApi.StreamType.ALARM)
                .setResultCallback(value -> handler.post(() -> {
                    if (!active) return;
                    accepted = true;
                    diagnostic("SDK play accepted");
                    pollState();
                })).setErrorCallback(error -> handler.post(() -> fail(Reason.SPOTIFY_PLAYBACK, "Play: " + error)));
        } catch (RuntimeException e) { fail(Reason.SPOTIFY_PLAYBACK, "Play: " + e); }
    }
    private void pollState() {
        if (!active || remote == null) return;
        try {
            remote.getPlayerApi().getPlayerState()
                .setResultCallback(state -> handler.post(() -> inspect(state)))
                .setErrorCallback(error -> handler.post(() -> fail(Reason.SPOTIFY_PLAYBACK, "State: " + error)));
        } catch (RuntimeException e) { fail(Reason.SPOTIFY_PLAYBACK, "State: " + e); }
    }
    private void inspect(PlayerState state) {
        if (!active) return;
        lastState = SystemClock.elapsedRealtime();
        String track = state.track == null ? null : state.track.uri;
        // A single track can have a playlist/album context; confirm its actual URI instead.
        boolean matching = singleTrack ? target.equals(track) : target.equals(currentContext);
        if (singleTrack && accepted && matching && !state.isPaused && !trackSetupStarted) {
            configureTrack();
            return;
        }
        boolean progressing = track != null && track.equals(lastTrack) && state.playbackPosition > lastPosition;
        diagnostic("SDK state paused=" + state.isPaused + " position=" + state.playbackPosition
            + " context=" + currentContext + " track=" + track
            + " shuffle=" + (state.playbackOptions == null ? "unknown" : state.playbackOptions.isShuffling)
            + " repeat=" + (state.playbackOptions == null ? "unknown" : state.playbackOptions.repeatMode));
        if (accepted && matching && !state.isPaused && state.track != null) {
            String title = state.track.name;
            String artist = state.track.artist == null ? null : state.track.artist.name;
            nowPlaying = title == null ? null : artist == null || artist.isEmpty() ? title : title + "\n" + artist;
        } else {
            nowPlaying = null;
        }
        boolean repeatHealthy = !singleTrack || (trackSetupComplete && state.playbackOptions != null
            && state.playbackOptions.repeatMode == Repeat.ONE);
        stateHealthy = accepted && matching && !state.isPaused && progressing && repeatHealthy;
        if (!singleTrack && stateHealthy && !shuffleRetried && (shuffleRetryNeeded ||
                (state.playbackOptions != null && state.playbackOptions.isShuffling != shuffle))) {
            retryShuffle();
        }
        if (stateHealthy && audioHealthy()) {
            if (!confirmed) {
                confirmed = true;
                lastHealthy = SystemClock.elapsedRealtime();
                handler.removeCallbacks(timeout);
                diagnostic("SDK target confirmed; selected=" + track);
            }
            misses = 0;
            lastHealthy = SystemClock.elapsedRealtime();
        } else if (confirmed && ++misses >= 5) {
            fail(stateHealthy ? Reason.SPOTIFY_AUDIO : Reason.SPOTIFY_PLAYBACK, "Playback no longer confirmed");
            return;
        }
        lastTrack = track;
        lastPosition = state.playbackPosition;
        handler.postDelayed(poll, confirmed ? 2000 : 500);
    }

    private void prepareVolume() {
        originalAlarm = audio.getStreamVolume(AudioManager.STREAM_ALARM);
        originalMusic = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        originalAlarmMute = audio.isStreamMute(AudioManager.STREAM_ALARM);
        originalMusicMute = audio.isStreamMute(AudioManager.STREAM_MUSIC);
        int maxAlarm = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM);
        int maxMusic = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        targetAlarm = Math.max(1, Math.min(maxAlarm, configuredVolume >= 0 ? configuredVolume : originalAlarm));
        targetMusic = Math.max(1, Math.min(maxMusic, Math.round((float) targetAlarm * maxMusic / Math.max(1, maxAlarm))));
        rampStart = SystemClock.elapsedRealtime();
        applyVolume();
    }

    private void applyVolume() {
        float fraction = crescendoSeconds == 0 ? 1f : Math.min(1f,
            (SystemClock.elapsedRealtime() - rampStart) / (crescendoSeconds * 1000f));
        setAudible(AudioManager.STREAM_ALARM, Math.max(1, Math.round(targetAlarm * fraction)));
        setAudible(AudioManager.STREAM_MUSIC, Math.max(1, Math.round(targetMusic * fraction)));
    }

    private void setAudible(int stream, int volume) {
        if (audio.isStreamMute(stream)) audio.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, 0);
        if (audio.getStreamVolume(stream) != volume) audio.setStreamVolume(stream, volume, 0);
    }

    private boolean audioHealthy() {
        try {
            int alarm = audio.getStreamVolume(AudioManager.STREAM_ALARM);
            int music = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
            boolean alarmOk = alarm > 0 && !audio.isStreamMute(AudioManager.STREAM_ALARM);
            boolean musicOk = music > 0 && !audio.isStreamMute(AudioManager.STREAM_MUSIC);
            boolean playback = audio.isMusicActive();
            if (Build.VERSION.SDK_INT >= 26) {
                for (AudioPlaybackConfiguration player : audio.getActivePlaybackConfigurations()) {
                    int usage = player.getAudioAttributes().getUsage();
                    if (usage == AudioAttributes.USAGE_ALARM || usage == AudioAttributes.USAGE_MEDIA
                        || usage == AudioAttributes.USAGE_UNKNOWN) playback = true;
                }
            }
            StringBuilder outputs = new StringBuilder();
            for (AudioDeviceInfo device : audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                outputs.append(device.getType()).append(',');
            }
            diagnostic("Audio check alarm=" + alarm + " music=" + music + " alarmOk=" + alarmOk
                + " musicOk=" + musicOk + " activePlayback=" + playback + " availableOutputs=" + outputs);
            return alarmOk && musicOk && playback;
        } catch (RuntimeException error) {
            Log.w(TAG, "Audio check failed", error);
            diagnostic("Audio check failed: " + error);
            return false;
        }
    }

    private void checkAudio() {
        if (!active) return;
        try {
            applyVolume();
            boolean healthy = audioHealthy();
            if (confirmed) {
                audioFailures = healthy ? 0 : audioFailures + 1;
                long now = SystemClock.elapsedRealtime();
                if (audioFailures >= 3 || now - lastState > 5000 || now - lastHealthy > 10000) {
                    fail(Reason.SPOTIFY_AUDIO, "Audio or playback watchdog"); return;
                }
            }
            handler.postDelayed(watchdog, 1000);
        } catch (RuntimeException error) { fail(Reason.AUDIO_UNAVAILABLE, "Audio volume: " + error); }
    }

    private void restoreVolume() {
        restoreStream(AudioManager.STREAM_ALARM, originalAlarm, originalAlarmMute);
        restoreStream(AudioManager.STREAM_MUSIC, originalMusic, originalMusicMute);
        originalAlarm = originalMusic = -1;
    }

    private void restoreStream(int stream, int volume, boolean muted) {
        if (volume < 0) return;
        try {
            audio.setStreamVolume(stream, volume, 0);
            if (audio.isStreamMute(stream) != muted)
                audio.adjustStreamVolume(stream, muted ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE, 0);
        } catch (RuntimeException error) { Log.w(TAG, "Volume restoration failed", error);
            diagnostic("Volume restoration failed: " + error); }
    }

    private void fail(Reason cause, String reason) {
        if (!active) return;
        diagnostic("SDK fallback: " + reason);
        stopInternal();
        fallback.onFailure(cause);
    }
    private boolean continueAfterStop;
    public boolean canContinue() {
        return active && confirmed && (singleTrack ? target.equals(lastTrack) : target.equals(currentContext));
    }
    public void requestContinuation() { if (canContinue()) continueAfterStop = true; }

    public void stop() {
        if (Looper.myLooper() == Looper.getMainLooper()) stopInternal();
        else handler.post(this::stopInternal);
    }
    private void restoreRepeat(SpotifyAppRemote connection, Runnable complete) {
        if (!singleTrack || originalRepeatMode < 0
            || !com.best.deskclock.alarms.AlarmKlaxon.canRestoreSpotifyOptions(this)) {
            complete.run();
            return;
        }
        try {
            connection.getPlayerApi().setRepeat(originalRepeatMode)
                .setResultCallback(result -> handler.post(() -> {
                    diagnostic("SDK previous repeat mode restored"); complete.run();
                }))
                .setErrorCallback(error -> handler.post(() -> {
                    diagnostic("Repeat restoration failed: " + error); complete.run();
                }));
        } catch (RuntimeException error) {
            diagnostic("Repeat restoration failed: " + error);
            complete.run();
        }
    }

    private void stopInternal() {
        final boolean resume = continueAfterStop && canContinue();
        if (active) diagnostic("Stopping alarm; resume requested=" + resume);
        continueAfterStop = false;
        final int musicVolume = resume && keepVolume
            ? audio.getStreamVolume(AudioManager.STREAM_MUSIC) : -1;
        active = false;
        nowPlaying = null;
        stopped = true;
        handler.removeCallbacks(watchdog);
        handler.removeCallbacks(routeCheck);
        restoreVolume();
        handler.removeCallbacks(timeout);
        handler.removeCallbacks(poll);
        SpotifyAppRemote connection = remote;
        remote = null;
        if (connection == null) return;
        try {
            if (requested) {
                final boolean[] done = {false};
                Runnable disconnect = () -> {
                    if (!done[0]) { done[0] = true; SpotifyAppRemote.disconnect(connection); }
                };
                Runnable resumeOrDisconnect = () -> {
                    if (done[0]) return;
                    if (!resume || !com.best.deskclock.alarms.AlarmKlaxon.canResumeSpotify(this)) {
                        disconnect.run(); return;
                    }
                    try {
                        if (musicVolume >= 0) setAudible(AudioManager.STREAM_MUSIC, musicVolume);
                        diagnostic("SDK resume after alarm");
                        connection.getPlayerApi().resume()
                            .setResultCallback(result -> handler.post(() -> { diagnostic("SDK resume accepted"); disconnect.run(); }))
                            .setErrorCallback(error -> handler.post(() -> { diagnostic("SDK resume failed: " + error); disconnect.run(); }));
                    } catch (RuntimeException error) { disconnect.run(); }
                };
                connection.getPlayerApi().pause()
                    .setResultCallback(value -> handler.post(() -> {
                        if (!done[0]) restoreRepeat(connection, resumeOrDisconnect);
                    }))
                    .setErrorCallback(error -> handler.post(() -> {
                        if (!done[0]) restoreRepeat(connection, disconnect);
                    }));
                handler.postDelayed(disconnect, singleTrack ? 5000 : 3000);
            } else SpotifyAppRemote.disconnect(connection);
        } catch (RuntimeException e) { SpotifyAppRemote.disconnect(connection); }
    }
}
