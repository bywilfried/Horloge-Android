/*
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.best.deskclock.utils;

import static com.best.deskclock.settings.PreferencesDefaultValues.BLACK_ACCENT_COLOR;

import android.content.Context;
import android.os.Bundle;
import androidx.fragment.app.Fragment;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import com.best.deskclock.R;
import com.best.deskclock.uidata.UiConfig;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.Collator;
import java.util.Arrays;
import java.util.function.IntConsumer;

/** An optional local override using the exact same palette as Interface settings. */
public final class PersonalAccent {
    private PersonalAccent() {}

    public static final String EXTRA_COLOR = "personal_accent_color";

    public static <F extends Fragment> F withColor(F fragment, int color) {
        Bundle args = fragment.getArguments() == null ? new Bundle() : new Bundle(fragment.getArguments());
        args.putInt(EXTRA_COLOR, normalize(color));
        fragment.setArguments(args);
        return fragment;
    }

    public static Context dialogContext(Fragment fragment) {
        Bundle args = fragment.getArguments();
        return context(fragment.requireContext(), args == null ? 0 : args.getInt(EXTRA_COLOR));
    }

    public static LayoutInflater dialogInflater(Fragment fragment) {
        Bundle args = fragment.getArguments();
        return args == null || normalize(args.getInt(EXTRA_COLOR)) == 0 ? fragment.getLayoutInflater()
            : fragment.getLayoutInflater().cloneInContext(dialogContext(fragment));
    }

    public static int pickerStyle(int color, boolean time) {
        return switch (normalize(color)) {
            case 1 -> time ? R.style.PersonalTimeBlueGray : R.style.PersonalCalendarBlueGray;
            case 2 -> time ? R.style.PersonalTimeBrown : R.style.PersonalCalendarBrown;
            case 3 -> time ? R.style.PersonalTimeGreen : R.style.PersonalCalendarGreen;
            case 4 -> time ? R.style.PersonalTimeIndigo : R.style.PersonalCalendarIndigo;
            case 5 -> time ? R.style.PersonalTimeOrange : R.style.PersonalCalendarOrange;
            case 6 -> time ? R.style.PersonalTimePink : R.style.PersonalCalendarPink;
            case 7 -> time ? R.style.PersonalTimeRed : R.style.PersonalCalendarRed;
            case 8 -> time ? R.style.PersonalTimeBlack : R.style.PersonalCalendarBlack;
            case 9 -> time ? R.style.PersonalTimePurple : R.style.PersonalCalendarPurple;
            case 10 -> time ? R.style.PersonalTimeYellow : R.style.PersonalCalendarYellow;
            case 11 -> time ? R.style.PersonalTimeBlue : R.style.PersonalCalendarBlue;
            default -> time ? R.style.AppMaterialTimePickerTheme : R.style.AppMaterialCalendarTheme;
        };
    }

    public static int normalize(int color) {
        return color >= 1 && color <= 11 ? color : 0;
    }

    public static int style(Context context, int color) {
        String key = String.valueOf(normalize(color));
        return ThemeUtils.getAccentStyle(context, true, key, key);
    }

    public static Context context(Context base, int color) {
        if (normalize(color) == 0) return base;
        // Start with the base theme to avoid retaining attributes exclusive to the black palette.
        ContextThemeWrapper themed = new ContextThemeWrapper(base, R.style.Theme_DeskClock);
        themed.getTheme().applyStyle(style(base, color), true);
        return themed;
    }

    public static LayoutInflater inflater(LayoutInflater base, int color) {
        return normalize(color) == 0 ? base : base.cloneInContext(context(base.getContext(), color));
    }

    public static void tintSheet(android.app.Dialog dialog, Context context, int color) {
        if (dialog == null) return;
        View sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (sheet != null) {
            int background = MaterialColors.getColor(context(context, color),
                com.google.android.material.R.attr.colorSurfaceContainerLowest, Color.BLACK);
            androidx.core.view.ViewCompat.setBackgroundTintList(sheet, ColorStateList.valueOf(background));
        }
    }

    public static int primary(Context context) {
        return MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, Color.BLACK);
    }

    /** Preserve layout, border, AMOLED and visibility preferences while resolving local colors. */
    public static UiConfig.CardStyle cardStyle(Context context, UiConfig.CardStyle base) {
        return new UiConfig.CardStyle(base.isBackgroundDisplayed(), base.isBorderDisplayed(), base.isAmoledDarkMode(),
            base.smallRadius(), base.largeRadius(),
            MaterialColors.getColor(context, com.google.android.material.R.attr.colorSurface, base.surfaceBackgroundColor()),
            MaterialColors.getColor(context, android.R.attr.colorBackground, base.dayBackgroundColor()),
            base.nightBackgroundcolor(), ColorStateList.valueOf(ContextCompat.getColor(context, R.color.ripple_color_primary)),
            base.strokeWidth(), primary(context));
    }

    public static void bindChoice(TextView row, Context base, int color) {
        String[] labels = base.getResources().getStringArray(R.array.array_accent_color);
        row.setText(base.getString(R.string.title_accent_color) + " : " + labels[normalize(color)]);
        // The end swatch has its own palette, so don't apply the row's compound drawable tint.
        row.setCompoundDrawableTintList(null);
        Drawable icon = ContextCompat.getDrawable(base, R.drawable.ic_palette);
        if (icon != null) {
            icon = icon.mutate();
            DrawableCompat.setTint(icon, MaterialColors.getColor(row.getContext(),
                com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
        }
        row.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, swatch(base, color), null);
    }

    private static Drawable swatch(Context base, int color) {
        // The monochrome theme uses black in light mode and white in dark mode.
        // Show both rather than making the palette appear to be named incorrectly.
        if (BLACK_ACCENT_COLOR.equals(String.valueOf(normalize(color)))) {
            Drawable monochrome = ContextCompat.getDrawable(base, R.drawable.ic_accent_monochrome_swatch);
            if (monochrome != null) return monochrome;
        }
        Context themed = context(base, color);
        int size = Math.round(22 * base.getResources().getDisplayMetrics().density);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setSize(size, size);
        dot.setColor(primary(themed));
        dot.setStroke(Math.max(1, size / 16),
            MaterialColors.getColor(base, com.google.android.material.R.attr.colorOnSurface, Color.GRAY));
        return dot;
    }

    public static void choose(Context base, int current, IntConsumer onSelected) {
        String[] labels = base.getResources().getStringArray(R.array.array_accent_color);
        Integer[] order = new Integer[labels.length];
        for (int i = 0; i < order.length; i++) order[i] = i;
        Collator collator = Collator.getInstance(Utils.getLocaleFromContext(base));
        Arrays.sort(order, 1, order.length, (a, b) -> collator.compare(labels[a], labels[b]));
        String[] sorted = new String[labels.length];
        int selected = 0;
        for (int i = 0; i < order.length; i++) {
            sorted[i] = labels[order[i]];
            if (order[i] == normalize(current)) selected = i;
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(context(base, current), android.R.layout.select_dialog_singlechoice, sorted) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                TextView view = (TextView) super.getView(position, convertView, parent);
                view.setCompoundDrawablesRelativeWithIntrinsicBounds(swatch(base, order[position]), null, null, null);
                view.setCompoundDrawablePadding(Math.round(12 * base.getResources().getDisplayMetrics().density));
                return view;
            }
        };
        new MaterialAlertDialogBuilder(context(base, current))
            .setTitle(R.string.title_accent_color)
            .setSingleChoiceItems(adapter, selected, (dialog, which) -> {
                onSelected.accept(order[which]);
                dialog.dismiss();
            })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }
}
