// SPDX-License-Identifier: GPL-3.0-only
package com.best.deskclock.settings;

import android.content.Context;
import com.best.deskclock.R;
import com.best.deskclock.utils.LogUtils;
import java.util.LinkedHashSet;
import java.util.Set;

final class RestoreReport {
    private final Context context;
    private final Set<String> warnings = new LinkedHashSet<>();

    RestoreReport(Context context) { this.context = context.getApplicationContext(); }

    void missingFile(String name) {
        add(context.getString(R.string.restore_file_missing, name));
    }

    void missingSound(String location, String sound) {
        add(context.getString(R.string.restore_sound_missing, location,
            sound.isEmpty() ? context.getString(R.string.restore_unknown_sound) : sound));
    }

    private void add(String message) {
        if (warnings.add(message)) LogUtils.w("Restore warning: " + message);
    }

    boolean hasWarnings() { return !warnings.isEmpty(); }
    int size() { return warnings.size(); }
    String message() { return android.text.TextUtils.join("\n\n", warnings); }
}
