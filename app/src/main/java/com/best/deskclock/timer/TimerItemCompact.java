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
import androidx.constraintlayout.widget.ConstraintLayout;

import com.best.deskclock.R;
import com.best.deskclock.data.Timer;
import com.best.deskclock.databinding.TimerItemCompactBinding;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.BaseProgressIndicator;

public class TimerItemCompact extends BaseTimerItem {

    private TimerItemCompactBinding mBinding;
    private boolean mDenseLayout;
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
        if (mBinding != null && MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            boolean grid = "timer_grid".equals(getTag()) || "timer_grid_compact".equals(getTag());
            int width = MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight();
            boolean dense = fitsDenseLayout(width, grid);
            if (dense != mDenseLayout) {
                mDenseLayout = dense;
                if (grid) updateGridConstraints(dense);
                else updateCompactConstraints(dense);
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        // Keep regular grid cards square; the compact grid wraps its reserved content.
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

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private ConstraintLayout.LayoutParams constraints(View view) {
        return (ConstraintLayout.LayoutParams) view.getLayoutParams();
    }

    private int horizontalMargins(View view) {
        ConstraintLayout.LayoutParams params = constraints(view);
        return params.getMarginStart() + params.getMarginEnd();
    }

    private int adjustmentWidth(MaterialButton button, boolean disabled) {
        if (disabled) return 0;
        int textWidth = (int) Math.ceil(button.getPaint().measureText(button.getText().toString()));
        return Math.max(dp(48), textWidth + button.getCompoundPaddingLeft()
            + button.getCompoundPaddingRight() + dp(4));
    }

    // Decide from the configured controls, not the current timer state or digits.
    // Large fonts, wide adjustment labels and narrow screens retain the stacked layout.
    private boolean fitsDenseLayout(int width, boolean grid) {
        int reset = dp(48) + horizontalMargins(mBinding.resetButton);
        int primary = dp(48) + horizontalMargins(mBinding.playPauseButton);
        int remove = adjustmentWidth(mBinding.timerRemoveTimeButton, mIsRemoveTimeZero);
        int add = adjustmentWidth(mBinding.timerAddTimeButton, mIsAddTimeZero);
        int removeMargins = mIsRemoveTimeZero ? 0 : horizontalMargins(mBinding.timerRemoveTimeButton);
        int addMargins = mIsAddTimeZero ? 0 : horizontalMargins(mBinding.timerAddTimeButton);
        mLineHeightPaint.set(getTimeText().getPaint());
        // Reserve room for hours as well as minutes, at a still legible autosized size.
        mLineHeightPaint.setTextSize(mNominalTimeTextSize * 0.65f);
        int time = (int) Math.ceil(mLineHeightPaint.measureText("0:00:00"))
            + horizontalMargins(getTimeText());
        if (grid) {
            if (remove > 0 && add > 0) {
                // Both adjustment buttons share the available row equally.
                remove = add = Math.max(remove, add);
            }
            return width >= Math.max(time + primary,
                reset + remove + add + removeMargins + addMargins);
        }
        return width >= time + reset + primary + remove + add + removeMargins + addMargins;
    }

    private void updateCompactConstraints(boolean dense) {
        View time = getTimeText();
        View reset = mBinding.resetButton;
        View remove = mBinding.timerRemoveTimeButton;
        View add = mBinding.timerAddTimeButton;
        View play = mBinding.playPauseButton;
        View stop = mBinding.stopButton;
        // The stop button occupies the same slot as play/pause, never another column.
        for (View view : new View[]{time, reset, play, stop}) {
            ConstraintLayout.LayoutParams p = constraints(view);
            p.topToTop = ConstraintLayout.LayoutParams.PARENT_ID;
            p.bottomToBottom = dense ? ConstraintLayout.LayoutParams.PARENT_ID : ConstraintLayout.LayoutParams.UNSET;
            if (view == time) p.width = dense ? 0 : ConstraintLayout.LayoutParams.WRAP_CONTENT;
            if (view == reset) p.endToStart = dense ? remove.getId() : play.getId();
            view.setLayoutParams(p);
        }
        for (View view : new View[]{remove, add}) {
            ConstraintLayout.LayoutParams p = constraints(view);
            p.topToTop = dense ? ConstraintLayout.LayoutParams.PARENT_ID : ConstraintLayout.LayoutParams.UNSET;
            p.topToBottom = dense ? ConstraintLayout.LayoutParams.UNSET : mBinding.gridActionBarrier.getId();
            if (view == add) {
                p.endToStart = dense ? play.getId() : ConstraintLayout.LayoutParams.UNSET;
                p.endToEnd = dense ? ConstraintLayout.LayoutParams.UNSET : ConstraintLayout.LayoutParams.PARENT_ID;
            }
            view.setLayoutParams(p);
        }
    }

    private void updateGridConstraints(boolean dense) {
        View time = getTimeText();
        View reset = mBinding.resetButton;
        View play = mBinding.playPauseButton;
        View stop = mBinding.stopButton;
        View remove = mBinding.timerRemoveTimeButton;

        ConstraintLayout.LayoutParams p = constraints(time);
        p.endToStart = dense ? play.getId() : ConstraintLayout.LayoutParams.UNSET;
        p.endToEnd = dense ? ConstraintLayout.LayoutParams.UNSET : ConstraintLayout.LayoutParams.PARENT_ID;
        time.setLayoutParams(p);

        for (View view : new View[]{play, stop}) {
            p = constraints(view);
            p.topToTop = dense ? ConstraintLayout.LayoutParams.PARENT_ID : ConstraintLayout.LayoutParams.UNSET;
            p.topToBottom = dense ? ConstraintLayout.LayoutParams.UNSET : time.getId();
            view.setLayoutParams(p);
        }

        p = constraints(reset);
        p.topToBottom = dense ? mBinding.gridActionBarrier.getId() : time.getId();
        p.bottomToBottom = dense ? ConstraintLayout.LayoutParams.PARENT_ID : ConstraintLayout.LayoutParams.UNSET;
        reset.setLayoutParams(p);

        p = constraints(remove);
        p.startToStart = dense ? ConstraintLayout.LayoutParams.UNSET : ConstraintLayout.LayoutParams.PARENT_ID;
        p.startToEnd = dense ? reset.getId() : ConstraintLayout.LayoutParams.UNSET;
        remove.setLayoutParams(p);

        mBinding.gridActionBarrier.setReferencedIds(dense
            ? new int[]{time.getId(), play.getId(), stop.getId()}
            : new int[]{time.getId(), reset.getId(), play.getId(), stop.getId()});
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
            || state == Timer.State.MISSED ? INVISIBLE : VISIBLE);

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
        if (text == getTimeText()) height = Math.max(height, dp(48));
        if (text.getMinHeight() != height) text.setMinHeight(height);
    }

    @Override
    protected void onTimerTopUpdated() {
        reserveLineHeight(getTimeText(), mNominalTimeTextSize);
        reserveLineHeight(getEndTimeText(), mNominalEndTimeTextSize);
        // Only the compact list uses a shorter title row. Reserve the indicator slot
        // even when it is hidden for a reset timer, so starting it cannot grow the card.
        if (!"timer_grid".equals(getTag()) && !"timer_grid_compact".equals(getTag())) {
            int titleHeight = dp(mIsIndicatorStateDisplayed ? 24 : 18);
            if (mBinding.timerTop.getMinimumHeight() != titleHeight) {
                mBinding.timerTop.setMinimumHeight(titleHeight);
            }
        }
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
