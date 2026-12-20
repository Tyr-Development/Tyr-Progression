package io.github.heatwaveqc.tyr.progression.runtime.paths.aberration;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.aberration.AberrationPaths.*;
import static io.github.heatwaveqc.tyr.progression.runtime.paths.aberration.SlimePowers.rank;
import static net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.*;

import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.runtime.paths.martial.MartialPaths;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Server movement, landing reactions and combat effects of the three slime expressions. */
final class SlimeMovement {
    private SlimeMovement() {}
    private static final String TRACK = SLIME + "/projected";

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(SlimeMovement::fall);
        bus.addListener(SlimeMovement::tick);
        bus.addListener(SlimeMovement::combat);
        bus.addListener((net.neoforged.neoforge.event.entity.player.AttackEntityEvent e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            var reach = p.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
            var extra = reach == null ? null : reach.getModifier(net.minecraft.resources.ResourceLocation.parse("tyr_progression:pseudopod"));
            if (extra != null && !p.canInteractWithEntity(e.getTarget(), -extra.amount())) e.setCanceled(true);
        });
        bus.addListener((LivingIncomingDamageEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && e.getSource().getDirectEntity() instanceof Slime s
                && s.getType() == EntityType.SLIME && active(p, SLIME)
                && (!s.getPersistentData().hasUUID("tyr_progression:provoked")
                    || !p.getUUID().equals(s.getPersistentData().getUUID("tyr_progression:provoked")))) e.setCanceled(true);
        });
    }

    static boolean vegetation(LivingEntity e) {
        var floor = e.level().getBlockState(e.getOnPos());
        return floor.is(Blocks.GRASS_BLOCK) || floor.is(Blocks.MOSS_BLOCK);
    }

    private static void combat(LivingDamageEvent.Pre e) {
        var source = e.getSource();
        float damage = e.getNewDamage();
        if (e.getEntity() instanceof Slime s && isFragment(s) && s.getServer() != null) {
            var p = s.getServer().getPlayerList().getPlayer(splitOwner(s));
            if (p != null && active(p, SLIME)) damage *= 1 - .08f * rank(p, "thick_skins");
        }
        if (e.getEntity() instanceof ServerPlayer p && active(p, SLIME)) {
            if (source.is(DamageTypeTags.IS_PROJECTILE)) damage *= 1 - .10f * rank(p, "elastic_hide");
            if (source.getDirectEntity() instanceof LivingEntity && vegetation(p)) damage *= 1 - .08f * rank(p, "vine_gel");
            if (state(p).getLong("clot") > now(p) && physical(source)) damage *= 1 - .08f * rank(p, "clot");
        }
        if (source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() instanceof ServerPlayer p
            && active(p, SLIME) && hostile(p, e.getEntity())) {
            if (state(p).getLong("rebound") > now(p)) damage *= 1 + .4f * rank(p, "slingshot");
            int fire = rank(p, "cinder_strike");
            if (fire > 0 && damage > 0) e.getEntity().igniteForSeconds(2 * fire);
        }
        if (damage != e.getNewDamage()) e.setNewDamage(damage);
    }

    private static void fall(LivingFallEvent e) {
        if (e.getEntity().level().isClientSide || e.getDistance() <= 0) return;
        if (!(e.getEntity() instanceof ServerPlayer p) || !active(p, SLIME)) {
            var ally = e.getEntity();
            int best = 0;
            for (var owner : ally.level().getEntitiesOfClass(ServerPlayer.class, ally.getBoundingBox().inflate(4))) {
                if (owner.distanceToSqr(ally) <= 16 && active(owner, SLIME)
                    && (owner.isAlliedTo(ally) || ally instanceof Mob m && MartialPaths.owner(m) == owner))
                    best = Math.max(best, rank(owner, "living_cushion"));
            }
            if (best > 0) e.setDamageMultiplier(e.getDamageMultiplier() * (1 - .15f * best));
            return;
        }
        e.setDamageMultiplier(0);
        int seed = rank(p, "seed_carrier");
        if (seed > 0 && e.getDistance() >= 5 && ready(p, "seed", 200)) {
            for (var pos : BlockPos.betweenClosed(p.blockPosition().offset(-2,-1,-2), p.blockPosition().offset(2,1,2))) {
                var crop = p.level().getBlockState(pos);
                if (crop.getBlock() instanceof CropBlock plant && !plant.isMaxAge(crop) && p.mayInteract(p.level(), pos)) {
                    crop.randomTick(p.serverLevel(), pos, p.getRandom());
                    if (--seed == 0) break;
                }
            }
        }
        int trail = rank(p, "slime_trail");
        int eruption = state(p).getLong("lava_leap") > now(p) ? rank(p, "eruption") : 0;
        state(p).remove("lava_leap");
        if (eruption > 0 && !ready(p, "eruption", 100)) eruption = 0;
        if (trail > 0 || eruption > 0) {
            for (var foe : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(3), m -> hostile(p, m))) {
                if (foe.distanceToSqr(p) > 9) continue;
                if (eruption > 0) foe.hurt(p.damageSources().indirectMagic(p, p), eruption * 2);
                if (trail > 0 && foe.getTarget() == p && foe.getPersistentData().getLong(SLIME + "/trail") <= now(p)) {
                    foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, trail * 20));
                    foe.getPersistentData().putLong(SLIME + "/trail", now(p) + 200);
                }
            }
        }
        if (p.isShiftKeyDown()) return;
        var velocity = p.getKnownMovement();
        double boost = 1 + .3 * rank(p, "springboard");
        double height = Math.min(e.getDistance(), 64) + .2 * rank(p, "bounce");
        move(p, new Vec3(velocity.x * boost, Math.sqrt(2 * p.getGravity() * height), velocity.z * boost));
        state(p).putLong("rebound", now(p) + 40);
        state(p).putString("bounce_from", biome(p));
    }

    static String biome(ServerPlayer p) {
        return p.level().getBiome(p.blockPosition()).unwrapKey().map(k -> k.location().toString()).orElse("");
    }

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        boolean live = active(p, SLIME);
        if (!live && !p.getPersistentData().contains(TRACK)) return;
        var data = state(p);
        if (live) p.getPersistentData().putBoolean(TRACK, true);
        else p.getPersistentData().remove(TRACK);
        double scale = live && !SlimePowers.dragon(p) ? SlimeBody.scale(rank(p, "growth"), data.getInt("closed")) : 1;
        modifier(p, Attributes.SCALE, "gel_size", scale - 1, ADD_MULTIPLIED_TOTAL);
        modifier(p, Attributes.MAX_ABSORPTION, "slime_gel",
            live && data.getLong("gel_until") > now(p) ? 2 * rank(p, "protective_gel") : 0, ADD_VALUE);
        boolean magma = live && family(p).equals("magma");
        if (magma && p.tickCount % 20 == 0)
            p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 40, 0, false, false));
        if (magma && p.isInLava()) data.putLong("basalt", now(p) + 200);
        modifier(p, Attributes.ARMOR_TOUGHNESS, "basalt", magma && !p.isInLava() && data.getLong("basalt") > now(p)
            ? 2 * rank(p, "basalt_shell") : 0, ADD_VALUE);
        if (live && family(p).equals("green")) climb(p, .3 * rank(p, "sticky_feet"));
        if (magma && p.isInLava() && !p.isPassenger()) {
            // Native lava travel uses fixed .02 acceleration, independent of SWIM_SPEED.
            // Apply the extra acceleration along actual travel without multiplying old boosts.
            var v = p.getKnownMovement();
            int core = rank(p, "molten_core");
            double leap = 0;
            if (v.y > 0 && !p.isEyeInFluidType(net.neoforged.neoforge.common.NeoForgeMod.LAVA_TYPE.value())) {
                int spring = rank(p, "volcanic_spring");
                if (spring > 0 && ready(p, "lava_takeoff", 10)) {
                    data.putLong("lava_leap", now(p) + 100);
                    leap = Math.sqrt(2 * p.getGravity() * spring);
                }
            }
            if (leap > 0 || core > 0 && v.horizontalDistanceSqr() > .0001) {
                Vec3 extra = v.multiply(1, 0, 1).normalize().scale(.02 * .3 * core);
                move(p, new Vec3(v.x * .5 + extra.x, leap > 0 ? leap : v.y, v.z * .5 + extra.z));
            }
        }
        if (live && data.contains("bounce_from")) {
            if (p.onGround() && data.getLong("rebound") < now(p) + 39 || data.getLong("rebound") <= now(p)) data.remove("bounce_from");
            else if (!biome(p).equals(data.getString("bounce_from"))) {
                PathPowers.reward(p, SLIME + "/bounce_biome", biome(p), 1);
                data.remove("bounce_from");
            }
        }
        if (live && p.tickCount % 20 == 0 && p.getFoodData().getFoodLevel() > 0 && data.getLong("combat") <= now(p)) {
            int heal = rank(p, "cohesion");
            if (heal > 0) p.heal(heal);
        }
        if (live && p.tickCount % 5 != 0) return;
        double speed = live && p.isVisuallyCrawling() ? .3 * rank(p, "squeeze") : 0;
        if (live && family(p).equals("blood")) {
            int radius = 12 + 4 * rank(p, "hunting_scent");
            boolean pursuit = false;
            for (var mob : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(radius),
                m -> hostile(p, m) && m.getHealth() < m.getMaxHealth() / 2 && m.distanceToSqr(p) <= radius * radius)) {
                mark(p, mob);
                if (mob.distanceToSqr(p) <= 144 && mob.position().subtract(p.position()).dot(p.getKnownMovement()) > 0)
                    pursuit = true;
            }
            if (pursuit) speed += .2 * rank(p, "circulation");
        }
        modifier(p, Attributes.MOVEMENT_SPEED, "gel_speed", speed, ADD_MULTIPLIED_BASE);
        // Only project extended interaction range while aiming at edible prey.
        double extra = live ? .5 * rank(p, "pseudopod") : 0;
        boolean aiming = false;
        if (extra > 0) {
            var start = p.getEyePosition();
            var delta = p.getLookAngle().scale(3 + extra);
            var hit = ProjectileUtil.getEntityHitResult(p, start, start.add(delta),
                p.getBoundingBox().expandTowards(delta).inflate(1), entity -> entity instanceof Mob m &&
                    (p.getUUID().equals(splitOwner(m)) || !SlimePowers.prey(p, m).isEmpty()), delta.lengthSqr());
            aiming = hit != null && p.hasLineOfSight(hit.getEntity());
        }
        modifier(p, Attributes.ENTITY_INTERACTION_RANGE, "pseudopod", aiming ? extra : 0, ADD_VALUE);
    }
}
