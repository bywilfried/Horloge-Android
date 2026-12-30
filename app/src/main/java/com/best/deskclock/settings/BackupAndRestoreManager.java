/*
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.best.deskclock.settings;

import static android.media.AudioManager.STREAM_ALARM;
import static com.best.deskclock.data.CustomRingtoneDAO.NEXT_RINGTONE_ID;
import static com.best.deskclock.data.CustomRingtoneDAO.RINGTONE_IDS;
import static com.best.deskclock.data.CustomRingtoneDAO.RINGTONE_TITLE;
import static com.best.deskclock.data.CustomRingtoneDAO.RINGTONE_URI;
import static com.best.deskclock.data.SettingsDAO.KEY_SELECTED_ALARM_RINGTONE_URI;
import static com.best.deskclock.settings.PreferencesDefaultValues.DEFAULT_ALARM_BACKGROUND_IMAGE;
import static com.best.deskclock.settings.PreferencesDefaultValues.DEFAULT_ALARM_FEATURES_TO_DISPLAY;
import static com.best.deskclock.settings.PreferencesDefaultValues.DEFAULT_BLUR_INTENSITY;
import static com.best.deskclock.settings.PreferencesDefaultValues.DEFAULT_MATH_HARDNESS_LEVEL;
import static com.best.deskclock.settings.PreferencesDefaultValues.DEFAULT_TIMER_FEATURES_TO_DISPLAY;
import static com.best.deskclock.settings.PreferencesKeys.*;

import android.annotation.SuppressLint;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.net.Uri;
import android.text.TextUtils;

import androidx.annotation.NonNull;

import com.best.deskclock.BuildConfig;
import com.best.deskclock.R;
import com.best.deskclock.alarms.AlarmStateManager;
import com.best.deskclock.data.SettingsDAO;
import com.best.deskclock.data.Timer;
import com.best.deskclock.data.Weekdays;
import com.best.deskclock.ringtone.SpotifySound;
import com.best.deskclock.ringtone.StreamSound;
import com.best.deskclock.ringtone.SpotifyRemoteSettings;
import com.best.deskclock.provider.Alarm;
import com.best.deskclock.provider.AlarmInstance;
import com.best.deskclock.provider.ClockContract;
import com.best.deskclock.utils.AlarmUtils;
import com.best.deskclock.utils.CategoryUtils;
import com.best.deskclock.utils.LogUtils;
import com.best.deskclock.utils.RingtoneUtils;
import com.best.deskclock.utils.Utils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/**
 * This class lists all settings that can be backed up or restored.
 */
public class BackupAndRestoreManager {

    public static boolean isRestoringBackupOrIsResettingApp = false;
    public static boolean appNeedsRestart = false;

    /**
     * Read and export values in SharedPreferences to a file.
     */
    public static void settingsToJsonStream(@NonNull Context context, @NonNull SharedPreferences prefs, @NonNull Map<String, ?> settings,
                                            @NonNull OutputStream out, @NonNull JSONArray customRingtones) throws JSONException, IOException {

        Map<String, Boolean> booleans = new HashMap<>();
        Map<String, String> strings = new HashMap<>();
        Map<String, Integer> ints = new HashMap<>();
        Map<String, Long> longs = new HashMap<>();
        JSONObject stringSets = new JSONObject();
        JSONObject floats = new JSONObject();
        Set<String> visibleTabs = SettingsDAO.getVisibleTabs(prefs);
        Set<String> alarmFeatures = prefs.getStringSet(KEY_ALARM_FEATURES_TO_DISPLAY, DEFAULT_ALARM_FEATURES_TO_DISPLAY);
        Set<String> timerFeatures = prefs.getStringSet(KEY_TIMER_FEATURES_TO_DISPLAY, DEFAULT_TIMER_FEATURES_TO_DISPLAY);
        Set<String> timerIds = prefs.getStringSet(TIMER_IDS, Collections.emptySet());
        Set<String> timerCategoryIds = prefs.getStringSet(TIMER_CATEGORY_IDS, Collections.emptySet());

        for (Map.Entry<String, ?> entry : settings.entrySet()) {
            if (entry.getKey() != null) {
                String key = entry.getKey();
                // Custom ringtone references are stored separately and remapped on restore.
                // Also, exclude keys related to images and fonts from the JSON backup. The physical files for these preferences are saved
                // directly within the ZIP archive.
                // Finally, exclude the essential permissions key, as it reflects the current system state and should not be saved,
                // restored, or reset like other preferences.
                if (key.equals(RINGTONE_IDS)
                    || key.equals(KEY_GENERAL_FONT)
                    || key.startsWith(RINGTONE_URI)
                    || key.equals(NEXT_RINGTONE_ID)
                    || key.startsWith(RINGTONE_TITLE)
                    || key.equals(KEY_SELECTED_ALARM_RINGTONE_URI)
                    || key.equals(KEY_ALARM_FONT)
                    || key.equals(KEY_ALARM_BACKGROUND_IMAGE)
                    || key.equals(KEY_TIMER_DURATION_FONT)
                    || key.equals(KEY_TIMER_BACKGROUND_IMAGE)
                    || key.equals(KEY_SW_FONT)
                    || key.equals(KEY_DIGITAL_CLOCK_FONT)
                    || key.equals(KEY_SCREENSAVER_DIGITAL_CLOCK_FONT)
                    || key.equals(KEY_SCREENSAVER_BACKGROUND_IMAGE)
                    || key.equals(KEY_ESSENTIAL_PERMISSIONS_GRANTED)
                    || key.equals("spotify_client")) {
                    continue;
                }

                if (entry.getValue() instanceof Boolean) {
                    booleans.put(entry.getKey(), prefs.getBoolean(entry.getKey(), (Boolean) entry.getValue()));
                } else if (entry.getValue() instanceof String) {
                    strings.put(entry.getKey(), prefs.getString(entry.getKey(), (String) entry.getValue()));
                } else if (entry.getValue() instanceof Integer) {
                    int value = prefs.getInt(entry.getKey(), (Integer) entry.getValue());
                    // Always save the timers in the Reset state
                    if (key.startsWith(STATE)) {
                        value = Timer.State.RESET.getValue();
                    }

                    ints.put(entry.getKey(), value);
                } else if (entry.getValue() instanceof Long) {
                    longs.put(entry.getKey(), prefs.getLong(entry.getKey(), (Long) entry.getValue()));
                } else if (entry.getValue() instanceof Set<?> set) {
                    if (!key.equals(KEY_VISIBLE_TABS) && !key.equals(TIMER_IDS) && !key.equals(TIMER_CATEGORY_IDS)) {
                        stringSets.put(key, new JSONArray(set));
                    }
                } else if (entry.getValue() instanceof Float value) {
                    floats.put(key, value.doubleValue());
                }
            }
        }

        JSONObject jsonObject = new JSONObject();

        // Header
        JSONObject header = new JSONObject();

        header.put("packageName", context.getPackageName());
        header.put("versionName", BuildConfig.VERSION_NAME);
        header.put("versionCode", BuildConfig.VERSION_CODE);

        SimpleDateFormat jsonDateFormat = new SimpleDateFormat("yyyy_MM_dd_HH-mm-ss", Locale.US);
        header.put("backupDate", jsonDateFormat.format(new Date()));

        jsonObject.put("Header", header);
        header.put("formatVersion", 2);
        jsonObject.put("String set settings", stringSets);
        jsonObject.put("Float settings", floats);
        jsonObject.put("Custom ringtones", customRingtones);
        JSONArray mediaFiles = new JSONArray();
        for (String key : new String[]{KEY_GENERAL_FONT, KEY_ALARM_FONT, KEY_ALARM_BACKGROUND_IMAGE,
                KEY_TIMER_DURATION_FONT, KEY_TIMER_BACKGROUND_IMAGE, KEY_SW_FONT, KEY_DIGITAL_CLOCK_FONT,
                KEY_SCREENSAVER_DIGITAL_CLOCK_FONT, KEY_SCREENSAVER_BACKGROUND_IMAGE}) {
            String path = prefs.getString(key, null);
            if (!TextUtils.isEmpty(path)) mediaFiles.put(new File(path).getName());
        }
        jsonObject.put("Media files", mediaFiles);
        JSONObject spotify = new JSONObject();
        spotify.put("clientId", SpotifyRemoteSettings.clientId(context));
        spotify.put("afterAlarm", SpotifyRemoteSettings.afterAlarm(context));
        spotify.put("keepVolume", SpotifyRemoteSettings.keepVolume(context));
        jsonObject.put("Spotify settings", spotify);

        // Convert the Map of booleans to a JSONObject
        jsonObject.put("Boolean settings", convertMapToJsonObject(booleans));

        // Convert the Map of strings to a JSONObject
        jsonObject.put("String settings", convertMapToJsonObject(strings));

        // Convert the Map of integers to a JSONObject
        jsonObject.put("Integer settings", convertMapToJsonObject(ints));

        // Convert the Map of longs to a JSONObject
        jsonObject.put("Long settings", convertMapToJsonObject(longs));

        // Convert the Map of visible tabs to a JSONArray
        jsonObject.put("Visible tabs", new JSONArray(visibleTabs));

        // Convert the Map of alarm features to display in the editing panel to a JSONArray
        jsonObject.put("Alarm features", new JSONArray(alarmFeatures));

        // Convert the Map of timer features to display in the editing panel to a JSONArray
        jsonObject.put("Timer features", new JSONArray(timerFeatures));

        // Convert the Map of timers IDs to a JSONArray
        jsonObject.put("Timers IDs", new JSONArray(timerIds));

        // Convert the Map of timers category IDs to a JSONArray
        jsonObject.put("Timers category IDs", new JSONArray(timerCategoryIds));

        // Convert the alarms to a JSONArray
        JSONArray alarmsArray = new JSONArray();
        JSONArray alarmsWithDateArray = new JSONArray();
        JSONArray categoriesArray = new JSONArray();
        LinkedHashMap<Long, String> categories = Alarm.getCategories(context.getContentResolver());

        for (Map.Entry<Long, String> entry : categories.entrySet()) {
            JSONObject categoryObject = new JSONObject();
            categoryObject.put("id", entry.getKey());
            categoryObject.put("name", entry.getValue());
            categoriesArray.put(categoryObject);
        }

        jsonObject.put("Alarm categories", categoriesArray);

        List<Alarm> alarms = Alarm.getAlarms(context.getContentResolver(), null);
        for (Alarm alarm : alarms) {
            JSONObject alarmObject = new JSONObject();

            alarmObject.put("id", alarm.id);
            alarmObject.put("accentColor", alarm.accentColor);
            alarmObject.put("enabled", alarm.enabled);
            alarmObject.put("hour", alarm.hour);
            alarmObject.put("minutes", alarm.minutes);
            alarmObject.put("vibrate", alarm.vibrate);
            alarmObject.put("vibrationPattern", alarm.vibrationPattern);
            alarmObject.put("flash", alarm.flash);
            alarmObject.put("daysOfWeek", alarm.daysOfWeek.getBits());
            alarmObject.put("label", alarm.label);
            alarmObject.put("syncByLabel", alarm.syncByLabel);
            alarmObject.put("alert", alarm.alert);
            if (alarm.getRememberedSpotifyConfig() != null) {
                alarmObject.put("spotifyConfig", alarm.getRememberedSpotifyConfig().toString());
            }
            if (alarm.getRememberedStreamConfig() != null) {
                alarmObject.put("streamConfig", alarm.getRememberedStreamConfig().toString());
            }
            alarmObject.put("deleteAfterUse", alarm.deleteAfterUse);
            alarmObject.put("autoSilenceDuration", alarm.autoSilenceDuration);
            alarmObject.put("snoozeDuration", alarm.snoozeDuration);
            alarmObject.put("missedAlarmRepeatLimit", alarm.missedAlarmRepeatLimit);
            alarmObject.put("crescendoDuration", alarm.crescendoDuration);
            alarmObject.put("alarmVolume", alarm.alarmVolume);
            alarmObject.put("manualSortOrder", alarm.manualSortOrder);
            alarmObject.put("pauseStartDate", alarm.pauseStartDate);
            alarmObject.put("pauseEndDate", alarm.pauseEndDate);
            alarmObject.put("backgroundImage", alarm.backgroundImage);
            alarmObject.put("blurIntensity", alarm.blurIntensity);
            alarmObject.put("mathHardnessLevel", alarm.mathHardnessLevel);
            alarmObject.put("lock", alarm.lock);
            alarmObject.put("timeZone", alarm.timeZone);
            alarmObject.put("taskName", alarm.taskName);
            alarmObject.put("taskUrl", alarm.taskUrl);
            alarmObject.put("disableDND", alarm.disableDND);

            JSONArray categoryIdsArray = new JSONArray();
            if (alarm.categoryIds != null) {
                for (long id : alarm.categoryIds) {
                    categoryIdsArray.put(id);
                }
            } else {
                categoryIdsArray.put(CategoryUtils.DEFAULT_CATEGORY_ID);
            }
            alarmObject.put("categoryIds", categoryIdsArray);

            if (alarm.daysOfWeek.isRepeating() || !alarm.isSpecifiedDate()) {
                alarmsArray.put(alarmObject);
            } else {
                alarmObject.put("year", alarm.year);
                alarmObject.put("month", alarm.month);
                alarmObject.put("day", alarm.day);

                alarmsWithDateArray.put(alarmObject);
            }
        }

        jsonObject.put("Alarms", alarmsArray);

        jsonObject.put("Alarms with specified date", alarmsWithDateArray);

        out.write(jsonObject.toString(4).getBytes(StandardCharsets.UTF_8));

        out.flush();
    }

    /**
     * Helper method to convert a Map to JSONObject.
     */
    @NonNull
    private static JSONObject convertMapToJsonObject(@NonNull Map<String, ?> map) throws JSONException {
        JSONObject jsonObject = new JSONObject();
        for (Map.Entry<String, ?> entry : map.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Boolean) {
                jsonObject.put(entry.getKey(), value);
            } else if (value instanceof String) {
                jsonObject.put(entry.getKey(), value);
            } else if (value instanceof Integer) {
                jsonObject.put(entry.getKey(), value);
            } else if (value instanceof Long) {
                jsonObject.put(entry.getKey(), value);
            } else if (value instanceof Set<?> set) {
                if (!set.isEmpty() && set.iterator().next() instanceof String) {
                    jsonObject.put(entry.getKey(), new JSONArray(set));
                } else {
                    LogUtils.w("Expected Set<String>, but got: " + set.getClass().getName());
                }
            }
        }
        return jsonObject;
    }

    /**
     * Read and apply values to restore in SharedPreferences.
     */
    @SuppressLint("ApplySharedPref")
    public static void readJson(@NonNull Context context, @NonNull SharedPreferences prefs, @NonNull InputStream inputStream, @NonNull Map<String, Uri> ringtoneFiles, @NonNull RestoreReport report)
        throws IOException, JSONException {

        SharedPreferences.Editor editor = prefs.edit();

        // Exclude keys corresponding to custom ringtones and the selected alarm ringtone, as this causes bugs for alarms.
        // Next, exclude keys related to images and fonts because they are not stored in the JSON. They will be updated dynamically later
        // if the corresponding files are found in the ZIP archive.
        // Finally, exclude the essential permissions key, as it reflects the current system state and should not be saved, restored,
        // or reset like other preferences.
        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            String key = entry.getKey();

            if (!key.equals(KEY_GENERAL_FONT)
                && !key.startsWith(RINGTONE_URI)
                && !key.equals(RINGTONE_IDS)
                && !key.equals(NEXT_RINGTONE_ID)
                && !key.startsWith(RINGTONE_TITLE)
                && !key.equals(KEY_SELECTED_ALARM_RINGTONE_URI)
                && !key.equals(KEY_ALARM_FONT)
                && !key.equals(KEY_ALARM_BACKGROUND_IMAGE)
                && !key.equals(KEY_TIMER_DURATION_FONT)
                && !key.equals(KEY_TIMER_BACKGROUND_IMAGE)
                && !key.equals(KEY_SW_FONT)
                && !key.equals(KEY_DIGITAL_CLOCK_FONT)
                && !key.equals(KEY_SCREENSAVER_DIGITAL_CLOCK_FONT)
                && !key.equals(KEY_SCREENSAVER_BACKGROUND_IMAGE)
                && !key.equals(KEY_ESSENTIAL_PERMISSIONS_GRANTED)
            ) {
                editor.remove(key);
            }
        }

        JSONObject jsonObject = readBackupJson(inputStream);
        JSONArray expectedMedia = jsonObject.optJSONArray("Media files");
        if (expectedMedia != null) for (int i = 0; i < expectedMedia.length(); i++) {
            String name = expectedMedia.getString(i);
            File file = new File(Utils.getSafeStorageContext(context).getFilesDir(), name);
            if (!file.isFile() || file.length() == 0) report.missingFile(name);
        }
        Map<String, Uri> restoredRingtones = new HashMap<>();
        if (jsonObject.has("Custom ringtones")) {
            for (String id : prefs.getStringSet(RINGTONE_IDS, Collections.emptySet())) {
                editor.remove(RINGTONE_URI + id).remove(RINGTONE_TITLE + id);
            }
            Set<String> ids = new HashSet<>();
            long next = 0;
            JSONArray custom = jsonObject.getJSONArray("Custom ringtones");
            for (int i = 0; i < custom.length(); i++) {
                JSONObject item = custom.getJSONObject(i);
                long id = item.getLong("id");
                Uri restored = ringtoneFiles.get(item.getString("file"));
                if (restored == null || !RingtoneUtils.isRingtoneUriReadable(context, restored)) {
                    report.missingFile(item.getString("title"));
                    continue;
                }
                String key = Long.toString(id);
                ids.add(key);
                next = Math.max(next, id + 1);
                editor.putString(RINGTONE_URI + key, restored.toString());
                editor.putString(RINGTONE_TITLE + key, item.getString("title"));
                restoredRingtones.put(item.getString("uri"), restored);
            }
            editor.putStringSet(RINGTONE_IDS, ids);
            editor.putLong(NEXT_RINGTONE_ID, next);
        } else {
            // Legacy backups did not contain custom audio files. Keep the existing library.
            for (String id : prefs.getStringSet(RINGTONE_IDS, Collections.emptySet())) {
                String value = prefs.getString(RINGTONE_URI + id, null);
                if (value != null && RingtoneUtils.isRingtoneUriReadable(context, Uri.parse(value))) restoredRingtones.put(value, Uri.parse(value));
            }
        }

        JSONObject spotify = jsonObject.optJSONObject("Spotify settings");
        if (spotify != null) {
            SpotifyRemoteSettings.restoreBackupSettings(context, spotify.getString("clientId"),
                spotify.getInt("afterAlarm"), spotify.getBoolean("keepVolume"));
        }
        JSONObject sets = jsonObject.optJSONObject("String set settings");
        if (sets != null) for (Iterator<String> it = sets.keys(); it.hasNext();) {
            String key = it.next();
            if (key.equals(RINGTONE_IDS)) continue;
            JSONArray array = sets.getJSONArray(key);
            Set<String> values = new HashSet<>();
            for (int i = 0; i < array.length(); i++) values.add(array.getString(i));
            editor.putStringSet(key, values);
        }
        JSONObject floats = jsonObject.optJSONObject("Float settings");
        if (floats != null) for (Iterator<String> it = floats.keys(); it.hasNext();) {
            String key = it.next();
            editor.putFloat(key, (float) floats.getDouble(key));
        }

        JSONObject booleans = jsonObject.getJSONObject("Boolean settings");
        for (Iterator<String> it = booleans.keys(); it.hasNext(); ) {
            String key = it.next();
            boolean value = booleans.getBoolean(key);
            editor.putBoolean(key, value);
        }

        JSONObject strings = jsonObject.getJSONObject("String settings");
        for (Iterator<String> it = strings.keys(); it.hasNext(); ) {
            String key = it.next();
            String value = strings.getString(key);

            if (isRingtoneKey(key)) {
                Uri fallback = KEY_DEFAULT_ALARM_RINGTONE.equals(key)
                    ? RingtoneUtils.DEFAULT_ALARM_RINGTONE_URI
                    : RingtoneUtils.getResourceUri(context, R.raw.timer_expire);
                String title = KEY_DEFAULT_ALARM_RINGTONE.equals(key) ? context.getString(R.string.restore_default_alarm_sound)
                    : KEY_TIMER_RINGTONE.equals(key) ? context.getString(R.string.restore_default_timer_sound)
                    : context.getString(R.string.restore_timer_sound, strings.optString(LABEL + key.substring(TIMER_RINGTONE.length()), key.substring(TIMER_RINGTONE.length())));
                editor.putString(key, restoreSound(context, Uri.parse(value), restoredRingtones, fallback, true, report, title).toString());
            } else if (!key.equals("spotify_client")) {
                editor.putString(key, value);
            }
        }

        JSONObject integers = jsonObject.getJSONObject("Integer settings");
        for (Iterator<String> it = integers.keys(); it.hasNext(); ) {
            String key = it.next();
            int value = integers.getInt(key);
            editor.putInt(key, value);
        }

        JSONObject longs = jsonObject.getJSONObject("Long settings");
        for (Iterator<String> it = longs.keys(); it.hasNext(); ) {
            String key = it.next();
            long value = longs.getLong(key);
            editor.putLong(key, value);
        }

        if (jsonObject.has("Visible tabs")) {
            JSONArray visibleTabsArray = jsonObject.getJSONArray("Visible tabs");
            Set<String> visibleTabs = new HashSet<>();
            for (int i = 0; i < visibleTabsArray.length(); i++) {
                visibleTabs.add(visibleTabsArray.getString(i));
            }
            editor.putStringSet(KEY_VISIBLE_TABS, visibleTabs);
        }

        if (jsonObject.has("Alarm features")) {
            JSONArray alarmFeaturesArray = jsonObject.getJSONArray("Alarm features");
            Set<String> alarmFeatures = new HashSet<>();
            for (int i = 0; i < alarmFeaturesArray.length(); i++) {
                alarmFeatures.add(alarmFeaturesArray.getString(i));
            }
            editor.putStringSet(KEY_ALARM_FEATURES_TO_DISPLAY, alarmFeatures);
        }

        if (jsonObject.has("Timer features")) {
            JSONArray timerFeaturesArray = jsonObject.getJSONArray("Timer features");
            Set<String> timerFeatures = new HashSet<>();
            for (int i = 0; i < timerFeaturesArray.length(); i++) {
                timerFeatures.add(timerFeaturesArray.getString(i));
            }
            editor.putStringSet(KEY_TIMER_FEATURES_TO_DISPLAY, timerFeatures);
        }

        if (jsonObject.has("Timers IDs")) {
            JSONArray timerIdsArray = jsonObject.getJSONArray("Timers IDs");
            Set<String> timerIds = new HashSet<>();
            for (int i = 0; i < timerIdsArray.length(); i++) {
                String id = timerIdsArray.getString(i);
                timerIds.add(id);
                // Restore timers as genuinely reset, not reset with an old countdown value.
                long length = longs.optLong(LENGTH + id, -1L);
                if (length >= 0) {
                    editor.putInt(STATE + id, Timer.State.RESET.getValue());
                    editor.putLong(TOTAL_LENGTH + id, length);
                    editor.putLong(REMAINING_TIME + id, length);
                    editor.remove(LAST_START_TIME + id).remove(LAST_WALL_CLOCK_TIME + id);
                }
            }
            editor.putStringSet(TIMER_IDS, timerIds);
        }

        if (jsonObject.has("Timers category IDs")) {
            JSONArray timerCategoryIdsArray = jsonObject.getJSONArray("Timers category IDs");
            Set<String> timerCategoryIds = new HashSet<>();
            long maxCategoryId = CategoryUtils.DEFAULT_CATEGORY_ID;

            for (int i = 0; i < timerCategoryIdsArray.length(); i++) {
                String idStr = timerCategoryIdsArray.getString(i);
                timerCategoryIds.add(idStr);
                try {
                    long id = Long.parseLong(idStr);
                    if (id > maxCategoryId) {
                        maxCategoryId = id;
                    }
                } catch (NumberFormatException ignored) {}
            }

            if (timerCategoryIds.isEmpty()) {
                editor.remove(TIMER_CATEGORY_IDS);
            } else {
                editor.putStringSet(TIMER_CATEGORY_IDS, timerCategoryIds);

                // Ensure the auto-increment counter never collides with an imported ID
                long currentNextId = longs.optLong(NEXT_TIMER_CATEGORY_ID, 1L);
                if (currentNextId <= maxCategoryId) {
                    editor.putLong(NEXT_TIMER_CATEGORY_ID, maxCategoryId + 1L);
                }
            }
        } else {
            editor.remove(TIMER_CATEGORY_IDS);
        }

        final ContentResolver contentResolver = context.getContentResolver();
        // Clear the alarm list before restoring to avoid adding duplicates
        final List<Alarm> alarms = Alarm.getAlarms(contentResolver, null);
        for (Alarm alarm : alarms) {
            AlarmStateManager.deleteAllInstances(context, prefs, alarm.id);
            Alarm.deleteAlarm(contentResolver, alarm.id);
        }

        // Delete all custom categories, preserving the default category.
        LinkedHashMap<Long, String> existingCategories = Alarm.getCategories(contentResolver);
        for (long categoryId : existingCategories.keySet()) {
            if (categoryId != CategoryUtils.DEFAULT_CATEGORY_ID) {
                Alarm.deleteCategory(contentResolver, categoryId);
            }
        }

        // Map original category IDs to newly created category IDs.
        // Custom category IDs may change during restoration because the database
        // automatically assigns new IDs when categories are inserted.
        Map<Long, Long> categoryIdMapping = new HashMap<>();
        categoryIdMapping.put(CategoryUtils.DEFAULT_CATEGORY_ID, CategoryUtils.DEFAULT_CATEGORY_ID);

        // Retrieve the default category ID saved in the backup.
        // It must be remapped because its original ID may change when the category is recreated in the database.
        String defaultCategoryId = strings.optString(KEY_DEFAULT_ALARM_CATEGORY, String.valueOf(CategoryUtils.DEFAULT_CATEGORY_ID));
        long previousDefaultCategoryId;
        try {
            previousDefaultCategoryId = Long.parseLong(defaultCategoryId);
        } catch (NumberFormatException ignored) {
            previousDefaultCategoryId = CategoryUtils.DEFAULT_CATEGORY_ID;
        }

        if (jsonObject.has("Alarm categories")) {
            JSONArray categoriesArray = jsonObject.getJSONArray("Alarm categories");

            for (int i = 0; i < categoriesArray.length(); i++) {
                JSONObject catObj = categoriesArray.getJSONObject(i);

                long oldId = catObj.optLong("id", -1);
                String name = catObj.optString("name", "");

                if (oldId == -1
                    || oldId == CategoryUtils.DEFAULT_CATEGORY_ID
                    || TextUtils.isEmpty(name)) {
                    continue;
                }

                ContentValues values = new ContentValues();
                values.put(ClockContract.CategoryColumns.NAME, name);

                Uri newUri = contentResolver.insert(ClockContract.CategoryColumns.CONTENT_URI, values);

                if (newUri != null) {
                    long newId = ContentUris.parseId(newUri);
                    categoryIdMapping.put(oldId, newId);
                } else {
                    throw new IOException("Could not restore alarm category: " + name);
                }
            }
        }

        // Restore the default category selection using its new database ID.
        // Otherwise, AlarmFragment could reference a non-existent category ID,
        // resulting in no selected category tab and an empty alarm list.
        Long restoredDefaultCategoryId = categoryIdMapping.get(previousDefaultCategoryId);

        editor.putString(KEY_DEFAULT_ALARM_CATEGORY, String.valueOf(restoredDefaultCategoryId != null
            ? restoredDefaultCategoryId
            : CategoryUtils.DEFAULT_CATEGORY_ID)
        );

        if (!editor.commit()) throw new IOException("Could not save restored preferences");

        if (jsonObject.has("Alarms")) {
            JSONArray alarmsArray = jsonObject.getJSONArray("Alarms");
            for (int i = 0; i < alarmsArray.length(); i++) {
                JSONObject alarmObject = alarmsArray.getJSONObject(i);
                restoreAlarm(context, prefs, contentResolver, alarmObject, false, categoryIdMapping, restoredRingtones, report);
            }
        }

        if (jsonObject.has("Alarms with specified date")) {
            JSONArray alarmsWithDateArray = jsonObject.getJSONArray("Alarms with specified date");
            for (int i = 0; i < alarmsWithDateArray.length(); i++) {
                JSONObject alarmObject = alarmsWithDateArray.getJSONObject(i);
                restoreAlarm(context, prefs, contentResolver, alarmObject, true, categoryIdMapping, restoredRingtones, report);
            }
        }

        // Migrate all system ringtones currently used by alarms to the device's protected storage
        RingtoneUtils.migrateSystemRingtonesToLocal(context);

        AlarmStateManager.updateNextAlarm(context);
    }

    /**
     * Restore alarm data.
     * If the alarm is enabled, a future instance will be scheduled.
     */
    private static void restoreAlarm(@NonNull Context context, @NonNull SharedPreferences prefs, @NonNull ContentResolver contentResolver,
                                     @NonNull JSONObject alarmObject, boolean hasSpecifiedDate,
                                     @NonNull Map<Long, Long> categoryIdMapping, @NonNull Map<String, Uri> restoredRingtones, @NonNull RestoreReport report) throws JSONException {

        AudioManager audioManager = context.getApplicationContext().getSystemService(AudioManager.class);

        long id = alarmObject.optLong("id", Utils.currentTimeMillis());
        boolean enabled = alarmObject.optBoolean("enabled", true);
        int hour = alarmObject.optInt("hour", 8);
        int minutes = alarmObject.optInt("minutes", 30);
        boolean vibrate = alarmObject.optBoolean("vibrate", SettingsDAO.areAlarmVibrationsEnabledByDefault(prefs));
        String vibrationPattern = alarmObject.optString("vibrationPattern", SettingsDAO.getVibrationPattern(prefs));
        boolean flash = alarmObject.optBoolean("flash", SettingsDAO.shouldTurnOnBackFlashForTriggeredAlarm(prefs));
        int daysOfWeek = alarmObject.optInt("daysOfWeek", 0);
        String label = alarmObject.optString("label", "");
        boolean syncAlarmByLabel = alarmObject.optBoolean("syncByLabel", false);
        String alert = alarmObject.optString("alert", RingtoneUtils.DEFAULT_ALARM_RINGTONE_URI.toString());
        boolean deleteAfterUse = alarmObject.optBoolean("deleteAfterUse", SettingsDAO.isOccasionalAlarmDeletedByDefault(prefs));
        int autoSilenceDuration = alarmObject.optInt("autoSilenceDuration", SettingsDAO.getAlarmTimeout(prefs));
        int snoozeDuration = alarmObject.optInt("snoozeDuration", SettingsDAO.getSnoozeLength(prefs));
        int missedAlarmRepeatLimit = alarmObject.optInt("missedAlarmRepeatLimit", SettingsDAO.getMissedAlarmRepeatLimit(prefs));
        int crescendoDuration = alarmObject.optInt("crescendoDuration", SettingsDAO.getAlarmVolumeCrescendoDuration(prefs));
        int alarmVolume = alarmObject.optInt("alarmVolume", audioManager.getStreamVolume(STREAM_ALARM));
        int manualSortOrder = alarmObject.optInt("manualSortOrder", 0);
        long pauseStartDate = alarmObject.optLong("pauseStartDate", 0);
        long pauseEndDate = alarmObject.optLong("pauseEndDate", 0);
        String oldBackgroundImage = alarmObject.optString("backgroundImage", DEFAULT_ALARM_BACKGROUND_IMAGE);
        String newBackgroundImage = DEFAULT_ALARM_BACKGROUND_IMAGE;
        int blurIntensity = alarmObject.optInt("blurIntensity", DEFAULT_BLUR_INTENSITY);
        String mathHardnessLevel = alarmObject.optString("mathHardnessLevel", DEFAULT_MATH_HARDNESS_LEVEL);
        boolean lock = alarmObject.optBoolean("lock", false);
        String timeZone = alarmObject.optString("timeZone", "");
        long[] categoryIds = new long[]{CategoryUtils.DEFAULT_CATEGORY_ID};
        JSONArray catIdsArray = alarmObject.optJSONArray("categoryIds");
        String taskName = alarmObject.optString("taskName", "");
        String taskUrl = alarmObject.optString("taskUrl", "");
        boolean disableDND = alarmObject.optBoolean("disableDND", false);

        TimeZone tz = TextUtils.isEmpty(timeZone) ? TimeZone.getDefault() : TimeZone.getTimeZone(timeZone);

        if (catIdsArray != null && catIdsArray.length() > 0) {
            List<Long> mappedIds = new ArrayList<>();

            for (int i = 0; i < catIdsArray.length(); i++) {
                long oldId = catIdsArray.optLong(i, CategoryUtils.DEFAULT_CATEGORY_ID);

                mappedIds.add(categoryIdMapping.getOrDefault(oldId, CategoryUtils.DEFAULT_CATEGORY_ID));
            }

            if (!mappedIds.isEmpty()) {
                categoryIds = new long[mappedIds.size()];
                for (int i = 0; i < mappedIds.size(); i++) {
                    categoryIds[i] = mappedIds.get(i);
                }
            }
        }

        if (!TextUtils.isEmpty(oldBackgroundImage)) {
            String fileName = new File(oldBackgroundImage).getName();
            final Context safeContext = Utils.getSafeStorageContext(context);
            File background = new File(safeContext.getFilesDir(), fileName);
            if (background.isFile() && background.length() > 0) newBackgroundImage = background.getAbsolutePath();
            else report.missingFile(fileName);
        }

        // If the pause is in the past during a restore, remove it.
        if (pauseEndDate > 0 && AlarmUtils.isPauseExpired(pauseEndDate, tz)) {
            pauseStartDate = 0;
            pauseEndDate = 0;
        }

        Uri defaultSound = RingtoneUtils.DEFAULT_ALARM_RINGTONE_URI;
        String description = context.getString(R.string.restore_alarm_sound, TextUtils.isEmpty(label)
            ? String.format(Locale.getDefault(), "%02d:%02d", hour, minutes) : label + " " + String.format(Locale.getDefault(), "%02d:%02d", hour, minutes));
        String alarmRingtone = restoreSound(context, Uri.parse(alert), restoredRingtones, defaultSound, true, report, description).toString();

        Alarm restoredAlarm;

        int year;
        int month;
        int day;

        if (hasSpecifiedDate) {
            year = alarmObject.getInt("year");
            month = alarmObject.getInt("month");
            day = alarmObject.getInt("day");
        } else {
            Calendar calendar = Calendar.getInstance(tz);
            year = calendar.get(Calendar.YEAR);
            month = calendar.get(Calendar.MONTH);
            day = calendar.get(Calendar.DAY_OF_MONTH);
        }

        restoredAlarm = new Alarm(id, enabled, year, month, day, hour, minutes, vibrate, vibrationPattern, flash,
            Weekdays.fromBits(daysOfWeek), label, syncAlarmByLabel, alarmRingtone, deleteAfterUse, autoSilenceDuration, snoozeDuration,
            missedAlarmRepeatLimit, crescendoDuration, alarmVolume, manualSortOrder, pauseStartDate, pauseEndDate, newBackgroundImage,
            blurIntensity, mathHardnessLevel, lock, timeZone, categoryIds, taskName, taskUrl, disableDND);

        Uri remembered = Uri.parse(alarmObject.optString("spotifyConfig", ""));
        if (SpotifySound.target(remembered) != null) {
            restoredAlarm.spotifyConfig = restoreSound(context, remembered, restoredRingtones, defaultSound, true, report, description);
        }
        Uri rememberedStream = Uri.parse(alarmObject.optString("streamConfig", ""));
        if (StreamSound.target(rememberedStream) != null) {
            restoredAlarm.streamConfig = restoreSound(context, rememberedStream, restoredRingtones, defaultSound, true, report, description);
        } else if (StreamSound.isStream(rememberedStream)) {
            report.missingSound(description, "Internet");
        }
        restoredAlarm.accentColor = alarmObject.optInt("accentColor", 0);
        restoredAlarm.addAlarm(contentResolver);
        if (restoredAlarm.id < 0) throw new IllegalStateException("Failed to restore alarm");

        if (restoredAlarm.enabled) {
            AlarmInstance alarmInstance = restoredAlarm.createInstanceAfter(Calendar.getInstance(restoredAlarm.getTimeZone()));
            alarmInstance.addInstance(contentResolver);
            if (alarmInstance.mId < 0) throw new IllegalStateException("Failed to restore alarm instance");
            AlarmStateManager.registerInstance(context, prefs, alarmInstance, false);
            LogUtils.i("BackupAndRestoreManager scheduled alarm instance: %s", alarmInstance);
        }
    }

    /**
     * @return {@code true} if a key matches a ringtone key. {@code false} otherwise.
     */
    private static boolean isRingtoneKey(@NonNull String key) {
        return KEY_TIMER_RINGTONE.equals(key) || key.startsWith(TIMER_RINGTONE) || KEY_DEFAULT_ALARM_RINGTONE.equals(key);
    }

    private static Uri restoreSound(Context context, Uri original, Map<String, Uri> restoredRingtones,
                                    Uri fallback, boolean allowSilent, RestoreReport report, String description) {
        if (original == null) { report.missingSound(description, ""); return fallback; }
        Uri defaultTimerSound = RingtoneUtils.getResourceUri(context, R.raw.timer_expire);
        if (defaultTimerSound.equals(fallback)) {
            original = RingtoneUtils.normalizeTimerRingtoneUri(original, defaultTimerSound);
        }
        if (StreamSound.isStream(original)) {
            String target = StreamSound.target(original);
            if (target == null) { report.missingSound(description, "Internet"); return fallback; }
            Uri storedLocal = StreamSound.local(original);
            Uri local = (StreamSound.isStream(storedLocal) || SpotifySound.isSpotify(storedLocal)) ? fallback
                : restoreSound(context, storedLocal, restoredRingtones, fallback, false, report, description);
            return StreamSound.encode(target, local, StreamSound.afterAlarm(original), StreamSound.keepVolume(original));
        }
        if (SpotifySound.isSpotify(original)) {
            String target = SpotifySound.target(original);
            if (target == null) {
                report.missingSound(description, "Spotify"); return fallback;
            }
            Uri storedLocal = SpotifySound.local(original);
            Uri local = (SpotifySound.isSpotify(storedLocal) || StreamSound.isStream(storedLocal)) ? fallback
                : restoreSound(context, storedLocal, restoredRingtones, fallback, false, report, description);
            return SpotifySound.encodeTarget(target, SpotifySound.shuffle(original), local,
                SpotifySound.afterAlarm(context, original), SpotifySound.keepVolume(context, original));
        }
        if (RingtoneUtils.RINGTONE_SILENT.equals(original)) return allowSilent ? original : fallback;
        if (RingtoneUtils.isRandomRingtone(original)) return original;
        if (RingtoneUtils.isRandomCustomRingtone(original)) {
            if (!restoredRingtones.isEmpty()) return original;
            report.missingSound(description, original.toString()); return fallback;
        }
        Uri mapped = restoredRingtones.get(original.toString());
        if (mapped != null && RingtoneUtils.isRingtoneUriReadable(context, mapped)) return mapped;
        if (RingtoneUtils.DEFAULT_ALARM_RINGTONE_URI.equals(original)) return original;
        if ((RingtoneUtils.isSystemRingtone(original) || ContentResolver.SCHEME_ANDROID_RESOURCE.equals(original.getScheme()))
            && RingtoneUtils.isRingtoneUriReadable(context, original)) return original;
        report.missingSound(description, original.toString());
        return fallback;
    }

    private static JSONObject readBackupJson(InputStream inputStream) throws IOException, JSONException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        StringBuilder json = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) json.append(line);
        return new JSONObject(json.toString());
    }

    /** Parse and check the archive metadata before any existing settings or files are removed. */
    public static void validateBackup(InputStream input, Set<String> archiveNames) throws IOException, JSONException {
        JSONObject json = readBackupJson(input);
        if (json.getJSONObject("Header").optInt("formatVersion", 1) > 2)
            throw new JSONException("Unsupported backup format");
        for (String group : new String[]{"Boolean settings", "String settings", "Integer settings", "Long settings",
                "Float settings", "String set settings"}) {
            JSONObject values = group.equals("Float settings") || group.equals("String set settings")
                ? json.optJSONObject(group) : json.getJSONObject(group);
            if (values == null) continue;
            for (Iterator<String> it = values.keys(); it.hasNext();) {
                String key = it.next();
                switch (group) {
                    case "Boolean settings" -> values.getBoolean(key);
                    case "String settings" -> values.getString(key);
                    case "Integer settings" -> values.getInt(key);
                    case "Long settings" -> values.getLong(key);
                    case "Float settings" -> values.getDouble(key);
                    case "String set settings" -> {
                        JSONArray array = values.getJSONArray(key);
                        for (int i = 0; i < array.length(); i++) array.getString(i);
                    }
                }
            }
        }
        for (String group : new String[]{"Visible tabs", "Alarm features", "Timer features", "Timers IDs", "Timers category IDs"}) {
            if (!json.has(group)) continue;
            JSONArray array = json.getJSONArray(group);
            for (int i = 0; i < array.length(); i++) {
                String value = array.getString(i);
                if (group.equals("Timers IDs")) Integer.parseInt(value);
                else if (group.equals("Timers category IDs")) Long.parseLong(value);
            }
        }
        json.getJSONArray("Alarms");
        for (String group : new String[]{"Alarms", "Alarms with specified date", "Alarm categories"}) {
            if (!json.has(group)) continue;
            JSONArray array = json.getJSONArray(group);
            for (int i = 0; i < array.length(); i++) {
                JSONObject alarm = array.getJSONObject(i);
                if (group.equals("Alarms with specified date")) {
                    alarm.getInt("year"); alarm.getInt("month"); alarm.getInt("day");
                }
            }
        }
        if (json.has("Spotify settings")) {
            JSONObject spotify = json.getJSONObject("Spotify settings");
            String id = spotify.getString("clientId");
            if (!id.isEmpty() && !id.matches("[0-9a-fA-F]{32}")) throw new JSONException("Invalid Spotify Client ID");
            int mode = spotify.getInt("afterAlarm");
            if (mode < 0 || mode > 2) throw new JSONException("Invalid Spotify playback mode");
            spotify.getBoolean("keepVolume");
        }
        if (json.has("Media files")) {
            JSONArray media = json.getJSONArray("Media files");
            for (int i = 0; i < media.length(); i++) {
                String name = media.getString(i);
                if (name.contains("/") || name.contains("\\") || name.equals(".") || name.equals(".."))
                    throw new JSONException("Invalid media filename");
            }
        }
        if (json.has("Custom ringtones")) {
            JSONArray custom = json.getJSONArray("Custom ringtones");
            Set<Long> ids = new HashSet<>();
            Set<String> files = new HashSet<>();
            for (int i = 0; i < custom.length(); i++) {
                JSONObject item = custom.getJSONObject(i);
                long id = item.getLong("id");
                String file = item.getString("file");
                if (id < 0 || id == Long.MAX_VALUE || !ids.add(id) || !files.add(file)
                    || !file.equals("custom_ringtone_" + id + ".audio"))
                    throw new JSONException("Invalid ringtone entry");
                item.getString("uri"); item.getString("title");
            }
        }
    }

}
