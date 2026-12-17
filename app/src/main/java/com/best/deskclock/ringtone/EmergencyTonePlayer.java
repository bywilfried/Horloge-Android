// SPDX-License-Identifier: GPL-3.0-only
package com.best.deskclock.ringtone;

import android.media.AudioManager;
import android.media.ToneGenerator;

import com.best.deskclock.utils.LogUtils;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Final alarm source: synthesized tones, independent of files and media decoders. */
public final class EmergencyTonePlayer {
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
    private final int volume;
    private final Runnable onFailure;
    private volatile boolean stopped;
    private ToneGenerator tone;

    public EmergencyTonePlayer(boolean inCall) {
        this(inCall, () -> {});
    }

    public EmergencyTonePlayer(boolean inCall, Runnable onFailure) {
        volume = inCall ? 14 : 100;
        this.onFailure = onFailure;
    }

    public void start() {
        executor.scheduleWithFixedDelay(() -> {
            if (stopped) return;
            try {
                if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_ALARM, volume);
                if (!stopped && !tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1000)) {
                    LogUtils.e("Emergency alarm tone rejected; will retry");
                    if (!stopped) onFailure.run();
                    releaseTone();
                }
            } catch (RuntimeException e) {
                LogUtils.e("Emergency alarm tone failed; will retry", e);
                if (!stopped) onFailure.run();
                releaseTone();
            }
        }, 0, 1300, TimeUnit.MILLISECONDS);
    }

    public void stop() {
        if (stopped) return;
        stopped = true;
        executor.execute(this::releaseTone);
        executor.shutdown();
    }

    private void releaseTone() {
        if (tone == null) return;
        ToneGenerator old = tone;
        tone = null;
        try {
            old.stopTone();
        } catch (RuntimeException e) {
            LogUtils.e("Emergency alarm tone stop failed", e);
        } finally {
            try {
                old.release();
            } catch (RuntimeException e) {
                LogUtils.e("Emergency alarm tone release failed", e);
            }
        }
    }
}

