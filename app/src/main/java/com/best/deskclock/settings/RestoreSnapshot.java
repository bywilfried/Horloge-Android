// SPDX-License-Identifier: GPL-3.0-only
package com.best.deskclock.settings;

import static com.best.deskclock.settings.PreferencesKeys.FILE_SPECIFIC_ALARM_BACKGROUND;
import static com.best.deskclock.settings.PreferencesKeys.FILE_SYSTEM_RINGTONE;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.net.Uri;
import com.best.deskclock.alarms.AlarmStateManager;
import com.best.deskclock.provider.AlarmInstance;
import com.best.deskclock.provider.ClockContract;
import com.best.deskclock.utils.FileUtils;
import com.best.deskclock.utils.Utils;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Exact pre-import snapshot, independent of the export format and external audio availability. */
final class RestoreSnapshot {
    private final Context context;
    private final SharedPreferences preferences;
    private final SharedPreferences spotify;
    private final Map<String, ?> oldPreferences;
    private final Map<String, ?> oldSpotify;
    private final Map<Uri, List<ContentValues>> rows = new LinkedHashMap<>();
    private final Map<File, File> media = new LinkedHashMap<>();

    RestoreSnapshot(Context context, SharedPreferences preferences, File directory) throws IOException {
        this.context = context.getApplicationContext();
        this.preferences = preferences;
        spotify = context.getSharedPreferences("spotify_remote", Context.MODE_PRIVATE);
        oldPreferences = snapshotPreferences(preferences);
        oldSpotify = snapshotPreferences(spotify);
        ContentResolver resolver = context.getContentResolver();
        for (Uri table : new Uri[]{ClockContract.CategoryColumns.CONTENT_URI,
                ClockContract.AlarmsColumns.CONTENT_URI, ClockContract.InstancesColumns.CONTENT_URI}) {
            List<ContentValues> entries = new ArrayList<>();
            try (Cursor cursor = resolver.query(table, null, null, null, null)) {
                if (cursor == null) throw new IOException("Cannot snapshot " + table);
                while (cursor.moveToNext()) {
                    ContentValues values = new ContentValues();
                    DatabaseUtils.cursorRowToContentValues(cursor, values);
                    // ClockDatabaseHelper expects the alarm ID to be a Long, not a string.
                    values.put("_id", cursor.getLong(cursor.getColumnIndexOrThrow("_id")));
                    entries.add(values);
                }
            }
            rows.put(table, entries);
        }
        if (!directory.mkdir()) throw new IOException("Cannot create rollback directory");
        int index = 0;
        for (File file : mediaFiles()) {
            File snapshot = new File(directory, "media_" + index++);
            copy(file, snapshot);
            media.put(file, snapshot);
        }
    }

    private static Map<String, ?> snapshotPreferences(SharedPreferences prefs) {
        Map<String, Object> values = new HashMap<>();
        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            Object value = entry.getValue();
            values.put(entry.getKey(), value instanceof Set<?> set ? new HashSet<>(set) : value);
        }
        return values;
    }

    private Set<File> mediaFiles() {
        Set<File> files = new HashSet<>();
        for (File directory : new File[]{context.getFilesDir(), Utils.getSafeStorageContext(context).getFilesDir()}) {
            File[] listed = directory.listFiles();
            if (listed == null) continue;
            for (File file : listed) {
                String name = file.getName();
                if (file.isFile() && (FileUtils.getCustomFilePrefKey(name) != null
                    || name.startsWith(FILE_SPECIFIC_ALARM_BACKGROUND) || name.startsWith(FILE_SYSTEM_RINGTONE)
                    || (name.startsWith("restored_") && name.contains("_custom_ringtone_")))) files.add(file);
            }
        }
        return files;
    }

    /** Restore the old data and reschedule its alarm instances. */
    void rollback() throws IOException {
        ContentResolver resolver = context.getContentResolver();
        for (AlarmInstance instance : AlarmInstance.getInstances(resolver, null)) {
            AlarmStateManager.unregisterInstance(context, preferences, instance);
        }
        resolver.delete(ClockContract.InstancesColumns.CONTENT_URI, null, null);
        resolver.delete(ClockContract.AlarmsColumns.CONTENT_URI, null, null);
        resolver.delete(ClockContract.CategoryColumns.CONTENT_URI, null, null);

        // Delete media created by the failed import, then restore the original files.
        for (File file : mediaFiles()) {
            if (!media.containsKey(file) && !file.delete()) throw new IOException("Cannot remove imported media");
        }
        for (Map.Entry<File, File> item : media.entrySet()) copy(item.getValue(), item.getKey());
        restorePreferences(preferences, oldPreferences);
        restorePreferences(spotify, oldSpotify);

        for (Map.Entry<Uri, List<ContentValues>> table : rows.entrySet()) {
            for (ContentValues values : table.getValue()) {
                Uri inserted = resolver.insert(table.getKey(), values);
                if (inserted == null || ContentUris.parseId(inserted) < 0)
                    throw new IOException("Cannot restore database row");
            }
        }
        AlarmStateManager.fixAlarmInstances(context, preferences);
        AlarmStateManager.updateNextAlarm(context);
    }

    @SuppressWarnings("unchecked")
    private static void restorePreferences(SharedPreferences prefs, Map<String, ?> values) throws IOException {
        SharedPreferences.Editor editor = prefs.edit().clear();
        for (Map.Entry<String, ?> item : values.entrySet()) {
            String key = item.getKey();
            Object value = item.getValue();
            if (value instanceof String v) editor.putString(key, v);
            else if (value instanceof Boolean v) editor.putBoolean(key, v);
            else if (value instanceof Integer v) editor.putInt(key, v);
            else if (value instanceof Long v) editor.putLong(key, v);
            else if (value instanceof Float v) editor.putFloat(key, v);
            else if (value instanceof Set<?>) editor.putStringSet(key, (Set<String>) value);
        }
        if (!editor.commit()) throw new IOException("Cannot restore previous preferences");
    }

    private static void copy(File source, File target) throws IOException {
        try (FileInputStream input = new FileInputStream(source); FileOutputStream output = new FileOutputStream(target)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        }
    }
}
