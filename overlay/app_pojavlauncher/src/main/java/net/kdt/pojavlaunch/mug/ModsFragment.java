package net.kdt.pojavlaunch.mug;

import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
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

import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.contracts.OpenDocumentWithExtension;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;
import net.kdt.pojavlaunch.extra.ExtraListener;
import net.kdt.pojavlaunch.fragments.SearchModFragment;
import net.kdt.pojavlaunch.mug.core.BuildStore;
import net.kdt.pojavlaunch.mug.core.Http;
import net.kdt.pojavlaunch.mug.core.Modrinth;
import net.kdt.pojavlaunch.mug.core.Resolver;
import net.kdt.pojavlaunch.mug.core.Versions;
import net.kdt.pojavlaunch.mug.ui.Mug;
import net.kdt.pojavlaunch.mug.ui.PixelDialog;
import net.kdt.pojavlaunch.mug.ui.PixelDrawable;
import net.kdt.pojavlaunch.mug.ui.PixelToggle;
import net.kdt.pojavlaunch.mug.ui.Ui;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Вкладка «книга»: Modrinth прямо в лаунчере. */
public class ModsFragment extends Fragment {
    public static final String TAG = "MugMods";
    private static final String[] TABS = {"Моды", "Ресурспаки", "Шейдеры", "Мои файлы"};
    private static final String[] TYPES = {"mod", "resourcepack", "shader"};
    private static final String[] FOLDERS = {"mods", "resourcepacks", "shaderpacks"};
    private static final int INSTALLED_TAB = 3;
    /** Что прямо сейчас ставится: переживает перерисовку списка. */
    private static final Set<String> BUSY = new HashSet<>();

    private int mTab;
    private int mGeneration;
    private String mQuery = "";
    private MugBuilds.Build mBuild;
    private LinearLayout mList, mSearchRow;
    private TextView mBuildButton;

    private final ActivityResultLauncher<Object> mPickJar =
            registerForActivityResult(new OpenDocumentWithExtension("jar"), this::addJar);

    private final ExtraListener<Object> mVersions = (key, value) -> {
        Tools.runOnUiThread(this::reload);
        return false;
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        android.content.Context c = requireContext();
        LinearLayout page = Ui.column(c);
        page.setBackgroundColor(Mug.BG);
        page.setPadding(Mug.px(c, 34), Mug.px(c, 18), Mug.px(c, 34), 0);

        LinearLayout head = Ui.row(c);
        head.addView(Ui.title(c, "моды"), Ui.weight(1));
        mBuildButton = Ui.button(c, "Сборка", false, v -> chooseBuild());
        mBuildButton.setMaxWidth(Mug.px(c, 560));
        mBuildButton.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(mBuildButton, Ui.lp(Ui.WRAP, Ui.WRAP));
        page.addView(head);

        LinearLayout tabs = Ui.row(c);
        LinearLayout choice = BuildDialogs.choice(c, TABS, mTab, i -> {
            mTab = i;
            reload();
        });
        tabs.addView(choice);
        tabs.addView(Ui.button(c, "Модпаки", false, v -> {
            if (!Tools.hasOnlineProfile()) {
                Tools.hasNoOnlineProfileDialog(requireActivity());
                return;
            }
            Tools.swapFragment(requireActivity(), SearchModFragment.class, SearchModFragment.TAG, null);
        }));
        page.addView(Ui.sideScroll(c, tabs), Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 14, 0, 0));

        mSearchRow = Ui.row(c);
        EditText search = Ui.input(c, "Поиск на Modrinth", mQuery);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        Runnable go = () -> {
            mQuery = search.getText().toString();
            reload();
        };
        search.setOnEditorActionListener((v, action, event) -> {
            go.run();
            return true;
        });
        mSearchRow.addView(search, Ui.weight(1));
        mSearchRow.addView(Ui.button(c, "Найти", true, v -> go.run()),
                Ui.margins(c, Ui.WRAP, Ui.WRAP, 14, 0, 0, 0));
        page.addView(mSearchRow, Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 14, 0, 0));

        mList = Ui.column(c);
        mList.setPadding(0, Mug.px(c, 14), 0, Mug.px(c, 20));
        ScrollView scroll = Ui.scroll(c, mList);
        page.addView(scroll, new LinearLayout.LayoutParams(Ui.FILL, 0, 1f));
        return page;
    }

    @Override
    public void onResume() {
        super.onResume();
        ExtraCore.addExtraListener(ExtraConstants.RELEASE_TABLE, mVersions);
        reload();
    }

    @Override
    public void onPause() {
        ExtraCore.removeExtraListenerFromValue(ExtraConstants.RELEASE_TABLE, mVersions);
        super.onPause();
    }

    private void chooseBuild() {
        PixelDialog d = new PixelDialog(requireActivity(), "Куда ставить");
        for (MugBuilds.Build b : MugBuilds.all()) {
            boolean on = mBuild != null && mBuild.key.equals(b.key);
            d.add(Ui.button(requireContext(), b.name + "  ·  " + b.subtitle(), on, v -> {
                MugBuilds.select(b.key);
                d.dismiss();
                reload();
            }));
        }
        d.button("Закрыть", false, null).show();
    }

    private void message(String text) {
        TextView t = Ui.hint(requireContext(), text);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 26 * Mug.unit(requireContext()));
        mList.addView(t, Ui.margins(requireContext(), Ui.FILL, Ui.WRAP, 0, 10, 0, 10));
    }

    private void reload() {
        if (!isAdded() || mList == null) return;
        mGeneration++;
        mBuild = MugBuilds.current();
        mList.removeAllViews();
        mSearchRow.setVisibility(mTab == INSTALLED_TAB ? View.GONE : View.VISIBLE);
        if (mBuild == null) {
            message("Сначала создай сборку на главной.");
            return;
        }
        mBuildButton.setText(mBuild.name + " · " + mBuild.subtitle() + "  ▾");
        if (mTab == INSTALLED_TAB) {
            showInstalled();
            return;
        }
        if (mBuild.mc == null) {
            message("Загружается список версий игры…");
            return;
        }
        if (mTab == 0 && mBuild.loader.equals("vanilla")) {
            message("В ванильной сборке моды не работают. Выбери сборку с Fabric или создай новую.");
            mList.addView(Ui.button(requireContext(), "Создать сборку", true,
                    v -> BuildDialogs.create(this, this::reload)), Ui.lp(Ui.WRAP, Ui.WRAP));
            return;
        }
        if (mTab == 2) message("Для шейдеров в сборке нужен OptiFine или мод Iris. Мощному телефону будет проще.");
        search(0, mGeneration);
    }

    private List<String> searchLoaders() {
        return mTab == 0 ? Versions.modrinthLoaders(mBuild.loader) : null;
    }

    private static final class Page {
        List<Modrinth.Project> projects;
        Set<String> installed;
    }

    private void search(int offset, int generation) {
        TextView wait = Ui.hint(requireContext(), "Ищу…");
        mList.addView(wait);
        MugBuilds.Build build = mBuild;
        String type = TYPES[mTab];
        String query = mQuery;
        List<String> loaders = searchLoaders();
        Bg.call(() -> {
            Page p = new Page();
            p.installed = new BuildStore(build.dir).installedProjects();
            p.projects = new Modrinth(new Http()).search(query, type, build.mc, loaders, offset);
            return p;
        }, (page, error) -> {
            if (!isAdded() || generation != mGeneration) return;
            mList.removeView(wait);
            if (error != null) {
                message("Не получилось связаться с Modrinth: " + error.getMessage());
                mList.addView(Ui.button(requireContext(), "Повторить", true, v -> reload()), Ui.lp(Ui.WRAP, Ui.WRAP));
                return;
            }
            if (page.projects.isEmpty() && offset == 0) message("Ничего не нашлось под " + build.subtitle() + ".");
            for (Modrinth.Project project : page.projects) addProject(project, page.installed.contains(project.id));
            if (page.projects.size() == 20) {
                TextView more = Ui.button(requireContext(), "Показать ещё", false, null);
                more.setOnClickListener(v -> {
                    mList.removeView(more);
                    search(offset + 20, generation);
                });
                mList.addView(more, Ui.lp(Ui.FILL, Ui.WRAP));
            }
        });
    }

    private LinearLayout card() {
        android.content.Context c = requireContext();
        LinearLayout row = Ui.row(c);
        row.setBackground(new PixelDrawable(Mug.PANEL, Mug.px(c, 9)));
        row.setPadding(Mug.px(c, 20), Mug.px(c, 16), Mug.px(c, 20), Mug.px(c, 16));
        mList.addView(row, Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 0, 0, 12));
        return row;
    }

    private static String downloads(long n) {
        if (n >= 1000000) return String.format(Locale.US, "%.1f млн", n / 1000000.0);
        if (n >= 1000) return (n / 1000) + " тыс.";
        return String.valueOf(n);
    }

    private void addProject(Modrinth.Project p, boolean installed) {
        android.content.Context c = requireContext();
        LinearLayout row = card();

        ImageView icon = new ImageView(c);
        icon.setBackground(new PixelDrawable(Mug.PANEL_HI, Mug.px(c, 6)));
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        row.addView(icon, new LinearLayout.LayoutParams(Mug.px(c, 96), Mug.px(c, 96)));
        Bg.image(p.iconUrl, icon);

        LinearLayout info = Ui.column(c);
        info.addView(Ui.oneLine(Ui.text(c, p.title, 28, Mug.TEXT, Mug.bold(c))));
        TextView description = Ui.hint(c, p.description);
        description.setMaxLines(2);
        description.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(description);
        info.addView(Ui.text(c, "Скачиваний: " + downloads(p.downloads), 19, Mug.SEL, Mug.regular(c)));
        LinearLayout.LayoutParams ip = Ui.weight(1);
        ip.leftMargin = ip.rightMargin = Mug.px(c, 20);
        row.addView(info, ip);

        boolean busy = BUSY.contains(mBuild.key + p.id);
        TextView button = Ui.button(c, busy ? "Ставлю…" : installed ? "Обновить" : "Установить",
                !installed, null);
        button.setEnabled(!busy);
        button.setGravity(Gravity.CENTER);
        button.setOnClickListener(v -> install(p, button));
        row.addView(button, new LinearLayout.LayoutParams(Mug.px(c, 230), Ui.WRAP));
    }

    private void install(Modrinth.Project project, TextView button) {
        MugBuilds.Build build = mBuild;
        int tab = mTab;
        String token = build.key + project.id;
        if (!BUSY.add(token)) return;
        button.setText("Ставлю…");
        button.setEnabled(false);
        android.content.Context app = requireContext().getApplicationContext();
        Bg.install(() -> {
            Http http = new Http();
            Modrinth api = new Modrinth(http);
            BuildStore store = new BuildStore(build.dir);
            List<String> loaders = tab == 0 ? Versions.modrinthLoaders(build.loader) : null;
            Modrinth.Version version = Modrinth.best(api.versions(project.id, build.mc, loaders));
            // паки часто подходят и для более новых версий, чем у них записано
            if (version == null && tab != 0) version = Modrinth.best(api.versions(project.id, null, null));
            if (version == null) throw new IOException("Нет версии под " + build.subtitle());
            Resolver.Plan plan;
            if (tab == 0) {
                plan = new Resolver(api).resolve(version, build.mc, loaders, store.installedProjects(api));
            } else {
                plan = new Resolver.Plan();
                plan.versions.add(version);
            }
            List<String> titles = store.install(plan, FOLDERS[tab], api, http);
            return report(titles, plan.warnings);
        }, (text, error) -> {
            BUSY.remove(token);
            if (!isAdded()) {
                Toast.makeText(app, error == null ? "Установлено: " + project.title
                        : "Не установилось: " + project.title, Toast.LENGTH_LONG).show();
                return;
            }
            button.setEnabled(true);
            button.setText(error == null ? "✓ Готово" : "Установить");
            new PixelDialog(requireActivity(), error == null ? "Установлено" : "Не получилось")
                    .message(error == null ? text : String.valueOf(error.getMessage()))
                    .button("Хорошо", true, null)
                    .show();
        });
    }

    private static String report(List<String> titles, List<String> warnings) {
        StringBuilder sb = new StringBuilder();
        if (titles.isEmpty()) sb.append("Всё нужное уже стоит.");
        else if (titles.size() == 1) sb.append(titles.get(0));
        else {
            // сам мод в плане последний, всё до него — зависимости
            sb.append(titles.get(titles.size() - 1)).append("\n\nВместе с зависимостями:");
            for (int i = 0; i < titles.size() - 1; i++) sb.append("\n• ").append(titles.get(i));
        }
        for (String warning : warnings) sb.append("\n\n⚠ ").append(warning);
        return sb.toString();
    }

    private void showInstalled() {
        android.content.Context c = requireContext();
        MugBuilds.Build build = mBuild;

        LinearLayout actions = Ui.row(c);
        actions.addView(Ui.button(c, "+ Добавить .jar", true, v -> {
            if (!Tools.hasOnlineProfile()) {
                Tools.hasNoOnlineProfileDialog(requireActivity());
                return;
            }
            mPickJar.launch(null);
        }));
        if (!build.loader.equals("vanilla")) {
            actions.addView(Ui.button(c, "Доставить зависимости", false, v -> fixDependencies(build)),
                    Ui.margins(c, Ui.WRAP, Ui.WRAP, 14, 0, 0, 0));
        }
        mList.addView(actions, Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 0, 0, 14));

        BuildStore store = new BuildStore(build.dir);
        String[] headers = {"Моды", "Ресурспаки", "Шейдеры"};
        boolean any = false;
        for (int f = 0; f < FOLDERS.length; f++) {
            List<BuildStore.Entry> entries = store.list(FOLDERS[f]);
            if (entries.isEmpty()) continue;
            any = true;
            mList.addView(Ui.label(c, headers[f] + " (" + entries.size() + ")"),
                    Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 8, 0, 12));
            boolean mods = f == 0;
            for (BuildStore.Entry e : entries) {
                LinearLayout row = card();
                row.addView(Ui.oneLine(Ui.label(c, e.name)), Ui.weight(1));
                if (mods) {
                    row.addView(new PixelToggle(c, e.enabled, on -> {
                        if (!store.setEnabled(e, on)) {
                            Toast.makeText(c, "Не получилось переименовать файл", Toast.LENGTH_SHORT).show();
                        }
                    }), Ui.margins(c, Ui.WRAP, Ui.WRAP, 14, 0, 0, 0));
                }
                row.addView(Ui.button(c, "✕", false, v -> new PixelDialog(requireActivity(), "Удалить?")
                        .message(e.name)
                        .button("Отмена", false, null)
                        .button("Удалить", true, () -> {
                            try {
                                store.delete(e);
                            } catch (IOException x) {
                                Toast.makeText(c, x.getMessage(), Toast.LENGTH_LONG).show();
                            }
                            reload();
                            return true;
                        })
                        .show()), Ui.margins(c, Ui.WRAP, Ui.WRAP, 14, 0, 0, 0));
            }
        }
        if (!any) message("Пока пусто.");
    }

    private void fixDependencies(MugBuilds.Build build) {
        if (build.mc == null) {
            Toast.makeText(requireContext(), "Список версий ещё загружается", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(requireContext(), "Проверяю зависимости…", Toast.LENGTH_SHORT).show();
        Bg.install(() -> {
            Http http = new Http();
            Modrinth api = new Modrinth(http);
            BuildStore store = new BuildStore(build.dir);
            List<String> loaders = Versions.modrinthLoaders(build.loader);
            Resolver.Plan plan = new Resolver(api).missing(store.identifyMods(api), build.mc, loaders,
                    store.installedProjects(api));
            List<String> titles = store.install(plan, "mods", api, http);
            StringBuilder sb = new StringBuilder();
            if (titles.isEmpty()) sb.append("Все зависимости на месте.");
            else {
                sb.append("Добавлено:");
                for (String t : titles) sb.append("\n• ").append(t);
            }
            for (String w : plan.warnings) sb.append("\n\n⚠ ").append(w);
            return sb.toString();
        }, (text, error) -> {
            if (!isAdded()) return;
            reload();
            new PixelDialog(requireActivity(), "Зависимости")
                    .message(error == null ? text : "Не получилось: " + error.getMessage())
                    .button("Хорошо", true, null)
                    .show();
        });
    }

    private void addJar(Uri uri) {
        if (uri == null || getContext() == null) return;
        android.content.Context app = getContext().getApplicationContext();
        MugBuilds.Build build = MugBuilds.current();
        if (build == null) return;
        Bg.install(() -> {
            String name = BuildStore.safeName(Tools.getFileName(app, uri));
            if (!name.toLowerCase(Locale.ROOT).endsWith(".jar")) throw new IOException("Нужен файл .jar");
            File mods = new File(build.dir, "mods");
            if (!mods.isDirectory() && !mods.mkdirs()) throw new IOException("Нет доступа к папке модов");
            InputStream in = app.getContentResolver().openInputStream(uri);
            if (in == null) throw new IOException("Не удалось открыть файл");
            try {
                OutputStream out = new FileOutputStream(new File(mods, name));
                try {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                } finally {
                    out.close();
                }
            } finally {
                in.close();
            }
            return new ArrayList<String>();
        }, (ignored, error) -> {
            if (error != null) {
                Toast.makeText(app, String.valueOf(error.getMessage()), Toast.LENGTH_LONG).show();
                return;
            }
            if (!isAdded()) return;
            reload();
            if (!build.loader.equals("vanilla")) fixDependencies(build);
        });
    }
}
