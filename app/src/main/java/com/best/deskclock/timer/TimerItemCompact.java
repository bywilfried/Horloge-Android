// SPDX-License-Identifier: GPL-3.0-only

package com.best.deskclock.timer;

import android.content.Context;
import android.graphics.Paint;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.best.deskclock.R;
import com.best.deskclock.data.Timer;
import com.best.deskclock.databinding.TimerItemCompactBinding;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.BaseProgressIndicator;

public class TimerItemCompact extends BaseTimerItem {

    private TimerItemCompactBinding mBinding;
    private final Paint mLineHeightPaint = new Paint();
    private final Paint.FontMetricsInt mLineMetrics = new Paint.FontMetricsInt();
    private float mNominalTimeTextSize, mNominalEndTimeTextSize;

    public TimerItemCompact(@NonNull Context context) {
        this(context, null);
    }

    public TimerItemCompact(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();

        if (isInEditMode()) {
            // Skip logic during Android Studio preview
            return;
        }

        mBinding = TimerItemCompactBinding.bind(this);
        mNominalTimeTextSize = getTimeText().getTextSize();
        mNominalEndTimeTextSize = getEndTimeText().getTextSize();
        getTimeText().setMaxLines(1);

        onFinishInflateShared();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        // Keep grid cards square where their content fits; allow extra height for large fonts.
        if ("timer_grid".equals(getTag()) && getMeasuredHeight() < getMeasuredWidth()
            && MeasureSpec.getMode(heightMeasureSpec) != MeasureSpec.EXACTLY) {
            int height = getMeasuredWidth();
            if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.AT_MOST) {
                height = Math.min(height, MeasureSpec.getSize(heightMeasureSpec));
            }
            if (height > getMeasuredHeight()) {
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
            }
        }
    }

    public void setButtonPosition(boolean areTimerButtonPositionsInverted, boolean isRtl) {
        if (areTimerButtonPositionsInverted) {
            mBinding.timerControlsContainer.setLayoutDirection(isRtl
                ? LAYOUT_DIRECTION_LTR
                : LAYOUT_DIRECTION_RTL
            );
        } else {
            mBinding.timerControlsContainer.setLayoutDirection(LAYOUT_DIRECTION_LOCALE);
        }
    }

    @Override
    protected void onTimerButtonsUpdated(Timer.State state) {
        if (mIsAddTimeZero || mIsRemoveTimeZero) {
            mBinding.playPauseButton.setVisibility(VISIBLE);
            mBinding.stopButton.setVisibility(GONE);
            return;
        }

        mBinding.playPauseButton.setVisibility(state == Timer.State.EXPIRED
            || state == Timer.State.MISSED ? GONE : VISIBLE);

        mBinding.stopButton.setVisibility(state == Timer.State.EXPIRED || state == Timer.State.MISSED ? VISIBLE : GONE);
        mBinding.stopButton.setContentDescription(getContext().getString(R.string.timer_stop));
    }

    // Reserve only configured adjustment controls. INVISIBLE keeps their measured
    // space but does not draw them or make them touchable while inactive.
    @Override
    protected void updateAddTimeButtonDisplay(@NonNull Timer.State state) {
        MaterialButton button = getAddTimeButton();
        if (mIsAddTimeZero) {
            button.setVisibility(GONE);
            return;
        }
        if (!mIsLandscapePhone) button.setText(mCachedAddButtonText);
        button.setContentDescription(mCachedAddButtonContentDesc);
        button.setVisibility(state == Timer.State.RESET ? INVISIBLE : VISIBLE);
    }

    @Override
    protected void updateRemoveTimeButtonDisplay(@NonNull Timer.State state) {
        MaterialButton button = getRemoveTimeButton();
        if (mIsRemoveTimeZero) {
            button.setVisibility(GONE);
            return;
        }
        if (!mIsLandscapePhone) button.setText(mCachedRemoveButtonText);
        button.setContentDescription(mCachedRemoveButtonContentDesc);
        boolean hidden = state == Timer.State.RESET || state == Timer.State.EXPIRED || state == Timer.State.MISSED;
        button.setVisibility(hidden ? INVISIBLE : VISIBLE);
    }

    // Auto-sizing may shrink the text when it gets longer. Keep the line's
    // nominal font height so neither counting down nor the end-time label shifts the card.
    private void reserveLineHeight(TextView text, float nominalSize) {
        mLineHeightPaint.set(text.getPaint());
        mLineHeightPaint.setTextSize(nominalSize);
        mLineHeightPaint.getFontMetricsInt(mLineMetrics);
        int height = mLineMetrics.descent - mLineMetrics.ascent
            + text.getCompoundPaddingTop() + text.getCompoundPaddingBottom();
        if (text.getMinHeight() != height) text.setMinHeight(height);
    }

    @Override
    protected void onTimerTopUpdated() {
        reserveLineHeight(getTimeText(), mNominalTimeTextSize);
        reserveLineHeight(getEndTimeText(), mNominalEndTimeTextSize);
        if (!TextUtils.isEmpty(mLastLabel) || mIsIndicatorStateDisplayed || mIsDeleteButtonDisplayed) {
            mBinding.timerTop.setVisibility(VISIBLE);
        } else {
            mBinding.timerTop.setVisibility(GONE);
        }
    }

    @Override protected TextView getTimeText() { return mBinding.timerTimeText; }
    @Override protected TextView getLabelText() { return mBinding.timerLabel; }
    @Override protected TextView getEndTimeText() { return mBinding.timerEndTime; }
    @Override protected MaterialButton getAddTimeButton() { return mBinding.timerAddTimeButton; }
    @Override protected MaterialButton getRemoveTimeButton() { return mBinding.timerRemoveTimeButton; }
    @Override protected View getIndicatorState() { return mBinding.timerIndicatorState; }
    @Override protected BaseProgressIndicator<?> getProgressIndicator() { return mBinding.linearProgressIndicator; }
    @Override protected View getResetButton() { return mBinding.resetButton; }
    @Override protected View getDeleteButton() { return mBinding.deleteTimerButton; }
    @Override protected MaterialButton getPlayPauseButton() { return mBinding.playPauseButton; }
    @Override protected int getRemoveTimeHiddenVisibility() { return INVISIBLE; }

}
