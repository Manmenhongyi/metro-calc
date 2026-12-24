package com.mmhy.metrocalc;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.LinearLayout;
import android.widget.ListView;

/**
 * History panel that closes on an upward swipe. It only intercepts the gesture
 * once the inner ListView cannot scroll any further in that direction, so long
 * histories remain scrollable while a short list dismisses on any upward swipe.
 */
public class HistoryDrawer extends LinearLayout {

    public interface DismissListener {
        void onDismissSwipe();
    }

    private DismissListener dismissListener;
    private final int touchSlop;
    private float startX;
    private float startY;
    private boolean intercepting;

    public HistoryDrawer(Context context, AttributeSet attrs) {
        super(context, attrs);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    public void setDismissListener(DismissListener listener) {
        dismissListener = listener;
    }

    private ListView findListView() {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child instanceof ListView) {
                return (ListView) child;
            }
            if (child instanceof android.view.ViewGroup) {
                android.view.ViewGroup group = (android.view.ViewGroup) child;
                for (int j = 0; j < group.getChildCount(); j++) {
                    if (group.getChildAt(j) instanceof ListView) {
                        return (ListView) group.getChildAt(j);
                    }
                }
            }
        }
        return null;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startX = event.getX();
                startY = event.getY();
                intercepting = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (!intercepting) {
                    float dx = event.getX() - startX;
                    float dy = event.getY() - startY;
                    // Upward swipe: dy < 0
                    if (-dy > touchSlop * 2 && Math.abs(dy) > Math.abs(dx)) {
                        ListView list = findListView();
                        boolean listCanScrollUp = list != null
                                && list.getVisibility() == VISIBLE
                                && list.canScrollVertically(1);
                        if (!listCanScrollUp) {
                            intercepting = true;
                            return true;
                        }
                    }
                }
                break;
            default:
                break;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (intercepting) {
            if (event.getActionMasked() == MotionEvent.ACTION_UP
                    || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                intercepting = false;
                if (dismissListener != null && event.getActionMasked() == MotionEvent.ACTION_UP) {
                    dismissListener.onDismissSwipe();
                }
            }
            return true;
        }
        return super.onTouchEvent(event);
    }
}
