package net.kdt.pojavlaunch.mug.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

public class PixelToggle extends View {
    public interface Listener {
        void onChanged(boolean on);
    }

    private final Paint mPaint = new Paint();
    private final Path mPath = new Path();
    private boolean mOn;

    public PixelToggle(Context c, boolean on, Listener listener) {
        super(c);
        mOn = on;
        setClickable(true);
        setFocusable(true);
        setOnClickListener(v -> {
            mOn = !mOn;
            invalidate();
            listener.onChanged(mOn);
        });
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(Mug.px(getContext(), 104), Mug.px(getContext(), 54));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float s = Mug.px(getContext(), 6);
        float pad = Mug.px(getContext(), 7);
        mPaint.setColor(mOn ? Mug.accent() : Mug.PANEL_HI);
        canvas.drawPath(PixelDrawable.outline(mPath, 0, 0, getWidth(), getHeight(), s), mPaint);
        float knob = getHeight() - pad * 2;
        float x = mOn ? getWidth() - pad - knob : pad;
        mPaint.setColor(mOn ? Mug.BG : Mug.DIM);
        canvas.drawPath(PixelDrawable.outline(mPath, x, pad, x + knob, pad + knob, s), mPaint);
    }
}
