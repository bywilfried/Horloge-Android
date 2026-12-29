// SPDX-License-Identifier: GPL-3.0-only

package com.best.deskclock.settings.custompreference;

import static com.best.deskclock.settings.PreferencesKeys.KEY_ACCENT_COLOR;
import static com.best.deskclock.settings.PreferencesKeys.KEY_NIGHT_ACCENT_COLOR;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.best.deskclock.uicomponents.CompactChoiceDialog;
import com.best.deskclock.utils.PersonalAccent;
import com.best.deskclock.utils.Utils;

import java.util.Objects;

/**
 * A dialog fragment that displays the selectable entries of a
 * {@link ListPreference} using a custom Material-styled layout.
 *
 * <p>The dialog highlights the currently selected value and updates the
 * associated preference when the user selects a new option. The change
 * listener of the preference is invoked before applying the new value.</p>
 */
public class CustomListPreferenceDialogFragment extends DialogFragment {

    private static final String TAG = "custom_list_pref_dialog";

    private static final String ARG_PREF_KEY = "arg_pref_key";
    private static final String ARG_TITLE = "title";
    private static final String ARG_ENTRIES = "entries";
    private static final String ARG_ENTRY_VALUES = "entry_values";
    private static final String ARG_CURRENT_VALUE = "current_value";

    private ListPreference preference;

    /**
     * Creates a new instance of {@link CustomListPreferenceDialogFragment} for use
     * in the settings screen, allowing the user to select a value from a list of options.
     *
     * <p>This method extracts all necessary information from the provided
     * {@link ListPreference}, including its key, title, entries, entry values,
     * and currently selected value. These details are then passed to the dialog so it
     * can display the correct options and highlight the active selection.</p>
     *
     * @param pref The {@link ListPreference} associated with this dialog.
     *             Its configuration and current value will be used to initialize
     *             the dialog.
     * @return A fully configured instance of {@link CustomListPreferenceDialogFragment}
     * ready to be displayed.
     */
    @NonNull
    public static CustomListPreferenceDialogFragment newInstance(@NonNull ListPreference pref) {
        Bundle args = new Bundle();
        args.putString(ARG_PREF_KEY, pref.getKey());
        args.putCharSequence(ARG_TITLE, pref.getTitle());
        args.putCharSequenceArray(ARG_ENTRIES, pref.getEntries());
        args.putCharSequenceArray(ARG_ENTRY_VALUES, pref.getEntryValues());
        args.putString(ARG_CURRENT_VALUE, pref.getValue());

        CustomListPreferenceDialogFragment frag = new CustomListPreferenceDialogFragment();
        frag.setArguments(args);
        return frag;
    }

    /**
     * Displays {@link CustomListPreferenceDialogFragment}.
     */
    public static void show(@NonNull FragmentManager manager, @NonNull CustomListPreferenceDialogFragment fragment) {
        Utils.showDialogFragment(manager, fragment, TAG);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Context context = requireContext();

        resolvePreferenceIfNeeded();

        Bundle args = requireArguments();
        CharSequence title = args.getCharSequence(ARG_TITLE);
        CharSequence[] entries = args.getCharSequenceArray(ARG_ENTRIES);
        CharSequence[] entryValues = args.getCharSequenceArray(ARG_ENTRY_VALUES);
        String currentValue = args.getString(ARG_CURRENT_VALUE);

        String key = args.getString(ARG_PREF_KEY);
        boolean accentPicker = KEY_ACCENT_COLOR.equals(key) || KEY_NIGHT_ACCENT_COLOR.equals(key);

        return CompactChoiceDialog.create(context, title, Objects.requireNonNull(entries),
            Objects.requireNonNull(entryValues), currentValue,
            accentPicker ? i -> PersonalAccent.preferenceSwatch(context, entryValues[i].toString()) : null,
            newValue -> {
                if (preference != null && preference.callChangeListener(newValue)) {
                    preference.setValue(newValue);
                }
            });
    }

    @Override
    public void onDestroy() {
        preference = null;

        super.onDestroy();
    }

    private void resolvePreferenceIfNeeded() {
        if (preference != null) {
            return;
        }

        String key = requireArguments().getString(ARG_PREF_KEY);
        Fragment parent = getParentFragment();
        if (!(parent instanceof PreferenceFragmentCompat preferenceFragmentCompat) || key == null) {
            return;
        }

        Preference pref = preferenceFragmentCompat.findPreference(key);
        if (pref instanceof ListPreference ListPreference) {
            preference = ListPreference;
        }
    }

}
