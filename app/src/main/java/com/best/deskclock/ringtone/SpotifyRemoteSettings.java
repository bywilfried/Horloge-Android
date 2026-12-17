package com.best.deskclock.ringtone;

import com.best.deskclock.R;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import com.spotify.android.appremote.api.ConnectionParams;
import com.spotify.android.appremote.api.Connector;
import com.spotify.android.appremote.api.SpotifyAppRemote;

public final class SpotifyRemoteSettings {
    public static int afterAlarm(Context c) { return c.getSharedPreferences("spotify_remote", Context.MODE_PRIVATE).getInt("after_alarm", 0); }
    public static boolean keepVolume(Context c) { return c.getSharedPreferences("spotify_remote", Context.MODE_PRIVATE).getBoolean("keep_volume", true); }

    public static String clientId(Context c) {
        return c.getSharedPreferences("spotify_remote", Context.MODE_PRIVATE).getString("client_id", "");
    }
    public static String redirect(Context c) { return c.getPackageName() + "://spotify-callback"; }
    static ConnectionParams params(Context c, boolean auth) {
        return new ConnectionParams.Builder(clientId(c)).setRedirectUri(redirect(c)).showAuthView(auth).build();
    }
    @SuppressWarnings("deprecation")
    public static String fingerprint(Context c) {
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
    public static boolean isValidated(Context c) {
        String id = clientId(c);
        return id.matches("[0-9a-fA-F]{32}") && id.equals(c.getSharedPreferences("spotify_remote", Context.MODE_PRIVATE).getString("validated_client_id", ""));
    }
    static void markValidated(Context c, String id) {
        if (id.equals(clientId(c))) c.getSharedPreferences("spotify_remote", Context.MODE_PRIVATE).edit().putString("validated_client_id", id).apply();
    }
    public static void saveClientId(Context c, String id) {
        android.content.SharedPreferences prefs = c.getSharedPreferences("spotify_remote", Context.MODE_PRIVATE);
        if (!id.equals(clientId(c))) prefs.edit().putString("client_id", id).remove("validated_client_id").apply();
    }
    /** Restore portable settings only. Authorization must be validated on the restored device. */
    public static void restoreBackupSettings(Context c, String id, int afterAlarm, boolean keepVolume) {
        boolean saved = c.getSharedPreferences("spotify_remote", Context.MODE_PRIVATE).edit()
            .putString("client_id", id)
            .putInt("after_alarm", afterAlarm)
            .putBoolean("keep_volume", keepVolume)
            .remove("validated_client_id")
            .commit();
        if (!saved) throw new IllegalStateException("Could not save Spotify preferences");
    }
    public static void connect(android.app.Activity activity, java.util.function.Consumer<String> result) {
        String value = clientId(activity);
        if (!value.matches("[0-9a-fA-F]{32}")) { result.accept(activity.getString(R.string.spotify_invalid_id)); return; }
        SpotifyDiagnostics.record(activity, "Configuration connection requested; package=" + activity.getPackageName()
            + "; Android API=" + android.os.Build.VERSION.SDK_INT);
        try {
            android.content.pm.PackageInfo spotify = activity.getPackageManager().getPackageInfo("com.spotify.music", 0);
            SpotifyDiagnostics.record(activity, "Spotify installed; version=" + spotify.versionName);
        } catch (PackageManager.NameNotFoundException e) {
            SpotifyDiagnostics.record(activity, "Standard Spotify package not visible or installed");
        } catch (RuntimeException e) {
            SpotifyDiagnostics.record(activity, "Spotify package check failed: " + e.getClass().getName());
        }
        try {
            SpotifyAppRemote.connect(activity, params(activity,true), new Connector.ConnectionListener() {
                @Override public void onConnected(SpotifyAppRemote remote) {
                    markValidated(activity, value);
                    SpotifyDiagnostics.record(activity, "Configuration connection successful");
                    SpotifyAppRemote.disconnect(remote);
                    activity.runOnUiThread(() -> result.accept(activity.getString(R.string.spotify_connected)));
                }
                @Override public void onFailure(Throwable error) {
                    recordConnectionFailure(activity, error);
                    activity.runOnUiThread(() -> result.accept(activity.getString(R.string.spotify_failed, error.getClass().getSimpleName())));
                }
            });
        } catch (RuntimeException error) {
            recordConnectionFailure(activity, error);
            result.accept(activity.getString(R.string.spotify_failed, error.getClass().getSimpleName()));
        }
    }
    private static void recordConnectionFailure(Context context, Throwable error) {
        SpotifyDiagnostics.record(context, "Configuration connection failed: " + error);
        Throwable cause = error.getCause();
        for (int depth = 0; cause != null && cause != error && depth < 5; depth++) {
            // Keep nested exception types without dumping tokens or request data.
            SpotifyDiagnostics.record(context, "Caused by: " + cause.getClass().getName());
            cause = cause.getCause();
        }
    }

    public static void showDiagnostics(android.app.Activity activity) { SpotifyDiagnostics.show(activity); }
}
