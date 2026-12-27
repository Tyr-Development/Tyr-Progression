package io.github.heatwaveqc.tyr.progression.runtime.paths.ascension;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.core.IdentityRules;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import io.github.heatwaveqc.tyr.progression.data.Eligibility;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.foundation.Condition.Result;
import io.github.heatwaveqc.tyr.progression.runtime.forms.ProviderFlags;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** One Dragon wallet, one native body. Only a completed rite can open another branch. */
public final class AscensionPaths {
    private AscensionPaths() {}
    static final String PATH = "tyr_progression:dragon";
    private static final String SAVE = "tyr_progression:lineages";
    private static final String MONK = "tyr_progression:monk";
    private static final String CLASSIC_FIRST = "classic_before_dragon";
    static final List<String> SPECIES = List.of("cave", "sea", "forest");
    static final List<String> PAIRS = List.of("cave_sea", "cave_forest", "sea_forest");

    public static void register() {
        for (String species : SPECIES)
            Eligibility.registerFlag(PATH + "/" + species, p -> result(integrated(p).contains(species)));
        for (String pair : PAIRS)
            Eligibility.registerFlag(PATH + "/" + pair, p -> result(pairOpen(p, pair)));
        Eligibility.registerFlag(PATH + "/true_dragon", p -> result(trueDragon(p)));
        NeoForge.EVENT_BUS.addListener(AscensionPaths::commands);
        DragonReactions.register();
    }

    /** Applied to the copy being extended, preserving ordinary species restrictions without this extension. */
    public static void extend(JsonObject original) {
        for (String section : List.of("skills", "milestones")) {
            if (!original.has(section)) continue;
            for (var entry : original.getAsJsonArray(section)) {
                var row = entry.getAsJsonObject();
                var eligibility = row.getAsJsonObject("eligibility");
                String lineage = lineage(eligibility);
                if (lineage != null) {
                    includeLineage(row, "eligibility", lineage);
                    includeLineage(row, "purchase_when", lineage);
                }
                if (row.has("effects")) for (var effect : row.getAsJsonArray("effects")) {
                    var fx = effect.getAsJsonObject();
                    includeLineage(fx, "when", lineage(fx.getAsJsonObject("when")));
                }
            }
        }
        // Ocean Leap III retains its travel and native blessing requirements.
        if (original.has("mastery_completion")) {
            var when = original.getAsJsonObject("mastery_completion").getAsJsonObject("when");
            if (when != null && when.has("conditions")) {
                var conditions = when.getAsJsonArray("conditions");
                for (int i = 0; i < conditions.size(); i++) {
                    String species = lineage(conditions.get(i).getAsJsonObject());
                    if (species != null) conditions.set(i, integratedGate(conditions.get(i), species));
                }
            }
        }
    }

    private static String lineage(JsonObject gate) {
        if (gate != null && gate.has("type") && "dragon_species".equals(gate.get("type").getAsString()))
            for (String name : SPECIES) if (nativeId(name).equals(gate.get("id").getAsString())) return name;
        return null;
    }

    private static void includeLineage(JsonObject row, String key, String species) {
        if (species != null && row.has(key)) row.add(key, integratedGate(row.get(key), species));
    }

    private static JsonObject integratedGate(com.google.gson.JsonElement original, String species) {
        var flag = new JsonObject();
        flag.addProperty("type", "flag");
        flag.addProperty("id", PATH + "/" + species);
        var alternatives = new JsonArray();
        alternatives.add(original);
        alternatives.add(flag);
        var gate = new JsonObject();
        gate.addProperty("type", "or");
        gate.add("conditions", alternatives);
        return gate;
    }

    private static Result result(boolean pass) { return pass ? Result.PASS : Result.FAIL; }
    static String nativeId(String species) { return "dragonsurvival:" + species + "_dragon"; }

    static CompoundTag data(ServerPlayer p) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(SAVE);
    }

    private static void save(ServerPlayer p, CompoundTag tag) {
        var persisted = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        persisted.put(SAVE, tag);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
    }

    /** Only a completed native transition from no body can establish this ordering.
     * A species refresh, Path enrollment or later investment cannot backfill the proof. */
    public static void firstBody(ServerPlayer p, String species) {
        var tag = data(p);
        boolean monk = ProgressionApi.track(p, MONK).joined();
        recordOrder(tag, species, monk, monk ? ProgressionApi.investedRanks(p, MONK) : 0);
        save(p, tag);
    }

    static void recordOrder(CompoundTag tag, String species, boolean monk, long ranks) {
        if (monk && ranks >= 125) tag.putString(CLASSIC_FIRST, species);
        else tag.remove(CLASSIC_FIRST);
    }

    static boolean classicFirst(CompoundTag tag, String species, long ranks) {
        return ranks >= 125 && nativeId(species).equals(tag.getString(CLASSIC_FIRST));
    }

    static String origin(ServerPlayer p) {
        for (String species : SPECIES)
            if (ProviderFlags.dragonSpecies(p, nativeId(species)) == Result.PASS) return species;
        return "";
    }

    static Set<String> integrated(ServerPlayer p) {
        var tag = data(p);
        String original = tag.getString("origin");
        if (!SPECIES.contains(original) || ProviderFlags.dragonSpecies(p, nativeId(original)) != Result.PASS
                || !p.getData(ProgressionAttachments.LEDGER.get()).get(PATH).joined()
                || PathRegistry.get(PATH) == null || PathRegistry.get(PATH).skill(PATH + "/steam_shock") == null)
            return Set.of();
        Set<String> species = new TreeSet<>();
        for (String name : SPECIES) if (tag.getBoolean(name)) species.add(name);
        return species.contains(original) && species.size() >= 2 ? species : Set.of();
    }

    /** Identity gateway observation. An integrated Dragon still has exactly one native body. */
    public static Set<String> lineages(ServerPlayer p) {
        String body = origin(p);
        if (body.isEmpty()) return Set.of();
        var result = new TreeSet<String>();
        result.add(body + "_dragon");
        addAffinities(p, result);
        return Set.copyOf(result);
    }

    /** Only draconic affinities are combined. Independent strict diets are kept by NativeDietAdapters. */
    public static void addAffinities(ServerPlayer p, Set<String> profiles) {
        for (String name : integrated(p)) profiles.add(name + "_dragon");
    }

    private static boolean mastered(Track track, String branch) {
        int paid = 0;
        for (var skill : PathRegistry.get(PATH).skills()) {
            if (!skill.id().startsWith("tyr_progression:" + branch + "/") || skill.baseCost() == 0) continue;
            if (track.skillRank(skill.id()) < skill.maxRank()) return false;
            paid += skill.maxRank();
        }
        return paid == 50;
    }

    static boolean pairOpen(ServerPlayer p, String pair) {
        var species = integrated(p);
        var required = List.of(pair.split("_"));
        if (!species.containsAll(required)) return false;
        var track = ProgressionApi.track(p, PATH);
        return required.stream().allMatch(s -> mastered(track, s));
    }

    static boolean pairMastered(Track track, String pair) {
        var skills = switch (pair) {
            case "cave_sea" -> List.of("steam_shock", "pressure_front", "quenched_scales", "black_sand", "boiling_current");
            case "cave_forest" -> List.of("fireweed", "new_growth", "charcoal_bark", "root_splitter", "ash_garden");
            case "sea_forest" -> List.of("monsoon", "rain_garden", "reed_bed", "mangrove", "riptide_hunt");
            default -> List.<String>of();
        };
        return !skills.isEmpty() && skills.stream().allMatch(id -> track.skillRank(PATH + "/" + id) >= 5);
    }

    private static boolean trueDragon(ServerPlayer p) {
        if (integrated(p).size() != 3) return false;
        var track = ProgressionApi.track(p, PATH);
        return mastered(track, "foundation") && SPECIES.stream().allMatch(s -> mastered(track, s))
            && PAIRS.stream().allMatch(pair -> pairMastered(track, pair));
    }

    private static void commands(RegisterCommandsEvent event) {
        var evolve = Commands.literal("evolve");
        var breath = Commands.literal("breath");
        for (String species : SPECIES) {
            evolve.then(Commands.literal(species).executes(c -> select(c.getSource().getPlayerOrException(), species, true)));
            breath.then(Commands.literal(species).executes(c -> select(c.getSource().getPlayerOrException(), species, false)));
        }
        event.getDispatcher().register(Commands.literal("tyrdragon").then(evolve).then(breath));
    }

    private static int reject(ServerPlayer p, String reason) {
        p.sendSystemMessage(Component.literal(reason));
        return 0;
    }

    private static int select(ServerPlayer p, String target, boolean evolve) {
        String body = origin(p);
        if (body.isEmpty() || !p.isAlive() || p.isSpectator() || !PathPowers.active(p, PATH)
                || PathRegistry.get(PATH).skill(PATH + "/steam_shock") == null)
            return reject(p, "Join the Dragon Path in your original Dragon Survival form.");
        if (!DragonProvider.idle(p)) return reject(p, "Stop casting before changing lineage or breath.");
        var learned = integrated(p);
        var tag = data(p);
        if (!evolve) {
            if (!learned.contains(target)) return reject(p, "That breath has not been integrated.");
            tag.putString("breath", target);
            save(p, tag);
            p.sendSystemMessage(Component.literal("Native breath selected: " + target));
            return 1;
        }
        if (tag.contains("origin") && !tag.getString("origin").equals(body))
            return reject(p, "Return to your original species before evolving again.");
        if (body.equals(target) || learned.contains(target)) return reject(p, "Select a different lineage.");
        var track = ProgressionApi.track(p, PATH);
        if (!mastered(track, "foundation") || !mastered(track, body)
            || learned.stream().anyMatch(s -> !mastered(track, s))
            || learned.size() == 2 && PAIRS.stream().noneMatch(pair ->
                learned.containsAll(List.of(pair.split("_"))) && pairMastered(track, pair)))
            return reject(p, "Master the foundation, all learned lineages and the current pair first.");
        var ledger = p.getData(ProgressionAttachments.LEDGER.get());
        if (ledger.get(MONK).joined() && !classicFirst(tag, body, ProgressionApi.investedRanks(p, MONK)))
            return reject(p, "Master Classic Monk before taking your first Dragon form. If needed, cure and reacquire that form after mastery.");
        if (!IdentityRules.canAscend(p, target + "_dragon"))
            return reject(p, "This lineage conflicts with your existing forms or their acquisition order.");
        var heart = p.getMainHandItem();
        if (heart.isEmpty() || !"dragonsurvival:elder_dragon_heart".equals(BuiltInRegistries.ITEM.getKey(heart.getItem()).toString()))
            return reject(p, "Hold an Elder Dragon Heart in your main hand.");
        if (!DragonProvider.rebirth(p, target, tag))
            return reject(p, "Full adult growth, mastery of all native abilities and compatible Dragon Survival data are required.");
        heart.shrink(1);
        tag.putString("origin", body);
        tag.putBoolean(body, true);
        tag.putBoolean(target, true);
        save(p, tag);
        p.sendSystemMessage(Component.literal("Integrated " + target + ". Select a breath with /tyrdragon breath " + target));
        return 1;
    }
}
