package com.mmhy.metrocalc;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.core.content.ContextCompat;

/**
 * Windows 8 style rectangular toggle: a white-bordered black track, an accent
 * fill that grows from the left when checked, and a solid white thumb that
 * overhangs the track vertically and slides left / right.
 *
 * Interaction mirrors Win8: tapping flips the state; dragging past the
 * halfway point moves the thumb and commits the state on release.
 */
public class MetroToggle extends View {

    public interface OnCheckedChangeListener {
        void onCheckedChanged(MetroToggle toggle, boolean isChecked);
    }

    private static final long ANIM_DURATION_MS = 160;
    private static final float THUMB_WIDTH_RATIO = 0.42f;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private boolean checked = false;
    private float progress = 0f;
    private OnCheckedChangeListener listener;
    private ValueAnimator animator;

    private boolean dragging = false;
    private boolean dragToChecked = false;
    private float dragStartX = 0f;
    private float dragProgressAtStart = 0f;

    public MetroToggle(Context context, AttributeSet attrs) {
        super(context, attrs);
        trackPaint.setColor(ContextCompat.getColor(context, R.color.metro_background));
        borderPaint.setColor(ContextCompat.getColor(context, R.color.metro_white));
        borderPaint.setStyle(Paint.Style.STROKE);
        thumbPaint.setColor(ContextCompat.getColor(context, R.color.metro_white));
        setClickable(true);
    }

    public boolean isChecked() {
        return checked;
    }

    public void setChecked(boolean value) {
        setChecked(value, false, false);
    }

    public void setChecked(boolean value, boolean animate) {
        setChecked(value, animate, false);
    }

    private void setChecked(boolean value, boolean animate, boolean fromUser) {
        if (checked == value) {
            progress = value ? 1f : 0f;
            invalidate();
            return;
        }
        checked = value;
        float target = value ? 1f : 0f;
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        if (animate) {
            animator = ValueAnimator.ofFloat(progress, target);
            animator.setDuration(ANIM_DURATION_MS);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        } else {
            progress = target;
            invalidate();
        }
        if (fromUser && listener != null) {
            listener.onCheckedChanged(this, checked);
        }
    }

    public void setOnCheckedChangeListener(OnCheckedChangeListener l) {
        listener = l;
    }

    public void toggle() {
        setChecked(!checked, true, true);
    }

    /** Fill color follows the equals key accent (wallpaper color or classic green). */
    public void setAccentColor(int color) {
        fillPaint.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float density = getResources().getDisplayMetrics().density;
        float stroke = density * 3f;
        float half = stroke / 2f;
        // Track is vertically centered and shorter than the view so the thumb overhangs.
        float trackTop = h * 0.2f;
        float trackBottom = h * 0.8f;

        canvas.drawRect(0, trackTop, w, trackBottom, trackPaint);

        float thumbW = w * THUMB_WIDTH_RATIO;
        float travel = w - thumbW;
        float thumbX = travel * progress;
        if (progress > 0f) {
            canvas.drawRect(0, trackTop, thumbX, trackBottom, fillPaint);
        }

        canvas.drawRect(half, trackTop + half, w - half, trackBottom - half, borderPaint);
        canvas.drawRect(thumbX, 0f, thumbX + thumbW, h, thumbPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float thumbW = getWidth() * THUMB_WIDTH_RATIO;
        float travel = Math.max(getWidth() - thumbW, 1f);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragging = true;
                dragStartX = event.getX();
                dragProgressAtStart = progress;
                dragToChecked = checked;
                if (animator != null) {
                    animator.cancel();
                    animator = null;
                }
                setPressed(true);
                return true;
            case MotionEvent.ACTION_MOVE: {
                float delta = event.getX() - dragStartX;
                float deltaProgress = delta / travel;
                if (!dragToChecked) {
                    deltaProgress = -deltaProgress;
                }
                progress = Math.min(1f, Math.max(0f, dragProgressAtStart + deltaProgress));
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP: {
                setPressed(false);
                dragging = false;
                float delta = event.getX() - dragStartX;
                float deltaProgress = Math.abs(delta) / travel;
                boolean target;
                if (deltaProgress > 0.4f) {
                    // A real horizontal drag: commit where the thumb ended up.
                    target = event.getX() > dragStartX;
                } else {
                    // Treat as a tap: flip the state.
                    target = !checked;
                }
                setChecked(target, true, true);
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                setPressed(false);
                dragging = false;
                setChecked(dragToChecked, true, false);
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }
}
