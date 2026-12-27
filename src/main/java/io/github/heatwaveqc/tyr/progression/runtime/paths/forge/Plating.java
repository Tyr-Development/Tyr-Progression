package io.github.heatwaveqc.tyr.progression.runtime.paths.forge;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.forge.ForgePaths.*;

import io.github.heatwaveqc.tyr.progression.runtime.NewbieMode;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;

/** A fitting owns no escrow or duplicate stack. Only its final tick can move the original. */
public final class Plating {
    static final List<EquipmentSlot> SLOTS=List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET);
    private static final String MARK=NS+"plating_owner";
    private record Fitting(EquipmentSlot slot,ItemStack piece,boolean install,int start) {}
    private static final Map<ServerPlayer,Fitting> JOBS=new WeakHashMap<>();
    private Plating() {}

    static void register() {
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(Plating::swap);
        bus.addListener(Plating::immune);
        bus.addListener(Plating::healing);
        bus.addListener(Plating::damaged);
        bus.addListener(Plating::respawn);
        bus.addListener(Plating::logout);
        bus.addListener(EventPriority.LOWEST,Plating::experience);
    }

    public static boolean active(ServerPlayer p) {
        return PathPowers.rank(p,"golem/body")>0;
    }

    private static boolean marked(ServerPlayer p,ItemStack stack) {
        var custom=stack.get(DataComponents.CUSTOM_DATA);
        if (custom==null) return false;
        var tag=custom.copyTag();
        return tag.hasUUID(MARK) && p.getUUID().equals(tag.getUUID(MARK));
    }

    public static boolean bound(ServerPlayer p,ItemStack stack) {
        return marked(p,stack) && active(p);
    }

    private static void unbolt(ItemStack piece) {
        CustomData.update(DataComponents.CUSTOM_DATA,piece,tag -> tag.remove(MARK));
    }

    private static void swap(PlayerInteractEvent.RightClickItem e) {
        if (e.getEntity() instanceof ServerPlayer p && SLOTS.contains(p.getEquipmentSlotForItem(e.getItemStack()))
                && active(p)) e.setCanceled(true);
    }

    private static boolean valid(ServerPlayer p,Fitting job) {
        var piece=job.piece();
        if (piece.isEmpty() || piece.getCount()!=1 || !SLOTS.contains(job.slot())
                || EnchantmentHelper.has(piece,EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) return false;
        var worn=p.getItemBySlot(job.slot());
        return job.install()
            ? p.getMainHandItem()==piece && worn.isEmpty() && piece.getItem() instanceof ArmorItem
                && piece.canEquip(job.slot(),p) && p.getEquipmentSlotForItem(piece)==job.slot()
            : worn==piece && marked(p,piece);
    }

    static int start(ServerPlayer p,EquipmentSlot remove) {
        if (!NewbieMode.mayInitiate(p) || !active(p)) return notice(p,"Only a Golem can fit plating.",false);
        if (JOBS.containsKey(p)) return notice(p,"A fitting is already in progress.",false);
        var piece=remove==null ? p.getMainHandItem() : p.getItemBySlot(remove);
        var slot=remove==null ? p.getEquipmentSlotForItem(piece) : remove;
        var job=new Fitting(slot,piece,remove==null,p.tickCount);
        if (!valid(p,job)) return notice(p,"Hold armor for an empty slot, or select an installed piece. Binding prevents fitting.",false);
        JOBS.put(p,job);
        return notice(p,"Fitting "+slot.getName()+" plating for ten seconds. Changing the piece or taking damage interrupts.",true);
    }

    private static void interrupt(ServerPlayer p) {
        if (JOBS.remove(p)!=null) notice(p,"Fitting interrupted.",false);
    }

    static void release(ServerPlayer p) {
        interrupt(p);
        for (var slot:SLOTS) {
            var worn=p.getItemBySlot(slot);
            if (marked(p,worn)) unbolt(worn);
        }
    }

    private static void damaged(LivingDamageEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getNewDamage()>0) interrupt(p);
    }

    private static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) JOBS.remove(p);
    }

    private static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!e.isEndConquered() && e.getEntity() instanceof ServerPlayer p && active(p)) {
            io.github.heatwaveqc.tyr.progression.runtime.AttributeRuntime.reconcile(p);
            p.setHealth(p.getMaxHealth());
        }
    }

    static void tick(ServerPlayer p) {
        boolean golem=active(p);
        if (golem) {
            p.clearFire();
            p.setTicksFrozen(0);
            p.getFoodData().setFoodLevel(20);
            p.getFoodData().setExhaustion(0);
            p.removeEffect(MobEffects.POISON);
            p.removeEffect(MobEffects.WITHER);
            p.removeEffect(MobEffects.HUNGER);
        }
        // Dispensers and other equipment providers can bypass vanilla inventory slots.
        // Return their stack exactly once. Remove stale owner marks after leaving the form.
        for (var slot:SLOTS) {
            var worn=p.getItemBySlot(slot);
            if (worn.isEmpty()) continue;
            if (marked(p,worn)) {
                if (!golem && !p.getData(ProgressionAttachments.LEDGER.get()).get(GOLEM).joined()) unbolt(worn);
            } else if (golem) {
                p.setItemSlot(slot,ItemStack.EMPTY);
                p.getInventory().placeItemBackInInventory(worn);
            }
        }
        var job=JOBS.get(p);
        if (job==null) return;
        if (!golem || !NewbieMode.mayInitiate(p) || !valid(p,job)) {
            interrupt(p);
            return;
        }
        if (p.tickCount-job.start()<ForgeRules.FIT_TICKS) return;
        JOBS.remove(p);
        var piece=job.piece();
        if (job.install()) {
            p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            CustomData.update(DataComponents.CUSTOM_DATA,piece,tag -> tag.putUUID(MARK,p.getUUID()));
            p.setItemSlot(job.slot(),piece);
            PathPowers.reward(p,NS+"first_plating",BuiltInRegistries.ITEM.getKey(piece.getItem()).toString(),1);
        } else {
            p.setItemSlot(job.slot(),ItemStack.EMPTY);
            unbolt(piece);
            p.getInventory().placeItemBackInInventory(piece);
        }
        notice(p,job.install() ? "Plating installed." : "Plating removed.",true);
    }

    private static void immune(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        var source=e.getSource();
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && (source.is(DamageTypeTags.IS_FIRE)
                || source.is(DamageTypes.FREEZE) || source.is(DamageTypes.STARVE) || source.is(DamageTypes.WITHER)
                || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.SWEET_BERRY_BUSH)) && active(p))
            e.setCanceled(true);
    }

    private static void healing(LivingHealEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getAmount()>0 && active(p)) e.setCanceled(true);
    }

    static int repair(ServerPlayer p) {
        var iron=p.getMainHandItem();
        if (!NewbieMode.mayInitiate(p) || !active(p) || !iron.is(Items.IRON_INGOT) || p.getHealth()>=p.getMaxHealth())
            return notice(p,"A damaged Golem can repair with an iron ingot in hand.",false);
        iron.shrink(1);
        p.setHealth(Math.min(p.getMaxHealth(),p.getHealth()+8+2*PathPowers.rank(p,"golem/efficient_repairs")));
        return notice(p,"Chassis repaired.",true);
    }

    // Orb pickup repairs native equipment before it grants any remaining XP to the player.
    // Charge only from this positive award, never from stored levels or the original orb value.
    private static void experience(PlayerXpEvent.XpChange e) {
        if (e.getAmount()<=0 || !(e.getEntity() instanceof ServerPlayer p) || !NewbieMode.mayInitiate(p)
                || p.getHealth()>=p.getMaxHealth()) return;
        var chest=p.getItemBySlot(EquipmentSlot.CHEST);
        if (!bound(p,chest) || chest.getEnchantmentLevel(p.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.MENDING))<=0) return;
        int rank=PathPowers.rank(p,"golem/self_repair");
        int paid=ForgeRules.spareXp(e.getAmount(),p.getMaxHealth()-p.getHealth(),rank);
        e.setAmount(e.getAmount()-paid);
        p.setHealth(Math.min(p.getMaxHealth(),p.getHealth()+paid*ForgeRules.hpPerXp(rank)));
    }
}
