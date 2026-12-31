package io.github.heatwaveqc.tyr.progression.data;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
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

    /** Server TOMLs override a bundled Path by ID. Other templates retain their defaults. */
    static Map<String,JsonObject> configured(Path directory,JsonObject catalog) {
        var paths=Files.notExists(directory)?new HashMap<String,JsonObject>():load(directory,catalog);
        String root="/config/tyr_progression/paths/";
        try(var index=PathAssembly.class.getResourceAsStream(root+"index.txt")) {
            for(String file:new String(index.readAllBytes(),StandardCharsets.UTF_8).lines().toList()) {
                if(file.isBlank())continue;
                try(var reader=new InputStreamReader(PathAssembly.class.getResourceAsStream(root+file),StandardCharsets.UTF_8)) {
                    var source=new TomlParser().parse(reader);
                    String id=text(source,"id");
                    if(!paths.containsKey(id))paths.put(id,assemble(id,source,catalog));
                } catch(RuntimeException ex) {
                    throw new IllegalArgumentException("Rejected "+file+": "+ex.getMessage(),ex);
                }
            }
        } catch(IOException ex) {throw new IllegalArgumentException("Cannot read bundled Paths",ex);}
        return paths;
    }

    static void include(JsonObject catalog,JsonObject fragment) {
        for(var section:fragment.entrySet()){
            String name=section.getKey();
            if(!catalog.has(name))catalog.add(name,new JsonObject());
            var entries=catalog.getAsJsonObject(name);
            for(var row:section.getValue().getAsJsonObject().entrySet()){
                if(entries.has(row.getKey()))throw new IllegalArgumentException("Duplicate "+name+" entry "+row.getKey());
                entries.add(row.getKey(),row.getValue());
            }
        }
    }

    private static JsonObject lookup(JsonObject catalog,String section,String key) {
        var entries=catalog.getAsJsonObject(section);
        if(entries==null||!entries.has(key)||!entries.get(key).isJsonObject())
            throw new IllegalArgumentException("Missing "+section+" entry "+key);
        return entries.getAsJsonObject(key).deepCopy();
    }

    private static JsonObject assemble(String path, UnmodifiableConfig source, JsonObject catalog) {
        fields(source, Set.of("id", "title", "description", "xp_channel", "skills", "incompatible_paths", "entry_conditions", "profession", "harvest_families", "enrollment", "profile", "subscriptions", "extends_existing", "native_compatible_forms", "include_skills", "cultivation"));
        var result = source.contains("profile") ? lookup(catalog,"profiles",text(source,"profile")) : new JsonObject();
        if(Boolean.TRUE.equals(source.get("extends_existing")))result.addProperty("extends_existing",true);
        if(source.contains("subscriptions")){
            var subscriptions=new JsonArray();
            for(String key:source.<List<String>>get("subscriptions")){
                var reward=lookup(catalog,"rewards",key);
                if(!reward.has("system"))reward.addProperty("system","tyr_progression:mxp");
                if(!reward.has("source"))reward.addProperty("source",key);
                subscriptions.add(reward);
            }
            result.add("unified_mxp_sources",subscriptions);
        }
        if(source.contains("native_compatible_forms")){
            var forms=new JsonArray();
            for(String id:source.<List<String>>get("native_compatible_forms"))forms.add(id);
            result.add("native_compatible_forms",forms);
        }
        if(source.contains("cultivation")){
            if(!path.equals("tyr_progression:monk") || !result.has("extends_existing"))
                throw new IllegalArgumentException("Cultivation extends the Monk Path");
            var modules=new JsonArray();
            for(String key:source.<List<String>>get("cultivation"))modules.add(key);
            result.add("cultivation",modules);
        }
        if(source.contains("include_skills")){
            if(!result.has("extends_existing"))throw new IllegalArgumentException("Missing base Path for include_skills");
            var selection=new JsonArray();
            List<String> requested = source.get("include_skills");
            if (io.github.heatwaveqc.tyr.progression.core.BaselinePaths.isCore(path))
                requested = WizardCasting.selection(requested);
            for(String key:requested)selection.add(key);
            result.add("include_skills",selection);
        }
        if(result.has("extends_existing")&&!source.contains("skills"))return result;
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
            fields(row, Set.of("id", "ability", "lane", "levels", "requires", "challenge", "challenges", "mastery_rank", "skill_id", "requires_any", "choice_group"));
            String name = text(row, "id");
            var skill = ability(catalog, text(row, "ability"));
            if (!name.matches("[a-z0-9_]+") || byName.putIfAbsent(name, skill) != null)
                throw new IllegalArgumentException("Invalid or duplicate local skill " + name);
            String id = row.contains("skill_id") ? text(row, "skill_id") : path + "/" + name;
            skill.addProperty("id", id);
            if(row.contains("choice_group"))skill.addProperty("choice_group",text(row,"choice_group"));
            skill.addProperty("lane", text(row, "lane"));
            int levels = rank(row.get("levels"), name);
            skill.addProperty("max_rank", levels);
            if (row.contains("mastery_rank")) {
                if (!Boolean.TRUE.equals(row.get("mastery_rank")) || !row.contains("challenges"))
                    throw new IllegalArgumentException("Mastery needs a deed for each rank: " + name);
                skill.addProperty("mastery_rank", true);
                skill.addProperty("legacy_paid_skill", id);
            }
            if (row.contains("challenge") || row.contains("challenges")) {
                if (row.contains("requires") || row.contains("requires_any") || (row.contains("challenge") && row.contains("challenges")))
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
                requirements(path, byName.get(text(row, "id")), row.get("requires"), byName,false);
            if (row.contains("requires_any"))
                requirements(path, byName.get(text(row, "id")), row.get("requires_any"), byName,true);
        }
        result.add("skills", skills);
        result.add("milestones", deeds.rows);
        return result;
    }

    // Keep structural edges for cycle checks and the tree UI. Use the existing labeled
    // purchase condition for minimum levels above one. Both refer to this Path's own IDs.
    private static void requirements(String path, JsonObject skill, UnmodifiableConfig requires,
                                     Map<String, JsonObject> byName, boolean any) {
        var edges = new JsonArray();
        var conditions = new JsonArray();
        var labels = new StringJoiner(any?" or ":" + ");
        for (var entry : requires.entrySet()) {
            String key = entry.getKey();
            var other = byName.get(key);
            int minimum = rank(entry.getValue(), key);
            if (other == null || minimum > other.get("max_rank").getAsInt())
                throw new IllegalArgumentException("Unknown skill or unreachable rank: " + key + " " + minimum);
            edges.add(other.get("id"));
            if (!any && minimum == 1) continue;
            var gate = new JsonObject();
            gate.addProperty("type", "skill_rank");
            gate.addProperty("path", path);
            gate.add("id", other.get("id"));
            gate.addProperty("minimum", minimum);
            conditions.add(gate);
            labels.add(other.get("title").getAsString() + " " + minimum);
        }
        skill.add(any?"requires_any_skills":"requires_skills", edges);
        if (conditions.isEmpty()) return;
        var when = new JsonObject();
        when.addProperty("type", any?"or":"and");
        when.add("conditions", conditions);
        var gate = new JsonObject();
        gate.addProperty("label", labels.toString());
        gate.add("when", when);
        var schedule = new JsonArray();
        int levels=skill.get("max_rank").getAsInt();
        var existing=RankPurchaseSpec.gates(skill,levels);
        for (int i=0;i<levels;i++) {
            if(existing.isEmpty()){schedule.add(gate);continue;}
            var before=existing.get(i);
            var both=new JsonArray();
            both.add(before.when());
            both.add(when);
            var and=new JsonObject();
            and.addProperty("type","and");
            and.add("conditions",both);
            var combined=new JsonObject();
            combined.addProperty("label",before.label()+" + "+labels);
            combined.add("when",and);
            schedule.add(combined);
        }
        skill.add("rank_purchase_when", schedule);
    }

    private static JsonObject ability(JsonObject catalog, String key) {
        var entries = catalog.getAsJsonObject("abilities");
        if (entries == null || !entries.has(key) || !entries.get(key).isJsonObject())
            throw new IllegalArgumentException("Missing ability " + key);
        var definition = entries.getAsJsonObject(key);
        if (!Set.of("title","description","effects","eligibility","activation","purchase_when","rank_purchase_when",
                "live_rank_when","rank_invested_requirements","presentation","requires_milestones").containsAll(definition.keySet())
                || !definition.keySet().containsAll(Set.of("title","description","effects"))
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
