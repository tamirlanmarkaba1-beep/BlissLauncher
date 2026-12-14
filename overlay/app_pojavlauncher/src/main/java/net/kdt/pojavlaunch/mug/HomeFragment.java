package net.kdt.pojavlaunch.mug;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.Base64;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;
import net.kdt.pojavlaunch.extra.ExtraListener;
import net.kdt.pojavlaunch.mug.core.Http;
import net.kdt.pojavlaunch.mug.core.ServerPing;
import net.kdt.pojavlaunch.mug.ui.Mug;
import net.kdt.pojavlaunch.mug.ui.PixelDialog;
import net.kdt.pojavlaunch.mug.ui.PixelDrawable;
import net.kdt.pojavlaunch.mug.ui.Ui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Главная: ряд сборок и ряд серверов, как на макете. */
public class HomeFragment extends Fragment {
    private static final Map<String, ServerPing.Status> PINGS = new HashMap<>();
    private static final Map<String, Boolean> OFFLINE = new HashMap<>();

    private LinearLayout mBuildRow, mServerRow;
    private final ExtraListener<Object> mVersions = (key, value) -> {
        Tools.runOnUiThread(this::fillBuilds);
        return false;
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        android.content.Context c = requireContext();
        LinearLayout page = Ui.column(c);
        page.setPadding(Mug.px(c, 34), 0, 0, Mug.px(c, 11));

        LinearLayout head = Ui.row(c);
        head.addView(Ui.title(c, "сборки"), Ui.weight(1));
        head.addView(Ui.button(c, "▶  Играть", true,
                        v -> MugLaunch.play(requireActivity(), MugBuilds.current(), null)),
                Ui.margins(c, Ui.WRAP, Ui.WRAP, 0, 0, 54, 0));
        page.addView(head, Ui.margins(c, Ui.FILL, 95, 0, 0, 0, 0));
        head.getLayoutParams().height = Mug.px(c, 95);

        mBuildRow = Ui.row(c);
        page.addView(Ui.sideScroll(c, mBuildRow));

        LinearLayout serverHead = Ui.row(c);
        serverHead.addView(Ui.title(c, "сервера"), Ui.weight(1));
        serverHead.addView(Ui.button(c, "Обновить", false, v -> pingAll()),
                Ui.margins(c, Ui.WRAP, Ui.WRAP, 0, 0, 54, 0));
        page.addView(serverHead, new LinearLayout.LayoutParams(Ui.FILL, Mug.px(c, 113)));

        mServerRow = Ui.row(c);
        page.addView(Ui.sideScroll(c, mServerRow));

        ScrollView scroll = Ui.scroll(c, page);
        scroll.setBackgroundColor(Mug.BG);
        return scroll;
    }

    @Override
    public void onResume() {
        super.onResume();
        ExtraCore.addExtraListener(ExtraConstants.RELEASE_TABLE, mVersions);
        fillBuilds();
        fillServers();
        if (Mug.prefs().getBoolean("mug_ping_auto", true)) pingAll();
    }

    @Override
    public void onPause() {
        ExtraCore.removeExtraListenerFromValue(ExtraConstants.RELEASE_TABLE, mVersions);
        super.onPause();
    }

    private FrameLayout tile(int color) {
        FrameLayout tile = new FrameLayout(requireContext());
        tile.setBackground(PixelDrawable.pressable(color, Mug.px(requireContext(), 11)));
        return tile;
    }

    private void addTile(LinearLayout row, View tile) {
        int size = Mug.px(requireContext(), 205);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(size, size);
        p.rightMargin = Mug.px(requireContext(), 60);
        row.addView(tile, p);
    }

    private View plusTile(String label, View.OnClickListener click) {
        android.content.Context c = requireContext();
        FrameLayout tile = tile(Mug.PANEL);
        LinearLayout inner = Ui.column(c);
        inner.setGravity(Gravity.CENTER);
        ImageView plus = new ImageView(c);
        Drawable d = ContextCompat.getDrawable(c, R.drawable.mug_ic_add).mutate();
        d.setTint(Mug.SEL);
        plus.setImageDrawable(d);
        inner.addView(plus, new LinearLayout.LayoutParams(Mug.px(c, 80), Mug.px(c, 80)));
        inner.addView(Ui.text(c, label, 22, Mug.DIM, Mug.regular(c)));
        tile.addView(inner, new FrameLayout.LayoutParams(Ui.FILL, Ui.FILL));
        tile.setOnClickListener(click);
        return tile;
    }

    private View emptyTile() {
        View v = new View(requireContext());
        v.setBackground(new PixelDrawable(Mug.PANEL, Mug.px(requireContext(), 11)));
        return v;
    }

    private void captions(FrameLayout tile, String name, String sub, int nameColor, int subColor) {
        android.content.Context c = requireContext();
        LinearLayout box = Ui.column(c);
        box.setPadding(Mug.px(c, 16), 0, Mug.px(c, 16), Mug.px(c, 20));
        TextView title = Ui.oneLine(Ui.text(c, name, 26, nameColor, Mug.bold(c)));
        title.setGravity(Gravity.CENTER);
        TextView small = Ui.oneLine(Ui.text(c, sub, 19, subColor, Mug.regular(c)));
        small.setGravity(Gravity.CENTER);
        small.setPadding(0, Mug.px(c, 6), 0, 0);
        box.addView(title, Ui.lp(Ui.FILL, Ui.WRAP));
        box.addView(small, Ui.lp(Ui.FILL, Ui.WRAP));
        tile.addView(box, new FrameLayout.LayoutParams(Ui.FILL, Ui.WRAP, Gravity.BOTTOM));
    }

    private void fillBuilds() {
        if (!isAdded() || mBuildRow == null) return;
        android.content.Context c = requireContext();
        mBuildRow.removeAllViews();
        MugBuilds.Build current = MugBuilds.current();
        List<MugBuilds.Build> all = MugBuilds.all();
        for (MugBuilds.Build b : all) {
            boolean selected = current != null && current.key.equals(b.key);
            FrameLayout tile = tile(selected ? Mug.SEL : Mug.PANEL);
            int main = selected ? Mug.BG : Mug.TEXT;
            if (selected) {
                ImageView play = new ImageView(c);
                Drawable d = ContextCompat.getDrawable(c, R.drawable.mug_ic_play).mutate();
                d.setTint(Mug.BG);
                play.setImageDrawable(d);
                FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Mug.px(c, 100), Mug.px(c, 100),
                        Gravity.TOP | Gravity.CENTER_HORIZONTAL);
                p.topMargin = Mug.px(c, 26);
                tile.addView(play, p);
                TextView more = Ui.text(c, "⋮", 40, Mug.BG, Mug.extra(c));
                more.setGravity(Gravity.CENTER);
                more.setOnClickListener(v -> buildMenu(b));
                tile.addView(more, new FrameLayout.LayoutParams(Mug.px(c, 64), Mug.px(c, 70), Gravity.TOP | Gravity.END));
            } else {
                String first = b.name.isEmpty() ? "?" : b.name.substring(0, b.name.offsetByCodePoints(0, 1));
                TextView letter = Ui.text(c, first.toUpperCase(), 72, Mug.accent(), Mug.extra(c));
                letter.setGravity(Gravity.CENTER);
                FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Ui.FILL, Mug.px(c, 100), Gravity.TOP);
                p.topMargin = Mug.px(c, 24);
                tile.addView(letter, p);
            }
            captions(tile, b.name, b.subtitle(), main, selected ? Mug.BG : Mug.DIM);
            tile.setOnClickListener(v -> {
                if (selected) {
                    MugLaunch.play(requireActivity(), b, null);
                } else {
                    MugBuilds.select(b.key);
                    fillBuilds();
                }
            });
            tile.setOnLongClickListener(v -> {
                buildMenu(b);
                return true;
            });
            addTile(mBuildRow, tile);
        }
        addTile(mBuildRow, plusTile("новая сборка", v -> BuildDialogs.create(this, this::fillBuilds)));
        for (int i = all.size() + 1; i < 3; i++) addTile(mBuildRow, emptyTile());
    }

    private void buildMenu(MugBuilds.Build b) {
        BuildDialogs.menu(this, b, this::fillBuilds);
    }

    private void fillServers() {
        if (!isAdded() || mServerRow == null) return;
        android.content.Context c = requireContext();
        mServerRow.removeAllViews();
        List<Servers.Server> list = Servers.load();
        for (int i = 0; i < list.size(); i++) {
            final int index = i;
            Servers.Server s = list.get(i);
            ServerPing.Status status = PINGS.get(s.address);
            boolean offline = Boolean.TRUE.equals(OFFLINE.get(s.address));
            FrameLayout tile = tile(Mug.PANEL);

            ImageView icon = new ImageView(c);
            Bitmap favicon = status == null ? null : favicon(status.favicon);
            if (favicon != null) {
                BitmapDrawable d = new BitmapDrawable(getResources(), favicon);
                d.setFilterBitmap(false);
                icon.setImageDrawable(d);
            } else {
                Drawable d = ContextCompat.getDrawable(c, R.drawable.mug_ic_play).mutate();
                d.setTint(Mug.SEL);
                icon.setImageDrawable(d);
            }
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Mug.px(c, 90), Mug.px(c, 90),
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            p.topMargin = Mug.px(c, 28);
            tile.addView(icon, p);

            String line = status != null ? "● " + status.online + "/" + status.max
                    : offline ? "● не отвечает" : "проверяю…";
            captions(tile, s.name, line, Mug.TEXT, status != null ? Mug.GOOD : offline ? Mug.BAD : Mug.DIM);
            tile.setOnClickListener(v -> serverMenu(index));
            addTile(mServerRow, tile);
        }
        addTile(mServerRow, plusTile("добавить сервер", v -> editServer(-1)));
        for (int i = list.size() + 1; i < 3; i++) addTile(mServerRow, emptyTile());
    }

    private static Bitmap favicon(String data) {
        if (data == null || !data.startsWith("data:image/png;base64,")) return null;
        try {
            byte[] bytes = Base64.decode(data.substring(22).replace("\n", ""), Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void pingAll() {
        for (Servers.Server s : Servers.load()) {
            final String address = s.address;
            Bg.call(() -> ServerPing.ping(address, new Http(), 5000), (status, error) -> {
                if (status != null) {
                    PINGS.put(address, status);
                    OFFLINE.remove(address);
                } else {
                    PINGS.remove(address);
                    OFFLINE.put(address, true);
                }
                fillServers();
            });
        }
    }

    private void serverMenu(int index) {
        FragmentActivity activity = requireActivity();
        List<Servers.Server> list = Servers.load();
        if (index >= list.size()) return;
        Servers.Server s = list.get(index);
        ServerPing.Status status = PINGS.get(s.address);
        MugBuilds.Build build = MugBuilds.current();

        StringBuilder text = new StringBuilder(s.address);
        if (status != null) {
            if (!status.motd.isEmpty()) text.append("\n\n").append(status.motd);
            text.append("\n\nИгроков: ").append(status.online).append(" из ").append(status.max)
                    .append("\nВерсия сервера: ").append(status.version)
                    .append("\nОтклик: ").append(status.pingMs).append(" мс");
        }
        if (build != null) text.append("\n\nЗапустится сборка «").append(build.name).append("» (")
                .append(build.subtitle()).append(")");

        new PixelDialog(activity, s.name)
                .message(text)
                .button("Удалить", false, () -> {
                    List<Servers.Server> now = Servers.load();
                    if (index < now.size()) now.remove(index);
                    Servers.save(now);
                    fillServers();
                    return true;
                })
                .button("Изменить", false, () -> {
                    editServer(index);
                    return true;
                })
                .button("▶  Играть", true, () -> {
                    MugLaunch.play(activity, build, s.address);
                    return true;
                })
                .show();
    }

    private void editServer(int index) {
        android.content.Context c = requireContext();
        List<Servers.Server> list = Servers.load();
        Servers.Server old = index >= 0 && index < list.size() ? list.get(index) : null;
        EditText name = Ui.input(c, "Название", old == null ? "" : old.name);
        EditText address = Ui.input(c, "Адрес, например mc.example.com:25565", old == null ? "" : old.address);
        new PixelDialog(requireActivity(), old == null ? "Новый сервер" : "Сервер")
                .add(name)
                .add(address)
                .button("Отмена", false, null)
                .button("Сохранить", true, () -> {
                    String a = address.getText().toString().trim();
                    if (ServerPing.parse(a) == null) {
                        Toast.makeText(c, "Проверь адрес сервера", Toast.LENGTH_SHORT).show();
                        return false;
                    }
                    Servers.Server s = new Servers.Server();
                    s.address = a;
                    s.name = name.getText().toString().trim();
                    if (s.name.isEmpty()) s.name = a;
                    List<Servers.Server> now = Servers.load();
                    if (old != null && index < now.size()) now.set(index, s);
                    else now.add(s);
                    Servers.save(now);
                    fillServers();
                    pingAll();
                    return true;
                })
                .show();
    }
}
