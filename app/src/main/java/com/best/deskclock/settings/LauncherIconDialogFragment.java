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

/** Visual icon picker; selection changes only the launcher entry point. */
public class LauncherIconDialogFragment extends DialogFragment {

    public static final String RESULT_KEY = "launcher_icon_selected";
    private static final String TAG = "launcher_icon_picker";

    public static void show(@NonNull FragmentManager manager) {
        Utils.showDialogFragment(manager, new LauncherIconDialogFragment(), TAG);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Context context = requireContext();
        SharedPreferences prefs = getDefaultSharedPreferences(context);
        LauncherIconManager.Choice selected = LauncherIconManager.getChoice(prefs);
        Typeface typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs));

        NestedScrollView scroll = new NestedScrollView(context);
        scroll.setId(R.id.scroll_view);
        scroll.setFillViewport(true);
        LinearLayout grid = new LinearLayout(context);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(12), dp(8), dp(12), dp(8));
        scroll.addView(grid);

        LauncherIconManager.Choice[] choices = LauncherIconManager.Choice.values();
        int columns = context.getResources().getConfiguration().fontScale > 1.3f ? 2 : 3;

        for (int i = 0; i < choices.length; i += columns) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            grid.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            for (int j = 0; j < columns; j++) {
                if (i + j >= choices.length) {
                    row.addView(new View(context), new LinearLayout.LayoutParams(0, 0, 1f));
                    continue;
                }

                LauncherIconManager.Choice choice = choices[i + j];
                LinearLayout cell = new LinearLayout(context);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.setPadding(dp(4), dp(8), dp(4), dp(2));
                cell.setFocusable(true);
                cell.setClickable(true);
                cell.setContentDescription(getString(choice.label));
                cell.setSelected(choice == selected);

                TypedValue ripple = new TypedValue();
                if (context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)) {
                    cell.setBackgroundResource(ripple.resourceId);
                }

                ImageView image = new ImageView(context);
                image.setImageResource(choice.icon);
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                cell.addView(image, new LinearLayout.LayoutParams(dp(54), dp(54)));

                TextView label = new TextView(context);
                label.setText(choice.label);
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                label.setGravity(Gravity.CENTER);
                label.setTypeface(typeface);
                label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                cell.addView(label, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

                MaterialRadioButton indicator = new MaterialRadioButton(context);
                indicator.setChecked(choice == selected);
                indicator.setClickable(false);
                indicator.setFocusable(false);
                indicator.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                cell.addView(indicator, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

                cell.setOnClickListener(v -> {
                    if (!LauncherIconManager.apply(context, choice)) {
                        LauncherIconManager.apply(context, selected);
                        Toast.makeText(context, R.string.launcher_icon_change_error, Toast.LENGTH_LONG).show();
                        return;
                    }

                    prefs.edit().putString(KEY_LAUNCHER_ICON, choice.value).apply();
                    getParentFragmentManager().setFragmentResult(RESULT_KEY, new Bundle());
                    dismiss();
                });

                row.addView(cell, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            }
        }

        return CustomDialog.create(context, null, null, getString(R.string.launcher_icon_title),
            null, scroll, null, null, getString(android.R.string.cancel), null,
            null, null, null, CustomDialog.SoftInputMode.NONE);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
