package io.github.heatwaveqc.tyr.progression.runtime.paths.martial;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.martial.MartialPaths.*;
import io.github.heatwaveqc.tyr.progression.runtime.ClothingApi;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.runtime.Enrollment;
import io.github.heatwaveqc.tyr.progression.runtime.Selectors;
import io.github.heatwaveqc.tyr.progression.runtime.VerifiedCombatXp;
import io.github.heatwaveqc.tyr.progression.runtime.clothing.ClothingItems;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.EffectCures;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Night ordeal, bare equipment, post-mitigation Fury and personal combat benefits. */
public final class BareZerker {
    private BareZerker() {}
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private record Hit(DamageSource source, float health) {}
    private static final Map<LivingEntity, Hit> HITS = new IdentityHashMap<>();

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(BareZerker::tick);
        bus.addListener(EventPriority.LOWEST, BareZerker::paint);
        bus.addListener(BareZerker::incoming);
        bus.addListener(EventPriority.LOWEST, BareZerker::before);
        bus.addListener(BareZerker::after);
        bus.addListener(EventPriority.HIGH, BareZerker::rescue);
        bus.addListener(EventPriority.LOWEST, BareZerker::death);
        bus.addListener(BareZerker::speed);
        bus.addListener(BareZerker::generated);
        bus.addListener(EventPriority.LOWEST, BareZerker::placed);
        bus.addListener((ServerTickEvent.Post e) -> HITS.clear());
    }

    static int rank(ServerPlayer p, String key) {
        return PathPowers.rank(p, "bare_zerker/" + key);
    }

    static boolean active(ServerPlayer p) {
        return eligible(p) && PathPowers.active(p, BARE);
    }

    private static boolean shield(ServerPlayer p) {
        return p.getMainHandItem().canPerformAction(ItemAbilities.SHIELD_BLOCK)
            || p.getOffhandItem().canPerformAction(ItemAbilities.SHIELD_BLOCK);
    }

    private static boolean permitted(EquipmentSlot slot, ItemStack item) {
        return item.isEmpty() || ClothingApi.isNonProtective(item)
            || slot == EquipmentSlot.FEET && item.is(Items.LEATHER_BOOTS);
    }

    private static boolean bare(ServerPlayer p) {
        for (var slot : SLOTS) if (!permitted(slot, p.getItemBySlot(slot))) return false;
        return true;
    }

    public static String preview(ServerPlayer p) {
        var saved = p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)
            .getCompound(NS + "martial");
        int count = trial(p) && saved.getLong("night") == p.level().getDayTime() / 24000 ? saved.getInt("nightKills") : 0;
        return "This night " + Math.min(count, 5) + "/5.";
    }

    private static boolean trial(ServerPlayer p) {
        return p.level().isNight() && p.level().dimensionType().hasSkyLight()
            && ClothingApi.isUnarmored(p) && !shield(p);
    }

    private static void dislodge(ServerPlayer p, EquipmentSlot slot) {
        ItemStack old = p.getItemBySlot(slot);
        if (old.isEmpty() || !ClothingApi.mayRemoveArmor(p,slot)) return;
        p.setItemSlot(slot, ItemStack.EMPTY);
        p.getInventory().placeItemBackInInventory(old);
    }

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !eligible(p)) return;
        var s = state(p);
        if (!active(p)) {
            if (s.getInt("nightKills") > 0 && !trial(p)) s.remove("nightKills");
            if (s.getBoolean("zerkerActive")) {
                s.remove("zerkerActive");
                s.remove("fury");
                bonuses(p, false);
            }
            return;
        }
        s.putBoolean("zerkerActive", true);
        for (var slot : SLOTS) {
            var stack = p.getItemBySlot(slot);
            if (!permitted(slot, stack)) dislodge(p, slot);
            else if (slot == EquipmentSlot.CHEST && !stack.isEmpty() && !stack.is(ClothingItems.BARBELL_PIERCING.get())
                && p.tickCount % 100 == 0) p.hurt(p.damageSources().generic(), 1);
        }
        if (p.tickCount % 20 == 0 && s.getDouble("fury") > 0) {
            s.putDouble("fury", Math.max(0, s.getDouble("fury") - 1));
            p.displayClientMessage(Component.literal("Fury " + (int)s.getDouble("fury") + "/100"), true);
        }
        bonuses(p, true);
    }

    private static void bonuses(ServerPlayer p, boolean enabled) {
        var s = state(p);
        long time = now(p);
        boolean woad = enabled && time < s.getLong("woad");
        var miner = MINERS.get(p);
        if (miner != null && (!enabled || miner.until <= time)) { MINERS.remove(p); miner = null; }
        modify(p, Attributes.BLOCK_BREAK_SPEED, "bloodmaster",
            miner != null && miner.applied == time ? MartialRules.miningBonus(miner.haste,rank(p,"bloodmaster")) : 0,true);
        modify(p, Attributes.MAX_HEALTH, "bare", enabled ? 4 * rank(p, "no_armor_no_fear") : 0, false);
        modify(p, Attributes.ARMOR, "woad", woad ? 4 + rank(p, "bloodmaster") : 0, false);
        modify(p, Attributes.ARMOR_TOUGHNESS, "woad", woad ? 2 : 0, false);
        modify(p, Attributes.ATTACK_SPEED, "rhythm", enabled && !shield(p) && time < s.getLong("rhythm") ? .2 * rank(p, "battle_rhythm") : 0, true);
        modify(p, Attributes.MOVEMENT_SPEED, "drive", enabled && !shield(p) && time < s.getLong("drive") ? .3 * rank(p, "bloodied_drive") : 0, true);
        modify(p, Attributes.KNOCKBACK_RESISTANCE, "stance", enabled && time < s.getLong("stance") ? .15 * rank(p, "unbroken_stance") : 0, false);
        if (!enabled || time >= s.getLong("red")) modify(p, Attributes.MAX_ABSORPTION, "cap", 0, false);
    }

    private static void paint(PlayerInteractEvent.RightClickItem e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || !eligible(p) || !bare(p)) return;
        if (p.isShiftKeyDown() && active(p) && p.getItemBySlot(EquipmentSlot.HEAD).is(ClothingItems.WHITE_CAP.get())
            && Selectors.item("#tyr_progression:blood_doses", e.getItemStack())) {
            e.getItemStack().consume(1, p);
            dipped(p);
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
            return;
        }
        if (!e.getItemStack().is(Items.BLUE_DYE)) return;
        var s = state(p);
        if (!active(p)) {
            if (ProgressionApi.track(p,BARE).joined() || !p.isShiftKeyDown()
                    || p.pick(p.blockInteractionRange(),1,false).getType()!=net.minecraft.world.phys.HitResult.Type.MISS) return;
            if (!s.getBoolean(BARE) && (!trial(p) || s.getLong("night") != p.level().getDayTime() / 24000 || s.getInt("nightKills") < 5)) {
                p.displayClientMessage(Component.literal("Win five qualifying unarmored fights in one night before applying woad."),false);
                return;
            }
            if (!Enrollment.finishRite(p,BARE,s,BARE)) return;
            s.remove("nightKills");
        }
        e.getItemStack().consume(1, p);
        s.putLong("woad", now(p) + 6000 + 1200L * rank(p, "woad_attunement"));
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
        p.displayClientMessage(Component.literal("Woad applied."), true);
    }

    /** A committed native blood dose may trigger this benefit once. No fluid is minted here. */
    public static void dipped(ServerPlayer p) {
        if (!active(p) || !p.getItemBySlot(EquipmentSlot.HEAD).is(ClothingItems.WHITE_CAP.get())) return;
        int duration = 1200 + 240 * rank(p, "red_cap_fortitude");
        state(p).putLong("red", now(p) + duration);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, duration));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, duration));
        int hp = 2 * rank(p, "hematurgy");
        if (hp > 0) {
            modify(p, Attributes.MAX_ABSORPTION, "cap", hp, false);
            p.setAbsorptionAmount(p.getAbsorptionAmount() + hp);
        }
    }

    private static boolean spell(DamageSource source) {
        return source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC)
            || source.typeHolder().tags().anyMatch(t -> t.location().getNamespace().equals("tyr_progression")
                && t.location().getPath().startsWith("magic/"));
    }

    private static void incoming(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getEntity().level().isClientSide || e.getAmount() <= 0) return;
        var target = e.getEntity();
        var src = e.getSource();
        if (target instanceof ServerPlayer p && active(p)) {
            e.setInvulnerabilityTicks(0);
            if (spell(src)) e.setAmount(e.getAmount() * (1 - .08f * rank(p, "antimagic_grit")));
            else if (bare(p) && src.getDirectEntity() instanceof LivingEntity && Selectors.damageSource("#tyr_progression:dragon_physical", src))
                e.setAmount(e.getAmount() * (1 - .05f * rank(p, "skin_hardened")));
        }
        if (!(src.getEntity() instanceof ServerPlayer p) || !active(p) || shield(p) || !melee(p, src)
            || ally(p, target)) return;
        boolean sword = sword(p.getMainHandItem());
        if (!sword && !p.getMainHandItem().is(ItemTags.AXES)) return;
        var s = state(p);
        float bonus = .2f * rank(p, sword ? "reckless_sword" : "cleaving_axe");
        if (!sword && s.getDouble("fury") > 50 && target.getArmorValue() > 0) bonus += .3f * rank(p, "headsplitter");
        if (now(p) < s.getLong("pain")) bonus += .2f * rank(p, "pain_into_purpose");
        if (target instanceof SpellcasterIllager caster && caster.isCastingSpell()) bonus += .4f * rank(p, "spellbreaker");
        if (sword && now(p) < s.getLong("pursuit") && s.hasUUID("enemy") && target.getUUID().equals(s.getUUID("enemy"))) {
            int pursuit = rank(p, "relentless_pursuit");
            var step = target.position().subtract(p.position()).multiply(1, 0, 1);
            double gap = step.length() - (p.getBbWidth() + target.getBbWidth()) * .5;
            if (pursuit > 0 && gap > 0 && !p.isPassenger() && p.hasLineOfSight(target))
                p.move(MoverType.SELF, step.normalize().scale(Math.min(gap, 1 + .2 * pursuit)));
        }
        e.setAmount(e.getAmount() + bonus * e.getOriginalAmount());
    }

    private static void before(LivingDamageEvent.Pre e) {
        var src = e.getSource();
        if (!(src.getEntity() instanceof ServerPlayer p) || !active(p) || !hostile(p, e.getEntity())) return;
        if (melee(p, src) || src.getDirectEntity() instanceof Projectile shot && shot.getOwner() == p)
            HITS.put(e.getEntity(), new Hit(src, e.getEntity().getHealth()));
    }

    private static void after(LivingDamageEvent.Post e) {
        var victim = e.getEntity();
        if (victim.level().isClientSide) return;
        var hit = HITS.remove(victim);
        if (e.getNewDamage() <= 0) return;
        if (victim instanceof ServerPlayer p && active(p) && p.isAlive()) {
            var s = state(p);
            s.putLong("stance", now(p) + 80);
            if (e.getSource().getEntity() instanceof LivingEntity foe && hostile(p, foe))
                s.putLong("pain", now(p) + 60);
            var legs = p.getItemBySlot(EquipmentSlot.LEGS);
            if (legs.is(ClothingItems.TARTAN_KILT.get()) || legs.is(ClothingItems.LOINCLOTH.get())) dislodge(p, EquipmentSlot.LEGS);
            if (p.getItemBySlot(EquipmentSlot.FEET).is(Items.LEATHER_BOOTS)) dislodge(p, EquipmentSlot.FEET);
            extend(p, MobEffects.REGENERATION, rank(p, "regeneration_amplifier"));
            extend(p, MobEffects.DAMAGE_RESISTANCE, rank(p, "resistance_amplifier"));
        }
        if (hit == null || hit.source != e.getSource() || !(hit.source.getEntity() instanceof ServerPlayer p)
            || hit.health <= victim.getHealth()) return;
        var s = state(p);
        s.putDouble("fury", MartialRules.fury(s.getDouble("fury"), hit.health, victim.getHealth()));
        if (!melee(p, hit.source) || shield(p) || !weapon(p)) return;
        long time = now(p);
        if (s.contains("penultimate") && time - s.getLong("penultimate") <= 120) s.putLong("rhythm", time + 80);
        if (s.contains("previous")) s.putLong("penultimate", s.getLong("previous"));
        s.putLong("previous", time);
        s.putUUID("enemy", victim.getUUID());
        s.putLong("pursuit", time + 60);
    }

    private static void extend(ServerPlayer p, Holder<MobEffect> type, int amplifier) {
        var current = p.getEffect(type);
        if (current != null && current.isInfiniteDuration()) return;
        int duration = current == null ? 20 : Math.min(Integer.MAX_VALUE - 20, current.getDuration()) + 20;
        p.addEffect(new MobEffectInstance(type, duration, amplifier));
    }

    private static void rescue(LivingDeathEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || !active(p)
            || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            || !MartialRules.rescue(state(p).getDouble("fury"))) return;
        state(p).putDouble("fury", 0);
        p.setHealth(1);
        p.removeEffectsCuredBy(EffectCures.PROTECTED_BY_TOTEM);
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
        p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
        p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
        p.level().broadcastEntityEvent(p, (byte)35);
        e.setCanceled(true);
    }

    private static boolean weapon(ServerPlayer p) {
        return sword(p.getMainHandItem()) || p.getMainHandItem().is(ItemTags.AXES);
    }

    private static void death(LivingDeathEvent e) {
        if (e.isCanceled()) return;
        if (e.getEntity() instanceof ServerPlayer dead) {
            var s = state(dead);
            s.remove("nightKills");
            s.remove("fury");
        }
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !eligible(p)
            || !hostile(p, e.getEntity()) || alliedKill(p, e.getEntity())) return;
        boolean weapon = melee(p, e.getSource()) && weapon(p) && !shield(p);
        var s = state(p);
        if (!active(p)) {
            if (spell(e.getSource())) s.remove("nightKills");
            if (!weapon || !trial(p)) return;
            long night = p.level().getDayTime() / 24000;
            if (night != s.getLong("night")) s.remove("nightKills");
            s.putLong("night", night);
            s.putInt("nightKills", s.getInt("nightKills") + 1);
            return;
        }
        rewardKill(e, p, BARE + "/kill", VerifiedCombatXp.baselineHealth(e.getEntity()));
        long time = now(p);
        if (time >= s.getLong("fallback") && p.getItemBySlot(EquipmentSlot.HEAD).is(ClothingItems.WHITE_CAP.get())
            && !p.getInventory().contains(stack -> Selectors.item("#tyr_progression:blood_doses", stack))) {
            s.putLong("fallback", time + 6000);
            dipped(p);
        }
        if (!weapon) return;
        s.putLong("drive", time + 100);
        if (time < s.getLong("woad") && time < s.getLong("red") && time >= s.getLong("paintHeal") && rank(p, "war_paint") > 0) {
            s.putLong("paintHeal", time + 100);
            p.heal(rank(p, "war_paint"));
        }
    }

    private static void speed(PlayerEvent.BreakSpeed e) {
        if (!e.isCanceled() && e.getEntity() instanceof ServerPlayer p && active(p)
            && Selectors.block("#tyr_progression:magical_objects", e.getState()))
            e.setNewSpeed(e.getNewSpeed() + .3f * e.getOriginalSpeed() * rank(p, "break_the_focus"));
    }

    private static final String ORIGINAL = "tyr_progression:generated_focus";

    // At first load only inspect this chunk's existing block entities. Querying
    // the level here could recursively request a chunk still being promoted.
    private static void generated(ChunkEvent.Load event) {
        if (!event.isNewChunk() || !(event.getChunk() instanceof LevelChunk chunk)) return;
        for (var block : chunk.getBlockEntities().values()) {
            if (!Selectors.block("#tyr_progression:magical_objects", block.getBlockState())) continue;
            var data = block.getPersistentData();
            if (!data.hasUUID(ORIGINAL)) data.putUUID(ORIGINAL, UUID.randomUUID());
            chunk.setUnsaved(true);
        }
    }

    private static void placed(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel().isClientSide() || !Selectors.block("#tyr_progression:magical_objects", event.getPlacedBlock())) return;
        var block = event.getLevel().getBlockEntity(event.getPos());
        if (block != null) block.getPersistentData().remove(ORIGINAL);
    }

    /** Native playerDestroy has completed. Neither failed attempts nor a modded
     * drop carrying the block's old NBT should pay for a second placement. */
    public static void harvested(ServerPlayer p, BlockEntity block) {
        if (block == null || !Selectors.block("#tyr_progression:magical_objects", block.getBlockState())) return;
        var data = block.getPersistentData();
        if (!data.hasUUID(ORIGINAL)) return;
        var original = data.getUUID(ORIGINAL);
        data.remove(ORIGINAL);
        if (active(p) && !io.github.heatwaveqc.tyr.progression.runtime.SpellMiningScope.captures(p.serverLevel(),block.getBlockPos()))
            PathPowers.committed(p, BARE + "/magic_object", original, 1);
    }

    // Do not persist a paid interval across sessions or transfer it to a different sigil.
    private record Miner(ItemStack item,long until,long applied,int haste) {}
    private static final Map<ServerPlayer,Miner> MINERS = new java.util.WeakHashMap<>();

    public static void paidMiner(ServerPlayer p, ItemStack stack, int interval) {
        if (active(p) && rank(p,"bloodmaster")>0)
            MINERS.put(p,new Miner(stack,now(p)+interval,-1,0));
    }

    public static void mining(net.minecraft.world.entity.player.Player actor,ItemStack stack) {
        if (!(actor instanceof ServerPlayer p)) return;
        var miner=MINERS.get(p);
        if (miner==null || stack!=miner.item || now(p)>=miner.until) return;
        var haste=p.getEffect(MobEffects.DIG_SPEED);
        if (haste!=null && haste.getDuration()==2)
            MINERS.put(p,new Miner(stack,miner.until,now(p),haste.getAmplifier()+1));
    }

    public static void pendant(net.minecraft.world.entity.player.Player actor,MobEffectInstance effect,
                               net.neoforged.neoforge.fluids.FluidStack paid) {
        if (!(actor instanceof ServerPlayer p) || !active(p) || p.getEffect(effect.getEffect())!=effect
                || !effect.getEffect().value().isBeneficial()
                || !io.github.heatwaveqc.tyr.progression.mxp.hooks.EvilCraftPaidBlood.blood(paid)) return;
        int ticks=MartialRules.bloodDuration(effect.getDuration(),rank(p,"hematurgy"));
        if(ticks==effect.getDuration())return;
        ((io.github.heatwaveqc.tyr.progression.mixin.MobEffectDurationAccess)(Object)effect).tmm$setDuration(ticks);
        p.serverLevel().getChunkSource().broadcastAndSend(p,
            new net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket(p.getId(),effect,false));
    }
}
