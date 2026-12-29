// SPDX-License-Identifier: GPL-3.0-only

package com.best.deskclock.controller;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;

import com.best.deskclock.DeskClock;
import com.best.deskclock.settings.SectionLauncherIconManager;
import com.best.deskclock.settings.SectionLauncherIconManager.Section;

/** Routes launcher aliases to the existing single-task DeskClock without starting any timer or alarm. */
public abstract class SectionLauncherActivity extends Activity {
    protected abstract Section section();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // The trampoline has no task affinity. Always deliver a fresh request to the
        // real (singleTask) DeskClock task instead of making the trampoline its root.
        startActivity(new Intent(this, DeskClock.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .setAction(SectionLauncherIconManager.ACTION_OPEN_SECTION)
            .putExtra(SectionLauncherIconManager.EXTRA_SECTION, section().name()));
        finish();
    }

    public static class Alarm extends SectionLauncherActivity {
        @Override protected Section section() { return Section.ALARM; }
    }

    public static class Timer extends SectionLauncherActivity {
        @Override protected Section section() { return Section.TIMER; }
    }

    public static class Stopwatch extends SectionLauncherActivity {
        @Override protected Section section() { return Section.STOPWATCH; }
    }
}
