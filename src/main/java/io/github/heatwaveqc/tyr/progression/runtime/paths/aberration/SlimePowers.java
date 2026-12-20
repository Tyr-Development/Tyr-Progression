package io.github.heatwaveqc.tyr.progression.runtime.paths.aberration;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.aberration.AberrationPaths.*;
import static net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.*;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.data.Eligibility;
import io.github.heatwaveqc.tyr.progression.foundation.Condition.Result;
import io.github.heatwaveqc.tyr.progression.runtime.Selectors;
import io.github.heatwaveqc.tyr.progression.runtime.forms.ProviderFlags;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.runtime.paths.martial.MartialPaths;
import io.github.heatwaveqc.tyr.progression.runtime.taming.TamingRuntime;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Slime rite, family digestion, damage thresholds, healing caps and fragment lifecycle. */
final class SlimePowers {
    private SlimePowers() {}
    private static final String POTION = SLIME + "/altered";
    private static final Set<String> COMMON = Set.of("growth", "bounce", "springboard", "gel_coat", "elastic_hide",
        "squeeze", "pseudopod", "cohesion", "slime_trail", "protective_gel", "siblings", "quicklings",
        "thick_skins", "crowd_control");

    static void register() {
        for (String type : Set.of("green", "blood", "magma"))
            Eligibility.registerFlag(SLIME + "/" + type, p -> result(family(p).equals(type) && compatible(p, type)));
        Eligibility.registerFlag(SLIME + "/growth_1", p -> result(canGrow(p, 1)));
        Eligibility.registerFlag(SLIME + "/growth_2", p -> result(canGrow(p, 10)));
        PathPowers.registerRespecVeto((p, path) -> !path.equals(SLIME) || intact(p));
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(SlimePowers::drink);
        bus.addListener(EventPriority.LOWEST, SlimePowers::absorb);
        bus.addListener(SlimePowers::damage);
        bus.addListener(EventPriority.LOWEST, SlimePowers::heal);
        bus.addListener(EventPriority.LOWEST, SlimePowers::death);
        bus.addListener(SlimePowers::removed);
        bus.addListener(SlimePowers::fragment);
        bus.addListener(SlimePowers::target);
        bus.addListener((LivingDropsEvent e) -> {
            if (e.getEntity() instanceof Slime s && isFragment(s)) e.setCanceled(true);
        });
        bus.addListener((LivingExperienceDropEvent e) -> {
            if (e.getEntity() instanceof Slime s && isFragment(s)) e.setDroppedExperience(0);
        });
        SlimeMovement.register();
    }

    static int rank(ServerPlayer p, String id) {
        return PathPowers.rank(p, "sapient_slime/" + id);
    }

    private static boolean intact(ServerPlayer p) {
        return state(p).getInt("closed") == 0 && !SlimeBroods.get(p.server).any(p.getUUID());
    }

    static boolean resetFamily(ServerPlayer p) {
        if (!active(p, SLIME) || family(p).isEmpty() || !intact(p) || state(p).getLong("combat") > now(p)
            || ProgressionApi.track(p, "tyr_progression:dryad").joined()
            || dragon(p)) return false;
        var skills = ProgressionApi.track(p, SLIME).skills();
        if (skills.entrySet().stream().anyMatch(e -> e.getValue() > 0 && !COMMON.contains(e.getKey().substring(e.getKey().lastIndexOf('/')+1)))) return false;
        state(p).remove("family");
        return true;
    }

    private static boolean compatible(ServerPlayer p, String type) {
        if (ProgressionApi.track(p, "tyr_progression:dryad").joined() && !type.equals("green")) return false;
        if (!dragon(p)) return true;
        String species = switch (type) {
            case "green" -> "forest";
            case "magma" -> "cave";
            default -> "sea";
        };
        return ProviderFlags.dragonSpecies(p, "dragonsurvival:" + species + "_dragon") == Result.PASS;
    }

    static boolean dragon(ServerPlayer p) {
        return ProviderFlags.nativeDragon(p) == Result.PASS;
    }

    private static boolean canGrow(ServerPlayer p, int meals) {
        if (read(p).getInt("meals") < meals) return false;
        if (dragon(p)) return true;
        var box = p.getBoundingBox();
        return p.level().noCollision(p, new AABB(p.getX() - box.getXsize(), p.getY(), p.getZ() - box.getZsize(),
            p.getX() + box.getXsize(), p.getY() + box.getYsize() * 2, p.getZ() + box.getZsize()));
    }

    private static boolean oozing(ItemStack stack) {
        var potion = stack.get(DataComponents.POTION_CONTENTS);
        return stack.is(Items.POTION) && potion != null && potion.is(Potions.OOZING);
    }

    static boolean alter(ServerPlayer p, BlockPos pos) {
        var stack = p.getMainHandItem();
        if (!oozing(stack) || !p.getOffhandItem().is(Items.SLIME_BALL)
            || !p.level().getBlockState(pos).is(BlockTags.CAULDRONS)
            || stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(POTION)
            || ProgressionApi.track(p, SLIME).joined()) return false;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(POTION, true));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Potion of Sapient Oozing"));
        p.getOffhandItem().shrink(1);
        return true;
    }

    private static void drink(LivingEntityUseItemEvent.Finish e) {
        if (e.getEntity() instanceof ServerPlayer p && oozing(e.getItem())
            && e.getItem().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(POTION)
            && join(p, SLIME)) p.removeEffect(MobEffects.OOZING);
    }

    private static void choose(ServerPlayer p) {
        if (!family(p).isEmpty()) return;
        var track = ProgressionApi.track(p, SLIME);
        if (COMMON.stream().mapToInt(id -> track.skillRank(SLIME + "/" + id)).sum() < 20) return;
        var pos = p.blockPosition();
        String choice = p.level().getBlockState(pos.below()).is(Blocks.MOSS_BLOCK) ? "green" : "";
        for (var dir : Direction.Plane.HORIZONTAL) {
            var other = p.level().getBlockState(pos.relative(dir));
            String found = other.is(Blocks.REDSTONE_WIRE) ? "blood" : other.getFluidState().is(FluidTags.LAVA) ? "magma" : "";
            if (found.isEmpty()) continue;
            if (!choice.isEmpty() && !choice.equals(found)) return;
            choice = found;
        }
        if (!choice.isEmpty() && compatible(p, choice)) {
            state(p).putString("family", choice);
            p.sendSystemMessage(Component.literal("Slime family chosen: " + choice));
        }
    }

    static String prey(ServerPlayer p, Mob mob) {
        if (isFragment(mob) || mob.isLeashed() || mob.hasCustomName() || TamingRuntime.hasCompanionReceipt(mob)
            || mob instanceof OwnableEntity owned && owned.getOwnerUUID() != null || MartialPaths.owner(mob) != null) return "";
        if (mob.getType() == EntityType.SLIME) return "green";
        String family = family(p);
        if (mob.getType() == EntityType.MAGMA_CUBE && (family.equals("magma")
            || family.equals("blood") && mob.getHealth() < mob.getMaxHealth() / 2)) return "magma";
        if (family.equals("green") && Selectors.entity("#tyr_progression:plant_slimes", mob)) return "plant";
        if (family.equals("blood") && Selectors.entity("#tyr_progression:blood_slimes", mob)) return "blood";
        return "";
    }

    private static void absorb(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND
            || !(e.getTarget() instanceof Mob m) || !active(p, SLIME) || !p.canInteractWithEntity(m, 0)) return;
        if (consume(p, m)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    static boolean consume(ServerPlayer p, Mob m) {
        if (!m.isAlive() || m.isRemoved() || !p.hasLineOfSight(m)
            || !io.github.heatwaveqc.tyr.progression.runtime.AreaGuards.areaAllowed(p, m)) return false;
        boolean child = isFragment(m);
        String kind = prey(p, m);
        if (child) {
            if (!p.getUUID().equals(splitOwner(m)) || !SlimeBroods.get(p.server).owns(p.getUUID(), m.getUUID())) return false;
            MartialPaths.refresh(m);
        } else if (kind.isEmpty()) return false;
        float health = m.getHealth();
        m.discard();
        float old = p.getHealth();
        p.setHealth(old + health);
        int closed = state(p).getInt("closed");
        state(p).putInt("closed", SlimeBody.afterMeal(p.getMaxHealth(), p.getHealth(), closed));
        if (child) return true;
        float gain = p.getHealth() - old;
        state(p).putInt("meals", Math.min(10, state(p).getInt("meals") + 1));
        if (kind.equals("green")) choose(p);
        PathPowers.reward(p, SLIME + "/first_family", kind, 1);
        PathPowers.reward(p, SLIME + "/wild_healing", null, gain);
        int gel = rank(p, "protective_gel");
        if (gel > 0 && ready(p, "gel", 600)) {
            state(p).putLong("gel_until", now(p) + 400);
            modifier(p, Attributes.MAX_ABSORPTION, "slime_gel", 2 * gel, ADD_VALUE);
            p.setAbsorptionAmount(p.getAbsorptionAmount() + 2 * gel);
        }
        float shared = gain * .1f * rank(p, "transfusion");
        if (shared > 0) {
            var pets = p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(8),
                pet -> pet.distanceToSqr(p) <= 64 && MartialPaths.owner(pet) == p);
            for (var pet : pets) MartialPaths.care(p, pet, shared / pets.size());
        }
        return true;
    }

    private static void damage(LivingDamageEvent.Post e) {
        if (e.getNewDamage() <= 0) return;
        if (e.getSource().getEntity() instanceof ServerPlayer attacker && active(attacker, SLIME)) {
            state(attacker).putLong("combat", now(attacker) + 120);
            if (e.getEntity() instanceof Slime s) s.getPersistentData().putUUID("tyr_progression:provoked", attacker.getUUID());
        }
        if (!(e.getEntity() instanceof ServerPlayer p) || !active(p, SLIME)) return;
        state(p).putLong("combat", now(p) + 120);
        int closed = state(p).getInt("closed");
        int crossed = SlimeBody.crossed(p.getMaxHealth(), p.getHealth() + e.getNewDamage(), p.getHealth(), rank(p, "growth")) & ~closed;
        if (crossed == 0) return;
        state(p).putInt("closed", closed | crossed);
        state(p).putLong("clot", now(p) + 100);
        for (; crossed != 0; crossed &= crossed - 1) SlimeBroods.get(p.server).split(p, Integer.numberOfTrailingZeros(crossed));
    }

    private static void heal(LivingHealEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && active(p, SLIME)) {
            float cap = SlimeBody.ceiling(p.getMaxHealth(), state(p).getInt("closed"));
            e.setAmount(Math.max(0, Math.min(e.getAmount(), cap - p.getHealth())));
        }
        if (e.getEntity() instanceof Slime child && isFragment(child)) {
            // Vanilla clamps MAX_HEALTH to one even if its fractional base is below one.
            double base = child.getAttributeBaseValue(Attributes.MAX_HEALTH);
            if (base < 1 && child.getMaxHealth() == 1)
                e.setAmount((float) Math.max(0, Math.min(e.getAmount(), base - child.getHealth())));
        }
    }

    private static void death(LivingDeathEvent e) {
        if (e.getEntity() instanceof Slime s && isFragment(s) && s.level() instanceof ServerLevel level)
            SlimeBroods.get(level.getServer()).remove(splitOwner(s), s.getUUID());
        if (e.getEntity() instanceof ServerPlayer p && !read(p).isEmpty()
            && (read(p).getInt("closed") != 0 || SlimeBroods.get(p.server).any(p.getUUID())))
            afterLeave(p, SLIME);
        if (e.getSource().getDirectEntity() instanceof ServerPlayer p && active(p, SLIME)
            && e.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
            && e.getEntity() instanceof net.minecraft.world.entity.monster.Enemy
            && !MartialPaths.alliedKill(p, e.getEntity()) && !(e.getEntity() instanceof Slime s && isFragment(s))) {
            int amount = rank(p, "siphon");
            if (amount > 0) p.heal(amount);
        }
    }

    private static void removed(EntityLeaveLevelEvent e) {
        if (e.getLevel() instanceof ServerLevel level && e.getEntity() instanceof Slime s && isFragment(s)
            && s.getRemovalReason() != null && s.getRemovalReason().shouldDestroy())
            SlimeBroods.get(level.getServer()).remove(splitOwner(s), s.getUUID());
    }

    private static void target(LivingChangeTargetEvent e) {
        if (!(e.getEntity() instanceof Slime s)) return;
        if (isFragment(s)) {
            if (e.getNewAboutToBeSetTarget() instanceof net.minecraft.world.entity.player.Player) e.setNewAboutToBeSetTarget(null);
        } else if (s.getType() == EntityType.SLIME && e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && active(p, SLIME)
            && (!s.getPersistentData().hasUUID("tyr_progression:provoked")
                || !s.getPersistentData().getUUID("tyr_progression:provoked").equals(p.getUUID())))
            e.setNewAboutToBeSetTarget(null);
    }

    private static void fragment(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Slime s) || !(s.level() instanceof ServerLevel level) || !isFragment(s)) return;
        var owner = splitOwner(s);
        if (!SlimeBroods.get(level.getServer()).owns(owner, s.getUUID())) {
            s.discard();
            return;
        }
        if (s.tickCount % 10 != 0 || !s.isAlive()) return;
        var p = level.getServer().getPlayerList().getPlayer(owner);
        if (p != null && !p.getData(io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments.LEDGER.get()).get(SLIME).joined()) {
            afterLeave(p, SLIME);
            return;
        }
        if (p == null || p.level() != level || !active(p, SLIME)) {
            s.setTarget(null);
            return;
        }
        modifier(s, Attributes.MOVEMENT_SPEED, "quicklings", .2 * rank(p, "quicklings"), ADD_MULTIPLIED_BASE);
        modifier(s, Attributes.KNOCKBACK_RESISTANCE, "crowd_control", .1 * rank(p, "crowd_control"), ADD_VALUE);
        if (s.tickCount % 100 == 0 && SlimeMovement.vegetation(s)) {
            int count = rank(p, "moss_colony");
            if (count > 0) s.heal(count);
        }
        var foe = p.getLastHurtByMob();
        if (foe == null || !hostile(p, foe)) foe = p.getLastHurtMob();
        if (foe == null || !hostile(p, foe) || foe.distanceToSqr(s) > 256) {
            s.setTarget(null);
            return;
        }
        s.setTarget(foe);
        if (s.isWithinMeleeAttackRange(foe) && s.hasLineOfSight(foe)) {
            double bonus = .3 * rank(p, "siblings");
            if (foe.isOnFire()) bonus += .4 * rank(p, "furnace_brood");
            if (foe.getHealth() < foe.getMaxHealth() * .5) bonus += .4 * rank(p, "red_tide");
            foe.hurt(s.damageSources().mobAttack(s), (float) (s.getAttributeValue(Attributes.ATTACK_DAMAGE) * (1 + bonus)));
        }
    }
}
