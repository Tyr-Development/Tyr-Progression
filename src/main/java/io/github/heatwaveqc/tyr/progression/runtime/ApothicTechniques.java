package io.github.heatwaveqc.tyr.progression.runtime;

import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentTarget;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Holder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions;
import io.github.heatwaveqc.tyr.progression.enchanting.foundation.EnchantingProviderPolicy;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpPlayerPolicy;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** Provide temporary equipment to Apothic Enchanting. The provider alone processes
 * drop eligibility, enchantment effects, the airborne penalty and XP conversion. */
public final class ApothicTechniques {
    private static final String TYPE = "apothic_enchantment";
    private static final String CAPTURING = "apothic_spawners:capturing";
    private static final String SEVERING = "reliquary:severing";
    private static final String TEMPTING = "apothic_enchanting:tempting";
    private static final String WOOL = "apothic_enchanting:growth_serum";
    private static final String ICE = "apothic_enchanting:icy_thorns";
    private static final String REBOUND = "apothic_enchanting:rebounding";
    private static final String FOOTING = "apothic_enchanting:stable_footing";

    private ApothicTechniques() {}

    public static void register() {
        if (EnchantingProviderPolicy.techniques(NeoForgeProviderVersions.runtime()))
            PassivePowers.register(FOOTING, p -> ToolForms.usable(p) && rank(p, FOOTING) > 0
                ? Set.of(FOOTING) : Set.of());
    }

    private static int rank(ServerPlayer player, String enchantment) {
        int rank = 0;
        for (var active : ActiveEffects.type(player, TYPE)) {
            if (active.effect().selector().equals(enchantment)) rank = Math.max(rank, active.rank());
        }
        return rank;
    }

    public static boolean stableFooting(Player player) {
        if (ForbiddenPrisms.seaFooting(player)) return true;
        if (player instanceof ServerPlayer server) return PassivePowers.active(server, FOOTING);
        return ClientPowerSnapshot.leased(player, FOOTING) && player.getMainHandItem().isEmpty()
            && ClothingApi.isUnarmored(player);
    }

    static void enchantPickaxe(ServerPlayer player, ItemStack tool) {
        if (tool.is(ItemTags.PICKAXES)) {
            String id = "apothic_enchanting:boon_of_the_earth";
            enchant(player, tool, id, rank(player, id));
        }
    }

    private static boolean handsFree(ServerPlayer player) {
        return player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()
            && MxpPlayerPolicy.eligible(player) && !NewbieMode.isNewbie(player);
    }

    /** Like the provider's TemptGoal extension, only augment a failed item check. */
    public static boolean tempting(LivingEntity candidate) {
        if (!(candidate instanceof ServerPlayer player) || !handsFree(player) || rank(player,TEMPTING)<1) return false;
        var id=ResourceLocation.parse(TEMPTING);
        var holder=player.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(id);
        return holder.isPresent() && holder.get().value().effects().keySet().stream()
            .anyMatch(type -> id.equals(BuiltInRegistries.ENCHANTMENT_EFFECT_COMPONENT_TYPE.getKey(type)));
    }

    /** Same non-sneaking bonemeal use as ApothEnchEvents.rightClick. A tool
     * form has no durability, so pay the loaded cost as food exhaustion instead. */
    static boolean bless(ServerPlayer player,ItemStack tool,net.minecraft.core.BlockPos pos) {
        if (player.isShiftKeyDown() || !handsFree(player) || !player.canInteractWithBlock(pos,0)) return false;
        String id="apothic_enchanting:natures_blessing";
        int earned=rank(player,id);
        if (earned<1) return false;
        var holder=player.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(ResourceLocation.parse(id));
        var component=BuiltInRegistries.ENCHANTMENT_EFFECT_COMPONENT_TYPE
                .getOptional(ResourceLocation.parse("apothic_enchanting:bonemeal_crops"));
        if (holder.isEmpty() || component.isEmpty() || !(holder.get().value().effects().get(component.get())
                instanceof net.minecraft.world.item.enchantment.LevelBasedValue cost)) return false;
        int power=Math.min(earned,holder.get().value().getMaxLevel());
        int exhaustion=Math.max(0,(int)cost.calculate(power));
        var food=player.getFoodData();
        if (exhaustion>0 && (food.getFoodLevel()==0 || food.getExhaustionLevel()+exhaustion>40)) return false;
        var hoe=tool.copy();
        hoe.enchant(holder.get(),power);
        if (!net.minecraft.world.item.BoneMealItem.applyBonemeal(hoe,player.serverLevel(),pos,player)) return false;
        player.causeFoodExhaustion(exhaustion);
        return true;
    }

    static void shearing(ServerPlayer player,ItemStack tool) {
        // Apothic's IShearable callback sees precisely this stack on the real shear.
        enchant(player,tool,WOOL,rank(player,WOOL));
    }

    /** Run only these earned victim effects. Re-entering the whole enchantment
     * helper here would also replay the attacker's own enchantments. */
    public static void defend(ServerLevel level,Entity victim,DamageSource source) {
        if (!(victim instanceof ServerPlayer player) || !(source.getEntity() instanceof LivingEntity attacker)
                || attacker==player || source.getDirectEntity()!=attacker || !handsFree(player)) return;
        int ice=0,rebound=0;
        for (var active : ActiveEffects.type(player,TYPE)) {
            String id=active.effect().selector();
            if (id.equals(ICE)) ice=Math.max(ice,active.rank());
            if (id.equals(REBOUND)) rebound=Math.max(rebound,active.rank());
        }
        defend(level,player,source,ICE,ice);
        defend(level,player,source,REBOUND,rebound);
    }

    private static void defend(ServerLevel level,ServerPlayer player,DamageSource source,String id,int rank) {
        if (rank<1) return;
        level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(ResourceLocation.parse(id))
            .ifPresent(holder -> {
                var enchantment=holder.value();
                int power=Math.min(rank,enchantment.getMaxLevel());
                var armor=new ItemStack(Items.DIAMOND_CHESTPLATE);
                armor.enchant(holder,power);
                enchantment.doPostAttack(level,power,new EnchantedItemInUse(armor,EquipmentSlot.CHEST,player),
                        EnchantmentTarget.VICTIM,player,source);
            });
    }

    /** Only the Spawners handler sees this temporary weapon. It owns the one roll and the blacklist. */
    public static ItemStack capturing(ItemStack original,LivingDropsEvent event) {
        if (!original.isEmpty() || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || !eligible(player,event.getSource())) return original;
        int earned=rank(player,CAPTURING);
        if (earned<1) return original;
        var sword=new ItemStack(Items.DIAMOND_SWORD);
        enchant(player,sword,CAPTURING,earned);
        return sword;
    }

    private static boolean eligible(ServerPlayer player,DamageSource source) {
        return source!=null && player.getOffhandItem().isEmpty() && Selectors.directFist(player,source)
            && MxpPlayerPolicy.eligible(player) && !NewbieMode.isNewbie(player);
    }

    /** Reliquary uses vanilla random_chance_with_enchanted_bonus. Leave RNG and loot tables alone. */
    static int severing(int physical,Holder<Enchantment> enchantment,
                        LivingEntity attacker) {
        var context=NativeLootBonuses.currentFormula();
        if (context==null || !(attacker instanceof ServerPlayer player)
                || context.getParamOrNull(LootContextParams.ATTACKING_ENTITY)!=player
                || !(context.getParamOrNull(LootContextParams.THIS_ENTITY)
                    instanceof LivingEntity)
                || !eligible(player,context.getParamOrNull(LootContextParams.DAMAGE_SOURCE)))
            return physical;
        return Math.max(physical,Math.min(enchantment.value().getMaxLevel(),rank(player,SEVERING)));
    }

    public static ItemStack weapon(ItemStack original, LivingDropsEvent event) {
        var source = event.getSource();
        if (!original.isEmpty() || !(source.getEntity() instanceof ServerPlayer player)
                || !Selectors.directFist(player, source)
                || !MxpPlayerPolicy.eligible(player) || NewbieMode.isNewbie(player)) return original;
        ItemStack sword = ItemStack.EMPTY;
        for (var active : ActiveEffects.type(player, TYPE)) {
            String id = active.effect().selector();
            if (!id.equals("apothic_enchanting:knowledge_of_the_ages") && !id.equals("apothic_enchanting:scavenger")) continue;
            if (sword.isEmpty()) sword = new ItemStack(Items.DIAMOND_SWORD);
            enchant(player, sword, id, active.rank());
        }
        return sword.isEmpty() ? original : sword;
    }

    private static void enchant(ServerPlayer player, ItemStack tool, String id, int level) {
        if (level < 1) return;
        player.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(ResourceLocation.parse(id))
            .ifPresent(enchantment -> tool.enchant(enchantment, Math.min(enchantment.value().getMaxLevel(),level)));
    }
}
