package com.best.deskclock.ringtone;

import android.net.Uri;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Stores Spotify configuration alongside the local fallback in the existing alarm URI. */
public final class SpotifySound {
    private SpotifySound() {}
    public static boolean isSpotify(Uri uri) {
        return uri != null && "clock-spotify".equals(uri.getScheme()) && "playlist".equals(uri.getAuthority());
    }
    public static String playlistId(String input) {
        Matcher m = Pattern.compile("^(?:spotify:playlist:|https://open\\.spotify\\.com/playlist/)([A-Za-z0-9]{22})(?:[?#].*|:play)?$").matcher(input.trim());
        return m.matches() ? m.group(1) : null;
    }
    public static Uri encode(String id, boolean shuffle, Uri local) {
        return new Uri.Builder().scheme("clock-spotify").authority("playlist").appendPath(id)
            .appendQueryParameter("shuffle", shuffle ? "1" : "0")
            .appendQueryParameter("local", local.toString()).appendQueryParameter("title", "Spotify").build();
    }
    public static Uri encode(String id, boolean shuffle, Uri local, int mode, boolean keep) {
        return encode(id, shuffle, local).buildUpon().appendQueryParameter("after_alarm", String.valueOf(mode))
            .appendQueryParameter("keep_volume", keep ? "1" : "0").build();
    }
    public static int afterAlarm(android.content.Context c, Uri uri) {
        String mode = isSpotify(uri) ? uri.getQueryParameter("after_alarm") : null;
        if ("0".equals(mode)) return 0;
        if ("1".equals(mode)) return 1;
        if ("2".equals(mode)) return 2;
        return SpotifyRemoteSettings.afterAlarm(c);
    }
    public static boolean keepVolume(android.content.Context c, Uri uri) {
        String keep = isSpotify(uri) ? uri.getQueryParameter("keep_volume") : null;
        return keep == null ? SpotifyRemoteSettings.keepVolume(c) : "1".equals(keep);
    }
    public static Uri local(Uri uri) {
        if (!isSpotify(uri)) return uri;
        String value = uri.getQueryParameter("local");
        return value == null ? null : Uri.parse(value);
    }
    public static boolean shuffle(Uri uri) { return "1".equals(uri.getQueryParameter("shuffle")); }
}
