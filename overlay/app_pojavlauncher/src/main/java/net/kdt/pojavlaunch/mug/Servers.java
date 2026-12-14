package net.kdt.pojavlaunch.mug;

import android.util.Log;

import com.google.gson.reflect.TypeToken;

import net.kdt.pojavlaunch.Tools;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Список своих серверов. */
public final class Servers {
    public static final class Server {
        public String name, address;
    }

    private Servers() {}

    private static File file() {
        return new File(Tools.DIR_GAME_HOME, "mug_servers.json");
    }

    public static List<Server> load() {
        try {
            if (file().isFile()) {
                List<Server> list = Tools.GLOBAL_GSON.fromJson(Tools.read(file()),
                        new TypeToken<ArrayList<Server>>() {}.getType());
                if (list != null) return list;
            }
        } catch (Exception e) {
            Log.w("MugServers", "Не удалось прочитать список серверов", e);
        }
        return new ArrayList<>();
    }

    public static void save(List<Server> list) {
        try {
            Tools.write(file().getAbsolutePath(), Tools.GLOBAL_GSON.toJson(list));
        } catch (IOException e) {
            Log.e("MugServers", "Не удалось сохранить список серверов", e);
        }
    }
}
