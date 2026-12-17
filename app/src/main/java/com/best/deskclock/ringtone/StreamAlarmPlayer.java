// SPDX-License-Identifier: GPL-3.0-only
package com.best.deskclock.ringtone;

import android.content.Context;
import android.media.AudioDeviceInfo;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import androidx.annotation.OptIn;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.audio.BaseAudioProcessor;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.ResolvingDataSource;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.analytics.AnalyticsListener;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.DefaultAudioSink;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;

import com.best.deskclock.utils.LogUtils;
import com.best.deskclock.alarms.AlarmFallbackReport.Reason;
import com.best.deskclock.utils.RingtoneUtils;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** A single alarm's network player. Once it fails it never retries or switches back. */
@OptIn(markerClass = UnstableApi.class)
public final class StreamAlarmPlayer {
    private static final long START_TIMEOUT = 15000L;
    private static final long STALL_TIMEOUT = 5000L;
    private static final long SILENCE_TIMEOUT = 10000L;
    private static final long POLL_INTERVAL = 500L;

    public interface Fallback { void onFailure(StreamAlarmPlayer source, Reason reason); }

    private final Context context;
    private final String url;
    private final RingtonePlayer.Config config;
    private final boolean allowExternal;
    private final int alarmVolume, crescendoSeconds;
    private final Fallback fallback;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AudioManager audio;
    private final SignalMonitor signal = new SignalMonitor();
    private ExoPlayer player;
    private AudioFocusRequest focusRequest;
    private AudioManager.OnAudioFocusChangeListener focusListener;
    private int focusGeneration;
    private boolean mediaMode;
    private Runnable mediaEnded;
    private final boolean keepMediaVolume;
    private boolean active, stopped, confirmed, positionAdvancing, external;
    private int routeId = -1, streamType = AudioManager.STREAM_ALARM;
    private int originalVolume = -1;
    private boolean originalMuted;
    private long started, lastProgress, lastPosition = -1, lastAudible, rampStart = -1;
    private final Runnable watchdog = this::checkPlayback;

    public StreamAlarmPlayer(Context context, Uri uri, RingtonePlayer.Config config, boolean allowExternal,
                             int alarmVolume, int crescendoSeconds, Fallback fallback) {
        this.context = context.getApplicationContext();
        this.url = StreamSound.target(uri);
        this.keepMediaVolume = StreamSound.keepVolume(uri);
        this.config = config;
        this.allowExternal = allowExternal;
        this.alarmVolume = alarmVolume;
        this.crescendoSeconds = Math.max(0, crescendoSeconds);
        this.fallback = fallback;
        audio = this.context.getSystemService(AudioManager.class);
    }

    private static void diagnostic(String message) {
        LogUtils.i("Internet alarm: " + message);
    }

    public void start() {
        handler.post(() -> {
            if (stopped) return;
            active = true;
            started = lastProgress = lastAudible = SystemClock.elapsedRealtime();
            try {
                if (url == null) { fail(Reason.STREAM_LINK, "Invalid stream URL"); return; }
                if (audio == null) { fail(Reason.AUDIO_UNAVAILABLE, "Audio unavailable"); return; }
                if (RingtoneUtils.isInTelephoneCall(audio)) {
                    fail(Reason.TELEPHONE, "Telephone call in progress"); return;
                }
                boolean connected = RingtoneUtils.hasExternalAudioDeviceConnected(context, true);
                if (connected && !allowExternal) { fail(Reason.EXTERNAL_DEVICE, "Speaker required; external output connected"); return; }
                AudioDeviceInfo device = selectDevice(connected);
                if (device == null) { fail(Reason.ROUTE_CHANGED, "Requested output unavailable"); return; }
                routeId = device.getId();
                external = connected;
                streamType = external ? AudioManager.STREAM_MUSIC : AudioManager.STREAM_ALARM;
                prepareVolume();
                if (!requestFocus()) { fail(Reason.FOCUS, "Audio focus denied"); return; }

                // A custom PCM sink allows measurement without microphone permission.
                DefaultRenderersFactory renderers = new DefaultRenderersFactory(context) {
                    @Override
                    protected AudioSink buildAudioSink(Context context, boolean enableFloatOutput,
                                                      boolean enableAudioOutputPlaybackParams) {
                        return new DefaultAudioSink.Builder(context)
                            .setAudioProcessors(new AudioProcessor[]{signal}).build();
                    }
                };
                DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                    .setConnectTimeoutMs(5000).setReadTimeoutMs(5000)
                    .setAllowCrossProtocolRedirects(false);
                // Check HLS segments as well as the initial URL.
                ResolvingDataSource.Factory httpsOnly = new ResolvingDataSource.Factory(http, dataSpec -> {
                    if (!"https".equalsIgnoreCase(dataSpec.uri.getScheme())) throw new IOException("HTTPS required");
                    return dataSpec;
                });
                player = new ExoPlayer.Builder(context, renderers)
                    .setMediaSourceFactory(new DefaultMediaSourceFactory(httpsOnly))
                    .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(external ? C.USAGE_MEDIA : C.USAGE_ALARM)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), false)
                    .build();
                player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build());
                player.setPreferredAudioDevice(device);
                player.setRepeatMode(Player.REPEAT_MODE_ONE);
                player.setVolume(crescendoSeconds > 0 ? 0.05f : 1f);
                player.addListener(new Player.Listener() {
                    @Override public void onPlaybackStateChanged(int state) {
                        if (mediaMode && state == Player.STATE_ENDED) fail(Reason.STREAM_ENDED, "Stream ended");
                    }
                    @Override public void onPlayerError(PlaybackException error) {
                        fail(playerErrorReason(error), "Player error " + error.errorCode);
                    }
                });
                player.addAnalyticsListener(new AnalyticsListener() {
                    @Override public void onAudioPositionAdvancing(EventTime eventTime, long playoutStartSystemTimeMs) {
                        if (active) positionAdvancing = true;
                    }
                    @Override public void onAudioUnderrun(EventTime eventTime, int bufferSize,
                                                         long bufferSizeMs, long elapsedSinceLastFeedMs) {
                        if (active) diagnostic("Audio underrun");
                    }
                });
                player.setMediaItem(MediaItem.fromUri(Uri.parse(url)));
                player.prepare();
                player.play();
                handler.postDelayed(watchdog, POLL_INTERVAL);
                diagnostic("Preparing HTTPS stream");
            } catch (RuntimeException error) {
                fail(Reason.STREAM_ERROR, "Startup failure: " + error.getClass().getSimpleName());
            }
        });
    }

    private AudioDeviceInfo selectDevice(boolean useExternal) {
        for (AudioDeviceInfo device : audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            if (useExternal ? RingtoneUtils.isExternalAudioDevice(device)
                : device.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) return device;
        }
        return null;
    }

    private void prepareVolume() {
        originalVolume = audio.getStreamVolume(streamType);
        originalMuted = audio.isStreamMute(streamType);
        int maximum = audio.getStreamMaxVolume(streamType);
        int desired = external
            ? (config.shouldUseCustomMediaVolume() ? Math.round(maximum * config.externalVolumePercentage() / 100f) : originalVolume)
            : (alarmVolume >= 0 ? alarmVolume : originalVolume);
        audio.setStreamVolume(streamType, Math.max(1, Math.min(maximum, desired)), 0);
        if (audio.isStreamMute(streamType)) audio.adjustStreamVolume(streamType, AudioManager.ADJUST_UNMUTE, 0);
    }

    private boolean requestFocus() {
        final int generation = ++focusGeneration;
        final int gain = mediaMode ? AudioManager.AUDIOFOCUS_GAIN : AudioManager.AUDIOFOCUS_GAIN_TRANSIENT;
        focusListener = change -> {
            if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
                handler.post(() -> {
                    if (generation == focusGeneration) fail(Reason.FOCUS, "Audio focus lost");
                });
        };
        if (Build.VERSION.SDK_INT >= 26) {
            focusRequest = new AudioFocusRequest.Builder(gain)
                .setAudioAttributes(new android.media.AudioAttributes.Builder()
                    .setUsage(streamType == AudioManager.STREAM_MUSIC
                        ? android.media.AudioAttributes.USAGE_MEDIA : android.media.AudioAttributes.USAGE_ALARM)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setOnAudioFocusChangeListener(focusListener, handler).build();
            return audio.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        }
        return audio.requestAudioFocus(focusListener, streamType, gain)
            == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    private void abandonFocus() {
        ++focusGeneration;
        try {
            if (Build.VERSION.SDK_INT >= 26 && focusRequest != null) audio.abandonAudioFocusRequest(focusRequest);
            else if (focusListener != null) audio.abandonAudioFocus(focusListener);
        } catch (RuntimeException ignored) {}
        focusRequest = null;
        focusListener = null;
    }

    private void restoreAlarmVolume() {
        if (originalVolume < 0) return;
        try {
            audio.setStreamVolume(streamType, originalVolume, 0);
            if (audio.isStreamMute(streamType) != originalMuted)
                audio.adjustStreamVolume(streamType, originalMuted ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE, 0);
        } catch (RuntimeException error) { diagnostic("Volume restoration failed"); }
        originalVolume = -1;
    }

    public boolean canContinue() {
        // The user can dismiss a preview or alarm before the PCM watchdog confirms it,
        // or during a temporary buffer refill. The player can still finish preparing as media.
        if (!active || mediaMode || player == null || !player.getPlayWhenReady()) return false;
        int state = player.getPlaybackState();
        return state == Player.STATE_BUFFERING || state == Player.STATE_READY;
    }

    /** Transfer the existing player to ordinary media playback, without reopening its URL. */
    public boolean continueAsMedia(Runnable ended) {
        if (!canContinue()) return false;
        // Set the mode before changing anything: a failure after dismissal must never ring again.
        mediaMode = true;
        mediaEnded = ended;
        handler.removeCallbacks(watchdog);
        try {
            float reached = audio.getStreamVolume(streamType)
                / (float) Math.max(1, audio.getStreamMaxVolume(streamType)) * player.getVolume();
            restoreAlarmVolume();
            abandonFocus();
            streamType = AudioManager.STREAM_MUSIC;
            if (!requestFocus()) { fail(Reason.FOCUS, "Media focus denied"); return false; }
            player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), false);
            player.setPreferredAudioDevice(null);
            player.setWakeMode(C.WAKE_MODE_LOCAL);
            // Once dismissed, the system's normal media routing and volume controls take over.
            if (keepMediaVolume) {
                int maximum = audio.getStreamMaxVolume(streamType);
                audio.setStreamVolume(streamType, Math.max(1, Math.min(maximum, Math.round(maximum * reached))), 0);
                if (audio.isStreamMute(streamType)) audio.adjustStreamVolume(streamType, AudioManager.ADJUST_UNMUTE, 0);
            }
            player.setVolume(1f);
            diagnostic("Continued as media");
            return active;
        } catch (RuntimeException error) {
            fail(Reason.STREAM_ERROR, "Media handoff failed: " + error.getClass().getSimpleName());
            return false;
        }
    }

    private void checkPlayback() {
        if (!active || player == null) return;
        try {
            long now = SystemClock.elapsedRealtime();
            boolean connected = RingtoneUtils.hasExternalAudioDeviceConnected(context, true);
            AudioDeviceInfo device = selectDevice(connected && allowExternal);
            if (RingtoneUtils.isInTelephoneCall(audio)) {
                fail(Reason.TELEPHONE, "Telephone call in progress"); return;
            }
            if (connected && !allowExternal) {
                fail(Reason.EXTERNAL_DEVICE, "Speaker required; external output connected"); return;
            }
            if (connected != external || device == null || device.getId() != routeId) {
                fail(Reason.ROUTE_CHANGED, "Audio route changed or unavailable"); return;
            }
            if (audio.getStreamVolume(streamType) <= 0 || audio.isStreamMute(streamType)) {
                fail(Reason.VOLUME, "Audio volume muted"); return;
            }

            long position = player.getCurrentPosition();
            boolean progressing = player.isPlaying() && positionAdvancing && lastPosition >= 0
                && (position > lastPosition || (position < lastPosition && player.getRepeatMode() == Player.REPEAT_MODE_ONE));
            lastPosition = position;
            if (progressing && now - signal.lastPcmAt <= STALL_TIMEOUT) {
                lastProgress = now;
            }
            if (progressing && now - signal.lastSignalAt <= POLL_INTERVAL * 2) {
                lastAudible = now;
                if (!confirmed) {
                    confirmed = true;
                    rampStart = now;
                    diagnostic("Playback confirmed by output progress and non-silent PCM");
                }
            }

            if (!confirmed && now - started >= START_TIMEOUT) {
                fail(Reason.STREAM_TIMEOUT, "No audible playback within 15 seconds"); return;
            }
            if (confirmed && (now - lastProgress >= STALL_TIMEOUT || now - signal.lastPcmAt >= STALL_TIMEOUT)) {
                fail(Reason.STREAM_STALLED, "Playback stalled for 5 seconds"); return;
            }
            if (confirmed && now - lastAudible >= SILENCE_TIMEOUT) {
                fail(Reason.STREAM_SILENT, "No audible PCM for 10 seconds"); return;
            }
            if (player.getPlaybackState() == Player.STATE_ENDED) {
                fail(Reason.STREAM_ENDED, "Stream ended"); return;
            }
            if (confirmed && crescendoSeconds > 0 && rampStart >= 0) {
                float gain = Math.min(1f, (now - rampStart) / (crescendoSeconds * 1000f));
                player.setVolume(Math.max(0.05f, gain));
            }
            handler.postDelayed(watchdog, POLL_INTERVAL);
        } catch (RuntimeException error) {
            fail(Reason.STREAM_ERROR, "Playback monitor error: " + error.getClass().getSimpleName());
        }
    }

    private static Reason playerErrorReason(PlaybackException error) {
        return switch (error.errorCode) {
            case PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                 PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> Reason.STREAM_NETWORK;
            case PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> Reason.STREAM_HTTP;
            case PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
                 PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                 PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
                 PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                 PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> Reason.STREAM_FORMAT;
            default -> Reason.STREAM_ERROR;
        };
    }

    private void fail(Reason cause, String reason) {
        if (!active) return;
        diagnostic((mediaMode ? "Media stopped: " : "Fallback: ") + reason);
        Runnable ended = mediaEnded;
        stopInternal();
        if (mediaMode) {
            if (ended != null) ended.run();
        } else {
            fallback.onFailure(this, cause);
        }
    }

    public void stop() {
        if (Looper.myLooper() == Looper.getMainLooper()) stopInternal();
        else handler.post(this::stopInternal);
    }

    private void stopInternal() {
        if (stopped) return;
        stopped = true;
        active = false;
        handler.removeCallbacks(watchdog);
        ExoPlayer previous = player;
        player = null;
        if (previous != null) {
            try { previous.release(); } catch (RuntimeException ignored) {}
        }
        if (audio != null) {
            abandonFocus();
            restoreAlarmVolume();
        }
        mediaEnded = null;
        diagnostic("Network player stopped");
    }

    /** Pass-through PCM processor: no waveform recording or modification, only level and timing. */
    private static final class SignalMonitor extends BaseAudioProcessor {
        volatile long lastPcmAt = Long.MIN_VALUE / 2;
        volatile long lastSignalAt = Long.MIN_VALUE / 2;

        @Override protected AudioFormat onConfigure(AudioFormat format) throws UnhandledAudioFormatException {
            if (format.encoding != C.ENCODING_PCM_16BIT) throw new UnhandledAudioFormatException(format);
            return format;
        }

        @Override public void queueInput(ByteBuffer inputBuffer) {
            int bytes = inputBuffer.remaining();
            // The pipeline may supply AudioProcessor.EMPTY_BUFFER before the first PCM frame.
            // BaseAudioProcessor also starts with that same shared buffer; put(self) throws.
            if (bytes == 0) return;
            ByteBuffer samples = inputBuffer.duplicate().order(ByteOrder.nativeOrder());
            double energy = 0;
            int samplesCount = 0;
            while (samples.remaining() >= 2) {
                int sample = samples.getShort();
                energy += (double) sample * sample;
                samplesCount++;
            }
            if (samplesCount > 0) {
                long now = SystemClock.elapsedRealtime();
                lastPcmAt = now;
                // RMS above roughly -60 dBFS; tolerate natural pauses via watchdog timers.
                if (energy / samplesCount >= 32.0 * 32.0) lastSignalAt = now;
            }
            ByteBuffer output = replaceOutputBuffer(bytes);
            output.put(inputBuffer);
            output.flip();
        }
    }
}
