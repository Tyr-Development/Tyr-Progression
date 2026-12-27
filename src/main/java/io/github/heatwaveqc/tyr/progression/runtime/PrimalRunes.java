package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.foundation.PhysicalMasteryMath;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** Receipt levels for Primal Magick's own enchantment calculations. No extra rolls or item actions. */
public final class PrimalRunes {
    private PrimalRunes() {}
    private static final TagKey<Block> CROPS = TagKey.create(Registries.BLOCK, id("bounty_crops"));
    private static final TagKey<DamageType> SORCERY = TagKey.create(Registries.DAMAGE_TYPE,id("is_sorcery"));
    private static final TagKey<DamageType> MAGIC = TagKey.create(Registries.DAMAGE_TYPE,id("is_magic"));
    private static final ResourceKey<Enchantment> TREASURE = ResourceKey.create(Registries.ENCHANTMENT,id("treasure"));
    private static ResourceLocation id(String rune) {
        return ResourceLocation.fromNamespaceAndPath("primalmagick", rune);
    }
    private static int rank(ServerPlayer player, String rune) {
        return PathPowers.rank(player, "monk/primal_rune/" + rune);
    }
    private static Holder<Enchantment> enchantment(ServerPlayer player, String rune) {
        return player.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(id(rune)).orElse(null);
    }
    private static boolean enabled(ServerPlayer player) {
        return SoulHarvestRuntime.supported("primalmagick","6.0.7") && SoulHarvestRuntime.actor(player);
    }
    private static boolean unarmed(ServerPlayer player, LivingEntity victim, DamageSource source) {
        if (source == null || !Selectors.directFist(player, source) || !enabled(player)
                || !SoulHarvestRuntime.victim(player, victim)) return false;
        var weapon = source.getWeaponItem();
        return weapon == null || weapon.isEmpty();
    }

    /** Replace the mutually exclusive virtual Protection. Damage tags can overlap in 6.0.7. */
    public static double protection(ServerPlayer player, DamageSource source, double ordinary) {
        int level = rank(player,"aegis");
        if (level < 1 || !enabled(player)) return ordinary;
        return PhysicalMasteryMath.aegis(level,source.is(DamageTypeTags.IS_FIRE),source.is(DamageTypeTags.IS_FALL),
                source.is(DamageTypeTags.IS_EXPLOSION),source.is(DamageTypeTags.IS_PROJECTILE),source.is(MAGIC));
    }

    /** Break and Shear inspect the casting stack. Preserve pre-existing runes and all mana changes. */
    static void cast(ServerPlayer player, ItemStack wand, Runnable action) {
        int level = Math.min(3,rank(player,"treasure"));
        if (level < 1 || !enabled(player) || player.getData(ProgressionAttachments.INNER_WAND.get()) != wand) {
            action.run();
            return;
        }
        var holder = enchantment(player,"treasure");
        if (holder == null || wand.getEnchantmentLevel(holder) >= level) {
            action.run();
            return;
        }
        var original = wand.get(DataComponents.ENCHANTMENTS);
        try {
            wand.enchant(holder,level);
            action.run();
        } finally {
            if (original == null) wand.remove(DataComponents.ENCHANTMENTS);
            else wand.set(DataComponents.ENCHANTMENTS,original);
        }
    }

    /** Primal's count modifier takes max(Looting,Treasure) within the existing native loot formula. */
    public static int treasure(int nativeLevel, Holder<Enchantment> queried, LivingEntity attacker) {
        if (!(attacker instanceof ServerPlayer player) || !queried.is(TREASURE)) return nativeLevel;
        var context = NativeLootBonuses.currentFormula();
        if (context == null || context.getParamOrNull(LootContextParams.ATTACKING_ENTITY) != player
                || !(context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof LivingEntity victim)) return nativeLevel;
        var source = context.getParamOrNull(LootContextParams.DAMAGE_SOURCE);
        if (source == null || !source.is(SORCERY) || source.getEntity() != player || !enabled(player)
                || !SoulHarvestRuntime.victim(player,victim) || !player.getMainHandItem().isEmpty()
                || PathPowers.rank(player,"monk/primal_focus") < 1
                || player.getData(ProgressionAttachments.INNER_WAND.get()).isEmpty()) return nativeLevel;
        return Math.max(nativeLevel,Math.min(3,rank(player,"treasure")));
    }

    /** Supply only the component read by the current native attack phase. */
    public static ItemStack weapon(ItemStack real, Entity target, DamageSource source, boolean afterHit) {
        if (real != null && !real.isEmpty() || !(target instanceof LivingEntity victim)
                || !(source.getEntity() instanceof ServerPlayer player) || !unarmed(player,victim,source)) return real;
        ItemStack blade = ItemStack.EMPTY;
        if (afterHit) {
            blade = apply(player, blade, "enderlock");
            blade = apply(player, blade, "rending");
            blade = apply(player, blade, "lifesteal");
        } else {
            // Judgment is the sole damage enchantment on this empty-hand attack.
            blade = apply(player, blade, "judgment");
        }
        return blade.isEmpty() ? real : blade;
    }
    private static ItemStack apply(ServerPlayer player, ItemStack blade, String name) {
        int level = rank(player,name);
        if (level < 1) return blade;
        var holder = enchantment(player,name);
        if (holder == null) return blade;
        if (blade.isEmpty()) blade = new ItemStack(Items.DIAMOND_SWORD);
        blade.enchant(holder, Math.min(level,holder.value().getMaxLevel()));
        return blade;
    }

    /** The modifier retains its killed-by-player check, affinity, head tags, chance and duplicate check. */
    public static int loot(LootContext context, ResourceKey<Enchantment> key) {
        boolean head = key.location().equals(id("guillotine"));
        if (!head && !key.location().equals(id("essence_thief"))) return 0;
        if (!(context.getParamOrNull(LootContextParams.ATTACKING_ENTITY) instanceof ServerPlayer player)
                || !(context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof LivingEntity victim)
                || !unarmed(player,victim,context.getParamOrNull(LootContextParams.DAMAGE_SOURCE))) return 0;
        if (head && (ActiveEffects.has(player,"iesnium_butcher")
                || PathPowers.rank(player,"monk/eidolon_cleaving_axe") > 0)) return 0;
        return Math.min(head ? 5 : 4, rank(player,key.location().getPath()));
    }

    /** Only called for an authorized barehand loot computation after Silk and shears have exited. */
    static ItemStack harvest(ServerPlayer player, BlockState state, ItemStack tool) {
        String name;
        if (state.is(CROPS)) name = "bounty";
        else if (tool.is(ItemTags.PICKAXES)) name = "lucky_strike";
        else return tool;
        if (!enabled(player)) return tool;
        int level = rank(player,name);
        if (level < 1) return tool;
        var holder = enchantment(player,name);
        if (holder == null) return tool;
        // A crop may be naturally hand-harvestable. Carry the paid rune without supplying a new tool tier.
        if (tool.isEmpty()) tool = new ItemStack(Items.STICK);
        tool.enchant(holder, Math.min(level,holder.value().getMaxLevel()));
        return tool;
    }
}
