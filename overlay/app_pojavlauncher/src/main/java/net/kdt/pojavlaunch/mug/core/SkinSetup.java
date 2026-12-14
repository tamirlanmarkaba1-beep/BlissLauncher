package net.kdt.pojavlaunch.mug.core;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Офлайн-скин через мод CustomSkinLoader: кладёт PNG в его локальную папку
 * и ставит локальный источник первым в списке.
 */
public final class SkinSetup {
    public static final String MOD_SLUG = "customskinloader";

    public static void apply(File gameDir, String username, File skin, boolean slim) throws IOException {
        File root = new File(gameDir, "CustomSkinLoader");
        File skins = new File(root, "LocalSkin/skins");
        if (!skins.isDirectory() && !skins.mkdirs()) throw new IOException("Не удалось создать папку скинов");
        copy(skin, new File(skins, BuildStore.safeName(username + ".png")));

        File configFile = new File(root, "CustomSkinLoader.json");
        JsonObject config = new JsonObject();
        if (configFile.isFile()) {
            try {
                config = JsonParser.parseString(new String(
                        Http.readAll(new FileInputStream(configFile), 1 << 20), "UTF-8")).getAsJsonObject();
            } catch (RuntimeException ignored) {
                config = new JsonObject();
            }
        }

        JsonObject local = new JsonObject();
        local.addProperty("name", "LocalSkin");
        local.addProperty("type", "Legacy");
        local.addProperty("checkPNG", false);
        local.addProperty("skin", "LocalSkin/skins/{USERNAME}.png");
        local.addProperty("model", slim ? "slim" : "default");
        local.addProperty("cape", "LocalSkin/capes/{USERNAME}.png");

        JsonArray list = new JsonArray();
        list.add(local);
        boolean hasMojang = false;
        if (config.has("loadlist") && config.get("loadlist").isJsonArray()) {
            for (JsonElement e : config.getAsJsonArray("loadlist")) {
                String name = e.isJsonObject() && e.getAsJsonObject().has("name")
                        ? e.getAsJsonObject().get("name").getAsString() : "";
                if (name.equals("LocalSkin")) continue;
                if (name.equals("Mojang")) hasMojang = true;
                list.add(e);
            }
        }
        if (!hasMojang) {
            JsonObject mojang = new JsonObject();
            mojang.addProperty("name", "Mojang");
            mojang.addProperty("type", "MojangAPI");
            list.add(mojang);
        }
        config.add("loadlist", list);
        BuildStore.writeText(configFile, new GsonBuilder().setPrettyPrinting().create().toJson(config));
    }

    public static void copy(File from, File to) throws IOException {
        InputStream in = new FileInputStream(from);
        try {
            OutputStream out = new FileOutputStream(to);
            try {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            } finally {
                out.close();
            }
        } finally {
            in.close();
        }
    }
}
