// SPDX-License-Identifier: GPL-3.0-only

package com.best.deskclock.settings.custompreference;

import android.content.Context;
import android.util.AttributeSet;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

/** The launcher icon is artwork, not a monochrome settings glyph. */
public class LauncherIconPreference extends Preference {

    public LauncherIconPreference(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        ImageView image = (ImageView) holder.findViewById(android.R.id.icon);

        if (image != null) {
            // The common preference layout tints ordinary icons with colorOnSurface.
            // Clear both framework and AppCompat tint before binding the app icon.
            image.setImageTintList(null);
            if (image instanceof AppCompatImageView compatImage) {
                compatImage.setSupportImageTintList(null);
            }

            // Adaptive icons have larger intrinsic dimensions than ordinary settings glyphs.
            int size = Math.round(48 * getContext().getResources().getDisplayMetrics().density);
            ViewGroup.LayoutParams params = image.getLayoutParams();
            params.width = size;
            params.height = size;
            image.setLayoutParams(params);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        }

        super.onBindViewHolder(holder);

        if (image != null) {
            image.clearColorFilter();
            if (image.getDrawable() != null) {
                image.getDrawable().mutate().setTintList(null);
            }
        }
    }
}
