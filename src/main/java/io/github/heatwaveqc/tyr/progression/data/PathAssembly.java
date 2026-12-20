package io.github.heatwaveqc.tyr.progression.data;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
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
        fields(source, Set.of("id", "title", "description", "xp_channel", "skills", "incompatible_paths", "entry_conditions", "profession"));
        var result = new JsonObject();
        result.addProperty("schema", 1);
        result.addProperty("enrollment", "admin");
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
        var milestones = new JsonArray();
        var byName = new HashMap<String, JsonObject>();
        List<UnmodifiableConfig> rows = source.get("skills");
        if (rows == null || rows.isEmpty()) throw new IllegalArgumentException("Missing [[skills]]");
        for (var row : rows) {
            fields(row, Set.of("id", "ability", "lane", "levels", "requires", "challenge"));
            String name = text(row, "id");
            var skill = ability(catalog, text(row, "ability"));
            if (!name.matches("[a-z0-9_]+") || byName.putIfAbsent(name, skill) != null)
                throw new IllegalArgumentException("Invalid or duplicate local skill " + name);
            String id = path + "/" + name;
            skill.addProperty("id", id);
            skill.addProperty("lane", text(row, "lane"));
            int levels = rank(row.get("levels"), name);
            skill.addProperty("max_rank", levels);
            if (row.contains("challenge")) {
                if (levels != 1 || row.contains("requires"))
                    throw new IllegalArgumentException("A free deed grants one independent skill: " + name);
                String receipt = id + "/deed";
                var milestone = new JsonObject();
                milestone.addProperty("id", receipt);
                milestone.add("title", skill.get("title"));
                milestone.add("criteria", challenge(catalog, text(row, "challenge")));
                milestones.add(milestone);
                var grants = new JsonArray();
                grants.add(receipt);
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
        result.add("milestones", milestones);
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

    private static JsonArray challenge(JsonObject catalog, String key) {
        var entries = catalog.getAsJsonObject("challenges");
        if (entries == null || !entries.has(key) || !entries.get(key).isJsonArray()
                || entries.getAsJsonArray(key).isEmpty())
            throw new IllegalArgumentException("Missing or empty challenge " + key);
        return entries.getAsJsonArray(key).deepCopy();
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
