package net.kdt.pojavlaunch.mug;

import net.kdt.pojavlaunch.JMinecraftVersionList;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;
import net.kdt.pojavlaunch.modloaders.FabricVersion;
import net.kdt.pojavlaunch.modloaders.FabriclikeUtils;
import net.kdt.pojavlaunch.mug.core.Versions;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.utils.DownloadUtils;
import net.kdt.pojavlaunch.utils.FileUtils;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Сборка = профиль движка со своей папкой. */
public final class MugBuilds {
    public static final class Build {
        public String key, name, mc, loader;
        public MinecraftProfile profile;
        public File dir;

        /** «1.21.1 · Fabric» */
        public String subtitle() {
            return (mc == null ? "последняя версия" : mc) + " · " + Versions.title(loader);
        }
    }

    private MugBuilds() {}

    public static List<Build> all() {
        LauncherProfiles.load();
        Map<String, MinecraftProfile> profiles = LauncherProfiles.mainProfileJson.profiles;
        boolean changed = false;
        List<Build> result = new ArrayList<>();
        for (Map.Entry<String, MinecraftProfile> e : profiles.entrySet()) {
            MinecraftProfile p = e.getValue();
            if (p.gameDir == null) {
                p.gameDir = "./instances/" + e.getKey().substring(0, Math.min(8, e.getKey().length()));
                changed = true;
            }
            result.add(describe(e.getKey(), p));
        }
        if (changed) LauncherProfiles.write();
        Collections.sort(result, (a, b) -> {
            int byDate = safe(a.profile.created).compareTo(safe(b.profile.created));
            return byDate != 0 ? byDate : a.name.compareToIgnoreCase(b.name);
        });
        return result;
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private static Build describe(String key, MinecraftProfile p) {
        Build b = new Build();
        b.key = key;
        b.profile = p;
        b.name = Tools.isValidString(p.name) ? p.name : safe(p.lastVersionId);
        b.loader = Versions.loader(p.lastVersionId);
        b.dir = Tools.getGameDirPath(p);
        String id = p.lastVersionId;
        JMinecraftVersionList list = (JMinecraftVersionList) ExtraCore.getValue(ExtraConstants.RELEASE_TABLE);
        if (MinecraftProfile.LATEST_RELEASE.equals(id) || MinecraftProfile.LATEST_SNAPSHOT.equals(id)) {
            boolean release = MinecraftProfile.LATEST_RELEASE.equals(id);
            b.mc = list == null || list.latest == null ? null : list.latest.get(release ? "release" : "snapshot");
        } else {
            b.mc = Versions.minecraft(id, new File(Tools.DIR_HOME_VERSION));
        }
        return b;
    }

    /** Выбранная сборка; если выбор потерялся, берётся первая. */
    public static Build current() {
        String key = LauncherPreferences.DEFAULT_PREF.getString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, "");
        List<Build> all = all();
        for (Build b : all) if (b.key.equals(key)) return b;
        if (all.isEmpty()) return null;
        select(all.get(0).key);
        return all.get(0);
    }

    public static void select(String key) {
        LauncherPreferences.DEFAULT_PREF.edit().putString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, key).apply();
    }

    /** Создаёт сборку. Для Fabric и Quilt ходит в сеть, вызывать в фоне. */
    public static String create(String name, String mc, String loader) throws Exception {
        String versionId = mc;
        if (!loader.equals("vanilla")) {
            FabriclikeUtils utils = loader.equals("quilt") ? FabriclikeUtils.QUILT_UTILS : FabriclikeUtils.FABRIC_UTILS;
            FabricVersion[] loaders = utils.downloadLoaderVersions(mc);
            if (loaders == null || loaders.length == 0) {
                throw new IOException(utils.getName() + " не поддерживает версию " + mc);
            }
            FabricVersion chosen = loaders[0];
            for (FabricVersion v : loaders) {
                if (v.stable) {
                    chosen = v;
                    break;
                }
            }
            String json = DownloadUtils.downloadString(utils.createJsonDownloadUrl(mc, chosen.version));
            versionId = new JSONObject(json).getString("id");
            File dir = new File(Tools.DIR_HOME_VERSION, versionId);
            FileUtils.ensureDirectory(dir);
            Tools.write(new File(dir, versionId + ".json").getAbsolutePath(), json);
        }
        LauncherProfiles.load();
        MinecraftProfile p = new MinecraftProfile();
        p.name = name;
        p.lastVersionId = versionId;
        p.icon = loader.equals("vanilla") ? null : loader;
        p.created = String.valueOf(System.currentTimeMillis());
        String slug = name.replaceAll("[^A-Za-z0-9._-]+", "_");
        if (slug.length() > 24) slug = slug.substring(0, 24);
        p.gameDir = "./instances/" + slug + "-" + UUID.randomUUID().toString().substring(0, 6);
        String key = LauncherProfiles.getFreeProfileKey();
        LauncherProfiles.mainProfileJson.profiles.put(key, p);
        LauncherProfiles.write();
        FileUtils.ensureDirectory(new File(Tools.getGameDirPath(p), "mods"));
        return key;
    }

    /** Удаляет профиль, а папку — только если это наша отдельная папка и ею никто больше не пользуется. */
    public static void delete(Build build) throws IOException {
        LauncherProfiles.load();
        LauncherProfiles.mainProfileJson.profiles.remove(build.key);
        LauncherProfiles.write();
        for (MinecraftProfile other : LauncherProfiles.mainProfileJson.profiles.values()) {
            if (Tools.getGameDirPath(other).equals(build.dir)) return;
        }
        String path = build.dir.getCanonicalPath();
        String home = new File(Tools.DIR_GAME_HOME).getCanonicalPath();
        boolean own = path.startsWith(home + "/instances/") || path.startsWith(home + "/custom_instances/");
        if (own && build.dir.isDirectory()) org.apache.commons.io.FileUtils.deleteDirectory(build.dir);
    }
}
