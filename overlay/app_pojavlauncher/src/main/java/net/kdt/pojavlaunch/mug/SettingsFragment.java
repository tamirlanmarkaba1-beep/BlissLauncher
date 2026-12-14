package net.kdt.pojavlaunch.mug;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import net.kdt.pojavlaunch.Architecture;
import net.kdt.pojavlaunch.BuildConfig;
import net.kdt.pojavlaunch.CustomControlsActivity;
import net.kdt.pojavlaunch.LauncherActivity;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.contracts.OpenDocumentWithExtension;
import net.kdt.pojavlaunch.fragments.GamepadMapperFragment;
import net.kdt.pojavlaunch.mug.ui.ControlStyle;
import net.kdt.pojavlaunch.mug.ui.Mug;
import net.kdt.pojavlaunch.mug.ui.NavRail;
import net.kdt.pojavlaunch.mug.ui.PixelDrawable;
import net.kdt.pojavlaunch.mug.ui.PixelSlider;
import net.kdt.pojavlaunch.mug.ui.PixelToggle;
import net.kdt.pojavlaunch.mug.ui.Ui;
import net.kdt.pojavlaunch.multirt.MultiRTConfigDialog;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.prefs.screens.LauncherPreferenceFragment;
import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper;

/** Настройки, разбитые на разделы. */
public class SettingsFragment extends Fragment {
    public static final String TAG = "MugSettings";
    private static final String[] SECTIONS = {
            "Игра", "Кнопки в игре", "Управление", "Java", "Загрузки", "Интерфейс", "Эксперименты", "О лаунчере"};

    private int mSection;
    private LinearLayout mMenu, mContent;
    private ScrollView mScroll;
    private MultiRTConfigDialog mRuntimes;

    private final ActivityResultLauncher<Object> mPickRuntime =
            registerForActivityResult(new OpenDocumentWithExtension("xz"), data -> {
                if (data != null && getContext() != null) Tools.installRuntimeFromUri(getContext(), data);
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        Context c = requireContext();
        LinearLayout page = Ui.row(c);
        page.setBackgroundColor(Mug.BG);
        page.setPadding(Mug.px(c, 34), Mug.px(c, 18), 0, 0);

        LinearLayout left = Ui.column(c);
        left.addView(Ui.title(c, "настройки"), Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 0, 0, 16));
        mMenu = Ui.column(c);
        left.addView(Ui.scroll(c, mMenu), new LinearLayout.LayoutParams(Ui.FILL, 0, 1f));
        page.addView(left, new LinearLayout.LayoutParams(Mug.px(c, 300), Ui.FILL));

        mContent = Ui.column(c);
        mContent.setPadding(Mug.px(c, 30), 0, Mug.px(c, 34), Mug.px(c, 24));
        mScroll = Ui.scroll(c, mContent);
        page.addView(mScroll, new LinearLayout.LayoutParams(0, Ui.FILL, 1f));
        show(mSection);
        return page;
    }

    private void show(int section) {
        mSection = section;
        Context c = requireContext();
        mMenu.removeAllViews();
        for (int i = 0; i < SECTIONS.length; i++) {
            final int index = i;
            TextView b = Ui.button(c, SECTIONS[i], i == section, v -> {
                show(index);
                mScroll.scrollTo(0, 0);
            });
            b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            mMenu.addView(b, Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 0, 0, 10));
        }
        mContent.removeAllViews();
        switch (section) {
            case 0: game(); break;
            case 1: buttons(); break;
            case 2: controls(); break;
            case 3: java(); break;
            case 4: downloads(); break;
            case 5: look(); break;
            case 6: experiments(); break;
            default: about();
        }
    }

    // ---------- разделы ----------

    private void game() {
        Context c = requireContext();
        int total = Tools.getTotalDeviceMemory(c);
        int max = Architecture.is32BitsDevice() ? Math.min(1000, total) : total - (total < 3064 ? 800 : 1024);
        slider("Память для игры", "allocation", 256, Math.max(max, 512), 8,
                LauncherPreferences.PREF_RAM_ALLOCATION, " МБ");
        slider("Разрешение картинки", "resolutionRatio", 25, 100, 5,
                Math.round(LauncherPreferences.PREF_SCALE_FACTOR * 100), "%");
        note("Меньше разрешение — больше кадров. Рендерер выбирается отдельно для каждой сборки: долгое нажатие по ней на главной.");
        toggle("Играть под вырезом экрана", "ignoreNotch", false);
        toggle("Стабильная производительность", "sustainedPerformance", LauncherPreferences.PREF_SUSTAINED_PERFORMANCE);
        toggle("Альтернативная поверхность", "alternate_surface", LauncherPreferences.PREF_USE_ALTERNATE_SURFACE);
        toggle("Вертикальная синхронизация", "force_vsync", LauncherPreferences.PREF_FORCE_VSYNC);
        toggle("VSync в Zink", "vsync_in_zink", true);
    }

    private void buttons() {
        Context c = requireContext();
        TextView preview = Ui.text(c, "Прыжок", 30, Mug.TEXT, Mug.bold(c));
        preview.setGravity(Gravity.CENTER);
        Runnable paint = () -> {
            boolean on = ControlStyle.enabled();
            preview.setBackground(new PixelDrawable(on ? ControlStyle.fill() : 0x66000000, on ? Mug.px(c, 9) : 0));
            preview.setTextColor(on ? ControlStyle.textColor() : Mug.TEXT);
        };
        paint.run();
        mContent.addView(preview, Ui.margins(c, 220, 120, 0, 0, 0, 18));
        preview.getLayoutParams().width = Mug.px(c, 220);
        preview.getLayoutParams().height = Mug.px(c, 120);

        action("Расположение кнопок", "Двигать, менять размер, добавлять и назначать клавиши", "Редактор",
                () -> startActivity(new Intent(c, CustomControlsActivity.class)));
        card("Пиксельный стиль", "Выключи, если хочешь свои цвета для каждой кнопки из редактора",
                new PixelToggle(c, ControlStyle.enabled(), on -> {
                    Mug.prefs().edit().putBoolean(ControlStyle.KEY_ON, on).apply();
                    paint.run();
                }));
        choice("Цвет кнопок", ControlStyle.NAMES, Mug.prefs().getInt(ControlStyle.KEY_COLOR, 0), i -> {
            Mug.prefs().edit().putInt(ControlStyle.KEY_COLOR, i).apply();
            paint.run();
        });
        slider("Непрозрачность", ControlStyle.KEY_ALPHA, 20, 100, 5,
                Mug.prefs().getInt(ControlStyle.KEY_ALPHA, 75), "%", paint);
        slider("Размер кнопок", "buttonscale", 80, 250, 5, (int) LauncherPreferences.PREF_BUTTONSIZE, "%");
        toggle("Подписи большими буквами", "buttonAllCaps", true);
    }

    private void controls() {
        toggle("Отключить жесты", "disableGestures", false);
        toggle("Отключить двойной тап (смена руки)", "disableDoubleTap", false);
        slider("Долгое нажатие", "timeLongPressTrigger", 100, 1000, 10, 300, " мс");
        header("Мышь и клавиатура");
        slider("Размер курсора", "mousescale", 25, 300, 5, 100, "%");
        slider("Скорость мыши", "mousespeed", 25, 300, 5, 100, "%");
        toggle("Включать курсор при запуске", "mouse_start", false);
        toggle("Всегда захватывать мышь", "always_grab_mouse", false);
        toggle("Сдвигать экран под клавиатуру", "keyboardPanning", true);
        if (Tools.deviceSupportsGyro(requireContext())) {
            header("Гироскоп");
            toggle("Обзор наклоном телефона", "enableGyro", false);
            slider("Чувствительность", "gyroSensitivity", 25, 300, 5, 100, "%");
            toggle("Сглаживание", "gyroSmoothing", true);
            toggle("Инверсия по горизонтали", "gyroInvertX", false);
            toggle("Инверсия по вертикали", "gyroInvertY", false);
        }
        header("Геймпад");
        slider("Мёртвая зона стиков", "gamepad_deadzone_scale", 50, 200, 5, 100, "%");
        toggle("Передавать геймпад игре напрямую", "gamepadPassthruForced", false);
        action("Кнопки геймпада", "Переназначить", "Открыть", () -> Tools.swapFragment(requireActivity(),
                GamepadMapperFragment.class, GamepadMapperFragment.TAG, null));
    }

    private void java() {
        Context c = requireContext();
        action("Среды Java", "Лаунчер сам подбирает нужную; здесь можно добавить свою", "Открыть", () -> {
            if (mRuntimes == null) {
                mRuntimes = new MultiRTConfigDialog();
                mRuntimes.prepare(requireActivity(), mPickRuntime);
            }
            mRuntimes.show();
        });
        EditText args = Ui.input(c, "-XX:+UseG1GC …", LauncherPreferences.PREF_CUSTOM_JAVA_ARGS);
        header("Аргументы Java");
        mContent.addView(args, Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 0, 0, 10));
        mContent.addView(Ui.button(c, "Сохранить аргументы", false, v -> {
            Mug.prefs().edit().putString("javaArgs", args.getText().toString().trim()).apply();
            reloadPrefs();
            Toast.makeText(c, "Сохранено", Toast.LENGTH_SHORT).show();
        }), Ui.margins(c, Ui.WRAP, Ui.WRAP, 0, 0, 0, 16));
        action("Установить из .jar", "Установщики Forge, OptiFine и другие", "Выбрать", () -> {
            if (!Tools.hasOnlineProfile()) Tools.hasNoOnlineProfileDialog(requireActivity());
            else if (ProgressKeeper.getTaskCount() != 0) {
                Toast.makeText(c, R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
            } else Tools.installMod(requireActivity(), false);
        });
    }

    private void downloads() {
        choice("Источник файлов игры", new String[]{"Mojang", "BMCLAPI (зеркало)"},
                "bmclapi".equals(Mug.prefs().getString("downloadSource", "default")) ? 1 : 0, i -> {
                    Mug.prefs().edit().putString("downloadSource", i == 1 ? "bmclapi" : "default").apply();
                    reloadPrefs();
                });
        toggle("Проверять целостность библиотек", "checkLibraries", true);
        toggle("Проверять список версий", "verifyManifest", true);
    }

    private void look() {
        choice("Цвет акцента", Mug.ACCENT_NAMES, Mug.prefs().getInt(Mug.KEY_ACCENT, 0), i -> {
            Mug.prefs().edit().putInt(Mug.KEY_ACCENT, i).apply();
            restyle();
        });
        String[] sizes = {"80%", "90%", "100%", "110%", "120%"};
        choice("Размер интерфейса", sizes, (Mug.prefs().getInt(Mug.KEY_SCALE, 100) - 80) / 10, i -> {
            Mug.prefs().edit().putInt(Mug.KEY_SCALE, 80 + i * 10).apply();
            restyle();
        });
        toggle("Анимации меню", Mug.KEY_ANIM, true);
        toggle("Проверять серверы при открытии", "mug_ping_auto", true);
        toggle("Язык движка всегда английский", "force_english", false);
    }

    private void experiments() {
        note("Трогай, только если что-то не запускается.");
        toggle("Разрешить Sodium без предупреждения", "sodium_override", false);
        toggle("Привязать к большим ядрам", "bigCoreAffinity", false);
        toggle("Системный драйвер Vulkan для Zink", "zinkPreferSystemDriver", false);
        toggle("Сохранять шейдеры на диск", "dump_shaders", false);
        toggle("Плащи для офлайн-аккаунтов (Arc)", "arc_capes", false);
        toggle("Всегда включать TouchController", "forceEnableTouchController", false);
        slider("Вибрация TouchController", "touchControllerVibrateLength", 10, 1000, 10, 100, " мс");
    }

    private void about() {
        Context c = requireContext();
        ImageView logo = new ImageView(c);
        logo.setImageResource(R.drawable.mug_logo);
        mContent.addView(logo, new LinearLayout.LayoutParams(Mug.px(c, 160), Mug.px(c, 160)));
        header("MugLauncher");
        note("Версия " + BuildConfig.VERSION_NAME + "\nЗапуск игры: движок Amethyst (основан на PojavLauncher), "
                + "лицензия LGPLv3. Шрифт Nunito, лицензия SIL OFL. Моды: Modrinth.\n"
                + "Это не официальный продукт Mojang или Microsoft.");
        action("Лог последнего запуска", "Пригодится, если игра не запустилась", "Отправить",
                () -> Tools.shareLog(c));
        action("Папка игры", "Миры, скриншоты, настройки", "Открыть", () -> {
            if (Tools.isDemoProfile(c)) {
                Tools.hasNoOnlineProfileDialog(requireActivity(), getString(R.string.demo_unsupported),
                        getString(R.string.change_account));
            } else if (!Tools.hasOnlineProfile()) Tools.hasNoOnlineProfileDialog(requireActivity());
            else Tools.openPath(c, new java.io.File(Tools.DIR_GAME_HOME), false);
        });
        action("Все настройки движка", "Полный список, включая редкие", "Открыть",
                () -> Tools.swapFragment(requireActivity(), LauncherPreferenceFragment.class,
                        LauncherActivity.SETTING_FRAGMENT_TAG, null));
    }

    // ---------- элементы ----------

    private void reloadPrefs() {
        if (getContext() != null) LauncherPreferences.loadPreferences(getContext());
    }

    private void restyle() {
        NavRail nav = requireActivity().findViewById(R.id.mug_nav);
        nav.refresh();
        nav.requestLayout();
        // перерисовываем весь экран с новыми размерами и цветами
        getParentFragmentManager().beginTransaction().detach(this).commit();
        getParentFragmentManager().beginTransaction().attach(this).commit();
    }

    private void header(String text) {
        Context c = requireContext();
        mContent.addView(Ui.text(c, text, 32, Mug.accent(), Mug.bold(c)),
                Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 12, 0, 14));
    }

    private void note(String text) {
        mContent.addView(Ui.hint(requireContext(), text),
                Ui.margins(requireContext(), Ui.FILL, Ui.WRAP, 0, 0, 0, 14));
    }

    private LinearLayout box() {
        Context c = requireContext();
        LinearLayout box = Ui.column(c);
        box.setBackground(new PixelDrawable(Mug.PANEL, Mug.px(c, 9)));
        box.setPadding(Mug.px(c, 24), Mug.px(c, 18), Mug.px(c, 24), Mug.px(c, 18));
        mContent.addView(box, Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 0, 0, 12));
        return box;
    }

    private void card(String title, String sub, View control) {
        Context c = requireContext();
        LinearLayout row = Ui.row(c);
        LinearLayout texts = Ui.column(c);
        TextView t = Ui.label(c, title);
        t.setIncludeFontPadding(true);
        texts.addView(t);
        if (sub != null) texts.addView(Ui.hint(c, sub));
        LinearLayout.LayoutParams p = Ui.weight(1);
        p.rightMargin = Mug.px(c, 16);
        row.addView(texts, p);
        row.addView(control);
        box().addView(row);
    }

    private void toggle(String title, String key, boolean fallback) {
        card(title, null, new PixelToggle(requireContext(), Mug.prefs().getBoolean(key, fallback), on -> {
            Mug.prefs().edit().putBoolean(key, on).apply();
            reloadPrefs();
        }));
    }

    private void action(String title, String sub, String button, Runnable run) {
        card(title, sub, Ui.button(requireContext(), button, false, v -> run.run()));
    }

    private void slider(String title, String key, int min, int max, int step, int fallback, String unit) {
        slider(title, key, min, max, step, Mug.prefs().getInt(key, fallback), unit, null);
    }

    private void slider(String title, String key, int min, int max, int step, int value, String unit,
                        Runnable after) {
        Context c = requireContext();
        LinearLayout box = box();
        LinearLayout row = Ui.row(c);
        row.addView(Ui.label(c, title), Ui.weight(1));
        TextView number = Ui.text(c, value + unit, 26, Mug.accent(), Mug.bold(c));
        row.addView(number);
        box.addView(row);
        box.addView(new PixelSlider(c, min, max, step, value, (v, done) -> {
            number.setText(v + unit);
            if (!done) return;
            Mug.prefs().edit().putInt(key, v).apply();
            reloadPrefs();
            if (after != null) after.run();
        }), Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 8, 0, 0));
    }

    interface Pick {
        void pick(int index);
    }

    private void choice(String title, String[] names, int selected, Pick pick) {
        Context c = requireContext();
        LinearLayout box = box();
        box.addView(Ui.label(c, title), Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 0, 0, 12));
        box.addView(Ui.sideScroll(c, BuildDialogs.choice(c, names, selected, pick::pick)));
    }
}
