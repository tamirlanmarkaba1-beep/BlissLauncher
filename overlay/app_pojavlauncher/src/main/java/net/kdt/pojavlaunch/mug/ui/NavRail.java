package net.kdt.pojavlaunch.mug.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.core.content.ContextCompat;

import net.kdt.pojavlaunch.R;

/** Левое меню с макета: дом, книга (моды), профиль, шестерёнка. */
public class NavRail extends FrameLayout {
    public interface Listener {
        void onNavigate(int index);
    }

    private static final float[] CENTERS = {114, 279, 418, 546};
    private static final int[] ICONS = {R.drawable.mug_ic_home, R.drawable.mug_ic_book,
            R.drawable.mug_ic_person, R.drawable.mug_ic_settings};
    private static final String[] NAMES = {"Главная", "Моды", "Профиль", "Настройки"};

    private final ImageView[] mButtons = new ImageView[4];
    private final Paint mPaint = new Paint();
    private Listener mListener;
    private int mSelected = 0;

    public NavRail(Context context) {
        this(context, null);
    }

    public NavRail(Context context, AttributeSet attrs) {
        super(context, attrs);
        setWillNotDraw(false);
        mPaint.setColor(Mug.PANEL);
        for (int i = 0; i < 4; i++) {
            final int index = i;
            ImageView button = new ImageView(context);
            button.setScaleType(ImageView.ScaleType.FIT_CENTER);
            button.setContentDescription(NAMES[i]);
            button.setOnClickListener(v -> {
                if (mListener != null) mListener.onNavigate(index);
            });
            mButtons[i] = button;
            addView(button);
        }
        paintButtons();
    }

    public void setListener(Listener listener) {
        mListener = listener;
    }

    public void select(int index) {
        if (index == mSelected) return;
        mSelected = index;
        paintButtons();
        if (Mug.animations()) {
            View v = mButtons[index];
            v.setScaleX(0.85f);
            v.setScaleY(0.85f);
            v.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
        }
    }

    public void refresh() {
        paintButtons();
    }

    private void paintButtons() {
        for (int i = 0; i < 4; i++) {
            boolean on = i == mSelected;
            Drawable icon = ContextCompat.getDrawable(getContext(), ICONS[i]).mutate();
            icon.setTint(on ? Mug.ON_ACCENT : Mug.TEXT);
            mButtons[i].setImageDrawable(icon);
            mButtons[i].setBackground(on ? new PixelDrawable(Mug.accent(), Mug.px(getContext(), 7)) : null);
        }
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        Context c = getContext();
        int width = Mug.px(c, 204);
        int height = MeasureSpec.getSize(heightSpec);
        for (ImageView button : mButtons) {
            button.measure(MeasureSpec.makeMeasureSpec(Mug.px(c, 132), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(Mug.px(c, 120), MeasureSpec.EXACTLY));
            int pad = Mug.px(c, 30);
            button.setPadding(pad, Mug.px(c, 26), pad, Mug.px(c, 26));
        }
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        Context c = getContext();
        // если внизу появилась полоса загрузки, меню чуть сжимается
        float k = Math.min(1f, (bottom - top) / (636f * Mug.unit(c)));
        for (int i = 0; i < 4; i++) {
            int w = mButtons[i].getMeasuredWidth();
            int h = mButtons[i].getMeasuredHeight();
            int x = Mug.px(c, 28);
            int y = Math.round(Mug.px(c, CENTERS[i]) * k) - h / 2;
            mButtons[i].layout(x, y, x + w, y + h);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float main = Mug.px(getContext(), 180);
        float ledge = Mug.px(getContext(), 24);
        canvas.drawRect(0, 0, main, getHeight(), mPaint);
        canvas.drawRect(main, ledge, main + ledge, getHeight() - ledge, mPaint);
    }
}
