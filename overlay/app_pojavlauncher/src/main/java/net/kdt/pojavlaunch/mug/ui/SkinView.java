package net.kdt.pojavlaunch.mug.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

/** Вид скина спереди. Нажатие по фигурке показывает спину. */
public class SkinView extends View {
    private final Paint mPaint = new Paint();
    private final Rect mSrc = new Rect();
    private final RectF mDst = new RectF();
    private Bitmap mSkin;
    private boolean mSlim, mBack;

    public SkinView(Context c) {
        super(c);
        mPaint.setFilterBitmap(false);
        mPaint.setAntiAlias(false);
        setOnClickListener(v -> {
            mBack = !mBack;
            invalidate();
        });
    }

    public void setSkin(Bitmap skin, boolean slim) {
        mSkin = skin;
        mSlim = slim;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float p = Math.min(getWidth() / 16f, getHeight() / 32f);
        float x0 = (getWidth() - 16 * p) / 2f;
        float y0 = (getHeight() - 32 * p) / 2f;
        int arm = mSlim ? 3 : 4;
        if (mSkin == null) {
            placeholder(canvas, x0, y0, p, arm);
            return;
        }
        boolean modern = mSkin.getHeight() >= mSkin.getWidth();
        boolean b = mBack;
        // голова и тело
        part(canvas, x0, y0, p, b ? 24 : 8, 8, 8, 8, 4, 0, false);
        part(canvas, x0, y0, p, b ? 32 : 20, 20, 8, 12, 4, 8, false);
        // руки: со спины левая и правая меняются местами на экране
        int rightX = b ? 12 : 4 - arm;
        int leftX = b ? 4 - arm : 12;
        part(canvas, x0, y0, p, b ? 48 + arm : 44, 20, arm, 12, rightX, 8, false);
        if (modern) part(canvas, x0, y0, p, b ? 40 + arm : 36, 52, arm, 12, leftX, 8, false);
        else part(canvas, x0, y0, p, b ? 48 + arm : 44, 20, arm, 12, leftX, 8, true);
        // ноги
        int rightLeg = b ? 8 : 4;
        int leftLeg = b ? 4 : 8;
        part(canvas, x0, y0, p, b ? 12 : 4, 20, 4, 12, rightLeg, 20, false);
        if (modern) part(canvas, x0, y0, p, b ? 28 : 20, 52, 4, 12, leftLeg, 20, false);
        else part(canvas, x0, y0, p, b ? 12 : 4, 20, 4, 12, leftLeg, 20, true);
        // верхний слой
        part(canvas, x0, y0, p, b ? 56 : 40, 8, 8, 8, 4, 0, false);
        if (modern) {
            part(canvas, x0, y0, p, b ? 32 : 20, 36, 8, 12, 4, 8, false);
            part(canvas, x0, y0, p, b ? 48 + arm : 44, 36, arm, 12, rightX, 8, false);
            part(canvas, x0, y0, p, b ? 56 + arm : 52, 52, arm, 12, leftX, 8, false);
            part(canvas, x0, y0, p, b ? 12 : 4, 36, 4, 12, rightLeg, 20, false);
            part(canvas, x0, y0, p, b ? 12 : 4, 52, 4, 12, leftLeg, 20, false);
        }
    }

    private void part(Canvas canvas, float x0, float y0, float p, int sx, int sy, int w, int h,
                      int dx, int dy, boolean mirror) {
        int k = Math.max(1, mSkin.getWidth() / 64);
        mSrc.set(sx * k, sy * k, (sx + w) * k, (sy + h) * k);
        if (mSrc.right > mSkin.getWidth() || mSrc.bottom > mSkin.getHeight()) return;
        mDst.set(x0 + dx * p, y0 + dy * p, x0 + (dx + w) * p, y0 + (dy + h) * p);
        canvas.save();
        if (mirror) canvas.scale(-1, 1, mDst.centerX(), mDst.centerY());
        canvas.drawBitmap(mSkin, mSrc, mDst, mPaint);
        canvas.restore();
    }

    private void placeholder(Canvas canvas, float x0, float y0, float p, int arm) {
        mPaint.setColor(Mug.SEL);
        canvas.drawRect(x0 + 4 * p, y0, x0 + 12 * p, y0 + 8 * p, mPaint);
        canvas.drawRect(x0 + (4 - arm) * p, y0 + 8 * p, x0 + (12 + arm) * p, y0 + 20 * p, mPaint);
        canvas.drawRect(x0 + 4 * p, y0 + 20 * p, x0 + 12 * p, y0 + 32 * p, mPaint);
        mPaint.setColor(Mug.BG);
        canvas.drawRect(x0 + 5 * p, y0 + 3 * p, x0 + 7 * p, y0 + 4 * p, mPaint);
        canvas.drawRect(x0 + 9 * p, y0 + 3 * p, x0 + 11 * p, y0 + 4 * p, mPaint);
    }
}
