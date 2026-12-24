package com.mmhy.metrocalc;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

/**
 * Metro-style circular icon button: a bold ring with a glyph inside.
 * Two modes: SETTINGS (gear) and BACK (left arrow), drawn in white for the
 * dark Metro theme. All geometry derives from the view size, so the icon
 * scales cleanly at any dimension.
 */
public class MetroIconView extends View {

    public static final int MODE_GEAR = 0;
    public static final int MODE_BACK = 1;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path glyphPath = new Path();

    private int mode = MODE_GEAR;

    public MetroIconView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setColor(ContextCompat.getColor(context, R.color.metro_white));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        android.content.res.TypedArray a = context.obtainStyledAttributes(
                attrs, R.styleable.MetroIconView);
        mode = a.getInt(R.styleable.MetroIconView_iconMode, MODE_GEAR);
        a.recycle();
    }

    public void setMode(int value) {
        mode = value;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f;
        float outer = Math.min(w, h) / 2f;
        float ringWidth = outer * 0.16f;
        float ringRadius = outer - ringWidth / 2f;
        float innerRadius = ringRadius - ringWidth / 2f - outer * 0.06f;

        paint.setStrokeWidth(ringWidth);
        canvas.drawCircle(cx, cy, ringRadius, paint);

        glyphPath.reset();
        paint.setStrokeWidth(outer * 0.14f);
        if (mode == MODE_BACK) {
            // Left arrow: horizontal shaft plus two angled head lines.
            float shaft = innerRadius * 0.85f;
            float head = innerRadius * 0.55f;
            glyphPath.moveTo(cx - shaft, cy);
            glyphPath.lineTo(cx + shaft * 0.55f, cy);
            glyphPath.moveTo(cx - shaft + head, cy - head);
            glyphPath.lineTo(cx - shaft, cy);
            glyphPath.lineTo(cx - shaft + head, cy + head);
            canvas.drawPath(glyphPath, paint);
        } else {
            // Gear: eight stubby teeth around a ring, with a hollow center hole.
            float bodyRadius = innerRadius * 0.72f;
            float toothRadius = innerRadius * 0.95f;
            float holeRadius = innerRadius * 0.36f;
            int teeth = 8;
            for (int i = 0; i < teeth; i++) {
                double angle = Math.toRadians(i * 45d);
                double cos = Math.cos(angle);
                double sin = Math.sin(angle);
                double halfTooth = Math.toRadians(13);
                // Arc between teeth, then a radial tooth stub.
                double a0 = angle + halfTooth;
                double a1 = angle + Math.toRadians(45) - halfTooth;
                glyphPath.moveTo((float) (cx + bodyRadius * Math.cos(a0)),
                        (float) (cy + bodyRadius * Math.sin(a0)));
                glyphPath.arcTo(cx - bodyRadius, cy - bodyRadius,
                        cx + bodyRadius, cy + bodyRadius,
                        (float) Math.toDegrees(a0),
                        (float) Math.toDegrees(a1 - a0), false);
                double a2 = a1 + halfTooth * 0.6;
                double a3 = angle + Math.toRadians(45) + Math.toRadians(45) - halfTooth * 0.6;
                glyphPath.lineTo((float) (cx + toothRadius * Math.cos(a2)),
                        (float) (cy + toothRadius * Math.sin(a2)));
                glyphPath.lineTo((float) (cx + toothRadius * Math.cos(a3)),
                        (float) (cy + toothRadius * Math.sin(a3)));
                glyphPath.lineTo((float) (cx + bodyRadius * Math.cos(a3)),
                        (float) (cy + bodyRadius * Math.sin(a3)));
            }
            glyphPath.close();
            canvas.drawPath(glyphPath, paint);
            // Hollow the center with the background color.
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(ContextCompat.getColor(getContext(), R.color.metro_background));
            canvas.drawCircle(cx, cy, holeRadius, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(ContextCompat.getColor(getContext(), R.color.metro_white));
        }
    }
}
