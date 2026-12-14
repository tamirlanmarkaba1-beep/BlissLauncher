package net.kdt.pojavlaunch.mug.ui;

import android.view.View;
import android.widget.TextView;

import net.kdt.pojavlaunch.Tools;

/** Кнопки поверх игры в том же пиксельном стиле, что и лаунчер. */
public final class ControlStyle {
    public static final String KEY_ON = "mug_pixel_buttons";
    public static final String KEY_COLOR = "mug_btn_color";
    public static final String KEY_ALPHA = "mug_btn_alpha";
    public static final String[] NAMES = {"Графит", "Акцент", "Тёмный", "Серый"};

    private ControlStyle() {}

    public static boolean enabled() {
        return Mug.prefs() != null && Mug.prefs().getBoolean(KEY_ON, true);
    }

    private static int choice() {
        int i = Mug.prefs().getInt(KEY_COLOR, 0);
        return i < 0 || i >= NAMES.length ? 0 : i;
    }

    public static int fill() {
        int[] colors = {Mug.PANEL, Mug.accent(), Mug.BG, Mug.SEL};
        int percent = Mug.prefs().getInt(KEY_ALPHA, 75);
        return (colors[choice()] & 0x00FFFFFF) | ((255 * percent / 100) << 24);
    }

    public static int textColor() {
        return choice() == 1 || choice() == 3 ? Mug.ON_ACCENT : Mug.TEXT;
    }

    /** @return false, если пиксельный стиль выключен и кнопку надо рисовать по-старому. */
    public static boolean apply(View view) {
        if (!enabled()) return false;
        view.setBackground(new PixelDrawable(fill(), Tools.dpToPx(5)));
        if (view instanceof TextView) {
            ((TextView) view).setTextColor(textColor());
            ((TextView) view).setTypeface(Mug.bold(view.getContext()));
        }
        return true;
    }
}
