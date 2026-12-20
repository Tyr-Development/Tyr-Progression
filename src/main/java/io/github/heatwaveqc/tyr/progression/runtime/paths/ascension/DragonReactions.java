package io.github.heatwaveqc.tyr.progression.runtime.paths.ascension;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.ascension.AscensionPaths.*;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.runtime.AreaGuards;
import io.github.heatwaveqc.tyr.progression.runtime.EffectRuntime;
import io.github.heatwaveqc.tyr.progression.runtime.MiningPrediction;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.runtime.paths.martial.MartialPaths;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Server-owned Dragon reactions. Only verified native damage advances a target's state. */
final class DragonReactions {
    private DragonReactions() {}
    private static final Map<ServerPlayer, State> CASTERS = new WeakHashMap<>();
    private static final Map<LivingEntity, Map<UUID, Long>> CHOIR = new WeakHashMap<>();
    private static final ResourceLocation SCALES = ResourceLocation.parse(PATH + "/shield");
    private static final ResourceLocation CURRENT = ResourceLocation.parse(PATH + "/boiling_current");
    private static final ResourceLocation MANGROVE = ResourceLocation.parse(PATH + "/mangrove");

    /** Temporary state deliberately has no strong reference to an entity, world or server. */
    private static final class State {
        final Map<UUID, BreathMemory> hits = new HashMap<>();
        final Map<UUID, Long> snares = new HashMap<>();
        long lastPulse = Long.MIN_VALUE;
        long shieldUntil;
        Patch patch;
    }

    /** One ember patch in the caster's current dimension, with five one-second pulses. */
    private record Patch(ResourceLocation world, Vec3 center, long until) {
        boolean contains(ServerPlayer p) {
            return world.equals(p.level().dimension().location()) && center.distanceToSqr(p.position()) <= 9;
        }
    }

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOW, DragonReactions::before);
        bus.addListener(DragonReactions::after);
        bus.addListener(EventPriority.LOW, DragonReactions::mine);
        bus.addListener(DragonReactions::tick);
        bus.addListener(DragonReactions::pet);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) clear(p);
        });
    }

    private static int rank(ServerPlayer p, String key) {
        return PathPowers.rank(p, "dragon/" + key);
    }

    private static boolean ally(ServerPlayer p, LivingEntity entity) {
        return p == entity || p.isAlliedTo(entity) || entity.isAlliedTo(p)
            || entity instanceof Mob mob && MartialPaths.owner(mob) == p;
    }

    private static boolean hostile(ServerPlayer p, LivingEntity target) {
        return target instanceof Enemy && !ally(p, target) && !MartialPaths.alliedKill(p, target)
            && (!(target instanceof Mob mob) || MartialPaths.owner(mob) == null);
    }

    private static List<LivingEntity> nearby(ServerPlayer p, Vec3 center, int radius) {
        var entities = p.level().getEntitiesOfClass(LivingEntity.class,
            new AABB(center, center).inflate(radius), e -> e.isAlive() && !e.isSpectator()
                && e.position().distanceToSqr(center) <= radius * radius && AreaGuards.areaAllowed(p, e));
        entities.sort(Comparator.comparingDouble(e -> e.position().distanceToSqr(center)));
        return entities;
    }

    private static String element(DamageSource source) {
        var id = source.typeHolder().unwrapKey().orElse(null);
        if (id == null || !id.location().getNamespace().equals("dragonsurvival")) return "";
        return switch (id.location().getPath()) {
            case "fire_breath" -> "cave";
            case "lightning_breath" -> "sea";
            case "forest_breath" -> "forest";
            default -> "";
        };
    }

    private static BreathMemory.Hit preview(ServerPlayer p, LivingEntity target, DamageSource source) {
        var element = element(source);
        if (element.isEmpty() || !integrated(p).contains(element) || ally(p, target)) return null;
        long use = DragonProvider.currentCast(p, element);
        if (use == Long.MIN_VALUE) return null;
        var state = CASTERS.computeIfAbsent(p, ignored -> new State());
        return state.hits.getOrDefault(target.getUUID(), BreathMemory.EMPTY).hit(element,
            p.level().getGameTime(), use, rank(p, "long_memory"), rank(p, "threefold_breath") > 0);
    }

    private static void before(LivingDamageEvent.Pre e) {
        if (!(e.getNewDamage() > 0) || e.getEntity().level().isClientSide) return;
        var source = e.getSource();
        var target = e.getEntity();
        long now = target.level().getGameTime();
        float damage = e.getNewDamage();
        if (source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker) {
            var choir = CHOIR.get(attacker);
            if (choir != null) {
                int strongest = 0;
                choir.values().removeIf(end -> now >= end);
                if (choir.isEmpty()) CHOIR.remove(attacker);
                for (var id : choir.keySet()) {
                    var singer = target.getServer().getPlayerList().getPlayer(id);
                    if (singer != null && singer.isAlive() && singer.level() == target.level() && ally(singer, attacker))
                        strongest = Math.max(strongest, rank(singer, "ancient_choir"));
                }
                damage *= 1 + .2f * strongest;
            }
            if (attacker instanceof Mob mob) {
                var owner = MartialPaths.owner(mob);
                var state = owner == null ? null : CASTERS.get(owner);
                if (state != null && state.snares.getOrDefault(target.getUUID(), 0L) > now
                        && target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN))
                    damage *= 1 + .4f * rank(owner, "riptide_hunt");
            }
        }
        if (target instanceof ServerPlayer p) {
            var state = CASTERS.get(p);
            if (state != null && state.patch != null && state.patch.contains(p)
                    && EffectRuntime.sourceMatches("#tyr_progression:dragon_physical", source))
                damage *= 1 - .08f * rank(p, "charcoal_bark");
        }
        // Add to the verified native damage transaction, avoiding a second hit against fresh invulnerability.
        if (source.getEntity() instanceof ServerPlayer p) {
            var hit = preview(p, target, source);
            if (hit != null) {
                if (hit.pair().equals("cave_sea")) damage += 4 * rank(p, "steam_shock");
                if (hit.sequence()) damage += 8 * rank(p, "threefold_breath");
            }
        }
        if (damage != e.getNewDamage()) e.setNewDamage(damage);
    }

    private static void after(LivingDamageEvent.Post e) {
        if (!(e.getNewDamage() > 0) || !(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        var target = e.getEntity();
        var hit = preview(p, target, e.getSource());
        if (hit == null) return;
        long now = p.level().getGameTime();
        var state = CASTERS.get(p);
        state.hits.put(target.getUUID(), hit.next());
        if (!hit.pair().isEmpty() && hostile(p, target))
            PathPowers.reward(p, PATH + "/first_pairing", hit.pair(), 1);
        switch (hit.pair()) {
            case "cave_sea" -> {
                int shock = rank(p, "steam_shock");
                if (shock <= 0) break;
                shield(p, state, 4 * rank(p, "quenched_scales"), now);
                int limit = rank(p, "pressure_front");
                if (limit > 0) nearby(p, target.position(), 5).stream()
                    .filter(t -> t != target && hostile(p, t)).limit(limit)
                    .forEach(t -> t.hurt(p.damageSources().indirectMagic(p, p), 2 * shock));
            }
            case "cave_forest" -> {
                if (rank(p, "fireweed") > 0)
                    state.patch = new Patch(p.level().dimension().location(), target.position(), now + 100);
            }
            case "sea_forest" -> monsoon(p, state, target, now, hit.next().lastUse());
        }
        if (hit.sequence()) {
            shield(p, state, 6 * rank(p, "crown_of_scales"), now);
            if (rank(p, "ancient_choir") > 0) {
                for (var t : nearby(p, p.position(), 12))
                    if (t != p && ally(p, t)) CHOIR.computeIfAbsent(t, k -> new HashMap<>()).put(p.getUUID(), now + 120);
            }
            int heal = rank(p, "worldheart");
            if (heal > 0 && now >= data(p).getLong("worldheart") && p.getHealth() < p.getMaxHealth()) {
                p.heal(.02f * heal * p.getMaxHealth());
                data(p).putLong("worldheart", now + 400);
            }
        }
    }

    private static void monsoon(ServerPlayer p, State state, LivingEntity primary, long now, long use) {
        int duration = 20 * rank(p, "monsoon");
        if (duration <= 0 || !hostile(p, primary)) return;
        int extra = rank(p, "reed_bed");
        var targets = new ArrayList<LivingEntity>();
        targets.add(primary);
        if (extra > 0) nearby(p, primary.position(), 5).stream()
            .filter(t -> t != primary && hostile(p, t)).limit(extra).forEach(targets::add);
        boolean applied = false;
        for (var target : targets) {
            if (target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, 1), p)) {
                state.snares.put(target.getUUID(), now + duration);
                applied = true;
            }
        }
        int heal = 2 * rank(p, "rain_garden");
        if (applied && heal > 0 && state.lastPulse != use) {
            state.lastPulse = use;
            for (var t : nearby(p, p.position(), 8))
                if (t instanceof Mob mob && MartialPaths.owner(mob) == p) mob.heal(heal);
        }
    }

    private static void patch(ServerPlayer p, State state, long now) {
        Patch patch = state.patch;
        if (patch == null) return;
        int damage = rank(p, "fireweed");
        var level = p.serverLevel();
        if (damage <= 0 || !level.dimension().location().equals(patch.world()) || now > patch.until()) {
            state.patch = null;
            return;
        }
        var center = patch.center();
        if ((patch.until() - now) % 5 == 0)
            level.sendParticles(ParticleTypes.FLAME, center.x, center.y + .15, center.z, 12, 1.3, .1, 1.3, .01);
        if ((patch.until() - now) % 20 == 0 && now > patch.until() - 100) {
            int heal = rank(p, "new_growth");
            for (var t : nearby(p, center, 3)) {
                if (hostile(p, t)) t.hurt(p.damageSources().indirectMagic(p, p), damage);
                else if (heal > 0 && ally(p, t)) t.heal(heal);
            }
        }
        if (now == patch.until()) {
            state.patch = null;
            grow(p, level, BlockPos.containing(center), rank(p, "ash_garden"));
        }
    }

    private static void grow(ServerPlayer p, ServerLevel level, BlockPos center, int limit) {
        if (limit <= 0) return;
        for (var pos : BlockPos.withinManhattan(center, 3, 1, 3)) {
            if (center.distSqr(pos) > 9 || !level.hasChunkAt(pos) || !level.mayInteract(p, pos)) continue;
            var block = level.getBlockState(pos);
            if (block.getBlock() instanceof CropBlock crop && !crop.isMaxAge(block)) {
                block.randomTick(level, pos, level.random);
                if (--limit == 0) return;
            }
        }
    }

    private static void shield(ServerPlayer p, State state, int hp, long now) {
        if (hp <= 0) return;
        var attr = p.getAttribute(Attributes.MAX_ABSORPTION);
        if (attr == null) return;
        var old = attr.getModifier(SCALES);
        if (old != null && old.amount() > hp && state.shieldUntil > now) return;
        modifier(p, Attributes.MAX_ABSORPTION, SCALES, hp);
        p.setAbsorptionAmount(Math.max(hp, p.getAbsorptionAmount()));
        state.shieldUntil = now + 200;
    }

    private static void modifier(LivingEntity e, Holder<Attribute> key, ResourceLocation id, double value) {
        var attr = e.getAttribute(key);
        if (attr == null) return;
        var previous = attr.getModifier(id);
        if (previous != null && previous.amount() == value) return;
        if (previous != null) attr.removeModifier(id);
        if (value > 0) attr.addTransientModifier(new AttributeModifier(id, value, id.equals(SCALES)
            ? AttributeModifier.Operation.ADD_VALUE : AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        if (id.equals(SCALES) && value == 0) e.setAbsorptionAmount(Math.min(e.getAbsorptionAmount(), (float)attr.getValue()));
    }

    private static void mine(PlayerEvent.BreakSpeed e) {
        if (e.getEntity() instanceof ServerPlayer p && !integrated(p).isEmpty())
            MiningPrediction.clawSpeed(e, rank(p, "black_sand"), rank(p, "root_splitter"));
    }

    private static void pet(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Mob mob) || mob.level().isClientSide || mob.tickCount % 10 != 0) return;
        var attr = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr == null || !mob.isInWaterOrRain() && !attr.hasModifier(MANGROVE)) return;
        var p = mob.isInWaterOrRain() ? MartialPaths.owner(mob) : null;
        modifier(mob, Attributes.MOVEMENT_SPEED, MANGROVE, p == null ? 0 : .3 * rank(p, "mangrove"));
    }

    private static void clear(ServerPlayer p) {
        if (CASTERS.remove(p) == null) return;
        modifier(p, Attributes.MAX_ABSORPTION, SCALES, 0);
        modifier(p, NeoForgeMod.SWIM_SPEED, CURRENT, 0);
    }

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (!p.isAlive() || p.isSpectator() || integrated(p).isEmpty()) {
            clear(p);
            return;
        }
        long now = p.level().getGameTime();
        if (!CASTERS.containsKey(p)) DragonProvider.restore(p);
        var state = CASTERS.computeIfAbsent(p, ignored -> new State());
        if (state.shieldUntil <= now) modifier(p, Attributes.MAX_ABSORPTION, SCALES, 0);
        int speed = p.isUnderWater() || p.isInLava() ? rank(p, "boiling_current") : 0;
        modifier(p, NeoForgeMod.SWIM_SPEED, CURRENT,
            speed > 0 && DragonProvider.breathUse(p) != Long.MIN_VALUE ? .3 * speed : 0);
        patch(p, state, now);
        if (p.tickCount % 20 != 0) return;
        state.hits.values().removeIf(hit -> hit.expired(now));
        state.snares.values().removeIf(end -> now >= end);
        var track = ProgressionApi.track(p, PATH);
        for (String pair : PAIRS) {
            if (!data(p).getBoolean("mastery_" + pair) && pairMastered(track, pair) && pairOpen(p, pair)
                    && PathPowers.reward(p, PATH + "/pair_mastery", pair, 1))
                data(p).putBoolean("mastery_" + pair, true);
        }
    }
}
