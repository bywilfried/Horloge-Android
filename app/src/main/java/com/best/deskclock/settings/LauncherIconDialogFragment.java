// SPDX-License-Identifier: GPL-3.0-only

package com.best.deskclock.settings;

import static com.best.deskclock.DeskClockApplication.getDefaultSharedPreferences;
import static com.best.deskclock.settings.PreferencesKeys.KEY_LAUNCHER_ICON;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;

import com.best.deskclock.R;
import com.best.deskclock.data.SettingsDAO;
import com.best.deskclock.uicomponents.CustomDialog;
import com.best.deskclock.utils.ThemeUtils;
import com.best.deskclock.utils.Utils;
import com.google.android.material.radiobutton.MaterialRadioButton;

import java.util.ArrayList;
import java.util.List;

/** Visual icon picker; selection changes only the launcher entry point. */
public class LauncherIconDialogFragment extends DialogFragment {

    public static final String RESULT_KEY = "launcher_icon_selected";
    private static final String TAG = "launcher_icon_picker";
    private static final String ARG_SECTION = "section";

    private record Option(String value, int icon, int label) {}

    public static void show(@NonNull FragmentManager manager) {
        Utils.showDialogFragment(manager, new LauncherIconDialogFragment(), TAG);
    }

    public static void show(@NonNull FragmentManager manager, @NonNull SectionLauncherIconManager.Section section) {
        LauncherIconDialogFragment dialog = new LauncherIconDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_SECTION, section.name());
        dialog.setArguments(args);
        Utils.showDialogFragment(manager, dialog, TAG);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Context context = requireContext();
        SharedPreferences prefs = getDefaultSharedPreferences(context);
        LauncherIconManager.Choice selected = LauncherIconManager.getChoice(prefs);
        SectionLauncherIconManager.Section section = getArguments() == null ? null
            : SectionLauncherIconManager.Section.fromName(getArguments().getString(ARG_SECTION));
        String selectedValue = section == null ? selected.value : SectionLauncherIconManager.getValue(prefs, section);
        Typeface typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs));

        NestedScrollView scroll = new NestedScrollView(context);
        scroll.setId(R.id.scroll_view);
        scroll.setFillViewport(true);
        LinearLayout grid = new LinearLayout(context);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(12), dp(8), dp(12), dp(8));
        scroll.addView(grid);

        List<Option> choices = new ArrayList<>();
        if (section != null) {
            choices.add(new Option(SectionLauncherIconManager.OFF, section.icon(LauncherIconManager.Choice.BLUE),
                R.string.launcher_section_disabled));
            choices.add(new Option(SectionLauncherIconManager.FOLLOW_MAIN,
                SectionLauncherIconManager.getIcon(prefs, section, SectionLauncherIconManager.FOLLOW_MAIN),
                R.string.launcher_section_follow_main));
        }
        for (LauncherIconManager.Choice color : LauncherIconManager.Choice.values()) {
            choices.add(new Option(color.value, section == null ? color.icon : section.icon(color), color.label));
        }
        int columns = context.getResources().getConfiguration().fontScale > 1.3f ? 2 : 3;

        for (int i = 0; i < choices.size(); i += columns) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            grid.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            for (int j = 0; j < columns; j++) {
                if (i + j >= choices.size()) {
                    row.addView(new View(context), new LinearLayout.LayoutParams(0, 0, 1f));
                    continue;
                }

                Option choice = choices.get(i + j);
                LinearLayout cell = new LinearLayout(context);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.setPadding(dp(4), dp(8), dp(4), dp(2));
                cell.setFocusable(true);
                cell.setClickable(true);
                cell.setContentDescription(getString(choice.label()));
                cell.setSelected(choice.value().equals(selectedValue));

                TypedValue ripple = new TypedValue();
                if (context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)) {
                    cell.setBackgroundResource(ripple.resourceId);
                }

                ImageView image = new ImageView(context);
                image.setImageResource(choice.icon());
                if (SectionLauncherIconManager.OFF.equals(choice.value())) image.setAlpha(0.35f);
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                cell.addView(image, new LinearLayout.LayoutParams(dp(54), dp(54)));

                TextView label = new TextView(context);
                label.setText(choice.label());
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                label.setGravity(Gravity.CENTER);
                label.setTypeface(typeface);
                label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                cell.addView(label, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

                MaterialRadioButton indicator = new MaterialRadioButton(context);
                indicator.setChecked(choice.value().equals(selectedValue));
                indicator.setClickable(false);
                indicator.setFocusable(false);
                indicator.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                cell.addView(indicator, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

                cell.setOnClickListener(v -> {
                    if (section == null) {
                        LauncherIconManager.Choice color = LauncherIconManager.Choice.DEFAULT;
                        for (LauncherIconManager.Choice candidate : LauncherIconManager.Choice.values()) {
                            if (candidate.value.equals(choice.value())) color = candidate;
                        }
                        if (!LauncherIconManager.apply(context, color)) {
                            LauncherIconManager.apply(context, selected);
                            Toast.makeText(context, R.string.launcher_icon_change_error, Toast.LENGTH_LONG).show();
                            return;
                        }
                        prefs.edit().putString(KEY_LAUNCHER_ICON, color.value).apply();
                    } else {
                        if (!SectionLauncherIconManager.apply(context, prefs, section, choice.value())) {
                            SectionLauncherIconManager.apply(context, prefs, section, selectedValue);
                            Toast.makeText(context, R.string.launcher_icon_change_error, Toast.LENGTH_LONG).show();
                            return;
                        }
                        prefs.edit().putString(section.preferenceKey, choice.value()).apply();
                    }
                    getParentFragmentManager().setFragmentResult(RESULT_KEY, new Bundle());
                    dismiss();
                });

                row.addView(cell, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            }
        }

        return CustomDialog.create(context, null, null, section == null ? getString(R.string.launcher_icon_title)
                : getString(R.string.launcher_section_icon_title, getString(section.label)),
            null, scroll, null, null, getString(android.R.string.cancel), null,
            null, null, null, CustomDialog.SoftInputMode.NONE);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
