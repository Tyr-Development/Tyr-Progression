package io.github.heatwaveqc.tyr.progression.runtime.paths.forge;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.forge.ForgePaths.*;

import io.github.heatwaveqc.tyr.library.attribute.OwnedAttributeModifiers;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.StatAwardEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

final class Dwarf {
    private static final ResourceLocation STRIDE=ResourceLocation.parse(NS+"stone_stride");
    private static final TagKey<Block> STONE=TagKey.create(Registries.BLOCK,ResourceLocation.parse(NS+"worked_stone"));
    private static final TagKey<EntityType<?>> MOUNTS=TagKey.create(Registries.ENTITY_TYPE,ResourceLocation.parse(NS+"dwarf_mounts"));
    private Dwarf() {}

    static void register() {
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST,Dwarf::damage);
        bus.addListener(EventPriority.LOWEST,Dwarf::sprint);
        bus.addListener(Dwarf::mount);
    }

    static boolean bottom(ServerPlayer p) {
        var pos=p.getOnPos();
        return ForgeRules.bottom(pos.getY(),p.level().getMinBuildHeight(),
            p.level().getBlockState(pos).is(Blocks.BEDROCK),p.onGround() && !p.isPassenger());
    }

    private static void damage(LivingIncomingDamageEvent event) {
        var source=event.getSource();
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getAmount()<=0
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || PathPowers.rank(p,"dwarf/body")==0) return;
        if (bottom(p)) {
            event.setCanceled(true);
            return;
        }
        int rank=PathPowers.rank(p,"dwarf/iron_beard");
        if (rank>0 && (source.getDirectEntity() instanceof LivingEntity || source.is(DamageTypeTags.IS_PROJECTILE))
                && !source.is(DamageTypeTags.BYPASSES_SHIELD)) {
            long now=p.serverLevel().getServer().overworld().getGameTime();
            var state=data(p);
            if (now>=state.getLong("beard_ready")) {
                state.putLong("beard_ready",now+ForgeRules.beardCooldown(rank));
                event.setCanceled(true);
                notice(p,"Iron Beard blocked the hit.",true);
                return;
            }
        }
        float resistance=ForgeRules.resistance(p.getY(),p.level().getSeaLevel(),
            p.level().getMinBuildHeight(),PathPowers.rank(p,"dwarf/deep_roots"));
        if (resistance>0) event.setAmount(event.getAmount()*(1-resistance));
    }

    private static void sprint(StatAwardEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getStat().getType()!=Stats.CUSTOM
                || !Stats.SPRINT_ONE_CM.equals(e.getStat().getValue()) || PathPowers.rank(p,"dwarf/body")==0) return;
        int cm=e.getValue()-p.getStats().getValue(e.getStat());
        // Vanilla charges 0.1 exhaustion per metre. Add three more shares for sprinting only.
        if (cm>0) p.causeFoodExhaustion(.003f*cm);
    }

    private static void mount(EntityMountEvent e) {
        if (e.isMounting() && e.getEntityMounting() instanceof ServerPlayer p
                && !e.getEntityBeingMounted().getType().is(MOUNTS) && PathPowers.rank(p,"dwarf/body")>0)
            e.setCanceled(true);
    }

    static void walk(ServerPlayer p) {
        var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed==null) return;
        int rank=PathPowers.rank(p,"dwarf/stone_stride");
        if (rank>0 && p.onGround() && p.level().getBlockState(p.getOnPos()).is(STONE))
            OwnedAttributeModifiers.reconcileTransient(speed,STRIDE,rank*.05,AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        else if (speed.getModifier(STRIDE)!=null) speed.removeModifier(STRIDE);
    }
}
