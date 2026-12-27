package io.github.heatwaveqc.tyr.progression.runtime;

import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.library.scope.InvocationScope;
import io.github.heatwaveqc.tyr.progression.foundation.UndeadDominionPolicy;
import io.github.heatwaveqc.tyr.progression.runtime.forms.LichServantEffects;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * Computes virtual vanilla loot-enchantment levels for native loot contexts
 * and the legacy formula fallback. Never alters held ItemStacks or rolls loot.
 */
public final class NativeLootBonuses {
    private NativeLootBonuses() {}

    private static final ResourceKey<Enchantment> SEVERING =
        ResourceKey.create(Registries.ENCHANTMENT,ResourceLocation.parse("reliquary:severing"));

    public static int weaponLevel(int level,Holder<Enchantment> enchantment,LivingEntity attacker) {
        if (enchantment.is(Enchantments.LOOTING)) return lootingLevel(level,attacker);
        if (enchantment.is(SEVERING)) return ApothicTechniques.severing(level,enchantment,attacker);
        return PrimalRunes.treasure(level,enchantment,attacker);
    }

    private static final InvocationScope<LootContext> LOOT_FORMULA = new InvocationScope<>();

    static LootContext currentFormula() {
        return LOOT_FORMULA.current();
    }

    public static <T> T inLootFormula(LootContext context, Supplier<T> formula) {
        return LOOT_FORMULA.around(context, formula);
    }

    /** Only the queried attacker of this count or chance may receive an earned level. */
    public static int lootingLevel(int nativeLevel, LivingEntity attacker) {
        LootContext context = LOOT_FORMULA.current();
        if (context == null || context.getParamOrNull(LootContextParams.ATTACKING_ENTITY) != attacker)
            return nativeLevel;
        if (attacker instanceof ServerPlayer player)
            return nativeLevel + hunterLooting(player, context) + configuredLooting(player, context);
        return UndeadDominionPolicy.addLooting(nativeLevel, LichServantEffects.looting(attacker, context));
    }

    public static int monkFortune(ServerPlayer player, LootContext context) {
        if (player.isCreative() || player.isSpectator()
                || context.getParamOrNull(LootContextParams.THIS_ENTITY) != player)
            return 0;

        ItemStack tool = context.getParamOrNull(LootContextParams.TOOL);
        BlockState block = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        // Only the player's actual empty fist; no doubling Fortune on equipped tools.
        if (tool == null || block == null || NativeHarvest.silkContext(player,tool)
                || tool.is(net.minecraft.world.item.Items.SHEARS)
                || (!tool.isEmpty()&&!NativeHarvest.virtualContext(player,tool))
                || !player.getMainHandItem().isEmpty())
            return 0;
        if (!HarvestAbilities.canHarvestBarehand(player, block)) return 0;
        return legacyBarehandFortune(player);
    }

    private static int legacyBarehandFortune(ServerPlayer player) {
        if (!TreasureRuntime.unlocked(player)) return 0;
        return LootBonusMath.monkFortune(1, 0,
                "fortune".equals(ModeRuntime.value(player,"treasure")), true);
    }

    public static int hunterLooting(ServerPlayer player, LootContext context) {
        if (player.isCreative() || player.isSpectator()) return 0;
        if (!(context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof LivingEntity victim))
            return 0;
        DamageSource source = context.getParamOrNull(LootContextParams.DAMAGE_SOURCE);
        // The killer must really be this player. Projectile kills qualify;
        // spawners, simulated loot, other players and unrelated damage do not.
        if (source == null || source.getEntity() != player) return 0;
        return HunterExperience.favoredLootingBonus(player, victim);
    }
    /** Called only by the exact native barehand loot scope, before any loot
     * predicates run. Selectors see the real empty fist, not its carrier. */
    static int barehandFortune(ServerPlayer player,BlockState block){
        if(!ToolForms.usable(player)||!HarvestAbilities.canHarvestBarehand(player,block))return 0;
        return legacyBarehandFortune(player)+configuredFortuneForTool(player,block,ItemStack.EMPTY,null);
    }

    /** Legacy formula fallback for contexts not materialized by NativeHarvest. */
    public static int configuredFortune(ServerPlayer player,LootContext context){
        if(player.isCreative()||player.isSpectator()||NewbieMode.isNewbie(player)||
            context.getParamOrNull(LootContextParams.THIS_ENTITY)!=player)return 0;
        var tool=context.getParamOrNull(LootContextParams.TOOL);
        var block=context.getParamOrNull(LootContextParams.BLOCK_STATE);
        if(tool==null||block==null||context.getParamOrNull(LootContextParams.BLOCK_ENTITY)!=null)return 0;
        if(NativeHarvest.silkContext(player,tool))return 0;
        // Virtual material stacks represent a genuine fist, not a held tool.
        // Shears are a distinct loot mode and do not receive the fist Fortune bonus.
        if(NativeHarvest.virtualContext(player,tool)){
            if(tool.is(net.minecraft.world.item.Items.SHEARS))return 0;
            tool=ItemStack.EMPTY;
        }
        // A fist cannot become a higher-tier harvester through Fortune alone.
        return configuredFortuneForTool(player,block,tool,context);
    }
    private static int configuredFortuneForTool(ServerPlayer player,BlockState block,ItemStack tool,LootContext context){
        boolean ordinaryHarvest=!tool.isEmpty()||HarvestAbilities.canHarvestBarehand(player,block);
        double total=0;int cap=8;
        for(var a:ActiveEffects.type(player,"virtual_fortune")){
            var fx=a.effect();
            // A real held-tool bonus is not a fist carrier or simulated block loot.
            if(io.github.heatwaveqc.tyr.progression.data.MechanicalSpec.bool(fx.params(),"held_mining",false)){
                if(context==null||tool.isEmpty()||!NativeHarvest.realLootScope(player,context)||
                    NativeHarvest.virtualContext(player,context.getParamOrNull(LootContextParams.TOOL))||
                    tool.getEnchantmentLevel(player.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.SILK_TOUCH))>0)continue;
            }
            if(fx.params().containsKey("native_mining")){
                if(context==null||!NativeHarvest.realLootScope(player,context)||NativeHarvest.virtualContext(player,context.getParamOrNull(LootContextParams.TOOL))||
                    !io.github.heatwaveqc.tyr.progression.runtime.forms.FormCombatContext.mining(player,block,fx))continue;
            }else if(!ordinaryHarvest)continue;
            if((!fx.emptyHand()||tool.isEmpty())&&
                (!fx.params().containsKey("mode_key")||fx.params().get("mode_value").equals(
                    ProgressionApi.mode(player,fx.params().get("mode_key"),"")))&&
                Selectors.block(fx.selector(),block)&&Selectors.item(fx.weapon(),tool)){
                total+=fx.amountPerRank()*a.rank();cap=Math.max(cap,io.github.heatwaveqc.tyr.progression.data.MechanicalSpec.integer(fx.params(),"max_total",8,1,32));
            }
        }
        return io.github.heatwaveqc.tyr.progression.foundation.UtilityMath.virtualLevel(total,cap);
    }
    public static int configuredLooting(ServerPlayer player,LootContext context){
        if(player.isCreative()||player.isSpectator()||NewbieMode.isNewbie(player)||
            !(context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof LivingEntity victim))return 0;
        return configuredLooting(player,victim,context.getParamOrNull(LootContextParams.DAMAGE_SOURCE));
    }
    static int configuredLooting(ServerPlayer player,LivingEntity victim,DamageSource source){
        if(source==null||source.getEntity()!=player||victim instanceof net.minecraft.world.entity.player.Player)return 0;
        boolean direct=source.getDirectEntity()==player;
        var tool=direct?player.getMainHandItem():source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow?arrow.getWeaponItem():null;
        double total=0;int cap=8;
        Boolean spellEligible=null;
        for(var a:ActiveEffects.type(player,"virtual_looting")){
            var fx=a.effect();
            boolean universal=io.github.heatwaveqc.tyr.progression.data.MechanicalSpec.bool(fx.params(),"all_living",false);
            if(!Selectors.entity(fx.selector(),victim))continue;
            boolean optedIn="true".equals(fx.params().get("unarmed_spell"));
            if(optedIn&&!ClothingApi.freeOffhand(player))continue;
            // Check launch provenance at most once per formula, only for
            // opted-in effects which could not already use direct melee.
            boolean melee=direct&&source.is(DamageTypes.PLAYER_ATTACK);
            if(optedIn&&!melee&&spellEligible==null)spellEligible=SpellTraining.reaping(player,victim,source);
            if(!(optedIn&&Boolean.TRUE.equals(spellEligible))){
                if(tool==null&&!universal)continue;
                if(!melee&&io.github.heatwaveqc.tyr.progression.data.MechanicalSpec.bool(fx.params(),"direct_melee",false))continue;
                if(fx.emptyHand()&&(!direct||tool==null||!tool.isEmpty()))continue;
                if(!universal&&!Selectors.item(fx.weapon(),tool)||!Selectors.damageSource(fx.damageTag(),source))continue;
            }
            total+=fx.amountPerRank()*a.rank();
            cap=Math.max(cap,io.github.heatwaveqc.tyr.progression.data.MechanicalSpec.integer(fx.params(),"max_total",8,1,32));
        }
        return io.github.heatwaveqc.tyr.progression.foundation.UtilityMath.virtualLevel(
            EidolonTechniques.looting(player,source,total),cap);
    }
}
