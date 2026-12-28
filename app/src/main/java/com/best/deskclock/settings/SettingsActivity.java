/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.best.deskclock.settings;

import static com.best.deskclock.settings.PreferencesKeys.*;
import static com.best.deskclock.data.CustomRingtoneDAO.RINGTONE_IDS;
import static com.best.deskclock.data.CustomRingtoneDAO.RINGTONE_URI;
import static com.best.deskclock.data.CustomRingtoneDAO.RINGTONE_TITLE;
import static com.best.deskclock.utils.NotificationUtils.EXTRA_UPDATE_ALARM_NOTIFICATIONS;
import static com.best.deskclock.utils.WidgetUtils.EXTRA_UPDATE_WIDGETS;

import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.service.quicksettings.TileService;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.preference.Preference;

import com.best.deskclock.DeskClock;
import com.best.deskclock.R;
import com.best.deskclock.base.AppExecutors;
import com.best.deskclock.base.BaseSettingsScreenFragment;
import com.best.deskclock.base.KeepAliveService;
import com.best.deskclock.data.SettingsDAO;
import com.best.deskclock.provider.Alarm;
import com.best.deskclock.setup.FirstLaunch;
import com.best.deskclock.tiles.AlarmTileService;
import com.best.deskclock.tiles.StopwatchTileService;
import com.best.deskclock.tiles.TimerTileService;
import com.best.deskclock.uicomponents.CollapsingToolbarBaseActivity;
import com.best.deskclock.uicomponents.CustomDialog;
import com.best.deskclock.uicomponents.toast.CustomToast;
import com.best.deskclock.utils.FileUtils;
import com.best.deskclock.utils.LogUtils;
import com.best.deskclock.utils.NotificationUtils;
import com.best.deskclock.utils.PermissionUtils;
import com.best.deskclock.utils.SdkUtils;
import com.best.deskclock.utils.ThemeUtils;
import com.best.deskclock.utils.Utils;

import org.json.JSONException;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Application settings
 */
public final class SettingsActivity extends CollapsingToolbarBaseActivity {

    public static final String EXTRA_PREVIEW_FROM_SETTINGS = "extra_preview_from_settings";

    @Override
    protected String getActivityTitle() {
        // Already defined in the fragment.
        return null;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                .replace(R.id.content_frame, getIntent().getBooleanExtra("open_spotify", false) ? new SpotifySettingsFragment() : new SettingsFragment())
                .disallowAddToBackStack()
                .commit();
        }
    }

    public static class SettingsFragment extends BaseSettingsScreenFragment implements Preference.OnPreferenceClickListener {

        private static final String BACKUP_JSON_FILE_NAME = "settings.json";

        private static final String KEY_SHOW_BACKUP_RESTORE_DIALOG = "show_backup_restore_dialog";

        private boolean mShowBackupRestoreDialog = false;

        Preference mInterfaceCustomizationPref;
        Preference mClockSettingsPref;
        Preference mAlarmSettingsPref;
        Preference mTimerSettingsPref;
        Preference mStopwatchSettingsPref;
        Preference mScreensaverSettings;
        Preference mWidgetsSettings;
        Preference mPermissionsManagement;
        Preference mPermissionMessage;
        Preference mBackupRestorePref;
        Preference mDisplayOverviewScreenPref;

        private AlertDialog mRestartDialog;

        /**
         * Callback for getting the backup result.
         */
        private final ActivityResultLauncher<Intent> backupToFile = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), (result) -> {
                if (result.getResultCode() != RESULT_OK) {
                    return;
                }

                Intent intent = result.getData();
                final Uri uri = intent == null ? null : intent.getData();
                if (uri == null) {
                    return;
                }

                final Context appContext = requireContext().getApplicationContext();
                final int style = getAccentStyle();
                final Typeface font = getGeneralTypeface();
                final String languageCode = getLanguageCode();

                AppExecutors.getBackgroundPool().execute(() -> {
                    try {
                        backupPreferences(appContext, uri);

                        AppExecutors.getMainThread().post(() ->
                            CustomToast.show(appContext, style, font, languageCode, R.string.toast_message_for_backup));
                    } catch (Exception e) {
                        LogUtils.e("Error during backup", e);

                        AppExecutors.getMainThread().post(() ->
                            CustomToast.show(appContext, style, font, languageCode, R.string.toast_message_backup_error));
                    }
                });
            });

        /**
         * Callback for getting the restoration result.
         */
        private final ActivityResultLauncher<Intent> restoreFromFile = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), (result) -> {
                if (result.getResultCode() != RESULT_OK) {
                    return;
                }

                Intent intent = result.getData();
                final Uri uri = intent == null ? null : intent.getData();
                if (uri == null) {
                    return;
                }

                final Context appContext = requireContext().getApplicationContext();
                final SharedPreferences prefs = getPrefs();
                final int style = getAccentStyle();
                final Typeface font = getGeneralTypeface();
                final String languageCode = getLanguageCode();

                BackupAndRestoreManager.isRestoringBackupOrIsResettingApp = true;

                AppExecutors.getDiskIO().execute(() -> {
                    try {
                        RestoreReport report = restorePreferences(appContext, uri);

                        AppExecutors.getMainThread().post(() -> {
                            applySettingsAfterRestore(appContext);
                            if (report.hasWarnings() && isAdded() && getActivity() != null && !getActivity().isFinishing()) {
                                new AlertDialog.Builder(requireContext())
                                    .setTitle(R.string.restore_completed_with_warnings)
                                    .setMessage(getString(R.string.restore_warnings_summary, report.size()) + "\n\n" + report.message())
                                    .setCancelable(false)
                                    .setPositiveButton(android.R.string.ok, (dialog, which) -> finishRestore(appContext, prefs))
                                    .show();
                            } else {
                                if (report.hasWarnings()) CustomToast.show(appContext, style, font, languageCode,
                                    R.string.restore_completed_with_warnings);
                                finishRestore(appContext, prefs);
                            }
                        });
                    } catch (Exception e) {
                        LogUtils.e("Error reading the restore file", e);

                        AppExecutors.getMainThread().post(() -> {
                            BackupAndRestoreManager.isRestoringBackupOrIsResettingApp = false;
                            if (e instanceof RestoreFailure failure && failure.rolledBack) {
                                applySettingsAfterRestore(appContext);
                                if (isAdded() && getActivity() != null && !getActivity().isFinishing()) {
                                    new AlertDialog.Builder(requireContext())
                                        .setTitle(R.string.restore_rolled_back_title)
                                        .setMessage(R.string.restore_rolled_back_message)
                                        .setCancelable(false)
                                        .setPositiveButton(android.R.string.ok, (dialog, which) -> finishRestore(appContext, prefs))
                                        .show();
                                } else {
                                    CustomToast.show(appContext, style, font, languageCode, R.string.restore_rolled_back_title);
                                    finishRestore(appContext, prefs);
                                }
                            } else {
                                int message = e instanceof RestoreFailure ? R.string.restore_rollback_failed : R.string.toast_message_restore_error;
                                CustomToast.show(appContext, style, font, languageCode, message);
                            }
                        });
                    }
                });
            });

        @Override
        protected String getFragmentTitle() {
            return getString(Utils.getStringResByBuildType(
                R.string.settings, R.string.setting_debug_title, R.string.setting_nightly_title));
        }

        @Override
        public void onCreate(@Nullable Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);

            addPreferencesFromResource(R.xml.settings);

            mInterfaceCustomizationPref = findPreference(KEY_INTERFACE_CUSTOMIZATION);
            mClockSettingsPref = findPreference(KEY_CLOCK_SETTINGS);
            mAlarmSettingsPref = findPreference(KEY_ALARM_SETTINGS);
            mTimerSettingsPref = findPreference(KEY_TIMER_SETTINGS);
            mStopwatchSettingsPref = findPreference(KEY_STOPWATCH_SETTINGS);
            mScreensaverSettings = findPreference(KEY_SCREENSAVER_SETTINGS);
            mWidgetsSettings = findPreference(KEY_WIDGETS_SETTINGS);
            mPermissionsManagement = findPreference(KEY_PERMISSIONS_MANAGEMENT);
            mPermissionMessage = findPreference(KEY_PERMISSION_MESSAGE);
            mBackupRestorePref = findPreference(KEY_BACKUP_RESTORE_PREFERENCES);
            mDisplayOverviewScreenPref = findPreference(KEY_DISPLAY_OVERVIEW_SCREEN);

            if (savedInstanceState != null) {
                mShowBackupRestoreDialog = savedInstanceState.getBoolean(KEY_SHOW_BACKUP_RESTORE_DIALOG, false);
            }

            Preference spotify = findPreference("key_spotify_integration");
            spotify.setOnPreferenceClickListener(pref -> {
                animateAndShowFragment(new SpotifySettingsFragment());
                return true;
            });
            setupPreferences();

            onRefreshPreferencesState();
        }

        @Override
        public void onSaveInstanceState(@NonNull Bundle outState) {
            super.onSaveInstanceState(outState);

            outState.putBoolean(KEY_SHOW_BACKUP_RESTORE_DIALOG, mShowBackupRestoreDialog);
        }

        @Override
        public void onResume() {
            super.onResume();

            if (BackupAndRestoreManager.appNeedsRestart && (mRestartDialog == null || !mRestartDialog.isShowing())) {
                mRestartDialog = restartAppDialog(requireContext().getApplicationContext(), false);
                mRestartDialog.show();
            } else if (mShowBackupRestoreDialog && (mActiveDialog == null || !mActiveDialog.isShowing())) {
                showBackupRestoreDialog();
            }
        }

        @Override
        public void onDestroyView() {
            if (mRestartDialog != null && mRestartDialog.isShowing()) {
                mRestartDialog.dismiss();
                mRestartDialog = null;
            }

            super.onDestroyView();
        }

        @Override
        public boolean onPreferenceClick(@NonNull Preference pref) {
            switch (pref.getKey()) {
                case KEY_INTERFACE_CUSTOMIZATION -> animateAndShowFragment(new InterfaceCustomizationFragment());
                case KEY_CLOCK_SETTINGS -> animateAndShowFragment(new ClockSettingsFragment());
                case KEY_ALARM_SETTINGS -> animateAndShowFragment(new AlarmSettingsFragment());
                case KEY_TIMER_SETTINGS -> animateAndShowFragment(new TimerSettingsFragment());
                case KEY_STOPWATCH_SETTINGS -> animateAndShowFragment(new StopwatchSettingsFragment());
                case KEY_SCREENSAVER_SETTINGS -> animateAndShowFragment(new ScreensaverSettingsActivity.ScreensaverSettingsFragment());
                case KEY_WIDGETS_SETTINGS -> animateAndShowFragment(new WidgetSettingsFragment());
                case KEY_PERMISSION_MESSAGE, KEY_PERMISSIONS_MANAGEMENT -> animateAndShowFragment(
                    new PermissionsManagementActivity.PermissionsManagementFragment()
                );
                case KEY_BACKUP_RESTORE_PREFERENCES -> showBackupRestoreDialog();
                case KEY_DISPLAY_OVERVIEW_SCREEN -> {
                    final Intent setupScreenIntent = new Intent(requireContext(), FirstLaunch.class)
                        .putExtra(EXTRA_PREVIEW_FROM_SETTINGS, true);

                    ThemeUtils.startActivityWithFadeTransition(requireContext(), setupScreenIntent, isFadeTransitionEnabled());
                }
            }

            return true;
        }

        @Override
        protected boolean isPreferenceVisible(@NonNull Preference pref, @NonNull String key) {
            return switch (key) {
                case KEY_CLOCK_SETTINGS -> SettingsDAO.isClockTabVisible(getPrefs());
                case KEY_ALARM_SETTINGS -> SettingsDAO.isAlarmTabVisible(getPrefs());
                case KEY_TIMER_SETTINGS -> SettingsDAO.isTimerTabVisible(getPrefs());
                case KEY_STOPWATCH_SETTINGS -> SettingsDAO.isStopwatchTabVisible(getPrefs());
                case KEY_PERMISSION_MESSAGE -> PermissionUtils.areEssentialPermissionsNotGranted(requireContext());
                case KEY_DISPLAY_OVERVIEW_SCREEN -> Utils.isDebugBuild();
                default -> super.isPreferenceVisible(pref, key);
            };
        }

        @Override
        protected void onRefreshPreferencesState() {
            invalidatePreferencesVisibility();
        }

        private void setupPreferences() {
            mInterfaceCustomizationPref.setOnPreferenceClickListener(this);

            mClockSettingsPref.setOnPreferenceClickListener(this);

            mAlarmSettingsPref.setOnPreferenceClickListener(this);

            mTimerSettingsPref.setOnPreferenceClickListener(this);

            mStopwatchSettingsPref.setOnPreferenceClickListener(this);

            mScreensaverSettings.setOnPreferenceClickListener(this);

            mWidgetsSettings.setOnPreferenceClickListener(this);

            mPermissionsManagement.setOnPreferenceClickListener(this);

            mBackupRestorePref.setOnPreferenceClickListener(this);

            mDisplayOverviewScreenPref.setOnPreferenceClickListener(this);

            final SpannableStringBuilder builderPermissionMessage = new SpannableStringBuilder();
            final String messagePermission = requireContext().getString(R.string.settings_permission_message);
            final Spannable spannableMessagePermission = new SpannableString(messagePermission);
            spannableMessagePermission.setSpan(new ForegroundColorSpan(ContextCompat.getColor(requireContext(), R.color.colorAlert)),
                0, messagePermission.length(), 0);
            spannableMessagePermission.setSpan(new StyleSpan(Typeface.BOLD), 0, messagePermission.length(), 0);
            builderPermissionMessage.append(spannableMessagePermission);
            mPermissionMessage.setTitle(builderPermissionMessage);
            mPermissionMessage.setOnPreferenceClickListener(this);
        }

        private void showBackupRestoreDialog() {
            mShowBackupRestoreDialog = true;

            mActiveDialog = CustomDialog.create(
                requireContext(),
                null,
                AppCompatResources.getDrawable(requireContext(), R.drawable.ic_backup_restore),
                getString(R.string.backup_restore_title),
                getString(R.string.backup_restore_dialog_message),
                null,
                getString(android.R.string.cancel),
                null,
                getString(R.string.backup_button_title),
                (d, w) -> {
                    SimpleDateFormat fileFormat = new SimpleDateFormat("yyyy_MM_dd_HH-mm-ss", Locale.US);
                    String currentDateAndTime = fileFormat.format(new Date());
                    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .putExtra(Intent.EXTRA_TITLE, requireContext().getString(R.string.app_label)
                            + "_backup_" + currentDateAndTime + ".zip")
                        .setType("application/zip");

                    backupToFile.launch(intent, ThemeUtils.getFadeActivityOptions(requireContext(), isFadeTransitionEnabled()));
                },
                getString(R.string.restore_button_title),
                (d, w) -> {
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/zip");

                    restoreFromFile.launch(intent, ThemeUtils.getFadeActivityOptions(requireContext(), isFadeTransitionEnabled()));
                },
                (alertDialog -> alertDialog.setOnDismissListener(d -> mShowBackupRestoreDialog = false)),
                CustomDialog.SoftInputMode.NONE
            );

            mActiveDialog.show();
        }

        private void backupPreferences(@NonNull Context context, @NonNull Uri uri) throws IOException, JSONException {
            try (OutputStream outputStream = context.getContentResolver().openOutputStream(uri);
                 ZipOutputStream zipOutputStream = new ZipOutputStream(outputStream)) {
                // Copy the registered custom audio files and describe their original URIs.
                JSONArray customRingtones = exportCustomRingtones(context, zipOutputStream);
                Set<String> mediaNames = new HashSet<>();
                // The JSON file that contains all the settings
                ZipEntry jsonEntry = new ZipEntry(BACKUP_JSON_FILE_NAME);
                zipOutputStream.putNextEntry(jsonEntry);

                BackupAndRestoreManager.settingsToJsonStream(context, getPrefs(), getPrefs().getAll(), zipOutputStream, customRingtones);

                zipOutputStream.closeEntry();

                // Other files for the general font, alarm font, alarm background image, etc
                appendFileToZip(zipOutputStream, mediaNames, getPrefs().getString(KEY_GENERAL_FONT, null));
                appendFileToZip(zipOutputStream, mediaNames, getPrefs().getString(KEY_ALARM_FONT, null));
                appendFileToZip(zipOutputStream, mediaNames, getPrefs().getString(KEY_ALARM_BACKGROUND_IMAGE, null));
                appendFileToZip(zipOutputStream, mediaNames, getPrefs().getString(KEY_TIMER_DURATION_FONT, null));
                appendFileToZip(zipOutputStream, mediaNames, getPrefs().getString(KEY_TIMER_BACKGROUND_IMAGE, null));
                appendFileToZip(zipOutputStream, mediaNames, getPrefs().getString(KEY_SW_FONT, null));
                appendFileToZip(zipOutputStream, mediaNames, getPrefs().getString(KEY_DIGITAL_CLOCK_FONT, null));
                appendFileToZip(zipOutputStream, mediaNames, getPrefs().getString(KEY_SCREENSAVER_DIGITAL_CLOCK_FONT, null));
                appendFileToZip(zipOutputStream, mediaNames, getPrefs().getString(KEY_SCREENSAVER_BACKGROUND_IMAGE, null));

                List<Alarm> alarms = Alarm.getAlarms(context.getContentResolver(), null);
                for (Alarm alarm : alarms) {
                    if (!TextUtils.isEmpty(alarm.backgroundImage)) {
                        appendFileToZip(zipOutputStream, mediaNames, alarm.backgroundImage);
                    }
                }
            }
        }

        private void appendFileToZip(@NonNull ZipOutputStream zipOutputStream, Set<String> mediaNames, @Nullable String filePath) throws IOException {
            if (filePath == null) {
                return;
            }

            File file = new File(filePath);
            if (!file.isFile() || !mediaNames.add(file.getName())) {
                return;
            }

            ZipEntry zipEntry = new ZipEntry(file.getName());
            zipOutputStream.putNextEntry(zipEntry);

            try (FileInputStream fileInputStream = new FileInputStream(file)) {
                byte[] buffer = new byte[4096];
                int length;
                while ((length = fileInputStream.read(buffer)) > 0) {
                    zipOutputStream.write(buffer, 0, length);
                }
            }

            zipOutputStream.closeEntry();
        }

        @SuppressLint("ApplySharedPref")
        private void wipeCustomMediaBeforeRestore(@NonNull Context context) {
            SharedPreferences.Editor editor = getPrefs().edit();
            editor.remove(KEY_GENERAL_FONT);
            editor.remove(KEY_ALARM_FONT);
            editor.remove(KEY_ALARM_BACKGROUND_IMAGE);
            editor.remove(KEY_TIMER_DURATION_FONT);
            editor.remove(KEY_TIMER_BACKGROUND_IMAGE);
            editor.remove(KEY_SW_FONT);
            editor.remove(KEY_DIGITAL_CLOCK_FONT);
            editor.remove(KEY_SCREENSAVER_DIGITAL_CLOCK_FONT);
            editor.remove(KEY_SCREENSAVER_BACKGROUND_IMAGE);
            editor.commit();

            FileUtils.wipeAllCustomFiles(context);
        }

        private JSONArray exportCustomRingtones(Context context, ZipOutputStream zip) throws IOException, JSONException {
            JSONArray records = new JSONArray();
            for (String id : getPrefs().getStringSet(RINGTONE_IDS, Collections.emptySet())) {
                long numericId = Long.parseLong(id);
                String original = getPrefs().getString(RINGTONE_URI + id, null);
                if (TextUtils.isEmpty(original)) throw new IOException("Missing custom ringtone URI");
                String name = "custom_ringtone_" + numericId + ".audio";
                try (InputStream input = context.getContentResolver().openInputStream(Uri.parse(original))) {
                    if (input == null) throw new IOException("Cannot read custom ringtone " + id);
                    zip.putNextEntry(new ZipEntry(name));
                    byte[] buffer = new byte[8192];
                    int length;
                    long size = 0;
                    while ((length = input.read(buffer)) != -1) { zip.write(buffer, 0, length); size += length; }
                    if (size == 0) throw new IOException("Empty custom ringtone " + id);
                    zip.closeEntry();
                }
                JSONObject item = new JSONObject();
                item.put("id", numericId);
                item.put("uri", original);
                item.put("title", getPrefs().getString(RINGTONE_TITLE + id, "Custom_Ringtone_" + id));
                item.put("file", name);
                records.put(item);
            }
            return records;
        }

        /** Stage and validate the entire ZIP before deleting any existing media or preferences. */
        private RestoreReport restorePreferences(@NonNull Context context, @NonNull Uri uri) throws IOException, JSONException {
            RestoreReport report = new RestoreReport(context);
            RestoreSnapshot snapshot = null;
            boolean preserveSnapshot = false;
            File stage = File.createTempFile("clock_restore_", ".tmp", context.getCacheDir());
            if (!stage.delete() || !stage.mkdir()) throw new IOException("Cannot create restore directory");
            Set<String> names = new HashSet<>();
            try {
                long totalBytes = 0;
                try (InputStream input = context.getContentResolver().openInputStream(uri);
                     ZipInputStream zip = new ZipInputStream(input)) {
                    ZipEntry entry;
                    byte[] buffer = new byte[8192];
                    while ((entry = zip.getNextEntry()) != null) {
                        String name = entry.getName();
                        if (entry.isDirectory() || name.contains("/") || name.contains("\\")
                            || name.equals(".") || name.equals("..") || !names.add(name)
                            || names.size() > 4096 || !isBackupEntry(name)) {
                            throw new IOException("Invalid ZIP entry: " + name);
                        }
                        long entryBytes = 0;
                        try (FileOutputStream output = new FileOutputStream(new File(stage, name))) {
                            int count;
                            while ((count = zip.read(buffer)) != -1) {
                                entryBytes += count;
                                totalBytes += count;
                                if (totalBytes > 1024L * 1024 * 1024
                                    || (BACKUP_JSON_FILE_NAME.equals(name) && entryBytes > 16L * 1024 * 1024))
                                    throw new IOException("Backup too large");
                                output.write(buffer, 0, count);
                            }
                        }
                        if (!BACKUP_JSON_FILE_NAME.equals(name) && entryBytes == 0) {
                            new File(stage, name).delete();
                            report.missingFile(name);
                        }
                        zip.closeEntry();
                    }
                }
                if (!names.contains(BACKUP_JSON_FILE_NAME)) throw new IOException("Missing settings.json");
                File json = new File(stage, BACKUP_JSON_FILE_NAME);
                try (InputStream input = new FileInputStream(json)) {
                    BackupAndRestoreManager.validateBackup(input, names);
                }

                // Capture exact live state before any import-side changes.
                snapshot = new RestoreSnapshot(context, getPrefs(), new File(stage, "rollback"));
                // Recreate audio in private, device-protected storage. New names avoid
                // overwriting any audio still used by the current configuration.
                Map<String, Uri> ringtoneFiles = new HashMap<>();
                File safeFiles = Utils.getSafeStorageContext(context).getFilesDir();
                for (String name : names) {
                    if (isCustomRingtoneEntry(name) && new File(stage, name).isFile()) {
                        File target = new File(safeFiles, "restored_" + UUID.randomUUID() + "_" + name);
                        copyFile(new File(stage, name), target);
                        ringtoneFiles.put(name, Uri.fromFile(target));
                    }
                }

                wipeCustomMediaBeforeRestore(context);
                // Install the media first so that alarms never reference a missing background.
                for (String name : names) {
                    if (!BACKUP_JSON_FILE_NAME.equals(name) && !isCustomRingtoneEntry(name) && new File(stage, name).isFile()) {
                        restoreMediaFile(context, new File(stage, name));
                    }
                }
                try (InputStream input = new FileInputStream(json)) {
                    BackupAndRestoreManager.readJson(context, getPrefs(), input, ringtoneFiles, report);
                }
                // Remove restored audio files that are no longer in the ringtone library.
                Set<String> referencedFiles = new HashSet<>();
                for (String id : getPrefs().getStringSet(RINGTONE_IDS, Collections.emptySet())) {
                    String value = getPrefs().getString(RINGTONE_URI + id, "");
                    Uri audio = Uri.parse(value);
                    if ("file".equals(audio.getScheme())) referencedFiles.add(audio.getPath());
                }
                File[] oldAudio = safeFiles.listFiles((dir, name) -> name.startsWith("restored_") && name.contains("_custom_ringtone_"));
                if (oldAudio != null) for (File file : oldAudio) {
                    if (!referencedFiles.contains(file.getAbsolutePath())) FileUtils.clearFile(file.getAbsolutePath());
                }
                return report;
            } catch (Exception failure) {
                if (snapshot == null) {
                    if (failure instanceof IOException io) throw io;
                    if (failure instanceof JSONException json) throw json;
                    throw new IOException("Cannot prepare restore", failure);
                }
                try {
                    snapshot.rollback();
                } catch (Exception rollbackError) {
                    preserveSnapshot = true;
                    failure.addSuppressed(rollbackError);
                    LogUtils.e("Restore rollback failed; media snapshot retained: " + stage, rollbackError);
                    throw new RestoreFailure(failure, false);
                }
                throw new RestoreFailure(failure, true);
            } finally {
                if (!preserveSnapshot) deleteTree(stage);
            }
        }

        private static final class RestoreFailure extends IOException {
            final boolean rolledBack;
            RestoreFailure(Throwable error, boolean rolledBack) {
                super("Restore failed", error);
                this.rolledBack = rolledBack;
            }
        }

        private void deleteTree(File file) {
            File[] files = file.listFiles();
            if (files != null) for (File child : files) deleteTree(child);
            file.delete();
        }

        private void finishRestore(Context appContext, SharedPreferences prefs) {
            BackupAndRestoreManager.appNeedsRestart = true;
            if (isAdded() && getActivity() != null && !getActivity().isFinishing()) {
                mRestartDialog = restartAppDialog(appContext, false);
                mRestartDialog.show();
            } else {
                NotificationUtils.clearAllNotifications(appContext);
                Utils.applyAppLanguage(SettingsDAO.getLanguageCode(prefs), false);
                Intent restartIntent = new Intent(appContext, DeskClock.class);
                restartIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                restartIntent.putExtra(EXTRA_UPDATE_WIDGETS, true);
                restartIntent.putExtra(EXTRA_UPDATE_ALARM_NOTIFICATIONS, true);
                appContext.startActivity(restartIntent);
                Runtime.getRuntime().exit(0);
            }
        }

        private boolean isCustomRingtoneEntry(String name) {
            return name.matches("custom_ringtone_[0-9]+\\.audio");
        }

        private boolean isBackupEntry(String name) {
            return BACKUP_JSON_FILE_NAME.equals(name) || isCustomRingtoneEntry(name)
                || FileUtils.getCustomFilePrefKey(name) != null || name.startsWith(FILE_SPECIFIC_ALARM_BACKGROUND);
        }

        private void copyFile(File source, File target) throws IOException {
            try (InputStream input = new FileInputStream(source); FileOutputStream output = new FileOutputStream(target)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            }
        }

        private void restoreMediaFile(Context context, File stagedFile) throws IOException {
            String name = stagedFile.getName();
            File target = new File(Utils.getSafeStorageContext(context).getFilesDir(), name);
            copyFile(stagedFile, target);
            String key = FileUtils.getCustomFilePrefKey(name);
            if (key != null) getPrefs().edit().putString(key, target.getAbsolutePath()).apply();
        }

        private void applySettingsAfterRestore(@NonNull Context context) {
            // Required to update the timer list.
            getDataModel().loadTimers();

            // Required to update the tab to display.
            getUiDataModel().updateActiveTabs();
            getUiDataModel().applyDefaultTabPreference();

            // Required to start/stop the foreground notification
            if (SettingsDAO.isForegroundServiceEnabled(getPrefs())) {
                ContextCompat.startForegroundService(context, new Intent(context, KeepAliveService.class));
            } else {
                Utils.stopService(context, KeepAliveService.class);
            }

            // Required to update the tiles
            if (SdkUtils.isAtLeastAndroid7()) {
                TileService.requestListeningState(context, new ComponentName(context, AlarmTileService.class));
                TileService.requestListeningState(context, new ComponentName(context, TimerTileService.class));
                TileService.requestListeningState(context, new ComponentName(context, StopwatchTileService.class));
            }
        }

    }

}
