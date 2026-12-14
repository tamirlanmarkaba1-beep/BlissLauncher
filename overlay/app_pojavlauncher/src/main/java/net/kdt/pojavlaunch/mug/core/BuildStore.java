package net.kdt.pojavlaunch.mug.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Что установлено в конкретной сборке. Хранится в mug.json рядом с модами. */
public final class BuildStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final String FILE = "mug.json";

    public static final class Item {
        public String projectId, versionId, title, number, fileName, folder;
    }

    private static final class Data {
        Map<String, Item> items = new LinkedHashMap<>();
    }

    public static final class Entry {
        public File file;
        public String name;
        public String projectId;
        public boolean enabled;
    }

    private final File gameDir;
    private Data data;

    public BuildStore(File gameDir) {
        this.gameDir = gameDir;
        File f = new File(gameDir, FILE);
        if (f.isFile()) {
            try {
                data = GSON.fromJson(new String(Http.readAll(new FileInputStream(f), 4 * 1024 * 1024), "UTF-8"), Data.class);
            } catch (Exception ignored) {
                data = null;
            }
        }
        if (data == null || data.items == null) data = new Data();
    }

    public void save() throws IOException {
        if (!gameDir.isDirectory() && !gameDir.mkdirs()) throw new IOException("Нет доступа к папке сборки");
        writeText(new File(gameDir, FILE), GSON.toJson(data));
    }

    static void writeText(File file, String text) throws IOException {
        FileOutputStream out = new FileOutputStream(file);
        try {
            out.write(text.getBytes("UTF-8"));
        } finally {
            out.close();
        }
    }

    public static String safeName(String name) throws IOException {
        String clean = new File(name.replace('\\', '/')).getName();
        if (clean.isEmpty() || clean.equals(".") || clean.equals("..")) throw new IOException("Плохое имя файла");
        return clean;
    }

    private boolean present(Item item) {
        File f = new File(new File(gameDir, item.folder), item.fileName);
        return f.isFile() || new File(f.getPath() + ".disabled").isFile();
    }

    /** Проекты, файлы которых реально лежат в папке. */
    public Set<String> installedProjects() {
        Set<String> result = new HashSet<>();
        for (Item item : data.items.values()) if (present(item)) result.add(item.projectId);
        return result;
    }

    /** То же самое плюс опознание по хэшу модов, которые положили руками. */
    public Set<String> installedProjects(Modrinth api) {
        Set<String> result = installedProjects();
        try {
            Set<String> known = new HashSet<>();
            for (Item item : data.items.values()) known.add(item.folder + "/" + item.fileName);
            List<String> hashes = new ArrayList<>();
            File[] jars = new File(gameDir, "mods").listFiles();
            if (jars != null) {
                for (File jar : jars) {
                    if (jar.getName().endsWith(".jar") && !known.contains("mods/" + jar.getName())) {
                        hashes.add(Http.sha1(jar));
                    }
                }
            }
            result.addAll(api.projectsByHashes(hashes).values());
        } catch (IOException ignored) {
            // без сети опираемся только на mug.json
        }
        return result;
    }

    /** Версии Modrinth для включённых модов, что лежат в папке mods. */
    public List<Modrinth.Version> identifyMods(Modrinth api) throws IOException {
        List<String> hashes = new ArrayList<>();
        for (Entry e : list("mods")) if (e.enabled) hashes.add(Http.sha1(e.file));
        return new ArrayList<>(api.versionsByHashes(hashes).values());
    }

    /** Запоминает скачанный файл и убирает старую версию того же проекта. */
    public void record(Item item) {
        Item old = data.items.get(item.projectId);
        if (old != null && !(old.folder.equals(item.folder) && old.fileName.equals(item.fileName))) {
            File f = new File(new File(gameDir, old.folder), old.fileName);
            f.delete();
            new File(f.getPath() + ".disabled").delete();
        }
        new File(new File(gameDir, item.folder), item.fileName + ".disabled").delete();
        data.items.put(item.projectId, item);
    }

    public List<Entry> list(String folder) {
        List<Entry> result = new ArrayList<>();
        File[] files = new File(gameDir, folder).listFiles();
        if (files == null) return result;
        for (File f : files) {
            String n = f.getName();
            if (!f.isFile() || n.endsWith(".part") || n.startsWith(".")) continue;
            boolean enabled = !n.endsWith(".disabled");
            String base = enabled ? n : n.substring(0, n.length() - ".disabled".length());
            if (!(base.endsWith(".jar") || base.endsWith(".zip"))) continue;
            Entry e = new Entry();
            e.file = f;
            e.enabled = enabled;
            e.name = base;
            for (Item item : data.items.values()) {
                if (item.folder.equals(folder) && item.fileName.equals(base)) {
                    e.name = item.title + (item.number == null ? "" : "  " + item.number);
                    e.projectId = item.projectId;
                }
            }
            result.add(e);
        }
        Collections.sort(result, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        return result;
    }

    public boolean setEnabled(Entry e, boolean enabled) {
        if (e.enabled == enabled) return true;
        String path = e.file.getPath();
        File to = new File(enabled ? path.substring(0, path.length() - ".disabled".length()) : path + ".disabled");
        if (!e.file.renameTo(to)) return false;
        e.file = to;
        e.enabled = enabled;
        return true;
    }

    public void delete(Entry e) throws IOException {
        if (e.file.exists() && !e.file.delete()) throw new IOException("Не удалось удалить файл");
        for (Iterator<Item> it = data.items.values().iterator(); it.hasNext(); ) {
            if (!present(it.next())) it.remove();
        }
        save();
    }

    /** Скачивает всё из плана. Возвращает названия того, что поставили. */
    public List<String> install(Resolver.Plan plan, String folder, Modrinth api, Http http) throws IOException {
        List<String> titles = new ArrayList<>();
        for (Modrinth.Version v : plan.versions) {
            if (v.url == null || v.fileName == null) throw new IOException("У версии нет файла: " + v.name);
            Item item = new Item();
            item.projectId = v.projectId;
            item.versionId = v.id;
            item.number = v.number;
            item.fileName = safeName(v.fileName);
            item.folder = folder;
            item.title = api.title(v.projectId);
            File target = new File(new File(gameDir, folder), item.fileName);
            http.download(v.url, target, v.sha1);
            record(item);
            save();
            titles.add(item.title);
        }
        return titles;
    }
}
