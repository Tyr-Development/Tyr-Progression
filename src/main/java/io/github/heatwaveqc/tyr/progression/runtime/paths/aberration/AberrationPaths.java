package io.github.heatwaveqc.tyr.progression.runtime.paths.aberration;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.data.Eligibility;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.foundation.Condition.Result;
import io.github.heatwaveqc.tyr.progression.runtime.NewbieMode;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Server-side rites, shared physiology helpers and verified fragment ownership. */
public final class AberrationPaths {
    static final String SLIME = "tyr_progression:sapient_slime";
    static final String SPAWN = "tyr_progression:spawn";
    private static final String RITE = "tyr_progression:aberration_rite";
    private static final String STATE = "tyr_progression:aberration";
    private AberrationPaths() {}

    public static void register() {
        for (String path : new String[]{SLIME, SPAWN})
            Eligibility.registerFlag(path + "/rite", p -> result(path.equals(p.getPersistentData().getString(RITE))));
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, AberrationPaths::interact);
        SlimePowers.register();
        Anatomy.register();
        OrganTrials.register();
        SpawnPowers.register();
    }

    /** A completed departure ends the body, including groups in unloaded chunks. */
    public static void afterLeave(ServerPlayer p, String path) {
        if (!SLIME.equals(path) && !SPAWN.equals(path)) return;
        var data = state(p);
        if (SLIME.equals(path)) {
            SlimeBroods.get(p.server).disband(p);
            for (String key : new String[]{"closed", "bounce_from", "rebound", "gel_until", "lava_leap", "clot", "basalt"})
                data.remove(key);
        } else {
            for (String organ : Anatomy.MAJOR) SpawnPowers.shed(p, organ);
            for (String key : new String[]{"survive", "fall", "submerged", "bite", "crawl", "ink_sac/until"})
                data.remove(key);
        }
    }

    public static UUID splitOwner(Mob mob) {
        return isFragment(mob) ? mob.getPersistentData().getUUID(SlimeBroods.OWNER) : null;
    }

    public static boolean isFragment(Mob mob) {
        return mob instanceof Slime && mob.getPersistentData().hasUUID(SlimeBroods.OWNER);
    }

    public static String family(ServerPlayer player) {
        return read(player).getString("family");
    }

    static CompoundTag read(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(STATE);
    }

    static Result result(boolean value) {
        return value ? Result.PASS : Result.FAIL;
    }

    static CompoundTag state(ServerPlayer player) {
        var data = player.getPersistentData();
        var persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        if (!data.contains(Player.PERSISTED_NBT_TAG)) data.put(Player.PERSISTED_NBT_TAG, persisted);
        if (!persisted.contains(STATE)) persisted.put(STATE, new CompoundTag());
        return persisted.getCompound(STATE);
    }

    static boolean actor(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isCreative() && !(p instanceof FakePlayer);
    }

    static boolean active(ServerPlayer p, String path) {
        return actor(p) && PathPowers.active(p, path);
    }

    static boolean hostile(ServerPlayer p, LivingEntity target) {
        return target instanceof Enemy && target instanceof Mob m && target.isAlive()
            && !target.isAlliedTo(p) && !isFragment(m)
            && io.github.heatwaveqc.tyr.progression.runtime.AreaGuards.areaAllowed(p, target)
            && !io.github.heatwaveqc.tyr.progression.runtime.taming.TamingRuntime.hasCompanionReceipt(m)
            && !(target instanceof net.minecraft.world.entity.OwnableEntity owned && owned.getOwnerUUID() != null);
    }

    /** Only the validated catalyst interaction can replace Hunter. */
    public static boolean spawnRite(ServerPlayer p, String path) {
        return SPAWN.equals(path) && SPAWN.equals(p.getPersistentData().getString(RITE));
    }

    static boolean join(ServerPlayer p, String path) {
        if (!actor(p) || !NewbieMode.mayInitiate(p) || ProgressionApi.track(p, path).joined()) return false;
        p.getPersistentData().putString(RITE, path);
        try {
            if (!ProgressionApi.join(p, path)) return false;
            p.sendSystemMessage(Component.literal(path.equals(SPAWN)
                ? "Spawn awakened. Use /tyr_anatomy to review your trials and choose organs."
                : "Sapient Slime awakened. Right-click a wild slime to absorb it."));
            return true;
        } finally {
            p.getPersistentData().remove(RITE);
        }
    }

    private static void interact(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
            || !actor(p) || !p.mayInteract(p.serverLevel(), e.getPos()) || !p.canInteractWithBlock(e.getPos(), 0)) return;
        if ((PathRegistry.get(SLIME) != null && SlimePowers.alter(p, e.getPos()))
            || (PathRegistry.get(SPAWN) != null && OrganTrials.enter(p, e.getPos()))) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    static long now(ServerPlayer player) {
        return player.serverLevel().getGameTime();
    }

    static boolean ready(ServerPlayer p, String key, int ticks) {
        if (state(p).getLong(key) > now(p)) return false;
        state(p).putLong(key, now(p) + ticks);
        return true;
    }

    static boolean physical(net.minecraft.world.damagesource.DamageSource source) {
        return !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR) &&
            !source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE);
    }

    static void climb(ServerPlayer p, double bonus) {
        if (!p.horizontalCollision || p.isPassenger() || p.isInWater() || p.isInLava() || p.isFallFlying()) return;
        if (!p.level().getBlockCollisions(p, p.getBoundingBox().deflate(0, .1, 0).inflate(.08, 0, .08)).iterator().hasNext()) return;
        var v = p.getKnownMovement();
        p.resetFallDistance();
        move(p, new Vec3(v.x, p.isShiftKeyDown() ? 0 : .2 * (1 + bonus), v.z));
    }

    static void mark(ServerPlayer viewer, LivingEntity target) {
        viewer.serverLevel().sendParticles(viewer, net.minecraft.core.particles.ParticleTypes.END_ROD, true,
            target.getX(), target.getEyeY() + .2, target.getZ(), 2, .1, .1, .1, 0);
    }

    static void move(ServerPlayer p, Vec3 motion) {
        p.setDeltaMovement(motion);
        p.hurtMarked = true;
    }

    static void modifier(LivingEntity entity, Holder<Attribute> attribute, String id,
                         double amount, AttributeModifier.Operation op) {
        var instance = entity.getAttribute(attribute);
        if (instance == null) return;
        var key = ResourceLocation.fromNamespaceAndPath("tyr_progression", id);
        var current = instance.getModifier(key);
        if (current == null ? amount == 0 : current.amount() == amount) return;
        if (amount == 0) instance.removeModifier(key);
        else instance.addOrUpdateTransientModifier(new AttributeModifier(key, amount, op));
    }
}
