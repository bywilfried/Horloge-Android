// SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only

package com.best.deskclock.ringtone;

import static com.best.deskclock.utils.RingtoneUtils.IN_CALL_VOLUME;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import androidx.annotation.NonNull;

import com.best.deskclock.utils.LogUtils;
import com.best.deskclock.utils.RingtoneUtils;
import com.best.deskclock.utils.SdkUtils;
import com.best.deskclock.utils.Utils;

import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * <p>This class controls playback of alarm ringtones using a dedicated background thread.
 * It ensures that all playback operations (start, stop, volume adjustment) are performed off
 * the main thread, avoiding potential ANRs (Application Not Responding errors).</p>
 *
 * <p>Ringtone playback is implemented using {@link MediaPlayer}, which provides greater control
 * over audio playback, such as better error handling, more consistent behavior across devices,
 * and accurate duration retrieval for crescendo effects.</p>
 *
 * <p>Key features:</p>
 * <ul>
 *     <li>Runs all playback logic (including crescendo volume changes) on a background thread.</li>
 *     <li>Supports in-call playback mode with reduced volume to avoid disturbing phone calls.</li>
 *     <li>Handles playback failures gracefully by falling back to a built-in ringtone via
 *     {@link RingtoneUtils#getResourceUri(Context, int)}.</li>
 *     <li>Supports optional crescendo playback by progressively increasing the volume over a defined duration.</li>
 * </ul>
 *
 * <p>Compared to the previous {@link Ringtone}-based implementation, this version using {@link MediaPlayer}
 * allows for more robust playback across a wider range of Android versions and devices.
 * However, it may require permission to read external URIs if the ringtone is not a local resource.</p>
 */
public final class AsyncRingtonePlayer {

    private static final LogUtils.Logger LOGGER = new LogUtils.Logger("AsyncRingtonePlayer");

    private final Context mContext;

    /**
     * The executor used to schedule and execute tasks asynchronously in a single thread.
     */
    private final ScheduledExecutorService mExecutor = Executors.newSingleThreadScheduledExecutor();

    /**
     * Represents the future of a scheduled volume adjustment task.
     */
    private ScheduledFuture<?> volumeAdjustmentFuture;

    private MediaPlayerPlaybackDelegate mPlaybackDelegate;
    private volatile AlarmPlaybackHealth mMonitored;
    private ScheduledFuture<?> mHealthFuture;

    public AsyncRingtonePlayer(@NonNull Context context) {
        // Use a DirectBoot compatible context if supported
        mContext = Utils.getSafeStorageContext(context);
    }

    /**
     * Plays the ringtone.
     */
    public void play(@NonNull Uri ringtoneUri, long crescendoDuration) {
        LOGGER.d("Executing play");
        mExecutor.execute(() -> {
            if (getPlaybackDelegate().play(mContext, ringtoneUri, crescendoDuration)) {
                scheduleVolumeAdjustment();
            }
        });
    }

    /** Alarm-only playback: no implicit fallback, so the alarm can select the next stage. */
    public void playMonitored(@NonNull Uri uri, long crescendoDuration,
                              @NonNull AlarmPlaybackHealth health, boolean preferSpeaker) {
        mMonitored = health;
        mExecutor.execute(() -> {
            if (!health.isActive()) return;
            try {
                if (getPlaybackDelegate().play(mContext, uri, crescendoDuration, health, preferSpeaker)) {
                    scheduleVolumeAdjustment();
                }
                if (!health.isActive()) {
                    getPlaybackDelegate().stop();
                    return;
                }
                mHealthFuture = mExecutor.scheduleWithFixedDelay(() -> {
                    if (!health.isActive()) return;
                    try {
                        getPlaybackDelegate().sample(health);
                    } catch (RuntimeException e) {
                        LOGGER.e("Alarm MediaPlayer monitoring failed", e);
                        health.fail();
                    }
                }, 0, 347, TimeUnit.MILLISECONDS);
            } catch (RuntimeException e) {
                LOGGER.e("Alarm MediaPlayer start failed", e);
                health.fail();
                getPlaybackDelegate().stop();
            }
        });
    }

    /**
     * Stops playing the ringtone.
     */
    public void stop() {
        LOGGER.d("Executing stop");
        AlarmPlaybackHealth health = mMonitored;
        mMonitored = null;
        if (health != null) health.cancel();
        if (mExecutor.isShutdown()) return;
        mExecutor.execute(() -> {
            if (mHealthFuture != null) {
                mHealthFuture.cancel(false);
                mHealthFuture = null;
            }
            cancelVolumeAdjustment();
            getPlaybackDelegate().stop();
        });
    }

    /**
     * Releases the resources associated with the `AsyncRingtonePlayer` by stopping the execution
     * of its `Executor.
     */
    public void shutdown() {
        if (mExecutor != null && !mExecutor.isShutdown()) {
            LOGGER.d("Releasing AsyncRingtonePlayer resources");
            stop();
            mExecutor.shutdown();
        } else {
            LOGGER.d("No AsyncRingtonePlayer to release");
        }
    }

    /**
     * Schedules an adjustment of the playback volume 50ms in the future.
     */
    private void scheduleVolumeAdjustment() {
        LOGGER.v("Scheduling volume adjustment");

        cancelVolumeAdjustment();

        volumeAdjustmentFuture = mExecutor.scheduleWithFixedDelay(() -> {
            if (!getPlaybackDelegate().adjustVolume()) {
                cancelVolumeAdjustment();
            }
        }, 0, 50, TimeUnit.MILLISECONDS);
    }

    /**
     * Cancels any current task that adjusts the volume, if one is active.
     */
    private void cancelVolumeAdjustment() {
        if (volumeAdjustmentFuture != null && !volumeAdjustmentFuture.isCancelled()) {
            volumeAdjustmentFuture.cancel(false);
            volumeAdjustmentFuture = null;
        }
    }

    /**
     * @return the platform-specific playback delegate to use to play the ringtone.
     */
    private MediaPlayerPlaybackDelegate getPlaybackDelegate() {
        if (mPlaybackDelegate == null) {
            mPlaybackDelegate = new MediaPlayerPlaybackDelegate();
        }

        return mPlaybackDelegate;
    }

    /**
     * Loops playback of a ringtone using {@link MediaPlayer}.
     */
    private static class MediaPlayerPlaybackDelegate implements PlaybackDelegate {

        private AudioManager mAudioManager;
        private MediaPlayer mMediaPlayer;
        private AudioFocusRequest mAudioFocusRequest;

        private long mCrescendoDuration = 0;
        private long mCrescendoStopTime = 0;

        @Override
        public boolean play(@NonNull Context context, @NonNull Uri ringtoneUri, long crescendoDuration) {
            return play(context, ringtoneUri, crescendoDuration, null, false);
        }

        boolean play(Context context, Uri ringtoneUri, long crescendoDuration,
                     AlarmPlaybackHealth health, boolean preferSpeaker) {
            mCrescendoDuration = crescendoDuration;

            mAudioManager = context.getApplicationContext().getSystemService(AudioManager.class);
            boolean inCall = RingtoneUtils.isInTelephoneCall(mAudioManager);

            if (inCall) {
                ringtoneUri = RingtoneUtils.getInCallRingtoneUri(context);
                if (health != null) health.reportInCallFallback();
            }

            Uri defaultAlarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (Objects.equals(defaultAlarmUri, ringtoneUri)) {
                Uri actualDefault = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM);
                if (actualDefault != null) {
                    ringtoneUri = actualDefault;
                }
            }

            LOGGER.d("AsyncRingtonePlayer - Playing ringtone URI: " + ringtoneUri);

            mMediaPlayer = health == null
                ? RingtoneUtils.createPreparedMediaPlayer(context, ringtoneUri, defaultAlarmUri,
                    RingtoneUtils.getFallbackRingtoneUri(context))
                : RingtoneUtils.createPreparedMediaPlayer(context, ringtoneUri);

            if (mMediaPlayer == null) {
                LOGGER.e("Unable to prepare MediaPlayer for ringtone.");
                if (health != null) health.fail();
                return false;
            }

            if (health != null) {
                if (!health.isActive()) {
                    stop();
                    return false;
                }
                boolean hasAudio = false;
                for (MediaPlayer.TrackInfo track : mMediaPlayer.getTrackInfo()) {
                    if (track.getTrackType() == MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO) hasAudio = true;
                }
                if (!hasAudio) {
                    LOGGER.e("Alarm source has no audio track");
                    health.fail();
                    stop();
                    return false;
                }
                mMediaPlayer.setOnErrorListener((player, what, extra) -> {
                    LOGGER.e("Alarm MediaPlayer error: " + what + "/" + extra);
                    health.fail();
                    return true;
                });
                if (preferSpeaker && Build.VERSION.SDK_INT >= 28) {
                    for (AudioDeviceInfo device : mAudioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                        if (device.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
                            mMediaPlayer.setPreferredDevice(device);
                            break;
                        }
                    }
                }
            }

            mMediaPlayer.setLooping(true);

            if (inCall) {
                mMediaPlayer.setVolume(IN_CALL_VOLUME, IN_CALL_VOLUME);
            } else if (crescendoDuration > 0) {
                mMediaPlayer.setVolume(0f, 0f);
                mCrescendoStopTime = Utils.elapsedRealtime() + crescendoDuration;
            } else {
                mMediaPlayer.setVolume(1f, 1f);
            }

            if (health != null && !health.isActive()) {
                stop();
                return false;
            }
            requestAudioFocus();
            if (health != null && !health.isActive()) {
                stop();
                return false;
            }
            mMediaPlayer.start();
            if (health != null && !health.isActive()) {
                stop();
                return false;
            }

            return !inCall && crescendoDuration > 0;
        }

        void sample(AlarmPlaybackHealth health) {
            if (mMediaPlayer == null) {
                health.fail();
                return;
            }
            health.observe(mMediaPlayer.isPlaying(), mMediaPlayer.getCurrentPosition());
        }

        @Override
        public void stop() {
            if (mMediaPlayer != null) {
                MediaPlayer player = mMediaPlayer;
                mMediaPlayer = null;
                try {
                    if (player.isPlaying()) player.stop();
                } catch (RuntimeException e) {
                    LOGGER.e("MediaPlayer stop failed", e);
                } finally {
                    try {
                        player.release();
                    } catch (RuntimeException e) {
                        LOGGER.e("MediaPlayer release failed", e);
                    }
                }
            }

            mCrescendoDuration = 0;
            mCrescendoStopTime = 0;

            abandonAudioFocus();
        }

        @Override
        public boolean adjustVolume() {
            if (mMediaPlayer == null || !mMediaPlayer.isPlaying()) {
                return false;
            }

            long currentTime = Utils.elapsedRealtime();
            if (currentTime > mCrescendoStopTime) {
                mMediaPlayer.setVolume(1f, 1f);
                return false;
            }

            float volume = RingtoneUtils.computeVolume(currentTime, mCrescendoStopTime, mCrescendoDuration);
            mMediaPlayer.setVolume(volume, volume);

            return true;
        }

        private void requestAudioFocus() {
            if (SdkUtils.isAtLeastAndroid8()) {
                mAudioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                    .build();

                mAudioManager.requestAudioFocus(mAudioFocusRequest);
            } else {
                //noinspection deprecation
                mAudioManager.requestAudioFocus(null, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
            }
        }

        private void abandonAudioFocus() {
            if (mAudioManager != null) {
                if (SdkUtils.isAtLeastAndroid8()) {
                    if (mAudioFocusRequest != null) {
                        mAudioManager.abandonAudioFocusRequest(mAudioFocusRequest);
                        mAudioFocusRequest = null;
                    }
                } else {
                    //noinspection deprecation
                    mAudioManager.abandonAudioFocus(null);
                }
            }
        }
    }

}

