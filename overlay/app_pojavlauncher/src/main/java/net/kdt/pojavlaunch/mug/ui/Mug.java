package net.kdt.pojavlaunch.mug.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.util.DisplayMetrics;

import androidx.core.content.res.ResourcesCompat;

import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;

/** Цвета и размеры с макета. Все размеры заданы для высоты экрана 636, как на картинке. */
public final class Mug {
    public static final int BG = 0xFF17201F;
    public static final int PANEL = 0xFF2C3637;
    public static final int PANEL_HI = 0xFF3A4647;
    public static final int SEL = 0xFF809493;
    public static final int TEXT = 0xFFDBE5E4;
    public static final int DIM = 0xFF8FA3A2;
    public static final int BAD = 0xFFE59A95;
    public static final int GOOD = 0xFF9BE0A8;
    public static final int ON_ACCENT = 0xFF000000;

    public static final String KEY_ACCENT = "mug_accent";
    public static final String KEY_SCALE = "mug_ui_scale";
    public static final String KEY_ANIM = "mug_anim";

    public static final String[] ACCENT_NAMES = {"Мята", "Бирюза", "Лаванда", "Песок", "Персик"};
    public static final int[] ACCENTS = {0xFFC7EAE6, 0xFF6FD0D4, 0xFFD5CCF2, 0xFFEBDDB4, 0xFFF2C9B8};

    private Mug() {}

    public static SharedPreferences prefs() {
        return LauncherPreferences.DEFAULT_PREF;
    }

    public static int accent() {
        int i = prefs() == null ? 0 : prefs().getInt(KEY_ACCENT, 0);
        return ACCENTS[i < 0 || i >= ACCENTS.length ? 0 : i];
    }

    /** Единица макета в пикселях. */
    public static float unit(Context c) {
        DisplayMetrics m = c.getResources().getDisplayMetrics();
        float base = Math.min(m.widthPixels, m.heightPixels) / 636f;
        int scale = prefs() == null ? 100 : prefs().getInt(KEY_SCALE, 100);
        return base * scale / 100f;
    }

    public static int px(Context c, float design) {
        return Math.round(design * unit(c));
    }

    public static Typeface regular(Context c) {
        return ResourcesCompat.getFont(c, R.font.nunito_regular);
    }

    public static Typeface bold(Context c) {
        return ResourcesCompat.getFont(c, R.font.nunito_bold);
    }

    public static Typeface extra(Context c) {
        return ResourcesCompat.getFont(c, R.font.nunito_extrabold);
    }

    public static boolean animations() {
        return prefs() == null || prefs().getBoolean(KEY_ANIM, true);
    }
}
