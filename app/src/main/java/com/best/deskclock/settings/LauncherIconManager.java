// SPDX-License-Identifier: GPL-3.0-only

package com.best.deskclock.settings;

import static com.best.deskclock.settings.PreferencesKeys.KEY_LAUNCHER_ICON;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;

import com.best.deskclock.R;
import com.best.deskclock.utils.LogUtils;

import java.util.ArrayList;
import java.util.List;

/** Launcher aliases only: never disables the actual clock activity, alarm components or services. */
public final class LauncherIconManager {

    public enum Choice {
        DEFAULT("default", "com.best.deskclock.LauncherIconDefault", R.mipmap.ic_launcher, R.string.label_default),
        BLUE("blue", "com.best.deskclock.LauncherIconBlue", R.mipmap.ic_launcher_color_blue, R.string.blue_accent_color),
        NAVY("navy", "com.best.deskclock.LauncherIconNavy", R.mipmap.ic_launcher_color_navy, R.string.launcher_icon_navy),
        TEAL("teal", "com.best.deskclock.LauncherIconTeal", R.mipmap.ic_launcher_color_teal, R.string.launcher_icon_teal),
        GREEN("green", "com.best.deskclock.LauncherIconGreen", R.mipmap.ic_launcher_color_green, R.string.green_accent_color),
        PURPLE("purple", "com.best.deskclock.LauncherIconPurple", R.mipmap.ic_launcher_color_purple, R.string.purple_accent_color),
        PINK("pink", "com.best.deskclock.LauncherIconPink", R.mipmap.ic_launcher_color_pink, R.string.pink_accent_color),
        RED("red", "com.best.deskclock.LauncherIconRed", R.mipmap.ic_launcher_color_red, R.string.red_accent_color),
        ORANGE("orange", "com.best.deskclock.LauncherIconOrange", R.mipmap.ic_launcher_color_orange, R.string.orange_accent_color),
        YELLOW("yellow", "com.best.deskclock.LauncherIconYellow", R.mipmap.ic_launcher_color_yellow, R.string.yellow_accent_color),
        GRAY("gray", "com.best.deskclock.LauncherIconGray", R.mipmap.ic_launcher_color_gray, R.string.launcher_icon_gray),
        BLACK("black", "com.best.deskclock.LauncherIconBlack", R.mipmap.ic_launcher_color_black, R.string.black_accent_color),
        WHITE("white", "com.best.deskclock.LauncherIconWhite", R.mipmap.ic_launcher_color_white, R.string.launcher_icon_white);

        public final String value;
        private final String componentClass;
        @DrawableRes public final int icon;
        @StringRes public final int label;

        Choice(String value, String componentClass, int icon, int label) {
            this.value = value;
            this.componentClass = componentClass;
            this.icon = icon;
            this.label = label;
        }

        ComponentName component(Context context) {
            // Alias classes use the manifest namespace, not the build's applicationId suffix.
            return new ComponentName(context.getPackageName(), componentClass);
        }
    }

    private LauncherIconManager() {}

    @NonNull
    public static Choice getChoice(@NonNull SharedPreferences prefs) {
        Object value = prefs.getAll().get(KEY_LAUNCHER_ICON);
        for (Choice choice : Choice.values()) {
            if (choice.value.equals(value)) return choice;
        }
        return Choice.DEFAULT;
    }

    private static boolean isEnabled(Context context, Choice choice) {
        int state = context.getPackageManager().getComponentEnabledSetting(choice.component(context));
        return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            || (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && choice == Choice.DEFAULT);
    }

    @NonNull
    public static ComponentName getActiveComponent(@NonNull Context context) {
        for (Choice choice : Choice.values()) {
            if (isEnabled(context, choice)) return choice.component(context);
        }
        return Choice.DEFAULT.component(context);
    }

    /**
     * Make exactly one launcher alias visible. On older Android versions enable the new alias
     * before disabling any old one, so there is always a launchable icon.
     */
    public static boolean apply(@NonNull Context context, @NonNull Choice selected) {
        PackageManager manager = context.getPackageManager();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                List<PackageManager.ComponentEnabledSetting> changes = new ArrayList<>();
                for (Choice choice : Choice.values()) {
                    boolean enabled = choice == selected;
                    if (isEnabled(context, choice) != enabled) {
                        changes.add(new PackageManager.ComponentEnabledSetting(choice.component(context),
                            enabled ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                                : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP));
                    }
                }
                if (!changes.isEmpty()) manager.setComponentEnabledSettings(changes);
            } else {
                if (!isEnabled(context, selected)) {
                    manager.setComponentEnabledSetting(selected.component(context),
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
                }
                for (Choice choice : Choice.values()) {
                    if (choice != selected && isEnabled(context, choice)) {
                        manager.setComponentEnabledSetting(choice.component(context),
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
                    }
                }
            }
            return true;
        } catch (RuntimeException e) {
            // A vendor package manager can reject component changes; never crash alarm startup.
            LogUtils.e("Unable to change launcher icon", e);
            return false;
        }
    }
}
