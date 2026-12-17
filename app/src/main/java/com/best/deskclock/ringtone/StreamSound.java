// SPDX-License-Identifier: GPL-3.0-only
package com.best.deskclock.ringtone;

import android.net.Uri;
import java.net.URI;

/** A stored HTTPS audio source and its local fallback. */
public final class StreamSound {
    private StreamSound() {}

    public static boolean isStream(Uri uri) {
        return uri != null && "clock-stream".equals(uri.getScheme()) && "audio".equals(uri.getAuthority());
    }

    public static String validate(String input) {
        if (input == null) return null;
        try {
            URI uri = new URI(input.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || uri.getUserInfo() != null || uri.getFragment() != null
                || (uri.getPort() != -1 && (uri.getPort() < 1 || uri.getPort() > 65535))) return null;
            return uri.toASCIIString();
        } catch (Exception invalid) { return null; }
    }

    public static String target(Uri uri) {
        return isStream(uri) ? validate(uri.getQueryParameter("url")) : null;
    }

    public static Uri local(Uri uri) {
        if (!isStream(uri)) return uri;
        String value = uri.getQueryParameter("local");
        return value == null ? null : Uri.parse(value);
    }

    public static Uri encode(String url, Uri local) {
        String valid = validate(url);
        if (valid == null) throw new IllegalArgumentException("Invalid audio stream URL");
        Uri.Builder builder = new Uri.Builder().scheme("clock-stream").authority("audio")
            .appendQueryParameter("url", valid).appendQueryParameter("title", "Internet");
        if (local != null) builder.appendQueryParameter("local", local.toString());
        return builder.build();
    }
}
