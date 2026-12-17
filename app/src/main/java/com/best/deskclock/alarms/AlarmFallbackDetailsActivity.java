// SPDX-License-Identifier: GPL-3.0-only
package com.best.deskclock.alarms;

import android.os.Bundle;
import androidx.annotation.Nullable;

import com.best.deskclock.base.BaseActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Full, scrollable report opened explicitly from the post-alarm notification. */
public final class AlarmFallbackDetailsActivity extends BaseActivity {
    static final String EXTRA_TITLE = "fallback_report_title";
    static final String EXTRA_BODY = "fallback_report_body";

    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        String body = getIntent().getStringExtra(EXTRA_BODY);
        if (title == null || body == null) { finish(); return; }
        new MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(body)
            .setPositiveButton(android.R.string.ok, (dialog, which) -> finish())
            .setOnDismissListener(dialog -> finish())
            .show();
    }
}
