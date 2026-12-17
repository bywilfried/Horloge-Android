// SPDX-License-Identifier: GPL-3.0-only
package com.best.deskclock.alarms;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.best.deskclock.R;
import com.best.deskclock.utils.LogUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One firing (or one explicit preview), independent of the lifetime of the players. */
public final class AlarmFallbackReport {
    public enum Source {
        SPOTIFY(0), STREAM(R.string.stream_source), LOCAL(R.string.spotify_local_sound),
        EMBEDDED(R.string.fallback_report_embedded), TONE(R.string.fallback_report_tone);
        final int label;
        Source(int label) { this.label = label; }
        String label(Context context) { return label == 0 ? "Spotify" : context.getString(label); }
    }

    /** Stable, localizable observations; never expose tokens, URLs or SDK exception messages. */
    public enum Reason {
        LOCKED(R.string.fallback_reason_locked),
        EXTERNAL_DEVICE(R.string.fallback_reason_external),
        ROUTE_CHANGED(R.string.fallback_reason_route),
        TELEPHONE(R.string.fallback_reason_telephone),
        IN_CALL_SOUND(R.string.fallback_reason_in_call_sound),
        AUDIO_UNAVAILABLE(R.string.fallback_reason_audio),
        FOCUS(R.string.fallback_reason_focus),
        VOLUME(R.string.fallback_reason_volume),
        SPOTIFY_LINK(R.string.fallback_reason_spotify_link),
        SPOTIFY_CLIENT(R.string.fallback_reason_spotify_client),
        SPOTIFY_CONNECTION(R.string.fallback_reason_spotify_connection),
        SPOTIFY_TIMEOUT(R.string.fallback_reason_spotify_timeout),
        SPOTIFY_PLAYBACK(R.string.fallback_reason_spotify_playback),
        SPOTIFY_AUDIO(R.string.fallback_reason_spotify_audio),
        STREAM_LINK(R.string.fallback_reason_stream_link),
        STREAM_NETWORK(R.string.fallback_reason_stream_network),
        STREAM_HTTP(R.string.fallback_reason_stream_http),
        STREAM_FORMAT(R.string.fallback_reason_stream_format),
        STREAM_TIMEOUT(R.string.fallback_reason_stream_timeout),
        STREAM_STALLED(R.string.fallback_reason_stream_stalled),
        STREAM_SILENT(R.string.fallback_reason_stream_silent),
        STREAM_ENDED(R.string.fallback_reason_stream_ended),
        STREAM_ERROR(R.string.fallback_reason_stream_error),
        LOCAL_ERROR(R.string.fallback_reason_local_error),
        LOCAL_STALLED(R.string.fallback_reason_local_stalled),
        EMBEDDED_ERROR(R.string.fallback_reason_embedded_error),
        EMBEDDED_STALLED(R.string.fallback_reason_embedded_stalled),
        TONE_ERROR(R.string.fallback_reason_tone_error);
        final int message;
        Reason(int message) { this.message = message; }
    }

    private record Entry(Source source, Reason reason) {}
    private final List<Entry> entries = new ArrayList<>();
    private boolean published;

    public synchronized void add(Source source, Reason reason) {
        Entry entry = new Entry(source, reason);
        if (!published && !entries.contains(entry)) entries.add(entry);
    }

    /** Call only when the ringing attempt has ended, never while a fallback is ringing. */
    public void publish(Context context, String label, boolean preview) {
        final List<Entry> copy;
        synchronized (this) {
            if (published || entries.isEmpty()) return;
            published = true;
            copy = new ArrayList<>(entries);
        }
        try {
            String title = context.getString(preview ? R.string.fallback_report_preview_title : R.string.fallback_report_title);
            StringBuilder details = new StringBuilder(label);
            for (Entry entry : copy) {
                details.append("\n\n").append(entry.source().label(context));
                if (entry.reason() != Reason.IN_CALL_SOUND) {
                    Source next = switch (entry.source()) {
                        case SPOTIFY, STREAM -> Source.LOCAL;
                        case LOCAL -> Source.EMBEDDED;
                        case EMBEDDED -> Source.TONE;
                        case TONE -> null;
                    };
                    if (next != null) details.append(" → ").append(next.label(context));
                }
                details.append(" — ").append(context.getString(entry.reason().message));
            }
            details.append("\n\n").append(context.getString(R.string.fallback_report_test_again));
            String body = details.toString();
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager == null) return;
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                LogUtils.i("Alarm fallback report suppressed: notification permission denied");
                return;
            }
            String channel = "alarm_audio_fallback_reports";
            if (Build.VERSION.SDK_INT >= 26) {
                manager.createNotificationChannel(new NotificationChannel(channel,
                    context.getString(R.string.fallback_report_channel), NotificationManager.IMPORTANCE_LOW));
            }
            String tag = UUID.randomUUID().toString();
            Intent open = new Intent(context, AlarmFallbackDetailsActivity.class)
                .setData(Uri.parse("clock-fallback://report/" + tag))
                .putExtra(AlarmFallbackDetailsActivity.EXTRA_TITLE, title)
                .putExtra(AlarmFallbackDetailsActivity.EXTRA_BODY, body);
            PendingIntent content = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            manager.notify("fallback:" + tag, 1, new NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_tab_alarm_static)
                .setContentTitle(title)
                .setContentText(copy.get(0).source().label(context) + " — "
                    + context.getString(R.string.fallback_report_open))
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(content)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .build());
        } catch (RuntimeException error) {
            LogUtils.e("Unable to display alarm fallback report", error);
        }
    }
}
