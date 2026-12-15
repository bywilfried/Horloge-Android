package com.best.deskclock.ringtone;

import android.app.Activity;
import android.content.Context;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.best.deskclock.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public final class SpotifyDiagnostics {
    private static final int LIMIT = 24000;
    private SpotifyDiagnostics() {}
    private static SharedPreferences prefs(Context context) {
        Context storage = android.os.Build.VERSION.SDK_INT >= 24 ? context.createDeviceProtectedStorageContext() : context;
        return storage.getSharedPreferences("spotify_diagnostics", Context.MODE_PRIVATE);
    }
    public static synchronized void record(Context context, String message) {
        try {
            // Avoid storing playlist/track IDs, URLs, credentials or email addresses.
            String safe = message.replaceAll("(?i)spotify:[a-z_]+:[^\\s;,]+", "[Spotify URI]")
                .replaceAll("(?i)https?://\\S+", "[URL]")
                .replaceAll("(?i)(bearer\\s+|(?:access_token|refresh_token|client_secret|client_id|authorization|token)\\s*[:=]\\s*)[^\\s,;]+", "$1[redacted]")
                .replaceAll("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}", "[email]")
                .replaceAll("(?i)\\b[0-9a-f]{32}\\b", "[ID]");
            if (safe.length() > 1000) safe = safe.substring(0, 1000);
            String stamp = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", java.util.Locale.US).format(new java.util.Date());
            SharedPreferences p = prefs(context);
            String log = p.getString("log", "") + stamp + " " + safe + "\n";
            if (log.length() > LIMIT) {
                int cut = log.indexOf('\n', log.length() - LIMIT);
                log = log.substring(cut + 1);
            }
            p.edit().putString("log", log).apply();
        } catch (RuntimeException ignored) {
            // Diagnostics must never interfere with the alarm.
        }
    }
    private static synchronized String read(Context context) {
        try { return prefs(context).getString("log", ""); }
        catch (RuntimeException ignored) { return ""; }
    }
    private static synchronized void clear(Context context) {
        try { prefs(context).edit().remove("log").apply(); }
        catch (RuntimeException ignored) {}
    }
    public static void show(Activity activity) {
        String log = read(activity);
        TextView text = new TextView(activity);
        text.setTextIsSelectable(true);
        text.setTextSize(12);
        int pad = (int)(16 * activity.getResources().getDisplayMetrics().density);
        text.setPadding(pad, pad, pad, pad);
        text.setText(log.isEmpty() ? activity.getString(R.string.spotify_diagnostics_empty) : log);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(text);
        new MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.spotify_diagnostics)
            .setView(scroll)
            .setPositiveButton(R.string.spotify_diagnostics_copy, (dialog, which) -> {
                ClipboardManager clipboard = activity.getSystemService(ClipboardManager.class);
                if (clipboard != null) {
                    clipboard.setPrimaryClip(ClipData.newPlainText("Spotify diagnostics", log));
                    Toast.makeText(activity, R.string.spotify_copied, Toast.LENGTH_SHORT).show();
                }
            })
            .setNeutralButton(R.string.spotify_diagnostics_clear, (dialog, which) -> clear(activity))
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }
}
