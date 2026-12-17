// SPDX-License-Identifier: GPL-3.0-only

package com.best.deskclock.alarms;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;

import com.best.deskclock.provider.Alarm;
import com.best.deskclock.provider.AlarmInstance;
import com.best.deskclock.ringtone.StreamSound;
import com.best.deskclock.utils.AlarmUtils;

/**
 * Transparent activity that allows a web task to be launched from the notification before dismissing/snoozing the alarm.
 */
public class AlarmActionRoutingActivity extends Activity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final Intent intent = getIntent();

        // The firing notification's explicit dismiss button must honor the radio setting.
        // Use the ordinary alarm activity for the choice (and any math challenge).
        if (intent.getData() != null
            && intent.hasCategory(AlarmStateManager.ALARM_DISMISS_TAG)
            && intent.getIntExtra(AlarmStateManager.ALARM_STATE_EXTRA, -1) == AlarmInstance.DISMISSED_STATE) {
            long id = AlarmInstance.getId(intent.getData());
            AlarmInstance firing = AlarmInstance.getInstance(getContentResolver(), id);
            if (firing != null && firing.mAlarmState == AlarmInstance.FIRED_STATE
                && StreamSound.afterAlarm(firing.mRingtone) != StreamSound.STOP
                && AlarmKlaxon.canContinueStream(id)) {
                Intent show = AlarmInstance.createIntent(this, AlarmActivity.class, id);
                show.putExtra(AlarmActivity.EXTRA_DISMISS_STREAM, true);
                startActivity(show);
                finish();
                return;
            }
        }

        Intent broadcastIntent = new Intent(intent);
        broadcastIntent.setClass(this, AlarmStateManager.class);
        broadcastIntent.setFlags(Intent.FLAG_RECEIVER_FOREGROUND);
        sendBroadcast(broadcastIntent);

        if (intent.getData() != null) {
            long instanceId = AlarmInstance.getId(intent.getData());
            AlarmInstance instance = AlarmInstance.getInstance(getContentResolver(), instanceId);

            if (instance != null) {
                Alarm alarm = Alarm.getAlarm(getContentResolver(), instance.mAlarmId);
                if (alarm != null) {
                    AlarmUtils.launchTask(this, alarm);
                }
            }
        }

        finish();
    }
}

