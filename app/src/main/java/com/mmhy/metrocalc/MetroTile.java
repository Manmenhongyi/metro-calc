package com.mmhy.metrocalc;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.appcompat.widget.AppCompatTextView;

/**
 * A solid Metro tile: uppercase condensed typography, compressed line height,
 * zero corner radius / shadow / gradient / border.
 *
 * Hosts the four motion primitives:
 *  - breathing live-tile refresh
 *  - Y-axis 3D flip
 *  - 0.95 -> 1.0 press scale feedback
 *  - horizontal swipe offset for inertial paging
 */
public class MetroTile extends AppCompatTextView {

    private static final float PRESS_SCALE = 0.95f;
    private static final int BREATH_PERIOD_MS = 2800;

    private float breathAlpha = 0f;
    private float horizontalOffset = 0f;
    private ValueAnimator breathingAnimator;
    private boolean breathing = false;
    private int solidTextColor = Color.WHITE;
    private boolean dimmed = false;

    public MetroTile(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MetroTile);
        float textSize = a.getDimension(R.styleable.MetroTile_tileTextSize, 32f);
        int gravityMode = a.getInt(R.styleable.MetroTile_tileGravity, 0);
        boolean dense = a.getBoolean(R.styleable.MetroTile_tileDense, false);
        boolean allCaps = a.getBoolean(R.styleable.MetroTile_tileAllCaps, false);
        a.recycle();

        setTextSize(0, textSize);
        setAllCaps(allCaps);
        // Dense scientific keys need font padding and a looser line box so
        // superscripts / radical glyphs are never clipped on narrow cells.
        setIncludeFontPadding(true);
        setLineSpacing(0f, dense ? 1.0f : 0.88f);
        setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        switch (gravityMode) {
            case 1:
                setGravity(Gravity.BOTTOM | Gravity.LEFT);
                break;
            case 2:
                setGravity(Gravity.TOP | Gravity.LEFT);
                break;
            case 3:
                setGravity(Gravity.BOTTOM | Gravity.RIGHT);
                break;
            case 4:
                setGravity(Gravity.TOP | Gravity.RIGHT);
                break;
            default:
                setGravity(Gravity.CENTER);
                break;
        }
        setSingleLine(dense);
        if (dense) {
            setEllipsize(null);
        }
        setWillNotDraw(false);
    }

    @Override
    public void setTextColor(int color) {
        if (!dimmed) {
            solidTextColor = color;
        }
        super.setTextColor(color);
    }

    /** Dimmed preview digits vs. full-opacity confirmed result. */
    public void setDimmed(boolean value) {
        if (dimmed == value) {
            return;
        }
        dimmed = value;
        if (value) {
            int alpha = Math.round(Color.alpha(solidTextColor) * 0.45f);
            super.setTextColor(Color.argb(alpha, Color.red(solidTextColor),
                    Color.green(solidTextColor), Color.blue(solidTextColor)));
        } else {
            super.setTextColor(solidTextColor);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.save();
        if (horizontalOffset != 0f) {
            canvas.translate(horizontalOffset, 0f);
        }
        super.onDraw(canvas);
        if (breathAlpha > 0f) {
            int alpha = Math.round(breathAlpha * 255);
            canvas.drawColor(Color.argb(alpha, 0, 0, 0));
        }
        canvas.restore();
    }

    /** Continuously breathes like a Windows Live Tile. */
    public void setBreathing(boolean enabled) {
        if (breathing == enabled) {
            return;
        }
        breathing = enabled;
        if (breathingAnimator != null) {
            breathingAnimator.cancel();
            breathingAnimator = null;
        }
        if (enabled) {
            breathingAnimator = ValueAnimator.ofFloat(0.02f, 0.20f);
            breathingAnimator.setDuration(BREATH_PERIOD_MS);
            breathingAnimator.setRepeatCount(ValueAnimator.INFINITE);
            breathingAnimator.setRepeatMode(ValueAnimator.REVERSE);
            breathingAnimator.setInterpolator(new DecelerateInterpolator());
            breathingAnimator.addUpdateListener(animation -> {
                breathAlpha = (float) animation.getAnimatedValue();
                invalidate();
            });
            breathingAnimator.start();
        } else {
            breathAlpha = 0f;
            invalidate();
        }
    }

    /** One-shot breathing pulse used when a tile's value refreshes. */
    public void pulseBreath() {
        ValueAnimator pulse = ValueAnimator.ofFloat(0f, 0.28f, 0f);
        pulse.setDuration(420);
        pulse.setInterpolator(new DecelerateInterpolator());
        pulse.addUpdateListener(animation -> {
            breathAlpha = (float) animation.getAnimatedValue();
            invalidate();
        });
        pulse.start();
    }

    /** Press feedback: shrink to 0.95, then spring back to 1.0. */
    public void press() {
        animate().cancel();
        animate().scaleX(PRESS_SCALE).scaleY(PRESS_SCALE)
                .setDuration(80).setInterpolator(new DecelerateInterpolator()).start();
    }

    public void release() {
        animate().cancel();
        animate().scaleX(1f).scaleY(1f)
                .setDuration(180).setInterpolator(new OvershootInterpolator(1.1f)).start();
    }

    /** Y-axis 3D flip; midpoint runs at 90 degrees so content swaps mid-turn. */
    public void flip(final Runnable midpoint) {
        setCameraDistance(Math.max(getWidth(), 1) * 9f);
        ValueAnimator firstHalf = ValueAnimator.ofFloat(0f, 90f);
        firstHalf.setDuration(130);
        firstHalf.setInterpolator(new AccelerateInterpolator());
        firstHalf.addUpdateListener(a -> setRotationY((float) a.getAnimatedValue()));
        firstHalf.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (midpoint != null) {
                    midpoint.run();
                }
                ValueAnimator secondHalf = ValueAnimator.ofFloat(270f, 360f);
                secondHalf.setDuration(150);
                secondHalf.setInterpolator(new DecelerateInterpolator());
                secondHalf.addUpdateListener(a -> setRotationY((float) a.getAnimatedValue()));
                secondHalf.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator a) {
                        setRotationY(0f);
                    }
                });
                secondHalf.start();
            }
        });
        firstHalf.start();
    }

    public void setHorizontalOffset(float offset) {
        horizontalOffset = offset;
        invalidate();
    }
}
