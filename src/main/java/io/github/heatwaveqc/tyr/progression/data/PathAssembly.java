package io.github.heatwaveqc.tyr.progression.data;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

/** Resolves local skill names against reusable datapack definitions before ordinary Path validation. */
final class PathAssembly {
    private PathAssembly() {}

    static Map<String, JsonObject> load(Path directory, JsonObject catalog) {
        var paths = new HashMap<String, JsonObject>();
        try (var files = Files.newDirectoryStream(directory, "*.toml")) {
            for (var file : files) {
                try (var reader = Files.newBufferedReader(file)) {
                    var source = new TomlParser().parse(reader);
                    String id = text(source, "id");
                    if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))
                        throw new IllegalArgumentException("Expected namespaced Path ID: " + id);
                    if (paths.putIfAbsent(id, assemble(id, source, catalog)) != null)
                        throw new IllegalArgumentException("Duplicate Path " + id);
                } catch (RuntimeException ex) {
                    throw new IllegalArgumentException("Rejected " + file + ": " + ex.getMessage(), ex);
                }
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("Cannot load Paths from " + directory, ex);
        }
        return paths;
    }

    private static JsonObject assemble(String path, UnmodifiableConfig source, JsonObject catalog) {
        fields(source, Set.of("id", "title", "description", "xp_channel", "skills", "incompatible_paths", "entry_conditions", "profession", "harvest_families", "enrollment"));
        var result = new JsonObject();
        result.addProperty("schema", 1);
        String enrollment = source.contains("enrollment") ? text(source, "enrollment") : "admin";
        if (!Set.of("admin", "manual").contains(enrollment)) throw new IllegalArgumentException("Unsupported enrollment " + enrollment);
        result.addProperty("enrollment", enrollment);
        if (source.contains("profession")) {
            if (!(source.get("profession") instanceof Boolean profession))
                throw new IllegalArgumentException("Expected boolean profession");
            result.addProperty("profession", profession);
        }
        result.addProperty("xp_channel", text(source, "xp_channel"));
        result.addProperty("title", text(source, "title"));
        result.addProperty("description", text(source, "description"));
        if (source.contains("entry_conditions")) {
            var definitions = catalog.getAsJsonObject("conditions");
            var conditions = new JsonArray();
            for (String key : source.<List<String>>get("entry_conditions")) {
                if (definitions == null || !definitions.has(key) || !definitions.get(key).isJsonObject())
                    throw new IllegalArgumentException("Missing entry condition " + key);
                conditions.add(definitions.get(key).deepCopy());
            }
            if (conditions.isEmpty()) throw new IllegalArgumentException("Empty entry_conditions");
            var gate = new JsonObject();
            gate.addProperty("type", "and");
            gate.add("conditions", conditions);
            result.add("entry_when", gate);
        }
        if (source.contains("incompatible_paths")) {
            var blocked = new JsonArray();
            for (String id : source.<List<String>>get("incompatible_paths")) blocked.add(id);
            result.add("incompatible_paths", blocked);
        }

        var skills = new JsonArray();
        var deeds = new Deeds(path, catalog.getAsJsonObject("challenges"));
        if (source.contains("harvest_families")) {
            var families = new JsonArray();
            var entries = catalog.getAsJsonObject("harvest_families");
            for (String key : source.<List<String>>get("harvest_families")) {
                if (entries == null || !entries.has(key)) throw new IllegalArgumentException("Missing harvest family " + key);
                var family = entries.getAsJsonObject(key).deepCopy();
                deeds.parents(family);
                families.add(family);
            }
            result.add("harvest_generation", families);
        }
        var byName = new HashMap<String, JsonObject>();
        List<UnmodifiableConfig> rows = source.get("skills");
        if (rows == null || rows.isEmpty()) throw new IllegalArgumentException("Missing [[skills]]");
        for (var row : rows) {
            fields(row, Set.of("id", "ability", "lane", "levels", "requires", "challenge", "challenges", "skill_id"));
            String name = text(row, "id");
            var skill = ability(catalog, text(row, "ability"));
            if (!name.matches("[a-z0-9_]+") || byName.putIfAbsent(name, skill) != null)
                throw new IllegalArgumentException("Invalid or duplicate local skill " + name);
            String id = row.contains("skill_id") ? text(row, "skill_id") : path + "/" + name;
            skill.addProperty("id", id);
            skill.addProperty("lane", text(row, "lane"));
            int levels = rank(row.get("levels"), name);
            skill.addProperty("max_rank", levels);
            if (row.contains("challenge") || row.contains("challenges")) {
                if (row.contains("requires") || (row.contains("challenge") && row.contains("challenges")))
                    throw new IllegalArgumentException("Declare deed prerequisites with after and one challenge binding: " + name);
                Object value = row.get(row.contains("challenge") ? "challenge" : "challenges");
                List<?> keys = value instanceof List<?> list ? list : List.of(value);
                if (keys.size() != levels || new HashSet<>(keys).size() != levels)
                    throw new IllegalArgumentException("Expected one distinct challenge per rank: " + name);
                var grants = new JsonArray();
                for (Object key : keys) {
                    if (!(key instanceof String ref)) throw new IllegalArgumentException("Expected challenge ID for " + name);
                    grants.add(deeds.resolve(ref, value instanceof String ? skill : null));
                }
                skill.add("auto_achievements", grants);
                skill.addProperty("base_cost", 0);
            } else {
                skill.addProperty("base_cost", 1);
            }
            skills.add(skill);
        }
        for (var row : rows) {
            if (row.contains("requires"))
                requirements(path, byName.get(text(row, "id")), row.get("requires"), byName);
        }
        result.add("skills", skills);
        result.add("milestones", deeds.rows);
        return result;
    }

    // Keep structural edges for cycle checks and the tree UI. Use the existing labeled
    // purchase condition for minimum levels above one. Both refer to this Path's own IDs.
    private static void requirements(String path, JsonObject skill, UnmodifiableConfig requires,
                                     Map<String, JsonObject> byName) {
        var edges = new JsonArray();
        var conditions = new JsonArray();
        var labels = new StringJoiner(" + ");
        for (var entry : requires.entrySet()) {
            String key = entry.getKey();
            var other = byName.get(key);
            int minimum = rank(entry.getValue(), key);
            if (other == null || minimum > other.get("max_rank").getAsInt())
                throw new IllegalArgumentException("Unknown skill or unreachable rank: " + key + " " + minimum);
            edges.add(other.get("id"));
            if (minimum == 1) continue;
            var gate = new JsonObject();
            gate.addProperty("type", "skill_rank");
            gate.addProperty("path", path);
            gate.add("id", other.get("id"));
            gate.addProperty("minimum", minimum);
            conditions.add(gate);
            labels.add(other.get("title").getAsString() + " " + minimum);
        }
        skill.add("requires_skills", edges);
        if (conditions.isEmpty()) return;
        var when = new JsonObject();
        when.addProperty("type", "and");
        when.add("conditions", conditions);
        var gate = new JsonObject();
        gate.addProperty("label", labels.toString());
        gate.add("when", when);
        var schedule = new JsonArray();
        for (int i = 0; i < skill.get("max_rank").getAsInt(); i++) schedule.add(gate);
        skill.add("rank_purchase_when", schedule);
    }

    private static JsonObject ability(JsonObject catalog, String key) {
        var entries = catalog.getAsJsonObject("abilities");
        if (entries == null || !entries.has(key) || !entries.get(key).isJsonObject())
            throw new IllegalArgumentException("Missing ability " + key);
        var definition = entries.getAsJsonObject(key);
        if (!definition.keySet().equals(Set.of("title", "description", "effects"))
                || definition.getAsJsonArray("effects").isEmpty())
            throw new IllegalArgumentException("Invalid ability " + key);
        for (String field : List.of("title", "description")) {
            var value = definition.get(field);
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString() || value.getAsString().isBlank())
                throw new IllegalArgumentException("Invalid " + field + " for " + key);
        }
        return definition.deepCopy();
    }

    /** Resolve shared deeds once per Path. The list grants ranks, while only explicit
     * after/strict_order edges constrain when a player may train a given deed. */
    private static final class Deeds {
        final JsonArray rows = new JsonArray();
        final Map<String,String> receipts = new HashMap<>();
        final String path;
        final JsonObject definitions;

        Deeds(String path, JsonObject definitions) {
            this.path = path;
            this.definitions = definitions;
        }

        void parents(JsonObject row) {
            if (!row.has("after")) return;
            var parents = new JsonArray();
            for (var key : row.getAsJsonArray("after")) parents.add(resolve(key.getAsString(), null));
            row.add("after", parents);
        }

        String resolve(String key, JsonObject single) {
            if (definitions == null || !definitions.has(key) || !key.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))
                throw new IllegalArgumentException("Missing or invalid challenge " + key);
            var source = definitions.get(key);
            // Preserve existing local receipts for the original scalar/criteria shorthand.
            boolean legacy = single != null && source.isJsonArray();
            if (!legacy && receipts.containsKey(key)) return receipts.get(key);
            JsonObject row;
            if (source.isJsonArray()) {
                row = new JsonObject();
                row.add("criteria", source.deepCopy());
                if (single != null) row.add("title", single.get("title"));
            } else if (source.isJsonObject()) {
                row = source.getAsJsonObject().deepCopy();
            } else throw new IllegalArgumentException("Invalid challenge " + key);
            if (!row.has("criteria") || !row.get("criteria").isJsonArray() || row.getAsJsonArray("criteria").isEmpty())
                throw new IllegalArgumentException("Missing challenge criteria " + key);
            String id = legacy ? single.get("id").getAsString() + "/deed"
                : row.has("id") ? row.get("id").getAsString() : path + "/deeds/" + key.replace(':', '/');
            row.addProperty("id", id);
            // Record before walking parents. The ordinary Path validator diagnoses cycles.
            if (!legacy) receipts.put(key, id);
            parents(row);
            rows.add(row);
            return id;
        }
    }

    private static String text(UnmodifiableConfig row, String field) {
        if (row.get(field) instanceof String value && !value.isBlank()) return value;
        throw new IllegalArgumentException("Expected non-empty " + field);
    }

    private static int rank(Object value, String skill) {
        if (value instanceof Integer n && n >= 1 && n <= 100) return n;
        throw new IllegalArgumentException("Expected rank 1..100 for " + skill);
    }

    private static void fields(UnmodifiableConfig row, Set<String> permitted) {
        for (var entry : row.entrySet())
            if (!permitted.contains(entry.getKey()))
                throw new IllegalArgumentException("Unknown Path field " + entry.getKey());
    }
}
