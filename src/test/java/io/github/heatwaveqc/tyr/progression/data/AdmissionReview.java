package io.github.heatwaveqc.tyr.progression.data;

import java.util.*;

/** Review inputs independent of combinations.json. Enumerate an edge once for
 * each distinct (held identities, requested identity, Slime family) tuple. */
record AdmissionReview(Set<String> identities, Set<Set<String>> groups) {
    private static final Map<String,Set<String>> PREDECESSORS = Map.of(
        "goety_lich", Set.of("hunter"),
        "forbidden_magic_lich", Set.of("hunter"),
        "cave_dragon", Set.of("monk"),
        "forest_dragon", Set.of("monk"),
        "sea_dragon", Set.of("monk"),
        "monk", Set.of("sexy_demon"),
        "spawn", Set.of("vampire","werewolf","sexy_demon","sea_dragon"));
    private static final Map<Set<String>,String> LAST = Map.of(
        Set.of("gilded","pixie","bare_zerker"), "bare_zerker",
        Set.of("hearth_fae","hearthkeeper","beastfriend","pixie"), "pixie",
        Set.of("gilded","goety_lich","forbidden_magic_lich","scholar"), "scholar");
    private static final Map<String,String> FAMILY = Map.of(
        "dryad","green", "forest_dragon","green", "sea_dragon","blood", "cave_dragon","magma");

    static AdmissionReview read(List<String> rows, Set<String> identities) {
        var groups = new HashSet<Set<String>>();
        for (String row : rows) {
            if (row.startsWith("#") || row.isBlank()) continue;
            var columns = row.split(" ", -1);
            if (columns.length < 2 || columns.length > 4) throw new IllegalArgumentException(row);
            var variants = new ArrayList<Set<String>>();
            variants.add(Set.of());
            for (String column : columns) {
                var expanded = new ArrayList<Set<String>>();
                for (String id : column.split(",", -1)) {
                    if (!identities.contains(id)) throw new IllegalArgumentException("Unknown identity " + id);
                    for (var prefix : variants) {
                        var group = new HashSet<>(prefix);
                        if (!group.add(id)) throw new IllegalArgumentException(row);
                        expanded.add(Set.copyOf(group));
                    }
                }
                variants = expanded;
            }
            for (var group : variants)
                if (!groups.add(group)) throw new IllegalArgumentException("Repeated group " + group);
        }
        return new AdmissionReview(Set.copyOf(identities), Set.copyOf(groups));
    }

    record Edge(Set<String> held, String next, String family, boolean expected) {
        String id() {
            return String.join("+",new TreeSet<>(held)) + ">" + next + (family.isEmpty() ? "" : "/" + family);
        }
    }

    private boolean accepts(Set<String> after, String next, String family) {
        if (after.size() == 1) return true;
        if (!groups.contains(after) || !LAST.getOrDefault(after, next).equals(next)) return false;
        for (String id : after) {
            if (PREDECESSORS.getOrDefault(id, Set.of()).contains(next)) return false;
            if (!family.isEmpty() && !FAMILY.getOrDefault(id, family).equals(family)) return false;
        }
        return true;
    }

    List<Edge> cases() {
        var queue = new ArrayDeque<Set<String>>();
        queue.add(Set.of());
        var reached = new HashSet<>(queue);
        var edges = new TreeMap<String,Edge>();
        while (!queue.isEmpty()) {
            var held = queue.remove();
            for (String next : identities) {
                if (held.contains(next)) continue;
                var after = new HashSet<>(held);
                after.add(next);
                var families = after.contains("sapient_slime") ? List.of("","green","magma","blood") : List.of("");
                for (String family : families) {
                    boolean approved = accepts(after, next, family);
                    var edge = new Edge(held, next, family, approved);
                    if (edges.put(edge.id(), edge) != null) throw new IllegalStateException(edge.id());
                    if (approved && reached.add(Set.copyOf(after))) queue.add(Set.copyOf(after));
                }
            }
        }
        if (!reached.containsAll(groups)) {
            var missing = new HashSet<>(groups);
            missing.removeAll(reached);
            throw new IllegalStateException("Unreachable approval " + missing);
        }
        return List.copyOf(edges.values());
    }
}
