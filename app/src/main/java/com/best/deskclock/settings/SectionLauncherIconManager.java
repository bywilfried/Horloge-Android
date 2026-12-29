// SPDX-License-Identifier: GPL-3.0-only

package com.best.deskclock.settings;

import static com.best.deskclock.settings.PreferencesDefaultValues.VISIBLE_TAB_ALARM;
import static com.best.deskclock.settings.PreferencesDefaultValues.VISIBLE_TAB_TIMER;
import static com.best.deskclock.settings.PreferencesDefaultValues.VISIBLE_TAB_STOPWATCH;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.best.deskclock.R;
import com.best.deskclock.uidata.UiDataModel;
import com.best.deskclock.utils.LogUtils;

import java.util.ArrayList;
import java.util.List;

/** Optional launcher entries; section colors are independent from the main launcher alias. */
public final class SectionLauncherIconManager {
    public static final String OFF = "off";
    public static final String FOLLOW_MAIN = "main";
    public static final String ACTION_OPEN_SECTION = "com.best.deskclock.action.OPEN_LAUNCHER_SECTION";
    public static final String EXTRA_SECTION = "com.best.deskclock.extra.LAUNCHER_SECTION";

    public enum Section {
        ALARM("Alarm", "key_launcher_section_alarm", R.string.menu_alarm, UiDataModel.Tab.ALARMS, VISIBLE_TAB_ALARM),
        TIMER("Timer", "key_launcher_section_timer", R.string.menu_timer, UiDataModel.Tab.TIMERS, VISIBLE_TAB_TIMER),
        STOPWATCH("Stopwatch", "key_launcher_section_stopwatch", R.string.menu_stopwatch, UiDataModel.Tab.STOPWATCH, VISIBLE_TAB_STOPWATCH);

        public final String aliasName;
        public final String preferenceKey;
        public final int label;
        public final UiDataModel.Tab tab;
        public final String visibleTab;

        Section(String aliasName, String preferenceKey, int label, UiDataModel.Tab tab, String visibleTab) {
            this.aliasName = aliasName;
            this.preferenceKey = preferenceKey;
            this.label = label;
            this.tab = tab;
            this.visibleTab = visibleTab;
        }

        public int icon(LauncherIconManager.Choice color) {
            return switch (this) {
                case ALARM -> switch (color) {
                    case DEFAULT -> R.mipmap.ic_launcher_section_alarm_default;
                    case BLUE -> R.mipmap.ic_launcher_section_alarm_blue;
                    case NAVY -> R.mipmap.ic_launcher_section_alarm_navy;
                    case TEAL -> R.mipmap.ic_launcher_section_alarm_teal;
                    case GREEN -> R.mipmap.ic_launcher_section_alarm_green;
                    case PURPLE -> R.mipmap.ic_launcher_section_alarm_purple;
                    case PINK -> R.mipmap.ic_launcher_section_alarm_pink;
                    case RED -> R.mipmap.ic_launcher_section_alarm_red;
                    case ORANGE -> R.mipmap.ic_launcher_section_alarm_orange;
                    case YELLOW -> R.mipmap.ic_launcher_section_alarm_yellow;
                    case GRAY -> R.mipmap.ic_launcher_section_alarm_gray;
                    case BLACK -> R.mipmap.ic_launcher_section_alarm_black;
                    case WHITE -> R.mipmap.ic_launcher_section_alarm_white;
                };
                case TIMER -> switch (color) {
                    case DEFAULT -> R.mipmap.ic_launcher_section_timer_default;
                    case BLUE -> R.mipmap.ic_launcher_section_timer_blue;
                    case NAVY -> R.mipmap.ic_launcher_section_timer_navy;
                    case TEAL -> R.mipmap.ic_launcher_section_timer_teal;
                    case GREEN -> R.mipmap.ic_launcher_section_timer_green;
                    case PURPLE -> R.mipmap.ic_launcher_section_timer_purple;
                    case PINK -> R.mipmap.ic_launcher_section_timer_pink;
                    case RED -> R.mipmap.ic_launcher_section_timer_red;
                    case ORANGE -> R.mipmap.ic_launcher_section_timer_orange;
                    case YELLOW -> R.mipmap.ic_launcher_section_timer_yellow;
                    case GRAY -> R.mipmap.ic_launcher_section_timer_gray;
                    case BLACK -> R.mipmap.ic_launcher_section_timer_black;
                    case WHITE -> R.mipmap.ic_launcher_section_timer_white;
                };
                case STOPWATCH -> switch (color) {
                    case DEFAULT -> R.mipmap.ic_launcher_section_stopwatch_default;
                    case BLUE -> R.mipmap.ic_launcher_section_stopwatch_blue;
                    case NAVY -> R.mipmap.ic_launcher_section_stopwatch_navy;
                    case TEAL -> R.mipmap.ic_launcher_section_stopwatch_teal;
                    case GREEN -> R.mipmap.ic_launcher_section_stopwatch_green;
                    case PURPLE -> R.mipmap.ic_launcher_section_stopwatch_purple;
                    case PINK -> R.mipmap.ic_launcher_section_stopwatch_pink;
                    case RED -> R.mipmap.ic_launcher_section_stopwatch_red;
                    case ORANGE -> R.mipmap.ic_launcher_section_stopwatch_orange;
                    case YELLOW -> R.mipmap.ic_launcher_section_stopwatch_yellow;
                    case GRAY -> R.mipmap.ic_launcher_section_stopwatch_gray;
                    case BLACK -> R.mipmap.ic_launcher_section_stopwatch_black;
                    case WHITE -> R.mipmap.ic_launcher_section_stopwatch_white;
                };
            };
        }

        ComponentName component(Context context, LauncherIconManager.Choice color) {
            return new ComponentName(context.getPackageName(),
                "com.best.deskclock.LauncherSection" + aliasName + color.name());
        }

        @Nullable
        public static Section fromPreferenceKey(String key) {
            for (Section section : values()) {
                if (section.preferenceKey.equals(key)) return section;
            }
            return null;
        }

        @Nullable
        public static Section fromName(String name) {
            for (Section section : values()) {
                if (section.name().equals(name)) return section;
            }
            return null;
        }
    }

    private SectionLauncherIconManager() {}

    public static String getValue(SharedPreferences prefs, Section section) {
        Object value = prefs.getAll().get(section.preferenceKey);
        if (FOLLOW_MAIN.equals(value)) return FOLLOW_MAIN;
        for (LauncherIconManager.Choice choice : LauncherIconManager.Choice.values()) {
            if (choice.value.equals(value)) return choice.value;
        }
        return OFF;
    }

    public static int getLabel(String value) {
        if (OFF.equals(value)) return R.string.launcher_section_disabled;
        if (FOLLOW_MAIN.equals(value)) return R.string.launcher_section_follow_main;
        for (LauncherIconManager.Choice choice : LauncherIconManager.Choice.values()) {
            if (choice.value.equals(value)) return choice.label;
        }
        return R.string.launcher_section_disabled;
    }

    public static int getIcon(SharedPreferences prefs, Section section, String value) {
        LauncherIconManager.Choice color = resolveColor(prefs, value);
        return section.icon(color == null ? LauncherIconManager.Choice.BLUE : color);
    }

    @Nullable
    private static LauncherIconManager.Choice resolveColor(SharedPreferences prefs, String value) {
        if (OFF.equals(value)) return null;
        if (FOLLOW_MAIN.equals(value)) return LauncherIconManager.getChoice(prefs);
        for (LauncherIconManager.Choice choice : LauncherIconManager.Choice.values()) {
            if (choice.value.equals(value)) return choice;
        }
        return null;
    }

    private static boolean isEnabled(PackageManager manager, ComponentName component) {
        // All optional aliases are disabled in the manifest.
        return manager.getComponentEnabledSetting(component) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    public static boolean apply(@NonNull Context context, @NonNull SharedPreferences prefs,
                                @NonNull Section section, @NonNull String value) {
        LauncherIconManager.Choice selected = resolveColor(prefs, value);
        PackageManager manager = context.getPackageManager();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                List<PackageManager.ComponentEnabledSetting> changes = new ArrayList<>();
                for (LauncherIconManager.Choice choice : LauncherIconManager.Choice.values()) {
                    ComponentName component = section.component(context, choice);
                    boolean enabled = choice == selected;
                    if (isEnabled(manager, component) != enabled) {
                        changes.add(new PackageManager.ComponentEnabledSetting(component,
                            enabled ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                                : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP));
                    }
                }
                if (!changes.isEmpty()) manager.setComponentEnabledSettings(changes);
            } else {
                // Enable the replacement before hiding the previous alias on older Android.
                if (selected != null && !isEnabled(manager, section.component(context, selected))) {
                    manager.setComponentEnabledSetting(section.component(context, selected),
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
                }
                for (LauncherIconManager.Choice choice : LauncherIconManager.Choice.values()) {
                    if (choice == selected) continue;
                    ComponentName component = section.component(context, choice);
                    if (isEnabled(manager, component)) {
                        manager.setComponentEnabledSetting(component, PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP);
                    }
                }
            }
            return true;
        } catch (RuntimeException e) {
            LogUtils.e("Unable to change section launcher icon", e);
            return false;
        }
    }

    public static void applyConfigured(Context context, SharedPreferences prefs) {
        for (Section section : Section.values()) {
            apply(context, prefs, section, getValue(prefs, section));
        }
    }
}
