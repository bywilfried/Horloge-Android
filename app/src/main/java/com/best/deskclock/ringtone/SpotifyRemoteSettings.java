package com.best.deskclock.ringtone;

import com.best.deskclock.R;

import android.content.Context;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.widget.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.spotify.android.appremote.api.ConnectionParams;
import com.spotify.android.appremote.api.Connector;
import com.spotify.android.appremote.api.SpotifyAppRemote;

public final class SpotifyRemoteSettings {
    public static int afterAlarm(Context c) { return c.getSharedPreferences("spotify_remote", Context.MODE_PRIVATE).getInt("after_alarm", 0); }
    public static boolean keepVolume(Context c) { return c.getSharedPreferences("spotify_remote", Context.MODE_PRIVATE).getBoolean("keep_volume", true); }

    static String clientId(Context c) {
        return c.getSharedPreferences("spotify_remote", Context.MODE_PRIVATE).getString("client_id", "");
    }
    static String redirect(Context c) { return c.getPackageName() + "://spotify-callback"; }
    static ConnectionParams params(Context c, boolean auth) {
        return new ConnectionParams.Builder(clientId(c)).setRedirectUri(redirect(c)).showAuthView(auth).build();
    }
    @SuppressWarnings("deprecation")
    static String fingerprint(Context c) {
        try {
            Signature[] signatures = c.getPackageManager().getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES).signatures;
            byte[] digest = java.security.MessageDigest.getInstance("SHA-1").digest(signatures[0].toByteArray());
            StringBuilder result = new StringBuilder();
            for (byte b : digest) {
                if (result.length() > 0) result.append(':');
                result.append(String.format(java.util.Locale.US, "%02X", b & 255));
            }
            return result.toString();
        } catch (Exception e) { return c.getString(R.string.spotify_unavailable); }
    }
    static void copyField(Context c, LinearLayout layout, String label, String value) {
        Button b = new Button(c);
        b.setText(c.getString(R.string.spotify_copy_value, label, value));
        b.setAllCaps(false);
        b.setOnClickListener(v -> {
            c.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(label, value));
            Toast.makeText(c, c.getString(R.string.spotify_copied), Toast.LENGTH_SHORT).show();
        });
        layout.addView(b);
    }
    static void show(android.app.Activity activity) {
        LinearLayout form = new LinearLayout(activity);
        form.setOrientation(LinearLayout.VERTICAL);
        int padding = (int)(20 * activity.getResources().getDisplayMetrics().density);
        form.setPadding(padding,padding,padding,padding);
        EditText id = new EditText(activity);
        id.setSingleLine(true);
        id.setHint(activity.getString(R.string.spotify_client_id));
        id.setText(clientId(activity));
        form.addView(id);
        copyField(activity, form, activity.getString(R.string.spotify_package), activity.getPackageName());
        copyField(activity, form, activity.getString(R.string.spotify_redirect), redirect(activity));
        copyField(activity, form, "SHA-1", fingerprint(activity));
        Button help = new Button(activity);
        help.setText(activity.getString(R.string.spotify_dashboard));
        help.setOnClickListener(v -> activity.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://developer.spotify.com/dashboard"))));
        form.addView(help);
        TextView afterLabel = new TextView(activity);
        afterLabel.setText(activity.getString(R.string.spotify_after_alarm));
        form.addView(afterLabel);
        RadioGroup modes = new RadioGroup(activity);
        String[] labels = {activity.getString(R.string.spotify_always_stop), activity.getString(R.string.spotify_ask), activity.getString(R.string.spotify_always_continue)};
        for (int i = 0; i < labels.length; i++) {
            RadioButton option = new RadioButton(activity);
            option.setId(i + 100);
            option.setText(labels[i]);
            modes.addView(option);
        }
        modes.check(100 + afterAlarm(activity));
        modes.setOnCheckedChangeListener((group, checked) -> activity.getSharedPreferences("spotify_remote", Context.MODE_PRIVATE).edit().putInt("after_alarm", checked - 100).apply());
        form.addView(modes);
        CheckBox keep = new CheckBox(activity);
        keep.setText(activity.getString(R.string.spotify_keep_volume));
        keep.setChecked(keepVolume(activity));
        keep.setOnCheckedChangeListener((button, checked) -> activity.getSharedPreferences("spotify_remote", Context.MODE_PRIVATE).edit().putBoolean("keep_volume", checked).apply());
        form.addView(keep);
        TextView status = new TextView(activity);
        form.addView(status);
        Button connect = new Button(activity);
        connect.setText(activity.getString(R.string.spotify_connect));
        form.addView(connect);
        Button diagnostics = new Button(activity);
        diagnostics.setText(R.string.spotify_diagnostics);
        diagnostics.setOnClickListener(v -> SpotifyDiagnostics.show(activity));
        form.addView(diagnostics);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(form);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
            .setTitle("Spotify App Remote").setView(scroll).setNegativeButton(android.R.string.cancel,null).create();
        connect.setOnClickListener(v -> {
            String value = id.getText().toString().trim();
            if (!value.matches("[0-9a-fA-F]{32}")) { id.setError(activity.getString(R.string.spotify_invalid_id)); return; }
            activity.getSharedPreferences("spotify_remote", Context.MODE_PRIVATE).edit().putString("client_id",value).apply();
            connect.setEnabled(false);
            status.setText(activity.getString(R.string.spotify_connecting));
            SpotifyDiagnostics.record(activity, "Configuration connection requested");
            SpotifyAppRemote.connect(activity, params(activity,true), new Connector.ConnectionListener() {
                @Override public void onConnected(SpotifyAppRemote remote) {
                    SpotifyDiagnostics.record(activity, "Configuration connection successful");
                    SpotifyAppRemote.disconnect(remote);
                    activity.runOnUiThread(() -> { if(dialog.isShowing()) { status.setText(activity.getString(R.string.spotify_connected)); connect.setEnabled(true); } });
                }
                @Override public void onFailure(Throwable error) {
                    SpotifyDiagnostics.record(activity, "Configuration connection failed: " + error);
                    activity.runOnUiThread(() -> { if(dialog.isShowing()) { status.setText(activity.getString(R.string.spotify_failed, error.getClass().getSimpleName())); connect.setEnabled(true); } });
                }
            });
        });
        dialog.show();
    }
}
