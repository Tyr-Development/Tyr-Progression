package io.github.heatwaveqc.tyr.progression.runtime.relics;

import io.github.heatwaveqc.tyr.progression.runtime.EquipmentExclusion;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.EnderManAngerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;

/** Ars queries its own worn-item view, Elemental asks for specific SlotResults, and
 * Additions must spend the retained charm's charges. Never extend a player's inventory. */
public final class ArsAccessories {
    private ArsAccessories() {}
    public static final String ROOT = "tyr_progression:unlimited/ars_gear/";
    private static final String CHARMS = "com.github.jarva.arsadditions.setup.registry.CharmRegistry";
    private static final Set<String> PROVIDERS = Set.of("ars_nouveau","ars_elemental","ars_elemancy","ars_additions");

    static void register() {
        NeoForge.EVENT_BUS.addListener(ArsAccessories::transfer);
        NeoForge.EVENT_BUS.addListener(ArsAccessories::mask);
    }

    static boolean matches(ResourceLocation id) { return PROVIDERS.contains(id.getNamespace()); }
    static boolean radial(ResourceLocation id) {
        return id.getNamespace().equals("ars_nouveau") && id.getPath().equals("alchemists_crown");
    }
    static String key(ResourceLocation id) { return id.getNamespace()+"/"+id.getPath(); }
    static boolean active(ServerPlayer player,ResourceLocation id) {
        if (PathPowers.rank(player,"monk/ars_gear/"+key(id))<1) return false;
        return !id.getPath().endsWith("_focus") || !EquipmentExclusion.wearing(player,List.of("#curios:an_focus"));
    }

    /** All appended slots are immutable, detached copies. Native spell, discount and
     * radial-menu reads work without exposing the stored stack to inventory writers. */
    private record Equipped(List<ItemStack> items) implements IItemHandlerModifiable {
        public int getSlots() { return items.size(); }
        public ItemStack getStackInSlot(int slot) { return items.get(slot).copy(); }
        public int getSlotLimit(int slot) { return 1; }
        public boolean isItemValid(int slot,ItemStack stack) { return false; }
        public ItemStack insertItem(int slot,ItemStack stack,boolean simulate) { return stack; }
        public ItemStack extractItem(int slot,int amount,boolean simulate) { return ItemStack.EMPTY; }
        public void setStackInSlot(int slot,ItemStack stack) { throw new UnsupportedOperationException("Internalized Ars accessory"); }
    }

    public static IItemHandlerModifiable equipped(LivingEntity player,IItemHandlerModifiable physical) {
        var active = RelicAssimilation.ars(player);
        if (active.isEmpty()) return physical;
        var view = new Equipped(active.stream().map(InnerRelic::stack).toList());
        return physical==null ? view : new CombinedInvWrapper(physical,view);
    }

    public static List<Object> elemental(LivingEntity player, Predicate<ItemStack> filter) {
        var result = new ArrayList<Object>();
        for (var relic : RelicAssimilation.ars(player)) {
            var stack = relic.stack().copy();
            if (!filter.test(stack)) continue;
            try {
                var context = Class.forName("top.theillusivec4.curios.api.SlotContext");
                var slot = context.getConstructor(String.class,LivingEntity.class,int.class,boolean.class,boolean.class)
                        .newInstance(relic.slot(),player,0,false,false);
                result.add(Class.forName("top.theillusivec4.curios.api.SlotResult")
                        .getConstructor(context,ItemStack.class).newInstance(slot,stack));
            } catch (ReflectiveOperationException | LinkageError missing) {
                return List.of();
            }
        }
        return result;
    }

    public static ItemStack charm(LivingEntity player,Object type) {
        for (var relic : RelicAssimilation.ars(player))
            if (relic.slot().equals("charm") && Boolean.TRUE.equals(staticCall(CHARMS,"isEnabled",type,relic.stack())))
                return relic.stack();
        return ItemStack.EMPTY;
    }

    private static void mask(EnderManAngerEvent event) {
        for (var relic : RelicAssimilation.ars(event.getPlayer())) {
            var stack = relic.stack();
            if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals("ender_mask_charm")
                    && Boolean.TRUE.equals(call(stack.getItem(),"isEnderMask",event.getPlayer(),event.getEntity()))) {
                event.setCanceled(true);
                return;
            }
        }
    }

    public static boolean conditional(LivingEntity player,boolean snow) {
        for (var relic : RelicAssimilation.ars(player)) {
            String name = BuiltInRegistries.ITEM.getKey(relic.stack().getItem()).getPath();
            if (name.equals(snow ? "powdered_snow_walk_charm" : "golden_charm")
                    && Boolean.TRUE.equals(call(relic.stack().getItem(),snow ? "canWalkOnPowderedSnow" : "makesPiglinsNeutral",player)))
                return true;
        }
        return false;
    }

    private static int charges(ItemStack stack) {
        return staticCall(CHARMS,"getCharges",stack) instanceof Integer n ? n : -1;
    }

    /** The donor must be charged by the native Imbuement Chamber. Both charge
     * writes are verified on copies before committing the transfer. */
    private static void transfer(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isShiftKeyDown()
                || event.getHand()!=InteractionHand.MAIN_HAND || player.containerMenu!=player.inventoryMenu) return;
        var hand = player.getMainHandItem();
        if (hand.getCount()!=1 || !BuiltInRegistries.ITEM.getKey(hand.getItem()).getNamespace().equals("ars_additions")) return;
        for (var relic : RelicAssimilation.ars(player)) {
            var stored = relic.stack();
            if (!relic.slot().equals("charm") || !stored.is(hand.getItem())) continue;
            int from = charges(hand), to = charges(stored), max = stored.getMaxDamage();
            if (from<=0 || from>hand.getMaxDamage() || to<0 || to>=max) return;
            int amount = Math.min(from,max-to);
            var donor = hand.copy();
            var recipient = stored.copy();
            staticCall(CHARMS,"useCharges",donor,amount);
            staticCall(CHARMS,"setCharges",recipient,to+amount);
            if (charges(donor)!=from-amount || charges(recipient)!=to+amount) return;
            hand.applyComponents(donor.getComponentsPatch());
            stored.applyComponents(recipient.getComponentsPatch());
            player.getInventory().setChanged();
            player.displayClientMessage(Component.literal("Inner charm charges " + (to+amount) + " / " + max),true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
    }
}
