package net.kdt.pojavlaunch.mug.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;

/** Прямоугольник с «пиксельными» выемками в углах, как плитки на макете. */
public class PixelDrawable extends Drawable {
    private final Paint mPaint = new Paint();
    private final Paint mStroke = new Paint();
    private final Path mPath = new Path();
    private final float mStep;

    public PixelDrawable(int color, float step) {
        mPaint.setColor(color);
        mPaint.setStyle(Paint.Style.FILL);
        mStroke.setStyle(Paint.Style.STROKE);
        mStroke.setStrokeWidth(0);
        mStep = step;
    }

    public PixelDrawable stroke(int color, float width) {
        mStroke.setColor(color);
        mStroke.setStrokeWidth(width);
        return this;
    }

    public void setColor(int color) {
        mPaint.setColor(color);
        invalidateSelf();
    }

    public static Path outline(Path p, float l, float t, float r, float b, float s) {
        s = Math.min(s, Math.min(r - l, b - t) / 3f);
        p.reset();
        p.moveTo(l + s, t);
        p.lineTo(r - s, t);
        p.lineTo(r - s, t + s);
        p.lineTo(r, t + s);
        p.lineTo(r, b - s);
        p.lineTo(r - s, b - s);
        p.lineTo(r - s, b);
        p.lineTo(l + s, b);
        p.lineTo(l + s, b - s);
        p.lineTo(l, b - s);
        p.lineTo(l, t + s);
        p.lineTo(l + s, t + s);
        p.close();
        return p;
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        outline(mPath, b.left, b.top, b.right, b.bottom, mStep);
        canvas.drawPath(mPath, mPaint);
        float w = mStroke.getStrokeWidth();
        if (w > 0) {
            float h = w / 2f;
            outline(mPath, b.left + h, b.top + h, b.right - h, b.bottom - h, mStep);
            canvas.drawPath(mPath, mStroke);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        mPaint.setAlpha(alpha);
        mStroke.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        mPaint.setColorFilter(filter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    public static int shade(int color, float factor) {
        int a = color >>> 24;
        int r = Math.min(255, Math.round(((color >> 16) & 255) * factor));
        int g = Math.min(255, Math.round(((color >> 8) & 255) * factor));
        int b = Math.min(255, Math.round((color & 255) * factor));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Фон с затемнением при нажатии. */
    public static StateListDrawable pressable(int color, float step) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, new PixelDrawable(shade(color, 0.82f), step));
        states.addState(new int[]{-android.R.attr.state_enabled}, new PixelDrawable(shade(color, 0.6f), step));
        states.addState(new int[]{}, new PixelDrawable(color, step));
        return states;
    }
}
