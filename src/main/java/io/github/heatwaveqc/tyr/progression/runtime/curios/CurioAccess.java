package io.github.heatwaveqc.tyr.progression.runtime.curios;

import com.google.common.collect.Multimap;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import java.lang.reflect.Method;
import java.util.Optional;

/** Optional, pinned Curios API bridge. No Curios classes link into standalone Progression. */
public final class CurioAccess {
    private static final Logger LOG = LogUtils.getLogger();
    private CurioAccess() {}
    private static final class Binding {
        static final Api API = load();
        private static Api load() {
            if (!ModList.get().isLoaded("curios")) return null;
            try { return new Api(); }
            catch (ReflectiveOperationException | LinkageError e) {
                LOG.error("Curios slot bridge unavailable; no slot grants or secondary book reads", e);
                return null;
            }
        }
    }
    private static final class Api {
        final java.lang.reflect.Constructor<?> context;
        final Method valid, inventory, find, stack, stacks, size, active, modifiers, add, remove;
        Api() throws ReflectiveOperationException {
            Class<?> curios = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            Class<?> handler = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            Class<?> slot = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
            Class<?> result = Class.forName("top.theillusivec4.curios.api.SlotResult");
            Class<?> slotContext = Class.forName("top.theillusivec4.curios.api.SlotContext");
            context = slotContext.getConstructor(String.class,LivingEntity.class,int.class,boolean.class,boolean.class);
            valid = curios.getMethod("isStackValid",slotContext,ItemStack.class);
            inventory = curios.getMethod("getCuriosInventory", LivingEntity.class);
            find = handler.getMethod("findCurio", String.class, int.class);
            stack = result.getMethod("stack");
            stacks = handler.getMethod("getStacksHandler", String.class);
            size = slot.getMethod("getSlots");
            active = handler.getMethod("isSlotActive", String.class, int.class);
            modifiers = handler.getMethod("getModifiers");
            add = handler.getMethod("addTransientSlotModifiers", Multimap.class);
            remove = handler.getMethod("removeSlotModifiers", Multimap.class);
        }
        Object inventory(LivingEntity entity) throws ReflectiveOperationException {
            return ((Optional<?>) inventory.invoke(null, entity)).orElse(null);
        }
    }
    private static boolean reported;
    private static void report(Exception error) {
        if (!reported) { reported = true; LOG.error("Curios slot bridge invocation failed", error); }
    }
    public static ItemStack equipped(LivingEntity entity, String slot, int index) {
        Api api = Binding.API;
        if (api == null) return ItemStack.EMPTY;
        try {
            Object inventory = api.inventory(entity);
            if (inventory == null) return ItemStack.EMPTY;
            Object result = ((Optional<?>) api.find.invoke(inventory, slot, index)).orElse(null);
            return result == null ? ItemStack.EMPTY : (ItemStack) api.stack.invoke(result);
        } catch (ReflectiveOperationException | RuntimeException e) { report(e); return ItemStack.EMPTY; }
    }
    public static boolean hasActiveSlot(LivingEntity entity, String slot, int index) {
        Api api = Binding.API;
        if (api == null) return false;
        try {
            Object inventory = api.inventory(entity);
            if (inventory == null) return false;
            Object handler = ((Optional<?>) api.stacks.invoke(inventory, slot)).orElse(null);
            return handler != null && index >= 0 && index < (int) api.size.invoke(handler)
                && (boolean) api.active.invoke(inventory, slot, index);
        } catch (ReflectiveOperationException | RuntimeException e) { report(e); return false; }
    }
    /** Query just the spellbook handler, including active slots provided outside Progression. */
    public static int spellbookSlots(Player player) {
        Api api=Binding.API;
        if(api==null)return 0;
        try{
            Object inventory=api.inventory(player);
            if(inventory==null)return 0;
            Object handler=((Optional<?>)api.stacks.invoke(inventory,"spellbook")).orElse(null);
            return handler==null?0:(int)api.size.invoke(handler);
        }catch(ReflectiveOperationException | RuntimeException e){report(e);return 0;}
    }

    /** Only used inside a provider equipment calculation, never inserted into Curios. */
    public static Object contribution(LivingEntity wearer,String slot,ItemStack item){
        Api api=Binding.API;
        if(api==null)return null;
        try{
            Object context=api.context.newInstance(slot,wearer,0,false,false);
            return api.stack.getDeclaringClass().getConstructor(api.context.getDeclaringClass(),ItemStack.class)
                .newInstance(context,item);
        }catch(ReflectiveOperationException e){report(e);return null;}
    }
    public static boolean payOffering(net.minecraft.server.level.ServerPlayer player, String slot) {
        if (sacrifice(player,slot)) return true;
        player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                "Requires a purchased " + slot + " slot. Empty its last equipment and cosmetic positions first."), true);
        return false;
    }
    private static boolean sacrifice(net.minecraft.server.level.ServerPlayer player, String slot) {
        Api api = Binding.API;
        if (api == null || player.getServer() == null || !player.getServer().isSameThread()) return false;
        try {
            Object inventory = api.inventory(player);
            if (inventory == null) return false;
            Object handler = ((Optional<?>) api.stacks.invoke(inventory, slot)).orElse(null);
            if (handler == null) return false;
            int last = (int) api.size.invoke(handler) - 1;
            // Curios also accepts tagged accessories in a universal "curio"
            // slot. Ask about the actual slot being removed, including datapack rules.
            return last >= 0 && (boolean) api.active.invoke(inventory, slot, last)
                && (boolean) api.valid.invoke(null,api.context.newInstance(slot,player,last,false,false),player.getMainHandItem())
                && new PurchasedSlot(handler).pay(player, slot);
        } catch (ReflectiveOperationException | RuntimeException e) { report(e); return false; }
    }
    /** Native tooltip lookup is primary-only. For the selected secondary
     * book, return the exact equipped stack and never a copy or another book. */
    public static ItemStack selectedSpellbookForTooltip(Player player) {
        int index = 0;
        try {
            Class<?> data = Class.forName("io.redspace.ironsspellbooks.player.ClientMagicData");
            Object manager = data.getMethod("getSpellSelectionManager").invoke(null);
            if (manager != null) {
                Object option = manager.getClass().getMethod("getSelection").invoke(manager);
                if (option != null) {
                    String id = (String) option.getClass().getField("slot").get(option);
                    index = io.github.heatwaveqc.tyr.progression.foundation.CurioCapacityMath.bookSlot(id);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) { report(e); return ItemStack.EMPTY; }
        return index >= 0 && hasActiveSlot(player,"spellbook",index)
            ? equipped(player,"spellbook",index) : ItemStack.EMPTY;
    }

    private static boolean same(AttributeModifier a, AttributeModifier b) {
        return a.id().equals(b.id()) && a.amount() == b.amount() && a.operation() == b.operation();
    }
    /** Reconcile only this engine's namespaced modifiers, never external provider grants. */
    @SuppressWarnings("unchecked")
    public static void reconcile(LivingEntity entity, Multimap<String, AttributeModifier> desired) {
        Api api = Binding.API;
        if (api == null) return;
        try {
            Object inventory = api.inventory(entity);
            if (inventory == null) return;
            Multimap<String, AttributeModifier> existing =
                (Multimap<String, AttributeModifier>) api.modifiers.invoke(inventory);
            var remove = com.google.common.collect.HashMultimap.<String, AttributeModifier>create();
            var add = com.google.common.collect.HashMultimap.<String, AttributeModifier>create();
            existing.entries().forEach(entry -> {
                ResourceLocation id = entry.getValue().id();
                if (id.getNamespace().equals("tyr_progression") && id.getPath().startsWith("curio_capacity/")
                    && desired.get(entry.getKey()).stream().noneMatch(wanted -> same(wanted, entry.getValue()))) remove.put(entry.getKey(), entry.getValue());
            });
            desired.entries().forEach(entry -> {
                if (existing.get(entry.getKey()).stream().noneMatch(old -> same(old, entry.getValue()))) add.put(entry.getKey(), entry.getValue());
            });
            if (!remove.isEmpty()) api.remove.invoke(inventory, remove);
            if (!add.isEmpty()) api.add.invoke(inventory, add);
        } catch (ReflectiveOperationException | RuntimeException e) { report(e); }
    }
}
