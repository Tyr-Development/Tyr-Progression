package io.github.heatwaveqc.tyr.progression.runtime.paths.martial;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.martial.MartialPaths.*;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.runtime.AreaGuards;
import io.github.heatwaveqc.tyr.progression.runtime.OwnedMagicDamage;
import io.github.heatwaveqc.tyr.progression.runtime.Selectors;
import io.github.heatwaveqc.tyr.progression.runtime.forms.DietPermissions;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;

import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Oaths, sword duels, movement and counter windows. Providers own actual vow completions. */
public final class Ronin {
    private Ronin() {}
    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(Ronin::commands);
        VowProviders.register();
        bus.addListener(Ronin::drink);
        bus.addListener(Ronin::tick);
        bus.addListener(EventPriority.LOWEST, Ronin::block);
        bus.addListener(EventPriority.LOWEST, Ronin::attack);
        bus.addListener(EventPriority.LOWEST, Ronin::incoming);
        bus.addListener(Ronin::damage);
        bus.addListener(EventPriority.LOWEST, Ronin::death);
    }

    static int rank(ServerPlayer p, String key) {
        return PathPowers.rank(p, "ronin/" + key);
    }

    private static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ronin")
            .then(Commands.literal("draw").executes(c -> {
                var p = c.getSource().getPlayerOrException();
                if (!PathPowers.active(p, RONIN)) return 0;
                var s = state(p);
                s.putBoolean("sheathed", !s.getBoolean("sheathed"));
                p.displayClientMessage(Component.literal(s.getBoolean("sheathed") ? "Iaijutsu off" : "Iaijutsu on"), true);
                return 1;
            }))
            .then(Commands.literal("abandon").executes(c -> {
                abandon(c.getSource().getPlayerOrException());
                return 1;
            })));
    }

    static boolean trialGear(ServerPlayer p) {
        for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var stack = p.getItemBySlot(slot);
            if (!(stack.getItem() instanceof ArmorItem armor) || armor.getEquipmentSlot() != slot) return false;
            if (armor.getMaterial().equals(ArmorMaterials.CHAIN) || armor.getMaterial().equals(ArmorMaterials.LEATHER)
                || armor.getMaterial().equals(ArmorMaterials.GOLD) && !PathPowers.active(p, NS + "gilded")
                || challengeArmorDefense(p, stack) < ArmorMaterials.IRON.value().getDefense(armor.getType())) return false;
        }
        for (var stack : p.getHandSlots()) {
            if (!sword(stack) && (stack.is(ItemTags.AXES) || stack.is(ItemTags.WEAPON_ENCHANTABLE)
                || stack.getItem() instanceof ProjectileWeaponItem || stack.is(Items.TRIDENT)
                || stack.is(Items.MACE) || Selectors.item("#c:tools/melee_weapon", stack))) return false;
        }
        return true;
    }

    /** Bountiful abandonment, death or equipment violation cancels the current attempt. */
    public static void abandon(ServerPlayer p) {
        reset(p, "The attempt ended.");
    }

    private static void reset(ServerPlayer p, String reason) {
        var s = state(p);
        if (!s.getBoolean("attempt")) return;
        s.remove("attempt");
        s.remove("drank");
        s.remove("bounties");
        s.remove(RONIN);
        p.displayClientMessage(Component.literal("Rōnin trial reset. " + reason), false);
    }

    public static String preview(ServerPlayer player) {
        if (!VowProviders.supportsTrial()) return "Requires Bountiful 8.0.0-beta.2.";
        var s = player.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)
            .getCompound(NS + "martial");
        return trialStatus(s.getBoolean(RONIN), s.getBoolean("attempt"), s.getCompound("bounties").size(), s.getBoolean("drank"));
    }

    static String trialStatus(boolean complete, boolean started, int count, boolean drank) {
        if (complete) return "10/10. Resolve any Path conflict and revisit the board in trial gear.";
        if (!started) return "0/10. Visit a board in trial gear to start.";
        if (count == 0) return "0/10. Turn in your first bounty.";
        return count + "/10. " + (drank ? "Drink recorded. Turn in a different bounty." : "Drink before your next turn-in.");
    }

    /** Trusted provider callback. The identity must be the issued contract, not its template. */
    public static void redeemed(ServerPlayer p, UUID issuance, boolean unharmed) {
        if (!eligible(p) || issuance == null) return;
        if (PathPowers.active(p, RONIN)) {
            if (PathPowers.committed(p, RONIN + "/contract", issuance, 1 + .2 * rank(p, "oathkeeper")))
                vow(p, unharmed);
            return;
        }
        if (!trialGear(p)) { reset(p, "Check your armor and weapons."); return; }
        var s = state(p);
        if (!s.getBoolean("attempt")) return;
        var ids = s.getCompound("bounties");
        if (!MartialRules.advance(ids.size(), s.getBoolean("drank"), ids.contains(issuance.toString()))) return;
        ids.putBoolean(issuance.toString(), true);
        s.put("bounties", ids);
        s.remove("drank");
        if (ids.size() < 10) p.displayClientMessage(Component.literal("Rōnin " + trialStatus(false, true, ids.size(), false)), false);
        if (ids.size() == 10) {
            s.putBoolean(RONIN, true);
            s.remove("attempt");
            io.github.heatwaveqc.tyr.progression.runtime.Enrollment.completed(p,RONIN);
        }
    }

    /** FTB must supply its newly completed quest receipt for the actual participant. */
    public static void questCompleted(ServerPlayer p, UUID completion, boolean unharmed) {
        if (completion != null && eligible(p) && PathPowers.active(p, RONIN)
            && PathPowers.committed(p, RONIN + "/quest", completion, 1)) vow(p, unharmed);
    }

    private static void vow(ServerPlayer p, boolean unharmed) {
        if (unharmed && rank(p, "stillness") == 0) ProgressionApi.recordExternal(p, RONIN + "/stillness");
    }

    private static void drink(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !eligible(p) || !DietPermissions.alcohol(e.getItem())
            || ItemStack.matches(e.getItem(), e.getResultStack())) return;
        var s = state(p);
        if (s.getBoolean("attempt") && !s.getCompound("bounties").isEmpty() && trialGear(p) && !s.getBoolean("drank")) {
            s.putBoolean("drank", true);
            p.displayClientMessage(Component.literal("Rōnin trial drink recorded."), true);
        }
        int amount = 2 * rank(p, "roadside_inn");
        if (amount > 0 && now(p) >= s.getLong("inn")) {
            s.putLong("inn", now(p) + 1200);
            p.heal(amount);
        }
    }

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !eligible(p)) return;
        var s = state(p);
        if (!PathPowers.active(p, RONIN)) {
            if (s.getBoolean("attempt") && !trialGear(p)) reset(p, "Check your armor and weapons.");
            if (s.getBoolean("roninActive")) {
                s.remove("roninActive");
                s.remove("roninSince");
                modify(p, Attributes.MOVEMENT_SPEED, "road", 0, true);
                modify(p, Attributes.ATTACK_SPEED, "measure", 0, true);
            }
            return;
        }
        s.remove("attempt");
        if (!s.getBoolean("roninActive")) s.putLong("roninSince", now(p));
        s.putBoolean("roninActive", true);
        var floor = p.level().getBlockState(p.getOnPos());
        boolean road = p.isSprinting() && (floor.is(Blocks.DIRT_PATH) || Selectors.block("#tyr_progression:roads", floor));
        modify(p, Attributes.MOVEMENT_SPEED, "road", road ? .2 * rank(p, "road_dust") : 0, true);
        int cm = p.getStats().getValue(Stats.CUSTOM.get(Stats.SPRINT_ONE_CM));
        int distance = cm - s.getInt("sprintCm");
        if (s.contains("sprintCm") && distance > 0 && distance < 400) {
            var food = p.getFoodData();
            food.setExhaustion(Math.max(0, food.getExhaustionLevel() - distance * .0001f * rank(p, "light_pack")));
        }
        s.putInt("sprintCm", cm);
        double motion = Math.hypot(p.getX() - s.getDouble("roadX"), p.getZ() - s.getDouble("roadZ"));
        double vertical = Math.abs(p.getY() - s.getDouble("roadY"));
        s.putDouble("roadX", p.getX());
        s.putDouble("roadY", p.getY());
        s.putDouble("roadZ", p.getZ());
        int walking = motion > 0 && motion < 1 && p.onGround() && !p.isPassenger() && !p.isSprinting()
            && now(p) >= s.getLong("fighting") ? s.getInt("walking") + 1 : 0;
        s.putInt("walking", walking);
        if (walking >= 400 && walking % 200 == 0 && rank(p, "pilgrim") > 0) p.heal(rank(p, "pilgrim"));
        if (rank(p, "stillness") > 0) {
            int prior = s.getInt("still");
            int ticks = motion < .001 && vertical < .001 && !p.isPassenger() ? prior + 1 : 0;
            s.putInt("still", ticks);
            if (ticks == 60) p.displayClientMessage(Component.literal("Stillness ready"), true);
            int quiet = rank(p, "quiet_mind");
            if (ticks == 0 && prior >= 60 && quiet > 0 && now(p) >= s.getLong("quiet")) {
                s.putLong("quiet", now(p) + 600);
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, quiet - 1));
            }
        }
        if (p.tickCount % 10 != 0) return;
        int range = 5 + rank(p, "listen_for_steel");
        int count = 0;
        Mob closest = null;
        for (var mob : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(range))) {
            if (!mob.isAlive() || !hostile(p, mob)) continue;
            double dist = p.distanceToSqr(mob);
            if (dist <= 25) count++;
            if (dist <= range * range && p.hasLineOfSight(mob) && (closest == null || dist < p.distanceToSqr(closest))) closest = mob;
        }
        modify(p, Attributes.ATTACK_SPEED, "measure", count >= 2 && sword(p.getMainHandItem()) ? .2 * rank(p, "measure") : 0, true);
        if (closest != null) p.serverLevel().sendParticles(p, ParticleTypes.CRIT, false, closest.getX(), closest.getEyeY() + .4, closest.getZ(), 2, .05, 0, .05, 0);
    }

    private static void block(LivingShieldBlockEvent e) {
        if (e.isCanceled() || !e.getBlocked() || e.getBlockedDamage() <= 0 || !(e.getEntity() instanceof ServerPlayer p)
            || !PathPowers.active(p, RONIN) || !(e.getDamageSource().getEntity() instanceof LivingEntity foe) || !hostile(p, foe)) return;
        var s = state(p);
        int count = now(p) < s.getLong("fighting") ? s.getInt("blocks") + 1 : 1;
        s.putInt("blocks", count);
        s.putLong("fighting", now(p) + 200);
        if (count >= 3 && rank(p, "riposte") == 0) ProgressionApi.recordExternal(p, RONIN + "/riposte");
        if (rank(p, "riposte") > 0) {
            s.putLong("riposte", now(p) + 40);
            s.putUUID("counter", foe.getUUID());
        }
    }

    private static void attack(AttackEntityEvent e) {
        if (!e.isCanceled() && e.getEntity() instanceof ServerPlayer p && PathPowers.active(p, RONIN)) {
            state(p).putUUID("drawTarget", e.getTarget().getUUID());
            state(p).putLong("drawAttack", now(p));
        }
    }

    private static boolean draw(ServerPlayer p, LivingEntity target) {
        var s = state(p);
        if (s.getBoolean("sheathed") || s.getLong("draw") > now(p) || p.isPassenger()
            || !p.hasLineOfSight(target) || !p.canInteractWithEntity(target, 0) || !AreaGuards.areaAllowed(p, target)) return false;
        var offset = target.position().subtract(p.position()).multiply(1, 0, 1);
        if (offset.lengthSqr() < .001) return false;
        var move = offset.add(offset.normalize().scale((p.getBbWidth() + target.getBbWidth()) / 2 + .25));
        var dest = p.position().add(move);
        var box = p.getBoundingBox().move(move);
        var level = p.serverLevel();
        if (!level.getWorldBorder().isWithinBounds(box) || !level.noCollision(p, box)
            || level.noCollision(p, box.move(0, -.15, 0)) || level.containsAnyLiquid(box)
            || level.getBlockStates(box).anyMatch(b -> b.is(net.minecraft.tags.BlockTags.FIRE)
                || b.is(Blocks.CACTUS) || b.is(Blocks.POWDER_SNOW))) return false;
        // Sweep the player's own volume, including thin panes and diagonal corners.
        var center = p.getBoundingBox().getCenter();
        for (var shape : level.getBlockCollisions(p, p.getBoundingBox().expandTowards(move))) {
            for (var wall : shape.toAabbs()) {
                var expanded = wall.inflate(p.getBbWidth() * .5 - 1e-6, p.getBbHeight() * .5 - 1e-6, p.getBbWidth() * .5 - 1e-6);
                if (expanded.clip(center, center.add(move)).isPresent()) return false;
            }
        }
        var permission = NeoForge.EVENT_BUS.post(new EntityTeleportEvent(p, dest.x, dest.y, dest.z));
        if (permission.isCanceled() || !permission.getTarget().equals(dest)) return false;
        p.teleportTo(dest.x, dest.y, dest.z);
        if (p.position().distanceToSqr(dest) > .0001) return false;
        s.putLong("draw", now(p) + 240 - 20L * rank(p, "return_to_sheath"));
        int wind = rank(p, "passing_wind");
        if (wind > 0) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, wind * 20));
        return true;
    }

    private static void incoming(LivingIncomingDamageEvent e) {
        var target = e.getEntity();
        if (target.level().isClientSide || e.isCanceled() || e.getAmount() <= 0) return;
        var src = e.getSource();
        if (target instanceof ServerPlayer p && PathPowers.active(p, RONIN)) {
            if (src.is(DamageTypeTags.IS_PROJECTILE) && p.level().isRaining() && p.level().canSeeSky(p.blockPosition())
                && p.level().getBiome(p.blockPosition()).value().hasPrecipitation())
                e.setAmount(e.getAmount() * (1 - .08f * rank(p, "rain_cloak")));
            if (now(p) < state(p).getLong("riposte") && Selectors.damageSource("#tyr_progression:dragon_physical", src))
                e.setAmount(e.getAmount() * (1 - .08f * rank(p, "turn_the_edge")));
        }
        if (src.getEntity() instanceof LivingEntity foe && foe.getPersistentData().hasUUID("roninIntercede")) {
            var guard = target.getServer().getPlayerList().getPlayer(foe.getPersistentData().getUUID("roninIntercede"));
            if (guard != null && guard.level() == target.level() && target != guard && factionAlly(guard, target)
                && guard.distanceToSqr(target) <= 225 && now(guard) < foe.getPersistentData().getLong("roninUntil"))
                e.setAmount(e.getAmount() * (1 - .08f * rank(guard, "intercede")));
        }
        if (!(src.getEntity() instanceof ServerPlayer p) || !melee(p, src) || !PathPowers.active(p, RONIN)
            || !sword(p.getMainHandItem()) || !hostile(p, target)) return;
        var s = state(p);
        if (s.getLong("drawAttack") != now(p) || !s.hasUUID("drawTarget") || !s.getUUID("drawTarget").equals(target.getUUID())) return;
        s.remove("drawTarget");
        float bonus = 0;
        if (p.getAttackStrengthScale(.5f) >= 1) {
            if (p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(5),
                m -> m != target && m.isAlive() && p.distanceToSqr(m) <= 25 && hostile(p, m)).isEmpty())
                bonus += .2f * rank(p, "sword_school");
            if (draw(p, target)) {
                bonus += .5f + .2f * rank(p, "first_cut");
                float bypass = .08f * rank(p, "cut_the_string");
                e.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> reduction * (1 - bypass));
            }
        }
        if (now(p) < s.getLong("riposte") && s.hasUUID("counter") && s.getUUID("counter").equals(target.getUUID())) {
            bonus += .3f * rank(p, "answer");
            s.remove("counter");
        }
        if (now(p) < target.getPersistentData().getLong("vendetta/" + p.getUUID())) bonus += .4f * rank(p, "vendetta");
        e.setAmount(e.getAmount() + e.getOriginalAmount() * bonus);
    }

    private static void damage(LivingDamageEvent.Post e) {
        var victim = e.getEntity();
        if (e.getNewDamage() <= 0 || victim.level().isClientSide) return;
        if (victim instanceof ServerPlayer hurt) {
            state(hurt).putLong("fighting", now(hurt) + 200);
            state(hurt).putLong("lastHit", now(hurt));
        }
        if (!(e.getSource().getEntity() instanceof LivingEntity attacker)) return;
        if (attacker instanceof ServerPlayer p && PathPowers.active(p, RONIN) && melee(p, e.getSource())
            && sword(p.getMainHandItem()) && hostile(p, victim)) {
            state(p).putLong("fighting", now(p) + 200);
            if (rank(p, "intercede") > 0) {
                victim.getPersistentData().putUUID("roninIntercede", p.getUUID());
                victim.getPersistentData().putLong("roninUntil", now(p) + 80);
            }
        }
        if (!(attacker instanceof Mob)) return;
        for (var p : victim.level().getEntitiesOfClass(ServerPlayer.class, victim.getBoundingBox().inflate(15))) {
            if (victim == p || !PathPowers.active(p, RONIN) || !factionAlly(p, victim) || !hostile(p, attacker)) continue;
            int range = 5 + 2 * rank(p, "sentinel");
            if (p.distanceToSqr(victim) > range * range) continue;
            attacker.getPersistentData().putLong("vendetta/" + p.getUUID(), now(p) + 120);
            p.serverLevel().sendParticles(p, ParticleTypes.HAPPY_VILLAGER, false, victim.getX(), victim.getEyeY() + .3,
                victim.getZ(), 12, .3, .2, .3, 0);
        }
    }

    private static void death(LivingDeathEvent e) {
        if (e.isCanceled() || e.getEntity().level().isClientSide) return;
        var target = e.getEntity();
        if (target instanceof ServerPlayer dead) reset(dead, "You died.");
        var p = OwnedMagicDamage.hunterOwner(target, e.getSource());
        if (p == null && e.getSource().getEntity() instanceof ServerPlayer actor && actor != target) p = actor;
        if (p == null || !eligible(p)) return;
        if (alliedKill(p, target)) {
            var receipt = RONIN + "/penalty";
            if (target.getPersistentData().getBoolean(receipt)) return;
            target.getPersistentData().putBoolean(receipt, true);
            penalty(p);
            p.displayClientMessage(Component.literal("Allied kill. Outstanding MXP debt " + debt(p).toPlainString()), true);
            return;
        }
        if (!hostile(p, target)) return;
        Beastfriend.victory(p, target);
        if (!PathPowers.active(p, RONIN)) return;
        if (RoninFactions.matches(p,target,"enemies"))
            rewardKill(e, p, RONIN + "/enemy", 1);
        String key = "vendetta/" + p.getUUID();
        if (now(p) < target.getPersistentData().getLong(key)) {
            target.getPersistentData().remove(key);
            var s = state(p);
            s.putLong("draw", Math.max(now(p), s.getLong("draw") - 20L * rank(p, "keep_the_peace")));
        }
    }
}
