package io.github.heatwaveqc.tyr.progression.runtime.paths.ascension;

import io.github.heatwaveqc.tyr.progression.foundation.NativeProviderVersions;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.library.scope.InvocationScope;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import static io.github.heatwaveqc.tyr.progression.runtime.paths.ascension.AscensionPaths.*;

/** Dragon Survival 2.0.74 and 2.0.76. Keep the real species, magic map, growth and ability cooldowns. */
public final class DragonProvider {
    private DragonProvider() {}
    /** Only a synchronous native breath action may advance a mark. */
    private record Cast(ServerPlayer player, String lineage, long start) {}
    private static final InvocationScope<Cast> CAST = new InvocationScope<>();
    private static final String DS = "by.dragonsurvivalteam.dragonsurvival.";
    private static final Map<String, String> BREATH = Map.of(
        "cave", "nether_breath", "sea", "storm_breath", "forest", "forest_breath");
    // Species-specific passive effects only. Never duplicate shared Magic, Spin, Athletics or Wings.
    private static final Map<String, List<String>> PASSIVES = Map.of(
        "cave", List.of("fire_immunity", "lava_swimming", "burn", "contrast_shower", "cave_claws_and_teeth"),
        "sea", List.of("electric_immunity", "amphibious", "diver", "hydration", "spectral_impact", "sea_claws_and_teeth"),
        "forest", List.of("forest_immunity", "light_in_darkness", "cliffhanger", "forest_claws_and_teeth"));

    /** Implemented by the native instance mixin. Missing provider integration must not consume a heart. */
    public interface BreathHost { ResourceLocation location(); }

    private static boolean supported() {
        return ModList.get().getModContainerById("dragonsurvival")
            .filter(c -> NativeProviderVersions.dragon(c.getModInfo().getVersion().toString())).isPresent();
    }

    private static Object magic(ServerPlayer p) {
        return MxpReflect.staticCall(DS + "registry.attachments.MagicData", "getData", p);
    }

    static boolean idle(ServerPlayer p) {
        return supported() && Boolean.FALSE.equals(MxpReflect.call(magic(p), "isCasting"));
    }

    private static Holder<?> lookup(ServerPlayer p, String registry, String id) {
        var key = ResourceKey.<Object>createRegistryKey(ResourceLocation.parse("dragonsurvival:" + registry));
        return p.registryAccess().registry(key).flatMap(r -> r.getHolder(ResourceLocation.parse(id))).orElse(null);
    }

    static boolean rebirth(ServerPlayer p, String target, CompoundTag receipt) {
        var state = MxpReflect.staticCall(DS + "common.capability.DragonStateProvider", "getData", p);
        var magic = magic(p);
        if (!(MxpReflect.call(state, "species") instanceof Holder<?> nativeSpecies)
            || !(MxpReflect.call(magic, "getAbilities") instanceof Map<?, ?> abilities) || abilities.isEmpty()
            || !(MxpReflect.call(state, "getGrowth") instanceof Double growth)
            || !(MxpReflect.call(nativeSpecies.value(), "getStartingGrowth", p.registryAccess()) instanceof Double start)
            || !(MxpReflect.call(nativeSpecies.value(), "getStages", p.registryAccess()) instanceof HolderSet<?> stages))
            return false;
        double maximum = 0;
        for (var stage : stages) {
            if (!(MxpReflect.call(MxpReflect.call(stage.value(), "growthRange"), "max") instanceof Number max)) return false;
            maximum = Math.max(maximum, max.doubleValue());
        }
        if (!Double.isFinite(start) || !(growth == maximum && maximum > start)) return false;
        // MagicData exposes the current species' usable roster, including integrated passives.
        // Do not require missing or removed definitions, other saved species, or an unlearned lineage.
        String breathId = BREATH.get(origin(p));
        boolean hasBreath = false;
        for (var ability : abilities.values()) {
            if (!(ability instanceof BreathHost host)
                    || !(MxpReflect.call(ability, "level") instanceof Integer level)
                    || !(MxpReflect.call(ability, "getMaxLevel") instanceof Integer max)) return false;
            if (level < max) {
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Master " + host.location() + " first (" + level + "/" + max + ")."));
                return false;
            }
            if (host.location().getNamespace().equals("dragonsurvival") && host.location().getPath().equals(breathId)
                    && level > 0) hasBreath = true;
        }
        if (!hasBreath) return false;
        var species = lookup(p, "dragon_species", nativeId(target));
        if (species == null || !(MxpReflect.call(species.value(), "abilities") instanceof HolderSet<?> available)) return false;
        var additions = new ArrayList<Holder<?>>();
        boolean breath = false;
        for (var holder : available) {
            var key = holder.unwrapKey().orElse(null);
            if (key == null || !key.location().getNamespace().equals("dragonsurvival")) continue;
            var name = key.location().getPath();
            if (name.equals(BREATH.get(target))) breath = true;
            if (PASSIVES.get(target).contains(name) && !abilities.containsKey(key)) additions.add(holder);
        }
        if (!breath) return false;

        // Growth reset uses both setters. Leaving desired growth at adult would regrow immediately.
        MxpReflect.call(state, "setDesiredGrowth", p, start);
        MxpReflect.call(state, "setGrowth", p, start);
        if (!start.equals(MxpReflect.call(state, "getGrowth")) || !start.equals(MxpReflect.call(state, "getDesiredGrowth"))) {
            MxpReflect.call(state, "setDesiredGrowth", p, growth);
            MxpReflect.call(state, "setGrowth", p, growth);
            return false;
        }
        for (var holder : additions) {
            if (!Boolean.TRUE.equals(MxpReflect.call(magic, "addAbility", p, holder))) {
                for (var rollback : additions)
                    MxpReflect.call(magic, "removeAbility", p, rollback.unwrapKey().orElseThrow());
                MxpReflect.call(state, "setDesiredGrowth", p, growth);
                MxpReflect.call(state, "setGrowth", p, growth);
                MxpReflect.call(state, "refreshMagicData", p, true);
                return false;
            }
        }
        MxpReflect.call(state, "refreshMagicData", p, true);
        for (var added : additions)
            receipt.putBoolean("passive/" + added.unwrapKey().orElseThrow().location().getPath(), true);
        return true;
    }

    /** Native automatic disable preserves tiers, manual settings and the native player's own abilities.
     * A different native species may legitimately own the very same passive, so never suspend it there. */
    public static boolean suspended(ServerPlayer p, ResourceLocation id) {
        var tag = data(p);
        if (!id.getNamespace().equals("dragonsurvival") || !tag.contains("origin")
                || !tag.getBoolean("passive/" + id.getPath())) return false;
        return tag.getString("origin").equals(origin(p)) && integrated(p).isEmpty();
    }

    /** A native restore can rebuild the body's magic map. Reinstall only receipt-owned additions at
     * their provider-defined starting levels, leaving any retained native levels and settings intact. */
    static void restore(ServerPlayer p) {
        var tag = data(p);
        if (!tag.contains("origin") || !supported()) return;
        var magic = magic(p);
        if (!(MxpReflect.call(magic, "getAbilities") instanceof Map<?, ?> abilities) || abilities.isEmpty()) return;
        boolean changed = false;
        for (String name : integrated(p)) {
            if (name.equals(tag.getString("origin"))) continue;
            var species = lookup(p, "dragon_species", nativeId(name));
            if (species == null || !(MxpReflect.call(species.value(), "abilities") instanceof HolderSet<?> set)) continue;
            for (var ability : set) {
                var key = ability.unwrapKey().orElse(null);
                if (key != null && !abilities.containsKey(key) && key.location().getNamespace().equals("dragonsurvival")
                        && PASSIVES.get(name).contains(key.location().getPath()) && tag.getBoolean("passive/" + key.location().getPath()))
                    changed |= Boolean.TRUE.equals(MxpReflect.call(magic, "addAbility", p, ability));
            }
        }
        if (changed) {
            var state = MxpReflect.staticCall(DS + "common.capability.DragonStateProvider", "getData", p);
            MxpReflect.call(state, "refreshMagicData", p, true);
        }
    }

    /** Do not use a mere damage-type match or a tick-wide casting flag as proof of a breath hit. */
    public static void actions(ServerPlayer p, Object instance, Object nativeAbility, int tick, Consumer<Object> apply) {
        var ability = selected(p, instance, nativeAbility);
        if (data(p).contains("origin") && instance instanceof BreathHost host
                && host.location().getNamespace().equals("dragonsurvival") && BREATH.containsValue(host.location().getPath())) {
            String name = ability == nativeAbility ? origin(p) : data(p).getString("breath");
            CAST.run(new Cast(p, name, p.level().getGameTime() - tick), () -> apply.accept(ability));
        } else apply.accept(ability);
    }

    static long currentCast(ServerPlayer p, String lineage) {
        var cast = CAST.current();
        return cast != null && cast.player() == p && cast.lineage().equals(lineage) ? cast.start() : Long.MIN_VALUE;
    }

    /** Native ability definitions own their own conditional restrictions and action lists. */
    public static Object selected(ServerPlayer player, Object instance, Object original) {
        if (!(instance instanceof BreathHost host) || !host.location().getNamespace().equals("dragonsurvival")
                || !BREATH.containsValue(host.location().getPath()) || !data(player).contains("breath") || !supported())
            return original;
        String chosen = data(player).getString("breath");
        if (!integrated(player).contains(chosen)) return original;
        var alternate = lookup(player, "dragon_ability", "dragonsurvival:" + BREATH.get(chosen));
        return alternate == null ? original : alternate.value();
    }

    /** Cancel only a native draconic penalty that is absent from another learned species. */
    public static boolean suppress(ServerPlayer p, Holder<?> penalty) {
        if (!data(p).contains("origin") || !supported()) return false;
        Set<String> learned = integrated(p);
        if (learned.isEmpty()) return false;
        if (learned.size() == 3) return true;
        for (String name : learned) {
            var species = lookup(p, "dragon_species", nativeId(name));
            if (species != null && MxpReflect.call(species.value(), "penalties") instanceof HolderSet<?> penalties
                    && penalties.stream().noneMatch(held -> held.unwrapKey().equals(penalty.unwrapKey()))) return true;
        }
        return false;
    }

    static long breathUse(ServerPlayer p) {
        var casting = MxpReflect.call(magic(p), "getCurrentlyCasting");
        if (casting != null && MxpReflect.call(casting, "location") instanceof ResourceLocation key
                && key.getNamespace().equals("dragonsurvival") && BREATH.containsValue(key.getPath())
                && MxpReflect.call(casting, "getCurrentTick") instanceof Integer tick && tick > 0)
            return p.level().getGameTime() - tick;
        return Long.MIN_VALUE;
    }
}
