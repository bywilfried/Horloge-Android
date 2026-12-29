// SPDX-License-Identifier: GPL-3.0-only
package com.best.deskclock.ringtone;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.best.deskclock.R;
import com.best.deskclock.utils.PersonalAccent;
import com.best.deskclock.uicomponents.CollapsingToolbarBaseActivity;
import com.best.deskclock.utils.InsetsUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.textview.MaterialTextView;

/** Edits one alarm's remote sound settings without modifying its other remembered source. */
public final class AudioSourceSettingsActivity extends CollapsingToolbarBaseActivity {
    static final String EXTRA_SPOTIFY = "spotify";
    static final String EXTRA_TARGET = "target";
    static final String EXTRA_SHUFFLE = "shuffle";
    static final String EXTRA_AFTER = "after";
    static final String EXTRA_KEEP = "keep";

    private TextInputEditText target;
    private MaterialSwitch shuffle;
    private MaterialSwitch keep;
    private RadioGroup modes;
    private final int[] ids = new int[3];

    @Override protected String getActivityTitle() {
        return getString(getIntent().getBooleanExtra(EXTRA_SPOTIFY, false)
            ? R.string.alarm_audio_spotify : R.string.stream_source);
    }

    @Override
    protected int resolvePersonalAccentColor() {
        return getIntent().getIntExtra(PersonalAccent.EXTRA_COLOR, 0);
    }

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        setTitle(getActivityTitle());
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        final boolean spotify = getIntent().getBooleanExtra(EXTRA_SPOTIFY, false);
        Bundle initial = state == null ? getIntent().getExtras() : state;
        if (initial == null) { finish(); return; }

        NestedScrollView scroll = new NestedScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout form = AudioSourceUi.column(this);
        int padding = AudioSourceUi.dp(this, 16);
        form.setPadding(padding, padding, padding, padding);
        form.setFocusableInTouchMode(true);
        scroll.addView(form, new NestedScrollView.LayoutParams(-1, -2));
        setContentView(scroll, new android.view.ViewGroup.LayoutParams(-1, -1));
        InsetsUtils.doOnApplyWindowInsets(scroll, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, 0, bars.right, bars.bottom);
        });

        AudioSourceUi.text(form, R.string.alarm_audio_link, getGeneralTypeface(), true);
        LinearLayout content = AudioSourceUi.card(form, getCardStyleConfig());
        int fieldPadding = AudioSourceUi.dp(this, 8);
        TextInputLayout input = new TextInputLayout(this);
        input.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        input.setHint(getString(spotify ? R.string.spotify_content_hint : R.string.stream_url_hint));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(-1, -2);
        inputParams.topMargin = fieldPadding;
        inputParams.bottomMargin = fieldPadding;
        content.addView(input, inputParams);
        target = new TextInputEditText(input.getContext());
        target.setTypeface(getGeneralTypeface());
        target.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        target.setSingleLine(true);
        input.addView(target, new LinearLayout.LayoutParams(-1, -2));
        target.setText(initial.getString(EXTRA_TARGET));
        target.setSelection(target.length());

        if (spotify) {
            shuffle = addSwitch(content, R.string.spotify_shuffle, initial.getBoolean(EXTRA_SHUFFLE));
            MaterialTextView trackNote = AudioSourceUi.text(content,
                R.string.spotify_track_repeat_note, getGeneralTypeface(), false);
            Runnable update = () -> {
                boolean track = SpotifySound.isTrack(SpotifySound.parseTarget(target.getText().toString()));
                if (track) shuffle.setChecked(false);
                shuffle.setEnabled(!track);
                trackNote.setVisibility(track ? View.VISIBLE : View.GONE);
            };
            target.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    input.setError(null);
                    update.run();
                }
                @Override public void afterTextChanged(Editable s) {}
            });
            update.run();
        } else {
            target.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) { input.setError(null); }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        AudioSourceUi.text(form, spotify ? R.string.spotify_fallback : R.string.stream_fallback_note,
            getGeneralTypeface(), false);
        AudioSourceUi.text(form, R.string.spotify_after_alarm, getGeneralTypeface(), true);
        LinearLayout playback = AudioSourceUi.card(form, getCardStyleConfig());
        modes = new RadioGroup(this);
        modes.setOrientation(RadioGroup.VERTICAL);
        int[] labels = {spotify ? R.string.spotify_always_stop : R.string.stream_always_stop,
            R.string.spotify_ask, R.string.spotify_always_continue};
        for (int i = 0; i < labels.length; i++) {
            var option = AudioSourceUi.radio(this, labels[i], getGeneralTypeface());
            ids[i] = option.getId();
            modes.addView(option, new RadioGroup.LayoutParams(-1, -2));
        }
        playback.addView(modes);
        int after = initial.getInt(EXTRA_AFTER, spotify ? 1 : StreamSound.STOP);
        modes.check(ids[Math.max(0, Math.min(2, after))]);
        keep = addSwitch(playback, R.string.spotify_keep_volume, initial.getBoolean(EXTRA_KEEP, true));
        keep.setEnabled(mode() != StreamSound.STOP);
        modes.setOnCheckedChangeListener((group, checked) -> keep.setEnabled(mode() != StreamSound.STOP));

        MaterialButton save = new MaterialButton(this);
        save.setText(R.string.alarm_audio_save);
        save.setAllCaps(false);
        save.setTypeface(getGeneralTypeface());
        save.setMinHeight(AudioSourceUi.dp(this, 48));
        form.addView(save, new LinearLayout.LayoutParams(-1, -2));
        save.setOnClickListener(v -> {
            String normalized = spotify ? SpotifySound.parseTarget(target.getText().toString())
                : StreamSound.validate(target.getText().toString());
            if (normalized == null) {
                input.setError(getString(spotify ? R.string.spotify_invalid_content : R.string.stream_invalid_url));
                target.requestFocus();
                scroll.smoothScrollTo(0, 0);
                return;
            }
            setResult(RESULT_OK, new Intent().putExtra(EXTRA_SPOTIFY, spotify)
                .putExtra(EXTRA_TARGET, normalized)
                .putExtra(EXTRA_SHUFFLE, spotify && !SpotifySound.isTrack(normalized) && shuffle.isChecked())
                .putExtra(EXTRA_AFTER, mode()).putExtra(EXTRA_KEEP, keep.isChecked()));
            finish();
        });
        form.requestFocus();
    }

    private MaterialSwitch addSwitch(LinearLayout parent, int label, boolean checked) {
        MaterialSwitch toggle = new MaterialSwitch(this);
        toggle.setText(label);
        toggle.setTextSize(16);
        toggle.setTypeface(getGeneralTypeface());
        toggle.setChecked(checked);
        toggle.setMinHeight(AudioSourceUi.dp(this, 56));
        parent.addView(toggle, new LinearLayout.LayoutParams(-1, -2));
        return toggle;
    }

    private int mode() {
        int selected = modes.getCheckedRadioButtonId();
        return selected == ids[2] ? StreamSound.CONTINUE : selected == ids[1] ? StreamSound.ASK : StreamSound.STOP;
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        if (target != null) {
            out.putString(EXTRA_TARGET, target.getText().toString());
            out.putBoolean(EXTRA_SHUFFLE, shuffle != null && shuffle.isChecked());
            out.putInt(EXTRA_AFTER, mode());
            out.putBoolean(EXTRA_KEEP, keep.isChecked());
        }
    }

    @Override public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) { finish(); return true; }
        return super.onOptionsItemSelected(item);
    }
}
