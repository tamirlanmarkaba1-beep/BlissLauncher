package net.kdt.pojavlaunch.mug.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

/** Собирает мод и все обязательные зависимости (и зависимости зависимостей). */
public final class Resolver {
    public static final String FABRIC_API = "P7dR8mSH";
    public static final String QUILTED_FABRIC_API = "qvIfYCYJ";

    public static final class Plan {
        /** Что скачать: сначала зависимости, потом сам мод. */
        public final List<Modrinth.Version> versions = new ArrayList<>();
        public final List<String> warnings = new ArrayList<>();
    }

    private final Modrinth api;

    public Resolver(Modrinth api) {
        this.api = api;
    }

    /** Чего не хватает уже лежащим в папке модам. */
    public Plan missing(Iterable<Modrinth.Version> present, String mc, List<String> loaders, Set<String> installed)
            throws IOException {
        Plan result = new Plan();
        Set<String> have = new HashSet<>(installed);
        for (Modrinth.Version v : present) have.add(v.projectId);
        for (Modrinth.Version root : present) {
            Plan plan = resolve(root, mc, loaders, have);
            for (Modrinth.Version v : plan.versions) {
                if (have.add(v.projectId)) result.versions.add(v);
            }
            for (String warning : plan.warnings) {
                if (!result.warnings.contains(warning)) result.warnings.add(warning);
            }
        }
        return result;
    }

    public Plan resolve(Modrinth.Version root, String mc, List<String> loaders, Set<String> installed) throws IOException {
        Plan plan = new Plan();
        Set<String> seen = new HashSet<>();
        seen.add(root.projectId);
        LinkedList<Modrinth.Version> queue = new LinkedList<>();
        queue.add(root);
        List<Modrinth.Version> found = new ArrayList<>();
        List<String> incompatible = new ArrayList<>();
        boolean quilt = loaders != null && loaders.contains("quilt");

        while (!queue.isEmpty()) {
            Modrinth.Version v = queue.removeFirst();
            found.add(v);
            for (Modrinth.Dependency d : v.dependencies) {
                if ("incompatible".equals(d.type)) {
                    if (d.projectId != null) incompatible.add(d.projectId);
                    continue;
                }
                if (!"required".equals(d.type)) continue;

                String project = d.projectId;
                Modrinth.Version pinned = null;
                if (d.versionId != null) {
                    try {
                        pinned = api.version(d.versionId);
                        if (project == null) project = pinned.projectId;
                    } catch (IOException e) {
                        if (project == null) {
                            plan.warnings.add("Одну из зависимостей не удалось получить");
                            continue;
                        }
                    }
                }
                if (project == null) continue;

                if (quilt && FABRIC_API.equals(project)) {
                    if (installed.contains(FABRIC_API) || installed.contains(QUILTED_FABRIC_API)
                            || seen.contains(QUILTED_FABRIC_API)) continue;
                    Modrinth.Version q = Modrinth.best(api.versions(QUILTED_FABRIC_API, mc, loaders));
                    if (q != null) {
                        seen.add(QUILTED_FABRIC_API);
                        queue.add(q);
                        continue;
                    }
                }
                if (installed.contains(project) || !seen.add(project)) continue;

                Modrinth.Version chosen = null;
                if (pinned != null && pinned.url != null && pinned.supports(mc, loaders)) chosen = pinned;
                if (chosen == null) chosen = Modrinth.best(api.versions(project, mc, loaders));
                if (chosen == null) {
                    plan.warnings.add("Нет подходящей версии зависимости: " + api.title(project));
                    continue;
                }
                queue.add(chosen);
            }
        }

        for (String project : incompatible) {
            if (installed.contains(project) || seen.contains(project)) {
                plan.warnings.add("Несовместим с модом: " + api.title(project));
            }
        }
        Collections.reverse(found);
        plan.versions.addAll(found);
        return plan;
    }
}
