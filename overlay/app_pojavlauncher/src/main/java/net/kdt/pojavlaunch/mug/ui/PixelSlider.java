package net.kdt.pojavlaunch.mug.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

public class PixelSlider extends View {
    public interface Listener {
        /** done = палец отпущен, пора сохранять. */
        void onValue(int value, boolean done);
    }

    private final Paint mPaint = new Paint();
    private final Path mPath = new Path();
    private final int mMin, mMax, mStep;
    private final Listener mListener;
    private int mValue;
    private float mDownX, mDownY;
    private boolean mDragging;

    public PixelSlider(Context c, int min, int max, int step, int value, Listener listener) {
        super(c);
        mMin = min;
        mMax = Math.max(max, min + 1);
        mStep = Math.max(step, 1);
        mValue = Math.max(mMin, Math.min(mMax, value));
        mListener = listener;
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Mug.px(getContext(), 56));
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float slop = Mug.px(getContext(), 14);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDownX = e.getX();
                mDownY = e.getY();
                mDragging = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                // не перехватываем вертикальную прокрутку списка
                if (!mDragging && Math.abs(e.getX() - mDownX) > slop
                        && Math.abs(e.getX() - mDownX) > Math.abs(e.getY() - mDownY)) {
                    mDragging = true;
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (mDragging) update(e.getX(), false);
                return true;
            case MotionEvent.ACTION_UP:
                update(e.getX(), true);
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (mDragging) mListener.onValue(mValue, true);
                return true;
            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private void update(float x, boolean done) {
        float knob = Mug.px(getContext(), 36);
        float k = Math.max(0, Math.min(1, (x - knob / 2) / (getWidth() - knob)));
        int raw = mMin + Math.round(k * (mMax - mMin) / mStep) * mStep;
        mValue = Math.max(mMin, Math.min(mMax, raw));
        invalidate();
        mListener.onValue(mValue, done);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float s = Mug.px(getContext(), 5);
        float knob = Mug.px(getContext(), 36);
        float mid = getHeight() / 2f;
        float th = Mug.px(getContext(), 9);
        float x = (getWidth() - knob) * (mValue - mMin) / (float) (mMax - mMin);
        mPaint.setColor(Mug.PANEL_HI);
        canvas.drawPath(PixelDrawable.outline(mPath, 0, mid - th, getWidth(), mid + th, s), mPaint);
        mPaint.setColor(Mug.accent());
        canvas.drawPath(PixelDrawable.outline(mPath, 0, mid - th, x + knob, mid + th, s), mPaint);
        mPaint.setColor(Mug.TEXT);
        canvas.drawPath(PixelDrawable.outline(mPath, x, mid - knob / 2, x + knob, mid + knob / 2, s), mPaint);
    }
}
