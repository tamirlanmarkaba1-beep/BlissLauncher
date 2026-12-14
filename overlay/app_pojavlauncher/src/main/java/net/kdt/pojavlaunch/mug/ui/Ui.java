package net.kdt.pojavlaunch.mug.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Готовые элементы в общем стиле. */
public final class Ui {
    public static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    public static final int FILL = ViewGroup.LayoutParams.MATCH_PARENT;

    private Ui() {}

    public static TextView text(Context c, CharSequence value, float size, int color, Typeface face) {
        TextView t = new TextView(c);
        t.setText(value);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * Mug.unit(c));
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        return t;
    }

    public static TextView title(Context c, String value) {
        return text(c, value, 46, Mug.TEXT, Mug.regular(c));
    }

    public static TextView label(Context c, CharSequence value) {
        return text(c, value, 28, Mug.TEXT, Mug.regular(c));
    }

    public static TextView hint(Context c, CharSequence value) {
        TextView t = text(c, value, 22, Mug.DIM, Mug.regular(c));
        t.setIncludeFontPadding(true);
        return t;
    }

    public static TextView oneLine(TextView t) {
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    public static TextView button(Context c, String label, boolean primary, View.OnClickListener onClick) {
        TextView t = text(c, label, 26, primary ? Mug.ON_ACCENT : Mug.TEXT, Mug.bold(c));
        t.setGravity(Gravity.CENTER);
        t.setBackground(PixelDrawable.pressable(primary ? Mug.accent() : Mug.PANEL_HI, Mug.px(c, 6)));
        t.setPadding(Mug.px(c, 26), Mug.px(c, 16), Mug.px(c, 26), Mug.px(c, 16));
        t.setSingleLine(true);
        t.setClickable(true);
        t.setFocusable(true);
        t.setOnClickListener(onClick);
        return t;
    }

    public static EditText input(Context c, String hint, String value) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setTextSize(TypedValue.COMPLEX_UNIT_PX, 28 * Mug.unit(c));
        e.setTextColor(Mug.TEXT);
        e.setHintTextColor(Mug.DIM);
        e.setTypeface(Mug.regular(c));
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
                | android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        e.setBackground(new PixelDrawable(Mug.PANEL_HI, Mug.px(c, 6)));
        e.setPadding(Mug.px(c, 22), Mug.px(c, 16), Mug.px(c, 22), Mug.px(c, 16));
        return e;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams margins(Context c, int w, int h, float l, float t, float r, float b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(Mug.px(c, l), Mug.px(c, t), Mug.px(c, r), Mug.px(c, b));
        return p;
    }

    public static LinearLayout.LayoutParams weight(float weight) {
        return new LinearLayout.LayoutParams(0, WRAP, weight);
    }

    public static ScrollView scroll(Context c, View child) {
        ScrollView s = new ScrollView(c);
        s.addView(child, new ViewGroup.LayoutParams(FILL, WRAP));
        return s;
    }

    public static HorizontalScrollView sideScroll(Context c, View child) {
        HorizontalScrollView s = new HorizontalScrollView(c);
        s.setHorizontalScrollBarEnabled(false);
        s.addView(child, new ViewGroup.LayoutParams(WRAP, WRAP));
        return s;
    }

    public static View space(Context c, float w, float h) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(Mug.px(c, w), Mug.px(c, h)));
        return v;
    }
}
