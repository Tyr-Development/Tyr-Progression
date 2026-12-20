package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.data.MechanicalSpec;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.foundation.UtilityMath;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import java.util.*;

/** Native utility events, with narrow positive-only awards and no recipe ingredient refunds. */
public final class UtilityEffects {
    private UtilityEffects(){}
    private record FoodBefore(ItemStack item,int food,float saturation,int tick){}
    private static final Map<UUID,FoodBefore> FOOD=new HashMap<>();
    private record PaidFoodBefore(Object server,ItemStack item,int tick){}
    private static final Map<UUID,PaidFoodBefore> PAID_FOOD=new HashMap<>();
    // Retain personal cooldown across logout and death; a new server instance starts a new history.
    private static final Map<net.minecraft.server.MinecraftServer,io.github.heatwaveqc.tyr.progression.foundation.SourceCooldownHistory> FOOD_HEAL=new WeakHashMap<>();
    public static void forget(ServerPlayer p){FOOD.remove(p.getUUID());PAID_FOOD.remove(p.getUUID());}
    private static boolean usable(ServerPlayer p){return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&!NewbieMode.isNewbie(p);}
    private static double sum(ServerPlayer p,String type,java.util.function.Predicate<EffectRuntime.Active> when){
        double total=0;
        for(var a:EffectRuntime.active(p))if(a.effect().type().equals(type)&&when.test(a))total+=a.effect().amountPerRank()*a.rank();
        return Math.min(2,Math.max(0,total));
    }
    public static void foodTick(LivingEntityUseItemEvent.Tick event){
        if(event.isCanceled()||!(event.getEntity() instanceof ServerPlayer p)||!usable(p)||event.getItem().getFoodProperties(p)==null)return;
        if(event.getDuration()>2)return;
        if(paidFoodRate(p,event.getItem())>0)
            PAID_FOOD.put(p.getUUID(),new PaidFoodBefore(p.getServer(),event.getItem().copy(),p.tickCount));
        if(sum(p,"food_efficiency",a->GildedMechanics.foodBonusMatches(p,a.effect(),event.getItem()))<=0)return;
        var data=p.getFoodData();
        FOOD.put(p.getUUID(),new FoodBefore(event.getItem().copy(),data.getFoodLevel(),data.getSaturationLevel(),p.tickCount));
    }
    public static void foodFinished(ServerPlayer p,ItemStack consumed){
        FoodBefore old=FOOD.remove(p.getUUID());
        if(old==null||!usable(p)||p.tickCount-old.tick()<0||p.tickCount-old.tick()>2||
            !ItemStack.isSameItemSameComponents(old.item(),consumed)||consumed.getFoodProperties(p)==null)return;
        var data=p.getFoodData();
        int actual=Math.max(0,data.getFoodLevel()-old.food());
        float saturation=Math.max(0,data.getSaturationLevel()-old.saturation());
        double rate=sum(p,"food_efficiency",a->GildedMechanics.foodBonusMatches(p,a.effect(),consumed));
        if(rate<=0)return;
        int extra=UtilityMath.bonus(actual,rate,p.getRandom().nextDouble(),20);
        data.setFoodLevel(Math.min(20,data.getFoodLevel()+extra));
        data.setSaturation(Math.min(data.getFoodLevel(),data.getSaturationLevel()+(float)(saturation*rate)));
    }
    private static double paidFoodRate(ServerPlayer p,ItemStack item){
        if(GildedMechanics.canonicalGolden(item))return ActiveEffects.type(p,"gold_food_heal").stream().mapToDouble(a->a.effect().amountPerRank()*a.rank()).sum();
        if(GildedMechanics.canonicalNether(item))return sum(p,"nether_food_saturation",a->true);
        return 0;
    }
    /** Separate paid consumption receipt, not an extra food application or potion replay. */
    public static void paidFoodFinished(LivingEntityUseItemEvent.Finish event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        var before=PAID_FOOD.remove(p.getUUID());
        var consumed=event.getItem();
        if(before==null||before.server()!=p.getServer()||!usable(p)||p.tickCount-before.tick()<0||p.tickCount-before.tick()>2||
           !ItemStack.matches(before.item(),consumed)||ItemStack.matches(consumed,event.getResultStack())||
           io.github.heatwaveqc.tyr.progression.runtime.forms.NativeDietAdapters.decide(p,consumed).outcome()==
               io.github.heatwaveqc.tyr.progression.data.FoodDecisionResolver.Outcome.DENY||
           io.github.heatwaveqc.tyr.progression.runtime.forms.NativeDietAdapters.permissionOnlyDrink(p,consumed))return;
        var properties=consumed.getFoodProperties(p);
        if(properties==null)return;
        double rate=paidFoodRate(p,consumed);
        if(rate<=0)return;
        if(GildedMechanics.canonicalGolden(consumed)){
            if(p.getHealth()>=p.getMaxHealth()||p.getServer()==null)return;
            long now=p.getServer().overworld().getGameTime();
            var history=FOOD_HEAL.computeIfAbsent(p.getServer(),s->new io.github.heatwaveqc.tyr.progression.foundation.SourceCooldownHistory());
            if(history.claim(p.getUUID(),"tyr_progression:gold_food_heal",now,200))p.heal((float)Math.min(64,rate));
        }else if(GildedMechanics.canonicalNether(consumed)){
            var food=p.getFoodData();
            food.setSaturation(io.github.heatwaveqc.tyr.progression.foundation.GildedLivelihoodPolicy.saturation(
                food.getFoodLevel(),food.getSaturationLevel(),properties.saturation(),rate));
        }
    }
    public static void foodStopped(LivingEntityUseItemEvent.Stop event){if(event.getEntity() instanceof ServerPlayer p)forget(p);}
    public static void vanillaXp(PlayerXpEvent.XpChange event){
        if(event.isCanceled()||event.getAmount()<=0||!(event.getEntity() instanceof ServerPlayer p)||!usable(p))return;
        double rate=sum(p,"vanilla_xp_bonus",a->true);
        int extra=UtilityMath.bonus(event.getAmount(),rate,p.getRandom().nextDouble(),1000000);
        if(extra>0)event.setAmount((int)Math.min(Integer.MAX_VALUE,(long)event.getAmount()+extra));
    }
    /** A timed effect ran out on a living player. Cleansing and removal are different events. */
    public static void expired(MobEffectEvent.Expired event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) return;
        var targets = PathRegistry.snapshot().content().expirationTargets();
        var instance = event.getEffectInstance();
        if (targets.isEmpty() || instance == null || !usable(player)) return;
        var effect = instance.getEffect();
        effect.unwrapKey().ifPresent(key -> {
            var signal = new Signal("effect_expired", key.location().toString(),
                effect.tags().map(tag -> tag.location().toString()).collect(java.util.stream.Collectors.toSet()));
            if (targets.stream().anyMatch(target -> signal.matches("effect_expired", target)))
                ProgressionApi.record(player, signal);
        });
    }

    public static void immunity(MobEffectEvent.Applicable event){
        if(!(event.getEntity() instanceof ServerPlayer p)||!usable(p))return;
        var instance=event.getEffectInstance();if(instance==null)return;
        var id=instance.getEffect().unwrapKey().map(key->key.location().toString()).orElse("");
        for(var a:EffectRuntime.active(p)){
            var fx=a.effect();if(!fx.type().equals("status_immunity")||!id.equals(fx.params().get("effect")))continue;
            if(MechanicalSpec.bool(fx.params(),"harmful_only",true)&&instance.getEffect().value().getCategory()!=MobEffectCategory.HARMFUL)continue;
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);return;
        }
    }
    public static void crafted(PlayerEvent.ItemCraftedEvent event){
        if(event.getEntity() instanceof ServerPlayer p&&usable(p)&&!event.getCrafting().isEmpty())
            ProgressionApi.record(p,Selectors.itemAction("item_crafted",event.getCrafting()));
    }
    private static boolean roll(ServerPlayer p,EffectRuntime.Active a){
        return p.getRandom().nextDouble()<MechanicalSpec.scaled(a.effect().amountPerRank(),a.rank(),1)*
            MechanicalSpec.number(a.effect().params(),"chance",1,0,1);
    }
    private static boolean plain(ItemStack stack,net.minecraft.world.item.Item... items){
        for(var item:items)if(stack.is(item)&&ItemStack.isSameItemSameComponents(stack,new ItemStack(item)))return true;
        return false;
    }
    /** Exact mature vanilla plant state, not every food-producing block.
     * Placed fruit blocks, young plants, unrelated loot and machines are excluded. */
    public static boolean matureProduce(BlockState state){
        if(state.getBlock() instanceof CropBlock crop)return crop.isMaxAge(state);
        if(state.is(Blocks.SWEET_BERRY_BUSH))return state.getValue(SweetBerryBushBlock.AGE)==3;
        if(state.is(Blocks.CAVE_VINES)||state.is(Blocks.CAVE_VINES_PLANT))
            return state.getValue(BlockStateProperties.BERRIES);
        return false;
    }
    private static double produceRate(ServerPlayer p,BlockState state,ItemStack tool,ItemStack stack){
        double rate=0,cap=0;
        for(var a:ActiveEffects.type(p,"harvest_yield")){
            var fx=a.effect();
            if(!Selectors.block(fx.selector(),state)||!Selectors.item(fx.weapon(),tool)||
                !Selectors.item(fx.params().get("produce"),stack))continue;
            rate+=fx.amountPerRank()*a.rank();cap=Math.max(cap,MechanicalSpec.number(fx.params(),"max_bonus",5,0,10));
        }
        return Math.min(rate,cap);
    }
    /** Invoked only at the actual native player berry stack creation. No second
     * loot roll or interaction; the original native spawn and state update run. */
    public static ItemStack pickedProduce(ServerPlayer p,BlockState state,ItemStack stack){
        if(!usable(p)||!io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpPlayerPolicy.eligible(p)||
            !matureProduce(state)||stack.isEmpty())return stack;
        boolean berries=state.is(Blocks.SWEET_BERRY_BUSH)&&stack.is(Items.SWEET_BERRIES)
            ||(state.is(Blocks.CAVE_VINES)||state.is(Blocks.CAVE_VINES_PLANT))&&stack.is(Items.GLOW_BERRIES);
        if(!berries)return stack;
        double rate=produceRate(p,state,p.getMainHandItem(),stack);
        if(rate<=0)return stack;
        int extra=LootBonusMath.harvestExtra(stack.getCount(),rate,p.getRandom().nextDouble());
        // Native berry stacks are 1..3, below max stack even at the maximum
        // configured 10x additional yield; keep one native stack.
        int count=Math.min(stack.getMaxStackSize(),stack.getCount()+extra);
        return count==stack.getCount()?stack:stack.copyWithCount(count);
    }
    /** The optional harvesting provider has already performed its native maturity,
     * permission, seed deduction and loot calculation. Append only configured
     * produce bonuses, preserving the provider's single delivery. */
    public static void harvestedProduce(ServerPlayer p,BlockState state,ItemStack tool,List<ItemStack> drops){
        if(!usable(p)||!io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpPlayerPolicy.eligible(p))return;
        var extra=new ArrayList<ItemStack>();
        for(var stack:List.copyOf(drops)){
            if(stack.isEmpty())continue;
            double rate=produceRate(p,state,tool,stack);
            if(rate<=0)continue;
            int count=LootBonusMath.harvestExtra(stack.getCount(),rate,p.getRandom().nextDouble());
            while(count>0){
                int size=Math.min(Math.max(1,stack.getMaxStackSize()),count);
                extra.add(stack.copyWithCount(size));count-=size;
            }
        }
        if(!extra.isEmpty())drops.addAll(extra);
    }
    public static void crops(ServerPlayer p,BlockDropsEvent event){
        if(!usable(p)||event.isCanceled()||event.getBlockEntity()!=null||!matureProduce(event.getState()))return;
        // Snapshot native drops: additive configured yield never sees its own output or the legacy bonus.
        var active=EffectRuntime.active(p);
        for(var drop:List.copyOf(event.getDrops())){
            var stack=drop.getItem();if(stack.isEmpty())continue;
            double rate=produceRate(p,event.getState(),event.getTool(),stack);
            if(rate<=0)continue;
            int extra=LootBonusMath.harvestExtra(stack.getCount(),rate,p.getRandom().nextDouble());
            int size=Math.max(1,stack.getMaxStackSize());
            while(extra>0){int count=Math.min(size,extra);extra-=count;
                event.getDrops().add(new ItemEntity(event.getLevel(),drop.getX(),drop.getY(),drop.getZ(),stack.copyWithCount(count)));
            }
        }
        // Legacy crop_bonus is deliberately unchanged: mature CropBlock only.
        if(!(event.getState().getBlock() instanceof CropBlock))return;
        for(var a:active){
            var fx=a.effect();if(!fx.type().equals("crop_bonus")||!Selectors.block(fx.selector(),event.getState())||
                !Selectors.item(fx.weapon(),event.getTool())||!roll(p,a))continue;
            for(var drop:event.getDrops()){
                var stack=drop.getItem();
                if(!plain(stack,Items.WHEAT,Items.CARROT,Items.POTATO,Items.BEETROOT))continue;
                event.getDrops().add(new ItemEntity(event.getLevel(),drop.getX(),drop.getY(),drop.getZ(),stack.copyWithCount(1)));return;
            }
        }
    }
    public static void mobDrops(LivingDropsEvent event){
        if(event.isCanceled()||!(event.getSource().getEntity() instanceof ServerPlayer p)||!usable(p)||
            event.getSource().getDirectEntity()!=p||!(event.getEntity() instanceof Monster)||event.getEntity() instanceof WitherBoss||
            event.getEntity() instanceof EnderDragon||p.isAlliedTo(event.getEntity()))return;
        for(var a:EffectRuntime.active(p)){
            var fx=a.effect();if(!fx.type().equals("ordinary_drop_bonus")||!Selectors.entity(fx.selector(),event.getEntity())||
                !Selectors.item(fx.weapon(),p.getMainHandItem())||!EffectRuntime.sourceMatches(fx.damageTag(),event.getSource())||!roll(p,a))continue;
            for(var drop:event.getDrops()){
                var stack=drop.getItem();
                if(!plain(stack,Items.ROTTEN_FLESH,Items.BONE,Items.STRING,Items.SPIDER_EYE,Items.GUNPOWDER,Items.SLIME_BALL))continue;
                event.getDrops().add(new ItemEntity(event.getEntity().level(),drop.getX(),drop.getY(),drop.getZ(),stack.copyWithCount(1)));return;
            }
        }
    }
}
