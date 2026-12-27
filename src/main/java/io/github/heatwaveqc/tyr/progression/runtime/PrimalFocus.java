package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** One native wand owns all nine source balances, spell packages and selected index.
 * The same paid assembly is reconfigured at a real table, never refilled by swapping. */
public final class PrimalFocus {
    private PrimalFocus() {}
    private static final List<String> CORES = List.of("bamboo","blaze_rod","bone","coral","dark_primal",
            "heartwood","moonwood","obsidian","primal","pure_primal","purpur","sunwood");
    private static final List<String> CAPS = List.of("iron","gold","primalite","hexium","hallowsteel");
    private static final List<String> GEMS = List.of("apprentice","adept","wizard","archmage");
    private static ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath("primalmagick",name); }

    public static void remember(ServerPlayer player,String receipt,ItemStack offered) {
        if (receipt.equals(IntrinsicFocus.ROOT + "primal_mastery_1")
                && BuiltInRegistries.ITEM.getKey(offered.getItem()).equals(id("mundane_wand")))
            player.setData(ProgressionAttachments.INNER_WAND.get(),offered.copyWithCount(1));
    }

    private static ItemStack selected(ServerPlayer player,String type,List<String> choices) {
        for (String material : choices) {
            String component = material + "_wand_" + type + "_item";
            if (PathPowers.rank(player,"monk/primal_" + component) > 0)
                return BuiltInRegistries.ITEM.getOptional(id(component)).map(item -> item.getDefaultInstance()).orElse(ItemStack.EMPTY);
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack craft(ServerPlayer player,String recipe,List<ItemStack> components) {
        var holder = player.serverLevel().getRecipeManager().byKey(id(recipe)).orElse(null);
        if (holder == null) return ItemStack.EMPTY;
        var input = CraftingInput.of(components.size(),1,components);
        if (!Boolean.TRUE.equals(call(holder.value(),"matches",input,player.level()))) return ItemStack.EMPTY;
        return call(holder.value(),"assemble",input,player.registryAccess()) instanceof ItemStack result
                ? result : ItemStack.EMPTY;
    }

    private static boolean assemble(ServerPlayer player,ItemStack before) {
        var core = selected(player,"core",CORES);
        var gem = selected(player,"gem",GEMS);
        var cap = selected(player,"cap",CAPS);
        if (core.isEmpty() || gem.isEmpty() || cap.isEmpty()) return false;
        var after = craft(player,"wand_assembly",List.of(core,gem,cap,cap.copy()));
        if (!BuiltInRegistries.ITEM.getKey(after.getItem()).equals(id("modular_wand"))) return false;
        var sources = staticCall("com.verdantartifice.primalmagick.common.sources.Sources","getAllSorted");
        if (!(sources instanceof List<?> list) || list.isEmpty()) return false;
        for (var source : list) {
            if (!(call(before.getItem(),"getMana",before,source) instanceof Integer amount) || amount < 0
                    || !(call(after.getItem(),"getMaxMana",after,source) instanceof Integer maximum) || maximum < amount) return false;
            call(after.getItem(),"setMana",after,source,amount);
            if (!amount.equals(call(after.getItem(),"getMana",after,source))) return false;
        }
        if (!(call(before.getItem(),"getSpells",before) instanceof List<?> spells)) return false;
        for (var spell : spells)
            if (!Boolean.TRUE.equals(call(after.getItem(),"addSpell",after,spell))) return false;
        if (!spells.isEmpty()) {
            var index = call(before.getItem(),"getActiveSpellIndex",before);
            if (!Boolean.TRUE.equals(call(after.getItem(),"setActiveSpellIndex",after,index))) return false;
        }
        player.setData(ProgressionAttachments.INNER_WAND.get(),after);
        return true;
    }

    private static boolean inscribe(ServerPlayer player,ItemStack wand) {
        var scroll = player.getOffhandItem();
        if (scroll.isEmpty()) return false;
        var after = craft(player,"wand_inscription",List.of(wand.copy(),scroll.copyWithCount(1)));
        if (!after.is(wand.getItem()) || !(call(wand.getItem(),"getSpellCount",wand) instanceof Integer old)
                || !Integer.valueOf(old+1).equals(call(after.getItem(),"getSpellCount",after))) return false;
        scroll.shrink(1);
        player.getInventory().setChanged();
        player.setData(ProgressionAttachments.INNER_WAND.get(),after);
        return true;
    }

    private static String cycle(ItemStack wand) {
        if (!(call(wand.getItem(),"getSpellCount",wand) instanceof Integer count) || count <= 0
                || !(call(wand.getItem(),"getActiveSpellIndex",wand) instanceof Integer current))
            return "Inscribe a spell with a real scroll at a Wand Inscription Table.";
        int next = Math.floorMod(current + 1,count);
        return Boolean.TRUE.equals(call(wand.getItem(),"setActiveSpellIndex",wand,next))
                ? "Primal spell " + (next+1) + " / " + count : "Cannot change this spell.";
    }

    static ItemStack prepare(ServerPlayer player) {
        var wand = player.getData(ProgressionAttachments.INNER_WAND.get());
        if (wand.isEmpty()) {
            wand = BuiltInRegistries.ITEM.get(id("mundane_wand")).getDefaultInstance();
            if (wand.isEmpty()) return ItemStack.EMPTY;
            player.setData(ProgressionAttachments.INNER_WAND.get(),wand);
        }
        if (!player.isShiftKeyDown()) return wand;
        String message;
        if (player.pick(player.blockInteractionRange(),1,false) instanceof BlockHitResult hit
                && hit.getType()==HitResult.Type.BLOCK && player.level().mayInteract(player,hit.getBlockPos())) {
            var station = BuiltInRegistries.BLOCK.getKey(player.level().getBlockState(hit.getBlockPos()).getBlock());
            if (station.equals(id("wand_assembly_table")))
                message = assemble(player,wand) ? "Wand assembled." : "Select a core, gem and caps that fit your mana and spells.";
            else if (station.equals(id("wand_inscription_table")))
                message = inscribe(player,wand) ? "Spell inscribed." : "Hold a valid scroll in your offhand and leave a spell slot open.";
            else message = cycle(wand);
        } else message = cycle(wand);
        player.displayClientMessage(Component.literal(message),true);
        return ItemStack.EMPTY;
    }
}
