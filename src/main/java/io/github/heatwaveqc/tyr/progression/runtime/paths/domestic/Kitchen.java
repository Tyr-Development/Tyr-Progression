package io.github.heatwaveqc.tyr.progression.runtime.paths.domestic;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticPaths.*;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.runtime.Enrollment;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** A completed recipe carries its maker and fixed serving values through handoff and storage. */
public final class Kitchen {
    private Kitchen() {}
    private static final String PREFIX=HEARTH+"/", STAMP=PREFIX+"dish";
    private static final ThreadLocal<Set<String>> BATCH=new ThreadLocal<>();

    static boolean personal(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isCreative() && !(p instanceof FakePlayer);
    }

    static CompoundTag stamp(ItemStack food) {
        var values=food.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound(STAMP);
        if (values.isEmpty() || values.getString("item").equals(BuiltInRegistries.ITEM.getKey(food.getItem()).toString()))
            return values;
        return new CompoundTag();
    }

    private static boolean lit(ServerLevel level,BlockPos pos) {
        return level.hasChunkAt(pos) && CampfireBlock.isLitCampfire(level.getBlockState(pos));
    }

    public static void light(ServerPlayer p, BlockPos pos) {
        if (!personal(p) || !PathPowers.active(p,HEARTH) || !lit(p.serverLevel(),pos)) return;
        var state=data(p);
        state.putLong("fire",pos.asLong());
        state.putString("dimension",p.level().dimension().location().toString());
        p.displayClientMessage(Component.literal("Kitchen set at "+pos.toShortString()),true);
    }

    static boolean near(ServerPlayer p,BlockPos pos,int radius) {
        var state=data(p);
        if (!state.contains("fire") || !state.getString("dimension").equals(p.level().dimension().location().toString())) return false;
        var fire=BlockPos.of(state.getLong("fire"));
        return fire.distSqr(pos)<=radius*radius && lit(p.serverLevel(),fire);
    }

    static void placed(BlockEvent.EntityPlaceEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || !personal(p)) return;
        var state=e.getPlacedBlock();
        if (CampfireBlock.isLitCampfire(state)) light(p,e.getPos());
        else if (state.is(Blocks.CAKE)) {
            var stack=p.getMainHandItem().is(Items.CAKE)?p.getMainHandItem():p.getOffhandItem();
            var meal=stack.is(Items.CAKE)?stamp(stack):new CompoundTag();
            Household.of(p.serverLevel()).store(e.getPos(),meal);
            if (meal.hasUUID("baker") && p.getUUID().equals(meal.getUUID("baker"))) {
                data(p).putLong("cake",e.getPos().asLong());
                data(p).putString("cake_dim",p.level().dimension().location().toString());
            }
        } else Garden.tend(p,e.getPos(),state);
    }

    private static boolean readyHearth(ServerPlayer p,BlockPos bell,CompoundTag state) {
        if (!state.getBoolean("bread") || !state.getBoolean("stew") || !state.contains("cake")
                || !state.getString("cake_dim").equals(p.level().dimension().location().toString())) return false;
        var cake=BlockPos.of(state.getLong("cake"));
        if (!DomesticRules.nearbyBell(cake.distSqr(bell)) || !p.serverLevel().hasChunkAt(cake)
                || !p.level().getBlockState(cake).is(Blocks.CAKE)) return false;
        var meal=Household.of(p.serverLevel()).at(cake);
        if (!meal.hasUUID("baker") || !meal.getUUID("baker").equals(p.getUUID())) return false;
        for (Direction side:Direction.Plane.HORIZONTAL)
            if (lit(p.serverLevel(),cake.relative(side))) return true;
        return false;
    }

    public static void bell(ServerPlayer p,BlockPos pos) {
        if (!personal(p)) return;
        var state=data(p);
        if (p.isShiftKeyDown() && !ProgressionApi.track(p,HEARTH).joined()) {
            if (readyHearth(p,pos,state)) Enrollment.finishRite(p,HEARTH,state,"open");
            else p.displayClientMessage(Component.literal("Bake bread, mushroom stew and cake. Ring within eight blocks of your cake beside a lit campfire."),false);
            return;
        }
        int rank=hearth(p,"supper_bell"), radius=serviceRadius(p);
        long now=p.level().getGameTime();
        if (rank==0 || !near(p,pos,radius)) return;
        for (var diner:p.serverLevel().players()) {
            if (!near(p,diner.blockPosition(),radius) || !personal(diner)) continue;
            var record=data(diner);
            if (!record.hasUUID("host") || !record.getUUID("host").equals(p.getUUID())
                    || record.getLong("meal_end")<=now || record.getLong("bell_next")>now) continue;
            float prior=diner.getAbsorptionAmount();
            if (prior<2*rank && diner.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,1200,(rank-1)/2))) {
                // Vanilla grants four HP per amplifier. Cap the actual grant to the purchased half steps.
                diner.setAbsorptionAmount(Math.min(diner.getAbsorptionAmount(),2*rank));
                record.putLong("bell_next",now+6000);
            }
        }
    }

    public static void begin() { BATCH.set(new HashSet<>()); }
    public static void end() { BATCH.remove(); }

    // Called for each result slot immediately before its real transfer, once per iteration of shift-craft.
    // A failed transfer restores the unmodified result. No preview can pay a reward.
    public static Runnable prepare(AbstractContainerMenu menu,int slot,ServerPlayer p) {
        if (slot!=0 || menu.slots.size()<2 || !(menu.getSlot(0) instanceof ResultSlot result)
                || !(result.container instanceof ResultContainer output)
                || !(menu.getSlot(1).container instanceof CraftingContainer grid)
                || output.getRecipeUsed()==null || !personal(p)) return () -> {};
        var stack=result.getItem();
        if (!dish(stack,p)) return io.github.heatwaveqc.tyr.progression.runtime.paths.forge.Smithing.prepare(p,output,grid);
        var previous=stack.copy();
        boolean mixed=mixed(grid,p);
        String recipe=output.getRecipeUsed().id().toString();
        mark(p,stack,recipe,mixed,false);
        return () -> {
            if (result.getItem()==stack && stack.getCount()==previous.getCount())
                output.setItem(0,previous);
        };
    }

    private static boolean mixed(Container grid,ServerPlayer p) {
        Set<Item> ingredients=new HashSet<>();
        for (int i=0;i<grid.getContainerSize();i++) {
            var stack=grid.getItem(i);
            if (!stack.isEmpty() && (stack.getFoodProperties(p)!=null || stack.is(Items.MILK_BUCKET)
                    || stack.is(Items.SUGAR) || stack.is(Items.WHEAT) || stack.is(Items.EGG)
                    || stack.is(Items.RED_MUSHROOM) || stack.is(Items.BROWN_MUSHROOM))) ingredients.add(stack.getItem());
        }
        return ingredients.size()>=2;
    }

    private static boolean dish(ItemStack stack, ServerPlayer p) {
        return !stack.isEmpty() && (stack.is(Items.CAKE) || stack.getFoodProperties(p)!=null
                || stack.getUseAnimation()==UseAnim.DRINK);
    }

    private static boolean sweet(ItemStack stack) {
        String item=BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return stack.is(Items.CAKE) || stack.is(Items.COOKIE) || stack.is(Items.PUMPKIN_PIE)
                || item.contains("preserve") || item.contains("jam") || item.contains("jelly");
    }

    private static void mark(ServerPlayer p, ItemStack stack, String recipe, boolean mixed, boolean brewed) {
        var values=new CompoundTag();
        if (mixed) values.putBoolean("mixed",true);
        if (stack.is(Items.CAKE)) values.putUUID("baker",p.getUUID());
        if (PathPowers.active(p,HEARTH) && near(p,p.blockPosition(),8)) {
            values.putUUID("maker",p.getUUID());
            values.putString("recipe",recipe);
            boolean potion=stack.is(Items.POTION);
            if (!potion) {
                values.putInt("nutrition",hearth(p,"hearty_portions"));
                values.putInt("saturation",hearth(p,"slow_simmer"));
                if (sweet(stack)) values.putInt("preserve",hearth(p,"preserves"));
                if (mixed) values.putInt("heal",hearth(p,"comfort_food"));
                if (stack.getUseAnimation()==UseAnim.DRINK) values.putInt("heal",hearth(p,"tea_service"));
                if (hearth(p,"packed_lunch")>0) values.putBoolean("packed",true);
                var food=stack.getFoodProperties(p);
                if (food!=null && !food.effects().isEmpty() && p.getRandom().nextDouble()<.1*hearth(p,"family_recipe"))
                    values.putBoolean("upgrade",true);
            }
            values.putInt("time",Math.max(hearth(p,"well_seasoned"),brewed?hearth(p,"cellar_master"):0));
        }
        if (!values.isEmpty()) values.putString("item",BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        if (!values.isEmpty() || stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).contains(STAMP))
            CustomData.update(DataComponents.CUSTOM_DATA,stack,tag -> {
                if (values.isEmpty()) tag.remove(STAMP);
                else tag.put(STAMP,values);
            });
    }

    static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !personal(p)) return;
        var stack=event.getCrafting();
        if (stack.is(Items.BREAD)) data(p).putBoolean("bread",true);
        if (stack.is(Items.MUSHROOM_STEW)) data(p).putBoolean("stew",true);
        var meal=stamp(stack);
        if (!meal.hasUUID("maker") || !p.getUUID().equals(meal.getUUID("maker")) || BATCH.get()==null) return;
        String recipe=meal.getString("recipe");
        if (BATCH.get().add(recipe)) batch(p,recipe);
        if (stack.is(Items.BREAD) || stack.is(Items.COOKIE) || stack.is(Items.CAKE) || stack.is(Items.PUMPKIN_PIE))
            ProgressionApi.recordExternal(p,PREFIX+"bake");
        if (stack.getUseAnimation()==UseAnim.DRINK) ProgressionApi.recordExternal(p,PREFIX+"brew");
        if ((stack.is(Items.BREAD) || stack.is(Items.COOKIE)) && p.getRandom().nextDouble()<.05*hearth(p,"bakers_dozen")) {
            var extra=stack.copyWithCount(1);
            if (!p.getInventory().add(extra)) p.drop(extra,false);
        }
    }

    private static void batch(ServerPlayer p,String recipe) {
        if (!PathPowers.reward(p,PREFIX+"first_recipe",recipe,1))
            PathPowers.reward(p,PREFIX+"batch",null,1);
    }

    public static boolean preparing(ServerPlayer p) {
        return BATCH.get()!=null && !BATCH.get().isEmpty() && near(p,p.blockPosition(),8);
    }

    public static void spare(ServerPlayer p,ItemStack input,ItemStack remainder) {
        if (input.isDamageableItem() && remainder.is(input.getItem()) && remainder.getDamageValue()>input.getDamageValue()
                && p.getRandom().nextDouble()<.15*hearth(p,"sure_hands"))
            remainder.setDamageValue(remainder.getDamageValue()-1);
    }

    public static void brewed(ServerPlayer p,BlockPos stand,ItemStack output,Set<String> seen) {
        if (!personal(p) || !output.is(Items.POTION) || !PathPowers.active(p,HEARTH)
                || !near(p,stand,8) || !near(p,p.blockPosition(),8)) return;
        var potion=output.get(DataComponents.POTION_CONTENTS);
        if (potion==null || potion.potion().isEmpty()) return;
        String recipe="brew/"+potion.potion().get().getRegisteredName();
        mark(p,output,recipe,false,true);
        if (seen.add(recipe)) {
            batch(p,recipe);
            ProgressionApi.recordExternal(p,PREFIX+"brew");
        }
    }

    public static void cooked(ServerPlayer p,BlockPos pos,ItemStack result,String recipe) {
        if (!personal(p) || !dish(result,p) || !PathPowers.active(p,HEARTH) || !near(p,pos,8)
                || !near(p,p.blockPosition(),8)) return;
        mark(p,result,recipe,false,false);
        batch(p,recipe);
    }

    private static MobEffectInstance seasoned(MobEffectInstance effect,int rank,boolean upgrade) {
        if (effect.getEffect().value().getCategory()!=MobEffectCategory.BENEFICIAL
                || effect.getEffect().value().isInstantenous() || effect.isInfiniteDuration()) return effect;
        int amp=effect.getAmplifier();
        return new MobEffectInstance(effect.getEffect(),DomesticRules.duration(effect.getDuration(),rank),
                upgrade && amp==0?1:amp,effect.isAmbient(),effect.isVisible(),effect.showIcon());
    }

    public static MobEffectInstance potion(ServerPlayer p,ItemStack stack,MobEffectInstance effect) {
        if (!stack.is(Items.POTION)) return effect;
        int rank=stamp(stack).getInt("time");
        return rank>0?seasoned(effect,rank,false):effect;
    }

    static FoodProperties serving(ServerPlayer p,CompoundTag meal,FoodProperties food) {
        if (!meal.hasUUID("maker")) return food;
        var state=data(p);
        long fifths=DomesticRules.nutritionFifths(food.nutrition(),meal.getInt("nutrition"),state.getInt("fifths"));
        state.putInt("fifths",(int)(fifths%5));
        var effects=new ArrayList<FoodProperties.PossibleEffect>();
        boolean upgrade=meal.getBoolean("upgrade");
        for (var entry:food.effects()) {
            var effect=entry.effect();
            var improved=seasoned(effect,meal.getInt("time"),upgrade);
            if (improved.getAmplifier()>effect.getAmplifier()) upgrade=false;
            effects.add(new FoodProperties.PossibleEffect(() -> new MobEffectInstance(improved),entry.probability()));
        }
        return new FoodProperties((int)Math.min(Integer.MAX_VALUE,fifths/5),
                (float)DomesticRules.saturation(food.saturation(),meal.getInt("saturation")),food.canAlwaysEat(),food.eatSeconds(),
                food.usingConvertsTo(),effects);
    }

    public static FoodProperties serving(ServerPlayer p,ItemStack stack,FoodProperties food) {
        return serving(p,stamp(stack),food);
    }

    public static void slice(ServerPlayer diner,BlockPos pos,int bites) {
        var storage=Household.of(diner.serverLevel());
        var meal=storage.at(pos);
        if (bites==6) storage.store(pos,new CompoundTag());
        if (meal.getBoolean("packed")) {
            diner.getFoodData().eat(serving(diner,meal,new FoodProperties.Builder().nutrition(2).saturationModifier(.1F).build()));
            served(diner,meal);
        } else diner.getFoodData().eat(2,.1F);
    }

    static void consumed(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !personal(p)) return;
        served(p,stamp(event.getItem()));
    }

    private static int serviceRadius(ServerPlayer p) { return 8+2*hearth(p,"long_table"); }

    static void settle(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer maker)) return;
        var receipts=Household.of(maker.server.overworld()).take(maker.getUUID());
        if (receipts.isEmpty() || !personal(maker) || !PathPowers.active(maker,HEARTH)) return;
        ProgressionApi.recordExternal(maker,PREFIX+"served");
        for (String first:receipts) PathPowers.reward(maker,PREFIX+"diner",first,1);
    }

    private static void served(ServerPlayer diner,CompoundTag meal) {
        if (!meal.hasUUID("maker")) return;
        var state=data(diner);
        long now=diner.level().getGameTime();
        if (meal.getInt("preserve")>0) state.putLong("protect",now+40L*meal.getInt("preserve"));
        if (meal.getInt("heal")>0 && now>=state.getLong("heal_next") && diner.getHealth()<diner.getMaxHealth()) {
            diner.heal(meal.getInt("heal"));
            state.putLong("heal_next",now+600);
        }
        if (!personal(diner)) return;
        var makerId=meal.getUUID("maker");
        String first=diner.getUUID()+"/"+meal.getString("recipe")+"/"+(diner.server.overworld().getDayTime()/24000);
        var maker=diner.server.getPlayerList().getPlayer(makerId);
        if (maker==null) {
            Household.of(diner.server.overworld()).remember(makerId,first);
            return;
        }
        if (!PathPowers.active(maker,HEARTH)) return;
        ProgressionApi.recordExternal(maker,PREFIX+"served");
        PathPowers.reward(maker,PREFIX+"diner",first,1);
        if (diner.level()==maker.level() && near(maker,diner.blockPosition(),serviceRadius(maker))) {
            state.putUUID("host",maker.getUUID());
            state.putLong("meal_end",now+1200);
            state.putLong("last_near",now);
            state.putLong("pulse",now+200);
        }
    }

    public static boolean protectedFromExhaustion(ServerPlayer p) {
        return data(p).getLong("protect")>p.level().getGameTime();
    }

    static void freeze(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || !e.getSource().is(DamageTypes.FREEZE) || !(e.getEntity() instanceof ServerPlayer p)) return;
        var state=data(p);
        if (!state.hasUUID("host") || state.getLong("meal_end")<=p.level().getGameTime()) return;
        var maker=p.serverLevel().getPlayerByUUID(state.getUUID("host"));
        if (maker instanceof ServerPlayer host && near(host,p.blockPosition(),serviceRadius(host)))
            e.setAmount(e.getAmount()*(1-.1F*hearth(host,"warm_blanket")));
    }

    static void tick(ServerPlayer p) {
        var state=data(p);
        long now=p.level().getGameTime();
        if (PathPowers.active(p,HEARTH) && hearth(p,"place_setting")>0 && p.isShiftKeyDown()) inspect(p);
        if (!state.hasUUID("host") || state.getLong("meal_end")+20<=now) return;
        if (!(p.serverLevel().getPlayerByUUID(state.getUUID("host")) instanceof ServerPlayer host)) return;
        if (near(host,p.blockPosition(),serviceRadius(host))) state.putLong("last_near",now);
        else if (now-state.getLong("last_near")>200L*hearth(host,"carry_the_hearth")) return;
        int rest=hearth(host,"welcome_rest");
        if (rest>0 && now>=state.getLong("pulse") && state.getLong("pulse")<=state.getLong("meal_end")) {
            state.putLong("pulse",state.getLong("pulse")+200);
            if (p.isSleeping() || (p.onGround() && p.getDeltaMovement().horizontalDistanceSqr()<.001
                    && !p.isSprinting() && p.hurtTime==0)) p.heal(rest);
        }
    }

    private static void inspect(ServerPlayer p) {
        var stack=p.getMainHandItem();
        var food=stack.getFoodProperties(p);
        if (food==null) return;
        var meal=stamp(stack);
        var text=Component.literal("Food "+food.nutrition()*(1+.2*meal.getInt("nutrition"))
                +" · saturation "+(float)DomesticRules.saturation(food.saturation(),meal.getInt("saturation")));
        for (var fx:food.effects()) {
            var actual=seasoned(fx.effect(),meal.getInt("time"),meal.getBoolean("upgrade"));
            text.append(" · ").append(actual.getEffect().value().getDisplayName()).append(" "+
                    (actual.getAmplifier()+1)+" ("+actual.getDuration()/20+" s)");
        }
        p.displayClientMessage(text,true);
    }
}
