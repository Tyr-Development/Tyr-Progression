package io.github.heatwaveqc.tyr.progression.runtime.paths.aberration;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.aberration.AberrationPaths.*;
import static io.github.heatwaveqc.tyr.progression.runtime.paths.aberration.Anatomy.*;
import static net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.*;

import io.github.heatwaveqc.tyr.progression.runtime.Selectors;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Trunk passives and chosen anatomy. A selected, untrained organ already has its baseline. */
final class SpawnPowers {
    private SpawnPowers() {}
    private static final String TRACK = SPAWN + "/projected";

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(SpawnPowers::tick);
        bus.addListener(SpawnPowers::pre);
        bus.addListener(SpawnPowers::post);
        bus.addListener(SpawnPowers::visibility);
        bus.addListener(SpawnPowers::jump);
    }

    static void shed(ServerPlayer p, String old) {
        state(p).remove(old + "/until");
        if (old.equals("gel_bladder")) modifier(p, Attributes.MAX_ABSORPTION, "spawn_brace", 0, ADD_VALUE);
    }

    private static void visibility(LivingEvent.LivingVisibilityEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getLookingEntity() instanceof Mob m
            && active(p, SPAWN) && has(p, "ink_sac") && state(p).getLong("ink_sac/until") > now(p)
            && !Selectors.entity("#tyr_progression:bosses", m)) e.modifyVisibility(.7);
    }

    private static void jump(LivingEvent.LivingJumpEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !active(p, SPAWN)) return;
        int n = trained(p, "spinal_spring");
        var v = p.getDeltaMovement();
        if (n > 0) move(p, new Vec3(v.x, Math.sqrt(v.y * v.y + p.getGravity() * n), v.z));
    }

    private static void pre(LivingDamageEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !active(p, SPAWN)) return;
        if (e.getSource().is(DamageTypes.MAGIC)) e.setNewDamage(e.getNewDamage() * (1 - .08f * trained(p, "nerve_sheath")));
        if (physical(e.getSource()) && p.getHealth() < .25 * p.getMaxHealth())
            e.setNewDamage(e.getNewDamage() * (1 - .08f * trained(p, "redundant_hearts")));
    }

    private static void post(LivingDamageEvent.Post e) {
        if (e.getNewDamage() <= 0) return;
        if (e.getSource().getEntity() instanceof ServerPlayer attacker && active(attacker, SPAWN))
            state(attacker).putLong("combat", now(attacker) + 120);
        if (!(e.getEntity() instanceof ServerPlayer p) || !active(p, SPAWN)) return;
        state(p).putLong("combat", now(p) + 120);
        state(p).putLong("repair", now(p) + 120);
        if (e.getSource().is(DamageTypeTags.IS_PROJECTILE) && has(p, "ink_sac") && ready(p, "ink_sac", 600))
            state(p).putLong("ink_sac/until", now(p) + 40 + 20L * trained(p, "ink_sac"));
        if (has(p, "chitin_quills") && !e.getSource().is(DamageTypes.THORNS)
            && e.getSource().getDirectEntity() instanceof LivingEntity attacker
            && attacker == e.getSource().getEntity() && attacker != p && !attacker.isAlliedTo(p)
            && !e.getSource().is(DamageTypeTags.AVOIDS_GUARDIAN_THORNS)
            && attacker.getPersistentData().getLong(SPAWN + "/quills") <= now(p)) {
            attacker.getPersistentData().putLong(SPAWN + "/quills", now(p) + 20);
            attacker.hurt(p.damageSources().thorns(p), 1 + trained(p, "chitin_quills"));
        }
    }

    private static LivingEntity aimed(ServerPlayer p, int distance) {
        var start = p.getEyePosition();
        var delta = p.getLookAngle().scale(distance);
        var hit = ProjectileUtil.getEntityHitResult(p, start, start.add(delta),
            p.getBoundingBox().expandTowards(delta).inflate(1), target ->
                target instanceof LivingEntity mob && hostile(p, mob), distance * distance);
        return hit != null && p.hasLineOfSight(hit.getEntity()) ? (LivingEntity) hit.getEntity() : null;
    }

    static int use(ServerPlayer p, String id) {
        if (!active(p, SPAWN) || !has(p, id)) return fail(p, "Choose this organ before using it.");
        int rank = trained(p, id);
        var data = state(p);
        if (data.getLong(id) > now(p)) return fail(p, "That organ is recovering.");
        switch (id) {
            case "mantle", "jaw_hinge", "piston_limb" -> {
                var target = aimed(p, id.equals("mantle") ? 4 : 3);
                if (target == null) return fail(p, "Aim at a nearby hostile.");
                if (id.equals("jaw_hinge")) {
                    if (data.getDouble("bite") < 5) return fail(p, "Swim five blocks to ready a bite.");
                    data.remove("bite");
                }
                if (id.equals("mantle")) {
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
                    if (rank > 0) target.hurt(p.damageSources().playerAttack(p), rank);
                } else target.hurt(p.damageSources().playerAttack(p), 4 + 2 * rank);
                ready(p, id, id.equals("mantle") ? 240 : id.equals("jaw_hinge") ? 100 : 160);
            }
            case "resonant_ganglion" -> {
                for (var mob : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(5), m -> hostile(p, m))) {
                    if (mob.distanceToSqr(p) <= 25 && p.hasLineOfSight(mob) && !Selectors.entity("#tyr_progression:bosses", mob)
                        && mob.position().subtract(p.position()).normalize().dot(p.getLookAngle()) >= .7)
                        mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40 + 20 * rank));
                }
                ready(p, id, 300);
            }
            case "jet_sacs" -> {
                if (!p.isUnderWater() || p.isPassenger()) return fail(p, "Submerge to jet forward.");
                var step = p.getLookAngle().scale(.25);
                var target = p.position();
                for (int i = 0; i < 4 * (4 + rank); i++) {
                    var next = target.add(step);
                    var box = p.getBoundingBox().move(next.subtract(p.position()));
                    if (!p.level().noCollision(p, box) || !p.level().getWorldBorder().isWithinBounds(box)
                        || !p.level().isWaterAt(net.minecraft.core.BlockPos.containing(next))) break;
                    target = next;
                }
                if (target.equals(p.position())) return fail(p, "Jet path blocked.");
                p.connection.teleport(target.x, target.y, target.z, p.getYRot(), p.getXRot());
                ready(p, id, 120);
            }
            case "gel_bladder" -> {
                int amount = 4 + 2 * rank;
                modifier(p, Attributes.MAX_ABSORPTION, "spawn_brace", amount, ADD_VALUE);
                p.setAbsorptionAmount(p.getAbsorptionAmount() + amount);
                data.putLong(id + "/until", now(p) + 60);
                ready(p, id, 400);
            }
            case "sail_wings" -> {
                if (p.onGround() || p.isPassenger() || p.isInWater()) return fail(p, "Deploy your sail in midair.");
                data.putBoolean(id + "/until", !data.getBoolean(id + "/until"));
            }
            case "spore_gland" -> {
                Vec3 origin = p.getEyePosition().add(p.getLookAngle());
                data.putDouble("sx", origin.x);
                data.putDouble("sy", origin.y);
                data.putDouble("sz", origin.z);
                data.putString("cloud_world", p.level().dimension().location().toString());
                data.putLong(id + "/until", now(p) + 100);
                ready(p, id, 400);
            }
            default -> { return 0; }
        }
        return 1;
    }

    private static void cloud(ServerPlayer p) {
        var data = state(p);
        long remaining = data.getLong("spore_gland/until") - now(p);
        if (remaining < 0 || remaining % 5 != 0 || !p.level().dimension().location().toString().equals(data.getString("cloud_world"))) return;
        var origin = new Vec3(data.getDouble("sx"), data.getDouble("sy"), data.getDouble("sz"));
        p.serverLevel().sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, origin.x, origin.y, origin.z, 22, 1.2, 1.2, 1.2, .01);
        if (remaining % 20 != 0 || remaining == 100) return;
        for (var mob : p.level().getEntitiesOfClass(Mob.class, net.minecraft.world.phys.AABB.ofSize(origin, 6,6,6),
            m -> hostile(p, m) && m.getBoundingBox().getCenter().distanceToSqr(origin) <= 9))
            mob.hurt(p.damageSources().indirectMagic(p, p), 1 + .5f * trained(p, "spore_gland"));
    }

    private static void senses(ServerPlayer p) {
        if (has(p, "pressure_ear")) {
            int range = 6 + 2 * trained(p, "pressure_ear");
            var nearest = p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(range),
                m -> hostile(p, m) && m.isInWater() && (m instanceof Guardian || m instanceof Drowned
                    || m.getType().is(net.minecraft.tags.EntityTypeTags.AQUATIC)) && m.distanceToSqr(p) <= range * range
                    && m.getDeltaMovement().lengthSqr() > .001).stream()
                .min(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(p)));
            nearest.ifPresent(m -> {
                var dir = Direction.getNearest(m.getX()-p.getX(), m.getY()-p.getY(), m.getZ()-p.getZ());
                p.displayClientMessage(net.minecraft.network.chat.Component.literal("Movement " + dir.getName()), true);
            });
        }
        if (has(p, "spore_eyes") && (p.isInWater() || p.hasEffect(MobEffects.DARKNESS) || p.hasEffect(MobEffects.BLINDNESS)
            || p.level().getMaxLocalRawBrightness(p.blockPosition()) <= 7)) {
            int range = 4 + 2 * trained(p, "spore_eyes");
            for (var target : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range),
                m -> m != p && m.isAlive() && !m.isInvisibleTo(p) && m.distanceToSqr(p) <= range * range && p.hasLineOfSight(m)))
                mark(p, target);
        }
    }

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        boolean live = active(p, SPAWN);
        if (!live && !p.getPersistentData().contains(TRACK)) return;
        if (live) p.getPersistentData().putBoolean(TRACK, true);
        else p.getPersistentData().remove(TRACK);
        var data = state(p);
        if (!live || data.getLong("gel_bladder/until") <= now(p))
            modifier(p, Attributes.MAX_ABSORPTION, "spawn_brace", 0, ADD_VALUE);
        modifier(p, Attributes.BLOCK_INTERACTION_RANGE, "spawn_reach", live && p.getMainHandItem().isEmpty() && has(p,"tendrils")
            ? .5 + .25 * trained(p, "tendrils") : 0, ADD_VALUE);
        if (live && has(p, "sole_pads")) climb(p, .2 * trained(p, "sole_pads"));
        if (live && data.getBoolean("sail_wings/until")) {
            if (p.onGround() || p.isInWater() || p.isPassenger() || p.isFallFlying()) data.remove("sail_wings/until");
            else if (p.getKnownMovement().y < 0) {
                Vec3 heading = p.getLookAngle().multiply(1,0,1).normalize().scale(.3 * (1 + .2 * trained(p, "sail_wings")));
                p.resetFallDistance();
                move(p, new Vec3(heading.x, Math.max(-.14, p.getKnownMovement().y), heading.z));
            }
        }
        if (live && has(p, "spore_gland")) cloud(p);
        if (live && p.tickCount % 5 != 0) return;
        double speed = live && p.isSprinting() ? .2 * trained(p, "long_stride") : 0;
        if (live && p.isVisuallyCrawling() && has(p, "elastic_neck")) speed += .2 * trained(p, "elastic_neck");
        modifier(p, Attributes.MOVEMENT_SPEED, "spawn_speed", speed, ADD_MULTIPLIED_BASE);
        boolean gills = live && has(p, "gill_fans");
        modifier(p, NeoForgeMod.SWIM_SPEED, "spawn_swim", gills && p.isInWater() ? .2 * trained(p, "gill_fans") : 0, ADD_MULTIPLIED_BASE);
        if (gills && p.isUnderWater()) p.setAirSupply(p.getMaxAirSupply());
        if (!live) return;
        if (p.tickCount % 10 == 0) senses(p);
        if (p.tickCount % 20 == 0 && data.getLong("repair") <= now(p)) {
            int repair = trained(p, "repair_tissue");
            if (repair > 0) p.heal(.4f * repair);
        }
    }
}
