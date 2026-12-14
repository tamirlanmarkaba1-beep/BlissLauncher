package net.kdt.pojavlaunch.mug.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Окно в стиле приложения вместо системного диалога. */
public class PixelDialog {
    public final Dialog dialog;
    public final LinearLayout body;
    private final LinearLayout mButtons;
    private final Activity mActivity;

    public PixelDialog(Activity activity, String title) {
        mActivity = activity;
        dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = Ui.column(activity);
        root.setBackground(new PixelDrawable(Mug.PANEL, Mug.px(activity, 14)));
        root.setPadding(Mug.px(activity, 36), Mug.px(activity, 26), Mug.px(activity, 36), Mug.px(activity, 26));
        root.addView(Ui.oneLine(Ui.text(activity, title, 36, Mug.TEXT, Mug.extra(activity))));

        body = Ui.column(activity);
        ScrollView scroll = Ui.scroll(activity, body);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(Ui.FILL, 0, 1f);
        sp.topMargin = Mug.px(activity, 18);
        root.addView(scroll, sp);

        mButtons = Ui.row(activity);
        mButtons.setGravity(Gravity.END);
        root.addView(mButtons, Ui.margins(activity, Ui.FILL, Ui.WRAP, 0, 18, 0, 0));
        dialog.setContentView(root);
    }

    public PixelDialog message(CharSequence text) {
        TextView t = Ui.label(mActivity, text);
        t.setIncludeFontPadding(true);
        body.addView(t);
        return this;
    }

    public PixelDialog add(View view) {
        body.addView(view, Ui.margins(mActivity, Ui.FILL, Ui.WRAP, 0, 0, 0, 14));
        return this;
    }

    /** Кнопка закрывает окно, если action вернул true или его нет. */
    public PixelDialog button(String label, boolean primary, Action action) {
        mButtons.addView(Ui.button(mActivity, label, primary, v -> {
            if (action == null || action.run()) dismiss();
        }), Ui.margins(mActivity, Ui.WRAP, Ui.WRAP, 16, 0, 0, 0));
        return this;
    }

    public interface Action {
        boolean run();
    }

    public PixelDialog show() {
        if (mActivity.isFinishing()) return this;
        DisplayMetrics m = mActivity.getResources().getDisplayMetrics();
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        // без FLAG_NOT_FOCUSABLE окно вернуло бы системные панели
        w.setFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        dialog.show();
        w.getDecorView().setSystemUiVisibility(mActivity.getWindow().getDecorView().getSystemUiVisibility());
        w.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        int width = Math.min(Math.round(m.widthPixels * 0.9f), Mug.px(mActivity, 900));
        w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        return this;
    }

    public void dismiss() {
        try {
            dialog.dismiss();
        } catch (IllegalArgumentException ignored) {
            // активити уже закрыта
        }
    }
}
