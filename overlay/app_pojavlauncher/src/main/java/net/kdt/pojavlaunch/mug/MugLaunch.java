package net.kdt.pojavlaunch.mug;

import android.widget.Toast;

import androidx.fragment.app.FragmentActivity;

import com.kdt.mcgui.ProgressLayout;

import net.kdt.pojavlaunch.PojavProfile;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;
import net.kdt.pojavlaunch.mug.ui.Mug;
import net.kdt.pojavlaunch.mug.ui.PixelDialog;
import net.kdt.pojavlaunch.value.MinecraftAccount;

/** Кнопка «Играть»: подготовка, а дальше обычный запуск движка. */
public final class MugLaunch {
    private static boolean sPreparing;

    private MugLaunch() {}

    public static void play(FragmentActivity activity, MugBuilds.Build build, String server) {
        if (sPreparing || ProgressLayout.hasProcesses()) {
            Toast.makeText(activity, R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
            return;
        }
        if (build == null) {
            Toast.makeText(activity, "Сначала создай сборку", Toast.LENGTH_SHORT).show();
            return;
        }
        MugBuilds.select(build.key);
        if (Tools.hasMods("sodium") && !Mug.prefs().getBoolean("sodium_override", false)) {
            new PixelDialog(activity, activity.getString(R.string.sodium_warning_title))
                    .message(activity.getString(R.string.sodium_warning_message))
                    .button("Отмена", false, null)
                    .button("Удалить Sodium и играть", true, () -> {
                        Tools.deleteSodiumMods();
                        start(activity, build, server);
                        return true;
                    })
                    .show();
            return;
        }
        start(activity, build, server);
    }

    private static void start(FragmentActivity activity, MugBuilds.Build build, String server) {
        QuickJoin.set(server);
        MinecraftAccount account = PojavProfile.getCurrentProfileContent(activity, null);
        boolean needSkin = account != null && account.isLocal() && !build.loader.equals("vanilla")
                && Skins.file(account.username).isFile();
        if (!needSkin) {
            ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true);
            return;
        }
        sPreparing = true;
        String username = account.username;
        Toast.makeText(activity, "Готовлю скин…", Toast.LENGTH_SHORT).show();
        Bg.install(() -> {
            Skins.applyOffline(build, username);
            return true;
        }, (ok, error) -> {
            sPreparing = false;
            if (error != null) {
                Toast.makeText(activity.getApplicationContext(),
                        "Скин не поставился: " + error.getMessage(), Toast.LENGTH_LONG).show();
            }
            if (!activity.isFinishing()) ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true);
        });
    }
}
