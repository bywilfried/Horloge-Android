/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.best.deskclock.alarms;

import android.content.Context;
import android.media.AudioManager;
import android.os.Vibrator;
import android.text.format.DateUtils;

import androidx.annotation.NonNull;

import com.best.deskclock.DeskClockApplication;
import com.best.deskclock.base.AppExecutors;
import com.best.deskclock.provider.AlarmInstance;
import com.best.deskclock.ringtone.AsyncRingtonePlayer;
import com.best.deskclock.ringtone.RingtonePlayer;
import com.best.deskclock.ringtone.StreamAlarmPlayer;
import com.best.deskclock.ringtone.StreamSound;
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

            if (instance.mRingtonePlayer != null) {
                LogUtils.v("AlarmKlaxon.stop() ExoPlayer");
                instance.mRingtonePlayer.stop();
            }

            if (instance.mAsyncRingtonePlayer != null) {
                LogUtils.v("AlarmKlaxon.stop() MediaPlayer");
                instance.mAsyncRingtonePlayer.stop();
            }

            if (instance.mPreviousAlarmVolume != -1) {
                AudioManager audioManager = appContext.getSystemService(AudioManager.class);
                int currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);
                // Restore the original alarm volume only if it was changed
                if (currentVolume != instance.mPreviousAlarmVolume) {
                    audioManager.setStreamVolume(AudioManager.STREAM_ALARM, instance.mPreviousAlarmVolume, 0);
                }


                if (instance.mPreviousAlarmMuted != null && audioManager.isStreamMute(AudioManager.STREAM_ALARM) != instance.mPreviousAlarmMuted) {
                    audioManager.adjustStreamVolume(AudioManager.STREAM_ALARM,
                        instance.mPreviousAlarmMuted ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE, 0);
                }
                instance.mPreviousAlarmVolume = -1;
                instance.mPreviousAlarmMuted = null;
            }

            final Vibrator vibrator = appContext.getSystemService(Vibrator.class);
            vibrator.cancel();
        }
    }

    public static void start(@NonNull Config config, @NonNull AlarmInstance alarmInstance) {
        // Make sure we are stopped before starting
        pendingResume = null;
        stop();

        Context appContext = DeskClockApplication.getAppContext();
        AlarmKlaxon instance = getInstance();
        instance.mPlayingInstanceId = alarmInstance.mId;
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
                    () -> playLocal(config, alarmInstance, fallback));
                instance.mSpotify.start();
            } else {
                com.best.deskclock.ringtone.SpotifyDiagnostics.record(appContext, "Fallback: credential storage locked");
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
                    alarmInstance.mCrescendoDuration, source -> {
                        if (instance.mStream != source || !instance.mStarted) return;
                        instance.mStream = null;
                        playStreamFallback(config, alarmInstance, fallback);
                    });
                instance.mStream.start();
            } else {
                LogUtils.i("Internet alarm: using local fallback before first unlock");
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

        instance.mStarted = true;
    }

    private static void playStreamFallback(Config config, AlarmInstance alarmInstance, android.net.Uri local) {
        Context context = DeskClockApplication.getAppContext();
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
        playLocal(config, alarmInstance, local);
    }

    private static boolean isNetworkSound(android.net.Uri sound) {
        return SpotifySound.isSpotify(sound) || StreamSound.isStream(sound);
    }

    private static void playLocal(Config config, AlarmInstance alarmInstance, android.net.Uri localUri) {
        Context appContext = DeskClockApplication.getAppContext();
        AlarmKlaxon instance = getInstance();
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

                instance.getRingtonePlayer(config.ringtonePlayerConfig()).play(localUri, crescendoDuration);
            } else {
                LogUtils.v("AlarmKlaxon.start() with MediaPlayer");

                if (config.isPerAlarmVolume || isNetworkSound(alarmInstance.mRingtone)) {
                    AudioManager audioManager = appContext.getSystemService(AudioManager.class);

                    if (instance.mPreviousAlarmVolume == -1) {
                        instance.mPreviousAlarmVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);
                    }

                    int currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);
                    int desiredVolume = config.isPerAlarmVolume ? alarmInstance.mAlarmVolume : currentVolume;
                    if (isNetworkSound(alarmInstance.mRingtone)) {
                        if (instance.mPreviousAlarmMuted == null) instance.mPreviousAlarmMuted = audioManager.isStreamMute(AudioManager.STREAM_ALARM);
                        desiredVolume = Math.max(1, desiredVolume);
                        if (audioManager.isStreamMute(AudioManager.STREAM_ALARM)) audioManager.adjustStreamVolume(AudioManager.STREAM_ALARM, AudioManager.ADJUST_UNMUTE, 0);
                    }
                    if (currentVolume != desiredVolume) {
                        audioManager.setStreamVolume(AudioManager.STREAM_ALARM, desiredVolume, 0);
                    }
                }

                instance.getAsyncRingtonePlayer().play(localUri, crescendoDuration);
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
            if (sInstance.mSpotify != null) { sInstance.mSpotify.stop(); sInstance.mSpotify = null; }
            if (sInstance.mStream != null) { sInstance.mStream.stop(); sInstance.mStream = null; }
            if (sInstance.mAsyncRingtonePlayer != null) {
                sInstance.mAsyncRingtonePlayer.shutdown();
                sInstance.mAsyncRingtonePlayer = null;
            }

            if (sInstance.mRingtonePlayer != null) {
                sInstance.mRingtonePlayer.stop();
                sInstance.mRingtonePlayer = null;
            }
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
