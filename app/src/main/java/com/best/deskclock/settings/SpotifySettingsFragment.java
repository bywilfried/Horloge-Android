package com.best.deskclock.settings;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import androidx.preference.Preference;
import androidx.preference.EditTextPreference;
import androidx.annotation.Nullable;
import com.best.deskclock.R;
import com.best.deskclock.base.BaseSettingsScreenFragment;
import com.best.deskclock.ringtone.SpotifyRemoteSettings;

public final class SpotifySettingsFragment extends BaseSettingsScreenFragment {
    private Preference connect;
    @Override protected String getFragmentTitle() { return "Spotify"; }
    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        addPreferencesFromResource(R.xml.settings_spotify);
        EditTextPreference id = findPreference("spotify_client");
        id.setText(SpotifyRemoteSettings.clientId(requireContext()));
        id.setSummary(id.getText());
        id.setOnPreferenceChangeListener((pref, value) -> {
            String text = value.toString().trim();
            if (!text.isEmpty() && !text.matches("[0-9a-fA-F]{32}")) {
                Toast.makeText(requireContext(), R.string.spotify_invalid_id, Toast.LENGTH_SHORT).show();
                return false;
            }
            SpotifyRemoteSettings.saveClientId(requireContext(), text);
            id.setSummary(text);
            refreshStatus();
            return true;
        });
        connect = findPreference("spotify_connect");
        refreshStatus();
        connect.setOnPreferenceClickListener(pref -> {
            connect.setEnabled(false);
            id.setEnabled(false);
            connect.setSummary(R.string.spotify_connecting);
            SpotifyRemoteSettings.connect(requireActivity(), result -> {
                if (!isAdded()) return;
                connect.setSummary(result);
                connect.setEnabled(true);
                id.setEnabled(true);
            });
            return true;
        });
        copy("spotify_package", requireContext().getPackageName());
        copy("spotify_redirect", SpotifyRemoteSettings.redirect(requireContext()));
        copy("spotify_sha", SpotifyRemoteSettings.fingerprint(requireContext()));
        findPreference("spotify_dashboard").setOnPreferenceClickListener(pref -> {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://developer.spotify.com/dashboard")));
            return true;
        });
        findPreference("spotify_diagnostics").setOnPreferenceClickListener(pref -> {
            SpotifyRemoteSettings.showDiagnostics(requireActivity());
            return true;
        });
    }
    private void refreshStatus() {
        if (connect != null) connect.setSummary(SpotifyRemoteSettings.isValidated(requireContext())
            ? R.string.spotify_connected : R.string.spotify_setup_required);
    }
    private void copy(String key, String value) {
        Preference pref = findPreference(key);
        pref.setSummary(value);
        pref.setOnPreferenceClickListener(p -> {
            requireContext().getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(p.getTitle(), value));
            Toast.makeText(requireContext(), R.string.spotify_copied, Toast.LENGTH_SHORT).show();
            return true;
        });
    }
}
