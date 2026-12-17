package com.best.deskclock.ringtone;

import android.net.Uri;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Stores Spotify configuration alongside the local fallback in the existing alarm URI. */
public final class SpotifySound {
    private static final String SCHEME = "clock-spotify";
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9]{22}");
    private static final Pattern TARGET = Pattern.compile("spotify:(playlist|album|track):([A-Za-z0-9]{22})(?:[?#].*|:play)?");
    private static final Pattern LINK = Pattern.compile("https://open\\.spotify\\.com/(?:intl-[a-zA-Z-]+/)?(playlist|album|track)/([A-Za-z0-9]{22})/?(?:[?#].*)?");

    private SpotifySound() {}

    private static boolean supportedType(String type) {
        return "playlist".equals(type) || "album".equals(type) || "track".equals(type);
    }

    public static boolean isSpotify(Uri uri) {
        return uri != null && SCHEME.equals(uri.getScheme()) && supportedType(uri.getAuthority());
    }

    /** Normalize a direct Spotify share link or URI, preserving the content type. */
    public static String parseTarget(String input) {
        if (input == null) return null;
        String value = input.trim();
        Matcher matcher = TARGET.matcher(value);
        if (!matcher.matches()) {
            matcher = LINK.matcher(value);
            if (!matcher.matches()) return null;
        }
        return "spotify:" + matcher.group(1) + ":" + matcher.group(2);
    }

    /** Read old playlist configurations and new album/track configurations alike. */
    public static String target(Uri uri) {
        if (!isSpotify(uri) || uri.getPathSegments().size() != 1) return null;
        String id = uri.getLastPathSegment();
        return id != null && ID.matcher(id).matches() ? "spotify:" + uri.getAuthority() + ":" + id : null;
    }

    public static boolean isTrack(String target) {
        return target != null && target.startsWith("spotify:track:");
    }

    public static String playlistId(String input) {
        String target = parseTarget(input);
        return target != null && target.startsWith("spotify:playlist:") ? target.substring("spotify:playlist:".length()) : null;
    }

    // Keep the original playlist-only overload for callers using the legacy format.
    public static Uri encode(String id, boolean shuffle, Uri local) {
        return encodeContent("spotify:playlist:" + id, shuffle, local);
    }

    public static Uri encode(String id, boolean shuffle, Uri local, int mode, boolean keep) {
        return encodeTarget("spotify:playlist:" + id, shuffle, local, mode, keep);
    }

    private static Uri encodeContent(String target, boolean shuffle, Uri local) {
        String normalized = parseTarget(target);
        if (normalized == null) throw new IllegalArgumentException("Invalid Spotify target");
        String[] parts = normalized.split(":");
        Uri.Builder builder = new Uri.Builder().scheme(SCHEME).authority(parts[1]).appendPath(parts[2])
            .appendQueryParameter("shuffle", !isTrack(normalized) && shuffle ? "1" : "0");
        if (local != null) builder.appendQueryParameter("local", local.toString());
        return builder.appendQueryParameter("title", "Spotify").build();
    }

    public static Uri encodeTarget(String target, boolean shuffle, Uri local, int mode, boolean keep) {
        return encodeContent(target, shuffle, local).buildUpon().appendQueryParameter("after_alarm", String.valueOf(mode))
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
    public static boolean shuffle(Uri uri) {
        return isSpotify(uri) && !isTrack(target(uri)) && "1".equals(uri.getQueryParameter("shuffle"));
    }
}
