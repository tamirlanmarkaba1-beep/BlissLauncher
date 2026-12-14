package net.kdt.pojavlaunch.mug;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.mug.core.BuildStore;
import net.kdt.pojavlaunch.mug.core.Http;
import net.kdt.pojavlaunch.mug.core.Modrinth;
import net.kdt.pojavlaunch.mug.core.Resolver;
import net.kdt.pojavlaunch.mug.core.SkinSetup;
import net.kdt.pojavlaunch.mug.core.Versions;
import net.kdt.pojavlaunch.mug.ui.Mug;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;

/** Скины: хранение, офлайн-применение в сборке и загрузка в аккаунт Minecraft. */
public final class Skins {
    private static final String CSL_PROJECT = "idMHQ4n2";

    private Skins() {}

    public static File file(String username) {
        File dir = new File(Tools.DIR_DATA, "mug_skins");
        if (!dir.isDirectory()) dir.mkdirs();
        return new File(dir, new File(username).getName() + ".png");
    }

    public static boolean slim(String username) {
        return Mug.prefs().getBoolean("mug_slim_" + username, false);
    }

    public static void setSlim(String username, boolean slim) {
        Mug.prefs().edit().putBoolean("mug_slim_" + username, slim).apply();
    }

    public static Bitmap load(String username) {
        File f = file(username);
        return f.isFile() ? BitmapFactory.decodeFile(f.getAbsolutePath()) : null;
    }

    public static boolean validSize(int w, int h) {
        return w == 64 && (h == 64 || h == 32);
    }

    /**
     * Готовит офлайн-скин в сборке: при необходимости ставит CustomSkinLoader и кладёт PNG.
     * Ходит в сеть, вызывать из Bg.install.
     */
    public static void applyOffline(MugBuilds.Build build, String username) throws IOException {
        if (build.loader.equals("vanilla") || !file(username).isFile()) return;
        BuildStore store = new BuildStore(build.dir);
        boolean present = store.installedProjects().contains(CSL_PROJECT);
        if (!present) {
            for (BuildStore.Entry e : store.list("mods")) {
                if (e.file.getName().toLowerCase().contains("customskinloader")) present = true;
            }
        }
        if (!present) {
            if (build.mc == null) throw new IOException("Список версий ещё не загрузился");
            Http http = new Http();
            Modrinth api = new Modrinth(http);
            List<String> loaders = Versions.modrinthLoaders(build.loader);
            Modrinth.Version v = Modrinth.best(api.versions(SkinSetup.MOD_SLUG, build.mc, loaders));
            if (v == null) throw new IOException("Для " + build.subtitle() + " нет мода CustomSkinLoader");
            Resolver.Plan plan = new Resolver(api).resolve(v, build.mc, loaders, store.installedProjects(api));
            store.install(plan, "mods", api, http);
        }
        SkinSetup.apply(build.dir, username, file(username), slim(username));
    }

    /** Официальная загрузка скина в аккаунт: его увидят все. */
    public static void upload(String accessToken, File skin, boolean slim) throws IOException {
        String boundary = "----mug" + System.currentTimeMillis();
        HttpURLConnection c = (HttpURLConnection) new URL(
                "https://api.minecraftservices.com/minecraft/profile/skins").openConnection();
        try {
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setDoOutput(true);
            c.setRequestMethod("POST");
            c.setRequestProperty("Authorization", "Bearer " + accessToken);
            c.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            c.setRequestProperty("User-Agent", Http.USER_AGENT);
            OutputStream out = c.getOutputStream();
            out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n"
                    + (slim ? "slim" : "classic") + "\r\n--" + boundary
                    + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\n"
                    + "Content-Type: image/png\r\n\r\n").getBytes("UTF-8"));
            InputStream in = new FileInputStream(skin);
            try {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            } finally {
                in.close();
            }
            out.write(("\r\n--" + boundary + "--\r\n").getBytes("UTF-8"));
            out.close();
            int code = c.getResponseCode();
            if (code == 401) throw new IOException("Вход устарел. Выбери аккаунт заново или войди ещё раз.");
            if (code < 200 || code >= 300) {
                InputStream err = c.getErrorStream();
                String detail = "";
                if (err != null) {
                    BufferedReader r = new BufferedReader(new InputStreamReader(err, "UTF-8"));
                    detail = r.readLine();
                    r.close();
                }
                throw new IOException("Сервер Minecraft ответил " + code + " " + (detail == null ? "" : detail));
            }
        } finally {
            c.disconnect();
        }
    }
}
