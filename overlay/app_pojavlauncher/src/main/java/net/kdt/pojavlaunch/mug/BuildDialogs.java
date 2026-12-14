package net.kdt.pojavlaunch.mug;

import android.content.Context;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import net.kdt.pojavlaunch.JMinecraftVersionList;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;
import net.kdt.pojavlaunch.fragments.ProfileEditorFragment;
import net.kdt.pojavlaunch.fragments.ProfileTypeSelectFragment;
import net.kdt.pojavlaunch.mug.core.Versions;
import net.kdt.pojavlaunch.mug.ui.Mug;
import net.kdt.pojavlaunch.mug.ui.PixelDialog;
import net.kdt.pojavlaunch.mug.ui.Ui;
import net.kdt.pojavlaunch.tasks.AsyncVersionList;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import java.util.ArrayList;
import java.util.List;

/** Окна создания и настройки сборок. */
final class BuildDialogs {
    private BuildDialogs() {}

    /** Ряд кнопок, где выбрана одна. */
    static LinearLayout choice(Context c, String[] names, int selected, Choice listener) {
        LinearLayout row = Ui.row(c);
        fillChoice(c, row, names, selected, listener);
        return row;
    }

    interface Choice {
        void pick(int index);
    }

    private static void fillChoice(Context c, LinearLayout row, String[] names, int selected, Choice listener) {
        row.removeAllViews();
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            row.addView(Ui.button(c, names[i], i == selected, v -> {
                fillChoice(c, row, names, index, listener);
                listener.pick(index);
            }), Ui.margins(c, Ui.WRAP, Ui.WRAP, 0, 0, 14, 0));
        }
    }

    static void create(Fragment fragment, Runnable changed) {
        FragmentActivity activity = fragment.requireActivity();
        String[] ids = {"vanilla", "fabric", "quilt"};
        int[] loader = {1};
        String[] version = {null};

        JMinecraftVersionList list = (JMinecraftVersionList) ExtraCore.getValue(ExtraConstants.RELEASE_TABLE);
        if (list != null && list.latest != null) version[0] = list.latest.get("release");
        else new AsyncVersionList().getVersionList(v -> {
            if (v != null) ExtraCore.setValue(ExtraConstants.RELEASE_TABLE, v);
        }, false);

        PixelDialog dialog = new PixelDialog(activity, "Новая сборка");
        EditText name = Ui.input(activity, "Название сборки", "");
        TextView[] pick = new TextView[1];
        pick[0] = Ui.button(activity, versionLabel(version[0]), false, v -> versions(activity, chosen -> {
            version[0] = chosen;
            pick[0].setText(versionLabel(chosen));
        }));
        dialog.add(name)
                .add(Ui.sideScroll(activity, choice(activity, new String[]{"Ванилла", "Fabric", "Quilt"},
                        loader[0], i -> loader[0] = i)))
                .add(pick[0])
                .add(Ui.hint(activity, "Моды работают на Fabric и Quilt. Forge, NeoForge, OptiFine и модпаки — кнопка «Другое»."))
                .button("Другое", false, () -> {
                    Tools.swapFragment(activity, ProfileTypeSelectFragment.class, ProfileTypeSelectFragment.TAG, null);
                    return true;
                })
                .button("Отмена", false, null)
                .button("Создать", true, () -> {
                    if (version[0] == null) {
                        Toast.makeText(activity, "Выбери версию игры", Toast.LENGTH_SHORT).show();
                        return false;
                    }
                    String id = ids[loader[0]];
                    String title = name.getText().toString().trim();
                    if (title.isEmpty()) title = Versions.title(id) + " " + version[0];
                    if (!id.equals("vanilla") && !Tools.hasOnlineProfile()) {
                        Tools.hasNoOnlineProfileDialog(activity);
                        return false;
                    }
                    build(activity, title, version[0], id, changed);
                    return true;
                })
                .show();
    }

    private static String versionLabel(String v) {
        return v == null ? "Версия: выбрать ▾" : "Версия: " + v + "  ▾";
    }

    private static void build(FragmentActivity activity, String name, String mc, String loader, Runnable changed) {
        PixelDialog wait = new PixelDialog(activity, "Создаю сборку").message("Подожди пару секунд…");
        wait.dialog.setCancelable(false);
        wait.show();
        Bg.install(() -> MugBuilds.create(name, mc, loader), (key, error) -> {
            wait.dismiss();
            if (error != null) {
                new PixelDialog(activity, "Не получилось").message(String.valueOf(error.getMessage()))
                        .button("Понятно", true, null).show();
                return;
            }
            MugBuilds.select(key);
            changed.run();
        });
    }

    interface VersionPick {
        void pick(String id);
    }

    static void versions(FragmentActivity activity, VersionPick result) {
        JMinecraftVersionList list = (JMinecraftVersionList) ExtraCore.getValue(ExtraConstants.RELEASE_TABLE);
        if (list == null || list.versions == null) {
            Toast.makeText(activity, "Список версий ещё загружается, попробуй через пару секунд",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        PixelDialog dialog = new PixelDialog(activity, "Версия игры");
        LinearLayout items = Ui.column(activity);
        fillVersions(activity, items, list, false, dialog, result);
        dialog.add(choice(activity, new String[]{"Релизы", "Все версии"}, 0,
                i -> fillVersions(activity, items, list, i == 1, dialog, result)));
        dialog.add(items).button("Отмена", false, null).show();
    }

    private static void fillVersions(Context c, LinearLayout into, JMinecraftVersionList list, boolean all,
                                     PixelDialog dialog, VersionPick result) {
        into.removeAllViews();
        List<String> ids = new ArrayList<>();
        for (JMinecraftVersionList.Version v : list.versions) {
            if (all || "release".equals(v.type)) ids.add(v.id);
        }
        LinearLayout row = null;
        for (int i = 0; i < ids.size(); i++) {
            if (i % 4 == 0) {
                row = Ui.row(c);
                into.addView(row, Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 0, 0, 10));
            }
            String id = ids.get(i);
            TextView b = Ui.button(c, id, false, v -> {
                result.pick(id);
                dialog.dismiss();
            });
            b.setPadding(Mug.px(c, 6), Mug.px(c, 16), Mug.px(c, 6), Mug.px(c, 16));
            LinearLayout.LayoutParams p = Ui.weight(1);
            p.rightMargin = Mug.px(c, 10);
            row.addView(b, p);
        }
        // чтобы кнопки в неполном ряду не растягивались
        for (int i = ids.size(); row != null && i % 4 != 0; i++) {
            LinearLayout.LayoutParams p = Ui.weight(1);
            p.rightMargin = Mug.px(c, 10);
            row.addView(new android.view.View(c), p);
        }
    }

    static void menu(Fragment fragment, MugBuilds.Build b, Runnable changed) {
        FragmentActivity activity = fragment.requireActivity();
        PixelDialog d = new PixelDialog(activity, b.name);
        d.add(Ui.hint(activity, b.subtitle()));
        d.add(Ui.button(activity, "▶  Играть", true, v -> {
            d.dismiss();
            MugLaunch.play(activity, b, null);
        }));
        d.add(Ui.button(activity, "Моды этой сборки", false, v -> {
            d.dismiss();
            MugBuilds.select(b.key);
            Tools.swapFragment(activity, ModsFragment.class, ModsFragment.TAG, null);
        }));
        d.add(Ui.button(activity, "Настройки сборки", false, v -> {
            d.dismiss();
            edit(activity, b, changed);
        }));
        d.add(Ui.button(activity, "Открыть папку", false, v -> {
            d.dismiss();
            if (!Tools.hasOnlineProfile()) {
                Tools.hasNoOnlineProfileDialog(activity);
                return;
            }
            b.dir.mkdirs();
            Tools.openPath(activity, b.dir, false);
        }));
        d.add(Ui.button(activity, "Подробный редактор", false, v -> {
            d.dismiss();
            MugBuilds.select(b.key);
            Tools.swapFragment(activity, ProfileEditorFragment.class, ProfileEditorFragment.TAG, new android.os.Bundle(1));
        }));
        d.add(Ui.button(activity, "Удалить сборку", false, v -> {
            d.dismiss();
            new PixelDialog(activity, "Удалить «" + b.name + "»?")
                    .message("Пропадут моды, миры и настройки этой сборки.")
                    .button("Отмена", false, null)
                    .button("Удалить", true, () -> {
                        Bg.install(() -> {
                            MugBuilds.delete(b);
                            return true;
                        }, (ok, error) -> {
                            if (error != null) Toast.makeText(activity, String.valueOf(error.getMessage()),
                                    Toast.LENGTH_LONG).show();
                            changed.run();
                        });
                        return true;
                    })
                    .show();
        }));
        d.button("Закрыть", false, null).show();
    }

    private static void edit(FragmentActivity activity, MugBuilds.Build b, Runnable changed) {
        EditText name = Ui.input(activity, "Название", b.name);
        EditText args = Ui.input(activity, "Аргументы Java (пусто — общие)", b.profile.javaArgs);
        Tools.RenderersList renderers = Tools.getCompatibleRenderers(activity);
        String[] renderer = {b.profile.pojavRendererName};

        LinearLayout list = Ui.column(activity);
        fillRenderers(activity, list, renderers, renderer);

        new PixelDialog(activity, "Настройки сборки")
                .add(name)
                .add(Ui.label(activity, "Рендерер"))
                .add(list)
                .add(args)
                .button("Отмена", false, null)
                .button("Сохранить", true, () -> {
                    LauncherProfiles.load();
                    MinecraftProfile p = LauncherProfiles.mainProfileJson.profiles.get(b.key);
                    if (p != null) {
                        String title = name.getText().toString().trim();
                        if (!title.isEmpty()) p.name = title;
                        String a = args.getText().toString().trim();
                        p.javaArgs = a.isEmpty() ? null : a;
                        p.pojavRendererName = renderer[0];
                        LauncherProfiles.write();
                    }
                    changed.run();
                    return true;
                })
                .show();
    }

    private static void fillRenderers(Context c, LinearLayout into, Tools.RenderersList r, String[] selected) {
        into.removeAllViews();
        for (int i = -1; i < r.rendererIds.size(); i++) {
            String id = i < 0 ? null : r.rendererIds.get(i);
            String title = i < 0 ? "Авто" : r.rendererDisplayNames[i];
            boolean on = id == null ? selected[0] == null : id.equals(selected[0]);
            into.addView(Ui.button(c, title, on, v -> {
                selected[0] = id;
                fillRenderers(c, into, r, selected);
            }), Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 0, 0, 8));
        }
    }
}
