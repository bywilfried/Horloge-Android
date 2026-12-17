/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.best.deskclock.alarms;

import android.content.Context;
import android.media.AudioManager;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.text.format.DateUtils;

import androidx.annotation.NonNull;

import com.best.deskclock.DeskClockApplication;
import com.best.deskclock.alarms.AlarmFallbackReport.Reason;
import com.best.deskclock.alarms.AlarmFallbackReport.Source;
import com.best.deskclock.R;
import com.best.deskclock.base.AppExecutors;
import com.best.deskclock.provider.AlarmInstance;
import com.best.deskclock.ringtone.AsyncRingtonePlayer;
import com.best.deskclock.ringtone.AlarmPlaybackHealth;
import com.best.deskclock.ringtone.EmergencyTonePlayer;
import com.best.deskclock.ringtone.RingtonePlayer;
import com.best.deskclock.ringtone.StreamAlarmPlayer;
import com.best.deskclock.ringtone.StreamSound;
import com.best.deskclock.ringtone.StreamPlaybackService;
import com.best.deskclock.ringtone.SpotifySound;
import com.best.deskclock.utils.DeviceUtils;
import com.best.deskclock.utils.LogUtils;
import com.best.deskclock.utils.RingtoneUtils;
import com.best.deskclock.utils.Utils;

/**
 * Manages playing alarm ringtones and vibrating the device.
 */
public final class AlarmKlaxon {

    private static AlarmKlaxon sInstance;

    private com.best.deskclock.ringtone.SpotifyAlarmPlayer mSpotify;
    private StreamAlarmPlayer mStream;
    private boolean mStarted = false;
    private PlaybackSound mPlaybackSound;
    private AlarmFallbackReport mFallbackReport;
    private long mMutedInstanceId = -1;

    /** Current source selected by the klaxon, including a change to the local fallback. */
    public record PlaybackSound(Uri uri, boolean emergency) {
        public boolean isSpotify() { return !emergency && SpotifySound.isSpotify(uri); }
        public boolean isStream() { return !emergency && StreamSound.isStream(uri); }
        public boolean isSilent() { return !emergency && RingtoneUtils.RINGTONE_SILENT.equals(uri); }
        public int iconResId() {
            if (isSpotify()) return R.drawable.ic_spotify;
            if (isStream()) return R.drawable.ic_fab_public;
            if (isSilent()) return R.drawable.ic_ringtone_silent;
            return R.drawable.ic_music_note;
        }
        public String sourceDescription(Context context) {
            if (isSpotify()) return "Spotify";
            if (isStream()) return context.getString(R.string.stream_source);
            if (isSilent()) return context.getString(R.string.silent_ringtone_title);
            if (emergency) return context.getString(R.string.alarm_emergency_sound);
            return context.getString(R.string.spotify_local_sound);
        }
    }

    public static PlaybackSound getPlaybackSound(long id, Object previewOwner, Uri configured) {
        AlarmKlaxon k = getInstance();
        if (previewOwner == null && id >= 0 && k.mMutedInstanceId == id)
            return new PlaybackSound(RingtoneUtils.RINGTONE_SILENT, false);
        if (k.mStarted && k.mPreviewOwner == previewOwner
            && (previewOwner != null || k.mPlayingInstanceId == id) && k.mPlaybackSound != null)
            return k.mPlaybackSound;
        return new PlaybackSound(configured, false);
    }
    /** The service can mute a firing alarm without dismissing its screen. */
    public static void markMuted(long id) {
        AlarmKlaxon k = getInstance();
        if (!k.mStarted && k.mPlayingInstanceId == id) k.mMutedInstanceId = id;
    }

    private static com.best.deskclock.ringtone.SpotifyAlarmPlayer pendingResume;
    public static boolean canResumeSpotify(com.best.deskclock.ringtone.SpotifyAlarmPlayer player) {
        return pendingResume == player && !getInstance().mStarted;
    }
    /** Do not let a stopped alarm modify playback options of a newer Spotify alarm. */
    public static boolean canRestoreSpotifyOptions(com.best.deskclock.ringtone.SpotifyAlarmPlayer player) {
        com.best.deskclock.ringtone.SpotifyAlarmPlayer current = getInstance().mSpotify;
        return current == null || current == player;
    }
    public static boolean canContinueSpotify(long id) {
        AlarmKlaxon k = getInstance();
        return k.mPreviewOwner == null && k.mPlayingInstanceId == id && k.mSpotify != null && k.mSpotify.canContinue();
    }
    public static void requestSpotifyContinuation(long id) {
        if (canContinueSpotify(id)) {
            pendingResume = getInstance().mSpotify;
            pendingResume.requestContinuation();
        }
    }
    public static boolean canContinueStream(long id) {
        AlarmKlaxon k = getInstance();
        return k.mStarted && k.mPreviewOwner == null && k.mPlayingInstanceId == id
            && k.mStream != null && k.mStream.canContinue();
    }

    public static void requestStreamContinuation(long id) {
        if (canContinueStream(id)) getInstance().handoffStream();
    }

    public static boolean canContinuePreviewStream(Object owner) {
        AlarmKlaxon k = getInstance();
        return owner != null && k.mStarted && k.mPreviewOwner == owner
            && k.mStream != null && k.mStream.canContinue();
    }

    public static void requestPreviewStreamContinuation(Object owner) {
        if (canContinuePreviewStream(owner)) getInstance().handoffStream();
    }

    private void handoffStream() {
        StreamAlarmPlayer source = mStream;
        mStream = null; // The media service owns the player; alarm/preview cleanup must not release it.
        StreamPlaybackService.handoff(DeskClockApplication.getAppContext(), source);
    }

    public static void continueStreamIfConfigured(AlarmInstance alarm) {
        if (alarm != null && StreamSound.afterAlarm(alarm.mRingtone) == StreamSound.CONTINUE)
            requestStreamContinuation(alarm.mId);
    }

    public static boolean canContinuePreviewSpotify(Object owner) {
        AlarmKlaxon k = getInstance();
        return owner != null && k.mPreviewOwner == owner && k.mSpotify != null && k.mSpotify.canContinue();
    }
    public static void requestPreviewSpotifyContinuation(Object owner) {
        if (canContinuePreviewSpotify(owner)) {
            pendingResume = getInstance().mSpotify;
            pendingResume.requestContinuation();
        }
    }
    private Object mPreviewOwner;
    private long mPlayingInstanceId;

    public static String getSpotifyNowPlaying(long instanceId, Object previewOwner) {
        AlarmKlaxon instance = getInstance();
        if (instance.mSpotify == null || instance.mPreviewOwner != previewOwner) return null;
        if (previewOwner == null && instance.mPlayingInstanceId != instanceId) return null;
        return instance.mSpotify.getNowPlaying();
    }

    public static AlarmFallbackReport getPreviewFallbackReport(Object owner) {
        AlarmKlaxon k = getInstance();
        return owner != null && k.mPreviewOwner == owner ? k.mFallbackReport : null;
    }

    public static boolean startPreview(Object owner, Config config, AlarmInstance alarm) {
        AlarmKlaxon instance = getInstance();
        if (instance.mStarted && instance.mPreviewOwner == null) return false;
        start(config, alarm);
        instance.mPreviewOwner = owner;
        return true;
    }

    public static void stopPreview(Object owner) {
        if (getInstance().mPreviewOwner == owner) stop();
    }
    private AsyncRingtonePlayer mAsyncRingtonePlayer;
    private RingtonePlayer mRingtonePlayer;
    private Runnable mVibrationRunnable;
    private final Handler mPlaybackHandler = new Handler(Looper.getMainLooper());
    private AlarmPlaybackHealth mLocalHealth;
    private Runnable mLocalWatchdog;
    private AsyncRingtonePlayer mEmergencyPlayer;
    private EmergencyTonePlayer mEmergencyTone;
    private long mPlaybackGeneration;
    private int mPreviousAlarmVolume = -1;
    private Boolean mPreviousAlarmMuted;

    private AlarmKlaxon() {
    }

    public record Config(
        boolean isAdvancedAudio,
        boolean isPerAlarmVolume,
        int vibrationDelay,
        boolean isPerAlarmVibrationPattern,
        @NonNull String globalVibrationPattern,
        @NonNull RingtonePlayer.Config ringtonePlayerConfig
    ) {}

    private static synchronized AlarmKlaxon getInstance() {
        if (sInstance == null) {
            sInstance = new AlarmKlaxon();
        }

        return sInstance;
    }

    public static void stop() {
        AlarmKlaxon instance = getInstance();
        Context appContext = DeskClockApplication.getAppContext();
        instance.mPreviewOwner = null;
        instance.mPlaybackSound = null;
        instance.mMutedInstanceId = -1;
        instance.mPlaybackGeneration++;
        instance.cancelLocalWatchdog();
        instance.stopEmergency();

        if (instance.mSpotify != null) {
            instance.mSpotify.stop();
            instance.mSpotify = null;
        }
        if (instance.mStream != null) {
            instance.mStream.stop();
            instance.mStream = null;
        }
        if (instance.mVibrationRunnable != null) {
            AppExecutors.getMainThread().removeCallbacks(instance.mVibrationRunnable);
            instance.mVibrationRunnable = null;
        }

        if (instance.mStarted) {
            instance.mStarted = false;

            instance.stopLocalPlayers();

            if (instance.mPreviousAlarmVolume != -1) {
                AudioManager audioManager = appContext.getSystemService(AudioManager.class);
                int currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);
                // Restore the original alarm volume only if it was changed
                try {
                    if (currentVolume != instance.mPreviousAlarmVolume) {
                        audioManager.setStreamVolume(AudioManager.STREAM_ALARM, instance.mPreviousAlarmVolume, 0);
                    }
                    if (instance.mPreviousAlarmMuted != null && audioManager.isStreamMute(AudioManager.STREAM_ALARM) != instance.mPreviousAlarmMuted) {
                        audioManager.adjustStreamVolume(AudioManager.STREAM_ALARM,
                            instance.mPreviousAlarmMuted ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE, 0);
                    }
                } catch (RuntimeException e) {
                    LogUtils.e("Alarm volume restoration failed", e);
                } finally {
                    instance.mPreviousAlarmVolume = -1;
                    instance.mPreviousAlarmMuted = null;
                }
            }

            final Vibrator vibrator = appContext.getSystemService(Vibrator.class);
            vibrator.cancel();
        }
    }

    public static AlarmFallbackReport start(@NonNull Config config, @NonNull AlarmInstance alarmInstance) {
        // An alarm takes priority over previously continued radio playback.
        StreamPlaybackService.stopPlayback();
        // Make sure we are stopped before starting
        pendingResume = null;
        stop();

        Context appContext = DeskClockApplication.getAppContext();
        AlarmKlaxon instance = getInstance();
        instance.mPlayingInstanceId = alarmInstance.mId;
        AlarmFallbackReport report = new AlarmFallbackReport();
        instance.mFallbackReport = report;
        instance.mPlaybackSound = new PlaybackSound(alarmInstance.mRingtone, false);
        instance.mStarted = true;
        final long generation = instance.mPlaybackGeneration;
        boolean isRingtoneSilent = RingtoneUtils.RINGTONE_SILENT.equals(alarmInstance.mRingtone);

        android.net.Uri sound = alarmInstance.mRingtone;
        boolean spotify = com.best.deskclock.ringtone.SpotifySound.isSpotify(sound);
        if (spotify) {
            com.best.deskclock.ringtone.SpotifyDiagnostics.record(appContext, "Spotify alarm selected; user unlocked=" + DeviceUtils.isUserUnlocked(appContext));
            android.net.Uri local = com.best.deskclock.ringtone.SpotifySound.local(sound);
            if (local == null || RingtoneUtils.RINGTONE_SILENT.equals(local)) local = RingtoneUtils.getFallbackRingtoneUri(appContext);
            if (RingtoneUtils.isRandomRingtone(local)) local = RingtoneUtils.getRandomRingtoneUri();
            else if (RingtoneUtils.isRandomCustomRingtone(local)) local = RingtoneUtils.getRandomCustomRingtoneUri();
            final android.net.Uri fallback = local == null ? RingtoneUtils.getFallbackRingtoneUri(appContext) : local;
            if (DeviceUtils.isUserUnlocked(appContext)) {
                instance.mSpotify = new com.best.deskclock.ringtone.SpotifyAlarmPlayer(appContext, sound,
                    config.isPerAlarmVolume ? alarmInstance.mAlarmVolume : -1, alarmInstance.mCrescendoDuration,
                    config.isAdvancedAudio && !config.ringtonePlayerConfig().isAutoRoutingEnabled(),
                    reason -> {
                        if (instance.mStarted && instance.mPlaybackGeneration == generation) {
                            report.add(Source.SPOTIFY, reason);
                            playLocal(config, alarmInstance, fallback);
                        }
                    });
                instance.mSpotify.start();
            } else {
                com.best.deskclock.ringtone.SpotifyDiagnostics.record(appContext, "Fallback: credential storage locked");
                report.add(Source.SPOTIFY, Reason.LOCKED);
                playLocal(config, alarmInstance, fallback);
            }
        } else if (StreamSound.isStream(sound)) {
            android.net.Uri local = StreamSound.local(sound);
            if (local == null || RingtoneUtils.RINGTONE_SILENT.equals(local)
                || StreamSound.isStream(local) || SpotifySound.isSpotify(local))
                local = RingtoneUtils.getFallbackRingtoneUri(appContext);
            if (RingtoneUtils.isRandomRingtone(local)) local = RingtoneUtils.getRandomRingtoneUri();
            else if (RingtoneUtils.isRandomCustomRingtone(local)) local = RingtoneUtils.getRandomCustomRingtoneUri();
            final android.net.Uri fallback = local == null ? RingtoneUtils.getFallbackRingtoneUri(appContext) : local;
            if (DeviceUtils.isUserUnlocked(appContext)) {
                instance.mStream = new StreamAlarmPlayer(appContext, sound, config.ringtonePlayerConfig(),
                    config.isAdvancedAudio && config.ringtonePlayerConfig().isAutoRoutingEnabled(),
                    config.isPerAlarmVolume ? alarmInstance.mAlarmVolume : -1,
                    alarmInstance.mCrescendoDuration, (source, reason) -> {
                        if (instance.mStream != source || !instance.mStarted || instance.mPlaybackGeneration != generation) return;
                        report.add(Source.STREAM, reason);
                        instance.mStream = null;
                        playStreamFallback(config, alarmInstance, fallback);
                    });
                instance.mStream.start();
            } else {
                LogUtils.i("Internet alarm: using local fallback before first unlock");
                report.add(Source.STREAM, Reason.LOCKED);
                playStreamFallback(config, alarmInstance, fallback);
            }
        } else if (!isRingtoneSilent) {
            playLocal(config, alarmInstance, sound);
        }

        if (alarmInstance.mVibrate) {
            long delayInMillis;

            if (isRingtoneSilent) {
                delayInMillis = 0;
                LogUtils.v("AlarmKlaxon: Ringtone is silent, bypassing vibration delay");
            } else {
                delayInMillis = config.vibrationDelay() * 1000L + Utils.VIBRATION_DELAY_SAFETY_MARGIN_MS;
            }

            instance.mVibrationRunnable = () -> {
                final Vibrator vibrator = appContext.getSystemService(Vibrator.class);

                String patternKey = config.isPerAlarmVibrationPattern()
                    ? alarmInstance.mVibrationPattern
                    : config.globalVibrationPattern();
                long[] pattern = Utils.getVibrationPatternForKey(patternKey);

                Utils.executeVibrations(vibrator, pattern, 0);
            };

            if (delayInMillis > 0) {
                LogUtils.v("AlarmKlaxon: vibration scheduled in " + delayInMillis + "ms");
                AppExecutors.getMainThread().postDelayed(instance.mVibrationRunnable, delayInMillis);
            } else {
                LogUtils.v("AlarmKlaxon: vibration started immediately");
                instance.mVibrationRunnable.run();
            }
        }

        return report;
    }

    private static void playStreamFallback(Config config, AlarmInstance alarmInstance, android.net.Uri local) {
        Context context = DeskClockApplication.getAppContext();
        try {
            if (DeviceUtils.isUserUnlocked(context)) {
                AudioManager audio = context.getSystemService(AudioManager.class);
                RingtonePlayer.Config routing = config.ringtonePlayerConfig();
                boolean external = config.isAdvancedAudio && routing.isAutoRoutingEnabled()
                    && RingtoneUtils.hasExternalAudioDeviceConnected(context, true)
                    && audio.getStreamVolume(AudioManager.STREAM_MUSIC) > 0
                    && !audio.isStreamMute(AudioManager.STREAM_MUSIC);
                // Do not leave an Internet alarm dependent on a muted or unavailable external route.
                RingtonePlayer.Config fallbackRouting = new RingtonePlayer.Config(external,
                    routing.shouldUseCustomMediaVolume(), routing.externalVolumePercentage());
                config = new Config(true, config.isPerAlarmVolume(), config.vibrationDelay(),
                    config.isPerAlarmVibrationPattern(), config.globalVibrationPattern(), fallbackRouting);
                AlarmKlaxon instance = getInstance();
                if (instance.mRingtonePlayer != null) instance.mRingtonePlayer.stop();
                instance.mRingtonePlayer = new RingtonePlayer(context, fallbackRouting);
            }
        } catch (RuntimeException e) {
            LogUtils.e("Could not configure stream fallback routing", e);
            AlarmKlaxon instance = getInstance();
            instance.mFallbackReport.add(Source.LOCAL, Reason.AUDIO_UNAVAILABLE);
            instance.cancelLocalWatchdog();
            instance.stopLocalPlayers();
            instance.startEmbeddedAlarm();
            return;
        }
        playLocal(config, alarmInstance, local);
    }

    private static boolean isNetworkSound(android.net.Uri sound) {
        return SpotifySound.isSpotify(sound) || StreamSound.isStream(sound);
    }

    private static void playLocal(Config config, AlarmInstance alarmInstance, android.net.Uri localUri) {
        Context appContext = DeskClockApplication.getAppContext();
        AlarmKlaxon instance = getInstance();
        instance.mPlaybackSound = new PlaybackSound(localUri != null ? localUri : RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), false);
        instance.cancelLocalWatchdog();
        AlarmFallbackReport report = instance.mFallbackReport;
        AlarmPlaybackHealth health = new AlarmPlaybackHealth(
            () -> report.add(Source.LOCAL, Reason.IN_CALL_SOUND));
        instance.mLocalHealth = health;
        try {
            // Crescendo duration always in milliseconds
            final int crescendoDuration = (int) (alarmInstance.mCrescendoDuration * DateUtils.SECOND_IN_MILLIS);
            if (DeviceUtils.isUserUnlocked(appContext) && config.isAdvancedAudio) {
                if (isNetworkSound(alarmInstance.mRingtone)) {
                    AudioManager audioManager = appContext.getSystemService(AudioManager.class);
                    if (instance.mPreviousAlarmVolume == -1) instance.mPreviousAlarmVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);
                    if (instance.mPreviousAlarmMuted == null) instance.mPreviousAlarmMuted = audioManager.isStreamMute(AudioManager.STREAM_ALARM);
                    int desired = config.isPerAlarmVolume ? alarmInstance.mAlarmVolume : instance.mPreviousAlarmVolume;
                    audioManager.setStreamVolume(AudioManager.STREAM_ALARM, Math.max(1, desired), 0);
                    if (audioManager.isStreamMute(AudioManager.STREAM_ALARM)) audioManager.adjustStreamVolume(AudioManager.STREAM_ALARM, AudioManager.ADJUST_UNMUTE, 0);
                }
                LogUtils.v("AlarmKlaxon.start() with ExoPlayer");

                instance.getRingtonePlayer(config.ringtonePlayerConfig()).play(localUri, crescendoDuration, health);
            } else {
                LogUtils.v("AlarmKlaxon.start() with MediaPlayer");

                if (config.isPerAlarmVolume || isNetworkSound(alarmInstance.mRingtone)) {
                    AudioManager audioManager = appContext.getSystemService(AudioManager.class);

                    if (instance.mPreviousAlarmVolume == -1) {
                        instance.mPreviousAlarmVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);
                    }

                    if (instance.mPreviousAlarmMuted == null)
                        instance.mPreviousAlarmMuted = audioManager.isStreamMute(AudioManager.STREAM_ALARM);
                    int currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);
                    int desiredVolume = config.isPerAlarmVolume ? alarmInstance.mAlarmVolume : currentVolume;
                    if (isNetworkSound(alarmInstance.mRingtone)) {
                        desiredVolume = Math.max(1, desiredVolume);
                        if (audioManager.isStreamMute(AudioManager.STREAM_ALARM)) audioManager.adjustStreamVolume(AudioManager.STREAM_ALARM, AudioManager.ADJUST_UNMUTE, 0);
                    }
                    if (currentVolume != desiredVolume) {
                        audioManager.setStreamVolume(AudioManager.STREAM_ALARM, desiredVolume, 0);
                    }
                }

                instance.getAsyncRingtonePlayer().playMonitored(localUri, crescendoDuration, health, false);
            }
        } catch (RuntimeException e) {
            LogUtils.e("Local alarm playback failed", e);
            health.fail();
        }
        instance.watchLocal(health, false);
    }

    private void cancelLocalWatchdog() {
        if (mLocalWatchdog != null) {
            mPlaybackHandler.removeCallbacks(mLocalWatchdog);
            mLocalWatchdog = null;
        }
        if (mLocalHealth != null) {
            mLocalHealth.cancel();
            mLocalHealth = null;
        }
    }

    private void watchLocal(AlarmPlaybackHealth health, boolean emergency) {
        mLocalWatchdog = new Runnable() {
            @Override
            public void run() {
                if (!mStarted || mLocalHealth != health) return;
                if (!emergency && mRingtonePlayer != null) mRingtonePlayer.sampleAlarmPlayback();
                if (health.hasFailed()) {
                    boolean explicitFailure = health.hasExplicitFailure();
                    mFallbackReport.add(emergency ? Source.EMBEDDED : Source.LOCAL,
                        emergency ? (explicitFailure ? Reason.EMBEDDED_ERROR : Reason.EMBEDDED_STALLED)
                            : (explicitFailure ? Reason.LOCAL_ERROR : Reason.LOCAL_STALLED));
                    cancelLocalWatchdog();
                    if (emergency) {
                        LogUtils.e("Built-in alarm audio failed; using synthesized emergency tone");
                        stopEmergency();
                        startEmergencyTone();
                    } else {
                        LogUtils.w("Local alarm audio failed or stalled; using built-in alarm sound");
                        stopLocalPlayers();
                        startEmbeddedAlarm();
                    }
                } else {
                    mPlaybackHandler.postDelayed(this, 487L);
                }
            }
        };
        mPlaybackHandler.post(mLocalWatchdog);
    }

    private void stopLocalPlayers() {
        if (mRingtonePlayer != null) {
            try {
                mRingtonePlayer.stop();
            } catch (RuntimeException e) {
                LogUtils.e("Unable to stop local ExoPlayer", e);
            }
            mRingtonePlayer = null;
        }
        if (mAsyncRingtonePlayer != null) {
            // Do not wait for a potentially blocked MediaPlayer worker before starting fallback.
            mAsyncRingtonePlayer.shutdown();
            mAsyncRingtonePlayer = null;
        }
    }

    private void ensureEmergencyVolume() {
        AudioManager audio = DeskClockApplication.getAppContext().getSystemService(AudioManager.class);
        try {
            if (mPreviousAlarmVolume == -1) mPreviousAlarmVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM);
            if (mPreviousAlarmMuted == null) mPreviousAlarmMuted = audio.isStreamMute(AudioManager.STREAM_ALARM);
            if (audio.getStreamVolume(AudioManager.STREAM_ALARM) <= 0) {
                audio.setStreamVolume(AudioManager.STREAM_ALARM,
                    Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_ALARM) / 2), 0);
            }
            if (audio.isStreamMute(AudioManager.STREAM_ALARM))
                audio.adjustStreamVolume(AudioManager.STREAM_ALARM, AudioManager.ADJUST_UNMUTE, 0);
        } catch (RuntimeException e) {
            LogUtils.e("Could not adjust emergency alarm volume", e);
        }
    }

    private void startEmbeddedAlarm() {
        mPlaybackSound = new PlaybackSound(null, true);
        ensureEmergencyVolume();
        Context context = DeskClockApplication.getAppContext();
        AlarmFallbackReport report = mFallbackReport;
        AlarmPlaybackHealth health = new AlarmPlaybackHealth(
            () -> report.add(Source.EMBEDDED, Reason.IN_CALL_SOUND));
        mLocalHealth = health;
        try {
            // Separate worker and platform decoder, even when the primary player used MediaPlayer.
            mEmergencyPlayer = new AsyncRingtonePlayer(context);
            mEmergencyPlayer.playMonitored(RingtoneUtils.getFallbackRingtoneUri(context), 0, health, true);
        } catch (RuntimeException e) {
            LogUtils.e("Could not start built-in alarm audio", e);
            health.fail();
        }
        watchLocal(health, true);
    }

    private void startEmergencyTone() {
        mPlaybackSound = new PlaybackSound(null, true);
        ensureEmergencyVolume();
        Context context = DeskClockApplication.getAppContext();
        try {
            AlarmFallbackReport report = mFallbackReport;
            mEmergencyTone = new EmergencyTonePlayer(
                RingtoneUtils.isInTelephoneCall(context.getSystemService(AudioManager.class)),
                () -> report.add(Source.TONE, Reason.TONE_ERROR));
            mEmergencyTone.start();
        } catch (RuntimeException e) {
            LogUtils.e("Could not start emergency tone generator", e);
            mFallbackReport.add(Source.TONE, Reason.TONE_ERROR);
        }
    }

    private void stopEmergency() {
        if (mEmergencyPlayer != null) {
            mEmergencyPlayer.shutdown();
            mEmergencyPlayer = null;
        }
        if (mEmergencyTone != null) {
            mEmergencyTone.stop();
            mEmergencyTone = null;
        }
    }

    public static void setAutoRoutingEnabled(boolean enabled) {
        AlarmKlaxon instance = getInstance();
        if (instance.mRingtonePlayer != null) {
            instance.mRingtonePlayer.setAutoRoutingEnabled(enabled);
        }
    }

    public static synchronized void releaseResources() {
        if (sInstance != null) {
            stop();
        }
    }

    // MediaPlayer
    private AsyncRingtonePlayer getAsyncRingtonePlayer() {
        if (mAsyncRingtonePlayer == null) {
            mAsyncRingtonePlayer = new AsyncRingtonePlayer(DeskClockApplication.getAppContext());
        }

        return mAsyncRingtonePlayer;
    }

    // ExoPlayer
    private RingtonePlayer getRingtonePlayer(@NonNull RingtonePlayer.Config config) {
        if (mRingtonePlayer == null) {
            mRingtonePlayer = new RingtonePlayer(DeskClockApplication.getAppContext(), config);
        }

        return mRingtonePlayer;
    }

}
