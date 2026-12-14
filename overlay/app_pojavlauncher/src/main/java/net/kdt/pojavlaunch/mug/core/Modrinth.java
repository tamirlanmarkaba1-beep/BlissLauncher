package net.kdt.pojavlaunch.mug.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Клиент Modrinth API v2. */
public final class Modrinth {
    public static final String BASE = "https://api.modrinth.com/v2";

    public static final class Project {
        public String id, slug, title, description, iconUrl, type;
        public long downloads;
    }

    public static final class Dependency {
        public String versionId, projectId, type;
    }

    public static final class Version {
        public String id, projectId, name, number, channel;
        public final List<String> gameVersions = new ArrayList<>();
        public final List<String> loaders = new ArrayList<>();
        public final List<Dependency> dependencies = new ArrayList<>();
        public String url, fileName, sha1;

        public boolean supports(String mc, List<String> wanted) {
            if (mc != null && !gameVersions.contains(mc)) return false;
            if (wanted == null || wanted.isEmpty()) return true;
            for (String l : wanted) if (loaders.contains(l)) return true;
            return false;
        }
    }

    private final Fetcher net;

    public Modrinth(Fetcher net) {
        this.net = net;
    }

    public List<Project> search(String query, String type, String mc, List<String> loaders, int offset) throws IOException {
        StringBuilder facets = new StringBuilder("[[\"project_type:").append(type).append("\"]");
        if (mc != null) facets.append(",[\"versions:").append(mc).append("\"]");
        if (loaders != null && !loaders.isEmpty()) {
            facets.append(",[");
            for (int i = 0; i < loaders.size(); i++) {
                if (i > 0) facets.append(',');
                facets.append("\"categories:").append(loaders.get(i)).append('"');
            }
            facets.append(']');
        }
        facets.append(']');
        boolean empty = query == null || query.trim().isEmpty();
        String url = BASE + "/search?limit=20&offset=" + offset
                + "&index=" + (empty ? "downloads" : "relevance")
                + "&query=" + enc(empty ? "" : query.trim())
                + "&facets=" + enc(facets.toString());
        List<Project> result = new ArrayList<>();
        for (JsonElement e : parse(net.get(url)).getAsJsonObject().getAsJsonArray("hits")) {
            JsonObject o = e.getAsJsonObject();
            Project p = new Project();
            p.id = str(o, "project_id");
            p.slug = str(o, "slug");
            p.title = str(o, "title");
            p.description = str(o, "description");
            p.iconUrl = str(o, "icon_url");
            p.type = str(o, "project_type");
            p.downloads = o.has("downloads") ? o.get("downloads").getAsLong() : 0;
            result.add(p);
        }
        return result;
    }

    /** Версии проекта под нужную игру и загрузчик. Modrinth отдаёт новые первыми. */
    public List<Version> versions(String projectIdOrSlug, String mc, List<String> loaders) throws IOException {
        StringBuilder url = new StringBuilder(BASE).append("/project/").append(enc(projectIdOrSlug)).append("/version");
        char sep = '?';
        if (loaders != null && !loaders.isEmpty()) {
            url.append(sep).append("loaders=").append(enc(jsonList(loaders)));
            sep = '&';
        }
        if (mc != null) {
            List<String> one = new ArrayList<>();
            one.add(mc);
            url.append(sep).append("game_versions=").append(enc(jsonList(one)));
        }
        List<Version> result = new ArrayList<>();
        for (JsonElement e : parse(net.get(url.toString())).getAsJsonArray()) {
            result.add(readVersion(e.getAsJsonObject()));
        }
        return result;
    }

    public Version version(String versionId) throws IOException {
        return readVersion(parse(net.get(BASE + "/version/" + enc(versionId))).getAsJsonObject());
    }

    /** Самая новая релизная версия, а если релизов нет, то просто самая новая. */
    public static Version best(List<Version> list) {
        for (Version v : list) if ("release".equals(v.channel) && v.url != null) return v;
        for (Version v : list) if (v.url != null) return v;
        return null;
    }

    public String title(String projectId) {
        try {
            JsonObject o = parse(net.get(BASE + "/project/" + enc(projectId))).getAsJsonObject();
            String t = str(o, "title");
            return t != null ? t : projectId;
        } catch (Exception e) {
            return projectId;
        }
    }

    /** По SHA-1 уже лежащих файлов узнаёт, какие это проекты. */
    public Map<String, String> projectsByHashes(List<String> hashes) throws IOException {
        Map<String, String> result = new LinkedHashMap<>();
        for (Map.Entry<String, Version> e : versionsByHashes(hashes).entrySet()) {
            result.put(e.getKey(), e.getValue().projectId);
        }
        return result;
    }

    public Map<String, Version> versionsByHashes(List<String> hashes) throws IOException {
        Map<String, Version> result = new LinkedHashMap<>();
        if (hashes.isEmpty()) return result;
        JsonObject body = new JsonObject();
        JsonArray array = new JsonArray();
        for (String h : hashes) array.add(h);
        body.add("hashes", array);
        body.addProperty("algorithm", "sha1");
        JsonObject answer = parse(net.post(BASE + "/version_files", body.toString())).getAsJsonObject();
        for (Map.Entry<String, JsonElement> e : answer.entrySet()) {
            Version v = readVersion(e.getValue().getAsJsonObject());
            if (v.projectId != null) result.put(e.getKey(), v);
        }
        return result;
    }

    static Version readVersion(JsonObject o) {
        Version v = new Version();
        v.id = str(o, "id");
        v.projectId = str(o, "project_id");
        v.name = str(o, "name");
        v.number = str(o, "version_number");
        v.channel = str(o, "version_type");
        addAll(o, "game_versions", v.gameVersions);
        addAll(o, "loaders", v.loaders);
        if (o.has("dependencies") && o.get("dependencies").isJsonArray()) {
            for (JsonElement e : o.getAsJsonArray("dependencies")) {
                JsonObject d = e.getAsJsonObject();
                Dependency dep = new Dependency();
                dep.versionId = str(d, "version_id");
                dep.projectId = str(d, "project_id");
                dep.type = str(d, "dependency_type");
                v.dependencies.add(dep);
            }
        }
        JsonObject chosen = null;
        if (o.has("files") && o.get("files").isJsonArray()) {
            for (JsonElement e : o.getAsJsonArray("files")) {
                JsonObject f = e.getAsJsonObject();
                boolean primary = f.has("primary") && f.get("primary").getAsBoolean();
                if (chosen == null || primary) chosen = f;
                if (primary) break;
            }
        }
        if (chosen != null) {
            v.url = str(chosen, "url");
            v.fileName = str(chosen, "filename");
            if (chosen.has("hashes")) v.sha1 = str(chosen.getAsJsonObject("hashes"), "sha1");
        }
        return v;
    }

    private static void addAll(JsonObject o, String key, List<String> into) {
        if (!o.has(key) || !o.get(key).isJsonArray()) return;
        for (JsonElement e : o.getAsJsonArray(key)) into.add(e.getAsString());
    }

    static String str(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() ? null : e.getAsString();
    }

    static JsonElement parse(String text) throws IOException {
        try {
            return JsonParser.parseString(text);
        } catch (RuntimeException e) {
            throw new IOException("Modrinth прислал непонятный ответ", e);
        }
    }

    private static String jsonList(List<String> values) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append('"').append(values.get(i)).append('"');
        }
        return sb.append(']').toString();
    }

    static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
