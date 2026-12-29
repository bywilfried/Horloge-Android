/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.best.deskclock.alarms;

import static android.view.View.GONE;
import static android.view.View.VISIBLE;
import static com.best.deskclock.settings.PreferencesDefaultValues.VISIBLE_LOCK_ICON;
import static com.best.deskclock.settings.PreferencesDefaultValues.VISIBLE_SYNC_ALARM_ICON;
import static com.best.deskclock.settings.PreferencesDefaultValues.VISIBLE_TIME_ZONE_ICON;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.format.DateFormat;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.HapticFeedbackConstantsCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.best.deskclock.R;
import com.best.deskclock.data.Weekdays;
import com.best.deskclock.databinding.AlarmItemBinding;
import com.best.deskclock.provider.Alarm;
import com.best.deskclock.provider.AlarmInstance;
import com.best.deskclock.uidata.UiConfig;
import com.best.deskclock.utils.AlarmUtils;
import com.best.deskclock.utils.AnimatorUtils;
import com.best.deskclock.utils.RingtoneUtils;
import com.best.deskclock.utils.ThemeUtils;
import com.best.deskclock.utils.PersonalAccent;
import com.best.deskclock.utils.Utils;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * ViewHolder for alarm items.
 */
public class AlarmItemViewHolder extends RecyclerView.ViewHolder {

    public static final float CLOCK_ENABLED_ALPHA = 1f;
    public static final float CLOCK_DISABLED_ALPHA = 0.6f;
    private static long mLastClickTime = 0;


    public final AlarmItemBinding mBinding;

    private final Calendar mLocalCalendar = Calendar.getInstance();
    private final Context mContext;
    private final AlarmAdapter mAdapter;
    private AlarmItemHolder mItemHolder;

    public int mItemPosition = 0;
    public int mTotalCount = 0;

    public AlarmItemViewHolder(@NonNull AlarmItemBinding binding, @NonNull AlarmAdapter alarmAdapter) {
        super(binding.getRoot());

        mContext = binding.getRoot().getContext();
        mBinding = binding;
        mAdapter = alarmAdapter;

        UiConfig.Screen screen = mAdapter.getScreen();
        UiConfig.Haptics haptics = mAdapter.getHaptics();

        itemView.setOnClickListener(v -> {
            long elapsedRealtime = Utils.elapsedRealtime();

            if (elapsedRealtime - mLastClickTime >= Utils.MIN_CLICK_INTERVAL) {
                mLastClickTime = elapsedRealtime;
                mItemHolder.getAlarmTimeClickHandler().displayBottomSheetDialog(mItemHolder.item, false);
            }
        });

        // Clock handler
        mBinding.digitalClock.setOnClickListener(v -> {
            long elapsedRealtime = Utils.elapsedRealtime();

            if (elapsedRealtime - mLastClickTime >= Utils.MIN_CLICK_INTERVAL) {
                mLastClickTime = elapsedRealtime;
                mItemHolder.getAlarmTimeClickHandler().onClockClicked(mItemHolder.item);
            }
        });
        mBinding.digitalClock.setOnLongClickListener(v -> {
            v.getParent().requestDisallowInterceptTouchEvent(true);
            mItemHolder.getAlarmTimeClickHandler().onClockLongClicked(mItemHolder.item);
            return true;
        });

        // Sync icon handler
        mBinding.syncIcon.setOnClickListener(v ->
            mItemHolder.getAlarmTimeClickHandler().onIconClicked(mBinding.syncIcon, screen.metrics()));

        // Globe icon handler
        mBinding.globeIcon.setOnClickListener(v ->
            mItemHolder.getAlarmTimeClickHandler().onGlobeClicked(mItemHolder.item, mBinding.globeIcon, screen.metrics()));

        // Lock icon handler
        mBinding.lockIcon.setOnClickListener(v ->
            mItemHolder.getAlarmTimeClickHandler().onIconClicked(mBinding.lockIcon, screen.metrics()));

        // Preemptive dismiss button handler
        mBinding.preemptiveDismissButton.setBackground(ThemeUtils.pillRippleDrawable(mContext, screen.metrics(), Color.TRANSPARENT));
        mBinding.preemptiveDismissButton.setOnClickListener(v -> {
            final AlarmInstance alarmInstance = mItemHolder.getAlarmInstance();
            if (alarmInstance != null) {
                Utils.performHapticFeedback(v, haptics.isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);
                mItemHolder.getAlarmTimeClickHandler().dismissAlarmInstance(mItemHolder, alarmInstance);
            }
        });
    }

    public void applySettings() {
        UiConfig.Fonts currentFonts = mAdapter.getFonts();

        mBinding.preemptiveDismissButton.setTypeface(currentFonts.bold());
    }

    public AlarmItemHolder getItemHolder() {
        return mItemHolder;
    }

    public void bind(@NonNull final AlarmItemHolder itemHolder) {
        this.mItemHolder = itemHolder;
        final Alarm alarm = itemHolder.item;
        final AlarmInstance cachedNextInstance = AlarmVisualCache.getNextDismissedInstance(alarm.id);
        final AlarmInstance alarmInstance = cachedNextInstance != null
            ? cachedNextInstance
            : itemHolder.getAlarmInstance();

        bindExpressiveCardBackground();
        bindAlarmLabel(mContext, alarm);
        bindClock(alarm);
        bindSyncIcon(alarm);
        bindGlobeIcon(alarm);
        bindLockAlarm(alarm);
        bindOnOffSwitch(alarm);
        bindRepeatText(alarm, alarmInstance);
        bindNextAlarmOccurrence(alarm, alarmInstance);
        bindPreemptiveDismissButton(alarm, alarmInstance);
        bindAlphaAnimation(alarm);

        itemView.setContentDescription(mBinding.digitalClock.getText() + " " + alarm.getLabelOrDefault(mContext));
    }

    private void bindExpressiveCardBackground() {
        if (mAdapter == null) {
            return;
        }

        int position = getBindingAdapterPosition();
        if (position == RecyclerView.NO_POSITION) {
            return;
        }

        if (mItemHolder != null && PersonalAccent.normalize(mItemHolder.item.accentColor) != 0) {
            UiConfig.CardStyle style = PersonalAccent.cardStyle(mContext, mAdapter.getCardStyle());
            Drawable background = mAdapter.isUseExpressiveBackground()
                ? ThemeUtils.expressiveCardBackground(mContext, style, position, mAdapter.getItemCount())
                : ThemeUtils.cardBackground(mContext, style);
            itemView.setBackground(ThemeUtils.rippleDrawable(background, style.rippleColorPrimary()));
            mItemPosition = position;
            mTotalCount = mAdapter.getItemCount();
            return;
        }

        Drawable.ConstantState bgState;

        if (mAdapter.isUseExpressiveBackground()) {
            // Phone in portrait mode
            int totalCount = mAdapter.getItemCount();
            this.mItemPosition = position;
            this.mTotalCount = totalCount;

            if (totalCount <= 1) {
                bgState = mAdapter.getBgSingle();
            } else if (position == 0) {
                bgState = mAdapter.getBgTop();
            } else if (position == totalCount - 1) {
                bgState = mAdapter.getBgBottom();
            } else {
                bgState = mAdapter.getBgMiddle();
            }
        } else {
            // Tablet / Landscape
            bgState = mAdapter.getBgStandard();
        }

        if (bgState != null) {
            itemView.setBackground(bgState.newDrawable());
        }
    }

    private void bindAlarmLabel(@NonNull Context context, @NonNull Alarm alarm) {
        if (alarm.label == null || alarm.label.isEmpty()) {
            mBinding.alarmLabel.setVisibility(GONE);
            return;
        }

        Typeface typeface = alarm.enabled ? mAdapter.getFonts().bold() : mAdapter.getFonts().general();

        mBinding.alarmLabel.setTypeface(typeface);
        mBinding.alarmLabel.setText(alarm.label);
        mBinding.alarmLabel.setVisibility(VISIBLE);
        mBinding.alarmLabel.setContentDescription(context.getString(R.string.label_description) + " " + alarm.label);
    }

    private void bindOnOffSwitch(@NonNull Alarm alarm) {
        if (RingtoneUtils.RINGTONE_SILENT.equals(alarm.alert)) {
            mBinding.onOffButton.setThumbIconResource(R.drawable.ic_ringtone_silent_filled);
        } else {
            mBinding.onOffButton.setThumbIconResource(R.drawable.alarm_switch_thumb_icon);
        }

        mBinding.onOffButton.setOnCheckedChangeListener(null);
        mBinding.onOffButton.setChecked(alarm.enabled);
        mBinding.onOffButton.setOnCheckedChangeListener((compoundButton, checked) -> {
            mItemHolder.getAlarmTimeClickHandler().setAlarmEnabled(mItemHolder.item, checked);
            if (checked) {
                Utils.performHapticFeedback(
                    compoundButton, mAdapter.getHaptics().isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);

                compoundButton.postDelayed(() ->
                    Utils.performHapticFeedback(
                        compoundButton, mAdapter.getHaptics().isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY), 50);
            } else {
                Utils.performHapticFeedback(
                    compoundButton, mAdapter.getHaptics().isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY);
            }
        });
    }

    private void bindClock(@NonNull Alarm alarm) {
        boolean is24HourMode = mAdapter.is24HourFormat();
        CharSequence format12 = mAdapter.getFormat12();
        CharSequence format24 = mAdapter.getFormat24();
        Typeface alarmFont = mAdapter.getFonts().alarmClockFont() != null ? mAdapter.getFonts().alarmClockFont() : mAdapter.getFonts().bold();

        mBinding.digitalClock.configure(is24HourMode, format12, format24);

        mBinding.digitalClock.setTypeface(alarmFont);

        mBinding.digitalClock.setTime(alarm.hour, alarm.minutes);
    }

    private void bindSyncIcon(@NonNull Alarm alarm) {
        boolean isVisible = mAdapter.isStatusIconDisplayed(VISIBLE_SYNC_ALARM_ICON) && mAdapter.isAlarmSynced(alarm);
        mBinding.syncIcon.setVisibility(isVisible ? VISIBLE : GONE);
    }

    private void bindGlobeIcon(@NonNull Alarm alarm) {
        if (!mAdapter.isStatusIconDisplayed(VISIBLE_TIME_ZONE_ICON)) {
            mBinding.globeIcon.setVisibility(GONE);
            return;
        }

        TimeZone alarmTimeZone = alarm.getTimeZone();
        TimeZone defaultTimeZone = TimeZone.getDefault();

        long now = Utils.currentTimeMillis();
        int alarmOffset = alarmTimeZone.getOffset(now);
        int defaultOffset = defaultTimeZone.getOffset(now);

        mBinding.globeIcon.setVisibility(alarmOffset != defaultOffset ? VISIBLE : GONE);
    }

    private void bindLockAlarm(@NonNull Alarm alarm) {
        boolean isVisible = mAdapter.isStatusIconDisplayed(VISIBLE_LOCK_ICON) && alarm.lock;
        mBinding.lockIcon.setVisibility(isVisible ? VISIBLE : GONE);
    }

    private void bindRepeatText(@NonNull Alarm alarm, @Nullable AlarmInstance alarmInstance) {
        // Reset the recycled view before binding a different alarm.
        mBinding.daysOfWeek.setMaxLines(2);
        mBinding.daysOfWeek.setContentDescription(null);

        // Check if the alarm was recently dismissed to bypass the database synchronization delay.
        final boolean isRecentlyDismissed = AlarmVisualCache.isDismissed(alarm.id);
        final AlarmInstance recentlySnoozedInstance = AlarmVisualCache.getSnoozedAlarm(alarm.id);

        // Optimistic Snooze (Bypass database delay)
        if (recentlySnoozedInstance != null && !isRecentlyDismissed) {
            mBinding.daysOfWeek.setTypeface(mAdapter.getFonts().bold());
            mBinding.daysOfWeek.setText(mContext.getString(R.string.alarm_alert_snooze_until,
                AlarmUtils.getFormattedTime(mContext, recentlySnoozedInstance.getAlarmTime())));

        // Optimistic Dismiss
        } else if (isRecentlyDismissed) {
            if (alarmInstance != null && alarm.daysOfWeek.isRepeating()) {
                setRepeatingDaysDescription(alarm, alarmInstance);
            } else if (alarm.isSpecifiedDate()) {
                setSpecifiedDateDescription(alarm);
            } else {
                mLocalCalendar.setTimeZone(alarm.getTimeZone());
                mLocalCalendar.setTimeInMillis(Utils.currentTimeMillis());
                if (alarm.isTomorrow(mLocalCalendar)) {
                    setDaysOfWeekText(mContext.getString(R.string.alarm_tomorrow));
                } else {
                    setDaysOfWeekText(mContext.getString(R.string.alarm_today));
                }
            }

        // Standard fallbacks
        } else if (alarmInstance != null
            && mAdapter.getStateProvider().canPreemptivelyDismiss(alarm)
            && alarm.instanceState == AlarmInstance.SNOOZE_STATE) {
            mBinding.daysOfWeek.setTypeface(mAdapter.getFonts().bold());
            mBinding.daysOfWeek.setText(mContext.getString(R.string.alarm_alert_snooze_until,
                AlarmUtils.getFormattedTime(mContext, alarmInstance.getAlarmTime())));
        } else if (alarmInstance != null && alarm.daysOfWeek.isRepeating()) {
            setRepeatingDaysDescription(alarm, alarmInstance);
        } else if (alarm.isSpecifiedDate()) {
            setSpecifiedDateDescription(alarm);
        } else {
            setNonRepeatingDefaultDescription(alarm);
        }
    }

    private void bindNextAlarmOccurrence(@NonNull Alarm alarm, @Nullable AlarmInstance alarmInstance) {
        mBinding.digitalClock.applyUserPreferredTextSizeSp(48);
        if (!mAdapter.isNextAlarmOccurrenceDisplayed() || !alarm.enabled) {
            return;
        }

        final boolean recentlyDismissed = AlarmVisualCache.isDismissed(alarm.id);
        final AlarmInstance snoozedInstance = AlarmVisualCache.getSnoozedAlarm(alarm.id);
        if (recentlyDismissed) {
            alarmInstance = AlarmVisualCache.getNextDismissedInstance(alarm.id);
            if (alarmInstance == null && !alarm.daysOfWeek.isRepeating()) {
                return;
            }
        } else if (snoozedInstance != null) {
            alarmInstance = snoozedInstance;
        }

        Calendar now = Calendar.getInstance(alarm.getTimeZone());
        Calendar nextAlarmTime;
        if (alarmInstance != null && alarmInstance.mAlarmState <= AlarmInstance.SNOOZE_STATE
            && alarmInstance.getAlarmTime().after(now)) {
            nextAlarmTime = alarmInstance.getAlarmTime();
        } else if (alarm.daysOfWeek.isRepeating()) {
            // Do not display a dismissed or already ringing occurrence as the next execution.
            Calendar reference = alarmInstance != null && alarmInstance.getAlarmTime().after(now)
                ? alarmInstance.getAlarmTime() : now;
            nextAlarmTime = alarm.getNextAlarmTime(reference);
        } else if (alarmInstance == null && !recentlyDismissed) {
            // The instance may not be available yet while a newly enabled alarm is being saved.
            nextAlarmTime = alarm.getNextAlarmTime(now);
        } else {
            return;
        }
        if (!nextAlarmTime.after(now)) {
            return;
        }

        Locale locale = Utils.getLocaleFromContext(mContext);
        now.setTimeZone(nextAlarmTime.getTimeZone());
        boolean differentYear = now.get(Calendar.YEAR) != nextAlarmTime.get(Calendar.YEAR);
        String skeleton = (differentYear ? "yMMMdEEE" : "MMMdEEE")
            + (DateFormat.is24HourFormat(mContext) ? "Hm" : "hm");
        SimpleDateFormat format = new SimpleDateFormat(
            DateFormat.getBestDateTimePattern(locale, skeleton), locale);
        format.setTimeZone(nextAlarmTime.getTimeZone());
        String nextDateTime = format.format(nextAlarmTime.getTime())
            + AlarmUtils.getAlarmTimeZoneSuffix(mContext, nextAlarmTime);
        String nextAlarmText = mContext.getString(R.string.next_alarm_description, nextDateTime);

        // Keep the next occurrence on its own line, preserving styled weekdays and wrapping.
        CharSequence status = mBinding.daysOfWeek.getText();
        CharSequence description = mBinding.daysOfWeek.getContentDescription();
        mBinding.daysOfWeek.setMaxLines(Integer.MAX_VALUE);
        mBinding.daysOfWeek.setText(new SpannableStringBuilder(status).append("\n").append(nextAlarmText));
        mBinding.daysOfWeek.setContentDescription(
            (description != null ? description : status) + ". " + nextAlarmText);
    }

    private void bindPreemptiveDismissButton(@NonNull Alarm alarm, @Nullable AlarmInstance alarmInstance) {
        if (AlarmVisualCache.isDismissed(alarm.id) && !mAdapter.getStateProvider().isDismissButtonDisplayed()) {
            mBinding.preemptiveDismissButton.setVisibility(GONE);
            return;
        }

        final boolean canBind = mAdapter.getStateProvider().canPreemptivelyDismiss(alarm) && alarmInstance != null;

        if (!canBind) {
            mBinding.preemptiveDismissButton.setVisibility(GONE);
            return;
        }

        final String dismissText = alarm.isDeleteAfterUse()
            ? mContext.getString(R.string.alarm_alert_dismiss_and_delete_text_button)
            : mContext.getString(R.string.alarm_alert_dismiss_text);

        mBinding.preemptiveDismissButton.setText(dismissText);
        mBinding.preemptiveDismissButton.setVisibility(VISIBLE);
    }

    private void bindAlphaAnimation(@NonNull Alarm alarm) {
        float targetAlpha = alarm.enabled ? CLOCK_ENABLED_ALPHA : CLOCK_DISABLED_ALPHA;

        mBinding.alarmLabel.animate().cancel();
        mBinding.digitalClock.animate().cancel();
        mBinding.daysOfWeek.animate().cancel();

        if (mBinding.digitalClock.getAlpha() == targetAlpha) {
            return;
        }

        if (!itemView.isAttachedToWindow()) {
            mBinding.alarmLabel.setAlpha(targetAlpha);
            mBinding.digitalClock.setAlpha(targetAlpha);
            mBinding.daysOfWeek.setAlpha(targetAlpha);
            return;
        }

        mBinding.alarmLabel.animate().alpha(targetAlpha).setDuration(AnimatorUtils.DEFAULT_ANIMATION_DURATION).start();
        mBinding.digitalClock.animate().alpha(targetAlpha).setDuration(AnimatorUtils.DEFAULT_ANIMATION_DURATION).start();
        mBinding.daysOfWeek.animate().alpha(targetAlpha).setDuration(AnimatorUtils.DEFAULT_ANIMATION_DURATION).start();
    }

    // ********************
    // ** HELPER METHODS **
    // ********************

    public void updateBackground() {
        bindExpressiveCardBackground();
    }

    private void setRepeatingDaysDescription(@NonNull Alarm alarm, @NonNull AlarmInstance alarmInstance) {
        Weekdays.Order weekdayOrder = mAdapter.getWeekdayOrder();
        String contentDesc = alarm.daysOfWeek.toAccessibilityString(mContext, weekdayOrder);
        CharSequence styledDaysText;

        if (isPauseEffectivelyActive(alarm, alarmInstance)) {
            String dateRangeStr = AlarmUtils.formatPauseDateRange(mContext, alarm.pauseStartDate, alarm.pauseEndDate);
            String pauseText = mContext.getString(R.string.pause_alarm_range, dateRangeStr);

            styledDaysText = pauseText;
            contentDesc = pauseText;
        } else if (alarm.enabled) {
            int nextAlarmDay = alarm.getNextAlarmDayOfWeek(alarmInstance);

            if (alarm.daysOfWeek.isAllDaysSelected()) {
                if (mAdapter.getStateProvider().isRepeatDayStyleEnabled(alarm.id)) {
                    styledDaysText = alarm.daysOfWeek.toStyledString(mContext, weekdayOrder, false, nextAlarmDay);
                } else {
                    styledDaysText = alarm.daysOfWeek.toString(mContext, weekdayOrder);
                }
            } else {
                styledDaysText = alarm.daysOfWeek.toStyledString(mContext, weekdayOrder, false, nextAlarmDay);
            }
        } else {
            styledDaysText = alarm.daysOfWeek.toString(mContext, weekdayOrder);
        }

        setDaysOfWeekText(styledDaysText);
        mBinding.daysOfWeek.setContentDescription(contentDesc);
    }

    private boolean isPauseEffectivelyActive(@NonNull Alarm alarm, @Nullable AlarmInstance nextInstance) {
        if (!alarm.enabled || !alarm.isPauseSet() || nextInstance == null) {
            return false;
        }

        // Check if the pause is not already in the past
        if (AlarmUtils.isPauseExpired(alarm.pauseEndDate, alarm.getTimeZone())) {
            return false;
        }

        // Check if the instance date is scheduled after the end of the pause
        return AlarmUtils.toUtcMidnightMillis(nextInstance.getAlarmTime()) > alarm.pauseEndDate;
    }

    private void setNonRepeatingDefaultDescription(@NonNull Alarm alarm) {
        mLocalCalendar.setTimeZone(alarm.getTimeZone());
        mLocalCalendar.setTimeInMillis(Utils.currentTimeMillis());

        if (alarm.isTomorrow(mLocalCalendar)) {
            setDaysOfWeekText(mContext.getString(R.string.alarm_tomorrow));
        } else {
            setDaysOfWeekText(mContext.getString(R.string.alarm_today));
        }
    }

    private void setSpecifiedDateDescription(@NonNull Alarm alarm) {
        mLocalCalendar.setTimeZone(alarm.getTimeZone());
        mLocalCalendar.setTimeInMillis(Utils.currentTimeMillis());

        if (alarm.isSpecifiedDateTomorrow()) {
            setDaysOfWeekText(mContext.getString(R.string.alarm_tomorrow));
        } else if (alarm.isDateInThePast()) {
            setDaysOfWeekText(getTodayOrTomorrowBasedOnTime(alarm, mLocalCalendar));
        } else {
            setDaysOfWeekText(mContext.getString(R.string.alarm_scheduled_for, AlarmUtils.formatAlarmDate(mContext, alarm)));
        }
    }

    private void setDaysOfWeekText(@NonNull CharSequence text) {
        mBinding.daysOfWeek.setTypeface(mAdapter.getFonts().general());
        mBinding.daysOfWeek.setText(text);
    }

    @NonNull
    private String getTodayOrTomorrowBasedOnTime(@NonNull Alarm alarm, @NonNull Calendar now) {
        // Used when the date has passed, the new alarm will be scheduled either the same day
        // or the next day depending on the time.
        // The text is therefore updated accordingly.
        return mContext.getString(alarm.isTimeBeforeOrEqual(now) ? R.string.alarm_tomorrow : R.string.alarm_today);
    }

    public static long getLastClickTime() {
        return mLastClickTime;
    }

}
