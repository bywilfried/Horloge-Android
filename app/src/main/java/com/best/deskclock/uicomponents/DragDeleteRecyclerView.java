// SPDX-License-Identifier: GPL-3.0-only

package com.best.deskclock.uicomponents;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import java.util.function.Consumer;

/** Observes the complete touch stream, including events consumed by ItemTouchHelper. */
public class DragDeleteRecyclerView extends RecyclerView {
    private Consumer<MotionEvent> mTouchObserver;

    public DragDeleteRecyclerView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public void setTouchObserver(@Nullable Consumer<MotionEvent> observer) {
        mTouchObserver = observer;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (mTouchObserver != null) {
            mTouchObserver.accept(event);
        }
        return super.dispatchTouchEvent(event);
    }
}
