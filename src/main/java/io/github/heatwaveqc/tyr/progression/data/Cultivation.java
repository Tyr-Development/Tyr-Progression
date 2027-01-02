package io.github.heatwaveqc.tyr.progression.data;

import java.util.function.ToIntFunction;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.enchanting.foundation.EnchantingProviderPolicy;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Assembles the installed disciplines into the existing Monk Path before validation and publication. */
public final class Cultivation {
    private static final String ROOT = "tyr_progression:unlimited/";
    private static final String GRADUATION = "tyr_progression:classic/unlimited_unlocked";
    public static final String FRONTIER = "apotheosis:progression/frontier";
    private static final String GRAND_MASTER = ROOT + "grand_master_of_flowers";
    private static final Set<String> SHARED = Set.of("boundless_reservoir", "eternal_wellspring",
            "transcendent_potency", "perfect_efficiency", "arcane_mastery");
    private Cultivation() {}

    /** No provider classes are linked. An operator may replace individual bundled modules by name. */
    public static void assemble(JsonObject path, JsonArray modules, Path directory, Function<String,String> version)
            throws IOException {
        assemble(path,modules,directory,version, id -> 0);
    }

    public static void assemble(JsonObject path, JsonArray modules, Path directory, Function<String,String> version,
                                ToIntFunction<String> maxLevel) throws IOException {
        assemble(path,modules,directory,version,maxLevel,JsonArray::new);
    }

    public static void assemble(JsonObject path, JsonArray modules, Path directory, Function<String,String> version,
                                ToIntFunction<String> maxLevel, java.util.function.Supplier<JsonArray> wearables) throws IOException {
        var skills = path.getAsJsonArray("skills");
        var templates = new HashMap<String,JsonObject>();
        for (var entry : skills) {
            var skill = entry.getAsJsonObject();
            String id = skill.get("id").getAsString();
            if (id.startsWith(ROOT) && skill.get("base_cost").getAsInt() > 0) {
                templates.put(id.substring(ROOT.length()), skill);
                skill.addProperty("legacy_paid_skill", id);
            }
        }
        if (version.apply("apotheosis") == null) {
            skills.asList().removeIf(e -> e.getAsJsonObject().get("id").getAsString().startsWith(ROOT));
            path.getAsJsonArray("milestones").asList().removeIf(e -> {
                String id=e.getAsJsonObject().get("id").getAsString();
                return id.startsWith(ROOT)||id.equals(GRADUATION);
            });
            path.remove("mastery_completion");
            path.remove("advancement_criterion_grants");
            return;
        }
        skills.asList().removeIf(e -> SHARED.stream().anyMatch(name ->
                (ROOT + name).equals(e.getAsJsonObject().get("id").getAsString())));
        var major = new ArrayList<List<String>>();
        var names = new HashSet<String>();
        var inherited = new HashSet<String>();
        for (var module : modules) {
            String name = module.getAsString();
            if (!name.matches("[a-z0-9_-]+") || !names.add(name))
                throw new IllegalArgumentException("Invalid or duplicate cultivation module " + name);
            if ((name.equals("ars") || name.equals("ars_powers")) && !"5.14.0".equals(version.apply("ars_nouveau"))) continue;
            var file = directory.resolve(name + ".json");
            var bundled = "/config/tyr_progression/cultivation/" + name + ".json";
            try (var input = Files.exists(file) ? Files.newInputStream(file) : Cultivation.class.getResourceAsStream(bundled)) {
                if (input == null) throw new IOException("Missing cultivation module " + file);
                var config = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
                if (name.equals("realms") && (!config.has("realm_offerings") || config.getAsJsonArray("realm_offerings").size()!=5)
                        || name.equals("practice") && !config.has("practice"))
                    throw new IllegalArgumentException("Incomplete cultivation module " + name);
                if (config.has("harvest_generation"))
                    path.getAsJsonArray("harvest_generation").addAll(config.getAsJsonArray("harvest_generation"));
                if (config.has("summit")) {
                    path.getAsJsonObject("mastery_completion").add("summit",config.get("summit"));
                    for (var raw:path.getAsJsonArray("milestones")) {
                        var deed=raw.getAsJsonObject();
                        if (GRADUATION.equals(deed.get("id").getAsString()))
                            deed.addProperty("title",config.getAsJsonObject("summit").get("title").getAsString()
                                    +" — ascend a mountain and watch the sunrise");
                    }
                }
                if (config.has("realm_offerings")) {
                    path.add("realm_offerings", config.get("realm_offerings"));
                    RealmOfferings.apply(path);
                }
                if (config.has("practice")) PracticeRanks.apply(path, config, version.apply("artifacts") != null);
                if (config.has("relics"))
                    discipline(path, RelicDiscipline.build(wearables.get(),version), templates, major, inherited, version, maxLevel);
                if (config.has("disciplines")) for (var row : config.getAsJsonArray("disciplines"))
                    discipline(path, row.getAsJsonObject(), templates, major, inherited, version, maxLevel);
            }
        }
        if (!names.containsAll(Set.of("realms","practice")))
            throw new IllegalArgumentException("Unlimited requires realm challenges and practice");
        capstone(path, templates.get("grand_master_of_flowers"), major);
        for (var skill : templates.values())
            if (skills.contains(skill) && !skill.has("auto_achievements"))
                throw new IllegalArgumentException("Unconverted paid skill " + skill.get("id"));
    }

    private static void discipline(JsonObject path, JsonObject row, Map<String,JsonObject> templates,
            List<List<String>> major, Set<String> inherited, Function<String,String> version,
            ToIntFunction<String> maxLevel) {
        String mod = row.get("mod").getAsString();
        String installed=version.apply(mod);
        if (installed == null || row.has("version") && !installed.equals(row.get("version").getAsString())) return;
        if (row.has("accessories") && row.get("accessories").getAsBoolean() && version.apply("curios") == null) return;
        if (row.has("accessories") && (mod.equals("malum") || mod.equals("gaze"))
                && (!"1.8.2".equals(version.apply("malum")) || !"1.8.2".equals(version.apply("lodestone")))) return;
        // Only gate integrations with a specific native callback or item implementation.
        boolean supported = switch (mod) {
            case "aquamirae" -> "7.2.13".equals(installed);
            case "witchery" -> io.github.heatwaveqc.tyr.progression.foundation.SoulHarvestPolicy.arthanaSupported(installed);
            case "rootsclassic" -> installed.equals("1.21.1-1.5.10");
            case "hexcasting" -> installed.equals("0.11.1-19+neoforge.1.21.1");
            case "theurgy" -> installed.equals("1.79.0");
            case "occultism" -> installed.equals("1.227.0");
            case "botania" -> installed.equals("3.0.1");
            case "masterfulbotany" -> installed.equals("1.0.3") && "3.0.1".equals(version.apply("botania"));
            case "extrabotany" -> installed.equals("1.0.4") && "3.0.1".equals(version.apply("botania"));
            case "psitweaks" -> installed.equals("1.21.1-0.10.10-hotfix") && "1.21.1-110".equals(version.apply("psi"));
            case "apothic_enchanting" -> EnchantingProviderPolicy.techniques(version);
            default -> true;
        };
        if (!supported) return;
        String name = row.get("name").getAsString();
        String page = row.has("page") ? row.get("page").getAsString() : mod;
        boolean counts = row.has("major") && row.get("major").getAsBoolean();
        var required = new ArrayList<String>();
        boolean independent = row.has("independent") && row.get("independent").getAsBoolean();
        for (var entry : row.getAsJsonArray("skills")) {
            var skill = entry.getAsJsonObject().deepCopy();
            if(skill.has("native_version") && !installed.equals(skill.remove("native_version").getAsString()))continue;
            String namespace = skill.has("namespace") ? skill.remove("namespace").getAsString() : mod;
            if (version.apply(namespace) == null) continue;
            if (skill.has("native_book")) {
                String target=skill.remove("native_book").getAsString();
                if (!target.equals(mod+":"+skill.get("id").getAsString()))
                    throw new IllegalArgumentException("Mismatched native book "+target);
                int cap=maxLevel.applyAsInt(target);
                if (cap<1) continue;
                var offers=new JsonArray();
                for (int level=1;level<=cap;level++) {
                    var cost=new JsonObject();
                    cost.addProperty("event","offer_book");
                    cost.addProperty("target",target);
                    cost.addProperty("count",level);
                    offers.add(cost);
                }
                skill.add("offers",offers);
            }
            String id = ROOT + skill.get("id").getAsString();
            skill.addProperty("id", id);
            skill.addProperty("lane", name);
            skill.addProperty("page", page);
            if (counts) skill.addProperty("mastery_group", major.size());
            skill.addProperty("phase", "unlimited");
            skill.addProperty("base_cost", 0);
            // One physical sacrifice may unlock both a reservoir and its optional focus.
            // Never issue a second receipt for the same implement.
            if (skill.has("share_challenge")) {
                String receipt = ROOT + skill.remove("share_challenge").getAsString();
                if (path.getAsJsonArray("milestones").asList().stream()
                        .noneMatch(deed -> deed.getAsJsonObject().get("id").getAsString().equals(receipt))) {
                    if (required.isEmpty()) return;
                    throw new IllegalArgumentException("Missing shared sacrifice " + receipt);
                }
                var shared = new JsonArray();
                shared.add(receipt);
                skill.add("auto_achievements", shared);
                skill.addProperty("max_rank", 1);
                path.getAsJsonArray("skills").add(skill);
                required.add(receipt);
                continue;
            }
            var offers = skill.remove("offers").getAsJsonArray();
            boolean all = skill.has("requires_all") && skill.remove("requires_all").getAsBoolean();
            int steps = skill.has("offers_per_rank")
                    ? skill.remove("offers_per_rank").getAsBigDecimal().intValueExact() : all ? offers.size() : 1;
            if (steps < 1 || offers.size() % steps != 0 || all && steps != offers.size())
                throw new IllegalArgumentException("Incomplete rank offering for " + id);
            String previous = required.isEmpty() || independent ? GRADUATION : required.getFirst();
            var receipts = new JsonArray();
            int i = 0;
            for (var price : offers) {
                var criterion = price.getAsJsonObject();
                if (!criterion.has("event")) criterion.addProperty("event", "offer_item");
                if (!criterion.has("count")) criterion.addProperty("count", 1);
                // Preserve existing terminal receipt IDs when adding prerequisite payments.
                int rank = i / steps + 1;
                int part = ++i % steps;
                String receipt = id + "_" + (all ? i : rank + (part == 0 ? "" : "_part_" + part));
                var deed = milestone(receipt, previous, skill.get("title").getAsString(), criterion);
                // Optional cross-branch gates belong on the receipt, before any counting.
                if(criterion.has("requires_deed"))
                    deed.getAsJsonArray("after").add(criterion.remove("requires_deed"));
                var frontier = new JsonObject();
                frontier.addProperty("type", "advancement");
                frontier.addProperty("id", FRONTIER);
                deed.add("eligibility", frontier);
                path.getAsJsonArray("milestones").add(deed);
                if (part == 0) receipts.add(receipt);
                previous = receipt;
            }
            if (receipts.isEmpty()) throw new IllegalArgumentException("Missing challenge for " + id);
            skill.add("auto_achievements", receipts);
            skill.addProperty("max_rank", receipts.size());
            if (skill.has("inherit")) {
                String key = skill.remove("inherit").getAsString();
                var template = templates.get(key);
                var effects = new JsonArray();
                int ranks = template == null ? 0 : template.get("max_rank").getAsInt();
                inherit(effects, templates, inherited, namespace, key, ranks);
                if (skill.has("also_inherit")) {
                    for (var grant : skill.remove("also_inherit").getAsJsonObject().entrySet()) {
                        if (version.apply(grant.getKey()) != null)
                            inherit(effects, templates, inherited, grant.getKey(), grant.getValue().getAsString(), ranks);
                    }
                }
                skill.add("effects", effects);
                skill.add("legacy_paid_skill", template.get("id"));
                skill.add("max_rank", template.get("max_rank"));
            }
            path.getAsJsonArray("skills").add(skill);
            required.add(previous);
        }
        if (required.isEmpty()) return;
        var lanes = path.getAsJsonArray("lane_order");
        if (!lanes.contains(new com.google.gson.JsonPrimitive(name))) lanes.add(name);
        if (counts) major.add(List.copyOf(required));
    }

    // One offering may train several native benefits. Keep each template's full-scale
    // bonus even when the primary training uses a different number of rank units.
    private static void inherit(JsonArray effects, Map<String,JsonObject> templates, Set<String> inherited,
                                String namespace, String key, int ranks) {
        var template = templates.get(key);
        if (ranks < 1 || template == null || !SHARED.contains(key) || !inherited.add(namespace + ":" + key))
            throw new IllegalArgumentException("Unknown or duplicate discipline benefit " + namespace + ":" + key);
        int before = effects.size();
        double scale = .8 * ((double)template.get("max_rank").getAsInt() / ranks);
        for (var item : template.getAsJsonArray("effects")) {
            var effect = item.getAsJsonObject();
            var target = effect.get(effect.has("attribute") ? "attribute" : "target");
            if (!target.getAsString().startsWith(namespace + ":")) continue;
            var copy = effect.deepCopy();
            copy.addProperty("per_rank", effect.get("per_rank").getAsDouble() * scale);
            effects.add(copy);
        }
        if (effects.size() == before) throw new IllegalArgumentException("No native effect for " + namespace + ":" + key);
    }

    private static JsonObject milestone(String id, String previous, String title, JsonObject criterion) {
        var deed = new JsonObject();
        deed.addProperty("id", id);
        deed.addProperty("title", title);
        deed.addProperty("strict_order", true);
        var after = new JsonArray();
        after.add(previous);
        deed.add("after", after);
        var criteria = new JsonArray();
        criteria.add(criterion);
        deed.add("criteria", criteria);
        return deed;
    }

    private static void capstone(JsonObject path, JsonObject skill, List<List<String>> major) {
        if (skill == null) return;
        skill.remove("rank_purchase_when");
        skill.remove("rank_invested_requirements");
        skill.addProperty("base_cost", 0);
        skill.addProperty("description", (major.size() < 4
                ? "Complete every available major discipline and reach Pinnacle."
                : "Complete any four major magic disciplines.") + " Gain free flight and emergency rescue.");
        var receipts = new JsonArray();
        receipts.add(GRAND_MASTER);
        skill.add("auto_achievements", receipts);
        var criterion = new JsonObject();
        criterion.addProperty("event", "external");
        criterion.addProperty("target", GRAND_MASTER);
        path.getAsJsonArray("milestones").add(milestone(GRAND_MASTER, GRADUATION, "Grand Master of Flowers", criterion));
        var groups = new JsonArray();
        for (var discipline : major) {
            var keys = new JsonArray();
            discipline.forEach(keys::add);
            groups.add(keys);
        }
        path.add("discipline_mastery", groups);
    }

    /** A completion is permanent even after reconfiguration. Only installed disciplines count toward a new one. */
    public record Mastery(List<List<String>> groups) {
        public static Mastery read(JsonArray groups) {
            var result = new ArrayList<List<String>>();
            for (var group : groups) {
                var ids = new ArrayList<String>();
                group.getAsJsonArray().forEach(key -> ids.add(key.getAsString()));
                result.add(List.copyOf(ids));
            }
            return new Mastery(List.copyOf(result));
        }
        /** Both the hub and the capstone count the same terminal receipts. */
        public record Progress(int current, int goal) {
            public boolean complete() { return current >= goal; }
        }
        static Progress progress(List<String> group, Set<String> done) {
            if (!group.isEmpty() && group.getFirst().startsWith(RelicDiscipline.ROOT)) {
                int count = (int) group.stream().filter(key -> key.startsWith(RelicDiscipline.ROOT))
                        .distinct().filter(done::contains).limit(RelicDiscipline.MASTERY).count();
                return new Progress(count, RelicDiscipline.MASTERY);
            }
            return new Progress((int)group.stream().filter(done::contains).count(), group.size());
        }
        public int required() { return Math.min(4, groups.size()); }
        public int completed(Set<String> done) {
            return (int)groups.stream().filter(group -> progress(group, done).complete()).count();
        }
        public boolean meets(List<String> receipts, boolean pinnacle) {
            return (groups.size() >= 4 || pinnacle) && completed(new HashSet<>(receipts)) >= required();
        }
        public String receipt() { return GRAND_MASTER; }
    }
}
