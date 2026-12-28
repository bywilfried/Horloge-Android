// SPDX-License-Identifier: GPL-3.0-only

package com.best.deskclock.uicomponents;

import android.content.res.ColorStateList;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.best.deskclock.R;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

/** Reuses the central FAB as a drop target during an ItemTouchHelper drag. */
public final class DragDeleteTarget {
    private final DragDeleteRecyclerView mRecyclerView;
    private final Runnable mRefreshFab;
    private final int mTouchSlop;
    private final int[] mFabLocation = new int[2];
    private ImageView mFab;
    private ColorStateList mFabBackgroundTint, mFabIconTint;
    private boolean mHover;
    private Runnable mConfirmation;
    private float mStartX, mStartY;
    private boolean mSinglePointer, mMoved, mReleasedOverTarget;

    public DragDeleteTarget(@NonNull DragDeleteRecyclerView recyclerView, @NonNull Runnable refreshFab) {
        mRecyclerView = recyclerView;
        mRefreshFab = refreshFab;
        mTouchSlop = ViewConfiguration.get(recyclerView.getContext()).getScaledTouchSlop();
        recyclerView.setTouchObserver(this::onTouch);
    }

    public boolean isActive() {
        return mConfirmation != null;
    }

    public void start(@NonNull Runnable confirmation) {
        if (isActive()) cancel();
        mConfirmation = confirmation;
        mMoved = false;
        mReleasedOverTarget = false;
        mRefreshFab.run();
    }

    /** Called by the selected tab when the shared FAB is updated. */
    public boolean bindFab(@NonNull ImageView fab) {
        if (!isActive()) return false;
        if (mFab != fab) {
            mFab = fab;
            if (fab instanceof FloatingActionButton button) {
                mFabBackgroundTint = button.getBackgroundTintList();
                mFabIconTint = button.getSupportImageTintList();
            }
        }
        fab.setImageResource(R.drawable.ic_delete);
        fab.setContentDescription(fab.getContext().getString(R.string.drag_delete_target));
        fab.setVisibility(View.VISIBLE);
        fab.setOnLongClickListener(null);
        return true;
    }

    private boolean isOverTarget(float x, float y) {
        if (mFab == null || !mFab.isShown() || mFab.getWidth() == 0 || mFab.getHeight() == 0) return false;
        mFab.getLocationOnScreen(mFabLocation);
        float radiusX = mFab.getWidth() / 2f;
        float radiusY = mFab.getHeight() / 2f;
        float dx = (x - mFabLocation[0] - radiusX) / radiusX;
        float dy = (y - mFabLocation[1] - radiusY) / radiusY;
        return dx * dx + dy * dy <= 1f;
    }

    private void setHover(boolean hover) {
        if (mHover == hover) return;
        mHover = hover;
        if (mFab instanceof FloatingActionButton button) {
            button.setBackgroundTintList(hover ? ColorStateList.valueOf(ContextCompat.getColor(
                button.getContext(), R.color.colorAlert)) : mFabBackgroundTint);
            button.setSupportImageTintList(hover ? ColorStateList.valueOf(MaterialColors.getColor(
                button, com.google.android.material.R.attr.colorOnError)) : mFabIconTint);
        }
    }

    private void onTouch(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                mStartX = event.getRawX();
                mStartY = event.getRawY();
                mSinglePointer = true;
            }
            case MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                mSinglePointer = false;
                mReleasedOverTarget = false;
                if (isActive()) setHover(false);
            }
            case MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                if (!isActive()) return;
                float x = event.getRawX();
                float y = event.getRawY();
                if (Math.hypot(x - mStartX, y - mStartY) > mTouchSlop) mMoved = true;
                boolean over = mSinglePointer && mMoved && isOverTarget(x, y);
                setHover(over);
                if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                    mReleasedOverTarget = over;
                }
            }
        }
    }

    /** Called on drag end; only an actual single-pointer release over the FAB requests deletion. */
    public void finish() {
        if (!isActive()) return;
        Runnable confirmation = mReleasedOverTarget ? mConfirmation : null;
        cancel();
        if (confirmation != null) mRecyclerView.post(confirmation);
    }

    public void cancel() {
        if (!isActive()) return;
        mConfirmation = null;
        mReleasedOverTarget = false;
        setHover(false);
        mFab = null;
        mRefreshFab.run();
    }

    public void release() {
        cancel();
        mRecyclerView.setTouchObserver(null);
    }
}
