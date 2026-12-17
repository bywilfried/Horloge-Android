// SPDX-License-Identifier: GPL-3.0-only
package com.best.deskclock.ringtone;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.LinearLayout;

import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;

import com.best.deskclock.uidata.UiConfig;
import com.best.deskclock.utils.ThemeUtils;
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

    private static android.graphics.drawable.Drawable cardBackground(Context context, UiConfig.CardStyle style) {
        return ThemeUtils.expressiveCardBackground(context, context.getResources().getDisplayMetrics(),
            style.isBackgroundDisplayed(), style.isBorderDisplayed(), style.isAmoledDarkMode(), 0, 1);
    }

    static LinearLayout card(LinearLayout parent, UiConfig.CardStyle style) {
        Context context = parent.getContext();
        LinearLayout content = column(context);
        content.setBackground(cardBackground(context, style));
        content.setPadding(dp(context, 12), dp(context, 4), dp(context, 12), dp(context, 4));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(context, 8);
        parent.addView(content, params);
        return content;
    }

    static MaterialTextView text(LinearLayout parent, int label, Typeface font, boolean heading) {
        Context context = parent.getContext();
        MaterialTextView view = new MaterialTextView(context);
        view.setText(label);
        view.setTypeface(font);
        view.setTextSize(heading ? 16 : 14);
        view.setTextColor(MaterialColors.getColor(parent, heading
            ? androidx.appcompat.R.attr.colorPrimary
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

    static MaterialTextView navigation(LinearLayout parent, int label, int icon, Typeface font,
                                       UiConfig.CardStyle style) {
        Context context = parent.getContext();
        MaterialTextView row = new MaterialTextView(context);
        row.setText(label);
        row.setTypeface(font);
        row.setTextSize(16);
        row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        row.setMinHeight(dp(context, 56));
        row.setBackground(ThemeUtils.rippleDrawable(context, cardBackground(context, style)));
        row.setPaddingRelative(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 12));
        row.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        row.setCompoundDrawableTintList(ColorStateList.valueOf(MaterialColors.getColor(parent,
            com.google.android.material.R.attr.colorOnSurface)));
        row.setCompoundDrawablePadding(dp(context, 16));
        row.setClickable(true);
        row.setFocusable(true);
        ViewCompat.setAccessibilityDelegate(row, new AccessibilityDelegateCompat() {
            @Override public void onInitializeAccessibilityNodeInfo(android.view.View host,
                                                                     AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(android.widget.Button.class.getName());
            }
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(context, 8);
        parent.addView(row, params);
        return row;
    }
}
