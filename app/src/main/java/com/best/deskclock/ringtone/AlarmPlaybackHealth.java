// SPDX-License-Identifier: GPL-3.0-only
package com.best.deskclock.ringtone;

import android.os.SystemClock;

/** Per-attempt state shared between a player and the independent alarm watchdog. */
public final class AlarmPlaybackHealth {
    public static final long TIMEOUT_MS = 8000L;
    private volatile long lastProgress = SystemClock.elapsedRealtime();
    private volatile boolean failed;
    private volatile boolean cancelled;
    private long lastPosition = -1;
    private final Runnable onInCallFallback;

    public AlarmPlaybackHealth() { this(() -> {}); }
    public AlarmPlaybackHealth(Runnable onInCallFallback) { this.onInCallFallback = onInCallFallback; }
    public void reportInCallFallback() { if (isActive()) onInCallFallback.run(); }

    public boolean isActive() { return !cancelled && !failed; }
    public void cancel() { cancelled = true; }
    public void fail() { failed = true; }
    public boolean hasExplicitFailure() { return failed; }

    /** Called only by the owning player thread. Loop wrap also counts as progress. */
    public void observe(boolean playing, long position) {
        if (!isActive()) return;
        if (playing && position >= 0 && lastPosition >= 0 && position != lastPosition) {
            lastProgress = SystemClock.elapsedRealtime();
        }
        lastPosition = playing ? position : -1;
    }

    public boolean hasFailed() {
        return !cancelled && (failed || SystemClock.elapsedRealtime() - lastProgress >= TIMEOUT_MS);
    }
}

