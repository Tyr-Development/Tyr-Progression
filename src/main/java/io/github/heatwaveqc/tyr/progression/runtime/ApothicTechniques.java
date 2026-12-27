package io.github.heatwaveqc.tyr.progression.runtime;

import net.minecraft.world.item.enchantment.Enchantment;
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
            .ifPresent(enchantment -> tool.enchant(enchantment, id.equals(CAPTURING) ? Math.min(enchantment.value().getMaxLevel(),level) : level));
    }
}
