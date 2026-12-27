package io.github.heatwaveqc.tyr.progression.runtime.paths.grove;

import io.github.heatwaveqc.tyr.progression.runtime.paths.forge.Plating;
import static io.github.heatwaveqc.tyr.progression.runtime.paths.grove.GrovePaths.*;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Bind repaired armor to one owner, slot and unique worn stack. Never add enchantments or copy loot. */
public final class Absorption {
    private static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,
        EquipmentSlot.LEGS,EquipmentSlot.FEET);
    private static final String MARK = NS+"absorption";
    private Absorption() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(Absorption::respawn);
        NeoForge.EVENT_BUS.addListener(Absorption::swap);
        NeoForge.EVENT_BUS.addListener(Absorption::changed);
    }

    private static boolean enabled(ServerPlayer p) {
        return data(p).getBoolean("absorb") && Dryad.rank(p,"armor_absorption")>0;
    }

    private static String key(EquipmentSlot slot) { return "absorbed_"+slot.getName(); }

    private static int progress(ServerPlayer p,EquipmentSlot slot,ItemStack stack) {
        if (stack.isEmpty() || !stack.isDamageableItem()) return 0;
        var record = data(p).getCompound(key(slot));
        var mark = stack.get(DataComponents.CUSTOM_DATA);
        if (mark==null || !record.hasUUID("id")) return 0;
        var tag = mark.copyTag();
        return tag.hasUUID(MARK) && record.getUUID("id").equals(tag.getUUID(MARK))
            ? record.getInt("repairs") : 0;
    }

    public static boolean bound(ServerPlayer p,ItemStack stack,boolean full) {
        if (!stack.has(DataComponents.CUSTOM_DATA)) return false;
        for (var slot : SLOTS) if (p.getItemBySlot(slot)==stack) {
            int repaired = progress(p,slot,stack);
            return repaired>0 && (!full || repaired>=stack.getMaxDamage()) && enabled(p);
        }
        return false;
    }

    private static void changed(net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.isAlive() && SLOTS.contains(e.getSlot())
            && !e.getFrom().isEmpty() && progress(p,e.getSlot(),e.getFrom())>0
            && progress(p,e.getSlot(),e.getTo())==0) data(p).remove(key(e.getSlot()));
    }

    private static void swap(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var slot = p.getEquipmentSlotForItem(event.getItemStack());
        if (SLOTS.contains(slot) && bound(p,p.getItemBySlot(slot),false)) event.setCanceled(true);
    }

    static int credit(int prior,int before,int after,int maximum) {
        return Math.min(maximum,prior+Math.max(0,before-after));
    }

    static void reconcile(ServerPlayer p,boolean dryad) {
        if (!dryad && !p.getPersistentData().contains(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)) return;
        var state = data(p);
        if (!state.getBoolean("absorb")) return;
        boolean enabled = dryad && enabled(p);
        boolean pulse = enabled && p.tickCount%(20*(10-Dryad.rank(p,"grafting")))==0 && Dryad.nourishment(p)>0;
        for (var slot : SLOTS) {
            var stack = p.getItemBySlot(slot);
            int prior = progress(p,slot,stack);
            if (prior==0) state.remove(key(slot));
            if (!pulse || !stack.isDamaged()) continue;
            int before = stack.getDamageValue();
            stack.setDamageValue(Math.max(0,before-1-Dryad.rank(p,"living_weave")));
            int next = credit(prior,before,stack.getDamageValue(),stack.getMaxDamage());
            if (next<=prior) continue;
            var record = state.getCompound(key(slot));
            if (prior==0) {
                var id = java.util.UUID.randomUUID();
                record.putUUID("id",id);
                CustomData.update(DataComponents.CUSTOM_DATA,stack,tag -> tag.putUUID(MARK,id));
            }
            record.putInt("repairs",next);
            state.put(key(slot),record);
            int bars = 10*next/stack.getMaxDamage();
            p.displayClientMessage(Component.literal(slot.getName()+"  "+"▰".repeat(bars)+"▱".repeat(10-bars)
                +" "+next+"/"+stack.getMaxDamage()).withColor(0x68de8a),true);
        }
    }

    static void release(ServerPlayer p) {
        for (var slot : SLOTS) {
            var stack = p.getItemBySlot(slot);
            if (progress(p,slot,stack)>0)
                CustomData.update(DataComponents.CUSTOM_DATA,stack,tag -> tag.remove(MARK));
            data(p).remove(key(slot));
        }
    }

    // Before vanilla drops (and consequently before LivingDropsEvent/grave collection).
    public static void retain(ServerPlayer p) {
        if (p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        for (var slot : SLOTS) {
            var stack = p.getItemBySlot(slot);
            int n = progress(p,slot,stack);
            boolean plating = Plating.bound(p,stack);
            if (n<=0 && !plating) continue;
            if ((plating || (n>=stack.getMaxDamage() && data(p).getBoolean("absorb") && active(p,DRYAD)))
                && !EnchantmentHelper.has(stack,EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                data(p).put("retain_"+slot.getName(),stack.save(p.registryAccess()));
                p.setItemSlot(slot,ItemStack.EMPTY);
            } else data(p).remove(key(slot));
        }
    }

    private static void respawn(PlayerEvent.Clone event) {
        if (!event.isWasDeath() || !(event.getEntity() instanceof ServerPlayer p)) return;
        var state = data(p);
        for (var slot : SLOTS) {
            String key = "retain_"+slot.getName();
            if (!state.contains(key)) continue;
            var stack = ItemStack.parseOptional(p.registryAccess(),state.getCompound(key));
            state.remove(key);
            if (p.getItemBySlot(slot).isEmpty()) p.setItemSlot(slot,stack);
            else p.getInventory().placeItemBackInInventory(stack);
        }
    }
}
