package io.github.heatwaveqc.tyr.progression.runtime.paths.forge;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.forge.ForgePaths.*;

import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.runtime.NewbieMode;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Permanent native changes belong to actual new equipment, never the current holder's projections. */
public final class Smithing {
    private static final List<Item> APPRENTICESHIP=List.of(Items.ANVIL,Items.IRON_HELMET,Items.IRON_CHESTPLATE,
        Items.IRON_LEGGINGS,Items.IRON_BOOTS,Items.IRON_SWORD,Items.IRON_AXE,Items.IRON_HOE,Items.IRON_PICKAXE,Items.IRON_SHOVEL);
    private static final String APOTHEOSIS="dev.shadowsoffire.apotheosis.";
    private static final String MAKER=NS+"apprentice", REFORGED="reforged/";
    private Smithing() {}

    private static boolean upgrade(Item item) {
        return item!=Items.ANVIL && item!=Items.IRON_HOE && APPRENTICESHIP.contains(item);
    }

    private static boolean supported() {
        return ModList.get().getModContainerById("apotheosis")
            .filter(mod -> mod.getModInfo().getVersion().toString().equals("8.9.0")).isPresent();
    }

    private static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    public static String missing(ServerPlayer p) {
        if (!supported()) return "Requires Apotheosis 8.9.0.";
        var state=p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)
            .getCompound(NS+"forge");
        var out=new StringJoiner(", ");
        for (var item:APPRENTICESHIP) {
            String name=item.getDefaultInstance().getHoverName().getString();
            if (!state.getBoolean(id(item))) out.add("craft "+name);
            else if (upgrade(item) && !state.getBoolean(REFORGED+id(item))) out.add("reforge "+name+" to Uncommon+");
        }
        return out.toString();
    }

    static boolean qualified(ServerPlayer p) {
        if (!NewbieMode.mayInitiate(p) || !supported()) return false;
        var state=data(p);
        for (var item:APPRENTICESHIP)
            if (!state.getBoolean(id(item)) || upgrade(item) && !state.getBoolean(REFORGED+id(item))) return false;
        return true;
    }

    private static boolean fresh(Container grid) {
        boolean material=false;
        for (int i=0;i<grid.getContainerSize();i++) {
            var input=grid.getItem(i);
            if (input.isDamageableItem()) return false;
            if (!input.isEmpty()) material=true;
        }
        return material;
    }

    static void crafted(PlayerEvent.ItemCraftedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NewbieMode.mayInitiate(p) || !fresh(e.getInventory())) return;
        var stack=e.getCrafting();
        if (APPRENTICESHIP.contains(stack.getItem())) data(p).putBoolean(id(stack.getItem()),true);
        if (stack.isDamageableItem() && PathPowers.active(p,SMITH))
            PathPowers.reward(p,NS+"first_forging",id(stack.getItem()),1);
    }

    private static int rank(ServerPlayer p,String skill) {
        return PathPowers.rank(p,"smith/"+skill);
    }

    private static boolean roll(ServerPlayer p,int chance) {
        return chance>0 && p.getRandom().nextInt(100)<chance;
    }

    // Runs for each individual ResultSlot transfer, including each shift-craft iteration.
    // Work on a copy so an unsuccessful take can restore the exact original preview.
    public static Runnable prepare(ServerPlayer p,ResultContainer output,Container grid) {
        var original=output.getItem(0);
        if (!original.isDamageableItem() || original.getCount()!=1 || original.isDamaged()
                || !NewbieMode.mayInitiate(p) || !fresh(grid)) return () -> {};
        boolean smith=rank(p,"body")>0;
        boolean apprentice=!smith && upgrade(original.getItem()) && supported()
            && !data(p).getBoolean(REFORGED+id(original.getItem()));
        if (!smith && !apprentice) return () -> {};
        var gear=original.copy();
        if (apprentice) CustomData.update(DataComponents.CUSTOM_DATA,gear,tag -> tag.putUUID(MAKER,p.getUUID()));
        else gear=improve(p,gear);
        var ready=gear;
        output.setItem(0,ready);
        return () -> {
            if (output.getItem(0)==ready && ready.getCount()==original.getCount()) output.setItem(0,original);
        };
    }

    private static ItemStack improve(ServerPlayer p,ItemStack gear) {
        boolean master=roll(p,3*rank(p,"masterwork"));
        int quality=3*rank(p,"durability")*(master ? 2 : 1);
        if (quality>0) {
            long wear=gear.getMaxDamage();
            gear.set(DataComponents.MAX_DAMAGE,(int)Math.min(Integer.MAX_VALUE,wear+(wear*quality+99)/100));
        }
        int bonus=(master ? 1 : 0)+(roll(p,10*rank(p,"runes")) ? 1 : 0);
        enchant(p,gear,rank(p,"unbreaking"),bonus,Enchantments.UNBREAKING);
        int edge=rank(p,"edge");
        enchant(p,gear,edge,bonus,Enchantments.SHARPNESS);
        enchant(p,gear,edge,bonus,Enchantments.POWER);
        enchant(p,gear,edge,bonus,Enchantments.IMPALING);
        enchant(p,gear,rank(p,"protection"),bonus,Enchantments.PROTECTION);
        enchant(p,gear,rank(p,"efficiency"),bonus,Enchantments.EFFICIENCY);
        if (roll(p,2*rank(p,"arcane"))) {
            enchant(p,gear,10,0,Enchantments.MENDING);
            gear=affix(p,gear);
        }
        return gear;
    }

    // The three native result slots preview copies. Only onTake empties the original,
    // spends material and replaces the player's seed. Observe both sides of that click.
    public static Runnable observeReforge(AbstractContainerMenu menu,int slot,ServerPlayer p) {
        if (slot<3 || slot>5 || !menu.getClass().getName().equals(APOTHEOSIS+"affix.reforging.ReforgingMenu")
                || !supported() || !NewbieMode.mayInitiate(p)) return null;
        var input=menu.getSlot(0).getItem();
        var result=menu.getSlot(slot).getItem();
        if (!upgrade(input.getItem()) || !result.is(input.getItem()) || input.getCount()!=1 || result.getCount()!=1)
            return null;
        String item=id(input.getItem());
        var state=data(p);
        if (!state.getBoolean(item) || state.getBoolean(REFORGED+item)) return null;
        var tag=input.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        if (!tag.hasUUID(MAKER) || !p.getUUID().equals(tag.getUUID(MAKER)) || !uncommon(result)) return null;
        int materials=menu.getSlot(1).getItem().getCount();
        int seed=p.getPersistentData().getInt("apoth_reforge_seed");
        return () -> {
            if (ForgeRules.settled(menu.getSlot(0).getItem().isEmpty(),materials,menu.getSlot(1).getItem().getCount(),
                    seed,p.getPersistentData().getInt("apoth_reforge_seed")))
                state.putBoolean(REFORGED+item,true);
        };
    }

    private static boolean uncommon(ItemStack result) {
        try {
            var floor=Class.forName(APOTHEOSIS+"data.Rarities").getField("UNCOMMON").get(null);
            var actual=MxpReflect.staticCall(APOTHEOSIS+"affix.AffixHelper","getRarity",result);
            return MxpReflect.call(floor,"getOptional") instanceof java.util.Optional<?> threshold
                && MxpReflect.call(actual,"getOptional") instanceof java.util.Optional<?> rarity
                && threshold.isPresent() && rarity.isPresent()
                && MxpReflect.call(threshold.get(),"sortIndex") instanceof Integer minimum
                && MxpReflect.call(rarity.get(),"sortIndex") instanceof Integer index && index>=minimum;
        } catch (ReflectiveOperationException | LinkageError unsupported) {
            return false;
        }
    }

    private static void enchant(ServerPlayer p,ItemStack gear,int rank,int bonus,ResourceKey<Enchantment> key) {
        if (rank<=0) return;
        var enchant=p.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(key).orElse(null);
        if (enchant==null || !gear.supportsEnchantment(enchant) || !roll(p,10*rank)) return;
        for (var other:gear.getTagEnchantments().keySet())
            if (!other.equals(enchant) && !Enchantment.areCompatible(enchant,other)) return;
        int level=ForgeRules.enchantmentLevel(rank,bonus,enchant.value().getMaxLevel());
        if (level>gear.getTagEnchantments().getLevel(enchant)) gear.enchant(enchant,level);
    }

    // Apotheosis 8.9.0 owns category eligibility, player tier, luck and weighted loot rules.
    // Unknown providers, pre-affixed gear and partial/failed generation preserve the vanilla craft.
    private static ItemStack affix(ServerPlayer p,ItemStack gear) {
        if (!supported()) return gear;
        String helper=APOTHEOSIS+"affix.AffixHelper";
        var prior=MxpReflect.staticCall(helper,"getRarity",gear);
        if (prior==null || !Boolean.FALSE.equals(MxpReflect.call(prior,"isBound"))
                || !(MxpReflect.staticCall(helper,"getAffixes",gear) instanceof Map<?,?> old) || !old.isEmpty()) return gear;
        var context=MxpReflect.staticCall(APOTHEOSIS+"tiers.GenContext","forPlayer",p);
        if (context==null) return gear;
        var rarity=MxpReflect.staticCall(APOTHEOSIS+"loot.LootRarity","random",context);
        if (rarity==null) return gear;
        var made=MxpReflect.staticCall(APOTHEOSIS+"loot.LootController","createLootItem",gear.copy(),rarity,context);
        if (made instanceof ItemStack result && result.is(gear.getItem()) && result.getCount()==1
                && MxpReflect.staticCall(helper,"getAffixes",result) instanceof Map<?,?> added && !added.isEmpty())
            return result;
        return gear;
    }

    public static int finishAnvil(ServerPlayer p,ItemStack output,int cost) {
        if (output.isEmpty() || cost<=0 || !NewbieMode.mayInitiate(p) || rank(p,"body")==0) return cost;
        output.remove(DataComponents.REPAIR_COST);
        return ForgeRules.anvilCost(cost,rank(p,"economy"));
    }

    public static boolean preserve(ServerPlayer p,ItemStack equipment,ItemStack material) {
        return !material.isEmpty() && !material.isDamageableItem() && equipment.isDamaged()
            && equipment.getItem().isValidRepairItem(equipment,material) && NewbieMode.mayInitiate(p)
            && rank(p,"body")>0 && roll(p,5*rank(p,"conservation"));
    }
}
