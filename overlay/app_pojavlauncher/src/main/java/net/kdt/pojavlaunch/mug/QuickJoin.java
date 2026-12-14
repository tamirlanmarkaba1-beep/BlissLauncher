package net.kdt.pojavlaunch.mug;

import android.util.Log;

import net.kdt.pojavlaunch.JMinecraftVersionList;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.mug.core.ServerPing;
import net.kdt.pojavlaunch.utils.DateUtils;

import java.io.File;
import java.util.Arrays;
import java.util.Date;

/**
 * «Играть на этом сервере». Лаунчер и игра живут в разных процессах,
 * поэтому адрес передаётся через маленький файл.
 */
public final class QuickJoin {
    private QuickJoin() {}

    private static File file() {
        return new File(Tools.DIR_DATA, "mug_quickjoin");
    }

    public static void set(String address) {
        try {
            if (address == null) file().delete();
            else Tools.write(file().getAbsolutePath(), address);
        } catch (Exception e) {
            Log.w("QuickJoin", "Не удалось запомнить сервер", e);
        }
    }

    public static String[] append(String[] args, JMinecraftVersionList.Version info) {
        try {
            if (!file().isFile()) return args;
            String address = Tools.read(file()).trim();
            file().delete();
            ServerPing.Address a = ServerPing.parse(address);
            if (a == null) return args;

            boolean quickPlay = true;
            Date released = DateUtils.getOriginalReleaseDate(info);
            if (released != null) quickPlay = !DateUtils.dateBefore(released, 2023, 3, 5);

            String[] extra = quickPlay
                    ? new String[]{"--quickPlayMultiplayer", address}
                    : a.explicitPort
                    ? new String[]{"--server", a.host, "--port", String.valueOf(a.port)}
                    : new String[]{"--server", a.host};
            String[] result = Arrays.copyOf(args, args.length + extra.length);
            System.arraycopy(extra, 0, result, args.length, extra.length);
            return result;
        } catch (Exception e) {
            Log.w("QuickJoin", "Не удалось добавить сервер в аргументы", e);
            return args;
        }
    }
}
