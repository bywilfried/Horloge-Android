// SPDX-License-Identifier: GPL-3.0-only
package com.best.deskclock.ringtone;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.google.android.material.textview.MaterialTextView;

/** Shared Material styling for the alarm source picker and its settings pages. */
final class AudioSourceUi {
    private AudioSourceUi() {}

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static LinearLayout column(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    static LinearLayout card(LinearLayout parent) {
        Context context = parent.getContext();
        MaterialCardView card = new MaterialCardView(context);
        card.setRadius(dp(context, 20));
        card.setCardElevation(0);
        card.setStrokeWidth(0);
        card.setCardBackgroundColor(MaterialColors.getColor(parent,
            com.google.android.material.R.attr.colorSurfaceContainerHighest));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(context, 8);
        parent.addView(card, params);
        LinearLayout content = column(context);
        content.setPadding(dp(context, 12), dp(context, 4), dp(context, 12), dp(context, 4));
        card.addView(content, new ViewGroup.LayoutParams(-1, -2));
        return content;
    }

    static MaterialTextView text(LinearLayout parent, int label, Typeface font, boolean heading) {
        Context context = parent.getContext();
        MaterialTextView view = new MaterialTextView(context);
        view.setText(label);
        view.setTypeface(font);
        view.setTextSize(heading ? 16 : 14);
        view.setTextColor(MaterialColors.getColor(parent, heading
            ? com.google.android.material.R.attr.colorPrimary
            : com.google.android.material.R.attr.colorOnSurfaceVariant));
        view.setPadding(dp(context, 4), dp(context, 8), dp(context, 4), dp(context, 8));
        parent.addView(view, new LinearLayout.LayoutParams(-1, -2));
        return view;
    }

    static MaterialRadioButton radio(Context context, int label, Typeface font) {
        MaterialRadioButton view = new MaterialRadioButton(context);
        view.setId(android.view.View.generateViewId());
        view.setText(label);
        view.setTypeface(font);
        view.setTextSize(16);
        view.setMinHeight(dp(context, 48));
        return view;
    }

    static MaterialButton navigation(LinearLayout parent, int label, int icon, Typeface font) {
        Context context = parent.getContext();
        MaterialButton button = new MaterialButton(context);
        button.setText(label);
        button.setTypeface(font);
        button.setTextSize(16);
        button.setAllCaps(false);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setCornerRadius(dp(context, 20));
        button.setMinHeight(dp(context, 52));
        int foreground = MaterialColors.getColor(parent, com.google.android.material.R.attr.colorOnSurface);
        button.setBackgroundTintList(ColorStateList.valueOf(MaterialColors.getColor(parent,
            com.google.android.material.R.attr.colorSurfaceContainerHighest)));
        button.setTextColor(foreground);
        button.setIconResource(icon);
        button.setIconTint(ColorStateList.valueOf(foreground));
        button.setIconPadding(dp(context, 16));
        parent.addView(button, new LinearLayout.LayoutParams(-1, -2));
        return button;
    }
}
