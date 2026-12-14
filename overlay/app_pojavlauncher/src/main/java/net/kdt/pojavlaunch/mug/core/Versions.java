package net.kdt.pojavlaunch.mug.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** По id версии понимает, какая это версия игры и какой загрузчик модов. */
public final class Versions {
    private static final Pattern FABRICLIKE = Pattern.compile("^(?:fabric|quilt)-loader-[^-]+(?:-(?:beta|pre|rc)[^-]*)?-(.+)$");

    public static String loader(String versionId) {
        String v = versionId == null ? "" : versionId.toLowerCase();
        if (v.contains("fabric-loader") || v.contains("fabric_loader")) return "fabric";
        if (v.contains("quilt-loader")) return "quilt";
        if (v.contains("neoforge")) return "neoforge";
        if (v.contains("forge")) return "forge";
        return "vanilla";
    }

    public static String minecraft(String versionId, File versionsDir) {
        if (versionId == null) return null;
        File json = new File(new File(versionsDir, versionId), versionId + ".json");
        if (json.isFile()) {
            try {
                JsonObject o = JsonParser.parseString(new String(
                        Http.readAll(new FileInputStream(json), 8 * 1024 * 1024), "UTF-8")).getAsJsonObject();
                if (o.has("inheritsFrom")) return o.get("inheritsFrom").getAsString();
            } catch (Exception ignored) {
                // разберём по имени
            }
        }
        Matcher m = FABRICLIKE.matcher(versionId);
        if (m.matches()) return m.group(1);
        int forge = versionId.toLowerCase().indexOf("-forge");
        if (forge > 0) return versionId.substring(0, forge);
        return versionId;
    }

    /** Какие загрузчики спрашивать у Modrinth. */
    public static List<String> modrinthLoaders(String loader) {
        List<String> result = new ArrayList<>();
        if (loader.equals("quilt")) {
            result.add("quilt");
            result.add("fabric");
        } else if (!loader.equals("vanilla")) {
            result.add(loader);
        }
        return result;
    }

    public static String title(String loader) {
        if (loader.equals("fabric")) return "Fabric";
        if (loader.equals("quilt")) return "Quilt";
        if (loader.equals("forge")) return "Forge";
        if (loader.equals("neoforge")) return "NeoForge";
        return "Ванилла";
    }
}
