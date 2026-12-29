// SPDX-License-Identifier: GPL-3.0-only

package com.best.deskclock.uicomponents;

import static androidx.core.util.TypedValueCompat.dpToPx;
import static com.best.deskclock.DeskClockApplication.getDefaultSharedPreferences;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioGroup;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.best.deskclock.R;
import com.best.deskclock.data.SettingsDAO;
import com.best.deskclock.utils.ThemeUtils;
import com.google.android.material.radiobutton.MaterialRadioButton;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntFunction;

/** The standard compact radio-list dialog, optionally including a preview at the end of each row. */
public final class CompactChoiceDialog {
    private CompactChoiceDialog() {}

    public static AlertDialog create(Context context, CharSequence title, CharSequence[] entries,
                                     CharSequence[] values, String currentValue,
                                     @Nullable IntFunction<Drawable> preview, Consumer<String> onSelected) {
        Typeface typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(getDefaultSharedPreferences(context)));
        View listView = LayoutInflater.from(context).inflate(R.layout.dialog_list_preference_custom, null);
        RadioGroup radioGroup = listView.findViewById(R.id.list_options);
        var metrics = context.getResources().getDisplayMetrics();

        AlertDialog dialog = CustomDialog.create(context, null, null, title, null, listView,
            null, null, context.getString(android.R.string.cancel), null, null, null, null,
            CustomDialog.SoftInputMode.NONE);

        for (int i = 0; i < entries.length; i++) {
            MaterialRadioButton radioButton = new MaterialRadioButton(context);
            radioButton.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            radioButton.setText(entries[i]);
            radioButton.setPaddingRelative((int) dpToPx(20, metrics), 0,
                preview == null ? 0 : (int) dpToPx(8, metrics), 0);
            radioButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            radioButton.setMinHeight((int) dpToPx(48, metrics));
            radioButton.setTypeface(typeface);

            if (preview != null) {
                radioButton.setCompoundDrawableTintList(null);
                radioButton.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, preview.apply(i), null);
                radioButton.setCompoundDrawablePadding((int) dpToPx(12, metrics));
            }

            String value = values[i].toString();
            if (Objects.equals(value, currentValue)) {
                radioButton.setChecked(true);
                radioButton.jumpDrawablesToCurrentState();
            }

            radioButton.setOnClickListener(v -> {
                onSelected.accept(value);
                dialog.dismiss();
            });
            radioGroup.addView(radioButton);
        }

        return dialog;
    }
}
