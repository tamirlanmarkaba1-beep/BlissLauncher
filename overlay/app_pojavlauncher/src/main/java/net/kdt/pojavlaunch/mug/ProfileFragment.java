package net.kdt.pojavlaunch.mug;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.mcAccountSpinner;

import net.kdt.pojavlaunch.PojavProfile;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.contracts.OpenDocumentWithExtension;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;
import net.kdt.pojavlaunch.extra.ExtraListener;
import net.kdt.pojavlaunch.fragments.MicrosoftLoginFragment;
import net.kdt.pojavlaunch.mug.core.Http;
import net.kdt.pojavlaunch.mug.ui.Mug;
import net.kdt.pojavlaunch.mug.ui.PixelDialog;
import net.kdt.pojavlaunch.mug.ui.PixelToggle;
import net.kdt.pojavlaunch.mug.ui.SkinView;
import net.kdt.pojavlaunch.mug.ui.Ui;
import net.kdt.pojavlaunch.value.MinecraftAccount;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.regex.Pattern;

/** Вкладка «человечек»: ник и скин. */
public class ProfileFragment extends Fragment {
    public static final String TAG = "MugProfile";
    public static final String ACCOUNTS_CHANGED = "mug_accounts_changed";
    private static final String GUEST = "_guest";
    private static final Pattern NICK = Pattern.compile("^[a-zA-Z0-9_]{3,16}$");

    private SkinView mSkinView;
    private LinearLayout mInfo, mSkinControls;

    private final ActivityResultLauncher<Object> mPickSkin =
            registerForActivityResult(new OpenDocumentWithExtension("png"), this::onSkinPicked);

    private final ExtraListener<Object> mAccounts = (key, value) -> {
        Tools.runOnUiThread(this::fill);
        return false;
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        android.content.Context c = requireContext();
        LinearLayout page = Ui.row(c);
        page.setBackgroundColor(Mug.BG);
        page.setPadding(Mug.px(c, 34), Mug.px(c, 18), Mug.px(c, 34), Mug.px(c, 18));

        LinearLayout left = Ui.column(c);
        left.setGravity(Gravity.CENTER_HORIZONTAL);
        mSkinView = new SkinView(c);
        left.addView(mSkinView, new LinearLayout.LayoutParams(Ui.FILL, 0, 1f));
        mSkinControls = Ui.column(c);
        left.addView(mSkinControls, Ui.lp(Ui.FILL, Ui.WRAP));
        page.addView(left, new LinearLayout.LayoutParams(Mug.px(c, 340), Ui.FILL));

        mInfo = Ui.column(c);
        mInfo.setPadding(Mug.px(c, 40), 0, 0, 0);
        page.addView(Ui.scroll(c, mInfo), new LinearLayout.LayoutParams(0, Ui.FILL, 1f));
        return page;
    }

    @Override
    public void onResume() {
        super.onResume();
        ExtraCore.addExtraListener(ACCOUNTS_CHANGED, mAccounts);
        fill();
    }

    @Override
    public void onPause() {
        ExtraCore.removeExtraListenerFromValue(ACCOUNTS_CHANGED, mAccounts);
        super.onPause();
    }

    private MinecraftAccount account() {
        return PojavProfile.getCurrentProfileContent(requireContext(), null);
    }

    private static String skinKey(MinecraftAccount a) {
        return a == null ? GUEST : a.username;
    }

    private static boolean online(MinecraftAccount a) {
        return a != null && !a.isLocal() && !a.isDemo();
    }

    private void fill() {
        if (!isAdded() || mInfo == null) return;
        android.content.Context c = requireContext();
        MinecraftAccount current = account();
        fillSkin(current);

        mInfo.removeAllViews();
        mInfo.addView(Ui.title(c, "профиль"));
        TextView nick = Ui.oneLine(Ui.text(c, current == null ? "Нет аккаунта" : current.username,
                60, Mug.accent(), Mug.extra(c)));
        mInfo.addView(nick, Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 22, 0, 6));
        String kind = current == null ? "Войди, чтобы играть"
                : current.isDemo() ? "Демо-аккаунт"
                : current.isLocal() ? "Офлайн-ник" : "Аккаунт Microsoft";
        mInfo.addView(Ui.hint(c, kind));

        if (current != null && current.isLocal()) {
            mInfo.addView(Ui.button(c, "Сменить ник", false, v -> askNick(current.username)),
                    Ui.margins(c, Ui.WRAP, Ui.WRAP, 0, 14, 0, 0));
        }

        List<String> names = PojavProfile.getAllProfilesList();
        if (!names.isEmpty()) {
            mInfo.addView(Ui.label(c, "Аккаунты"), Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 26, 0, 10));
            for (String name : names) {
                LinearLayout row = Ui.row(c);
                boolean on = current != null && current.username.equals(name);
                row.addView(Ui.button(c, name, on, v -> switchTo(name)), Ui.weight(1));
                row.addView(Ui.button(c, "✕", false, v -> confirmDelete(name)),
                        Ui.margins(c, Ui.WRAP, Ui.WRAP, 12, 0, 0, 0));
                mInfo.addView(row, Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 0, 0, 10));
            }
        }

        mInfo.addView(Ui.button(c, "Войти через Microsoft", current == null,
                        v -> Tools.swapFragment(requireActivity(), MicrosoftLoginFragment.class,
                                MicrosoftLoginFragment.TAG, null)),
                Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 18, 0, 10));
        mInfo.addView(Ui.button(c, "Добавить офлайн-ник", false, v -> askNick(null)),
                Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 0, 0, 10));
        mInfo.addView(Ui.hint(c, "Офлайн-ники открываются после входа в аккаунт Microsoft, на котором куплен "
                + "Minecraft Java. Офлайн-скин видишь ты сам в сборках Fabric, Forge, NeoForge и Quilt "
                + "(лаунчер сам поставит мод CustomSkinLoader)."));
    }

    private void fillSkin(MinecraftAccount current) {
        android.content.Context c = requireContext();
        String key = skinKey(current);
        boolean slim = Skins.slim(key);
        Bitmap skin = Skins.load(key);
        mSkinView.setSkin(skin, slim);
        if (skin == null && online(current)) loadRemoteSkin(current, slim);

        mSkinControls.removeAllViews();
        mSkinControls.addView(Ui.button(c, "Загрузить скин", true, v -> mPickSkin.launch(null)),
                Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 10, 0, 12));
        LinearLayout row = Ui.row(c);
        row.addView(Ui.label(c, "Тонкие руки"), Ui.weight(1));
        row.addView(new PixelToggle(c, slim, on -> {
            Skins.setSlim(key, on);
            fillSkin(account());
        }));
        mSkinControls.addView(row);
        if (Skins.file(key).isFile()) {
            mSkinControls.addView(Ui.button(c, "Убрать скин", false, v -> {
                Skins.file(key).delete();
                fillSkin(account());
            }), Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 12, 0, 0));
            if (online(current)) {
                mSkinControls.addView(Ui.button(c, "Отправить в аккаунт", false, v -> askUpload()),
                        Ui.margins(c, Ui.FILL, Ui.WRAP, 0, 10, 0, 0));
            }
        }
    }

    private void loadRemoteSkin(MinecraftAccount a, boolean slim) {
        String id = a.profileId.replace("-", "");
        String name = a.username;
        Bg.call(() -> {
            byte[] data = new Http().getBytes("https://mc-heads.net/skin/" + id, 1 << 20);
            return BitmapFactory.decodeByteArray(data, 0, data.length);
        }, (skin, error) -> {
            MinecraftAccount now = isAdded() ? account() : null;
            if (skin != null && now != null && now.username.equals(name) && !Skins.file(name).isFile()) {
                mSkinView.setSkin(skin, slim);
            }
        });
    }

    private void onSkinPicked(Uri uri) {
        if (uri == null || getContext() == null) return;
        String key = skinKey(account());
        try {
            InputStream in = requireContext().getContentResolver().openInputStream(uri);
            if (in == null) throw new IOException("Не удалось открыть файл");
            byte[] data = Http.readAll(in, 1 << 20);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, o);
            if (!"image/png".equals(o.outMimeType) || !Skins.validSize(o.outWidth, o.outHeight)) {
                Toast.makeText(requireContext(), "Нужен PNG-скин 64×64 или 64×32", Toast.LENGTH_LONG).show();
                return;
            }
            FileOutputStream out = new FileOutputStream(Skins.file(key));
            try {
                out.write(data);
            } finally {
                out.close();
            }
        } catch (IOException e) {
            Toast.makeText(requireContext(), String.valueOf(e.getMessage()), Toast.LENGTH_LONG).show();
            return;
        }
        fill();
        if (online(account())) askUpload();
        else applyNow(key);
    }

    private void applyNow(String username) {
        MugBuilds.Build build = MugBuilds.current();
        if (GUEST.equals(username) || build == null || build.loader.equals("vanilla")) {
            Toast.makeText(requireContext(), "Скин сохранён. В игре он появится в сборках с модами.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        android.content.Context app = requireContext().getApplicationContext();
        Bg.install(() -> {
            Skins.applyOffline(build, username);
            return true;
        }, (ok, error) -> Toast.makeText(app, error == null ? "Скин добавлен в сборку «" + build.name + "»"
                : "Скин сохранён, но в сборку не добавился: " + error.getMessage(), Toast.LENGTH_LONG).show());
    }

    private void askUpload() {
        new PixelDialog(requireActivity(), "Скин аккаунта")
                .message("Отправить этот скин в аккаунт Minecraft? Он заменит нынешний, и его увидят все.")
                .button("Не сейчас", false, null)
                .button("Отправить", true, () -> {
                    MinecraftAccount a = account();
                    if (!online(a)) return true;
                    android.content.Context app = requireContext().getApplicationContext();
                    String token = a.accessToken;
                    File file = Skins.file(a.username);
                    boolean slim = Skins.slim(a.username);
                    Bg.call(() -> {
                        Skins.upload(token, file, slim);
                        return true;
                    }, (ok, error) -> Toast.makeText(app, error == null ? "Скин аккаунта обновлён"
                            : String.valueOf(error.getMessage()), Toast.LENGTH_LONG).show());
                    return true;
                })
                .show();
    }

    private mcAccountSpinner spinner() {
        return requireActivity().findViewById(R.id.account_spinner);
    }

    private void switchTo(String name) {
        PojavProfile.setCurrentProfile(requireContext(), name);
        Tools.switchDemo(Tools.isDemoProfile(requireContext()));
        spinner().mugReload();
        fill();
    }

    private void confirmDelete(String name) {
        new PixelDialog(requireActivity(), "Убрать аккаунт?")
                .message(name)
                .button("Отмена", false, null)
                .button("Убрать", true, () -> {
                    new File(Tools.DIR_ACCOUNT_NEW, name + ".json").delete();
                    if (PojavProfile.getCurrentProfileName(requireContext()).equals(name)) {
                        PojavProfile.setCurrentProfile(requireContext(), "");
                    }
                    spinner().mugReload();
                    fill();
                    return true;
                })
                .show();
    }

    /** old == null — новый ник, иначе переименование офлайн-аккаунта. */
    private void askNick(String old) {
        if (!Tools.hasOnlineProfile()) {
            Tools.hasNoOnlineProfileDialog(requireActivity());
            return;
        }
        EditText input = Ui.input(requireContext(), "Ник: латиница, цифры и _", old);
        new PixelDialog(requireActivity(), old == null ? "Новый ник" : "Сменить ник")
                .add(input)
                .button("Отмена", false, null)
                .button("Сохранить", true, () -> {
                    String nick = input.getText().toString().trim();
                    if (nick.equals(old)) return true;
                    if (!NICK.matcher(nick).matches()
                            || new File(Tools.DIR_ACCOUNT_NEW, nick + ".json").exists()) {
                        Toast.makeText(requireContext(), "От 3 до 16 символов, и ник не должен повторяться",
                                Toast.LENGTH_LONG).show();
                        return false;
                    }
                    saveNick(old, nick);
                    return true;
                })
                .show();
    }

    private void saveNick(String old, String nick) {
        File from = Skins.file(old == null ? GUEST : old);
        if (from.isFile() && !Skins.file(nick).isFile()) {
            from.renameTo(Skins.file(nick));
            Skins.setSlim(nick, Skins.slim(old == null ? GUEST : old));
        }
        if (old == null) {
            // движок сам создаёт офлайн-аккаунт и делает его текущим
            ExtraCore.setValue(ExtraConstants.MOJANG_LOGIN_TODO, new String[]{nick, ""});
            return;
        }
        MinecraftAccount a = MinecraftAccount.load(old);
        if (a == null) return;
        try {
            a.username = nick;
            a.save();
            new File(Tools.DIR_ACCOUNT_NEW, old + ".json").delete();
        } catch (IOException e) {
            Toast.makeText(requireContext(), String.valueOf(e.getMessage()), Toast.LENGTH_LONG).show();
            return;
        }
        PojavProfile.setCurrentProfile(requireContext(), nick);
        spinner().mugReload();
        fill();
    }
}
